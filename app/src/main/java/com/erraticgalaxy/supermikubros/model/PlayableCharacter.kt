package com.erraticgalaxy.supermikubros.model

import android.graphics.Color

enum class CharacterPerk {
    BALANCED_LEEK,       // Miku: Classic balanced Mario physics + twin-bounce leek shots
    DRILL_DOUBLE_JUMP,   // Teto: Mid-air twin-drill double jump!
    SUPER_HIGH_JUMP,     // Rin: Extra-high jump + springy enemy bounce
    FLOATY_AIR_GLIDE,    // Luka: Hold Jump in mid-air to gracefully glide
    POWER_STOMP_SHIELD,  // Meiko: Stomp triggers shockwave + starts stages with Super form
    SPEED_RAPID_FIRE,    // Gumi: Fast dash speed + rapid-fire carrot lasers
    STARLIGHT_HOVER,     // IA: Low-gravity starlight hover while holding Jump
    TURBO_SPRINT         // Neru: Fastest top run speed + ultra-snappy traction
}

enum class HairStyle {
    TWIN_TAILS,          // Miku
    TWIN_DRILLS,         // Teto
    SHORT_BOB_BOW,       // Rin
    LONG_FLOWING,        // Luka
    SHORT_BOB,           // Meiko
    MEDIUM_GOGGLES,      // Gumi
    LONG_STARLIGHT,      // IA
    SIDE_PONYTAIL        // Neru
}

