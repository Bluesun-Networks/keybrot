package com.zooptype.ztype.engine

import android.graphics.Color
import android.inputmethodservice.InputMethodService
import android.os.Handler
import android.os.Looper
import android.view.View
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.InputMethodManager
import android.widget.*
import com.zooptype.ztype.debug.DebugOverlay
import com.zooptype.ztype.gesture.GestureProcessor
import com.zooptype.ztype.haptics.HapticEngine
import com.zooptype.ztype.input.LearningPolicy
import com.zooptype.ztype.input.InputController
import com.zooptype.ztype.input.InputController.Action
import com.zooptype.ztype.node.NodeLayoutEngine
import com.zooptype.ztype.persistence.UserDataRepository
import com.zooptype.ztype.physics.DivePhysics
import com.zooptype.ztype.theme.Theme
import com.zooptype.ztype.theme.ThemeEngine
import com.zooptype.ztype.trie.HybridTrie

/** Main-thread editor/controller; GL thread owns all physics, gestures and rendering. */
class ZTypeIMEService : InputMethodService() {
    private val main = Handler(Looper.getMainLooper())
    private lateinit var controller: InputController
    private lateinit var trie: HybridTrie
    private lateinit var repo: UserDataRepository
    private lateinit var glView: ZTypeGLSurfaceView
    private lateinit var renderer: ZTypeRenderer
    private lateinit var physics: DivePhysics
    private lateinit var gestures: GestureProcessor
    private lateinit var haptics: HapticEngine
    private lateinit var debug: DebugOverlay
    private lateinit var themes: ThemeEngine
    private lateinit var status: TextView
    private lateinit var candidates: LinearLayout
    private lateinit var keys: LinearLayout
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

