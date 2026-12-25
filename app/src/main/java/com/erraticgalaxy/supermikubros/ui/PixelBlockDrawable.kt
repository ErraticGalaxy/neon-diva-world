package com.erraticgalaxy.supermikubros.ui

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ColorFilter
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.PixelFormat
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.drawable.Drawable

enum class BlockStyle {
    QUESTION_GOLD,      // Shimmering Mario ?-Block with corner rivets (PLAY, UPDATE, TRY AGAIN)
    MARIO_BRICK_PINK,   // Staggered Mario brick masonry in vibrant Sakura-Miku Pink
    MARIO_BRICK_TEAL,   // Staggered Mario brick masonry in iconic Hatsune Miku Teal
    MARIO_BRICK_CLASSIC,// Classic warm terracotta Mario bricks
    CASTLE_STONE,       // Royal indigo-violet castle stone blocks with silver rivets
    PIPE_EMERALD,       // Glossy Mario warp-pipe emerald block with sheen stripe
    DANGER_CRIMSON      // Bold crimson brick for destructive actions / Game Over accent
}

/**
 * Custom Canvas Drawable rendering authentic 16-bit Super Mario Bros.-style
 * staggered bricks, golden riveted ?-blocks, and glossy warp-pipe blocks for UI buttons!
 */
