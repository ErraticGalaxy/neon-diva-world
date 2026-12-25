package com.erraticgalaxy.supermikubros.ui

import android.graphics.Color
import android.graphics.drawable.BitmapDrawable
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
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import com.erraticgalaxy.supermikubros.audio.ChiptuneEngine
import com.erraticgalaxy.supermikubros.audio.MusicTrack
import com.erraticgalaxy.supermikubros.audio.SfxType
import com.erraticgalaxy.supermikubros.data.SettingsManager
import com.erraticgalaxy.supermikubros.data.ShopCategory
import com.erraticgalaxy.supermikubros.data.ShopItem
import com.erraticgalaxy.supermikubros.data.ShopManager
import com.erraticgalaxy.supermikubros.graphics.Cosmetics
import com.erraticgalaxy.supermikubros.graphics.PixelArtSprites
import com.erraticgalaxy.supermikubros.graphics.SpritePose

/**
 * 16-bit Diva Boutique & Jukebox Shop!
 * Spend Diva Points (DP) earned from stages & mini-games on custom chiptune songs,
 * pixel-art character accessories, outfit dyes, running particle trails, and menu UI themes.
 */
class DivaShopActivity : AppCompatActivity() {

    private lateinit var settings: SettingsManager
    private lateinit var shop: ShopManager
    private lateinit var rootLayout: LinearLayout
    private lateinit var balanceBadge: TextView
    private lateinit var tabRow: LinearLayout
    private lateinit var itemsContainer: LinearLayout
    private lateinit var previewImage: ImageView
    private lateinit var previewCaption: TextView
    private lateinit var loadoutSummary: TextView

    private var activeCategory: ShopCategory = ShopCategory.SONGS
    private var previewItem: ShopItem? = null
    private var previewingTrack: MusicTrack? = null
    private var animTick = 0

    private val handler = Handler(Looper.getMainLooper())
    private val animRunnable = object : Runnable {
        override fun run() {
            animTick++
            refreshPreviewSprite()
            handler.postDelayed(this, 260L)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        settings = SettingsManager(this)
        shop = ShopManager(this)
        shop.applyToRuntime()

        rootLayout = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = RetroUi.screenGradientBg()
            setPadding(RetroUi.dp(context, 16f), RetroUi.dp(context, 10f), RetroUi.dp(context, 16f), RetroUi.dp(context, 10f))
        }

        // --- Header ---
        val header = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply {
                bottomMargin = RetroUi.dp(context, 8f)
            }
        }
        header.addView(
            RetroUi.brickButton(this, "◀ BACK", BlockStyle.CASTLE_STONE, textSizeSp = 10.5f) { finish() }.apply {
                layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply {
                    marginEnd = RetroUi.dp(context, 12f)
                }
            }
        )
        header.addView(
            RetroUi.retroTitle(this, "🛍 DIVA SHOP", 18f, RetroUi.GOLD).apply {
                layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
            }
        )
        balanceBadge = RetroUi.pillBadge(this, "💎 0 DP", RetroUi.GOLD, 11f)
        header.addView(balanceBadge)
        rootLayout.addView(header)

