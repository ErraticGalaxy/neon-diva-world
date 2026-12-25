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
    AXE_SWITCH(false)
}

enum class EnemyKind {
    GLITCH_BOT,      // Goomba-style walker
    BEAT_SHELL,      // Koopa-style shell enemy
    SPEAKER_PLANT,   // Pipe piranha hazard
    DIVA_BOSS        // World 1-4 castle boss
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
    val movingPlatforms: List<MovingPlatformDef>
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
     * WORLD 1-1: Melody Meadow — faithful to classic Super Mario Bros. 1-1 pacing!
     */
    private fun buildWorld1_1(): LevelSpec {
        val w = 186
        val g = emptyGrid(w)
        val enemies = mutableListOf<EnemySpawn>()
        val platforms = mutableListOf<MovingPlatformDef>()

        // Ground segments with Mario-style pits
        fillGround(g, 0, 64)
        fillGround(g, 68, 86)
        fillGround(g, 90, 145)
        fillGround(g, 149, w - 1)

        // Introductory ?-block + brick row (iconic 1-1 opening)
        g[9][14] = TileType.Q_COIN
        g[9][18] = TileType.BRICK
        g[9][19] = TileType.Q_POWER
        g[9][20] = TileType.BRICK
        g[9][21] = TileType.Q_COIN
        g[9][22] = TileType.BRICK
        g[5][20] = TileType.Q_COIN

        enemies += EnemySpawn(EnemyKind.GLITCH_BOT, 21, 12)

        // Pipes section
        placePipe(g, 27, 11)
        placePipe(g, 36, 10)
        enemies += EnemySpawn(EnemyKind.GLITCH_BOT, 33, 12)
        placePipe(g, 45, 9)
        enemies += EnemySpawn(EnemyKind.SPEAKER_PLANT, 45, 8)
        enemies += EnemySpawn(EnemyKind.GLITCH_BOT, 49, 12)
        enemies += EnemySpawn(EnemyKind.GLITCH_BOT, 51, 12)
        placePipe(g, 56, 9)
        enemies += EnemySpawn(EnemyKind.SPEAKER_PLANT, 56, 8)

        // Hidden 1-UP above pipe gap
        g[8][62] = TileType.Q_ONE_UP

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

        // Second pit coin arc
        placeCoinArc(g, 88, 9)

        // Star block + double brick aisle
        g[9][94] = TileType.BRICK
        g[9][95] = TileType.Q_STAR
        g[9][96] = TileType.BRICK
        enemies += EnemySpawn(EnemyKind.GLITCH_BOT, 99, 12)
        enemies += EnemySpawn(EnemyKind.GLITCH_BOT, 101, 12)
        enemies += EnemySpawn(EnemyKind.BEAT_SHELL, 107, 12)

        // Multi-tier brick platforms
        g[9][104] = TileType.Q_COIN
        g[9][107] = TileType.Q_COIN
        g[9][110] = TileType.Q_COIN
        g[5][107] = TileType.Q_POWER
        for (x in 115..121) g[5][x] = TileType.BRICK
        for (x in 116..120) g[4][x] = TileType.COIN
        enemies += EnemySpawn(EnemyKind.GLITCH_BOT, 118, 12)
        enemies += EnemySpawn(EnemyKind.GLITCH_BOT, 120, 12)

        // Classic twin stairs over gap
        placeStairs(g, 128, 4, ascending = true)
        placeStairs(g, 134, 4, ascending = false)
        enemies += EnemySpawn(EnemyKind.BEAT_SHELL, 141, 12)

        // Pit stairs
        placeStairs(g, 142, 4, ascending = true)
        placeCoinArc(g, 147, 7)
        placeStairs(g, 149, 4, ascending = false)

        // Pre-flagpole pipe & enemies
        placePipe(g, 156, 11)
        enemies += EnemySpawn(EnemyKind.GLITCH_BOT, 161, 12)
        enemies += EnemySpawn(EnemyKind.GLITCH_BOT, 163, 12)

        // Grand finale staircase to Flagpole!
        placeStairs(g, 165, 8, ascending = true)
        for (y in 5..12) g[y][173] = TileType.HARD
        val flagX = 178
        placeFlagpole(g, flagX)

        return LevelSpec(
            index = 0,
            worldCode = "1-1",
            name = "Melody Meadow",
            subtitle = "Classic Synth Overworld",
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
            movingPlatforms = platforms
        )
    }

