package com.zooptype.ztype.sphere

import android.content.SharedPreferences
import com.zooptype.ztype.trie.Category

enum class Palette(val title: String, val background: Int, val panel: Int, val accent: Int) {
    CYBER_LUMINESCENT("Lagoon", 0xff08151e.toInt(), 0xff152b39.toInt(), 0xff6cebd6.toInt()),
    GLASSMORPHIC("Iris", 0xff131225.toInt(), 0xff2a2845.toInt(), 0xffbfb3ff.toInt()),
    SOLARIZED("Dusk", 0xff201821.toInt(), 0xff392b37.toInt(), 0xffffbe86.toInt())
}

class Appearance(prefs: SharedPreferences) {
    val palette = Palette.entries.find { it.name == prefs.getString("theme", null) } ?: Palette.CYBER_LUMINESCENT
    val dim = prefs.getInt("dimming", 52) / 100f
    val keyScale = prefs.getInt("key_scale", 100) / 100f
    val curvature = Curvature(prefs.getInt("curvature", Curvature.DEFAULT))
    val spin = prefs.getInt("spin", 100) / 100f
    val reduced = prefs.getBoolean("reduced_motion", false)
    val grid = prefs.getBoolean("grid", true)
    val links = prefs.getBoolean("links", true)
    val categories = prefs.getBoolean("categories", true)
    val glow = prefs.getInt("glow", 70) / 100f
    val size = prefs.getInt("sphere_height", 350)

    fun color(category: Category): Int = if (!categories) palette.accent else categoryColor(category)

    fun categoryColor(category: Category): Int = when (category) {
        Category.FEELING -> 0xffff90bd.toInt()
        Category.BODY -> 0xffffc27a.toInt()
        Category.TRAVEL -> 0xff7dbaff.toInt()
        Category.ACTION -> 0xff68e5c5.toInt()
        Category.PEOPLE -> 0xffc9a0ff.toInt()
        Category.GENERAL -> 0xffc6dbe9.toInt()
    }
}
