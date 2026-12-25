package com.erraticgalaxy.supermikubros

import com.erraticgalaxy.supermikubros.game.EnemyKind
import com.erraticgalaxy.supermikubros.game.GameEngine
import com.erraticgalaxy.supermikubros.game.GamePhase
import com.erraticgalaxy.supermikubros.game.InputState
import com.erraticgalaxy.supermikubros.game.LevelLibrary
import com.erraticgalaxy.supermikubros.game.PowerState
import com.erraticgalaxy.supermikubros.game.PowerUpKind
import com.erraticgalaxy.supermikubros.game.TileType
import com.erraticgalaxy.supermikubros.model.PlayableCharacter
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs

/**
 * Automated 60 FPS gameplay playtest suite that runs every character through real
 * physics checks across all 4 worlds: clearing every pipe, checking pipe flower alignment &
 * retract cycles, verifying ?-block bumps & Diva Flower emergence, pit jumpability, and boss fight.
 */
class LevelPlaytestUnitTest {

    @Test
    fun allEightCharactersCanJumpOntoEveryPipeInEveryLevel() {
        val dt = 1f / 60f

        for (levelIdx in 0 until LevelLibrary.LEVEL_COUNT) {
            val probeLevel = LevelLibrary.buildLevel(levelIdx)

            // Find every pipe top-left tile in the level
            val pipes = mutableListOf<Pair<Int, Int>>()
            for (ty in 0 until probeLevel.height) {
                for (tx in 0 until probeLevel.width) {
                    if (probeLevel.getTile(tx, ty) == TileType.PIPE_TL) {
                        pipes += tx to ty
                    }
                }
            }

            for ((pipeX, pipeTopY) in pipes) {
                for (character in PlayableCharacter.entries) {
                    val engine = GameEngine(character = character, enableAudio = false)
                    engine.loadLevel(levelIdx, resetScore = true, keepPower = false)
                    engine.enemies.clear()

                    val approachX = pipeX - 2
                    var floorY = -1
                    for (y in pipeTopY until engine.level.height) {
                        if (engine.level.getTile(approachX, y).solid) {
                            floorY = y
                            break
                        }
                    }
                    assertTrue("Expected solid floor before pipe ($pipeX,$pipeTopY) in world $levelIdx", floorY > pipeTopY)

                    if (pipeX >= engine.level.mainPlayableWidth) {
                        engine.inBonusRoom = true
                        engine.cameraMinX = (engine.level.mainPlayableWidth).toFloat()
                        engine.cameraMaxX = engine.level.width.toFloat()
                    }
                    engine.player.x = approachX.toFloat()
                    engine.player.y = floorY - engine.player.height
                    engine.player.vx = 0f
                    engine.player.vy = 0f
                    engine.player.onGround = true

                    var clearedPipe = false
                    for (frame in 0 until 120) {
                        val shouldJump = frame in 2..48
                        engine.step(dt, InputState(right = true, jump = shouldJump, runOrFire = false))
                        val feetY = engine.player.y + engine.player.height
                        if (engine.player.x + engine.player.width > pipeX + 0.15f && feetY <= pipeTopY + 0.08f) {
                            clearedPipe = true
                            break
                        }
                    }

                    assertTrue(
                        "${character.displayName} failed to clear pipe at ($pipeX,$pipeTopY) (height=${floorY - pipeTopY}) in World ${probeLevel.worldCode}",
                        clearedPipe
                    )
                }
            }
        }
    }