    /**
     * WORLD 1-2: Neon Underground — underground cavern with ceiling, Beat-Shell alleys & moving platforms.
     */
    private fun buildWorld1_2(): LevelSpec {
        val w = 180
        val g = emptyGrid(w)
        val enemies = mutableListOf<EnemySpawn>()
        val platforms = mutableListOf<MovingPlatformDef>()

        // Cavern ceiling across most of stage
        for (x in 6..158) g[1][x] = TileType.BRICK

        fillGround(g, 0, 52)
        fillGround(g, 56, 98)
        fillGround(g, 105, 132)
        fillGround(g, 142, w - 1)

        // Opening power-up & coin row
        g[9][10] = TileType.Q_POWER
        for (x in 11..14) g[9][x] = TileType.Q_COIN
        enemies += EnemySpawn(EnemyKind.GLITCH_BOT, 16, 12)
        enemies += EnemySpawn(EnemyKind.GLITCH_BOT, 18, 12)

        // Stepped brick pillars & Beat-Shell bowling alley!
        placeStairs(g, 22, 3, ascending = true)
        enemies += EnemySpawn(EnemyKind.BEAT_SHELL, 28, 12)
        enemies += EnemySpawn(EnemyKind.GLITCH_BOT, 34, 12)
        enemies += EnemySpawn(EnemyKind.GLITCH_BOT, 36, 12)
        enemies += EnemySpawn(EnemyKind.GLITCH_BOT, 38, 12)

        // Elevated coin vault
        for (x in 31..40) g[7][x] = TileType.BRICK
        for (x in 32..39) g[6][x] = TileType.COIN
        g[7][35] = TileType.Q_STAR

        placePipe(g, 46, 10)
        enemies += EnemySpawn(EnemyKind.SPEAKER_PLANT, 46, 9)

        // First moving lift over pit
        platforms += MovingPlatformDef(startX = 53f, startY = 10f, widthTiles = 3, moveRangeX = 0f, moveRangeY = 2.6f, speed = 1.6f)
        placeCoinArc(g, 54, 6)

        // Underground pipe gauntlet
        placePipe(g, 62, 10)
        enemies += EnemySpawn(EnemyKind.SPEAKER_PLANT, 62, 9)
        placePipe(g, 70, 9)
        enemies += EnemySpawn(EnemyKind.BEAT_SHELL, 66, 12)
        placePipe(g, 78, 10)
        enemies += EnemySpawn(EnemyKind.SPEAKER_PLANT, 78, 9)

        // Brick room with power-up + 1-UP
        for (x in 84..94) g[8][x] = TileType.BRICK
        g[8][87] = TileType.Q_POWER
        g[8][91] = TileType.Q_ONE_UP
        enemies += EnemySpawn(EnemyKind.GLITCH_BOT, 86, 12)
        enemies += EnemySpawn(EnemyKind.BEAT_SHELL, 92, 12)

        // Wide chasm with horizontal moving neon platform!
        platforms += MovingPlatformDef(startX = 100f, startY = 10.5f, widthTiles = 3, moveRangeX = 3.5f, moveRangeY = 0f, speed = 1.8f)
        placeCoinArc(g, 101, 7)

        // Multi-level cavern sprint
        for (x in 110..126) g[9][x] = TileType.BRICK
        for (x in 112..124 step 2) g[8][x] = TileType.COIN
        enemies += EnemySpawn(EnemyKind.GLITCH_BOT, 114, 8)
        enemies += EnemySpawn(EnemyKind.BEAT_SHELL, 120, 8)
        enemies += EnemySpawn(EnemyKind.GLITCH_BOT, 118, 12)
        enemies += EnemySpawn(EnemyKind.GLITCH_BOT, 122, 12)

        // Dual moving elevators to exit surface
        platforms += MovingPlatformDef(startX = 134f, startY = 11f, widthTiles = 3, moveRangeX = 0f, moveRangeY = 3.2f, speed = 1.9f)
        platforms += MovingPlatformDef(startX = 138f, startY = 8f, widthTiles = 3, moveRangeX = 0f, moveRangeY = 2.5f, speed = 1.5f)

        // Exit staircase & Flagpole
        placeStairs(g, 158, 7, ascending = true)
        val flagX = 171
        placeFlagpole(g, flagX)

        return LevelSpec(
            index = 1,
            worldCode = "1-2",
            name = "Neon Underground",
            subtitle = "Bassline Cavern & Shells",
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
            movingPlatforms = platforms
        )
    }

