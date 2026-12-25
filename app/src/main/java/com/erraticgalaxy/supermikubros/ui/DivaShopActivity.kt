package com.erraticgalaxy.supermikubros.ui

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.view.Gravity
import android.view.View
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
import com.erraticgalaxy.supermikubros.model.PlayableCharacter
import kotlin.math.sin

/**
 * 16-bit Diva Boutique & Jukebox Shop!
 * Spend Diva Points (DP) earned from stages & mini-games on custom chiptune songs,
 * pixel-art character accessories, outfit dyes, live-previewed running trails, and menu UI themes.
 */
class DivaShopActivity : AppCompatActivity() {

    private lateinit var settings: SettingsManager
    private lateinit var shop: ShopManager
    private lateinit var rootLayout: LinearLayout
    private lateinit var balanceBadge: TextView
    private lateinit var tabRow: LinearLayout
    private lateinit var itemsContainer: LinearLayout
    private lateinit var previewStage: FittingRoomPreviewView
    private lateinit var previewCaption: TextView
    private lateinit var loadoutSummary: TextView

    private var activeCategory: ShopCategory = ShopCategory.SONGS
    private var previewItem: ShopItem? = null
    private var previewingTrack: MusicTrack? = null
    private var bannerAdView: com.google.android.gms.ads.AdView? = null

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
        header.addView(
            RetroUi.brickButton(this, "💎 BUY DP", BlockStyle.QUESTION_GOLD, textSizeSp = 9.5f) {
                com.erraticgalaxy.supermikubros.billing.BillingManager.showCoinStoreDialog(this) {
                    if (shop.adsRemoved) {
                        bannerAdView?.visibility = View.GONE
                    }
                    renderAll(rebuildTabs = false)
                }
            }.apply {
                layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply {
                    marginEnd = RetroUi.dp(context, 6f)
                }
            }
        )
        header.addView(
            RetroUi.brickButton(this, "🎬 +${com.erraticgalaxy.supermikubros.ads.AdManager.SHOP_REWARD_DP} DP", BlockStyle.PIPE_EMERALD, textSizeSp = 9.5f) {
                com.erraticgalaxy.supermikubros.ads.AdManager.showRewarded(
                    activity = this,
                    onRewardEarned = {
                        shop.addPoints(com.erraticgalaxy.supermikubros.ads.AdManager.SHOP_REWARD_DP)
                        ChiptuneEngine.playSfx(SfxType.SHOP_BUY)
                        Toast.makeText(
                            this,
                            "+${com.erraticgalaxy.supermikubros.ads.AdManager.SHOP_REWARD_DP} 💎 Diva Points earned!",
                            Toast.LENGTH_SHORT
                        ).show()
                        renderAll(rebuildTabs = false)
                    }
                )
            }.apply {
                layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply {
                    marginEnd = RetroUi.dp(context, 6f)
                }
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

        // Left: Live Animated Diva Fitting Room (with real particle trail preview!)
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
        previewStage = FittingRoomPreviewView(this).apply {
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f).apply {
                topMargin = RetroUi.dp(context, 4f)
                bottomMargin = RetroUi.dp(context, 4f)
            }
        }
        fittingCard.addView(previewStage)

        previewCaption = RetroUi.pillBadge(this, "CURRENT LOOK", RetroUi.MIKU_PINK, 9f).apply {
            gravity = Gravity.CENTER
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply {
                bottomMargin = RetroUi.dp(context, 6f)
            }
        }
        fittingCard.addView(previewCaption)

        loadoutSummary = RetroUi.retroBody(this, "", 9f, RetroUi.TEXT_WHITE).apply {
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
            rootLayout.addView(bannerWrap)
        }

        setContentView(rootLayout)
        RetroUi.applyImmersiveFullscreen(this)
    }

    override fun onResume() {
        super.onResume()
        RetroUi.applyImmersiveFullscreen(this)
        RetroUi.syncAudioSettings(this)
        com.erraticgalaxy.supermikubros.ads.AdManager.preloadRewarded(this)
        try { bannerAdView?.resume() } catch (_: Throwable) {}
        ChiptuneEngine.setPaused(false)
        previewStage.setRunning(true)
        renderAll(rebuildTabs = true)
    }

