package com.zooptype.ztype.engine

import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.inputmethodservice.InputMethodService
import android.text.InputType
import android.view.Gravity
import android.view.View
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.InputMethodManager
import android.widget.*
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import com.zooptype.ztype.haptics.HapticEngine
import com.zooptype.ztype.input.InputController
import com.zooptype.ztype.input.InputController.Action
import com.zooptype.ztype.input.InputSnapshot
import com.zooptype.ztype.input.Keyboard
import com.zooptype.ztype.input.LearningPolicy
import com.zooptype.ztype.persistence.UserDataRepository
import com.zooptype.ztype.sphere.Appearance
import com.zooptype.ztype.sphere.SphereView
import com.zooptype.ztype.trie.HybridTrie

class ZTypeIMEService : InputMethodService() {
    private lateinit var controller: InputController
    private lateinit var trie: HybridTrie
    private lateinit var repo: UserDataRepository
    private lateinit var haptics: HapticEngine
    private lateinit var sphere: SphereView
    private lateinit var style: Appearance
    private lateinit var shade: View
    private lateinit var panel: LinearLayout
    private lateinit var bar: LinearLayout
    private lateinit var keys: LinearLayout
    private lateinit var footer: LinearLayout
    private lateinit var status: TextView
    private lateinit var choices: LinearLayout
    private data class Controls(val keyboard: Keyboard, val literal: Boolean, val symbols: Boolean, val uppercase: Boolean)
    private var controls: Controls? = null
    private var literal = false
    private var symbols = false
    private var uppercase = false
    private var editorInfo: EditorInfo? = null
    private var learningGeneration = 0L
    private var privateField = false
    private val preferenceListener = android.content.SharedPreferences.OnSharedPreferenceChangeListener { _, key ->
        if (key == "adaptive_learning" || key == UserDataRepository.KEY_GENERATION) {
            if (key == UserDataRepository.KEY_GENERATION) controller.eraseLearning()
            configureLearning()
            publish()
        }
    }

    private fun configureLearning() {
        privateField = LearningPolicy.isPrivate(editorInfo?.inputType ?: 0, editorInfo?.imeOptions ?: 0)
        learningGeneration = repo.learningGeneration()
        trie.clearLearning()
        if (repo.getAdaptiveLearning() && !privateField) {
            trie.importUserData(repo.loadWordFrequencies())
            trie.importBigramData(repo.loadBigramData())
        }
        controller.setLearning(repo.getAdaptiveLearning(), privateField)
    }

    private fun persistLearning() {
        if (repo.getAdaptiveLearning() && !privateField && learningGeneration == repo.learningGeneration()) {
            repo.saveWordFrequencies(trie.exportUserData())
            repo.saveBigramData(trie.exportBigramData())
        }
    }

    override fun onCreate() {
        super.onCreate()
        repo = UserDataRepository(this)
        trie = HybridTrie().also { it.loadDefaultDictionary(this) }
        haptics = HapticEngine(this)
        controller = InputController(trie, object : InputController.Editor {
            override fun compose(text: String) = currentInputConnection?.setComposingText(text, 1) ?: false
            override fun commit(text: String) = currentInputConnection?.commitText(text, 1) ?: false
            override fun finish() { currentInputConnection?.finishComposingText() }
            override fun deletePrevious() {
                val ic = currentInputConnection ?: return
                if (!ic.getSelectedText(0).isNullOrEmpty()) { ic.commitText("", 1); return }
                val before = ic.getTextBeforeCursor(4096, 0)?.toString() ?: return
                if (before.isEmpty()) return
                val iterator = android.icu.text.BreakIterator.getCharacterInstance()
                iterator.setText(before)
                val start = iterator.preceding(before.length)
                if (start >= 0) ic.deleteSurroundingText(before.length - start, 0)
            }
            override fun enter() {
                val info = editorInfo
                val action = (info?.imeOptions ?: 0) and EditorInfo.IME_MASK_ACTION
                val noAction = ((info?.imeOptions ?: 0) and EditorInfo.IME_FLAG_NO_ENTER_ACTION) != 0
                if (!noAction && action != EditorInfo.IME_ACTION_NONE && action != EditorInfo.IME_ACTION_UNSPECIFIED) {
                    currentInputConnection?.performEditorAction(action)
                } else currentInputConnection?.commitText("\n", 1)
            }
        })
        repo.preferences.registerOnSharedPreferenceChangeListener(preferenceListener)
    }

    override fun onEvaluateFullscreenMode() = false

