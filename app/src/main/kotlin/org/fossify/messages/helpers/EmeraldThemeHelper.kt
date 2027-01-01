package org.fossify.messages.helpers

import android.content.Context
import android.content.res.ColorStateList
import android.content.res.Configuration
import android.graphics.Color
import android.graphics.drawable.Drawable
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.RippleDrawable
import androidx.core.graphics.ColorUtils
import org.fossify.commons.extensions.getTextSize
import org.fossify.messages.extensions.config

object EmeraldThemeHelper {
    const val THEME_AUTO = 0
    const val THEME_AMOLED = 1
    const val THEME_LIQUID_GLASS = 2
    const val THEME_FROSTED_GLASS = 3

    const val DELIVERY_CHECKS = 0
    const val DELIVERY_DOTS = 1
    const val DELIVERY_CIRCLES = 2
    const val DELIVERY_ARROW_CHECK = 3
    const val DELIVERY_TEXT = 4

    const val FONT_SIZE_SYSTEM = -1

    @Volatile
    private var cachedSystemSizeKey: String? = null
    @Volatile
    private var cachedSystemSizePx: Float = 0f

    fun getEffectiveTextSize(context: Context): Float {
        if (context.config.fontSize != FONT_SIZE_SYSTEM) {
            return context.getTextSize()
        }
        val metrics = context.resources.displayMetrics
        val key = "${metrics.density}:${context.resources.configuration.fontScale}"
        if (key == cachedSystemSizeKey && cachedSystemSizePx > 0f) {
            return cachedSystemSizePx
        }
        val ta = context.obtainStyledAttributes(
            android.R.style.TextAppearance_DeviceDefault,
            intArrayOf(android.R.attr.textSize)
        )
        val size = ta.getDimension(
            0,
            android.util.TypedValue.applyDimension(
                android.util.TypedValue.COMPLEX_UNIT_SP,
                16f,
                metrics
            )
        )
        ta.recycle()
        cachedSystemSizeKey = key
        cachedSystemSizePx = size
        return size
    }

    const val FONT_SYSTEM = 0
    const val FONT_HELVETICA = 1
    const val FONT_SERIF = 2
    const val FONT_MONO = 3
    const val FONT_CUSTOM = 4

    @Volatile
    private var cachedFontType: Int = -1
    @Volatile
    private var cachedTypeface: android.graphics.Typeface? = null

    fun clearFontCache() {
        cachedFontType = -1
        cachedTypeface = null
    }

    fun getFontTypeface(context: Context): android.graphics.Typeface {
        val type = context.config.appFontType
        if (type == cachedFontType && cachedTypeface != null) {
            return cachedTypeface!!
        }
        val tf = when (type) {
            FONT_HELVETICA -> runCatching {
                android.graphics.Typeface.createFromAsset(context.assets, "fonts/sans.ttf")
            }.getOrDefault(android.graphics.Typeface.SANS_SERIF)
            FONT_SERIF -> runCatching {
                android.graphics.Typeface.createFromAsset(context.assets, "fonts/serif.ttf")
            }.getOrDefault(android.graphics.Typeface.SERIF)
            FONT_MONO -> android.graphics.Typeface.MONOSPACE
            FONT_CUSTOM -> {
                val customFile = java.io.File(context.filesDir, "custom_font.ttf")
                if (customFile.exists()) {
                    runCatching { android.graphics.Typeface.createFromFile(customFile) }.getOrDefault(android.graphics.Typeface.DEFAULT)
                } else {
                    android.graphics.Typeface.DEFAULT
                }
            }
            else -> android.graphics.Typeface.DEFAULT
        }
        cachedFontType = type
        cachedTypeface = tf
        return tf
    }

    fun applyFontAndSize(context: Context, root: android.view.View) {
        val tf = getFontTypeface(context)
        val basePx = getEffectiveTextSize(context)
        val mediumPx = context.resources.getDimension(org.fossify.commons.R.dimen.normal_text_size)
        val scale = if (mediumPx > 0f) basePx / mediumPx else 1f
        applyFontAndSizeRec(root, tf, scale)
    }

