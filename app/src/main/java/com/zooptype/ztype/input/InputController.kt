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
        data class Concept(val key: String) : Action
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
    private var previousWord: String? = null
    private var conceptWord: String? = null
    private var conceptNeedsSpace = false
    private var learning = true
    private var sensitive = false
    var density = 26
        set(value) { field = value.coerceAtLeast(1); page = 0; revision++ }

    fun start() { prefix = ""; page = 0; previousWord = null; conceptWord = null; active = true; revision++ }
    fun setLearning(enabled: Boolean, privateField: Boolean = false) {
        learning = enabled && !privateField; sensitive = privateField
        previousWord = null; conceptWord = null; revision++
    }
    fun eraseLearning() { trie.clearLearning(); previousWord = null; conceptWord = null; revision++ }
    private fun recordWord(word: String) {
        conceptWord = word.lowercase()
        conceptNeedsSpace = true
        if (word.isNotEmpty() && word.all { it.isLetter() }) {
            if (learning) {
                trie.boostFrequency(word)
                previousWord?.let { trie.recordBigram(it, word) }
            }
            previousWord = word.lowercase()
        } else previousWord = null
    }
    fun stop() { editor.finish(); prefix = ""; active = false; revision++ }
    fun cursorMoved() { editor.finish(); prefix = ""; page = 0; previousWord = null; conceptWord = null; revision++ }

    fun snapshot(): InputSnapshot {
        val concepts = if (sensitive) emptyList() else
            trie.findNode(prefix.ifEmpty { conceptWord ?: "" })?.children?.values
                ?.filter { it.type == NodeType.CONCEPT }
                ?.sortedWith(compareByDescending<com.zooptype.ztype.trie.TrieNode> { it.frequency }.thenBy { it.conceptLabel })
                ?.map { RenderChoice("concept:${it.conceptLabel}", null, it.conceptEmoji ?: "", NodeType.CONCEPT) }
                ?: emptyList()
        // Private fields must not expose the prefix through changing node order either.
        val predicted = if (sensitive) emptyList() else
            trie.getPredictions(prefix, 100, previousWord, learning).mapNotNull { it.char }
        val letters = (predicted + ('a'..'z')).distinct().map { char ->
            RenderChoice(char.toString(), char, char.toString(), NodeType.ALPHABET)
        }
        val choices = concepts + letters
        val pages = (choices.size + density - 1) / density
        page %= pages.coerceAtLeast(1)
        val nodes = choices.drop(page * density).take(density)
        val predictions = if (prefix.isEmpty() || sensitive) emptyList() else
            trie.getCompletions(prefix, 3, previousWord, learning).map { prefix + it.drop(prefix.length) }
        return InputSnapshot(revision, prefix, nodes, predictions, page, pages, active, concepts, sensitive)
    }

    /** Revision tokens reject stale GL callbacks, duplicate selections and old editor sessions. */
    fun dispatch(action: Action, expectedRevision: Long = revision): Boolean {
        if (!active || expectedRevision != revision) return false
        when (action) {
            is Action.Text -> {
                if (action.text.isEmpty()) return false
                if (!editor.compose(prefix + action.text)) return false
                prefix += action.text
                conceptWord = null
                page = 0
            }
            is Action.Select -> {
                val node = snapshot().nodes.find { it.key == action.key } ?: return false
                return dispatch(if (node.type == NodeType.CONCEPT) Action.Concept(node.key) else Action.Text(node.text), expectedRevision)
            }
            is Action.Accept -> {
                if (action.word !in snapshot().predictions || prefix.isEmpty()) return false
                if (!editor.commit(action.word)) return false
                recordWord(action.word)
                prefix = ""; page = 0
            }
            Action.Commit -> {
                if (prefix.isEmpty()) return false
                if (!editor.commit(prefix)) return false
                recordWord(prefix)
                prefix = ""; page = 0
            }
            Action.Space -> {
                if (!editor.commit(prefix + " ")) return false
                if (prefix.isNotEmpty()) recordWord(prefix)
                conceptNeedsSpace = false
                prefix = ""; page = 0
            }
            is Action.Concept -> {
                val concept = snapshot().concepts.find { it.key == action.key } ?: return false
                val addition = if (prefix.isNotEmpty()) "$prefix ${concept.text}"
                    else (if (conceptNeedsSpace) " " else "") + concept.text
                if (!editor.commit(addition)) return false
                if (prefix.isNotEmpty()) recordWord(prefix)
                prefix = ""; page = 0; conceptWord = null; previousWord = null
            }
            Action.Undo -> {
                if (prefix.isEmpty()) editor.deletePrevious() else {
                    val shorter = prefix.dropLast(Character.charCount(prefix.codePointBefore(prefix.length)))
                    if (!editor.compose(shorter)) return false
                    prefix = shorter
                }
                conceptWord = null; previousWord = null
                page = 0
            }
            Action.Clear -> {
                if (prefix.isEmpty()) return false
                if (!editor.compose("")) return false
                conceptWord = null; previousWord = null
                prefix = ""; page = 0
            }
            Action.More -> page++
            Action.Enter -> {
                if (prefix.isNotEmpty() && !editor.commit(prefix)) return false
                if (prefix.isNotEmpty()) recordWord(prefix)
                prefix = ""; page = 0; conceptWord = null; previousWord = null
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
    val active: Boolean = false,
    val concepts: List<RenderChoice> = emptyList(),
    val sensitive: Boolean = false
)
