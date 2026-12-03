package org.futo.inputmethod.latin.uix.settings.pages

// Slate: About page. Shows the version and the notice that Slate is a modified version of FUTO
// Keyboard (required by the FUTO Source First License, LICENSE.md), with links to the license,
// the credits and the payment screen, which stay reachable here even after paying.

import android.widget.Toast
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.navigation.NavHostController
import kotlinx.coroutines.runBlocking
import org.futo.inputmethod.latin.BuildConfig
import org.futo.inputmethod.latin.R
import org.futo.inputmethod.latin.uix.getSetting
import org.futo.inputmethod.latin.uix.setSetting
import org.futo.inputmethod.latin.uix.settings.BottomSpacer
import org.futo.inputmethod.latin.uix.settings.NavigationItem
import org.futo.inputmethod.latin.uix.settings.NavigationItemStyle
import org.futo.inputmethod.latin.uix.settings.ScreenTitle
import org.futo.inputmethod.latin.uix.settings.SlateGroupGap
import org.futo.inputmethod.latin.uix.settings.slateBrandTitleStyle
import org.futo.inputmethod.latin.uix.settings.slateCard
import org.futo.inputmethod.latin.uix.settings.slateColors
import org.futo.inputmethod.latin.uix.settings.ScrollableList
import org.futo.inputmethod.updates.openManualUpdateCheck
import org.futo.inputmethod.updates.openURI

const val ABOUT_NAV_PATH = "slateAbout"

private const val FUTO_LICENSE_URL = "https://github.com/futo-org/android-keyboard/blob/master/LICENSE.md"
private const val FUTO_SOURCE_URL = "https://github.com/futo-org/android-keyboard"

/** Slate launcher icon (signal flavor drawables), drawn from its two layers; nothing in other flavors. */
@Composable
private fun SlateAppIcon(size: androidx.compose.ui.unit.Dp) {
    val context = LocalContext.current
    val (bg, fg) = remember {
        @Suppress("DiscouragedApi")
        val res = context.resources
        res.getIdentifier("slate_icon_background", "drawable", context.packageName) to
                res.getIdentifier("slate_icon_foreground", "drawable", context.packageName)
    }
    if (bg == 0 || fg == 0) return
    Box(Modifier.size(size).clip(RoundedCornerShape(size * 0.3f))) {
        Image(painterResource(bg), contentDescription = null, modifier = Modifier.size(size))
        Image(painterResource(fg), contentDescription = null, modifier = Modifier.size(size))
    }
}

@Composable
fun AboutScreen(navController: NavHostController) {
    val context = LocalContext.current
    var versionTaps by remember { mutableIntStateOf(0) }
    var showFontLicense by remember { mutableStateOf(false) }
    val fontLicense = remember {
        try {
            context.assets.open("licenses/slate_sans_OFL.txt").bufferedReader().use { it.readText() }
        } catch (e: Exception) {
            null
        }
    }

    ScrollableList {
        ScreenTitle(stringResource(R.string.slate_about_title), showBack = true, navController)

        // App identity
        Column(
            Modifier.fillMaxWidth().padding(top = 8.dp, bottom = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            SlateAppIcon(96.dp)
            Text(
                stringResource(R.string.signal_app_name),
                style = slateBrandTitleStyle(),
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                "v${BuildConfig.VERSION_NAME}",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        // Modified-version notice (FUTO Source First License)
        Column(
            Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 6.dp)
                .slateCard(radius = 18.dp)
                .padding(horizontal = 16.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                stringResource(R.string.slate_about_modified_notice),
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = androidx.compose.ui.text.font.FontWeight.SemiBold),
                color = slateColors().text
            )
            Text(
                stringResource(R.string.slate_about_modified_notice_2),
                style = MaterialTheme.typography.bodyMedium,
                color = slateColors().sub
            )
        }

        SlateGroupGap()

        NavigationItem(
            title = stringResource(R.string.slate_about_version),
            subtitle = "${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})",
            style = NavigationItemStyle.HomeSecondary,
            icon = painterResource(R.drawable.slate_info),
            navigate = {
                // Same developer-mode unlock as FUTO's Help menu (tap the version repeatedly)
                if (runBlocking { context.getSetting(IS_DEVELOPER) }) return@NavigationItem
                versionTaps += 1
                val left = 7 - versionTaps
                if (left <= 0) {
                    runBlocking { context.setSetting(IS_DEVELOPER, true) }
                    Toast.makeText(context, "Developer settings are now on the home screen", Toast.LENGTH_SHORT).show()
                } else if (versionTaps >= 3) {
                    Toast.makeText(context, "$left more taps to enable developer settings", Toast.LENGTH_SHORT).show()
                }
            }
        )
        NavigationItem(
            title = stringResource(R.string.settings_check_for_updates_manually),
            style = NavigationItemStyle.HomeSecondary,
            icon = painterResource(R.drawable.slate_update),
            navigate = { context.openManualUpdateCheck() }
        )

        SlateGroupGap()

        NavigationItem(
            title = stringResource(R.string.slate_about_credits),
            subtitle = stringResource(R.string.slate_about_credits_subtitle),
            style = NavigationItemStyle.HomeTertiary,
            icon = painterResource(R.drawable.slate_heart),
            navigate = { navController.navigate("credits") }
        )
        NavigationItem(
            title = stringResource(R.string.slate_about_license),
            subtitle = stringResource(R.string.slate_about_license_subtitle),
            style = NavigationItemStyle.HomeTertiary,
            icon = painterResource(R.drawable.slate_license),
            navigate = { context.openURI(FUTO_LICENSE_URL) }
        )
        NavigationItem(
            title = stringResource(R.string.slate_about_source),
            subtitle = stringResource(R.string.slate_about_source_subtitle),
            style = NavigationItemStyle.HomeTertiary,
            icon = painterResource(R.drawable.code),
            navigate = { context.openURI(FUTO_SOURCE_URL) }
        )
        NavigationItem(
            title = stringResource(R.string.slate_about_pay),
            subtitle = stringResource(R.string.slate_about_pay_subtitle),
            style = NavigationItemStyle.HomePrimary,
            icon = painterResource(R.drawable.dollar_sign),
            navigate = { navController.navigate("payment") }
        )
        if (fontLicense != null) {
            NavigationItem(
                title = stringResource(R.string.slate_about_font),
                subtitle = stringResource(R.string.slate_about_font_subtitle),
                style = NavigationItemStyle.HomeTertiary,
                icon = painterResource(R.drawable.file_text),
                navigate = { showFontLicense = !showFontLicense }
            )
        }

        AnimatedVisibility(showFontLicense && fontLicense != null) {
            Text(
                fontLicense ?: "",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 6.dp)
                    .slateCard()
                    .padding(16.dp)
            )
        }

        Text(
            "Updates come from Slate's own GitHub releases, not from FUTO.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth().padding(horizontal = 32.dp, vertical = 24.dp)
        )

        BottomSpacer()
    }
}
