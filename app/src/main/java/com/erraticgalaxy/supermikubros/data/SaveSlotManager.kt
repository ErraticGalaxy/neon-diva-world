package com.erraticgalaxy.supermikubros.data

import android.content.Context
import android.content.SharedPreferences
import com.erraticgalaxy.supermikubros.game.LevelLibrary
import com.erraticgalaxy.supermikubros.game.PowerState
import com.erraticgalaxy.supermikubros.model.PlayableCharacter
import org.json.JSONArray
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class SaveSlotData(
    val slotId: Int,
    val exists: Boolean = false,
    val characterId: String = PlayableCharacter.MIKU.id,
    val currentLevelIndex: Int = 0,
    val clearedMask: Int = 0,
    val score: Int = 0,
    val coins: Int = 0,
    val lives: Int = 3,
    val powerName: String = PowerState.SMALL.name,
    val starMasks: IntArray = IntArray(LevelLibrary.LEVEL_COUNT),
    val bestScores: IntArray = IntArray(LevelLibrary.LEVEL_COUNT),
    val updatedAtMs: Long = 0L
) {
    val character: PlayableCharacter
        get() = PlayableCharacter.fromId(characterId)

    val powerState: PowerState
        get() = PowerState.entries.firstOrNull { it.name == powerName } ?: PowerState.SMALL

    val clearedCount: Int
        get() = Integer.bitCount(clearedMask)

    val totalStarCoins: Int
        get() = starMasks.sumOf { Integer.bitCount(it and 0b111) }

    val currentWorldCode: String
        get() = LevelLibrary.allLevelsMeta
            .getOrNull(currentLevelIndex.coerceIn(0, LevelLibrary.LEVEL_COUNT - 1))
            ?.worldCode ?: "1-1"

    fun isLevelCleared(levelIndex: Int): Boolean {
        if (levelIndex !in 0 until LevelLibrary.LEVEL_COUNT) return false
        return (clearedMask and (1 shl levelIndex)) != 0
    }

    fun getStarMask(levelIndex: Int): Int =
        if (levelIndex in starMasks.indices) (starMasks[levelIndex] and 0b111) else 0

    fun getBestScore(levelIndex: Int): Int =
        if (levelIndex in bestScores.indices) bestScores[levelIndex] else 0

    fun formattedTimestamp(): String {
        if (updatedAtMs <= 0L) return "Just created"
        return try {
            SimpleDateFormat("MMM d, h:mm a", Locale.US).format(Date(updatedAtMs))
        } catch (_: Throwable) {
            "Saved"
        }
    }

    fun toJsonString(): String {
        val obj = JSONObject()
        obj.put("slotId", slotId)
        obj.put("exists", exists)
        obj.put("characterId", characterId)
        obj.put("currentLevelIndex", currentLevelIndex)
        obj.put("clearedMask", clearedMask)
        obj.put("score", score)
        obj.put("coins", coins)
        obj.put("lives", lives)
        obj.put("powerName", powerName)
        obj.put("updatedAtMs", updatedAtMs)

        val starsArr = JSONArray()
        for (i in 0 until LevelLibrary.LEVEL_COUNT) {
            starsArr.put(if (i < starMasks.size) starMasks[i] else 0)
        }
        obj.put("starMasks", starsArr)

        val scoresArr = JSONArray()
        for (i in 0 until LevelLibrary.LEVEL_COUNT) {
            scoresArr.put(if (i < bestScores.size) bestScores[i] else 0)
        }
        obj.put("bestScores", scoresArr)
        return obj.toString()
    }

    companion object {
        fun fromJsonString(slotId: Int, json: String?): SaveSlotData {
            if (json.isNullOrBlank()) return SaveSlotData(slotId = slotId, exists = false)
            return try {
                val obj = JSONObject(json)
                val stars = IntArray(LevelLibrary.LEVEL_COUNT)
                val starsArr = obj.optJSONArray("starMasks")
                if (starsArr != null) {
                    for (i in 0 until minOf(stars.size, starsArr.length())) {
                        stars[i] = starsArr.optInt(i, 0) and 0b111
                    }
                }
                val scores = IntArray(LevelLibrary.LEVEL_COUNT)
                val scoresArr = obj.optJSONArray("bestScores")
                if (scoresArr != null) {
                    for (i in 0 until minOf(scores.size, scoresArr.length())) {
                        scores[i] = scoresArr.optInt(i, 0)
                    }
                }
                SaveSlotData(
                    slotId = slotId,
                    exists = obj.optBoolean("exists", true),
                    characterId = obj.optString("characterId", PlayableCharacter.MIKU.id),
                    currentLevelIndex = obj.optInt("currentLevelIndex", 0).coerceIn(0, LevelLibrary.LEVEL_COUNT - 1),
                    clearedMask = obj.optInt("clearedMask", 0),
                    score = obj.optInt("score", 0),
                    coins = obj.optInt("coins", 0),
                    lives = obj.optInt("lives", 3).coerceAtLeast(1),
                    powerName = obj.optString("powerName", PowerState.SMALL.name),
                    starMasks = stars,
                    bestScores = scores,
                    updatedAtMs = obj.optLong("updatedAtMs", 0L)
                )
            } catch (_: Throwable) {
                SaveSlotData(slotId = slotId, exists = false)
            }
        }
    }
}