        // --- Category Tabs ---
        tabRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply {
                bottomMargin = RetroUi.dp(context, 8f)
            }
        }
        rootLayout.addView(tabRow)

        // --- Main 2-Column Body: Left Fitting Room + Right Scrollable Items ---
        val bodyRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f)
        }

        // Left: Live Diva Fitting Room
        val fittingCard = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            background = RetroUi.panelBackground(context, RetroUi.PANEL_BG, RetroUi.MIKU_TEAL)
            setPadding(RetroUi.dp(context, 12f), RetroUi.dp(context, 10f), RetroUi.dp(context, 12f), RetroUi.dp(context, 10f))
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.MATCH_PARENT, 0.36f).apply {
                marginEnd = RetroUi.dp(context, 10f)
            }
        }
        fittingCard.addView(
            RetroUi.retroTitle(this, "FITTING ROOM", 12.5f, RetroUi.MIKU_CYAN).apply {
                gravity = Gravity.CENTER
            }
        )
        previewImage = ImageView(this).apply {
            scaleType = ImageView.ScaleType.FIT_CENTER
            layoutParams = LinearLayout.LayoutParams(RetroUi.dp(context, 84f), RetroUi.dp(context, 112f)).apply {
                topMargin = RetroUi.dp(context, 6f)
                bottomMargin = RetroUi.dp(context, 4f)
            }
        }
        fittingCard.addView(previewImage)

        previewCaption = RetroUi.pillBadge(this, "CURRENT LOOK", RetroUi.MIKU_PINK, 9f).apply {
            gravity = Gravity.CENTER
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply {
                bottomMargin = RetroUi.dp(context, 8f)
            }
        }
        fittingCard.addView(previewCaption)

        loadoutSummary = RetroUi.retroBody(this, "", 9.2f, RetroUi.TEXT_WHITE).apply {
            gravity = Gravity.CENTER
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT)
        }
        fittingCard.addView(loadoutSummary)
        bodyRow.addView(fittingCard)

        // Right: Scrollable Item Grid
        val scroll = ScrollView(this).apply {
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.MATCH_PARENT, 0.64f)
        }
        itemsContainer = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
        }
        scroll.addView(itemsContainer)
        bodyRow.addView(scroll)

        rootLayout.addView(bodyRow)

        setContentView(rootLayout)
        RetroUi.applyImmersiveFullscreen(this)
        renderAll()
    }

    override fun onResume() {
        super.onResume()
        RetroUi.applyImmersiveFullscreen(this)
        RetroUi.syncAudioSettings(this)
        ChiptuneEngine.setPaused(false)
        handler.post(animRunnable)
        renderAll()
    }

    override fun onPause() {
        super.onPause()
        handler.removeCallbacks(animRunnable)
        // Restore menu music if user leaves while auditioning an unowned track
        if (previewingTrack != null) {
            previewingTrack = null
            ChiptuneEngine.playMusic(MusicTrack.TITLE)
        }
    }

    private fun renderAll() {
        rootLayout.background = RetroUi.screenGradientBg()
        balanceBadge.text = "💎 ${shop.balance} DP"
        renderTabs()
        renderItems()
        refreshPreviewSprite()
        refreshLoadoutSummary()
    }

    private fun renderTabs() {
        tabRow.removeAllViews()
        for ((idx, cat) in ShopCategory.entries.withIndex()) {
            val selected = cat == activeCategory
            val style = if (selected) BlockStyle.QUESTION_GOLD else BlockStyle.CASTLE_STONE
            val btn = RetroUi.brickButton(this, "${cat.icon} ${cat.label}", style, textSizeSp = 10f) {
                activeCategory = cat
                previewItem = null
                renderAll()
            }.apply {
                layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply {
                    if (idx < ShopCategory.entries.lastIndex) marginEnd = RetroUi.dp(context, 6f)
                }
            }
            tabRow.addView(btn)
        }
    }

    private fun renderItems() {
        itemsContainer.removeAllViews()
        val items = ShopItem.inCategory(activeCategory)

        if (activeCategory == ShopCategory.SONGS) {
            itemsContainer.addView(
                RetroUi.retroBody(
                    this,
                    "Tap PREVIEW to hear any track! Buy a song to equip it as your Menu BGM, Stage BGM, or both.",
                    9.5f,
                    RetroUi.TEXT_MUTED
                ).apply {
                    setPadding(RetroUi.dp(context, 2f), 0, RetroUi.dp(context, 2f), RetroUi.dp(context, 6f))
                }
            )
        }

        for (item in items) {
            itemsContainer.addView(buildItemCard(item))
        }
    }

    private fun buildItemCard(item: ShopItem): LinearLayout {
        val accent = Color.parseColor(item.accentHex)
        val owned = shop.isOwned(item)
        val isPreviewing = previewItem == item
        val borderColor = if (isPreviewing) RetroUi.GOLD else accent

        return LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = RetroUi.panelBackground(context, RetroUi.PANEL_BG, borderColor)
            setPadding(RetroUi.dp(context, 12f), RetroUi.dp(context, 9f), RetroUi.dp(context, 12f), RetroUi.dp(context, 9f))
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply {
                bottomMargin = RetroUi.dp(context, 8f)
            }
            setOnClickListener {
                previewItem = if (previewItem == item) null else item
                refreshPreviewSprite()
                renderItems()
            }

            // Title row + swatch / status pill
            val topRow = LinearLayout(context).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
            }

            // Color swatch dot for dyes/themes/trails
            if (item.category != ShopCategory.SONGS) {
                topRow.addView(View(context).apply {
                    background = GradientDrawable().apply {
                        shape = GradientDrawable.OVAL
                        setColor(accent)
                        setStroke(RetroUi.dp(context, 1.5f), Color.WHITE)
                    }
                    layoutParams = LinearLayout.LayoutParams(RetroUi.dp(context, 14f), RetroUi.dp(context, 14f)).apply {
                        marginEnd = RetroUi.dp(context, 8f)
                    }
                })
            }

            topRow.addView(
                RetroUi.retroTitle(context, item.title.uppercase(), 13f, accent).apply {
                    layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
                }
            )

            val badgeText: String
            val badgeColor: Int
            if (!owned) {
                badgeText = "💎 ${item.price} DP"
                badgeColor = if (shop.balance >= item.price) RetroUi.GOLD else Color.parseColor("#EF4444")
            } else if (item.category == ShopCategory.SONGS) {
                val isMenu = shop.menuSong == item
                val isStage = shop.stageSong == item
                badgeText = when {
                    isMenu && isStage -> "★ MENU + STAGE"
                    isMenu -> "★ MENU BGM"
                    isStage -> "★ STAGE BGM"
                    else -> "OWNED"
                }
                badgeColor = if (isMenu || isStage) RetroUi.MIKU_CYAN else Color.parseColor("#4ADE80")
            } else {
                val eq = shop.equipped(item.category) == item || (item == ShopItem.THEME_CLASSIC && shop.equipped(ShopCategory.THEMES) == null)
                badgeText = if (eq) "★ EQUIPPED" else "OWNED"
                badgeColor = if (eq) RetroUi.MIKU_CYAN else Color.parseColor("#4ADE80")
            }
            topRow.addView(RetroUi.pillBadge(context, badgeText, badgeColor, 9f))
            addView(topRow)

            // Description
            addView(
                RetroUi.retroBody(context, item.description, 10f, RetroUi.TEXT_MUTED).apply {
                    setPadding(0, RetroUi.dp(context, 3f), 0, RetroUi.dp(context, 8f))
                }
            )

            // Action Buttons Row
            val btnRow = LinearLayout(context).apply {
                orientation = LinearLayout.HORIZONTAL
            }

            if (item.category == ShopCategory.SONGS) {
                val track = item.music
                val playingThis = track != null && previewingTrack == track
                btnRow.addView(
                    RetroUi.brickButton(
                        context,
                        if (playingThis) "⏹ STOP" else "▶ PREVIEW",
                        if (playingThis) BlockStyle.MARIO_BRICK_PINK else BlockStyle.MARIO_BRICK_TEAL,
                        textSizeSp = 10f
                    ) {
                        if (track != null) {
                            if (previewingTrack == track) {
                                previewingTrack = null
                                ChiptuneEngine.playMusic(MusicTrack.TITLE, forceRestart = true)
                            } else {
                                previewingTrack = track
                                ChiptuneEngine.playMusic(track, forceRestart = true)
                            }
                            renderItems()
                        }
                    }.apply {
                        layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply {
                            marginEnd = RetroUi.dp(context, 6f)
                        }
                    }
                )

                if (!owned) {
                    btnRow.addView(buildBuyButton(item).apply {
                        layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1.3f)
                    })
                } else {
                    val isMenu = shop.menuSong == item
                    val isStage = shop.stageSong == item
                    btnRow.addView(
                        RetroUi.brickButton(
                            context,
                            if (isMenu) "✓ MENU" else "SET MENU",
                            if (isMenu) BlockStyle.QUESTION_GOLD else BlockStyle.CASTLE_STONE,
                            textSizeSp = 9.5f
                        ) {
                            shop.menuSong = if (isMenu) null else item
                            shop.applyToRuntime()
                            previewingTrack = null
                            ChiptuneEngine.playMusic(MusicTrack.TITLE, forceRestart = true)
                            renderAll()
                        }.apply {
                            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply {
                                marginEnd = RetroUi.dp(context, 6f)
                            }
                        }
                    )
                    btnRow.addView(
                        RetroUi.brickButton(
                            context,
                            if (isStage) "✓ STAGE" else "SET STAGE",
                            if (isStage) BlockStyle.PIPE_EMERALD else BlockStyle.CASTLE_STONE,
                            textSizeSp = 9.5f
                        ) {
                            shop.stageSong = if (isStage) null else item
                            shop.applyToRuntime()
                            renderAll()
                        }.apply {
                            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
                        }
                    )
                }
            } else {
                // Cosmetic / Theme buttons
                if (item.category == ShopCategory.ACCESSORIES || item.category == ShopCategory.DYES) {
                    btnRow.addView(
                        RetroUi.brickButton(
                            context,
                            if (isPreviewing) "👁 TRYING ON" else "👁 TRY ON",
                            BlockStyle.CASTLE_STONE,
                            textSizeSp = 10f
                        ) {
                            previewItem = if (previewItem == item) null else item
                            refreshPreviewSprite()
                            renderItems()
                        }.apply {
                            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply {
                                marginEnd = RetroUi.dp(context, 6f)
                            }
                        }
                    )
                }

                if (!owned) {
                    btnRow.addView(buildBuyButton(item).apply {
                        layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1.3f)
                    })
                } else {
                    val isEquipped = shop.equipped(item.category) == item ||
                        (item == ShopItem.THEME_CLASSIC && shop.equipped(ShopCategory.THEMES) == null)
                    val label = when {
                        isEquipped && item == ShopItem.THEME_CLASSIC -> "✓ ACTIVE"
                        isEquipped -> "✕ UNEQUIP"
                        else -> "★ EQUIP"
                    }
                    val style = if (isEquipped) BlockStyle.PIPE_EMERALD else BlockStyle.QUESTION_GOLD
                    btnRow.addView(
                        RetroUi.brickButton(context, label, style, textSizeSp = 10.5f) {
                            if (isEquipped) {
                                if (item != ShopItem.THEME_CLASSIC) {
                                    shop.unequip(item.category)
                                }
                            } else {
                                shop.equip(item)
                            }
                            previewItem = null
                            shop.applyToRuntime()
                            renderAll()
                        }.apply {
                            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1.3f)
                        }
                    )
                }
            }

            addView(btnRow)
        }
    }

    private fun buildBuyButton(item: ShopItem) = RetroUi.brickButton(
        this,
        "🛒 BUY (${item.price} DP)",
        if (shop.balance >= item.price) BlockStyle.QUESTION_GOLD else BlockStyle.DANGER_CRIMSON,
        textSizeSp = 10.5f
    ) {
        when (val res = shop.purchase(item)) {
            is ShopManager.PurchaseResult.Success -> {
                ChiptuneEngine.playSfx(SfxType.SHOP_BUY)
                // Auto-equip newly purchased cosmetic or theme so it feels instant!
                if (item.category != ShopCategory.SONGS) {
                    shop.equip(item)
                } else {
                    // For a newly bought song, preview it right away!
                    item.music?.let {
                        previewingTrack = it
                        ChiptuneEngine.playMusic(it, forceRestart = true)
                    }
                }
                previewItem = null
                shop.applyToRuntime()
                Toast.makeText(this, "Unlocked ${item.title}!", Toast.LENGTH_SHORT).show()
                renderAll()
            }
            is ShopManager.PurchaseResult.NotEnoughPoints -> {
                Toast.makeText(
                    this,
                    "Need ${res.missing} more DP! Clear stages or play Mini-Games to earn points.",
                    Toast.LENGTH_SHORT
                ).show()
            }
            is ShopManager.PurchaseResult.AlreadyOwned -> renderAll()
        }
    }

    private fun refreshPreviewSprite() {
        val base = shop.currentCosmetics()
        val p = previewItem
        val previewCosmetics = Cosmetics(
            accessoryId = if (p?.category == ShopCategory.ACCESSORIES) p.id else base.accessoryId,
            dyeId = if (p?.category == ShopCategory.DYES) p.id else base.dyeId,
            trailId = if (p?.category == ShopCategory.TRAILS) p.id else base.trailId
        )
        val pose = when (animTick % 4) {
            0 -> SpritePose.IDLE
            1 -> SpritePose.WALK1
            2 -> SpritePose.WALK2
            else -> SpritePose.JUMP
        }
        val bmp = PixelArtSprites.getCrispUiCharacterBitmap(
            character = settings.selectedCharacter,
            pose = pose,
            facingRight = true,
            firePower = false,
            cosmetics = previewCosmetics
        )
        previewImage.setImageDrawable(BitmapDrawable(resources, bmp).apply {
            paint.isFilterBitmap = false
            paint.isAntiAlias = false
        })
        previewCaption.text = if (p != null) "TRYING: ${p.title.uppercase()}" else settings.selectedCharacter.shortName
    }

    private fun refreshLoadoutSummary() {
        val look = shop.equipped(ShopCategory.ACCESSORIES)?.title ?: "None"
        val dye = shop.equipped(ShopCategory.DYES)?.title ?: "Default"
        val trail = shop.equipped(ShopCategory.TRAILS)?.title ?: "None"
        val theme = (shop.equipped(ShopCategory.THEMES) ?: ShopItem.THEME_CLASSIC).title
        val menuSong = shop.menuSong?.title ?: "Default"
        val stageSong = shop.stageSong?.title ?: "Stage Default"
        loadoutSummary.text =
            "LOOK: $look\nDYE: $dye\nTRAIL: $trail\nTHEME: $theme\nMENU: $menuSong\nSTAGE: $stageSong"
    }
}
