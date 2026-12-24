package com.zooptype.ztype.trie

import org.junit.Assert.*
import org.junit.Test

class PredictionTest {
    @Test fun `branch scores combine English personal and contextual frequency without emoji`() {
        val trie = HybridTrie()
        trie.insert("like", 20)
        trie.insert("life", 5)
        trie.insert("look", 12)
        trie.insert("love", 8)
        trie.insertConceptSuite("love", listOf(ConceptNode("heart", "❤️", "Heart", 500)))
        val base = trie.predict("L", null, true)
        assertEquals(listOf('i', 'o'), base.branches.map { it.letter })
        assertEquals(Category.FEELING, base.branches[0].category)
        assertEquals(Category.ACTION, base.branches[1].category)
        assertEquals(0.8f, base.branches[1].weight, 0.001f)
        trie.boostFrequency("love")
        trie.recordBigram("I", "love")
        val personalized = trie.predict("l", "i", true)
        assertEquals("love", personalized.words.first())
        assertEquals('o', personalized.branches.first().letter)
        assertEquals(Category.FEELING, personalized.branches.first().category)
        assertEquals(base, trie.predict("l", "i", false))
    }
}
