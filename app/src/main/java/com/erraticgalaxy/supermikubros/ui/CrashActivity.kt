package com.erraticgalaxy.supermikubros.ui

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.Typeface
import android.os.Bundle
import android.widget.Button
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity

class CrashActivity : AppCompatActivity() {

    companion object {
        const val EXTRA_TRACE = "extra_crash_trace"
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val trace = intent.getStringExtra(EXTRA_TRACE) ?: "Unknown error"

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(Color.parseColor("#0D1021"))
            setPadding(36, 36, 36, 36)
        }

        val title = TextView(this).apply {
            text = "Super Miku Girls (Pre-Alpha) — Crash Report"
            setTextColor(Color.parseColor("#FF4D8D"))
            textSize = 18f
            typeface = Typeface.MONOSPACE
            paint.isFakeBoldText = true
        }
        root.addView(title)

        val btnRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            setPadding(0, 16, 0, 16)
        }
        btnRow.addView(Button(this).apply {
            text = "Copy Crash Log"
            setOnClickListener {
                val cm = getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                cm.setPrimaryClip(ClipData.newPlainText("SuperMikuGirlsCrash", trace))
                Toast.makeText(this@CrashActivity, "Crash log copied!", Toast.LENGTH_SHORT).show()
            }
        })
        btnRow.addView(Button(this).apply {
            text = "Restart App"
            setOnClickListener {
                startActivity(Intent(this@CrashActivity, SplashActivity::class.java).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)
                })
                finish()
            }
        })
        root.addView(btnRow)

        val scroll = ScrollView(this).apply {
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f)
        }
        val body = TextView(this).apply {
            text = trace
            setTextColor(Color.parseColor("#E2E8F0"))
            textSize = 11f
            typeface = Typeface.MONOSPACE
            setTextIsSelectable(true)
        }
        scroll.addView(body)
        root.addView(scroll)
        setContentView(root)
    }
}