    @Test
    fun allPipeFlowersAreCenteredAndSlideCleanlyIntoAndOutOfPipes() {
        val dt = 1f / 60f

        for (levelIdx in 0 until LevelLibrary.LEVEL_COUNT) {
            val probe = LevelLibrary.buildLevel(levelIdx)
            val plantSpawns = probe.enemies.filter { it.kind == EnemyKind.SPEAKER_PLANT }

            for (plantIdx in plantSpawns.indices) {
                // Fresh engine per pipe flower so stepping one plant doesn't pre-advance the next
                val engine = GameEngine(character = PlayableCharacter.MIKU, enableAudio = false)
                engine.loadLevel(levelIdx, resetScore = true, keepPower = false)
                val plant = engine.enemies.filter { it.kind == EnemyKind.SPEAKER_PLANT }[plantIdx]

                val pipeTopY = plant.anchorY.toInt()
                val pipeLeftCol = kotlin.math.floor(plant.x).toInt()

                // 1. Verify the plant is centered inside a real 2-tile pipe opening
                assertEquals(
                    "Pipe flower at x=${plant.x} in World ${probe.worldCode} should be over PIPE_TL",
                    TileType.PIPE_TL,
                    engine.level.getTile(pipeLeftCol, pipeTopY)
                )
                assertEquals(
                    "Pipe flower at x=${plant.x} in World ${probe.worldCode} should be over PIPE_TR",
                    TileType.PIPE_TR,
                    engine.level.getTile(pipeLeftCol + 1, pipeTopY)
                )
                val pipeCenterX = pipeLeftCol + 1.0f
                val plantCenterX = plant.x + plant.width * 0.5f
                assertTrue(
                    "Plant center ($plantCenterX) should match pipe center ($pipeCenterX)",
                    abs(plantCenterX - pipeCenterX) < 0.05f
                )

                // 2. Starts hidden cleanly inside pipe (no unfair collision)
                assertTrue("Plant #$plantIdx in World ${probe.worldCode} starts hidden inside pipe", engine.isEnemyHiddenInPipe(plant))

                // 3. When player stands right on top of pipe, plant stays politely hidden inside!
                engine.player.x = pipeLeftCol.toFloat()
                engine.player.y = pipeTopY - engine.player.height
                repeat(120) { engine.step(dt, InputState()) }
                assertTrue("Plant must stay hidden when player is standing on pipe", engine.isEnemyHiddenInPipe(plant))

                // 4. Move player a safe distance away (5 tiles) -> plant emerges fully and then retracts back inside!
                engine.player.x = (pipeLeftCol - 5).toFloat().coerceAtLeast(1f)
                engine.player.y = 5f
                var sawFullyEmerged = false
                var sawRetractedAfterEmerging = false

                repeat(320) {
                    engine.player.vy = 0f
                    engine.step(dt, InputState())
                    if (!engine.isEnemyHiddenInPipe(plant) && plant.y <= plant.anchorY - plant.height + 0.05f) {
                        sawFullyEmerged = true
                    }
                    if (sawFullyEmerged && engine.isEnemyHiddenInPipe(plant)) {
                        sawRetractedAfterEmerging = true
                    }
                }

                assertTrue("Plant #$plantIdx in World ${probe.worldCode} never emerged from pipe", sawFullyEmerged)
                assertTrue("Plant #$plantIdx in World ${probe.worldCode} never retracted back inside pipe", sawRetractedAfterEmerging)
            }
        }
    }

    @Test
    fun divaFlowerPowerUpEmergesAndRestsFlushOnQuestionBlock() {
        val dt = 1f / 60f
        val engine = GameEngine(character = PlayableCharacter.MIKU, enableAudio = false)
        engine.loadLevel(0, resetScore = true, keepPower = false)
        engine.enemies.clear()

        engine.player.power = PowerState.SUPER
        engine.player.height = 1.38f
        engine.player.x = 19.1f
        engine.player.y = 13f - engine.player.height
        engine.player.onGround = true

        var spawned = false
        repeat(45) { frame ->
            engine.step(dt, InputState(jump = frame < 20))
            if (engine.powerUps.any { it.kind == PowerUpKind.DIVA_FLOWER }) {
                spawned = true
            }
        }
        assertTrue("Head-bumping Q_POWER while SUPER should spawn a DIVA_FLOWER", spawned)

        engine.player.x = 10f
        repeat(60) { engine.step(dt, InputState()) }

        val flower = engine.powerUps.firstOrNull { it.kind == PowerUpKind.DIVA_FLOWER }
        assertTrue("DIVA_FLOWER should remain alive on top of the block", flower != null)
        assertTrue(
            "DIVA_FLOWER y=${flower!!.y} should rest flush on top of row-9 block (~8.14)",
            abs(flower.y - 8.14f) < 0.05f
        )
    }

