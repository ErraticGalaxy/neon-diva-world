package com.erraticgalaxy.supermikubros.billing

import android.app.Activity
import android.app.AlertDialog
import android.content.Context
import android.graphics.Color
import android.os.Handler
import android.os.Looper
import android.view.Gravity
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.Toast
import com.android.billingclient.api.AcknowledgePurchaseParams
import com.android.billingclient.api.BillingClient
import com.android.billingclient.api.BillingClientStateListener
import com.android.billingclient.api.BillingFlowParams
import com.android.billingclient.api.BillingResult
import com.android.billingclient.api.ConsumeParams
import com.android.billingclient.api.PendingPurchasesParams
import com.android.billingclient.api.ProductDetails
import com.android.billingclient.api.Purchase
import com.android.billingclient.api.PurchasesUpdatedListener
import com.android.billingclient.api.QueryProductDetailsParams
import com.android.billingclient.api.QueryPurchasesParams
import com.erraticgalaxy.supermikubros.audio.ChiptuneEngine
import com.erraticgalaxy.supermikubros.audio.SfxType
import com.erraticgalaxy.supermikubros.data.ShopManager
import com.erraticgalaxy.supermikubros.ui.BlockStyle
import com.erraticgalaxy.supermikubros.ui.RetroUi
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicBoolean

/**
 * Purchasable Diva Points (DP) packs & Remove Ads SKU catalog.
 * Register these exact Product IDs in Google Play Console -> Monetize -> In-app products
 * when publishing to Google Play Internal/Closed Testing or Production!
 */
enum class CoinPack(
    val sku: String,
    val title: String,
    val icon: String,
    val subtitle: String,
    val dpAmount: Int,
    val fallbackPrice: String,
    val badge: String?,
    val isConsumable: Boolean,
    val removesAds: Boolean = false
) {
    STARTER_500(
        sku = "dp_pack_starter",
        title = "Starter Pouch",
        icon = "🎵",
        subtitle = "500 💎 Diva Points",
        dpAmount = 500,
        fallbackPrice = "$0.99",
        badge = null,
        isConsumable = true
    ),
    POPSTAR_1500(
        sku = "dp_pack_popstar",
        title = "Pop Star Pack",
        icon = "⭐",
        subtitle = "1,500 💎 Diva Points (+50% Bonus)",
        dpAmount = 1500,
        fallbackPrice = "$2.49",
        badge = "POPULAR",
        isConsumable = true
    ),
    VIP_4000(
        sku = "dp_pack_vip",
        title = "Concert VIP Vault",
        icon = "👑",
        subtitle = "4,000 💎 Diva Points (+100% Bonus)",
        dpAmount = 4000,
        fallbackPrice = "$4.99",
        badge = "BEST VALUE",
        isConsumable = true
    ),
    REMOVE_ADS(
        sku = "remove_ads_forever",
        title = "Remove Banner & Stage Ads",
        icon = "🚫",
        subtitle = "Ad-Free Menus & Stages + 250 💎 Bonus",
        dpAmount = 250,
        fallbackPrice = "$3.99",
        badge = "ONE-TIME",
        isConsumable = false,
        removesAds = true
    );

    companion object {
        fun fromSku(sku: String?): CoinPack? = entries.firstOrNull { it.sku == sku }
    }
}

/**
 * Dual-mode Google Play Billing Controller:
 * - LIVE GOOGLE PLAY BILLING when installed via Google Play with active Play Console SKUs.
 * - SANDBOX TEST CHECKOUT when sideloaded during pre-alpha testing so you can test the
 *   complete coin-purchase flow, DP granting, and Remove Ads entitlement right away!
 */
object BillingManager : PurchasesUpdatedListener {

    private val mainHandler = Handler(Looper.getMainLooper())
    private val initialized = AtomicBoolean(false)

