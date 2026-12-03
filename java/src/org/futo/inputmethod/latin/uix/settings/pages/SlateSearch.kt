package org.futo.inputmethod.latin.uix.settings.pages

// Slate: search screen. Round back button and the search field on top, then results grouped by
// page: a section label (tap it to open the page) and each matching setting as a keycap row.
// Hooked from Search.kt with one line; the search logic stays FUTO's.

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.MutableState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.navigation.NavHostController
import org.futo.inputmethod.latin.R
import org.futo.inputmethod.latin.uix.SettingsTextEdit
import org.futo.inputmethod.latin.uix.settings.BottomSpacer
import org.futo.inputmethod.latin.uix.settings.SlateBackButton
import org.futo.inputmethod.latin.uix.settings.SlateMargin
import org.futo.inputmethod.latin.uix.settings.SlateRowCard
import org.futo.inputmethod.latin.uix.settings.UserSetting
import org.futo.inputmethod.latin.uix.settings.UserSettingsMenu
import org.futo.inputmethod.latin.uix.settings.slateBodyStyle
import org.futo.inputmethod.latin.uix.settings.slateColors
import org.futo.inputmethod.latin.uix.settings.slateSectionStyle

@Composable
internal fun SlateSearchScreen(
    navController: NavHostController,
    textFieldValue: MutableState<String>,
    query: String,
    results: List<Pair<UserSettingsMenu, List<UserSetting>>>,
) {
    val c = slateColors()
    LazyColumn {
        item {
            Row(
                Modifier.fillMaxWidth().padding(start = SlateMargin, end = SlateMargin, top = 10.dp, bottom = 14.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                SlateBackButton(navController)
                Spacer(Modifier.width(10.dp))
                Box(Modifier.weight(1f)) {
                    SettingsTextEdit(textFieldValue, icon = {
                        Icon(
                            Icons.Default.Search,
                            contentDescription = stringResource(R.string.settings_search_menu_title),
                            tint = c.icon,
                            modifier = Modifier.size(22.dp)
                        )
                    }, autofocus = true)
                }
            }
        }

        val message = when {
            query.isBlank() -> R.string.settings_search_enter_your_search
            results.isEmpty() -> R.string.settings_search_no_options_found
            else -> null
        }
        if (message != null) {
            item {
                Text(
                    stringResource(message),
                    style = slateBodyStyle(),
                    color = c.sub,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(horizontal = 32.dp, vertical = 24.dp).fillMaxWidth()
                )
            }
            return@LazyColumn
        }

        results.forEach { (menu, settings) ->
            item {
                Row(
                    Modifier
                        .padding(horizontal = SlateMargin - 4.dp)
                        .padding(top = 8.dp, bottom = 4.dp)
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .clickable { navController.navigate(menu.navPath) }
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(stringResource(menu.title), style = slateSectionStyle(), color = c.sub, modifier = Modifier.weight(1f))
                    Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null, tint = c.icon, modifier = Modifier.size(20.dp))
                }
            }
            items(settings) {
                SlateRowCard { it.component() }
            }
            item { Spacer(Modifier.height(10.dp)) }
        }

        item { BottomSpacer() }
    }
}
