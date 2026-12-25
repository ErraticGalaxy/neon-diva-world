package com.erraticgalaxy.supermikubros.studio

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.DashPathEffect
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.RectF
import android.view.MotionEvent
import android.view.View
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

/**
 * Interactive 60-FPS HD Drawing & Coloring Viewport for Diva Studio Pro 2.0.
 *
 * Features:
 * - 2-Finger Pinch-to-Zoom (1.0× to 5.0×) & 2-Finger Drag Pan
 * - 2-Finger quick tap = Undo, 3-Finger quick tap = Redo
 * - Stylus/S-Pen pressure + finger velocity tapering with smooth quadratic Bézier interpolation
 * - Multi-layer compositing (up to 4 paint layers + protected top Line-Art layer)
 * - PENUP-style Live Drawing step-by-step ghost guide overlay
 * - Floating Eyedropper color loupe ring + symmetry axis & grid guides
 */
class StudioCanvasView(context: Context) : View(context) {

    val stack = StudioLayerStack()
    val brushEngine = StudioBrushEngine()
    val brush = StudioBrushState()

    var paper: StudioPaper = StudioPaper.PAPER
        private set
    var coloringPage: ColoringPage = ColoringPage.CHIBI_MIKU
        private set

    // PENUP-inspired Live Drawing state
    var activeLesson: LiveLesson? = null
        private set
    var lessonStepIndex: Int = 0
        private set
    var lessonGuideOpacity: Float = 0.85f

    // Callbacks to host Activity
    var onColorPicked: ((Int) -> Unit)? = null
    var onZoomChanged: ((Float) -> Unit)? = null
    var onHistoryChanged: (() -> Unit)? = null
    var onActionSfx: ((Boolean) -> Unit)? = null

    // Viewport transform (art coords 0..960, 0..600 -> view coords)
    private var baseScale = 1f
    private var baseOffsetX = 0f
    private var baseOffsetY = 0f
    private var userZoom = 1f
    private var userPanX = 0f
    private var userPanY = 0f
    private val viewMatrix = Matrix()
    private val inverseMatrix = Matrix()
    private val tempPt = FloatArray(2)

    // Drawing gesture state
    private var isDrawing = false
    private var lastArtX = 0f
    private var lastArtY = 0f
    private var prevMidX = 0f
    private var prevMidY = 0f
    private var lastMoveTimeMs = 0L

    // Eyedropper floating loupe
    private var loupeActive = false
    private var loupeViewX = 0f
    private var loupeViewY = 0f
    private var loupeColor = Color.WHITE

    // Multi-touch pan/zoom & tap-undo detection
    private var isMultiTouch = false
    private var maxPointersInGesture = 0
    private var multiTouchStartMs = 0L
    private var multiTouchMovedDist = 0f
    private var prevSpan = 0f
    private var prevFocusX = 0f
    private var prevFocusY = 0f