    private var appContext: Context? = null
    private var billingClient: BillingClient? = null
    private val liveProducts = ConcurrentHashMap<String, ProductDetails>()

    @Volatile var isPlayBillingConnected: Boolean = false
        private set
    @Volatile var billingStatusLabel: String = "SANDBOX TEST MODE"
        private set

    private var activePurchaseCallback: ((CoinPack, Boolean) -> Unit)? = null

    val isLiveStoreReady: Boolean
        get() = isPlayBillingConnected && liveProducts.isNotEmpty()

    fun initialize(context: Context) {
        if (!initialized.compareAndSet(false, true)) return
        val appCtx = context.applicationContext
        appContext = appCtx
        try {
            val client = BillingClient.newBuilder(appCtx)
                .setListener(this)
                .enablePendingPurchases(
                    PendingPurchasesParams.newBuilder()
                        .enableOneTimeProducts()
                        .build()
                )
                .build()
            billingClient = client
            startConnection()
        } catch (_: Throwable) {
            isPlayBillingConnected = false
            billingStatusLabel = "SANDBOX TEST MODE"
        }
    }

    private fun startConnection() {
        val client = billingClient ?: return
        try {
            client.startConnection(object : BillingClientStateListener {
                override fun onBillingSetupFinished(result: BillingResult) {
                    if (result.responseCode == BillingClient.BillingResponseCode.OK) {
                        isPlayBillingConnected = true
                        queryCatalog()
                        restoreExistingPurchases()
                    } else {
                        isPlayBillingConnected = false
                        billingStatusLabel = "SANDBOX TEST MODE (Play Billing code ${result.responseCode})"
                    }
                }

                override fun onBillingServiceDisconnected() {
                    isPlayBillingConnected = false
                }
            })
        } catch (_: Throwable) {
            isPlayBillingConnected = false
            billingStatusLabel = "SANDBOX TEST MODE"
        }
    }

    private fun queryCatalog() {
        val client = billingClient ?: return
        val productList = CoinPack.entries.map { pack ->
            QueryProductDetailsParams.Product.newBuilder()
                .setProductId(pack.sku)
                .setProductType(BillingClient.ProductType.INAPP)
                .build()
        }
        val params = QueryProductDetailsParams.newBuilder()
            .setProductList(productList)
            .build()
        client.queryProductDetailsAsync(params) { result, detailsList ->
            if (result.responseCode == BillingClient.BillingResponseCode.OK && detailsList.isNotEmpty()) {
                liveProducts.clear()
                for (d in detailsList) {
                    liveProducts[d.productId] = d
                }
                billingStatusLabel = "GOOGLE PLAY BILLING LIVE (${detailsList.size} SKUs)"
            } else {
                billingStatusLabel = "SANDBOX TEST MODE (No Play Console SKUs linked yet)"
            }
        }
    }

    fun getDisplayPrice(pack: CoinPack): String =
        liveProducts[pack.sku]?.oneTimePurchaseOfferDetails?.formattedPrice ?: pack.fallbackPrice

    fun restoreExistingPurchases(onDone: ((Int) -> Unit)? = null) {
        val client = billingClient
        val ctx = appContext
        if (client == null || ctx == null || !isPlayBillingConnected) {
            mainHandler.post { onDone?.invoke(0) }
            return
        }
        val params = QueryPurchasesParams.newBuilder()
            .setProductType(BillingClient.ProductType.INAPP)
            .build()
        client.queryPurchasesAsync(params) { result, purchases ->
            var restored = 0
            if (result.responseCode == BillingClient.BillingResponseCode.OK) {
                for (p in purchases) {
                    if (p.purchaseState == Purchase.PurchaseState.PURCHASED) {
                        if (p.products.contains(CoinPack.REMOVE_ADS.sku)) {
                            ShopManager(ctx).adsRemoved = true
                            restored++
                        }
                        handleLivePurchase(p, grantConsumable = false)
                    }
                }
            }
            mainHandler.post { onDone?.invoke(restored) }
        }
    }

