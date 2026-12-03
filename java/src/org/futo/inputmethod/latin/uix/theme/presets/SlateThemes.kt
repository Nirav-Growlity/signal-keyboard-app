package org.futo.inputmethod.latin.uix.theme.presets

// Slate keyboard themes: "Slate light", "Slate dark" and "Slate auto" (follows the system light/dark
// setting). Keys are slate keycaps with a flat 2.5dp darker lip, the Enter key is coral with an ink
// glyph, and the tool row is Gboard-style. Kept in its own file so upstream rebases stay clean.
// "Slate auto" is the default for new installs only (the value used while the theme setting is unset);
// nothing here writes the theme setting.

import android.content.Context
import android.content.res.Configuration
import android.graphics.drawable.Drawable
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.LayerDrawable
import android.util.TypedValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import org.futo.inputmethod.latin.R
import org.futo.inputmethod.latin.uix.ExtraColors
import org.futo.inputmethod.latin.uix.KeyboardColorScheme
import org.futo.inputmethod.latin.uix.VisualStyleDescriptor
import org.futo.inputmethod.latin.uix.theme.AdvancedThemeOptions
import org.futo.inputmethod.latin.uix.theme.Slate
import org.futo.inputmethod.latin.uix.theme.SlateDarkScheme
import org.futo.inputmethod.latin.uix.theme.SlateLightScheme
import org.futo.inputmethod.latin.uix.theme.ThemeOption
import org.futo.inputmethod.v2keyboard.KeyVisualStyle

private const val SLATE_KEY_ROUNDNESS = 0.9f // FUTO's 9dp corners * 0.9 = ~8dp
private val SLATE_KEY_LIP = 2.5.dp

private fun slateOptions(lip: Color, actionLip: Color) = AdvancedThemeOptions(
    keyRoundness = SLATE_KEY_ROUNDNESS,
    actionKeyCornerRadius = 9.dp * SLATE_KEY_ROUNDNESS,
    textSizeMultiplier = 0.94f,
    gboardActionBar = true,
    hideNumberHints = true,
    gboardSettings = true,
    keyLip = SLATE_KEY_LIP,
    keyLipColor = lip,
    actionKeyLipColor = actionLip,
)

// Dark keyboard (mockup): page #151B24, keys #2B3543 with a #0B0F15 lip, function keys #3A4554.
private fun slateDarkKeyboard(): KeyboardColorScheme {
    val base = SlateDarkScheme.copy(
        primary = Slate.Coral,
        onPrimary = Slate.Ink,
        secondaryContainer = Slate.NightFunction,
        onSecondaryContainer = Slate.NightText,
        surface = Slate.NightPage,
        background = Slate.NightPage,
        outline = Color(0xFF6B7A90),
    )
    val extra = ExtraColors(
        keyboardSurface = Slate.NightPage,
        keyboardSurfaceDim = Color(0xFF11161E),
        keyboardContainer = Slate.NightRaised,
        keyboardContainerVariant = Slate.NightFunction,
        onKeyboardContainer = Slate.NightText,
        keyboardPress = Color(0xFF465366),
        keyboardBackgroundGradient = null,
        primaryTransparent = Slate.Coral.copy(alpha = 0.3f),
        onSurfaceTransparent = Slate.NightText.copy(alpha = 0.1f),
        keyboardContainerPressed = Slate.NightText.copy(alpha = 0.14f),
        onKeyboardContainerPressed = Color.Transparent,
        hintColor = Slate.NightSub,
        advancedThemeOptions = slateOptions(lip = Color(0xFF0B0F15), actionLip = Slate.CoralDeep)
    )
    return KeyboardColorScheme(base, extra)
}

