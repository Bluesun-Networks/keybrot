package com.zooptype.ztype.input

import com.zooptype.ztype.input.InputController.Action
import com.zooptype.ztype.trie.HybridTrie
import org.junit.Assert.*
import org.junit.Test

class InputControllerTest {
    private class Editor : InputController.Editor {
        var composing = ""
        var committed = ""
        var commits = 0
        var writable = true
        override fun compose(text: String): Boolean { if (!writable) return false; composing = text; return true }
        override fun commit(text: String): Boolean { if (!writable) return false; committed += text; composing = ""; commits++; return true }
        override fun finish() { committed += composing; composing = "" }
        override fun deletePrevious() { committed = committed.dropLast(1) }
        override fun enter() { committed += "\n" }
    }
    private fun trie() = HybridTrie().apply {
        listOf("a", "an", "and", "he", "hello", "the", "there", "be", "beach").forEach { insert(it, 10) }
    }

    @Test fun `terminal prefixes remain composing until an explicit action`() {
        listOf("a", "an", "and", "he", "hello", "the", "there", "be", "beach").forEach { word ->
            val e = Editor(); val c = InputController(trie(), e); c.start()
            word.forEach { c.dispatch(Action.Text(it.toString())); assertEquals(0, e.commits) }
            assertEquals(word, e.composing)
            c.dispatch(Action.Commit)
            assertEquals(word, e.committed)
            assertEquals(1, e.commits)
        }
    }

    @Test fun `undo removes one character and continuation preserves exact text`() {
        val e = Editor(); val c = InputController(trie(), e); c.start()
        c.dispatch(Action.Text("hellx")); c.dispatch(Action.Undo); c.dispatch(Action.Text("o"))
        assertEquals("hello", e.composing)
        c.dispatch(Action.Space)
        c.dispatch(Action.Text("Zyqra42!")); c.dispatch(Action.Enter)
        assertEquals("hello Zyqra42!\n", e.committed)
    }

    @Test fun `keep is exact and accept appends one space`() {
        val e = Editor(); val c = InputController(trie(), e); c.start()
        c.dispatch(Action.Text("hel")); c.dispatch(Action.Commit)
        c.dispatch(Action.Space); c.dispatch(Action.Text("hel")); c.dispatch(Action.Accept("hello"))
        assertEquals("hel hello ", e.committed)
        assertFalse(c.dispatch(Action.Accept("hello")))
    }

    @Test fun `mixed starts on a complete globe and prunes invalid continuations`() {
        val e = Editor(); val c = InputController(trie(), e); c.start()
        assertEquals(36, c.snapshot().nodes.size)
        assertTrue(c.dispatch(Action.Select("h", true)))
        assertEquals(listOf('e'), c.snapshot().nodes.map { it.letter })
        assertFalse(c.dispatch(Action.Select("z")))
        assertEquals(listOf("He", "Hello"), c.snapshot().predictions)
        val before = c.snapshot()
        e.writable = false
        assertFalse(c.dispatch(Action.Accept("Hello")))
        assertEquals(before, c.snapshot())
        e.writable = true
        assertTrue(c.dispatch(Action.Accept("Hello")))
        assertEquals(1, e.commits)
        assertEquals("Hello ", e.committed)
        assertEquals(36, c.snapshot().nodes.size)
        assertFalse(c.dispatch(Action.Accept("Hello"), before.revision))
    }

    @Test fun `learned spellings create erasable branches`() {
        val c = InputController(trie(), Editor()); c.start()
        c.dispatch(Action.Text("hqra")); c.dispatch(Action.Space)
        c.dispatch(Action.Select("h"))
        assertEquals(setOf('e','q'), c.snapshot().nodes.map { it.letter }.toSet())
        c.setLearning(false)
        assertEquals(listOf('e'), c.snapshot().nodes.map { it.letter })
        c.setLearning(true)
        assertTrue("hqra" in c.snapshot().predictions)
        c.eraseLearning()
        assertFalse("hqra" in c.snapshot().predictions)
    }

    @Test fun `mode changes preserve composition and restrict selections`() {
        val e = Editor(); val c = InputController(trie(), e)
        c.start(Keyboard.LETTERS, " Yes please  \nNo\nYes please")
        assertFalse(c.dispatch(Action.Select("1")))
        c.dispatch(Action.Select("a"))
        c.dispatch(Action.Switch(Keyboard.NUMBERS))
        assertEquals(10, c.snapshot().nodes.size)
        assertFalse(c.dispatch(Action.Select("a")))
        c.dispatch(Action.Select("4"))
        c.dispatch(Action.Switch(Keyboard.HEX))
        assertEquals(16, c.snapshot().nodes.size)
        assertFalse(c.dispatch(Action.Select("G")))
        c.dispatch(Action.Select("F")); c.dispatch(Action.Commit)
        assertEquals("a4F", e.committed)
        c.dispatch(Action.Switch(Keyboard.CUSTOM))
        assertEquals(listOf("Yes please", "No"), c.snapshot().phrases)
        assertFalse(c.dispatch(Action.Phrase("secret")))
        assertTrue(c.dispatch(Action.Phrase("Yes please")))
        assertEquals("a4F Yes please ", e.committed)
        c.setLearning(true, true)
        c.start(Keyboard.CUSTOM)
        assertTrue(c.snapshot().phrases.isEmpty())
        assertFalse(c.dispatch(Action.Switch(Keyboard.BODY)))
    }

    @Test fun `duplicate stale and previous session callbacks are rejected`() {
        val e = Editor(); val c = InputController(trie(), e); c.start()
        val s = c.snapshot(); val key = s.nodes.first().letter.toString()
        assertTrue(c.dispatch(Action.Select(key), s.revision))
        assertFalse(c.dispatch(Action.Select(key), s.revision))
        c.stop(); c.start()
        assertFalse(c.dispatch(Action.Text("wrong editor"), s.revision))
        assertEquals("", c.snapshot().prefix)
    }

