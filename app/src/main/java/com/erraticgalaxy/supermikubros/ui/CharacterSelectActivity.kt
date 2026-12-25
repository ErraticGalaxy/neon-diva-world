package com.erraticgalaxy.supermikubros.ui

import android.content.Intent
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.Gravity
import android.view.View
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import com.erraticgalaxy.supermikubros.audio.ChiptuneEngine
import com.erraticgalaxy.supermikubros.audio.SfxType
import com.erraticgalaxy.supermikubros.data.SettingsManager
import com.erraticgalaxy.supermikubros.graphics.PixelArtSprites
import com.erraticgalaxy.supermikubros.graphics.SpritePose
import com.erraticgalaxy.supermikubros.model.PlayableCharacter

/**
 * Upgraded Diva Character Select Screen featuring all 8 female characters
 * with segmented neon stat bars, color-accented roster cards, and animated stage preview.
 */
class CharacterSelectActivity : AppCompatActivity() {

    private lateinit var settings: SettingsManager
    private var focusedChar: PlayableCharacter = PlayableCharacter.MIKU

    private lateinit var detailPanel: LinearLayout
    private lateinit var previewStageBox: LinearLayout
    private lateinit var previewImg: ImageView
    private lateinit var detailName: TextView
    private lateinit var detailTitle: TextView
    private lateinit var statBarsBox: LinearLayout
    private lateinit var detailAbilityBadge: TextView
    private lateinit var detailAbilityDesc: TextView
    private lateinit var detailProj: TextView
    private val cardViews = mutableMapOf<PlayableCharacter, LinearLayout>()

    private lateinit var rootLayout: LinearLayout
    private val handler = Handler(Looper.getMainLooper())
    private var animTick = 0
    private val animRunnable = object : Runnable {
        override fun run() {
            if (isFinishing || isDestroyed) return
            animTick++
            val pose = when (animTick % 4) {
                0 -> SpritePose.IDLE
                1 -> SpritePose.WALK1
                2 -> SpritePose.WALK2
                else -> SpritePose.JUMP
            }
            val bmp = PixelArtSprites.getCrispUiCharacterBitmap(focusedChar, pose, facingRight = true, firePower = (animTick % 8) >= 6)
            previewImg.setImageDrawable(
                android.graphics.drawable.BitmapDrawable(resources, bmp).apply {
                    paint.isFilterBitmap = false
                    paint.isAntiAlias = false
                }
            )
            handler.postDelayed(this, 240L)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        settings = SettingsManager(this)
        RetroUi.syncAudioSettings(this)
        focusedChar = settings.selectedCharacter

        rootLayout = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = RetroUi.screenGradientBg()
            setPadding(RetroUi.dp(context, 16f), RetroUi.dp(context, 10f), RetroUi.dp(context, 16f), RetroUi.dp(context, 10f))
        }
        val root = rootLayout

        // Top Arcade Header Bar
        val topBar = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply {
                bottomMargin = RetroUi.dp(context, 10f)
            }
        }
        topBar.addView(RetroUi.retroButton(this, "◀ BACK", RetroUi.TEXT_MUTED, Color.parseColor("#1D2442"), textSizeSp = 12f) {
            finish()
        })
        topBar.addView(RetroUi.retroTitle(this, "  ★ SELECT YOUR DIVA (8 CHARACTERS) ★", 18f, RetroUi.MIKU_CYAN).apply {
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
            gravity = Gravity.CENTER
        })
        root.addView(topBar)

