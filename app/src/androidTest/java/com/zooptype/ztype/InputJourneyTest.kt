package com.zooptype.ztype

import android.content.Intent
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.uiautomator.By
import androidx.test.uiautomator.UiDevice
import androidx.test.uiautomator.Until
import org.junit.Assert.*
import org.junit.Before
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

    private fun useTestIme() {
        val ime = "com.zooptype.ztype/.engine.ZTypeIMEService"
        // Instrumentation restarts the target process. Rebind an already-selected IME
        // through another installed keyboard so the system cannot retain its old binder.
        if (device.executeShellCommand("settings get secure default_input_method").trim() == ime) {
            device.executeShellCommand("ime list -s").lineSequence().map { it.trim() }
                .firstOrNull { it.isNotEmpty() && it != ime }?.let { device.executeShellCommand("ime set $it") }
        }
        device.executeShellCommand("ime enable $ime")
        device.executeShellCommand("ime set $ime")
    }

    @Before fun exposeImeWindowToEveryJourney() {
        val automation = instrumentation.uiAutomation
        automation.serviceInfo = automation.serviceInfo.apply {
            flags = flags or android.accessibilityservice.AccessibilityServiceInfo.FLAG_RETRIEVE_INTERACTIVE_WINDOWS or
                android.accessibilityservice.AccessibilityServiceInfo.FLAG_INCLUDE_NOT_IMPORTANT_VIEWS
        }
    }

    @Test fun literalInputCommitsCorrectsAndSurvivesHostFieldChanges() {
        val previous = device.executeShellCommand("settings get secure default_input_method").trim()
        try {
            useTestIme()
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
            click("ABC / Flight")
            type("and"); click("Keep"); click("Enter")
            assertEquals("and\n", text("Multiline"))
            assertEquals("hello there zyqra42!", text("Plain"))
        } finally {
            device.executeShellCommand("screencap -p /data/local/tmp/keybrot-test.png")
            if (previous.isNotBlank() && previous != "null") device.executeShellCommand("ime set $previous")
        }
    }

    @Test fun conceptsDeletionLearningAndErasureReachTheActualEditor() {
        val previous = device.executeShellCommand("settings get secure default_input_method").trim()
        val context = instrumentation.targetContext
        val repo = com.zooptype.ztype.persistence.UserDataRepository(context)
        instrumentation.runOnMainSync {
            repo.clearLearningData(); repo.setAdaptiveLearning(true)
            repo.preferences.edit().putString("spatial_layout", "hallway").putBoolean("debug_overlay", false).apply()
        }
        try {
            useTestIme()
            context.startActivity(Intent().setClassName(context, "com.zooptype.ztype.testing.InputTestActivity").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK))
            click("Plain"); click("ABC / Flight")
            type("food"); click("Keep")
            click("ABC / Flight")
            device.executeShellCommand("screencap -p /data/local/tmp/keybrot-concept-flight.png")
            click("ABC / Flight"); click("Append 🍕")
            assertEquals("food 🍕", text("Plain"))
            device.executeShellCommand("screencap -p /data/local/tmp/keybrot-concept.png")
            click("Undo"); assertEquals("food ", text("Plain"))
            type("love"); click("Keep"); click("Append ❤️")
            assertEquals("food love ❤️", text("Plain"))
            click("Undo"); assertEquals("food love ", text("Plain"))
            assertEquals(1, repo.loadWordFrequencies()["food"])
            instrumentation.runOnMainSync { repo.setAdaptiveLearning(false) }
            type("hello"); click("Keep")
            assertNull(repo.loadWordFrequencies()["hello"])
            instrumentation.runOnMainSync { repo.clearLearningData() }
            instrumentation.runOnMainSync { repo.setAdaptiveLearning(true) }
            click("Space"); type("there"); click("Keep")
            assertEquals(mapOf("there" to 1), repo.loadWordFrequencies())
            device.pressBack(); click("Password"); click("ABC / Flight")
            type("secret"); click("Keep")
            assertEquals(mapOf("there" to 1), repo.loadWordFrequencies())
            assertFalse(device.hasObject(By.descStartsWith("Accept ")))
            device.executeShellCommand("screencap -p /data/local/tmp/keybrot-private.png")
        } finally {
            instrumentation.runOnMainSync { repo.preferences.edit().putString("spatial_layout", "sphere").apply() }
            if (previous.isNotBlank() && previous != "null") device.executeShellCommand("ime set $previous")
        }
    }

    @Test fun exactCorpusAndCursorReplacementAtBothDensities() {
        val previous = device.executeShellCommand("settings get secure default_input_method").trim()
        val context = instrumentation.targetContext
        val repo = com.zooptype.ztype.persistence.UserDataRepository(context)
        try {
            useTestIme()
            for (density in listOf("minimal", "standard")) {
                instrumentation.runOnMainSync { repo.setNodeDensity(density) }
                context.startActivity(Intent().setClassName(context, "com.zooptype.ztype.testing.InputTestActivity").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK))
                click("Multiline"); click("ABC / Flight")
                for (word in listOf("a", "an", "and", "he", "hello", "the", "there", "be", "beach")) {
                    type(word); click("Space")
                }
                click("Shift"); type("Z"); click("Shift"); type("yqra")
                click("123 / abc"); type("42!"); click("Keep")
                val expected = "a an and he hello the there be beach Zyqra42!"
                assertEquals(expected, text("Multiline"))
                // Move the real host cursor and replace a selection while composition is active.
                click("123 / abc"); type("typo")
                instrumentation.runOnMainSync {
                    val host = androidx.test.runner.lifecycle.ActivityLifecycleMonitorRegistry.getInstance()
                        .getActivitiesInStage(androidx.test.runner.lifecycle.Stage.RESUMED).single()
                    val views = arrayListOf<android.view.View>()
                    host.window.decorView.findViewsWithText(views, "Multiline", android.view.View.FIND_VIEWS_WITH_CONTENT_DESCRIPTION)
                    (views.single() as android.widget.EditText).setSelection(0, 1)
                }
                device.waitForIdle()
                type("x"); click("Keep")
                assertEquals("x" + expected.drop(1) + "typo", text("Multiline"))
                device.pressBack()
            }
        } finally {
            instrumentation.runOnMainSync { repo.setNodeDensity("standard") }
            if (previous.isNotBlank() && previous != "null") device.executeShellCommand("ime set $previous")
        }
    }

    @Test fun flightLayoutsProduceOneSelectionPerHold() {
        val previous = device.executeShellCommand("settings get secure default_input_method").trim()
        val context = instrumentation.targetContext
        val repo = com.zooptype.ztype.persistence.UserDataRepository(context)
        try {
            useTestIme()
            for ((mode, dark) in listOf("sphere" to false, "hallway" to false, "sphere" to true, "hallway" to true)) {
                instrumentation.runOnMainSync { repo.preferences.edit().putString("spatial_layout", mode).putBoolean("debug_overlay", false).apply() }
                context.startActivity(Intent().setClassName(context, "com.zooptype.ztype.testing.InputTestActivity").putExtra("dark", dark).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK))
                click("Plain")
                val area = device.wait(Until.findObject(By.desc("Flight area")), 5000)
                assertNotNull(area)
                val b = area.visibleBounds
                device.swipe(b.centerX(), b.centerY(), b.centerX(), b.centerY(), 350)
                device.waitForIdle()
                assertEquals("One selection per held contact in $mode", 1, text("Plain").length)
                device.executeShellCommand("screencap -p /data/local/tmp/keybrot-$mode${if (dark) "-dark" else ""}.png")
                device.pressBack()
            }
        } finally {
            instrumentation.runOnMainSync { repo.preferences.edit().putString("spatial_layout", "sphere").apply() }
            if (previous.isNotBlank() && previous != "null") device.executeShellCommand("ime set $previous")
        }
    }
}
