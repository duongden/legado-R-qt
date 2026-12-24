package io.legado.app.help.storage

import android.content.SharedPreferences
import android.util.Xml
import org.xmlpull.v1.XmlPullParser
import java.io.File

/** The same XML map format used by SharedPreferences in earlier backups. */
internal object BackupPreferences {
    fun write(file: File, values: Map<String, *>) {
        file.outputStream().buffered().use { stream ->
            val xml = Xml.newSerializer()
            xml.setOutput(stream, Charsets.UTF_8.name())
            xml.startDocument(Charsets.UTF_8.name(), true)
            xml.startTag(null, "map")
            for ((key, value) in values) {
                val tag = when (value) {
                    is String -> "string"
                    is Int -> "int"
                    is Long -> "long"
                    is Float -> "float"
                    is Boolean -> "boolean"
                    is Set<*> -> "set"
                    else -> continue
                }
                xml.startTag(null, tag).attribute(null, "name", key)
                when (value) {
                    is String -> xml.text(value)
                    is Set<*> -> value.filterIsInstance<String>().forEach {
                        xml.startTag(null, "string").text(it).endTag(null, "string")
                    }
                    else -> xml.attribute(null, "value", value.toString())
                }
                xml.endTag(null, tag)
            }
            xml.endTag(null, "map")
            xml.endDocument()
        }
    }

    fun read(file: File): Map<String, Any> {
        if (!file.isFile) return emptyMap()
        return file.inputStream().buffered().use { stream ->
            val xml = Xml.newPullParser()
            xml.setInput(stream, null)
            xml.nextTag()
            xml.require(XmlPullParser.START_TAG, null, "map")
            buildMap {
                while (xml.nextTag() == XmlPullParser.START_TAG) {
                    val type = xml.name
                    val key = xml.getAttributeValue(null, "name")
                    val value = xml.getAttributeValue(null, "value")
                    val parsed = when (type) {
                        "string" -> xml.nextText()
                        "set" -> buildSet {
                            while (xml.nextTag() == XmlPullParser.START_TAG) {
                                xml.require(XmlPullParser.START_TAG, null, "string")
                                add(xml.nextText())
                            }
                        }
                        else -> {
                            xml.nextTag()
                            when (type) {
                                "int" -> value?.toInt()
                                "long" -> value?.toLong()
                                "float" -> value?.toFloat()
                                "boolean" -> value?.toBooleanStrict()
                                else -> null
                            }
                        }
                    }
                    xml.require(XmlPullParser.END_TAG, null, type)
                    if (key != null && parsed != null) put(key, parsed)
                }
                xml.require(XmlPullParser.END_TAG, null, "map")
            }
        }
    }

    fun SharedPreferences.Editor.putValue(key: String, value: Any) {
        when (value) {
            is Int -> putInt(key, value)
            is Boolean -> putBoolean(key, value)
            is Long -> putLong(key, value)
            is Float -> putFloat(key, value)
            is String -> putString(key, value)
            is Set<*> -> putStringSet(key, value.filterIsInstance<String>().toSet())
        }
    }
}
