package com.erraticgalaxy.supermikubros.graphics

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.RectF
import com.erraticgalaxy.supermikubros.model.HairStyle
import com.erraticgalaxy.supermikubros.model.PlayableCharacter

enum class SpritePose {
    IDLE, WALK1, WALK2, JUMP
}

enum class LevelTheme {
    MELODY_MEADOW,
    NEON_UNDERGROUND,
    SKY_SYNTHWAY,
    DIVA_CASTLE,
    SAKURA_HARBOR,
    CYBER_SUBWAY,
    STARLIGHT_CONCERT,
    ENCORE_FORTRESS
}

/**
 * Procedural 16-bit pixel art sprite generator & cache.
 * Every sprite is authored on a crisp 16x16 or 16x22 pixel grid and drawn with nearest-neighbor scaling.
 */
data class Cosmetics(
    val accessoryId: String? = null,
    val dyeId: String? = null,
    val trailId: String? = null
)

object PixelArtSprites {

    @Volatile
    var activeCosmetics: Cosmetics = Cosmetics()

    private data class CharSpriteKey(
        val charId: String,
        val pose: SpritePose,
        val facingRight: Boolean,
        val firePower: Boolean,
        val accessoryId: String?,
        val dyeId: String?
    )

    private val charCache = java.util.concurrent.ConcurrentHashMap<CharSpriteKey, Bitmap>()
    private val uiCharCache = java.util.concurrent.ConcurrentHashMap<CharSpriteKey, Bitmap>()
    private val tileCache = java.util.concurrent.ConcurrentHashMap<String, Bitmap>()

    val pixelPaint = Paint().apply {
        isAntiAlias = false
        isFilterBitmap = false
        isDither = false
    }

    fun getCharacterSprite(
        character: PlayableCharacter,
        pose: SpritePose,
        facingRight: Boolean,
        firePower: Boolean,
        cosmetics: Cosmetics = activeCosmetics
    ): Bitmap {
        val key = CharSpriteKey(character.id, pose, facingRight, firePower, cosmetics.accessoryId, cosmetics.dyeId)
        return charCache.getOrPut(key) {
            val base = buildCharacterBitmap(character, pose, firePower, cosmetics)
            if (facingRight) base else flipHorizontal(base)
        }
    }

    /**
     * Returns an 8x nearest-neighbor upscaled bitmap (128x176) so Android ImageViews
     * display razor-sharp 16-bit pixel art without bilinear blur.
     */
    fun getCrispUiCharacterBitmap(
        character: PlayableCharacter,
        pose: SpritePose,
        facingRight: Boolean,
        firePower: Boolean,
        cosmetics: Cosmetics = activeCosmetics
    ): Bitmap {
        val key = CharSpriteKey(character.id, pose, facingRight, firePower, cosmetics.accessoryId, cosmetics.dyeId)
        return uiCharCache.getOrPut(key) {
            val raw = getCharacterSprite(character, pose, facingRight, firePower, cosmetics)
            Bitmap.createScaledBitmap(raw, raw.width * 8, raw.height * 8, false)
        }
    }

