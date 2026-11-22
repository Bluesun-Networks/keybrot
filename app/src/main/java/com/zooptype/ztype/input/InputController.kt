package com.zooptype.ztype.input

import com.zooptype.ztype.trie.HybridTrie
import com.zooptype.ztype.trie.NodeType

/** The only owner of text/navigation state. Called exclusively by the IME main thread. */
class InputController(private val trie: HybridTrie, private val editor: Editor) {
    interface Editor {
        fun compose(text: String): Boolean
        fun commit(text: String): Boolean
        fun finish()
        fun deletePrevious()
        fun enter()
    }

    sealed interface Action {
        data class Text(val text: String) : Action
        data class Accept(val word: String) : Action
        data class Select(val key: String) : Action
        data object Commit : Action
        data object Space : Action
        data object Undo : Action
        data object Clear : Action
        data object More : Action
        data object Enter : Action
    }

    private var prefix = ""
    private var revision = 0L
    private var active = false
    private var page = 0
    var density = 26
        set(value) { field = value.coerceAtLeast(1); page = 0; revision++ }

    fun start() { prefix = ""; page = 0; active = true; revision++ }
    fun stop() { editor.finish(); prefix = ""; active = false; revision++ }
    fun cursorMoved() { editor.finish(); prefix = ""; page = 0; revision++ }

    fun snapshot(): InputSnapshot {
        val predicted = trie.getPredictions(prefix, 100).mapNotNull { it.char }
        val letters = (predicted + ('a'..'z')).distinct()
        val pages = (letters.size + density - 1) / density
        page %= pages.coerceAtLeast(1)
        val nodes = letters.drop(page * density).take(density).map { char ->
            RenderChoice(char.toString(), char, char.toString(), NodeType.ALPHABET)
        }
        val predictions = if (prefix.isEmpty()) emptyList() else
            trie.findNode(prefix)?.getReachableWords(prefix, 3)?.map { it.first } ?: emptyList()
        return InputSnapshot(revision, prefix, nodes, predictions, page, pages, active)
    }

    /** Revision tokens reject stale GL callbacks, duplicate selections and old editor sessions. */
    fun dispatch(action: Action, expectedRevision: Long = revision): Boolean {
        if (!active || expectedRevision != revision) return false
        when (action) {
            is Action.Text -> {
                if (action.text.isEmpty()) return false
                if (!editor.compose(prefix + action.text)) return false
                prefix += action.text
                page = 0
            }
            is Action.Select -> {
                val node = snapshot().nodes.find { it.key == action.key } ?: return false
                return dispatch(Action.Text(node.text), expectedRevision)
            }
            is Action.Accept -> {
                if (action.word !in snapshot().predictions || prefix.isEmpty()) return false
                if (!editor.commit(action.word)) return false
                prefix = ""; page = 0
            }
            Action.Commit -> {
                if (prefix.isEmpty()) return false
                if (!editor.commit(prefix)) return false
                prefix = ""; page = 0
            }
            Action.Space -> {
                if (!editor.commit(prefix + " ")) return false
                prefix = ""; page = 0
            }
            Action.Undo -> {
                if (prefix.isEmpty()) editor.deletePrevious() else {
                    val shorter = prefix.dropLast(Character.charCount(prefix.codePointBefore(prefix.length)))
                    if (!editor.compose(shorter)) return false
                    prefix = shorter
                }
                page = 0
            }
            Action.Clear -> {
                if (!editor.compose("")) return false
                prefix = ""; page = 0
            }
            Action.More -> page++
            Action.Enter -> {
                if (prefix.isNotEmpty() && !editor.commit(prefix)) return false
                prefix = ""; page = 0
                editor.enter()
            }
        }
        revision++
        return true
    }
}

/** Detached immutable values; the GL thread never reads the mutable trie or editor. */
data class RenderChoice(val key: String, val char: Char?, val text: String, val type: NodeType) {
    fun displayChar(): Char = char ?: ' '
    fun displayString(): String = text
}

data class InputSnapshot(
    val revision: Long = 0,
    val prefix: String = "",
    val nodes: List<RenderChoice> = emptyList(),
    val predictions: List<String> = emptyList(),
    val page: Int = 0,
    val pages: Int = 1,
    val active: Boolean = false
)
