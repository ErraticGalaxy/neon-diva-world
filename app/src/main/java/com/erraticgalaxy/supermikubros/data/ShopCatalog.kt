package com.erraticgalaxy.supermikubros.data

import com.erraticgalaxy.supermikubros.audio.MusicTrack

/** Shop tabs. Each cosmetic category is its own equip slot (one item equipped per slot). */
enum class ShopCategory(val label: String, val icon: String) {
    SONGS("SONGS", "🎵"),
    ACCESSORIES("LOOKS", "🎀"),
    DYES("DYES", "🎨"),
    TRAILS("TRAILS", "✨"),
    THEMES("THEMES", "🖼")
}

/**
 * Every purchasable item in the Diva Shop. Prices are in Diva Points (DP).
 * Items with price 0 are owned from the start (e.g. the Classic UI theme).
 */
enum class ShopItem(
    val id: String,
    val category: ShopCategory,
    val title: String,
    val description: String,
    val price: Int,
    val accentHex: String,
    val music: MusicTrack? = null
) {
    // --- SONGS (equip as Menu music and/or Stage music) ---
    SONG_POP_PARTY(
        "song_pop_party", ShopCategory.SONGS, "Miku Pop Party",
        "High-energy chiptune pop anthem with a \"Mi-ku! Mi-ku!\" chant hook.",
        900, "#39C5BB", MusicTrack.POP_PARTY
    ),
    SONG_TWIN_DRILL(
        "song_twin_drill", ShopCategory.SONGS, "Twin-Drill Turbo",
        "Teto's crunchy, fast D-minor synth-rock shred.",
        700, "#E11D48", MusicTrack.TWIN_DRILL_TURBO
    ),
    SONG_SAKURA(
        "song_sakura", ShopCategory.SONGS, "Sakura Moonlight",
        "A dreamy, sparkly night-time idol ballad.",
        600, "#F472B6", MusicTrack.SAKURA_MOONLIGHT
    ),

    // --- ACCESSORIES (drawn on the diva's head/face) ---
    ACC_CAT_EARS("acc_cat_ears", ShopCategory.ACCESSORIES, "Neko Ears", "Fluffy cat-ear headband. Nya~!", 350, "#F9A8D4"),
    ACC_HEADPHONES("acc_headphones", ShopCategory.ACCESSORIES, "Studio Headphones", "Glowing teal producer headphones.", 450, "#2DD4BF"),
    ACC_SHADES("acc_shades", ShopCategory.ACCESSORIES, "Cool Shades", "Pixel sunglasses. Too cool for Glitch-Bots.", 300, "#94A3B8"),
    ACC_TIARA("acc_tiara", ShopCategory.ACCESSORIES, "Star Tiara", "Golden idol tiara with a pink gem.", 600, "#FFD54F"),
    ACC_SANTA("acc_santa", ShopCategory.ACCESSORIES, "Holiday Hat", "Festive red hat with a fluffy white brim.", 400, "#EF4444"),

    // --- OUTFIT DYES (recolor the outfit) ---
    DYE_SNOW("dye_snow", ShopCategory.DYES, "Snow Diva", "Icy white & sky-blue winter outfit.", 300, "#7DD3FC"),
    DYE_SAKURA("dye_sakura", ShopCategory.DYES, "Sakura Bloom", "Soft cherry-blossom pinks.", 300, "#F472B6"),
    DYE_MIDNIGHT("dye_midnight", ShopCategory.DYES, "Midnight Idol", "Deep indigo with violet sparkle trim.", 400, "#7C3AED"),
    DYE_GOLD("dye_gold", ShopCategory.DYES, "Golden Star", "Shining gold encore costume.", 600, "#F59E0B"),

    // --- TRAILS (particles behind the diva while playing) ---
    TRAIL_NOTES("trail_notes", ShopCategory.TRAILS, "Music Notes", "Leave teal & pink music notes as you run.", 450, "#39C5BB"),
    TRAIL_SAKURA("trail_sakura", ShopCategory.TRAILS, "Sakura Petals", "Cherry petals drift behind you.", 450, "#F9A8D4"),
    TRAIL_STARDUST("trail_stardust", ShopCategory.TRAILS, "Stardust", "Twinkling golden sparkles.", 550, "#FFD54F"),
    TRAIL_RAINBOW("trail_rainbow", ShopCategory.TRAILS, "Rainbow Rush", "A full-spectrum rainbow streak.", 800, "#A78BFA"),

    // --- UI THEMES (menu backgrounds) ---
    THEME_CLASSIC("theme_classic", ShopCategory.THEMES, "Miku Classic", "The original twilight navy look.", 0, "#39C5BB"),
    THEME_SAKURA("theme_sakura", ShopCategory.THEMES, "Sakura Blossom", "Warm rose & plum menus.", 350, "#F472B6"),
    THEME_CRIMSON("theme_crimson", ShopCategory.THEMES, "Teto Crimson", "Bold crimson-red menus.", 350, "#E11D48"),
    THEME_GALAXY("theme_galaxy", ShopCategory.THEMES, "Midnight Galaxy", "Deep-space violet menus.", 450, "#8B5CF6"),
    THEME_SNOW("theme_snow", ShopCategory.THEMES, "Snow Festival", "Frosty winter-blue menus.", 450, "#7DD3FC");

    companion object {
        fun fromId(id: String?): ShopItem? = entries.firstOrNull { it.id == id }
        fun inCategory(category: ShopCategory): List<ShopItem> = entries.filter { it.category == category }
    }
}

/** Pure Diva Point (DP) reward formulas, kept separate so they are unit-testable. */
object DivaPoints {
    const val WELCOME_BONUS = 500
    const val STAGE_CLEAR_BONUS = 50
    const val PER_STAR_NOTE = 40

    /** DP for clearing a stage: flat bonus + score earned in that stage / 40 + 40 per Star Note. */
    fun forStageClear(stageScore: Int, starNotesCollected: Int): Int =
        STAGE_CLEAR_BONUS + stageScore.coerceAtLeast(0) / 40 + starNotesCollected.coerceIn(0, 3) * PER_STAR_NOTE

    /** Small consolation reward on Game Over so every run earns something. */
    fun forGameOver(stageScore: Int): Int = 10 + stageScore.coerceAtLeast(0) / 100

    /** Mini-game reward: score / 100 (Sky Hop scores ~100 per meter), at least 5 DP. */
    fun forMiniGame(score: Int): Int = (score.coerceAtLeast(0) / 100).coerceAtLeast(5)
}
