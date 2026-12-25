package com.erraticgalaxy.supermikubros.ui

import android.app.AlertDialog
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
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
import java.io.File
import java.io.FileOutputStream

/**
 * Creative 16-bit Diva Drawing & Pixel Art Studio!
 * Supports Freehand Brush, Pixel Block Brush, Rainbow Brush, Eraser, 10 Vocaloid colors,
 * 3 brush sizes, toggleable Miku/Star/Leek tracing stencils, Undo/Clear, and persistent Art Gallery saving.
 */
class DivaDrawingActivity : AppCompatActivity() {

    private lateinit var settings: SettingsManager
    private lateinit var shop: ShopManager
    private lateinit var canvasView: DivaSketchCanvasView
    private lateinit var modeBtn: android.widget.Button
    private lateinit var sizeBtn: android.widget.Button
    private lateinit var stencilBtn: android.widget.Button
    private lateinit var paletteRow: LinearLayout

    private val paletteColors = intArrayOf(
        Color.parseColor("#39C5BB"), // Miku Teal
        Color.parseColor("#FF4D8D"), // Diva Pink
        Color.parseColor("#E63956"), // Teto Crimson
        Color.parseColor("#FFD54F"), // Rin Gold
        Color.parseColor("#FF9EB5"), // Luka Rose
        Color.parseColor("#4ADE80"), // Gumi Lime
        Color.parseColor("#38BDF8"), // Sky Cyan
        Color.parseColor("#A78BFA"), // Star Violet
        Color.parseColor("#FFFFFF"), // Pure White
        Color.parseColor("#111827")  // Midnight Ink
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
            setPadding(RetroUi.dp(context, 12f), RetroUi.dp(context, 8f), RetroUi.dp(context, 12f), RetroUi.dp(context, 8f))
        }

