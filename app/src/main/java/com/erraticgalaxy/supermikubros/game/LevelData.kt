package com.erraticgalaxy.supermikubros.game

import com.erraticgalaxy.supermikubros.audio.MusicTrack
import com.erraticgalaxy.supermikubros.graphics.LevelTheme

enum class TileType(val solid: Boolean, val breakable: Boolean = false, val lethal: Boolean = false) {
    EMPTY(false),
    GROUND(true),
    BRICK(true, breakable = true),
    Q_COIN(true),
    Q_POWER(true),
    Q_STAR(true),
    Q_ONE_UP(true),
    USED(true),
    HARD(true),
    PIPE_TL(true),
    PIPE_TR(true),
    PIPE_BL(true),
    PIPE_BR(true),
    BRIDGE(true),
    LAVA(false, lethal = true),
    COIN(false),
    FLAGPOLE(false),
    FLAG_TOP(false),
    AXE_SWITCH(false),
    // --- New Interactive Tiles ---
    SPRING(true),           // Musical Drum Bounce Pad
    DONUT(true),            // Beat-Drop shaking falling platform
    P_SWITCH(false),        // Remix P-Switch (Brick <-> Coin swap!)
    CHECKPOINT(false),      // Mid-stage Concert Mic Stand checkpoint
    STAR_COIN(false),       // Giant Collectible Golden Star Note (3 per stage)
    BEAT_PINK(true),        // Rhythm Beat Block (solid on Beat A)
    BEAT_TEAL(true),        // Rhythm Beat Block (solid on Beat B)
    CRACKED_BLOCK(true),    // Reinforced Bass-Block (shattered by MEIKO stomp / shell / fire / star!)
    SPEED_PAD(false),       // Equalizer Turbo Boost Pad
    CANNON(true),           // Bullet-Speaker Blaster turret
    MULTI_COIN_BRICK(true), // Classic 10-coin rapid-bump Mario brick
    HIDDEN_ONE_UP(false),   // Invisible block that pops out a 1-UP when bumped from below
    HIDDEN_COIN(false)      // Invisible stair/coin block when bumped from below
}

enum class EnemyKind {
    GLITCH_BOT,      // Goomba-style walker
    BEAT_SHELL,      // Koopa-style shell enemy
    SPEAKER_PLANT,   // Pipe piranha hazard
    DIVA_BOSS,       // World 1-4 castle boss
    SYNTH_BULLET     // Bullet-Speaker synth rocket (stompable mid-air!)
}

data class EnemySpawn(
    val kind: EnemyKind,
    val tileX: Int,
    val tileY: Int
)

data class MovingPlatformDef(
    val startX: Float,
    val startY: Float,
    val widthTiles: Int,
    val moveRangeX: Float,
    val moveRangeY: Float,
    val speed: Float
)

data class WarpPipeDef(
    val entryPipeX: Int,
    val entryPipeTopY: Int,
    val destX: Float,
    val destY: Float,
    val isBonusExit: Boolean = false,
    val destCamMinX: Float = 0f,
    val destCamMaxX: Float = -1f
)

data class LaserSpinnerDef(
    val pivotX: Int,
    val pivotY: Int,
    val orbCount: Int = 5,
    val speedRadPerSec: Float = 1.9f,
    val startAngle: Float = 0f
)

data class LevelSpec(
    val index: Int,
    val worldCode: String,
    val name: String,
    val subtitle: String,
    val theme: LevelTheme,
    val musicTrack: MusicTrack,
    val width: Int,
    val height: Int,
    val timeLimitSec: Int,
    val spawnTileX: Int,
    val spawnTileY: Int,
    val goalTileX: Int,
    val isCastleBoss: Boolean,
    val tiles: Array<Array<TileType>>,
    val enemies: List<EnemySpawn>,
    val movingPlatforms: List<MovingPlatformDef>,
    val mainPlayableWidth: Int = width,
    val warpPipes: List<WarpPipeDef> = emptyList(),
    val laserSpinners: List<LaserSpinnerDef> = emptyList(),
    val starCoinPositions: List<Pair<Int, Int>> = emptyList()
) {
    fun getTile(tx: Int, ty: Int): TileType {
        if (tx < 0 || tx >= width || ty < 0 || ty >= height) return TileType.EMPTY
        return tiles[ty][tx]
    }

    fun setTile(tx: Int, ty: Int, type: TileType) {
        if (tx in 0 until width && ty in 0 until height) {
            tiles[ty][tx] = type
        }
    }
}

object LevelLibrary {

    const val LEVEL_HEIGHT = 15 // 15 vertical tiles (rows 0..14, ground at rows 13..14)
    const val LEVEL_COUNT = 4

    data class LevelMeta(
        val index: Int,
        val worldCode: String,
        val name: String,
        val subtitle: String,
        val theme: LevelTheme
    )

