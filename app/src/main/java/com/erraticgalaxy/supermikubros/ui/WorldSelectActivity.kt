package com.erraticgalaxy.supermikubros.ui

import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import android.view.Gravity
import android.widget.LinearLayout
import android.widget.ScrollView
import androidx.appcompat.app.AppCompatActivity
import com.erraticgalaxy.supermikubros.audio.ChiptuneEngine
import com.erraticgalaxy.supermikubros.data.SettingsManager
import com.erraticgalaxy.supermikubros.game.LevelLibrary
import com.erraticgalaxy.supermikubros.graphics.LevelTheme

/**
 * World & Stage Selector for all 4 handcrafted Super Miku Bros. stages.
 */
class WorldSelectActivity : AppCompatActivity() {

    private lateinit var settings: SettingsManager

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        settings = SettingsManager(this)

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(RetroUi.BG_DARK)
            setPadding(RetroUi.dp(context, 18f), RetroUi.dp(context, 14f), RetroUi.dp(context, 18f), RetroUi.dp(context, 14f))
        }

        // Top Bar
        val topBar = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply {
                bottomMargin = RetroUi.dp(context, 14f)
            }
        }
        topBar.addView(RetroUi.retroButton(this, "◀ BACK", RetroUi.TEXT_MUTED, textSizeSp = 12f) { finish() })
        topBar.addView(RetroUi.retroTitle(this, "  🗺 SELECT WORLD  •  PLAYING AS ${settings.selectedCharacter.shortName}", 18f, RetroUi.GOLD).apply {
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
    }

    private fun buildWorldCard(meta: LevelLibrary.LevelMeta, marginEndDp: Float): LinearLayout {
        val accent = when (meta.theme) {
            LevelTheme.MELODY_MEADOW -> Color.parseColor("#39C5BB")
            LevelTheme.NEON_UNDERGROUND -> Color.parseColor("#60A5FA")
            LevelTheme.SKY_SYNTHWAY -> Color.parseColor("#F472B6")
            LevelTheme.DIVA_CASTLE -> Color.parseColor("#EF4444")
        }
        val cleared = settings.isLevelCleared(meta.index)
        val best = settings.getBestScoreForLevel(meta.index)

        return LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = RetroUi.panelBackground(context, Color.parseColor("#161D3A"), accent, 12f, 2f)
            setPadding(RetroUi.dp(context, 16f), RetroUi.dp(context, 14f), RetroUi.dp(context, 16f), RetroUi.dp(context, 14f))
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply {
                marginEnd = RetroUi.dp(context, marginEndDp)
            }

            addView(RetroUi.retroTitle(context, "WORLD ${meta.worldCode}  ${if (cleared) "★ CLEARED" else ""}", 16f, accent))
            addView(RetroUi.retroBody(context, meta.name, 15f, RetroUi.TEXT_WHITE).apply {
                paint.isFakeBoldText = true
                setPadding(0, RetroUi.dp(context, 4f), 0, RetroUi.dp(context, 2f))
            })
            addView(RetroUi.retroBody(context, meta.subtitle, 11f, RetroUi.TEXT_MUTED))
            addView(RetroUi.retroBody(context, "BEST SCORE: ${String.format("%06d", best)}", 11f, RetroUi.GOLD).apply {
                setPadding(0, RetroUi.dp(context, 6f), 0, RetroUi.dp(context, 10f))
            })
            addView(RetroUi.retroButton(context, "▶ PLAY WORLD ${meta.worldCode}", accent, textSizeSp = 12f) {
                val intent = Intent(this@WorldSelectActivity, GameActivity::class.java).apply {
                    putExtra(GameActivity.EXTRA_LEVEL_INDEX, meta.index)
                }
                startActivity(intent)
                finish()
            })
        }
    }

    override fun onResume() {
        super.onResume()
        RetroUi.applyImmersiveFullscreen(this)
        ChiptuneEngine.setPaused(false)
    }
}