    /**
     * WORLD 1-3: Sky Synthway — athletic sky bridges, moving cloud lifts & precision jumps!
     */
    private fun buildWorld1_3(): LevelSpec {
        val w = 180
        val g = emptyGrid(w)
        val enemies = mutableListOf<EnemySpawn>()
        val platforms = mutableListOf<MovingPlatformDef>()

        // Starting cloud island
        fillGround(g, 0, 18)
        g[9][10] = TileType.Q_POWER
        g[9][12] = TileType.Q_COIN

        // Floating sky bridges
        fun placeBridge(xStart: Int, xEnd: Int, y: Int) {
            for (x in xStart..xEnd) g[y][x] = TileType.BRIDGE
        }

        placeBridge(21, 30, 11)
        placeCoinArc(g, 25, 8)
        enemies += EnemySpawn(EnemyKind.GLITCH_BOT, 27, 10)

        placeBridge(33, 44, 9)
        g[5][38] = TileType.Q_COIN
        g[5][39] = TileType.Q_POWER
        enemies += EnemySpawn(EnemyKind.BEAT_SHELL, 37, 8)
        enemies += EnemySpawn(EnemyKind.GLITCH_BOT, 42, 8)

        placeBridge(47, 56, 12)
        placeCoinArc(g, 51, 9)

        // Moving horizontal cloud shuttle
        platforms += MovingPlatformDef(startX = 59f, startY = 10f, widthTiles = 3, moveRangeX = 4.5f, moveRangeY = 0f, speed = 2.0f)

        // Twin vertical sky decks
        placeBridge(69, 82, 11)
        placeBridge(72, 80, 7)
        for (x in 73..79) g[6][x] = TileType.COIN
        enemies += EnemySpawn(EnemyKind.GLITCH_BOT, 75, 10)
        enemies += EnemySpawn(EnemyKind.BEAT_SHELL, 79, 10)
        g[7][76] = TileType.Q_STAR

        // Vertical elevator tower
        platforms += MovingPlatformDef(startX = 85f, startY = 10f, widthTiles = 3, moveRangeX = 0f, moveRangeY = 3.2f, speed = 1.8f)

        placeBridge(91, 106, 8)
        enemies += EnemySpawn(EnemyKind.GLITCH_BOT, 95, 7)
        enemies += EnemySpawn(EnemyKind.GLITCH_BOT, 98, 7)
        enemies += EnemySpawn(EnemyKind.BEAT_SHELL, 103, 7)
        g[4][98] = TileType.Q_ONE_UP

        // Stepping-stone mini clouds
        placeBridge(109, 112, 10)
        placeCoinArc(g, 114, 7)
        placeBridge(116, 119, 9)
        placeBridge(123, 126, 11)
        platforms += MovingPlatformDef(startX = 129f, startY = 9.5f, widthTiles = 3, moveRangeX = 4f, moveRangeY = 0f, speed = 2.1f)

        // Final athletic runway
        placeBridge(138, 152, 10)
        g[6][144] = TileType.Q_POWER
        enemies += EnemySpawn(EnemyKind.BEAT_SHELL, 143, 9)
        enemies += EnemySpawn(EnemyKind.GLITCH_BOT, 148, 9)
        enemies += EnemySpawn(EnemyKind.GLITCH_BOT, 150, 9)

        // Landing cloud island + stairs + Flagpole
        fillGround(g, 155, w - 1)
        placeStairs(g, 159, 7, ascending = true)
        val flagX = 171
        placeFlagpole(g, flagX)

        return LevelSpec(
            index = 2,
            worldCode = "1-3",
            name = "Sky Synthway",
            subtitle = "Cloud Bridges & High Jumps",
            theme = LevelTheme.SKY_SYNTHWAY,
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
            movingPlatforms = platforms
        )
    }