enum class PlayableCharacter(
    val id: String,
    val displayName: String,
    val shortName: String,
    val title: String,
    val abilityName: String,
    val abilityDescription: String,
    val perk: CharacterPerk,
    val hairStyle: HairStyle,
    val hairColor: Int,
    val hairShade: Int,
    val accentColor: Int,
    val outfitPrimary: Int,
    val outfitSecondary: Int,
    val eyeColor: Int,
    val projectileName: String,
    val projectileColor: Int,
    val speedStat: Int,        // 1..5
    val jumpStat: Int,         // 1..5
    val powerStat: Int,        // 1..5
    val speedMultiplier: Float,
    val jumpMultiplier: Float,
    val gravityMultiplier: Float,
    val maxAirJumps: Int,
    val canGlide: Boolean,
    val fireCooldownSec: Float
) {
    MIKU(
        id = "miku",
        displayName = "Hatsune Miku",
        shortName = "MIKU",
        title = "Virtual Diva #01",
        abilityName = "Resonant Leek",
        abilityDescription = "Balanced classic Mario physics & bouncing leek projectiles.",
        perk = CharacterPerk.BALANCED_LEEK,
        hairStyle = HairStyle.TWIN_TAILS,
        hairColor = Color.parseColor("#39C5BB"),
        hairShade = Color.parseColor("#1A8A83"),
        accentColor = Color.parseColor("#FF4D8D"),
        outfitPrimary = Color.parseColor("#DDE4EC"),
        outfitSecondary = Color.parseColor("#242938"),
        eyeColor = Color.parseColor("#39C5BB"),
        projectileName = "Leek",
        projectileColor = Color.parseColor("#6CE87A"),
        speedStat = 4,
        jumpStat = 4,
        powerStat = 4,
        speedMultiplier = 1.00f,
        jumpMultiplier = 1.00f,
        gravityMultiplier = 1.00f,
        maxAirJumps = 0,
        canGlide = false,
        fireCooldownSec = 0.28f
    ),
    TETO(
        id = "teto",
        displayName = "Kasane Teto",
        shortName = "TETO",
        title = "Twin-Drill Chimera #0401",
        abilityName = "Drill Double-Jump",
        abilityDescription = "Unleashes a mid-air Twin-Drill second jump & baguette bolts!",
        perk = CharacterPerk.DRILL_DOUBLE_JUMP,
        hairStyle = HairStyle.TWIN_DRILLS,
        hairColor = Color.parseColor("#E63956"),
        hairShade = Color.parseColor("#9C1A32"),
        accentColor = Color.parseColor("#FFD166"),
        outfitPrimary = Color.parseColor("#2E3446"),
        outfitSecondary = Color.parseColor("#E63956"),
        eyeColor = Color.parseColor("#E63956"),
        projectileName = "Baguette",
        projectileColor = Color.parseColor("#F4B942"),
        speedStat = 4,
        jumpStat = 5,
        powerStat = 4,
        speedMultiplier = 1.03f,
        jumpMultiplier = 0.96f,
        gravityMultiplier = 1.00f,
        maxAirJumps = 1,
        canGlide = false,
        fireCooldownSec = 0.26f
    ),
    RIN(
        id = "rin",
        displayName = "Kagamine Rin",
        shortName = "RIN",
        title = "Electro Pop Star #02",
        abilityName = "High-Note Leap",
        abilityDescription = "Highest single jump & super-springy bounce off stomped foes.",
        perk = CharacterPerk.SUPER_HIGH_JUMP,
        hairStyle = HairStyle.SHORT_BOB_BOW,
        hairColor = Color.parseColor("#FFD93D"),
        hairShade = Color.parseColor("#D99B00"),
        accentColor = Color.parseColor("#FFFFFF"),
        outfitPrimary = Color.parseColor("#F8FAFC"),
        outfitSecondary = Color.parseColor("#252836"),
        eyeColor = Color.parseColor("#3B82F6"),
        projectileName = "Orange Note",
        projectileColor = Color.parseColor("#FF9F1C"),
        speedStat = 4,
        jumpStat = 5,
        powerStat = 3,
        speedMultiplier = 1.02f,
        jumpMultiplier = 1.13f,
        gravityMultiplier = 0.96f,
        maxAirJumps = 0,
        canGlide = false,
        fireCooldownSec = 0.27f
    ),
    LUKA(
        id = "luka",
        displayName = "Megurine Luka",
        shortName = "LUKA",
        title = "Bilingual Songstress #03",
        abilityName = "Silken Air-Glide",
        abilityDescription = "Hold Jump mid-air to gracefully float across wide gaps.",
        perk = CharacterPerk.FLOATY_AIR_GLIDE,
        hairStyle = HairStyle.LONG_FLOWING,
        hairColor = Color.parseColor("#FF9EB5"),
        hairShade = Color.parseColor("#D15C7E"),
        accentColor = Color.parseColor("#FFD166"),
        outfitPrimary = Color.parseColor("#232533"),
        outfitSecondary = Color.parseColor("#5BBCE6"),
        eyeColor = Color.parseColor("#38BDF8"),
        projectileName = "Soundwave",
        projectileColor = Color.parseColor("#FF85C0"),
        speedStat = 3,
        jumpStat = 4,
        powerStat = 4,
        speedMultiplier = 0.96f,
        jumpMultiplier = 1.01f,
        gravityMultiplier = 0.92f,
        maxAirJumps = 0,
        canGlide = true,
        fireCooldownSec = 0.26f
    ),
    MEIKO(
        id = "meiko",
        displayName = "MEIKO",
        shortName = "MEIKO",
        title = "Crimson Pioneer #00",
        abilityName = "Power Stomp & Shield",
        abilityDescription = "Starts stages in Super form & stomps send enemy shockwaves.",
        perk = CharacterPerk.POWER_STOMP_SHIELD,
        hairStyle = HairStyle.SHORT_BOB,
        hairColor = Color.parseColor("#8D4B32"),
        hairShade = Color.parseColor("#5A2C1B"),
        accentColor = Color.parseColor("#FF3B5C"),
        outfitPrimary = Color.parseColor("#D92638"),
        outfitSecondary = Color.parseColor("#F5F5F5"),
        eyeColor = Color.parseColor("#9A3412"),
        projectileName = "Crimson Beat",
        projectileColor = Color.parseColor("#FF4D4D"),
        speedStat = 3,
        jumpStat = 3,
        powerStat = 5,
        speedMultiplier = 0.94f,
        jumpMultiplier = 0.98f,
        gravityMultiplier = 1.03f,
        maxAirJumps = 0,
        canGlide = false,
        fireCooldownSec = 0.30f
    ),
    GUMI(
        id = "gumi",
        displayName = "GUMI",
        shortName = "GUMI",
        title = "Megpoid Groove Star",
        abilityName = "Carrot Rapid-Fire",
        abilityDescription = "Zippy dash speed & rapid-fire glowing carrot projectiles.",
        perk = CharacterPerk.SPEED_RAPID_FIRE,
        hairStyle = HairStyle.MEDIUM_GOGGLES,
        hairColor = Color.parseColor("#6EE755"),
        hairShade = Color.parseColor("#2E9E2A"),
        accentColor = Color.parseColor("#FF4D4D"),
        outfitPrimary = Color.parseColor("#FF8C24"),
        outfitSecondary = Color.parseColor("#FFE047"),
        eyeColor = Color.parseColor("#22C55E"),
        projectileName = "Carrot Laser",
        projectileColor = Color.parseColor("#FF7A00"),
        speedStat = 5,
        jumpStat = 4,
        powerStat = 4,
        speedMultiplier = 1.10f,
        jumpMultiplier = 1.01f,
        gravityMultiplier = 1.00f,
        maxAirJumps = 0,
        canGlide = false,
        fireCooldownSec = 0.16f
    ),
    IA(
        id = "ia",
        displayName = "IA",
        shortName = "IA",
        title = "Aria on the Planetes",
        abilityName = "Starlight Hover",
        abilityDescription = "Low-gravity cosmic jumps & gentle starlight hover glide.",
        perk = CharacterPerk.STARLIGHT_HOVER,
        hairStyle = HairStyle.LONG_STARLIGHT,
        hairColor = Color.parseColor("#F4E6EE"),
        hairShade = Color.parseColor("#D8A6C2"),
        accentColor = Color.parseColor("#A78BFA"),
        outfitPrimary = Color.parseColor("#222034"),
        outfitSecondary = Color.parseColor("#F472B6"),
        eyeColor = Color.parseColor("#60A5FA"),
        projectileName = "Star Beam",
        projectileColor = Color.parseColor("#C084FC"),
        speedStat = 4,
        jumpStat = 5,
        powerStat = 4,
        speedMultiplier = 1.00f,
        jumpMultiplier = 1.03f,
        gravityMultiplier = 0.84f,
        maxAirJumps = 0,
        canGlide = true,
        fireCooldownSec = 0.25f
    ),
    NERU(
        id = "neru",
        displayName = "Akita Neru",
        shortName = "NERU",
        title = "Turbo Beat Rebel",
        abilityName = "Turbo Sprint",
        abilityDescription = "Fastest top sprint speed & razor-sharp platform traction.",
        perk = CharacterPerk.TURBO_SPRINT,
        hairStyle = HairStyle.SIDE_PONYTAIL,
        hairColor = Color.parseColor("#FACC15"),
        hairShade = Color.parseColor("#CA8A04"),
        accentColor = Color.parseColor("#F97316"),
        outfitPrimary = Color.parseColor("#27272A"),
        outfitSecondary = Color.parseColor("#FACC15"),
        eyeColor = Color.parseColor("#EAB308"),
        projectileName = "Spark Bolt",
        projectileColor = Color.parseColor("#FDE047"),
        speedStat = 5,
        jumpStat = 4,
        powerStat = 4,
        speedMultiplier = 1.16f,
        jumpMultiplier = 1.02f,
        gravityMultiplier = 1.02f,
        maxAirJumps = 0,
        canGlide = false,
        fireCooldownSec = 0.22f
    );

    companion object {
        fun fromId(id: String?): PlayableCharacter {
            return entries.firstOrNull { it.id.equals(id, ignoreCase = true) } ?: MIKU
        }
    }
}
