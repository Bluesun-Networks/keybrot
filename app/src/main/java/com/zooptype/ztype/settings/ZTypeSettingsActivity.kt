package com.zooptype.ztype.settings

import android.content.Intent
import android.content.SharedPreferences
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.provider.Settings
import android.text.InputType
import android.view.Gravity
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.InputMethodManager
import android.widget.*
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import com.zooptype.ztype.R
import com.zooptype.ztype.input.Keyboard
import com.zooptype.ztype.persistence.UserDataRepository
import com.zooptype.ztype.sphere.Appearance
import com.zooptype.ztype.sphere.Palette
import com.zooptype.ztype.sphere.Curvature
import com.zooptype.ztype.trie.Category

class ZTypeSettingsActivity : AppCompatActivity() {
    private lateinit var prefs: SharedPreferences
    private lateinit var column: LinearLayout
    private val palette = Palette.CYBER_LUMINESCENT
    private val muted = 0xffb2c8d5.toInt()
    private fun dp(n: Int) = (n * resources.displayMetrics.density).toInt()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val repo = UserDataRepository(this)
        prefs = repo.preferences
        val scroll = ScrollView(this).apply { setBackgroundColor(palette.background) }
        ViewCompat.setOnApplyWindowInsetsListener(scroll) { v, insets ->
            val bars = insets.getInsets(WindowInsetsCompat.Type.systemBars() or WindowInsetsCompat.Type.displayCutout() or WindowInsetsCompat.Type.ime())
            v.setPadding(bars.left, bars.top, bars.right, bars.bottom)
            insets
        }
        column = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(21), dp(20), dp(21), dp(42))
            isFocusableInTouchMode = true
        }
        scroll.addView(column)
        setContentView(scroll)
        column.requestFocus()

        copy("K E Y B R O T    /    K E Y B O A R D", 12, palette.accent)
        copy("Type with one finger", 30, Color.WHITE)
        copy("Flick the sphere to turn it. Tap a letter, then follow the lines or flick toward a word to finish it with a space.")
        command("Enable Keybrot") { startActivity(Intent(Settings.ACTION_INPUT_METHOD_SETTINGS)) }
        command("Choose keyboard") { getSystemService(InputMethodManager::class.java).showInputMethodPicker() }
        column.addView(field("Try Keybrot here").apply { isSingleLine = true })
        copy("Swipe down to reset. Swipe left while spelling to undo. Swipe up and hold, or tap the mode name, to switch keyboards. Use Keys for any spelling. Tap the dimmed screen to close.")

        section("Starting keyboard")
        options("keyboard", Keyboard.MIXED.name, Keyboard.entries.map { it.name to it.label })
        copy("Numeric fields open Numbers. Private fields hide phrase boards and personal suggestions.")
        section("My phrases")
        copy("Enter up to eight phrases, one per line. Each tile inserts the full phrase and a space.")
        val phrases = field("Your phrases").apply {
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_MULTI_LINE
            imeOptions = imeOptions or EditorInfo.IME_FLAG_NO_PERSONALIZED_LEARNING
            setText(prefs.getString("phrases", Keyboard.DEFAULT_PHRASES))
            minLines = 3
            id = android.R.id.edit
        }
        column.addView(phrases)
        command("Save phrases") {
            val items = Keyboard.CUSTOM.phrases(phrases.text.toString())
            when {
                items.size > 8 -> phrases.error = "Use eight phrases or fewer"
                items.any { it.length > 48 } -> phrases.error = "Use up to 48 characters per phrase"
                else -> {
                    prefs.edit().putString("phrases", items.joinToString("\n")).apply()
                    Toast.makeText(this, "Phrases saved", Toast.LENGTH_SHORT).show()
                }
            }
        }

        section("Appearance")
        copy("Open the keyboard again to see your changes.")
        options("theme", palette.name, Palette.entries.map { it.name to it.title })
        slider("Sphere height", "sphere_height", 260, 480, 350, " dp")
        slider("Surface curvature", "curvature", 0, 100, Curvature.DEFAULT)
        slider("Key size", "key_scale", 85, 115, 100)
        slider("Background dimming", "dimming", 0, 90, 52)
        slider("Glow", "glow", 0, 100, 70)
        toggle("Globe grid", "grid")
        toggle("Connecting lines", "links")
        toggle("Word category colors", "categories")
        copy("Each line takes the color of its top word. Brighter, thicker lines mean more likely letters.")
        val colors = Appearance(prefs)
        Category.entries.chunked(2).forEach { pair ->
            val row = LinearLayout(this)
            pair.forEach { category ->
                row.addView(TextView(this).apply {
                    text = getString(R.string.category_key, category.label)
                    textSize = 15f
                    setTextColor(colors.categoryColor(category))
                }, LinearLayout.LayoutParams(0, dp(30), 1f))
            }
            column.addView(row)
        }

        section("Motion & touch")
        slider("Spin sensitivity", "spin", 40, 180, 100)
        toggle("Reduced motion", "reduced_motion", false)
        toggle("Haptic feedback", "haptics_enabled")
        slider("Haptic strength", "haptic_intensity", 0, 100, 80)

        section("Personal dictionary")
        toggle("Learn from accepted words", "adaptive_learning")
        copy("Keybrot saves accepted English spellings and word pairs on this device. Turn learning off to stop saving and using them. Erasing learned words leaves your phrase tiles intact.")
        command("Erase learned words") {
            repo.clearLearningData()
            Toast.makeText(this, "Learning data erased", Toast.LENGTH_SHORT).show()
        }
    }

    private fun field(hintText: String) = EditText(this).apply {
        hint = hintText
        setHintTextColor(muted)
        setTextColor(Color.WHITE)
        background = rounded(palette.panel)
        setPadding(dp(14), dp(14), dp(14), dp(14))
    }

    private fun section(title: String) {
        copy(title, 22, palette.accent).setPadding(0, dp(26), 0, dp(8))
    }

    private fun copy(value: String, size: Int = 15, color: Int = muted) = TextView(this).apply {
        text = value
        textSize = size.toFloat()
        setTextColor(color)
        setLineSpacing(dp(3).toFloat(), 1f)
        setPadding(0, dp(7), 0, dp(10))
        column.addView(this)
    }

    private fun rounded(color: Int) = GradientDrawable().apply {
        cornerRadius = dp(14).toFloat()
        setColor(color)
    }

    private fun command(title: String, action: () -> Unit) {
        column.addView(Button(this).apply {
            text = title
            isAllCaps = false
            setTextColor(palette.background)
            backgroundTintList = android.content.res.ColorStateList.valueOf(palette.accent)
            setOnClickListener { action() }
        }, -1, dp(56))
    }

    private fun options(key: String, default: String, items: List<Pair<String, String>>) {
        val buttons = mutableMapOf<String, TextView>()
        fun select(value: String?) = buttons.forEach { (id, button) ->
            button.isSelected = id == value
            button.background = rounded(if (button.isSelected) palette.accent else palette.panel)
            button.setTextColor(if (button.isSelected) palette.background else Color.WHITE)
        }
        items.chunked(3).forEach { group ->
            val row = LinearLayout(this)
            group.forEach { (id, title) ->
                val button = TextView(this).apply {
                    text = title
                    gravity = Gravity.CENTER
                    setOnClickListener {
                        prefs.edit().putString(key, id).apply()
                        select(id)
                    }
                }
                buttons[id] = button
                row.addView(button, LinearLayout.LayoutParams(0, dp(48), 1f).apply { setMargins(dp(2), dp(3), dp(2), dp(3)) })
            }
            column.addView(row)
        }
        select(prefs.getString(key, default))
    }

    private fun toggle(title: String, key: String, default: Boolean = true) {
        column.addView(androidx.appcompat.widget.SwitchCompat(this).apply {
            text = title
            textSize = 16f
            setTextColor(Color.WHITE)
            isChecked = prefs.getBoolean(key, default)
            setOnCheckedChangeListener { _, checked -> prefs.edit().putBoolean(key, checked).apply() }
        }, -1, dp(52))
    }

    private fun slider(title: String, key: String, low: Int, high: Int, default: Int, unit: String = "%") {
        val value = prefs.getInt(key, default)
        val label = copy(getString(R.string.slider_value, title, value, unit), 16, Color.WHITE)
        column.addView(SeekBar(this).apply {
            contentDescription = title
            min = low
            max = high
            progress = value
            setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                override fun onStartTrackingTouch(bar: SeekBar) {}
                override fun onStopTrackingTouch(bar: SeekBar) {}
                override fun onProgressChanged(bar: SeekBar, n: Int, user: Boolean) {
                    if (user) {
                        label.text = getString(R.string.slider_value, title, n, unit)
                        prefs.edit().putInt(key, n).apply()
                    }
                }
            })
        }, -1, dp(40))
    }
}
