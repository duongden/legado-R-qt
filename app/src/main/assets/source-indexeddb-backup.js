/* Runs in the app's isolated, blank backup WebView at the source origin. */
(function () {
    "use strict";

    const views = {
        Int8Array, Uint8Array, Uint8ClampedArray, Int16Array, Uint16Array, Int32Array, Uint32Array,
        Float32Array, Float64Array, DataView
    };
    if (typeof BigInt64Array !== "undefined") Object.assign(views, {BigInt64Array, BigUint64Array});

    function pack(value, budget, seen = new WeakSet(), depth = 0) {
        budget.left -= 8;
        if (depth > 32 || budget.left < 0) throw new Error("Snapshot limit");
        if (value === undefined) return ["undefined"];
        if (typeof value === "number" && (!Number.isFinite(value) || Object.is(value, -0))) {
            return ["number", Object.is(value, -0) ? "-0" : String(value)];
        }
        if (typeof value === "string") {
            if (value.length > budget.left) throw new Error("Snapshot limit");
            budget.left -= JSON.stringify(value).length;
        }
        if (value === null || ["string", "number", "boolean"].includes(typeof value)) return value;
        if (typeof value === "bigint") {
            const digits = String(value);
            budget.left -= digits.length;
            return ["bigint", digits];
        }
        if (typeof value !== "object" || seen.has(value)) throw new Error("Unsupported value");
        seen.add(value);
        if (value instanceof Date) return ["date", String(value.getTime())];
        if (value instanceof ArrayBuffer) {
            budget.left -= Math.ceil(value.byteLength / 3) * 4;
            if (budget.left < 0) throw new Error("Snapshot limit");
            const bytes = new Uint8Array(value);
            let binary = "";
            for (let i = 0; i < bytes.length; i++) binary += String.fromCharCode(bytes[i]);
            return ["buffer", btoa(binary)];
        }
        if (ArrayBuffer.isView(value)) {
            const name = value.constructor.name;
            if (!Object.prototype.hasOwnProperty.call(views, name)) throw new Error("Unsupported typed array");
            return ["view", pack(value.buffer, budget, seen, depth + 1),
                name, value.byteOffset, value instanceof DataView ? value.byteLength : value.length];
        }
        if (value instanceof Map) {
            return ["map", Array.from(value, ([key, entry]) =>
                [pack(key, budget, seen, depth + 1), pack(entry, budget, seen, depth + 1)])];
        }
        if (value instanceof Set) {
            return ["set", Array.from(value, entry => pack(entry, budget, seen, depth + 1))];
        }
        if (Array.isArray(value) || Object.getPrototypeOf(value) === Object.prototype) {
            const entries = Object.keys(value).map(key => {
                budget.left -= JSON.stringify(key).length + 4;
                return [key, pack(value[key], budget, seen, depth + 1)];
            });
            return Array.isArray(value) ? ["array", entries, value.length] : ["object", entries];
        }
        throw new Error("Unsupported value");
    }

    function unpack(value, depth = 0) {
        if (depth > 32) throw new Error("Snapshot limit");
        if (!Array.isArray(value)) {
            if (value === null || ["string", "number", "boolean"].includes(typeof value)) return value;
            throw new Error("Invalid value");
        }
        const [type, payload, length] = value;
        switch (type) {
            case "undefined": return undefined;
            case "number": return Number(payload);
            case "bigint": return BigInt(payload);
            case "date": return new Date(Number(payload));
            case "buffer": return Uint8Array.from(atob(payload), char => char.charCodeAt(0)).buffer;
            case "view":
                if (!Object.prototype.hasOwnProperty.call(views, length)) throw new Error("Invalid typed array");
                return new views[length](unpack(payload, depth + 1), value[3], value[4]);
            case "map":
                return new Map(payload.map(([key, entry]) => [unpack(key, depth + 1), unpack(entry, depth + 1)]));
            case "set": return new Set(payload.map(entry => unpack(entry, depth + 1)));
            case "array":
            case "object": {
                const result = type === "array" ? new Array(length) : {};
                for (const [key, entry] of payload) {
                    Object.defineProperty(result, key, {
                        value: unpack(entry, depth + 1), writable: true, enumerable: true, configurable: true
                    });
                }
                return result;
            }
            default: throw new Error("Invalid value");
        }
    }

    function open(name, version, upgrade) {
        return new Promise((resolve, reject) => {
            let blocked = false;
            const request = version === undefined ? indexedDB.open(name) : indexedDB.open(name, version);
            request.onupgradeneeded = event => {
                try {
                    if (blocked || !upgrade || event.oldVersion !== 0) request.transaction.abort();
                    else upgrade(request.result, request.transaction);
                } catch (_) {
                    request.transaction.abort();
                }
            };
            request.onerror = () => reject(request.error);
            request.onblocked = () => {
                blocked = true;
                reject(new Error("Database is in use"));
            };
            request.onsuccess = () => {
                const db = request.result;
                db.onversionchange = () => db.close();
                if (blocked) db.close();
                else resolve(db);
            };
        });
    }

    function complete(transaction) {
        return new Promise((resolve, reject) => {
            transaction.oncomplete = resolve;
            transaction.onabort = () => reject(transaction.error);
        });
    }

    function describe(store) {
        return {
            name: store.name, keyPath: store.keyPath, autoIncrement: store.autoIncrement,
            indexes: Array.from(store.indexNames, name => {
                const index = store.index(name);
                return {name, keyPath: index.keyPath, unique: index.unique, multiEntry: index.multiEntry};
            })
        };
    }

    function readRows(store, budget) {
        return new Promise((resolve, reject) => {
            const rows = [];
            const request = store.openCursor();
            request.onerror = () => reject(request.error);
            request.onsuccess = () => {
                const cursor = request.result;
                if (!cursor) {
                    resolve(rows);
                    return;
                }
                try {
                    rows.push([pack(cursor.primaryKey, budget), pack(cursor.value, budget)]);
                    if (budget.left < 0) throw new Error("Snapshot limit");
                    cursor.continue();
                } catch (error) {
                    store.transaction.abort();
                    reject(error);
                }
            };
        });
    }

    async function readDatabase(db, limit) {
        const names = Array.from(db.objectStoreNames);
        if (!names.length) return {name: db.name, version: db.version, stores: []};
        const budget = {left: limit};
        const transaction = db.transaction(names, "readonly");
        const [stores] = await Promise.all([
            Promise.all(names.map(async name => {
                const store = transaction.objectStore(name);
                return {...describe(store), rows: await readRows(store, budget)};
            })),
            complete(transaction)
        ]);
        return {name: db.name, version: db.version, stores};
    }

    function writeRows(store, rows) {
        for (const [key, value] of rows) {
            if (store.keyPath === null) store.put(unpack(value), unpack(key));
            else store.put(unpack(value));
        }
    }

    async function restoreDatabase(snapshot, exists) {
        const {name, version, stores} = snapshot;
        let created = false;
        const db = exists ? await open(name) : await open(name, version, (database, transaction) => {
            created = true;
            for (const store of stores) {
                const target = database.createObjectStore(store.name, {
                    keyPath: store.keyPath, autoIncrement: store.autoIncrement
                });
                for (const index of store.indexes) target.createIndex(index.name, index.keyPath, index);
                writeRows(transaction.objectStore(store.name), store.rows);
            }
        });
        try {
            if (!exists) {
                if (!created) throw new Error("Database already exists");
                return;
            }
            const names = Array.from(db.objectStoreNames);
            if (db.version !== version || names.length !== stores.length ||
                names.some((store, i) => store !== stores[i].name)) throw new Error("Different database schema");
            if (!names.length) return;
            const transaction = db.transaction(names, "readwrite");
            const done = complete(transaction);
            try {
                for (const {rows, ...schema} of stores) {
                    const target = transaction.objectStore(schema.name);
                    // Property order in the archive is immaterial.
                    const {name, keyPath, autoIncrement, indexes} = schema;
                    const expected = {
                        name, keyPath, autoIncrement,
                        indexes: indexes.map(({name, keyPath, unique, multiEntry}) =>
                            ({name, keyPath, unique, multiEntry}))
                    };
                    if (JSON.stringify(describe(target)) !== JSON.stringify(expected)) {
                        throw new Error("Different object store schema");
                    }
                    writeRows(target, rows);
                }
            } catch (_) {
                transaction.abort();
            }
            await done;
        } finally {
            db.close();
        }
    }

    window.legadoIndexedDbTransfer = async function (origin, limit, snapshot) {
        const result = {databases: [], partial: false};
        if (location.origin !== origin || typeof indexedDB === "undefined" ||
            typeof indexedDB.databases !== "function") return {databases: [], partial: true};
        const databases = await indexedDB.databases();
        if (snapshot !== null) {
            const existing = new Set(databases.map(database => database.name));
            for (const database of snapshot) {
                try {
                    await restoreDatabase(database, existing.has(database.name));
                } catch (_) {
                    result.partial = true;
                }
            }
            return result;
        }
        for (const {name} of databases) {
            try {
                const db = await open(name);
                try {
                    const snapshot = await readDatabase(db, limit);
                    limit -= JSON.stringify(snapshot).length + 1;
                    if (limit < 0) {
                        result.partial = true;
                        break;
                    }
                    result.databases.push(snapshot);
                } finally {
                    db.close();
                }
            } catch (_) {
                result.partial = true;
            }
        }
        return result;
    };
})();
