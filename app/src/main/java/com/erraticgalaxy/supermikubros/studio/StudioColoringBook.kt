package com.erraticgalaxy.supermikubros.studio

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.DashPathEffect
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PorterDuff
import android.graphics.RectF
import kotlin.math.cos
import kotlin.math.sin

/**
 * High-resolution vector Coloring Book (8 closed-region pages designed for clean bucket fill)
 * and PENUP-inspired "Live Drawing" step-by-step guided trace templates!
 *
 * Coordinates are designed in a 640×400 logical art space and uniformly scaled onto the
 * 960×600 HD canvas (1.5× crisp vector precision!).
 */
object StudioColoringBook {

    private const val LOGICAL_W = 640f
    private const val LOGICAL_H = 400f

    fun renderColoringPage(canvas: Canvas, page: ColoringPage, inkColor: Int, canvasW: Int, canvasH: Int) {
        canvas.drawColor(Color.TRANSPARENT, PorterDuff.Mode.CLEAR)
        if (page == ColoringPage.BLANK) return

        canvas.save()
        canvas.scale(canvasW / LOGICAL_W, canvasH / LOGICAL_H)

        val ink = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            color = inkColor
            strokeWidth = 4.6f
            strokeCap = Paint.Cap.ROUND
            strokeJoin = Paint.Join.ROUND
        }
        val solidInk = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.FILL
            color = inkColor
        }

        when (page) {
            ColoringPage.CHIBI_MIKU -> drawChibiMiku(canvas, ink, solidInk)
            ColoringPage.TETO_DRILLS -> drawTetoDrills(canvas, ink, solidInk)
            ColoringPage.KAGAMINE_RIN -> drawKagamineRin(canvas, ink, solidInk)
            ColoringPage.MEGURINE_LUKA -> drawMegurineLuka(canvas, ink, solidInk)
            ColoringPage.MELODY_CASTLE -> drawMelodyCastle(canvas, ink)
            ColoringPage.IDOL_STAGE -> drawIdolStage(canvas, ink)
            ColoringPage.LEEK_BENTO -> drawLeekBento(canvas, ink, solidInk)
            ColoringPage.BLANK -> Unit
        }
        canvas.restore()
    }

    /**
     * Renders a PENUP-style Live Drawing guide directly on the viewport overlay:
     * - Prior steps render in soft translucent slate-blue so you see overall proportions.
     * - The ACTIVE step renders in bright dashed cyan/pink so you know exactly what to trace now!
     */
    fun renderLiveLessonGuide(
        canvas: Canvas,
        lesson: LiveLesson,
        stepIndex: Int,
        guideOpacity: Float,
        canvasW: Int,
        canvasH: Int
    ) {
        canvas.save()
        canvas.scale(canvasW / LOGICAL_W, canvasH / LOGICAL_H)

        val alphaMul = guideOpacity.coerceIn(0.15f, 1.0f)
        val pastPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            color = Color.argb((95 * alphaMul).toInt(), 96, 165, 250)
            strokeWidth = 3.2f
            strokeCap = Paint.Cap.ROUND
            strokeJoin = Paint.Join.ROUND
        }
        val activePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            color = Color.argb((230 * alphaMul).toInt(), 255, 77, 141)
            strokeWidth = 4.6f
            strokeCap = Paint.Cap.ROUND
            strokeJoin = Paint.Join.ROUND
            pathEffect = DashPathEffect(floatArrayOf(12f, 8f), 0f)
        }
        val activeDot = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.FILL
            color = Color.argb((200 * alphaMul).toInt(), 255, 77, 141)
        }

        fun paintFor(step: Int): Paint? = when {
            step < stepIndex -> pastPaint
            step == stepIndex -> activePaint
            else -> null
        }

        when (lesson) {
            LiveLesson.DRAW_MIKU -> {
                paintFor(0)?.let { p ->
                    canvas.drawCircle(320f, 154f, 86f, p)
                    // Center crosshairs for anime face alignment
                    canvas.drawLine(320f, 82f, 320f, 228f, pastPaint)
                    canvas.drawLine(246f, 162f, 394f, 162f, pastPaint)
                }
                paintFor(1)?.let { p ->
                    val bangs = Path().apply {
                        moveTo(238f, 134f); lineTo(268f, 118f); lineTo(286f, 138f)
                        lineTo(318f, 110f); lineTo(348f, 138f); lineTo(372f, 118f); lineTo(402f, 134f)
                    }
                    canvas.drawPath(bangs, p)
                    canvas.drawOval(RectF(274f, 146f, 304f, 182f), p)
                    canvas.drawOval(RectF(336f, 146f, 366f, 182f), p)
                    canvas.drawArc(RectF(304f, 184f, 336f, 206f), 15f, 150f, false, p)
                }
                paintFor(2)?.let { p ->
                    val leftTail = Path().apply {
                        moveTo(214f, 118f); cubicTo(112f, 118f, 80f, 236f, 108f, 358f)
                        lineTo(176f, 344f); cubicTo(178f, 248f, 190f, 184f, 226f, 150f); close()
                    }
                    val rightTail = Path().apply {
                        moveTo(426f, 118f); cubicTo(528f, 118f, 560f, 236f, 532f, 358f)
                        lineTo(464f, 344f); cubicTo(462f, 248f, 450f, 184f, 414f, 150f); close()
                    }
                    canvas.drawPath(leftTail, p)
                    canvas.drawPath(rightTail, p)
                }
                paintFor(3)?.let { p ->
                    canvas.drawRoundRect(RectF(206f, 102f, 244f, 148f), 8f, 8f, p)
                    canvas.drawRoundRect(RectF(396f, 102f, 434f, 148f), 8f, 8f, p)
                    canvas.drawArc(RectF(228f, 54f, 412f, 186f), 192f, 156f, false, p)
                }
                paintFor(4)?.let { p ->
                    val torso = Path().apply {
                        moveTo(270f, 234f); lineTo(370f, 234f); lineTo(388f, 314f); lineTo(252f, 314f); close()
                    }
                    canvas.drawPath(torso, p)
                    val tie = Path().apply {
                        moveTo(311f, 238f); lineTo(329f, 238f); lineTo(334f, 304f); lineTo(320f, 318f); lineTo(306f, 304f); close()
                    }
                    canvas.drawPath(tie, p)
                    val skirt = Path().apply {
                        moveTo(252f, 314f); lineTo(388f, 314f); lineTo(416f, 376f); lineTo(224f, 376f); close()
                    }
                    canvas.drawPath(skirt, p)
                }
                if (stepIndex == 5) {
                    drawStarOutline(canvas, 130f, 78f, 24f, activePaint)
                    drawStarOutline(canvas, 512f, 84f, 24f, activePaint)
                    canvas.drawCircle(540f, 182f, 6f, activeDot)
                    canvas.drawCircle(104f, 186f, 6f, activeDot)
                }
            }

            LiveLesson.DRAW_TETO -> {
                paintFor(0)?.let { p ->
                    canvas.drawCircle(320f, 158f, 82f, p)
                    canvas.drawOval(RectF(258f, 182f, 286f, 198f), p)
                    canvas.drawOval(RectF(354f, 182f, 382f, 198f), p)
                }
                paintFor(1)?.let { p ->
                    val bangs = Path().apply {
                        moveTo(240f, 144f); lineTo(278f, 118f); lineTo(306f, 146f)
                        lineTo(326f, 114f); lineTo(356f, 146f); lineTo(400f, 142f)
                    }
                    canvas.drawPath(bangs, p)
                    canvas.drawOval(RectF(276f, 150f, 304f, 182f), p)
                    canvas.drawArc(RectF(336f, 158f, 370f, 178f), 195f, 150f, false, p)
                    canvas.drawArc(RectF(302f, 186f, 338f, 208f), 15f, 150f, false, p)
                }
                paintFor(2)?.let { p ->
                    for (i in 0..3) {
                        val y = 128f + i * 44f
                        val rw = 50f - i * 8f
                        canvas.drawOval(RectF(176f - rw, y, 176f + rw, y + 48f), p)
                        canvas.drawOval(RectF(464f - rw, y, 464f + rw, y + 48f), p)
                    }
                }
                paintFor(3)?.let { p ->
                    canvas.drawOval(RectF(204f, 94f, 250f, 128f), p)
                    canvas.drawOval(RectF(390f, 94f, 436f, 128f), p)
                }
                paintFor(4)?.let { p ->
                    val jacket = Path().apply {
                        moveTo(266f, 236f); lineTo(374f, 236f); lineTo(398f, 356f); lineTo(242f, 356f); close()
                    }
                    canvas.drawPath(jacket, p)
                    canvas.drawLine(320f, 236f, 320f, 356f, p)
                }
                if (stepIndex == 5) {
                    drawHeartOutline(canvas, 134f, 78f, 26f, activePaint)
                    drawHeartOutline(canvas, 508f, 78f, 26f, activePaint)
                }
            }

            LiveLesson.DRAW_CONCERT_MIC -> {
                paintFor(0)?.let { p -> drawStarOutline(canvas, 320f, 195f, 132f, p) }
                paintFor(1)?.let { p ->
                    canvas.save()
                    canvas.rotate(-28f, 320f, 205f)
                    canvas.drawCircle(320f, 146f, 32f, p)
                    canvas.drawRoundRect(RectF(308f, 176f, 332f, 290f), 8f, 8f, p)
                    canvas.restore()
                }
                paintFor(2)?.let { p ->
                    val ribL = Path().apply { moveTo(200f, 265f); cubicTo(120f, 240f, 110f, 330f, 68f, 352f) }
                    val ribR = Path().apply { moveTo(440f, 265f); cubicTo(520f, 240f, 530f, 330f, 572f, 352f) }
                    canvas.drawPath(ribL, p)
                    canvas.drawPath(ribR, p)
                }
                paintFor(3)?.let { p ->
                    drawNoteOutline(canvas, 132f, 118f, 28f, p)
                    drawNoteOutline(canvas, 514f, 120f, 28f, p)
                }
                if (stepIndex == 4) {
                    drawStarOutline(canvas, 112f, 224f, 22f, activePaint)
                    drawStarOutline(canvas, 526f, 228f, 22f, activePaint)
                }
            }
        }
        canvas.restore()
    }

    // ==================== 8 HIGH-DETAIL VECTOR COLORING PAGES ====================

    private fun drawChibiMiku(c: Canvas, ink: Paint, solidInk: Paint) {
        // Twin-tails
        val leftTail = Path().apply {
            moveTo(212f, 120f); cubicTo(114f, 120f, 82f, 236f, 108f, 356f)
            lineTo(175f, 342f); cubicTo(178f, 250f, 190f, 185f, 224f, 152f); close()
        }
        val rightTail = Path().apply {
            moveTo(428f, 120f); cubicTo(526f, 120f, 558f, 236f, 532f, 356f)
            lineTo(465f, 342f); cubicTo(462f, 250f, 450f, 185f, 416f, 152f); close()
        }
        c.drawPath(leftTail, ink)
        c.drawPath(rightTail, ink)
        // Hair ties
        c.drawRoundRect(RectF(206f, 104f, 244f, 148f), 8f, 8f, ink)
        c.drawRoundRect(RectF(396f, 104f, 434f, 148f), 8f, 8f, ink)
        // Head & hair cap
        c.drawCircle(320f, 154f, 86f, ink)
        val bangs = Path().apply {
            moveTo(237f, 134f); lineTo(268f, 116f); lineTo(286f, 138f)
            lineTo(318f, 108f); lineTo(348f, 138f); lineTo(372f, 116f); lineTo(403f, 134f)
        }
        c.drawPath(bangs, ink)
        // Headset band
        c.drawArc(RectF(228f, 54f, 412f, 186f), 192f, 156f, false, ink)
        // Sparkling anime eyes + smile + cheeks
        c.drawOval(RectF(274f, 146f, 304f, 182f), ink)
        c.drawOval(RectF(336f, 146f, 366f, 182f), ink)
        c.drawCircle(285f, 158f, 5.5f, solidInk)
        c.drawCircle(347f, 158f, 5.5f, solidInk)
        c.drawOval(RectF(256f, 182f, 280f, 196f), ink)
        c.drawOval(RectF(360f, 182f, 384f, 196f), ink)
        c.drawArc(RectF(304f, 184f, 336f, 206f), 15f, 150f, false, ink)
        // Sleeves, collared blouse, tie & pleated skirt
        val torso = Path().apply {
            moveTo(270f, 234f); lineTo(370f, 234f); lineTo(388f, 314f); lineTo(252f, 314f); close()
        }
        c.drawPath(torso, ink)
        val tie = Path().apply {
            moveTo(311f, 236f); lineTo(329f, 236f); lineTo(334f, 304f); lineTo(320f, 318f); lineTo(306f, 304f); close()
        }
        c.drawPath(tie, ink)
        val skirt = Path().apply {
            moveTo(252f, 314f); lineTo(388f, 314f); lineTo(416f, 376f); lineTo(224f, 376f); close()
        }
        c.drawPath(skirt, ink)
        c.drawLine(285f, 314f, 272f, 376f, ink)
        c.drawLine(320f, 314f, 320f, 376f, ink)
        c.drawLine(355f, 314f, 368f, 376f, ink)
        // Floating stars & music notes
        drawStarOutline(c, 126f, 76f, 25f, ink)
        drawStarOutline(c, 514f, 76f, 25f, ink)
        drawNoteOutline(c, 520f, 168f, 22f, ink)
    }

    private fun drawTetoDrills(c: Canvas, ink: Paint, solidInk: Paint) {
        // Layered spiral twin-drills
        for (i in 0..3) {
            val y = 128f + i * 44f
            val rw = 50f - i * 8f
            c.drawOval(RectF(176f - rw, y, 176f + rw, y + 48f), ink)
            c.drawOval(RectF(464f - rw, y, 464f + rw, y + 48f), ink)
        }
        // Ribbons
        c.drawOval(RectF(204f, 94f, 250f, 128f), ink)
        c.drawOval(RectF(390f, 94f, 436f, 128f), ink)
        // Head & bangs
        c.drawCircle(320f, 158f, 82f, ink)
        val bangs = Path().apply {
            moveTo(240f, 144f); lineTo(278f, 118f); lineTo(306f, 146f)
            lineTo(326f, 114f); lineTo(356f, 146f); lineTo(400f, 142f)
        }
        c.drawPath(bangs, ink)
        // Playful wink & blush
        c.drawOval(RectF(276f, 150f, 304f, 182f), ink)
        c.drawCircle(288f, 162f, 5.5f, solidInk)
        c.drawArc(RectF(336f, 158f, 370f, 178f), 195f, 150f, false, ink)
        c.drawOval(RectF(256f, 184f, 280f, 198f), ink)
        c.drawOval(RectF(360f, 184f, 384f, 198f), ink)
        c.drawArc(RectF(302f, 186f, 338f, 208f), 15f, 150f, false, ink)
        // Jacket + buttons
        val jacket = Path().apply {
            moveTo(266f, 236f); lineTo(374f, 236f); lineTo(400f, 366f); lineTo(240f, 366f); close()
        }
        c.drawPath(jacket, ink)
        c.drawLine(320f, 236f, 320f, 366f, ink)
        c.drawCircle(304f, 272f, 7f, ink)
        c.drawCircle(336f, 272f, 7f, ink)
        c.drawCircle(304f, 308f, 7f, ink)
        c.drawCircle(336f, 308f, 7f, ink)
        // Floating hearts
        drawHeartOutline(c, 134f, 76f, 26f, ink)
        drawHeartOutline(c, 506f, 76f, 26f, ink)
    }

    private fun drawKagamineRin(c: Canvas, ink: Paint, solidInk: Paint) {
        // Giant iconic head-bow on top!
        val bowL = Path().apply {
            moveTo(320f, 76f); cubicTo(254f, 24f, 212f, 56f, 234f, 100f); close()
        }
        val bowR = Path().apply {
            moveTo(320f, 76f); cubicTo(386f, 24f, 428f, 56f, 406f, 100f); close()
        }
        c.drawPath(bowL, ink)
        c.drawPath(bowR, ink)
        c.drawCircle(320f, 78f, 14f, ink)
        // Bob haircut outer silhouette
        val hairBob = Path().apply {
            moveTo(234f, 144f); cubicTo(212f, 188f, 214f, 246f, 250f, 254f)
            lineTo(264f, 224f); lineTo(376f, 224f); lineTo(390f, 254f)
            cubicTo(426f, 246f, 428f, 188f, 406f, 144f)
        }
        c.drawPath(hairBob, ink)
        c.drawCircle(320f, 162f, 80f, ink)
        // Side-swept bangs & hair clips
        val bangs = Path().apply {
            moveTo(242f, 148f); lineTo(286f, 122f); lineTo(314f, 152f); lineTo(354f, 120f); lineTo(398f, 146f)
        }
        c.drawPath(bangs, ink)
        c.drawRoundRect(RectF(252f, 118f, 278f, 128f), 4f, 4f, ink)
        c.drawRoundRect(RectF(256f, 130f, 282f, 140f), 4f, 4f, ink)
        // Bright cheerful eyes & grin
        c.drawOval(RectF(276f, 154f, 304f, 186f), ink)
        c.drawOval(RectF(336f, 154f, 364f, 186f), ink)
        c.drawCircle(286f, 165f, 5.5f, solidInk)
        c.drawCircle(346f, 165f, 5.5f, solidInk)
        c.drawArc(RectF(302f, 188f, 338f, 212f), 10f, 160f, true, ink)
        // Sailor collar & bow
        val top = Path().apply {
            moveTo(266f, 240f); lineTo(374f, 240f); lineTo(396f, 372f); lineTo(244f, 372f); close()
        }
        c.drawPath(top, ink)
        val collar = Path().apply {
            moveTo(270f, 240f); lineTo(320f, 294f); lineTo(370f, 240f)
        }
        c.drawPath(collar, ink)
        // Star wand & orange slice badge
        c.drawLine(496f, 150f, 462f, 336f, ink)
        drawStarOutline(c, 502f, 122f, 36f, ink)
        c.drawCircle(132f, 134f, 36f, ink)
        c.drawLine(132f, 98f, 132f, 170f, ink)
        c.drawLine(96f, 134f, 168f, 134f, ink)
    }

    private fun drawMegurineLuka(c: Canvas, ink: Paint, solidInk: Paint) {
        // Long flowing wavy hair behind shoulders
        val waveHair = Path().apply {
            moveTo(234f, 138f); cubicTo(176f, 182f, 184f, 272f, 154f, 364f)
            lineTo(486f, 364f); cubicTo(456f, 272f, 464f, 182f, 406f, 138f)
        }
        c.drawPath(waveHair, ink)
        c.drawCircle(320f, 148f, 78f, ink)
        // Elegant side bangs
        val bangs = Path().apply {
            moveTo(244f, 134f); cubicTo(286f, 108f, 330f, 136f, 396f, 136f)
        }
        c.drawPath(bangs, ink)
        // Graceful eyes & gentle smile
        c.drawOval(RectF(276f, 144f, 306f, 174f), ink)
        c.drawOval(RectF(334f, 144f, 364f, 174f), ink)
        c.drawCircle(288f, 156f, 5f, solidInk)
        c.drawCircle(346f, 156f, 5f, solidInk)
        c.drawArc(RectF(305f, 182f, 335f, 198f), 15f, 150f, false, ink)
        // Gold choker + concert dress bodice
        c.drawRoundRect(RectF(294f, 224f, 346f, 240f), 6f, 6f, ink)
        c.drawCircle(320f, 246f, 10f, ink)
        val dress = Path().apply {
            moveTo(266f, 244f); lineTo(374f, 244f); lineTo(404f, 368f); lineTo(236f, 368f); close()
        }
        c.drawPath(dress, ink)
        // Butterflies on left & right!
        drawButterfly(c, 136f, 118f, 34f, ink)
        drawButterfly(c, 504f, 112f, 32f, ink)
        drawNoteOutline(c, 514f, 248f, 24f, ink)
    }

    private fun drawMelodyCastle(c: Canvas, ink: Paint) {
        // Rainbow arch behind castle
        c.drawArc(RectF(96f, 34f, 544f, 370f), 180f, 180f, false, ink)
        c.drawArc(RectF(126f, 62f, 514f, 370f), 180f, 180f, false, ink)
        // Ground hills
        c.drawArc(RectF(-20f, 316f, 320f, 430f), 180f, 180f, false, ink)
        c.drawArc(RectF(320f, 316f, 660f, 430f), 180f, 180f, false, ink)
        // Main castle wall & battlements
        c.drawRect(RectF(174f, 194f, 466f, 344f), ink)
        // Left & right towers + roofs
        c.drawRect(RectF(128f, 144f, 196f, 344f), ink)
        c.drawRect(RectF(444f, 144f, 512f, 344f), ink)
        drawTriangle(c, 162f, 78f, 116f, 144f, 208f, 144f, ink)
        drawTriangle(c, 478f, 78f, 432f, 144f, 524f, 144f, ink)
        // Center spire + heart window + arched gate
        c.drawRect(RectF(274f, 108f, 366f, 194f), ink)
        drawTriangle(c, 320f, 34f, 260f, 108f, 380f, 108f, ink)
        drawHeartOutline(c, 320f, 152f, 20f, ink)
        val door = Path().apply {
            moveTo(282f, 344f); lineTo(282f, 268f)
            arcTo(RectF(282f, 232f, 358f, 304f), 180f, 180f, false)
            lineTo(358f, 344f); close()
        }
        c.drawPath(door, ink)
        // Tower windows & clouds
        c.drawRoundRect(RectF(148f, 180f, 176f, 218f), 12f, 12f, ink)
        c.drawRoundRect(RectF(464f, 180f, 492f, 218f), 12f, 12f, ink)
        drawCloud(c, 92f, 80f, 34f, ink)
        drawCloud(c, 550f, 84f, 32f, ink)
    }

    private fun drawIdolStage(c: Canvas, ink: Paint) {
        // Stage deck & curved apron
        c.drawRect(RectF(24f, 294f, 616f, 376f), ink)
        c.drawLine(24f, 328f, 616f, 328f, ink)
        // Giant backdrop star
        drawStarOutline(c, 320f, 158f, 118f, ink)
        // Speaker stacks on left & right
        for (sx in listOf(42f, 502f)) {
            c.drawRoundRect(RectF(sx, 118f, sx + 96f, 294f), 12f, 12f, ink)
            c.drawCircle(sx + 48f, 170f, 28f, ink)
            c.drawCircle(sx + 48f, 170f, 10f, ink)
            c.drawCircle(sx + 48f, 242f, 32f, ink)
            c.drawCircle(sx + 48f, 242f, 12f, ink)
        }
        // Spotlight beams from top corners
        c.drawLine(36f, 16f, 224f, 294f, ink)
        c.drawLine(604f, 16f, 416f, 294f, ink)
        // Center microphone stand
        c.drawCircle(320f, 156f, 24f, ink)
        c.drawLine(296f, 156f, 344f, 156f, ink)
        c.drawRect(RectF(313f, 180f, 327f, 294f), ink)
        c.drawOval(RectF(276f, 284f, 364f, 310f), ink)
        drawNoteOutline(c, 184f, 86f, 22f, ink)
        drawNoteOutline(c, 456f, 86f, 22f, ink)
    }

    private fun drawLeekBento(c: Canvas, ink: Paint, solidInk: Paint) {
        // Kawaii smiling Leek on the left!
        val stalk = Path().apply {
            moveTo(140f, 344f); lineTo(126f, 186f); lineTo(188f, 186f); lineTo(174f, 344f); close()
        }
        c.drawPath(stalk, ink)
        val leafL = Path().apply {
            moveTo(126f, 186f); cubicTo(74f, 120f, 92f, 44f, 134f, 38f); cubicTo(154f, 90f, 156f, 146f, 156f, 186f); close()
        }
        val leafR = Path().apply {
            moveTo(188f, 186f); cubicTo(238f, 120f, 224f, 44f, 182f, 38f); cubicTo(162f, 90f, 158f, 146f, 158f, 186f); close()
        }
        c.drawPath(leafL, ink)
        c.drawPath(leafR, ink)
        c.drawCircle(143f, 246f, 5f, solidInk)
        c.drawCircle(171f, 246f, 5f, solidInk)
        c.drawArc(RectF(146f, 254f, 168f, 270f), 15f, 150f, false, ink)

        // Retro Synth Keytar / Keyboard on the right!
        c.drawRoundRect(RectF(264f, 198f, 594f, 346f), 18f, 18f, ink)
        c.drawRect(RectF(286f, 218f, 412f, 252f), ink) // LED screen
        c.drawCircle(454f, 235f, 14f, ink)
        c.drawCircle(498f, 235f, 14f, ink)
        c.drawCircle(542f, 235f, 14f, ink)
        // White & black piano keys
        val keyTop = 266f
        val keyBot = 334f
        val keyW = 36f
        for (k in 0 until 8) {
            val kx = 286f + k * keyW
            c.drawRect(RectF(kx, keyTop, kx + keyW, keyBot), ink)
            if (k in listOf(0, 1, 3, 4, 5)) {
                c.drawRect(RectF(kx + keyW - 10f, keyTop, kx + keyW + 10f, keyTop + 40f), ink)
            }
        }
        // Kawaii Cupcake & Star above the synth!
        val cup = Path().apply {
            moveTo(392f, 128f); lineTo(476f, 128f); lineTo(462f, 178f); lineTo(406f, 178f); close()
        }
        c.drawPath(cup, ink)
        c.drawArc(RectF(384f, 76f, 484f, 144f), 180f, 180f, true, ink)
        c.drawCircle(434f, 64f, 13f, ink) // Cherry on top!
        drawStarOutline(c, 310f, 96f, 28f, ink)
        drawHeartOutline(c, 542f, 96f, 26f, ink)
    }

    // ==================== VECTOR HELPER SHAPES ====================

    private fun drawTriangle(c: Canvas, x1: Float, y1: Float, x2: Float, y2: Float, x3: Float, y3: Float, p: Paint) {
        val path = Path().apply { moveTo(x1, y1); lineTo(x2, y2); lineTo(x3, y3); close() }
        c.drawPath(path, p)
    }

    private fun drawStarOutline(c: Canvas, cx: Float, cy: Float, r: Float, p: Paint) {
        val path = Path()
        for (i in 0 until 10) {
            val a = Math.toRadians((i * 36 - 90).toDouble())
            val rad = if (i % 2 == 0) r else r * 0.44f
            val px = cx + (cos(a) * rad).toFloat()
            val py = cy + (sin(a) * rad).toFloat()
            if (i == 0) path.moveTo(px, py) else path.lineTo(px, py)
        }
        path.close()
        c.drawPath(path, p)
    }

    private fun drawHeartOutline(c: Canvas, cx: Float, cy: Float, r: Float, p: Paint) {
        val path = Path().apply {
            moveTo(cx, cy + r * 0.85f)
            cubicTo(cx - r * 1.2f, cy + r * 0.15f, cx - r * 1.0f, cy - r * 0.9f, cx, cy - r * 0.25f)
            cubicTo(cx + r * 1.0f, cy - r * 0.9f, cx + r * 1.2f, cy + r * 0.15f, cx, cy + r * 0.85f)
            close()
        }
        c.drawPath(path, p)
    }

    private fun drawNoteOutline(c: Canvas, cx: Float, cy: Float, r: Float, p: Paint) {
        c.drawOval(RectF(cx - r * 0.8f, cy + r * 0.15f, cx - r * 0.15f, cy + r * 0.65f), p)
        c.drawOval(RectF(cx + r * 0.15f, cy + r * 0.05f, cx + r * 0.8f, cy + r * 0.55f), p)
        c.drawLine(cx - r * 0.18f, cy + r * 0.35f, cx - r * 0.18f, cy - r * 0.65f, p)
        c.drawLine(cx + r * 0.76f, cy + r * 0.25f, cx + r * 0.76f, cy - r * 0.75f, p)
        c.drawLine(cx - r * 0.18f, cy - r * 0.65f, cx + r * 0.76f, cy - r * 0.75f, p)
    }

    private fun drawButterfly(c: Canvas, cx: Float, cy: Float, r: Float, p: Paint) {
        c.drawOval(RectF(cx - r, cy - r * 0.75f, cx - r * 0.08f, cy + r * 0.12f), p)
        c.drawOval(RectF(cx + r * 0.08f, cy - r * 0.75f, cx + r, cy + r * 0.12f), p)
        c.drawOval(RectF(cx - r * 0.78f, cy + r * 0.02f, cx - r * 0.10f, cy + r * 0.72f), p)
        c.drawOval(RectF(cx + r * 0.10f, cy + r * 0.02f, cx + r * 0.78f, cy + r * 0.72f), p)
        c.drawLine(cx, cy - r * 0.5f, cx, cy + r * 0.6f, p)
    }

    private fun drawCloud(c: Canvas, cx: Float, cy: Float, r: Float, p: Paint) {
        val path = Path().apply {
            addCircle(cx - r * 0.65f, cy, r * 0.55f, Path.Direction.CW)
            addCircle(cx, cy - r * 0.35f, r * 0.68f, Path.Direction.CW)
            addCircle(cx + r * 0.65f, cy, r * 0.52f, Path.Direction.CW)
        }
        c.drawPath(path, p)
    }
}
