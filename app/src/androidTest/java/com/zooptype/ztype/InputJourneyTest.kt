package com.zooptype.ztype

import android.content.Intent
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.uiautomator.By
import androidx.test.uiautomator.UiDevice
import androidx.test.uiautomator.Until
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class InputJourneyTest {
    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private val device = UiDevice.getInstance(instrumentation)
    private fun click(label: String) {
        val node = device.wait(Until.findObject(By.desc(label)), 5000)
        assertNotNull("Missing control: $label", node)
        node.click()
        device.waitForIdle()
    }
    private fun text(label: String) = device.findObject(By.desc(label)).text ?: ""
    private fun type(word: String) { word.forEach { click(it.toString()) } }

    @Test fun literalInputCommitsCorrectsAndSurvivesHostFieldChanges() {
        val automation = instrumentation.uiAutomation
        automation.serviceInfo = automation.serviceInfo.apply {
            flags = flags or android.accessibilityservice.AccessibilityServiceInfo.FLAG_RETRIEVE_INTERACTIVE_WINDOWS or
                android.accessibilityservice.AccessibilityServiceInfo.FLAG_INCLUDE_NOT_IMPORTANT_VIEWS
        }
        val previous = device.executeShellCommand("settings get secure default_input_method").trim()
        try {
            android.util.Log.i("KeybrotTest", device.executeShellCommand("ime enable com.zooptype.ztype/.engine.ZTypeIMEService"))
            android.util.Log.i("KeybrotTest", device.executeShellCommand("ime set com.zooptype.ztype/.engine.ZTypeIMEService"))
            val context = instrumentation.targetContext
            context.startActivity(Intent().setClassName(context, "com.zooptype.ztype.testing.InputTestActivity").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK))
            click("Plain")
            click("ABC / Flight")
            type("he")
            assertEquals("he", text("Plain"))
            type("llx"); click("Undo"); type("o")
            assertEquals("hello", text("Plain"))
            click("Keep"); click("Space")
            type("there"); click("Keep")
            assertEquals("hello there", text("Plain"))
            click("Space"); type("zyqra")
            click("123 / abc"); type("42!"); click("Keep")
            assertEquals("hello there zyqra42!", text("Plain"))
            device.pressBack()
            click("Multiline")
            click("123 / abc")
            type("and"); click("Keep"); click("Enter")
            assertEquals("and\n", text("Multiline"))
            assertEquals("hello there zyqra42!", text("Plain"))
        } finally {
            device.executeShellCommand("screencap -p /data/local/tmp/keybrot-test.png")
            android.util.Log.i("KeybrotTest", device.executeShellCommand("dumpsys input_method"))
            if (previous.isNotBlank() && previous != "null") device.executeShellCommand("ime set $previous")
        }
    }
}
