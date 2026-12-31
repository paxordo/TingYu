package de.clio.core.ui

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialExpressiveTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.ProvidableCompositionLocal
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.movableContentOf
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import de.clio.core.data.AccentPalette
import de.clio.core.data.DarkSchedule
import de.clio.core.data.DarkSurfaceTheme
import de.clio.core.data.LightSurfaceTheme
import de.clio.core.data.ThemeColor
import de.clio.core.data.ThemeMode
import java.time.LocalTime

val VoiceBlue = Color(0xFF2B5B7C)

val WarmPaperBackground = Color(0xFFF6F2EA)
val WarmPaperSurface = Color(0xFFF6F2EA)
val WarmPaperCard = Color(0xFFFBF9F4)
val WarmPaperSurfaceHigh = Color(0xFFEEE8DC)
val WarmPaperSurfaceHighest = Color(0xFFEAE3D5)
val WarmPaperInk = Color(0xFF26211B)
val WarmPaperMuted = Color(0xFF786F64)
val WarmPaperOutline = Color(0xFFDCD3C4)

val NightFogBackground = Color(0xFF0E131A)
val NightFogSurface = Color(0xFF0E131A)
val NightFogCard = Color(0xFF161C26)
val NightFogSurfaceHigh = Color(0xFF1E2633)
val NightFogSurfaceHighest = Color(0xFF222B39)
val NightFogText = Color(0xFFEFF3F8)
val NightFogMuted = Color(0xFF8895A8)
val NightFogOutline = Color(0xFF253040)

data class ClioSurfacePalette(
  val background: Color,
  val surfaceDim: Color,
  val card: Color,
  val surfaceHigh: Color,
  val surfaceHighest: Color,
  val onSurface: Color,
  val muted: Color,
  val outline: Color,
  val playBg: Color,
  val playFg: Color,
  val playerGradientTop: Color,
  val playerGradientBottom: Color,
)

fun LightSurfaceTheme.surfacePalette(): ClioSurfacePalette = when (this) {
  LightSurfaceTheme.WarmPaper -> ClioSurfacePalette(
    background = Color(0xFFF6F2EA),
    surfaceDim = Color(0xFFEEE8DC),
    card = Color(0xFFFBF9F4),
    surfaceHigh = Color(0xFFEEE8DC),
    surfaceHighest = Color(0xFFEAE3D5),
    onSurface = Color(0xFF26211B),
    muted = Color(0xFF786F64),
    outline = Color(0xFFDCD3C4),
    playBg = Color(0xFF26211B),
    playFg = Color(0xFFFAF7F2),
    playerGradientTop = Color(0xFFF7F2E8),
    playerGradientBottom = Color(0xFFEFE8DB),
  )
  LightSurfaceTheme.PorcelainGray -> ClioSurfacePalette(
    background = Color(0xFFF5F6F8),
    surfaceDim = Color(0xFFEDF0F4),
    card = Color(0xFFFFFFFF),
    surfaceHigh = Color(0xFFEDF0F4),
    surfaceHighest = Color(0xFFE8EBEF),
    onSurface = Color(0xFF1D222B),
    muted = Color(0xFF6E7785),
    outline = Color(0xFFD9DEE6),
    playBg = Color(0xFF1D222B),
    playFg = Color(0xFFFFFFFF),
    playerGradientTop = Color(0xFFF8F9FB),
    playerGradientBottom = Color(0xFFEDF0F4),
  )
  LightSurfaceTheme.SageMist -> ClioSurfacePalette(
    background = Color(0xFFEDF3EE),
    surfaceDim = Color(0xFFE2ECE4),
    card = Color(0xFFF7FBF8),
    surfaceHigh = Color(0xFFE2ECE4),
    surfaceHighest = Color(0xFFDCE8DF),
    onSurface = Color(0xFF213026),
    muted = Color(0xFF5F7365),
    outline = Color(0xFFC8DACB),
    playBg = Color(0xFF213026),
    playFg = Color(0xFFF5FAF6),
    playerGradientTop = Color(0xFFEFF5F0),
    playerGradientBottom = Color(0xFFE3ECE5),
  )
}