    private fun applyFontAndSizeRec(view: android.view.View, tf: android.graphics.Typeface, scale: Float) {
        if (view is android.widget.TextView) {
            val origPx = (view.getTag(org.fossify.messages.R.id.settings_font_label) as? Float)
                ?: view.textSize.also { view.setTag(org.fossify.messages.R.id.settings_font_label, it) }
            val style = view.typeface?.style ?: android.graphics.Typeface.NORMAL
            view.setTypeface(tf, style)
            view.setTextSize(android.util.TypedValue.COMPLEX_UNIT_PX, origPx * scale)
        }
        if (view is android.view.ViewGroup) {
            for (i in 0 until view.childCount) {
                applyFontAndSizeRec(view.getChildAt(i), tf, scale)
            }
        }
    }

    const val EMERALD = 0xFF10B981.toInt()
    const val EMERALD_BRIGHT = 0xFF34D399.toInt()

    fun isSystemDark(context: Context): Boolean =
        (context.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) ==
            Configuration.UI_MODE_NIGHT_YES

    fun isDarkEffective(context: Context): Boolean = when (context.config.appThemeMode) {
        THEME_AMOLED, THEME_LIQUID_GLASS, THEME_FROSTED_GLASS -> true
        else -> isSystemDark(context)
    }

    fun applyBaseColors(context: Context) {
        val cfg = context.config
        val dark = isDarkEffective(context)
        val mode = cfg.appThemeMode
        cfg.disableSystemTheme()
        cfg.primaryColor = EMERALD
        cfg.accentColor = EMERALD
        cfg.backgroundColor = when (mode) {
            THEME_AMOLED -> Color.BLACK
            THEME_LIQUID_GLASS -> 0xFF0A0D10.toInt()
            THEME_FROSTED_GLASS -> 0xFF0B0E11.toInt()
            else -> if (dark) 0xFF0D1210.toInt() else 0xFFFBFAF7.toInt()
        }
        cfg.textColor = when {
            mode == THEME_LIQUID_GLASS || mode == THEME_FROSTED_GLASS -> 0xFFF3F4F6.toInt()
            dark -> 0xFFECFDF5.toInt()
            else -> 0xFF1D1D1B.toInt()
        }
    }

    fun glassAlpha(context: Context): Int =
        ((context.config.glassOpacity.coerceIn(10, 95) * 255f) / 100f).toInt()

    private val rippleColor: ColorStateList by lazy {
        ColorStateList.valueOf(ColorUtils.setAlphaComponent(EMERALD, 0x33))
    }

    fun cardDrawable(context: Context, cornerDp: Float = 16f, selected: Boolean = false): Drawable {
        val mode = context.config.appThemeMode
        val alpha = glassAlpha(context)
        val dark = isSystemDark(context)
        val d = context.resources.displayMetrics.density
        val fill = when (mode) {
            THEME_LIQUID_GLASS -> ColorUtils.setAlphaComponent(0xFF222830.toInt(), alpha)
            THEME_FROSTED_GLASS -> ColorUtils.setAlphaComponent(0xFF282E36.toInt(), alpha)
            THEME_AMOLED -> 0xFF0A0A0A.toInt()
            else -> if (dark) 0xFF141D19.toInt() else Color.WHITE
        }
        val stroke = when {
            selected -> EMERALD_BRIGHT
            mode == THEME_LIQUID_GLASS -> ColorUtils.setAlphaComponent(0xFFFFFFFF.toInt(), (alpha * 0.45f).toInt().coerceIn(45, 110))
            mode == THEME_FROSTED_GLASS -> ColorUtils.setAlphaComponent(0xFFFFFFFF.toInt(), (alpha * 0.30f).toInt().coerceIn(28, 85))
            mode == THEME_AMOLED -> 0xFF1E2924.toInt()
            else -> if (dark) 0xFF1F2C26.toInt() else 0xFFDCD8CC.toInt()
        }
        val shape = GradientDrawable().apply {
            cornerRadius = cornerDp * d
            setColor(fill)
            setStroke((d * if (selected || mode == THEME_LIQUID_GLASS) 1.2f else 1f).toInt().coerceAtLeast(1), stroke)
        }
        return RippleDrawable(rippleColor, shape, null)
    }

