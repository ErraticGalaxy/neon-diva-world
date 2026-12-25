package com.erraticgalaxy.supermikubros.ui

import android.app.Activity
import android.app.AlertDialog
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.Drawable
import android.graphics.drawable.GradientDrawable
import android.net.Uri
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.util.TypedValue
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.WindowInsets
import android.view.WindowInsetsController
import android.view.WindowManager
import android.widget.Button
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.TextView
import android.widget.Toast
import androidx.core.content.res.ResourcesCompat
import com.erraticgalaxy.supermikubros.R
import com.erraticgalaxy.supermikubros.audio.ChiptuneEngine
import com.erraticgalaxy.supermikubros.audio.SfxType
import com.erraticgalaxy.supermikubros.data.SettingsManager
import com.erraticgalaxy.supermikubros.updater.GitHubUpdater
import com.erraticgalaxy.supermikubros.updater.ReleaseInfo
import java.io.File
import java.util.concurrent.atomic.AtomicBoolean

object RetroUi {

    val BG_DARK = Color.parseColor("#0A0D1E")
    val PANEL_BG = Color.parseColor("#E8141B36")
    val MIKU_TEAL = Color.parseColor("#39C5BB")
    val MIKU_CYAN = Color.parseColor("#63FFF4")
    val MIKU_PINK = Color.parseColor("#FF4D8D")
    val GOLD = Color.parseColor("#FFD54F")
    val VIOLET = Color.parseColor("#A78BFA")
    val TEXT_WHITE = Color.parseColor("#F8FAFC")
    val TEXT_MUTED = Color.parseColor("#94A3B8")

    private var cachedBungee: Typeface? = null
    private var cachedPressStart: Typeface? = null
    private var cachedSilkBold: Typeface? = null
    private var cachedSilkRegular: Typeface? = null

    fun fontDisplay(context: Context): Typeface {
        return cachedBungee ?: run {
            try {
                ResourcesCompat.getFont(context, R.font.bungee_regular)
            } catch (_: Throwable) {
                null
            } ?: Typeface.DEFAULT_BOLD
        }.also { cachedBungee = it }
    }

    fun fontPixelArcade(context: Context): Typeface {
        return cachedPressStart ?: run {
            try {
                ResourcesCompat.getFont(context, R.font.press_start_2p)
            } catch (_: Throwable) {
                null
            } ?: Typeface.MONOSPACE
        }.also { cachedPressStart = it }
    }

    fun fontUiBold(context: Context): Typeface {
        return cachedSilkBold ?: run {
            try {
                ResourcesCompat.getFont(context, R.font.silkscreen_bold)
            } catch (_: Throwable) {
                null
            } ?: Typeface.MONOSPACE
        }.also { cachedSilkBold = it }
    }

    fun fontUiRegular(context: Context): Typeface {
        return cachedSilkRegular ?: run {
            try {
                ResourcesCompat.getFont(context, R.font.silkscreen_regular)
            } catch (_: Throwable) {
                null
            } ?: Typeface.MONOSPACE
        }.also { cachedSilkRegular = it }
    }