    override fun onCreateInputView(): View {
        window.window?.setBackgroundDrawableResource(android.R.color.transparent)
        // Fill the available IME frame with a dismissible scrim. Only the panel
        // counts towards host resizing (see onComputeInsets).
        val root = object : LinearLayout(this) {
            override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
                val height = MeasureSpec.getSize(heightMeasureSpec)
                super.onMeasure(widthMeasureSpec, MeasureSpec.makeMeasureSpec(height, MeasureSpec.EXACTLY))
            }
        }.apply { orientation = LinearLayout.VERTICAL }
        shade = View(this).apply {
            contentDescription = "Dismiss keyboard"
            setBackgroundColor(Color.BLACK)
            setOnClickListener { requestHideSelf(0) }
        }
        root.addView(shade, LinearLayout.LayoutParams(-1, 0, 1f))
        panel = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        root.addView(panel, LinearLayout.LayoutParams(-1, -2))
        ViewCompat.setOnApplyWindowInsetsListener(root) { _, insets ->
            val nav = insets.getInsetsIgnoringVisibility(WindowInsetsCompat.Type.navigationBars())
            panel.setPadding(nav.left + dp(6), 0, nav.right + dp(6), nav.bottom + dp(4))
            insets
        }
        controls = null
        bar = LinearLayout(this)
        panel.addView(bar, -1, dp(48))
        sphere = SphereView(this, ::dispatch, { requestHideSelf(0) }, { showKeys(true) })
        panel.addView(sphere, -1, dp(350))
        keys = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        panel.addView(keys)
        footer = LinearLayout(this)
        panel.addView(footer, -1, dp(50))
        return root
    }

    override fun onComputeInsets(outInsets: Insets) {
        super.onComputeInsets(outInsets)
        if (::panel.isInitialized && panel.isShown) {
            val position = IntArray(2)
            panel.getLocationInWindow(position)
            outInsets.contentTopInsets = position[1]
            outInsets.visibleTopInsets = position[1]
            outInsets.touchableInsets = Insets.TOUCHABLE_INSETS_FRAME
        }
    }

    private fun LinearLayout.key(label: String, description: String = label, weight: Float = 1f,
                                 accent: Boolean = false, run: () -> Unit) {
        val palette = style.palette
        val button = TextView(this@ZTypeIMEService).apply {
            text = label
            contentDescription = description
            textSize = if (label.length == 1) 19f else 14f
            gravity = Gravity.CENTER
            setSingleLine()
            setTextColor(if (accent) palette.background else Color.WHITE)
            background = GradientDrawable().apply {
                setColor(if (accent) palette.accent else palette.panel)
                cornerRadius = dp(12).toFloat()
            }
            setOnClickListener { run() }
        }
        addView(button, LinearLayout.LayoutParams(0, -1, weight).apply { setMargins(dp(2), dp(3), dp(2), dp(3)) })
    }

    private fun showKeys(enabled: Boolean) {
        literal = enabled
        symbols = false
        publish()
    }

    private fun renderKeys() {
        keys.removeAllViews()
        keys.visibility = if (literal) View.VISIBLE else View.GONE
        sphere.visibility = if (literal) View.GONE else View.VISIBLE
        if (!literal) return
        choices = LinearLayout(this)
        keys.addView(choices, -1, dp(46))
        val rows = if (symbols) listOf("1234567890", ".,!?@#'\"-", ":;/()_+=") else listOf("qwertyuiop", "asdfghjkl", "zxcvbnm")
        rows.forEach { chars ->
            val row = LinearLayout(this)
            chars.forEach { c ->
                val text = if (uppercase && !symbols) c.uppercase() else c.toString()
                row.key(text) { dispatch(Action.Text(text)) }
            }
            keys.addView(row, -1, dp(48))
        }
    }

    private fun dispatch(action: Action, token: Long = controller.snapshot().revision) {
        val connection = currentInputConnection ?: return
        connection.beginBatchEdit()
        try {
            if (!controller.dispatch(action, token)) return
            if (action is Action.Accept || action is Action.Phrase) haptics.onWordCommitted() else haptics.onNodeSelected()
            if (action is Action.Accept || action is Action.Concept || action == Action.Commit ||
                action == Action.Space || action == Action.Enter) persistLearning()
            if (action is Action.Switch || action == Action.Clear) {
                uppercase = false
                literal = false
            }
            publish()
        } finally { connection.endBatchEdit() }
    }

    private fun publish() {
        if (!::sphere.isInitialized || !::style.isInitialized) return
        val s = controller.snapshot()
        sphere.show(s, style, uppercase)
        if (!s.active) return
        val config = Controls(s.keyboard, literal, symbols, uppercase)
        if (controls != config) {
            renderControls(s)
            controls = config
        }
        status.text = when {
            s.sensitive -> "Private input"
            s.prefix.isNotEmpty() -> s.prefix.takeLast(24)
            literal -> "Exact input"
            s.keyboard.keys.isEmpty() -> "Tap a phrase"
            else -> "Flick to spin · Tap a key"
        }
        if (literal) {
            choices.removeAllViews()
            s.predictions.forEach { word ->
                choices.key(word, "Accept $word") { dispatch(Action.Accept(word), s.revision) }
            }
            s.concepts.forEach { choice ->
                choices.key(choice.text, "Append ${choice.text}") { dispatch(Action.Concept(choice.key), s.revision) }
            }
        }
    }

    private fun renderControls(s: InputSnapshot) {
        bar.removeAllViews()
        if (literal) {
            bar.key(if (symbols) "abc" else "123", "123 / abc") { symbols = !symbols; publish() }
            bar.key("Clear") { dispatch(Action.Clear) }
        } else {
            val name = when (s.keyboard) {
                Keyboard.BODY -> "Body"
                Keyboard.CUSTOM -> "Phrases"
                else -> s.keyboard.label
            }
            bar.key("◉  $name", "Keyboards", 2.4f) { sphere.toggleWheel() }
        }
        status = TextView(this).apply {
            gravity = Gravity.CENTER
            textSize = 13f
            setTextColor(style.palette.accent)
        }
        bar.addView(status, LinearLayout.LayoutParams(0, -1, 3.6f))
        bar.key(if (literal) "Sphere" else "Keys", "Toggle keys", 1.4f) { showKeys(!literal) }
        bar.key("⌨", "Keyboard") { getSystemService(InputMethodManager::class.java).showInputMethodPicker() }
        renderKeys()
        footer.removeAllViews()
        footer.key("⇧", "Shift", accent = uppercase) { uppercase = !uppercase; publish() }
        footer.key("⌫", "Undo") { dispatch(Action.Undo) }
        footer.key("Space", weight = 1.8f, accent = true) { dispatch(Action.Space) }
        footer.key("Keep", weight = 1.2f) { dispatch(Action.Commit) }
        footer.key("↵", "Enter") { dispatch(Action.Enter) }
        footer.key("⌄", "Hide") { requestHideSelf(0) }
    }

    override fun onStartInput(info: EditorInfo?, restarting: Boolean) {
        super.onStartInput(info, restarting)
        editorInfo = info
    }

    override fun onStartInputView(info: EditorInfo?, restarting: Boolean) {
        super.onStartInputView(info, restarting)
        editorInfo = info
        configureLearning()
        val prefs = repo.preferences
        val type = (info?.inputType ?: 0) and InputType.TYPE_MASK_CLASS
        val initial = when (type) {
            InputType.TYPE_CLASS_NUMBER, InputType.TYPE_CLASS_PHONE -> Keyboard.NUMBERS
            else -> Keyboard.named(prefs.getString("keyboard", null))
        }
        controller.start(initial, prefs.getString("phrases", null) ?: Keyboard.DEFAULT_PHRASES)
        literal = false
        uppercase = false
        symbols = false
        haptics.isEnabled = repo.getHapticsEnabled()
        haptics.intensity = repo.getHapticIntensity()
        controls = null
        style = Appearance(prefs)
        panel.setBackgroundColor(style.palette.background)
        val screen = resources.configuration.screenHeightDp
        sphere.layoutParams = LinearLayout.LayoutParams(-1, dp(minOf(style.size, (screen * 0.78f).toInt() - 110).coerceAtLeast(150)))
        shade.animate().cancel()
        shade.alpha = if (style.reduced) style.dim else 0f
        shade.animate().alpha(style.dim).setDuration(if (style.reduced) 0 else 180).start()
        publish()
    }

    override fun onUpdateSelection(oldSelStart: Int, oldSelEnd: Int, newSelStart: Int, newSelEnd: Int, candidatesStart: Int, candidatesEnd: Int) {
        super.onUpdateSelection(oldSelStart, oldSelEnd, newSelStart, newSelEnd, candidatesStart, candidatesEnd)
        if (controller.snapshot().prefix.isNotEmpty() && (newSelStart != newSelEnd || (newSelEnd != candidatesEnd && (candidatesEnd >= 0 || oldSelEnd != newSelEnd)))) {
            controller.cursorMoved(); publish()
        }
    }

    override fun onFinishInputView(finishingInput: Boolean) {
        controller.stop(); publish()
        super.onFinishInputView(finishingInput)
    }

    override fun onFinishInput() { controller.stop(); publish(); super.onFinishInput() }
    override fun onDestroy() { repo.preferences.unregisterOnSharedPreferenceChangeListener(preferenceListener); haptics.release(); super.onDestroy() }
    private fun dp(value: Int) = (value * resources.displayMetrics.density).toInt()
}
