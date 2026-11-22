package com.zooptype.ztype.testing

import android.app.Activity
import android.os.Bundle
import android.text.InputType
import android.widget.EditText
import android.widget.LinearLayout

/** Debug-only host for actual cross-window IME acceptance checks. */
class InputTestActivity : Activity() {
    override fun onCreate(state: Bundle?) {
        super.onCreate(state)
        val layout = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(20, 100, 20, 20) }
        val dark = intent.getBooleanExtra("dark", false)
        layout.setBackgroundColor(if (dark) android.graphics.Color.rgb(24, 24, 30) else android.graphics.Color.rgb(255, 248, 255))
        listOf("Plain" to InputType.TYPE_CLASS_TEXT,
            "Multiline" to (InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_MULTI_LINE),
            "Password" to (InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD)).forEach { (label, type) ->
            layout.addView(EditText(this).apply {
                contentDescription = label; hint = label; inputType = type; setSingleLine(label != "Multiline")
                if (dark) { setTextColor(android.graphics.Color.WHITE); setHintTextColor(android.graphics.Color.LTGRAY) }
            })
        }
        setContentView(layout)
    }
}