    @Test
    fun smallPlayerCanHeadBumpOpeningQuestionBlockAndCollectCoin() {
        val dt = 1f / 60f
        val engine = GameEngine(character = PlayableCharacter.MIKU, enableAudio = false)
        engine.loadLevel(0, resetScore = true, keepPower = false)
        engine.enemies.clear()

        engine.player.x = 14.1f
        engine.player.y = 13f - engine.player.height
        engine.player.onGround = true

        repeat(40) { frame ->
            engine.step(dt, InputState(jump = frame < 18))
        }

        assertEquals(TileType.USED, engine.level.getTile(14, 9))
        assertEquals(1, engine.coins)
    }

    @Test
    fun world1_4BossAxeSwitchCollapsesBridgeAndClearsStage() {
        val dt = 1f / 60f
        val engine = GameEngine(character = PlayableCharacter.MIKU, enableAudio = false)
        engine.loadLevel(3, resetScore = true, keepPower = false)

        engine.player.x = 151.1f
        engine.player.y = 11f - engine.player.height
        engine.player.onGround = true

        repeat(20) { engine.step(dt, InputState(right = true)) }

        assertEquals(GamePhase.LEVEL_CLEAR, engine.phase)
        assertTrue("Boss should be defeated on hitting axe switch", engine.bossDefeated)
        assertEquals(TileType.EMPTY, engine.level.getTile(140, 11))
    }

    @Test
    fun allCharactersHaveComfortableRunningJumpHorizontalReach() {
        val dt = 1f / 60f
        for (character in PlayableCharacter.entries) {
            val engine = GameEngine(character = character, enableAudio = false)
            engine.loadLevel(0, resetScore = true, keepPower = false)
            engine.enemies.clear()

            // Run up to first pit (x=65..67, 3 tiles wide) and leap across!
            engine.player.x = 59f
            engine.player.y = 13f - engine.player.height
            engine.player.onGround = true

            var crossedPit = false
            for (frame in 0 until 150) {
                val shouldJump = engine.player.x >= 63.4f && engine.player.x <= 66.5f
                engine.step(dt, InputState(right = true, jump = shouldJump, runOrFire = true))
                if (engine.player.x >= 68.2f && engine.player.onGround) {
                    crossedPit = true
                    break
                }
            }
            assertTrue("${character.displayName} should easily clear 3-tile pit in World 1-1", crossedPit)
        }
    }

    @Test
    fun runningOutOfLivesTriggersGameOverPhaseAndCallback() {
        val dt = 1f / 60f
        val engine = GameEngine(character = PlayableCharacter.MIKU, startingLives = 1, enableAudio = false)
        engine.loadLevel(0, resetScore = true, keepPower = false)
        engine.score = 1200

        var reportedScore = -1
        engine.onGameOver = { finalScore -> reportedScore = finalScore }

        // Fall into the first pit on last life
        engine.player.x = 66f
        engine.player.y = engine.level.height + 2.5f
        repeat(90) { engine.step(dt, InputState()) }

        assertEquals(0, engine.lives)
        assertEquals(GamePhase.GAME_OVER, engine.phase)
        assertEquals(1200, reportedScore)
    }