    override fun onCreateInputView(): View {
        window?.window?.setBackgroundDrawableResource(android.R.color.transparent)
        physics = DivePhysics()
        debug = DebugOverlay()
        themes = ThemeEngine()
        renderer = ZTypeRenderer(this, physics, NodeLayoutEngine(), debug)
        gestures = GestureProcessor(physics, onSelectionLatency = { elapsed ->
            if (com.zooptype.ztype.BuildConfig.DEBUG) android.util.Log.i("KeybrotMetrics", "selection_contact_ms=$elapsed")
        }) { action, token ->
            main.post {
                val resolved = if (action is Action.Accept && action.word.isEmpty()) {
                    Action.Accept(controller.snapshot().predictions.firstOrNull() ?: "")
                } else action
                dispatch(resolved, token)
            }
        }
        renderer.gestureProcessor = gestures
        renderer.themeEngine = themes
        glView = ZTypeGLSurfaceView(this, renderer, gestures).apply { contentDescription = "Flight area" }

        val root = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        androidx.core.view.ViewCompat.setOnApplyWindowInsetsListener(root) { view, insets ->
            val nav = insets.getInsetsIgnoringVisibility(androidx.core.view.WindowInsetsCompat.Type.navigationBars())
            view.setPadding(nav.left, 0, nav.right, nav.bottom)
            insets
        }
        val chrome = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(Color.rgb(17, 27, 42))
        }
        status = TextView(this).apply {
            setTextColor(Color.WHITE); textSize = 14f; setPadding(dp(10), dp(4), dp(10), dp(4))
        }
        chrome.addView(status)
        candidates = LinearLayout(this)
        chrome.addView(HorizontalScrollView(this).apply { addView(candidates) })
        var controls = LinearLayout(this)
        chrome.addView(controls)
        var controlCount = 0
        fun control(label: String, run: () -> Unit) {
            if (controlCount == 5) { controls = LinearLayout(this); chrome.addView(controls) }
            controls.addView(button(label, run), LinearLayout.LayoutParams(0, dp(48), 1f))
            controlCount++
        }
        control("Keep") { dispatch(Action.Commit) }
        control("Space") { dispatch(Action.Space) }
        control("Undo") { dispatch(Action.Undo) }
        control("Clear") { dispatch(Action.Clear) }
        control("More") { dispatch(Action.More) }
        control("ABC / Flight") { literal = !literal; renderKeys() }
        control("123 / abc") { symbols = !symbols; literal = true; renderKeys() }
        control("Shift") { uppercase = !uppercase; renderKeys() }
        control("Enter") { dispatch(Action.Enter) }
        control("Keyboard") { (getSystemService(INPUT_METHOD_SERVICE) as InputMethodManager).showInputMethodPicker() }
        root.addView(chrome)
        root.addView(glView, LinearLayout.LayoutParams(-1, dp(220)))
        keys = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setBackgroundColor(Color.rgb(17,27,42)) }
        root.addView(keys)
        renderKeys()
        return root
    }

    private fun button(label: String, run: () -> Unit) = Button(this).apply {
        text = label; contentDescription = label; isAllCaps = false
        minWidth = dp(48); minimumWidth = dp(48); textSize = 13f
        setPadding(dp(4), 0, dp(4), 0)
        setTextColor(Color.WHITE)
        setBackgroundTintList(android.content.res.ColorStateList.valueOf(Color.rgb(35,54,72)))
        setOnClickListener { run() }
    }

    private fun renderKeys() {
        keys.removeAllViews()
        glView.visibility = if (literal) View.GONE else View.VISIBLE
        keys.visibility = if (literal) View.VISIBLE else View.GONE
        val active = controller.snapshot().active && !literal
        glView.queueEvent { renderer.setActive(active) }
        if (!literal) return
        val rows = if (symbols) listOf("1234567890", ".,!?@#'\"-", ":;/()_+=") else listOf("qwertyuiop", "asdfghjkl", "zxcvbnm")
        rows.forEach { chars ->
            val row = LinearLayout(this)
            chars.forEach { c ->
                val text = if (uppercase && !symbols) c.uppercase() else c.toString()
                row.addView(button(text) { dispatch(Action.Text(text)) }, LinearLayout.LayoutParams(0, dp(48), 1f))
            }
            keys.addView(row)
        }
    }

    private fun dispatch(action: Action, token: Long = controller.snapshot().revision) {
        check(Looper.myLooper() == Looper.getMainLooper())
        currentInputConnection?.beginBatchEdit()
        try {
            if (controller.dispatch(action, token)) {
                haptics.onNodeSelected()
                if (action is Action.Select || action is Action.Accept || action is Action.Concept || action == Action.Commit || action == Action.Space || action == Action.Enter) persistLearning()
                publish()
            }
        } finally { currentInputConnection?.endBatchEdit() }
    }

    private fun publish() {
        if (!::glView.isInitialized) return
        val snapshot = controller.snapshot()
        status.text = if (snapshot.sensitive) "Private input • learning and suggestions off" else if (snapshot.prefix.isEmpty()) "Steer and hold • Swipe up: accept • Down: undo" else "Typing: ${snapshot.prefix} • Keep = exact text"
        candidates.removeAllViews()
        snapshot.predictions.forEach { word -> candidates.addView(button("Accept $word") { dispatch(Action.Accept(word)) }) }
        snapshot.concepts.forEach { choice ->
            candidates.addView(button("Append ${choice.text}") { dispatch(Action.Concept(choice.key)) })
        }
        if (snapshot.predictions.isEmpty() && snapshot.concepts.isEmpty()) candidates.addView(TextView(this).apply { text = "Choices ${snapshot.page + 1}/${snapshot.pages} • More shows other letters"; setTextColor(Color.LTGRAY) })
        glView.inputRevision = snapshot.revision
        val flightActive = snapshot.active && !literal
        glView.queueEvent {
            gestures.cancel()
            physics.reset()
            renderer.snapshot = if (snapshot.sensitive) snapshot.copy(prefix = "") else snapshot
            renderer.setActive(flightActive)
        }
    }

    override fun onStartInput(info: EditorInfo?, restarting: Boolean) {
        super.onStartInput(info, restarting)
        editorInfo = info
        configureLearning()
        controller.start()
        literal = false; symbols = false; uppercase = false
        if (::keys.isInitialized) renderKeys()
    }

    override fun onStartInputView(info: EditorInfo?, restarting: Boolean) {
        super.onStartInputView(info, restarting)
        editorInfo = info
        configureLearning()
        controller.start()
        controller.density = repo.getMaxVisibleNodes()
        haptics.isEnabled = repo.getHapticsEnabled()
        haptics.intensity = repo.getHapticIntensity()
        glView.onResume()
        val theme = runCatching { Theme.valueOf(repo.getThemeName()) }.getOrDefault(Theme.CYBER_LUMINESCENT)
        val showDebug = repo.getDebugOverlay()
        val hallway = repo.preferences.getString("spatial_layout", "sphere") == "hallway"
        val reducedMotion = repo.preferences.getBoolean("reduced_motion", false)
        glView.queueEvent {
            physics.fullReset(); themes.currentTheme = theme; debug.setEnabled(showDebug)
            renderer.hallwayMode = hallway; renderer.reducedMotion = reducedMotion
        }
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
        if (::glView.isInitialized) glView.onPause()
        super.onFinishInputView(finishingInput)
    }

    override fun onFinishInput() { controller.stop(); publish(); super.onFinishInput() }
    override fun onDestroy() { repo.preferences.unregisterOnSharedPreferenceChangeListener(preferenceListener); haptics.release(); main.removeCallbacksAndMessages(null); super.onDestroy() }
    private fun dp(value: Int) = (value * resources.displayMetrics.density).toInt()
}
