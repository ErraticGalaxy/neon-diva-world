package com.erraticgalaxy.supermikubros.ui

import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.Gravity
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
 * Character Select Screen featuring all 8 playable female Vocaloid / UTAU / SynthV divas:
 * Hatsune Miku, Kasane Teto, Kagamine Rin, Megurine Luka, MEIKO, GUMI, IA, and Akita Neru.
 */
class CharacterSelectActivity : AppCompatActivity() {

    private lateinit var settings: SettingsManager
    private var focusedChar: PlayableCharacter = PlayableCharacter.MIKU

    private lateinit var detailPanel: LinearLayout
    private lateinit var previewImg: ImageView
    private lateinit var detailName: TextView
    private lateinit var detailTitle: TextView
    private lateinit var detailAbilityTitle: TextView
    private lateinit var detailAbilityDesc: TextView
    private lateinit var detailStats: TextView
    private lateinit var detailProj: TextView
    private val cardViews = mutableMapOf<PlayableCharacter, LinearLayout>()

    private val handler = Handler(Looper.getMainLooper())
    private var animTick = 0
    private val animRunnable = object : Runnable {
        override fun run() {
            animTick++
            val pose = when (animTick % 4) {
                0 -> SpritePose.IDLE
                1 -> SpritePose.WALK1
                2 -> SpritePose.WALK2
                else -> SpritePose.JUMP
            }
            val bmp = PixelArtSprites.getCharacterSprite(focusedChar, pose, facingRight = true, firePower = (animTick % 8) >= 6)
            previewImg.setImageBitmap(bmp)
            handler.postDelayed(this, 260L)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        settings = SettingsManager(this)
        focusedChar = settings.selectedCharacter

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(RetroUi.BG_DARK)
            setPadding(RetroUi.dp(context, 16f), RetroUi.dp(context, 12f), RetroUi.dp(context, 16f), RetroUi.dp(context, 12f))
        }

        // Top Bar
        val topBar = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply {
                bottomMargin = RetroUi.dp(context, 10f)
            }
        }
        topBar.addView(RetroUi.retroButton(this, "◀ BACK", RetroUi.TEXT_MUTED, textSizeSp = 12f) {
            finish()
        })
        topBar.addView(RetroUi.retroTitle(this, "  ★ SELECT YOUR DIVA (8 CHARACTERS) ★", 18f, RetroUi.MIKU_TEAL).apply {
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
            gravity = Gravity.CENTER
        })
        root.addView(topBar)

