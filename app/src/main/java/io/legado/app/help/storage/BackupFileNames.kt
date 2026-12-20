package io.legado.app.help.storage

/** Restore accepts legacy archives too, but never directories or sidecar manifests. */
internal object BackupFileNames {
    fun isArchive(name: String, isDir: Boolean): Boolean =
        !isDir && name.startsWith("backup") && name.endsWith(".zip", ignoreCase = true)
}
