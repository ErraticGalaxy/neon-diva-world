package com.erraticgalaxy.supermikubros.game

import android.graphics.Color
import com.erraticgalaxy.supermikubros.audio.ChiptuneEngine
import com.erraticgalaxy.supermikubros.audio.MusicTrack
import com.erraticgalaxy.supermikubros.audio.SfxType
import com.erraticgalaxy.supermikubros.model.CharacterPerk
import com.erraticgalaxy.supermikubros.model.PlayableCharacter
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

data class InputState(
    var left: Boolean = false,
    var right: Boolean = false,
    var jump: Boolean = false,
    var runOrFire: Boolean = false,
    var down: Boolean = false,
    var analogX: Float = 0f // -1..1 when using analog joystick
)

enum class PowerState {
    SMALL, SUPER, DIVA_FIRE
}

enum class GamePhase {
    PLAYING,
    LEVEL_CLEAR,
    PLAYER_DYING,
    GAME_OVER,
    ALL_CLEAR
}

data class PlayerState(
    var x: Float = 0f,
    var y: Float = 0f,
    var vx: Float = 0f,
    var vy: Float = 0f,
    var width: Float = 0.72f,
    var height: Float = 0.92f,
    var facingRight: Boolean = true,
    var onGround: Boolean = false,
    var power: PowerState = PowerState.SMALL,
    var invulnTimer: Float = 0f,
    var starTimer: Float = 0f,
    var coyoteTimer: Float = 0f,
    var jumpBufferTimer: Float = 0f,
    var airJumpsRemaining: Int = 0,
    var jumpHeldPrev: Boolean = false,
    var fireHeldPrev: Boolean = false,
    var fireCooldown: Float = 0f,
    var walkAnimTimer: Float = 0f,
    var stompCombo: Int = 0
)

enum class PowerUpKind {
    SUPER_MIC, DIVA_FLOWER, STAR, ONE_UP
}

data class PowerUpEntity(
    val kind: PowerUpKind,
    var x: Float,
    var y: Float,
    var vx: Float,
    var vy: Float,
    val targetY: Float = y,
    var emergeTimer: Float = 0.40f,
    var alive: Boolean = true
)

data class EnemyEntity(
    val kind: EnemyKind,
    var x: Float,
    var y: Float,
    var vx: Float,
    var vy: Float,
    val width: Float,
    val height: Float,
    var alive: Boolean = true,
    var squished: Boolean = false,
    var squishTimer: Float = 0f,
    var inShell: Boolean = false,
    var shellMoving: Boolean = false,
    var hp: Int = 1,
    val anchorY: Float = y,
    var aiTimer: Float = 0f,
    var shellKills: Int = 0
)

data class ProjectileEntity(
    var x: Float,
    var y: Float,
    var vx: Float,
    var vy: Float,
    val fromPlayer: Boolean,
    val color: Int,
    var bounces: Int = 0,
    var life: Float = 3.2f,
    var alive: Boolean = true
)

data class MovingPlatformEntity(
    val def: MovingPlatformDef,
    var x: Float = def.startX,
    var y: Float = def.startY,
    var prevX: Float = def.startX,
    var prevY: Float = def.startY,
    var phase: Float = 0f
)

data class DonutBlockState(
    val tx: Int,
    val ty: Int,
    var standTimer: Float = 0f,
    var fallen: Boolean = false,
    var fallY: Float = ty.toFloat(),
    var fallVy: Float = 0f,
    var respawnTimer: Float = 0f,
    var stoodOnThisFrame: Boolean = false
)

data class Particle(
    var x: Float,
    var y: Float,
    var vx: Float,
    var vy: Float,
    var color: Int,
    var size: Float,
    var life: Float,
    var maxLife: Float,
    val gravity: Float = 18f
)

data class FloatingText(
    val text: String,
    var x: Float,
    var y: Float,
    val color: Int,
    var life: Float = 0.9f
)

data class BumpedBlock(
    val tx: Int,
    val ty: Int,
    var timer: Float = 0.16f
)

/**
 * Core 60 FPS fixed-timestep Super Mario Bros.-style game engine.
 * All coordinates are in world tile units (1 tile = 1.0f) for resolution-independent phone/tablet scaling.
 */
