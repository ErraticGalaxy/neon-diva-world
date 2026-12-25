package com.erraticgalaxy.supermikubros.game

import android.graphics.Color
import com.erraticgalaxy.supermikubros.audio.ChiptuneEngine
import com.erraticgalaxy.supermikubros.audio.MusicTrack
import com.erraticgalaxy.supermikubros.audio.SfxType
import com.erraticgalaxy.supermikubros.model.CharacterPerk
import com.erraticgalaxy.supermikubros.model.PlayableCharacter
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

data class InputState(
    var left: Boolean = false,
    var right: Boolean = false,
    var jump: Boolean = false,
    var runOrFire: Boolean = false,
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
    var aiTimer: Float = 0f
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

    var score: Int = 0
    var coins: Int = 0
    var lives: Int = startingLives
    var timeRemaining: Float = 400f
    var cameraX: Float = 0f
    var animClock: Float = 0f
    @Volatile var phase: GamePhase = GamePhase.PLAYING
    var phaseTimer: Float = 0f
    var flagSlideY: Float = 2.5f
    var bossDefeated: Boolean = false

    // Callbacks to Activity / UI
    var onHaptic: (() -> Unit)? = null
    var onStageCleared: ((levelIndex: Int, score: Int, hasNext: Boolean) -> Unit)? = null
    var onGameOver: ((score: Int) -> Unit)? = null

    private var stageClearNotified = false
    private var gameOverNotified = false

    init {
        loadLevel(0, resetScore = false, keepPower = false)
    }

    fun loadLevel(index: Int, resetScore: Boolean = false, keepPower: Boolean = true) {
        levelIndex = index.coerceIn(0, LevelLibrary.LEVEL_COUNT - 1)
        level = LevelLibrary.buildLevel(levelIndex)
        if (resetScore) {
            score = 0
            coins = 0
        }
        val preservedPower = if (keepPower) player.power else PowerState.SMALL
        resetEntitiesForCurrentLevel(preservedPower)
        if (enableAudio && !attractMode) {
            ChiptuneEngine.playMusic(level.musicTrack, forceRestart = true)
        }
    }

    private fun resetEntitiesForCurrentLevel(initialPower: PowerState) {
        enemies.clear()
        powerUps.clear()
        projectiles.clear()
        movingPlatforms.clear()
        particles.clear()
        floatingTexts.clear()
        bumpedBlocks.clear()

        // Meiko's perk: starts every stage at least in Super form!
        val effectivePower = if (character.perk == CharacterPerk.POWER_STOMP_SHIELD && initialPower == PowerState.SMALL) {
            PowerState.SUPER
        } else {
            initialPower
        }

        player.apply {
            x = level.spawnTileX.toFloat()
            y = level.spawnTileY.toFloat() - (if (effectivePower != PowerState.SMALL) 0.45f else 0f)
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
            }
            // Center pipe flowers horizontally inside the 2-tile pipe (tileX .. tileX+2)
            // and anchor to the pipe top surface (spawn.tileY + 1).
            val spawnX = if (isPlant) spawn.tileX + 0.55f else spawn.tileX.toFloat()
            val pipeTopY = (spawn.tileY + 1).toFloat()
            val spawnY = if (isPlant) pipeTopY + 0.12f else spawn.tileY.toFloat() - (h - 1f).coerceAtLeast(0f)
            enemies += EnemyEntity(
                kind = spawn.kind,
                x = spawnX,
                y = spawnY,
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

        timeRemaining = level.timeLimitSec.toFloat()
        cameraX = 0f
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

        // Update moving platforms first so player can ride them cleanly
        updateMovingPlatforms(dt)

        // Timers
        if (player.invulnTimer > 0f) player.invulnTimer = max(0f, player.invulnTimer - dt)
        if (player.fireCooldown > 0f) player.fireCooldown = max(0f, player.fireCooldown - dt)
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

        // --- Horizontal Movement (Mario-style acceleration + sprint + skid) ---
        val moveAxis = when {
            abs(input.analogX) > 0.15f -> input.analogX.coerceIn(-1f, 1f)
            input.left && !input.right -> -1f
            input.right && !input.left -> 1f
            else -> 0f
        }

        val sprinting = input.runOrFire
        val baseMaxSpeed = if (sprinting) 9.4f else 6.6f
        val maxSpeed = baseMaxSpeed * character.speedMultiplier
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
        movePlayerWithCollisions(dt)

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

        // Check tile pickups (Coins, Flagpole, Axe Switch, Lava)
        checkSpecialTiles()

        // Update Power-Ups, Enemies, Projectiles
        updatePowerUps(dt)
        updateEnemies(dt)
        updateProjectiles(dt)

        // Smooth Mario-style forward-leading camera (keeps player cleanly framed in open center)
        val targetCam = (player.x - viewportTilesWidth * 0.40f)
            .coerceIn(0f, max(0f, level.width - viewportTilesWidth))
        cameraX += (targetCam - cameraX) * min(1f, dt * 8f)

        // In attract mode, loop smoothly before flagpole
        if (attractMode && player.x > level.goalTileX - 18f) {
            resetEntitiesForCurrentLevel(PowerState.SUPER)
        }
    }

    private fun buildAttractInput(): InputState {
        // Smart autonomous demo runner for the Start Screen background
        val lookX = (player.x + 1.6f).toInt().coerceIn(0, level.width - 1)
        val groundAhead = level.getTile(lookX, 13).solid
        val wallAhead = level.getTile(lookX, (player.y + player.height - 0.3f).toInt()).solid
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

    private fun movePlayerWithCollisions(dt: Float) {
        // Horizontal pass
        player.x += player.vx * dt
        if (player.x < 0.1f) {
            player.x = 0.1f
            player.vx = 0f
        }
        if (player.x + player.width > level.width - 0.2f) {
            player.x = level.width - 0.2f - player.width
            player.vx = 0f
        }

        val topRow = kotlin.math.floor(player.y + 0.05f).toInt()
        val botRow = kotlin.math.floor(player.y + player.height - 0.05f).toInt()

        if (player.vx > 0f) {
            val rightCol = kotlin.math.floor(player.x + player.width).toInt()
            for (r in topRow..botRow) {
                if (level.getTile(rightCol, r).solid) {
                    player.x = rightCol - player.width - 0.001f
                    player.vx = 0f
                    break
                }
            }
        } else if (player.vx < 0f) {
            val leftCol = kotlin.math.floor(player.x).toInt()
            for (r in topRow..botRow) {
                if (level.getTile(leftCol, r).solid) {
                    player.x = leftCol + 1f + 0.001f
                    player.vx = 0f
                    break
                }
            }
        }

        // Vertical pass
        val prevBottom = player.y + player.height
        player.y += player.vy * dt
        player.onGround = false

        val leftCol = kotlin.math.floor(player.x + 0.08f).toInt()
        val rightCol = kotlin.math.floor(player.x + player.width - 0.08f).toInt()

        if (player.vy >= 0f) {
            val footRow = kotlin.math.floor(player.y + player.height).toInt()
            var landed = false
            for (c in leftCol..rightCol) {
                if (level.getTile(c, footRow).solid) {
                    player.y = footRow - player.height
                    player.vy = 0f
                    player.onGround = true
                    landed = true
                    break
                }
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
            // Head bump check
            val headRow = kotlin.math.floor(player.y).toInt()
            val centerCol = kotlin.math.floor(player.x + player.width * 0.5f).toInt()
            var hitTileCol = -1
            if (level.getTile(centerCol, headRow).solid) {
                hitTileCol = centerCol
            } else {
                for (c in leftCol..rightCol) {
                    if (level.getTile(c, headRow).solid) {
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
            else -> sfx(SfxType.BLOCK_BUMP)
        }

        // Defeat any enemy standing right on top of the bumped block!
        for (e in enemies) {
            if (e.alive && !e.squished && e.kind != EnemyKind.DIVA_BOSS && e.kind != EnemyKind.SPEAKER_PLANT) {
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
        val targetCam = (player.x - viewportTilesWidth * 0.36f)
            .coerceIn(0f, max(0f, level.width - viewportTilesWidth))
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
                if (level.getTile(col, row).solid) p.vx = -p.vx

                p.y += p.vy * dt
                val footRow = kotlin.math.floor(p.y + 0.86f).toInt()
                val midCol = kotlin.math.floor(p.x + 0.43f).toInt()
                if (level.getTile(midCol, footRow).solid) {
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
            if (abs(e.x - player.x) > 22f) continue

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
                        if (level.getTile(checkCol, bodyRow).solid) {
                            e.vx = -e.vx
                        } else {
                            e.x = nextX
                        }

                        e.y += e.vy * dt
                        val footRow = kotlin.math.floor(e.y + e.height).toInt()
                        val midCol = kotlin.math.floor(e.x + e.width * 0.5f).toInt()
                        if (level.getTile(midCol, footRow).solid) {
                            e.y = footRow - e.height
                            e.vy = 0f
                        }

                        // Moving Beat-Shell knocks out other enemies in its path!
                        if (e.inShell && e.shellMoving) {
                            for (other in enemies) {
                                if (other !== e && other.alive && !other.squished && other.kind != EnemyKind.DIVA_BOSS && !isEnemyHiddenInPipe(other)) {
                                    if (overlaps(e.x, e.y, e.width, e.height, other.x, other.y, other.width, other.height)) {
                                        other.alive = false
                                        addScore(200, other.x, other.y)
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

    private fun handlePlayerEnemyCollision(e: EnemyEntity) {
        if (player.starTimer > 0f && e.kind != EnemyKind.DIVA_BOSS) {
            e.alive = false
            addScore(400, e.x, e.y)
            sfx(SfxType.STOMP)
            spawnSparkleBurst(e.x + 0.4f, e.y + 0.4f, randomRainbowColor())
            return
        }

        val playerBottom = player.y + player.height
        val stomping = player.vy > 0.2f && (playerBottom - e.y) < (e.height * 0.62f) && e.kind != EnemyKind.SPEAKER_PLANT

        if (stomping) {
            val bounceBoost = if (character.perk == CharacterPerk.SUPER_HIGH_JUMP) -13.2f else -10.5f
            player.vy = bounceBoost
            player.stompCombo++
            val pts = when (player.stompCombo) {
                1 -> 100
                2 -> 200
                3 -> 400
                4 -> 800
                else -> 1000
            }

            when (e.kind) {
                EnemyKind.GLITCH_BOT -> {
                    e.squished = true
                    e.squishTimer = 0.35f
                    e.vx = 0f
                    addScore(pts, e.x, e.y)
                    sfx(SfxType.STOMP)
                }
                EnemyKind.BEAT_SHELL -> {
                    if (!e.inShell) {
                        e.inShell = true
                        e.shellMoving = false
                        e.vx = 0f
                        addScore(pts, e.x, e.y)
                        sfx(SfxType.STOMP)
                    } else if (!e.shellMoving) {
                        e.shellMoving = true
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

            // Meiko's Power Stomp Shockwave clears nearby small enemies!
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
            }

            onHaptic?.invoke()
            return
        }

        // Kicking a stationary shell from the side
        if (e.kind == EnemyKind.BEAT_SHELL && e.inShell && !e.shellMoving) {
            e.shellMoving = true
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
                if (level.getTile(wallCol, midRow).solid) {
                    pr.alive = false
                    spawnSparkleBurst(pr.x, pr.y, pr.color)
                    continue
                }

                pr.y += pr.vy * dt
                val footRow = kotlin.math.floor(pr.y + 0.35f).toInt()
                val col = kotlin.math.floor(pr.x + 0.18f).toInt()
                if (level.getTile(col, footRow).solid) {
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
                // Reload current stage fresh
                level = LevelLibrary.buildLevel(levelIndex)
                resetEntitiesForCurrentLevel(PowerState.SMALL)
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
