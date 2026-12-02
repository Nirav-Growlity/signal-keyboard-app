package org.futo.inputmethod.latin.uix.settings

// Slate (signal flavor) design system for the settings app: Android 16 / Material 3 Expressive look.
// Pinned top bar with a round back button and a large title that collapses into it, segmented card
// lists, tonal icon badges, switches with a check icon, slider cards, tonal tips, Slate Sans type
// and shared-axis navigation motion. Upstream files only get one-line hooks into this file, so
// rebases on FUTO stay clean. Active in the signal flavor (or with a theme that sets
// AdvancedThemeOptions.gboardSettings) and only inside the settings navigator, so keyboard panels
// keep their look.

import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.FastOutLinearInEasing
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Shapes
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.Typography
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.layoutId
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavHostController
import org.futo.inputmethod.latin.BuildConfig
import org.futo.inputmethod.latin.R
import org.futo.inputmethod.latin.uix.LocalKeyboardScheme
import kotlin.math.pow

// ---------------------------------------------------------------------------------------------
// When the style is active

/** Modern settings style: always on in the signal flavor; other flavors only with a theme that asks for it. */
@Composable
fun usesGboardSettings(): Boolean =
    BuildConfig.FLAVOR == "signal" ||
            LocalKeyboardScheme.current.extended.advancedThemeOptions.gboardSettings

/** True inside the settings navigator (set by SettingsNavigator). Keyboard panels never see it. */
val LocalSlateSettings = staticCompositionLocalOf { false }

/** The Slate settings style applies here: modern style on, and inside the settings screens. */
@Composable
fun slateActive(): Boolean = LocalSlateSettings.current && usesGboardSettings()

// ---------------------------------------------------------------------------------------------
// Theme: page color, typography (Slate Sans), shapes

/** Settings page background: tinted light grey in light mode (white cards stand out on it). */
fun slatePageBackground(scheme: ColorScheme): Color =
    if (scheme.background.luminance() > 0.5f) scheme.surfaceContainer else scheme.surface

/** Card color for grouped rows: one step above the page background in both light and dark. */
@Composable
fun signalCardColor(): Color {
    val scheme = MaterialTheme.colorScheme
    return if (scheme.background.luminance() > 0.5f) scheme.surfaceContainerLowest else scheme.surfaceContainerHigh
}

/** Top bar color once content scrolls under it. */
@Composable
private fun slateScrolledBarColor(): Color {
    val scheme = MaterialTheme.colorScheme
    return if (scheme.background.luminance() > 0.5f) scheme.surfaceContainerHigh else scheme.surfaceContainer
}

val SlateShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(28.dp),
)

private fun slateTypography(family: FontFamily): Typography {
    val b = Typography()
    fun TextStyle.f() = copy(fontFamily = family)
    return Typography(
        displayLarge = b.displayLarge.f(),
        displayMedium = b.displayMedium.f(),
        displaySmall = b.displaySmall.f(),
        headlineLarge = b.headlineLarge.f(),
        headlineMedium = b.headlineMedium.f(),
        headlineSmall = b.headlineSmall.f(),
        titleLarge = b.titleLarge.f(),
        titleMedium = b.titleMedium.f(),
        titleSmall = b.titleSmall.f(),
        bodyLarge = b.bodyLarge.f(),
        bodyMedium = b.bodyMedium.f(),
        bodySmall = b.bodySmall.f(),
        labelLarge = b.labelLarge.f(),
        labelMedium = b.labelMedium.f(),
        labelSmall = b.labelSmall.f(),
    )
}

/**
 * Slate Sans: Google Sans Flex (SIL Open Font License 1.1) cut down to Latin and the weight axis,
 * bundled only in the signal flavor (java/signal/res/font/slate_sans.ttf). Looked up by name so the
 * other flavors still compile; they get the system sans-serif. Characters it lacks fall back to
 * the system fonts. Settings UI only: the keyboard's key labels never use it.
 */