/**
 * Manages 3 persistent Nintendo-style adventure save slots (Slot 1..3) with New, Load, Auto-Save, and Delete.
 */
class SaveSlotManager(context: Context) {

    private val prefs: SharedPreferences =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    var activeSlotId: Int
        get() = prefs.getInt(KEY_ACTIVE_SLOT, 1).coerceIn(1, SLOT_COUNT)
        set(value) = prefs.edit().putInt(KEY_ACTIVE_SLOT, value.coerceIn(1, SLOT_COUNT)).apply()

    fun loadSlot(slotId: Int): SaveSlotData {
        val clamped = slotId.coerceIn(1, SLOT_COUNT)
        return SaveSlotData.fromJsonString(clamped, prefs.getString(slotKey(clamped), null))
    }

    fun loadAllSlots(): List<SaveSlotData> = (1..SLOT_COUNT).map { loadSlot(it) }

    fun hasAnySave(): Boolean = loadAllSlots().any { it.exists }

    fun firstEmptySlotId(): Int? = loadAllSlots().firstOrNull { !it.exists }?.slotId

    fun createNewSave(
        slotId: Int,
        character: PlayableCharacter,
        startingLives: Int
    ): SaveSlotData {
        val clamped = slotId.coerceIn(1, SLOT_COUNT)
        val fresh = SaveSlotData(
            slotId = clamped,
            exists = true,
            characterId = character.id,
            currentLevelIndex = 0,
            clearedMask = 0,
            score = 0,
            coins = 0,
            lives = startingLives.coerceAtLeast(1),
            powerName = PowerState.SMALL.name,
            starMasks = IntArray(LevelLibrary.LEVEL_COUNT),
            bestScores = IntArray(LevelLibrary.LEVEL_COUNT),
            updatedAtMs = System.currentTimeMillis()
        )
        saveSlot(fresh)
        activeSlotId = clamped
        return fresh
    }

    fun saveSlot(data: SaveSlotData) {
        val clamped = data.slotId.coerceIn(1, SLOT_COUNT)
        val stamped = data.copy(
            slotId = clamped,
            exists = true,
            updatedAtMs = if (data.updatedAtMs > 0L) data.updatedAtMs else System.currentTimeMillis()
        )
        prefs.edit().putString(slotKey(clamped), stamped.toJsonString()).apply()
    }

    fun deleteSlot(slotId: Int) {
        val clamped = slotId.coerceIn(1, SLOT_COUNT)
        prefs.edit().remove(slotKey(clamped)).apply()
        if (activeSlotId == clamped) {
            val fallback = loadAllSlots().firstOrNull { it.exists }?.slotId ?: 1
            activeSlotId = fallback
        }
    }

    fun updateFromGameplay(
        slotId: Int,
        character: PlayableCharacter,
        levelIndex: Int,
        score: Int,
        coins: Int,
        lives: Int,
        power: PowerState,
        levelCleared: Boolean,
        starMaskForLevel: Int
    ): SaveSlotData {
        val existing = loadSlot(slotId)
        val lvl = levelIndex.coerceIn(0, LevelLibrary.LEVEL_COUNT - 1)
        val stars = existing.starMasks.copyOf(LevelLibrary.LEVEL_COUNT)
        stars[lvl] = (stars[lvl] or starMaskForLevel) and 0b111

        val bests = existing.bestScores.copyOf(LevelLibrary.LEVEL_COUNT)
        if (score > bests[lvl]) bests[lvl] = score

        val newClearedMask = if (levelCleared) (existing.clearedMask or (1 shl lvl)) else existing.clearedMask
        val nextResumeLevel = if (levelCleared) {
            (lvl + 1).coerceAtMost(LevelLibrary.LEVEL_COUNT - 1)
        } else {
            maxOf(existing.currentLevelIndex, lvl)
        }

        val updated = existing.copy(
            slotId = slotId.coerceIn(1, SLOT_COUNT),
            exists = true,
            characterId = character.id,
            currentLevelIndex = nextResumeLevel,
            clearedMask = newClearedMask,
            score = score,
            coins = coins,
            lives = lives.coerceAtLeast(1),
            powerName = power.name,
            starMasks = stars,
            bestScores = bests,
            updatedAtMs = System.currentTimeMillis()
        )
        saveSlot(updated)
        return updated
    }

    private fun slotKey(slotId: Int): String = "save_slot_$slotId"

    companion object {
        const val SLOT_COUNT = 3
        private const val PREFS_NAME = "super_miku_girls_saves"
        private const val KEY_ACTIVE_SLOT = "active_slot_id"
    }
}