        // Split Body: Left 60% = Scrollable 2-column Roster Grid, Right 40% = Animated Spotlight
        val body = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f)
        }

        val gridScroll = ScrollView(this).apply {
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.MATCH_PARENT, 1.35f).apply {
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
            background = RetroUi.panelBackground(context, Color.parseColor("#161D3B"), focusedChar.hairColor, 12f, 2.5f)
            setPadding(RetroUi.dp(context, 14f), RetroUi.dp(context, 12f), RetroUi.dp(context, 14f), RetroUi.dp(context, 12f))
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.MATCH_PARENT, 1f)
        }

        previewImg = ImageView(this).apply {
            layoutParams = LinearLayout.LayoutParams(RetroUi.dp(context, 78f), RetroUi.dp(context, 102f)).apply {
                bottomMargin = RetroUi.dp(context, 6f)
            }
            scaleType = ImageView.ScaleType.FIT_CENTER
        }
        detailName = RetroUi.retroTitle(this, "", 18f, RetroUi.MIKU_TEAL).apply { gravity = Gravity.CENTER }
        detailTitle = RetroUi.retroBody(this, "", 11f, RetroUi.TEXT_MUTED).apply { gravity = Gravity.CENTER }
        detailStats = RetroUi.retroBody(this, "", 12f, RetroUi.GOLD).apply {
            gravity = Gravity.CENTER
            setPadding(0, RetroUi.dp(context, 6f), 0, RetroUi.dp(context, 6f))
        }
        detailAbilityTitle = RetroUi.retroBody(this, "", 12f, RetroUi.MIKU_PINK).apply { gravity = Gravity.CENTER }
        detailAbilityDesc = RetroUi.retroBody(this, "", 11f, RetroUi.TEXT_WHITE).apply {
            gravity = Gravity.CENTER
            setPadding(0, RetroUi.dp(context, 2f), 0, RetroUi.dp(context, 6f))
        }
        detailProj = RetroUi.retroBody(this, "", 11f, Color.parseColor("#63FFF4")).apply {
            gravity = Gravity.CENTER
            setPadding(0, 0, 0, RetroUi.dp(context, 10f))
        }

        detailPanel.addView(previewImg)
        detailPanel.addView(detailName)
        detailPanel.addView(detailTitle)
        detailPanel.addView(detailStats)
        detailPanel.addView(detailAbilityTitle)
        detailPanel.addView(detailAbilityDesc)
        detailPanel.addView(detailProj)

        val btnRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
        }
        btnRow.addView(RetroUi.retroButton(this, "✓ EQUIP", RetroUi.MIKU_TEAL, textSizeSp = 12f) {
            settings.selectedCharacter = focusedChar
            finish()
        }.apply {
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply {
                marginEnd = RetroUi.dp(context, 8f)
            }
        })
        btnRow.addView(RetroUi.retroButton(this, "▶ PLAY NOW", RetroUi.MIKU_PINK, Color.parseColor("#3B1433"), textSizeSp = 12f) {
            settings.selectedCharacter = focusedChar
            val intent = Intent(this, GameActivity::class.java).apply {
                putExtra(GameActivity.EXTRA_LEVEL_INDEX, 0)
            }
            startActivity(intent)
            finish()
        })
        detailPanel.addView(btnRow)

        body.addView(detailPanel)
        root.addView(body)
        setContentView(root)

        selectCharacter(focusedChar, playSound = false)
    }

    private fun buildCharacterCard(c: PlayableCharacter, marginEndDp: Float): LinearLayout {
        val card = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(RetroUi.dp(context, 10f), RetroUi.dp(context, 8f), RetroUi.dp(context, 10f), RetroUi.dp(context, 8f))
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply {
                marginEnd = RetroUi.dp(context, marginEndDp)
            }
            setOnClickListener {
                selectCharacter(c, playSound = true)
            }
        }

        val icon = ImageView(this).apply {
            setImageBitmap(PixelArtSprites.getCharacterSprite(c, SpritePose.IDLE, facingRight = true, firePower = false))
            layoutParams = LinearLayout.LayoutParams(RetroUi.dp(context, 38f), RetroUi.dp(context, 50f)).apply {
                marginEnd = RetroUi.dp(context, 10f)
            }
            scaleType = ImageView.ScaleType.FIT_CENTER
        }
        card.addView(icon)

        val info = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        }
        info.addView(RetroUi.retroBody(this, c.displayName, 13f, c.hairColor).apply {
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
                fillColor = if (isSelected) Color.parseColor("#25305E") else Color.parseColor("#141933"),
                strokeColor = if (isSelected) char.hairColor else Color.parseColor("#2D365A"),
                radiusDp = 10f,
                strokeDp = if (isSelected) 2.5f else 1f
            )
        }

        detailPanel.background = RetroUi.panelBackground(this, Color.parseColor("#161D3B"), c.hairColor, 12f, 2.5f)
        detailName.text = c.displayName.uppercase()
        detailName.setTextColor(c.hairColor)
        detailTitle.text = c.title
        detailStats.text = "SPD ${stars(c.speedStat)}  JMP ${stars(c.jumpStat)}  PWR ${stars(c.powerStat)}"
        detailAbilityTitle.text = "★ PERK: ${c.abilityName.uppercase()}"
        detailAbilityDesc.text = c.abilityDescription
        detailProj.text = "SIGNATURE SHOT: ${c.projectileName.uppercase()}"
        previewImg.setImageBitmap(PixelArtSprites.getCharacterSprite(c, SpritePose.IDLE, facingRight = true, firePower = false))
    }

    private fun stars(count: Int): String = "★".repeat(count) + "☆".repeat((5 - count).coerceAtLeast(0))

    override fun onResume() {
        super.onResume()
        RetroUi.applyImmersiveFullscreen(this)
        ChiptuneEngine.setPaused(false)
        handler.post(animRunnable)
    }

    override fun onPause() {
        super.onPause()
        handler.removeCallbacks(animRunnable)
    }
}
