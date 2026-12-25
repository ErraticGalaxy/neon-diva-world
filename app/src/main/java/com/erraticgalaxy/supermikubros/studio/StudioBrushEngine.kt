package com.erraticgalaxy.supermikubros.studio

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.graphics.RadialGradient
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Shader
import com.erraticgalaxy.supermikubros.graphics.PixelArtSprites
import com.erraticgalaxy.supermikubros.graphics.SpritePose
import com.erraticgalaxy.supermikubros.model.PlayableCharacter
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.random.Random

/**
 * Procedural artist brush, smudge, sticker stamp, symmetry transform, and anti-fringe
 * reference-aware Smart Flood Fill engine for Diva Studio Pro 2.0.
 */
class StudioBrushEngine {

    private val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
    }
    private val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
    }
    private val spritePaint = Paint().apply {
        isFilterBitmap = false
        isAntiAlias = false
    }

    private val srcAtopMode = PorterDuffXfermode(PorterDuff.Mode.SRC_ATOP)
    private val clearMode = PorterDuffXfermode(PorterDuff.Mode.CLEAR)

    private var rainbowHue = 0f
    private var smudgeColor: Int = Color.TRANSPARENT
    private var hasSmudgeSample = false
    private val rng = Random(42)

    // Precomputed cos/sin for 6-way radial mandala symmetry
    private val mandalaCos = FloatArray(6) { i -> cos(i * PI / 3.0).toFloat() }
    private val mandalaSin = FloatArray(6) { i -> sin(i * PI / 3.0).toFloat() }

    fun beginStroke(layer: StudioLayer, x: Float, y: Float, brush: StudioBrushState, paperColor: Int) {
        if (brush.tool == StudioTool.SMUDGE) {
            val ix = x.toInt().coerceIn(0, layer.bitmap.width - 1)
            val iy = y.toInt().coerceIn(0, layer.bitmap.height - 1)
            val c = layer.bitmap.getPixel(ix, iy)
            smudgeColor = if (Color.alpha(c) > 20) c else paperColor
            hasSmudgeSample = true
        } else {
            hasSmudgeSample = false
        }
    }

    fun endStroke() {
        hasSmudgeSample = false
    }

    /**
     * Draws a smooth stroke segment (from p0 to p1, optionally smoothed with quadratic control point)
     * across all active symmetry axes, honoring Alpha Lock and stylus pressure / velocity tapering.
     */
    fun drawSegment(
        layer: StudioLayer,
        x0: Float,
        y0: Float,
        x1: Float,
        y1: Float,
        pressure: Float,
        brush: StudioBrushState
    ) {
        val w = layer.bitmap.width.toFloat()
        val h = layer.bitmap.height.toFloat()
        val xfer = if (brush.tool == StudioTool.ERASER) {
            clearMode
        } else if (layer.alphaLock) {
            srcAtopMode
        } else {
            null
        }

        val activeColor = if (brush.tool == StudioTool.RAINBOW) {
            rainbowHue = (rainbowHue + hypot(x1 - x0, y1 - y0) * 0.45f + 1.5f) % 360f
            Color.HSVToColor(floatArrayOf(rainbowHue, 0.88f, 1.0f))
        } else {
            brush.color
        }

        val effectiveSize = (brush.sizePx * pressure.coerceIn(0.35f, 1.35f)).coerceAtLeast(2f)

        forEachSymmetrySegment(w, h, x0, y0, x1, y1, brush.symmetry) { sx0, sy0, sx1, sy1 ->
            renderSingleSegment(layer, sx0, sy0, sx1, sy1, effectiveSize, activeColor, brush, xfer)
        }
    }

    private fun renderSingleSegment(
        layer: StudioLayer,
        x0: Float,
        y0: Float,
        x1: Float,
        y1: Float,
        size: Float,
        color: Int,
        brush: StudioBrushState,
        xfer: PorterDuffXfermode?
    ) {
        val c = layer.canvas
        val alpha255 = (brush.opacity * 255f).toInt().coerceIn(12, 255)

        when (brush.tool) {
            StudioTool.INK_PEN, StudioTool.RAINBOW -> {
                strokePaint.xfermode = xfer
                strokePaint.shader = null
                strokePaint.color = color
                strokePaint.alpha = alpha255
                strokePaint.strokeWidth = size
                if (x0 == x1 && y0 == y1) {
                    fillPaint.xfermode = xfer
                    fillPaint.shader = null
                    fillPaint.color = color
                    fillPaint.alpha = alpha255
                    c.drawCircle(x1, y1, size * 0.5f, fillPaint)
                } else {
                    c.drawLine(x0, y0, x1, y1, strokePaint)
                }
            }

            StudioTool.WATERCOLOR -> {
                // Soft translucent wet-pigment wash with subtle edge pooling
                val dist = hypot(x1 - x0, y1 - y0)
                val step = max(2.5f, size * 0.25f)
                val count = max(1, (dist / step).toInt())
                val washAlpha = (alpha255 * 0.14f).toInt().coerceIn(8, 65)
                val edgeAlpha = (alpha255 * 0.08f).toInt().coerceIn(5, 38)
                fillPaint.xfermode = xfer
                fillPaint.shader = null
                strokePaint.xfermode = xfer
                strokePaint.shader = null

                for (i in 0..count) {
                    val t = if (count == 0) 1f else i.toFloat() / count
                    val px = x0 + (x1 - x0) * t
                    val py = y0 + (y1 - y0) * t
                    val jitterR = size * (0.58f + (rng.nextFloat() - 0.5f) * 0.14f)
                    fillPaint.color = color
                    fillPaint.alpha = washAlpha
                    c.drawCircle(px, py, jitterR, fillPaint)

                    strokePaint.color = darken(color, 0.82f)
                    strokePaint.alpha = edgeAlpha
                    strokePaint.strokeWidth = max(1.5f, size * 0.10f)
                    c.drawCircle(px, py, jitterR, strokePaint)
                }
            }

            StudioTool.AIRBRUSH -> {
                // Feathered RadialGradient mist for anime hair shading, blush, and glowing light
                val dist = hypot(x1 - x0, y1 - y0)
                val radius = max(5f, size * 0.95f)
                val step = max(3f, radius * 0.28f)
                val count = max(1, (dist / step).toInt())
                val centerAlpha = (alpha255 * 0.22f).toInt().coerceIn(10, 90)
                val centerCol = Color.argb(centerAlpha, Color.red(color), Color.green(color), Color.blue(color))
                val edgeCol = Color.argb(0, Color.red(color), Color.green(color), Color.blue(color))

                fillPaint.xfermode = xfer
                for (i in 0..count) {
                    val t = if (count == 0) 1f else i.toFloat() / count
                    val px = x0 + (x1 - x0) * t
                    val py = y0 + (y1 - y0) * t
                    fillPaint.shader = RadialGradient(px, py, radius, centerCol, edgeCol, Shader.TileMode.CLAMP)
                    c.drawCircle(px, py, radius, fillPaint)
                }
                fillPaint.shader = null
            }

            StudioTool.CRAYON -> {
                // Toothy textured pastel/crayon grain dabs
                val dist = hypot(x1 - x0, y1 - y0)
                val step = max(2f, size * 0.22f)
                val count = max(1, (dist / step).toInt())
                val grains = (size * 1.4f).toInt().coerceIn(10, 42)
                fillPaint.xfermode = xfer
                fillPaint.shader = null
                fillPaint.color = color

                for (i in 0..count) {
                    val t = if (count == 0) 1f else i.toFloat() / count
                    val cx = x0 + (x1 - x0) * t
                    val cy = y0 + (y1 - y0) * t
                    for (g in 0 until grains) {
                        val angle = rng.nextFloat() * (2f * PI.toFloat())
                        val r = size * 0.55f * kotlin.math.sqrt(rng.nextFloat())
                        val gx = cx + cos(angle) * r
                        val gy = cy + sin(angle) * r
                        val dotR = max(0.9f, size * (0.06f + rng.nextFloat() * 0.08f))
                        fillPaint.alpha = (alpha255 * (0.35f + rng.nextFloat() * 0.55f)).toInt().coerceIn(20, 255)
                        c.drawCircle(gx, gy, dotR, fillPaint)
                    }
                }
            }

            StudioTool.NEON -> {
                // 3-pass cyber-Vocaloid bloom + vivid tube + bright white core
                strokePaint.xfermode = xfer
                strokePaint.shader = null

                strokePaint.color = color
                strokePaint.alpha = (alpha255 * 0.16f).toInt().coerceIn(14, 70)
                strokePaint.strokeWidth = size * 2.5f
                c.drawLine(x0, y0, x1, y1, strokePaint)

                strokePaint.alpha = (alpha255 * 0.45f).toInt().coerceIn(40, 160)
                strokePaint.strokeWidth = size * 1.35f
                c.drawLine(x0, y0, x1, y1, strokePaint)

                strokePaint.color = Color.WHITE
                strokePaint.alpha = alpha255
                strokePaint.strokeWidth = max(2.2f, size * 0.42f)
                c.drawLine(x0, y0, x1, y1, strokePaint)
            }

            StudioTool.GLITTER -> {
                // Shimmering base veil + twinkling 4-point stars & sparkles!
                strokePaint.xfermode = xfer
                strokePaint.shader = null
                strokePaint.color = color
                strokePaint.alpha = (alpha255 * 0.25f).toInt().coerceIn(18, 90)
                strokePaint.strokeWidth = size * 0.7f
                c.drawLine(x0, y0, x1, y1, strokePaint)

                val dist = hypot(x1 - x0, y1 - y0)
                val count = max(1, (dist / max(8f, size * 0.6f)).toInt())
                fillPaint.xfermode = xfer
                fillPaint.shader = null

                for (i in 0..count) {
                    val t = if (count == 0) 1f else i.toFloat() / count
                    val spread = size * 1.15f
                    val sx = x0 + (x1 - x0) * t + (rng.nextFloat() - 0.5f) * 2f * spread
                    val sy = y0 + (y1 - y0) * t + (rng.nextFloat() - 0.5f) * 2f * spread
                    val starR = max(3f, size * (0.22f + rng.nextFloat() * 0.35f))
                    val starCol = when (rng.nextInt(3)) {
                        0 -> Color.WHITE
                        1 -> lighten(color, 0.45f)
                        else -> color
                    }
                    fillPaint.color = starCol
                    fillPaint.alpha = (alpha255 * (0.7f + rng.nextFloat() * 0.3f)).toInt().coerceIn(80, 255)
                    drawSparkle4(c, sx, sy, starR, fillPaint)
                }
            }

            StudioTool.PIXEL -> {
                val cell = max(6f, (size * 0.85f).toInt().toFloat())
                val dist = hypot(x1 - x0, y1 - y0)
                val steps = max(1, (dist / (cell * 0.45f)).toInt())
                fillPaint.xfermode = xfer
                fillPaint.shader = null
                fillPaint.color = color
                fillPaint.alpha = alpha255
                for (i in 0..steps) {
                    val t = if (steps == 0) 1f else i.toFloat() / steps
                    val gx = ((x0 + (x1 - x0) * t) / cell).toInt() * cell
                    val gy = ((y0 + (y1 - y0) * t) / cell).toInt() * cell
                    c.drawRect(gx, gy, gx + cell, gy + cell, fillPaint)
                }
            }

            StudioTool.SMUDGE -> {
                // Softly picks up pigment under the brush and feathers it along the motion vector!
                val bw = layer.bitmap.width
                val bh = layer.bitmap.height
                val dist = hypot(x1 - x0, y1 - y0)
                val radius = max(5f, size * 0.85f)
                val step = max(2.5f, radius * 0.25f)
                val count = max(1, (dist / step).toInt())
                val strength = (brush.opacity * 0.42f).coerceIn(0.12f, 0.52f)
                fillPaint.xfermode = xfer

                for (i in 0..count) {
                    val t = if (count == 0) 1f else i.toFloat() / count
                    val px = x0 + (x1 - x0) * t
                    val py = y0 + (y1 - y0) * t
                    val sampleX = px.toInt().coerceIn(0, bw - 1)
                    val sampleY = py.toInt().coerceIn(0, bh - 1)
                    val under = layer.bitmap.getPixel(sampleX, sampleY)
                    if (Color.alpha(under) > 25) {
                        smudgeColor = if (!hasSmudgeSample) {
                            hasSmudgeSample = true
                            under
                        } else {
                            blendColor(smudgeColor, under, 0.28f)
                        }
                    }
                    if (hasSmudgeSample && Color.alpha(smudgeColor) > 10) {
                        val ca = (255 * strength).toInt().coerceIn(18, 150)
                        val cMid = Color.argb(ca, Color.red(smudgeColor), Color.green(smudgeColor), Color.blue(smudgeColor))
                        val cOut = Color.argb(0, Color.red(smudgeColor), Color.green(smudgeColor), Color.blue(smudgeColor))
                        fillPaint.shader = RadialGradient(px, py, radius, cMid, cOut, Shader.TileMode.CLAMP)
                        c.drawCircle(px, py, radius, fillPaint)
                    }
                }
                fillPaint.shader = null
            }

            StudioTool.ERASER -> {
                strokePaint.xfermode = clearMode
                strokePaint.shader = null
                strokePaint.color = Color.TRANSPARENT
                strokePaint.alpha = alpha255
                strokePaint.strokeWidth = size * 1.45f
                if (x0 == x1 && y0 == y1) {
                    fillPaint.xfermode = clearMode
                    fillPaint.shader = null
                    fillPaint.alpha = alpha255
                    c.drawCircle(x1, y1, size * 0.72f, fillPaint)
                } else {
                    c.drawLine(x0, y0, x1, y1, strokePaint)
                }
            }

            else -> Unit
        }
        strokePaint.xfermode = null
        fillPaint.xfermode = null
    }

    /**
     * Places a scalable Diva sprite or crisp vector sticker stamp (honoring Symmetry Mode).
     */
    fun placeStamp(layer: StudioLayer, x: Float, y: Float, brush: StudioBrushState) {
        val w = layer.bitmap.width.toFloat()
        val h = layer.bitmap.height.toFloat()
        val radius = (brush.sizePx * 2.4f).coerceIn(24f, 110f)
        forEachSymmetrySegment(w, h, x, y, x, y, brush.symmetry) { sx, sy, _, _ ->
            drawSingleStamp(layer.canvas, sx, sy, radius, brush.stamp, brush.color, layer.alphaLock)
        }
    }

    private fun drawSingleStamp(
        c: Canvas,
        cx: Float,
        cy: Float,
        r: Float,
        stamp: StudioStamp,
        color: Int,
        alphaLock: Boolean
    ) {
        val xfer = if (alphaLock) srcAtopMode else null
        when (stamp) {
            StudioStamp.MIKU, StudioStamp.TETO, StudioStamp.RIN, StudioStamp.LUKA -> {
                val ch = when (stamp) {
                    StudioStamp.MIKU -> PlayableCharacter.MIKU
                    StudioStamp.TETO -> PlayableCharacter.TETO
                    StudioStamp.RIN -> PlayableCharacter.RIN
                    else -> PlayableCharacter.LUKA
                }
                val bmp = PixelArtSprites.getCharacterSprite(ch, SpritePose.JUMP, facingRight = true, firePower = false)
                val aspect = bmp.width.toFloat() / bmp.height.toFloat()
                val dh = r * 2.1f
                val dw = dh * aspect
                spritePaint.xfermode = xfer
                c.drawBitmap(bmp, Rect(0, 0, bmp.width, bmp.height), RectF(cx - dw * 0.5f, cy - dh * 0.5f, cx + dw * 0.5f, cy + dh * 0.5f), spritePaint)
                spritePaint.xfermode = null
            }

            StudioStamp.STAR -> {
                val path = Path()
                for (i in 0 until 10) {
                    val angle = Math.toRadians((i * 36 - 90).toDouble())
                    val rad = if (i % 2 == 0) r else r * 0.44f
                    val px = cx + (cos(angle) * rad).toFloat()
                    val py = cy + (sin(angle) * rad).toFloat()
                    if (i == 0) path.moveTo(px, py) else path.lineTo(px, py)
                }
                path.close()
                fillPaint.xfermode = xfer
                fillPaint.shader = null
                fillPaint.color = color
                fillPaint.alpha = 255
                c.drawPath(path, fillPaint)
                strokePaint.xfermode = xfer
                strokePaint.color = Color.WHITE
                strokePaint.alpha = 230
                strokePaint.strokeWidth = max(2.5f, r * 0.08f)
                c.drawPath(path, strokePaint)
            }

            StudioStamp.HEART -> {
                val path = Path().apply {
                    moveTo(cx, cy + r * 0.85f)
                    cubicTo(cx - r * 1.25f, cy + r * 0.15f, cx - r * 1.05f, cy - r * 0.92f, cx, cy - r * 0.25f)
                    cubicTo(cx + r * 1.05f, cy - r * 0.92f, cx + r * 1.25f, cy + r * 0.15f, cx, cy + r * 0.85f)
                    close()
                }
                fillPaint.xfermode = xfer
                fillPaint.shader = null
                fillPaint.color = color
                fillPaint.alpha = 255
                c.drawPath(path, fillPaint)
                strokePaint.xfermode = xfer
                strokePaint.color = Color.WHITE
                strokePaint.alpha = 220
                strokePaint.strokeWidth = max(2.5f, r * 0.08f)
                c.drawPath(path, strokePaint)
            }

            StudioStamp.NOTE -> {
                fillPaint.xfermode = xfer
                fillPaint.shader = null
                fillPaint.color = color
                fillPaint.alpha = 255
                strokePaint.xfermode = xfer
                strokePaint.color = color
                strokePaint.alpha = 255
                strokePaint.strokeWidth = max(4.5f, r * 0.16f)
                c.drawOval(RectF(cx - r * 0.75f, cy + r * 0.15f, cx - r * 0.15f, cy + r * 0.65f), fillPaint)
                c.drawOval(RectF(cx + r * 0.10f, cy + r * 0.05f, cx + r * 0.70f, cy + r * 0.55f), fillPaint)
                c.drawLine(cx - r * 0.18f, cy + r * 0.35f, cx - r * 0.18f, cy - r * 0.65f, strokePaint)
                c.drawLine(cx + r * 0.66f, cy + r * 0.25f, cx + r * 0.66f, cy - r * 0.75f, strokePaint)
                c.drawLine(cx - r * 0.18f, cy - r * 0.65f, cx + r * 0.66f, cy - r * 0.75f, strokePaint)
            }

            StudioStamp.SAKURA -> {
                fillPaint.xfermode = xfer
                fillPaint.shader = null
                fillPaint.color = color
                fillPaint.alpha = 255
                for (p in 0 until 5) {
                    val a = Math.toRadians((p * 72 - 90).toDouble())
                    val px = cx + (cos(a) * r * 0.48f).toFloat()
                    val py = cy + (sin(a) * r * 0.48f).toFloat()
                    c.drawCircle(px, py, r * 0.40f, fillPaint)
                }
                fillPaint.color = 0xFFFFD54F.toInt()
                c.drawCircle(cx, cy, r * 0.24f, fillPaint)
            }
        }
        fillPaint.xfermode = null
        strokePaint.xfermode = null
    }

    /**
     * Reference-aware Smart Scanline Flood Fill (ibisPaint / PENUP style):
     * - Respects coloring-book outlines on [stack.lineArtBitmap] across ALL layers!
     * - Optional 1px Auto-Expand tucks filled pixels under anti-aliased outlines to eliminate white fringes!
     */
    fun smartFloodFill(
        stack: StudioLayerStack,
        startX: Int,
        startY: Int,
        fillColor: Int,
        autoExpand: Boolean = true
    ): Boolean {
        val w = stack.width
        val h = stack.height
        if (startX !in 0 until w || startY !in 0 until h) return false

        val layer = stack.activeLayer
        val total = w * h
        val paintPixels = IntArray(total)
        val linePixels = IntArray(total)
        layer.bitmap.getPixels(paintPixels, 0, w, 0, 0, w, h)
        if (stack.lineArtVisible) {
            stack.lineArtBitmap.getPixels(linePixels, 0, w, 0, 0, w, h)
        }

        val startIdx = startY * w + startX
        if (Color.alpha(linePixels[startIdx]) > 140) return false

        val targetColor = paintPixels[startIdx]
        if (colorsClose(targetColor, fillColor, 10)) return false

        val visited = BooleanArray(total)
        val stackX = IntArray(total)
        val stackY = IntArray(total)
        var sp = 0
        stackX[sp] = startX
        stackY[sp] = startY
        sp++

        fun matches(idx: Int): Boolean {
            if (visited[idx]) return false
            if (Color.alpha(linePixels[idx]) > 110) return false
            return colorsClose(paintPixels[idx], targetColor, 42)
        }

        var filledCount = 0
        while (sp > 0) {
            sp--
            val cx = stackX[sp]
            val cy = stackY[sp]
            val rowOff = cy * w
            if (!matches(rowOff + cx)) continue

            var lx = cx
            while (lx > 0 && matches(rowOff + lx - 1)) lx--
            var rx = cx
            while (rx < w - 1 && matches(rowOff + rx + 1)) rx++

            var spanUp = false
            var spanDown = false
            for (x in lx..rx) {
                val idx = rowOff + x
                visited[idx] = true
                paintPixels[idx] = fillColor
                filledCount++

                if (cy > 0) {
                    val upOk = matches(idx - w)
                    if (!spanUp && upOk && sp < total) {
                        stackX[sp] = x
                        stackY[sp] = cy - 1
                        sp++
                        spanUp = true
                    } else if (spanUp && !upOk) {
                        spanUp = false
                    }
                }
                if (cy < h - 1) {
                    val dnOk = matches(idx + w)
                    if (!spanDown && dnOk && sp < total) {
                        stackX[sp] = x
                        stackY[sp] = cy + 1
                        sp++
                        spanDown = true
                    } else if (spanDown && !dnOk) {
                        spanDown = false
                    }
                }
            }
        }

        if (filledCount == 0) return false

        // Anti-fringe 1px expansion tucked directly beneath the top line-art layer!
        if (autoExpand && stack.lineArtVisible) {
            for (y in 1 until h - 1) {
                val rowOff = y * w
                for (x in 1 until w - 1) {
                    val idx = rowOff + x
                    if (!visited[idx] && Color.alpha(linePixels[idx]) > 35) {
                        if (visited[idx - 1] || visited[idx + 1] || visited[idx - w] || visited[idx + w]) {
                            paintPixels[idx] = fillColor
                        }
                    }
                }
            }
        }

        layer.bitmap.setPixels(paintPixels, 0, w, 0, 0, w, h)
        return true
    }

    private inline fun forEachSymmetrySegment(
        w: Float,
        h: Float,
        x0: Float,
        y0: Float,
        x1: Float,
        y1: Float,
        mode: SymmetryMode,
        action: (Float, Float, Float, Float) -> Unit
    ) {
        when (mode) {
            SymmetryMode.OFF -> action(x0, y0, x1, y1)
            SymmetryMode.VERTICAL -> {
                action(x0, y0, x1, y1)
                action(w - x0, y0, w - x1, y1)
            }
            SymmetryMode.HORIZONTAL -> {
                action(x0, y0, x1, y1)
                action(x0, h - y0, x1, h - y1)
            }
            SymmetryMode.QUAD -> {
                action(x0, y0, x1, y1)
                action(w - x0, y0, w - x1, y1)
                action(x0, h - y0, x1, h - y1)
                action(w - x0, h - y0, w - x1, h - y1)
            }
            SymmetryMode.MANDALA_6 -> {
                val cx = w * 0.5f
                val cy = h * 0.5f
                val dx0 = x0 - cx
                val dy0 = y0 - cy
                val dx1 = x1 - cx
                val dy1 = y1 - cy
                for (i in 0 until 6) {
                    val cs = mandalaCos[i]
                    val sn = mandalaSin[i]
                    action(
                        cx + dx0 * cs - dy0 * sn,
                        cy + dx0 * sn + dy0 * cs,
                        cx + dx1 * cs - dy1 * sn,
                        cy + dx1 * sn + dy1 * cs
                    )
                }
            }
        }
    }

    private fun drawSparkle4(c: Canvas, cx: Float, cy: Float, r: Float, paint: Paint) {
        val inner = r * 0.22f
        val path = Path().apply {
            moveTo(cx, cy - r)
            lineTo(cx + inner, cy - inner)
            lineTo(cx + r, cy)
            lineTo(cx + inner, cy + inner)
            lineTo(cx, cy + r)
            lineTo(cx - inner, cy + inner)
            lineTo(cx - r, cy)
            lineTo(cx - inner, cy - inner)
            close()
        }
        c.drawPath(path, paint)
    }

    private fun colorsClose(c1: Int, c2: Int, tol: Int): Boolean {
        return abs(Color.alpha(c1) - Color.alpha(c2)) <= tol &&
            abs(Color.red(c1) - Color.red(c2)) <= tol &&
            abs(Color.green(c1) - Color.green(c2)) <= tol &&
            abs(Color.blue(c1) - Color.blue(c2)) <= tol
    }

    private fun darken(color: Int, factor: Float): Int = Color.rgb(
        (Color.red(color) * factor).toInt().coerceIn(0, 255),
        (Color.green(color) * factor).toInt().coerceIn(0, 255),
        (Color.blue(color) * factor).toInt().coerceIn(0, 255)
    )

    private fun lighten(color: Int, amount: Float): Int = Color.rgb(
        (Color.red(color) + (255 - Color.red(color)) * amount).toInt().coerceIn(0, 255),
        (Color.green(color) + (255 - Color.green(color)) * amount).toInt().coerceIn(0, 255),
        (Color.blue(color) + (255 - Color.blue(color)) * amount).toInt().coerceIn(0, 255)
    )

    private fun blendColor(c1: Int, c2: Int, t: Float): Int = Color.argb(
        (Color.alpha(c1) * (1f - t) + Color.alpha(c2) * t).toInt().coerceIn(0, 255),
        (Color.red(c1) * (1f - t) + Color.red(c2) * t).toInt().coerceIn(0, 255),
        (Color.green(c1) * (1f - t) + Color.green(c2) * t).toInt().coerceIn(0, 255),
        (Color.blue(c1) * (1f - t) + Color.blue(c2) * t).toInt().coerceIn(0, 255)
    )
}
