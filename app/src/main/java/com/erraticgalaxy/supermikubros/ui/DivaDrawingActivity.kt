package com.erraticgalaxy.supermikubros.ui

import android.app.AlertDialog
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.widget.Button
import android.widget.FrameLayout
import android.widget.HorizontalScrollView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import com.erraticgalaxy.supermikubros.audio.ChiptuneEngine
import com.erraticgalaxy.supermikubros.audio.MusicTrack
import com.erraticgalaxy.supermikubros.audio.SfxType
import com.erraticgalaxy.supermikubros.data.SettingsManager
import com.erraticgalaxy.supermikubros.data.ShopManager
import com.erraticgalaxy.supermikubros.studio.ColoringPage
import com.erraticgalaxy.supermikubros.studio.LiveLesson
import com.erraticgalaxy.supermikubros.studio.StudioCanvasView
import com.erraticgalaxy.supermikubros.studio.StudioDialogs
import com.erraticgalaxy.supermikubros.studio.StudioPalette
import com.erraticgalaxy.supermikubros.studio.StudioPaper
import com.erraticgalaxy.supermikubros.studio.StudioStamp
import com.erraticgalaxy.supermikubros.studio.StudioTool
import com.erraticgalaxy.supermikubros.studio.SymmetryMode
import java.io.File
import java.io.FileOutputStream

/**
 * Diva Studio Pro 2.0 — PENUP-inspired Multi-Layer Coloring Book, Live Drawing Academy & Pro Art Studio!
 * Cleanly powered by modular engine classes in `com.erraticgalaxy.supermikubros.studio`.
 */
class DivaDrawingActivity : AppCompatActivity() {

    private lateinit var settings: SettingsManager
    private lateinit var shop: ShopManager
    private lateinit var canvasView: StudioCanvasView
    private lateinit var toolsContainer: LinearLayout
    private lateinit var paletteContainer: LinearLayout

    private lateinit var pageBtn: Button
    private lateinit var lessonBtn: Button
    private lateinit var zoomBtn: Button
    private lateinit var symBtn: Button
    private lateinit var layersBtn: Button
    private lateinit var brushBtn: Button
    private lateinit var paperBtn: Button
    private lateinit var stampBtn: Button
    private lateinit var activeColorSwatch: View

    // Floating PENUP Live Drawing Guide Bar
    private lateinit var lessonBanner: LinearLayout
    private lateinit var lessonStepText: TextView