fun DarkSurfaceTheme.surfacePalette(): ClioSurfacePalette = when (this) {
  DarkSurfaceTheme.DeepFogBlue -> ClioSurfacePalette(
    background = Color(0xFF0E131A),
    surfaceDim = Color(0xFF0B1016),
    card = Color(0xFF161C26),
    surfaceHigh = Color(0xFF1E2633),
    surfaceHighest = Color(0xFF222B39),
    onSurface = Color(0xFFEFF3F8),
    muted = Color(0xFF8895A8),
    outline = Color(0xFF253040),
    playBg = Color(0xFFEEF2F7),
    playFg = Color(0xFF101620),
    playerGradientTop = Color(0xFF16202D),
    playerGradientBottom = Color(0xFF0E141D),
  )
  DarkSurfaceTheme.WarmCharcoal -> ClioSurfacePalette(
    background = Color(0xFF1A1816),
    surfaceDim = Color(0xFF141210),
    card = Color(0xFF23201D),
    surfaceHigh = Color(0xFF2B2723),
    surfaceHighest = Color(0xFF312D28),
    onSurface = Color(0xFFEFE9E0),
    muted = Color(0xFF9C9387),
    outline = Color(0xFF3B352E),
    playBg = Color(0xFFEFE9E0),
    playFg = Color(0xFF1B1815),
    playerGradientTop = Color(0xFF25211D),
    playerGradientBottom = Color(0xFF181614),
  )
  DarkSurfaceTheme.PineMistGreen -> ClioSurfacePalette(
    background = Color(0xFF0F1916),
    surfaceDim = Color(0xFF0B1310),
    card = Color(0xFF162420),
    surfaceHigh = Color(0xFF1C2D28),
    surfaceHighest = Color(0xFF22342E),
    onSurface = Color(0xFFE9F2EE),
    muted = Color(0xFF87A097),
    outline = Color(0xFF263B34),
    playBg = Color(0xFFE9F2EE),
    playFg = Color(0xFF0E1916),
    playerGradientTop = Color(0xFF162622),
    playerGradientBottom = Color(0xFF0E1916),
  )
  DarkSurfaceTheme.SoftGraphite -> ClioSurfacePalette(
    background = Color(0xFF141518),
    surfaceDim = Color(0xFF101114),
    card = Color(0xFF1D1F24),
    surfaceHigh = Color(0xFF25282F),
    surfaceHighest = Color(0xFF2B2E36),
    onSurface = Color(0xFFECEEF2),
    muted = Color(0xFF8F94A0),
    outline = Color(0xFF323640),
    playBg = Color(0xFFECEEF2),
    playFg = Color(0xFF141518),
    playerGradientTop = Color(0xFF1F2127),
    playerGradientBottom = Color(0xFF141518),
  )
}

val LocalIsDarkTheme: ProvidableCompositionLocal<Boolean> = compositionLocalOf { false }
val LocalLightSurfaceTheme: ProvidableCompositionLocal<LightSurfaceTheme> =
  compositionLocalOf { LightSurfaceTheme.WarmPaper }
val LocalDarkSurfaceTheme: ProvidableCompositionLocal<DarkSurfaceTheme> =
  compositionLocalOf { DarkSurfaceTheme.DeepFogBlue }
val LocalClioSurfacePalette: ProvidableCompositionLocal<ClioSurfacePalette> =
  compositionLocalOf { LightSurfaceTheme.WarmPaper.surfacePalette() }

fun resolveIsDarkTheme(
  themeMode: ThemeMode,
  darkSchedule: DarkSchedule,
  isSystemDark: Boolean,
  now: LocalTime = LocalTime.now(),
): Boolean = when (themeMode) {
  ThemeMode.Light -> false
  ThemeMode.FollowSystem, ThemeMode.Dynamic -> isSystemDark
  ThemeMode.Scheduled -> darkSchedule.isDarkAt(now)
  else -> true
}

fun AccentPalette.accentColor(isDark: Boolean): Color = when (this) {
  AccentPalette.InkBlue -> if (isDark) Color(0xFF7CB2D9) else Color(0xFF2B5B7C)
  AccentPalette.WarmTea -> if (isDark) Color(0xFFD9A782) else Color(0xFF8A5A3B)
  AccentPalette.PineGreen -> if (isDark) Color(0xFF7FB69E) else Color(0xFF2D6A5B)
  AccentPalette.TwilightPlum -> if (isDark) Color(0xFFC09FD6) else Color(0xFF6B4E7C)
  AccentPalette.Terracotta -> if (isDark) Color(0xFFE29280) else Color(0xFF9E4B3B)
}

private fun AccentPalette.onAccentColor(isDark: Boolean): Color =
  if (isDark) Color(0xFF0E131A) else Color(0xFFFBF9F4)

private fun AccentPalette.containerColor(isDark: Boolean): Color = when (this) {
  AccentPalette.InkBlue -> if (isDark) Color(0xFF1B3042) else Color(0xFFDDE9F2)
  AccentPalette.WarmTea -> if (isDark) Color(0xFF33251B) else Color(0xFFF0E3D7)
  AccentPalette.PineGreen -> if (isDark) Color(0xFF1A312A) else Color(0xFFDCECE5)
  AccentPalette.TwilightPlum -> if (isDark) Color(0xFF2C2235) else Color(0xFFEAE1F0)
  AccentPalette.Terracotta -> if (isDark) Color(0xFF38211D) else Color(0xFFF3DFDA)
}

private fun AccentPalette.onContainerColor(isDark: Boolean): Color =
  if (isDark) Color(0xFFE8ECF2) else Color(0xFF26211B)

