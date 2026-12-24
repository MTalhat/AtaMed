package com.talha.atamed.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.talha.atamed.R

@OptIn(ExperimentalTextApi::class)
val AtaMedFontFamily: FontFamily = FontFamily(
    Font(
        resId = R.font.plus_jakarta_sans,
        weight = FontWeight.Normal,
        variationSettings = FontVariation.Settings(FontVariation.weight(400)),
    ),
    Font(
        resId = R.font.plus_jakarta_sans,
        weight = FontWeight.Medium,
        variationSettings = FontVariation.Settings(FontVariation.weight(500)),
    ),
    Font(
        resId = R.font.plus_jakarta_sans,
        weight = FontWeight.SemiBold,
        variationSettings = FontVariation.Settings(FontVariation.weight(600)),
    ),
    Font(
        resId = R.font.plus_jakarta_sans,
        weight = FontWeight.Bold,
        variationSettings = FontVariation.Settings(FontVariation.weight(700)),
    ),
)

val AtaMedTypography: Typography = Typography(
    displayLarge = TextStyle(fontFamily = AtaMedFontFamily, fontWeight = FontWeight.Bold, fontSize = 56.sp, fontFeatureSettings = "tnum"),
    headlineLarge = TextStyle(fontFamily = AtaMedFontFamily, fontWeight = FontWeight.Bold, fontSize = 26.sp, letterSpacing = (-0.5).sp),
    headlineSmall = TextStyle(fontFamily = AtaMedFontFamily, fontWeight = FontWeight.Bold, fontSize = 21.sp, letterSpacing = (-0.3).sp),
    titleMedium = TextStyle(fontFamily = AtaMedFontFamily, fontWeight = FontWeight.SemiBold, fontSize = 15.sp, lineHeight = 19.sp),
    titleSmall = TextStyle(fontFamily = AtaMedFontFamily, fontWeight = FontWeight.SemiBold, fontSize = 13.sp, lineHeight = 17.sp),
    bodyMedium = TextStyle(fontFamily = AtaMedFontFamily, fontWeight = FontWeight.Normal, fontSize = 13.sp, lineHeight = 18.sp),
    bodySmall = TextStyle(fontFamily = AtaMedFontFamily, fontWeight = FontWeight.Normal, fontSize = 11.5.sp, lineHeight = 15.sp),
    labelMedium = TextStyle(fontFamily = AtaMedFontFamily, fontWeight = FontWeight.SemiBold, fontSize = 11.sp, letterSpacing = 0.5.sp),
    labelSmall = TextStyle(fontFamily = AtaMedFontFamily, fontWeight = FontWeight.Medium, fontSize = 10.5.sp),
)

fun tabularStyle(
    fontSize: androidx.compose.ui.unit.TextUnit,
    fontWeight: FontWeight = FontWeight.Medium,
    letterSpacing: androidx.compose.ui.unit.TextUnit = 0.sp,
): TextStyle = TextStyle(
    fontFamily = AtaMedFontFamily,
    fontSize = fontSize,
    fontWeight = fontWeight,
    letterSpacing = letterSpacing,
    fontFeatureSettings = "tnum",
)
