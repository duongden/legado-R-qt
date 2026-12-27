package io.legado.app.ui.main.explore

import io.legado.app.ui.book.BookBrowseTitleSize
import io.legado.app.ui.book.BookBrowseTypography
import io.legado.app.ui.book.BookBrowseTitle
import android.app.Application
import android.content.res.Configuration
import android.util.TypedValue
import android.view.ContextThemeWrapper
import android.view.View
import android.widget.FrameLayout
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import io.legado.app.R
import io.legado.app.constant.PreferKey
import io.legado.app.data.entities.SearchBook
import io.legado.app.databinding.ItemSearchWaterfallBinding
import io.legado.app.lib.theme.appearance.AppAppearance
import io.legado.app.lib.theme.secondaryTextColor
import io.legado.app.lib.theme.titleTextColor
import io.legado.app.ui.book.explore.ExploreShowBookCallback
import io.legado.app.ui.book.explore.ExploreShowWaterfallAdapter
import io.legado.app.utils.UiLanguagePolicy
import io.legado.app.utils.putPrefString
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import splitties.init.injectAsAppCtx

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w320dp-h600dp-mdpi", application = Application::class, manifest = Config.NONE)
class DiscoveryBookTypographyTest {

    @Test
    @GraphicsMode(GraphicsMode.Mode.NATIVE)
    fun waterfallUsesTwoTitleLinesAndThreeDescriptionLinesAtLargeFontScale() {
        val app = RuntimeEnvironment.getApplication()
        app.injectAsAppCtx()
        val configuration = Configuration(app.resources.configuration).apply { fontScale = 1.8f }
        val context = ContextThemeWrapper(app.createConfigurationContext(configuration), R.style.AppTheme_Light)
        val adapter = ExploreShowWaterfallAdapter(context, callback)
        context.putPrefString(PreferKey.language, "vi")
        for (style in AppAppearance.Style.entries) {
            context.putPrefString(PreferKey.appAppearanceStyle, style.key)
            val binding = adapter.onCreateViewHolder(FrameLayout(context), 0).binding as ItemSearchWaterfallBinding
            binding.tvName.text = "Chuyện dài về những ngày còn ở bên bờ hồ".repeat(6)
            binding.tvIntroduce.text = "Một đoạn giới thiệu dài với nhiều dòng văn bản. ".repeat(20)
            binding.root.measure(
                View.MeasureSpec.makeMeasureSpec(144, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED)
            )

            val titleSize = TypedValue.applyDimension(
                TypedValue.COMPLEX_UNIT_SP,
                BookBrowseTitleSize.Grid.sizeSp,
                context.resources.displayMetrics
            )
            assertEquals(titleSize, binding.tvName.textSize, 0.1f)
            assertEquals(0f, binding.tvName.letterSpacing, 0f)
            assertEquals(0f, binding.tvIntroduce.letterSpacing, 0f)
            assertEquals(context.titleTextColor, binding.tvName.currentTextColor)
            assertEquals(context.secondaryTextColor, binding.tvIntroduce.currentTextColor)
            assertTrue(binding.ivCover.measuredWidth > 0)
            assertEquals(binding.ivCover.measuredWidth * 4f / 3f, binding.ivCover.measuredHeight.toFloat(), 1f)
            assertEquals(2, binding.tvName.lineCount)
            assertEquals(3, binding.tvIntroduce.lineCount)
        }
    }

    @Test
    fun recycledWaterfallRowHidesMissingMetadataAndDescription() {
        val app = RuntimeEnvironment.getApplication()
        app.injectAsAppCtx()
        val context = ContextThemeWrapper(app, R.style.AppTheme_Light)
        val adapter = ExploreShowWaterfallAdapter(context, callback)
        val holder = adapter.onCreateViewHolder(FrameLayout(context), 0)
        val binding = holder.binding as ItemSearchWaterfallBinding

        adapter.convert(
            holder,
            binding,
            SearchBook(name = "Tên truyện", author = "Tác giả", latestChapterTitle = "Chương một", intro = "Giới thiệu"),
            mutableListOf()
        )
        assertEquals(View.VISIBLE, binding.tvAuthor.visibility)
        assertEquals(View.VISIBLE, binding.tvLasted.visibility)
        assertEquals(View.VISIBLE, binding.tvIntroduce.visibility)

        adapter.convert(holder, binding, SearchBook(name = "Truyện khác", author = "  "), mutableListOf())
        assertEquals(View.GONE, binding.tvAuthor.visibility)
        assertEquals(View.GONE, binding.tvLasted.visibility)
        assertEquals(View.GONE, binding.tvIntroduce.visibility)
        assertTrue(binding.tvIntroduce.text.isNullOrEmpty())
    }

    @Test
    fun rankedRowKeepsSpaceForTitleAndMetadataAtDoubleFontScale() {
        assertEquals(76.dp, BookBrowseTypography.rankedRowHeight(Density(1f, 1f)))
        val largeFontScale = Density(1f, 2f)
        val height = BookBrowseTypography.rankedRowHeight(largeFontScale)
        assertTrue(height > 76.dp)
    }

    @Test
    fun onlyVietnameseAndEnglishRequestZeroLetterSpacing() {
        assertTrue(UiLanguagePolicy.usesZeroLetterSpacing("vi"))
        assertTrue(UiLanguagePolicy.usesZeroLetterSpacing("en"))
        for (language in listOf("zh", "tw", "ja", "ko", "")) {
            assertFalse(UiLanguagePolicy.usesZeroLetterSpacing(language))
        }
    }

    private val callback = object : ExploreShowBookCallback {
        override fun isInBookshelf(book: SearchBook): Boolean = false
        override fun showBookInfo(book: SearchBook) = Unit
    }
}
