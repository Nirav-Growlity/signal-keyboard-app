package org.futo.inputmethod.latin.uix

// Signal Keyboard: Gboard-style tool row for the idle suggestion strip, shown with every theme in
// the signal flavor (other flavors: only themes that set AdvancedThemeOptions.gboardActionBar). It
// only shows existing actions, so it reads and writes no settings. Kept in its own file so upstream rebases stay clean.

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import org.futo.inputmethod.latin.SuggestedWords
import org.futo.inputmethod.latin.uix.actions.SettingsAction
import org.futo.inputmethod.latin.uix.actions.clipboard.ClipboardHistoryAction
import org.futo.inputmethod.latin.uix.actions.TextEditAction
import org.futo.inputmethod.latin.uix.actions.ThemeAction
import org.futo.inputmethod.latin.uix.actions.UndoAction

/** Same order as Gboard's toolbar: settings, GIFs, clipboard, undo, then text editing and theme. */
private val GboardToolbarActions = listOf(
    SettingsAction,
    org.futo.inputmethod.latin.uix.actions.gif.GifStickerAction,
    ClipboardHistoryAction,
    UndoAction,
    TextEditAction,
    ThemeAction,
)

/** Pinned actions that are already in the tool row aren't drawn a second time next to it. */
val GboardToolbarActionSet: Set<Action> = GboardToolbarActions.toSet()

val KeyboardColorScheme.usesGboardActionBar: Boolean
    get() = extended.advancedThemeOptions.gboardActionBar

// Shown with every theme in this app, not only SignalMaterial: with another theme picked the GIF
// button was only reachable through "More actions", so after updating it looked like GIFs were missing.
@Composable
fun shouldShowGboardToolbar(words: SuggestedWords?): Boolean =
    (org.futo.inputmethod.latin.BuildConfig.FLAVOR == "signal" || LocalKeyboardScheme.current.usesGboardActionBar) &&
        (words == null || words.isEmpty())

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun RowScope.GboardToolbar(onSelect: (Action) -> Unit, onLongSelect: (Action) -> Unit) {
    val tint = LocalKeyboardScheme.current.onKeyboardContainer

    Row(Modifier.weight(1.0f).fillMaxHeight(), verticalAlignment = Alignment.CenterVertically) {
        GboardToolbarActions.forEach { action ->
            Box(
                modifier = Modifier
                    .weight(1.0f)
                    .fillMaxHeight()
                    .clip(CircleShape)
                    .combinedClickable(
                        onLongClick = action.altPressImpl?.let { { onLongSelect(action) } },
                        onClick = { onSelect(action) }
                    ),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    painter = painterResource(id = action.icon),
                    contentDescription = stringResource(action.name),
                    tint = tint,
                    modifier = Modifier.size(22.dp)
                )
            }
        }
    }
}