    /**
     * Generates a 16x22 pixel-art character sprite with distinct hair, accessories, outfit dyes, and walk/jump poses.
     */
    private fun buildCharacterBitmap(
        c: PlayableCharacter,
        pose: SpritePose,
        firePower: Boolean,
        cosmetics: Cosmetics
    ): Bitmap {
        val w = 16
        val h = 22
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val outline = Color.parseColor("#12131F")
        val skin = Color.parseColor("#FFE2C8")
        val skinShade = Color.parseColor("#E6B89C")
        val white = Color.parseColor("#FFFFFF")
        val shoe = Color.parseColor("#1F2335")

        val hair = if (firePower) blendColor(c.hairColor, Color.WHITE, 0.25f) else c.hairColor
        val hairShade = if (firePower) c.accentColor else c.hairShade
        val (baseOutfit1, baseOutfit2, baseAccent) = when (cosmetics.dyeId) {
            "dye_snow" -> Triple(Color.parseColor("#F0F9FF"), Color.parseColor("#38BDF8"), Color.parseColor("#BAE6FD"))
            "dye_sakura" -> Triple(Color.parseColor("#FCE7F3"), Color.parseColor("#F472B6"), Color.parseColor("#FDE68A"))
            "dye_midnight" -> Triple(Color.parseColor("#1E1B4B"), Color.parseColor("#6D28D9"), Color.parseColor("#C4B5FD"))
            "dye_gold" -> Triple(Color.parseColor("#FEF08A"), Color.parseColor("#D97706"), Color.parseColor("#FFFFFF"))
            else -> Triple(c.outfitPrimary, c.outfitSecondary, c.accentColor)
        }
        val outfit1 = if (firePower) Color.parseColor("#FFF8E1") else baseOutfit1
        val outfit2 = if (firePower) baseAccent else baseOutfit2
        val accent = if (firePower) Color.parseColor("#FFD54F") else baseAccent

        fun px(x: Int, y: Int, col: Int) {
            if (x in 0 until w && y in 0 until h) bmp.setPixel(x, y, col)
        }

        fun rect(x0: Int, y0: Int, rw: Int, rh: Int, col: Int) {
            for (y in y0 until y0 + rh) {
                for (x in x0 until x0 + rw) px(x, y, col)
            }
        }

        val bobY = if (pose == SpritePose.WALK1) 1 else 0
        val tailSwing = when (pose) {
            SpritePose.WALK1 -> -1
            SpritePose.WALK2 -> 1
            SpritePose.JUMP -> -2
            SpritePose.IDLE -> 0
        }

        // --- Back hair layer ---
        when (c.hairStyle) {
            HairStyle.TWIN_TAILS -> {
                // Iconic long Miku twin-tails
                rect(1, 5 + bobY, 3, 10, hair)
                rect(1, 12 + bobY, 2, 5, hairShade)
                px(0, 14 + bobY + (if (tailSwing < 0) -1 else 0), hair)
                rect(12, 5 + bobY, 3, 9, hair)
                rect(13, 12 + bobY, 2, 5, hairShade)
                // Hair ties
                rect(3, 5 + bobY, 2, 2, accent)
                rect(11, 5 + bobY, 2, 2, accent)
            }
            HairStyle.TWIN_DRILLS -> {
                // Iconic Teto spiral crimson twin-drills!
                // Left drill
                rect(1, 5 + bobY, 3, 3, hair)
                rect(0, 7 + bobY, 4, 2, hairShade)
                rect(1, 9 + bobY, 3, 2, hair)
                rect(0, 11 + bobY, 3, 2, hairShade)
                rect(1, 13 + bobY, 2, 2, hair)
                // Right drill
                rect(12, 5 + bobY, 3, 3, hair)
                rect(12, 7 + bobY, 4, 2, hairShade)
                rect(12, 9 + bobY, 3, 2, hair)
                rect(13, 11 + bobY, 3, 2, hairShade)
                rect(13, 13 + bobY, 2, 2, hair)
                // Gold drill bands
                px(3, 5 + bobY, accent); px(12, 5 + bobY, accent)
            }
            HairStyle.SHORT_BOB_BOW -> {
                // Rin's big white ribbon bow on top!
                rect(4, 0 + bobY, 3, 2, accent)
                rect(9, 0 + bobY, 3, 2, accent)
                rect(7, 1 + bobY, 2, 2, accent)
                // Short bob sides
                rect(3, 5 + bobY, 2, 6, hair)
                rect(11, 5 + bobY, 2, 6, hair)
                px(3, 10 + bobY, hairShade); px(12, 10 + bobY, hairShade)
            }
            HairStyle.LONG_FLOWING -> {
                // Luka's flowing long pink hair
                rect(2, 5 + bobY, 3, 12, hair)
                rect(2, 13 + bobY, 3, 4, hairShade)
                rect(11, 5 + bobY, 3, 12, hair)
                rect(11, 13 + bobY, 3, 4, hairShade)
            }
            HairStyle.SHORT_BOB -> {
                // Meiko's neat brown bob
                rect(3, 5 + bobY, 2, 7, hair)
                rect(11, 5 + bobY, 2, 7, hair)
                rect(3, 10 + bobY, 2, 2, hairShade)
                rect(11, 10 + bobY, 2, 2, hairShade)
            }
            HairStyle.MEDIUM_GOGGLES -> {
                // Gumi's green hair + signature red goggles on forehead!
                rect(3, 5 + bobY, 2, 7, hair)
                rect(11, 5 + bobY, 2, 7, hair)
                px(2, 9 + bobY, hairShade); px(13, 9 + bobY, hairShade)
            }
            HairStyle.LONG_STARLIGHT -> {
                // IA's extra-long cosmic pale-pink/white hair with star clip
                rect(2, 5 + bobY, 3, 13, hair)
                rect(1, 13 + bobY, 3, 5, hairShade)
                rect(11, 5 + bobY, 3, 13, hair)
                rect(12, 13 + bobY, 3, 5, hairShade)
                px(11, 4 + bobY, accent); px(12, 3 + bobY, accent)
            }
            HairStyle.SIDE_PONYTAIL -> {
                // Neru's energetic left side ponytail
                rect(1, 4 + bobY, 3, 9, hair)
                rect(0, 10 + bobY, 3, 5, hairShade)
                rect(3, 4 + bobY, 2, 2, accent)
                rect(11, 5 + bobY, 2, 5, hair)
            }
        }

        // --- Head & Crown ---
        rect(4, 2 + bobY, 8, 4, hair)
        rect(5, 1 + bobY, 6, 1, hair)
        // Face
        rect(5, 5 + bobY, 7, 6, skin)
        px(5, 10 + bobY, skinShade)
        // Front bangs
        rect(4, 4 + bobY, 8, 2, hair)
        px(6, 6 + bobY, hair)
        px(9, 6 + bobY, hair)
        // Gumi goggles over bangs
        if (c.hairStyle == HairStyle.MEDIUM_GOGGLES) {
            rect(5, 3 + bobY, 3, 2, accent)
            rect(9, 3 + bobY, 3, 2, accent)
            px(6, 4 + bobY, Color.parseColor("#B8F2FF"))
            px(10, 4 + bobY, Color.parseColor("#B8F2FF"))
        }

        // Eyes (looking right)
        rect(7, 7 + bobY, 1, 2, outline)
        px(7, 7 + bobY, c.eyeColor)
        rect(10, 7 + bobY, 1, 2, outline)
        px(10, 7 + bobY, c.eyeColor)
        // Cute blush pixel
        px(6, 9 + bobY, Color.parseColor("#FF9EAA"))
        px(11, 9 + bobY, Color.parseColor("#FF9EAA"))

        // --- Torso & Outfit ---
        rect(5, 11 + bobY, 6, 5, outfit1)
        // Tie / scarf / trim accent
        rect(8, 11 + bobY, 2, 4, accent)
        // Skirt / lower outfit
        rect(4, 15 + bobY, 8, 3, outfit2)
        rect(5, 17 + bobY, 6, 1, accent)

        // Arms (animated)
        when (pose) {
            SpritePose.JUMP -> {
                // Victory/jump raised arm!
                rect(11, 9 + bobY, 2, 3, outfit2)
                px(12, 8 + bobY, skin)
                rect(3, 12 + bobY, 2, 3, outfit2)
                px(3, 14 + bobY, skin)
            }
            SpritePose.WALK1 -> {
                rect(11, 11 + bobY, 2, 3, outfit2)
                px(12, 13 + bobY, skin)
                rect(3, 12 + bobY, 2, 3, outfit2)
                px(3, 14 + bobY, skin)
            }
            SpritePose.WALK2 -> {
                rect(11, 13 + bobY, 2, 2, outfit2)
                px(11, 14 + bobY, skin)
                rect(3, 11 + bobY, 2, 3, outfit2)
                px(3, 13 + bobY, skin)
            }
            SpritePose.IDLE -> {
                rect(4, 12 + bobY, 1, 3, outfit2)
                px(4, 14 + bobY, skin)
                rect(11, 12 + bobY, 1, 3, outfit2)
                px(11, 14 + bobY, skin)
            }
        }

        // Legs & Boots (animated)
        when (pose) {
            SpritePose.IDLE -> {
                rect(5, 18, 2, 2, skin)
                rect(9, 18, 2, 2, skin)
                rect(5, 20, 2, 2, shoe)
                rect(9, 20, 3, 2, shoe)
            }
            SpritePose.WALK1 -> {
                rect(4, 18, 2, 2, skin)
                rect(10, 18, 2, 2, skin)
                rect(3, 20, 3, 2, shoe)
                rect(10, 20, 3, 2, shoe)
            }
            SpritePose.WALK2 -> {
                rect(6, 18, 2, 2, skin)
                rect(8, 18, 2, 2, skin)
                rect(6, 20, 2, 2, shoe)
                rect(9, 20, 2, 2, shoe)
            }
            SpritePose.JUMP -> {
                rect(4, 18, 2, 2, skin)
                rect(10, 17, 2, 2, skin)
                rect(4, 20, 2, 2, shoe)
                rect(11, 18, 3, 2, shoe)
            }
        }

        // --- Diva Shop Accessories (crisp 16x22 pixel-art overlays) ---
        when (cosmetics.accessoryId) {
            "acc_cat_ears" -> {
                val earDark = Color.parseColor("#2B1F3A")
                val earInner = Color.parseColor("#FF8EC6")
                // Left ear
                px(4, 0 + bobY, earDark); px(5, 0 + bobY, earDark)
                px(3, 1 + bobY, earDark); px(4, 1 + bobY, earInner); px(5, 1 + bobY, earDark)
                px(3, 2 + bobY, earDark); px(4, 2 + bobY, earInner)
                // Right ear
                px(10, 0 + bobY, earDark); px(11, 0 + bobY, earDark)
                px(10, 1 + bobY, earDark); px(11, 1 + bobY, earInner); px(12, 1 + bobY, earDark)
                px(11, 2 + bobY, earInner); px(12, 2 + bobY, earDark)
            }
            "acc_headphones" -> {
                val band = Color.parseColor("#1E293B")
                val glow = Color.parseColor("#2DD4BF")
                // Headband over top
                rect(4, 1 + bobY, 8, 1, band)
                px(3, 2 + bobY, band); px(12, 2 + bobY, band)
                px(3, 3 + bobY, band); px(12, 3 + bobY, band)
                // Glowing earcups on sides
                rect(2, 5 + bobY, 2, 4, band)
                rect(2, 6 + bobY, 1, 2, glow)
                rect(12, 5 + bobY, 2, 4, band)
                rect(13, 6 + bobY, 1, 2, glow)
            }
            "acc_shades" -> {
                val frame = Color.parseColor("#0F172A")
                val lens = Color.parseColor("#1E293B")
                val shine = Color.parseColor("#E2E8F0")
                rect(5, 7 + bobY, 7, 2, frame)
                rect(6, 7 + bobY, 2, 2, lens)
                rect(9, 7 + bobY, 2, 2, lens)
                px(6, 7 + bobY, shine)
                px(9, 7 + bobY, shine)
            }
            "acc_tiara" -> {
                val gold = Color.parseColor("#FFD54F")
                val goldBright = Color.parseColor("#FFF8B0")
                val gem = Color.parseColor("#FF4D8D")
                rect(5, 2 + bobY, 6, 1, gold)
                px(5, 1 + bobY, goldBright)
                px(8, 0 + bobY, goldBright); px(7, 1 + bobY, gold); px(8, 1 + bobY, gem); px(9, 1 + bobY, gold)
                px(10, 1 + bobY, goldBright)
            }
            "acc_santa" -> {
                val red = Color.parseColor("#DC2626")
                val redDark = Color.parseColor("#991B1B")
                // Fluffy white brim
                rect(4, 2 + bobY, 8, 2, white)
                // Red pointed cap
                rect(5, 1 + bobY, 6, 1, red)
                rect(6, 0 + bobY, 4, 1, red)
                px(4, 1 + bobY, redDark)
                // Hanging white pom-pom on left side
                rect(2, 1 + bobY, 2, 2, white)
            }
        }

        // Subtle dark outline on key edges for 16-bit pop
        if (firePower) {
            px(5, 0 + bobY, white)
            px(10, 0 + bobY, white)
        }

        return bmp
    }