    val allLevelsMeta: List<LevelMeta> = listOf(
        LevelMeta(0, "1-1", "Melody Meadow", "Classic Synth Overworld", LevelTheme.MELODY_MEADOW),
        LevelMeta(1, "1-2", "Neon Underground", "Bassline Cavern & Shells", LevelTheme.NEON_UNDERGROUND),
        LevelMeta(2, "1-3", "Sky Synthway", "Cloud Bridges & High Jumps", LevelTheme.SKY_SYNTHWAY),
        LevelMeta(3, "1-4", "Diva Castle", "Lava Fortress & Mech Boss", LevelTheme.DIVA_CASTLE)
    )

    fun buildLevel(index: Int): LevelSpec {
        return when (index.coerceIn(0, LEVEL_COUNT - 1)) {
            0 -> buildWorld1_1()
            1 -> buildWorld1_2()
            2 -> buildWorld1_3()
            else -> buildWorld1_4()
        }
    }

    private fun emptyGrid(w: Int, h: Int = LEVEL_HEIGHT): Array<Array<TileType>> =
        Array(h) { Array(w) { TileType.EMPTY } }

    private fun fillGround(grid: Array<Array<TileType>>, xStart: Int, xEnd: Int, topRow: Int = 13) {
        for (x in xStart..xEnd) {
            if (x in grid[0].indices) {
                for (y in topRow until grid.size) grid[y][x] = TileType.GROUND
            }
        }
    }

    private fun placePipe(grid: Array<Array<TileType>>, x: Int, topY: Int, groundY: Int = 13) {
        if (x < 0 || x + 1 >= grid[0].size) return
        grid[topY][x] = TileType.PIPE_TL
        grid[topY][x + 1] = TileType.PIPE_TR
        for (y in (topY + 1) until groundY) {
            grid[y][x] = TileType.PIPE_BL
            grid[y][x + 1] = TileType.PIPE_BR
        }
    }

    private fun placeStairs(grid: Array<Array<TileType>>, startX: Int, height: Int, ascending: Boolean, groundY: Int = 13) {
        for (i in 0 until height) {
            val colH = if (ascending) i + 1 else height - i
            val tx = startX + i
            for (h in 0 until colH) {
                val ty = groundY - 1 - h
                if (tx in grid[0].indices && ty in grid.indices) {
                    grid[ty][tx] = TileType.HARD
                }
            }
        }
    }

    private fun placeFlagpole(grid: Array<Array<TileType>>, x: Int, groundY: Int = 13) {
        grid[groundY - 1][x] = TileType.HARD
        for (y in 3..(groundY - 2)) {
            grid[y][x] = TileType.FLAGPOLE
        }
        grid[2][x] = TileType.FLAG_TOP
    }

    private fun placeCoinArc(grid: Array<Array<TileType>>, centerX: Int, peakY: Int) {
        val offsets = listOf(-2 to 1, -1 to 0, 0 to 0, 1 to 0, 2 to 1)
        for ((dx, dy) in offsets) {
            val tx = centerX + dx
            val ty = peakY + dy
            if (tx in grid[0].indices && ty in grid.indices && grid[ty][tx] == TileType.EMPTY) {
                grid[ty][tx] = TileType.COIN
            }
        }
    }

    /**
     * Builds a tucked-away Secret Coin Vault past mainPlayableWidth with walls, ceiling,
     * floor, collectible coins, a Golden Star Note, and an exit Golden Warp Pipe.
     */
    private fun placeBonusVault(
        grid: Array<Array<TileType>>,
        vaultStartX: Int,
        vaultEndX: Int,
        floorRow: Int = 13,
        starX: Int,
        starY: Int,
        withPSwitch: Boolean = false,
        withPowerUp: Boolean = false
    ) {
        fillGround(grid, vaultStartX, vaultEndX, topRow = floorRow)
        for (x in vaultStartX..vaultEndX) {
            grid[1][x] = TileType.HARD
            grid[2][x] = TileType.HARD
        }
        for (y in 2 until floorRow) {
            grid[y][vaultStartX] = TileType.HARD
            grid[y][vaultEndX] = TileType.HARD
        }
        // Rich coin fountain + optional P-Switch brick ceiling!
        for (x in (vaultStartX + 4)..(vaultEndX - 6)) {
            grid[floorRow - 4][x] = if (withPSwitch) TileType.BRICK else TileType.COIN
            grid[floorRow - 5][x] = TileType.COIN
            if (x % 2 == 0) grid[floorRow - 3][x] = TileType.COIN
        }
        if (withPSwitch) {
            grid[floorRow - 1][vaultStartX + 3] = TileType.P_SWITCH
        }
        if (withPowerUp) {
            grid[floorRow - 4][vaultStartX + 3] = TileType.Q_POWER
        }
        grid[starY][starX] = TileType.STAR_COIN
        // Exit Golden Warp Pipe with solid ground 2 tiles to its left so every character can jump onto it
        placePipe(grid, vaultEndX - 3, floorRow - 2, groundY = floorRow)
    }