    fun bubbleDrawable(context: Context, sent: Boolean): Drawable {
        val mode = context.config.appThemeMode
        val alpha = glassAlpha(context)
        val dark = isSystemDark(context)
        val d = context.resources.displayMetrics.density
        val fill = when (mode) {
            THEME_LIQUID_GLASS -> if (sent) {
                ColorUtils.setAlphaComponent(0xFF283542.toInt(), alpha)
            } else {
                ColorUtils.setAlphaComponent(0xFF1A1F25.toInt(), alpha)
            }
            THEME_FROSTED_GLASS -> if (sent) {
                ColorUtils.setAlphaComponent(0xFF2F3A45.toInt(), alpha)
            } else {
                ColorUtils.setAlphaComponent(0xFF22272E.toInt(), alpha)
            }
            THEME_AMOLED -> if (sent) 0xFF0D2E22.toInt() else 0xFF111413.toInt()
            else -> if (dark) {
                if (sent) 0xFF0D3B2B.toInt() else 0xFF141D19.toInt()
            } else {
                if (sent) EMERALD else 0xFFF2EFE7.toInt()
            }
        }
        val stroke = when (mode) {
            THEME_LIQUID_GLASS -> ColorUtils.setAlphaComponent(0xFFFFFFFF.toInt(), (alpha * if (sent) 0.48f else 0.35f).toInt().coerceIn(40, 110))
            THEME_FROSTED_GLASS -> ColorUtils.setAlphaComponent(0xFFFFFFFF.toInt(), (alpha * 0.28f).toInt().coerceIn(26, 80))
            THEME_AMOLED -> if (sent) 0xFF1F4D3C.toInt() else 0xFF1F2824.toInt()
            else -> if (dark) 0xFF1F2C26.toInt() else if (sent) EMERALD else 0xFFDCD8CC.toInt()
        }
        return GradientDrawable().apply {
            cornerRadius = 16f * d
            setColor(fill)
            setStroke((d * if (mode == THEME_LIQUID_GLASS) 1.2f else 1f).toInt().coerceAtLeast(1), stroke)
        }
    }

    fun windowBg(context: Context): Int {
        val mode = context.config.appThemeMode
        val dark = isDarkEffective(context)
        return when (mode) {
            THEME_AMOLED -> Color.BLACK
            THEME_LIQUID_GLASS -> 0xFF0A0D10.toInt()
            THEME_FROSTED_GLASS -> 0xFF0B0E11.toInt()
            else -> if (dark) 0xFF0D1210.toInt() else 0xFFFBFAF7.toInt()
        }
    }

    fun applyWindowTheme(activity: android.app.Activity) {
        val bg = windowBg(activity)
        val dark = isDarkEffective(activity)
        val fg = if (dark) 0xFFECFDF5.toInt() else 0xFF1D1D1B.toInt()
        activity.window.decorView.setBackgroundColor(bg)
        activity.window.statusBarColor = bg
        activity.window.navigationBarColor = bg
        androidx.core.view.WindowCompat.getInsetsController(activity.window, activity.window.decorView).apply {
            isAppearanceLightStatusBars = !dark
            isAppearanceLightNavigationBars = !dark
        }
        flattenAppBars(activity.window.decorView, bg, fg)
        activity.window.decorView.post { flattenAppBars(activity.window.decorView, bg, fg) }
    }

    fun flattenAppBars(root: android.view.View, bg: Int, fg: Int) {
        if (root is com.google.android.material.appbar.AppBarLayout) {
            root.setBackgroundColor(bg)
            root.elevation = 0f
            root.stateListAnimator = null
            root.addOnLayoutChangeListener { v, _, _, _, _, _, _, _, _ ->
                v.setBackgroundColor(bg)
            }
        } else if (root is androidx.appcompat.widget.Toolbar) {
            root.setBackgroundColor(bg)
            root.setTitleTextColor(fg)
            root.setSubtitleTextColor(androidx.core.graphics.ColorUtils.setAlphaComponent(fg, 0xB0))
            root.navigationIcon?.setTint(fg)
            root.overflowIcon?.setTint(fg)
        }
        if (root is android.view.ViewGroup) {
            for (i in 0 until root.childCount) {
                flattenAppBars(root.getChildAt(i), bg, fg)
            }
        }
    }

    fun bubbleTextColor(context: Context, sent: Boolean): Int {
        val mode = context.config.appThemeMode
        return when {
            mode == THEME_LIQUID_GLASS || mode == THEME_FROSTED_GLASS -> 0xFFF3F4F6.toInt()
            mode == THEME_AUTO && !isSystemDark(context) -> if (sent) Color.WHITE else 0xFF1D1D1B.toInt()
            else -> 0xFFECFDF5.toInt()
        }
    }
}