    fun getTile(key: String, theme: LevelTheme, animFrame: Int = 0): Bitmap {
        val fullKey = "${key}_${theme.name}_$animFrame"
        return tileCache.getOrPut(fullKey) {
            when (key) {
                "GROUND" -> buildGroundTile(theme)
                "BRICK" -> buildBrickTile(theme)
                "QBLOCK" -> buildQuestionBlock(animFrame % 4)
                "USED" -> buildUsedBlock()
                "HARD" -> buildHardBlock(theme)
                "PIPE_TL" -> buildPipeTile(theme, top = true, left = true)
                "PIPE_TR" -> buildPipeTile(theme, top = true, left = false)
                "PIPE_BL" -> buildPipeTile(theme, top = false, left = true)
                "PIPE_BR" -> buildPipeTile(theme, top = false, left = false)
                "BRIDGE" -> buildBridgeTile(theme)
                "LAVA" -> buildLavaTile(animFrame % 2)
                "COIN" -> buildCoinSprite(animFrame % 4)
                "MIC_SUPER" -> buildSuperMicSprite()
                "DIVA_FLOWER" -> buildDivaFlowerSprite(animFrame % 2)
                "STAR" -> buildStarSprite(animFrame % 2)
                "ONE_UP" -> buildOneUpSprite()
                "ENEMY_GLITCH" -> buildGlitchBotSprite(animFrame % 2, squished = false)
                "ENEMY_GLITCH_FLAT" -> buildGlitchBotSprite(0, squished = true)
                "ENEMY_SHELL" -> buildBeatShellSprite(animFrame % 2, inShell = false)
                "ENEMY_SHELL_TUCK" -> buildBeatShellSprite(0, inShell = true)
                "ENEMY_SPEAKER" -> buildSpeakerPlantSprite(animFrame % 2)
                "ENEMY_BULLET_L" -> buildSynthBulletSprite(animFrame % 2, facingRight = false)
                "ENEMY_BULLET_R" -> buildSynthBulletSprite(animFrame % 2, facingRight = true)
                "BOSS" -> buildBossSprite(animFrame % 2)
                "AXE" -> buildAxeSwitchSprite(animFrame % 2)
                "CHECKPOINT_OFF" -> buildCheckpointTile(active = false, animFrame % 2)
                "CHECKPOINT_ON" -> buildCheckpointTile(active = true, animFrame % 2)
                "STAR_COIN" -> buildStarCoinSprite(animFrame % 4)
                "BEAT_PINK_ON" -> buildBeatBlockTile(isPink = true, solid = true, warn = animFrame % 2 == 1)
                "BEAT_PINK_OFF" -> buildBeatBlockTile(isPink = true, solid = false, warn = animFrame % 2 == 1)
                "BEAT_TEAL_ON" -> buildBeatBlockTile(isPink = false, solid = true, warn = animFrame % 2 == 1)
                "BEAT_TEAL_OFF" -> buildBeatBlockTile(isPink = false, solid = false, warn = animFrame % 2 == 1)
                "CRACKED_BLOCK" -> buildCrackedBlockTile()
                "SPEED_PAD" -> buildSpeedPadTile(animFrame % 3)
                "CANNON" -> buildCannonTile()
                "WARP_PIPE_TL" -> buildWarpPipeTopTile(left = true, animFrame % 2)
                "WARP_PIPE_TR" -> buildWarpPipeTopTile(left = false, animFrame % 2)
                else -> buildHardBlock(theme)
            }
        }
    }

