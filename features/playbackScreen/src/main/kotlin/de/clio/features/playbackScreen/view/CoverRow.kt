package de.clio.features.playbackScreen.view

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.isSpecified
import androidx.compose.ui.unit.min
import de.clio.core.data.BookId

@Composable
internal fun CoverRow(
  bookId: BookId,
  cover: String?,
  onPlayClick: () -> Unit,
  onSwipeDownToClose: () -> Unit,
  modifier: Modifier = Modifier,
  contentAlignment: Alignment = Alignment.Center,
) {
  val density = LocalDensity.current
  val dismissThresholdPx = with(density) { 80.dp.toPx() }
  var rawDragOffset by remember { mutableFloatStateOf(0f) }
  val animatedDragOffset by animateFloatAsState(
    targetValue = rawDragOffset,
    animationSpec = spring(),
    label = "cover_swipe_down_offset",
  )

  BoxWithConstraints(
    modifier = modifier
      .pointerInput(onSwipeDownToClose) {
        detectVerticalDragGestures(
          onDragStart = { rawDragOffset = 0f },
          onDragCancel = { rawDragOffset = 0f },
          onDragEnd = {
            if (rawDragOffset >= dismissThresholdPx) {
              rawDragOffset = 0f
              onSwipeDownToClose()
            } else {
              rawDragOffset = 0f
            }
          },
          onVerticalDrag = { change, dragAmount ->
            if (dragAmount > 0f || rawDragOffset > 0f) {
              change.consume()
              rawDragOffset = (rawDragOffset + dragAmount).coerceIn(0f, dismissThresholdPx * 1.8f)
            }
          },
        )
      },
    contentAlignment = contentAlignment,
  ) {
    val squareModifier = if (maxHeight.isSpecified && maxWidth.isSpecified && maxHeight.value > 0 && maxWidth.value > 0) {
      val side = min(maxWidth, maxHeight)
      Modifier.size(side)
    } else {
      Modifier
    }

    Box(
      modifier = squareModifier.graphicsLayer {
        translationY = animatedDragOffset * 0.45f
        val scale = (1f - (animatedDragOffset / (dismissThresholdPx * 8f))).coerceIn(0.92f, 1f)
        scaleX = scale
        scaleY = scale
      },
    ) {
      Cover(
        bookId = bookId,
        onDoubleClick = onPlayClick,
        cover = cover,
      )
    }
  }
}
