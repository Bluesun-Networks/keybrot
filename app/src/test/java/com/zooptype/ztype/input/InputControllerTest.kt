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
}
