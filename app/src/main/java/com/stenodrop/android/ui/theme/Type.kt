package com.stenodrop.android.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.sp
import com.stenodrop.android.R

// Besley for display type (headlines, titles) — court-transcript serif identity.
val BesleyFamily = FontFamily(
    Font(R.font.besley_regular, FontWeight.Normal),
    Font(R.font.besley_italic, FontWeight.Normal, FontStyle.Italic),
)

// Courier Prime for transcript body text — monospace, typewriter feel.
val CourierPrimeFamily = FontFamily(
    Font(R.font.courier_prime_regular, FontWeight.Normal),
    Font(R.font.courier_prime_bold, FontWeight.Bold),
)

val StenoDropTypography = Typography(
    headlineLarge = TextStyle(
        fontFamily = BesleyFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 32.sp,
    ),
    headlineMedium = TextStyle(
        fontFamily = BesleyFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 24.sp,
    ),
    titleLarge = TextStyle(
        fontFamily = BesleyFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 20.sp,
    ),
    bodyLarge = TextStyle(
        fontFamily = CourierPrimeFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 16.sp,
        lineHeight = 24.sp,
    ),
    bodyMedium = TextStyle(
        fontFamily = CourierPrimeFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 14.sp,
        lineHeight = 20.sp,
    ),
    labelLarge = TextStyle(
        fontFamily = CourierPrimeFamily,
        fontWeight = FontWeight.Bold,
        fontSize = 14.sp,
    ),
)
