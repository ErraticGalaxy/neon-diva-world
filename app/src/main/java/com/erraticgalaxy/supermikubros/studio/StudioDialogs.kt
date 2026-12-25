package com.erraticgalaxy.supermikubros.studio

import android.app.AlertDialog
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Shader
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.os.Environment
import android.os.Handler
import android.os.Looper
import android.provider.MediaStore
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.widget.CheckBox
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.SeekBar
import android.widget.TextView
import android.widget.Toast
import androidx.core.content.FileProvider
import com.erraticgalaxy.supermikubros.audio.ChiptuneEngine
import com.erraticgalaxy.supermikubros.audio.SfxType
import com.erraticgalaxy.supermikubros.ui.BlockStyle
import com.erraticgalaxy.supermikubros.ui.RetroUi
import java.io.File
import java.io.FileOutputStream

/**
 * Pro Studio Popovers & Dialogs for Diva Studio Pro 2.0:
 * - HSV Color Picker + 4 Curated Diva Palettes + Recent Colors
 * - Multi-Layer Manager (Visibility, Opacity, Alpha Lock, Add/Delete/Merge/Reorder + Line-Art Opacity)
 * - Brush Studio Popover (Continuous Size, Opacity, Anti-Fringe Fill, Grid Overlay)
 * - PENUP-Style Timelapse Replay Player
 * - Pro Gallery with Load, Delete, Export to Device Photos (MediaStore), and Android Share Sheet!
 */
object StudioDialogs {

    // ==================== 1. HSV COLOR WHEEL + PALETTES DIALOG ====================

    fun showColorStudioDialog(
        context: Context,
        initialColor: Int,
        activePalette: StudioPalette,
        recentColors: List<Int>,
        onSelected: (color: Int, palette: StudioPalette) -> Unit
    ) {
        val hsv = FloatArray(3)
        Color.colorToHSV(initialColor, hsv)
        var pickedPalette = activePalette

        val root = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(Color.parseColor("#111833"))
            setPadding(RetroUi.dp(context, 14f), RetroUi.dp(context, 12f), RetroUi.dp(context, 14f), RetroUi.dp(context, 12f))
        }

