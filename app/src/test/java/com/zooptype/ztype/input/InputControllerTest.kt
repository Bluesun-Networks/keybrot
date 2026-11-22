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

    @Test fun `keep and accept are different operations without implicit spaces`() {
        val e = Editor(); val c = InputController(trie(), e); c.start()
        c.dispatch(Action.Text("hel")); c.dispatch(Action.Commit)
        c.dispatch(Action.Space); c.dispatch(Action.Text("hel")); c.dispatch(Action.Accept("hello"))
        assertEquals("hel hello", e.committed)
        assertFalse(c.dispatch(Action.Accept("hello")))
    }

    @Test fun `density pagination preserves all alphabet choices`() {
        val c = InputController(trie(), Editor()); c.start(); c.density = 5
        val seen = mutableSetOf<String>()
        repeat(c.snapshot().pages) { seen += c.snapshot().nodes.map { it.key }; c.dispatch(Action.More) }
        assertEquals(('a'..'z').map { it.toString() }.toSet(), seen)
    }

    @Test fun `duplicate stale and previous session callbacks are rejected`() {
        val e = Editor(); val c = InputController(trie(), e); c.start()
        val s = c.snapshot(); val key = s.nodes.first().key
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
        assertEquals(('a'..'z').map { it.toString() }, c.snapshot().nodes.map { it.text })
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
}