    override fun onPause() {
        super.onPause()
        try { bannerAdView?.pause() } catch (_: Throwable) {}
        previewStage.setRunning(false)
        if (previewingTrack != null) {
            previewingTrack = null
            ChiptuneEngine.playMusic(MusicTrack.TITLE)
        }
    }

    override fun onDestroy() {
        try { bannerAdView?.destroy() } catch (_: Throwable) {}
        bannerAdView = null
        super.onDestroy()
    }

    private fun renderAll(rebuildTabs: Boolean = false) {
        val previewTheme = previewItem?.takeIf { it.category == ShopCategory.THEMES }
        rootLayout.background = if (previewTheme != null) {
            GradientDrawable(GradientDrawable.Orientation.TL_BR, UiTheme.fromShopItem(previewTheme).gradientColors)
        } else {
            RetroUi.screenGradientBg()
        }
        balanceBadge.text = "💎 ${shop.balance} DP"
        if (rebuildTabs || tabRow.childCount == 0) {
            renderTabs()
        }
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
                if (activeCategory != cat) {
                    activeCategory = cat
                    previewItem = null
                    renderAll(rebuildTabs = true)
                }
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
        } else if (activeCategory == ShopCategory.TRAILS) {
            itemsContainer.addView(
                RetroUi.retroBody(
                    this,
                    "Tap PREVIEW on any trail to watch the live particles stream behind your diva in the Fitting Room!",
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
                renderAll()
            }

            val topRow = LinearLayout(context).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
            }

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

            addView(
                RetroUi.retroBody(context, item.description, 10f, RetroUi.TEXT_MUTED).apply {
                    setPadding(0, RetroUi.dp(context, 3f), 0, RetroUi.dp(context, 8f))
                }
            )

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
                // Live Preview button for Accessories, Dyes, Trails, AND Themes!
                val previewLabel = when (item.category) {
                    ShopCategory.TRAILS, ShopCategory.THEMES -> if (isPreviewing) "👁 PREVIEWING" else "👁 PREVIEW"
                    else -> if (isPreviewing) "👁 TRYING ON" else "👁 TRY ON"
                }
                btnRow.addView(
                    RetroUi.brickButton(
                        context,
                        previewLabel,
                        if (isPreviewing) BlockStyle.MARIO_BRICK_TEAL else BlockStyle.CASTLE_STONE,
                        textSizeSp = 10f
                    ) {
                        previewItem = if (previewItem == item) null else item
                        renderAll()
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
                if (item.category != ShopCategory.SONGS) {
                    shop.equip(item)
                } else {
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
                android.app.AlertDialog.Builder(this)
                    .setTitle("Need ${res.missing} More 💎 DP")
                    .setMessage("You need ${res.missing} more Diva Points to unlock ${item.title}.\n\nBeat stages, crush Arcade high scores, watch a Rewarded Ad, or grab a DP Pack in the Coin Store!")
                    .setPositiveButton("💎 Buy DP Pack") { _, _ ->
                        com.erraticgalaxy.supermikubros.billing.BillingManager.showCoinStoreDialog(this) {
                            if (shop.adsRemoved) bannerAdView?.visibility = View.GONE
                            renderAll(rebuildTabs = false)
                        }
                    }
                    .setNeutralButton("🎬 Watch Ad (+${com.erraticgalaxy.supermikubros.ads.AdManager.SHOP_REWARD_DP} DP)") { _, _ ->
                        com.erraticgalaxy.supermikubros.ads.AdManager.showRewarded(
                            activity = this,
                            onRewardEarned = {
                                shop.addPoints(com.erraticgalaxy.supermikubros.ads.AdManager.SHOP_REWARD_DP)
                                ChiptuneEngine.playSfx(SfxType.SHOP_BUY)
                                Toast.makeText(this, "+${com.erraticgalaxy.supermikubros.ads.AdManager.SHOP_REWARD_DP} 💎 DP earned!", Toast.LENGTH_SHORT).show()
                                renderAll(rebuildTabs = false)
                            }
                        )
                    }
                    .setNegativeButton("Later", null)
                    .show()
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
        previewStage.character = settings.selectedCharacter
        previewStage.cosmetics = previewCosmetics
        previewStage.invalidate()
        previewCaption.text = if (p != null) "PREVIEW: ${p.title.uppercase()}" else settings.selectedCharacter.shortName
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

    /**
     * Animated Fitting Room Canvas that runs the selected Diva in place while streaming
     * live cosmetic trail particles (Music Notes, Sakura Petals, Stardust, or Rainbow Rush) behind her!
     */
    private class FittingRoomPreviewView(context: Context) : View(context) {
        var character: PlayableCharacter = PlayableCharacter.MIKU
        var cosmetics: Cosmetics = Cosmetics()
        private var running: Boolean = false

        private data class TrailPt(
            var x: Float,
            var y: Float,
            var vx: Float,
            var vy: Float,
            var color: Int,
            var life: Float,
            var maxLife: Float,
            val glyph: String?
        )

        private val trailPts = mutableListOf<TrailPt>()
        private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        private val glyphPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = RetroUi.fontUiBold(context)
            textAlign = Paint.Align.CENTER
        }
        private val dst = RectF()
        private var lastMs = System.currentTimeMillis()
        private var spawnAcc = 0f
        private var stepCounter = 0
        private var animClock = 0f

        private val tickRunnable = object : Runnable {
            override fun run() {
                if (!running || !isAttachedToWindow) return
                invalidate()
                // 20 FPS when streaming a trail preview; gentle 5 FPS when idle — zero UI thread starvation on tablets!
                val delayMs = if (cosmetics.trailId != null) 50L else 200L
                postDelayed(this, delayMs)
            }
        }

        fun setRunning(active: Boolean) {
            running = active
            removeCallbacks(tickRunnable)
            if (active) {
                lastMs = System.currentTimeMillis()
                post(tickRunnable)
            }
        }

        override fun onDetachedFromWindow() {
            removeCallbacks(tickRunnable)
            running = false
            super.onDetachedFromWindow()
        }

        override fun onDraw(canvas: Canvas) {
            super.onDraw(canvas)
            val w = width.toFloat()
            val h = height.toFloat()
            if (w <= 0f || h <= 0f) return

            val now = System.currentTimeMillis()
            val dt = ((now - lastMs) / 1000f).coerceIn(0.01f, 0.22f)
            lastMs = now
            animClock += dt

            val floorY = h * 0.84f
            val divaX = if (cosmetics.trailId != null) w * 0.64f else w * 0.50f
            val spriteH = (h * 0.68f).coerceIn(48f, 150f)
            val spriteW = spriteH * (16f / 22f)

            // Spotlight glow + neon runway strip
            paint.color = Color.argb(46, Color.red(character.hairColor), Color.green(character.hairColor), Color.blue(character.hairColor))
            canvas.drawCircle(divaX, floorY - spriteH * 0.48f, spriteH * 0.62f, paint)
            paint.color = Color.parseColor("#2A3568")
            canvas.drawRoundRect(w * 0.08f, floorY, w * 0.92f, floorY + 7f, 4f, 4f, paint)
            paint.color = character.hairColor
            paint.alpha = 180
            canvas.drawRoundRect(w * 0.14f, floorY + 1f, w * 0.86f, floorY + 4f, 2f, 2f, paint)
            paint.alpha = 255

            // Spawn & step live cosmetic trail particles streaming to the left!
            val trailId = cosmetics.trailId
            if (trailId != null) {
                spawnAcc -= dt
                if (spawnAcc <= 0f) {
                    spawnAcc = if (trailId == "trail_rainbow") 0.055f else 0.095f
                    val px = divaX - spriteW * 0.32f
                    val py = floorY - spriteH * (0.24f + Math.random().toFloat() * 0.52f)
                    val speedX = -w * (0.42f + Math.random().toFloat() * 0.16f)
                    when (trailId) {
                        "trail_notes" -> {
                            val col = if (stepCounter++ % 2 == 0) 0xFF39C5BB.toInt() else 0xFFFF4D8D.toInt()
                            val glyph = if (stepCounter % 3 == 0) "♫" else "♪"
                            trailPts += TrailPt(px, py, speedX, -h * 0.18f, col, 0.95f, 0.95f, glyph)
                        }
                        "trail_sakura" -> {
                            val col = if (stepCounter++ % 2 == 0) 0xFFF9A8D4.toInt() else 0xFFFBCFE8.toInt()
                            trailPts += TrailPt(px, py, speedX * 0.85f, h * (0.04f + Math.random().toFloat() * 0.12f), col, 1.05f, 1.05f, null)
                        }
                        "trail_stardust" -> {
                            val col = if (stepCounter++ % 2 == 0) 0xFFFFD54F.toInt() else 0xFFFFFBEB.toInt()
                            val glyph = if (stepCounter % 2 == 0) "★" else "✦"
                            trailPts += TrailPt(px, py, speedX, (Math.random().toFloat() - 0.5f) * h * 0.22f, col, 0.85f, 0.85f, glyph)
                        }
                        "trail_rainbow" -> {
                            val palette = intArrayOf(
                                0xFFFF4D6D.toInt(), 0xFFFF9F1C.toInt(), 0xFFFFD54F.toInt(),
                                0xFF39C5BB.toInt(), 0xFF38BDF8.toInt(), 0xFFA78BFA.toInt()
                            )
                            val col = palette[stepCounter++ % palette.size]
                            trailPts += TrailPt(px, py, speedX * 1.15f, (Math.random().toFloat() - 0.5f) * h * 0.10f, col, 0.70f, 0.70f, null)
                        }
                    }
                    if (trailPts.size > 24) trailPts.removeAt(0)
                }
            } else {
                trailPts.clear()
            }

            val iter = trailPts.iterator()
            while (iter.hasNext()) {
                val pt = iter.next()
                pt.life -= dt
                pt.x += pt.vx * dt
                pt.y += pt.vy * dt
                if (pt.life <= 0f || pt.x < 0f) {
                    iter.remove()
                    continue
                }
                val alpha = ((pt.life / pt.maxLife) * 255).toInt().coerceIn(0, 255)
                if (pt.glyph != null) {
                    glyphPaint.textSize = (spriteH * 0.24f).coerceIn(14f, 30f)
                    glyphPaint.color = pt.color
                    glyphPaint.alpha = alpha
                    canvas.drawText(pt.glyph, pt.x, pt.y, glyphPaint)
                } else {
                    val sz = (spriteH * 0.11f).coerceIn(6f, 14f)
                    paint.color = pt.color
                    paint.alpha = alpha
                    canvas.drawRoundRect(pt.x - sz * 0.5f, pt.y - sz * 0.5f, pt.x + sz * 0.5f, pt.y + sz * 0.5f, 3f, 3f, paint)
                }
            }
            paint.alpha = 255
            glyphPaint.alpha = 255

            // Crisp running/bouncing Diva sprite
            val pose = when {
                trailId != null -> if ((animClock * 8f).toInt() % 2 == 0) SpritePose.WALK1 else SpritePose.WALK2
                else -> when ((animClock * 3.2f).toInt() % 4) {
                    0 -> SpritePose.IDLE
                    1 -> SpritePose.WALK1
                    2 -> SpritePose.WALK2
                    else -> SpritePose.JUMP
                }
            }
            val bounceY = if (pose == SpritePose.JUMP) -spriteH * 0.08f else (sin(animClock * 10.0) * 2.5).toFloat()
            val bmp = PixelArtSprites.getCharacterSprite(character, pose, facingRight = true, firePower = false, cosmetics = cosmetics)
            dst.set(divaX - spriteW * 0.5f, floorY - spriteH + bounceY, divaX + spriteW * 0.5f, floorY + bounceY)
            PixelArtSprites.drawScaled(canvas, bmp, dst)
        }
    }
}
