package org.futo.inputmethod.latin.uix.settings.pages

// Slate: one language on the "Languages & models" page as a keycap card: the language name, its
// voice input / dictionary / transformer rows, its layouts, the multilingual switch and the add /
// remove actions. Same callbacks as FUTO's LanguageSurface (hooked from it with one line).

import android.view.inputmethod.InputMethodSubtype
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.futo.inputmethod.latin.R
import org.futo.inputmethod.latin.uix.icon
import org.futo.inputmethod.latin.uix.kindTitle
import org.futo.inputmethod.latin.uix.settings.SlateButton
import org.futo.inputmethod.latin.uix.settings.SlateMargin
import org.futo.inputmethod.latin.uix.settings.SlateSwitch
import org.futo.inputmethod.latin.uix.settings.SlateTextButton
import org.futo.inputmethod.latin.uix.settings.slateCard
import org.futo.inputmethod.latin.uix.settings.slateColors
import org.futo.inputmethod.latin.uix.settings.slateRowSubtitle
import org.futo.inputmethod.latin.uix.settings.slateRowTitle
import org.futo.inputmethod.latin.uix.settings.slateSectionStyle
import org.futo.inputmethod.latin.uix.FileKind

@Composable
internal fun SlateLanguageSurface(
    item: LanguageItem,
    modifier: Modifier,
    onConfigurableSelected: (FileKind) -> Unit,
    onLayoutRemoved: (InputMethodSubtype) -> Unit,
    onLayoutAdditionRequested: () -> Unit,
    onLanguageRemoved: () -> Unit,
    onToggleMultilingualBucket: (Boolean) -> Unit
) {
    val c = slateColors()
    val none = stringResource(R.string.language_settings_resource_none)
    Column(
        modifier
            .padding(horizontal = SlateMargin)
            .widthIn(max = 560.dp)
            .fillMaxWidth()
            .slateCard(radius = 20.dp)
            .padding(top = 16.dp, bottom = 12.dp)
    ) {
        Text(
            item.languageName,
            style = MaterialTheme.typography.titleLarge.copy(fontSize = 20.sp, letterSpacing = (-0.2).sp),
            color = c.text,
            modifier = Modifier.padding(horizontal = 16.dp)
        )
        if (item.options.dictionary == null) {
            Text(
                stringResource(R.string.language_settings_warning_language_has_no_dict),
                style = slateRowSubtitle(),
                color = c.onWarningCard,
                modifier = Modifier
                    .padding(start = 16.dp, end = 16.dp, top = 10.dp)
                    .fillMaxWidth()
            )
        }
        Spacer(Modifier.height(8.dp))

        ResourceRow(FileKind.VoiceInput, item.options.voiceInputModel ?: none) { onConfigurableSelected(FileKind.VoiceInput) }
        Divider()
        ResourceRow(FileKind.Dictionary, item.options.dictionary ?: none) { onConfigurableSelected(FileKind.Dictionary) }
        Divider()
        ResourceRow(FileKind.Transformer, item.options.transformerModel ?: none) { onConfigurableSelected(FileKind.Transformer) }

        Text(
            stringResource(R.string.language_settings_layouts_of_this_language),
            style = slateSectionStyle(),
            color = c.sub,
            modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 4.dp)
        )
        item.layouts.forEach { (subtype, name) ->
            Row(
                Modifier.fillMaxWidth().heightIn(min = 44.dp).padding(start = 16.dp, end = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(name, style = slateRowTitle(), color = c.text, modifier = Modifier.weight(1f))
                if (item.layouts.size > 1) {
                    IconButton(onClick = { onLayoutRemoved(subtype) }) {
                        Icon(painterResource(R.drawable.trash), contentDescription = null, tint = c.icon, modifier = Modifier.size(20.dp))
                    }
                }
            }
        }

        Divider()
        Row(
            Modifier
                .fillMaxWidth()
                .toggleable(value = item.inMultilingualBucket, role = Role.Switch) { onToggleMultilingualBucket(it) }
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                stringResource(R.string.language_settings_enable_multilingual_typing_for_this_language),
                style = slateRowSubtitle().copy(fontSize = 14.sp),
                color = c.text,
                modifier = Modifier.weight(1f)
            )
            Spacer(Modifier.width(12.dp))
            SlateSwitch(checked = item.inMultilingualBucket, onCheckedChange = null)
        }

        // Add layout as a page-colored keycap across the card (a card-colored one vanished on the card
        // and wrapped next to "Remove language"), then the remove action under it.
        Column(
            Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = 6.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            SlateButton(
                stringResource(R.string.language_settings_add_layout_for_this_language),
                onLayoutAdditionRequested,
                secondary = true,
                onCard = true,
                icon = painterResource(R.drawable.plus_circle),
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(Modifier.height(2.dp))
            SlateTextButton(
                stringResource(R.string.language_settings_remove_this_language),
                onLanguageRemoved,
                color = c.warningIcon
            )
        }
    }
}

@Composable
private fun Divider() {
    HorizontalDivider(Modifier.padding(horizontal = 16.dp), thickness = 1.dp, color = slateColors().lip.copy(alpha = 0.7f))
}

@Composable
private fun ResourceRow(kind: FileKind, selection: String, onClick: () -> Unit) {
    val c = slateColors()
    Row(
        Modifier
            .fillMaxWidth()
            .clickable { onClick() }
            .padding(start = 16.dp, end = 12.dp, top = 10.dp, bottom = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(painterResource(kind.icon()), contentDescription = null, tint = c.icon, modifier = Modifier.size(20.dp))
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            Text(kind.kindTitle(LocalResources.current), style = slateRowSubtitle(), color = c.sub)
            Text(selection, style = slateRowTitle().copy(fontWeight = FontWeight.Normal), color = c.text)
        }
        Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null, tint = c.icon)
    }
}
