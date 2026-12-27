package io.legado.app.ui.book.read.epub

import android.app.Application
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.drawable.BitmapDrawable
import android.text.TextPaint
import io.legado.app.model.localBook.epubcore.direct.EpubDirectDocumentBuilder
import io.legado.app.model.localBook.epubcore.layout.EpubCoreLayoutConfig
import io.legado.app.model.localBook.epubcore.layout.EpubReaderWallpaper
import io.legado.app.utils.getMeanColor
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import kotlin.math.abs

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [28], application = Application::class, manifest = Config.NONE)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class EpubReaderWallpaperRenderTest {
    @Test
    fun brightWallpaperDoesNotOverflowItsFallbackColor() {
        val image = Bitmap.createBitmap(4, 4, Bitmap.Config.ARGB_8888)
        try {
            image.eraseColor(Color.WHITE)
            assertEquals(Color.WHITE, image.getMeanColor())
        } finally {
            image.recycle()
        }
    }

    @Test
    fun wallpaperOpacityComposesOverTheReadersBaseOnlyOnTextPages() {
        val resources = RuntimeEnvironment.getApplication().resources
        val image = Bitmap.createBitmap(8, 8, Bitmap.Config.ARGB_8888).apply {
            eraseColor(Color.RED)
        }
        val config = EpubCoreLayoutConfig(
            pageWidthPx = 8, pageHeightPx = 8, textPaint = TextPaint(),
            backgroundColor = Color.BLUE, readerBackgroundImage = true,
            readerWallpaper = EpubReaderWallpaper(
                "test-wallpaper", checkNotNull(BitmapDrawable(resources, image).constantState), 128
            )
        )
        val chapter = EpubDirectDocumentBuilder.build(
            chapterIndex = 0, href = "chapter.xhtml", title = "A chapter",
            sourceHtml = "<p>A paragraph.</p>", config = config, density = 1f
        )
        val output = Bitmap.createBitmap(8, 8, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(output)
        try {
            EpubReaderBackgroundPolicy.surfaceDrawable(resources, chapter, config).apply {
                setBounds(0, 0, 8, 8)
                draw(canvas)
            }
            val mixed = output.getPixel(4, 4)
            assertEquals(255, Color.alpha(mixed))
            assertEquals(0, Color.green(mixed))
            assertTrue(abs(Color.red(mixed) - 128) <= 1 && abs(Color.blue(mixed) - 127) <= 1)
            EpubReaderBackgroundPolicy.surfaceDrawable(
                resources, chapter.copy(publisherPageBackground = true), config
            ).apply {
                setBounds(0, 0, 8, 8)
                draw(canvas)
            }
            assertEquals(Color.BLUE, output.getPixel(4, 4))
        } finally {
            output.recycle()
            image.recycle()
        }
    }

    @Test
    fun framesWithTheSameBaseColorStillDistinguishImageAndOpacityChanges() {
        val resources = RuntimeEnvironment.getApplication().resources
        val image = Bitmap.createBitmap(1, 1, Bitmap.Config.ARGB_8888)
        try {
            val wallpaper = EpubReaderWallpaper(
                "asset:wallpaper-a", checkNotNull(BitmapDrawable(resources, image).constantState), 255
            )
            val config = EpubCoreLayoutConfig(
                pageWidthPx = 120, pageHeightPx = 240, textPaint = TextPaint(),
                backgroundColor = Color.BLUE, readerBackgroundImage = true, readerWallpaper = wallpaper
            )
            val original = EpubPageFrameTarget.layoutSignature(config, 120, 240)
            for (changed in listOf(wallpaper.copy(sourceRevision = "asset:wallpaper-b"), wallpaper.copy(alpha = 115))) {
                val updated = EpubPageFrameTarget.layoutSignature(config.copy(readerWallpaper = changed), 120, 240)
                assertNotEquals(original, updated)
            }
        } finally {
            image.recycle()
        }
    }
}