@Composable
private fun rememberSlateFontFamily(): FontFamily {
    val context = LocalContext.current
    return remember {
        @Suppress("DiscouragedApi")
        val id = context.resources.getIdentifier("slate_sans", "font", context.packageName)
        if (id == 0) FontFamily.SansSerif else FontFamily(
            Font(id, FontWeight.Light),
            Font(id, FontWeight.Normal),
            Font(id, FontWeight.Medium),
            Font(id, FontWeight.SemiBold),
            Font(id, FontWeight.Bold),
        )
    }
}

/**
 * Settings-only Material theme layer (hooked into UixThemeAuto): page background, Slate Sans
 * typography and rounder shapes. Colors stay the theme's own (Material You by default).
 */
@Composable
fun SlateSettingsTheme(content: @Composable () -> Unit) {
    if (!usesGboardSettings()) return content()
    val scheme = MaterialTheme.colorScheme
    val family = rememberSlateFontFamily()
    val typography = remember(family) { slateTypography(family) }
    MaterialTheme(
        colorScheme = scheme.copy(background = slatePageBackground(scheme)),
        typography = typography,
        shapes = SlateShapes,
        content = content
    )
}

@Composable private fun slateRowTitle() = MaterialTheme.typography.titleMedium.copy(fontSize = 18.sp, lineHeight = 24.sp, fontWeight = FontWeight.Normal)
@Composable private fun slateRowSubtitle() = MaterialTheme.typography.bodyMedium.copy(fontSize = 14.sp, lineHeight = 20.sp)

// ---------------------------------------------------------------------------------------------
// Navigation motion: Material shared axis X (slide 30dp + fade, 300ms, emphasized easing)

private val EmphasizedEasing = CubicBezierEasing(0.2f, 0f, 0f, 1f)
private const val SlateNavDuration = 300

fun slateEnter(shiftPx: Int, forward: Boolean): EnterTransition =
    slideInHorizontally(tween(SlateNavDuration, easing = EmphasizedEasing)) { if (forward) shiftPx else -shiftPx } +
            fadeIn(tween(210, delayMillis = 90, easing = LinearOutSlowInEasing))

fun slateExit(shiftPx: Int, forward: Boolean): ExitTransition =
    slideOutHorizontally(tween(SlateNavDuration, easing = EmphasizedEasing)) { if (forward) -shiftPx else shiftPx } +
            fadeOut(tween(90, easing = FastOutLinearInEasing))

// ---------------------------------------------------------------------------------------------
// Segmented cards

/** Where a row sits in its card group. Detached: not laid out by a Slate list, so no card. */
internal enum class CardPos { Detached, Single, First, Middle, Last }

@Stable
internal class SettingCardSlot {
    var pos by mutableStateOf(CardPos.Detached)
}

internal enum class SlateCardMode { None, Auto, InGroup }

/** Auto: rows draw their own card (and join neighbours). InGroup: already inside a card. */
internal val LocalSlateCardMode = compositionLocalOf { SlateCardMode.None }

private val OuterRadius = 24.dp
private val InnerRadius = 6.dp
private val CardGap = 2.dp
private val CardMargin = 16.dp

private val ShapeSingle = RoundedCornerShape(OuterRadius)
private val ShapeFirst = RoundedCornerShape(OuterRadius, OuterRadius, InnerRadius, InnerRadius)
private val ShapeMiddle = RoundedCornerShape(InnerRadius)
private val ShapeLast = RoundedCornerShape(InnerRadius, InnerRadius, OuterRadius, OuterRadius)

private fun cardShape(first: Boolean, last: Boolean): Shape = when {
    first && last -> ShapeSingle
    first -> ShapeFirst
    last -> ShapeLast
    else -> ShapeMiddle
}

private fun CardPos.toShape(): Shape = when (this) {
    CardPos.Detached -> RectangleShape
    CardPos.Single -> ShapeSingle
    CardPos.First -> ShapeFirst
    CardPos.Middle -> ShapeMiddle
    CardPos.Last -> ShapeLast
}

/**
 * Lets a row draw itself as a card when it sits directly in a Slate list: the list tells it whether
 * it starts, continues or ends a run of cards, so consecutive rows form one segmented group.
 */
