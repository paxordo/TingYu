package de.clio.core.ui

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.FloatingActionButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.contentColorFor
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import de.clio.core.ui.icons.ClioCustomIcons
import kotlinx.coroutines.delay
import de.clio.core.strings.R as StringsR

@Composable
fun PlayButton(
  playing: Boolean,
  fabSize: Dp,
  iconSize: Dp,
  onPlayClick: () -> Unit,
  modifier: Modifier = Modifier,
  sharedElementModifier: Modifier = Modifier,
  containerColor: Color = FloatingActionButtonDefaults.containerColor,
  contentColor: Color = contentColorFor(containerColor),
) {
  // Optimistic toggle so the icon flips immediately on tap without waiting for MediaController IPC,
  // and cleanly resyncs once real state catches up or after a short safety timeout.
  var optimisticPlaying by remember { mutableStateOf<Boolean?>(null) }
  LaunchedEffect(playing, optimisticPlaying) {
    val target = optimisticPlaying ?: return@LaunchedEffect
    if (playing == target) {
      optimisticPlaying = null
    } else {
      delay(700L)
      optimisticPlaying = null
    }
  }
  val displayPlaying = optimisticPlaying ?: playing

  val interactionSource = remember { MutableInteractionSource() }
  val isPressed by interactionSource.collectIsPressedAsState()
  val scale by animateFloatAsState(
    targetValue = if (isPressed) 0.93f else 1f,
    animationSpec = spring(
      dampingRatio = Spring.DampingRatioMediumBouncy,
      stiffness = Spring.StiffnessHigh,
    ),
    label = "playButtonScale",
  )

  FloatingActionButton(
    modifier = modifier
      .size(fabSize)
      .graphicsLayer {
        scaleX = scale
        scaleY = scale
      }
      .then(sharedElementModifier),
    onClick = {
      optimisticPlaying = !displayPlaying
      onPlayClick()
    },
    interactionSource = interactionSource,
    shape = CircleShape,
    containerColor = containerColor,
    contentColor = contentColor,
  ) {
    Icon(
      modifier = Modifier
        .size(iconSize)
        .offset(x = if (displayPlaying) 0.dp else 1.dp),
      imageVector = if (displayPlaying) ClioCustomIcons.RoundedPause else ClioCustomIcons.RoundedPlay,
      contentDescription = stringResource(
        id = if (displayPlaying) {
          StringsR.string.playback_action_pause
        } else {
          StringsR.string.playback_action_play
        },
      ),
    )
  }
}
