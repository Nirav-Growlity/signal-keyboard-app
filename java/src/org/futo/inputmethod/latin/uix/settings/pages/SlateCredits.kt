package org.futo.inputmethod.latin.uix.settings.pages

// Slate: one credits section (translators, layouts, code, third-party libraries) as a keycap card
// with a plain header instead of FUTO's colored gradient blocks. Every name, description and
// copyright line is kept; third-party entries still open their license page.

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavHostController
import org.futo.inputmethod.latin.uix.settings.Route
import org.futo.inputmethod.latin.uix.settings.slateCard
import org.futo.inputmethod.latin.uix.settings.slateColors
import org.futo.inputmethod.latin.uix.settings.slateRowSubtitle
import org.futo.inputmethod.latin.uix.settings.slateRowTitle
import org.futo.inputmethod.latin.uix.settings.pages.credits.ThirdPartyItem

@Composable
internal fun SlateCreditSection(
    icon: Int,
    title: String,
    names: List<String>,
    columns: Int,
    thirdPartyInformation: List<ThirdPartyItem>?,
    navController: NavHostController?
) {
    val c = slateColors()
    Column(
        Modifier
            .widthIn(max = 560.dp)
            .fillMaxWidth()
            .slateCard(radius = 18.dp)
    ) {
        Row(Modifier.padding(start = 16.dp, end = 16.dp, top = 14.dp, bottom = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(painterResource(icon), contentDescription = null, tint = c.icon, modifier = Modifier.size(22.dp))
            Spacer(Modifier.width(12.dp))
            Text(title, style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold, fontSize = 17.sp), color = c.text)
        }
        HorizontalDivider(thickness = 1.dp, color = c.lip.copy(alpha = 0.7f))
        VerticalGrid(
            items = names.indices.toList(),
            columns = columns,
            verticalArrangement = Arrangement.spacedBy(6.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.padding(16.dp)
        ) {
            val name = names[it]
            val info = thirdPartyInformation?.get(it)
            if (info != null) {
                Column(
                    Modifier
                        .fillMaxWidth()
                        .clickable { navController?.navigate(Route.ThirdPartyInfo(it)) }
                        .padding(vertical = 4.dp)
                ) {
                    Text(info.description, style = slateRowTitle().copy(fontWeight = FontWeight.Normal, fontSize = 15.sp), color = c.text)
                    Text(info.copyright, style = slateRowSubtitle(), color = c.sub)
                }
            } else {
                Text(name, style = slateRowTitle().copy(fontWeight = FontWeight.Normal, fontSize = 15.sp), color = c.text)
            }
        }
    }
}
