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
}