class PixelBlockDrawable(
    private val style: BlockStyle,
    private val density: Float
) : Drawable() {

    private val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val detailPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val rect = RectF()
    private var alphaVal = 255
    private var cachedFaceShader: LinearGradient? = null
    private var cachedTop = -1f
    private var cachedBot = -1f

    override fun draw(canvas: Canvas) {
        val b = bounds
        if (b.width() <= 0 || b.height() <= 0) return

        val w = b.width().toFloat()
        val h = b.height().toFloat()
        val border = (2.5f * density).coerceAtLeast(3f)
        val lip = (4.5f * density).coerceAtLeast(5f)
        val rad = 7f * density

        val (topCol, botCol, hiCol, darkCol, mortarCol) = when (style) {
            BlockStyle.QUESTION_GOLD -> Palette(
                top = Color.parseColor("#FFE45E"),
                bot = Color.parseColor("#E8920C"),
                hi = Color.parseColor("#FFF9C4"),
                dark = Color.parseColor("#8A4500"),
                mortar = Color.parseColor("#5C2D00")
            )
            BlockStyle.MARIO_BRICK_PINK -> Palette(
                top = Color.parseColor("#FF4F93"),
                bot = Color.parseColor("#C21D5E"),
                hi = Color.parseColor("#FFA6CB"),
                dark = Color.parseColor("#6B0C33"),
                mortar = Color.parseColor("#470722")
            )
            BlockStyle.MARIO_BRICK_TEAL -> Palette(
                top = Color.parseColor("#39D1C7"),
                bot = Color.parseColor("#147D79"),
                hi = Color.parseColor("#9CFFF8"),
                dark = Color.parseColor("#0A4544"),
                mortar = Color.parseColor("#072D2E")
            )
            BlockStyle.MARIO_BRICK_CLASSIC -> Palette(
                top = Color.parseColor("#DF6E42"),
                bot = Color.parseColor("#9C3A1A"),
                hi = Color.parseColor("#FFAD87"),
                dark = Color.parseColor("#541B08"),
                mortar = Color.parseColor("#3B1205")
            )
            BlockStyle.CASTLE_STONE -> Palette(
                top = Color.parseColor("#585094"),
                bot = Color.parseColor("#2F2A59"),
                hi = Color.parseColor("#A59CE8"),
                dark = Color.parseColor("#181533"),
                mortar = Color.parseColor("#100E24")
            )
            BlockStyle.PIPE_EMERALD -> Palette(
                top = Color.parseColor("#2DD492"),
                bot = Color.parseColor("#0F8258"),
                hi = Color.parseColor("#A7F9D7"),
                dark = Color.parseColor("#074A31"),
                mortar = Color.parseColor("#053322")
            )
            BlockStyle.DANGER_CRIMSON -> Palette(
                top = Color.parseColor("#EF4444"),
                bot = Color.parseColor("#991B1B"),
                hi = Color.parseColor("#FCA5A5"),
                dark = Color.parseColor("#5C0E0E"),
                mortar = Color.parseColor("#3D0808")
            )
        }

        // 1. Chunky dark pixel outer shadow & 3D bottom lip
        fillPaint.color = Color.parseColor("#0B0D1A")
        fillPaint.alpha = alphaVal
        rect.set(0f, 0f, w, h)
        canvas.drawRoundRect(rect, rad, rad, fillPaint)

        // 3D bottom extrusion lip
        fillPaint.color = darkCol
        rect.set(border, border + lip, w - border, h - border)
        canvas.drawRoundRect(rect, rad * 0.7f, rad * 0.7f, fillPaint)

        // 2. Main block face (clipped inside outer dark outline, above bottom lip)
        val faceLeft = border
        val faceTop = border
        val faceRight = w - border
        val faceBottom = h - border - lip
        if (faceBottom <= faceTop + 1f || faceRight <= faceLeft + 1f) return

        if (cachedFaceShader == null || cachedTop != faceTop || cachedBot != faceBottom) {
            cachedTop = faceTop
            cachedBot = faceBottom
            cachedFaceShader = LinearGradient(0f, faceTop, 0f, faceBottom, topCol, botCol, Shader.TileMode.CLAMP)
        }
        fillPaint.shader = cachedFaceShader
        rect.set(faceLeft, faceTop, faceRight, faceBottom)
        canvas.drawRoundRect(rect, rad * 0.65f, rad * 0.65f, fillPaint)
        fillPaint.shader = null

        val faceW = faceRight - faceLeft
        val faceH = faceBottom - faceTop

        // 3. Authentic 16-bit texture overlay per block type!
        canvas.save()
        canvas.clipRect(faceLeft + 1f, faceTop + 1f, faceRight - 1f, faceBottom - 1f)

        when (style) {
            BlockStyle.QUESTION_GOLD -> {
                // Inner pixel frame highlight + 4 iconic corner rivets!
                detailPaint.color = hiCol
                canvas.drawRect(faceLeft, faceTop, faceRight, faceTop + 3.2f * density, detailPaint)
                canvas.drawRect(faceLeft, faceTop, faceLeft + 3.2f * density, faceBottom, detailPaint)

                detailPaint.color = darkCol
                canvas.drawRect(faceLeft, faceBottom - 3f * density, faceRight, faceBottom, detailPaint)
                canvas.drawRect(faceRight - 3f * density, faceTop, faceRight, faceBottom, detailPaint)

                // 4 Mario ?-block corner rivets
                val rv = 4.2f * density
                val inset = 6.5f * density
                drawRivet(canvas, faceLeft + inset, faceTop + inset, rv, mortarCol, hiCol)
                drawRivet(canvas, faceRight - inset - rv, faceTop + inset, rv, mortarCol, hiCol)
                drawRivet(canvas, faceLeft + inset, faceBottom - inset - rv, rv, mortarCol, hiCol)
                drawRivet(canvas, faceRight - inset - rv, faceBottom - inset - rv, rv, mortarCol, hiCol)
            }
            BlockStyle.MARIO_BRICK_PINK,
            BlockStyle.MARIO_BRICK_TEAL,
            BlockStyle.MARIO_BRICK_CLASSIC,
            BlockStyle.DANGER_CRIMSON -> {
                // Classic 2-row staggered Super Mario Bros. brick masonry!
                val mortarW = (2.2f * density).coerceAtLeast(2.5f)
                val midY = faceTop + faceH * 0.5f
                val minSpan = (faceW * 0.18f).coerceAtLeast(8f)
                val maxSpan = (faceW * 0.34f).coerceAtLeast(minSpan)
                val brickSpan = (32f * density).coerceIn(minSpan, maxSpan)

                // Horizontal mortar seam
                detailPaint.color = mortarCol
                canvas.drawRect(faceLeft, midY - mortarW * 0.5f, faceRight, midY + mortarW * 0.5f, detailPaint)

                // Top row vertical mortar lines + crisp brick top highlights
                var x = faceLeft + brickSpan
                while (x < faceRight - 6f * density) {
                    detailPaint.color = mortarCol
                    canvas.drawRect(x - mortarW * 0.5f, faceTop, x + mortarW * 0.5f, midY, detailPaint)
                    detailPaint.color = hiCol
                    detailPaint.alpha = 115
                    canvas.drawRect(x + mortarW * 0.6f, faceTop + 2f * density, x + brickSpan * 0.65f, faceTop + 4.2f * density, detailPaint)
                    x += brickSpan
                }

                // Bottom row staggered vertical mortar lines
                var bx = faceLeft + brickSpan * 0.5f
                while (bx < faceRight - 6f * density) {
                    detailPaint.color = mortarCol
                    detailPaint.alpha = 255
                    canvas.drawRect(bx - mortarW * 0.5f, midY, bx + mortarW * 0.5f, faceBottom, detailPaint)
                    detailPaint.color = hiCol
                    detailPaint.alpha = 95
                    canvas.drawRect(bx + mortarW * 0.6f, midY + mortarW * 0.7f, bx + brickSpan * 0.6f, midY + mortarW * 0.7f + 2.2f * density, detailPaint)
                    bx += brickSpan
                }
                detailPaint.alpha = 255

                // Top specular bevel across entire brick button
                detailPaint.color = hiCol
                detailPaint.alpha = 150
                canvas.drawRect(faceLeft, faceTop, faceRight, faceTop + 2.8f * density, detailPaint)
                detailPaint.alpha = 255
            }
            BlockStyle.CASTLE_STONE -> {
                // Beveled castle stone block with center seam & metallic rivets
                val seamW = 2f * density
                detailPaint.color = mortarCol
                canvas.drawRect(faceLeft + faceW * 0.5f - seamW * 0.5f, faceTop, faceLeft + faceW * 0.5f + seamW * 0.5f, faceBottom, detailPaint)
                detailPaint.color = hiCol
                detailPaint.alpha = 120
                canvas.drawRect(faceLeft, faceTop, faceRight, faceTop + 3f * density, detailPaint)
                detailPaint.alpha = 255
                val rv = 3.8f * density
                val inset = 6f * density
                drawRivet(canvas, faceLeft + inset, faceTop + inset, rv, mortarCol, hiCol)
                drawRivet(canvas, faceRight - inset - rv, faceTop + inset, rv, mortarCol, hiCol)
                drawRivet(canvas, faceLeft + inset, faceBottom - inset - rv, rv, mortarCol, hiCol)
                drawRivet(canvas, faceRight - inset - rv, faceBottom - inset - rv, rv, mortarCol, hiCol)
            }
            BlockStyle.PIPE_EMERALD -> {
                // Iconic glossy warp-pipe sheen stripes!
                detailPaint.color = hiCol
                detailPaint.alpha = 135
                canvas.drawRect(faceLeft, faceTop, faceRight, faceTop + 4f * density, detailPaint)
                detailPaint.alpha = 90
                canvas.drawRect(faceLeft + faceW * 0.08f, faceTop, faceLeft + faceW * 0.16f, faceBottom, detailPaint)
                detailPaint.alpha = 55
                canvas.drawRect(faceLeft + faceW * 0.20f, faceTop, faceLeft + faceW * 0.24f, faceBottom, detailPaint)
                detailPaint.color = darkCol
                detailPaint.alpha = 110
                canvas.drawRect(faceRight - faceW * 0.12f, faceTop, faceRight, faceBottom, detailPaint)
                detailPaint.alpha = 255
            }
        }

        // Subtle dark center readability band so white arcade text pops crisply over the brick mortar!
        detailPaint.color = Color.argb(48, 8, 10, 24)
        canvas.drawRect(faceLeft, faceTop + faceH * 0.16f, faceRight, faceBottom - faceH * 0.16f, detailPaint)

        canvas.restore()
    }

    private fun drawRivet(canvas: Canvas, x: Float, y: Float, size: Float, dark: Int, light: Int) {
        detailPaint.color = light
        canvas.drawRect(x + 1f, y + 1f, x + size + 1f, y + size + 1f, detailPaint)
        detailPaint.color = dark
        canvas.drawRect(x, y, x + size, y + size, detailPaint)
    }

    override fun setAlpha(alpha: Int) {
        alphaVal = alpha
    }

    override fun setColorFilter(colorFilter: ColorFilter?) {
        fillPaint.colorFilter = colorFilter
        detailPaint.colorFilter = colorFilter
    }

    @Deprecated("Deprecated in Java")
    override fun getOpacity(): Int = PixelFormat.TRANSLUCENT

    private data class Palette(
        val top: Int,
        val bot: Int,
        val hi: Int,
        val dark: Int,
        val mortar: Int
    )
}

