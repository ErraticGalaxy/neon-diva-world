package com.erraticgalaxy.supermikubros.studio

/**
 * Core data models, brush catalog, coloring pages, PENUP-inspired Live Drawing lessons,
 * symmetry modes, and curated palettes for Diva Studio Pro 2.0.
 */

enum class StudioTool(val label: String, val icon: String, val supportsSize: Boolean = true, val supportsOpacity: Boolean = true) {
    INK_PEN("INK", "✒"),
    WATERCOLOR("WATER", "🖌"),
    AIRBRUSH("AIR", "💨"),
    CRAYON("CRAYON", "🖍"),
    NEON("NEON", "✨"),
    GLITTER("GLITTER", "✦"),
    PIXEL("PIXEL", "▦"),
    RAINBOW("RAINBOW", "🌈"),
    SMUDGE("SMUDGE", "💧", supportsOpacity = true),
    FILL("FILL", "🪣", supportsSize = false, supportsOpacity = false),
    EYEDROPPER("PICK", "💉", supportsSize = false, supportsOpacity = false),
    STAMP("STAMP", "⭐", supportsOpacity = false),
    ERASER("ERASE", "⌫", supportsOpacity = true)
}

enum class SymmetryMode(val label: String, val shortIcon: String) {
    OFF("Off", "🪞 OFF"),
    VERTICAL("Mirror ┃", "🪞 ┃"),
    HORIZONTAL("Mirror ━", "🪞 ━"),
    QUAD("4-Way ╋", "🪞 ╋"),
    MANDALA_6("Mandala ✳", "✳ 6×")
}

enum class ColoringPage(val label: String, val icon: String, val subtitle: String) {
    BLANK("Blank Canvas", "📄", "Freehand drawing & Live Lessons"),
    CHIBI_MIKU("Chibi Miku", "🎤", "Iconic twin-tails, headset & tie"),
    TETO_DRILLS("Kasane Teto", "🎀", "Spiral twin-drills & ribbon charm"),
    KAGAMINE_RIN("Kagamine Rin", "🍊", "Big head-bow, sailor collar & wand"),
    MEGURINE_LUKA("Megurine Luka", "🦋", "Flowing waves, butterflies & mic"),
    MELODY_CASTLE("Melody Castle", "🏰", "Turrets, musical arch & rainbow"),
    IDOL_STAGE("Idol Stage", "⭐", "Spotlights, speakers & star dome"),
    LEEK_BENTO("Leek & Synth", "🥬", "Kawaii leek, synth keys & sweets")
}

enum class LiveLesson(
    val title: String,
    val icon: String,
    val steps: List<String>
) {
    DRAW_MIKU(
        title = "Draw Chibi Miku",
        icon = "🎤",
        steps = listOf(
            "Step 1/6: Sketch the head circle & chin guide.",
            "Step 2/6: Add bangs & bright anime eyes.",
            "Step 3/6: Sweep the flowing twin-tails out wide.",
            "Step 4/6: Add square hair ties & headset.",
            "Step 5/6: Draw the collar, tie & pleated skirt.",
            "Step 6/6: Color, shade with Airbrush & add Glitter!"
        )
    ),
    DRAW_TETO(
        title = "Draw Kasane Teto",
        icon = "🎀",
        steps = listOf(
            "Step 1/6: Sketch the round head & cute cheeks.",
            "Step 2/6: Draw bangs & playful winking smile.",
            "Step 3/6: Stack the spiral twin-drill curls!",
            "Step 4/6: Add twin hair ribbons on top.",
            "Step 5/6: Sketch the collar jacket & cuffs.",
            "Step 6/6: Shade Crimson red & add sparkles!"
        )
    ),
    DRAW_CONCERT_MIC(
        title = "Draw Idol Star & Mic",
        icon = "⭐",
        steps = listOf(
            "Step 1/5: Sketch the giant 5-point concert star.",
            "Step 2/5: Draw the slanted stage microphone.",
            "Step 3/5: Add ribbon streamers & sound waves.",
            "Step 4/5: Float music notes around the star.",
            "Step 5/5: Light it up with Neon Glow & Glitter!"
        )
    )
}

enum class StudioStamp(val label: String, val icon: String) {
    MIKU("Miku", "🎤"),
    TETO("Teto", "🎀"),
    RIN("Rin", "🍊"),
    LUKA("Luka", "🦋"),
    STAR("Star", "★"),
    HEART("Heart", "♥"),
    NOTE("Note", "♫"),
    SAKURA("Sakura", "✿")
}