@Composable
internal fun Modifier.slateSelfCard(): Modifier {
    if (LocalSlateCardMode.current != SlateCardMode.Auto) return this
    val slot = remember { SettingCardSlot() }
    val color = signalCardColor()
    return this
        .layoutId(slot)
        .graphicsLayer {
            val p = slot.pos
            shape = p.toShape()
            clip = p != CardPos.Detached
        }
        .drawBehind { if (slot.pos != CardPos.Detached) drawRect(color) }
}

/**
 * Column for Slate lists. Children that are cards ([slateSelfCard]) get a 16dp side margin and
 * 2dp gaps, and runs of them are joined into one segmented group (large outer, small inner corners).
 */
@Composable
private fun SlateSegmentedColumn(
    modifier: Modifier,
    spacing: Dp,
    horizontalAlignment: Alignment.Horizontal,
    content: @Composable () -> Unit
) {
    Layout(content = content, modifier = modifier) { measurables, constraints ->
        val margin = CardMargin.roundToPx()
        val cardGap = CardGap.roundToPx()
        val gap = spacing.roundToPx()
        val slots = measurables.map { it.layoutId as? SettingCardSlot }

        val loose = constraints.copy(minWidth = 0, minHeight = 0)
        val cardConstraints = if (constraints.hasBoundedWidth) {
            loose.copy(maxWidth = (constraints.maxWidth - 2 * margin).coerceAtLeast(0))
        } else loose

        val placeables = measurables.mapIndexed { i, m ->
            m.measure(if (slots[i] != null) cardConstraints else loose)
        }

        slots.forEachIndexed { i, slot ->
            if (slot != null) {
                val prev = i > 0 && slots[i - 1] != null
                val next = i < slots.lastIndex && slots[i + 1] != null
                slot.pos = when {
                    prev && next -> CardPos.Middle
                    prev -> CardPos.Last
                    next -> CardPos.First
                    else -> CardPos.Single
                }
            }
        }

        val ys = IntArray(placeables.size)
        var y = 0
        placeables.forEachIndexed { i, p ->
            if (i > 0) y += if (slots[i - 1] != null && slots[i] != null) cardGap else gap
            ys[i] = y
            y += p.height
        }

        val contentWidth = placeables.mapIndexed { i, p -> p.width + if (slots[i] != null) 2 * margin else 0 }.maxOrNull() ?: 0
        val width = if (constraints.hasBoundedWidth) constraints.maxWidth else maxOf(contentWidth, constraints.minWidth)
        val height = y.coerceAtLeast(constraints.minHeight).let {
            if (constraints.hasBoundedHeight) it.coerceAtMost(constraints.maxHeight) else it
        }

        layout(width, height) {
            placeables.forEachIndexed { i, p ->
                val x = if (slots[i] != null) margin else horizontalAlignment.align(p.width, width, layoutDirection)
                p.placeRelative(x, ys[i])
            }
        }
    }
}

// ---------------------------------------------------------------------------------------------
// Header: pinned bar (back button, collapsed title, actions) + large title that scrolls into it

private val SlateBarHeight = 64.dp

@Stable
class SlateHeaderState {
    internal var owner by mutableStateOf<Any?>(null) // state, so a page header that was waiting takes over when the old one leaves
    var active by mutableStateOf(false)
    var title by mutableStateOf("")
    var showBack by mutableStateOf(false)
    var actions by mutableStateOf<(@Composable RowScope.() -> Unit)?>(null)
    var collapsed by mutableStateOf(false)
    var barBottom by mutableFloatStateOf(0f)
    var navController: NavHostController? = null
}

val LocalSlateHeader = compositionLocalOf<SlateHeaderState?> { null }

@Composable
fun SlateBackButton(navController: NavHostController?) {
    IconButton(
        onClick = { navController?.navigateUp() },
        colors = IconButtonDefaults.iconButtonColors(
            containerColor = signalCardColor(),
            contentColor = MaterialTheme.colorScheme.onSurface
        )
    ) {
        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Navigate back")
    }
}

