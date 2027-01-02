package com.gympr.app.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.font.*
import androidx.compose.ui.unit.sp
import com.gympr.app.R

@OptIn(ExperimentalTextApi::class)
val Athletic = FontFamily(
    *listOf(400, 500, 600, 700, 800).map { weight ->
        Font(R.font.dm_sans, weight = FontWeight(weight),
            variationSettings = FontVariation.Settings(FontVariation.weight(weight)))
    }.toTypedArray()
)

fun brandType(size: Int, weight: Int = 400, leading: Int = size + 6, spacing: Float = -0.2f) =
    TextStyle(fontFamily = Athletic, fontWeight = FontWeight(weight),
        fontSize = size.sp, lineHeight = leading.sp, letterSpacing = spacing.sp)

fun type(size: Int, weight: Int = 400, leading: Int = size + 6, spacing: Float = 0f) =
    TextStyle(fontFamily = FontFamily.SansSerif, fontWeight = FontWeight(weight),
        fontSize = size.sp, lineHeight = leading.sp, letterSpacing = spacing.sp)

val GymprTypography = Typography(
    headlineLarge = type(26, 500, 32, -.5f),
    headlineMedium = type(24, 500, 30, -.4f),
    headlineSmall = type(21, 500, 28, -.3f),
    titleLarge = type(19, 500, 24, -.25f),
    titleMedium = type(16, 500, 22),
    bodyLarge = type(16, 400, 24),
    bodyMedium = type(15, 400, 20),
    bodySmall = type(13, 400, 18),
    labelLarge = type(15, 500, 20),
    labelMedium = type(12, 500, 16),
    labelSmall = type(12, 400, 16)
)