    /**
     * WORLD 1-1: Melody Meadow — classic Super Mario Bros. 1-1 pacing supercharged with
     * a Secret Warp Pipe Vault, Springs, Donut/Beat Blocks, P-Switch, Checkpoint & 3 Star Notes!
     */
    private fun buildWorld1_1(): LevelSpec {
        val mainW = 186
        val w = 216
        val g = emptyGrid(w)
        val enemies = mutableListOf<EnemySpawn>()
        val platforms = mutableListOf<MovingPlatformDef>()
        val warps = mutableListOf<WarpPipeDef>()
        val spinners = mutableListOf<LaserSpinnerDef>()

        // Ground segments with Mario-style pits
        fillGround(g, 0, 64)
        fillGround(g, 68, 86)
        fillGround(g, 90, 145)
        fillGround(g, 149, mainW - 1)

        // Introductory ?-block + brick row (iconic 1-1 opening + 8-coin multi-hit brick!)
        g[9][14] = TileType.Q_COIN
        g[9][18] = TileType.BRICK
        g[9][19] = TileType.Q_POWER
        g[9][20] = TileType.MULTI_COIN_BRICK
        g[9][21] = TileType.Q_COIN
        g[9][22] = TileType.BRICK
        g[5][20] = TileType.Q_COIN
        // Musical Drum Springboard to bounce up to the upper block early!
        g[12][24] = TileType.SPRING

        enemies += EnemySpawn(EnemyKind.GLITCH_BOT, 21, 12)

        // Pipes section (pipe at 36 is an enterable Golden Warp Pipe -> Secret Coin Vault!)
        placePipe(g, 27, 11)
        placePipe(g, 36, 10)
        enemies += EnemySpawn(EnemyKind.GLITCH_BOT, 33, 12)
        placePipe(g, 45, 9)
        enemies += EnemySpawn(EnemyKind.SPEAKER_PLANT, 45, 8)
        enemies += EnemySpawn(EnemyKind.GLITCH_BOT, 49, 12)
        enemies += EnemySpawn(EnemyKind.GLITCH_BOT, 51, 12)
        placePipe(g, 56, 9)
        enemies += EnemySpawn(EnemyKind.SPEAKER_PLANT, 56, 8)

        // Hidden invisible stair coin + classic hidden 1-UP before first pit!
        g[10][60] = TileType.HIDDEN_COIN
        g[8][62] = TileType.HIDDEN_ONE_UP

        // Coin arc over first pit
        placeCoinArc(g, 66, 9)

        // Mid-stage brick canopy + Power-Up + Star
        g[9][74] = TileType.BRICK
        g[9][75] = TileType.Q_POWER
        g[9][76] = TileType.BRICK
        for (x in 77..84) g[5][x] = TileType.BRICK
        g[5][80] = TileType.Q_COIN
        g[5][81] = TileType.Q_COIN
        enemies += EnemySpawn(EnemyKind.GLITCH_BOT, 78, 4)
        enemies += EnemySpawn(EnemyKind.BEAT_SHELL, 82, 12)

        // Second pit coin arc + optional shaking Donut Blocks shortcut!
        placeCoinArc(g, 88, 9)
        g[11][87] = TileType.DONUT
        g[11][88] = TileType.DONUT
        g[11][89] = TileType.DONUT

        // Mid-stage Concert Mic Checkpoint + REMIX P-Switch!
        g[12][91] = TileType.CHECKPOINT
        g[12][93] = TileType.P_SWITCH

        // Star block + double brick aisle + Rhythm Beat Blocks bonus skywalk!
        g[9][94] = TileType.BRICK
        g[9][95] = TileType.Q_STAR
        g[9][96] = TileType.BRICK
        g[5][98] = TileType.BEAT_PINK
        g[5][99] = TileType.BEAT_PINK
        g[5][101] = TileType.BEAT_TEAL
        g[5][102] = TileType.BEAT_TEAL
        for (x in 98..102) g[4][x] = TileType.COIN
        enemies += EnemySpawn(EnemyKind.GLITCH_BOT, 99, 12)
        enemies += EnemySpawn(EnemyKind.GLITCH_BOT, 101, 12)
        enemies += EnemySpawn(EnemyKind.BEAT_SHELL, 107, 12)

        // Multi-tier brick platforms + Springboard up to Star Note #2!
        g[9][104] = TileType.Q_COIN
        g[9][107] = TileType.Q_COIN
        g[9][110] = TileType.Q_COIN
        g[5][107] = TileType.Q_POWER
        g[12][113] = TileType.SPRING
        for (x in 115..121) g[5][x] = TileType.BRICK
        for (x in 116..120) g[4][x] = TileType.COIN
        g[2][118] = TileType.STAR_COIN // Star Note #2 high above canopy!
        // Cracked Bass-Block cache (shatter with MEIKO stomp, shell kick, fire, or star!)
        g[12][124] = TileType.CRACKED_BLOCK
        g[11][124] = TileType.CRACKED_BLOCK
        g[12][125] = TileType.COIN
        g[12][126] = TileType.COIN
        enemies += EnemySpawn(EnemyKind.GLITCH_BOT, 118, 12)
        enemies += EnemySpawn(EnemyKind.GLITCH_BOT, 120, 12)

        // Classic twin stairs + Equalizer Turbo Boost Pad!
        placeStairs(g, 128, 4, ascending = true)
        placeStairs(g, 134, 4, ascending = false)
        g[12][139] = TileType.SPEED_PAD
        g[12][140] = TileType.SPEED_PAD
        enemies += EnemySpawn(EnemyKind.BEAT_SHELL, 141, 12)

        // Pit stairs
        placeStairs(g, 142, 4, ascending = true)
        placeCoinArc(g, 147, 7)
        placeStairs(g, 149, 4, ascending = false)

        // Pre-flagpole pipe + Springboard for Star Note #3!
        g[12][154] = TileType.SPRING
        placePipe(g, 156, 11)
        g[6][159] = TileType.STAR_COIN // Star Note #3 above pipe!
        enemies += EnemySpawn(EnemyKind.GLITCH_BOT, 161, 12)
        enemies += EnemySpawn(EnemyKind.GLITCH_BOT, 163, 12)

        // Grand finale staircase to Flagpole!
        placeStairs(g, 165, 8, ascending = true)
        for (y in 5..12) g[y][173] = TileType.HARD
        val flagX = 178
        placeFlagpole(g, flagX)

        // Secret Coin Vault behind main stage (x = 192..212) holding Star Note #1!
        val vaultStart = 192
        val vaultEnd = 212
        val star1 = 202 to 7
        placeBonusVault(g, vaultStart, vaultEnd, floorRow = 13, starX = star1.first, starY = star1.second)
        warps += WarpPipeDef(
            entryPipeX = 36,
            entryPipeTopY = 10,
            destX = (vaultStart + 2).toFloat(),
            destY = 12f,
            isBonusExit = false,
            destCamMinX = vaultStart.toFloat(),
            destCamMaxX = (vaultEnd + 1).toFloat()
        )
        warps += WarpPipeDef(
            entryPipeX = vaultEnd - 3,
            entryPipeTopY = 11,
            destX = 70f,
            destY = 12f,
            isBonusExit = true
        )

        return LevelSpec(
            index = 0,
            worldCode = "1-1",
            name = "Melody Meadow",
            subtitle = "Synth Overworld & Secret Vault",
            theme = LevelTheme.MELODY_MEADOW,
            musicTrack = MusicTrack.OVERWORLD,
            width = w,
            height = LEVEL_HEIGHT,
            timeLimitSec = 400,
            spawnTileX = 3,
            spawnTileY = 11,
            goalTileX = flagX,
            isCastleBoss = false,
            tiles = g,
            enemies = enemies,
            movingPlatforms = platforms,
            mainPlayableWidth = mainW,
            warpPipes = warps,
            laserSpinners = spinners,
            starCoinPositions = listOf(star1, 118 to 2, 159 to 6)
        )
    }

