package com.zooptype.ztype.input

import com.zooptype.ztype.trie.Branch
import com.zooptype.ztype.trie.Category
import com.zooptype.ztype.trie.HybridTrie
import com.zooptype.ztype.trie.NodeType

/** Single owner of the Android composing span. Every gesture belongs to one revision. */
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
        data class Select(val key: String, val uppercase: Boolean = false) : Action
        data class Concept(val key: String) : Action
        data class Switch(val keyboard: Keyboard) : Action
        data class Phrase(val text: String) : Action
        data object Commit : Action
        data object Space : Action
        data object Undo : Action
        data object Clear : Action
        data object Enter : Action
    }

    private var prefix = ""
    private var revision = 0L
    private var cached: InputSnapshot? = null
    private var active = false
    private var keyboard = Keyboard.MIXED
    private var custom = Keyboard.DEFAULT_PHRASES
    private var previousWord: String? = null
    private var conceptWord: String? = null
    private var needsSpace = false
    private var learning = true
    private var sensitive = false

    fun start(initial: Keyboard = Keyboard.MIXED, phrases: String = Keyboard.DEFAULT_PHRASES) {
        keyboard = if (sensitive && initial.keys.isEmpty()) Keyboard.MIXED else initial
        custom = phrases
        prefix = ""
        clearContext()
        active = true
        revision++
    }

    private fun clearContext() {
        previousWord = null
        conceptWord = null
        needsSpace = false
    }

    fun setLearning(enabled: Boolean, privateField: Boolean = false) {
        learning = enabled && !privateField
        sensitive = privateField
        clearContext()
        revision++
    }

    fun eraseLearning() {
        trie.clearLearning()
        clearContext()
        revision++
    }

    private fun recordWord(word: String, space: Boolean) {
        conceptWord = word.lowercase()
        needsSpace = !space
        if (keyboard.predicts && word.isNotEmpty() && word.all { it.lowercaseChar() in 'a'..'z' }) {
            if (learning) {
                trie.boostFrequency(word)
                previousWord?.let { trie.recordBigram(it, word) }
            }
            previousWord = word.lowercase()
        } else previousWord = null
    }

    fun stop() {
        if (active) cursorMoved()
        active = false
    }

    fun cursorMoved() {
        editor.finish()
        prefix = ""
        clearContext()
        revision++
    }

    fun snapshot(): InputSnapshot {
        cached?.takeIf { it.revision == revision }?.let { return it }
        val predicting = keyboard.predicts && !sensitive && prefix.all { it.isLetter() || it == '\'' }
        val prediction = if (predicting && prefix.isNotEmpty()) trie.predict(prefix, previousWord, learning) else null
        val concepts = if (!predicting) emptyList() else
            trie.findNode(prefix.ifEmpty { conceptWord ?: "" })?.children?.values
                ?.filter { it.type == NodeType.CONCEPT }
                ?.sortedByDescending { it.frequency }
                ?.map { ConceptChoice("concept:${it.conceptLabel}", it.conceptEmoji.orEmpty()) }.orEmpty()
        return InputSnapshot(
            revision, prefix, keyboard, active, sensitive, prediction != null,
            prediction?.branches ?: keyboard.keys.map { Branch(it, 1f, Category.GENERAL) },
            prediction?.words.orEmpty().map { prefix + it.drop(prefix.length) },
            concepts, if (sensitive) emptyList() else keyboard.phrases(custom)
        ).also { cached = it }
    }

    fun dispatch(action: Action, expectedRevision: Long = revision): Boolean {
        if (!active || expectedRevision != revision) return false
        when (action) {
            is Action.Switch -> {
                if (sensitive && action.keyboard.keys.isEmpty()) return false
                keyboard = action.keyboard
            }
            is Action.Text -> {
                if (action.text.isEmpty() || !editor.compose(prefix + action.text)) return false
                prefix += action.text
                conceptWord = null
            }
            is Action.Select -> {
                val key = snapshot().nodes.find { it.letter.toString() == action.key } ?: return false
                val text = if (action.uppercase) key.letter.uppercase() else action.key
                return dispatch(Action.Text(text), expectedRevision)
            }
            is Action.Accept, Action.Commit, Action.Space, Action.Enter -> {
                if (action is Action.Accept && action.word !in snapshot().predictions) return false
                if (action == Action.Commit && prefix.isEmpty()) return false
                val word = if (action is Action.Accept) action.word else prefix
                val space = action is Action.Accept || action == Action.Space
                val text = word + if (space) " " else ""
                if (text.isNotEmpty() && !editor.commit(text)) return false
                if (word.isNotEmpty()) recordWord(word, space) else needsSpace = false
                prefix = ""
                if (action == Action.Enter) {
                    clearContext()
                    editor.enter()
                }
            }
            is Action.Phrase, is Action.Concept -> {
                val addition = when (action) {
                    is Action.Phrase -> {
                        if (action.text !in snapshot().phrases) return false
                        action.text + " "
                    }
                    is Action.Concept -> snapshot().concepts.find { it.key == action.key }?.text ?: return false
                    else -> error("Unexpected insertion")
                }
                val separator = if (prefix.isNotEmpty() || needsSpace) " " else ""
                if (!editor.commit(prefix + separator + addition)) return false
                if (prefix.isNotEmpty() && action is Action.Concept) recordWord(prefix, false)
                prefix = ""
                clearContext()
            }
            Action.Undo -> {
                if (prefix.isEmpty()) editor.deletePrevious() else {
                    val shorter = prefix.dropLast(Character.charCount(prefix.codePointBefore(prefix.length)))
                    if (!editor.compose(shorter)) return false
                    prefix = shorter
                }
                clearContext()
            }
            Action.Clear -> {
                if (prefix.isNotEmpty() && !editor.compose("")) return false
                clearContext()
                prefix = ""
            }
        }
        revision++
        return true
    }
}

data class ConceptChoice(val key: String, val text: String)

data class InputSnapshot(
    val revision: Long,
    val prefix: String,
    val keyboard: Keyboard,
    val active: Boolean,
    val sensitive: Boolean,
    val focused: Boolean,
    val nodes: List<Branch>,
    val predictions: List<String>,
    val concepts: List<ConceptChoice>,
    val phrases: List<String>
)
