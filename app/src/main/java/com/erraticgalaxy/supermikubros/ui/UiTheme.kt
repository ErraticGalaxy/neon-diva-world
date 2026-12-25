package com.erraticgalaxy.supermikubros.ui

import android.graphics.Color
import com.erraticgalaxy.supermikubros.data.ShopItem

/** Unlockable UI themes purchased in the Diva Shop. */
enum class UiTheme(
    val shopItem: ShopItem,
    val bgTop: Int,
    val bgMid: Int,
    val bgBottom: Int,
    val panelFill: Int,
    val accent: Int,
    val scrimTop: Int,
    val scrimMid: Int,
    val scrimBottom: Int
) {
    CLASSIC(
        shopItem = ShopItem.THEME_CLASSIC,
        bgTop = Color.parseColor("#0B0F26"),
        bgMid = Color.parseColor("#18214F"),
        bgBottom = Color.parseColor("#2A1245"),
        panelFill = Color.parseColor("#E8141B36"),
        accent = Color.parseColor("#39C5BB"),
        scrimTop = Color.parseColor("#B8080B20"),
        scrimMid = Color.parseColor("#6E101638"),
        scrimBottom = Color.parseColor("#D6080B1D")
    ),
    SAKURA(
        shopItem = ShopItem.THEME_SAKURA,
        bgTop = Color.parseColor("#2D0F24"),
        bgMid = Color.parseColor("#541B3F"),
        bgBottom = Color.parseColor("#3A1432"),
        panelFill = Color.parseColor("#EB2B1228"),
        accent = Color.parseColor("#F472B6"),
        scrimTop = Color.parseColor("#BD290B20"),
        scrimMid = Color.parseColor("#6E4A1638"),
        scrimBottom = Color.parseColor("#DA260A1E")
    ),
    CRIMSON(
        shopItem = ShopItem.THEME_CRIMSON,
        bgTop = Color.parseColor("#260A12"),
        bgMid = Color.parseColor("#4D1122"),
        bgBottom = Color.parseColor("#1E0914"),
        panelFill = Color.parseColor("#EB290E18"),
        accent = Color.parseColor("#FB7185"),
        scrimTop = Color.parseColor("#BD240810"),
        scrimMid = Color.parseColor("#6E450F1E"),
        scrimBottom = Color.parseColor("#DA1E070E")
    ),
    GALAXY(
        shopItem = ShopItem.THEME_GALAXY,
        bgTop = Color.parseColor("#0D0726"),
        bgMid = Color.parseColor("#27145E"),
        bgBottom = Color.parseColor("#130938"),
        panelFill = Color.parseColor("#EB170E3A"),
        accent = Color.parseColor("#A78BFA"),
        scrimTop = Color.parseColor("#BD0B0622"),
        scrimMid = Color.parseColor("#6E241154"),
        scrimBottom = Color.parseColor("#DA0F072B")
    ),
    SNOW(
        shopItem = ShopItem.THEME_SNOW,
        bgTop = Color.parseColor("#0B2038"),
        bgMid = Color.parseColor("#163E66"),
        bgBottom = Color.parseColor("#0E2947"),
        panelFill = Color.parseColor("#EB102642"),
        accent = Color.parseColor("#7DD3FC"),
        scrimTop = Color.parseColor("#BD091C32"),
        scrimMid = Color.parseColor("#6E13365A"),
        scrimBottom = Color.parseColor("#DA0B203A")
    );

    val gradientColors: IntArray
        get() = intArrayOf(bgTop, bgMid, bgBottom)

    val scrimColors: IntArray
        get() = intArrayOf(scrimTop, scrimMid, scrimBottom)

    companion object {
        fun fromShopItem(item: ShopItem?): UiTheme =
            entries.firstOrNull { it.shopItem == item } ?: CLASSIC
    }
}
