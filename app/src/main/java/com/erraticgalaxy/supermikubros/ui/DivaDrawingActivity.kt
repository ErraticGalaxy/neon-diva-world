package com.erraticgalaxy.supermikubros.ui

import android.app.AlertDialog
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.widget.Button
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import com.erraticgalaxy.supermikubros.audio.ChiptuneEngine
import com.erraticgalaxy.supermikubros.audio.MusicTrack
import com.erraticgalaxy.supermikubros.audio.SfxType
import com.erraticgalaxy.supermikubros.data.SettingsManager
import com.erraticgalaxy.supermikubros.data.ShopManager
import com.erraticgalaxy.supermikubros.graphics.PixelArtSprites
import com.erraticgalaxy.supermikubros.graphics.SpritePose
import com.erraticgalaxy.supermikubros.model.PlayableCharacter
import java.io.File
import java.io.FileOutputStream
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

enum class ColoringPage(val label: String, val icon: String) {
    BLANK("Blank Canvas", "📄"),
    CHIBI_MIKU("Chibi Miku", "🎤"),
    TETO_DRILLS("Kasane Teto", "🎀"),
    MELODY_CASTLE("Melody Castle", "🏰"),
    IDOL_STAGE("Idol Stage", "⭐"),
    LEEK_SYNTH("Leek & Synth", "🥬")
}

enum class StudioTool(val label: String, val icon: String) {
    PEN("PEN", "✏"),
    MARKER("MARKER", "🖌"),
    NEON("NEON", "✨"),
    PIXEL("PIXEL", "▦"),
    RAINBOW("RAINBOW", "🌈"),
    FILL("FILL", "🪣"),
    STAMP("STAMP", "⭐"),
    ERASER("ERASER", "⌫")
}

enum class StudioStamp(val label: String, val icon: String) {
    MIKU("Miku", "🎤"),
    TETO("Teto", "🎀"),
    STAR("Star", "★"),
    HEART("Heart", "♥"),
    NOTE("Note", "♫"),
    FLOWER("Flower", "✿")
}

enum class StudioPaper(val label: String, val bgColor: Int, val inkColor: Int) {
    PAPER("Paper", 0xFFFFFDF7.toInt(), 0xFF181A2A.toInt()),
    NIGHT("Night", 0xFF0E1328.toInt(), 0xFFE2E8F0.toInt()),
    SKY("Sky", 0xFFE0F2FE.toInt(), 0xFF181A2A.toInt()),
    SAKURA("Sakura", 0xFFFDF2F8.toInt(), 0xFF2A1228.toInt())
}

/**
 * Diva Studio Pro — Full-featured Digital Coloring Book & Pixel/Neon Art Studio!
 * Features 6 colorable picture templates with top line-art layer, Paint Bucket flood-fill,
 * 8 brushes (Pen, Marker, Neon Glow, Pixel, Rainbow, Fill, Sticker Stamps, Eraser),
 * Mirror Symmetry mode, 16-color palette, 4 sizes, 4 paper themes, Undo/Redo, and Loadable Gallery.
 */
class DivaDrawingActivity : AppCompatActivity() {

    private lateinit var settings: SettingsManager
    private lateinit var shop: ShopManager
    private lateinit var canvasView: ProStudioCanvasView
    private lateinit var toolsContainer: LinearLayout
    private lateinit var paletteContainer: LinearLayout
    private lateinit var sizeBtn: Button
    private lateinit var mirrorBtn: Button
    private lateinit var paperBtn: Button
    private lateinit var pageBtn: Button
    private lateinit var stampBtn: Button

    private val paletteColors = intArrayOf(
        Color.parseColor("#39C5BB"), // Miku Teal
        Color.parseColor("#63FFF4"), // Electric Cyan
        Color.parseColor("#38BDF8"), // Sky Blue
        Color.parseColor("#2563EB"), // Cobalt Blue
        Color.parseColor("#FF4D8D"), // Diva Pink
        Color.parseColor("#F472B6"), // Sakura Rose
        Color.parseColor("#E63956"), // Teto Crimson
        Color.parseColor("#FB7185"), // Coral Red
        Color.parseColor("#FF9F1C"), // Tangerine
        Color.parseColor("#FFD54F"), // Rin Gold
        Color.parseColor("#4ADE80"), // Gumi Lime
        Color.parseColor("#10B981"), // Emerald
        Color.parseColor("#A78BFA"), // Star Violet
        Color.parseColor("#C084FC"), // Lavender
        Color.parseColor("#FFFFFF"), // Pure White
        Color.parseColor("#1E293B")  // Charcoal Ink
    )

