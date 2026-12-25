package com.erraticgalaxy.supermikubros

import android.app.Activity
import android.app.Application
import android.app.KeyguardManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.Bundle
import android.os.PowerManager
import android.view.WindowManager
import com.erraticgalaxy.supermikubros.audio.ChiptuneEngine
import com.erraticgalaxy.supermikubros.ui.CrashActivity
import java.io.PrintWriter
import java.io.StringWriter

class MikuApplication : Application() {

    private var startedActivities = 0

    override fun onCreate() {
        super.onCreate()
        installCrashHandler()
        com.erraticgalaxy.supermikubros.data.ShopManager(this).applyToRuntime()
        com.erraticgalaxy.supermikubros.ads.AdManager.initialize(this)
        com.erraticgalaxy.supermikubros.billing.BillingManager.initialize(this)
        installAudioLifecycleGuards()
    }

    private fun installAudioLifecycleGuards() {
        // 1. Track foreground/background activity transitions across ALL screens
        registerActivityLifecycleCallbacks(object : ActivityLifecycleCallbacks {
            override fun onActivityCreated(activity: Activity, savedInstanceState: Bundle?) {
                if (activity !is CrashActivity) {
                    applyKeepScreenAwake(activity)
                }
            }

            override fun onActivityStarted(activity: Activity) {
                if (activity is CrashActivity) return
                startedActivities++
                syncAudioForegroundState()
            }

            override fun onActivityResumed(activity: Activity) {
                if (activity is CrashActivity) return
                applyKeepScreenAwake(activity)
                syncAudioForegroundState()
            }

            override fun onActivityPaused(activity: Activity) {}

            override fun onActivityStopped(activity: Activity) {
                if (activity is CrashActivity) return
                startedActivities = (startedActivities - 1).coerceAtLeast(0)
                if (startedActivities == 0) {
                    ChiptuneEngine.setAppBackgrounded(true)
                }
            }

            override fun onActivitySaveInstanceState(activity: Activity, outState: Bundle) {}
            override fun onActivityDestroyed(activity: Activity) {}
        })

        // 2. Immediately mute/pause audio the exact instant the screen turns off or locks
        val screenFilter = IntentFilter().apply {
            addAction(Intent.ACTION_SCREEN_OFF)
            addAction(Intent.ACTION_USER_PRESENT)
        }
        val screenReceiver = object : BroadcastReceiver() {
            override fun onReceive(context: Context?, intent: Intent?) {
                when (intent?.action) {
                    Intent.ACTION_SCREEN_OFF -> ChiptuneEngine.setAppBackgrounded(true)
                    Intent.ACTION_USER_PRESENT -> syncAudioForegroundState()
                }
            }
        }
        try {
            androidx.core.content.ContextCompat.registerReceiver(
                this,
                screenReceiver,
                screenFilter,
                androidx.core.content.ContextCompat.RECEIVER_NOT_EXPORTED
            )
        } catch (_: Throwable) {
        }
    }

    private fun applyKeepScreenAwake(activity: Activity) {
        val keep = com.erraticgalaxy.supermikubros.data.SettingsManager(activity).keepScreenAwake
        if (keep) {
            activity.window?.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        } else {
            activity.window?.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        }
    }

    private fun syncAudioForegroundState() {
        val pm = getSystemService(Context.POWER_SERVICE) as? PowerManager
        val km = getSystemService(Context.KEYGUARD_SERVICE) as? KeyguardManager
        val screenOn = pm?.isInteractive ?: true
        val locked = km?.isKeyguardLocked ?: false
        val shouldSilence = startedActivities <= 0 || !screenOn || locked
        ChiptuneEngine.setAppBackgrounded(shouldSilence)
    }

    private fun installCrashHandler() {
        val defaultHandler = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread, throwable ->
            try {
                ChiptuneEngine.setAppBackgrounded(true)
                val sw = StringWriter()
                throwable.printStackTrace(PrintWriter(sw))
                val trace = "Thread: ${thread.name}\n\n${sw}"
                val intent = Intent(this, CrashActivity::class.java).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)
                    putExtra(CrashActivity.EXTRA_TRACE, trace)
                }
                startActivity(intent)
                Thread.sleep(300)
                android.os.Process.killProcess(android.os.Process.myPid())
            } catch (_: Throwable) {
                defaultHandler?.uncaughtException(thread, throwable)
            }
        }
    }
}
