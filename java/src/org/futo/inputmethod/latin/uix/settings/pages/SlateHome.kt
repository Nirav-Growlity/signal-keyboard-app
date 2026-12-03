package org.futo.inputmethod.latin.uix.settings.pages

// Slate: home screen. The key-stack mark and the "Slate" wordmark top-left, a round search button
// top-right, then the update banner, a "Try typing here" field and the settings as keycap rows.
// Hooked from Home.kt with one line, so the upstream file stays close to FUTO's.

import android.content.Intent
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.navigation.NavHostController
import org.futo.inputmethod.latin.BuildConfig
import org.futo.inputmethod.latin.R
import org.futo.inputmethod.latin.uix.TextEditPopupActivity
import org.futo.inputmethod.latin.uix.settings.ScrollableList
import org.futo.inputmethod.latin.uix.settings.SlateMargin
import org.futo.inputmethod.latin.uix.settings.SlateRoundButton
import org.futo.inputmethod.latin.uix.settings.render
import org.futo.inputmethod.latin.uix.settings.slateBrandTitleStyle
import org.futo.inputmethod.latin.uix.settings.slateCard
import org.futo.inputmethod.latin.uix.settings.slateColors
import org.futo.inputmethod.updates.ConditionalMigrateUpdateNotice

@Composable
internal fun SlateHomeScreen(navController: NavHostController, isPaid: Boolean) {
    val context = LocalContext.current
    val c = slateColors()
    ScrollableList {
        // Brand row
        Row(
            Modifier.fillMaxWidth().padding(start = SlateMargin + 4.dp, end = SlateMargin, top = 22.dp, bottom = 16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(painterResource(R.drawable.slate_mark), contentDescription = null, tint = androidx.compose.ui.graphics.Color.Unspecified, modifier = Modifier.size(44.dp))
            Spacer(Modifier.width(12.dp))
            Text(
                stringResource(if (BuildConfig.FLAVOR == "signal") R.string.signal_app_name else R.string.english_ime_settings),
                style = slateBrandTitleStyle(),
                color = c.text,
                modifier = Modifier.weight(1f).semantics { heading() }
            )
            SlateRoundButton(
                Icons.Default.Search,
                stringResource(R.string.settings_search_menu_title),
                { navController.navigate("search") }
            )
        }

        ConditionalMigrateUpdateNotice()
        ConditionalUnpaidNoticeWithNav(navController)

        // "Try typing here": opens the test field popup
        Row(
            Modifier
                .padding(horizontal = SlateMargin)
                .padding(bottom = 18.dp - 3.dp)
                .fillMaxWidth()
                .slateCard(radius = 18.dp)
                .clickable(role = Role.Button) {
                    val intent = Intent()
                    intent.setClass(context, TextEditPopupActivity::class.java)
                    intent.setFlags(
                        Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
                    )
                    context.startActivity(intent)
                }
                .padding(horizontal = 16.dp, vertical = 15.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Spacer(Modifier.size(width = 2.dp, height = 18.dp).background(c.fill))
            Spacer(Modifier.width(10.dp))
            Text(
                stringResource(R.string.settings_try_typing_here),
                style = MaterialTheme.typography.bodyLarge,
                color = c.sub
            )
        }

        HomeScreenLite.render(showTitle = false)

        Column(Modifier.fillMaxWidth().padding(horizontal = 32.dp, vertical = 20.dp)) {
            if (isPaid || LocalInspectionMode.current) {
                Text(
                    stringResource(R.string.payment_paid_version_indicator),
                    style = MaterialTheme.typography.bodySmall,
                    color = c.sub,
                    modifier = Modifier.fillMaxWidth(),
                    textAlign = TextAlign.Center
                )
                Spacer(Modifier.height(6.dp))
            }
            Text(
                "v${BuildConfig.VERSION_NAME}",
                style = MaterialTheme.typography.bodySmall,
                color = c.sub,
                modifier = Modifier.fillMaxWidth(),
                textAlign = TextAlign.Center
            )
        }
    }
}