    override fun onPurchasesUpdated(billingResult: BillingResult, purchases: MutableList<Purchase>?) {
        if (billingResult.responseCode == BillingClient.BillingResponseCode.OK && purchases != null) {
            for (purchase in purchases) {
                if (purchase.purchaseState == Purchase.PurchaseState.PURCHASED) {
                    handleLivePurchase(purchase, grantConsumable = true)
                }
            }
        } else if (billingResult.responseCode != BillingClient.BillingResponseCode.USER_CANCELED) {
            val ctx = appContext
            if (ctx != null) {
                mainHandler.post {
                    Toast.makeText(ctx, "Purchase did not complete (code ${billingResult.responseCode}).", Toast.LENGTH_SHORT).show()
                }
            }
        }
    }

    private fun handleLivePurchase(purchase: Purchase, grantConsumable: Boolean) {
        val client = billingClient ?: return
        val ctx = appContext ?: return
        val shop = ShopManager(ctx)

        for (sku in purchase.products) {
            val pack = CoinPack.fromSku(sku) ?: continue
            if (pack.isConsumable) {
                val consumeParams = ConsumeParams.newBuilder()
                    .setPurchaseToken(purchase.purchaseToken)
                    .build()
                client.consumeAsync(consumeParams) { res, _ ->
                    if (res.responseCode == BillingClient.BillingResponseCode.OK && grantConsumable) {
                        shop.addPoints(pack.dpAmount)
                        mainHandler.post {
                            ChiptuneEngine.playSfx(SfxType.SHOP_BUY)
                            activePurchaseCallback?.invoke(pack, true)
                        }
                    }
                }
            } else {
                if (!purchase.isAcknowledged) {
                    val ackParams = AcknowledgePurchaseParams.newBuilder()
                        .setPurchaseToken(purchase.purchaseToken)
                        .build()
                    client.acknowledgePurchase(ackParams) { res ->
                        if (res.responseCode == BillingClient.BillingResponseCode.OK) {
                            if (pack.removesAds) shop.adsRemoved = true
                            if (grantConsumable) shop.addPoints(pack.dpAmount)
                            mainHandler.post {
                                ChiptuneEngine.playSfx(SfxType.SHOP_BUY)
                                activePurchaseCallback?.invoke(pack, true)
                            }
                        }
                    }
                } else if (pack.removesAds) {
                    shop.adsRemoved = true
                }
            }
        }
    }

    /**
     * Launches the official Google Play Payment Sheet when live SKUs are available, or opens
     * a realistic Sandbox Test Checkout confirmation sheet during sideloaded pre-alpha testing!
     */
    fun launchPurchase(
        activity: Activity,
        pack: CoinPack,
        onComplete: (pack: CoinPack, success: Boolean) -> Unit
    ) {
        val shop = ShopManager(activity)
        if (!pack.isConsumable && pack.removesAds && shop.adsRemoved) {
            Toast.makeText(activity, "You already own Remove Ads!", Toast.LENGTH_SHORT).show()
            onComplete(pack, false)
            return
        }

        val liveDetails = liveProducts[pack.sku]
        val client = billingClient
        if (isPlayBillingConnected && client != null && liveDetails != null) {
            activePurchaseCallback = onComplete
            val flowParams = BillingFlowParams.newBuilder()
                .setProductDetailsParamsList(
                    listOf(
                        BillingFlowParams.ProductDetailsParams.newBuilder()
                            .setProductDetails(liveDetails)
                            .build()
                    )
                )
                .build()
            client.launchBillingFlow(activity, flowParams)
            return
        }

        // Sideloaded Pre-Alpha Test Run: Realistic Google Play Sandbox Checkout Sheet!
        showSandboxCheckoutSheet(activity, pack, onComplete)
    }

