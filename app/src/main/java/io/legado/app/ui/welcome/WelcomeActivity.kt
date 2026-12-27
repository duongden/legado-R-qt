package io.legado.app.ui.welcome

import android.content.Intent
import android.os.Bundle
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import io.legado.app.R
import io.legado.app.base.BaseActivity
import io.legado.app.constant.PreferKey
import io.legado.app.data.appDb
import io.legado.app.databinding.ActivityWelcomeBinding
import io.legado.app.help.config.ThemeConfig
import io.legado.app.ui.book.read.ReadBookActivity
import io.legado.app.ui.main.MainActivity
import io.legado.app.utils.fullScreen
import io.legado.app.utils.getPrefBoolean
import io.legado.app.utils.setStatusBarColorAuto
import io.legado.app.utils.startActivity
import io.legado.app.utils.viewbindingdelegate.viewBinding

open class WelcomeActivity : BaseActivity<ActivityWelcomeBinding>(imageBg = false) {

    override val binding by viewBinding(ActivityWelcomeBinding::inflate)

    override fun initTheme() {
        setTheme(R.style.AppTheme_Welcome)
        applyWindowBackgroundColor()
    }

    override fun onActivityCreated(savedInstanceState: Bundle?) {
        if (intent.flags and Intent.FLAG_ACTIVITY_BROUGHT_TO_FRONT != 0) {
            // 避免从桌面启动程序后，会重新实例化入口类的activity
            finish()
        } else {
            startMainActivity()
        }
    }

    override fun setupSystemBar() {
        fullScreen()
        setStatusBarColorAuto(ThemeConfig.getFallbackBackgroundColor(this), true, fullScreen)
        upNavigationBarColor()
    }

    private fun startMainActivity() {
        lifecycleScope.launch {
            val openLastBook = getPrefBoolean(PreferKey.defaultToRead) &&
                withContext(Dispatchers.IO) { appDb.bookDao.lastReadBook != null }
            startActivity<MainActivity>()
            if (openLastBook) startActivity<ReadBookActivity>()
            finish()
        }
    }

}

class Launcher1 : WelcomeActivity()
class Launcher2 : WelcomeActivity()
class Launcher3 : WelcomeActivity()
class Launcher4 : WelcomeActivity()
class Launcher5 : WelcomeActivity()
class Launcher6 : WelcomeActivity()
class Launcher7 : WelcomeActivity()
