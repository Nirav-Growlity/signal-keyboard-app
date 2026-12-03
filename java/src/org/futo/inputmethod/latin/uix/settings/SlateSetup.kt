package org.futo.inputmethod.latin.uix.settings

// Slate: setup / onboarding. The key-stack mark and wordmark (no FUTO logo), a two-step coral
// progress, a plain title and body, and one coral keycap button. Same actions as FUTO's setup
// screens (hooked from Setup.kt with one line each).

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.futo.inputmethod.latin.R

@Composable
internal fun SlateSetupScreen(
    step: Int,
    stepCount: Int,
    title: String,
    body: String,
    button: String,
    warning: String? = null,
    onClick: () -> Unit,
) {
    val c = slateColors()
    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 24.dp)
    ) {
        Spacer(Modifier.height(72.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(painterResource(R.drawable.slate_mark), contentDescription = null, tint = Color.Unspecified, modifier = Modifier.size(56.dp))
            Spacer(Modifier.width(12.dp))
            Text(stringResource(R.string.english_ime_name), style = slateBrandTitleStyle(), color = c.text)
        }
        Spacer(Modifier.height(40.dp))

        Text("Step $step of $stepCount", style = slateSectionStyle(), color = c.sub)
        Spacer(Modifier.height(8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            for (i in 1..stepCount) {
                Spacer(
                    Modifier
                        .width(40.dp)
                        .height(6.dp)
                        .clip(CircleShape)
                        .background(if (i <= step) c.fill else c.track)
                )
            }
        }
        Spacer(Modifier.height(20.dp))

        if (warning != null) {
            Text(
                warning,
                style = slateRowSubtitle().copy(fontSize = 14.sp, lineHeight = 20.sp),
                color = c.onWarningCard,
                modifier = Modifier
                    .padding(bottom = 18.dp)
                    .fillMaxWidth()
                    .slateKeycap(c.warningCard, c.lip)
                    .padding(horizontal = 16.dp, vertical = 12.dp)
            )
        }

        Text(title, style = slatePageTitleStyle(), color = c.text, modifier = Modifier.semantics { heading() })
        Spacer(Modifier.height(10.dp))
        Text(body, style = slateBodyStyle().copy(fontSize = 16.sp, lineHeight = 24.sp), color = c.sub)
        Spacer(Modifier.height(28.dp))
        SlateButton(button, onClick, Modifier.fillMaxWidth())
        Spacer(Modifier.height(40.dp))
    }
}

@Composable
internal fun SlateSetupEnableIME(onOpen: () -> Unit) = SlateSetupScreen(
    step = 1,
    stepCount = 2,
    title = "Turn on Slate",
    body = "Slate has to be switched on as a keyboard in Android's settings first. Open the keyboard list, find Slate and switch it on, then come back here.",
    button = "Open keyboard settings",
    onClick = onOpen
)

@Composable
internal fun SlateSetupChangeDefaultIME(doublePackage: Boolean, onSwitch: () -> Unit) = SlateSetupScreen(
    step = 2,
    stepCount = 2,
    title = "Choose Slate",
    body = "Now pick Slate as the keyboard you type with.",
    button = "Choose keyboard",
    warning = if (doublePackage) "Another copy of this keyboard is installed. Keep only one, so the right one is picked." else null,
    onClick = onSwitch
)
