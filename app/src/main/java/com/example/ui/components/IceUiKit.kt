package com.example.ui.components

import android.content.Context
import android.content.res.ColorStateList
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Typeface
import android.graphics.drawable.Drawable
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.StateListDrawable
import android.text.TextUtils
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.EditText
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.Switch
import android.widget.TextView
import com.example.data.local.EngineSource
import com.example.engine.MemorySnapshot
import com.example.ui.theme.IcePalette
import com.example.ui.theme.ThemeMode
import kotlin.math.roundToInt

/**
 * Lightweight native Android SDK View helpers tuned for API 14+ (Android 4.0.1–4.0.4 through 16)
 * and 500 MB RAM tablets: 48dp touch targets, rounded cards, and RGB_565 downsampled bitmaps.
 */
object IceUiKit {

    fun dp(ctx: Context, value: Int): Int =
        (value * ctx.resources.displayMetrics.density).roundToInt()

    fun roundedBox(
        fillColor: Int,
        radiusPx: Int,
        strokeWidthPx: Int = 0,
        strokeColor: Int = 0
    ): GradientDrawable {
        return GradientDrawable().apply {
            setColor(fillColor)
            cornerRadius = radiusPx.toFloat()
            if (strokeWidthPx > 0) {
                setStroke(strokeWidthPx, strokeColor)
            }
        }
    }

    fun interactiveBg(
        normalColor: Int,
        pressedColor: Int,
        radiusPx: Int,
        strokeWidthPx: Int = 0,
        strokeColor: Int = 0
    ): Drawable {
        val normal = roundedBox(normalColor, radiusPx, strokeWidthPx, strokeColor)
        val pressed = roundedBox(pressedColor, radiusPx, strokeWidthPx, strokeColor)
        return StateListDrawable().apply {
            addState(intArrayOf(android.R.attr.state_pressed), pressed)
            addState(intArrayOf(android.R.attr.state_focused), pressed)
            addState(intArrayOf(), normal)
        }
    }

    fun blendAlpha(color: Int, alphaFraction: Float): Int {
        val a = (255 * alphaFraction.coerceIn(0f, 1f)).roundToInt()
        return (a shl 24) or (color and 0x00FFFFFF)
    }

