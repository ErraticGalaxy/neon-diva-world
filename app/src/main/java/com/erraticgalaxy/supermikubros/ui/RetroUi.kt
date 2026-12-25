package com.erraticgalaxy.supermikubros.ui

import android.app.Activity
import android.app.AlertDialog
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.LayerDrawable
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
import android.widget.Button
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.TextView
import android.widget.Toast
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

    fun syncAudioSettings(context: Context) {
        val s = SettingsManager(context)
        ChiptuneEngine.musicVolume = s.musicVolume
        ChiptuneEngine.sfxVolume = s.sfxVolume
        ChiptuneEngine.muted = s.muted
    }

    fun screenGradientBg(): GradientDrawable {
        return GradientDrawable(
            GradientDrawable.Orientation.TL_BR,
            intArrayOf(
                Color.parseColor("#0A0D20"),
                Color.parseColor("#131B3E"),
                Color.parseColor("#1B1238")
            )
        )
    }

    fun panelBackground(
        context: Context,
        fillColor: Int = PANEL_BG,
        strokeColor: Int = MIKU_TEAL,
        radiusDp: Float = 12f,
        strokeDp: Float = 2f
    ): GradientDrawable {
        return GradientDrawable(
            GradientDrawable.Orientation.TOP_BOTTOM,
            intArrayOf(lighten(fillColor, 0.08f), darken(fillColor, 0.85f))
        ).apply {
            cornerRadius = dp(context, radiusDp).toFloat()
            setStroke(dp(context, strokeDp), strokeColor)
        }
    }

    /**
     * Glossy 3D Beveled Arcade Button with vertical gradient, bottom pixel shadow lip,
     * glowing accent border, and tactile press bounce.
     */
    fun arcadeButtonBg(
        context: Context,
        accentColor: Int,
        fillTop: Int,
        fillBottom: Int,
        radiusDp: Float = 12f
    ): LayerDrawable {
        val rad = dp(context, radiusDp).toFloat()
        val bevel = dp(context, 4f)

        val shadowLayer = GradientDrawable().apply {
            setColor(darken(accentColor, 0.45f))
            cornerRadius = rad
        }
        val mainLayer = GradientDrawable(
            GradientDrawable.Orientation.TOP_BOTTOM,
            intArrayOf(fillTop, fillBottom)
        ).apply {
            cornerRadius = rad
            setStroke(dp(context, 2f), accentColor)
        }
        val glossLayer = GradientDrawable(
            GradientDrawable.Orientation.TOP_BOTTOM,
            intArrayOf(Color.argb(62, 255, 255, 255), Color.argb(0, 255, 255, 255))
        ).apply {
            cornerRadius = rad
        }

        return LayerDrawable(arrayOf(shadowLayer, mainLayer, glossLayer)).apply {
            setLayerInset(0, 0, bevel, 0, 0)
            setLayerInset(1, 0, 0, 0, bevel)
            setLayerInset(2, dp(context, 3f), dp(context, 2f), dp(context, 3f), dp(context, 16f))
        }
    }

    fun retroButton(
        context: Context,
        label: String,
        accentColor: Int = MIKU_TEAL,
        fillColor: Int = Color.parseColor("#1B254B"),
        textSizeSp: Float = 14f,
        onClick: () -> Unit
    ): Button {
        return Button(context).apply {
            text = label
            setTextColor(TEXT_WHITE)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, textSizeSp)
            typeface = Typeface.MONOSPACE
            paint.isFakeBoldText = true
            isAllCaps = true
            setShadowLayer(3f, 0f, 2f, Color.parseColor("#AA000000"))
            background = arcadeButtonBg(
                context,
                accentColor = accentColor,
                fillTop = lighten(fillColor, 0.14f),
                fillBottom = darken(fillColor, 0.78f),
                radiusDp = 11f
            )
            setPadding(dp(context, 16f), dp(context, 10f), dp(context, 16f), dp(context, 13f))
            stateListAnimator = null
            setOnTouchListener { v, event ->
                when (event.action) {
                    MotionEvent.ACTION_DOWN -> {
                        v.animate().scaleX(0.96f).scaleY(0.96f).setDuration(60).start()
                    }
                    MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                        v.animate().scaleX(1f).scaleY(1f).setDuration(90).start()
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

    fun pillBadge(context: Context, text: String, accentColor: Int, textSizeSp: Float = 10f): TextView {
        return TextView(context).apply {
            this.text = text
            setTextColor(TEXT_WHITE)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, textSizeSp)
            typeface = Typeface.MONOSPACE
            paint.isFakeBoldText = true
            background = GradientDrawable().apply {
                setColor(Color.argb(175, Color.red(darken(accentColor, 0.4f)), Color.green(darken(accentColor, 0.4f)), Color.blue(darken(accentColor, 0.4f))))
                cornerRadius = dp(context, 20f).toFloat()
                setStroke(dp(context, 1.5f), accentColor)
            }
            setPadding(dp(context, 10f), dp(context, 4f), dp(context, 10f), dp(context, 4f))
        }
    }

    /**
     * Segmented neon stat meter (5 glowing pixel blocks) for Character Select.
     */
    fun buildStatBarRow(context: Context, label: String, value: Int, barColor: Int): LinearLayout {
        val row = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply {
                bottomMargin = dp(context, 4f)
            }
        }
        row.addView(retroBody(context, label, 11f, TEXT_MUTED).apply {
            paint.isFakeBoldText = true
            layoutParams = LinearLayout.LayoutParams(dp(context, 46f), LinearLayout.LayoutParams.WRAP_CONTENT)
        })
        for (i in 1..5) {
            val active = i <= value
            val seg = View(context).apply {
                background = GradientDrawable().apply {
                    setColor(if (active) barColor else Color.parseColor("#232B4D"))
                    cornerRadius = dp(context, 3f).toFloat()
                    if (active) setStroke(dp(context, 1f), lighten(barColor, 0.45f))
                }
                layoutParams = LinearLayout.LayoutParams(0, dp(context, 10f), 1f).apply {
                    marginEnd = dp(context, 4f)
                }
            }
            row.addView(seg)
        }
        return row
    }

    fun retroTitle(context: Context, text: String, sizeSp: Float = 22f, color: Int = MIKU_TEAL): TextView {
        return TextView(context).apply {
            this.text = text
            setTextColor(color)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, sizeSp)
            typeface = Typeface.MONOSPACE
            paint.isFakeBoldText = true
            setShadowLayer(6f, 2f, 3f, Color.parseColor("#DD000000"))
        }
    }

    fun retroBody(context: Context, text: String, sizeSp: Float = 13f, color: Int = TEXT_WHITE): TextView {
        return TextView(context).apply {
            this.text = text
            setTextColor(color)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, sizeSp)
            typeface = Typeface.MONOSPACE
        }
    }

    fun showUpdateDialog(activity: Activity, release: ReleaseInfo, currentVersion: String) {
        val mainHandler = Handler(Looper.getMainLooper())
        val container = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(activity, 20f), dp(activity, 16f), dp(activity, 20f), dp(activity, 12f))
            setBackgroundColor(Color.parseColor("#131830"))
        }

        val badge = if (release.isPrerelease) " [PRE-RELEASE]" else ""
        container.addView(retroTitle(activity, "NEW UPDATE AVAILABLE!$badge", 17f, GOLD))
        container.addView(retroBody(activity, "Installed: v$currentVersion  ->  Latest: v${release.versionName}", 13f, MIKU_TEAL).apply {
            setPadding(0, dp(activity, 6f), 0, dp(activity, 8f))
        })

        val notesPreview = release.releaseNotes.take(450)
        container.addView(retroBody(activity, notesPreview, 12f, TEXT_WHITE).apply {
            setPadding(0, 0, 0, dp(activity, 10f))
        })

        val progressText = retroBody(activity, "", 12f, GOLD).apply {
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
                .setMessage("Android requires permission to install updates from Super Miku Bros. Tap Settings, enable 'Allow from this source', then retry.")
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