    // Reusable paints (zero per-frame allocations)
    private val bgPaint = Paint()
    private val layerPaint = Paint(Paint.FILTER_BITMAP_FLAG)
    private val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 3f
        color = 0xFF39C5BB.toInt()
    }
    private val guidePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 2f
        color = 0x9939C5BB.toInt()
        pathEffect = DashPathEffect(floatArrayOf(10f, 8f), 0f)
    }
    private val gridPaint = Paint().apply {
        style = Paint.Style.STROKE
        strokeWidth = 1f
        color = 0x3364748B
    }
    private val loupeFillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
    private val loupeRingPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 6f
        color = Color.WHITE
    }
    private val loupeOuterPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 3f
        color = 0xFF0F172A.toInt()
    }

    init {
        redrawLineArtLayer()
        stack.recordTimelapseFrame(paper.bgColor, force = true)
    }

    fun setPaperTheme(newPaper: StudioPaper) {
        paper = newPaper
        redrawLineArtLayer()
        invalidate()
    }

    fun selectColoringPage(page: ColoringPage, clearPaint: Boolean = false) {
        coloringPage = page
        if (page != ColoringPage.BLANK) {
            activeLesson = null
        }
        if (clearPaint) {
            stack.clearAllPaintLayers()
        }
        redrawLineArtLayer()
        if (clearPaint) {
            stack.recordTimelapseFrame(paper.bgColor, force = true)
        }
        onHistoryChanged?.invoke()
        invalidate()
    }

    fun startLiveLesson(lesson: LiveLesson?) {
        activeLesson = lesson
        lessonStepIndex = 0
        if (lesson != null) {
            coloringPage = ColoringPage.BLANK
            redrawLineArtLayer()
        }
        invalidate()
    }

    fun setLessonStep(index: Int) {
        val lesson = activeLesson ?: return
        lessonStepIndex = index.coerceIn(0, lesson.steps.lastIndex)
        invalidate()
    }

    fun redrawLineArtLayer() {
        StudioColoringBook.renderColoringPage(
            stack.lineArtCanvas,
            coloringPage,
            paper.inkColor,
            stack.width,
            stack.height
        )
    }

    fun resetZoom() {
        userZoom = 1f
        userPanX = 0f
        userPanY = 0f
        updateTransformMatrix()
        onZoomChanged?.invoke(userZoom)
        invalidate()
    }

    fun getCurrentZoom(): Float = userZoom

    fun undo(): Boolean {
        val ok = stack.undo()
        if (ok) {
            onHistoryChanged?.invoke()
            invalidate()
        }
        return ok
    }

    fun redo(): Boolean {
        val ok = stack.redo()
        if (ok) {
            onHistoryChanged?.invoke()
            invalidate()
        }
        return ok
    }

    fun clearActiveLayer() {
        stack.pushUndoSnapshot()
        stack.activeLayer.clear()
        stack.recordTimelapseFrame(paper.bgColor, force = true)
        onHistoryChanged?.invoke()
        invalidate()
    }

    fun clearAllAndReset() {
        stack.clearAllPaintLayers()
        stack.recordTimelapseFrame(paper.bgColor, force = true)
        onHistoryChanged?.invoke()
        invalidate()
    }

    fun loadArtworkIntoCanvas(bmp: Bitmap) {
        coloringPage = ColoringPage.BLANK
        activeLesson = null
        redrawLineArtLayer()
        stack.clearAllPaintLayers()
        val dst = Rect(0, 0, stack.width, stack.height)
        val src = Rect(0, 0, bmp.width, bmp.height)
        stack.selectLayer(0)
        stack.activeLayer.canvas.drawBitmap(bmp, src, dst, Paint(Paint.FILTER_BITMAP_FLAG))
        stack.recordTimelapseFrame(paper.bgColor, force = true)
        resetZoom()
        onHistoryChanged?.invoke()
        invalidate()
    }

    fun exportFlattenedBitmap(): Bitmap = stack.flattenToBitmap(paper.bgColor, includeLineArt = true)

    fun releaseResources() {
        stack.recycleAll()
    }

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        super.onSizeChanged(w, h, oldw, oldh)
        if (w <= 0 || h <= 0) return
        val pad = 8f
        val availW = max(1f, w - pad * 2f)
        val availH = max(1f, h - pad * 2f)
        baseScale = min(availW / stack.width, availH / stack.height)
        baseOffsetX = (w - stack.width * baseScale) * 0.5f
        baseOffsetY = (h - stack.height * baseScale) * 0.5f
        updateTransformMatrix()
    }

    private fun updateTransformMatrix() {
        val totalScale = baseScale * userZoom
        val cx = width * 0.5f
        val cy = height * 0.5f
        // Clamp pan so canvas never flies completely off-screen
        val maxPanX = max(0f, (stack.width * totalScale - width) * 0.5f + width * 0.25f)
        val maxPanY = max(0f, (stack.height * totalScale - height) * 0.5f + height * 0.25f)
        userPanX = userPanX.coerceIn(-maxPanX, maxPanX)
        userPanY = userPanY.coerceIn(-maxPanY, maxPanY)

        viewMatrix.reset()
        viewMatrix.postTranslate(-stack.width * 0.5f, -stack.height * 0.5f)
        viewMatrix.postScale(totalScale, totalScale)
        viewMatrix.postTranslate(cx + userPanX, cy + userPanY)
        viewMatrix.invert(inverseMatrix)
    }

    private fun viewToArt(vx: Float, vy: Float): Pair<Float, Float> {
        tempPt[0] = vx
        tempPt[1] = vy
        inverseMatrix.mapPoints(tempPt)
        return tempPt[0] to tempPt[1]
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        // Dark studio workbench surround
        canvas.drawColor(0xFF0A0F1E.toInt())

        canvas.save()
        canvas.concat(viewMatrix)

        // 1. Paper surface
        bgPaint.color = paper.bgColor
        canvas.drawRect(0f, 0f, stack.width.toFloat(), stack.height.toFloat(), bgPaint)

        // 2. All visible paint layers
        for (layer in stack.layers) {
            if (!layer.visible) continue
            layerPaint.alpha = (layer.opacity * 255f).toInt().coerceIn(0, 255)
            canvas.drawBitmap(layer.bitmap, 0f, 0f, layerPaint)
        }

        // 3. Protected top Line-Art layer
        if (stack.lineArtVisible && coloringPage != ColoringPage.BLANK) {
            layerPaint.alpha = (stack.lineArtOpacity * 255f).toInt().coerceIn(0, 255)
            canvas.drawBitmap(stack.lineArtBitmap, 0f, 0f, layerPaint)
        }
        layerPaint.alpha = 255

        // 4. Optional PENUP Live Drawing step-by-step guide overlay
        activeLesson?.let { lesson ->
            StudioColoringBook.renderLiveLessonGuide(
                canvas,
                lesson,
                lessonStepIndex,
                lessonGuideOpacity,
                stack.width,
                stack.height
            )
        }

        // 5. Optional Studio Grid overlay (Rule of thirds + light grid)
        if (brush.showGridOverlay) {
            val step = 60f
            var gx = step
            while (gx < stack.width) {
                canvas.drawLine(gx, 0f, gx, stack.height.toFloat(), gridPaint)
                gx += step
            }
            var gy = step
            while (gy < stack.height) {
                canvas.drawLine(0f, gy, stack.width.toFloat(), gy, gridPaint)
                gy += step
            }
        }

        // 6. Symmetry axis guides
        drawSymmetryGuides(canvas)

        // 7. Crisp studio frame border
        canvas.drawRect(0f, 0f, stack.width.toFloat(), stack.height.toFloat(), borderPaint)
        canvas.restore()

        // 8. Floating Eyedropper Magnifier Ring in screen space!
        if (loupeActive) {
            val ly = (loupeViewY - 72f).coerceAtLeast(52f)
            loupeFillPaint.color = loupeColor
            canvas.drawCircle(loupeViewX, ly, 34f, loupeFillPaint)
            canvas.drawCircle(loupeViewX, ly, 34f, loupeRingPaint)
            canvas.drawCircle(loupeViewX, ly, 37f, loupeOuterPaint)
        }
    }

    private fun drawSymmetryGuides(canvas: Canvas) {
        val w = stack.width.toFloat()
        val h = stack.height.toFloat()
        val cx = w * 0.5f
        val cy = h * 0.5f
        when (brush.symmetry) {
            SymmetryMode.OFF -> Unit
            SymmetryMode.VERTICAL -> canvas.drawLine(cx, 0f, cx, h, guidePaint)
            SymmetryMode.HORIZONTAL -> canvas.drawLine(0f, cy, w, cy, guidePaint)
            SymmetryMode.QUAD -> {
                canvas.drawLine(cx, 0f, cx, h, guidePaint)
                canvas.drawLine(0f, cy, w, cy, guidePaint)
            }
            SymmetryMode.MANDALA_6 -> {
                val r = hypot(cx, cy)
                for (i in 0 until 3) {
                    val a = i * PI / 3.0
                    val dx = (cos(a) * r).toFloat()
                    val dy = (sin(a) * r).toFloat()
                    canvas.drawLine(cx - dx, cy - dy, cx + dx, cy + dy, guidePaint)
                }
            }
        }
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        val action = event.actionMasked
        val pointerCount = event.pointerCount
        if (pointerCount > maxPointersInGesture) {
            maxPointersInGesture = pointerCount
        }

        // --- Multi-touch Pinch-to-Zoom, 2-Finger Pan, and 2/3-Finger Tap Undo/Redo ---
        if (pointerCount >= 2 || isMultiTouch) {
            when (action) {
                MotionEvent.ACTION_POINTER_DOWN -> {
                    if (!isMultiTouch) {
                        // Cancel any accidental 1-finger stroke just started before 2nd finger landed
                        if (isDrawing) {
                            isDrawing = false
                            brushEngine.endStroke()
                            stack.undo()
                            onHistoryChanged?.invoke()
                        }
                        loupeActive = false
                        isMultiTouch = true
                        multiTouchStartMs = System.currentTimeMillis()
                        multiTouchMovedDist = 0f
                    }
                    if (pointerCount >= 2) {
                        prevSpan = pointerSpan(event)
                        prevFocusX = (event.getX(0) + event.getX(1)) * 0.5f
                        prevFocusY = (event.getY(0) + event.getY(1)) * 0.5f
                    }
                    invalidate()
                    return true
                }

                MotionEvent.ACTION_MOVE -> {
                    if (pointerCount >= 2) {
                        val span = pointerSpan(event)
                        val fx = (event.getX(0) + event.getX(1)) * 0.5f
                        val fy = (event.getY(0) + event.getY(1)) * 0.5f
                        val dFocus = hypot(fx - prevFocusX, fy - prevFocusY)
                        val dSpan = kotlin.math.abs(span - prevSpan)
                        multiTouchMovedDist += dFocus + dSpan

                        if (prevSpan > 12f && span > 12f) {
                            val factor = span / prevSpan
                            val newZoom = (userZoom * factor).coerceIn(1.0f, 5.0f)
                            val applied = newZoom / userZoom
                            userZoom = newZoom
                            userPanX = (userPanX + (fx - prevFocusX)) * applied
                            userPanY = (userPanY + (fy - prevFocusY)) * applied
                            updateTransformMatrix()
                            onZoomChanged?.invoke(userZoom)
                        }
                        prevSpan = span
                        prevFocusX = fx
                        prevFocusY = fy
                        invalidate()
                    }
                    return true
                }

                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                    val elapsed = System.currentTimeMillis() - multiTouchStartMs
                    if (elapsed < 280L && multiTouchMovedDist < 36f) {
                        if (maxPointersInGesture == 2) {
                            if (undo()) onActionSfx?.invoke(false)
                        } else if (maxPointersInGesture >= 3) {
                            if (redo()) onActionSfx?.invoke(true)
                        }
                    }
                    isMultiTouch = false
                    maxPointersInGesture = 0
                    return true
                }
            }
            return true
        }

        // --- Single-finger / Stylus Drawing, Smart Fill, Stamps, Eyedropper ---
        val (ax, ay) = viewToArt(event.x, event.y)
        val insideCanvas = ax in 0f..stack.width.toFloat() && ay in 0f..stack.height.toFloat()

        when (action) {
            MotionEvent.ACTION_DOWN -> {
                maxPointersInGesture = 1
                if (!insideCanvas) return true

                when (brush.tool) {
                    StudioTool.EYEDROPPER -> {
                        sampleEyedropper(event.x, event.y, ax, ay)
                        return true
                    }

                    StudioTool.FILL -> {
                        stack.pushUndoSnapshot()
                        val filled = brushEngine.smartFloodFill(
                            stack,
                            ax.toInt(),
                            ay.toInt(),
                            brush.color,
                            autoExpand = brush.autoExpandFill
                        )
                        if (filled) {
                            stack.recordTimelapseFrame(paper.bgColor, force = true)
                            onHistoryChanged?.invoke()
                            onActionSfx?.invoke(true)
                        } else {
                            stack.undo()
                        }
                        invalidate()
                        return true
                    }

                    StudioTool.STAMP -> {
                        stack.pushUndoSnapshot()
                        brushEngine.placeStamp(stack.activeLayer, ax, ay, brush)
                        stack.recordTimelapseFrame(paper.bgColor, force = true)
                        onHistoryChanged?.invoke()
                        onActionSfx?.invoke(true)
                        invalidate()
                        return true
                    }

                    else -> {
                        stack.pushUndoSnapshot()
                        isDrawing = true
                        lastArtX = ax
                        lastArtY = ay
                        prevMidX = ax
                        prevMidY = ay
                        lastMoveTimeMs = System.currentTimeMillis()
                        brushEngine.beginStroke(stack.activeLayer, ax, ay, brush, paper.bgColor)
                        val p = computeEffectivePressure(event, 0f, 16L)
                        brushEngine.drawSegment(stack.activeLayer, ax, ay, ax, ay, p, brush)
                        onHistoryChanged?.invoke()
                        invalidate()
                        return true
                    }
                }
            }

            MotionEvent.ACTION_MOVE -> {
                if (brush.tool == StudioTool.EYEDROPPER) {
                    if (insideCanvas) sampleEyedropper(event.x, event.y, ax, ay)
                    return true
                }
                if (isDrawing) {
                    val now = System.currentTimeMillis()
                    val dt = max(1L, now - lastMoveTimeMs)
                    val dist = hypot(ax - lastArtX, ay - lastArtY)
                    if (dist >= 1.2f) {
                        val pressure = computeEffectivePressure(event, dist, dt)
                        val midX = (lastArtX + ax) * 0.5f
                        val midY = (lastArtY + ay) * 0.5f
                        // Smooth 2-substep quadratic interpolation for silky curves
                        val qx = 0.25f * prevMidX + 0.5f * lastArtX + 0.25f * midX
                        val qy = 0.25f * prevMidY + 0.5f * lastArtY + 0.25f * midY
                        brushEngine.drawSegment(stack.activeLayer, prevMidX, prevMidY, qx, qy, pressure, brush)
                        brushEngine.drawSegment(stack.activeLayer, qx, qy, midX, midY, pressure, brush)
                        prevMidX = midX
                        prevMidY = midY
                        lastArtX = ax
                        lastArtY = ay
                        lastMoveTimeMs = now
                        invalidate()
                    }
                }
                return true
            }

            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                if (loupeActive) {
                    loupeActive = false
                    onColorPicked?.invoke(loupeColor)
                    invalidate()
                }
                if (isDrawing) {
                    brushEngine.drawSegment(stack.activeLayer, prevMidX, prevMidY, ax, ay, 0.85f, brush)
                    brushEngine.endStroke()
                    isDrawing = false
                    stack.recordTimelapseFrame(paper.bgColor)
                    invalidate()
                }
                maxPointersInGesture = 0
                return true
            }
        }
        return true
    }

    private fun sampleEyedropper(vx: Float, vy: Float, ax: Float, ay: Float) {
        loupeColor = stack.sampleCompositedColor(ax.toInt(), ay.toInt(), paper.bgColor)
        loupeViewX = vx
        loupeViewY = vy
        loupeActive = true
        invalidate()
    }

    private fun computeEffectivePressure(event: MotionEvent, dist: Float, dtMs: Long): Float {
        // Real S-Pen / Stylus pressure if present!
        if (event.getToolType(0) == MotionEvent.TOOL_TYPE_STYLUS) {
            return (0.35f + event.pressure * 0.95f).coerceIn(0.35f, 1.35f)
        }
        // Otherwise natural finger velocity tapering for Ink Pen (faster = sleeker taper!)
        return if (brush.tool == StudioTool.INK_PEN) {
            val speed = dist / dtMs.toFloat()
            (1.12f - speed * 0.22f).coerceIn(0.55f, 1.15f)
        } else {
            1.0f
        }
    }

    private fun pointerSpan(event: MotionEvent): Float {
        val dx = event.getX(0) - event.getX(1)
        val dy = event.getY(0) - event.getY(1)
        return hypot(dx, dy)
    }
}
