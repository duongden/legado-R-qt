package io.legado.app.utils

import androidx.test.ext.junit.runners.AndroidJUnit4
import io.legado.app.lib.icu4j.CharsetDetector
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import java.nio.charset.Charset

@RunWith(AndroidJUnit4::class)
class EncodingDetectAndroidTest {
    @Test fun packagedDetectorLinksAndDecodesSingleByteArabic() {
        val text = "هذا نص باللغة العربية لاختبار قراءة الملفات وتحديد ترميز الحروف. ".repeat(12)
        val charset = "ISO-8859-6"
        val matches = CharsetDetector().setText(text.toByteArray(Charset.forName(charset))).detectAll()
        val arabic = requireNotNull(matches.firstOrNull { it.name == charset })
        assertEquals(text, arabic.getString(-1))
        assertEquals("UTF-8", EncodingDetect.getEncode(text.toByteArray(Charsets.UTF_8)))
    }
}