    fun card(ctx: Context, palette: IcePalette, elevated: Boolean = false): LinearLayout {
        val bg = if (elevated) palette.surfaceContainer else palette.surfaceLow
        return LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            val pad = dp(ctx, 14)
            setPadding(pad, pad, pad, pad)
            setBackgroundDrawableCompat(
                roundedBox(bg, dp(ctx, 16), dp(ctx, 1), palette.outlineVariant)
            )
        }
    }

    fun titleText(ctx: Context, text: String, palette: IcePalette, sp: Float = 17f): TextView {
        return TextView(ctx).apply {
            this.text = text
            setTextColor(palette.onBackground)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, sp)
            setTypeface(Typeface.SANS_SERIF, Typeface.BOLD)
        }
    }

    fun bodyText(ctx: Context, text: String, palette: IcePalette, muted: Boolean = false, sp: Float = 14f): TextView {
        return TextView(ctx).apply {
            this.text = text
            setTextColor(if (muted) palette.onSurfaceVariant else palette.onBackground)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, sp)
            setTypeface(Typeface.SANS_SERIF, Typeface.NORMAL)
        }
    }

    fun primaryButton(
        ctx: Context,
        label: String,
        palette: IcePalette,
        fillColor: Int = palette.primary,
        textColor: Int = palette.onPrimary,
        testTag: String? = null,
        onClick: () -> Unit
    ): Button {
        return Button(ctx).apply {
            text = label
            isAllCaps = false
            setTextColor(textColor)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 14f)
            setTypeface(Typeface.SANS_SERIF, Typeface.BOLD)
            minHeight = dp(ctx, 48)
            minimumHeight = dp(ctx, 48)
            val hPad = dp(ctx, 14)
            val vPad = dp(ctx, 10)
            setPadding(hPad, vPad, hPad, vPad)
            setBackgroundDrawableCompat(
                interactiveBg(fillColor, blendAlpha(fillColor, 0.78f), dp(ctx, 12))
            )
            tag = testTag
            contentDescription = label
            setOnClickListener { onClick() }
        }
    }

    fun outlinedButton(
        ctx: Context,
        label: String,
        palette: IcePalette,
        accentColor: Int = palette.primary,
        testTag: String? = null,
        onClick: () -> Unit
    ): Button {
        return Button(ctx).apply {
            text = label
            isAllCaps = false
            setTextColor(accentColor)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 13.5f)
            minHeight = dp(ctx, 48)
            minimumHeight = dp(ctx, 48)
            val hPad = dp(ctx, 12)
            val vPad = dp(ctx, 10)
            setPadding(hPad, vPad, hPad, vPad)
            setBackgroundDrawableCompat(
                interactiveBg(
                    palette.surfaceContainer,
                    palette.surfaceHigh,
                    dp(ctx, 12),
                    dp(ctx, 1),
                    palette.outline
                )
            )
            tag = testTag
            contentDescription = label
            setOnClickListener { onClick() }
        }
    }

    fun chipButton(
        ctx: Context,
        label: String,
        selected: Boolean,
        palette: IcePalette,
        onClick: () -> Unit
    ): TextView {
        val bg = if (selected) palette.primaryContainer else palette.surfaceContainer
        val fg = if (selected) palette.onPrimaryContainer else palette.onSurfaceVariant
        val border = if (selected) palette.primary else palette.outlineVariant
        return TextView(ctx).apply {
            text = label
            setTextColor(fg)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f)
            if (selected) setTypeface(Typeface.SANS_SERIF, Typeface.BOLD)
            gravity = Gravity.CENTER
            minHeight = dp(ctx, 48)
            minWidth = dp(ctx, 48)
            setPadding(dp(ctx, 14), dp(ctx, 10), dp(ctx, 14), dp(ctx, 10))
            setBackgroundDrawableCompat(
                interactiveBg(bg, palette.surfaceHigh, dp(ctx, 20), dp(ctx, 1), border)
            )
            isClickable = true
            isFocusable = true
            contentDescription = label
            setOnClickListener { onClick() }
        }
    }

    fun badge(ctx: Context, label: String, bg: Int, fg: Int): TextView {
        return TextView(ctx).apply {
            text = label
            setTextColor(fg)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 11f)
            setTypeface(Typeface.SANS_SERIF, Typeface.BOLD)
            setPadding(dp(ctx, 8), dp(ctx, 4), dp(ctx, 8), dp(ctx, 4))
            setBackgroundDrawableCompat(roundedBox(bg, dp(ctx, 8)))
        }
    }

    fun engineBadge(ctx: Context, source: EngineSource, palette: IcePalette): TextView {
        val (fg, bg) = when (source) {
            EngineSource.CLOUD -> palette.cloudAccent to blendAlpha(palette.cloudAccent, 0.16f)
            EngineSource.BACKUP_1, EngineSource.BACKUP_2 -> palette.backupAccent to blendAlpha(palette.backupAccent, 0.16f)
            EngineSource.LOCAL -> palette.localAccent to blendAlpha(palette.localAccent, 0.16f)
            EngineSource.SYSTEM -> palette.onSurfaceVariant to palette.surfaceHigh
        }
        return badge(ctx, source.badge, bg, fg)
    }

    fun ramPill(ctx: Context, snap: MemorySnapshot, palette: IcePalette): TextView {
        val accent = if (snap.lowMemoryFlag || snap.availableRamMb < 110) palette.error else palette.localAccent
        return badge(ctx, "RAM ${snap.availableRamMb} Mo", blendAlpha(accent, 0.16f), accent)
    }

    fun editText(
        ctx: Context,
        initial: String,
        hintText: String,
        palette: IcePalette,
        singleLine: Boolean = true,
        isPassword: Boolean = false
    ): EditText {
        return EditText(ctx).apply {
            setText(initial)
            hint = hintText
            setTextColor(palette.onBackground)
            setHintTextColor(palette.onSurfaceVariant)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 14f)
            minHeight = dp(ctx, 48)
            val hPad = dp(ctx, 12)
            val vPad = dp(ctx, 10)
            setPadding(hPad, vPad, hPad, vPad)
            setBackgroundDrawableCompat(
                roundedBox(palette.surfaceHigh, dp(ctx, 12), dp(ctx, 1), palette.outline)
            )
            this.isSingleLine = singleLine
            if (!singleLine) {
                maxLines = 5
            }
            if (isPassword) {
                inputType = android.text.InputType.TYPE_CLASS_TEXT or android.text.InputType.TYPE_TEXT_VARIATION_PASSWORD
            }
        }
    }

    fun switchRow(
        ctx: Context,
        title: String,
        subtitle: String,
        checked: Boolean,
        palette: IcePalette,
        onToggle: (Boolean) -> Unit
    ): LinearLayout {
        return LinearLayout(ctx).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(0, dp(ctx, 6), 0, dp(ctx, 6))
            val textCol = LinearLayout(ctx).apply {
                orientation = LinearLayout.VERTICAL
                layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply {
                    rightMargin = dp(ctx, 10)
                }
                addView(titleText(ctx, title, palette, 14.5f))
                if (subtitle.isNotBlank()) {
                    addView(bodyText(ctx, subtitle, palette, muted = true, sp = 12.5f))
                }
            }
            val sw = Switch(ctx).apply {
                isChecked = checked
                minHeight = dp(ctx, 48)
                minWidth = dp(ctx, 56)
                contentDescription = title
                setOnCheckedChangeListener { _, isChecked -> onToggle(isChecked) }
            }
            addView(textCol)
            addView(sw)
        }
    }

    fun divider(ctx: Context, palette: IcePalette): View {
        return View(ctx).apply {
            setBackgroundColor(palette.outlineVariant)
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(ctx, 1)).apply {
                topMargin = dp(ctx, 8)
                bottomMargin = dp(ctx, 8)
            }
        }
    }

    fun space(ctx: Context, heightDp: Int): View {
        return View(ctx).apply {
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(ctx, heightDp))
        }
    }

    fun hSpace(ctx: Context, widthDp: Int): View {
        return View(ctx).apply {
            layoutParams = LinearLayout.LayoutParams(dp(ctx, widthDp), 1)
        }
    }

    fun themeSwatchesRow(
        ctx: Context,
        selected: ThemeMode,
        palette: IcePalette,
        onSelect: (ThemeMode) -> Unit
    ): View {
        val scroll = android.widget.HorizontalScrollView(ctx).apply {
            isHorizontalScrollBarEnabled = false
        }
        val row = LinearLayout(ctx).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        ThemeMode.entries.forEach { mode ->
            val isSel = mode == selected
            val itemCol = LinearLayout(ctx).apply {
                orientation = LinearLayout.VERTICAL
                gravity = Gravity.CENTER
                minimumWidth = dp(ctx, 54)
                minimumHeight = dp(ctx, 64)
                setPadding(dp(ctx, 6), dp(ctx, 4), dp(ctx, 6), dp(ctx, 4))
                isClickable = true
                isFocusable = true
                contentDescription = "Thème ${mode.label}"
                setOnClickListener { onSelect(mode) }

                val circleSize = dp(ctx, 40)
                val circle = android.widget.FrameLayout(ctx).apply {
                    layoutParams = LinearLayout.LayoutParams(circleSize, circleSize)
                    val borderCol = if (isSel) palette.primary else mode.previewAccent
                    val borderW = dp(ctx, if (isSel) 3 else 1)
                    val gd = GradientDrawable().apply {
                        shape = GradientDrawable.OVAL
                        setColor(mode.previewBg)
                        setStroke(borderW, borderCol)
                    }
                    setBackgroundDrawableCompat(gd)
                    val dot = View(ctx).apply {
                        val dotSize = dp(ctx, 16)
                        layoutParams = android.widget.FrameLayout.LayoutParams(dotSize, dotSize, Gravity.CENTER)
                        setBackgroundDrawableCompat(GradientDrawable().apply {
                            shape = GradientDrawable.OVAL
                            setColor(mode.previewAccent)
                        })
                    }
                    addView(dot)
                    if (isSel) {
                        addView(TextView(ctx).apply {
                            text = "✓"
                            setTextColor(0xFFFFFFFF.toInt())
                            setTextSize(TypedValue.COMPLEX_UNIT_SP, 11f)
                            gravity = Gravity.CENTER
                            layoutParams = android.widget.FrameLayout.LayoutParams(
                                ViewGroup.LayoutParams.MATCH_PARENT,
                                ViewGroup.LayoutParams.MATCH_PARENT
                            )
                        })
                    }
                }
                val lbl = TextView(ctx).apply {
                    text = mode.shortLabel
                    setTextColor(if (isSel) palette.primary else palette.onSurfaceVariant)
                    setTextSize(TypedValue.COMPLEX_UNIT_SP, 11.5f)
                    if (isSel) setTypeface(Typeface.SANS_SERIF, Typeface.BOLD)
                    maxLines = 1
                    ellipsize = TextUtils.TruncateAt.END
                    setPadding(0, dp(ctx, 4), 0, 0)
                }
                addView(circle)
                addView(lbl)
            }
            row.addView(itemCol)
        }
        scroll.addView(row)
        return scroll
    }

    fun lowRamProgressBar(ctx: Context, ratio: Float, color: Int, trackColor: Int): ProgressBar {
        return ProgressBar(ctx, null, android.R.attr.progressBarStyleHorizontal).apply {
            max = 100
            progress = (ratio.coerceIn(0f, 1f) * 100).roundToInt()
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(ctx, 8))
            val bg = roundedBox(trackColor, dp(ctx, 4))
            val fg = android.graphics.drawable.ClipDrawable(
                roundedBox(color, dp(ctx, 4)),
                Gravity.LEFT,
                android.graphics.drawable.ClipDrawable.HORIZONTAL
            )
            progressDrawable = android.graphics.drawable.LayerDrawable(arrayOf(bg, fg)).apply {
                setId(0, android.R.id.background)
                setId(1, android.R.id.progress)
            }
        }
    }

    /**
     * Loads a drawable image downsampled with RGB_565 so static art consumes minimal memory on 500 MB tablets.
     */
    fun loadLowRamImage(ctx: Context, resId: Int, targetWidthDp: Int, targetHeightDp: Int): ImageView {
        val iv = ImageView(ctx).apply {
            scaleType = ImageView.ScaleType.CENTER_CROP
        }
        val bmp = decodeSampledBitmap(ctx, resId, dp(ctx, targetWidthDp), dp(ctx, targetHeightDp))
        if (bmp != null) {
            iv.setImageBitmap(bmp)
        }
        return iv
    }

    fun decodeSampledBitmap(ctx: Context, resId: Int, reqW: Int, reqH: Int): Bitmap? {
        return try {
            val opts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeResource(ctx.resources, resId, opts)
            var inSample = 1
            val h = opts.outHeight
            val w = opts.outWidth
            if (h > reqH || w > reqW) {
                val halfH = h / 2
                val halfW = w / 2
                while (halfH / inSample >= reqH && halfW / inSample >= reqW) {
                    inSample *= 2
                }
            }
            val loadOpts = BitmapFactory.Options().apply {
                inSampleSize = inSample
                inPreferredConfig = Bitmap.Config.RGB_565
            }
            BitmapFactory.decodeResource(ctx.resources, resId, loadOpts)
        } catch (_: Throwable) {
            null
        }
    }

    fun colorStateList(color: Int): ColorStateList = ColorStateList.valueOf(color)
}

@Suppress("DEPRECATION")
fun View.setBackgroundDrawableCompat(drawable: Drawable?) {
    if (android.os.Build.VERSION.SDK_INT >= 16) {
        background = drawable
    } else {
        setBackgroundDrawable(drawable)
    }
}