    @Test
    fun warpPipesEnterBonusVaultCollectStarNoteAndExitCleanly() {
        val dt = 1f / 60f
        val engine = GameEngine(character = PlayableCharacter.MIKU, enableAudio = false)
        engine.loadLevel(0, resetScore = true, keepPower = false)
        engine.enemies.clear()

        // Stand on World 1-1 Golden Warp Pipe at (36, 10)
        engine.player.x = 36.6f
        engine.player.y = 10f - engine.player.height
        engine.player.onGround = true
        engine.step(dt, InputState())
        assertTrue("Standing on golden warp pipe should expose activeWarpPrompt", engine.activeWarpPrompt != null)

        // Press Down to warp into Secret Coin Vault
        engine.step(dt, InputState(down = true))
        assertTrue("Player should enter secret bonus room", engine.inBonusRoom)
        assertTrue("Player should teleport past mainPlayableWidth", engine.player.x >= 192f)

        // Collect Star Note #1 inside the vault at (202, 7)
        engine.player.x = 202f
        engine.player.y = 7f
        engine.step(dt, InputState())
        assertTrue("Star Note #1 bit should be collected", (engine.collectedStarCoinsMask and 0b001) != 0)

        // Wait out warp cooldown, stand on exit pipe at (209, 11), and warp back to main stage
        repeat(45) { engine.step(dt, InputState()) }
        engine.player.x = 209.5f
        engine.player.y = 11f - engine.player.height
        engine.player.onGround = true
        engine.step(dt, InputState(down = true))
        assertTrue("Player should return cleanly to main stage", !engine.inBonusRoom)
        assertTrue("Player should return onto main playable area", engine.player.x < 100f)
    }

    @Test
    fun springboardLaunchesHighAndDonutBlockDropsAndRespawns() {
        val dt = 1f / 60f
        val engine = GameEngine(character = PlayableCharacter.MIKU, enableAudio = false)
        engine.loadLevel(0, resetScore = true, keepPower = false)
        engine.enemies.clear()

        // Drop onto Musical Drum Springboard at (24, 12)
        engine.player.x = 24.1f
        engine.player.y = 11.9f - engine.player.height
        engine.player.vy = 4f
        repeat(3) { engine.step(dt, InputState(jump = true)) }
        assertTrue("Springboard should launch player high (vy=${engine.player.vy})", engine.player.vy < -20f)

        // Stand on Donut Block at (87, 11) until it drops
        engine.player.x = 87.1f
        engine.player.y = 11f - engine.player.height
        engine.player.vx = 0f
        engine.player.vy = 0f
        engine.player.onGround = true
        repeat(45) { engine.step(dt, InputState()) }
        val donut = engine.donutBlocks[engine.tileKey(87, 11)]!!
        assertTrue("Donut block should fall after standing on it for 0.55s", donut.fallen)
        assertTrue("Fallen donut block must not be solid", !engine.isTileSolid(87, 11))

        // After 3.5s, donut block respawns solid!
        engine.player.x = 10f
        engine.player.y = 10f
        repeat(220) { engine.step(dt, InputState()) }
        assertTrue("Donut block should respawn after timer", !donut.fallen && engine.isTileSolid(87, 11))
    }

    @Test
    fun pSwitchSwapsBricksAndCoinsAndMultiCoinAndHiddenBlocksWork() {
        val dt = 1f / 60f
        val engine = GameEngine(character = PlayableCharacter.MIKU, enableAudio = false)
        engine.loadLevel(0, resetScore = true, keepPower = false)
        engine.enemies.clear()

        // Bump Multi-Coin Brick at (20, 9) twice -> stays MULTI_COIN_BRICK and awards coins
        for (bump in 0 until 2) {
            engine.player.x = 20.1f
            engine.player.y = 10.05f
            engine.player.vy = -8f
            engine.step(dt, InputState())
        }
        assertEquals(2, engine.coins)
        assertEquals(TileType.MULTI_COIN_BRICK, engine.level.getTile(20, 9))

        // Bump Hidden 1-UP Block at (62, 8) from below -> pops into USED and spawns ONE_UP
        engine.player.x = 62.1f
        engine.player.y = 9.02f
        engine.player.vy = -8f
        engine.step(dt, InputState())
        assertEquals(TileType.USED, engine.level.getTile(62, 8))
        assertTrue("Hidden 1-UP block should spawn ONE_UP power-up", engine.powerUps.any { it.kind == PowerUpKind.ONE_UP })

        // Step on P-Switch at (93, 12) -> bricks become coins!
        assertEquals(TileType.BRICK, engine.level.getTile(94, 9))
        engine.player.x = 93.1f
        engine.player.y = 12.1f
        engine.step(dt, InputState())
        assertTrue("P-Switch timer should be active", engine.pSwitchTimer > 5f)
        assertEquals("Brick should turn into coin during P-Switch", TileType.COIN, engine.level.getTile(94, 9))
    }

