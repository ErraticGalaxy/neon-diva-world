package com.erraticgalaxy.supermikubros.ui

import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import android.view.Gravity
import android.widget.LinearLayout
import android.widget.ScrollView
import androidx.appcompat.app.AppCompatActivity
import com.erraticgalaxy.supermikubros.data.SettingsManager

enum class MiniGameKind(
    val id: String,
    val title: String,
    val icon: String,
    val subtitle: String,
    val description: String,
    val accentHex: String,
    val buttonStyle: BlockStyle,
    val unitSuffix: String
) {
    RHYTHM_TAP(
        id = "rhythm_tap",
        title = "MIKU RHYTHM TAP",
        icon = "🎵",
        subtitle = "4-Lane Concert Beat Challenge",
        description = "Tap the 4 neon pads on the beat line for PERFECT combos!",
        accentHex = "#39C5BB",
        buttonStyle = BlockStyle.MARIO_BRICK_TEAL,
        unitSuffix = "PTS"
    ),
    LEEK_CATCH(
        id = "leek_catch",
        title = "LEEK CATCH FEVER",
        icon = "🥬",
        subtitle = "60s Stage Drop Catcher",
        description = "Slide across the stage to catch notes & stars — dodge Glitch Bombs!",
        accentHex = "#FF4D8D",
        buttonStyle = BlockStyle.MARIO_BRICK_PINK,
        unitSuffix = "PTS"
    ),
    SHELL_BOWLING(
        id = "shell_bowling",
        title = "SHELL BOWLING",
        icon = "🧱",
        subtitle = "10-Frame Turbo Shell Strike",
        description = "Time your kick to bowl turbo Beat-Shells through Glitch-Bot waves!",
        accentHex = "#FFD54F",
        buttonStyle = BlockStyle.QUESTION_GOLD,
        unitSuffix = "PTS"
    ),
    SKY_HOP(
        id = "sky_hop",
        title = "SKY HOP ENDLESS",
        icon = "⭐",
        subtitle = "Infinite Cloud Climber",
        description = "Bounce endlessly up neon clouds & Beat Blocks — how high can you climb?",
        accentHex = "#A78BFA",
        buttonStyle = BlockStyle.PIPE_EMERALD,
        unitSuffix = "M"
    ),
    PIXEL_DRAW(
        id = "pixel_draw",
        title = "DIVA STUDIO PRO",
        icon = "🎨",
        subtitle = "Coloring, Layers & Live Draw",
        description = "8 pages, 3 Live Drawing lessons, 13 brushes, 4 layers, zoom/pan, HSV color wheel & timelapse replay!",
        accentHex = "#38BDF8",
        buttonStyle = BlockStyle.MARIO_BRICK_TEAL,
        unitSuffix = "ART"
    ),
    CARD_MATCH(
        id = "card_match",
        title = "DIVA CARD MATCH",
        icon = "🃏",
        subtitle = "12-Card Memory Flip",
        description = "Flip cards to pair all 6 Divas with streak multipliers and fast-clear bonuses!",
        accentHex = "#F472B6",
        buttonStyle = BlockStyle.MARIO_BRICK_PINK,
        unitSuffix = "PTS"
    ),
    WHACK_PLANT(
        id = "whack_plant",
        title = "WHACK-A-PLANT",
        icon = "🔨",
        subtitle = "45s Pipe Whack Blitz",
        description = "Tap Speaker Plants & Golden Star Plants popping from pipes — avoid Glitch Bombs!",
        accentHex = "#4ADE80",
        buttonStyle = BlockStyle.PIPE_EMERALD,
        unitSuffix = "PTS"
    ),
    MELODY_MEMORY(
        id = "melody_memory",
        title = "MELODY MEMORY",
        icon = "🎹",
        subtitle = "Vocaloid Simon-Says",
        description = "Watch & listen to the growing synth pattern across 4 neon pads, then repeat it!",
        accentHex = "#FBBF24",
        buttonStyle = BlockStyle.QUESTION_GOLD,
        unitSuffix = "PTS"
    );

    companion object {
        fun fromId(id: String?): MiniGameKind =
            entries.firstOrNull { it.id == id } ?: RHYTHM_TAP
    }
}

/**
 * Nintendo-style Rec Room Mini-Games Arcade Hub featuring 8 playable 16-bit Vocaloid mini-games!
 */
class MiniGamesActivity : AppCompatActivity() {

    private lateinit var settings: SettingsManager
    private lateinit var rootLayout: LinearLayout
    private lateinit var gridContainer: LinearLayout
    private var bannerAdView: com.google.android.gms.ads.AdView? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        settings = SettingsManager(this)
        RetroUi.syncAudioSettings(this)