    private fun buildGroundTile(theme: LevelTheme): Bitmap {
        val bmp = Bitmap.createBitmap(16, 16, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        val p = Paint()
        when (theme) {
            LevelTheme.MELODY_MEADOW -> {
                // Lush teal-emerald stage turf over warm pixel bricks
                p.color = Color.parseColor("#8B4C2B"); c.drawRect(0f, 0f, 16f, 16f, p)
                p.color = Color.parseColor("#613019"); c.drawRect(0f, 9f, 16f, 10f, p); c.drawRect(7f, 4f, 8f, 16f, p)
                p.color = Color.parseColor("#B5693E"); c.drawRect(1f, 5f, 6f, 8f, p); c.drawRect(9f, 11f, 14f, 14f, p)
                // Bright Miku-emerald grass cap
                p.color = Color.parseColor("#2EE6A6"); c.drawRect(0f, 0f, 16f, 3f, p)
                p.color = Color.parseColor("#16A377"); c.drawRect(0f, 3f, 16f, 5f, p)
                p.color = Color.parseColor("#8CFFE0"); c.drawRect(1f, 1f, 5f, 2f, p); c.drawRect(9f, 1f, 14f, 2f, p)
            }
            LevelTheme.NEON_UNDERGROUND -> {
                p.color = Color.parseColor("#1A2342"); c.drawRect(0f, 0f, 16f, 16f, p)
                p.color = Color.parseColor("#0D1329"); c.drawRect(0f, 7f, 16f, 8f, p); c.drawRect(7f, 0f, 8f, 16f, p)
                p.color = Color.parseColor("#39C5BB"); c.drawRect(0f, 0f, 16f, 2f, p)
                p.color = Color.parseColor("#2A3B6E"); c.drawRect(1f, 3f, 6f, 6f, p); c.drawRect(9f, 9f, 14f, 14f, p)
            }
            LevelTheme.SKY_SYNTHWAY -> {
                p.color = Color.parseColor("#D9F4FF"); c.drawRect(0f, 0f, 16f, 16f, p)
                p.color = Color.parseColor("#FFFFFF"); c.drawRect(1f, 1f, 15f, 6f, p)
                p.color = Color.parseColor("#8BD8F8"); c.drawRect(0f, 12f, 16f, 16f, p)
                p.color = Color.parseColor("#FF78B4"); c.drawRect(0f, 0f, 16f, 2f, p)
            }
            LevelTheme.DIVA_CASTLE -> {
                p.color = Color.parseColor("#373B4E"); c.drawRect(0f, 0f, 16f, 16f, p)
                p.color = Color.parseColor("#202333"); c.drawRect(0f, 7f, 16f, 8f, p); c.drawRect(7f, 0f, 8f, 8f, p); c.drawRect(14f, 8f, 16f, 16f, p)
                p.color = Color.parseColor("#545A75"); c.drawRect(1f, 1f, 6f, 6f, p); c.drawRect(9f, 1f, 14f, 6f, p)
                p.color = Color.parseColor("#FF4D8D"); c.drawRect(0f, 0f, 16f, 1f, p)
            }
            LevelTheme.SAKURA_HARBOR -> {
                // Warm wooden pier planks + cherry-blossom pink trim
                p.color = Color.parseColor("#7C3F2C"); c.drawRect(0f, 0f, 16f, 16f, p)
                p.color = Color.parseColor("#4A2018"); c.drawRect(0f, 8f, 16f, 9f, p); c.drawRect(7f, 4f, 8f, 16f, p)
                p.color = Color.parseColor("#A55A42"); c.drawRect(1f, 5f, 6f, 7f, p); c.drawRect(9f, 10f, 14f, 14f, p)
                p.color = Color.parseColor("#FF85B3"); c.drawRect(0f, 0f, 16f, 3f, p)
                p.color = Color.parseColor("#FFD1E3"); c.drawRect(2f, 1f, 6f, 2f, p); c.drawRect(10f, 1f, 14f, 2f, p)
            }
            LevelTheme.CYBER_SUBWAY -> {
                // Sleek electric-violet subway steel tiles with gold rail stripe
                p.color = Color.parseColor("#1D1B38"); c.drawRect(0f, 0f, 16f, 16f, p)
                p.color = Color.parseColor("#0D0B1F"); c.drawRect(0f, 7f, 16f, 8f, p); c.drawRect(7f, 0f, 8f, 16f, p)
                p.color = Color.parseColor("#FFD54F"); c.drawRect(0f, 0f, 16f, 2f, p)
                p.color = Color.parseColor("#3B2F6B"); c.drawRect(1f, 3f, 6f, 6f, p); c.drawRect(9f, 9f, 14f, 14f, p)
            }
            LevelTheme.STARLIGHT_CONCERT -> {
                // Midnight neon stage deck with cyan & magenta concert LED strip
                p.color = Color.parseColor("#141C3A"); c.drawRect(0f, 0f, 16f, 16f, p)
                p.color = Color.parseColor("#25356B"); c.drawRect(1f, 3f, 15f, 13f, p)
                p.color = Color.parseColor("#63FFF4"); c.drawRect(0f, 0f, 8f, 2f, p)
                p.color = Color.parseColor("#FF4D8D"); c.drawRect(8f, 0f, 16f, 2f, p)
                p.color = Color.parseColor("#FFD54F"); c.drawRect(3f, 7f, 5f, 9f, p); c.drawRect(11f, 7f, 13f, 9f, p)
            }
            LevelTheme.ENCORE_FORTRESS -> {
                // Royal obsidian-gold final boss citadel masonry
                p.color = Color.parseColor("#2A1838"); c.drawRect(0f, 0f, 16f, 16f, p)
                p.color = Color.parseColor("#14091E"); c.drawRect(0f, 7f, 16f, 8f, p); c.drawRect(7f, 0f, 8f, 8f, p); c.drawRect(14f, 8f, 16f, 16f, p)
                p.color = Color.parseColor("#4B2863"); c.drawRect(1f, 2f, 6f, 6f, p); c.drawRect(9f, 2f, 14f, 6f, p)
                p.color = Color.parseColor("#FFD54F"); c.drawRect(0f, 0f, 16f, 2f, p)
            }
        }
        return bmp
    }

    private fun buildBrickTile(theme: LevelTheme): Bitmap {
        val bmp = Bitmap.createBitmap(16, 16, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        val p = Paint()
        val main = when (theme) {
            LevelTheme.MELODY_MEADOW -> Color.parseColor("#C95D3A")
            LevelTheme.NEON_UNDERGROUND -> Color.parseColor("#2B6CB0")
            LevelTheme.SKY_SYNTHWAY -> Color.parseColor("#E86A92")
            LevelTheme.DIVA_CASTLE -> Color.parseColor("#5B5F7A")
            LevelTheme.SAKURA_HARBOR -> Color.parseColor("#D96B8A")
            LevelTheme.CYBER_SUBWAY -> Color.parseColor("#6D28D9")
            LevelTheme.STARLIGHT_CONCERT -> Color.parseColor("#0D9488")
            LevelTheme.ENCORE_FORTRESS -> Color.parseColor("#7E22CE")
        }
        val light = blendColor(main, Color.WHITE, 0.3f)
        val dark = blendColor(main, Color.BLACK, 0.45f)

        p.color = dark; c.drawRect(0f, 0f, 16f, 16f, p)
        p.color = main
        c.drawRect(1f, 1f, 7f, 7f, p)
        c.drawRect(9f, 1f, 15f, 7f, p)
        c.drawRect(0f, 9f, 3f, 15f, p)
        c.drawRect(5f, 9f, 11f, 15f, p)
        c.drawRect(13f, 9f, 16f, 15f, p)

        p.color = light
        c.drawRect(1f, 1f, 7f, 2f, p)
        c.drawRect(9f, 1f, 15f, 2f, p)
        c.drawRect(5f, 9f, 11f, 10f, p)
        return bmp
    }

    private fun buildQuestionBlock(frame: Int): Bitmap {
        val bmp = Bitmap.createBitmap(16, 16, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        val p = Paint()
        val gold = when (frame) {
            0 -> Color.parseColor("#FFD23F")
            1 -> Color.parseColor("#FFE57F")
            2 -> Color.parseColor("#FFB300")
            else -> Color.parseColor("#FFD23F")
        }
        p.color = Color.parseColor("#5C3300"); c.drawRect(0f, 0f, 16f, 16f, p)
        p.color = gold; c.drawRect(1f, 1f, 15f, 15f, p)
        p.color = Color.parseColor("#FFF8DC"); c.drawRect(1f, 1f, 14f, 2f, p); c.drawRect(1f, 1f, 2f, 14f, p)
        // Corner rivets
        p.color = Color.parseColor("#8A4E00")
        c.drawRect(2f, 2f, 3f, 3f, p); c.drawRect(13f, 2f, 14f, 3f, p)
        c.drawRect(2f, 13f, 3f, 14f, p); c.drawRect(13f, 13f, 14f, 14f, p)
        // Musical "?" glyph in center
        p.color = Color.parseColor("#FFFFFF")
        c.drawRect(5f, 4f, 11f, 6f, p)
        c.drawRect(9f, 6f, 11f, 8f, p)
        c.drawRect(7f, 8f, 10f, 10f, p)
        c.drawRect(7f, 11f, 9f, 13f, p)
        return bmp
    }

    private fun buildUsedBlock(): Bitmap {
        val bmp = Bitmap.createBitmap(16, 16, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        val p = Paint()
        p.color = Color.parseColor("#2B262E"); c.drawRect(0f, 0f, 16f, 16f, p)
        p.color = Color.parseColor("#6D5B66"); c.drawRect(1f, 1f, 15f, 15f, p)
        p.color = Color.parseColor("#473B43")
        c.drawRect(2f, 2f, 3f, 3f, p); c.drawRect(13f, 2f, 14f, 3f, p)
        c.drawRect(2f, 13f, 3f, 14f, p); c.drawRect(13f, 13f, 14f, 14f, p)
        return bmp
    }

    private fun buildHardBlock(theme: LevelTheme): Bitmap {
        val bmp = Bitmap.createBitmap(16, 16, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        val p = Paint()
        val base = when (theme) {
            LevelTheme.MELODY_MEADOW -> Color.parseColor("#4A6B82")
            LevelTheme.NEON_UNDERGROUND -> Color.parseColor("#354F8C")
            LevelTheme.SKY_SYNTHWAY -> Color.parseColor("#738CE6")
            LevelTheme.DIVA_CASTLE -> Color.parseColor("#4E4B66")
            LevelTheme.SAKURA_HARBOR -> Color.parseColor("#9D4E6E")
            LevelTheme.CYBER_SUBWAY -> Color.parseColor("#4C1D95")
            LevelTheme.STARLIGHT_CONCERT -> Color.parseColor("#1D4ED8")
            LevelTheme.ENCORE_FORTRESS -> Color.parseColor("#581C87")
        }
        p.color = Color.parseColor("#161A26"); c.drawRect(0f, 0f, 16f, 16f, p)
        p.color = base; c.drawRect(1f, 1f, 15f, 15f, p)
        p.color = blendColor(base, Color.WHITE, 0.35f)
        c.drawRect(1f, 1f, 15f, 3f, p); c.drawRect(1f, 1f, 3f, 15f, p)
        p.color = blendColor(base, Color.BLACK, 0.35f)
        c.drawRect(2f, 13f, 15f, 15f, p); c.drawRect(13f, 2f, 15f, 15f, p)
        return bmp
    }

    private fun buildPipeTile(theme: LevelTheme, top: Boolean, left: Boolean): Bitmap {
        val bmp = Bitmap.createBitmap(16, 16, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        val p = Paint()
        val main = when (theme) {
            LevelTheme.DIVA_CASTLE, LevelTheme.ENCORE_FORTRESS -> Color.parseColor("#C83E6B")
            LevelTheme.SAKURA_HARBOR -> Color.parseColor("#EC4899")
            LevelTheme.CYBER_SUBWAY -> Color.parseColor("#7C3AED")
            else -> Color.parseColor("#1BC49E")
        }
        val hi = blendColor(main, Color.WHITE, 0.45f)
        val dark = blendColor(main, Color.BLACK, 0.45f)
        val border = Color.parseColor("#0B2A26")

        if (top) {
            p.color = border; c.drawRect(0f, 0f, 16f, 16f, p)
            p.color = main; c.drawRect(if (left) 1f else 0f, 1f, if (left) 16f else 15f, 15f, p)
            if (left) {
                p.color = hi; c.drawRect(3f, 2f, 6f, 14f, p)
                p.color = Color.WHITE; c.drawRect(4f, 2f, 5f, 14f, p)
            } else {
                p.color = dark; c.drawRect(10f, 2f, 14f, 14f, p)
            }
            p.color = hi; c.drawRect(1f, 1f, 15f, 2f, p)
        } else {
            val startX = if (left) 2f else 0f
            val endX = if (left) 16f else 14f
            p.color = border; c.drawRect(startX, 0f, endX, 16f, p)
            p.color = main; c.drawRect(if (left) 3f else 0f, 0f, if (left) 16f else 13f, 16f, p)
            if (left) {
                p.color = hi; c.drawRect(5f, 0f, 8f, 16f, p)
            } else {
                p.color = dark; c.drawRect(9f, 0f, 12f, 16f, p)
            }
        }
        return bmp
    }

    private fun buildBridgeTile(theme: LevelTheme): Bitmap {
        val bmp = Bitmap.createBitmap(16, 16, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        val p = Paint()
        val main = when (theme) {
            LevelTheme.DIVA_CASTLE, LevelTheme.ENCORE_FORTRESS -> Color.parseColor("#FF5C8A")
            LevelTheme.SAKURA_HARBOR -> Color.parseColor("#F472B6")
            LevelTheme.CYBER_SUBWAY -> Color.parseColor("#FFD54F")
            else -> Color.parseColor("#39C5BB")
        }
        p.color = Color.parseColor("#182034"); c.drawRect(0f, 0f, 16f, 7f, p)
        p.color = main; c.drawRect(0f, 1f, 16f, 5f, p)
        p.color = Color.WHITE; c.drawRect(1f, 1f, 15f, 2f, p)
        return bmp
    }

    private fun buildLavaTile(frame: Int): Bitmap {
        val bmp = Bitmap.createBitmap(16, 16, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        val p = Paint()
        p.color = Color.parseColor("#E62E5C"); c.drawRect(0f, 3f, 16f, 16f, p)
        p.color = Color.parseColor("#FF7A2F")
        val shift = if (frame == 0) 0 else 4
        for (x in 0 until 16 step 4) {
            c.drawRect(((x + shift) % 16).toFloat(), 1f, ((x + shift) % 16 + 3).toFloat(), 5f, p)
        }
        p.color = Color.parseColor("#FFE066"); c.drawRect(2f, 6f, 6f, 8f, p); c.drawRect(10f, 10f, 14f, 12f, p)
        return bmp
    }

    private fun buildCoinSprite(frame: Int): Bitmap {
        val bmp = Bitmap.createBitmap(16, 16, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        val p = Paint()
        // Golden musical eighth-note coin!
        val shift = when (frame) { 1 -> 1f; 3 -> -1f; else -> 0f }
        p.color = Color.parseColor("#FF9900")
        c.drawRect(3f + shift, 10f, 9f + shift, 14f, p)
        c.drawRect(7f + shift, 3f, 10f + shift, 13f, p)
        c.drawRect(7f + shift, 2f, 13f + shift, 5f, p)
        p.color = Color.parseColor("#FFE652")
        c.drawRect(4f + shift, 10f, 8f + shift, 13f, p)
        c.drawRect(8f + shift, 3f, 9f + shift, 12f, p)
        c.drawRect(8f + shift, 3f, 12f + shift, 4f, p)
        p.color = Color.WHITE
        c.drawRect(5f + shift, 11f, 6f + shift, 12f, p)
        return bmp
    }

    private fun buildSuperMicSprite(): Bitmap {
        val bmp = Bitmap.createBitmap(16, 16, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        val p = Paint()
        // Super Mushroom / Diva Glow Cap
        p.color = Color.parseColor("#181C2E"); c.drawRect(2f, 2f, 14f, 10f, p); c.drawRect(4f, 10f, 12f, 15f, p)
        p.color = Color.parseColor("#39C5BB"); c.drawRect(3f, 3f, 13f, 9f, p)
        p.color = Color.parseColor("#FFFFFF")
        c.drawRect(4f, 4f, 6f, 6f, p); c.drawRect(10f, 4f, 12f, 6f, p); c.drawRect(7f, 6f, 9f, 8f, p)
        p.color = Color.parseColor("#FFE4C4"); c.drawRect(5f, 10f, 11f, 14f, p)
        p.color = Color.parseColor("#181C2E"); c.drawRect(6f, 11f, 7f, 13f, p); c.drawRect(9f, 11f, 10f, 13f, p)
        return bmp
    }

    private fun buildDivaFlowerSprite(frame: Int): Bitmap {
        val bmp = Bitmap.createBitmap(16, 16, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        val p = Paint()
        // Glowing Leek / Diva Star Blossom
        p.color = Color.parseColor("#22C55E"); c.drawRect(7f, 8f, 9f, 15f, p); c.drawRect(4f, 11f, 12f, 13f, p)
        val outer = if (frame == 0) Color.parseColor("#FF4D8D") else Color.parseColor("#39C5BB")
        p.color = outer; c.drawRect(3f, 2f, 13f, 9f, p)
        p.color = Color.parseColor("#FFE652"); c.drawRect(5f, 4f, 11f, 7f, p)
        p.color = Color.WHITE; c.drawRect(7f, 5f, 9f, 6f, p)
        return bmp
    }

    private fun buildStarSprite(frame: Int): Bitmap {
        val bmp = Bitmap.createBitmap(16, 16, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        val p = Paint()
        p.color = if (frame == 0) Color.parseColor("#FFE652") else Color.parseColor("#63FFF4")
        c.drawRect(7f, 1f, 9f, 14f, p)
        c.drawRect(2f, 5f, 14f, 8f, p)
        c.drawRect(4f, 4f, 12f, 11f, p)
        c.drawRect(3f, 11f, 6f, 14f, p)
        c.drawRect(10f, 11f, 13f, 14f, p)
        p.color = Color.parseColor("#181C2E")
        c.drawRect(6f, 6f, 7f, 9f, p); c.drawRect(9f, 6f, 10f, 9f, p)
        return bmp
    }

    private fun buildOneUpSprite(): Bitmap {
        val bmp = Bitmap.createBitmap(16, 16, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        val p = Paint()
        p.color = Color.parseColor("#FF3377")
        c.drawRect(2f, 4f, 7f, 9f, p); c.drawRect(9f, 4f, 14f, 9f, p)
        c.drawRect(3f, 3f, 6f, 10f, p); c.drawRect(10f, 3f, 13f, 10f, p)
        c.drawRect(4f, 7f, 12f, 11f, p); c.drawRect(6f, 11f, 10f, 13f, p); c.drawRect(7f, 13f, 9f, 14f, p)
        p.color = Color.WHITE; c.drawRect(4f, 5f, 6f, 6f, p)
        return bmp
    }

    private fun buildGlitchBotSprite(frame: Int, squished: Boolean): Bitmap {
        val bmp = Bitmap.createBitmap(16, 16, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        val p = Paint()
        if (squished) {
            p.color = Color.parseColor("#6B2D5C"); c.drawRect(1f, 10f, 15f, 15f, p)
            p.color = Color.parseColor("#FF4D8D"); c.drawRect(3f, 11f, 13f, 14f, p)
            p.color = Color.WHITE; c.drawRect(5f, 12f, 7f, 13f, p); c.drawRect(9f, 12f, 11f, 13f, p)
            return bmp
        }
        // Goomba-style retro Glitch-Bot!
        p.color = Color.parseColor("#2B1638"); c.drawRect(2f, 2f, 14f, 12f, p)
        p.color = Color.parseColor("#8B3A75"); c.drawRect(3f, 3f, 13f, 11f, p)
        p.color = Color.parseColor("#FF4D8D"); c.drawRect(4f, 2f, 12f, 5f, p)
        // Angry pixel eyes
        p.color = Color.WHITE; c.drawRect(4f, 6f, 7f, 9f, p); c.drawRect(9f, 6f, 12f, 9f, p)
        p.color = Color.parseColor("#140B1F"); c.drawRect(5f, 7f, 7f, 9f, p); c.drawRect(9f, 7f, 11f, 9f, p)
        // Animated feet
        p.color = Color.parseColor("#1F192E")
        if (frame == 0) {
            c.drawRect(2f, 12f, 6f, 16f, p); c.drawRect(9f, 12f, 13f, 15f, p)
        } else {
            c.drawRect(3f, 12f, 7f, 15f, p); c.drawRect(10f, 12f, 14f, 16f, p)
        }
        return bmp
    }

    private fun buildBeatShellSprite(frame: Int, inShell: Boolean): Bitmap {
        val bmp = Bitmap.createBitmap(16, 16, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        val p = Paint()
        if (inShell) {
            p.color = Color.parseColor("#0E3B38"); c.drawRect(2f, 5f, 14f, 15f, p)
            p.color = Color.parseColor("#24B8A8"); c.drawRect(3f, 6f, 13f, 13f, p)
            p.color = Color.parseColor("#8CF7EB"); c.drawRect(5f, 7f, 11f, 10f, p)
            p.color = Color.WHITE; c.drawRect(3f, 13f, 13f, 14f, p)
            return bmp
        }
        // Koopa-style Beat-Shell
        p.color = Color.parseColor("#FFE066"); c.drawRect(2f, 2f, 7f, 8f, p) // Head
        p.color = Color.parseColor("#181C2E"); c.drawRect(3f, 4f, 5f, 6f, p) // Eye
        p.color = Color.parseColor("#0E3B38"); c.drawRect(5f, 5f, 14f, 13f, p) // Shell
        p.color = Color.parseColor("#24B8A8"); c.drawRect(6f, 6f, 13f, 12f, p)
        p.color = Color.parseColor("#8CF7EB"); c.drawRect(8f, 7f, 11f, 10f, p)
        p.color = Color.parseColor("#FF7A2F")
        if (frame == 0) {
            c.drawRect(4f, 13f, 8f, 16f, p); c.drawRect(10f, 13f, 13f, 15f, p)
        } else {
            c.drawRect(5f, 13f, 8f, 15f, p); c.drawRect(9f, 13f, 13f, 16f, p)
        }
        return bmp
    }

    private fun buildSpeakerPlantSprite(frame: Int): Bitmap {
        val bmp = Bitmap.createBitmap(16, 16, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        val p = Paint()
        // Stem
        p.color = Color.parseColor("#1C9C74"); c.drawRect(6f, 9f, 10f, 16f, p)
        // Chomp speaker head
        p.color = Color.parseColor("#D9265C"); c.drawRect(2f, 1f, 14f, 10f, p)
        p.color = Color.WHITE
        if (frame == 0) {
            c.drawRect(4f, 2f, 6f, 5f, p); c.drawRect(10f, 2f, 12f, 5f, p)
            p.color = Color.parseColor("#140B1F"); c.drawRect(6f, 1f, 10f, 6f, p)
        } else {
            c.drawRect(5f, 3f, 11f, 5f, p)
        }
        return bmp
    }

    private fun buildBossSprite(frame: Int): Bitmap {
        val bmp = Bitmap.createBitmap(24, 24, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        val p = Paint()
        // Glitch-Diva Mech Boss!
        p.color = Color.parseColor("#1E122B"); c.drawRect(3f, 3f, 21f, 21f, p)
        p.color = Color.parseColor("#7E22CE"); c.drawRect(4f, 4f, 20f, 19f, p)
        // Crown / Horns
        p.color = Color.parseColor("#FF3366")
        c.drawRect(2f, 1f, 6f, 6f, p); c.drawRect(18f, 1f, 22f, 6f, p)
        // Glowing visor eyes
        p.color = if (frame == 0) Color.parseColor("#FFE600") else Color.parseColor("#FF2E63")
        c.drawRect(5f, 8f, 11f, 11f, p); c.drawRect(13f, 8f, 19f, 11f, p)
        // Equalizer mouth
        p.color = Color.parseColor("#39C5BB")
        c.drawRect(6f, 14f, 8f, 17f, p); c.drawRect(10f, 13f, 14f, 17f, p); c.drawRect(16f, 14f, 18f, 17f, p)
        // Feet
        p.color = Color.parseColor("#2A223B")
        val shift = if (frame == 0) 0f else 1f
        c.drawRect(4f + shift, 20f, 10f + shift, 24f, p)
        c.drawRect(14f - shift, 20f, 20f - shift, 24f, p)
        return bmp
    }

    private fun buildAxeSwitchSprite(frame: Int): Bitmap {
        val bmp = Bitmap.createBitmap(16, 16, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        val p = Paint()
        p.color = Color.parseColor("#8A4E00"); c.drawRect(7f, 4f, 9f, 15f, p)
        p.color = if (frame == 0) Color.parseColor("#FFD54F") else Color.parseColor("#FFF59D")
        c.drawRect(2f, 2f, 12f, 8f, p)
        p.color = Color.parseColor("#FF4D8D"); c.drawRect(4f, 4f, 8f, 6f, p)
        return bmp
    }

    private fun buildCheckpointTile(active: Boolean, frame: Int): Bitmap {
        val bmp = Bitmap.createBitmap(16, 16, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        val p = Paint()
        // Concert mic stand base & pole
        p.color = Color.parseColor("#334155"); c.drawRect(4f, 14f, 12f, 16f, p)
        p.color = Color.parseColor("#CBD5E1"); c.drawRect(7f, 5f, 9f, 14f, p)
        // Glowing concert microphone head
        val micCol = when {
            active && frame == 0 -> Color.parseColor("#39C5BB")
            active -> Color.parseColor("#FF4D8D")
            else -> Color.parseColor("#64748B")
        }
        p.color = Color.parseColor("#0F172A"); c.drawRect(4f, 1f, 12f, 6f, p)
        p.color = micCol; c.drawRect(5f, 2f, 11f, 5f, p)
        p.color = Color.WHITE; c.drawRect(6f, 2f, 8f, 3f, p)
        // Little flag ribbon when lit!
        if (active) {
            p.color = Color.parseColor("#FFD54F")
            c.drawRect(9f, 6f, 15f, 9f, p)
            p.color = Color.parseColor("#FF4D8D")
            c.drawRect(11f, 7f, 14f, 8f, p)
        }
        return bmp
    }

    private fun buildStarCoinSprite(frame: Int): Bitmap {
        val bmp = Bitmap.createBitmap(16, 16, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        val p = Paint()
        val halfW = when (frame) {
            0 -> 7f
            1 -> 5f
            2 -> 2.5f
            else -> 5f
        }
        val cx = 8f
        p.color = Color.parseColor("#92400E"); c.drawRect(cx - halfW, 1f, cx + halfW, 15f, p)
        p.color = Color.parseColor("#F59E0B"); c.drawRect(cx - halfW + 1f, 2f, cx + halfW - 1f, 14f, p)
        p.color = Color.parseColor("#FDE047"); c.drawRect(cx - halfW + 2f, 3f, cx + halfW - 2f, 13f, p)
        if (halfW >= 4.5f) {
            // Musical star emblem in center
            p.color = Color.WHITE
            c.drawRect(7f, 4f, 9f, 12f, p)
            c.drawRect(5f, 7f, 11f, 9f, p)
            p.color = Color.parseColor("#FF4D8D")
            c.drawRect(7f, 7f, 9f, 9f, p)
        }
        return bmp
    }

    private fun buildBeatBlockTile(isPink: Boolean, solid: Boolean, warn: Boolean): Bitmap {
        val bmp = Bitmap.createBitmap(16, 16, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        val p = Paint()
        val baseCol = if (isPink) Color.parseColor("#FF2E7A") else Color.parseColor("#1CC5B8")
        val hiCol = if (isPink) Color.parseColor("#FFB3D1") else Color.parseColor("#A5FFF8")
        val darkCol = if (isPink) Color.parseColor("#6B0B32") else Color.parseColor("#0A4248")

        if (solid) {
            p.color = if (warn) Color.WHITE else darkCol
            c.drawRect(0f, 0f, 16f, 16f, p)
            p.color = if (warn) hiCol else baseCol
            c.drawRect(1f, 1f, 15f, 15f, p)
            p.color = hiCol
            c.drawRect(2f, 2f, 14f, 4f, p)
            // Music-beat pulse icon in center
            p.color = Color.WHITE
            c.drawRect(6f, 6f, 10f, 10f, p)
        } else {
            // Ghosted dashed neon frame when phased out!
            p.color = baseCol
            p.alpha = if (warn) 170 else 95
            c.drawRect(1f, 1f, 5f, 3f, p); c.drawRect(11f, 1f, 15f, 3f, p)
            c.drawRect(1f, 13f, 5f, 15f, p); c.drawRect(11f, 13f, 15f, 15f, p)
            c.drawRect(1f, 1f, 3f, 5f, p); c.drawRect(13f, 1f, 15f, 5f, p)
            c.drawRect(1f, 11f, 3f, 15f, p); c.drawRect(13f, 11f, 15f, 15f, p)
            c.drawRect(7f, 7f, 9f, 9f, p)
            p.alpha = 255
        }
        return bmp
    }

    private fun buildCrackedBlockTile(): Bitmap {
        val bmp = Bitmap.createBitmap(16, 16, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        val p = Paint()
        p.color = Color.parseColor("#1A1328"); c.drawRect(0f, 0f, 16f, 16f, p)
        p.color = Color.parseColor("#4C1D3D"); c.drawRect(1f, 1f, 15f, 15f, p)
        p.color = Color.parseColor("#702459"); c.drawRect(2f, 2f, 14f, 6f, p)
        // Bright glowing fissure cracks!
        p.color = Color.parseColor("#FF4D8D")
        c.drawRect(4f, 2f, 6f, 6f, p)
        c.drawRect(6f, 5f, 9f, 8f, p)
        c.drawRect(8f, 8f, 11f, 11f, p)
        c.drawRect(10f, 11f, 13f, 14f, p)
        p.color = Color.parseColor("#FFD54F")
        c.drawRect(7f, 6f, 9f, 8f, p)
        return bmp
    }

    private fun buildSpeedPadTile(frame: Int): Bitmap {
        val bmp = Bitmap.createBitmap(16, 16, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        val p = Paint()
        // Sleek low-profile neon track pad on ground
        p.color = Color.parseColor("#0F172A"); c.drawRect(0f, 10f, 16f, 16f, p)
        p.color = Color.parseColor("#39C5BB"); c.drawRect(0f, 10f, 16f, 12f, p)
        // Animated scrolling chevrons >>>
        for (i in 0..2) {
            val x = (i * 5 + frame * 2) % 14
            p.color = if (i == frame) Color.parseColor("#FFD54F") else Color.parseColor("#FF4D8D")
            c.drawRect(x.toFloat(), 12f, (x + 2).toFloat(), 15f, p)
        }
        return bmp
    }

    private fun buildCannonTile(): Bitmap {
        val bmp = Bitmap.createBitmap(16, 16, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        val p = Paint()
        p.color = Color.parseColor("#0A0D18"); c.drawRect(0f, 0f, 16f, 16f, p)
        p.color = Color.parseColor("#242B42"); c.drawRect(1f, 1f, 15f, 15f, p)
        p.color = Color.parseColor("#475569"); c.drawRect(2f, 2f, 14f, 4f, p)
        // Speaker/cannon side barrels
        p.color = Color.parseColor("#020617"); c.drawRect(0f, 5f, 3f, 11f, p); c.drawRect(13f, 5f, 16f, 11f, p)
        // Center neon music-skull emblem
        p.color = Color.parseColor("#FF4D8D"); c.drawRect(5f, 5f, 11f, 11f, p)
        p.color = Color.WHITE; c.drawRect(6f, 6f, 8f, 8f, p); c.drawRect(9f, 6f, 10f, 8f, p)
        return bmp
    }

    private fun buildSynthBulletSprite(frame: Int, facingRight: Boolean): Bitmap {
        val bmp = Bitmap.createBitmap(16, 16, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        val p = Paint()
        // Sleek dark metallic bullet body with neon pink thruster!
        p.color = Color.parseColor("#0F172A"); c.drawRect(2f, 3f, 15f, 13f, p)
        p.color = Color.parseColor("#334155"); c.drawRect(3f, 4f, 13f, 12f, p)
        p.color = Color.parseColor("#94A3B8"); c.drawRect(4f, 5f, 11f, 7f, p)
        // Angry glowing cyan eye on nose
        p.color = Color.WHITE; c.drawRect(4f, 7f, 8f, 10f, p)
        p.color = Color.parseColor("#FF2E7A"); c.drawRect(4f, 8f, 6f, 10f, p)
        // Thruster flame on tail
        p.color = if (frame == 0) Color.parseColor("#FFD54F") else Color.parseColor("#FF4D8D")
        c.drawRect(13f, 5f, 16f, 11f, p)
        return if (facingRight) flipHorizontal(bmp) else bmp
    }

    private fun buildWarpPipeTopTile(left: Boolean, frame: Int): Bitmap {
        val bmp = Bitmap.createBitmap(16, 16, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        val p = Paint()
        // Special golden-neon Warp Pipe top so players recognize enterable pipes!
        val rim = if (frame == 0) Color.parseColor("#FFD54F") else Color.parseColor("#FFF59D")
        val body = Color.parseColor("#D97706")
        val dark = Color.parseColor("#78350F")
        p.color = dark; c.drawRect(0f, 0f, 16f, 16f, p)
        p.color = body; c.drawRect(1f, 1f, 15f, 15f, p)
        p.color = rim; c.drawRect(1f, 1f, 15f, 5f, p)
        if (left) {
            p.color = Color.parseColor("#FEF08A"); c.drawRect(3f, 2f, 6f, 15f, p)
            p.color = dark; c.drawRect(0f, 0f, 1f, 16f, p)
        } else {
            p.color = dark; c.drawRect(11f, 2f, 15f, 15f, p)
        }
        p.color = dark; c.drawRect(0f, 10f, 16f, 12f, p)
        return bmp
    }

    fun drawScaled(canvas: Canvas, bmp: Bitmap, dst: RectF, alpha: Int = 255) {
        pixelPaint.alpha = alpha
        canvas.drawBitmap(bmp, null, dst, pixelPaint)
        pixelPaint.alpha = 255
    }

    fun drawScaled(canvas: Canvas, bmp: Bitmap, dst: Rect, alpha: Int = 255) {
        pixelPaint.alpha = alpha
        canvas.drawBitmap(bmp, null, dst, pixelPaint)
        pixelPaint.alpha = 255
    }

    private fun flipHorizontal(src: Bitmap): Bitmap {
        val m = Matrix().apply { preScale(-1f, 1f) }
        return Bitmap.createBitmap(src, 0, 0, src.width, src.height, m, false)
    }

    private fun blendColor(c1: Int, c2: Int, ratio: Float): Int {
        val inv = 1f - ratio
        val r = (Color.red(c1) * inv + Color.red(c2) * ratio).toInt().coerceIn(0, 255)
        val g = (Color.green(c1) * inv + Color.green(c2) * ratio).toInt().coerceIn(0, 255)
        val b = (Color.blue(c1) * inv + Color.blue(c2) * ratio).toInt().coerceIn(0, 255)
        return Color.rgb(r, g, b)
    }
}