    @Test
    fun checkpointRespawnsPlayerMidStageAfterLosingALife() {
        val dt = 1f / 60f
        val engine = GameEngine(character = PlayableCharacter.MIKU, startingLives = 3, enableAudio = false)
        engine.loadLevel(0, resetScore = true, keepPower = false)
        engine.enemies.clear()

        // Touch World 1-1 Concert Mic Checkpoint at (91, 12)
        engine.player.x = 91.1f
        engine.player.y = 12.1f
        engine.step(dt, InputState())
        assertTrue("Checkpoint should activate when touched", engine.checkpointActivated)
        assertEquals(91, engine.checkpointTileX)

        // Fall into pit and wait for respawn
        engine.player.x = 66f
        engine.player.y = engine.level.height + 2.5f
        repeat(120) { engine.step(dt, InputState()) }

        assertEquals(GamePhase.PLAYING, engine.phase)
        assertEquals(2, engine.lives)
        assertTrue("Player should respawn near checkpoint x=91, got x=${engine.player.x}", abs(engine.player.x - 91f) < 1f)
    }

    @Test
    fun beatBlocksAlternateBulletCannonsFireAndCrackedBlocksShatter() {
        val dt = 1f / 60f
        val engine = GameEngine(character = PlayableCharacter.MEIKO, enableAudio = false)
        engine.loadLevel(1, resetScore = true, keepPower = false) // World 1-2
        engine.enemies.clear()

        // 1. Beat Blocks alternate solidity every 2.0 seconds
        assertTrue("BEAT_PINK starts solid on Beat A", engine.isTileSolid(99, 7))
        assertTrue("BEAT_TEAL starts phased out on Beat A", !engine.isTileSolid(102, 7))
        repeat(130) { engine.step(dt, InputState()) } // > 2.0s
        assertTrue("BEAT_PINK phases out on Beat B", !engine.isTileSolid(99, 7))
        assertTrue("BEAT_TEAL becomes solid on Beat B", engine.isTileSolid(102, 7))

        // 2. MEIKO heavy stomp shatters Cracked Bass-Block at (40, 11)
        assertEquals(TileType.CRACKED_BLOCK, engine.level.getTile(40, 11))
        engine.player.x = 40.1f
        engine.player.y = 10.9f - engine.player.height
        engine.player.vy = 13f
        engine.step(dt, InputState())
        assertEquals("MEIKO stomp should shatter CRACKED_BLOCK", TileType.EMPTY, engine.level.getTile(40, 11))

        // 3. Bullet-Speaker Cannon at (129, 12) fires Synth Bullet when player is ~8 tiles away
        engine.player.x = 121f
        engine.player.y = 12f - engine.player.height
        engine.player.onGround = true
        repeat(200) { engine.step(dt, InputState()) }
        assertTrue("Cannon should spawn SYNTH_BULLET enemy", engine.enemies.any { it.kind == EnemyKind.SYNTH_BULLET })
    }

    @Test
    fun everyWorldHasThreeStarNotesAndValidWarpPipes() {
        for (levelIdx in 0 until LevelLibrary.LEVEL_COUNT) {
            val lvl = LevelLibrary.buildLevel(levelIdx)
            assertEquals("World ${lvl.worldCode} must have 3 Star Notes", 3, lvl.starCoinPositions.size)
            for ((sx, sy) in lvl.starCoinPositions) {
                assertEquals("Star Note at ($sx,$sy) in World ${lvl.worldCode} must be placed in grid", TileType.STAR_COIN, lvl.getTile(sx, sy))
            }
            assertTrue("World ${lvl.worldCode} must have entry & exit Warp Pipes", lvl.warpPipes.size >= 2)
            assertTrue("World ${lvl.worldCode} must have a bonus vault past mainPlayableWidth", lvl.width > lvl.mainPlayableWidth)
        }
    }
}