        rootLayout = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = RetroUi.screenGradientBg()
            setPadding(RetroUi.dp(context, 18f), RetroUi.dp(context, 12f), RetroUi.dp(context, 18f), RetroUi.dp(context, 12f))
        }
        val root = rootLayout

        val header = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply {
                bottomMargin = RetroUi.dp(context, 10f)
            }
        }
        header.addView(
            RetroUi.brickButton(this, "◀ BACK", BlockStyle.CASTLE_STONE, textSizeSp = 11f) { finish() }.apply {
                layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply {
                    marginEnd = RetroUi.dp(context, 14f)
                }
            }
        )
        header.addView(
            RetroUi.retroTitle(this, "🎮 MINI-GAMES ARCADE (8)", 18f, RetroUi.GOLD).apply {
                layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
            }
        )
        header.addView(
            RetroUi.pillBadge(this, "PLAYING AS ${settings.selectedCharacter.shortName}", settings.selectedCharacter.hairColor, 10f)
        )
        root.addView(header)

        val scroll = ScrollView(this).apply {
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f)
        }
        gridContainer = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
        }
        scroll.addView(gridContainer)
        root.addView(scroll)

        com.erraticgalaxy.supermikubros.ads.AdManager.createBannerAdView(this)?.let { adView ->
            bannerAdView = adView
            val bannerWrap = android.widget.FrameLayout(this).apply {
                layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT
                ).apply {
                    topMargin = RetroUi.dp(context, 4f)
                }
            }
            bannerWrap.addView(adView)
            root.addView(bannerWrap)
        }

        setContentView(root)
        RetroUi.applyImmersiveFullscreen(this)
        renderCards()
    }

    override fun onResume() {
        super.onResume()
        RetroUi.applyImmersiveFullscreen(this)
        RetroUi.syncAudioSettings(this)
        try { bannerAdView?.resume() } catch (_: Throwable) {}
        rootLayout.background = RetroUi.screenGradientBg()
        renderCards()
    }

    override fun onPause() {
        try { bannerAdView?.pause() } catch (_: Throwable) {}
        super.onPause()
    }

    override fun onDestroy() {
        try { bannerAdView?.destroy() } catch (_: Throwable) {}
        bannerAdView = null
        super.onDestroy()
    }

    private fun renderCards() {
        gridContainer.removeAllViews()
        val games = MiniGameKind.entries
        for (rowIdx in 0 until games.size step 2) {
            val row = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply {
                    bottomMargin = RetroUi.dp(context, 10f)
                }
            }
            for (c in 0 until 2) {
                val idx = rowIdx + c
                if (idx < games.size) {
                    row.addView(buildGameCard(games[idx], marginEndDp = if (c == 0) 10f else 0f))
                }
            }
            gridContainer.addView(row)
        }
    }

    private fun buildGameCard(game: MiniGameKind, marginEndDp: Float): LinearLayout {
        val accent = Color.parseColor(game.accentHex)
        val best = settings.getMiniGameBest(game.id)

        return LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = RetroUi.panelBackground(context, Color.parseColor("#E8141C3A"), accent)
            setPadding(RetroUi.dp(context, 14f), RetroUi.dp(context, 12f), RetroUi.dp(context, 14f), RetroUi.dp(context, 12f))
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply {
                marginEnd = RetroUi.dp(context, marginEndDp)
            }

            val topRow = LinearLayout(context).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
            }
            topRow.addView(RetroUi.retroTitle(context, "${game.icon} ${game.title}", 13.5f, accent).apply {
                layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
            })
            val badgeLabel = if (game == MiniGameKind.PIXEL_DRAW) "SAVED $best" else "BEST $best ${game.unitSuffix}"
            topRow.addView(RetroUi.pillBadge(context, badgeLabel, RetroUi.GOLD, 9f))
            addView(topRow)

            addView(RetroUi.retroBody(context, game.subtitle, 11f, RetroUi.TEXT_WHITE).apply {
                paint.isFakeBoldText = true
                setPadding(0, RetroUi.dp(context, 4f), 0, RetroUi.dp(context, 2f))
            })
            addView(RetroUi.retroBody(context, game.description, 10f, RetroUi.TEXT_MUTED).apply {
                setPadding(0, 0, 0, RetroUi.dp(context, 10f))
            })
            addView(
                RetroUi.brickButton(context, if (game == MiniGameKind.PIXEL_DRAW) "🎨 OPEN STUDIO" else "▶ PLAY", game.buttonStyle, textSizeSp = 11.5f) {
                    if (game == MiniGameKind.PIXEL_DRAW) {
                        startActivity(Intent(this@MiniGamesActivity, DivaDrawingActivity::class.java))
                    } else {
                        val intent = Intent(this@MiniGamesActivity, MiniGamePlayActivity::class.java).apply {
                            putExtra(MiniGamePlayActivity.EXTRA_GAME_ID, game.id)
                        }
                        startActivity(intent)
                    }
                }
            )
        }
    }
}
