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
    // Read the EditText directly. While the IME owns a full-screen touch region
    // the host window is not always included in Android's accessibility tree.
    private fun editor(label: String): android.widget.EditText {
        val host = androidx.test.runner.lifecycle.ActivityLifecycleMonitorRegistry.getInstance()
            .getActivitiesInStage(androidx.test.runner.lifecycle.Stage.RESUMED).single()
        val views = arrayListOf<android.view.View>()
        host.window.decorView.findViewsWithText(views, label, android.view.View.FIND_VIEWS_WITH_CONTENT_DESCRIPTION)
        return views.single() as android.widget.EditText
    }

    private fun text(label: String): String {
        lateinit var result: String
        instrumentation.runOnMainSync {
            val field = editor(label)
            assertTrue(field.isShown)
            result = field.text.toString()
        }
        return result
    }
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
            click("Toggle keys")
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
            click("Toggle keys")
            type("and"); click("Keep"); click("Enter")
            assertEquals("and\n", text("Multiline"))
            assertEquals("hello there zyqra42!", text("Plain"))
        } finally {
            if (previous.isNotBlank() && previous != "null") device.executeShellCommand("ime set $previous")
        }
    }

    @Test fun conceptsDeletionLearningAndErasureReachTheActualEditor() {
        val previous = device.executeShellCommand("settings get secure default_input_method").trim()
        val context = instrumentation.targetContext
        val repo = com.zooptype.ztype.persistence.UserDataRepository(context)
        instrumentation.runOnMainSync {
            repo.clearLearningData(); repo.setAdaptiveLearning(true)
        }
        try {
            useTestIme()
            context.startActivity(Intent().setClassName(context, "com.zooptype.ztype.testing.InputTestActivity").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK))
            click("Plain"); click("Toggle keys")
            type("food"); click("Keep")
            click("Toggle keys")
            click("Toggle keys"); click("Append 🍕")
            assertEquals("food 🍕", text("Plain"))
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
            device.pressBack(); click("Password"); click("Toggle keys")
            type("secret"); click("Keep")
            assertEquals(mapOf("there" to 1), repo.loadWordFrequencies())
            assertFalse(device.hasObject(By.descStartsWith("Accept ")))
        } finally {
            if (previous.isNotBlank() && previous != "null") device.executeShellCommand("ime set $previous")
        }
    }

    @Test fun exactCorpusAndCursorReplacementWithBothAlphabets() {
        val previous = device.executeShellCommand("settings get secure default_input_method").trim()
        val context = instrumentation.targetContext
        val repo = com.zooptype.ztype.persistence.UserDataRepository(context)
        try {
            useTestIme()
            for (board in listOf("LETTERS", "MIXED")) {
                instrumentation.runOnMainSync { repo.preferences.edit().putString("keyboard", board).apply() }
                context.startActivity(Intent().setClassName(context, "com.zooptype.ztype.testing.InputTestActivity").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK))
                click("Multiline"); click("Toggle keys")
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
                    editor("Multiline").setSelection(0, 1)
                }
                device.waitForIdle()
                type("x"); click("Keep")
                assertEquals("x" + expected.drop(1) + "typo", text("Multiline"))
                device.pressBack()
            }
        } finally {
            instrumentation.runOnMainSync { repo.preferences.edit().remove("keyboard").apply() }
            if (previous.isNotBlank() && previous != "null") device.executeShellCommand("ime set $previous")
        }
    }

    @Test fun expandedWordsAreAvailableWithoutAnyPersonalDictionary() {
        val previous = device.executeShellCommand("settings get secure default_input_method").trim()
        val context = instrumentation.targetContext
        val repo = com.zooptype.ztype.persistence.UserDataRepository(context)
        val learning = repo.getAdaptiveLearning()
        try {
            instrumentation.runOnMainSync { repo.setAdaptiveLearning(false) }
            useTestIme()
            context.startActivity(Intent().setClassName(context, "com.zooptype.ztype.testing.InputTestActivity")
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK))
            click("Plain")
            click("Keyboards"); click("Use ABC 123")
            click("D"); click("I")
            assertEquals("di", text("Plain"))
            assertTrue(device.hasObject(By.desc("Accept did")))
            click("D"); click("Space")
            assertEquals("did ", text("Plain"))
            click("D"); click("I"); click("D"); click("N"); click("Apostrophe"); click("T"); click("Space")
            assertEquals("did didn't ", text("Plain"))
            // S is on the initial front of the mixed globe.
            type("SCREENSHOT"); click("Space")
            assertEquals("did didn't screenshot ", text("Plain"))
        } finally {
            instrumentation.runOnMainSync { repo.setAdaptiveLearning(learning) }
            if (previous.isNotBlank() && previous != "null") device.executeShellCommand("ime set $previous")
        }
    }

    @Test fun sphereFiltersCompletesResetsAndDismisses() {
        val previous = device.executeShellCommand("settings get secure default_input_method").trim()
        val context = instrumentation.targetContext
        val repo = com.zooptype.ztype.persistence.UserDataRepository(context)
        val phrases = repo.preferences.getString("phrases", null)
        try {
            instrumentation.runOnMainSync {
                repo.clearLearningData()
                repo.preferences.edit().putString("keyboard", "MIXED").remove("phrases").apply()
            }
            useTestIme()
            context.startActivity(Intent().setClassName(context, "com.zooptype.ztype.testing.InputTestActivity")
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK))
            click("Plain")
            val b = device.wait(Until.findObject(By.desc("Sphere")), 5000).visibleBounds
            fun swipe(dx: Int, dy: Int, steps: Int = 12) {
                device.swipe(b.centerX(), b.centerY(), b.centerX() + dx, b.centerY() + dy, steps)
                device.waitForIdle()
            }
            click("L")
            assertEquals("l", text("Plain"))
            assertTrue(device.hasObject(By.desc("O")))
            assertFalse(device.hasObject(By.desc("Z")))
            assertTrue(device.hasObject(By.desc("Accept like")))
            swipe(0, -b.height() / 3)
            assertEquals("like ", text("Plain"))
            assertEquals(1, repo.loadWordFrequencies()["like"])
            click("L"); click("O")
            assertEquals("like lo", text("Plain"))
            swipe(0, b.height() / 3)
            assertEquals("like ", text("Plain"))
            click("L"); click("Accept love")
            assertEquals("like love ", text("Plain"))
            val center = android.graphics.Point(b.centerX(), b.centerY())
            val above = android.graphics.Point(b.centerX(), b.centerY() - b.height() / 3)
            device.swipe(arrayOf(center, above, above), 105)
            device.waitForIdle()
            click("Use Body & feelings")
            click("I need help")
            assertEquals("like love I need help ", text("Plain"))
            click("Keyboards"); click("Use Travel"); click("I'm lost")
            click("Keyboards"); click("Use My phrases"); click("Yes")
            assertEquals("like love I need help I'm lost Yes ", text("Plain"))
            click("Dismiss keyboard")
            assertTrue(device.wait(Until.gone(By.desc("Sphere")), 3000))
            assertEquals("like love I need help I'm lost Yes ", text("Plain"))
        } finally {
            instrumentation.runOnMainSync { repo.preferences.edit().putString("phrases", phrases).apply() }
            if (previous.isNotBlank() && previous != "null") device.executeShellCommand("ime set $previous")
        }
    }

    @Test fun rotationAndModeSwitchingPreserveOnlyIntendedText() {
        val previous = device.executeShellCommand("settings get secure default_input_method").trim()
        val context = instrumentation.targetContext
        val prefs = com.zooptype.ztype.persistence.UserDataRepository(context).preferences
        try {
            instrumentation.runOnMainSync {
                com.zooptype.ztype.persistence.UserDataRepository(context).clearLearningData()
                prefs.edit().putString("keyboard", "LETTERS").putBoolean("reduced_motion", true)
                    .putString("phrases", "Call Sam\nA moment please").apply()
            }
            useTestIme()
            context.startActivity(Intent().setClassName(context, "com.zooptype.ztype.testing.InputTestActivity")
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK))
            click("Plain")
            val b = device.wait(Until.findObject(By.desc("Sphere")), 5000).visibleBounds
            val x = b.centerX()
            val y = b.centerY()
            val d = b.height() / 3
            assertTrue(device.hasObject(By.desc("L")))
            device.swipe(x - d, y, x + d, y, 22)
            device.waitForIdle()
            assertFalse(device.hasObject(By.desc("L")))
            device.swipe(x, y, x, y + d, 10)
            click("L")
            device.swipe(x, y, x - d, y - d, 12)
            device.waitForIdle()
            assertEquals("look ", text("Plain"))
            click("L")
            device.swipe(x, y, x + d, y - d, 12)
            device.waitForIdle()
            assertEquals("look love ", text("Plain"))
            click("Keyboards"); click("Use Numbers"); click("6"); click("6")
            click("Keyboards"); click("Use Hex"); click("E"); click("Space")
            assertEquals("look love 66E ", text("Plain"))
            click("Keyboards"); click("Use My phrases"); click("Call Sam")
            assertEquals("look love 66E Call Sam ", text("Plain"))
        } finally {
            instrumentation.runOnMainSync {
                prefs.edit().remove("phrases").remove("reduced_motion").remove("keyboard").apply()
            }
            if (previous.isNotBlank() && previous != "null") device.executeShellCommand("ime set $previous")
        }
    }

    @Test fun settingsSaveTheBoardAndCustomMessages() {
        val context = instrumentation.targetContext
        val prefs = com.zooptype.ztype.persistence.UserDataRepository(context).preferences
        try {
            androidx.test.core.app.ActivityScenario.launch(com.zooptype.ztype.settings.ZTypeSettingsActivity::class.java).use { scenario ->
                scenario.onActivity { activity ->
                    fun tap(title: String) {
                        val matches = arrayListOf<android.view.View>()
                        activity.window.decorView.findViewsWithText(matches, title, android.view.View.FIND_VIEWS_WITH_TEXT)
                        matches.single { it.isClickable && (it as android.widget.TextView).text.toString() == title }.performClick()
                    }
                    val field = activity.findViewById<android.widget.EditText>(android.R.id.edit)
                    field.setText("Please wait\n Please wait \nI need a break")
                    tap("Save phrases")
                    tap("My phrases")
                    tap("Iris")
                    assertEquals("CUSTOM", prefs.getString("keyboard", null))
                    assertEquals("Please wait\nI need a break", prefs.getString("phrases", null))
                    val style = com.zooptype.ztype.sphere.Appearance(prefs)
                    assertEquals("Iris", style.palette.title)
                    field.setText((1..9).joinToString("\n"))
                    tap("Save phrases")
                    assertNotNull(field.error)
                    assertEquals("Please wait\nI need a break", prefs.getString("phrases", null))
                }
            }
        } finally {
            instrumentation.runOnMainSync {
                prefs.edit().remove("theme").remove("phrases").remove("keyboard").apply()
            }
        }
    }
}
