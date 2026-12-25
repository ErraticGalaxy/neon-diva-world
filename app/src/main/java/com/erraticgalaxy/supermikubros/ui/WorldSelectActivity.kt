package com.erraticgalaxy.supermikubros.ui

import android.content.Context
import android.content.Intent
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Shader
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.widget.LinearLayout
import android.widget.ScrollView
import androidx.appcompat.app.AppCompatActivity
import com.erraticgalaxy.supermikubros.audio.ChiptuneEngine
import com.erraticgalaxy.supermikubros.data.SettingsManager
import com.erraticgalaxy.supermikubros.game.LevelLibrary
import com.erraticgalaxy.supermikubros.graphics.LevelTheme

/**
 * Upgraded World Select Screen with live miniature 16-bit scene preview banners for each of the 4 worlds.
 */
class WorldSelectActivity : AppCompatActivity() {

    private lateinit var settings: SettingsManager

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        settings = SettingsManager(this)

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = RetroUi.screenGradientBg()
            setPadding(RetroUi.dp(context, 18f), RetroUi.dp(context, 12f), RetroUi.dp(context, 18f), RetroUi.dp(context, 12f))
        }

        val topBar = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply {
                bottomMargin = RetroUi.dp(context, 12f)
            }
        }
        topBar.addView(RetroUi.retroButton(this, "◀ BACK", RetroUi.TEXT_MUTED, Color.parseColor("#1D2442"), textSizeSp = 12f) { finish() })
        topBar.addView(RetroUi.retroTitle(this, "  🗺 SELECT WORLD  •  DIVA: ${settings.selectedCharacter.shortName}", 18f, RetroUi.GOLD).apply {
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
            gravity = Gravity.CENTER
        })
        root.addView(topBar)

        val scroll = ScrollView(this).apply {
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f)
        }
        val grid = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
        }

        val metas = LevelLibrary.allLevelsMeta
        for (i in metas.indices step 2) {
            val row = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply {
                    bottomMargin = RetroUi.dp(context, 12f)
                }
            }
            row.addView(buildWorldCard(metas[i], marginEndDp = 12f))
            if (i + 1 < metas.size) {
                row.addView(buildWorldCard(metas[i + 1], marginEndDp = 0f))
            }
            grid.addView(row)
        }

        scroll.addView(grid)
        root.addView(scroll)
        setContentView(root)
        RetroUi.applyImmersiveFullscreen(this)
    }

    private fun buildWorldCard(meta: LevelLibrary.LevelMeta, marginEndDp: Float): LinearLayout {
        val accent = when (meta.theme) {
            LevelTheme.MELODY_MEADOW -> Color.parseColor("#39C5BB")
            LevelTheme.NEON_UNDERGROUND -> Color.parseColor("#60A5FA")
            LevelTheme.SKY_SYNTHWAY -> Color.parseColor("#F472B6")
            LevelTheme.DIVA_CASTLE -> Color.parseColor("#EF4444")
            LevelTheme.SAKURA_HARBOR -> Color.parseColor("#FB7185")
            LevelTheme.CYBER_SUBWAY -> Color.parseColor("#A78BFA")
            LevelTheme.STARLIGHT_CONCERT -> Color.parseColor("#38BDF8")
            LevelTheme.ENCORE_FORTRESS -> Color.parseColor("#FBBF24")
        }
        val saveManager = com.erraticgalaxy.supermikubros.data.SaveSlotManager(this)
        val activeSlot = saveManager.loadSlot(saveManager.activeSlotId)
        val cleared = settings.isLevelCleared(meta.index) || (activeSlot.exists && activeSlot.isLevelCleared(meta.index))
        val best = maxOf(settings.getBestScoreForLevel(meta.index), if (activeSlot.exists) activeSlot.getBestScore(meta.index) else 0)
        val starMask = settings.getStarCoinsMask(meta.index) or (if (activeSlot.exists) activeSlot.getStarMask(meta.index) else 0)
        val starDisplay = (0..2).joinToString(" ") { bit ->
            if ((starMask and (1 shl bit)) != 0) "★" else "☆"
        }

        return LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = RetroUi.panelBackground(context, Color.parseColor("#E6161E3D"), accent, 14f, 2.2f)
            setPadding(RetroUi.dp(context, 12f), RetroUi.dp(context, 12f), RetroUi.dp(context, 12f), RetroUi.dp(context, 12f))
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply {
                marginEnd = RetroUi.dp(context, marginEndDp)
            }

            // Miniature Pixel Art Theme Banner
            addView(WorldPreviewBanner(context, meta.theme).apply {
                layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, RetroUi.dp(context, 56f)).apply {
                    bottomMargin = RetroUi.dp(context, 8f)
                }
            })

            val titleRow = LinearLayout(context).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
            }
            titleRow.addView(RetroUi.retroTitle(context, "WORLD ${meta.worldCode}", 15f, accent).apply {
                layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
            })
            titleRow.addView(RetroUi.pillBadge(context, starDisplay, RetroUi.GOLD, 10f).apply {
                layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.WRAP_CONTENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT
                ).apply { marginEnd = RetroUi.dp(context, if (cleared) 5f else 0f) }
            })
            if (cleared) {
                titleRow.addView(RetroUi.pillBadge(context, "CLEARED", Color.parseColor("#4ADE80"), 9f))
            }
            addView(titleRow)

            addView(RetroUi.retroBody(context, meta.name, 14f, RetroUi.TEXT_WHITE).apply {
                paint.isFakeBoldText = true
                setPadding(0, RetroUi.dp(context, 3f), 0, RetroUi.dp(context, 1f))
            })
            addView(RetroUi.retroBody(context, "${meta.subtitle}  •  BEST ${String.format("%06d", best)}", 10f, RetroUi.TEXT_MUTED).apply {
                setPadding(0, 0, 0, RetroUi.dp(context, 8f))
            })
            addView(RetroUi.retroButton(context, "▶ PLAY ${meta.worldCode}", accent, RetroUi.darken(accent, 0.35f), textSizeSp = 12f) {
                val intent = Intent(this@WorldSelectActivity, GameActivity::class.java).apply {
                    putExtra(GameActivity.EXTRA_LEVEL_INDEX, meta.index)
                    if (activeSlot.exists) {
                        putExtra(GameActivity.EXTRA_SAVE_SLOT_ID, activeSlot.slotId)
                    }
                }
                startActivity(intent)
                finish()
            })
        }
    }

    private class WorldPreviewBanner(context: Context, private val theme: LevelTheme) : View(context) {
        private val paint = Paint()

        override fun onDraw(canvas: Canvas) {
            super.onDraw(canvas)
            val w = width.toFloat()
            val h = height.toFloat()
            if (w <= 0f || h <= 0f) return

            val (topC, botC) = when (theme) {
                LevelTheme.MELODY_MEADOW -> Color.parseColor("#1D3E8A") to Color.parseColor("#6CE5F5")
                LevelTheme.NEON_UNDERGROUND -> Color.parseColor("#080B1A") to Color.parseColor("#1E295E")
                LevelTheme.SKY_SYNTHWAY -> Color.parseColor("#3B267D") to Color.parseColor("#FFA5C8")
                LevelTheme.DIVA_CASTLE -> Color.parseColor("#16081D") to Color.parseColor("#4D122E")
                LevelTheme.SAKURA_HARBOR -> Color.parseColor("#5B247A") to Color.parseColor("#FF9A9E")
                LevelTheme.CYBER_SUBWAY -> Color.parseColor("#09061A") to Color.parseColor("#2A1459")
                LevelTheme.STARLIGHT_CONCERT -> Color.parseColor("#060B24") to Color.parseColor("#1E3A8A")
                LevelTheme.ENCORE_FORTRESS -> Color.parseColor("#140621") to Color.parseColor("#4C1D5F")
            }
            paint.shader = LinearGradient(0f, 0f, 0f, h, topC, botC, Shader.TileMode.CLAMP)
            canvas.drawRoundRect(0f, 0f, w, h, 14f, 14f, paint)
            paint.shader = null

            when (theme) {
                LevelTheme.MELODY_MEADOW, LevelTheme.SAKURA_HARBOR -> {
                    paint.color = if (theme == LevelTheme.SAKURA_HARBOR) Color.parseColor("#FFE4EC") else Color.WHITE
                    canvas.drawRect(w * 0.12f, h * 0.18f, w * 0.28f, h * 0.34f, paint)
                    canvas.drawRect(w * 0.58f, h * 0.14f, w * 0.74f, h * 0.28f, paint)
                    paint.color = if (theme == LevelTheme.SAKURA_HARBOR) Color.parseColor("#FF85B3") else Color.parseColor("#2EE6A6")
                    canvas.drawRect(0f, h * 0.76f, w, h, paint)
                    paint.color = if (theme == LevelTheme.SAKURA_HARBOR) Color.parseColor("#EC4899") else Color.parseColor("#1BC49E")
                    canvas.drawRect(w * 0.68f, h * 0.42f, w * 0.80f, h * 0.76f, paint)
                    paint.color = Color.parseColor("#FFD23F")
                    canvas.drawRect(w * 0.26f, h * 0.44f, w * 0.34f, h * 0.60f, paint)
                }
                LevelTheme.NEON_UNDERGROUND, LevelTheme.CYBER_SUBWAY -> {
                    for (i in 0 until 10) {
                        paint.color = if (theme == LevelTheme.CYBER_SUBWAY) {
                            if (i % 2 == 0) Color.argb(140, 255, 213, 79) else Color.argb(140, 167, 139, 250)
                        } else {
                            if (i % 2 == 0) Color.argb(120, 57, 197, 187) else Color.argb(120, 255, 77, 141)
                        }
                        val bh = h * (0.25f + (i % 3) * 0.18f)
                        canvas.drawRect(w * 0.06f + i * w * 0.09f, h - bh, w * 0.11f + i * w * 0.09f, h, paint)
                    }
                    paint.color = if (theme == LevelTheme.CYBER_SUBWAY) Color.parseColor("#FFD54F") else Color.parseColor("#39C5BB")
                    canvas.drawRect(0f, h * 0.82f, w, h, paint)
                }
                LevelTheme.SKY_SYNTHWAY, LevelTheme.STARLIGHT_CONCERT -> {
                    paint.color = if (theme == LevelTheme.STARLIGHT_CONCERT) Color.parseColor("#1E3A8A") else Color.parseColor("#FFE6F2")
                    canvas.drawRect(w * 0.08f, h * 0.66f, w * 0.34f, h * 0.82f, paint)
                    canvas.drawRect(w * 0.44f, h * 0.48f, w * 0.72f, h * 0.64f, paint)
                    paint.color = if (theme == LevelTheme.STARLIGHT_CONCERT) Color.parseColor("#63FFF4") else Color.parseColor("#FF78B4")
                    canvas.drawRect(w * 0.08f, h * 0.66f, w * 0.34f, h * 0.71f, paint)
                    canvas.drawRect(w * 0.44f, h * 0.48f, w * 0.72f, h * 0.53f, paint)
                    paint.color = Color.parseColor("#FFE652")
                    canvas.drawCircle(w * 0.84f, h * 0.30f, h * 0.16f, paint)
                }
                LevelTheme.DIVA_CASTLE, LevelTheme.ENCORE_FORTRESS -> {
                    paint.color = if (theme == LevelTheme.ENCORE_FORTRESS) Color.parseColor("#3B1754") else Color.parseColor("#373B4E")
                    canvas.drawRect(w * 0.05f, h * 0.55f, w * 0.36f, h, paint)
                    canvas.drawRect(w * 0.62f, h * 0.55f, w * 0.95f, h, paint)
                    paint.color = if (theme == LevelTheme.ENCORE_FORTRESS) Color.parseColor("#FFD54F") else Color.parseColor("#FF5C8A")
                    canvas.drawRect(w * 0.36f, h * 0.60f, w * 0.62f, h * 0.70f, paint)
                    paint.color = Color.parseColor("#FF7A2F")
                    canvas.drawRect(0f, h * 0.82f, w, h, paint)
                }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        RetroUi.applyImmersiveFullscreen(this)
        ChiptuneEngine.setPaused(false)
    }
}