/** Round tonal icon button for the top bar (e.g. search on the home screen). */
@Composable
fun SlateHeaderIconButton(painter: Painter, contentDescription: String, onClick: () -> Unit) {
    IconButton(
        onClick = onClick,
        colors = IconButtonDefaults.iconButtonColors(
            containerColor = signalCardColor(),
            contentColor = MaterialTheme.colorScheme.onSurface
        )
    ) {
        Icon(painter, contentDescription = contentDescription)
    }
}

@Composable
private fun SlateBarRow(
    title: String,
    titleAlpha: Float,
    showBack: Boolean,
    navController: NavHostController?,
    actions: (@Composable RowScope.() -> Unit)?,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier.fillMaxWidth().height(SlateBarHeight).padding(horizontal = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (showBack) {
            SlateBackButton(navController)
            Spacer(Modifier.width(8.dp))
        } else {
            Spacer(Modifier.width(16.dp))
        }
        Text(
            title,
            style = MaterialTheme.typography.titleLarge,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f).graphicsLayer { alpha = titleAlpha }
        )
        if (actions != null) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                actions()
            }
            Spacer(Modifier.width(8.dp))
        }
    }
}

/** The pinned bar drawn over the top of a Slate list. Shows the collapsed title once the large one has scrolled under it. */
@Composable
private fun SlateTopBar(header: SlateHeaderState) {
    if (!header.active) return
    val collapsed = header.collapsed
    val titleAlpha by animateFloatAsState(if (collapsed) 1f else 0f, tween(200), label = "slateTitleAlpha")
    val barColor by animateColorAsState(
        if (collapsed) slateScrolledBarColor() else MaterialTheme.colorScheme.background,
        tween(200), label = "slateBarColor"
    )
    SlateBarRow(
        title = header.title,
        titleAlpha = titleAlpha,
        showBack = header.showBack,
        navController = header.navController,
        actions = header.actions,
        modifier = Modifier
            .background(barColor)
            .onGloballyPositioned { header.barBottom = it.positionInWindow().y + it.size.height }
    )
}

/**
 * Page header: large title (displaySmall) under a pinned bar with a round back button. Inside a
 * Slate list the bar stays pinned and the title collapses into it on scroll; elsewhere both are
 * drawn inline.
 */
@Composable
fun SlatePageHeader(
    title: String,
    showBack: Boolean,
    navController: NavHostController?,
    actions: (@Composable RowScope.() -> Unit)? = null,
) {
    val header = LocalSlateHeader.current
    val token = remember { Any() }
    val hosted = header != null && (header.owner == null || header.owner === token)
    if (hosted) {
        header!!.owner = token
        header.active = true
        header.title = title
        header.showBack = showBack
        header.navController = navController
        header.actions = actions
        DisposableEffect(header) {
            onDispose {
                if (header.owner === token) {
                    header.owner = null
                    header.active = false
                    header.actions = null
                }
            }
        }
    }

    val probe = if (hosted) Modifier.onGloballyPositioned {
        val bottom = it.positionInWindow().y + it.size.height
        header!!.collapsed = bottom < header.barBottom + 1f
    } else Modifier

    Column(Modifier.fillMaxWidth()) {
        if (hosted) {
            Spacer(Modifier.height(SlateBarHeight))
        } else {
            SlateBarRow(title = "", titleAlpha = 0f, showBack = showBack, navController = navController, actions = actions)
        }
        if (title.isNotBlank()) {
            Text(
                title,
                style = MaterialTheme.typography.displaySmall,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = probe.padding(start = 24.dp, end = 24.dp, top = 8.dp, bottom = 20.dp)
            )
        } else {
            Spacer(probe.height(8.dp))
        }
    }
}

/** Section header between card groups: small primary-colored label, like Android settings categories. */
@Composable
fun SlateSectionHeader(title: String) {
    if (title.isBlank()) return
    val inCard = LocalSlateCardMode.current == SlateCardMode.InGroup
    Text(
        title,
        style = MaterialTheme.typography.titleSmall,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.fillMaxWidth().padding(
            start = if (inCard) 20.dp else 32.dp,
            end = 24.dp,
            top = if (inCard) 16.dp else 24.dp,
            bottom = if (inCard) 4.dp else 8.dp
        )
    )
}