    private var selectedColorIdx = 0

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        settings = SettingsManager(this)
        shop = ShopManager(this)
        RetroUi.syncAudioSettings(this)

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = RetroUi.screenGradientBg()
            setPadding(RetroUi.dp(context, 10f), RetroUi.dp(context, 6f), RetroUi.dp(context, 10f), RetroUi.dp(context, 6f))
        }

        // --- TOP PRO TOOLBAR ---
        val header = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply {
                bottomMargin = RetroUi.dp(context, 6f)
            }
        }
        header.addView(
            RetroUi.brickButton(this, "◀", BlockStyle.CASTLE_STONE, textSizeSp = 10f) { finish() }.apply {
                layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply {
                    marginEnd = RetroUi.dp(context, 6f)
                }
            }
        )
        header.addView(
            RetroUi.retroTitle(this, "🎨 DIVA STUDIO PRO", 14f, RetroUi.GOLD).apply {
                layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
            }
        )

        pageBtn = RetroUi.brickButton(this, "📖 PAGES", BlockStyle.MARIO_BRICK_PINK, textSizeSp = 9f) {
            showColoringPagePicker()
        }.apply {
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply {
                marginEnd = RetroUi.dp(context, 5f)
            }
        }
        header.addView(pageBtn)

        header.addView(
            RetroUi.brickButton(this, "↶", BlockStyle.CASTLE_STONE, textSizeSp = 10f) {
                canvasView.undo()
            }.apply {
                layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply {
                    marginEnd = RetroUi.dp(context, 4f)
                }
            }
        )
        header.addView(
            RetroUi.brickButton(this, "↷", BlockStyle.CASTLE_STONE, textSizeSp = 10f) {
                canvasView.redo()
            }.apply {
                layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply {
                    marginEnd = RetroUi.dp(context, 5f)
                }
            }
        )
        header.addView(
            RetroUi.brickButton(this, "🗑", BlockStyle.DANGER_CRIMSON, textSizeSp = 9.5f) {
                confirmClearCanvas()
            }.apply {
                layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply {
                    marginEnd = RetroUi.dp(context, 5f)
                }
            }
        )
        header.addView(
            RetroUi.brickButton(this, "🖼 ART", BlockStyle.MARIO_BRICK_TEAL, textSizeSp = 9f) {
                showGalleryDialog()
            }.apply {
                layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply {
                    marginEnd = RetroUi.dp(context, 5f)
                }
            }
        )
        header.addView(
            RetroUi.brickButton(this, "💾 SAVE", BlockStyle.QUESTION_GOLD, textSizeSp = 9f) {
                saveCurrentDrawing()
            }
        )
        root.addView(header)

        // --- 3-COLUMN WORKSPACE: Left Tool Dock | Center Big Art Canvas | Right Swatch Palette ---
        val workspace = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f)
        }

        // LEFT DOCK: Tools + Size + Mirror + Paper + Stamp picker
        val leftDock = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = RetroUi.panelBackground(context, RetroUi.PANEL_BG, RetroUi.MIKU_TEAL)
            setPadding(RetroUi.dp(context, 6f), RetroUi.dp(context, 6f), RetroUi.dp(context, 6f), RetroUi.dp(context, 6f))
            layoutParams = LinearLayout.LayoutParams(RetroUi.dp(context, 134f), LinearLayout.LayoutParams.MATCH_PARENT).apply {
                marginEnd = RetroUi.dp(context, 8f)
            }
        }
        val toolScroll = ScrollView(this).apply {
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f)
        }
        toolsContainer = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
        }
        toolScroll.addView(toolsContainer)
        leftDock.addView(toolScroll)

        // Quick modifier buttons pinned at bottom of left dock
        val modRow1 = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply {
                topMargin = RetroUi.dp(context, 4f)
                bottomMargin = RetroUi.dp(context, 4f)
            }
        }
        sizeBtn = RetroUi.brickButton(this, "M", BlockStyle.MARIO_BRICK_TEAL, textSizeSp = 8.5f) {
            canvasView.cycleBrushSize()
            refreshControlLabels()
        }.apply {
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply {
                marginEnd = RetroUi.dp(context, 4f)
            }
        }
        mirrorBtn = RetroUi.brickButton(this, "🪞OFF", BlockStyle.CASTLE_STONE, textSizeSp = 8.5f) {
            canvasView.mirrorMode = !canvasView.mirrorMode
            canvasView.invalidate()
            refreshControlLabels()
        }.apply {
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        }
        modRow1.addView(sizeBtn)
        modRow1.addView(mirrorBtn)
        leftDock.addView(modRow1)

        val modRow2 = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT)
        }
        paperBtn = RetroUi.brickButton(this, "PAPER", BlockStyle.CASTLE_STONE, textSizeSp = 8.5f) {
            canvasView.cyclePaper()
            refreshControlLabels()
        }.apply {
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply {
                marginEnd = RetroUi.dp(context, 4f)
            }
        }
        stampBtn = RetroUi.brickButton(this, "🎤", BlockStyle.MARIO_BRICK_PINK, textSizeSp = 9f) {
            canvasView.cycleStamp()
            canvasView.activeTool = StudioTool.STAMP
            renderTools()
            refreshControlLabels()
        }.apply {
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        }
        modRow2.addView(paperBtn)
        modRow2.addView(stampBtn)
        leftDock.addView(modRow2)
        workspace.addView(leftDock)

        // CENTER: Framed Crisp Coloring & Drawing Canvas
        val canvasFrame = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = RetroUi.panelBackground(context, Color.parseColor("#FF101630"), RetroUi.GOLD)
            setPadding(RetroUi.dp(context, 6f), RetroUi.dp(context, 6f), RetroUi.dp(context, 6f), RetroUi.dp(context, 6f))
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.MATCH_PARENT, 1f).apply {
                marginEnd = RetroUi.dp(context, 8f)
            }
        }
        canvasView = ProStudioCanvasView(this).apply {
            activeColor = paletteColors[0]
            setColoringPage(ColoringPage.CHIBI_MIKU) // Start with a fun colorable Miku page ready to color!
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.MATCH_PARENT)
        }
        canvasFrame.addView(canvasView)
        workspace.addView(canvasFrame)

        // RIGHT DOCK: 16-Color Swatch Palette
        val rightDock = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            background = RetroUi.panelBackground(context, RetroUi.PANEL_BG, RetroUi.MIKU_PINK)
            setPadding(RetroUi.dp(context, 6f), RetroUi.dp(context, 6f), RetroUi.dp(context, 6f), RetroUi.dp(context, 6f))
            layoutParams = LinearLayout.LayoutParams(RetroUi.dp(context, 86f), LinearLayout.LayoutParams.MATCH_PARENT)
        }
        rightDock.addView(
            RetroUi.retroBody(this, "COLOR", 8.5f, RetroUi.GOLD).apply {
                gravity = Gravity.CENTER
                setPadding(0, 0, 0, RetroUi.dp(context, 4f))
            }
        )
        val palScroll = ScrollView(this).apply {
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f)
        }
        paletteContainer = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
        }
        palScroll.addView(paletteContainer)
        rightDock.addView(palScroll)
        workspace.addView(rightDock)

        root.addView(workspace)
        setContentView(root)
        RetroUi.applyImmersiveFullscreen(this)

        renderTools()
        renderPalette()
        refreshControlLabels()
    }

    override fun onResume() {
        super.onResume()
        RetroUi.applyImmersiveFullscreen(this)
        RetroUi.syncAudioSettings(this)
        ChiptuneEngine.playMusic(MusicTrack.SAKURA_MOONLIGHT, forceRestart = false)
        ChiptuneEngine.setPaused(false)
    }

    override fun onDestroy() {
        canvasView.releaseBitmaps()
        super.onDestroy()
    }

    private fun renderTools() {
        toolsContainer.removeAllViews()
        val tools = StudioTool.entries
        for (i in tools.indices step 2) {
            val row = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply {
                    bottomMargin = RetroUi.dp(context, 4f)
                }
            }
            for (c in 0..1) {
                val idx = i + c
                if (idx >= tools.size) continue
                val t = tools[idx]
                val selected = canvasView.activeTool == t
                val style = if (selected) BlockStyle.QUESTION_GOLD else BlockStyle.CASTLE_STONE
                row.addView(
                    RetroUi.brickButton(this, "${t.icon}\n${t.label}", style, textSizeSp = 7.5f) {
                        canvasView.activeTool = t
                        renderTools()
                        refreshControlLabels()
                    }.apply {
                        setPadding(RetroUi.dp(context, 4f), RetroUi.dp(context, 6f), RetroUi.dp(context, 4f), RetroUi.dp(context, 8f))
                        layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply {
                            if (c == 0) marginEnd = RetroUi.dp(context, 4f)
                        }
                    }
                )
            }
            toolsContainer.addView(row)
        }
    }

    private fun renderPalette() {
        paletteContainer.removeAllViews()
        for (i in paletteColors.indices step 2) {
            val row = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER
                layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply {
                    bottomMargin = RetroUi.dp(context, 5f)
                }
            }
            for (c in 0..1) {
                val idx = i + c
                if (idx >= paletteColors.size) continue
                val col = paletteColors[idx]
                val selected = idx == selectedColorIdx && canvasView.activeTool != StudioTool.ERASER
                val swatch = View(this).apply {
                    background = GradientDrawable().apply {
                        shape = GradientDrawable.OVAL
                        setColor(col)
                        setStroke(
                            RetroUi.dp(context, if (selected) 3f else 1.5f),
                            if (selected) RetroUi.GOLD else Color.parseColor("#64748B")
                        )
                    }
                    layoutParams = LinearLayout.LayoutParams(RetroUi.dp(context, 28f), RetroUi.dp(context, 28f)).apply {
                        marginStart = RetroUi.dp(context, 3f)
                        marginEnd = RetroUi.dp(context, 3f)
                    }
                    setOnClickListener {
                        selectedColorIdx = idx
                        canvasView.activeColor = col
                        if (canvasView.activeTool == StudioTool.ERASER) {
                            canvasView.activeTool = StudioTool.PEN
                            renderTools()
                        }
                        ChiptuneEngine.playSfx(SfxType.MENU_MOVE)
                        renderPalette()
                    }
                }
                row.addView(swatch)
            }
            paletteContainer.addView(row)
        }
    }

    private fun refreshControlLabels() {
        sizeBtn.text = when (canvasView.sizeIndex) {
            0 -> "● XS"
            1 -> "● S"
            2 -> "● M"
            else -> "● L"
        }
        mirrorBtn.text = if (canvasView.mirrorMode) "🪞 ON" else "🪞 OFF"
        paperBtn.text = canvasView.paper.label.uppercase()
        stampBtn.text = "${canvasView.activeStamp.icon} ${canvasView.activeStamp.label.take(4)}"
        pageBtn.text = "📖 ${canvasView.coloringPage.icon}"
    }

    private fun showColoringPagePicker() {
        val pages = ColoringPage.entries
        val labels = pages.map { "${it.icon}  ${it.label}" }.toTypedArray()
        AlertDialog.Builder(this)
            .setTitle("📖 Pick a Coloring Page or Blank Canvas")
            .setItems(labels) { _, which ->
                canvasView.setColoringPage(pages[which])
                refreshControlLabels()
                val tip = if (pages[which] == ColoringPage.BLANK) "Blank canvas ready!" else "Tip: Try the 🪣 FILL bucket to color inside the lines!"
                Toast.makeText(this, tip, Toast.LENGTH_SHORT).show()
            }
            .setNegativeButton("Cancel", null)
            .show()
    }

    private fun confirmClearCanvas() {
        AlertDialog.Builder(this)
            .setTitle("Clear Painting?")
            .setMessage("Clear all your paint strokes (keeping the current coloring page outline)?")
            .setPositiveButton("Clear Paint") { _, _ -> canvasView.clearPaint() }
            .setNegativeButton("Cancel", null)
            .show()
    }

    private fun artDir(): File = File(filesDir, "diva_art").apply { mkdirs() }

    private fun saveCurrentDrawing() {
        if (canvasView.editCount < 2) {
            Toast.makeText(this, "Color or draw a bit more first!", Toast.LENGTH_SHORT).show()
            return
        }
        val bmp = canvasView.exportCompositeBitmap()
        try {
            val dir = artDir()
            val outFile = File(dir, "art_${System.currentTimeMillis()}.png")
            FileOutputStream(outFile).use { fos ->
                bmp.compress(Bitmap.CompressFormat.PNG, 95, fos)
            }
            bmp.recycle()
            val all = dir.listFiles { f -> f.extension == "png" }?.sortedByDescending { it.lastModified() } ?: emptyList()
            if (all.size > 16) all.drop(16).forEach { it.delete() }

            settings.recordMiniGameScore(MiniGameKind.PIXEL_DRAW.id, all.size)
            val earnedDp = 40
            shop.addPoints(earnedDp)
            ChiptuneEngine.playSfx(SfxType.SHOP_BUY)
            Toast.makeText(this, "Masterpiece saved! +$earnedDp 💎 DP (Wallet: ${shop.balance} DP)", Toast.LENGTH_LONG).show()
        } catch (e: Throwable) {
            Toast.makeText(this, "Could not save art: ${e.message}", Toast.LENGTH_SHORT).show()
        }
    }

    private fun showGalleryDialog() {
        val files = artDir().listFiles { f -> f.extension == "png" }?.sortedByDescending { it.lastModified() } ?: emptyList()
        if (files.isEmpty()) {
            Toast.makeText(this, "No saved artworks yet — color a page and tap 💾 SAVE!", Toast.LENGTH_SHORT).show()
            return
        }
        var dialogRef: AlertDialog? = null
        val listCol = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(RetroUi.dp(context, 12f), RetroUi.dp(context, 10f), RetroUi.dp(context, 12f), RetroUi.dp(context, 10f))
            setBackgroundColor(Color.parseColor("#111730"))
        }
        for ((idx, file) in files.take(8).withIndex()) {
            val bmp = BitmapFactory.decodeFile(file.absolutePath) ?: continue
            val row = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                setPadding(0, RetroUi.dp(context, 4f), 0, RetroUi.dp(context, 4f))
            }
            row.addView(ImageView(this).apply {
                setImageBitmap(bmp)
                scaleType = ImageView.ScaleType.FIT_CENTER
                layoutParams = LinearLayout.LayoutParams(RetroUi.dp(context, 116f), RetroUi.dp(context, 72f)).apply {
                    marginEnd = RetroUi.dp(context, 8f)
                }
            })
            row.addView(RetroUi.retroBody(this, "Art #${idx + 1}", 10.5f, RetroUi.GOLD).apply {
                layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
            })
            row.addView(RetroUi.brickButton(this, "📂 LOAD", BlockStyle.MARIO_BRICK_TEAL, textSizeSp = 9f) {
                canvasView.loadArtworkBitmap(bmp)
                refreshControlLabels()
                dialogRef?.dismiss()
                Toast.makeText(this, "Loaded Art #${idx + 1} onto canvas!", Toast.LENGTH_SHORT).show()
            }.apply {
                layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply {
                    marginEnd = RetroUi.dp(context, 6f)
                }
            })
            row.addView(RetroUi.brickButton(this, "🗑", BlockStyle.DANGER_CRIMSON, textSizeSp = 9f) {
                file.delete()
                dialogRef?.dismiss()
                Toast.makeText(this, "Deleted Art #${idx + 1}", Toast.LENGTH_SHORT).show()
            })
            listCol.addView(row)
        }
        val scroll = ScrollView(this).apply { addView(listCol) }
        dialogRef = AlertDialog.Builder(this)
            .setTitle("🖼 Saved Diva Art Gallery (${files.size})")
            .setView(scroll)
            .setPositiveButton("Close", null)
            .show()
    }
}