/**
 * Fancy 16-bit Bolted Arcade Plaque Drawable for dialogs, Hero Card, Game Over, and Settings cards.
 * Features a deep gradient interior, double neon rim, and 4 gleaming golden pixel corner bolts.
 */
class BoltedPlaqueDrawable(
    private val accentColor: Int,
    private val fillTop: Int = Color.parseColor("#EB172042"),
    private val fillBottom: Int = Color.parseColor("#F00C1026"),
    private val density: Float
) : Drawable() {

    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val rect = RectF()
    private var cachedShader: LinearGradient? = null
    private var cachedInset = -1f
    private var cachedH = -1f

    override fun draw(canvas: Canvas) {
        val b = bounds
        if (b.width() <= 0 || b.height() <= 0) return
        val w = b.width().toFloat()
        val h = b.height().toFloat()
        val rad = 11f * density
        val outer = 2.5f * density

        canvas.save()
        canvas.translate(b.left.toFloat(), b.top.toFloat())

        // Outer dark pixel shadow border
        paint.style = Paint.Style.FILL
        paint.color = Color.parseColor("#080A16")
        rect.set(0f, 0f, w, h)
        canvas.drawRoundRect(rect, rad, rad, paint)

        // Glowing neon accent frame
        paint.color = accentColor
        rect.set(outer, outer, w - outer, h - outer)
        canvas.drawRoundRect(rect, rad * 0.85f, rad * 0.85f, paint)

        // Deep gradient plaque interior (cached per height)
        val inset = outer + 2.5f * density
        if (h - inset > inset + 1f && w - inset > inset + 1f) {
            if (cachedShader == null || cachedInset != inset || cachedH != h) {
                cachedInset = inset
                cachedH = h
                cachedShader = LinearGradient(0f, inset, 0f, h - inset, fillTop, fillBottom, Shader.TileMode.CLAMP)
            }
            paint.shader = cachedShader
            rect.set(inset, inset, w - inset, h - inset)
            canvas.drawRoundRect(rect, rad * 0.72f, rad * 0.72f, paint)
            paint.shader = null

            // Subtle inner highlight line along top edge
            paint.color = Color.argb(65, 255, 255, 255)
            if (w - inset * 2f > 18f * density) {
                canvas.drawRect(inset + 8f * density, inset + 1.5f * density, w - inset - 8f * density, inset + 3.2f * density, paint)
            }
        }

        // 4 gleaming golden pixel bolts in corners!
        val bolt = 4.6f * density
        val bi = inset + 5f * density
        if (w > (bi + bolt) * 2f && h > (bi + bolt) * 2f) {
            drawBolt(canvas, bi, bi, bolt)
            drawBolt(canvas, w - bi - bolt, bi, bolt)
            drawBolt(canvas, bi, h - bi - bolt, bolt)
            drawBolt(canvas, w - bi - bolt, h - bi - bolt, bolt)
        }
        canvas.restore()
    }

    private fun drawBolt(canvas: Canvas, x: Float, y: Float, sz: Float) {
        paint.color = Color.parseColor("#5C2D00")
        canvas.drawRect(x + 1f, y + 1f, x + sz + 1f, y + sz + 1f, paint)
        paint.color = Color.parseColor("#FFD54F")
        canvas.drawRect(x, y, x + sz, y + sz, paint)
        paint.color = Color.WHITE
        canvas.drawRect(x, y, x + sz * 0.45f, y + sz * 0.45f, paint)
    }

    override fun setAlpha(alpha: Int) {}
    override fun setColorFilter(colorFilter: ColorFilter?) {}
    @Deprecated("Deprecated in Java")
    override fun getOpacity(): Int = PixelFormat.TRANSLUCENT
}