/** Legacy large-title bar, still used outside the settings screens (e.g. keyboard panels). */
@Composable
fun SignalScreenTitle(title: String, showBack: Boolean, navController: NavHostController?) {
    Column(Modifier.fillMaxWidth()) {
        if (showBack) {
            Box(Modifier.padding(start = 8.dp, top = 8.dp)) { SlateBackButton(navController) }
        } else {
            Spacer(Modifier.height(24.dp))
        }
        Text(
            title,
            style = SignalLargeTitle,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.padding(start = 24.dp, end = 24.dp, top = 16.dp, bottom = 20.dp)
        )
    }
}

/** Material 3 large top app bar title: 32sp regular (legacy, non-settings use). */
val SignalLargeTitle = TextStyle(
    fontFamily = FontFamily.SansSerif,
    fontWeight = FontWeight.Normal,
    fontSize = 32.sp,
    lineHeight = 40.sp,
)

// ---------------------------------------------------------------------------------------------
// Lists

/** Slate version of ScrollableList: segmented card column under a pinned, collapsing top bar. */
@Composable
internal fun SlateScrollableList(
    modifier: Modifier,
    spacing: Dp,
    horizontalAlignment: Alignment.Horizontal,
    content: @Composable () -> Unit
) {
    val scrollState = rememberScrollState()
    val header = remember { SlateHeaderState() }
    Box(modifier.fillMaxSize()) {
        CompositionLocalProvider(
            LocalSlateHeader provides header,
            LocalSlateCardMode provides SlateCardMode.Auto
        ) {
            SlateSegmentedColumn(
                Modifier.fillMaxSize().verticalScroll(scrollState),
                spacing,
                horizontalAlignment,
                content
            )
        }
        CompositionLocalProvider(LocalSlateHeader provides null) {
            SlateTopBar(header)
        }
    }
}

/**
 * Renders a menu as a segmented list, like Android 16 settings: each run of rows becomes a group
 * of cards with 2dp gaps, large outer corners and small inner corners. Decoration-only entries
 * (titles, tips) are drawn between groups, outside the cards.
 */