    /**
     * WORLD 1-2: Neon Underground — Bassline Cavern with Beat-Shell Cracked-Block Bowling,
     * Laser Spinners, Secret P-Switch Vault, Bullet Cannon & 3 Star Notes!
     */
    private fun buildWorld1_2(): LevelSpec {
        val mainW = 180
        val w = 210
        val g = emptyGrid(w)
        val enemies = mutableListOf<EnemySpawn>()
        val platforms = mutableListOf<MovingPlatformDef>()
        val warps = mutableListOf<WarpPipeDef>()
        val spinners = mutableListOf<LaserSpinnerDef>()

        // Cavern ceiling across most of stage
        for (x in 6..158) g[1][x] = TileType.BRICK

        fillGround(g, 0, 52)
        fillGround(g, 56, 98)
        fillGround(g, 105, 132)
        fillGround(g, 142, mainW - 1)

        // Opening power-up & coin row (with multi-coin brick!)
        g[9][10] = TileType.Q_POWER
        g[9][11] = TileType.Q_COIN
        g[9][12] = TileType.MULTI_COIN_BRICK
        g[9][13] = TileType.Q_COIN
        g[9][14] = TileType.Q_COIN
        enemies += EnemySpawn(EnemyKind.GLITCH_BOT, 16, 12)
        enemies += EnemySpawn(EnemyKind.GLITCH_BOT, 18, 12)

        // Stepped brick pillars & Beat-Shell bowling alley -> smash Cracked Bass-Blocks for Star Note #1!
        placeStairs(g, 22, 3, ascending = true)
        enemies += EnemySpawn(EnemyKind.BEAT_SHELL, 28, 12)
        enemies += EnemySpawn(EnemyKind.GLITCH_BOT, 34, 12)
        enemies += EnemySpawn(EnemyKind.GLITCH_BOT, 36, 12)
        enemies += EnemySpawn(EnemyKind.GLITCH_BOT, 38, 12)
        g[12][40] = TileType.CRACKED_BLOCK
        g[11][40] = TileType.CRACKED_BLOCK
        g[12][42] = TileType.STAR_COIN // Star Note #1 behind cracked blocks!
        g[8][43] = TileType.HIDDEN_ONE_UP

        // Elevated coin vault
        for (x in 31..40) g[7][x] = TileType.BRICK
        for (x in 32..39) g[6][x] = TileType.COIN
        g[7][35] = TileType.Q_STAR

        placePipe(g, 46, 10)
        enemies += EnemySpawn(EnemyKind.SPEAKER_PLANT, 46, 9)

        // First moving lift over pit
        platforms += MovingPlatformDef(startX = 53f, startY = 10f, widthTiles = 3, moveRangeX = 0f, moveRangeY = 2.6f, speed = 1.6f)
        placeCoinArc(g, 54, 6)

        // Underground pipe gauntlet (Pipe at 70 is Golden Warp Pipe -> Secret P-Switch Vault!)
        placePipe(g, 62, 10)
        enemies += EnemySpawn(EnemyKind.SPEAKER_PLANT, 62, 9)
        g[6][66] = TileType.HARD
        spinners += LaserSpinnerDef(pivotX = 66, pivotY = 6, orbCount = 4, speedRadPerSec = 1.75f)
        placePipe(g, 70, 9)
        enemies += EnemySpawn(EnemyKind.BEAT_SHELL, 66, 12)
        placePipe(g, 78, 10)
        enemies += EnemySpawn(EnemyKind.SPEAKER_PLANT, 78, 9)

        // Mid-cavern Concert Mic Checkpoint!
        g[12][82] = TileType.CHECKPOINT

        // Brick room with power-up + Multi-coin brick + 1-UP
        for (x in 84..94) g[8][x] = TileType.BRICK
        g[8][86] = TileType.MULTI_COIN_BRICK
        g[8][87] = TileType.Q_POWER
        g[8][91] = TileType.Q_ONE_UP
        g[12][89] = TileType.SPRING
        enemies += EnemySpawn(EnemyKind.GLITCH_BOT, 86, 12)
        enemies += EnemySpawn(EnemyKind.BEAT_SHELL, 92, 12)

        // Wide chasm with horizontal moving platform + high Rhythm Beat Block shortcut!
        platforms += MovingPlatformDef(startX = 100f, startY = 10.5f, widthTiles = 3, moveRangeX = 3.5f, moveRangeY = 0f, speed = 1.8f)
        g[7][99] = TileType.BEAT_PINK
        g[7][100] = TileType.BEAT_PINK
        g[7][102] = TileType.BEAT_TEAL
        g[7][103] = TileType.BEAT_TEAL
        placeCoinArc(g, 101, 5)

        // Multi-level cavern sprint + Bullet-Speaker Cannon!
        for (x in 110..126) g[9][x] = TileType.BRICK
        for (x in 112..124 step 2) g[8][x] = TileType.COIN
        g[12][129] = TileType.CANNON
        enemies += EnemySpawn(EnemyKind.GLITCH_BOT, 114, 8)
        enemies += EnemySpawn(EnemyKind.BEAT_SHELL, 120, 8)
        enemies += EnemySpawn(EnemyKind.GLITCH_BOT, 118, 12)
        enemies += EnemySpawn(EnemyKind.GLITCH_BOT, 122, 12)

        // Dual moving elevators to exit surface
        platforms += MovingPlatformDef(startX = 134f, startY = 11f, widthTiles = 3, moveRangeX = 0f, moveRangeY = 3.2f, speed = 1.9f)
        platforms += MovingPlatformDef(startX = 138f, startY = 8f, widthTiles = 3, moveRangeX = 0f, moveRangeY = 2.5f, speed = 1.5f)

        // Equalizer Speed Boost + Springboard to Star Note #3 before exit stairs!
        g[12][145] = TileType.SPEED_PAD
        g[12][146] = TileType.SPEED_PAD
        g[12][151] = TileType.SPRING
        g[5][153] = TileType.STAR_COIN // Star Note #3!

        // Exit staircase & Flagpole
        placeStairs(g, 158, 7, ascending = true)
        val flagX = 169
        placeFlagpole(g, flagX)

        // Secret P-Switch Bass Vault (x = 186..206) holding Star Note #2!
        val vaultStart = 186
        val vaultEnd = 206
        val star2 = 196 to 7
        placeBonusVault(g, vaultStart, vaultEnd, floorRow = 13, starX = star2.first, starY = star2.second, withPSwitch = true)
        warps += WarpPipeDef(
            entryPipeX = 70,
            entryPipeTopY = 9,
            destX = (vaultStart + 2).toFloat(),
            destY = 12f,
            isBonusExit = false,
            destCamMinX = vaultStart.toFloat(),
            destCamMaxX = (vaultEnd + 1).toFloat()
        )
        warps += WarpPipeDef(
            entryPipeX = vaultEnd - 3,
            entryPipeTopY = 11,
            destX = 107f,
            destY = 12f,
            isBonusExit = true
        )

        return LevelSpec(
            index = 1,
            worldCode = "1-2",
            name = "Neon Underground",
            subtitle = "Bassline Cavern, Shells & Lasers",
            theme = LevelTheme.NEON_UNDERGROUND,
            musicTrack = MusicTrack.UNDERGROUND,
            width = w,
            height = LEVEL_HEIGHT,
            timeLimitSec = 400,
            spawnTileX = 3,
            spawnTileY = 11,
            goalTileX = flagX,
            isCastleBoss = false,
            tiles = g,
            enemies = enemies,
            movingPlatforms = platforms,
            mainPlayableWidth = mainW,
            warpPipes = warps,
            laserSpinners = spinners,
            starCoinPositions = listOf(42 to 12, star2, 153 to 5)
        )
    }

