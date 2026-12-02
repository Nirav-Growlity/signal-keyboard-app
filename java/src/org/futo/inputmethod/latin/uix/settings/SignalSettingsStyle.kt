package org.futo.inputmethod.latin.uix.settings

// Signal Keyboard: Material 3 settings styling (large-title top bar, segmented card list), used only
// while a theme sets AdvancedThemeOptions.gboardSettings (the SignalMaterial theme). FUTO's themes
// keep FUTO's look. Kept in its own file so upstream rebases stay clean.

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavHostController
import org.futo.inputmethod.latin.uix.LocalKeyboardScheme

@Composable
fun usesGboardSettings(): Boolean =
    LocalKeyboardScheme.current.extended.advancedThemeOptions.gboardSettings

/** Material 3 large top app bar title: 32sp regular, like Android and Gboard settings. */
val SignalLargeTitle = TextStyle(
    fontFamily = FontFamily.SansSerif,
    fontWeight = FontWeight.Normal,
    fontSize = 32.sp,
    lineHeight = 40.sp,
)

/** Card color for grouped rows: one step above the page background in both light and dark. */
@Composable
fun signalCardColor(): Color {
    val scheme = MaterialTheme.colorScheme
    return if (scheme.background.luminance() > 0.5f) scheme.surfaceContainerLowest else scheme.surfaceContainerHigh
}

/** Large-title top bar: a round back button on its own row, then the title below it. */
@Composable
fun SignalScreenTitle(title: String, showBack: Boolean, navController: NavHostController?) {
    Column(Modifier.fillMaxWidth()) {
        if (showBack) {
            IconButton(
                onClick = { navController?.navigateUp() },
                modifier = Modifier.padding(start = 8.dp, top = 8.dp),
                colors = IconButtonDefaults.iconButtonColors(
                    containerColor = signalCardColor(),
                    contentColor = MaterialTheme.colorScheme.onSurface
                )
            ) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Navigate back")
            }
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

    groups.forEach { group ->
        if (group.first().name == 0) {
            group.forEach { it.component() }
        } else {
            Column(
                Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                group.forEachIndexed { i, setting ->
                    val top = if (i == 0) 24.dp else 6.dp
                    val bottom = if (i == group.lastIndex) 24.dp else 6.dp
                    val shape = RoundedCornerShape(top, top, bottom, bottom)
                    Box(Modifier.fillMaxWidth().clip(shape).background(signalCardColor())) {
                        setting.component()
                    }
                }
            }
        }
    }
}
