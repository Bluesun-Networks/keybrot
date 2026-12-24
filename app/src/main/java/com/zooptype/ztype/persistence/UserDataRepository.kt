package com.zooptype.ztype.persistence

import android.content.Context
import android.content.SharedPreferences
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken

/** Local keyboard preferences and separately erasable learned counts. */
class UserDataRepository(context: Context) {

    val preferences: SharedPreferences = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    private val prefs get() = preferences

    init {
        // Preserve preferences written by the old settings activity, once only.
        if (!prefs.getBoolean("settings_migrated", false)) {
            val old = context.getSharedPreferences(context.packageName + "_preferences", Context.MODE_PRIVATE)
            val edit = prefs.edit()
            for (key in listOf(KEY_THEME, KEY_HAPTICS, KEY_HAPTIC_INTENSITY, KEY_ADAPTIVE)) {
                if (!prefs.contains(key)) when (val value = old.all[key]) {
                    is String -> edit.putString(key, value)
                    is Boolean -> edit.putBoolean(key, value)
                    is Int -> edit.putInt(key, value)
                }
            }
            edit.putBoolean("settings_migrated", true).apply()
        }
    }

    fun learningGeneration(): Long = prefs.getLong(KEY_GENERATION, 0)


    private val gson = Gson()

    // --- Word Frequency ---

    fun saveWordFrequencies(frequencies: Map<String, Int>) {
        val json = gson.toJson(frequencies)
        prefs.edit().putString(KEY_WORD_FREQ, json).apply()
    }

    fun loadWordFrequencies(): Map<String, Int> {
        val json = prefs.getString(KEY_WORD_FREQ, null) ?: return emptyMap()
        val type = object : TypeToken<Map<String, Int>>() {}.type
        return try {
            gson.fromJson(json, type) ?: emptyMap()
        } catch (e: Exception) {
            emptyMap()
        }
    }

    // --- Bigram Data ---

    fun saveBigramData(bigrams: Map<String, Map<String, Int>>) {
        val json = gson.toJson(bigrams)
        prefs.edit().putString(KEY_BIGRAMS, json).apply()
    }

    fun loadBigramData(): Map<String, Map<String, Int>> {
        val json = prefs.getString(KEY_BIGRAMS, null) ?: return emptyMap()
        val type = object : TypeToken<Map<String, Map<String, Int>>>() {}.type
        return try {
            gson.fromJson(json, type) ?: emptyMap()
        } catch (e: Exception) {
            emptyMap()
        }
    }

    // --- Settings Convenience ---

    fun getHapticsEnabled(): Boolean = prefs.getBoolean(KEY_HAPTICS, true)
    fun setHapticsEnabled(enabled: Boolean) = prefs.edit().putBoolean(KEY_HAPTICS, enabled).apply()

    fun getHapticIntensity(): Float = prefs.getInt(KEY_HAPTIC_INTENSITY, 80) / 100f
    fun setHapticIntensity(intensity: Float) = prefs.edit().putInt(KEY_HAPTIC_INTENSITY, (intensity * 100).toInt()).apply()

    fun getAdaptiveLearning(): Boolean = prefs.getBoolean(KEY_ADAPTIVE, true)
    fun setAdaptiveLearning(enabled: Boolean) = prefs.edit().putBoolean(KEY_ADAPTIVE, enabled).apply()

    /**
     * Clear all user learning data.
     */
    fun clearLearningData() {
        prefs.edit()
            .remove(KEY_WORD_FREQ)
            .remove(KEY_BIGRAMS)
            .putLong(KEY_GENERATION, learningGeneration() + 1)
            .apply()
    }

    companion object {
        const val PREFS_NAME = "keybrot_user_data"
        const val KEY_GENERATION = "learning_generation"
        private const val KEY_WORD_FREQ = "word_frequencies"
        private const val KEY_BIGRAMS = "bigram_data"
        private const val KEY_THEME = "theme"
        private const val KEY_HAPTICS = "haptics_enabled"
        private const val KEY_HAPTIC_INTENSITY = "haptic_intensity"
        private const val KEY_ADAPTIVE = "adaptive_learning"
    }
}
