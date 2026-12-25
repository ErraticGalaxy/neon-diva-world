package com.erraticgalaxy.supermikubros.ui

import android.app.Activity
import android.app.AlertDialog
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.net.Uri
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.util.TypedValue
import android.view.Gravity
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

    val BG_DARK = Color.parseColor("#0D1021")
    val PANEL_BG = Color.parseColor("#E6161C36")
    val MIKU_TEAL = Color.parseColor("#39C5BB")
    val MIKU_PINK = Color.parseColor("#FF4D8D")
    val GOLD = Color.parseColor("#FFD54F")
    val TEXT_WHITE = Color.parseColor("#F8FAFC")
    val TEXT_MUTED = Color.parseColor("#94A3B8")

    fun dp(context: Context, value: Float): Int =
        TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, value, context.resources.displayMetrics).toInt()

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

    fun panelBackground(
        context: Context,
        fillColor: Int = PANEL_BG,
        strokeColor: Int = MIKU_TEAL,
        radiusDp: Float = 10f,
        strokeDp: Float = 2f
    ): GradientDrawable {
        return GradientDrawable().apply {
            setColor(fillColor)
            cornerRadius = dp(context, radiusDp).toFloat()
            setStroke(dp(context, strokeDp), strokeColor)
        }
    }

    fun retroButton(
        context: Context,
        label: String,
        accentColor: Int = MIKU_TEAL,
        fillColor: Int = Color.parseColor("#182142"),
        textSizeSp: Float = 15f,
        onClick: () -> Unit
    ): Button {
        return Button(context).apply {
            text = label
            setTextColor(TEXT_WHITE)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, textSizeSp)
            typeface = Typeface.MONOSPACE
            isAllCaps = true
            background = panelBackground(context, fillColor, accentColor, radiusDp = 8f, strokeDp = 2f)
            setPadding(dp(context, 16f), dp(context, 10f), dp(context, 16f), dp(context, 10f))
            setOnClickListener {
                ChiptuneEngine.playSfx(SfxType.MENU_CONFIRM)
                onClick()
            }
        }
    }

    fun retroTitle(context: Context, text: String, sizeSp: Float = 22f, color: Int = MIKU_TEAL): TextView {
        return TextView(context).apply {
            this.text = text
            setTextColor(color)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, sizeSp)
            typeface = Typeface.MONOSPACE
            paint.isFakeBoldText = true
            setShadowLayer(4f, 2f, 2f, Color.BLACK)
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

    /**
     * Shows a retro-styled GitHub Release update dialog, downloads the APK with live progress,
     * and launches Android's PackageInstaller via FileProvider.
     */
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
        val settings = SettingsManager(activity)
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
                        authToken = settings.githubToken,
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