@Composable
fun UserSettingsMenu.renderGrouped() {
    val visible = settings.filter { it.visibilityCheck?.invoke() != false }

    val groups = mutableListOf<MutableList<UserSetting>>()
    visible.forEach { setting ->
        val isRow = setting.name != 0
        val last = groups.lastOrNull()
        if (isRow && last != null && last.first().name != 0) last.add(setting)
        else groups.add(mutableListOf(setting))
    }

    val cardColor = signalCardColor()
    groups.forEach { group ->
        if (group.first().name == 0) {
            group.forEach { it.component() }
        } else {
            Column(
                Modifier.fillMaxWidth().padding(horizontal = CardMargin, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(CardGap)
            ) {
                group.forEachIndexed { i, setting ->
                    Column(Modifier.fillMaxWidth().clip(cardShape(i == 0, i == group.lastIndex)).background(cardColor)) {
                        CompositionLocalProvider(LocalSlateCardMode provides SlateCardMode.InGroup) {
                            setting.component()
                        }
                    }
                }
            }
        }
    }
}

/** Gap that splits a run of rows into two card groups (nothing outside the Slate style). */
@Composable
fun SlateGroupGap() {
    if (slateActive()) Spacer(Modifier.height(16.dp))
}

/** Emits its children straight into a Slate list (so rows join one card group); a plain Column elsewhere. */
@Composable
fun SlateFlatColumn(content: @Composable () -> Unit) {
    if (LocalSlateCardMode.current == SlateCardMode.Auto) content() else Column { content() }
}

/** Slate menu rendering: rows straight into a Slate list (auto-grouped), or explicit card groups elsewhere. */
@Composable
internal fun UserSettingsMenu.renderSlate(showBack: Boolean, showTitle: Boolean, navController: NavHostController?) {
    if (showTitle) {
        val title = androidx.compose.ui.res.stringResource(title)
        if (showBack) SlatePageHeader(title, true, navController) else SlateSectionHeader(title)
    }
    if (LocalSlateCardMode.current == SlateCardMode.Auto) {
        settings.forEach { if (it.visibilityCheck?.invoke() != false) it.component() }
    } else {
        renderGrouped()
    }
}

// ---------------------------------------------------------------------------------------------
// Rows

@Composable
fun SlateSwitch(checked: Boolean, onCheckedChange: ((Boolean) -> Unit)?, enabled: Boolean = true) {
    val thumb: (@Composable () -> Unit)? = if (checked) {
        { Icon(Icons.Filled.Check, contentDescription = null, modifier = Modifier.size(SwitchDefaults.IconSize)) }
    } else null
    Switch(checked = checked, onCheckedChange = onCheckedChange, enabled = enabled, thumbContent = thumb)
}

/** Leading icon in a tonal circle; Home styles get primary / secondary / tertiary containers. */
@Composable
fun SlateIconBadge(painter: Painter, style: NavigationItemStyle) {
    val scheme = MaterialTheme.colorScheme
    val (bg, fg) = when (style) {
        NavigationItemStyle.HomePrimary -> scheme.primaryContainer to scheme.onPrimaryContainer
        NavigationItemStyle.HomeSecondary -> scheme.secondaryContainer to scheme.onSecondaryContainer
        NavigationItemStyle.HomeTertiary -> scheme.tertiaryContainer to scheme.onTertiaryContainer
        else -> scheme.surfaceContainerHighest to scheme.onSurfaceVariant
    }
    Box(Modifier.size(40.dp).clip(CircleShape).background(bg), contentAlignment = Alignment.Center) {
        Icon(painter, contentDescription = null, tint = fg, modifier = Modifier.size(22.dp))
    }
}

/** Puts an arbitrary leading icon (e.g. a toggle's) in the same neutral tonal circle as the badges. */
@Composable
fun SlateIconCircle(icon: @Composable () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    Box(Modifier.size(40.dp).clip(CircleShape).background(scheme.surfaceContainerHighest), contentAlignment = Alignment.Center) {
        CompositionLocalProvider(LocalContentColor provides scheme.onSurfaceVariant) { icon() }
    }
}

/** A toggle's leading icon wrapped in [SlateIconCircle] when the Slate style is on; unchanged otherwise. */
@Composable
fun slateWrapIcon(icon: (@Composable () -> Unit)?): (@Composable () -> Unit)? {
    if (icon == null || !slateActive()) return icon
    val wrapped: @Composable () -> Unit = { SlateIconCircle(icon) }
    return wrapped
}

@Composable
internal fun SlateSettingItem(
    title: String,
    modifier: Modifier,
    subtitle: String?,
    onClick: (() -> Unit)?,
    icon: (@Composable () -> Unit)?,
    disabled: Boolean,
    subcontent: (@Composable () -> Unit)?,
    compact: Boolean,
    onSubmenuNavigate: (() -> Unit)?,
    content: @Composable BoxScope.() -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    val local = LocalContentColor.current
    val onColored = local == scheme.onPrimary || local == scheme.onSecondary || local == scheme.onTertiary
    val textColor = if (onColored) local else scheme.onSurface
    val subTextColor = if (onColored) local.copy(alpha = 0.7f) else scheme.onSurfaceVariant

    val mainClick = onSubmenuNavigate ?: onClick
    Row(
        modifier
            .slateSelfCard()
            .fillMaxWidth()
            .heightIn(min = if (compact) 56.dp else 72.dp)
            .let { if (mainClick != null) it.clickable(enabled = !disabled) { mainClick() } else it }
            .height(IntrinsicSize.Min),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Spacer(Modifier.width(20.dp))
        if (icon != null) {
            Box(Modifier.defaultMinSize(minWidth = 40.dp), contentAlignment = Alignment.Center) { icon() }
            Spacer(Modifier.width(16.dp))
        }
        Column(
            Modifier
                .weight(1f)
                .padding(vertical = if (compact) 10.dp else 14.dp)
                .alpha(if (disabled) 0.5f else 1f),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(title, style = slateRowTitle(), color = textColor)
            if (subtitle != null) {
                Text(subtitle, style = slateRowSubtitle(), color = subTextColor)
            } else if (subcontent != null) {
                subcontent()
            }
        }
        if (onSubmenuNavigate != null) {
            Spacer(Modifier.width(12.dp))
            VerticalDivider(Modifier.height(32.dp), color = scheme.outlineVariant)
            Row(
                Modifier
                    .fillMaxHeight()
                    .let { if (onClick != null) it.clickable(enabled = !disabled) { onClick() } else it }
                    .padding(start = 16.dp, end = 20.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(contentAlignment = Alignment.Center) { content() }
            }
        } else {
            Box(Modifier.padding(start = 12.dp, end = 20.dp), contentAlignment = Alignment.Center) { content() }
        }
    }
}

@Composable
internal fun SlateNavigationItem(
    title: String,
    style: NavigationItemStyle,
    navigate: () -> Unit,
    icon: Painter?,
    subtitle: String?,
    compact: Boolean
) {
    val iconSlot: (@Composable () -> Unit)? = if (icon != null) {
        { SlateIconBadge(icon, style) }
    } else null
    SettingItem(title = title, subtitle = subtitle, onClick = navigate, compact = compact, icon = iconSlot) {
        val tint = MaterialTheme.colorScheme.onSurfaceVariant
        when (style) {
            NavigationItemStyle.Misc -> Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null, tint = tint)
            NavigationItemStyle.Mail -> Icon(Icons.AutoMirrored.Filled.Send, contentDescription = null, tint = tint, modifier = Modifier.size(20.dp))
            NavigationItemStyle.ExternalLink -> Icon(painterResource(R.drawable.external_link), contentDescription = null, tint = tint, modifier = Modifier.size(20.dp))
            else -> {}
        }
    }
}

/** Big "main switch" card, like Android's "Use …" toggles: tinted when on. */
@Composable
internal fun SlatePrimaryToggle(title: String, enabled: Boolean, setValue: (Boolean) -> Unit, semantics: Modifier) {
    val scheme = MaterialTheme.colorScheme
    val bg by animateColorAsState(if (enabled) scheme.primaryContainer else scheme.surfaceContainerHighest, label = "slatePrimaryToggle")
    val fg = if (enabled) scheme.onPrimaryContainer else scheme.onSurface
    Surface(
        shape = RoundedCornerShape(28.dp),
        color = bg,
        contentColor = fg,
        modifier = Modifier.padding(horizontal = CardMargin, vertical = 8.dp).then(semantics),
        onClick = { setValue(!enabled) }
    ) {
        Row(Modifier.padding(horizontal = 24.dp, vertical = 20.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(title, style = MaterialTheme.typography.titleLarge, color = fg, modifier = Modifier.weight(1f))
            Spacer(Modifier.width(16.dp))
            SlateSwitch(checked = enabled, onCheckedChange = null)
        }
    }
}

/** Tonal tip card with a leading icon (info, or warning on an error container). */
@Composable
internal fun SlateTip(text: String, warning: Boolean) {
    val scheme = MaterialTheme.colorScheme
    val bg = if (warning) scheme.errorContainer else scheme.secondaryContainer
    val fg = if (warning) scheme.onErrorContainer else scheme.onSecondaryContainer
    Row(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = CardMargin, vertical = 8.dp)
            .clip(RoundedCornerShape(OuterRadius))
            .background(bg)
            .padding(horizontal = 20.dp, vertical = 16.dp)
    ) {
        Icon(
            if (warning) Icons.Filled.Warning else Icons.Filled.Info,
            contentDescription = null,
            tint = fg,
            modifier = Modifier.padding(top = 1.dp).size(20.dp)
        )
        Spacer(Modifier.width(14.dp))
        Text(text, style = MaterialTheme.typography.bodyMedium.copy(fontSize = 15.sp, lineHeight = 22.sp), color = fg)
    }
}

/** Text field setting: outlined field with the title as its label. */
@Composable
internal fun SlateTextField(title: String, placeholder: String, value: String, onValueChange: (String) -> Unit) {
    val inCard = LocalSlateCardMode.current == SlateCardMode.InGroup
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        label = { Text(title) },
        placeholder = { Text(placeholder) },
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = if (inCard) 16.dp else 24.dp, vertical = 8.dp)
    )
}

