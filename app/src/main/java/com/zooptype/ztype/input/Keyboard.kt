package com.zooptype.ztype.input

private const val ABC = "abcdefghijklmnopqrstuvwxyz"
private const val DIGITS = "1234567890"

enum class Keyboard(val label: String, val keys: String = "") {
    LETTERS("Letters", ABC),
    MIXED("ABC 123", ABC + DIGITS),
    NUMBERS("Numbers", DIGITS),
    HEX("Hex", "0123456789ABCDEF"),
    BODY("Body & feelings"),
    TRAVEL("Travel"),
    CUSTOM("My phrases");

    val predicts get() = this == LETTERS || this == MIXED

    fun phrases(custom: String): List<String> = when (this) {
        BODY -> listOf(
            "I need help", "I'm in pain", "I'm thirsty", "I'm hungry",
            "I'm scared", "I'm tired", "I need the toilet", "I feel better"
        )
        TRAVEL -> listOf(
            "Where is the station?", "I need a taxi", "How much is it?", "I'm lost",
            "Where is the exit?", "I need a ticket", "Where is the toilet?", "Thank you"
        )
        CUSTOM -> custom.lineSequence().map { it.trim() }.filter { it.isNotEmpty() }.distinct().toList()
        else -> emptyList()
    }

    companion object {
        const val DEFAULT_PHRASES = "Yes\nNo\nPlease wait\nThank you"
        fun named(value: String?) = entries.find { it.name == value } ?: MIXED
    }
}