class GameEngine(
    var character: PlayableCharacter,
    startingLives: Int = 3,
    val enableAudio: Boolean = true,
    val attractMode: Boolean = false
) {
    var levelIndex: Int = 0
        private set
    var level: LevelSpec = LevelLibrary.buildLevel(0)
        private set

    val player = PlayerState()
    val enemies = mutableListOf<EnemyEntity>()
    val powerUps = mutableListOf<PowerUpEntity>()
    val projectiles = mutableListOf<ProjectileEntity>()
    val movingPlatforms = mutableListOf<MovingPlatformEntity>()
    val particles = mutableListOf<Particle>()
    val floatingTexts = mutableListOf<FloatingText>()
    val bumpedBlocks = mutableListOf<BumpedBlock>()

    // Interactive world state
    val donutBlocks = mutableMapOf<Long, DonutBlockState>()
    val springTimers = mutableMapOf<Long, Float>()
    private val multiCoinHits = mutableMapOf<Long, Int>()
    private val cannonCooldowns = mutableMapOf<Long, Float>()
    private val pSwitchBrickSpots = mutableListOf<Pair<Int, Int>>()
    private val pSwitchCoinSpots = mutableListOf<Pair<Int, Int>>()

    var score: Int = 0
    var coins: Int = 0
    var lives: Int = startingLives
    var timeRemaining: Float = 400f
    var cameraX: Float = 0f
    var cameraMinX: Float = 0f
    var cameraMaxX: Float = -1f
    var animClock: Float = 0f
    @Volatile var phase: GamePhase = GamePhase.PLAYING
    var phaseTimer: Float = 0f
    var flagSlideY: Float = 2.5f
    var bossDefeated: Boolean = false

    // Rhythm Beat Blocks, P-Switch, Checkpoints, Star Coins, Warp Pipes, Speed Boost & Hype
    var beatClock: Float = 0f
    val beatPeriod: Float = 2.0f
    val beatPhaseA: Boolean get() = ((beatClock / beatPeriod).toInt() % 2) == 0
    val beatWarningFlash: Boolean get() = (beatClock % beatPeriod) >= (beatPeriod - 0.55f)
    private var lastBeatTickIndex: Int = -1

    var pSwitchTimer: Float = 0f
    var speedBoostTimer: Float = 0f
    var hypeFlashTimer: Float = 0f
    var hypeComboDisplay: Int = 0

    var checkpointActivated: Boolean = false
    var checkpointTileX: Int = -1
    var checkpointTileY: Int = -1

    var collectedStarCoinsMask: Int = 0
    var inBonusRoom: Boolean = false
    @Volatile var activeWarpPrompt: WarpPipeDef? = null
    @Volatile var pendingWarpTrigger: Boolean = false
    private var warpCooldown: Float = 0f

    // Callbacks to Activity / UI
    var onHaptic: (() -> Unit)? = null
    var onStageCleared: ((levelIndex: Int, score: Int, hasNext: Boolean) -> Unit)? = null
    var onGameOver: ((score: Int) -> Unit)? = null
    var onStarCoinCollected: ((levelIndex: Int, mask: Int) -> Unit)? = null

    private var stageClearNotified = false
    private var gameOverNotified = false

    init {
        loadLevel(0, resetScore = false, keepPower = false)
    }

    fun tileKey(tx: Int, ty: Int): Long = (tx.toLong() shl 16) or (ty.toLong() and 0xFFFFL)

    fun isTileSolid(tx: Int, ty: Int): Boolean {
        val tile = level.getTile(tx, ty)
        return when (tile) {
            TileType.BEAT_PINK -> beatPhaseA
            TileType.BEAT_TEAL -> !beatPhaseA
            TileType.DONUT -> !(donutBlocks[tileKey(tx, ty)]?.fallen ?: false)
            else -> tile.solid
        }
    }

    fun requestWarpPipeEntry() {
        if (activeWarpPrompt != null && warpCooldown <= 0f) {
            pendingWarpTrigger = true
        }
    }

    fun loadLevel(index: Int, resetScore: Boolean = false, keepPower: Boolean = true) {
        levelIndex = index.coerceIn(0, LevelLibrary.LEVEL_COUNT - 1)
        level = LevelLibrary.buildLevel(levelIndex)
        if (resetScore) {
            score = 0
            coins = 0
        }
        checkpointActivated = false
        checkpointTileX = -1
        checkpointTileY = -1
        collectedStarCoinsMask = 0
        val preservedPower = if (keepPower) player.power else PowerState.SMALL
        resetEntitiesForCurrentLevel(preservedPower, useCheckpoint = false)
        if (enableAudio && !attractMode) {
            ChiptuneEngine.playMusic(level.musicTrack, forceRestart = true)
        }
    }

    private fun resetEntitiesForCurrentLevel(initialPower: PowerState, useCheckpoint: Boolean = false) {
        enemies.clear()
        powerUps.clear()
        projectiles.clear()
        movingPlatforms.clear()
        particles.clear()
        floatingTexts.clear()
        bumpedBlocks.clear()
        donutBlocks.clear()
        springTimers.clear()
        multiCoinHits.clear()
        cannonCooldowns.clear()
        pSwitchBrickSpots.clear()
        pSwitchCoinSpots.clear()
        pSwitchTimer = 0f
        speedBoostTimer = 0f
        hypeFlashTimer = 0f
        hypeComboDisplay = 0
        beatClock = 0f
        lastBeatTickIndex = -1
        inBonusRoom = false
        activeWarpPrompt = null
        pendingWarpTrigger = false
        warpCooldown = 0f

        // Remove already-collected Star Coins on respawn within the same stage
        level.starCoinPositions.forEachIndexed { idx, (sx, sy) ->
            if ((collectedStarCoinsMask and (1 shl idx)) != 0 && level.getTile(sx, sy) == TileType.STAR_COIN) {
                level.setTile(sx, sy, TileType.EMPTY)
            }
        }

        // Index interactive tiles (donut blocks, multi-coin bricks, bullet cannons)
        for (ty in 0 until level.height) {
            for (tx in 0 until level.width) {
                when (level.getTile(tx, ty)) {
                    TileType.DONUT -> donutBlocks[tileKey(tx, ty)] = DonutBlockState(tx, ty)
                    TileType.MULTI_COIN_BRICK -> multiCoinHits[tileKey(tx, ty)] = 8
                    TileType.CANNON -> cannonCooldowns[tileKey(tx, ty)] = 1.1f + (tx % 3) * 0.45f
                    else -> Unit
                }
            }
        }

        // Meiko's perk: starts every stage at least in Super form!
        val effectivePower = if (character.perk == CharacterPerk.POWER_STOMP_SHIELD && initialPower == PowerState.SMALL) {
            PowerState.SUPER
        } else {
            initialPower
        }

        val spawnX = if (useCheckpoint && checkpointActivated && checkpointTileX > 0) {
            checkpointTileX.toFloat()
        } else {
            level.spawnTileX.toFloat()
        }
        val spawnY = if (useCheckpoint && checkpointActivated && checkpointTileY > 0) {
            checkpointTileY.toFloat()
        } else {
            level.spawnTileY.toFloat()
        }

        player.apply {
            x = spawnX
            y = spawnY - (if (effectivePower != PowerState.SMALL) 0.45f else 0f)
            vx = 0f
            vy = 0f
            width = 0.72f
            height = if (effectivePower != PowerState.SMALL) 1.38f else 0.94f
            facingRight = true
            onGround = false
            power = effectivePower
            invulnTimer = 0.8f
            starTimer = 0f
            coyoteTimer = 0f
            jumpBufferTimer = 0f
            airJumpsRemaining = character.maxAirJumps
            jumpHeldPrev = false
            fireHeldPrev = false
            fireCooldown = 0f
            walkAnimTimer = 0f
            stompCombo = 0
        }

        for (spawn in level.enemies) {
            val isBoss = spawn.kind == EnemyKind.DIVA_BOSS
            val isPlant = spawn.kind == EnemyKind.SPEAKER_PLANT
            val w = when {
                isBoss -> 1.55f
                isPlant -> 0.90f
                else -> 0.86f
            }
            val h = when {
                isBoss -> 1.55f
                isPlant -> 1.00f
                else -> 0.88f
            }
            val vx = when (spawn.kind) {
                EnemyKind.SPEAKER_PLANT -> 0f
                EnemyKind.DIVA_BOSS -> -2.4f
                EnemyKind.BEAT_SHELL -> -2.2f
                EnemyKind.GLITCH_BOT -> -1.9f
                EnemyKind.SYNTH_BULLET -> -6.8f
            }
            // Center pipe flowers horizontally inside the 2-tile pipe (tileX .. tileX+2)
            // and anchor to the pipe top surface (spawn.tileY + 1).
            val eSpawnX = if (isPlant) spawn.tileX + 0.55f else spawn.tileX.toFloat()
            val pipeTopY = (spawn.tileY + 1).toFloat()
            val eSpawnY = if (isPlant) pipeTopY + 0.12f else spawn.tileY.toFloat() - (h - 1f).coerceAtLeast(0f)
            enemies += EnemyEntity(
                kind = spawn.kind,
                x = eSpawnX,
                y = eSpawnY,
                vx = vx,
                vy = 0f,
                width = w,
                height = h,
                hp = if (isBoss) 5 else 1,
                anchorY = if (isPlant) pipeTopY else spawn.tileY.toFloat()
            )
        }

        for (mp in level.movingPlatforms) {
            movingPlatforms += MovingPlatformEntity(mp)
        }

        cameraMinX = 0f
        cameraMaxX = level.mainPlayableWidth.toFloat()
        cameraX = max(0f, spawnX - 6f)
        timeRemaining = level.timeLimitSec.toFloat()
        phase = GamePhase.PLAYING
        phaseTimer = 0f
        flagSlideY = 2.8f
        bossDefeated = false
        stageClearNotified = false
        gameOverNotified = false
    }

    fun step(dtRaw: Float, input: InputState, viewportTilesWidth: Float = 22f) {
        val dt = dtRaw.coerceIn(0.001f, 0.05f)
        animClock += dt

        // Update visual effects regardless of phase
        updateParticles(dt)
        updateFloatingTexts(dt)
        updateBumpedBlocks(dt)

        when (phase) {
            GamePhase.PLAYING -> stepPlaying(dt, input, viewportTilesWidth)
            GamePhase.PLAYER_DYING -> stepDying(dt)
            GamePhase.LEVEL_CLEAR -> stepLevelClear(dt, viewportTilesWidth)
            GamePhase.GAME_OVER, GamePhase.ALL_CLEAR -> {
                phaseTimer += dt
            }
        }
    }

    private fun stepPlaying(dt: Float, rawInput: InputState, viewportTilesWidth: Float) {
        val input = if (attractMode) buildAttractInput() else rawInput

        // Countdown timer
        if (!attractMode) {
            timeRemaining -= dt * 1.4f
            if (timeRemaining <= 0f) {
                timeRemaining = 0f
                killPlayer()
                return
            }
        }

        // Update interactive world systems (beat blocks, P-switch, donuts, springs, cannons)
        updateInteractiveWorld(dt)

        // Update moving platforms first so player can ride them cleanly
        updateMovingPlatforms(dt)

        // Timers
        if (player.invulnTimer > 0f) player.invulnTimer = max(0f, player.invulnTimer - dt)
        if (player.fireCooldown > 0f) player.fireCooldown = max(0f, player.fireCooldown - dt)
        if (speedBoostTimer > 0f) {
            speedBoostTimer = max(0f, speedBoostTimer - dt)
            if ((animClock * 24).toInt() % 2 == 0) {
                spawnSparkle(player.x + player.width * 0.5f, player.y + player.height * 0.7f, Color.parseColor("#63FFF4"))
            }
        }
        if (hypeFlashTimer > 0f) hypeFlashTimer = max(0f, hypeFlashTimer - dt)
        if (warpCooldown > 0f) warpCooldown = max(0f, warpCooldown - dt)
        if (player.starTimer > 0f) {
            val prev = player.starTimer
            player.starTimer = max(0f, player.starTimer - dt)
            if (prev > 0f && player.starTimer == 0f && enableAudio && !attractMode) {
                ChiptuneEngine.playMusic(level.musicTrack)
            }
            if ((animClock * 20).toInt() % 2 == 0) {
                spawnSparkle(player.x + player.width * 0.5f, player.y + player.height * 0.5f, randomRainbowColor())
            }
        }

        // --- Horizontal Movement (Mario-style acceleration + sprint + speed pad + skid) ---
        val moveAxis = when {
            abs(input.analogX) > 0.15f -> input.analogX.coerceIn(-1f, 1f)
            input.left && !input.right -> -1f
            input.right && !input.left -> 1f
            else -> 0f
        }

        val sprinting = input.runOrFire
        val baseMaxSpeed = if (sprinting) 9.4f else 6.6f
        val boostBonus = if (speedBoostTimer > 0f) 4.4f else 0f
        val maxSpeed = baseMaxSpeed * character.speedMultiplier + boostBonus
        val tractionBonus = if (character.perk == CharacterPerk.TURBO_SPRINT) 1.35f else 1.0f
        val accel = (if (player.onGround) 28f else 18f) * tractionBonus
        val friction = (if (player.onGround) 24f else 4f) * tractionBonus

        if (moveAxis != 0f) {
            player.facingRight = moveAxis > 0f
            val reversing = (moveAxis > 0f && player.vx < -0.5f) || (moveAxis < 0f && player.vx > 0.5f)
            val mult = if (reversing && player.onGround) 2.2f else 1.0f
            player.vx += moveAxis * accel * mult * dt
            player.vx = player.vx.coerceIn(-maxSpeed, maxSpeed)
        } else {
            if (abs(player.vx) <= friction * dt) {
                player.vx = 0f
            } else {
                player.vx -= kotlin.math.sign(player.vx) * friction * dt
            }
        }

        // --- Jump, Coyote Time, Jump Buffer, Double Jump (Teto) & Glide (Luka / IA) ---
        if (player.onGround) {
            player.coyoteTimer = 0.095f
            player.airJumpsRemaining = character.maxAirJumps
            player.stompCombo = 0
        } else {
            player.coyoteTimer = max(0f, player.coyoteTimer - dt)
        }

        val jumpJustPressed = input.jump && !player.jumpHeldPrev
        if (jumpJustPressed) {
            player.jumpBufferTimer = 0.11f
        } else {
            player.jumpBufferTimer = max(0f, player.jumpBufferTimer - dt)
        }

        val baseJumpVel = -18.2f * character.jumpMultiplier
        val speedJumpBonus = -min(1.6f, abs(player.vx) * 0.16f)

        if (player.jumpBufferTimer > 0f && player.coyoteTimer > 0f) {
            player.vy = baseJumpVel + speedJumpBonus
            player.onGround = false
            player.coyoteTimer = 0f
            player.jumpBufferTimer = 0f
            sfx(SfxType.JUMP)
            spawnDust(player.x + player.width * 0.5f, player.y + player.height)
        } else if (jumpJustPressed && !player.onGround && player.airJumpsRemaining > 0) {
            // Teto's iconic Twin-Drill Double Jump!
            player.airJumpsRemaining--
            player.vy = baseJumpVel * 0.86f
            sfx(SfxType.DOUBLE_JUMP)
            for (k in 0 until 8) {
                spawnSparkle(player.x + player.width * 0.5f, player.y + player.height, character.hairColor)
            }
        }

        // Variable jump height: releasing jump early cuts upward velocity
        if (!input.jump && player.vy < -6.0f) {
            player.vy *= 0.62f
        }

        // Gravity + Luka/IA Air Glide
        var gravity = 36.0f * character.gravityMultiplier
        if (character.canGlide && input.jump && player.vy > 0f && !player.onGround) {
            gravity *= 0.24f
            if (player.vy > 3.0f) player.vy = 3.0f
            if ((animClock * 18).toInt() % 2 == 0) {
                spawnSparkle(player.x + player.width * 0.5f, player.y + player.height, character.accentColor)
            }
        }
        player.vy = (player.vy + gravity * dt).coerceAtMost(21f)

        // --- Fire Signature Projectile (when in DIVA_FIRE power state) ---
        val fireJustPressed = input.runOrFire && !player.fireHeldPrev
        if (fireJustPressed && player.power == PowerState.DIVA_FIRE && player.fireCooldown <= 0f) {
            firePlayerProjectile()
        }

        player.jumpHeldPrev = input.jump
        player.fireHeldPrev = input.runOrFire

        // --- Move Player & Resolve Tile Collisions ---
        movePlayerWithCollisions(dt, input.jump)

        // Walk animation cycle
        if (player.onGround && abs(player.vx) > 0.4f) {
            player.walkAnimTimer += dt * (4f + abs(player.vx) * 1.1f)
        } else {
            player.walkAnimTimer = 0f
        }

        // Pit fall check
        if (player.y > level.height + 1.5f) {
            if (attractMode) {
                resetEntitiesForCurrentLevel(PowerState.SUPER)
            } else {
                killPlayer()
            }
            return
        }

        // Check tile pickups (Coins, Star Coins, P-Switch, Checkpoints, Speed Pads, Flagpole, Axe Switch, Lava)
        checkSpecialTiles()

        // Check Warp Pipes (standing on golden/neon enterable pipe + Down / WARP button)
        updateWarpPipes(input, viewportTilesWidth)

        // Check spinning Laser Fire-Bars
        updateLaserSpinners()

        // Update Power-Ups, Enemies, Projectiles
        updatePowerUps(dt)
        updateEnemies(dt)
        updateProjectiles(dt)

        // Smooth Mario-style forward-leading camera clamped to current room (Main Stage vs Secret Vault)
        val maxCamBound = if (cameraMaxX > 0f) cameraMaxX else level.mainPlayableWidth.toFloat()
        val camHi = max(cameraMinX, maxCamBound - viewportTilesWidth)
        val targetCam = (player.x - viewportTilesWidth * 0.40f).coerceIn(cameraMinX, camHi)
        cameraX += (targetCam - cameraX) * min(1f, dt * 8f)

        // In attract mode, loop smoothly before flagpole
        if (attractMode && player.x > level.goalTileX - 18f) {
            resetEntitiesForCurrentLevel(PowerState.SUPER)
        }
    }

    private fun updateInteractiveWorld(dt: Float) {
        // 1. Rhythm Beat Blocks (Pink / Teal alternators)
        val prevBeatPhase = beatPhaseA
        beatClock += dt
        val secInBeat = beatClock % beatPeriod
        if (secInBeat >= beatPeriod - 0.55f) {
            val tickStep = ((secInBeat - (beatPeriod - 0.55f)) / 0.18f).toInt()
            val globalTick = (beatClock / beatPeriod).toInt() * 10 + tickStep
            if (globalTick != lastBeatTickIndex) {
                lastBeatTickIndex = globalTick
                // Only play soft metronome tick if a beat block is near the player
                val pCol = player.x.toInt()
                var hasNearbyBeat = false
                val c0 = max(0, pCol - 12)
                val c1 = min(level.width - 1, pCol + 14)
                outer@ for (ty in 0 until level.height) {
                    for (tx in c0..c1) {
                        val t = level.getTile(tx, ty)
                        if (t == TileType.BEAT_PINK || t == TileType.BEAT_TEAL) {
                            hasNearbyBeat = true
                            break@outer
                        }
                    }
                }
                if (hasNearbyBeat) sfx(SfxType.BEAT_TICK)
            }
        }
        if (prevBeatPhase != beatPhaseA) {
            lastBeatTickIndex = -1
        }

        // 2. P-Switch ("REMIX Switch") countdown & restore
        if (pSwitchTimer > 0f) {
            pSwitchTimer = max(0f, pSwitchTimer - dt)
            if (pSwitchTimer == 0f) {
                endPSwitch()
            }
        }

        // 3. Springboard compression animations
        val spIter = springTimers.entries.iterator()
        while (spIter.hasNext()) {
            val entry = spIter.next()
            entry.setValue(entry.value - dt)
            if (entry.value <= 0f) spIter.remove()
        }

        // 4. Donut / Beat-Drop blocks
        for (donut in donutBlocks.values) {
            if (donut.fallen) {
                donut.fallVy = (donut.fallVy + 24f * dt).coerceAtMost(14f)
                donut.fallY += donut.fallVy * dt
                donut.respawnTimer -= dt
                if (donut.respawnTimer <= 0f) {
                    donut.fallen = false
                    donut.standTimer = 0f
                    donut.fallY = donut.ty.toFloat()
                    donut.fallVy = 0f
                    spawnSparkle(donut.tx + 0.5f, donut.ty + 0.5f, Color.parseColor("#FFD54F"))
                }
            } else {
                if (donut.stoodOnThisFrame) {
                    donut.standTimer += dt
                    if (donut.standTimer >= 0.55f) {
                        donut.fallen = true
                        donut.fallY = donut.ty.toFloat()
                        donut.fallVy = 1.5f
                        donut.respawnTimer = 3.2f
                        sfx(SfxType.BLOCK_BUMP)
                    }
                } else {
                    donut.standTimer = max(0f, donut.standTimer - dt * 2f)
                }
            }
            donut.stoodOnThisFrame = false
        }

        // 5. Bullet-Speaker Cannons (skip in attract mode for smooth Start Screen loop)
        if (!attractMode && cannonCooldowns.isNotEmpty()) {
            for ((key, cd) in cannonCooldowns) {
                val tx = (key shr 16).toInt()
                val ty = (key and 0xFFFFL).toInt()
                val dist = abs(player.x - tx)
                // Don't fire when player is standing right on/next to the cannon or far away
                if (dist < 3.2f || dist > 18f) continue
                val nextCd = cd - dt
                if (nextCd <= 0f) {
                    cannonCooldowns[key] = 2.65f
                    val dir = if (player.x < tx) -1f else 1f
                    enemies += EnemyEntity(
                        kind = EnemyKind.SYNTH_BULLET,
                        x = tx + (if (dir > 0f) 0.9f else -0.85f),
                        y = ty + 0.08f,
                        vx = dir * 6.8f,
                        vy = 0f,
                        width = 0.90f,
                        height = 0.80f,
                        hp = 1,
                        anchorY = ty.toFloat()
                    )
                    sfx(SfxType.CANNON_FIRE)
                    spawnDust(tx + (if (dir > 0f) 1.0f else 0f), ty + 0.5f)
                } else {
                    cannonCooldowns[key] = nextCd
                }
            }
        }
    }

    private fun activatePSwitch(tx: Int, ty: Int) {
        level.setTile(tx, ty, TileType.EMPTY)
        if (pSwitchTimer <= 0f) {
            pSwitchBrickSpots.clear()
            pSwitchCoinSpots.clear()
            val minCol = if (inBonusRoom) cameraMinX.toInt() else 0
            val maxCol = if (inBonusRoom) (cameraMaxX.toInt() - 1).coerceAtMost(level.width - 1) else (level.mainPlayableWidth - 1)
            for (y in 0 until level.height) {
                for (x in minCol..maxCol) {
                    when (level.getTile(x, y)) {
                        TileType.BRICK -> {
                            pSwitchBrickSpots += x to y
                            level.setTile(x, y, TileType.COIN)
                        }
                        TileType.COIN -> {
                            pSwitchCoinSpots += x to y
                            level.setTile(x, y, TileType.BRICK)
                        }
                        else -> Unit
                    }
                }
            }
        }
        pSwitchTimer = 8.5f
        sfx(SfxType.P_SWITCH)
        onHaptic?.invoke()
        spawnSparkleBurst(tx + 0.5f, ty + 0.5f, Color.parseColor("#60A5FA"))
        floatingTexts += FloatingText("★ REMIX P-SWITCH! ★", tx.toFloat(), ty - 0.6f, Color.parseColor("#63FFF4"), life = 1.2f)
    }

    private fun endPSwitch() {
        for ((x, y) in pSwitchBrickSpots) {
            if (level.getTile(x, y) == TileType.COIN) {
                level.setTile(x, y, TileType.BRICK)
            }
        }
        for ((x, y) in pSwitchCoinSpots) {
            if (level.getTile(x, y) == TileType.BRICK) {
                level.setTile(x, y, TileType.COIN)
            }
        }
        pSwitchBrickSpots.clear()
        pSwitchCoinSpots.clear()
    }

    private fun shatterCrackedBlock(tx: Int, ty: Int) {
        if (level.getTile(tx, ty) != TileType.CRACKED_BLOCK) return
        level.setTile(tx, ty, TileType.EMPTY)
        addScore(150, tx + 0.5f, ty.toFloat())
        addCoin(tx + 0.5f, ty - 0.4f)
        sfx(SfxType.BRICK_BREAK)
        onHaptic?.invoke()
        spawnBrickShards(tx + 0.5f, ty + 0.5f)
        spawnSparkleBurst(tx + 0.5f, ty + 0.5f, Color.parseColor("#FF4D8D"))
    }

    private fun updateWarpPipes(input: InputState, viewportTilesWidth: Float) {
        if (attractMode || level.warpPipes.isEmpty()) {
            activeWarpPrompt = null
            pendingWarpTrigger = false
            return
        }
        val pCenterX = player.x + player.width * 0.5f
        val pBottom = player.y + player.height
        val match = if (player.onGround && warpCooldown <= 0f) {
            level.warpPipes.firstOrNull { wp ->
                pCenterX >= wp.entryPipeX - 0.15f &&
                    pCenterX <= wp.entryPipeX + 2.15f &&
                    abs(pBottom - wp.entryPipeTopY.toFloat()) < 0.25f
            }
        } else {
            null
        }
        activeWarpPrompt = match

        if (match != null && (input.down || pendingWarpTrigger)) {
            pendingWarpTrigger = false
            warpCooldown = 0.65f
            sfx(SfxType.PIPE_WARP)
            onHaptic?.invoke()
            spawnSparkleBurst(pCenterX, pBottom - 0.3f, Color.parseColor("#FFD54F"))

            // Teleport diva into bonus room or back onto main stage!
            player.x = match.destX
            player.y = match.destY - player.height
            player.vx = 0f
            player.vy = if (match.isBonusExit) -6.5f else 0f
            player.onGround = false
            inBonusRoom = !match.isBonusExit

            if (match.isBonusExit) {
                cameraMinX = 0f
                cameraMaxX = level.mainPlayableWidth.toFloat()
            } else {
                cameraMinX = match.destCamMinX
                cameraMaxX = if (match.destCamMaxX > 0f) match.destCamMaxX else level.width.toFloat()
            }
            val camHi = max(cameraMinX, cameraMaxX - viewportTilesWidth)
            cameraX = (player.x - viewportTilesWidth * 0.35f).coerceIn(cameraMinX, camHi)

            spawnSparkleBurst(player.x + player.width * 0.5f, player.y + player.height * 0.5f, Color.parseColor("#63FFF4"))
            val msg = if (inBonusRoom) "★ SECRET COIN VAULT! ★" else "★ BACK ON STAGE! ★"
            floatingTexts += FloatingText(msg, player.x, player.y - 0.7f, Color.parseColor("#FFD54F"), life = 1.3f)
        } else if (match == null) {
            pendingWarpTrigger = false
        }
    }

    private fun updateLaserSpinners() {
        if (attractMode || level.laserSpinners.isEmpty()) return
        for (sp in level.laserSpinners) {
            if (abs(player.x - sp.pivotX) > 10f) continue
            val angle = animClock * sp.speedRadPerSec + sp.startAngle
            val cx = sp.pivotX + 0.5f
            val cy = sp.pivotY + 0.5f
            for (k in 1..sp.orbCount) {
                val r = k * 0.62f
                val ox = cx + cos(angle).toFloat() * r
                val oy = cy + sin(angle).toFloat() * r
                val orbHalf = 0.20f
                if (overlaps(player.x + 0.08f, player.y + 0.08f, player.width - 0.16f, player.height - 0.14f, ox - orbHalf, oy - orbHalf, orbHalf * 2f, orbHalf * 2f)) {
                    damagePlayer()
                    return
                }
            }
        }
    }

    private fun buildAttractInput(): InputState {
        // Smart autonomous demo runner for the Start Screen background
        val lookX = (player.x + 1.6f).toInt().coerceIn(0, level.width - 1)
        val groundAhead = isTileSolid(lookX, 13)
        val wallAhead = isTileSolid(lookX, (player.y + player.height - 0.3f).toInt())
        val enemyNear = enemies.any { it.alive && !it.squished && it.x > player.x && it.x - player.x < 2.8f }
        return InputState(
            right = true,
            jump = (!groundAhead || wallAhead || enemyNear) && player.onGround,
            runOrFire = false
        )
    }

    private fun firePlayerProjectile() {
        val dir = if (player.facingRight) 1f else -1f
        val startX = if (player.facingRight) player.x + player.width else player.x - 0.35f
        val startY = player.y + player.height * 0.42f
        val speed = if (character.perk == CharacterPerk.SPEED_RAPID_FIRE) 14.5f else 11.8f
        projectiles += ProjectileEntity(
            x = startX,
            y = startY,
            vx = dir * speed,
            vy = 1.5f,
            fromPlayer = true,
            color = character.projectileColor
        )
        player.fireCooldown = character.fireCooldownSec
        sfx(SfxType.PROJECTILE)
    }

    private fun movePlayerWithCollisions(dt: Float, jumpHeld: Boolean) {
        // Horizontal pass
        player.x += player.vx * dt
        val minBoundX = if (inBonusRoom) cameraMinX + 0.1f else 0.1f
        val maxBoundX = if (inBonusRoom) (cameraMaxX - 0.2f) else (level.mainPlayableWidth - 0.2f)
        if (player.x < minBoundX) {
            player.x = minBoundX
            player.vx = 0f
        }
        if (player.x + player.width > maxBoundX) {
            player.x = maxBoundX - player.width
            player.vx = 0f
        }

        val topRow = kotlin.math.floor(player.y + 0.05f).toInt()
        val botRow = kotlin.math.floor(player.y + player.height - 0.05f).toInt()

        if (player.vx > 0f) {
            val rightCol = kotlin.math.floor(player.x + player.width).toInt()
            for (r in topRow..botRow) {
                if (isTileSolid(rightCol, r)) {
                    if (player.starTimer > 0f && level.getTile(rightCol, r) == TileType.CRACKED_BLOCK) {
                        shatterCrackedBlock(rightCol, r)
                    } else {
                        player.x = rightCol - player.width - 0.001f
                        player.vx = 0f
                        break
                    }
                }
            }
        } else if (player.vx < 0f) {
            val leftCol = kotlin.math.floor(player.x).toInt()
            for (r in topRow..botRow) {
                if (isTileSolid(leftCol, r)) {
                    if (player.starTimer > 0f && level.getTile(leftCol, r) == TileType.CRACKED_BLOCK) {
                        shatterCrackedBlock(leftCol, r)
                    } else {
                        player.x = leftCol + 1f + 0.001f
                        player.vx = 0f
                        break
                    }
                }
            }
        }

        // Vertical pass
        val prevTop = player.y
        val prevBottom = player.y + player.height
        val impactVy = player.vy
        player.y += player.vy * dt
        player.onGround = false

        val leftCol = kotlin.math.floor(player.x + 0.08f).toInt()
        val rightCol = kotlin.math.floor(player.x + player.width - 0.08f).toInt()

        if (player.vy >= 0f) {
            val footRow = kotlin.math.floor(player.y + player.height).toInt()
            var landed = false
            var landedSpringCol = -1
            for (c in leftCol..rightCol) {
                if (isTileSolid(c, footRow)) {
                    val t = level.getTile(c, footRow)
                    if (t == TileType.SPRING) {
                        landedSpringCol = c
                    } else if (t == TileType.DONUT) {
                        donutBlocks[tileKey(c, footRow)]?.stoodOnThisFrame = true
                    } else if (t == TileType.CRACKED_BLOCK &&
                        (character.perk == CharacterPerk.POWER_STOMP_SHIELD && impactVy > 9.5f || player.starTimer > 0f)
                    ) {
                        // MEIKO's Power Stomp shatters Cracked Bass-Blocks on heavy landing!
                        shatterCrackedBlock(c, footRow)
                        player.vy = -8.5f
                        continue
                    }
                    player.y = footRow - player.height
                    player.vy = 0f
                    player.onGround = true
                    landed = true
                    break
                }
            }

            // Musical Drum Springboard launch!
            if (landedSpringCol != -1) {
                val launchVel = if (jumpHeld) -25.8f else -21.2f
                player.vy = launchVel
                player.onGround = false
                player.coyoteTimer = 0f
                player.jumpBufferTimer = 0f
                player.airJumpsRemaining = character.maxAirJumps
                springTimers[tileKey(landedSpringCol, footRow)] = 0.28f
                sfx(SfxType.SPRING)
                onHaptic?.invoke()
                spawnSparkleBurst(landedSpringCol + 0.5f, footRow.toFloat(), Color.parseColor("#63FFF4"))
                floatingTexts += FloatingText("BOING!", landedSpringCol + 0.2f, footRow - 0.6f, Color.parseColor("#FFD54F"), life = 0.65f)
            }

            // Moving platforms landing check (one-way top)
            if (!landed) {
                for (mp in movingPlatforms) {
                    val withinX = player.x + player.width > mp.x + 0.05f && player.x < mp.x + mp.def.widthTiles - 0.05f
                    if (withinX && prevBottom <= mp.prevY + 0.25f && player.y + player.height >= mp.y) {
                        player.y = mp.y - player.height
                        player.vy = 0f
                        player.onGround = true
                        // Carry player horizontally with platform
                        player.x += (mp.x - mp.prevX)
                        break
                    }
                }
            }
        } else {
            // Head bump check (including Hidden Invisible Blocks when hit strictly from below!)
            val headRow = kotlin.math.floor(player.y).toInt()
            val centerCol = kotlin.math.floor(player.x + player.width * 0.5f).toInt()
            fun isBumpableHeadTile(tx: Int, ty: Int): Boolean {
                if (isTileSolid(tx, ty)) return true
                val t = level.getTile(tx, ty)
                if ((t == TileType.HIDDEN_ONE_UP || t == TileType.HIDDEN_COIN) && prevTop >= ty + 0.72f) {
                    return true
                }
                return false
            }

            var hitTileCol = -1
            if (isBumpableHeadTile(centerCol, headRow)) {
                hitTileCol = centerCol
            } else {
                for (c in leftCol..rightCol) {
                    if (isBumpableHeadTile(c, headRow)) {
                        hitTileCol = c
                        break
                    }
                }
            }
            if (hitTileCol != -1) {
                player.y = headRow + 1f + 0.001f
                player.vy = 1.2f
                handleBlockHeadBump(hitTileCol, headRow)
            }
        }
    }

    private fun handleBlockHeadBump(tx: Int, ty: Int) {
        val tile = level.getTile(tx, ty)
        when (tile) {
            TileType.Q_COIN -> {
                level.setTile(tx, ty, TileType.USED)
                bumpedBlocks += BumpedBlock(tx, ty)
                addCoin(tx + 0.5f, ty - 0.3f)
            }
            TileType.Q_POWER -> {
                level.setTile(tx, ty, TileType.USED)
                bumpedBlocks += BumpedBlock(tx, ty)
                val kind = if (player.power == PowerState.SMALL) PowerUpKind.SUPER_MIC else PowerUpKind.DIVA_FLOWER
                spawnPowerUp(kind, tx, ty - 1)
            }
            TileType.Q_STAR -> {
                level.setTile(tx, ty, TileType.USED)
                bumpedBlocks += BumpedBlock(tx, ty)
                spawnPowerUp(PowerUpKind.STAR, tx, ty - 1)
            }
            TileType.Q_ONE_UP -> {
                level.setTile(tx, ty, TileType.USED)
                bumpedBlocks += BumpedBlock(tx, ty)
                spawnPowerUp(PowerUpKind.ONE_UP, tx, ty - 1)
            }
            TileType.HIDDEN_ONE_UP -> {
                level.setTile(tx, ty, TileType.USED)
                bumpedBlocks += BumpedBlock(tx, ty)
                spawnPowerUp(PowerUpKind.ONE_UP, tx, ty - 1)
                floatingTexts += FloatingText("SECRET 1-UP!", tx.toFloat(), ty - 0.9f, Color.parseColor("#4ADE80"), life = 1.2f)
            }
            TileType.HIDDEN_COIN -> {
                level.setTile(tx, ty, TileType.USED)
                bumpedBlocks += BumpedBlock(tx, ty)
                addCoin(tx + 0.5f, ty - 0.3f)
                floatingTexts += FloatingText("SECRET!", tx.toFloat(), ty - 0.8f, Color.parseColor("#FFD54F"), life = 0.9f)
            }
            TileType.MULTI_COIN_BRICK -> {
                val key = tileKey(tx, ty)
                val remaining = (multiCoinHits[key] ?: 1) - 1
                bumpedBlocks += BumpedBlock(tx, ty)
                addCoin(tx + 0.5f, ty - 0.3f)
                if (remaining <= 0) {
                    multiCoinHits.remove(key)
                    level.setTile(tx, ty, TileType.USED)
                } else {
                    multiCoinHits[key] = remaining
                }
            }
            TileType.BRICK -> {
                if (player.power != PowerState.SMALL) {
                    level.setTile(tx, ty, TileType.EMPTY)
                    addScore(50)
                    sfx(SfxType.BRICK_BREAK)
                    onHaptic?.invoke()
                    spawnBrickShards(tx + 0.5f, ty + 0.5f)
                } else {
                    bumpedBlocks += BumpedBlock(tx, ty)
                    sfx(SfxType.BLOCK_BUMP)
                }
            }
            TileType.CRACKED_BLOCK -> {
                if (player.starTimer > 0f || character.perk == CharacterPerk.POWER_STOMP_SHIELD) {
                    shatterCrackedBlock(tx, ty)
                } else {
                    bumpedBlocks += BumpedBlock(tx, ty)
                    sfx(SfxType.BLOCK_BUMP)
                }
            }
            else -> sfx(SfxType.BLOCK_BUMP)
        }

        // Defeat any enemy standing right on top of the bumped block!
        for (e in enemies) {
            if (e.alive && !e.squished && e.kind != EnemyKind.DIVA_BOSS && e.kind != EnemyKind.SPEAKER_PLANT && e.kind != EnemyKind.SYNTH_BULLET) {
                val ex = e.x + e.width * 0.5f
                if (ex >= tx - 0.2f && ex <= tx + 1.2f && abs((e.y + e.height) - ty) < 0.45f) {
                    e.alive = false
                    addScore(200, e.x, e.y)
                    sfx(SfxType.STOMP)
                    spawnSparkleBurst(e.x + 0.4f, e.y + 0.4f, Color.parseColor("#FF4D8D"))
                }
            }
        }
    }

    private fun spawnPowerUp(kind: PowerUpKind, tx: Int, ty: Int) {
        val vx = when (kind) {
            PowerUpKind.DIVA_FLOWER -> 0f
            PowerUpKind.STAR -> 3.6f
            else -> 2.6f
        }
        // ty is the row directly above the bumped ?-block (whose top edge is ty + 1).
        // Start tucked inside the block and rise smoothly until flush on top (ty + 0.14f).
        val restY = ty + 0.14f
        powerUps += PowerUpEntity(
            kind = kind,
            x = tx + 0.08f,
            y = ty + 0.96f,
            vx = vx,
            vy = 0f,
            targetY = restY,
            emergeTimer = 0.40f
        )
        sfx(SfxType.POWERUP_SPAWN)
    }

    private fun checkSpecialTiles() {
        val minX = kotlin.math.floor(player.x).toInt()
        val maxX = kotlin.math.floor(player.x + player.width).toInt()
        val minY = kotlin.math.floor(player.y).toInt()
        val maxY = kotlin.math.floor(player.y + player.height).toInt()

        for (ty in minY..maxY) {
            for (tx in minX..maxX) {
                when (level.getTile(tx, ty)) {
                    TileType.COIN -> {
                        level.setTile(tx, ty, TileType.EMPTY)
                        addCoin(tx + 0.5f, ty + 0.3f)
                    }
                    TileType.STAR_COIN -> {
                        level.setTile(tx, ty, TileType.EMPTY)
                        val idx = level.starCoinPositions.indexOfFirst { it.first == tx && it.second == ty }
                            .takeIf { it >= 0 } ?: Integer.bitCount(collectedStarCoinsMask).coerceAtMost(2)
                        collectedStarCoinsMask = collectedStarCoinsMask or (1 shl idx)
                        addScore(1000)
                        sfx(SfxType.STAR_COIN)
                        onHaptic?.invoke()
                        hypeFlashTimer = 0.7f
                        spawnSparkleBurst(tx + 0.5f, ty + 0.5f, Color.parseColor("#FFD54F"))
                        floatingTexts += FloatingText("★ STAR NOTE #${idx + 1}! ★", tx - 0.3f, ty - 0.4f, Color.parseColor("#FFD54F"), life = 1.3f)
                        onStarCoinCollected?.invoke(levelIndex, collectedStarCoinsMask)
                    }
                    TileType.P_SWITCH -> {
                        activatePSwitch(tx, ty)
                    }
                    TileType.CHECKPOINT -> {
                        if (!checkpointActivated && !attractMode) {
                            checkpointActivated = true
                            checkpointTileX = tx
                            checkpointTileY = ty
                            addScore(500)
                            sfx(SfxType.CHECKPOINT)
                            onHaptic?.invoke()
                            hypeFlashTimer = 0.8f
                            spawnSparkleBurst(tx + 0.5f, ty + 0.3f, character.hairColor)
                            floatingTexts += FloatingText("★ CHECKPOINT! ★", tx - 0.5f, ty - 0.8f, character.hairColor, life = 1.35f)
                        }
                    }
                    TileType.SPEED_PAD -> {
                        val wasBoosted = speedBoostTimer > 0.35f
                        speedBoostTimer = 0.90f
                        val dir = if (player.facingRight) 1f else -1f
                        player.vx = dir * max(13.8f, abs(player.vx))
                        if (!wasBoosted) {
                            sfx(SfxType.SPEED_BOOST)
                            spawnSparkleBurst(tx + 0.5f, ty + 0.5f, Color.parseColor("#63FFF4"))
                            floatingTexts += FloatingText("BOOST >>", tx.toFloat(), ty - 0.5f, Color.parseColor("#63FFF4"), life = 0.7f)
                        }
                    }
                    TileType.LAVA -> {
                        if (!attractMode) {
                            killPlayer()
                            return
                        }
                    }
                    TileType.FLAGPOLE, TileType.FLAG_TOP -> {
                        if (!attractMode && phase == GamePhase.PLAYING) {
                            triggerStageClear(hitHeightY = player.y)
                            return
                        }
                    }
                    TileType.AXE_SWITCH -> {
                        if (!attractMode && phase == GamePhase.PLAYING) {
                            level.setTile(tx, ty, TileType.EMPTY)
                            // Collapse boss bridge & defeat boss Mario-style!
                            for (bx in 136..151) level.setTile(bx, 11, TileType.EMPTY)
                            enemies.filter { it.kind == EnemyKind.DIVA_BOSS }.forEach {
                                it.alive = false
                                spawnSparkleBurst(it.x + 0.8f, it.y + 0.8f, Color.parseColor("#FFD54F"))
                            }
                            bossDefeated = true
                            addScore(5000, tx.toFloat(), ty - 1f)
                            triggerStageClear(hitHeightY = 3f)
                            return
                        }
                    }
                    else -> Unit
                }
            }
        }
    }

    private fun triggerStageClear(hitHeightY: Float) {
        phase = GamePhase.LEVEL_CLEAR
        phaseTimer = 0f
        val heightBonus = ((12f - hitHeightY).coerceIn(1f, 10f) * 400f).toInt()
        val timeBonus = timeRemaining.toInt() * 10
        addScore(heightBonus + timeBonus, player.x, player.y - 0.5f)
        player.vx = 0f
        player.vy = 0f
        flagSlideY = hitHeightY.coerceIn(2.5f, 11f)
        sfx(SfxType.FLAGPOLE)
        if (enableAudio) ChiptuneEngine.playMusic(MusicTrack.VICTORY, forceRestart = true)
        onHaptic?.invoke()
    }

    private fun stepLevelClear(dt: Float, viewportTilesWidth: Float) {
        phaseTimer += dt
        if (flagSlideY < 11.2f) {
            flagSlideY = min(11.2f, flagSlideY + dt * 7f)
        }
        if (phaseTimer > 1.8f && !stageClearNotified) {
            stageClearNotified = true
            val hasNext = levelIndex < LevelLibrary.LEVEL_COUNT - 1
            if (!hasNext) phase = GamePhase.ALL_CLEAR
            onStageCleared?.invoke(levelIndex, score, hasNext)
        }
        val maxCamBound = level.mainPlayableWidth.toFloat()
        val targetCam = (player.x - viewportTilesWidth * 0.36f)
            .coerceIn(0f, max(0f, maxCamBound - viewportTilesWidth))
        cameraX += (targetCam - cameraX) * min(1f, dt * 5f)
    }

    private fun updateMovingPlatforms(dt: Float) {
        for (mp in movingPlatforms) {
            mp.prevX = mp.x
            mp.prevY = mp.y
            mp.phase += dt * mp.def.speed
            mp.x = mp.def.startX + sin(mp.phase) * mp.def.moveRangeX
            mp.y = mp.def.startY + sin(mp.phase) * mp.def.moveRangeY
        }
    }

    private fun updatePowerUps(dt: Float) {
        for (p in powerUps) {
            if (!p.alive) continue
            if (p.emergeTimer > 0f) {
                p.emergeTimer = max(0f, p.emergeTimer - dt)
                p.y = max(p.targetY, p.y - dt * 2.15f)
                if (p.emergeTimer == 0f) p.y = p.targetY
                continue
            }

            if (p.kind != PowerUpKind.DIVA_FLOWER) {
                p.vy = (p.vy + 28f * dt).coerceAtMost(14f)
                p.x += p.vx * dt
                val col = kotlin.math.floor(if (p.vx > 0) p.x + 0.85f else p.x).toInt()
                val row = kotlin.math.floor(p.y + 0.5f).toInt()
                if (isTileSolid(col, row)) p.vx = -p.vx

                p.y += p.vy * dt
                val footRow = kotlin.math.floor(p.y + 0.86f).toInt()
                val midCol = kotlin.math.floor(p.x + 0.43f).toInt()
                if (isTileSolid(midCol, footRow)) {
                    p.y = footRow - 0.86f
                    p.vy = if (p.kind == PowerUpKind.STAR) -10.2f else 0f
                }
            }

            // Player pickup check
            if (overlaps(player.x, player.y, player.width, player.height, p.x, p.y, 0.84f, 0.84f)) {
                p.alive = false
                collectPowerUp(p.kind)
            }
        }
        powerUps.removeAll { !it.alive || it.y > level.height + 2f }
    }

    private fun collectPowerUp(kind: PowerUpKind) {
        when (kind) {
            PowerUpKind.SUPER_MIC -> {
                if (player.power == PowerState.SMALL) {
                    player.y -= 0.44f
                    player.height = 1.38f
                    player.power = PowerState.SUPER
                }
                addScore(1000, player.x, player.y - 0.4f)
                sfx(SfxType.POWERUP_COLLECT)
                spawnSparkleBurst(player.x + 0.4f, player.y + 0.5f, character.hairColor)
            }
            PowerUpKind.DIVA_FLOWER -> {
                if (player.power == PowerState.SMALL) {
                    player.y -= 0.44f
                    player.height = 1.38f
                }
                player.power = PowerState.DIVA_FIRE
                addScore(1000, player.x, player.y - 0.4f)
                floatingTexts += FloatingText("${character.projectileName.uppercase()} POWER!", player.x, player.y - 0.8f, Color.parseColor("#FFE652"))
                sfx(SfxType.POWERUP_COLLECT)
                spawnSparkleBurst(player.x + 0.4f, player.y + 0.5f, character.projectileColor)
            }
            PowerUpKind.STAR -> {
                player.starTimer = 11f
                addScore(1000, player.x, player.y - 0.4f)
                floatingTexts += FloatingText("STAR DIVA!", player.x, player.y - 0.8f, Color.parseColor("#63FFF4"))
                sfx(SfxType.POWERUP_COLLECT)
                if (enableAudio && !attractMode) ChiptuneEngine.playMusic(MusicTrack.STAR_POWER, forceRestart = true)
            }
            PowerUpKind.ONE_UP -> {
                lives++
                floatingTexts += FloatingText("1-UP!", player.x, player.y - 0.6f, Color.parseColor("#4ADE80"))
                sfx(SfxType.ONE_UP)
            }
        }
        onHaptic?.invoke()
    }

    fun isEnemyHiddenInPipe(e: EnemyEntity): Boolean {
        return e.kind == EnemyKind.SPEAKER_PLANT && e.y >= e.anchorY - 0.16f
    }

    private fun updateEnemies(dt: Float) {
        for (e in enemies) {
            if (!e.alive) continue
            if (e.squished) {
                e.squishTimer -= dt
                if (e.squishTimer <= 0f) e.alive = false
                continue
            }

            // Activate enemies within camera proximity
            if (abs(e.x - player.x) > 22f) {
                if (e.kind == EnemyKind.SYNTH_BULLET) e.alive = false
                continue
            }

            if (e.kind == EnemyKind.SPEAKER_PLANT) {
                // Authentic Mario Piranha Plant cycle:
                // 0.0..1.4s hidden inside pipe -> 1.4..2.1s rise out -> 2.1..3.5s chomp at top -> 3.5..4.2s retract inside -> 4.2..4.4s rest
                val hiddenY = e.anchorY + 0.12f
                val emergedY = e.anchorY - e.height
                val playerCenterX = player.x + player.width * 0.5f
                val plantCenterX = e.x + e.width * 0.5f
                val playerNearPipe = abs(playerCenterX - plantCenterX) < 1.35f

                // If completely hidden inside the pipe and player is standing right by the pipe, stay hidden!
                if (e.aiTimer < 1.4f && playerNearPipe) {
                    e.y = hiddenY
                } else {
                    e.aiTimer = (e.aiTimer + dt) % 4.4f
                    val t = e.aiTimer
                    e.y = when {
                        t < 1.4f -> hiddenY
                        t < 2.1f -> {
                            val frac = (t - 1.4f) / 0.7f
                            hiddenY + (emergedY - hiddenY) * frac
                        }
                        t < 3.5f -> emergedY
                        t < 4.2f -> {
                            val frac = (t - 3.5f) / 0.7f
                            emergedY + (hiddenY - emergedY) * frac
                        }
                        else -> hiddenY
                    }
                }
            } else {
                e.aiTimer += dt
                when (e.kind) {
                    EnemyKind.SYNTH_BULLET -> {
                        // Bullet-Speaker synth rocket flies straight across gaps ignoring gravity!
                        e.x += e.vx * dt
                        if ((animClock * 20).toInt() % 3 == 0) {
                            spawnSparkle(e.x + (if (e.vx > 0f) 0f else e.width), e.y + e.height * 0.5f, Color.parseColor("#FF4D8D"))
                        }
                        if (e.x < -2f || e.x > level.width + 2f) {
                            e.alive = false
                            continue
                        }
                    }
                    EnemyKind.DIVA_BOSS -> {
                        // Patrol bridge, hop periodically, and fire purple synth bolts!
                        e.x += e.vx * dt
                        if (e.x < 137f) { e.x = 137f; e.vx = 2.6f }
                        if (e.x > 149f) { e.x = 149f; e.vx = -2.6f }
                        e.vy = (e.vy + 26f * dt).coerceAtMost(14f)
                        e.y += e.vy * dt
                        if (e.y + e.height >= 11f) {
                            e.y = 11f - e.height
                            e.vy = 0f
                            if ((e.aiTimer * 10).toInt() % 23 == 0) {
                                e.vy = -10.5f
                            }
                        }
                        if (e.aiTimer > 1.75f) {
                            e.aiTimer = 0f
                            val dir = if (player.x < e.x) -1f else 1f
                            projectiles += ProjectileEntity(
                                x = e.x + (if (dir > 0) e.width else -0.3f),
                                y = e.y + 0.55f,
                                vx = dir * 6.4f,
                                vy = 0f,
                                fromPlayer = false,
                                color = Color.parseColor("#FF2E63"),
                                life = 4f
                            )
                        }
                    }
                    EnemyKind.GLITCH_BOT, EnemyKind.BEAT_SHELL -> {
                        e.vy = (e.vy + 32f * dt).coerceAtMost(16f)
                        val nextX = e.x + e.vx * dt
                        val checkCol = kotlin.math.floor(if (e.vx > 0) nextX + e.width else nextX).toInt()
                        val bodyRow = kotlin.math.floor(e.y + e.height * 0.5f).toInt()
                        if (isTileSolid(checkCol, bodyRow)) {
                            if (e.inShell && e.shellMoving && level.getTile(checkCol, bodyRow) == TileType.CRACKED_BLOCK) {
                                shatterCrackedBlock(checkCol, bodyRow)
                            }
                            e.vx = -e.vx
                        } else {
                            e.x = nextX
                        }

                        e.y += e.vy * dt
                        val footRow = kotlin.math.floor(e.y + e.height).toInt()
                        val midCol = kotlin.math.floor(e.x + e.width * 0.5f).toInt()
                        if (isTileSolid(midCol, footRow)) {
                            e.y = footRow - e.height
                            e.vy = 0f
                        }

                        // Moving Beat-Shell bowls through other enemies with escalating Crowd Hype Combos!
                        if (e.inShell && e.shellMoving) {
                            for (other in enemies) {
                                if (other !== e && other.alive && !other.squished && other.kind != EnemyKind.DIVA_BOSS && !isEnemyHiddenInPipe(other)) {
                                    if (overlaps(e.x, e.y, e.width, e.height, other.x, other.y, other.width, other.height)) {
                                        other.alive = false
                                        e.shellKills++
                                        awardHypeCombo(e.shellKills + 1, other.x, other.y)
                                        sfx(SfxType.STOMP)
                                        spawnSparkleBurst(other.x + 0.4f, other.y + 0.4f, Color.parseColor("#39C5BB"))
                                    }
                                }
                            }
                        }
                    }
                    EnemyKind.SPEAKER_PLANT -> Unit
                }
            }

            if (e.y > level.height + 2f) {
                e.alive = false
                continue
            }

            // Skip collision while a pipe flower is hidden safely inside its pipe
            if (isEnemyHiddenInPipe(e)) continue

            // Player <-> Enemy interaction
            if (overlaps(player.x, player.y, player.width, player.height, e.x, e.y, e.width, e.height)) {
                handlePlayerEnemyCollision(e)
            }
        }
        enemies.removeAll { !it.alive }
    }

    private fun awardHypeCombo(comboCount: Int, fx: Float, fy: Float) {
        val pts = when (comboCount) {
            1 -> 100
            2 -> 200
            3 -> 400
            4 -> 800
            5 -> 1000
            else -> 2000
        }
        addScore(pts, fx, fy)
        if (comboCount >= 2) {
            hypeComboDisplay = comboCount
            hypeFlashTimer = 0.75f
            val label = if (comboCount >= 5) "★ ENCORE x$comboCount! ★" else "HYPE x$comboCount!"
            floatingTexts += FloatingText(label, fx, fy - 0.55f, Color.parseColor("#63FFF4"), life = 1.0f)
        }
        if (comboCount == 6) {
            lives++
            floatingTexts += FloatingText("1-UP COMBO!", fx, fy - 1.05f, Color.parseColor("#4ADE80"), life = 1.25f)
            sfx(SfxType.ONE_UP)
        }
    }

    private fun handlePlayerEnemyCollision(e: EnemyEntity) {
        if (player.starTimer > 0f && e.kind != EnemyKind.DIVA_BOSS) {
            e.alive = false
            addScore(400, e.x, e.y)
            sfx(SfxType.STOMP)
            spawnSparkleBurst(e.x + 0.4f, e.y + 0.4f, randomRainbowColor())
            return
        }

        val playerBottom = player.y + player.height
        val stomping = player.vy > 0.2f && (playerBottom - e.y) < (e.height * 0.65f) && e.kind != EnemyKind.SPEAKER_PLANT

        if (stomping) {
            val bounceBoost = when {
                e.kind == EnemyKind.SYNTH_BULLET -> -14.8f // High sky-bounce off Synth Rockets!
                character.perk == CharacterPerk.SUPER_HIGH_JUMP -> -13.2f
                else -> -10.5f
            }
            player.vy = bounceBoost
            player.airJumpsRemaining = character.maxAirJumps
            player.stompCombo++

            when (e.kind) {
                EnemyKind.GLITCH_BOT -> {
                    e.squished = true
                    e.squishTimer = 0.35f
                    e.vx = 0f
                    awardHypeCombo(player.stompCombo, e.x, e.y)
                    sfx(SfxType.STOMP)
                }
                EnemyKind.SYNTH_BULLET -> {
                    e.alive = false
                    awardHypeCombo(player.stompCombo + 1, e.x, e.y)
                    sfx(SfxType.STOMP)
                    spawnSparkleBurst(e.x + 0.45f, e.y + 0.4f, Color.parseColor("#FFD54F"))
                }
                EnemyKind.BEAT_SHELL -> {
                    if (!e.inShell) {
                        e.inShell = true
                        e.shellMoving = false
                        e.shellKills = 0
                        e.vx = 0f
                        awardHypeCombo(player.stompCombo, e.x, e.y)
                        sfx(SfxType.STOMP)
                    } else if (!e.shellMoving) {
                        e.shellMoving = true
                        e.shellKills = 0
                        e.vx = if (player.x < e.x) 10.5f else -10.5f
                        sfx(SfxType.SHELL_KICK)
                    } else {
                        e.shellMoving = false
                        e.vx = 0f
                        sfx(SfxType.STOMP)
                    }
                }
                EnemyKind.DIVA_BOSS -> {
                    e.hp--
                    sfx(SfxType.BOSS_HIT)
                    spawnSparkleBurst(e.x + 0.8f, e.y + 0.4f, Color.parseColor("#FFE652"))
                    if (e.hp <= 0) {
                        e.alive = false
                        bossDefeated = true
                        addScore(3000, e.x, e.y)
                        floatingTexts += FloatingText("BOSS DEFEATED!", e.x, e.y - 0.5f, Color.parseColor("#FFD54F"))
                    }
                }
                EnemyKind.SPEAKER_PLANT -> Unit
            }

            // Meiko's Power Stomp Shockwave clears nearby small enemies AND shatters nearby Cracked Blocks!
            if (character.perk == CharacterPerk.POWER_STOMP_SHIELD) {
                spawnSparkleBurst(player.x + 0.4f, player.y + player.height, Color.parseColor("#FF4D4D"))
                for (other in enemies) {
                    if (other !== e && other.alive && !other.squished && other.kind != EnemyKind.DIVA_BOSS &&
                        abs(other.x - e.x) < 2.6f && abs(other.y - e.y) < 1.5f
                    ) {
                        other.alive = false
                        addScore(200, other.x, other.y)
                    }
                }
                val cx = e.x.toInt()
                val cy = (e.y + e.height).toInt()
                for (tx in (cx - 2)..(cx + 2)) {
                    for (ty in (cy - 1)..(cy + 1)) {
                        if (level.getTile(tx, ty) == TileType.CRACKED_BLOCK) {
                            shatterCrackedBlock(tx, ty)
                        }
                    }
                }
            }

            onHaptic?.invoke()
            return
        }

        // Kicking a stationary shell from the side
        if (e.kind == EnemyKind.BEAT_SHELL && e.inShell && !e.shellMoving) {
            e.shellMoving = true
            e.shellKills = 0
            e.vx = if (player.x < e.x) 10.5f else -10.5f
            e.x += if (e.vx > 0) 0.3f else -0.3f
            sfx(SfxType.SHELL_KICK)
            return
        }

        if (!attractMode) {
            damagePlayer()
        }
    }

    private fun updateProjectiles(dt: Float) {
        for (pr in projectiles) {
            if (!pr.alive) continue
            pr.life -= dt
            if (pr.life <= 0f) {
                pr.alive = false
                continue
            }

            if (pr.fromPlayer) {
                pr.vy = (pr.vy + 30f * dt).coerceAtMost(14f)
                pr.x += pr.vx * dt
                val wallCol = kotlin.math.floor(pr.x + (if (pr.vx > 0) 0.35f else 0f)).toInt()
                val midRow = kotlin.math.floor(pr.y + 0.18f).toInt()
                if (isTileSolid(wallCol, midRow)) {
                    if (level.getTile(wallCol, midRow) == TileType.CRACKED_BLOCK) {
                        shatterCrackedBlock(wallCol, midRow)
                    }
                    pr.alive = false
                    spawnSparkleBurst(pr.x, pr.y, pr.color)
                    continue
                }

                pr.y += pr.vy * dt
                val footRow = kotlin.math.floor(pr.y + 0.35f).toInt()
                val col = kotlin.math.floor(pr.x + 0.18f).toInt()
                if (isTileSolid(col, footRow)) {
                    pr.y = footRow - 0.36f
                    pr.vy = -7.6f
                    pr.bounces++
                    if (pr.bounces > 5) pr.alive = false
                }

                // Hit enemies
                for (e in enemies) {
                    if (e.alive && !e.squished && !isEnemyHiddenInPipe(e) && overlaps(pr.x, pr.y, 0.38f, 0.38f, e.x, e.y, e.width, e.height)) {
                        pr.alive = false
                        e.hp--
                        spawnSparkleBurst(pr.x, pr.y, pr.color)
                        if (e.hp <= 0) {
                            e.alive = false
                            addScore(if (e.kind == EnemyKind.DIVA_BOSS) 3000 else 200, e.x, e.y)
                            sfx(if (e.kind == EnemyKind.DIVA_BOSS) SfxType.BOSS_HIT else SfxType.STOMP)
                        } else {
                            sfx(SfxType.BOSS_HIT)
                        }
                        break
                    }
                }
            } else {
                // Boss synth bolt
                pr.x += pr.vx * dt
                if (!attractMode && overlaps(pr.x, pr.y, 0.45f, 0.45f, player.x, player.y, player.width, player.height)) {
                    pr.alive = false
                    damagePlayer()
                }
            }
        }
        projectiles.removeAll { !it.alive }
    }

    private fun damagePlayer() {
        if (player.invulnTimer > 0f || player.starTimer > 0f) return
        if (player.power != PowerState.SMALL) {
            player.power = if (player.power == PowerState.DIVA_FIRE) PowerState.SUPER else PowerState.SMALL
            if (player.power == PowerState.SMALL) {
                player.y += 0.44f
                player.height = 0.94f
            }
            player.invulnTimer = 2.0f
            sfx(SfxType.DAMAGE)
            onHaptic?.invoke()
            spawnSparkleBurst(player.x + 0.4f, player.y + 0.5f, Color.WHITE)
        } else {
            killPlayer()
        }
    }

    private fun killPlayer() {
        if (phase != GamePhase.PLAYING) return
        phase = GamePhase.PLAYER_DYING
        phaseTimer = 0f
        player.vx = 0f
        player.vy = -12.5f
        lives--
        sfx(SfxType.DAMAGE)
        onHaptic?.invoke()
        if (lives <= 0 && enableAudio) {
            ChiptuneEngine.playMusic(MusicTrack.GAME_OVER, forceRestart = true)
        }
    }

    private fun stepDying(dt: Float) {
        phaseTimer += dt
        player.vy += 30f * dt
        player.y += player.vy * dt
        val waitSec = if (lives <= 0) 0.95f else 1.45f
        if (phaseTimer > waitSec) {
            if (lives > 0) {
                // Reload current stage fresh, respawning at Checkpoint if activated!
                level = LevelLibrary.buildLevel(levelIndex)
                resetEntitiesForCurrentLevel(PowerState.SMALL, useCheckpoint = checkpointActivated)
                if (enableAudio) ChiptuneEngine.playMusic(level.musicTrack, forceRestart = true)
            } else {
                phase = GamePhase.GAME_OVER
                if (!gameOverNotified) {
                    gameOverNotified = true
                    onGameOver?.invoke(score)
                }
            }
        }
    }

    private fun addCoin(fx: Float, fy: Float) {
        coins++
        addScore(100, fx, fy)
        sfx(SfxType.COIN)
        spawnSparkle(fx, fy, Color.parseColor("#FFE652"))
        if (coins >= 100) {
            coins -= 100
            lives++
            floatingTexts += FloatingText("1-UP!", player.x, player.y - 0.6f, Color.parseColor("#4ADE80"))
            sfx(SfxType.ONE_UP)
        }
    }

    private fun addScore(points: Int, fx: Float = -1f, fy: Float = -1f) {
        score += points
        if (fx >= 0f && fy >= 0f) {
            floatingTexts += FloatingText("+$points", fx, fy, Color.WHITE)
        }
    }

    private fun sfx(type: SfxType) {
        if (enableAudio && !attractMode) ChiptuneEngine.playSfx(type)
    }

    private fun spawnDust(x: Float, y: Float) {
        for (i in 0 until 4) {
            particles += Particle(
                x = x,
                y = y,
                vx = (i - 1.5f) * 1.4f,
                vy = -1.2f - (i % 2) * 0.8f,
                color = Color.parseColor("#E2F8F5"),
                size = 0.16f,
                life = 0.25f,
                maxLife = 0.25f,
                gravity = 5f
            )
        }
    }

    private fun spawnSparkle(x: Float, y: Float, color: Int) {
        particles += Particle(
            x = x,
            y = y,
            vx = (Math.random().toFloat() - 0.5f) * 3.2f,
            vy = -1.5f - Math.random().toFloat() * 2.5f,
            color = color,
            size = 0.18f,
            life = 0.38f,
            maxLife = 0.38f,
            gravity = 4f
        )
    }

    private fun spawnSparkleBurst(x: Float, y: Float, color: Int) {
        for (i in 0 until 10) {
            val angle = (i / 10.0) * Math.PI * 2.0
            particles += Particle(
                x = x,
                y = y,
                vx = (kotlin.math.cos(angle) * 4.5).toFloat(),
                vy = (kotlin.math.sin(angle) * 4.5 - 1.5).toFloat(),
                color = if (i % 2 == 0) color else Color.WHITE,
                size = 0.20f,
                life = 0.45f,
                maxLife = 0.45f,
                gravity = 10f
            )
        }
    }

    private fun spawnBrickShards(x: Float, y: Float) {
        val dirs = listOf(-3.2f to -7.5f, 3.2f to -7.5f, -2.1f to -5.0f, 2.1f to -5.0f)
        for ((vx, vy) in dirs) {
            particles += Particle(
                x = x,
                y = y,
                vx = vx,
                vy = vy,
                color = Color.parseColor("#D96B43"),
                size = 0.32f,
                life = 0.65f,
                maxLife = 0.65f,
                gravity = 26f
            )
        }
    }

    private fun updateParticles(dt: Float) {
        for (p in particles) {
            p.life -= dt
            p.vy += p.gravity * dt
            p.x += p.vx * dt
            p.y += p.vy * dt
        }
        particles.removeAll { it.life <= 0f }
    }

    private fun updateFloatingTexts(dt: Float) {
        for (ft in floatingTexts) {
            ft.life -= dt
            ft.y -= dt * 1.8f
        }
        floatingTexts.removeAll { it.life <= 0f }
    }

    private fun updateBumpedBlocks(dt: Float) {
        for (b in bumpedBlocks) b.timer -= dt
        bumpedBlocks.removeAll { it.timer <= 0f }
    }

    private fun overlaps(
        ax: Float, ay: Float, aw: Float, ah: Float,
        bx: Float, by: Float, bw: Float, bh: Float
    ): Boolean {
        return ax < bx + bw && ax + aw > bx && ay < by + bh && ay + ah > by
    }

    private fun randomRainbowColor(): Int {
        val colors = intArrayOf(
            Color.parseColor("#39C5BB"),
            Color.parseColor("#FF4D8D"),
            Color.parseColor("#FFE652"),
            Color.parseColor("#A78BFA"),
            Color.parseColor("#4ADE80")
        )
        return colors[(animClock * 16).toInt() % colors.size]
    }
}
