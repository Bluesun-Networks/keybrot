package com.zooptype.ztype.trie

/** A branch takes the color of its strongest completion, including personal boosts. */
enum class Category(val label: String, words: String) {
    FEELING("Feelings", "like love happy enjoy hope fear laugh worry wish smile sorry afraid feel feeling feelings sad scared tired lonely miss hate glad nice great wonder"),
    BODY("Body & care", "body hand head arm leg eye foot finger heart face hair mouth skin blood bone shoulder pain doctor hospital health help care medical patient treatment drug disease cold hungry thirsty sleep rest food eat water dinner"),
    TRAVEL("Travel", "travel go going goes went gone come car bus road street drive fly hotel trip land left right home beach move visit walk city town country place area near north south east west station turn arrive train taxi ticket lost direction local away"),
    ACTION("Actions", "look let leave listen live lead lose learn lay read write talk make made get got gets getting gotten use do does doing did done run take took try work play call give gave tell told hear find ask buy send meet put sit see saw seen want start stop open close stand bring change watch build say said says saying speak show think keep know believe wait"),
    PEOPLE("People", "people someone man woman mother father child children family person friend boy girl sister brother parent teacher lawyer leader wife husband son daughter baby kid team group we you she he they"),
    GENERAL("Other words", "");

    private val members = words.split(' ').toSet()

    companion object {
        fun forWord(word: String): Category = entries.firstOrNull { word in it.members } ?: GENERAL
    }
}

data class Branch(val letter: Char, val weight: Float, val category: Category)
data class Prediction(val branches: List<Branch>, val words: List<String>)