private fun buildClioColorScheme(
  isDark: Boolean,
  surfacePalette: ClioSurfacePalette,
  accentPalette: AccentPalette,
): ColorScheme {
  val primary = accentPalette.accentColor(isDark)
  val onPrimary = accentPalette.onAccentColor(isDark)
  val primaryContainer = accentPalette.containerColor(isDark)
  val onPrimaryContainer = accentPalette.onContainerColor(isDark)

  return if (isDark) {
    darkColorScheme(
      primary = primary,
      onPrimary = onPrimary,
      primaryContainer = primaryContainer,
      onPrimaryContainer = onPrimaryContainer,
      secondary = primary.copy(alpha = 0.85f),
      onSecondary = onPrimary,
      secondaryContainer = primaryContainer,
      onSecondaryContainer = onPrimaryContainer,
      tertiary = primary,
      onTertiary = onPrimary,
      background = surfacePalette.background,
      onBackground = surfacePalette.onSurface,
      surface = surfacePalette.background,
      onSurface = surfacePalette.onSurface,
      surfaceVariant = surfacePalette.surfaceHigh,
      onSurfaceVariant = surfacePalette.muted,
      surfaceDim = surfacePalette.surfaceDim,
      surfaceBright = surfacePalette.surfaceHighest,
      surfaceContainerLowest = surfacePalette.surfaceDim,
      surfaceContainerLow = surfacePalette.card,
      surfaceContainer = surfacePalette.card,
      surfaceContainerHigh = surfacePalette.surfaceHigh,
      surfaceContainerHighest = surfacePalette.surfaceHighest,
      outline = surfacePalette.muted.copy(alpha = 0.45f),
      outlineVariant = surfacePalette.outline,
      error = Color(0xFFE58A82),
      onError = Color(0xFF2B0F0D),
      errorContainer = Color(0xFF3F2020),
      onErrorContainer = Color(0xFFF7D6D3),
    )
  } else {
    lightColorScheme(
      primary = primary,
      onPrimary = onPrimary,
      primaryContainer = primaryContainer,
      onPrimaryContainer = onPrimaryContainer,
      secondary = primary.copy(alpha = 0.85f),
      onSecondary = onPrimary,
      secondaryContainer = primaryContainer,
      onSecondaryContainer = onPrimaryContainer,
      tertiary = primary,
      onTertiary = onPrimary,
      background = surfacePalette.background,
      onBackground = surfacePalette.onSurface,
      surface = surfacePalette.background,
      onSurface = surfacePalette.onSurface,
      surfaceVariant = surfacePalette.surfaceHigh,
      onSurfaceVariant = surfacePalette.muted,
      surfaceDim = surfacePalette.surfaceDim,
      surfaceBright = surfacePalette.card,
      surfaceContainerLowest = Color(0xFFFFFFFF),
      surfaceContainerLow = surfacePalette.card,
      surfaceContainer = surfacePalette.card,
      surfaceContainerHigh = surfacePalette.surfaceHigh,
      surfaceContainerHighest = surfacePalette.surfaceHighest,
      outline = surfacePalette.muted.copy(alpha = 0.45f),
      outlineVariant = surfacePalette.outline,
      error = Color(0xFFB34036),
      onError = Color(0xFFFBF9F4),
      errorContainer = Color(0xFFF4DFDC),
      onErrorContainer = Color(0xFF4F1813),
    )
  }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun ClioTheme(
  themeMode: ThemeMode = ThemeMode.FollowSystem,
  @Suppress("UNUSED_PARAMETER")
  themeColor: ThemeColor = ThemeColor(),
  darkSchedule: DarkSchedule = DarkSchedule.Default,
  lightSurfaceTheme: LightSurfaceTheme = LightSurfaceTheme.WarmPaper,
  darkSurfaceTheme: DarkSurfaceTheme = DarkSurfaceTheme.DeepFogBlue,
  accentPalette: AccentPalette = AccentPalette.InkBlue,
  resolvedDarkOverride: Boolean? = null,
  content: @Composable () -> Unit,
) {
  val systemDark = isSystemInDarkTheme()
  val darkTheme = resolvedDarkOverride ?: resolveIsDarkTheme(
    themeMode = themeMode,
    darkSchedule = darkSchedule,
    isSystemDark = systemDark,
  )
  val surfacePalette = remember(darkTheme, lightSurfaceTheme, darkSurfaceTheme) {
    if (darkTheme) darkSurfaceTheme.surfacePalette() else lightSurfaceTheme.surfacePalette()
  }
  val scheme = remember(darkTheme, surfacePalette, accentPalette) {
    buildClioColorScheme(
      isDark = darkTheme,
      surfacePalette = surfacePalette,
      accentPalette = accentPalette,
    )
  }
  val themedContent = remember(content) {
    movableContentOf {
      content()
    }
  }

  CompositionLocalProvider(
    LocalIsDarkTheme provides darkTheme,
    LocalLightSurfaceTheme provides lightSurfaceTheme,
    LocalDarkSurfaceTheme provides darkSurfaceTheme,
    LocalClioSurfacePalette provides surfacePalette,
  ) {
    MaterialExpressiveTheme(colorScheme = scheme) {
      themedContent()
    }
  }
}
