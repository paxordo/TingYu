@file:Suppress("ktlint:compose:compositionlocal-allowlist")

package de.clio.core.ui

import android.os.Build
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import de.clio.core.ui.icons.ClioCustomIcons
import kotlinx.coroutines.delay
import de.clio.core.strings.R as StringsR

private val DefaultSuppressGlassRecordingState: State<Boolean> = mutableStateOf(false)

val LocalSuppressGlassRecording = staticCompositionLocalOf<State<Boolean>> {
  DefaultSuppressGlassRecordingState
}

@Stable
class GlassBackdropState(
  internal val graphicsLayer: GraphicsLayer,
) {
  internal var sourcePositionInRoot by mutableStateOf(Offset.Zero)
  internal var hasRecorded by mutableStateOf(false)
}

@Composable
fun rememberGlassBackdropState(): GlassBackdropState {
  val layer = rememberGraphicsLayer()
  return remember(layer) { GlassBackdropState(layer) }
}

/**
 * 保留背景录制扩展接口以维持模块兼容；当前浮岛播放条使用纯净实卡，无需额外离屏录制。
 */
fun Modifier.glassBackdropSource(
  state: GlassBackdropState,
  enabledProvider: () -> Boolean = { true },
): Modifier {
  if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return this
  return this
    .onGloballyPositioned { coords ->
      val pos = coords.positionInRoot()
      if ((pos - state.sourcePositionInRoot).getDistanceSquared() > 0.25f) {
        state.sourcePositionInRoot = pos
      }
    }
    .drawWithContent {
      if (enabledProvider()) {
        state.graphicsLayer.record {
          this@drawWithContent.drawContent()
        }
        state.hasRecorded = true
        drawLayer(state.graphicsLayer)
      } else {
        drawContent()
      }
    }
}

data class FloatingMiniPlayerModel(
  val title: String,
  val chapterName: String,
  val coverUrl: String?,
  val chapterProgress: Float,
  val isPlaying: Boolean,
)

/**
 * 定稿纯净温润浮岛播放条：
 * - 无边框、不透花底的温润卡片底色 + 四周柔和弥散投影
 * - 左侧圆角方形封面 + 中间书名与章节名 + 右侧跟随主题配色的轻盈柔圆播放/暂停键
 */
@Composable
fun FloatingGlassMiniPlayer(
  model: FloatingMiniPlayerModel,
  @Suppress("UNUSED_PARAMETER")
  backdropState: GlassBackdropState?,
  onOpenPlayer: () -> Unit,
  onPlayPauseClick: () -> Unit,
  modifier: Modifier = Modifier,
  @Suppress("UNUSED_PARAMETER")
  onRewindClick: () -> Unit = {},
) {
  val isDark = LocalIsDarkTheme.current
  val surfacePalette = LocalClioSurfacePalette.current

  // Optimistic toggle so play/pause icon flips on the exact frame the user taps
  var optimisticPlaying by remember { mutableStateOf<Boolean?>(null) }
  LaunchedEffect(model.isPlaying, optimisticPlaying) {
    val target = optimisticPlaying ?: return@LaunchedEffect
    if (model.isPlaying == target) {
      optimisticPlaying = null
    } else {
      delay(700L)
      optimisticPlaying = null
    }
  }
  val displayPlaying = optimisticPlaying ?: model.isPlaying

  val cardCorner = 18.dp
  val cardShape = RoundedCornerShape(cardCorner)
  val coverCorner = 10.dp
  val coverShape = RoundedCornerShape(coverCorner)

  val cardBackground = if (isDark) surfacePalette.surfaceHigh else surfacePalette.card
  val primaryTextColor = surfacePalette.onSurface
  val secondaryTextColor = surfacePalette.muted
  val accentColor = MaterialTheme.colorScheme.primary
  val playButtonContainer = accentColor.copy(alpha = if (isDark) 0.20f else 0.12f)

  Box(
    modifier = modifier
      .fillMaxWidth()
      .height(60.dp)
      .softWarmCoverShadow(
        cornerRadius = cardCorner,
        isDark = isDark,
        blurRadius = 12.dp,
        offsetY = 4.dp,
        lightAlpha = 0.11f,
        darkAlpha = 0.34f,
      )
      .clip(cardShape)
      .background(cardBackground)
      .clickable(onClick = onOpenPlayer),
  ) {
    Row(
      modifier = Modifier
        .fillMaxSize()
        .padding(horizontal = 10.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      AsyncImage(
        model = model.coverUrl,
        contentDescription = model.title,
        contentScale = ContentScale.Crop,
        error = painterResource(id = R.drawable.album_art),
        fallback = painterResource(id = R.drawable.album_art),
        modifier = Modifier
          .size(42.dp)
          .softWarmCoverShadow(
            cornerRadius = coverCorner,
            isDark = isDark,
            blurRadius = 4.dp,
            offsetY = 1.dp,
            lightAlpha = 0.09f,
          )
          .clip(coverShape)
          .background(surfacePalette.surfaceHigh),
      )

      Column(
        modifier = Modifier.weight(1f),
        verticalArrangement = Arrangement.spacedBy(1.5.dp),
      ) {
        Text(
          text = model.title,
          color = primaryTextColor,
          fontSize = 14.5.sp,
          fontWeight = FontWeight.SemiBold,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
        Text(
          text = model.chapterName,
          color = secondaryTextColor,
          fontSize = 12.sp,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
      }

      val playInteraction = remember { MutableInteractionSource() }
      val playPressed by playInteraction.collectIsPressedAsState()
      val playScale by animateFloatAsState(
        targetValue = if (playPressed) 0.92f else 1f,
        animationSpec = spring(
          dampingRatio = Spring.DampingRatioMediumBouncy,
          stiffness = Spring.StiffnessHigh,
        ),
        label = "mini_play_scale",
      )
      Box(
        modifier = Modifier
          .size(40.dp)
          .graphicsLayer {
            scaleX = playScale
            scaleY = playScale
          }
          .clip(CircleShape)
          .background(playButtonContainer)
          .clickable(
            interactionSource = playInteraction,
            indication = ripple(bounded = true),
            onClick = {
              optimisticPlaying = !displayPlaying
              onPlayPauseClick()
            },
          ),
        contentAlignment = Alignment.Center,
      ) {
        Icon(
          imageVector = if (displayPlaying) ClioCustomIcons.RoundedPause else ClioCustomIcons.RoundedPlay,
          contentDescription = stringResource(
            if (displayPlaying) StringsR.string.mini_player_pause else StringsR.string.mini_player_play,
          ),
          tint = accentColor,
          modifier = Modifier
            .size(19.dp)
            .offset(x = if (displayPlaying) 0.dp else 0.9.dp),
        )
      }
    }
  }
}