        // Top toolbar: Back + Title + Undo + Clear + Gallery + Save Art
        val header = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply {
                bottomMargin = RetroUi.dp(context, 6f)
            }
        }
        header.addView(
            RetroUi.brickButton(this, "◀ BACK", BlockStyle.CASTLE_STONE, textSizeSp = 9.5f) { finish() }.apply {
                layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply {
                    marginEnd = RetroUi.dp(context, 8f)
                }
            }
        )
        header.addView(
            RetroUi.retroTitle(this, "🎨 DIVA STUDIO", 15f, RetroUi.GOLD).apply {
                layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
            }
        )
        header.addView(
            RetroUi.brickButton(this, "↶ UNDO", BlockStyle.CASTLE_STONE, textSizeSp = 9.5f) {
                canvasView.undo()
            }.apply {
                layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply {
                    marginEnd = RetroUi.dp(context, 6f)
                }
            }
        )
        header.addView(
            RetroUi.brickButton(this, "🗑 CLEAR", BlockStyle.DANGER_CRIMSON, textSizeSp = 9.5f) {
                canvasView.clearAll()
            }.apply {
                layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply {
                    marginEnd = RetroUi.dp(context, 6f)
                }
            }
        )
        header.addView(
            RetroUi.brickButton(this, "🖼 GALLERY", BlockStyle.MARIO_BRICK_TEAL, textSizeSp = 9.5f) {
                showGalleryDialog()
            }.apply {
                layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply {
                    marginEnd = RetroUi.dp(context, 6f)
                }
            }
        )
        header.addView(
            RetroUi.brickButton(this, "💾 SAVE ART", BlockStyle.QUESTION_GOLD, textSizeSp = 9.5f) {
                saveCurrentDrawing()
            }
        )
        root.addView(header)

        // Middle: Left Tool Column + Right Crisp Drawing Canvas
        val body = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f)
        }

        val toolsCol = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            background = RetroUi.panelBackground(context, RetroUi.PANEL_BG, RetroUi.MIKU_TEAL)
            setPadding(RetroUi.dp(context, 8f), RetroUi.dp(context, 8f), RetroUi.dp(context, 8f), RetroUi.dp(context, 8f))
            layoutParams = LinearLayout.LayoutParams(RetroUi.dp(context, 134f), LinearLayout.LayoutParams.MATCH_PARENT).apply {
                marginEnd = RetroUi.dp(context, 8f)
            }
        }

        modeBtn = RetroUi.brickButton(this, "✏ BRUSH", BlockStyle.MARIO_BRICK_PINK, textSizeSp = 9.5f) {
            canvasView.cycleBrushMode()
            refreshToolLabels()
        }.apply {
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply {
                bottomMargin = RetroUi.dp(context, 6f)
            }
        }
        toolsCol.addView(modeBtn)

        sizeBtn = RetroUi.brickButton(this, "● SIZE: M", BlockStyle.MARIO_BRICK_TEAL, textSizeSp = 9.5f) {
            canvasView.cycleBrushSize()
            refreshToolLabels()
        }.apply {
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply {
                bottomMargin = RetroUi.dp(context, 6f)
            }
        }
        toolsCol.addView(sizeBtn)

        stencilBtn = RetroUi.brickButton(this, "★ GUIDE: OFF", BlockStyle.CASTLE_STONE, textSizeSp = 9f) {
            canvasView.cycleStencil()
            refreshToolLabels()
        }.apply {
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply {
                bottomMargin = RetroUi.dp(context, 8f)
            }
        }
        toolsCol.addView(stencilBtn)

        toolsCol.addView(
            RetroUi.retroBody(this, "COLORS", 9f, RetroUi.GOLD).apply {
                gravity = Gravity.CENTER
                setPadding(0, 0, 0, RetroUi.dp(context, 4f))
            }
        )

        val palScroll = ScrollView(this).apply {
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f)
        }
        paletteRow = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
        }
        palScroll.addView(paletteRow)
        toolsCol.addView(palScroll)
        body.addView(toolsCol)

        // Framed Drawing Canvas
        val canvasFrame = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = RetroUi.panelBackground(context, Color.parseColor("#FF101630"), RetroUi.GOLD)
            setPadding(RetroUi.dp(context, 6f), RetroUi.dp(context, 6f), RetroUi.dp(context, 6f), RetroUi.dp(context, 6f))
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.MATCH_PARENT, 1f)
        }
        canvasView = DivaSketchCanvasView(this).apply {
            activeColor = paletteColors[0]
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.MATCH_PARENT)
        }
        canvasFrame.addView(canvasView)
        body.addView(canvasFrame)

        root.addView(body)
        setContentView(root)
        RetroUi.applyImmersiveFullscreen(this)
        renderPalette()
        refreshToolLabels()
    }

    override fun onResume() {
        super.onResume()
        RetroUi.applyImmersiveFullscreen(this)
        RetroUi.syncAudioSettings(this)
        ChiptuneEngine.playMusic(MusicTrack.SAKURA_MOONLIGHT, forceRestart = false)
        ChiptuneEngine.setPaused(false)
    }

    private fun refreshToolLabels() {
        modeBtn.text = when (canvasView.brushMode) {
            DivaSketchCanvasView.BrushMode.FREEHAND -> "✏ BRUSH"
            DivaSketchCanvasView.BrushMode.PIXEL -> "▦ PIXEL"
            DivaSketchCanvasView.BrushMode.RAINBOW -> "🌈 RAINBOW"
            DivaSketchCanvasView.BrushMode.ERASER -> "⌫ ERASER"
        }
        sizeBtn.text = when (canvasView.sizeIndex) {
            0 -> "● SIZE: S"
            1 -> "● SIZE: M"
            else -> "● SIZE: L"
        }
        stencilBtn.text = when (canvasView.stencilIndex) {
            0 -> "★ GUIDE: OFF"
            1 -> "★ GUIDE: MIKU"
            2 -> "★ GUIDE: STAR"
            else -> "★ GUIDE: LEEK"
        }
    }

    private fun renderPalette() {
        paletteRow.removeAllViews()
        for (rowIdx in paletteColors.indices step 2) {
            val row = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER
                layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply {
                    bottomMargin = RetroUi.dp(context, 6f)
                }
            }
            for (c in 0 until 2) {
                val idx = rowIdx + c
                if (idx >= paletteColors.size) continue
                val col = paletteColors[idx]
                val selected = idx == selectedColorIdx && canvasView.brushMode != DivaSketchCanvasView.BrushMode.ERASER
                val swatch = View(this).apply {
                    background = GradientDrawable().apply {
                        shape = GradientDrawable.OVAL
                        setColor(col)
                        setStroke(
                            RetroUi.dp(context, if (selected) 3f else 1.5f),
                            if (selected) RetroUi.GOLD else Color.parseColor("#64748B")
                        )
                    }
                    layoutParams = LinearLayout.LayoutParams(RetroUi.dp(context, 34f), RetroUi.dp(context, 34f)).apply {
                        marginStart = RetroUi.dp(context, 4f)
                        marginEnd = RetroUi.dp(context, 4f)
                    }
                    setOnClickListener {
                        selectedColorIdx = idx
                        canvasView.activeColor = col
                        if (canvasView.brushMode == DivaSketchCanvasView.BrushMode.ERASER) {
                            canvasView.brushMode = DivaSketchCanvasView.BrushMode.FREEHAND
                        }
                        ChiptuneEngine.playSfx(SfxType.MENU_MOVE)
                        renderPalette()
                        refreshToolLabels()
                    }
                }
                row.addView(swatch)
            }
            paletteRow.addView(row)
        }
    }

    private fun artDir(): File = File(filesDir, "diva_art").apply { mkdirs() }

    private fun saveCurrentDrawing() {
        if (canvasView.strokeCount < 3) {
            Toast.makeText(this, "Draw a bit more first (at least 3 strokes)!", Toast.LENGTH_SHORT).show()
            return
        }
        val bmp = canvasView.exportBitmap()
        if (bmp == null) {
            Toast.makeText(this, "Canvas not ready yet.", Toast.LENGTH_SHORT).show()
            return
        }
        try {
            val dir = artDir()
            val outFile = File(dir, "art_${System.currentTimeMillis()}.png")
            FileOutputStream(outFile).use { fos ->
                bmp.compress(Bitmap.CompressFormat.PNG, 95, fos)
            }
            // Keep gallery tidy (newest 12 drawings)
            val all = dir.listFiles { f -> f.extension == "png" }?.sortedByDescending { it.lastModified() } ?: emptyList()
            if (all.size > 12) {
                all.drop(12).forEach { it.delete() }
            }

            val savedTotal = all.size
            settings.recordMiniGameScore(MiniGameKind.PIXEL_DRAW.id, savedTotal)
            val earnedDp = 35
            shop.addPoints(earnedDp)
            ChiptuneEngine.playSfx(SfxType.SHOP_BUY)
            Toast.makeText(this, "Artwork saved to Gallery! +$earnedDp 💎 DP (Wallet: ${shop.balance} DP)", Toast.LENGTH_LONG).show()
        } catch (e: Throwable) {
            Toast.makeText(this, "Could not save art: ${e.message}", Toast.LENGTH_SHORT).show()
        }
    }

    private fun showGalleryDialog() {
        val files = artDir().listFiles { f -> f.extension == "png" }?.sortedByDescending { it.lastModified() } ?: emptyList()
        if (files.isEmpty()) {
            Toast.makeText(this, "No saved drawings yet — draw something and tap SAVE ART!", Toast.LENGTH_SHORT).show()
            return
        }
        val listCol = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(RetroUi.dp(context, 12f), RetroUi.dp(context, 10f), RetroUi.dp(context, 12f), RetroUi.dp(context, 10f))
            setBackgroundColor(Color.parseColor("#111730"))
        }
        for ((idx, file) in files.take(6).withIndex()) {
            val bmp = BitmapFactory.decodeFile(file.absolutePath) ?: continue
            val row = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                setPadding(0, RetroUi.dp(context, 4f), 0, RetroUi.dp(context, 4f))
            }
            row.addView(ImageView(this).apply {
                setImageBitmap(bmp)
                scaleType = ImageView.ScaleType.FIT_CENTER
                layoutParams = LinearLayout.LayoutParams(RetroUi.dp(context, 120f), RetroUi.dp(context, 72f)).apply {
                    marginEnd = RetroUi.dp(context, 10f)
                }
            })
            row.addView(RetroUi.retroBody(this, "Drawing #${idx + 1}", 11f, RetroUi.GOLD).apply {
                layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
            })
            row.addView(RetroUi.brickButton(this, "🗑", BlockStyle.DANGER_CRIMSON, textSizeSp = 10f) {
                file.delete()
                Toast.makeText(this, "Deleted Drawing #${idx + 1}", Toast.LENGTH_SHORT).show()
            })
            listCol.addView(row)
        }
        val scroll = ScrollView(this).apply { addView(listCol) }
        AlertDialog.Builder(this)
            .setTitle("🖼 Saved Diva Art (${files.size})")
            .setView(scroll)
            .setPositiveButton("Close", null)
            .show()
    }
}

