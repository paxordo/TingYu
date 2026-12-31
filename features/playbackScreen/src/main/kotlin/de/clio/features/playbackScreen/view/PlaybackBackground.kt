package de.clio.features.playbackScreen.view

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import de.clio.core.data.LightSurfaceTheme
import de.clio.core.ui.ClioSurfacePalette
import de.clio.core.ui.rememberCoverAtmosphereColors
import de.clio.core.ui.surfacePalette

internal data class PlaybackSkinPalette(
  val text: Color,
  val muted: Color,
  val track: Color,
  val fill: Color,
  val accent: Color,
  val playBg: Color,
  val playFg: Color,
)

internal fun resolvePlaybackSkinPalette(
  isDarkTheme: Boolean,
  surfacePalette: ClioSurfacePalette,
  accentColor: Color,
): PlaybackSkinPalette {
  return PlaybackSkinPalette(
    text = surfacePalette.onSurface,
    muted = surfacePalette.muted,
    track = surfacePalette.onSurface.copy(alpha = if (isDarkTheme) 0.18f else 0.14f),
    fill = accentColor,
    accent = accentColor,
    playBg = surfacePalette.playBg,
    playFg = surfacePalette.playFg,
  )
}

internal val LocalPlaybackSkinPalette = compositionLocalOf {
  resolvePlaybackSkinPalette(
    isDarkTheme = false,
    surfacePalette = LightSurfaceTheme.WarmPaper.surfacePalette(),
    accentColor = Color(0xFF2D6A5B),
  )
}

@Composable
internal fun PlaybackBackground(
  cover: String?,
  isDarkTheme: Boolean,
  surfacePalette: ClioSurfacePalette,
  enableCoverMist: Boolean,
) {
  val dominantColors = rememberCoverAtmosphereColors(
    coverUrl = cover,
    enabled = enableCoverMist,
  )

  val baseGradient = Brush.verticalGradient(
    colors = listOf(surfacePalette.playerGradientTop, surfacePalette.playerGradientBottom),
  )

  if (!enableCoverMist) {
    Box(
      modifier = Modifier
        .fillMaxSize()
        .background(baseGradient),
    )
  } else if (!isDarkTheme) {
    // 命中缓存时第 1 帧直接上色；未命中时从透明平滑浮现，绝不闪烁无关默认色
    val targetMist1 = dominantColors.getOrNull(0)?.copy(alpha = 0.34f) ?: Color.Transparent
    val targetMist2 = (dominantColors.getOrNull(1) ?: dominantColors.getOrNull(0))
      ?.copy(alpha = 0.14f) ?: Color.Transparent
    val mistColor1 by animateColorAsState(
      targetValue = targetMist1,
      animationSpec = tween(320),
      label = "day_cover_mist_1",
    )
    val mistColor2 by animateColorAsState(
      targetValue = targetMist2,
      animationSpec = tween(320),
      label = "day_cover_mist_2",
    )
    Box(
      modifier = Modifier
        .fillMaxSize()
        .background(baseGradient)
        .drawBehind {
          if (mistColor1.alpha > 0.005f) {
            drawRect(
              brush = Brush.radialGradient(
                colors = listOf(mistColor1, mistColor2, Color.Transparent),
                center = Offset(size.width * 0.5f, size.height * 0.24f),
                radius = size.width * 1.02f,
              ),
            )
          }
        },
    )
  } else {
    val targetMist1 = dominantColors.getOrNull(0)?.copy(alpha = 0.44f) ?: Color.Transparent
    val targetMist2 = (dominantColors.getOrNull(1) ?: dominantColors.getOrNull(0))
      ?.copy(alpha = 0.20f) ?: Color.Transparent
    val mistColor1 by animateColorAsState(
      targetValue = targetMist1,
      animationSpec = tween(320),
      label = "night_cover_mist_1",
    )
    val mistColor2 by animateColorAsState(
      targetValue = targetMist2,
      animationSpec = tween(320),
      label = "night_cover_mist_2",
    )
    Box(
      modifier = Modifier
        .fillMaxSize()
        .background(baseGradient)
        .drawBehind {
          if (mistColor1.alpha > 0.005f) {
            drawRect(
              brush = Brush.radialGradient(
                colors = listOf(mistColor1, mistColor2, Color.Transparent),
                center = Offset(size.width * 0.5f, size.height * 0.25f),
                radius = size.width * 1.0f,
              ),
            )
          }
        },
    )
  }
}