        val previewRow = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply {
                bottomMargin = RetroUi.dp(context, 10f)
            }
        }
        val swatchPreview = View(context).apply {
            layoutParams = LinearLayout.LayoutParams(RetroUi.dp(context, 54f), RetroUi.dp(context, 36f)).apply {
                marginEnd = RetroUi.dp(context, 10f)
            }
        }
        val hexLabel = RetroUi.retroTitle(context, "", 13f, RetroUi.GOLD)
        previewRow.addView(swatchPreview)
        previewRow.addView(hexLabel)
        root.addView(previewRow)

        fun updatePreview() {
            val c = Color.HSVToColor(hsv)
            swatchPreview.background = GradientDrawable().apply {
                setColor(c)
                cornerRadius = RetroUi.dp(context, 6f).toFloat()
                setStroke(RetroUi.dp(context, 2f), Color.WHITE)
            }
            hexLabel.text = String.format("#%06X", 0xFFFFFF and c)
        }
        updatePreview()

        // Interactive Rainbow Hue Bar + Sat/Val sliders
        val hueBar = RainbowHueBarView(context, hsv[0]) { newHue ->
            hsv[0] = newHue
            updatePreview()
        }.apply {
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, RetroUi.dp(context, 30f)).apply {
                bottomMargin = RetroUi.dp(context, 8f)
            }
        }
        root.addView(hueBar)

        fun addHsvSlider(label: String, initialPct: Int, onChange: (Float) -> Unit) {
            val row = LinearLayout(context).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply {
                    bottomMargin = RetroUi.dp(context, 6f)
                }
            }
            val tv = RetroUi.retroBody(context, "$label: $initialPct%", 10f, RetroUi.TEXT_WHITE).apply {
                layoutParams = LinearLayout.LayoutParams(RetroUi.dp(context, 106f), LinearLayout.LayoutParams.WRAP_CONTENT)
            }
            val sb = SeekBar(context).apply {
                max = 100
                progress = initialPct
                layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
                setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                    override fun onProgressChanged(seekBar: SeekBar?, p: Int, fromUser: Boolean) {
                        tv.text = "$label: $p%"
                        onChange(p / 100f)
                        updatePreview()
                    }
                    override fun onStartTrackingTouch(seekBar: SeekBar?) {}
                    override fun onStopTrackingTouch(seekBar: SeekBar?) {}
                })
            }
            row.addView(tv)
            row.addView(sb)
            root.addView(row)
        }

        addHsvSlider("Saturation", (hsv[1] * 100).toInt()) { hsv[1] = it }
        addHsvSlider("Brightness", (hsv[2] * 100).toInt()) { hsv[2] = it }

        // Curated Palettes switcher
        root.addView(RetroUi.retroBody(context, "CURATED DIVA PALETTES:", 10f, RetroUi.MIKU_CYAN).apply {
            setPadding(0, RetroUi.dp(context, 6f), 0, RetroUi.dp(context, 4f))
        })
        val palTabs = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply {
                bottomMargin = RetroUi.dp(context, 6f)
            }
        }
        val swatchBox = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT)
        }

        fun renderPaletteSwatches() {
            swatchBox.removeAllViews()
            val row1 = LinearLayout(context).apply { orientation = LinearLayout.HORIZONTAL }
            val row2 = LinearLayout(context).apply { orientation = LinearLayout.HORIZONTAL }
            val col = LinearLayout(context).apply { orientation = LinearLayout.VERTICAL }
            pickedPalette.colors.forEachIndexed { idx, colVal ->
                val v = View(context).apply {
                    background = GradientDrawable().apply {
                        setColor(colVal)
                        cornerRadius = RetroUi.dp(context, 5f).toFloat()
                        setStroke(RetroUi.dp(context, 1.5f), Color.parseColor("#64748B"))
                    }
                    layoutParams = LinearLayout.LayoutParams(RetroUi.dp(context, 28f), RetroUi.dp(context, 24f)).apply {
                        setMargins(RetroUi.dp(context, 3f), RetroUi.dp(context, 2f), RetroUi.dp(context, 3f), RetroUi.dp(context, 2f))
                    }
                    setOnClickListener {
                        Color.colorToHSV(colVal, hsv)
                        hueBar.setHue(hsv[0])
                        updatePreview()
                    }
                }
                if (idx < 8) row1.addView(v) else row2.addView(v)
            }
            col.addView(row1)
            col.addView(row2)
            swatchBox.addView(col)
        }

        for (pal in StudioPalette.entries) {
            palTabs.addView(
                RetroUi.retroButton(context, pal.label.substringBefore(" "), if (pal == pickedPalette) RetroUi.GOLD else RetroUi.MIKU_TEAL, Color.parseColor("#1E293B"), 9f) {
                    pickedPalette = pal
                    renderPaletteSwatches()
                }.apply {
                    layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply {
                        marginEnd = RetroUi.dp(context, 4f)
                    }
                }
            )
        }
        renderPaletteSwatches()
        root.addView(palTabs)
        root.addView(swatchBox)

        if (recentColors.isNotEmpty()) {
            root.addView(RetroUi.retroBody(context, "RECENT COLORS:", 9.5f, RetroUi.TEXT_MUTED).apply {
                setPadding(0, RetroUi.dp(context, 6f), 0, RetroUi.dp(context, 3f))
            })
            val recentRow = LinearLayout(context).apply { orientation = LinearLayout.HORIZONTAL }
            recentColors.take(8).forEach { rc ->
                recentRow.addView(View(context).apply {
                    background = GradientDrawable().apply {
                        setColor(rc)
                        cornerRadius = RetroUi.dp(context, 5f).toFloat()
                        setStroke(RetroUi.dp(context, 1.5f), Color.WHITE)
                    }
                    layoutParams = LinearLayout.LayoutParams(RetroUi.dp(context, 26f), RetroUi.dp(context, 22f)).apply {
                        marginEnd = RetroUi.dp(context, 5f)
                    }
                    setOnClickListener {
                        Color.colorToHSV(rc, hsv)
                        hueBar.setHue(hsv[0])
                        updatePreview()
                    }
                })
            }
            root.addView(recentRow)
        }

        val scroll = ScrollView(context).apply { addView(root) }
        AlertDialog.Builder(context)
            .setTitle("🎨 Color Studio & Palettes")
            .setView(scroll)
            .setPositiveButton("Use Color") { _, _ ->
                onSelected(Color.HSVToColor(hsv), pickedPalette)
            }
            .setNegativeButton("Cancel", null)
            .show()
    }

    // ==================== 2. MULTI-LAYER MANAGER DIALOG ====================

    fun showLayerManagerDialog(
        context: Context,
        canvasView: StudioCanvasView,
        onUpdated: () -> Unit
    ) {
        val stack = canvasView.stack
        val root = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(Color.parseColor("#111833"))
            setPadding(RetroUi.dp(context, 12f), RetroUi.dp(context, 10f), RetroUi.dp(context, 12f), RetroUi.dp(context, 10f))
        }
        val listBox = LinearLayout(context).apply { orientation = LinearLayout.VERTICAL }

        fun rebuild() {
            listBox.removeAllViews()

            // Dedicated Coloring Line-Art Top Layer row
            val lineCard = LinearLayout(context).apply {
                orientation = LinearLayout.VERTICAL
                background = RetroUi.panelBackground(context, Color.parseColor("#1B2848"), RetroUi.GOLD)
                setPadding(RetroUi.dp(context, 10f), RetroUi.dp(context, 8f), RetroUi.dp(context, 10f), RetroUi.dp(context, 8f))
                layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply {
                    bottomMargin = RetroUi.dp(context, 8f)
                }
            }
            val lineHead = LinearLayout(context).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
            }
            lineHead.addView(RetroUi.retroTitle(context, "✏ TOP LINE-ART (${canvasView.coloringPage.label})", 10.5f, RetroUi.GOLD).apply {
                layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
            })
            lineHead.addView(CheckBox(context).apply {
                text = "Show"
                setTextColor(Color.WHITE)
                textSize = 10f
                isChecked = stack.lineArtVisible
                setOnCheckedChangeListener { _, checked ->
                    stack.lineArtVisible = checked
                    canvasView.invalidate()
                }
            })
            lineCard.addView(lineHead)
            lineCard.addView(SeekBar(context).apply {
                max = 100
                progress = (stack.lineArtOpacity * 100).toInt()
                setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                    override fun onProgressChanged(s: SeekBar?, p: Int, f: Boolean) {
                        stack.lineArtOpacity = (p / 100f).coerceIn(0.05f, 1f)
                        canvasView.invalidate()
                    }
                    override fun onStartTrackingTouch(s: SeekBar?) {}
                    override fun onStopTrackingTouch(s: SeekBar?) {}
                })
            })
            listBox.addView(lineCard)

            // Paint Layers (topmost first, just like Procreate / PENUP / Photoshop!)
            for (idx in stack.layers.indices.reversed()) {
                val layer = stack.layers[idx]
                val isActive = idx == stack.activeLayerIndex
                val card = LinearLayout(context).apply {
                    orientation = LinearLayout.VERTICAL
                    background = RetroUi.panelBackground(
                        context,
                        if (isActive) Color.parseColor("#1D334E") else Color.parseColor("#141B34"),
                        if (isActive) RetroUi.MIKU_CYAN else Color.parseColor("#334155")
                    )
                    setPadding(RetroUi.dp(context, 10f), RetroUi.dp(context, 8f), RetroUi.dp(context, 10f), RetroUi.dp(context, 8f))
                    layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply {
                        bottomMargin = RetroUi.dp(context, 6f)
                    }
                    setOnClickListener {
                        stack.selectLayer(idx)
                        ChiptuneEngine.playSfx(SfxType.MENU_MOVE)
                        rebuild()
                        onUpdated()
                    }
                }

                val rowTop = LinearLayout(context).apply {
                    orientation = LinearLayout.HORIZONTAL
                    gravity = Gravity.CENTER_VERTICAL
                }
                rowTop.addView(
                    RetroUi.retroTitle(
                        context,
                        (if (isActive) "▶ " else "") + layer.name + (if (layer.alphaLock) " 🔒" else ""),
                        11f,
                        if (isActive) RetroUi.MIKU_CYAN else Color.WHITE
                    ).apply {
                        layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
                    }
                )
                rowTop.addView(CheckBox(context).apply {
                    text = "👁"
                    setTextColor(Color.WHITE)
                    isChecked = layer.visible
                    setOnCheckedChangeListener { _, checked ->
                        layer.visible = checked
                        canvasView.invalidate()
                    }
                })
                rowTop.addView(CheckBox(context).apply {
                    text = "🔒 Lock"
                    setTextColor(RetroUi.GOLD)
                    textSize = 10f
                    isChecked = layer.alphaLock
                    setOnCheckedChangeListener { _, checked ->
                        layer.alphaLock = checked
                        rebuild()
                    }
                })
                card.addView(rowTop)

                val opRow = LinearLayout(context).apply {
                    orientation = LinearLayout.HORIZONTAL
                    gravity = Gravity.CENTER_VERTICAL
                }
                val opLabel = RetroUi.retroBody(context, "Opacity ${(layer.opacity * 100).toInt()}%", 9.5f, RetroUi.TEXT_MUTED)
                opRow.addView(opLabel)
                opRow.addView(SeekBar(context).apply {
                    max = 100
                    progress = (layer.opacity * 100).toInt()
                    layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
                    setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                        override fun onProgressChanged(s: SeekBar?, p: Int, f: Boolean) {
                            layer.opacity = (p / 100f).coerceIn(0.05f, 1f)
                            opLabel.text = "Opacity $p%"
                            canvasView.invalidate()
                        }
                        override fun onStartTrackingTouch(s: SeekBar?) {}
                        override fun onStopTrackingTouch(s: SeekBar?) {}
                    })
                })
                card.addView(opRow)
                listBox.addView(card)
            }

            // Layer Action Controls
            val actions = LinearLayout(context).apply {
                orientation = LinearLayout.HORIZONTAL
                layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply {
                    topMargin = RetroUi.dp(context, 4f)
                }
            }
            actions.addView(
                RetroUi.brickButton(context, "+ ADD (${stack.layers.size}/${StudioLayerStack.MAX_LAYERS})", BlockStyle.PIPE_EMERALD, textSizeSp = 9.5f) {
                    if (stack.addLayer()) {
                        rebuild()
                        onUpdated()
                    } else {
                        Toast.makeText(context, "Max ${StudioLayerStack.MAX_LAYERS} layers reached!", Toast.LENGTH_SHORT).show()
                    }
                }.apply {
                    layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply { marginEnd = RetroUi.dp(context, 4f) }
                }
            )
            actions.addView(
                RetroUi.brickButton(context, "⬇ MERGE", BlockStyle.MARIO_BRICK_TEAL, textSizeSp = 9.5f) {
                    if (stack.mergeActiveLayerDown()) {
                        canvasView.invalidate()
                        rebuild()
                        onUpdated()
                    } else {
                        Toast.makeText(context, "Select Layer 2 or higher to merge down.", Toast.LENGTH_SHORT).show()
                    }
                }.apply {
                    layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply { marginEnd = RetroUi.dp(context, 4f) }
                }
            )
            actions.addView(
                RetroUi.brickButton(context, "🗑 CLEAR", BlockStyle.DANGER_CRIMSON, textSizeSp = 9.5f) {
                    canvasView.clearActiveLayer()
                    onUpdated()
                    Toast.makeText(context, "Cleared ${stack.activeLayer.name}", Toast.LENGTH_SHORT).show()
                }.apply {
                    layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
                }
            )
            listBox.addView(actions)
            listBox.addView(
                RetroUi.retroBody(
                    context,
                    "Tip: Enable 🔒 Lock on a colored layer to shade inside the shapes without painting outside!",
                    9.5f,
                    RetroUi.TEXT_MUTED
                ).apply { setPadding(0, RetroUi.dp(context, 6f), 0, 0) }
            )
        }

        rebuild()
        root.addView(listBox)
        val scroll = ScrollView(context).apply { addView(root) }
        AlertDialog.Builder(context)
            .setTitle("📚 Studio Layers")
            .setView(scroll)
            .setPositiveButton("Done", null)
            .show()
    }

    // ==================== 3. BRUSH STUDIO POPOVER ====================

    fun showBrushStudioDialog(
        context: Context,
        canvasView: StudioCanvasView,
        onUpdated: () -> Unit
    ) {
        val brush = canvasView.brush
        val root = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(Color.parseColor("#111833"))
            setPadding(RetroUi.dp(context, 16f), RetroUi.dp(context, 12f), RetroUi.dp(context, 16f), RetroUi.dp(context, 12f))
        }

        val sizeLabel = RetroUi.retroTitle(context, "Brush Size: ${brush.sizePx.toInt()} px", 11f, RetroUi.MIKU_CYAN)
        root.addView(sizeLabel)
        root.addView(SeekBar(context).apply {
            max = 70
            progress = (brush.sizePx.toInt() - 2).coerceIn(0, 70)
            setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                override fun onProgressChanged(s: SeekBar?, p: Int, f: Boolean) {
                    brush.sizePx = (p + 2).toFloat()
                    sizeLabel.text = "Brush Size: ${p + 2} px"
                    onUpdated()
                }
                override fun onStartTrackingTouch(s: SeekBar?) {}
                override fun onStopTrackingTouch(s: SeekBar?) {}
            })
        })

        val opLabel = RetroUi.retroTitle(context, "Brush Opacity: ${(brush.opacity * 100).toInt()}%", 11f, RetroUi.GOLD).apply {
            setPadding(0, RetroUi.dp(context, 10f), 0, 0)
        }
        root.addView(opLabel)
        root.addView(SeekBar(context).apply {
            max = 90
            progress = ((brush.opacity * 100).toInt() - 10).coerceIn(0, 90)
            setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                override fun onProgressChanged(s: SeekBar?, p: Int, f: Boolean) {
                    brush.opacity = (p + 10) / 100f
                    opLabel.text = "Brush Opacity: ${p + 10}%"
                    onUpdated()
                }
                override fun onStartTrackingTouch(s: SeekBar?) {}
                override fun onStopTrackingTouch(s: SeekBar?) {}
            })
        })

        root.addView(CheckBox(context).apply {
            text = "Smart Anti-Fringe Fill (No white gaps near outlines)"
            setTextColor(Color.WHITE)
            textSize = 11f
            isChecked = brush.autoExpandFill
            setOnCheckedChangeListener { _, checked -> brush.autoExpandFill = checked }
        })
        root.addView(CheckBox(context).apply {
            text = "Show Studio Composition Grid Overlay"
            setTextColor(Color.WHITE)
            textSize = 11f
            isChecked = brush.showGridOverlay
            setOnCheckedChangeListener { _, checked ->
                brush.showGridOverlay = checked
                canvasView.invalidate()
            }
        })

        AlertDialog.Builder(context)
            .setTitle("🎛 Brush & Canvas Studio")
            .setView(root)
            .setPositiveButton("Done", null)
            .show()
    }

    // ==================== 4. PENUP-STYLE TIMELAPSE REPLAY MODAL ====================

    fun showTimelapseReplayDialog(context: Context, canvasView: StudioCanvasView) {
        val frames = canvasView.stack.getTimelapseFrames()
        if (frames.size < 2) {
            Toast.makeText(context, "Draw a few strokes first to watch your Timelapse Replay!", Toast.LENGTH_SHORT).show()
            return
        }

        val handler = Handler(Looper.getMainLooper())
        var frameIdx = 0
        var playing = true

        val root = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            setBackgroundColor(Color.parseColor("#0B1024"))
            setPadding(RetroUi.dp(context, 14f), RetroUi.dp(context, 12f), RetroUi.dp(context, 14f), RetroUi.dp(context, 12f))
        }
        val imageView = ImageView(context).apply {
            scaleType = ImageView.ScaleType.FIT_CENTER
            layoutParams = LinearLayout.LayoutParams(RetroUi.dp(context, 380f), RetroUi.dp(context, 238f))
            setImageBitmap(frames[0])
        }
        val counterText = RetroUi.retroBody(context, "Frame 1 / ${frames.size}", 10.5f, RetroUi.GOLD).apply {
            setPadding(0, RetroUi.dp(context, 6f), 0, RetroUi.dp(context, 4f))
        }
        val scrubber = SeekBar(context).apply {
            max = frames.lastIndex
            progress = 0
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT)
        }
        root.addView(imageView)
        root.addView(counterText)
        root.addView(scrubber)

        val ticker = object : Runnable {
            override fun run() {
                if (!playing) return
                val f = frames.getOrNull(frameIdx)
                if (f != null && !f.isRecycled) {
                    imageView.setImageBitmap(f)
                    counterText.text = "🎬 Replay Frame ${frameIdx + 1} / ${frames.size}"
                    scrubber.progress = frameIdx
                }
                frameIdx = (frameIdx + 1) % frames.size
                val delay = if (frameIdx == 0) 900L else 180L
                handler.postDelayed(this, delay)
            }
        }

        scrubber.setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
            override fun onProgressChanged(s: SeekBar?, p: Int, fromUser: Boolean) {
                if (fromUser) {
                    frameIdx = p.coerceIn(0, frames.lastIndex)
                    val f = frames[frameIdx]
                    if (!f.isRecycled) imageView.setImageBitmap(f)
                    counterText.text = "🎬 Replay Frame ${frameIdx + 1} / ${frames.size}"
                }
            }
            override fun onStartTrackingTouch(s: SeekBar?) { playing = false }
            override fun onStopTrackingTouch(s: SeekBar?) {
                playing = true
                handler.removeCallbacks(ticker)
                handler.postDelayed(ticker, 220L)
            }
        })

        val dlg = AlertDialog.Builder(context)
            .setTitle("🎬 Artwork Timelapse Replay")
            .setView(root)
            .setPositiveButton("Close", null)
            .create()
        dlg.setOnDismissListener {
            playing = false
            handler.removeCallbacksAndMessages(null)
        }
        dlg.show()
        handler.post(ticker)
    }

    // ==================== 5. PRO GALLERY + EXPORT TO PHOTOS + SHARE ====================

    fun showGalleryDialog(
        context: Context,
        artDir: File,
        onLoadIntoCanvas: (Bitmap) -> Unit
    ) {
        val files = artDir.listFiles { f -> f.extension.equals("png", ignoreCase = true) }
            ?.sortedByDescending { it.lastModified() }
            .orEmpty()
        if (files.isEmpty()) {
            Toast.makeText(context, "No saved artworks yet! Tap 💾 SAVE to add your first creation.", Toast.LENGTH_SHORT).show()
            return
        }

        val container = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(Color.parseColor("#0F172A"))
            setPadding(RetroUi.dp(context, 12f), RetroUi.dp(context, 10f), RetroUi.dp(context, 12f), RetroUi.dp(context, 10f))
        }
        var dialogRef: AlertDialog? = null

        for (file in files.take(14)) {
            val bmp = BitmapFactory.decodeFile(file.absolutePath) ?: continue
            val card = LinearLayout(context).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                background = RetroUi.panelBackground(context, Color.parseColor("#182040"), RetroUi.MIKU_TEAL)
                setPadding(RetroUi.dp(context, 8f), RetroUi.dp(context, 8f), RetroUi.dp(context, 8f), RetroUi.dp(context, 8f))
                layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply {
                    bottomMargin = RetroUi.dp(context, 8f)
                }
            }
            card.addView(ImageView(context).apply {
                setImageBitmap(bmp)
                scaleType = ImageView.ScaleType.FIT_CENTER
                layoutParams = LinearLayout.LayoutParams(RetroUi.dp(context, 136f), RetroUi.dp(context, 85f)).apply {
                    marginEnd = RetroUi.dp(context, 8f)
                }
            })

            val col = LinearLayout(context).apply {
                orientation = LinearLayout.VERTICAL
                layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
            }
            val row1 = LinearLayout(context).apply {
                orientation = LinearLayout.HORIZONTAL
                layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply {
                    bottomMargin = RetroUi.dp(context, 4f)
                }
            }
            row1.addView(RetroUi.brickButton(context, "📂 LOAD", BlockStyle.PIPE_EMERALD, textSizeSp = 9f) {
                onLoadIntoCanvas(bmp)
                dialogRef?.dismiss()
            }.apply { layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply { marginEnd = RetroUi.dp(context, 4f) } })
            row1.addView(RetroUi.brickButton(context, "📥 PHOTOS", BlockStyle.QUESTION_GOLD, textSizeSp = 9f) {
                exportBitmapToPhotos(context, bmp, file.nameWithoutExtension)
            }.apply { layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f) })
            col.addView(row1)

            val row2 = LinearLayout(context).apply { orientation = LinearLayout.HORIZONTAL }
            row2.addView(RetroUi.brickButton(context, "📤 SHARE", BlockStyle.MARIO_BRICK_TEAL, textSizeSp = 9f) {
                shareArtworkFile(context, file)
            }.apply { layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply { marginEnd = RetroUi.dp(context, 4f) } })
            row2.addView(RetroUi.brickButton(context, "🗑 DELETE", BlockStyle.DANGER_CRIMSON, textSizeSp = 9f) {
                file.delete()
                dialogRef?.dismiss()
                showGalleryDialog(context, artDir, onLoadIntoCanvas)
            }.apply { layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f) })
            col.addView(row2)

            card.addView(col)
            container.addView(card)
        }

        val scroll = ScrollView(context).apply { addView(container) }
        dialogRef = AlertDialog.Builder(context)
            .setTitle("🖼 Diva Studio Gallery (${files.size})")
            .setView(scroll)
            .setPositiveButton("Close", null)
            .show()
    }

    fun exportBitmapToPhotos(context: Context, bmp: Bitmap, title: String) {
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val values = ContentValues().apply {
                    put(MediaStore.Images.Media.DISPLAY_NAME, "$title.png")
                    put(MediaStore.Images.Media.MIME_TYPE, "image/png")
                    put(MediaStore.Images.Media.RELATIVE_PATH, "${Environment.DIRECTORY_PICTURES}/SuperMikuGirls")
                }
                val uri = context.contentResolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)
                if (uri != null) {
                    context.contentResolver.openOutputStream(uri)?.use { out ->
                        bmp.compress(Bitmap.CompressFormat.PNG, 100, out)
                    }
                    Toast.makeText(context, "📥 Saved to Photos/SuperMikuGirls!", Toast.LENGTH_SHORT).show()
                    return
                }
            }
            val dir = context.getExternalFilesDir(Environment.DIRECTORY_PICTURES) ?: context.filesDir
            val outFile = File(dir, "$title.png")
            FileOutputStream(outFile).use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
            Toast.makeText(context, "📥 Saved PNG: ${outFile.name}", Toast.LENGTH_SHORT).show()
        } catch (t: Throwable) {
            Toast.makeText(context, "Export failed: ${t.message}", Toast.LENGTH_SHORT).show()
        }
    }

    fun shareArtworkFile(context: Context, file: File) {
        try {
            val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
            val intent = Intent(Intent.ACTION_SEND).apply {
                type = "image/png"
                putExtra(Intent.EXTRA_STREAM, uri)
                putExtra(Intent.EXTRA_TEXT, "Drawn in Super Miku Girls — Diva Studio Pro!")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            context.startActivity(Intent.createChooser(intent, "Share Diva Artwork"))
        } catch (t: Throwable) {
            Toast.makeText(context, "Share unavailable: ${t.message}", Toast.LENGTH_SHORT).show()
        }
    }

    /**
     * Sleek touchable Rainbow Hue Spectrum bar for the HSV Color Studio dialog.
     */
    private class RainbowHueBarView(
        context: Context,
        initialHue: Float,
        private val onHueChanged: (Float) -> Unit
    ) : View(context) {
        private var hue = initialHue.coerceIn(0f, 360f)
        private val barPaint = Paint(Paint.ANTI_ALIAS_FLAG)
        private val thumbPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 5f
            color = Color.WHITE
        }

        fun setHue(h: Float) {
            hue = h.coerceIn(0f, 360f)
            invalidate()
        }

        override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
            super.onSizeChanged(w, h, oldw, oldh)
            if (w > 0) {
                barPaint.shader = LinearGradient(
                    0f, 0f, w.toFloat(), 0f,
                    intArrayOf(
                        Color.RED, Color.YELLOW, Color.GREEN, Color.CYAN,
                        Color.BLUE, Color.MAGENTA, Color.RED
                    ),
                    null,
                    Shader.TileMode.CLAMP
                )
            }
        }

        override fun onDraw(canvas: Canvas) {
            super.onDraw(canvas)
            val r = height * 0.35f
            canvas.drawRoundRect(0f, 4f, width.toFloat(), height - 4f, r, r, barPaint)
            val tx = (hue / 360f) * width
            canvas.drawCircle(tx.coerceIn(12f, width - 12f), height * 0.5f, height * 0.42f, thumbPaint)
        }

        override fun onTouchEvent(event: MotionEvent): Boolean {
            if (event.action == MotionEvent.ACTION_DOWN || event.action == MotionEvent.ACTION_MOVE) {
                hue = ((event.x / width.coerceAtLeast(1)) * 360f).coerceIn(0f, 359.5f)
                onHueChanged(hue)
                invalidate()
                return true
            }
            return super.onTouchEvent(event)
        }
    }
}