private class DivaSketchCanvasView(context: Context) : View(context) {

    enum class BrushMode { FREEHAND, PIXEL, RAINBOW, ERASER }

    private data class DrawStroke(
        val mode: BrushMode,
        val path: Path?,
        val points: MutableList<Pair<Float, Float>>,
        val color: Int,
        val strokeWidth: Float
    )

    var brushMode: BrushMode = BrushMode.FREEHAND
    var activeColor: Int = Color.parseColor("#39C5BB")
    var sizeIndex: Int = 1 // 0=S, 1=M, 2=L
    var stencilIndex: Int = 0 // 0=Off, 1=Miku, 2=Star, 3=Leek

    val strokeCount: Int get() = strokes.size

    private val strokes = mutableListOf<DrawStroke>()
    private var currentStroke: DrawStroke? = null
    private var rainbowTick = 0
    private val rainbowPalette = intArrayOf(
        Color.parseColor("#FF4D8D"),
        Color.parseColor("#FF9F1C"),
        Color.parseColor("#FFD54F"),
        Color.parseColor("#4ADE80"),
        Color.parseColor("#39C5BB"),
        Color.parseColor("#38BDF8"),
        Color.parseColor("#A78BFA")
    )

    private val paperColor = Color.parseColor("#FFFDF7")
    private val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
    }
    private val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
    }
    private val guidePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        color = Color.argb(62, 57, 197, 187)
        strokeWidth = 4f
    }

    fun cycleBrushMode() {
        val all = BrushMode.entries
        brushMode = all[(brushMode.ordinal + 1) % all.size]
    }

    fun cycleBrushSize() {
        sizeIndex = (sizeIndex + 1) % 3
    }

    fun cycleStencil() {
        stencilIndex = (stencilIndex + 1) % 4
        invalidate()
    }

    fun undo() {
        if (strokes.isNotEmpty()) {
            strokes.removeAt(strokes.lastIndex)
            invalidate()
        }
    }

    fun clearAll() {
        strokes.clear()
        currentStroke = null
        invalidate()
    }

    private fun currentWidthPx(): Float {
        val d = resources.displayMetrics.density.coerceAtLeast(1f)
        return when (sizeIndex) {
            0 -> 5f * d
            1 -> 11f * d
            else -> 20f * d
        }
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        val x = event.x.coerceIn(0f, width.toFloat())
        val y = event.y.coerceIn(0f, height.toFloat())

        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                val col = when (brushMode) {
                    BrushMode.ERASER -> paperColor
                    BrushMode.RAINBOW -> rainbowPalette[rainbowTick++ % rainbowPalette.size]
                    else -> activeColor
                }
                val w = currentWidthPx()
                val p = if (brushMode == BrushMode.PIXEL) null else Path().apply { moveTo(x, y) }
                val st = DrawStroke(brushMode, p, mutableListOf(x to y), col, w)
                strokes.add(st)
                currentStroke = st
                invalidate()
                return true
            }
            MotionEvent.ACTION_MOVE -> {
                val st = currentStroke ?: return true
                if (st.mode == BrushMode.RAINBOW) {
                    // Add colorful connected mini-segments for silky rainbow trail!
                    val last = st.points.lastOrNull() ?: (x to y)
                    val segPath = Path().apply {
                        moveTo(last.first, last.second)
                        lineTo(x, y)
                    }
                    val nextCol = rainbowPalette[(rainbowTick++ / 3) % rainbowPalette.size]
                    val seg = DrawStroke(BrushMode.RAINBOW, segPath, mutableListOf(last, x to y), nextCol, st.strokeWidth)
                    strokes.add(seg)
                    currentStroke = seg
                } else if (st.mode == BrushMode.PIXEL) {
                    st.points.add(x to y)
                } else {
                    st.path?.lineTo(x, y)
                    st.points.add(x to y)
                }
                invalidate()
                return true
            }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                currentStroke = null
                invalidate()
                return true
            }
        }
        return super.onTouchEvent(event)
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        renderToCanvas(canvas, includeGuide = true)
    }

    fun exportBitmap(): Bitmap? {
        if (width <= 0 || height <= 0) return null
        val bmp = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        renderToCanvas(c, includeGuide = false)
        return bmp
    }

    private fun renderToCanvas(canvas: Canvas, includeGuide: Boolean) {
        val w = width.toFloat()
        val h = height.toFloat()
        if (w <= 0f || h <= 0f) return

        // Crisp art paper + subtle pixel grid dots
        canvas.drawColor(paperColor)
        fillPaint.color = Color.argb(26, 57, 197, 187)
        val gridStep = (resources.displayMetrics.density * 20f).coerceAtLeast(24f)
        var gx = gridStep
        while (gx < w) {
            var gy = gridStep
            while (gy < h) {
                canvas.drawCircle(gx, gy, 1.5f, fillPaint)
                gy += gridStep
            }
            gx += gridStep
        }

        if (includeGuide && stencilIndex > 0) {
            drawTracingGuide(canvas, w, h)
        }

        for (st in strokes) {
            if (st.mode == BrushMode.PIXEL) {
                fillPaint.color = st.color
                val cell = st.strokeWidth.coerceAtLeast(10f)
                for ((px, py) in st.points) {
                    val sx = (px / cell).toInt() * cell
                    val sy = (py / cell).toInt() * cell
                    canvas.drawRect(sx, sy, sx + cell, sy + cell, fillPaint)
                }
            } else {
                strokePaint.color = st.color
                strokePaint.strokeWidth = st.strokeWidth
                st.path?.let { canvas.drawPath(it, strokePaint) }
                if (st.points.size == 1) {
                    fillPaint.color = st.color
                    canvas.drawCircle(st.points[0].first, st.points[0].second, st.strokeWidth * 0.5f, fillPaint)
                }
            }
        }
    }

    private fun drawTracingGuide(canvas: Canvas, w: Float, h: Float) {
        val cx = w * 0.5f
        val cy = h * 0.5f
        val s = minOf(w, h) * 0.36f
        when (stencilIndex) {
            1 -> {
                // Cute Miku chibi head + iconic twin-tails outline!
                canvas.drawCircle(cx, cy - s * 0.10f, s * 0.55f, guidePaint)
                // Twin-tail ties
                canvas.drawRect(cx - s * 0.72f, cy - s * 0.45f, cx - s * 0.48f, cy - s * 0.22f, guidePaint)
                canvas.drawRect(cx + s * 0.48f, cy - s * 0.45f, cx + s * 0.72f, cy - s * 0.22f, guidePaint)
                // Flowing twin-tails
                val leftTail = RectF(cx - s * 1.15f, cy - s * 0.35f, cx - s * 0.55f, cy + s * 0.95f)
                val rightTail = RectF(cx + s * 0.55f, cy - s * 0.35f, cx + s * 1.15f, cy + s * 0.95f)
                canvas.drawOval(leftTail, guidePaint)
                canvas.drawOval(rightTail, guidePaint)
                // Eyes & smile
                canvas.drawCircle(cx - s * 0.20f, cy - s * 0.08f, s * 0.08f, guidePaint)
                canvas.drawCircle(cx + s * 0.20f, cy - s * 0.08f, s * 0.08f, guidePaint)
                canvas.drawArc(RectF(cx - s * 0.16f, cy + s * 0.04f, cx + s * 0.16f, cy + s * 0.24f), 15f, 150f, false, guidePaint)
            }
            2 -> {
                // Big 5-point Diva Star!
                val starPath = Path()
                for (i in 0 until 10) {
                    val r = if (i % 2 == 0) s * 1.05f else s * 0.44f
                    val angle = Math.toRadians((i * 36.0) - 90.0)
                    val px = cx + (kotlin.math.cos(angle) * r).toFloat()
                    val py = cy + (kotlin.math.sin(angle) * r).toFloat()
                    if (i == 0) starPath.moveTo(px, py) else starPath.lineTo(px, py)
                }
                starPath.close()
                canvas.drawPath(starPath, guidePaint)
            }
            3 -> {
                // Iconic Miku Leek!
                canvas.drawRoundRect(RectF(cx - s * 0.16f, cy - s * 0.10f, cx + s * 0.16f, cy + s * 0.95f), 20f, 20f, guidePaint)
                canvas.drawOval(RectF(cx - s * 0.42f, cy - s * 0.95f, cx + s * 0.04f, cy + s * 0.05f), guidePaint)
                canvas.drawOval(RectF(cx - s * 0.04f, cy - s * 0.95f, cx + s * 0.42f, cy + s * 0.05f), guidePaint)
            }
        }
    }
}