    /**
     * WORLD 1-3: Sky Synthway — Rhythm Beat Bridges, Shaking Donut Blocks, Bounce Springs,
     * Bullet-Speaker Sky Hops, Cloud Vault & 3 Star Notes!
     */
    private fun buildWorld1_3(): LevelSpec {
        val mainW = 180
        val w = 210
        val g = emptyGrid(w)
        val enemies = mutableListOf<EnemySpawn>()
        val platforms = mutableListOf<MovingPlatformDef>()
        val warps = mutableListOf<WarpPipeDef>()

        // Starting cloud island
        fillGround(g, 0, 18)
        g[9][10] = TileType.Q_POWER
        g[9][12] = TileType.MULTI_COIN_BRICK
        g[12][16] = TileType.SPRING

        // Floating sky bridges
        fun placeBridge(xStart: Int, xEnd: Int, y: Int) {
            for (x in xStart..xEnd) g[y][x] = TileType.BRIDGE
        }

        placeBridge(21, 30, 11)
        g[7][24] = TileType.HIDDEN_COIN
        g[10][29] = TileType.SPRING
        placeCoinArc(g, 25, 8)
        enemies += EnemySpawn(EnemyKind.GLITCH_BOT, 27, 10)

        placeBridge(33, 44, 9)
        g[5][38] = TileType.Q_COIN
        g[5][39] = TileType.Q_POWER
        enemies += EnemySpawn(EnemyKind.BEAT_SHELL, 37, 8)
        enemies += EnemySpawn(EnemyKind.GLITCH_BOT, 42, 8)

        // Shaking Donut Blocks between bridges!
        g[10][45] = TileType.DONUT
        g[10][46] = TileType.DONUT

        placeBridge(47, 56, 12)
        g[11][55] = TileType.SPRING
        placeCoinArc(g, 51, 9)

        // Moving horizontal cloud shuttle + Rhythm Beat-Block Star Note #1 Skywalk!
        platforms += MovingPlatformDef(startX = 59f, startY = 10f, widthTiles = 3, moveRangeX = 4.5f, moveRangeY = 0f, speed = 2.0f)
        g[7][59] = TileType.BEAT_PINK
        g[7][60] = TileType.BEAT_PINK
        g[7][62] = TileType.BEAT_TEAL
        g[7][63] = TileType.BEAT_TEAL
        g[7][65] = TileType.BEAT_PINK
        g[7][66] = TileType.BEAT_PINK
        g[4][63] = TileType.STAR_COIN // Star Note #1 above Rhythm Beat Blocks!

        // Twin vertical sky decks + Mid-Sky Concert Mic Checkpoint + Bullet Cannon!
        placeBridge(69, 82, 11)
        g[10][70] = TileType.CHECKPOINT
        placeBridge(72, 80, 7)
        for (x in 73..79) g[6][x] = TileType.COIN
        g[10][81] = TileType.CANNON
        enemies += EnemySpawn(EnemyKind.GLITCH_BOT, 75, 10)
        enemies += EnemySpawn(EnemyKind.BEAT_SHELL, 79, 10)
        g[7][76] = TileType.Q_STAR

        // Vertical elevator tower
        platforms += MovingPlatformDef(startX = 85f, startY = 10f, widthTiles = 3, moveRangeX = 0f, moveRangeY = 3.2f, speed = 1.8f)

        placeBridge(91, 106, 8)
        g[7][92] = TileType.P_SWITCH
        enemies += EnemySpawn(EnemyKind.GLITCH_BOT, 95, 7)
        enemies += EnemySpawn(EnemyKind.GLITCH_BOT, 98, 7)
        enemies += EnemySpawn(EnemyKind.BEAT_SHELL, 103, 7)
        g[4][98] = TileType.Q_ONE_UP
        g[3][101] = TileType.STAR_COIN // Star Note #2 high sky jump!
        g[7][105] = TileType.SPRING

        // Stepping-stone mini clouds + Donut Blocks + Hidden 1-UP!
        placeBridge(109, 112, 10)
        g[6][110] = TileType.HIDDEN_ONE_UP
        placeCoinArc(g, 114, 7)
        placeBridge(116, 119, 9)
        g[9][120] = TileType.DONUT
        g[9][121] = TileType.DONUT
        placeBridge(123, 126, 11)
        platforms += MovingPlatformDef(startX = 129f, startY = 9.5f, widthTiles = 3, moveRangeX = 4f, moveRangeY = 0f, speed = 2.1f)

        // Final athletic runway with Bullet Cannon & Equalizer Boost Pads!
        placeBridge(138, 152, 10)
        g[9][139] = TileType.CANNON
        g[6][144] = TileType.Q_POWER
        g[9][146] = TileType.SPEED_PAD
        g[9][147] = TileType.SPEED_PAD
        enemies += EnemySpawn(EnemyKind.BEAT_SHELL, 143, 9)
        enemies += EnemySpawn(EnemyKind.GLITCH_BOT, 148, 9)
        enemies += EnemySpawn(EnemyKind.GLITCH_BOT, 150, 9)

        // Landing cloud island + Golden Warp Pipe to Secret Cloud Vault + Flagpole!
        fillGround(g, 155, mainW - 1)
        placePipe(g, 157, 11)
        placeStairs(g, 161, 7, ascending = true)
        val flagX = 171
        placeFlagpole(g, flagX)

        // Secret Cloud Vault (x = 186..206) holding Star Note #3!
        val vaultStart = 186
        val vaultEnd = 206
        val star3 = 196 to 6
        placeBonusVault(g, vaultStart, vaultEnd, floorRow = 13, starX = star3.first, starY = star3.second, withPowerUp = true)
        warps += WarpPipeDef(
            entryPipeX = 157,
            entryPipeTopY = 11,
            destX = (vaultStart + 2).toFloat(),
            destY = 12f,
            isBonusExit = false,
            destCamMinX = vaultStart.toFloat(),
            destCamMaxX = (vaultEnd + 1).toFloat()
        )
        warps += WarpPipeDef(
            entryPipeX = vaultEnd - 3,
            entryPipeTopY = 11,
            destX = 160f,
            destY = 12f,
            isBonusExit = true
        )

        return LevelSpec(
            index = 2,
            worldCode = "1-3",
            name = "Sky Synthway",
            subtitle = "Beat Blocks, Springs & Cloud Vault",
            theme = LevelTheme.SKY_SYNTHWAY,
            musicTrack = MusicTrack.SKY_SYNTH,
            width = w,
            height = LEVEL_HEIGHT,
            timeLimitSec = 400,
            spawnTileX = 3,
            spawnTileY = 11,
            goalTileX = flagX,
            isCastleBoss = false,
            tiles = g,
            enemies = enemies,
            movingPlatforms = platforms,
            mainPlayableWidth = mainW,
            warpPipes = warps,
            starCoinPositions = listOf(63 to 4, 101 to 3, star3)
        )
    }

