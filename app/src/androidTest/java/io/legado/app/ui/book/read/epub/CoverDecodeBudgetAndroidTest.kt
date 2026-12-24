package io.legado.app.ui.book.read.epub

import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.drawable.BitmapDrawable
import android.os.SystemClock
import android.widget.FrameLayout
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import io.legado.app.ui.widget.image.CoverImageView
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File

@RunWith(AndroidJUnit4::class)
class CoverDecodeBudgetAndroidTest {
    @Test fun aLargeCoverUsesTheImageViewsDisplayBudget() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val file = File.createTempFile("cover-size-", ".png", context.cacheDir)
        val original = Bitmap.createBitmap(1800, 2400, Bitmap.Config.ARGB_8888)
        val originalBytes = original.allocationByteCount
        try {
            original.eraseColor(Color.MAGENTA)
            file.outputStream().use { assertTrue(original.compress(Bitmap.CompressFormat.PNG, 100, it)) }
            original.recycle()
            ActivityScenario.launch(EpubDirectWebResourceTestActivity::class.java).use { scenario ->
                lateinit var cover: CoverImageView
                scenario.onActivity { activity ->
                    cover = CoverImageView(activity)
                    activity.setContentView(FrameLayout(activity).apply {
                        addView(cover, FrameLayout.LayoutParams(120, 160))
                    })
                    cover.load(path = file.path, preferThumb = false, forcePath = true)
                }
                val deadline = SystemClock.uptimeMillis() + 8_000
                var sample: Triple<Int, Int, Int>? = null
                while (SystemClock.uptimeMillis() < deadline && sample == null) {
                    scenario.onActivity {
                        val image = (cover.drawable as? BitmapDrawable)?.bitmap ?: return@onActivity
                        if (image.getPixel(image.width / 2, image.height / 2) == Color.MAGENTA) {
                            sample = Triple(image.width, image.height, image.allocationByteCount)
                        }
                    }
                    if (sample == null) SystemClock.sleep(50)
                }
                val (width, height, bytes) = checkNotNull(sample) { "Fixture cover was not displayed" }
                println("cover fixture originalBytes=$originalBytes displayedWidth=$width displayedHeight=$height displayedBytes=$bytes")
                assertTrue("cover retained the full-size bitmap: $width×$height, $bytes bytes",
                    width <= 240 && height <= 320 && bytes < originalBytes / 4)
            }
        } finally {
            if (!original.isRecycled) original.recycle()
            file.delete()
        }
    }
}