    private fun showSandboxCheckoutSheet(
        activity: Activity,
        pack: CoinPack,
        onComplete: (CoinPack, Boolean) -> Unit
    ) {
        val box = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(Color.parseColor("#111833"))
            setPadding(RetroUi.dp(activity, 16f), RetroUi.dp(activity, 14f), RetroUi.dp(activity, 16f), RetroUi.dp(activity, 12f))
        }
        box.addView(RetroUi.pillBadge(activity, "🧪 SANDBOX TEST RUN — NO REAL CHARGE", RetroUi.GOLD, 9.5f).apply {
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply {
                bottomMargin = RetroUi.dp(activity, 10f)
            }
        })
        box.addView(RetroUi.retroTitle(activity, "${pack.icon} ${pack.title}", 15f, RetroUi.MIKU_CYAN))
        box.addView(RetroUi.retroBody(activity, "${pack.subtitle}\nPrice: ${getDisplayPrice(pack)}\nSKU: ${pack.sku}", 11.5f, RetroUi.TEXT_WHITE).apply {
            setPadding(0, RetroUi.dp(activity, 6f), 0, RetroUi.dp(activity, 8f))
        })
        box.addView(
            RetroUi.retroBody(
                activity,
                "Payment method: Google Play Test Card •••• 4242\n(Automatically switches to real Google Play Billing once published to Play Console!)",
                9.5f,
                RetroUi.TEXT_MUTED
            )
        )