    /**
     * WORLD 1-4: Diva Castle — synth-lava fortress with Spinning Laser Fire-Bars,
     * Bullet Cannons, Rhythm Beat Shortcuts, Mid-Castle Checkpoint, Secret Armory & Glitch-Diva Boss!
     */
    private fun buildWorld1_4(): LevelSpec {
        val mainW = 166
        val w = 196
        val g = emptyGrid(w)
        val enemies = mutableListOf<EnemySpawn>()
        val platforms = mutableListOf<MovingPlatformDef>()
        val warps = mutableListOf<WarpPipeDef>()
        val spinners = mutableListOf<LaserSpinnerDef>()

        // Castle stone roof
        for (x in 0 until w) {
            g[0][x] = TileType.HARD
            g[1][x] = TileType.HARD
        }

        // Lava fills bottom row everywhere except solid floor
        for (x in 0 until mainW) {
            g[14][x] = TileType.LAVA
            g[13][x] = TileType.LAVA
        }

        // Solid fortress stone islands
        fillGround(g, 0, 22, topRow = 12)
        fillGround(g, 28, 48, topRow = 12)
        fillGround(g, 55, 76, topRow = 12)
        fillGround(g, 84, 106, topRow = 12)
        fillGround(g, 114, 130, topRow = 12)
        // Boss arena floor + bridge + post-bridge victory dais
        fillGround(g, 131, 135, topRow = 11)
        for (x in 136..151) g[11][x] = TileType.BRIDGE
        fillGround(g, 152, mainW - 1, topRow = 11)

        // Opening power-up so player can gear up for castle
        g[8][10] = TileType.Q_POWER
        g[8][12] = TileType.MULTI_COIN_BRICK
        g[8][14] = TileType.Q_POWER
        enemies += EnemySpawn(EnemyKind.GLITCH_BOT, 18, 11)

        // First lava crossing bridge + coins
        for (x in 24..26) g[11][x] = TileType.BRIDGE
        placeCoinArc(g, 25, 8)

        // Castle corridor with Spinning Laser Fire-Bar, Bullet Cannon & upper brick route
        for (x in 32..44) g[8][x] = TileType.BRICK
        g[8][38] = TileType.Q_POWER
        g[11][38] = TileType.HARD
        spinners += LaserSpinnerDef(pivotX = 38, pivotY = 11, orbCount = 4, speedRadPerSec = 1.85f)
        g[11][47] = TileType.CANNON
        enemies += EnemySpawn(EnemyKind.BEAT_SHELL, 35, 11)
        enemies += EnemySpawn(EnemyKind.GLITCH_BOT, 41, 11)
        enemies += EnemySpawn(EnemyKind.GLITCH_BOT, 44, 11)

        // Moving platform over lava pit + upper Donut Blocks to Star Note #1!
        platforms += MovingPlatformDef(startX = 50f, startY = 11f, widthTiles = 3, moveRangeX = 2.5f, moveRangeY = 0f, speed = 1.9f)
        g[8][50] = TileType.DONUT
        g[8][51] = TileType.DONUT
        g[8][52] = TileType.DONUT
        g[5][51] = TileType.STAR_COIN // Star Note #1 above lava!

        // Pipe & lava pillars
        placePipe(g, 60, 9, groundY = 12)
        enemies += EnemySpawn(EnemyKind.SPEAKER_PLANT, 60, 8)
        placePipe(g, 69, 9, groundY = 12)
        enemies += EnemySpawn(EnemyKind.SPEAKER_PLANT, 69, 8)
        g[11][74] = TileType.SPRING
        enemies += EnemySpawn(EnemyKind.BEAT_SHELL, 65, 11)

        // Twin lava-crossing moving lifts + Beat Blocks high shortcut!
        platforms += MovingPlatformDef(startX = 78f, startY = 11f, widthTiles = 3, moveRangeX = 0f, moveRangeY = 2.4f, speed = 1.8f)
        g[7][79] = TileType.BEAT_PINK
        g[7][80] = TileType.BEAT_PINK
        g[7][82] = TileType.BEAT_TEAL
        g[7][83] = TileType.BEAT_TEAL

        // Mid-castle Concert Mic Checkpoint + treasure room + Cracked Blocks protecting Star Note #2!
        g[11][85] = TileType.CHECKPOINT
        for (x in 90..102) g[8][x] = TileType.BRICK
        g[8][94] = TileType.Q_STAR
        g[8][98] = TileType.Q_ONE_UP
        g[11][96] = TileType.HARD
        spinners += LaserSpinnerDef(pivotX = 96, pivotY = 11, orbCount = 4, speedRadPerSec = 1.95f)
        g[7][99] = TileType.CRACKED_BLOCK
        g[6][99] = TileType.CRACKED_BLOCK
        g[6][101] = TileType.STAR_COIN // Star Note #2!
        g[11][105] = TileType.CANNON
        enemies += EnemySpawn(EnemyKind.GLITCH_BOT, 92, 11)
        enemies += EnemySpawn(EnemyKind.BEAT_SHELL, 97, 11)
        enemies += EnemySpawn(EnemyKind.GLITCH_BOT, 102, 11)

        // Approach bridge
        platforms += MovingPlatformDef(startX = 108f, startY = 11f, widthTiles = 3, moveRangeX = 2.5f, moveRangeY = 0f, speed = 2.0f)

        // Secret Armory Golden Warp Pipe + final supply blocks + Laser Spinner + Spring before Boss!
        placePipe(g, 116, 10, groundY = 12)
        g[8][122] = TileType.Q_POWER
        g[8][124] = TileType.Q_POWER
        g[11][126] = TileType.HARD
        spinners += LaserSpinnerDef(pivotX = 126, pivotY = 11, orbCount = 3, speedRadPerSec = -2.0f, startAngle = 1.5f)
        g[11][129] = TileType.SPRING

        // Boss arena: Glitch-Diva Mech + Golden Axe Switch at end of bridge!
        enemies += EnemySpawn(EnemyKind.DIVA_BOSS, 145, 9)
        val axeX = 152
        g[10][axeX] = TileType.AXE_SWITCH
        // Overhead platform in boss arena for leaping over the boss
        for (x in 139..147) g[7][x] = TileType.BRIDGE

        // Secret Diva Armory Vault (x = 172..192) holding Star Note #3 + Power-Up + P-Switch!
        val vaultStart = 172
        val vaultEnd = 192
        val star3 = 182 to 7
        placeBonusVault(
            g, vaultStart, vaultEnd, floorRow = 12,
            starX = star3.first, starY = star3.second,
            withPSwitch = true, withPowerUp = true
        )
        warps += WarpPipeDef(
            entryPipeX = 116,
            entryPipeTopY = 10,
            destX = (vaultStart + 2).toFloat(),
            destY = 11f,
            isBonusExit = false,
            destCamMinX = vaultStart.toFloat(),
            destCamMaxX = (vaultEnd + 1).toFloat()
        )
        warps += WarpPipeDef(
            entryPipeX = vaultEnd - 3,
            entryPipeTopY = 10,
            destX = 120f,
            destY = 11f,
            isBonusExit = true
        )

        return LevelSpec(
            index = 3,
            worldCode = "1-4",
            name = "Diva Castle",
            subtitle = "Lasers, Cannons & Mech Boss",
            theme = LevelTheme.DIVA_CASTLE,
            musicTrack = MusicTrack.CASTLE,
            width = w,
            height = LEVEL_HEIGHT,
            timeLimitSec = 400,
            spawnTileX = 3,
            spawnTileY = 10,
            goalTileX = axeX,
            isCastleBoss = true,
            tiles = g,
            enemies = enemies,
            movingPlatforms = platforms,
            mainPlayableWidth = mainW,
            warpPipes = warps,
            laserSpinners = spinners,
            starCoinPositions = listOf(51 to 5, 101 to 6, star3)
        )
    }
}