    @Test fun `clear only clears composition and external cursor move ends it`() {
        val e = Editor(); val c = InputController(trie(), e); c.start()
        c.dispatch(Action.Text("hello")); c.dispatch(Action.Commit)
        c.dispatch(Action.Text("typo")); c.dispatch(Action.Clear)
        assertEquals("hello", e.committed)
        c.dispatch(Action.Text("there")); val token = c.snapshot().revision
        c.cursorMoved()
        assertEquals("hellothere", e.committed)
        assertFalse(c.dispatch(Action.Text("stale"), token))
    }

    @Test fun `failed editor operations do not advance state or revision`() {
        val e = Editor(); val c = InputController(trie(), e); c.start()
        c.dispatch(Action.Text("he")); val s = c.snapshot(); e.writable = false
        assertFalse(c.dispatch(Action.Commit)); assertFalse(c.dispatch(Action.Text("l")))
        assertEquals(s, c.snapshot())
    }

    @Test fun `concept preserves full emoji and appends to accepted word once`() {
        val t = trie().apply { insertConceptSuite("food", listOf(com.zooptype.ztype.trie.ConceptNode("pizza", "🍕", "Pizza", 10))) }
        val e = Editor(); val c = InputController(t, e); c.start()
        c.dispatch(Action.Text("food")); c.dispatch(Action.Commit)
        assertEquals("food", e.committed)
        c.dispatch(Action.Concept("concept:pizza"))
        assertEquals("food 🍕", e.committed)
        assertFalse(c.dispatch(Action.Concept("concept:pizza")))
        c.dispatch(Action.Space); c.dispatch(Action.Text("hello")); c.dispatch(Action.Commit)
        assertEquals("food 🍕 hello", e.committed)
    }

    @Test fun `space before concept is not duplicated and sequences stay intact`() {
        val emoji = "👨‍👩‍👧‍👦"
        val t = trie().apply { insertConceptSuite("family", listOf(com.zooptype.ztype.trie.ConceptNode("family", emoji, "Family", 10))) }
        val e = Editor(); val c = InputController(t, e); c.start()
        c.dispatch(Action.Text("family")); c.dispatch(Action.Space); c.dispatch(Action.Concept("concept:family"))
        assertEquals("family $emoji", e.committed)
    }

    @Test fun `one committed word pair records exactly one transition`() {
        val t = trie(); val c = InputController(t, Editor()); c.start()
        c.dispatch(Action.Text("hello")); c.dispatch(Action.Space)
        c.dispatch(Action.Text("there")); c.dispatch(Action.Commit)
        assertEquals(1, t.exportBigramData()["hello"]?.get("there"))
        assertEquals(1, t.exportUserData()["there"])
    }

    @Test fun `learning off private fields and erase stop personalization`() {
        val t = trie(); val c = InputController(t, Editor()); c.start(); c.setLearning(false)
        c.dispatch(Action.Text("hello")); c.dispatch(Action.Space)
        assertTrue(t.exportUserData().isEmpty())
        c.setLearning(true, true); c.dispatch(Action.Text("there"))
        assertTrue(c.snapshot().predictions.isEmpty())
        assertEquals(Keyboard.MIXED.keys.toList(), c.snapshot().nodes.map { it.letter })
        c.dispatch(Action.Commit); assertTrue(t.exportUserData().isEmpty())
        c.setLearning(true); c.dispatch(Action.Text("hello")); c.dispatch(Action.Commit)
        assertEquals(1, t.exportUserData()["hello"])
        c.eraseLearning(); assertTrue(t.exportUserData().isEmpty()); assertTrue(t.exportBigramData().isEmpty())
    }

    @Test fun `ranking examines late candidates and can ignore personal boosts`() {
        val t = com.zooptype.ztype.trie.HybridTrie()
        ('a'..'z').forEach { t.insert("a$it", 1) }; t.insert("az", 100)
        assertEquals("az", t.getCompletions("a", 1).single())
        repeat(20) { t.boostFrequency("aa") }
        assertEquals("aa", t.getCompletions("a", 1).single())
        assertEquals("az", t.getCompletions("a", 1, personalize = false).single())
    }

    @Test fun `private input policy covers text numeric and requested no-learning fields`() {
        assertTrue(LearningPolicy.isPrivate(android.text.InputType.TYPE_CLASS_TEXT or android.text.InputType.TYPE_TEXT_VARIATION_PASSWORD, 0))
        assertTrue(LearningPolicy.isPrivate(android.text.InputType.TYPE_CLASS_NUMBER or android.text.InputType.TYPE_NUMBER_VARIATION_PASSWORD, 0))
        assertTrue(LearningPolicy.isPrivate(android.text.InputType.TYPE_CLASS_TEXT, android.view.inputmethod.EditorInfo.IME_FLAG_NO_PERSONALIZED_LEARNING))
        assertFalse(LearningPolicy.isPrivate(android.text.InputType.TYPE_CLASS_TEXT, 0))
    }

    @Test fun `mixed codes stay unrestricted and do not become words`() {
        val t = trie()
        val e = Editor()
        val c = InputController(t, e)
        c.start()
        c.dispatch(Action.Select("2"))
        assertFalse(c.snapshot().focused)
        assertEquals(36, c.snapshot().nodes.size)
        c.dispatch(Action.Select("f"))
        c.dispatch(Action.Space)
        assertEquals("2f ", e.committed)
        assertTrue(t.exportUserData().isEmpty())
    }
}
