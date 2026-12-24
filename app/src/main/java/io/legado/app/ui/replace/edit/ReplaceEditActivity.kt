package io.legado.app.ui.replace.edit

import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.view.Menu
import android.view.MenuItem
import android.text.InputFilter
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.annotation.RequiresApi
import androidx.appcompat.app.AlertDialog
import androidx.lifecycle.lifecycleScope
import io.legado.app.R
import io.legado.app.base.VMBaseActivity
import io.legado.app.data.appDb
import io.legado.app.data.entities.ReplaceRule
import io.legado.app.databinding.ActivityReplaceEditBinding
import io.legado.app.lib.dialogs.SelectItem
import io.legado.app.help.book.BookHelp
import io.legado.app.ui.code.CodeEditActivity
import io.legado.app.ui.widget.keyboard.KeyboardToolPop
import io.legado.app.utils.GSON
import io.legado.app.utils.imeHeight
import io.legado.app.utils.sendToClip
import io.legado.app.utils.setOnApplyWindowInsetsListenerCompat
import io.legado.app.utils.showHelp
import io.legado.app.utils.toastOnUi
import io.legado.app.utils.viewbindingdelegate.viewBinding
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.regex.Pattern

/**
 * 编辑替换规则
 */
class ReplaceEditActivity :
    VMBaseActivity<ActivityReplaceEditBinding, ReplaceEditViewModel>(),
    KeyboardToolPop.CallBack {

    companion object {

        fun startIntent(
            context: Context,
            id: Long = -1,
            pattern: String? = null,
            isRegex: Boolean = false,
            scope: String? = null,
            bookUrl: String? = null
        ): Intent {
            val intent = Intent(context, ReplaceEditActivity::class.java)
            intent.putExtra("id", id)
            intent.putExtra("pattern", pattern)
            intent.putExtra("isRegex", isRegex)
            intent.putExtra("scope", scope)
            intent.putExtra("bookUrl", bookUrl)
            return intent
        }

    }

    override val binding by viewBinding(ActivityReplaceEditBinding::inflate)
    override val viewModel by viewModels<ReplaceEditViewModel>()

    private val softKeyboardTool by lazy {
        KeyboardToolPop(this, lifecycleScope, binding.root, this)
    }

    override fun onActivityCreated(savedInstanceState: Bundle?) {
        softKeyboardTool.attachToWindow(window)
        initView()
        viewModel.initData(intent) {
            upReplaceView(it)
        }
    }

    override fun onCompatCreateOptionsMenu(menu: Menu): Boolean {
        menuInflater.inflate(R.menu.replace_edit, menu)
        menu.findItem(R.id.menu_preview_chapters)?.isVisible = intent.hasExtra("bookUrl") &&
            intent.getStringExtra("bookUrl") != null
        return super.onCompatCreateOptionsMenu(menu)
    }

    private val textEditLauncher = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        if (result.resultCode == RESULT_OK) {
            val view = window.decorView.findFocus()
            if (view is EditText) {
                result.data?.getStringExtra("text")?.let {
                    view.setText(it)
                }
                result.data?.getIntExtra("cursorPosition", -1)?.takeIf { it in 0 ..< view.text.length }?.let {
                    view.setSelection(it)
                }
            } else {
                toastOnUi(R.string.focus_lost_on_textbox)
            }
        }
    }
    private fun onFullEditClicked() {
        val view = window.decorView.findFocus()
        if (view is EditText) {
            val hint = findParentTextInputLayout(view)?.hint?.toString()
            val currentText = view.text.toString()
            val intent = Intent(this, CodeEditActivity::class.java).apply {
                putExtra("text", currentText)
                putExtra("title", hint)
                putExtra("cursorPosition", view.selectionStart)
            }
            textEditLauncher.launch(intent)
        }
        else {
            toastOnUi(R.string.please_focus_cursor_on_textbox)
        }
    }

    override fun onCompatOptionsItemSelected(item: MenuItem): Boolean {
        when (item.itemId) {
            R.id.menu_fullscreen_edit -> onFullEditClicked()
            R.id.menu_preview_replace -> previewReplacement()
            R.id.menu_preview_chapters -> previewChapters()
            R.id.menu_revert_replace -> viewModel.originalDraft()?.let(::upReplaceView)
            R.id.menu_save -> viewModel.save(getReplaceRule()) { change ->
                setResult(RESULT_OK, change.result())
                finish()
            }

            R.id.menu_copy_rule -> sendToClip(GSON.toJson(getReplaceRule()))
            R.id.menu_paste_rule -> viewModel.pasteRule {
                upReplaceView(it)
            }
        }
        return true
    }

    private fun previewChapters() {
        val bookUrl = intent.getStringExtra("bookUrl") ?: return
        val draft = getReplaceRule()
        if (draft.pattern.isEmpty() || draft.pattern.length > 256 || draft.replacement.length > 256) {
            toastOnUi(R.string.reader_rule_test_limits)
            return
        }
        if (draft.isRegex && draft.replacement.startsWith("@js:")) {
            toastOnUi(R.string.reader_rule_test_js)
            return
        }
        lifecycleScope.launch {
            val excerpts = withContext(Dispatchers.IO) {
                val book = appDb.bookDao.getBook(bookUrl) ?: return@withContext emptyList()
                val chapters = appDb.bookChapterDao.getChapterList(
                    bookUrl, (book.durChapterIndex - 2).coerceAtLeast(0), book.durChapterIndex + 2
                )
                chapters.filterNot { it.isVolume }.mapNotNull { chapter ->
                    ensureActive()
                    val input = if (draft.scopeContent) BookHelp.getContent(book, chapter)?.take(4000)
                    else chapter.title.takeIf { draft.scopeTitle }
                    input?.let { Triple(chapter.title, it, runCatching { applyDraft(draft, it) }.getOrNull()) }
                }
            }
            val message = if (excerpts.isEmpty()) getString(R.string.reader_rule_preview_no_chapters)
            else excerpts.joinToString("\n\n") { (title, input, output) ->
                if (output == null) "$title\n${getString(R.string.reader_rule_test_timeout)}"
                else if (input == output) "$title\n${getString(R.string.reader_rule_preview_unchanged)}"
                else {
                    val firstChange = input.commonPrefixWith(output).length
                    val start = (firstChange - 24).coerceAtLeast(0)
                    "$title\n− ${input.drop(start).take(160)}\n+ ${output.drop(start).take(160)}"
                }
            }
            AlertDialog.Builder(this@ReplaceEditActivity)
                .setTitle(R.string.reader_rule_preview_chapters)
                .setMessage(message)
                .setPositiveButton(R.string.close, null)
                .show()
        }
    }

    private fun applyDraft(draft: ReplaceRule, input: String): String {
        if (!draft.isRegex) return input.replace(draft.pattern, draft.replacement)
        val deadline = System.nanoTime() + 350_000_000L
        val matcher = Pattern.compile(draft.pattern).matcher(PreviewInput(input, deadline))
        val result = StringBuffer()
        while (matcher.find()) {
            matcher.appendReplacement(result, draft.replacement)
            if (result.length > 32_000) return result.take(32_001).toString()
        }
        matcher.appendTail(result)
        return result.toString()
    }

    private fun previewReplacement() {
        val sample = EditText(this).apply {
            hint = getString(R.string.reader_rule_test_input)
            minLines = 3
            filters = arrayOf(InputFilter.LengthFilter(4000))
        }
        val after = TextView(this).apply { setTextIsSelectable(true) }
        val form = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            val space = (16 * resources.displayMetrics.density).toInt()
            setPadding(space, space, space, space)
            addView(sample)
            addView(after)
        }
        val dialog = AlertDialog.Builder(this)
            .setTitle(R.string.reader_rule_test)
            .setView(ScrollView(this).apply { addView(form) })
            .setNegativeButton(android.R.string.cancel, null)
            .setPositiveButton(R.string.reader_rule_test_run, null)
            .show()
        val button = dialog.getButton(AlertDialog.BUTTON_POSITIVE)
        button.setOnClickListener {
            val pattern = binding.etReplaceRule.text.toString()
            val replacement = binding.etReplaceTo.text.toString()
            val regex = binding.cbUseRegex.isChecked
            if (regex && replacement.startsWith("@js:")) {
                after.setText(R.string.reader_rule_test_js)
                return@setOnClickListener
            }
            if (pattern.isEmpty() || pattern.length > 256 || replacement.length > 256) {
                after.setText(R.string.reader_rule_test_limits)
                return@setOnClickListener
            }
            val input = sample.text.toString()
            val draft = ReplaceRule(pattern = pattern, replacement = replacement, isRegex = regex)
            button.isEnabled = false
            lifecycleScope.launch {
                val result = withContext(Dispatchers.Default) {
                    runCatching { applyDraft(draft, input) }
                }
                if (!dialog.isShowing) return@launch
                after.text = result.fold(
                    {
                        (if (it.length > 32_000) getString(R.string.reader_rule_test_truncated)
                        else getString(R.string.reader_rule_test_size, input.length, it.length)) + "\n" +
                            getString(R.string.reader_rule_test_after, it.take(32_000))
                    },
                    {
                        if (it is PreviewDeadline) getString(R.string.reader_rule_test_timeout)
                        else getString(R.string.reader_rule_test_error, it.localizedMessage.orEmpty())
                    }
                )
                button.isEnabled = true
            }
        }
    }

    private class PreviewDeadline : RuntimeException()

    private class PreviewInput(private val value: String, private val deadline: Long) : CharSequence {
        override val length: Int get() = value.length
        override fun get(index: Int): Char {
            if (System.nanoTime() - deadline >= 0) throw PreviewDeadline()
            return value[index]
        }
        override fun subSequence(startIndex: Int, endIndex: Int): CharSequence =
            PreviewInput(value.substring(startIndex, endIndex), deadline)

        override fun toString(): String = value
    }

    override fun onDestroy() {
        super.onDestroy()
        softKeyboardTool.dismiss()
    }

    private fun initView() {
        binding.ivHelp.setOnClickListener {
            showHelp("regexHelp")
        }
        binding.root.setOnApplyWindowInsetsListenerCompat { _, windowInsets ->
            softKeyboardTool.initialPadding = windowInsets.imeHeight
            windowInsets
        }
    }

    private fun upReplaceView(replaceRule: ReplaceRule) = binding.run {
        etName.setText(replaceRule.name)
        etGroup.setText(replaceRule.group)
        etReplaceRule.setText(replaceRule.pattern)
        cbUseRegex.isChecked = replaceRule.isRegex
        etReplaceTo.setText(replaceRule.replacement)
        cbScopeTitle.isChecked = replaceRule.scopeTitle
        cbScopeContent.isChecked = replaceRule.scopeContent
        etScope.setText(replaceRule.scope)
        etExcludeScope.setText(replaceRule.excludeScope)
        etTimeout.setText(replaceRule.timeoutMillisecond.toString())
    }

    private fun getReplaceRule(): ReplaceRule = binding.run {
        val replaceRule: ReplaceRule = viewModel.replaceRule?.copy() ?: ReplaceRule()
        replaceRule.name = etName.text.toString()
        replaceRule.group = etGroup.text.toString()
        replaceRule.pattern = etReplaceRule.text.toString()
        replaceRule.isRegex = cbUseRegex.isChecked
        replaceRule.replacement = etReplaceTo.text.toString()
        replaceRule.scopeTitle = cbScopeTitle.isChecked
        replaceRule.scopeContent = cbScopeContent.isChecked
        replaceRule.scope = etScope.text.toString()
        replaceRule.excludeScope = etExcludeScope.text.toString()
        replaceRule.timeoutMillisecond = etTimeout.text.toString().toLongOrNull() ?: 3000L
        return replaceRule
    }

    override fun helpActions(): List<SelectItem<String>> {
        return arrayListOf(
            SelectItem("正则教程", "regexHelp")
        )
    }

    override fun onHelpActionSelect(action: String) {
        when (action) {
            "regexHelp" -> showHelp("regexHelp")
        }
    }

    override fun sendText(text: String) {
        if (text.isEmpty()) return
        val view = window?.decorView?.findFocus()
        if (view is EditText) {
            var start = view.selectionStart
            var end = view.selectionEnd
            if (start > end) {
                val temp = start
                start = end
                end = temp
            }
            //获取EditText的文字
            val edit = view.editableText
            if (start < 0 || start >= edit.length) {
                edit.append(text)
            } else {
                //光标所在位置插入文字
                edit.replace(start, end, text)
            }
        }
    }

    @RequiresApi(Build.VERSION_CODES.M)
    override fun onUndoClicked() {
        val editText = window.decorView.findFocus()
        if (editText is EditText) {
            editText.onTextContextMenuItem(android.R.id.undo)
        }
    }

    @RequiresApi(Build.VERSION_CODES.M)
    override fun onRedoClicked() {
        val editText = window.decorView.findFocus()
        if (editText is EditText) {
            editText.onTextContextMenuItem(android.R.id.redo)
        }
    }

}