    /**
     * WORLD 1-4: Diva Castle — synth-lava fortress culminating in the Glitch-Diva Mech Boss!
     */
    private fun buildWorld1_4(): LevelSpec {
        val w = 166
        val g = emptyGrid(w)
        val enemies = mutableListOf<EnemySpawn>()
        val platforms = mutableListOf<MovingPlatformDef>()

        // Castle stone roof
        for (x in 0 until w) {
            g[0][x] = TileType.HARD
            g[1][x] = TileType.HARD
        }

        // Lava fills bottom row everywhere except solid floor
        for (x in 0 until w) {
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
        fillGround(g, 152, w - 1, topRow = 11)

        // Opening power-up so player can gear up for castle
        g[8][10] = TileType.Q_POWER
        g[8][12] = TileType.Q_COIN
        g[8][14] = TileType.Q_POWER
        enemies += EnemySpawn(EnemyKind.GLITCH_BOT, 18, 11)

        // First lava crossing bridge + coins
        for (x in 24..26) g[11][x] = TileType.BRIDGE
        placeCoinArc(g, 25, 8)

        // Castle corridor with enemies & upper brick route
        for (x in 32..44) g[8][x] = TileType.BRICK
        g[8][38] = TileType.Q_POWER
        enemies += EnemySpawn(EnemyKind.BEAT_SHELL, 35, 11)
        enemies += EnemySpawn(EnemyKind.GLITCH_BOT, 41, 11)
        enemies += EnemySpawn(EnemyKind.GLITCH_BOT, 44, 11)

        // Moving platform over lava pit
        platforms += MovingPlatformDef(startX = 50f, startY = 11f, widthTiles = 3, moveRangeX = 2.5f, moveRangeY = 0f, speed = 1.9f)

        // Pipe & lava pillars
        placePipe(g, 60, 9, groundY = 12)
        enemies += EnemySpawn(EnemyKind.SPEAKER_PLANT, 60, 8)
        placePipe(g, 69, 9, groundY = 12)
        enemies += EnemySpawn(EnemyKind.SPEAKER_PLANT, 69, 8)
        enemies += EnemySpawn(EnemyKind.BEAT_SHELL, 65, 11)

        // Twin lava-crossing moving lifts
        platforms += MovingPlatformDef(startX = 78f, startY = 11f, widthTiles = 3, moveRangeX = 0f, moveRangeY = 2.4f, speed = 1.8f)

        // Mid-castle treasure room
        for (x in 90..102) g[8][x] = TileType.BRICK
        g[8][94] = TileType.Q_STAR
        g[8][98] = TileType.Q_ONE_UP
        enemies += EnemySpawn(EnemyKind.GLITCH_BOT, 92, 11)
        enemies += EnemySpawn(EnemyKind.BEAT_SHELL, 97, 11)
        enemies += EnemySpawn(EnemyKind.GLITCH_BOT, 102, 11)

        // Approach bridge
        platforms += MovingPlatformDef(startX = 108f, startY = 11f, widthTiles = 3, moveRangeX = 2.5f, moveRangeY = 0f, speed = 2.0f)

        // Final supply block before boss!
        g[8][122] = TileType.Q_POWER
        g[8][124] = TileType.Q_POWER

        // Boss arena: Glitch-Diva Mech + Golden Axe Switch at end of bridge!
        enemies += EnemySpawn(EnemyKind.DIVA_BOSS, 145, 9)
        val axeX = 152
        g[10][axeX] = TileType.AXE_SWITCH
        // Overhead platform in boss arena for leaping over the boss
        for (x in 139..147) g[7][x] = TileType.BRIDGE

        return LevelSpec(
            index = 3,
            worldCode = "1-4",
            name = "Diva Castle",
            subtitle = "Lava Fortress & Mech Boss",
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
            movingPlatforms = platforms
        )
    }
}