        AlertDialog.Builder(activity)
            .setTitle("Google Play Test Checkout")
            .setView(box)
            .setPositiveButton("✅ Approve Test Buy (${getDisplayPrice(pack)})") { _, _ ->
                val shop = ShopManager(activity)
                shop.addPoints(pack.dpAmount)
                if (pack.removesAds) {
                    shop.adsRemoved = true
                }
                ChiptuneEngine.playSfx(SfxType.SHOP_BUY)
                val msg = if (pack.removesAds) {
                    "🎉 Test Buy Approved! Ads Removed + ${pack.dpAmount} 💎 DP!"
                } else {
                    "🎉 Test Buy Approved! +${pack.dpAmount} 💎 DP added!"
                }
                Toast.makeText(activity, msg, Toast.LENGTH_LONG).show()
                onComplete(pack, true)
            }
            .setNeutralButton("❌ Simulate Decline") { _, _ ->
                Toast.makeText(activity, "Simulated payment declined — no DP granted.", Toast.LENGTH_SHORT).show()
                onComplete(pack, false)
            }
            .setNegativeButton("Cancel") { _, _ ->
                onComplete(pack, false)
            }
            .show()
    }

    /**
     * Full-featured Coin & Ad-Free Store Dialog launched from Diva Shop (or when short on DP).
     */
    fun showCoinStoreDialog(activity: Activity, onBalanceChanged: () -> Unit) {
        initialize(activity)
        val shop = ShopManager(activity)

        val root = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(Color.parseColor("#0D132B"))
            setPadding(RetroUi.dp(activity, 14f), RetroUi.dp(activity, 12f), RetroUi.dp(activity, 14f), RetroUi.dp(activity, 12f))
        }

        val statusBadge = RetroUi.pillBadge(
            activity,
            if (isLiveStoreReady) "💳 GOOGLE PLAY LIVE" else "🧪 TEST CHECKOUT READY (NO REAL CHARGE)",
            if (isLiveStoreReady) Color.parseColor("#4ADE80") else RetroUi.GOLD,
            9.5f
        ).apply {
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply {
                bottomMargin = RetroUi.dp(activity, 10f)
            }
        }
        root.addView(statusBadge)

        var dialogRef: AlertDialog? = null

        for (pack in CoinPack.entries) {
            val alreadyOwned = !pack.isConsumable && pack.removesAds && shop.adsRemoved
            val accent = when (pack) {
                CoinPack.STARTER_500 -> RetroUi.MIKU_TEAL
                CoinPack.POPSTAR_1500 -> RetroUi.MIKU_PINK
                CoinPack.VIP_4000 -> RetroUi.GOLD
                CoinPack.REMOVE_ADS -> Color.parseColor("#4ADE80")
            }

            val card = LinearLayout(activity).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                background = RetroUi.panelBackground(activity, Color.parseColor("#182042"), accent)
                setPadding(RetroUi.dp(activity, 10f), RetroUi.dp(activity, 9f), RetroUi.dp(activity, 10f), RetroUi.dp(activity, 9f))
                layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply {
                    bottomMargin = RetroUi.dp(activity, 8f)
                }
            }

            val info = LinearLayout(activity).apply {
                orientation = LinearLayout.VERTICAL
                layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply {
                    marginEnd = RetroUi.dp(activity, 8f)
                }
            }
            val titleRow = LinearLayout(activity).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
            }
            titleRow.addView(RetroUi.retroTitle(activity, "${pack.icon} ${pack.title}", 12f, accent))
            if (pack.badge != null) {
                titleRow.addView(RetroUi.pillBadge(activity, pack.badge, accent, 8f).apply {
                    layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply {
                        marginStart = RetroUi.dp(activity, 6f)
                    }
                })
            }
            info.addView(titleRow)
            info.addView(RetroUi.retroBody(activity, pack.subtitle, 10f, RetroUi.TEXT_WHITE))
            card.addView(info)

            val btnStyle = if (alreadyOwned) BlockStyle.CASTLE_STONE else if (pack == CoinPack.VIP_4000) BlockStyle.QUESTION_GOLD else BlockStyle.PIPE_EMERALD
            val btnLabel = if (alreadyOwned) "✓ OWNED" else getDisplayPrice(pack)
            card.addView(
                RetroUi.brickButton(activity, btnLabel, btnStyle, textSizeSp = 10.5f) {
                    launchPurchase(activity, pack) { _, ok ->
                        if (ok) {
                            onBalanceChanged()
                            dialogRef?.dismiss()
                        }
                    }
                }.apply { isEnabled = !alreadyOwned }
            )
            root.addView(card)
        }

        // Utility row: Restore Purchases + (in Test Mode) Reset Remove-Ads Test Flag
        val footerRow = LinearLayout(activity).apply {
            orientation = LinearLayout.HORIZONTAL
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply {
                topMargin = RetroUi.dp(activity, 4f)
            }
        }
        footerRow.addView(
            RetroUi.brickButton(activity, "🔄 RESTORE PURCHASES", BlockStyle.CASTLE_STONE, textSizeSp = 9f) {
                restoreExistingPurchases { count ->
                    onBalanceChanged()
                    Toast.makeText(
                        activity,
                        if (count > 0) "Restored $count purchase(s)!" else "No Play Store purchases to restore.",
                        Toast.LENGTH_SHORT
                    ).show()
                }
            }.apply {
                layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply {
                    marginEnd = RetroUi.dp(activity, 6f)
                }
            }
        )
        if (!isLiveStoreReady && shop.adsRemoved) {
            footerRow.addView(
                RetroUi.brickButton(activity, "🧪 RE-ENABLE TEST ADS", BlockStyle.DANGER_CRIMSON, textSizeSp = 9f) {
                    shop.adsRemoved = false
                    onBalanceChanged()
                    Toast.makeText(activity, "Test Ads re-enabled for testing!", Toast.LENGTH_SHORT).show()
                    dialogRef?.dismiss()
                }.apply {
                    layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
                }
            )
        }
        root.addView(footerRow)

        val scroll = ScrollView(activity).apply { addView(root) }
        dialogRef = AlertDialog.Builder(activity)
            .setTitle("💎 Diva Points Coin Store (Balance: ${shop.balance} DP)")
            .setView(scroll)
            .setPositiveButton("Close", null)
            .show()
    }
}
