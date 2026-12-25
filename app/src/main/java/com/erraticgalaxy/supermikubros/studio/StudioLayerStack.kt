package com.erraticgalaxy.supermikubros.studio

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.PorterDuff
import android.graphics.Rect

/**
 * Hardware-friendly multi-layer image stack for Diva Studio Pro 2.0.
 *
 * - HD 960×600 canvas (crisp on both phones and large tablets)
 * - Up to 4 independent Paint Layers (each with Name, Visibility, Opacity, Alpha Lock)
 * - Dedicated top Line-Art layer (never damaged by painting or erasing, adjustable opacity)
 * - Layer-scoped Undo/Redo history (fast, low-memory bitmap snapshots)
 * - Lightweight 320×200 RGB_565 Timelapse frame recorder (for PENUP-style playback!)
 */
class StudioLayer(
    var name: String,
    val bitmap: Bitmap,
    val canvas: Canvas = Canvas(bitmap),
    var visible: Boolean = true,
    var opacity: Float = 1.0f,
    var alphaLock: Boolean = false
) {
    fun clear() {
        canvas.drawColor(Color.TRANSPARENT, PorterDuff.Mode.CLEAR)
    }

    fun recycle() {
        if (!bitmap.isRecycled) bitmap.recycle()
    }
}

class StudioLayerStack(
    val width: Int = ART_WIDTH,
    val height: Int = ART_HEIGHT
) {
    companion object {
        const val ART_WIDTH = 960
        const val ART_HEIGHT = 600
        const val MAX_LAYERS = 4
        const val MAX_UNDO = 10
        const val TIMELAPSE_W = 320
        const val TIMELAPSE_H = 200
        const val MAX_TIMELAPSE_FRAMES = 42
    }

    private data class LayerSnapshot(
        val layerIndex: Int,
        val bitmap: Bitmap
    )

    val layers: MutableList<StudioLayer> = mutableListOf()
    var activeLayerIndex: Int = 0
        private set

    val lineArtBitmap: Bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
    val lineArtCanvas: Canvas = Canvas(lineArtBitmap)
    var lineArtOpacity: Float = 1.0f
    var lineArtVisible: Boolean = true

    private val undoStack = ArrayDeque<LayerSnapshot>()
    private val redoStack = ArrayDeque<LayerSnapshot>()

    private val timelapseFrames = ArrayList<Bitmap>(MAX_TIMELAPSE_FRAMES)
    private var strokesSinceTimelapse = 0

    private val compositePaint = Paint(Paint.FILTER_BITMAP_FLAG)
    private val timelapseDstRect = Rect(0, 0, TIMELAPSE_W, TIMELAPSE_H)
    private val fullSrcRect = Rect(0, 0, width, height)

    init {
        layers.add(createBlankLayer("Layer 1 • Base"))
        layers.add(createBlankLayer("Layer 2 • Shade"))
        activeLayerIndex = 0
    }

    private fun createBlankLayer(name: String): StudioLayer {
        val bmp = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        return StudioLayer(name = name, bitmap = bmp)
    }

    val activeLayer: StudioLayer
        get() = layers[activeLayerIndex.coerceIn(0, layers.lastIndex)]

    fun selectLayer(index: Int) {
        if (index in layers.indices) {
            activeLayerIndex = index
        }
    }

    fun addLayer(): Boolean {
        if (layers.size >= MAX_LAYERS) return false
        val newIdx = layers.size + 1
        val names = arrayOf("Base", "Shade", "Highlights", "Details")
        val suffix = names.getOrElse(layers.size) { "Art" }
        layers.add(createBlankLayer("Layer $newIdx • $suffix"))
        activeLayerIndex = layers.lastIndex
        return true
    }

    fun deleteActiveLayer(): Boolean {
        if (layers.size <= 1) {
            pushUndoSnapshot()
            activeLayer.clear()
            return true
        }
        clearHistory()
        val removed = layers.removeAt(activeLayerIndex)
        removed.recycle()
        activeLayerIndex = activeLayerIndex.coerceIn(0, layers.lastIndex)
        return true
    }

    fun mergeActiveLayerDown(): Boolean {
        if (activeLayerIndex <= 0 || layers.size < 2) return false
        val top = layers[activeLayerIndex]
        val below = layers[activeLayerIndex - 1]
        if (top.visible) {
            val p = Paint(Paint.FILTER_BITMAP_FLAG).apply {
                alpha = (top.opacity * 255f).toInt().coerceIn(0, 255)
            }
            below.canvas.drawBitmap(top.bitmap, 0f, 0f, p)
        }
        clearHistory()
        layers.removeAt(activeLayerIndex)
        top.recycle()
        activeLayerIndex = (activeLayerIndex - 1).coerceAtLeast(0)
        return true
    }

    fun moveActiveLayer(delta: Int): Boolean {
        val target = activeLayerIndex + delta
        if (target !in layers.indices) return false
        val layer = layers.removeAt(activeLayerIndex)
        layers.add(target, layer)
        activeLayerIndex = target
        clearHistory()
        return true
    }

    fun pushUndoSnapshot() {
        val layer = activeLayer
        val copy = layer.bitmap.copy(Bitmap.Config.ARGB_8888, false)
        undoStack.addLast(LayerSnapshot(activeLayerIndex, copy))
        while (undoStack.size > MAX_UNDO) {
            val old = undoStack.removeFirst()
            if (!old.bitmap.isRecycled) old.bitmap.recycle()
        }
        clearRedo()
    }

    fun canUndo(): Boolean = undoStack.isNotEmpty()
    fun canRedo(): Boolean = redoStack.isNotEmpty()

    fun undo(): Boolean {
        if (undoStack.isEmpty()) return false
        val snap = undoStack.removeLast()
        if (snap.layerIndex !in layers.indices) {
            if (!snap.bitmap.isRecycled) snap.bitmap.recycle()
            return false
        }
        val target = layers[snap.layerIndex]
        val currentCopy = target.bitmap.copy(Bitmap.Config.ARGB_8888, false)
        redoStack.addLast(LayerSnapshot(snap.layerIndex, currentCopy))
        target.clear()
        target.canvas.drawBitmap(snap.bitmap, 0f, 0f, null)
        if (!snap.bitmap.isRecycled) snap.bitmap.recycle()
        activeLayerIndex = snap.layerIndex
        return true
    }

    fun redo(): Boolean {
        if (redoStack.isEmpty()) return false
        val snap = redoStack.removeLast()
        if (snap.layerIndex !in layers.indices) {
            if (!snap.bitmap.isRecycled) snap.bitmap.recycle()
            return false
        }
        val target = layers[snap.layerIndex]
        val currentCopy = target.bitmap.copy(Bitmap.Config.ARGB_8888, false)
        undoStack.addLast(LayerSnapshot(snap.layerIndex, currentCopy))
        target.clear()
        target.canvas.drawBitmap(snap.bitmap, 0f, 0f, null)
        if (!snap.bitmap.isRecycled) snap.bitmap.recycle()
        activeLayerIndex = snap.layerIndex
        return true
    }

    fun clearAllPaintLayers() {
        clearHistory()
        for (layer in layers) layer.clear()
        clearTimelapse()
    }

    fun clearHistory() {
        while (undoStack.isNotEmpty()) {
            val s = undoStack.removeFirst()
            if (!s.bitmap.isRecycled) s.bitmap.recycle()
        }
        clearRedo()
    }

    private fun clearRedo() {
        while (redoStack.isNotEmpty()) {
            val s = redoStack.removeFirst()
            if (!s.bitmap.isRecycled) s.bitmap.recycle()
        }
    }

    /**
     * Renders paper background + all visible paint layers + optional top Line-Art layer
     * into a single flattened ARGB_8888 bitmap (used for saving, exporting, and Eyedropper/Fill).
     */
    fun flattenToBitmap(paperColor: Int, includeLineArt: Boolean = true): Bitmap {
        val out = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val c = Canvas(out)
        c.drawColor(paperColor)
        for (layer in layers) {
            if (!layer.visible) continue
            compositePaint.alpha = (layer.opacity * 255f).toInt().coerceIn(0, 255)
            c.drawBitmap(layer.bitmap, 0f, 0f, compositePaint)
        }
        if (includeLineArt && lineArtVisible) {
            compositePaint.alpha = (lineArtOpacity * 255f).toInt().coerceIn(0, 255)
            c.drawBitmap(lineArtBitmap, 0f, 0f, compositePaint)
        }
        compositePaint.alpha = 255
        return out
    }

    /**
     * Samples the exact composited RGB color at canvas coordinates (x, y) for the Eyedropper tool.
     */
    fun sampleCompositedColor(x: Int, y: Int, paperColor: Int): Int {
        val px = x.coerceIn(0, width - 1)
        val py = y.coerceIn(0, height - 1)
        var r = Color.red(paperColor).toFloat()
        var g = Color.green(paperColor).toFloat()
        var b = Color.blue(paperColor).toFloat()

        for (layer in layers) {
            if (!layer.visible) continue
            val c = layer.bitmap.getPixel(px, py)
            val a = (Color.alpha(c) / 255f) * layer.opacity
            if (a > 0.001f) {
                r = Color.red(c) * a + r * (1f - a)
                g = Color.green(c) * a + g * (1f - a)
                b = Color.blue(c) * a + b * (1f - a)
            }
        }
        if (lineArtVisible) {
            val c = lineArtBitmap.getPixel(px, py)
            val a = (Color.alpha(c) / 255f) * lineArtOpacity
            if (a > 0.001f) {
                r = Color.red(c) * a + r * (1f - a)
                g = Color.green(c) * a + g * (1f - a)
                b = Color.blue(c) * a + b * (1f - a)
            }
        }
        return Color.rgb(
            r.toInt().coerceIn(0, 255),
            g.toInt().coerceIn(0, 255),
            b.toInt().coerceIn(0, 255)
        )
    }

    /**
     * Records a lightweight 320×200 RGB_565 keyframe for PENUP-style Timelapse Replay!
     */
    fun recordTimelapseFrame(paperColor: Int, force: Boolean = false) {
        strokesSinceTimelapse++
        if (!force && timelapseFrames.isNotEmpty() && strokesSinceTimelapse < 2) return
        strokesSinceTimelapse = 0

        if (timelapseFrames.size >= MAX_TIMELAPSE_FRAMES) {
            // Thin out every 2nd older frame to keep the full drawing journey from start to finish!
            val thinned = ArrayList<Bitmap>(MAX_TIMELAPSE_FRAMES)
            for (i in timelapseFrames.indices) {
                if (i == 0 || i % 2 == 1) {
                    thinned.add(timelapseFrames[i])
                } else {
                    if (!timelapseFrames[i].isRecycled) timelapseFrames[i].recycle()
                }
            }
            timelapseFrames.clear()
            timelapseFrames.addAll(thinned)
        }

        val frame = Bitmap.createBitmap(TIMELAPSE_W, TIMELAPSE_H, Bitmap.Config.RGB_565)
        val c = Canvas(frame)
        c.drawColor(paperColor)
        for (layer in layers) {
            if (!layer.visible) continue
            compositePaint.alpha = (layer.opacity * 255f).toInt().coerceIn(0, 255)
            c.drawBitmap(layer.bitmap, fullSrcRect, timelapseDstRect, compositePaint)
        }
        if (lineArtVisible) {
            compositePaint.alpha = (lineArtOpacity * 255f).toInt().coerceIn(0, 255)
            c.drawBitmap(lineArtBitmap, fullSrcRect, timelapseDstRect, compositePaint)
        }
        compositePaint.alpha = 255
        timelapseFrames.add(frame)
    }

    fun getTimelapseFrames(): List<Bitmap> = timelapseFrames.toList()

    fun clearTimelapse() {
        for (f in timelapseFrames) {
            if (!f.isRecycled) f.recycle()
        }
        timelapseFrames.clear()
        strokesSinceTimelapse = 0
    }

    fun recycleAll() {
        clearHistory()
        clearTimelapse()
        for (layer in layers) layer.recycle()
        layers.clear()
        if (!lineArtBitmap.isRecycled) lineArtBitmap.recycle()
    }
}
