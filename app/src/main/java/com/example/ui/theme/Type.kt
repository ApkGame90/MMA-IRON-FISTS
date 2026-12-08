package com.example.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.example.R

val OswaldFontFamily = FontFamily(Font(R.font.oswald, FontWeight.Bold))
val InterFontFamily = FontFamily(Font(R.font.inter, FontWeight.Normal))
val VazirmatnFontFamily = FontFamily(Font(R.font.vazirmatn, FontWeight.Normal))

fun buildAppTypography(isPersian: Boolean): Typography {
  val displayFamily = if (isPersian) VazirmatnFontFamily else OswaldFontFamily
  val bodyFamily = if (isPersian) VazirmatnFontFamily else InterFontFamily

  return Typography(
    displayLarge = TextStyle(
      fontFamily = displayFamily,
      fontWeight = FontWeight.Black,
      fontSize = 36.sp,
      lineHeight = 42.sp,
      letterSpacing = if (isPersian) 0.sp else 1.5.sp,
    ),
    headlineLarge = TextStyle(
      fontFamily = displayFamily,
      fontWeight = FontWeight.Bold,
      fontSize = 26.sp,
      lineHeight = 32.sp,
      letterSpacing = if (isPersian) 0.sp else 1.sp,
    ),
    headlineMedium = TextStyle(
      fontFamily = displayFamily,
      fontWeight = FontWeight.Bold,
      fontSize = 20.sp,
      lineHeight = 26.sp,
      letterSpacing = if (isPersian) 0.sp else 0.75.sp,
    ),
    titleLarge = TextStyle(
      fontFamily = displayFamily,
      fontWeight = FontWeight.SemiBold,
      fontSize = 18.sp,
      lineHeight = 24.sp,
    ),
    titleMedium = TextStyle(
      fontFamily = bodyFamily,
      fontWeight = FontWeight.SemiBold,
      fontSize = 15.sp,
      lineHeight = 20.sp,
    ),
    bodyLarge = TextStyle(
      fontFamily = bodyFamily,
      fontWeight = FontWeight.Normal,
      fontSize = 14.sp,
      lineHeight = 20.sp,
    ),
    bodyMedium = TextStyle(
      fontFamily = bodyFamily,
      fontWeight = FontWeight.Normal,
      fontSize = 12.sp,
      lineHeight = 16.sp,
    ),
    labelLarge = TextStyle(
      fontFamily = displayFamily,
      fontWeight = FontWeight.Bold,
      fontSize = 13.sp,
      lineHeight = 16.sp,
      letterSpacing = if (isPersian) 0.sp else 0.8.sp,
    ),
    labelSmall = TextStyle(
      fontFamily = bodyFamily,
      fontWeight = FontWeight.Medium,
      fontSize = 10.sp,
      lineHeight = 13.sp,
    ),
  )
}