enum class StudioPaper(val label: String, val bgColor: Int, val inkColor: Int, val showGrid: Boolean = false) {
    PAPER("Paper", 0xFFFFFDF7.toInt(), 0xFF181A2A.toInt()),
    WARM_SKETCH("Sketch", 0xFFF7EFE0.toInt(), 0xFF2B2118.toInt()),
    NIGHT("Night", 0xFF0E1328.toInt(), 0xFFE2E8F0.toInt()),
    SKY("Sky", 0xFFE0F2FE.toInt(), 0xFF181A2A.toInt()),
    SAKURA("Sakura", 0xFFFDF2F8.toInt(), 0xFF2A1228.toInt())
}

enum class StudioPalette(val label: String, val colors: IntArray) {
    VOCALOID_NEON(
        "Vocaloid Neon",
        intArrayOf(
            0xFF39C5BB.toInt(), 0xFF63FFF4.toInt(), 0xFF38BDF8.toInt(), 0xFF2563EB.toInt(),
            0xFFFF4D8D.toInt(), 0xFFF472B6.toInt(), 0xFFE63956.toInt(), 0xFFFB7185.toInt(),
            0xFFFF9F1C.toInt(), 0xFFFFD54F.toInt(), 0xFF4ADE80.toInt(), 0xFF10B981.toInt(),
            0xFFA78BFA.toInt(), 0xFFC084FC.toInt(), 0xFFFFFFFF.toInt(), 0xFF1E293B.toInt()
        )
    ),
    PASTEL_SAKURA(
        "Pastel Sakura",
        intArrayOf(
            0xFFFFC8DD.toInt(), 0xFFFFAFCC.toInt(), 0xFFBDE0FE.toInt(), 0xFFA2D2FF.toInt(),
            0xFFCDB4DB.toInt(), 0xFFE0AAFF.toInt(), 0xFFFFF3B0.toInt(), 0xFFFFE5B4.toInt(),
            0xFFB8F2E6.toInt(), 0xFF98F5E1.toInt(), 0xFFFFD6A5.toInt(), 0xFFFFADAD.toInt(),
            0xFFFDF0D5.toInt(), 0xFFE2ECE9.toInt(), 0xFFFFFFFF.toInt(), 0xFF4A4E69.toInt()
        )
    ),
    ANIME_PORTRAIT(
        "Anime Skin & Hair",
        intArrayOf(
            0xFFFFF1E6.toInt(), 0xFFFFE0CC.toInt(), 0xFFF9C8A6.toInt(), 0xFFE8A87C.toInt(),
            0xFFC68642.toInt(), 0xFF8D5524.toInt(), 0xFFFFB5C2.toInt(), 0xFFEF6F82.toInt(),
            0xFF00B4B0.toInt(), 0xFF0F766E.toInt(), 0xFFD62839.toInt(), 0xFF7F1D1D.toInt(),
            0xFFFACC15.toInt(), 0xFFEA580C.toInt(), 0xFF334155.toInt(), 0xFF0F172A.toInt()
        )
    ),
    RETRO_16BIT(
        "Retro 16-Bit",
        intArrayOf(
            0xFFEF4444.toInt(), 0xFFF97316.toInt(), 0xFFFACC15.toInt(), 0xFF84CC16.toInt(),
            0xFF22C55E.toInt(), 0xFF14B8A6.toInt(), 0xFF06B6D4.toInt(), 0xFF3B82F6.toInt(),
            0xFF6366F1.toInt(), 0xFF8B5CF6.toInt(), 0xFFD946EF.toInt(), 0xFFEC4899.toInt(),
            0xFFF8FAFC.toInt(), 0xFF94A3B8.toInt(), 0xFF475569.toInt(), 0xFF020617.toInt()
        )
    )
}

data class StudioBrushState(
    var tool: StudioTool = StudioTool.INK_PEN,
    var color: Int = 0xFF39C5BB.toInt(),
    var sizePx: Float = 14f,
    var opacity: Float = 1.0f,
    var symmetry: SymmetryMode = SymmetryMode.OFF,
    var stamp: StudioStamp = StudioStamp.MIKU,
    var autoExpandFill: Boolean = true,
    var showGridOverlay: Boolean = false
)
