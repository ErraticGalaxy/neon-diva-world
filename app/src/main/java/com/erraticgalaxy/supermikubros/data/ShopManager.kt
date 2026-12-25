package com.erraticgalaxy.supermikubros.data

import android.content.Context
import android.content.SharedPreferences
import com.erraticgalaxy.supermikubros.audio.ChiptuneEngine
import com.erraticgalaxy.supermikubros.graphics.Cosmetics
import com.erraticgalaxy.supermikubros.graphics.PixelArtSprites
import com.erraticgalaxy.supermikubros.ui.RetroUi
import com.erraticgalaxy.supermikubros.ui.UiTheme

/**
 * Diva Shop wallet + inventory. The Diva Points wallet is global (shared across all save slots)
 * so points earned in mini-games and any save file can be spent on cosmetics everywhere.
 */
class ShopManager(context: Context) {

    private val prefs: SharedPreferences =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    init {
        if (!prefs.getBoolean(KEY_WELCOME_GRANTED, false)) {
            prefs.edit()
                .putBoolean(KEY_WELCOME_GRANTED, true)
                .putInt(KEY_BALANCE, prefs.getInt(KEY_BALANCE, 0) + DivaPoints.WELCOME_BONUS)
                .apply()
        }
    }

    val balance: Int
        get() = prefs.getInt(KEY_BALANCE, 0).coerceAtLeast(0)

    val lifetimeEarned: Int
        get() = prefs.getInt(KEY_LIFETIME, 0)

    fun addPoints(amount: Int) {
        if (amount <= 0) return
        prefs.edit()
            .putInt(KEY_BALANCE, balance + amount)
            .putInt(KEY_LIFETIME, lifetimeEarned + amount)
            .apply()
    }

    private val ownedIds: Set<String>
        get() = prefs.getStringSet(KEY_OWNED, emptySet()) ?: emptySet()

    fun isOwned(item: ShopItem): Boolean = item.price == 0 || ownedIds.contains(item.id)

    fun ownedCount(): Int = ShopItem.entries.count { isOwned(it) }

    sealed class PurchaseResult {
        object Success : PurchaseResult()
        object AlreadyOwned : PurchaseResult()
        data class NotEnoughPoints(val missing: Int) : PurchaseResult()
    }

    fun purchase(item: ShopItem): PurchaseResult {
        if (isOwned(item)) return PurchaseResult.AlreadyOwned
        val bal = balance
        if (bal < item.price) return PurchaseResult.NotEnoughPoints(item.price - bal)
        val newOwned = HashSet(ownedIds).apply { add(item.id) }
        prefs.edit()
            .putInt(KEY_BALANCE, bal - item.price)
            .putStringSet(KEY_OWNED, newOwned)
            .apply()
        return PurchaseResult.Success
    }

    // --- Equip slots ---
    private fun slotKey(category: ShopCategory) = "equipped_${category.name.lowercase()}"

    fun equipped(category: ShopCategory): ShopItem? {
        val item = ShopItem.fromId(prefs.getString(slotKey(category), null))
        return if (item != null && isOwned(item)) item else null
    }

    fun equip(item: ShopItem) {
        if (!isOwned(item) || item.category == ShopCategory.SONGS) return
        prefs.edit().putString(slotKey(item.category), item.id).apply()
    }

    fun unequip(category: ShopCategory) {
        prefs.edit().remove(slotKey(category)).apply()
    }

    var menuSong: ShopItem?
        get() = ShopItem.fromId(prefs.getString(KEY_MENU_SONG, null))?.takeIf { isOwned(it) && it.music != null }
        set(value) = prefs.edit().putString(KEY_MENU_SONG, value?.id).apply()

    var stageSong: ShopItem?
        get() = ShopItem.fromId(prefs.getString(KEY_STAGE_SONG, null))?.takeIf { isOwned(it) && it.music != null }
        set(value) = prefs.edit().putString(KEY_STAGE_SONG, value?.id).apply()

    var adsRemoved: Boolean
        get() = prefs.getBoolean(KEY_ADS_REMOVED, false)
        set(value) = prefs.edit().putBoolean(KEY_ADS_REMOVED, value).apply()

    fun currentCosmetics(): Cosmetics = Cosmetics(
        accessoryId = equipped(ShopCategory.ACCESSORIES)?.id,
        dyeId = equipped(ShopCategory.DYES)?.id,
        trailId = equipped(ShopCategory.TRAILS)?.id
    )

    /** Pushes equipped items into the live renderer, synth and UI theme. */
    fun applyToRuntime() {
        PixelArtSprites.activeCosmetics = currentCosmetics()
        ChiptuneEngine.menuMusicOverride = menuSong?.music
        ChiptuneEngine.stageMusicOverride = stageSong?.music
        RetroUi.theme = UiTheme.fromShopItem(equipped(ShopCategory.THEMES))
    }

    companion object {
        private const val PREFS_NAME = "super_miku_girls_shop"
        private const val KEY_BALANCE = "diva_points"
        private const val KEY_LIFETIME = "diva_points_lifetime"
        private const val KEY_OWNED = "owned_items"
        private const val KEY_WELCOME_GRANTED = "welcome_bonus_granted"
        private const val KEY_MENU_SONG = "menu_song"
        private const val KEY_STAGE_SONG = "stage_song"
        private const val KEY_ADS_REMOVED = "ads_removed"
    }
}