    fun dp(context: Context, value: Float): Int =
        TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, value, context.resources.displayMetrics).toInt()

    fun darken(color: Int, factor: Float = 0.65f): Int {
        return Color.argb(
            Color.alpha(color),
            (Color.red(color) * factor).toInt().coerceIn(0, 255),
            (Color.green(color) * factor).toInt().coerceIn(0, 255),
            (Color.blue(color) * factor).toInt().coerceIn(0, 255)
        )
    }

    fun lighten(color: Int, ratio: Float = 0.28f): Int {
        val inv = 1f - ratio
        return Color.argb(
            Color.alpha(color),
            (Color.red(color) * inv + 255 * ratio).toInt().coerceIn(0, 255),
            (Color.green(color) * inv + 255 * ratio).toInt().coerceIn(0, 255),
            (Color.blue(color) * inv + 255 * ratio).toInt().coerceIn(0, 255)
        )
    }

    fun applyImmersiveFullscreen(activity: Activity) {
        try {
            val window = activity.window ?: return
            window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
            androidx.core.view.WindowCompat.setDecorFitsSystemWindows(window, false)
            window.decorView.post {
                try {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                        window.insetsController?.let { controller ->
                            controller.hide(WindowInsets.Type.statusBars() or WindowInsets.Type.navigationBars())
                            controller.systemBarsBehavior =
                                WindowInsetsController.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
                        }
                    } else {
                        @Suppress("DEPRECATION")
                        window.decorView.systemUiVisibility = (
                            View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY
                                or View.SYSTEM_UI_FLAG_FULLSCREEN
                                or View.SYSTEM_UI_FLAG_HIDE_NAVIGATION
                                or View.SYSTEM_UI_FLAG_LAYOUT_STABLE
                                or View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN
                                or View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION
                            )
                    }
                } catch (_: Throwable) {
                }
            }
        } catch (_: Throwable) {
        }
    }

    @Volatile
    var theme: UiTheme = UiTheme.CLASSIC

    fun syncAudioSettings(context: Context) {
        val s = SettingsManager(context)
        ChiptuneEngine.musicVolume = if (s.musicMuted) 0f else s.musicVolume
        ChiptuneEngine.sfxVolume = if (s.sfxMuted) 0f else s.sfxVolume
        ChiptuneEngine.muted = s.muted
        com.erraticgalaxy.supermikubros.data.ShopManager(context).applyToRuntime()
    }

    fun screenGradientBg(): GradientDrawable {
        return GradientDrawable(
            GradientDrawable.Orientation.TL_BR,
            theme.gradientColors
        )
    }

    fun menuScrimBg(): GradientDrawable {
        return GradientDrawable(
            GradientDrawable.Orientation.TOP_BOTTOM,
            theme.scrimColors
        )
    }

    fun panelBackground(
        context: Context,
        fillColor: Int = PANEL_BG,
        strokeColor: Int = MIKU_TEAL,
        radiusDp: Float = 12f,
        strokeDp: Float = 2f
    ): Drawable {
        val effectiveFill = if (fillColor == PANEL_BG || fillColor == Color.parseColor("#E8131B3A") || fillColor == Color.parseColor("#E8141C3A")) {
            theme.panelFill
        } else {
            fillColor
        }
        return BoltedPlaqueDrawable(
            accentColor = strokeColor,
            fillTop = lighten(effectiveFill, 0.08f),
            fillBottom = darken(effectiveFill, 0.80f),
            density = context.resources.displayMetrics.density
        )
    }

    /**
     * Fancy 16-bit Mario-Brick / ?-Block styled button with custom pixel font and block-bump tactile animation!
     */
    fun brickButton(
        context: Context,
        label: String,
        style: BlockStyle,
        textSizeSp: Float = 13f,
        onClick: () -> Unit
    ): Button {
        val textCol = if (style == BlockStyle.QUESTION_GOLD) Color.parseColor("#241200") else TEXT_WHITE
        val shadowCol = if (style == BlockStyle.QUESTION_GOLD) Color.parseColor("#AAFFF9C4") else Color.parseColor("#DD000000")
        return Button(context).apply {
            text = label
            setTextColor(textCol)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, textSizeSp)
            typeface = fontUiBold(context)
            isAllCaps = true
            gravity = android.view.Gravity.CENTER
            includeFontPadding = false
            minHeight = 0
            minimumHeight = 0
            setShadowLayer(3f, 0f, 2f, shadowCol)
            background = PixelBlockDrawable(style, context.resources.displayMetrics.density)
            setPadding(dp(context, 12f), dp(context, 10f), dp(context, 12f), dp(context, 13f))
            stateListAnimator = null
            setOnTouchListener { v, event ->
                when (event.action) {
                    MotionEvent.ACTION_DOWN -> {
                        v.animate().scaleX(0.95f).scaleY(0.93f).translationY(dp(context, 2f).toFloat()).setDuration(55).start()
                    }
                    MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                        v.animate().scaleX(1f).scaleY(1f).translationY(0f).setDuration(90).start()
                    }
                }
                false
            }
            setOnClickListener {
                ChiptuneEngine.playSfx(SfxType.MENU_CONFIRM)
                onClick()
            }
        }
    }

    /**
     * Maps accent colors to matching 16-bit Mario brick / ?-block styles so every button across all screens looks cohesive!
     */
    fun retroButton(
        context: Context,
        label: String,
        accentColor: Int = MIKU_TEAL,
        fillColor: Int = Color.parseColor("#1B254B"),
        textSizeSp: Float = 13f,
        onClick: () -> Unit
    ): Button {
        val style = when (accentColor) {
            GOLD -> BlockStyle.QUESTION_GOLD
            MIKU_PINK -> BlockStyle.MARIO_BRICK_PINK
            MIKU_TEAL, MIKU_CYAN -> BlockStyle.MARIO_BRICK_TEAL
            Color.parseColor("#4ADE80") -> BlockStyle.PIPE_EMERALD
            Color.parseColor("#EF4444") -> BlockStyle.DANGER_CRIMSON
            VIOLET -> BlockStyle.CASTLE_STONE
            else -> BlockStyle.CASTLE_STONE
        }
        return brickButton(context, label, style, textSizeSp, onClick)
    }

    fun pillBadge(context: Context, text: String, accentColor: Int, textSizeSp: Float = 10f): TextView {
        return TextView(context).apply {
            this.text = text
            setTextColor(TEXT_WHITE)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, textSizeSp)
            typeface = fontUiBold(context)
            background = GradientDrawable().apply {
                setColor(Color.argb(195, Color.red(darken(accentColor, 0.38f)), Color.green(darken(accentColor, 0.38f)), Color.blue(darken(accentColor, 0.38f))))
                cornerRadius = dp(context, 18f).toFloat()
                setStroke(dp(context, 1.8f), accentColor)
            }
            setPadding(dp(context, 10f), dp(context, 4f), dp(context, 10f), dp(context, 4f))
        }
    }

    fun buildStatBarRow(context: Context, label: String, value: Int, barColor: Int): LinearLayout {
        val row = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply {
                bottomMargin = dp(context, 4f)
            }
        }
        row.addView(retroBody(context, label, 10f, TEXT_MUTED).apply {
            typeface = fontUiBold(context)
            layoutParams = LinearLayout.LayoutParams(dp(context, 48f), LinearLayout.LayoutParams.WRAP_CONTENT)
        })
        for (i in 1..5) {
            val active = i <= value
            val seg = View(context).apply {
                background = GradientDrawable().apply {
                    setColor(if (active) barColor else Color.parseColor("#1D2445"))
                    cornerRadius = dp(context, 3f).toFloat()
                    setStroke(dp(context, 1.2f), if (active) lighten(barColor, 0.48f) else Color.parseColor("#2E3866"))
                }
                layoutParams = LinearLayout.LayoutParams(0, dp(context, 11f), 1f).apply {
                    marginEnd = dp(context, 4f)
                }
            }
            row.addView(seg)
        }
        return row
    }

    fun retroTitle(context: Context, text: String, sizeSp: Float = 20f, color: Int = MIKU_TEAL): TextView {
        return TextView(context).apply {
            this.text = text
            setTextColor(color)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, sizeSp)
            typeface = fontDisplay(context)
            setShadowLayer(6f, 2f, 3f, Color.parseColor("#EE000000"))
        }
    }

    fun retroBody(context: Context, text: String, sizeSp: Float = 12f, color: Int = TEXT_WHITE): TextView {
        return TextView(context).apply {
            this.text = text
            setTextColor(color)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, sizeSp)
            typeface = fontUiRegular(context)
        }
    }

    fun showUpdateDialog(activity: Activity, release: ReleaseInfo, currentVersion: String) {
        val mainHandler = Handler(Looper.getMainLooper())
        val container = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(activity, 20f), dp(activity, 18f), dp(activity, 20f), dp(activity, 14f))
            background = panelBackground(activity, Color.parseColor("#F5141B38"), GOLD)
        }

        val badge = if (release.isPrerelease) " [PRE-RELEASE]" else ""
        container.addView(retroTitle(activity, "NEW UPDATE!$badge", 17f, GOLD))
        container.addView(retroBody(activity, "v$currentVersion  ->  v${release.versionName}", 12f, MIKU_CYAN).apply {
            setPadding(0, dp(activity, 6f), 0, dp(activity, 8f))
        })

        val notesPreview = release.releaseNotes.take(450)
        container.addView(retroBody(activity, notesPreview, 11f, TEXT_WHITE).apply {
            setPadding(0, 0, 0, dp(activity, 10f))
        })

        val progressText = retroBody(activity, "", 11f, GOLD).apply {
            visibility = View.GONE
        }
        val progressBar = ProgressBar(activity, null, android.R.attr.progressBarStyleHorizontal).apply {
            max = 100
            progress = 0
            visibility = View.GONE
        }
        container.addView(progressText)
        container.addView(progressBar)

        val cancelled = AtomicBoolean(false)
        val dialog = AlertDialog.Builder(activity)
            .setView(container)
            .setCancelable(true)
            .setNegativeButton("Later") { _, _ -> cancelled.set(true) }
            .setPositiveButton(if (release.apkDownloadUrl != null) "Download & Install" else "Open GitHub", null)
            .create()

        dialog.setOnShowListener {
            val positiveBtn = dialog.getButton(AlertDialog.BUTTON_POSITIVE)
            positiveBtn.setOnClickListener {
                if (release.apkDownloadUrl == null) {
                    if (release.htmlUrl.isNotBlank()) {
                        activity.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(release.htmlUrl)))
                    }
                    dialog.dismiss()
                    return@setOnClickListener
                }

                positiveBtn.isEnabled = false
                progressBar.visibility = View.VISIBLE
                progressText.visibility = View.VISIBLE
                progressText.text = "Downloading ${release.apkFileName ?: "update.apk"}..."

                Thread {
                    val result = GitHubUpdater.downloadApk(
                        context = activity,
                        release = release,
                        isCancelled = { cancelled.get() },
                        onProgress = { dl, total, pct ->
                            mainHandler.post {
                                if (pct >= 0) {
                                    progressBar.isIndeterminate = false
                                    progressBar.progress = pct
                                    val mbDl = String.format("%.1f", dl / (1024f * 1024f))
                                    val mbTot = String.format("%.1f", total / (1024f * 1024f))
                                    progressText.text = "Downloading... $pct% ($mbDl / $mbTot MB)"
                                } else {
                                    progressBar.isIndeterminate = true
                                    progressText.text = "Downloading... ${dl / 1024} KB"
                                }
                            }
                        }
                    )

                    mainHandler.post {
                        if (cancelled.get()) return@post
                        result.onSuccess { apkFile ->
                            dialog.dismiss()
                            launchApkInstall(activity, apkFile)
                        }.onFailure { err ->
                            positiveBtn.isEnabled = true
                            progressBar.visibility = View.GONE
                            progressText.text = "Error: ${err.message}"
                        }
                    }
                }.start()
            }
        }
        dialog.show()
    }

    private fun launchApkInstall(activity: Activity, apkFile: File) {
        if (!GitHubUpdater.canInstallPackages(activity)) {
            AlertDialog.Builder(activity)
                .setTitle("Allow App Installs")
                .setMessage("Android requires permission to install updates from Neon Diva World. Tap Settings, enable 'Allow from this source', then retry.")
                .setPositiveButton("Open Settings") { _, _ ->
                    try {
                        activity.startActivity(GitHubUpdater.buildInstallPermissionIntent(activity))
                    } catch (_: Throwable) {
                        Toast.makeText(activity, "Enable unknown app installs in system Settings.", Toast.LENGTH_LONG).show()
                    }
                }
                .setNegativeButton("Cancel", null)
                .show()
            return
        }

        try {
            activity.startActivity(GitHubUpdater.buildInstallApkIntent(activity, apkFile))
        } catch (e: Exception) {
            Toast.makeText(activity, "Could not launch APK installer: ${e.message}", Toast.LENGTH_LONG).show()
        }
    }
}