// Light keyboard: a slightly deeper mist page so Paper keys with a slate lip stand out.
private fun slateLightKeyboard(): KeyboardColorScheme {
    val base = SlateLightScheme.copy(
        primary = Slate.Coral,
        onPrimary = Slate.Ink,
        secondaryContainer = Color(0xFFCED7E2),
        onSecondaryContainer = Slate.Ink,
        surface = Color(0xFFE1E7EE),
        background = Color(0xFFE1E7EE),
    )
    val extra = ExtraColors(
        keyboardSurface = Color(0xFFE1E7EE),
        keyboardSurfaceDim = Color(0xFFD8DFE8),
        keyboardContainer = Slate.Paper,
        keyboardContainerVariant = Color(0xFFCED7E2),
        onKeyboardContainer = Slate.Ink,
        keyboardPress = Color.White,
        keyboardBackgroundGradient = null,
        primaryTransparent = Slate.Coral.copy(alpha = 0.3f),
        onSurfaceTransparent = Slate.Ink.copy(alpha = 0.1f),
        keyboardContainerPressed = Slate.Ink.copy(alpha = 0.10f),
        onKeyboardContainerPressed = Color.Transparent,
        hintColor = Slate.SlateText,
        advancedThemeOptions = slateOptions(lip = Color(0xFFB7C3D1), actionLip = Slate.CoralDeep)
    )
    return KeyboardColorScheme(base, extra)
}

private fun Context.slateSystemLight(): Boolean =
    (resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) != Configuration.UI_MODE_NIGHT_YES

val SlateLightTheme = ThemeOption(
    dynamic = false,
    key = "SlateLight",
    name = R.string.slate_theme_light,
    available = { true },
    obtainColors = { slateLightKeyboard() }
)

val SlateDarkTheme = ThemeOption(
    dynamic = false,
    key = "SlateDark",
    name = R.string.slate_theme_dark,
    available = { true },
    obtainColors = { slateDarkKeyboard() }
)

val SlateAutoTheme = ThemeOption(
    // dynamic = true makes the keyboard re-read colors when the system switches light/dark
    dynamic = true,
    key = "SlateAuto",
    name = R.string.slate_theme_auto,
    available = { true },
    obtainColors = { if (it.slateSystemLight()) slateLightKeyboard() else slateDarkKeyboard() }
)

// ---------------------------------------------------------------------------------------------
// Keycap lips for key backgrounds (hooked into BasicThemeProvider with one line)

private fun lipped(d: Drawable?, lipColor: Int, lipPx: Int): Drawable? {
    val cap = d as? GradientDrawable ?: return d
    val lip = (cap.constantState?.newDrawable()?.mutate() as? GradientDrawable) ?: return d
    lip.setColor(lipColor)
    return LayerDrawable(arrayOf(lip, cap)).apply {
        setLayerInset(0, 0, lipPx, 0, 0)
        setLayerInset(1, 0, 0, 0, lipPx)
    }
}

/**
 * Adds a flat lip under every key background when the theme asks for one ([AdvancedThemeOptions.keyLip])
 * and keys have backgrounds (the "Key borders" setting is on). Enter gets the action lip color.
 */
fun slateKeyLips(
    context: Context,
    advanced: AdvancedThemeOptions,
    keyBorders: Boolean,
    styles: Map<KeyVisualStyle, VisualStyleDescriptor>
): Map<KeyVisualStyle, VisualStyleDescriptor> {
    val lipDp: Dp = advanced.keyLip ?: return styles
    if (!keyBorders) return styles
    val lipPx = TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, lipDp.value, context.resources.displayMetrics).toInt().coerceAtLeast(1)
    val keyLip = (advanced.keyLipColor ?: Color.Black.copy(alpha = 0.3f)).toArgb()
    val actionLip = (advanced.actionKeyLipColor ?: advanced.keyLipColor ?: Color.Black.copy(alpha = 0.3f)).toArgb()
    return styles.mapValues { (style, d) ->
        when (style) {
            KeyVisualStyle.NoBackground, KeyVisualStyle.MoreKey -> d
            else -> {
                val color = if (style == KeyVisualStyle.Action) actionLip else keyLip
                d.copy(
                    backgroundDrawable = lipped(d.backgroundDrawable, color, lipPx),
                    backgroundDrawablePressed = lipped(d.backgroundDrawablePressed, color, lipPx),
                )
            }
        }
    }
}
