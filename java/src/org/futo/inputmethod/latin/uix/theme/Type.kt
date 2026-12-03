package org.futo.inputmethod.latin.uix.theme

import androidx.compose.ui.text.TextStyle
import org.futo.inputmethod.latin.uix.theme.SlateTypeFamily as FontFamily // Slate: Slate Sans in the signal flavor
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

data object Typography {
    data object Heading {
        val MediumMl = TextStyle(
            fontFamily = FontFamily.SansSerif,
            fontWeight = FontWeight.Medium,
            fontSize = 20.sp,
            lineHeight = 30.sp
        )

        // Signal Keyboard: screen titles use a larger, regular-weight Material 3 headline (was Medium 20/20)
        val Medium = TextStyle(
            fontFamily = FontFamily.SansSerif,
            fontWeight = FontWeight.Normal,
            fontSize = 24.sp,
            lineHeight = 32.sp,
        )

        // Signal Keyboard: setting row titles at 18/24, closer to Android settings (was 20/30)
        val RegularMl = TextStyle(
            fontFamily = FontFamily.SansSerif,
            fontWeight = FontWeight.Normal,
            fontSize = 18.sp,
            lineHeight = 24.sp
        )

        val Regular = TextStyle(
            fontFamily = FontFamily.SansSerif,
            fontWeight = FontWeight.Normal,
            fontSize = 20.sp,
            //lineHeight = 13.6.sp
            lineHeight = 20.sp,
        )
    }

    data object Body {
        val MediumMl = TextStyle(
            fontFamily = FontFamily.SansSerif,
            fontWeight = FontWeight.Medium,
            fontSize = 16.sp,
            lineHeight = 24.sp
        )

        val Medium = TextStyle(
            fontFamily = FontFamily.SansSerif,
            fontWeight = FontWeight.Medium,
            fontSize = 16.sp,
            //lineHeight = 10.56.sp
            lineHeight = 16.sp,
        )

        val RegularMl = TextStyle(
            fontFamily = FontFamily.SansSerif,
            fontWeight = FontWeight.Normal,
            fontSize = 16.sp,
            lineHeight = 24.sp
        )

        val Regular = TextStyle(
            fontFamily = FontFamily.SansSerif,
            fontWeight = FontWeight.Normal,
            fontSize = 16.sp,
            //lineHeight = 10.56.sp
            lineHeight = 16.sp,
        )
    }

    val SmallMl = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Normal,
        fontSize = 14.sp,
        lineHeight = 20.sp
    )

    val Small = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Normal,
        fontSize = 14.sp,
        //lineHeight = 9.52.sp
        lineHeight = 14.sp
    )
}