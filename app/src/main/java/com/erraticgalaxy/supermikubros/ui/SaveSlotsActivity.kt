package com.erraticgalaxy.supermikubros.ui

import android.app.AlertDialog
import android.content.Intent
import android.graphics.Color
import android.graphics.drawable.BitmapDrawable
import android.os.Bundle
import android.view.Gravity
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import com.erraticgalaxy.supermikubros.data.SaveSlotData
import com.erraticgalaxy.supermikubros.data.SaveSlotManager
import com.erraticgalaxy.supermikubros.data.SettingsManager
import com.erraticgalaxy.supermikubros.game.LevelLibrary
import com.erraticgalaxy.supermikubros.graphics.PixelArtSprites
import com.erraticgalaxy.supermikubros.graphics.SpritePose

/**
 * 3-Slot Adventure Save Screen supporting New Game, Load Game, World Jump, and Delete Save!
 */
class SaveSlotsActivity : AppCompatActivity() {

    private lateinit var settings: SettingsManager
    private lateinit var saveManager: SaveSlotManager
    private lateinit var rootLayout: LinearLayout
    private lateinit var slotsContainer: LinearLayout
    private var mode: String = MODE_LOAD

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        settings = SettingsManager(this)
        saveManager = SaveSlotManager(this)
        RetroUi.syncAudioSettings(this)
        mode = intent.getStringExtra(EXTRA_MODE) ?: MODE_LOAD

