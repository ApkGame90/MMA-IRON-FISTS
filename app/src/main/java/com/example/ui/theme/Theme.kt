package com.example.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection

private val IronFistsColorScheme =
  darkColorScheme(
    primary = CrimsonPrimary,
    onPrimary = Color.White,
    primaryContainer = CrimsonDark,
    onPrimaryContainer = Color.White,
    secondary = ChampionshipGold,
    onSecondary = IronBlack,
    secondaryContainer = GunmetalCard,
    onSecondaryContainer = SteelSilver,
    tertiary = StaminaCyan,
    background = IronBlack,
    onBackground = Color.White,
    surface = ObsidianSurface,
    onSurface = Color.White,
    surfaceVariant = SteelSurface,
    onSurfaceVariant = SteelSilver,
    outline = MetallicBorder,
    error = DangerRed,
    onError = Color.White,
  )

@Composable
fun MmaIronFistsTheme(
  isPersian: Boolean = false,
  content: @Composable () -> Unit,
) {
  val layoutDirection = if (isPersian) LayoutDirection.Rtl else LayoutDirection.Ltr
  CompositionLocalProvider(LocalLayoutDirection provides layoutDirection) {
    MaterialTheme(
      colorScheme = IronFistsColorScheme,
      typography = buildAppTypography(isPersian),
      content = content,
    )
  }
}