/**
 * Bitmap-backed high-performance Pro Studio Canvas (640x400 logical resolution):
 * - Separate Paint Layer + Crisp Coloring-Book Line-Art Layer (coloring stays inside the lines!)
 * - Fast Scanline Paint Bucket Flood Fill respecting coloring-page outlines
 * - Pen, Marker, Neon Glow, Pixel Block, Rainbow, Sticker Stamps, Eraser, & Mirror Symmetry
 * - Full Undo & Redo history stack
 */
private class ProStudioCanvasView(context: Context) : View(context) {

    companion object {
        private const val ART_W = 640
        private const val ART_H = 400
        private const val MAX_HISTORY = 12
    }

    var activeTool: StudioTool = StudioTool.PEN
    var activeColor: Int = Color.parseColor("#39C5BB")
    var activeStamp: StudioStamp = StudioStamp.MIKU
    var sizeIndex: Int = 2 // 0=XS, 1=S, 2=M, 3=L
    var mirrorMode: Boolean = false
    var paper: StudioPaper = StudioPaper.PAPER
        private set
    var coloringPage: ColoringPage = ColoringPage.BLANK
        private set
    var editCount: Int = 0
        private set

    private var paintBmp: Bitmap = Bitmap.createBitmap(ART_W, ART_H, Bitmap.Config.ARGB_8888)
    private var paintCanvas: Canvas = Canvas(paintBmp)
    private var lineArtBmp: Bitmap = Bitmap.createBitmap(ART_W, ART_H, Bitmap.Config.ARGB_8888)
    private var lineArtCanvas: Canvas = Canvas(lineArtBmp)

