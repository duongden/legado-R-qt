package io.legado.app.ui.book.read.epub

import android.content.res.Resources
import android.graphics.Rect
import android.graphics.drawable.ColorDrawable
import android.graphics.drawable.Drawable
import android.graphics.drawable.LayerDrawable
import io.legado.app.model.localBook.epubcore.direct.EpubDirectChapter
import io.legado.app.model.localBook.epubcore.direct.EpubDirectLayoutMode
import io.legado.app.model.localBook.epubcore.layout.EpubCoreLayoutConfig

/** Keeps the reader theme below ordinary body text without restyling publisher pages. */
internal object EpubReaderBackgroundPolicy {

    fun surfaceDrawable(
        resources: Resources,
        chapter: EpubDirectChapter?,
        config: EpubCoreLayoutConfig
    ): Drawable {
        val base = ColorDrawable(config.backgroundColor)
        val wallpaper = config.readerWallpaper ?: return base
        if (!shouldUseReaderBackground(chapter, config)) return base
        val image = wallpaper.drawableState.newDrawable(resources).mutate().apply {
            alpha = wallpaper.alpha
        }
        return object : LayerDrawable(arrayOf(base, image)) {
            override fun getPadding(padding: Rect): Boolean {
                // Nine-patch content insets belong to the image, not the WebView viewport.
                padding.setEmpty()
                return false
            }
        }
    }

    fun shouldUseReaderBackground(
        chapter: EpubDirectChapter?,
        config: EpubCoreLayoutConfig?
    ): Boolean {
        val activeChapter = chapter ?: return false
        return shouldUseReaderBackground(
            readerBackgroundImage = config?.readerBackgroundImage == true,
            layoutMode = activeChapter.layoutMode,
            fullPageArtwork = activeChapter.fullPageArtwork,
            implicitSinglePage = activeChapter.implicitSinglePage,
            duokanGallery = activeChapter.duokanGallery,
            publisherPageBackground = activeChapter.publisherPageBackground,
            readerTemplateActive = activeChapter.readerTemplate != null || config?.readerTemplate != null
        )
    }

    fun shouldUseReaderBackground(
        readerBackgroundImage: Boolean,
        layoutMode: EpubDirectLayoutMode,
        fullPageArtwork: Boolean,
        implicitSinglePage: Boolean,
        duokanGallery: Boolean,
        publisherPageBackground: Boolean,
        readerTemplateActive: Boolean = false
    ): Boolean {
        return !readerTemplateActive && readerBackgroundImage &&
            layoutMode == EpubDirectLayoutMode.REFLOWABLE &&
            !fullPageArtwork &&
            !implicitSinglePage &&
            !duokanGallery &&
            !publisherPageBackground
    }
}
