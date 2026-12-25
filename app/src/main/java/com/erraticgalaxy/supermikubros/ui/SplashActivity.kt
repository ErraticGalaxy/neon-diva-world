package com.erraticgalaxy.supermikubros.ui

import android.content.Context
import android.content.Intent
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.MotionEvent
import android.view.View
import androidx.appcompat.app.AppCompatActivity
import com.erraticgalaxy.supermikubros.BuildConfig
import com.erraticgalaxy.supermikubros.audio.ChiptuneEngine
import com.erraticgalaxy.supermikubros.audio.MusicTrack
import com.erraticgalaxy.supermikubros.data.SettingsManager
import com.erraticgalaxy.supermikubros.graphics.PixelArtSprites
import com.erraticgalaxy.supermikubros.graphics.SpritePose
import com.erraticgalaxy.supermikubros.model.PlayableCharacter
import com.erraticgalaxy.supermikubros.updater.GitHubUpdater
import kotlin.math.abs
import kotlin.math.min
import kotlin.math.sin

/**
 * Animated 16-bit retro Splash Screen.
 * Plays the chiptune startup chime, animates pixel Miku & equalizer bars,
 * and silently checks GitHub Releases in the background when enabled in Settings.
 */
class SplashActivity : AppCompatActivity() {

    private val handler = Handler(Looper.getMainLooper())
    private var navigated = false
    private lateinit var splashView: SplashCanvasView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        RetroUi.syncAudioSettings(this)

        val settings = SettingsManager(this)
        splashView = SplashCanvasView(this, settings.selectedCharacter) {
            goToMainMenu()
        }
        setContentView(splashView)
        RetroUi.applyImmersiveFullscreen(this)

        ChiptuneEngine.start()
        ChiptuneEngine.playMusic(MusicTrack.SPLASH, forceRestart = true)

        // Silent background GitHub Releases auto-update check
        if (settings.autoCheckUpdates) {
            Thread {
                GitHubUpdater.checkForUpdate(
                    owner = settings.githubOwner,
                    repo = settings.githubRepo,
                    currentVersion = BuildConfig.VERSION_NAME,
                    includePrereleases = settings.includePrereleases,
                    authToken = settings.githubToken
                )
            }.start()
        }

        // Proceed automatically to Start Screen after splash animation
        handler.postDelayed({ goToMainMenu() }, 2700L)
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus) RetroUi.applyImmersiveFullscreen(this)
    }

    private fun goToMainMenu() {
        if (navigated) return
        navigated = true
        handler.removeCallbacksAndMessages(null)
        startActivity(Intent(this, MainMenuActivity::class.java))
        overridePendingTransition(android.R.anim.fade_in, android.R.anim.fade_out)
        finish()
    }

    override fun onDestroy() {
        handler.removeCallbacksAndMessages(null)
        super.onDestroy()
    }

    private class SplashCanvasView(
        context: Context,
        private val featuredChar: PlayableCharacter,
        private val onSkip: () -> Unit
    ) : View(context) {

        private val startMs = System.currentTimeMillis()
        private val bgPaint = Paint()
        private val barPaint = Paint(Paint.ANTI_ALIAS_FLAG)
        private val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = Typeface.MONOSPACE
            isFakeBoldText = true
            textAlign = Paint.Align.CENTER
        }
        private val subPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = Typeface.MONOSPACE
            textAlign = Paint.Align.CENTER
        }
        private val spriteDst = RectF()

        override fun onTouchEvent(event: MotionEvent): Boolean {
            if (event.action == MotionEvent.ACTION_DOWN) {
                onSkip()
                return true
            }
            return super.onTouchEvent(event)
        }

        override fun onDraw(canvas: Canvas) {
            super.onDraw(canvas)
            val w = width.toFloat()
            val h = height.toFloat()
            if (w <= 0f || h <= 0f) return

            val elapsed = (System.currentTimeMillis() - startMs) / 1000f

            // Deep synth-night gradient backdrop
            bgPaint.shader = LinearGradient(
                0f, 0f, 0f, h,
                Color.parseColor("#0A0D1E"),
                Color.parseColor("#18224A"),
                Shader.TileMode.CLAMP
            )
            canvas.drawRect(0f, 0f, w, h, bgPaint)
            bgPaint.shader = null

            // Animated 16-bit audio equalizer bars behind logo
            val barCount = 18
            val barW = w / (barCount * 1.4f)
            val gap = (w - barCount * barW) / (barCount + 1)
            for (i in 0 until barCount) {
                val wave = abs(sin(elapsed * 5.2 + i * 0.55)).toFloat()
                val bh = h * (0.08f + wave * 0.26f)
                val bx = gap + i * (barW + gap)
                barPaint.color = if (i % 2 == 0) Color.argb(65, 57, 197, 187) else Color.argb(65, 255, 77, 141)
                canvas.drawRect(bx, h - bh, bx + barW, h, barPaint)
            }

            // Bouncing featured character sprite (Miku or currently chosen Vocaloid!)
            val spriteSize = min(w, h) * 0.30f
            val bounce = abs(sin(elapsed * 7.0)).toFloat() * spriteSize * 0.18f
            val pose = if (bounce > spriteSize * 0.06f) SpritePose.JUMP else SpritePose.WALK1
            val sprite = PixelArtSprites.getCharacterSprite(featuredChar, pose, facingRight = true, firePower = false)
            val cx = w * 0.5f
            val cy = h * 0.34f - bounce
            spriteDst.set(cx - spriteSize * 0.42f, cy - spriteSize * 0.55f, cx + spriteSize * 0.42f, cy + spriteSize * 0.55f)
            PixelArtSprites.drawScaled(canvas, sprite, spriteDst)

            // Retro 16-bit Title Reveal
            val fadeAlpha = ((elapsed / 0.55f).coerceIn(0f, 1f) * 255).toInt()
            titlePaint.textSize = min(w, h) * 0.115f
            titlePaint.color = Color.argb(fadeAlpha, 0, 0, 0)
            canvas.drawText("SUPER MIKU BROS.", cx + 5f, h * 0.65f + 5f, titlePaint)
            titlePaint.color = Color.argb(fadeAlpha, 57, 197, 187)
            canvas.drawText("SUPER MIKU BROS.", cx, h * 0.65f, titlePaint)

            subPaint.textSize = min(w, h) * 0.044f
            subPaint.color = Color.argb(fadeAlpha, 255, 213, 79)
            canvas.drawText("★ 16-BIT SYNTH PLATFORMER • v${BuildConfig.VERSION_NAME} ★", cx, h * 0.75f, subPaint)

            subPaint.textSize = min(w, h) * 0.032f
            subPaint.color = Color.argb((fadeAlpha * 0.75f).toInt(), 200, 220, 240)
            canvas.drawText("TAP ANYWHERE TO SKIP", cx, h * 0.88f, subPaint)

            postInvalidateOnAnimation()
        }
    }
}
