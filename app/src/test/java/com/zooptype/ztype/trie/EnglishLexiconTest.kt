package com.zooptype.ztype.trie

import com.google.gson.Gson
import org.junit.Assert.*
import org.junit.Test
import java.io.File

class EnglishLexiconTest {
    private val assets = File("src/main/assets")
    private val lexicon = File(assets, "english.kbd").inputStream().use { EnglishLexicon(it) }
    private val core = File(assets, "dictionary.json").reader().use {
        Gson().fromJson(it, Array<DictionaryEntry>::class.java)
    }

    @Test fun expandedVocabularyIsAvailableWithoutLearning() {
        val trie = HybridTrie().apply {
            english = lexicon
            core.forEach { insert(it.word, it.frequency) }
        }
        assertTrue(lexicon.size > 140_000)
        assertTrue(core.none { lexicon.frequency(it.word) > 0 })
        for (word in listOf("groceries", "keyboard", "dictionaries", "screenshot", "charging", "swimming",
            "pharmacy", "didn't", "don't", "we're", "colour", "color", "travelled", "traveled", "keybrot")) {
            assertTrue(word, lexicon.frequency(word) > 0 || core.any { it.word == word })
            for (length in 1 until word.length) {
                val prefix = word.take(length)
                val next = trie.predict(prefix, null, false).branches
                assertTrue("Missing continuation of $prefix in $word", next.any { it.letter == word[length] })
            }
        }
        assertEquals(listOf("like", "look", "love"), trie.getCompletions("L"))
        assertEquals("did", trie.getCompletions("di").first())
        assertTrue(trie.getCompletions("zzzzzzz").isEmpty())
    }

    @Test fun compactRankingMatchesExhaustiveRankingWithAndWithoutPersonalization() {
        val indexed = HybridTrie().apply { english = lexicon }
        val exhaustive = HybridTrie()
        val prefixes = listOf("di", "gro", "key", "don", "zz")
        core.forEach {
            indexed.insert(it.word, it.frequency)
            exhaustive.insert(it.word, it.frequency)
        }
        for (i in 0 until lexicon.size) {
            val word = lexicon.spelling(i)
            if (prefixes.any { word.startsWith(it) }) exhaustive.insert(word, lexicon.frequency(word))
        }
        for (trie in listOf(indexed, exhaustive)) {
            repeat(20) { trie.recordBigram("the", "dictionary") }
            for (word in listOf("disassembling", "groceries", "keyboards", "donut", "zzcustom", "did")) {
                repeat(12) { trie.boostFrequency(word) }
                trie.recordBigram("the", word)
            }
        }
        for (prefix in prefixes) for (limit in listOf(0, 1, 3, 12)) for (learn in listOf(true, false)) {
            assertEquals("$prefix, $limit, $learn", exhaustive.predict(prefix, "the", learn, limit),
                indexed.predict(prefix, "the", learn, limit))
        }
        indexed.clearLearning()
        assertFalse("zzcustom" in indexed.getCompletions("zz"))
    }
}