        // Split Body: Left Roster Grid + Right Holographic Spotlight
        val body = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f)
        }

        val gridScroll = ScrollView(this).apply {
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.MATCH_PARENT, 1.32f).apply {
                marginEnd = RetroUi.dp(context, 12f)
            }
        }
        val gridContainer = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
        }

        val chars = PlayableCharacter.entries
        for (i in chars.indices step 2) {
            val row = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply {
                    bottomMargin = RetroUi.dp(context, 8f)
                }
            }
            row.addView(buildCharacterCard(chars[i], marginEndDp = 8f))
            if (i + 1 < chars.size) {
                row.addView(buildCharacterCard(chars[i + 1], marginEndDp = 0f))
            }
            gridContainer.addView(row)
        }
        gridScroll.addView(gridContainer)
        body.addView(gridScroll)

        // Right Spotlight Panel
        detailPanel = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            background = RetroUi.panelBackground(context, Color.parseColor("#E6161E3D"), focusedChar.hairColor, 14f, 2.5f)
            setPadding(RetroUi.dp(context, 14f), RetroUi.dp(context, 10f), RetroUi.dp(context, 14f), RetroUi.dp(context, 10f))
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.MATCH_PARENT, 1f)
        }

        // Top mini stage + identity row
        val headerRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply {
                bottomMargin = RetroUi.dp(context, 8f)
            }
        }

        previewStageBox = LinearLayout(this).apply {
            gravity = Gravity.CENTER
            background = RetroUi.panelBackground(context, Color.parseColor("#111730"), focusedChar.hairColor, 12f, 2f)
            setPadding(RetroUi.dp(context, 10f), RetroUi.dp(context, 6f), RetroUi.dp(context, 10f), RetroUi.dp(context, 6f))
            layoutParams = LinearLayout.LayoutParams(RetroUi.dp(context, 78f), RetroUi.dp(context, 92f)).apply {
                marginEnd = RetroUi.dp(context, 12f)
            }
        }
        previewImg = ImageView(this).apply {
            layoutParams = LinearLayout.LayoutParams(RetroUi.dp(context, 58f), RetroUi.dp(context, 78f))
            scaleType = ImageView.ScaleType.FIT_CENTER
        }
        previewStageBox.addView(previewImg)
        headerRow.addView(previewStageBox)

        val idCol = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        }
        detailName = RetroUi.retroTitle(this, "", 17f, RetroUi.MIKU_TEAL)
        detailTitle = RetroUi.retroBody(this, "", 10f, RetroUi.TEXT_MUTED)
        detailAbilityBadge = RetroUi.pillBadge(this, "", RetroUi.MIKU_PINK, 10f).apply {
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply {
                topMargin = RetroUi.dp(context, 5f)
            }
        }
        idCol.addView(detailName)
        idCol.addView(detailTitle)
        idCol.addView(detailAbilityBadge)
        headerRow.addView(idCol)
        detailPanel.addView(headerRow)

        // Segmented Neon Stat Bars
        statBarsBox = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply {
                bottomMargin = RetroUi.dp(context, 6f)
            }
        }
        detailPanel.addView(statBarsBox)

        detailAbilityDesc = RetroUi.retroBody(this, "", 11f, RetroUi.TEXT_WHITE).apply {
            gravity = Gravity.CENTER
            setPadding(0, RetroUi.dp(context, 2f), 0, RetroUi.dp(context, 4f))
        }
        detailProj = RetroUi.retroBody(this, "", 10f, RetroUi.MIKU_CYAN).apply {
            gravity = Gravity.CENTER
            setPadding(0, 0, 0, RetroUi.dp(context, 8f))
        }
        detailPanel.addView(detailAbilityDesc)
        detailPanel.addView(detailProj)

        val btnRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT)
        }
        btnRow.addView(RetroUi.retroButton(this, "✓ EQUIP", RetroUi.MIKU_TEAL, Color.parseColor("#13424E"), textSizeSp = 12f) {
            settings.selectedCharacter = focusedChar
            finish()
        }.apply {
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply {
                marginEnd = RetroUi.dp(context, 8f)
            }
        })
        btnRow.addView(RetroUi.retroButton(this, "▶ PLAY", RetroUi.MIKU_PINK, Color.parseColor("#7D1746"), textSizeSp = 12f) {
            settings.selectedCharacter = focusedChar
            val intent = Intent(this, GameActivity::class.java).apply {
                putExtra(GameActivity.EXTRA_LEVEL_INDEX, 0)
            }
            startActivity(intent)
            finish()
        }.apply {
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        })
        detailPanel.addView(btnRow)

        body.addView(detailPanel)
        root.addView(body)
        setContentView(root)
        RetroUi.applyImmersiveFullscreen(this)

        selectCharacter(focusedChar, playSound = false)
    }

    private fun buildCharacterCard(c: PlayableCharacter, marginEndDp: Float): LinearLayout {
        val card = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(RetroUi.dp(context, 8f), RetroUi.dp(context, 8f), RetroUi.dp(context, 10f), RetroUi.dp(context, 8f))
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply {
                marginEnd = RetroUi.dp(context, marginEndDp)
            }
            setOnClickListener {
                selectCharacter(c, playSound = true)
            }
        }

        // Vibrant left color ribbon
        val ribbon = View(this).apply {
            background = GradientDrawable().apply {
                setColor(c.hairColor)
                cornerRadius = RetroUi.dp(context, 4f).toFloat()
            }
            layoutParams = LinearLayout.LayoutParams(RetroUi.dp(context, 5f), RetroUi.dp(context, 42f)).apply {
                marginEnd = RetroUi.dp(context, 8f)
            }
        }
        card.addView(ribbon)

        val icon = ImageView(this).apply {
            val crispBmp = PixelArtSprites.getCrispUiCharacterBitmap(c, SpritePose.IDLE, facingRight = true, firePower = false)
            setImageDrawable(
                android.graphics.drawable.BitmapDrawable(resources, crispBmp).apply {
                    paint.isFilterBitmap = false
                    paint.isAntiAlias = false
                }
            )
            layoutParams = LinearLayout.LayoutParams(RetroUi.dp(context, 36f), RetroUi.dp(context, 48f)).apply {
                marginEnd = RetroUi.dp(context, 8f)
            }
            scaleType = ImageView.ScaleType.FIT_CENTER
        }
        card.addView(icon)

        val info = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        }
        info.addView(RetroUi.retroBody(this, c.displayName, 12f, c.hairColor).apply {
            paint.isFakeBoldText = true
        })
        info.addView(RetroUi.retroBody(this, c.abilityName, 10f, RetroUi.TEXT_MUTED))
        card.addView(info)

        cardViews[c] = card
        return card
    }

    private fun selectCharacter(c: PlayableCharacter, playSound: Boolean) {
        focusedChar = c
        settings.selectedCharacter = c
        if (playSound) ChiptuneEngine.playSfx(SfxType.MENU_MOVE)

        for ((char, view) in cardViews) {
            val isSelected = char == c
            view.background = RetroUi.panelBackground(
                this,
                fillColor = if (isSelected) Color.parseColor("#283568") else Color.parseColor("#141B36"),
                strokeColor = if (isSelected) char.hairColor else Color.parseColor("#2A3358"),
                radiusDp = 11f,
                strokeDp = if (isSelected) 2.5f else 1f
            )
        }

        detailPanel.background = RetroUi.panelBackground(this, Color.parseColor("#E6161E3D"), c.hairColor, 14f, 2.5f)
        previewStageBox.background = RetroUi.panelBackground(this, Color.parseColor("#111730"), c.hairColor, 12f, 2f)
        detailName.text = c.displayName.uppercase()
        detailName.setTextColor(c.hairColor)
        detailTitle.text = c.title
        detailAbilityBadge.text = "★ ${c.abilityName.uppercase()}"
        detailAbilityDesc.text = c.abilityDescription
        detailProj.text = "SIGNATURE SHOT: ${c.projectileName.uppercase()}"

        statBarsBox.removeAllViews()
        statBarsBox.addView(RetroUi.buildStatBarRow(this, "SPD", c.speedStat, Color.parseColor("#39C5BB")))
        statBarsBox.addView(RetroUi.buildStatBarRow(this, "JMP", c.jumpStat, Color.parseColor("#FFD54F")))
        statBarsBox.addView(RetroUi.buildStatBarRow(this, "PWR", c.powerStat, Color.parseColor("#FF4D8D")))

        val crispBmp = PixelArtSprites.getCrispUiCharacterBitmap(c, SpritePose.IDLE, facingRight = true, firePower = false)
        previewImg.setImageDrawable(
            android.graphics.drawable.BitmapDrawable(resources, crispBmp).apply {
                paint.isFilterBitmap = false
                paint.isAntiAlias = false
            }
        )
    }

    override fun onResume() {
        super.onResume()
        RetroUi.applyImmersiveFullscreen(this)
        RetroUi.syncAudioSettings(this)
        rootLayout.background = RetroUi.screenGradientBg()
        ChiptuneEngine.setPaused(false)
        handler.removeCallbacks(animRunnable)
        handler.post(animRunnable)
    }

    override fun onPause() {
        super.onPause()
        handler.removeCallbacks(animRunnable)
    }
}