        rootLayout = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = RetroUi.screenGradientBg()
            setPadding(RetroUi.dp(context, 18f), RetroUi.dp(context, 12f), RetroUi.dp(context, 18f), RetroUi.dp(context, 12f))
        }
        val root = rootLayout

        val isNewMode = mode == MODE_NEW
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
            RetroUi.retroTitle(
                this,
                if (isNewMode) "★ NEW GAME — PICK A SAVE SLOT" else "💾 LOAD GAME — SAVED FILES",
                18f,
                if (isNewMode) RetroUi.GOLD else RetroUi.MIKU_TEAL
            ).apply {
                layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
            }
        )
        header.addView(
            RetroUi.pillBadge(
                this,
                "DIVA: ${settings.selectedCharacter.shortName}",
                settings.selectedCharacter.hairColor,
                10f
            )
        )
        root.addView(header)

        val scroll = ScrollView(this).apply {
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f)
        }
        slotsContainer = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
        }
        scroll.addView(slotsContainer)
        root.addView(scroll)

        setContentView(root)
        RetroUi.applyImmersiveFullscreen(this)
    }

    override fun onResume() {
        super.onResume()
        RetroUi.applyImmersiveFullscreen(this)
        RetroUi.syncAudioSettings(this)
        rootLayout.background = RetroUi.screenGradientBg()
        renderSlots()
    }

    private fun renderSlots() {
        slotsContainer.removeAllViews()
        val slots = saveManager.loadAllSlots()
        val isNewMode = mode == MODE_NEW

        if (!isNewMode && slots.none { it.exists }) {
            val emptyCard = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                gravity = Gravity.CENTER
                background = RetroUi.panelBackground(context, Color.parseColor("#E6161E3D"), RetroUi.MIKU_PINK)
                setPadding(RetroUi.dp(context, 22f), RetroUi.dp(context, 20f), RetroUi.dp(context, 22f), RetroUi.dp(context, 20f))
                layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply {
                    bottomMargin = RetroUi.dp(context, 12f)
                }
                addView(RetroUi.retroTitle(context, "NO SAVED GAMES YET!", 16f, RetroUi.GOLD).apply {
                    gravity = Gravity.CENTER
                })
                addView(RetroUi.retroBody(context, "Start a New Game in any slot below to begin your 8-stage adventure.", 11.5f, RetroUi.TEXT_MUTED).apply {
                    gravity = Gravity.CENTER
                    setPadding(0, RetroUi.dp(context, 6f), 0, RetroUi.dp(context, 12f))
                })
                addView(RetroUi.brickButton(context, "▶ START NEW GAME IN SLOT 1", BlockStyle.QUESTION_GOLD, textSizeSp = 13f) {
                    startFreshSlot(1)
                })
            }
            slotsContainer.addView(emptyCard)
        }

        for (slot in slots) {
            slotsContainer.addView(buildSlotCard(slot, isNewMode))
        }
    }

    private fun buildSlotCard(slot: SaveSlotData, isNewMode: Boolean): LinearLayout {
        val accent = if (slot.exists) slot.character.hairColor else Color.parseColor("#64748B")
        return LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            background = RetroUi.panelBackground(context, Color.parseColor("#E8141C3A"), accent)
            setPadding(RetroUi.dp(context, 14f), RetroUi.dp(context, 12f), RetroUi.dp(context, 14f), RetroUi.dp(context, 12f))
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply {
                bottomMargin = RetroUi.dp(context, 10f)
            }

            // Crisp Diva Pixel Portrait (or dim Miku silhouette if empty)
            val portrait = ImageView(context).apply {
                val ch = if (slot.exists) slot.character else settings.selectedCharacter
                val bmp = PixelArtSprites.getCrispUiCharacterBitmap(ch, SpritePose.IDLE, facingRight = true, firePower = false)
                val drawable = BitmapDrawable(resources, bmp).apply {
                    setFilterBitmap(false)
                    paint.isFilterBitmap = false
                    paint.isAntiAlias = false
                    alpha = if (slot.exists) 255 else 90
                }
                setImageDrawable(drawable)
                scaleType = ImageView.ScaleType.FIT_CENTER
                layoutParams = LinearLayout.LayoutParams(RetroUi.dp(context, 56f), RetroUi.dp(context, 64f)).apply {
                    marginEnd = RetroUi.dp(context, 14f)
                }
            }
            addView(portrait)

            // Middle metadata column
            val infoCol = LinearLayout(context).apply {
                orientation = LinearLayout.VERTICAL
                layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply {
                    marginEnd = RetroUi.dp(context, 10f)
                }
            }
            if (slot.exists) {
                infoCol.addView(
                    RetroUi.retroTitle(
                        context,
                        "SLOT ${slot.slotId} • ${slot.character.displayName.uppercase()}",
                        14f,
                        accent
                    )
                )
                infoCol.addView(
                    RetroUi.retroBody(
                        context,
                        "WORLD ${slot.currentWorldCode}  •  CLEARED ${slot.clearedCount}/${LevelLibrary.LEVEL_COUNT}  •  ★ ${slot.totalStarCoins}/${LevelLibrary.LEVEL_COUNT * 3}",
                        10.5f,
                        RetroUi.GOLD
                    ).apply {
                        setPadding(0, RetroUi.dp(context, 3f), 0, RetroUi.dp(context, 2f))
                    }
                )
                infoCol.addView(
                    RetroUi.retroBody(
                        context,
                        "SCORE ${String.format("%06d", slot.score)}  •  ♥ x${slot.lives}  •  ${slot.formattedTimestamp()}",
                        10f,
                        RetroUi.TEXT_MUTED
                    )
                )
            } else {
                infoCol.addView(RetroUi.retroTitle(context, "SLOT ${slot.slotId} — EMPTY", 14f, RetroUi.TEXT_WHITE))
                infoCol.addView(
                    RetroUi.retroBody(
                        context,
                        "Ready for a fresh adventure with ${settings.selectedCharacter.displayName} (World 1-1)",
                        10.5f,
                        RetroUi.TEXT_MUTED
                    ).apply {
                        setPadding(0, RetroUi.dp(context, 3f), 0, 0)
                    }
                )
            }
            addView(infoCol)

            // Right Action Buttons
            val btnCol = LinearLayout(context).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
            }

            if (isNewMode) {
                if (slot.exists) {
                    btnCol.addView(
                        RetroUi.brickButton(context, "↻ NEW", BlockStyle.QUESTION_GOLD, textSizeSp = 11f) {
                            confirmOverwrite(slot)
                        }.apply {
                            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply {
                                marginEnd = RetroUi.dp(context, 8f)
                            }
                        }
                    )
                    btnCol.addView(
                        RetroUi.brickButton(context, "🗑", BlockStyle.DANGER_CRIMSON, textSizeSp = 11f) {
                            confirmDelete(slot)
                        }
                    )
                } else {
                    btnCol.addView(
                        RetroUi.brickButton(context, "▶ START", BlockStyle.QUESTION_GOLD, textSizeSp = 12f) {
                            startFreshSlot(slot.slotId)
                        }
                    )
                }
            } else {
                if (slot.exists) {
                    btnCol.addView(
                        RetroUi.brickButton(context, "▶ LOAD", BlockStyle.QUESTION_GOLD, textSizeSp = 11.5f) {
                            launchSavedSlot(slot)
                        }.apply {
                            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply {
                                marginEnd = RetroUi.dp(context, 7f)
                            }
                        }
                    )
                    btnCol.addView(
                        RetroUi.brickButton(context, "🗺", BlockStyle.MARIO_BRICK_TEAL, textSizeSp = 11.5f) {
                            saveManager.activeSlotId = slot.slotId
                            settings.selectedCharacter = slot.character
                            startActivity(Intent(this@SaveSlotsActivity, WorldSelectActivity::class.java))
                            finish()
                        }.apply {
                            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply {
                                marginEnd = RetroUi.dp(context, 7f)
                            }
                        }
                    )
                    btnCol.addView(
                        RetroUi.brickButton(context, "🗑", BlockStyle.DANGER_CRIMSON, textSizeSp = 11.5f) {
                            confirmDelete(slot)
                        }
                    )
                } else {
                    btnCol.addView(
                        RetroUi.brickButton(context, "+ NEW", BlockStyle.MARIO_BRICK_PINK, textSizeSp = 11f) {
                            startFreshSlot(slot.slotId)
                        }
                    )
                }
            }
            addView(btnCol)
        }
    }

    private fun startFreshSlot(slotId: Int) {
        val fresh = saveManager.createNewSave(
            slotId = slotId,
            character = settings.selectedCharacter,
            startingLives = settings.difficulty.startingLives
        )
        launchSavedSlot(fresh)
    }

    private fun launchSavedSlot(slot: SaveSlotData) {
        saveManager.activeSlotId = slot.slotId
        settings.selectedCharacter = slot.character
        val intent = Intent(this, GameActivity::class.java).apply {
            putExtra(GameActivity.EXTRA_SAVE_SLOT_ID, slot.slotId)
            putExtra(GameActivity.EXTRA_LEVEL_INDEX, slot.currentLevelIndex)
            putExtra(GameActivity.EXTRA_RESUME_SAVE, true)
        }
        startActivity(intent)
        finish()
    }

    private fun confirmOverwrite(slot: SaveSlotData) {
        AlertDialog.Builder(this)
            .setTitle("Overwrite Save Slot ${slot.slotId}?")
            .setMessage("This will erase ${slot.character.displayName}'s progress (World ${slot.currentWorldCode}, ★ ${slot.totalStarCoins} Star Notes) and start a fresh New Game.")
            .setPositiveButton("Overwrite") { _, _ ->
                startFreshSlot(slot.slotId)
            }
            .setNegativeButton("Cancel", null)
            .show()
    }

    private fun confirmDelete(slot: SaveSlotData) {
        AlertDialog.Builder(this)
            .setTitle("Delete Save Slot ${slot.slotId}?")
            .setMessage("Permanently delete ${slot.character.displayName}'s save (World ${slot.currentWorldCode}, Score ${slot.score})? This cannot be undone.")
            .setPositiveButton("Delete") { _, _ ->
                saveManager.deleteSlot(slot.slotId)
                Toast.makeText(this, "Save Slot ${slot.slotId} deleted.", Toast.LENGTH_SHORT).show()
                renderSlots()
            }
            .setNegativeButton("Cancel", null)
            .show()
    }

    companion object {
        const val EXTRA_MODE = "save_slots_mode"
        const val MODE_NEW = "new"
        const val MODE_LOAD = "load"
    }
}