    private val undoStack = ArrayDeque<Bitmap>()
    private val redoStack = ArrayDeque<Bitmap>()

    private val artDst = RectF()
    private val artSrc = Rect(0, 0, ART_W, ART_H)
    private val bmpPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
    private val drawPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
    }
    private val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
    }
    private val eraserPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
        xfermode = PorterDuffXfermode(PorterDuff.Mode.CLEAR)
    }
    private val mirrorGuidePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.argb(120, 255, 77, 141)
        strokeWidth = 3f
    }

    private var lastArtX = -1f
    private var lastArtY = -1f
    private var rainbowIdx = 0
    private val rainbowColors = intArrayOf(
        Color.parseColor("#FF4D8D"), Color.parseColor("#FF9F1C"), Color.parseColor("#FFD54F"),
        Color.parseColor("#4ADE80"), Color.parseColor("#39C5BB"), Color.parseColor("#38BDF8"), Color.parseColor("#A78BFA")
    )

    fun cycleBrushSize() {
        sizeIndex = (sizeIndex + 1) % 4
    }

    fun cycleStamp() {
        val all = StudioStamp.entries
        activeStamp = all[(activeStamp.ordinal + 1) % all.size]
    }

    fun cyclePaper() {
        val all = StudioPaper.entries
        paper = all[(paper.ordinal + 1) % all.size]
        renderColoringPageOutline()
        invalidate()
    }

    fun setColoringPage(page: ColoringPage) {
        coloringPage = page
        renderColoringPageOutline()
        invalidate()
    }

    fun clearPaint() {
        pushUndoSnapshot()
        paintBmp.eraseColor(Color.TRANSPARENT)
        invalidate()
    }

    fun loadArtworkBitmap(src: Bitmap) {
        pushUndoSnapshot()
        coloringPage = ColoringPage.BLANK
        renderColoringPageOutline()
        paintBmp.eraseColor(Color.TRANSPARENT)
        paintCanvas.drawBitmap(src, null, Rect(0, 0, ART_W, ART_H), bmpPaint)
        editCount++
        invalidate()
    }

    private fun pushUndoSnapshot() {
        if (undoStack.size >= MAX_HISTORY) {
            undoStack.removeFirst().recycle()
        }
        undoStack.addLast(paintBmp.copy(Bitmap.Config.ARGB_8888, true))
        while (redoStack.isNotEmpty()) redoStack.removeLast().recycle()
    }

    fun undo() {
        if (undoStack.isEmpty()) return
        if (redoStack.size >= MAX_HISTORY) redoStack.removeFirst().recycle()
        redoStack.addLast(paintBmp.copy(Bitmap.Config.ARGB_8888, true))
        val prev = undoStack.removeLast()
        paintBmp.eraseColor(Color.TRANSPARENT)
        paintCanvas.drawBitmap(prev, 0f, 0f, null)
        prev.recycle()
        invalidate()
    }

    fun redo() {
        if (redoStack.isEmpty()) return
        if (undoStack.size >= MAX_HISTORY) undoStack.removeFirst().recycle()
        undoStack.addLast(paintBmp.copy(Bitmap.Config.ARGB_8888, true))
        val next = redoStack.removeLast()
        paintBmp.eraseColor(Color.TRANSPARENT)
        paintCanvas.drawBitmap(next, 0f, 0f, null)
        next.recycle()
        invalidate()
    }

    fun exportCompositeBitmap(): Bitmap {
        val out = Bitmap.createBitmap(ART_W, ART_H, Bitmap.Config.ARGB_8888)
        val c = Canvas(out)
        c.drawColor(paper.bgColor)
        c.drawBitmap(paintBmp, 0f, 0f, null)
        if (coloringPage != ColoringPage.BLANK) {
            c.drawBitmap(lineArtBmp, 0f, 0f, null)
        }
        return out
    }

    fun releaseBitmaps() {
        while (undoStack.isNotEmpty()) undoStack.removeLast().recycle()
        while (redoStack.isNotEmpty()) redoStack.removeLast().recycle()
        if (!paintBmp.isRecycled) paintBmp.recycle()
        if (!lineArtBmp.isRecycled) lineArtBmp.recycle()
    }

    private fun brushRadiusArt(): Float = when (sizeIndex) {
        0 -> 4f
        1 -> 9f
        2 -> 16f
        else -> 26f
    }

    private fun computeArtDst(w: Float, h: Float) {
        val scale = min(w / ART_W.toFloat(), h / ART_H.toFloat())
        val dw = ART_W * scale
        val dh = ART_H * scale
        val left = (w - dw) * 0.5f
        val top = (h - dh) * 0.5f
        artDst.set(left, top, left + dw, top + dh)
    }

    private fun toArtX(viewX: Float): Float =
        (((viewX - artDst.left) / artDst.width().coerceAtLeast(1f)) * ART_W).coerceIn(0f, ART_W - 1f)

    private fun toArtY(viewY: Float): Float =
        (((viewY - artDst.top) / artDst.height().coerceAtLeast(1f)) * ART_H).coerceIn(0f, ART_H - 1f)

    override fun onTouchEvent(event: MotionEvent): Boolean {
        if (artDst.isEmpty) computeArtDst(width.toFloat(), height.toFloat())
        val ax = toArtX(event.x)
        val ay = toArtY(event.y)

        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                pushUndoSnapshot()
                editCount++
                when (activeTool) {
                    StudioTool.FILL -> {
                        floodFill(ax.toInt(), ay.toInt(), activeColor)
                        if (mirrorMode) floodFill((ART_W - 1 - ax.toInt()).coerceIn(0, ART_W - 1), ay.toInt(), activeColor)
                        ChiptuneEngine.playSfx(SfxType.COIN)
                    }
                    StudioTool.STAMP -> {
                        drawStickerStamp(ax, ay)
                        if (mirrorMode) drawStickerStamp(ART_W - ax, ay)
                        ChiptuneEngine.playSfx(SfxType.STAR_COIN)
                    }
                    else -> {
                        drawStrokeSegment(ax, ay, ax, ay)
                        if (mirrorMode) drawStrokeSegment(ART_W - ax, ay, ART_W - ax, ay)
                    }
                }
                lastArtX = ax
                lastArtY = ay
                invalidate()
                return true
            }
            MotionEvent.ACTION_MOVE -> {
                if (activeTool == StudioTool.FILL || activeTool == StudioTool.STAMP) return true
                if (lastArtX >= 0f) {
                    drawStrokeSegment(lastArtX, lastArtY, ax, ay)
                    if (mirrorMode) {
                        drawStrokeSegment(ART_W - lastArtX, lastArtY, ART_W - ax, ay)
                    }
                }
                lastArtX = ax
                lastArtY = ay
                invalidate()
                return true
            }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                lastArtX = -1f
                lastArtY = -1f
                return true
            }
        }
        return super.onTouchEvent(event)
    }

    private fun drawStrokeSegment(x0: Float, y0: Float, x1: Float, y1: Float) {
        val sz = brushRadiusArt()
        when (activeTool) {
            StudioTool.PEN -> {
                drawPaint.color = activeColor
                drawPaint.alpha = 255
                drawPaint.strokeWidth = sz
                paintCanvas.drawLine(x0, y0, x1, y1, drawPaint)
                if (x0 == x1 && y0 == y1) {
                    fillPaint.color = activeColor
                    fillPaint.alpha = 255
                    paintCanvas.drawCircle(x0, y0, sz * 0.5f, fillPaint)
                }
            }
            StudioTool.MARKER -> {
                drawPaint.color = activeColor
                drawPaint.alpha = 82
                drawPaint.strokeWidth = sz * 1.45f
                paintCanvas.drawLine(x0, y0, x1, y1, drawPaint)
                drawPaint.alpha = 255
            }
            StudioTool.NEON -> {
                // Soft outer neon halo + bright glowing white core!
                drawPaint.color = activeColor
                drawPaint.alpha = 52
                drawPaint.strokeWidth = sz * 2.1f
                paintCanvas.drawLine(x0, y0, x1, y1, drawPaint)
                drawPaint.alpha = 140
                drawPaint.strokeWidth = sz * 1.25f
                paintCanvas.drawLine(x0, y0, x1, y1, drawPaint)
                drawPaint.color = Color.WHITE
                drawPaint.alpha = 240
                drawPaint.strokeWidth = (sz * 0.42f).coerceAtLeast(2.5f)
                paintCanvas.drawLine(x0, y0, x1, y1, drawPaint)
                drawPaint.alpha = 255
            }
            StudioTool.PIXEL -> {
                val cell = sz.coerceAtLeast(8f)
                val sx = (x1 / cell).toInt() * cell
                val sy = (y1 / cell).toInt() * cell
                fillPaint.color = activeColor
                fillPaint.alpha = 255
                paintCanvas.drawRect(sx, sy, sx + cell, sy + cell, fillPaint)
            }
            StudioTool.RAINBOW -> {
                val col = rainbowColors[(rainbowIdx++ / 2) % rainbowColors.size]
                drawPaint.color = col
                drawPaint.alpha = 255
                drawPaint.strokeWidth = sz
                paintCanvas.drawLine(x0, y0, x1, y1, drawPaint)
            }
            StudioTool.ERASER -> {
                eraserPaint.strokeWidth = sz * 1.4f
                paintCanvas.drawLine(x0, y0, x1, y1, eraserPaint)
            }
            StudioTool.FILL, StudioTool.STAMP -> Unit
        }
    }

    private fun drawStickerStamp(cx: Float, cy: Float) {
        val sz = brushRadiusArt() * 3.0f
        when (activeStamp) {
            StudioStamp.MIKU, StudioStamp.TETO -> {
                val ch = if (activeStamp == StudioStamp.MIKU) PlayableCharacter.MIKU else PlayableCharacter.TETO
                val bmp = PixelArtSprites.getCharacterSprite(ch, SpritePose.JUMP, facingRight = true, firePower = false)
                val sw = sz * (16f / 22f)
                PixelArtSprites.drawScaled(paintCanvas, bmp, RectF(cx - sw * 0.5f, cy - sz * 0.5f, cx + sw * 0.5f, cy + sz * 0.5f))
            }
            StudioStamp.STAR -> {
                val path = Path()
                for (i in 0 until 10) {
                    val r = if (i % 2 == 0) sz * 0.52f else sz * 0.22f
                    val a = Math.toRadians(i * 36.0 - 90.0)
                    val px = cx + (cos(a) * r).toFloat()
                    val py = cy + (sin(a) * r).toFloat()
                    if (i == 0) path.moveTo(px, py) else path.lineTo(px, py)
                }
                path.close()
                fillPaint.color = activeColor
                paintCanvas.drawPath(path, fillPaint)
                drawPaint.color = Color.WHITE
                drawPaint.strokeWidth = 2.5f
                paintCanvas.drawPath(path, drawPaint)
            }
            StudioStamp.HEART -> {
                val r = sz * 0.26f
                fillPaint.color = activeColor
                paintCanvas.drawCircle(cx - r * 0.72f, cy - r * 0.25f, r, fillPaint)
                paintCanvas.drawCircle(cx + r * 0.72f, cy - r * 0.25f, r, fillPaint)
                val tri = Path().apply {
                    moveTo(cx - r * 1.62f, cy)
                    lineTo(cx + r * 1.62f, cy)
                    lineTo(cx, cy + r * 1.85f)
                    close()
                }
                paintCanvas.drawPath(tri, fillPaint)
            }
            StudioStamp.NOTE -> {
                fillPaint.color = activeColor
                fillPaint.textAlign = Paint.Align.CENTER
                fillPaint.textSize = sz * 0.95f
                fillPaint.typeface = RetroUi.fontUiBold(context)
                paintCanvas.drawText("♫", cx, cy + sz * 0.32f, fillPaint)
            }
            StudioStamp.FLOWER -> {
                val r = sz * 0.22f
                fillPaint.color = activeColor
                for (i in 0 until 6) {
                    val a = Math.toRadians(i * 60.0)
                    paintCanvas.drawCircle(cx + (cos(a) * r * 1.15f).toFloat(), cy + (sin(a) * r * 1.15f).toFloat(), r * 0.85f, fillPaint)
                }
                fillPaint.color = RetroUi.GOLD
                paintCanvas.drawCircle(cx, cy, r * 0.72f, fillPaint)
            }
        }
    }

    /**
     * Fast scanline flood fill on the 640x400 paint buffer that stops cleanly at BOTH
     * existing paint color boundaries AND coloring-page line-art walls!
     */
    private fun floodFill(startX: Int, startY: Int, fillColor: Int) {
        if (startX !in 0 until ART_W || startY !in 0 until ART_H) return
        val paintPx = IntArray(ART_W * ART_H)
        paintBmp.getPixels(paintPx, 0, ART_W, 0, 0, ART_W, ART_H)

        val linePx = if (coloringPage != ColoringPage.BLANK) {
            IntArray(ART_W * ART_H).also { lineArtBmp.getPixels(it, 0, ART_W, 0, 0, ART_W, ART_H) }
        } else null

        val startIdx = startY * ART_W + startX
        if (linePx != null && Color.alpha(linePx[startIdx]) > 90) return
        val targetColor = paintPx[startIdx]
        if (targetColor == fillColor) return

        val visited = BooleanArray(ART_W * ART_H)
        val stack = IntArray(ART_W * ART_H)
        var sp = 0
        stack[sp++] = startIdx
        visited[startIdx] = true

        fun canFill(idx: Int): Boolean {
            if (visited[idx]) return false
            if (linePx != null && Color.alpha(linePx[idx]) > 90) return false
            val c = paintPx[idx]
            if (c == targetColor) return true
            // Slight anti-alias tolerance so fills hug strokes without ugly halos
            val da = kotlin.math.abs(Color.alpha(c) - Color.alpha(targetColor))
            val dr = kotlin.math.abs(Color.red(c) - Color.red(targetColor))
            val dg = kotlin.math.abs(Color.green(c) - Color.green(targetColor))
            val db = kotlin.math.abs(Color.blue(c) - Color.blue(targetColor))
            return da <= 28 && dr <= 28 && dg <= 28 && db <= 28
        }

        while (sp > 0) {
            val idx = stack[--sp]
            val x = idx % ART_W
            val y = idx / ART_W
            paintPx[idx] = fillColor

            if (x > 0 && canFill(idx - 1)) { visited[idx - 1] = true; stack[sp++] = idx - 1 }
            if (x < ART_W - 1 && canFill(idx + 1)) { visited[idx + 1] = true; stack[sp++] = idx + 1 }
            if (y > 0 && canFill(idx - ART_W)) { visited[idx - ART_W] = true; stack[sp++] = idx - ART_W }
            if (y < ART_H - 1 && canFill(idx + ART_W)) { visited[idx + ART_W] = true; stack[sp++] = idx + ART_W }
        }
        paintBmp.setPixels(paintPx, 0, ART_W, 0, 0, ART_W, ART_H)
    }

    /**
     * Draws bold, crisp closed-region coloring-book outlines onto [lineArtBmp] so Paint Bucket
     * fills every region cleanly and brush strokes never erase the picture!
     */
    private fun renderColoringPageOutline() {
        lineArtBmp.eraseColor(Color.TRANSPARENT)
        if (coloringPage == ColoringPage.BLANK) return

        val ink = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            color = paper.inkColor
            strokeWidth = 5.5f
            strokeCap = Paint.Cap.ROUND
            strokeJoin = Paint.Join.ROUND
        }
        val solidInk = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.FILL
            color = paper.inkColor
        }
        val c = lineArtCanvas
        val cx = ART_W * 0.5f

        when (coloringPage) {
            ColoringPage.CHIBI_MIKU -> {
                // Iconic flowing twin-tails (closed shapes for clean bucket fill!)
                val leftTail = Path().apply {
                    moveTo(212f, 120f)
                    cubicTo(115f, 120f, 82f, 235f, 108f, 355f)
                    lineTo(175f, 342f)
                    cubicTo(178f, 250f, 190f, 185f, 224f, 152f)
                    close()
                }
                val rightTail = Path().apply {
                    moveTo(428f, 120f)
                    cubicTo(525f, 120f, 558f, 235f, 532f, 355f)
                    lineTo(465f, 342f)
                    cubicTo(462f, 250f, 450f, 185f, 416f, 152f)
                    close()
                }
                c.drawPath(leftTail, ink)
                c.drawPath(rightTail, ink)

                // Hair ties (closed boxes)
                c.drawRoundRect(RectF(196f, 106f, 232f, 146f), 8f, 8f, ink)
                c.drawRoundRect(RectF(408f, 106f, 444f, 146f), 8f, 8f, ink)

                // Cute outfit torso + tie!
                val torso = Path().apply {
                    moveTo(254f, 272f)
                    lineTo(386f, 272f)
                    lineTo(418f, 385f)
                    lineTo(222f, 385f)
                    close()
                }
                c.drawPath(torso, ink)
                val tie = Path().apply {
                    moveTo(306f, 278f); lineTo(334f, 278f); lineTo(342f, 362f); lineTo(320f, 380f); lineTo(298f, 362f); close()
                }
                c.drawPath(tie, ink)

                // Head & bangs!
                c.drawCircle(cx, 175f, 102f, ink)
                val bangs = Path().apply {
                    moveTo(222f, 152f)
                    lineTo(255f, 124f); lineTo(278f, 156f)
                    lineTo(315f, 118f); lineTo(342f, 156f)
                    lineTo(378f, 122f); lineTo(418f, 152f)
                }
                c.drawPath(bangs, ink)

                // Headphones arc + earcups
                c.drawArc(RectF(206f, 58f, 434f, 286f), 192f, 156f, false, ink)
                c.drawRoundRect(RectF(200f, 154f, 224f, 212f), 8f, 8f, ink)
                c.drawRoundRect(RectF(416f, 154f, 440f, 212f), 8f, 8f, ink)

                // Expressive big anime eyes + cute smile
                c.drawOval(RectF(262f, 176f, 294f, 216f), ink)
                c.drawOval(RectF(346f, 176f, 378f, 216f), ink)
                c.drawCircle(278f, 198f, 8f, solidInk)
                c.drawCircle(362f, 198f, 8f, solidInk)
                c.drawArc(RectF(296f, 218f, 344f, 246f), 15f, 150f, false, ink)

                // Flanking big stars to color!
                drawOutlineStar(c, 74f, 88f, 32f, ink)
                drawOutlineStar(c, 566f, 88f, 32f, ink)
            }
            ColoringPage.TETO_DRILLS -> {
                // Iconic twin spiral drills on left & right!
                for (tier in 0..3) {
                    val y = 112f + tier * 56f
                    val w = 78f - tier * 10f
                    c.drawOval(RectF(170f - w, y, 226f, y + 54f), ink)
                    c.drawOval(RectF(414f, y, 470f + w, y + 54f), ink)
                }
                // Cute outfit + collar
                val body = Path().apply {
                    moveTo(255f, 275f); lineTo(385f, 275f); lineTo(415f, 386f); lineTo(225f, 386f); close()
                }
                c.drawPath(body, ink)
                c.drawCircle(cx, 178f, 98f, ink)
                val bangs = Path().apply {
                    moveTo(226f, 158f); lineTo(270f, 122f); lineTo(306f, 158f); lineTo(336f, 120f); lineTo(376f, 158f); lineTo(414f, 148f)
                }
                c.drawPath(bangs, ink)
                c.drawOval(RectF(264f, 176f, 296f, 214f), ink)
                c.drawOval(RectF(344f, 176f, 376f, 214f), ink)
                c.drawCircle(280f, 196f, 8f, solidInk)
                c.drawCircle(360f, 196f, 8f, solidInk)
                c.drawArc(RectF(298f, 216f, 342f, 248f), 10f, 160f, false, ink)
                // Big musical heart & star badges
                drawOutlineHeart(c, 82f, 94f, 32f, ink)
                drawOutlineStar(c, 558f, 94f, 34f, ink)
            }
            ColoringPage.MELODY_CASTLE -> {
                // Ground horizon
                c.drawLine(0f, 336f, ART_W.toFloat(), 336f, ink)
                // Rolling hills
                c.drawArc(RectF(-40f, 250f, 230f, 420f), 180f, 180f, false, ink)
                // Classic Warp Pipe on left!
                c.drawRect(RectF(72f, 240f, 168f, 270f), ink)
                c.drawRect(RectF(84f, 270f, 156f, 336f), ink)
                // Concert Castle in center-right!
                c.drawRect(RectF(255f, 180f, 515f, 336f), ink)
                // Battlements
                for (i in 0..4) {
                    val bx = 255f + i * 54f
                    c.drawRect(RectF(bx, 150f, bx + 42f, 180f), ink)
                }
                // Upper tower + flag
                c.drawRect(RectF(320f, 95f, 450f, 150f), ink)
                c.drawLine(385f, 35f, 385f, 95f, ink)
                val flag = Path().apply { moveTo(385f, 38f); lineTo(445f, 56f); lineTo(385f, 74f); close() }
                c.drawPath(flag, ink)
                // Arched gate + windows
                c.drawRoundRect(RectF(350f, 252f, 420f, 336f), 34f, 34f, ink)
                c.drawRoundRect(RectF(282f, 206f, 324f, 254f), 14f, 14f, ink)
                c.drawRoundRect(RectF(446f, 206f, 488f, 254f), 14f, 14f, ink)
                // Fluffy clouds & Sun!
                c.drawCircle(92f, 82f, 38f, ink)
                c.drawOval(RectF(176f, 52f, 290f, 108f), ink)
                c.drawOval(RectF(492f, 64f, 608f, 118f), ink)
            }
            ColoringPage.IDOL_STAGE -> {
                // Stage platform
                c.drawRect(RectF(40f, 310f, 600f, 380f), ink)
                // Stage speakers left & right
                c.drawRoundRect(RectF(56f, 178f, 154f, 310f), 10f, 10f, ink)
                c.drawCircle(105f, 218f, 24f, ink)
                c.drawCircle(105f, 274f, 28f, ink)
                c.drawRoundRect(RectF(486f, 178f, 584f, 310f), 10f, 10f, ink)
                c.drawCircle(535f, 218f, 24f, ink)
                c.drawCircle(535f, 274f, 28f, ink)
                // Giant Starlight Arch + Center Star + Mic Stand
                c.drawArc(RectF(146f, 36f, 494f, 384f), 180f, 180f, false, ink)
                drawOutlineStar(c, cx, 134f, 66f, ink)
                c.drawLine(cx, 224f, cx, 310f, ink)
                c.drawOval(RectF(cx - 18f, 198f, cx + 18f, 232f), ink)
                drawOutlineHeart(c, 190f, 128f, 28f, ink)
                drawOutlineHeart(c, 450f, 128f, 28f, ink)
            }
            ColoringPage.LEEK_SYNTH -> {
                // Giant Cute Miku Leek on left!
                c.drawRoundRect(RectF(132f, 165f, 194f, 355f), 26f, 26f, ink)
                c.drawOval(RectF(78f, 48f, 166f, 195f), ink)
                c.drawOval(RectF(160f, 48f, 248f, 195f), ink)
                c.drawCircle(148f, 238f, 7f, solidInk)
                c.drawCircle(178f, 238f, 7f, solidInk)
                c.drawArc(RectF(148f, 250f, 178f, 272f), 15f, 150f, false, ink)

                // Retro Synth Keyboard on right!
                c.drawRoundRect(RectF(274f, 156f, 594f, 344f), 14f, 14f, ink)
                // Control strip knobs
                c.drawCircle(312f, 186f, 14f, ink)
                c.drawCircle(358f, 186f, 14f, ink)
                c.drawRoundRect(RectF(406f, 172f, 566f, 200f), 8f, 8f, ink)
                // 7 white keys + 5 black keys
                val keyLeft = 290f
                val keyW = 41f
                for (k in 0..6) {
                    c.drawRect(RectF(keyLeft + k * keyW, 214f, keyLeft + (k + 1) * keyW, 330f), ink)
                }
                for (k in listOf(0, 1, 3, 4, 5)) {
                    c.drawRect(RectF(keyLeft + k * keyW + 26f, 214f, keyLeft + k * keyW + 54f, 282f), ink)
                }
                drawOutlineStar(c, 350f, 86f, 34f, ink)
                drawOutlineHeart(c, 456f, 86f, 32f, ink)
                drawOutlineStar(c, 554f, 86f, 28f, ink)
            }
            ColoringPage.BLANK -> Unit
        }
    }

    private fun drawOutlineStar(c: Canvas, cx: Float, cy: Float, radius: Float, paint: Paint) {
        val path = Path()
        for (i in 0 until 10) {
            val r = if (i % 2 == 0) radius else radius * 0.44f
            val a = Math.toRadians(i * 36.0 - 90.0)
            val px = cx + (cos(a) * r).toFloat()
            val py = cy + (sin(a) * r).toFloat()
            if (i == 0) path.moveTo(px, py) else path.lineTo(px, py)
        }
        path.close()
        c.drawPath(path, paint)
    }

    private fun drawOutlineHeart(c: Canvas, cx: Float, cy: Float, size: Float, paint: Paint) {
        val path = Path().apply {
            moveTo(cx, cy + size * 0.85f)
            cubicTo(cx - size * 1.35f, cy + size * 0.05f, cx - size * 1.15f, cy - size * 0.95f, cx, cy - size * 0.25f)
            cubicTo(cx + size * 1.15f, cy - size * 0.95f, cx + size * 1.35f, cy + size * 0.05f, cx, cy + size * 0.85f)
            close()
        }
        c.drawPath(path, paint)
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val w = width.toFloat()
        val h = height.toFloat()
        if (w <= 0f || h <= 0f) return
        computeArtDst(w, h)

        // Dark surround outside paper
        canvas.drawColor(Color.parseColor("#0B0F22"))
        // Paper base
        fillPaint.color = paper.bgColor
        canvas.drawRect(artDst, fillPaint)
        // Paint layer
        canvas.drawBitmap(paintBmp, artSrc, artDst, bmpPaint)
        // Coloring-book line art always crisp on top!
        if (coloringPage != ColoringPage.BLANK) {
            canvas.drawBitmap(lineArtBmp, artSrc, artDst, bmpPaint)
        }
        // Subtle vertical symmetry guide when Mirror mode is ON
        if (mirrorMode) {
            canvas.drawLine(artDst.centerX(), artDst.top, artDst.centerX(), artDst.bottom, mirrorGuidePaint)
        }
    }
}