    private var activePalette: StudioPalette = StudioPalette.VOCALOID_NEON
    private val recentColors = ArrayList<Int>(8)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        settings = SettingsManager(this)
        shop = ShopManager(this)
        RetroUi.syncAudioSettings(this)

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = RetroUi.screenGradientBg()
            setPadding(RetroUi.dp(context, 8f), RetroUi.dp(context, 6f), RetroUi.dp(context, 8f), RetroUi.dp(context, 6f))
        }

        // ==================== TOP STUDIO TOOLBAR (Scrollable for phones & tablets) ====================
        val topScroll = HorizontalScrollView(this).apply {
            isHorizontalScrollBarEnabled = false
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply {
                bottomMargin = RetroUi.dp(context, 6f)
            }
        }
        val topBar = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }

        fun topBtn(label: String, style: BlockStyle, onClick: () -> Unit): Button =
            RetroUi.brickButton(this, label, style, textSizeSp = 9f, onClick = onClick).apply {
                layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply {
                    marginEnd = RetroUi.dp(context, 5f)
                }
            }

        topBar.addView(topBtn("◀ EXIT", BlockStyle.CASTLE_STONE) { finish() })

        pageBtn = topBtn("📖 PAGES", BlockStyle.MARIO_BRICK_PINK) { showColoringPagesPicker() }
        topBar.addView(pageBtn)

        lessonBtn = topBtn("🎓 LIVE DRAW", BlockStyle.QUESTION_GOLD) { showLiveLessonPicker() }
        topBar.addView(lessonBtn)

        topBar.addView(topBtn("↶", BlockStyle.CASTLE_STONE) {
            if (canvasView.undo()) ChiptuneEngine.playSfx(SfxType.MENU_MOVE)
        })
        topBar.addView(topBtn("↷", BlockStyle.CASTLE_STONE) {
            if (canvasView.redo()) ChiptuneEngine.playSfx(SfxType.MENU_MOVE)
        })

        zoomBtn = topBtn("🔍 100%", BlockStyle.CASTLE_STONE) {
            canvasView.resetZoom()
            ChiptuneEngine.playSfx(SfxType.MENU_MOVE)
        }
        topBar.addView(zoomBtn)

        symBtn = topBtn(SymmetryMode.OFF.shortIcon, BlockStyle.CASTLE_STONE) {
            val all = SymmetryMode.entries
            val next = all[(canvasView.brush.symmetry.ordinal + 1) % all.size]
            canvasView.brush.symmetry = next
            symBtn.text = next.shortIcon
            canvasView.invalidate()
            ChiptuneEngine.playSfx(SfxType.MENU_MOVE)
            Toast.makeText(this, "Symmetry: ${next.label}", Toast.LENGTH_SHORT).show()
        }
        topBar.addView(symBtn)

        layersBtn = topBtn("📚 L1", BlockStyle.MARIO_BRICK_TEAL) {
            StudioDialogs.showLayerManagerDialog(this, canvasView) { refreshHudLabels() }
        }
        topBar.addView(layersBtn)

        topBar.addView(topBtn("🎬 REPLAY", BlockStyle.MARIO_BRICK_PINK) {
            StudioDialogs.showTimelapseReplayDialog(this, canvasView)
        })
        topBar.addView(topBtn("💾 SAVE", BlockStyle.PIPE_EMERALD) { saveArtwork() })
        topBar.addView(topBtn("🖼 GALLERY", BlockStyle.QUESTION_GOLD) {
            StudioDialogs.showGalleryDialog(this, artDir()) { bmp ->
                canvasView.loadArtworkIntoCanvas(bmp)
                refreshLessonBanner()
                refreshHudLabels()
                Toast.makeText(this, "Loaded artwork onto canvas!", Toast.LENGTH_SHORT).show()
            }
        })
        topBar.addView(topBtn("🗑 CLEAR", BlockStyle.DANGER_CRIMSON) { confirmClearCanvas() })

        topScroll.addView(topBar)
        root.addView(topScroll)

        // ==================== MAIN WORKSPACE: LEFT BRUSH DOCK + CENTER CANVAS + RIGHT COLOR DOCK ====================
        val workspace = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f)
        }

        // Left: Scrollable 13-Tool Brush Dock
        val leftScroll = ScrollView(this).apply {
            isVerticalScrollBarEnabled = false
            layoutParams = LinearLayout.LayoutParams(RetroUi.dp(context, 78f), LinearLayout.LayoutParams.MATCH_PARENT).apply {
                marginEnd = RetroUi.dp(context, 6f)
            }
        }
        toolsContainer = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = RetroUi.panelBackground(context, Color.parseColor("#E6111833"), RetroUi.MIKU_TEAL)
            setPadding(RetroUi.dp(context, 4f), RetroUi.dp(context, 5f), RetroUi.dp(context, 4f), RetroUi.dp(context, 5f))
        }
        leftScroll.addView(toolsContainer)
        workspace.addView(leftScroll)

        // Center: HD Zoomable Studio Viewport + Floating PENUP Live Lesson Banner
        val centerFrame = FrameLayout(this).apply {
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.MATCH_PARENT, 1f).apply {
                marginEnd = RetroUi.dp(context, 6f)
            }
        }
        canvasView = StudioCanvasView(this).apply {
            layoutParams = FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT)
            onColorPicked = { picked ->
                selectColor(picked)
                // Switch back to Ink Pen after picking a color so the user can paint immediately!
                brush.tool = StudioTool.INK_PEN
                rebuildToolsDock()
                ChiptuneEngine.playSfx(SfxType.COIN)
                Toast.makeText(this@DivaDrawingActivity, String.format("Picked #%06X", 0xFFFFFF and picked), Toast.LENGTH_SHORT).show()
            }
            onZoomChanged = { z ->
                zoomBtn.text = "🔍 ${(z * 100).toInt()}%"
            }
            onHistoryChanged = {
                refreshHudLabels()
            }
            onActionSfx = { positive ->
                ChiptuneEngine.playSfx(if (positive) SfxType.COIN else SfxType.MENU_MOVE)
            }
        }
        centerFrame.addView(canvasView)

        // Floating PENUP-style Live Lesson Step Bar (visible only during a Live Drawing lesson)
        lessonBanner = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            visibility = View.GONE
            background = RetroUi.panelBackground(context, Color.parseColor("#E8131B3A"), RetroUi.MIKU_PINK)
            setPadding(RetroUi.dp(context, 8f), RetroUi.dp(context, 4f), RetroUi.dp(context, 8f), RetroUi.dp(context, 4f))
            layoutParams = FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.WRAP_CONTENT, Gravity.TOP).apply {
                setMargins(RetroUi.dp(context, 8f), RetroUi.dp(context, 6f), RetroUi.dp(context, 8f), 0)
            }
        }
        lessonBanner.addView(RetroUi.brickButton(this, "◀", BlockStyle.CASTLE_STONE, textSizeSp = 9f) {
            canvasView.setLessonStep(canvasView.lessonStepIndex - 1)
            refreshLessonBanner()
        }.apply { layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply { marginEnd = RetroUi.dp(context, 6f) } })

        lessonStepText = RetroUi.retroBody(this, "", 10f, RetroUi.TEXT_WHITE).apply {
            paint.isFakeBoldText = true
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        }
        lessonBanner.addView(lessonStepText)

        lessonBanner.addView(RetroUi.brickButton(this, "NEXT ▶", BlockStyle.PIPE_EMERALD, textSizeSp = 9f) {
            val l = canvasView.activeLesson ?: return@brickButton
            if (canvasView.lessonStepIndex < l.steps.lastIndex) {
                canvasView.setLessonStep(canvasView.lessonStepIndex + 1)
                refreshLessonBanner()
            } else {
                canvasView.startLiveLesson(null)
                refreshLessonBanner()
                ChiptuneEngine.playSfx(SfxType.ONE_UP)
                Toast.makeText(this, "🎉 Live Drawing complete! Tap 💾 SAVE to earn +40 DP!", Toast.LENGTH_LONG).show()
            }
        }.apply { layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply { marginEnd = RetroUi.dp(context, 4f) } })

        lessonBanner.addView(RetroUi.brickButton(this, "✕", BlockStyle.DANGER_CRIMSON, textSizeSp = 9f) {
            canvasView.startLiveLesson(null)
            refreshLessonBanner()
        })
        centerFrame.addView(lessonBanner)
        workspace.addView(centerFrame)

        // Right: Compact Color Studio, Quick Swatches, Brush Sliders & Paper Dock
        val rightScroll = ScrollView(this).apply {
            isVerticalScrollBarEnabled = false
            layoutParams = LinearLayout.LayoutParams(RetroUi.dp(context, 92f), LinearLayout.LayoutParams.MATCH_PARENT)
        }
        val rightCol = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            background = RetroUi.panelBackground(context, Color.parseColor("#E6111833"), RetroUi.MIKU_PINK)
            setPadding(RetroUi.dp(context, 5f), RetroUi.dp(context, 6f), RetroUi.dp(context, 5f), RetroUi.dp(context, 6f))
        }

        // Active Color Button (opens full HSV Color Wheel + 4 Curated Palettes!)
        activeColorSwatch = View(this).apply {
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, RetroUi.dp(context, 28f)).apply {
                bottomMargin = RetroUi.dp(context, 5f)
            }
            setOnClickListener { openColorStudio() }
        }
        rightCol.addView(activeColorSwatch)

        rightCol.addView(
            RetroUi.brickButton(this, "🎨 WHEEL", BlockStyle.QUESTION_GOLD, textSizeSp = 8.5f) {
                openColorStudio()
            }.apply {
                layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply {
                    bottomMargin = RetroUi.dp(context, 6f)
                }
            }
        )

        paletteContainer = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply {
                bottomMargin = RetroUi.dp(context, 6f)
            }
        }
        rightCol.addView(paletteContainer)

        brushBtn = RetroUi.brickButton(this, "🎛 14px", BlockStyle.MARIO_BRICK_TEAL, textSizeSp = 8.5f) {
            StudioDialogs.showBrushStudioDialog(this, canvasView) { refreshHudLabels() }
        }.apply {
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply {
                bottomMargin = RetroUi.dp(context, 5f)
            }
        }
        rightCol.addView(brushBtn)

        paperBtn = RetroUi.brickButton(this, "📄 Paper", BlockStyle.CASTLE_STONE, textSizeSp = 8.5f) {
            val all = StudioPaper.entries
            val next = all[(canvasView.paper.ordinal + 1) % all.size]
            canvasView.setPaperTheme(next)
            paperBtn.text = "📄 ${next.label}"
            ChiptuneEngine.playSfx(SfxType.MENU_MOVE)
        }.apply {
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply {
                bottomMargin = RetroUi.dp(context, 5f)
            }
        }
        rightCol.addView(paperBtn)

        stampBtn = RetroUi.brickButton(this, "⭐ Miku", BlockStyle.MARIO_BRICK_PINK, textSizeSp = 8.5f) {
            val all = StudioStamp.entries
            val next = all[(canvasView.brush.stamp.ordinal + 1) % all.size]
            canvasView.brush.stamp = next
            canvasView.brush.tool = StudioTool.STAMP
            stampBtn.text = "${next.icon} ${next.label}"
            rebuildToolsDock()
            ChiptuneEngine.playSfx(SfxType.MENU_MOVE)
        }.apply {
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT)
        }
        rightCol.addView(stampBtn)

        rightScroll.addView(rightCol)
        workspace.addView(rightScroll)
        root.addView(workspace)

        setContentView(root)
        RetroUi.applyImmersiveFullscreen(this)

        selectColor(activePalette.colors[0])
        rebuildToolsDock()
        rebuildPaletteGrid()
        refreshHudLabels()
    }

    override fun onResume() {
        super.onResume()
        RetroUi.applyImmersiveFullscreen(this)
        RetroUi.syncAudioSettings(this)
        ChiptuneEngine.setPaused(false)
        ChiptuneEngine.playMusic(MusicTrack.TITLE)
    }

    override fun onDestroy() {
        canvasView.releaseResources()
        super.onDestroy()
    }

    private fun openColorStudio() {
        StudioDialogs.showColorStudioDialog(
            context = this,
            initialColor = canvasView.brush.color,
            activePalette = activePalette,
            recentColors = recentColors
        ) { newColor, newPalette ->
            activePalette = newPalette
            selectColor(newColor)
            rebuildPaletteGrid()
            ChiptuneEngine.playSfx(SfxType.MENU_MOVE)
        }
    }

    private fun selectColor(color: Int) {
        canvasView.brush.color = color
        recentColors.remove(color)
        recentColors.add(0, color)
        if (recentColors.size > 8) recentColors.removeAt(recentColors.lastIndex)

        activeColorSwatch.background = GradientDrawable().apply {
            setColor(color)
            cornerRadius = RetroUi.dp(this@DivaDrawingActivity, 6f).toFloat()
            setStroke(RetroUi.dp(this@DivaDrawingActivity, 2f), Color.WHITE)
        }
        rebuildPaletteGrid()
    }

    private fun rebuildToolsDock() {
        toolsContainer.removeAllViews()
        for (tool in StudioTool.entries) {
            val active = canvasView.brush.tool == tool
            val style = when {
                active -> BlockStyle.QUESTION_GOLD
                tool == StudioTool.FILL -> BlockStyle.PIPE_EMERALD
                tool == StudioTool.ERASER -> BlockStyle.DANGER_CRIMSON
                else -> BlockStyle.CASTLE_STONE
            }
            val btn = RetroUi.brickButton(this, "${tool.icon}\n${tool.label}", style, textSizeSp = 8f) {
                canvasView.brush.tool = tool
                ChiptuneEngine.playSfx(SfxType.MENU_MOVE)
                rebuildToolsDock()
                if (tool == StudioTool.EYEDROPPER) {
                    Toast.makeText(this, "Touch & drag canvas to pick any color!", Toast.LENGTH_SHORT).show()
                }
            }.apply {
                layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply {
                    bottomMargin = RetroUi.dp(context, 4f)
                }
            }
            toolsContainer.addView(btn)
        }
    }

    private fun rebuildPaletteGrid() {
        paletteContainer.removeAllViews()
        val colors = activePalette.colors
        val selected = canvasView.brush.color
        for (row in 0 until colors.size step 2) {
            val rowLayout = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER
                layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply {
                    bottomMargin = RetroUi.dp(context, 3f)
                }
            }
            for (c in 0 until 2) {
                val idx = row + c
                if (idx >= colors.size) break
                val colVal = colors[idx]
                val isSel = colVal == selected
                val swatch = View(this).apply {
                    background = GradientDrawable().apply {
                        setColor(colVal)
                        cornerRadius = RetroUi.dp(context, 5f).toFloat()
                        setStroke(
                            RetroUi.dp(context, if (isSel) 2.5f else 1f),
                            if (isSel) Color.WHITE else Color.parseColor("#64748B")
                        )
                    }
                    layoutParams = LinearLayout.LayoutParams(0, RetroUi.dp(context, 21f), 1f).apply {
                        if (c == 0) marginEnd = RetroUi.dp(context, 3f)
                    }
                    setOnClickListener {
                        selectColor(colVal)
                        if (canvasView.brush.tool == StudioTool.ERASER || canvasView.brush.tool == StudioTool.EYEDROPPER) {
                            canvasView.brush.tool = StudioTool.INK_PEN
                            rebuildToolsDock()
                        }
                        ChiptuneEngine.playSfx(SfxType.MENU_MOVE)
                    }
                }
                rowLayout.addView(swatch)
            }
            paletteContainer.addView(rowLayout)
        }
    }

    private fun refreshHudLabels() {
        pageBtn.text = "${canvasView.coloringPage.icon} ${canvasView.coloringPage.label.substringBefore(" ")}"
        layersBtn.text = "📚 L${canvasView.stack.activeLayerIndex + 1}/${canvasView.stack.layers.size}"
        brushBtn.text = "🎛 ${canvasView.brush.sizePx.toInt()}px"
        zoomBtn.text = "🔍 ${(canvasView.getCurrentZoom() * 100).toInt()}%"
    }

    private fun refreshLessonBanner() {
        val lesson = canvasView.activeLesson
        if (lesson == null) {
            lessonBanner.visibility = View.GONE
        } else {
            lessonBanner.visibility = View.VISIBLE
            lessonStepText.text = "${lesson.icon} ${lesson.steps[canvasView.lessonStepIndex]}"
        }
    }

    private fun showColoringPagesPicker() {
        val items = ColoringPage.entries.map { "${it.icon}  ${it.label} — ${it.subtitle}" }.toTypedArray()
        AlertDialog.Builder(this)
            .setTitle("📖 Coloring Book Pages (8)")
            .setItems(items) { _, which ->
                val page = ColoringPage.entries[which]
                canvasView.selectColoringPage(page, clearPaint = false)
                refreshLessonBanner()
                refreshHudLabels()
                ChiptuneEngine.playSfx(SfxType.MENU_MOVE)
                Toast.makeText(this, "Page: ${page.label} (Use 🪣 FILL or Airbrush!)", Toast.LENGTH_SHORT).show()
            }
            .setNegativeButton("Cancel", null)
            .show()
    }

    private fun showLiveLessonPicker() {
        val items = LiveLesson.entries.map { "${it.icon}  ${it.title} (${it.steps.size} Guided Steps)" }.toTypedArray()
        AlertDialog.Builder(this)
            .setTitle("🎓 PENUP-Style Live Drawing Lessons")
            .setItems(items) { _, which ->
                val lesson = LiveLesson.entries[which]
                canvasView.startLiveLesson(lesson)
                canvasView.brush.tool = StudioTool.INK_PEN
                rebuildToolsDock()
                refreshLessonBanner()
                refreshHudLabels()
                ChiptuneEngine.playSfx(SfxType.POWERUP_COLLECT)
                Toast.makeText(this, "Trace the glowing pink lines step by step!", Toast.LENGTH_SHORT).show()
            }
            .setNeutralButton("Turn Off Guide") { _, _ ->
                canvasView.startLiveLesson(null)
                refreshLessonBanner()
            }
            .setNegativeButton("Cancel", null)
            .show()
    }

    private fun confirmClearCanvas() {
        AlertDialog.Builder(this)
            .setTitle("Clear Canvas?")
            .setMessage("Clear only the active layer (${canvasView.stack.activeLayer.name}), or wipe all paint layers?")
            .setPositiveButton("Clear Active Layer") { _, _ ->
                canvasView.clearActiveLayer()
                ChiptuneEngine.playSfx(SfxType.MENU_MOVE)
            }
            .setNeutralButton("Clear ALL Layers") { _, _ ->
                canvasView.clearAllAndReset()
                ChiptuneEngine.playSfx(SfxType.MENU_MOVE)
            }
            .setNegativeButton("Cancel", null)
            .show()
    }

    private fun artDir(): File = File(filesDir, "diva_artworks").apply { mkdirs() }

    private fun saveArtwork() {
        try {
            val bmp = canvasView.exportFlattenedBitmap()
            val file = File(artDir(), "diva_studio_${System.currentTimeMillis()}.png")
            FileOutputStream(file).use { out ->
                bmp.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, out)
            }
            bmp.recycle()
            val totalSaved = artDir().listFiles { f -> f.extension == "png" }?.size ?: 1
            settings.recordMiniGameScore(MiniGameKind.PIXEL_DRAW.id, totalSaved)
            shop.addPoints(40)
            ChiptuneEngine.playSfx(SfxType.ONE_UP)
            Toast.makeText(this, "💾 HD Artwork saved (#$totalSaved)! +40 💎 DP! Open 🖼 GALLERY to Share or Export to Photos.", Toast.LENGTH_LONG).show()
        } catch (t: Throwable) {
            Toast.makeText(this, "Save failed: ${t.message}", Toast.LENGTH_SHORT).show()
        }
    }
}
