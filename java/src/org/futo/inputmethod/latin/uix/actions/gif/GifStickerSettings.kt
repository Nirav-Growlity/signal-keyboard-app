package org.futo.inputmethod.latin.uix.actions.gif

// Signal Keyboard: settings for the GIF & sticker panel (Klipy API key, content filter).
// Only new keys; nothing here is written on startup. The customer id is created the first time the
// panel talks to Klipy, and only if it is still unset.

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.navigation.NavHostController
import kotlinx.coroutines.flow.first
import org.futo.inputmethod.latin.uix.SettingsKey
import org.futo.inputmethod.latin.uix.dataStore
import org.futo.inputmethod.latin.uix.getSettingBlocking
import org.futo.inputmethod.latin.uix.settings.NavigationItem
import org.futo.inputmethod.latin.uix.settings.NavigationItemStyle
import org.futo.inputmethod.latin.uix.settings.ScreenTitle
import org.futo.inputmethod.latin.uix.settings.ScrollableList
import org.futo.inputmethod.latin.uix.settings.SettingRadio
import org.futo.inputmethod.latin.uix.settings.Tip
import org.futo.inputmethod.latin.uix.settings.useDataStore
import java.util.UUID

object GifStickerSettings {
    const val NAV_PATH = "gifStickers"
    const val KLIPY_DOCS_URL = "https://docs.klipy.com/getting-started"

    /** The user's own free Klipy app key. Never exported in settings backups (see SettingsExporter). */
    val KlipyApiKey = SettingsKey(
        key = stringPreferencesKey("klipyApiKey"),
        default = ""
    )

    /** off, low, medium or high */
    val KlipyContentFilter = SettingsKey(
        key = stringPreferencesKey("klipyContentFilter"),
        default = "medium"
    )

    /** Random id Klipy asks for (per-user trending/recents). Created lazily, only while unset. */
    val KlipyCustomerId = SettingsKey(
        key = stringPreferencesKey("klipyCustomerId"),
        default = ""
    )

    val ContentFilterOptions = listOf("off", "low", "medium", "high")

    /** Built into release builds from the KLIPY_API_KEY GitHub secret (see build.gradle); empty otherwise. */
    val hasBuiltInKey: Boolean get() = org.futo.inputmethod.latin.BuildConfig.KLIPY_DEFAULT_KEY.isNotEmpty()

    /** The user's own key if they pasted one, otherwise the built-in key. */
    fun effectiveKey(userKey: String): String =
        userKey.trim().ifEmpty { org.futo.inputmethod.latin.BuildConfig.KLIPY_DEFAULT_KEY }

    suspend fun customerId(context: Context): String {
        val existing = context.dataStore.data.first()[KlipyCustomerId.key]
        if (!existing.isNullOrEmpty()) return existing

        var result = ""
        context.dataStore.edit { prefs ->
            val current = prefs[KlipyCustomerId.key]
            if (current.isNullOrEmpty()) {
                result = UUID.randomUUID().toString()
                prefs[KlipyCustomerId.key] = result
            } else {
                result = current
            }
        }
        return result
    }
}

@Composable
fun GifStickerSettingsScreen(navController: NavHostController) {
    val context = LocalContext.current
    val apiKey = useDataStore(GifStickerSettings.KlipyApiKey)
    var text by remember { mutableStateOf(context.getSettingBlocking(GifStickerSettings.KlipyApiKey)) }
    val filter = useDataStore(GifStickerSettings.KlipyContentFilter)

    ScrollableList {
        ScreenTitle("GIFs & stickers", showBack = true, navController)
        Tip(
            if (GifStickerSettings.hasBuiltInKey)
                "GIFs and stickers come from KLIPY and work out of the box with the app's built-in key. " +
                    "You can paste your own free key below to use that instead. " +
                    "The panel only goes online while it is open. Open it from the GIF button in the keyboard's tool row."
            else
                "GIFs and stickers come from KLIPY and need your own free API key. Emoji Kitchen works without one. " +
                    "The panel only goes online while it is open. Open it from the GIF button in the keyboard's tool row."
        )

        Text(
            if (GifStickerSettings.hasBuiltInKey) "Your own Klipy API key (optional)" else "Klipy API key",
            style = org.futo.inputmethod.latin.uix.settings.slateSectionStyle(),
            color = org.futo.inputmethod.latin.uix.settings.slateColors().sub,
            modifier = Modifier.padding(24.dp, 12.dp, 16.dp, 2.dp)
        )
        OutlinedTextField(
            value = text,
            onValueChange = {
                text = it
                apiKey.setValue(it.trim())
            },
            singleLine = true,
            placeholder = {
                Text(if (GifStickerSettings.hasBuiltInKey) "Leave empty to use the built-in key" else "Paste your key here")
            },
            keyboardOptions = KeyboardOptions(autoCorrectEnabled = false, keyboardType = KeyboardType.Ascii),
            shape = androidx.compose.foundation.shape.RoundedCornerShape(14.dp),
            colors = org.futo.inputmethod.latin.uix.settings.slateTextFieldColors(),
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp, 4.dp, 16.dp, 12.dp)
        )

        NavigationItem(
            title = "Get a free Klipy API key",
            subtitle = GifStickerSettings.KLIPY_DOCS_URL,
            style = NavigationItemStyle.ExternalLink,
            navigate = { openUrl(context, GifStickerSettings.KLIPY_DOCS_URL) }
        )

        SettingRadio(
            title = "Content filter",
            options = GifStickerSettings.ContentFilterOptions,
            optionNames = listOf("Off", "Low", "Medium (default)", "High (strictest)"),
            setting = filter
        )
    }
}

internal fun openUrl(context: Context, url: String) {
    try {
        context.startActivity(
            Intent(Intent.ACTION_VIEW, Uri.parse(url)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        )
    } catch (_: Exception) {
    }
}
