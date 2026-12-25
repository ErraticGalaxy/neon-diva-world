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
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

/**
 * Upgraded 16-bit Cyber-Concert Splash Screen.
 * Features twinkling pixel starfield, glowing holographic ring, bouncing Miku & Teto duo,
 * 3D extruded arcade logo, animated spectrum bars, and loading bar.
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

        if (settings.autoCheckUpdates) {
            Thread {
                GitHubUpdater.checkForUpdate(
                    includePrereleases = settings.includePrereleases
                )
            }.start()
        }

        handler.postDelayed({ goToMainMenu() }, 2800L)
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
        @Suppress("DEPRECATION")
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
        private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        private val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
        }
        private val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = RetroUi.fontDisplay(context)
            textAlign = Paint.Align.CENTER
        }
        private val titleStrokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = RetroUi.fontDisplay(context)
            textAlign = Paint.Align.CENTER
            style = Paint.Style.STROKE
            strokeJoin = Paint.Join.ROUND
        }
        private val subPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = RetroUi.fontUiBold(context)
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
            val cx = w * 0.5f

            // Rich cyber-concert night sky gradient
            bgPaint.shader = LinearGradient(
                0f, 0f, w, h,
                intArrayOf(Color.parseColor("#080B1C"), Color.parseColor("#131B45"), Color.parseColor("#2A113E")),
                null,
                Shader.TileMode.CLAMP
            )
            canvas.drawRect(0f, 0f, w, h, bgPaint)
            bgPaint.shader = null

            // Twinkling pixel stars
            for (i in 0 until 28) {
                val sx = ((i * 197 + 43) % 100) / 100f * w
                val sy = ((i * 131 + 29) % 75) / 100f * h
                val twinkle = (0.35f + 0.65f * abs(sin(elapsed * 3.2 + i))).toFloat()
                paint.color = if (i % 3 == 0) Color.parseColor("#63FFF4") else Color.WHITE
                paint.alpha = (twinkle * 210).toInt()
                val sz = if (i % 4 == 0) 6f else 4f
                canvas.drawRect(sx, sy, sx + sz, sy + sz, paint)
            }
            paint.alpha = 255

            // Animated neon equalizer spectrum along bottom
            val barCount = 24
            val barW = w / (barCount * 1.35f)
            val gap = (w - barCount * barW) / (barCount + 1)
            for (i in 0 until barCount) {
                val wave = abs(sin(elapsed * 5.8 + i * 0.48)).toFloat()
                val bh = h * (0.06f + wave * 0.24f)
                val bx = gap + i * (barW + gap)
                paint.color = when (i % 3) {
                    0 -> Color.argb(80, 57, 197, 187)
                    1 -> Color.argb(80, 255, 77, 141)
                    else -> Color.argb(75, 167, 139, 250)
                }
                canvas.drawRect(bx, h - bh, bx + barW, h, paint)
            }

            // Glowing holographic stage rings behind characters
            val ringY = h * 0.34f
            val ringR = min(w, h) * (0.21f + 0.015f * sin(elapsed * 5f))
            strokePaint.strokeWidth = 5f
            strokePaint.color = Color.argb(120, 57, 197, 187)
            canvas.drawCircle(cx, ringY, ringR, strokePaint)
            strokePaint.strokeWidth = 3f
            strokePaint.color = Color.argb(95, 255, 77, 141)
            canvas.drawCircle(cx, ringY, ringR * 1.18f, strokePaint)

            // Featured Diva + Teto/Miku buddy bouncing together!
            val buddy = if (featuredChar == PlayableCharacter.TETO) PlayableCharacter.MIKU else PlayableCharacter.TETO
            val spriteSize = min(w, h) * 0.27f

            // Main hero (center-left)
            val b1 = abs(sin(elapsed * 7.2)).toFloat() * spriteSize * 0.20f
            val p1 = if (b1 > spriteSize * 0.07f) SpritePose.JUMP else SpritePose.WALK1
            val s1 = PixelArtSprites.getCharacterSprite(featuredChar, p1, facingRight = true, firePower = false)
            val x1 = cx - spriteSize * 0.52f
            spriteDst.set(x1 - spriteSize * 0.40f, ringY - spriteSize * 0.50f - b1, x1 + spriteSize * 0.40f, ringY + spriteSize * 0.54f - b1)
            PixelArtSprites.drawScaled(canvas, s1, spriteDst)

            // Co-star buddy (center-right)
            val b2 = abs(sin(elapsed * 7.2 + 1.1)).toFloat() * spriteSize * 0.20f
            val p2 = if (b2 > spriteSize * 0.07f) SpritePose.JUMP else SpritePose.WALK2
            val s2 = PixelArtSprites.getCharacterSprite(buddy, p2, facingRight = false, firePower = false)
            val x2 = cx + spriteSize * 0.52f
            spriteDst.set(x2 - spriteSize * 0.40f, ringY - spriteSize * 0.50f - b2, x2 + spriteSize * 0.40f, ringY + spriteSize * 0.54f - b2)
            PixelArtSprites.drawScaled(canvas, s2, spriteDst)

            // Orbiting musical notes
            subPaint.textSize = min(w, h) * 0.06f
            for (n in 0 until 4) {
                val ang = elapsed * 2.2 + n * (Math.PI * 0.5)
                val nx = cx + (cos(ang) * ringR * 1.32f).toFloat()
                val ny = ringY + (sin(ang) * ringR * 0.72f).toFloat()
                subPaint.color = if (n % 2 == 0) RetroUi.GOLD else RetroUi.MIKU_PINK
                canvas.drawText(if (n % 2 == 0) "♪" else "♫", nx, ny, subPaint)
            }

            // 3D Outlined Bungee Arcade Title Reveal
            val fadeAlpha = ((elapsed / 0.45f).coerceIn(0f, 1f) * 255).toInt()
            val titleY = h * 0.67f
            val tSize = min(w * 0.088f, h * 0.135f)
            titlePaint.textSize = tSize
            titleStrokePaint.textSize = tSize
            titleStrokePaint.strokeWidth = (tSize * 0.16f).coerceAtLeast(6f)

            titleStrokePaint.color = Color.argb(fadeAlpha, 8, 10, 22)
            canvas.drawText("SUPER MIKU GIRLS", cx + 5f, titleY + 6f, titleStrokePaint)
            titlePaint.color = Color.argb(fadeAlpha, 255, 77, 141)
            canvas.drawText("SUPER MIKU GIRLS", cx + 3f, titleY + 3f, titlePaint)
            titleStrokePaint.color = Color.argb(fadeAlpha, 12, 16, 36)
            canvas.drawText("SUPER MIKU GIRLS", cx, titleY, titleStrokePaint)
            titlePaint.shader = LinearGradient(
                0f, titleY - tSize, 0f, titleY,
                Color.parseColor("#D6FFFC"),
                Color.parseColor("#39C5BB"),
                Shader.TileMode.CLAMP
            )
            titlePaint.alpha = fadeAlpha
            canvas.drawText("SUPER MIKU GIRLS", cx, titleY, titlePaint)
            titlePaint.shader = null
            titlePaint.alpha = 255

            subPaint.textSize = min(w, h) * 0.040f
            subPaint.color = Color.argb(fadeAlpha, 255, 213, 79)
            canvas.drawText("★ VOCALOID 16-BIT PLATFORMER • v${BuildConfig.VERSION_NAME} ★", cx, h * 0.76f, subPaint)

            // Sleek neon loading bar
            val barTotalW = w * 0.36f
            val barH = 12f
            val barLeft = cx - barTotalW * 0.5f
            val barTop = h * 0.83f
            paint.color = Color.parseColor("#1D254A")
            canvas.drawRoundRect(barLeft, barTop, barLeft + barTotalW, barTop + barH, 6f, 6f, paint)
            val progress = (elapsed / 2.6f).coerceIn(0f, 1f)
            paint.shader = LinearGradient(barLeft, 0f, barLeft + barTotalW, 0f, RetroUi.MIKU_TEAL, RetroUi.MIKU_PINK, Shader.TileMode.CLAMP)
            canvas.drawRoundRect(barLeft, barTop, barLeft + barTotalW * progress, barTop + barH, 6f, 6f, paint)
            paint.shader = null

            subPaint.textSize = min(w, h) * 0.028f
            subPaint.color = Color.argb((fadeAlpha * 0.72f).toInt(), 203, 213, 225)
            canvas.drawText("TAP ANYWHERE TO START", cx, h * 0.93f, subPaint)

            postInvalidateOnAnimation()
        }
    }
}