/** Slider setting as a card: title with the value in a tappable pill (tap to type a number), then the slider. */
@Composable
internal fun <T : Number> SlateSliderItem(
    title: String,
    item: DataStoreItem<T>,
    default: T,
    range: ClosedFloatingPointRange<Float>,
    transform: (Float) -> T,
    indicator: (T) -> String,
    hardRange: ClosedFloatingPointRange<Float>,
    power: Float,
    subtitle: String?,
    steps: Int,
) {
    val scheme = MaterialTheme.colorScheme
    val (value, setValue) = item
    var virtualValue by remember {
        mutableFloatStateOf(value.toFloat().let {
            if (it == Float.POSITIVE_INFINITY || it == Float.NEGATIVE_INFINITY) it else it.pow(1.0f / power)
        })
    }
    var isTextFieldVisible by remember { mutableStateOf(false) }
    var hasTextFieldFocusedYet by remember { mutableStateOf(false) }
    var textFieldValue by remember(value) {
        val s = value.toString()
        mutableStateOf(TextFieldValue(s, selection = TextRange(0, s.length)))
    }
    val focusRequester = remember { FocusRequester() }
    LaunchedEffect(isTextFieldVisible) {
        if (isTextFieldVisible) focusRequester.requestFocus()
    }

    val apply = {
        if (isTextFieldVisible) {
            val number = textFieldValue.text.trim().toFloatOrNull()
            val newValue = if (number != null) transform(number.coerceIn(hardRange)) else default
            setValue(newValue)
            virtualValue = newValue.toFloat().pow(1.0f / power)
            isTextFieldVisible = false
            textFieldValue = TextFieldValue()
        }
    }

    Column(
        Modifier
            .slateSelfCard()
            .fillMaxWidth()
            .padding(start = 20.dp, end = 20.dp, top = 16.dp, bottom = 6.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(title, style = slateRowTitle(), color = scheme.onSurface, modifier = Modifier.weight(1f))
            Spacer(Modifier.width(12.dp))
            val pill = Modifier
                .heightIn(min = 32.dp)
                .clip(CircleShape)
                .background(scheme.secondaryContainer)
            if (isTextFieldVisible) {
                BasicTextField(
                    value = textFieldValue,
                    onValueChange = { textFieldValue = it },
                    modifier = pill
                        .width(96.dp)
                        .padding(horizontal = 14.dp, vertical = 6.dp)
                        .focusRequester(focusRequester)
                        .onFocusChanged {
                            if (it.isFocused) hasTextFieldFocusedYet = true
                            else if (hasTextFieldFocusedYet) apply()
                        },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    keyboardActions = KeyboardActions(onDone = { apply() }),
                    singleLine = true,
                    textStyle = MaterialTheme.typography.labelLarge.copy(color = scheme.onSecondaryContainer),
                    cursorBrush = SolidColor(scheme.primary)
                )
            } else {
                Box(
                    pill
                        .clickable {
                            hasTextFieldFocusedYet = false
                            isTextFieldVisible = true
                        }
                        .padding(horizontal = 14.dp, vertical = 6.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(indicator(value), style = MaterialTheme.typography.labelLarge, color = scheme.onSecondaryContainer)
                }
            }
        }
        if (subtitle != null) {
            Text(subtitle, style = slateRowSubtitle(), color = scheme.onSurfaceVariant, modifier = Modifier.padding(top = 2.dp))
        }
        Slider(
            value = virtualValue,
            onValueChange = {
                virtualValue = it
                setValue(transform(it.pow(power)))
            },
            valueRange = range.start.pow(1.0f / power)..range.endInclusive.pow(1.0f / power),
            enabled = !isTextFieldVisible,
            steps = steps,
            modifier = Modifier.fillMaxWidth()
        )
    }
}
