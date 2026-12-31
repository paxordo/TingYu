package de.clio.features.playbackScreen.view

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChanged
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import de.clio.core.ui.formatTime
import de.clio.core.ui.icons.ClioIcons
import kotlinx.coroutines.delay
import kotlin.time.Duration
import kotlin.time.Duration.Companion.milliseconds
import de.clio.core.strings.R as StringsR

@Composable
internal fun ChapterTitleHeader(
  bookTitle: String,
  chapterName: String?,
  hasChapters: Boolean,
  onToggleChapters: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val palette = LocalPlaybackSkinPalette.current
  val displayChapter = chapterName?.takeIf { it.isNotBlank() } ?: bookTitle
  val showBookTitle = bookTitle.isNotBlank() && bookTitle != displayChapter

  Column(
    horizontalAlignment = Alignment.CenterHorizontally,
    modifier = modifier
      .fillMaxWidth()
      .padding(horizontal = 24.dp),
  ) {
    if (showBookTitle) {
      Text(
        text = bookTitle,
        style = MaterialTheme.typography.bodySmall.copy(
          fontSize = 13.sp,
          fontWeight = FontWeight.Normal,
        ),
        color = palette.muted,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        textAlign = TextAlign.Center,
      )
      Spacer(modifier = Modifier.height(3.dp))
    }

    Row(
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.Center,
      modifier = Modifier
        .clip(RoundedCornerShape(10.dp))
        .then(
          if (hasChapters) {
            Modifier.clickable(
              interactionSource = remember { MutableInteractionSource() },
              indication = null,
              onClick = onToggleChapters,
            )
          } else {
            Modifier
          },
        )
        .padding(horizontal = 10.dp, vertical = 5.dp),
    ) {
      Text(
        text = displayChapter,
        style = MaterialTheme.typography.titleMedium.copy(
          fontSize = 17.5.sp,
          fontWeight = FontWeight.SemiBold,
        ),
        color = palette.text,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        textAlign = TextAlign.Center,
        modifier = Modifier.weight(1f, fill = false),
      )
      if (hasChapters) {
        Spacer(modifier = Modifier.width(3.dp))
        Icon(
          imageVector = ClioIcons.ChevronRight,
          contentDescription = stringResource(StringsR.string.playback_action_open_chapters),
          tint = palette.muted.copy(alpha = 0.72f),
          modifier = Modifier.size(18.dp),
        )
      }
    }
  }
}

@Composable
internal fun ChapterSliderBar(
  duration: Duration,
  playedTime: Duration,
  bookmarkFractions: List<Float>,
  onSeek: (Duration) -> Unit,
  modifier: Modifier = Modifier,
) {
  val palette = LocalPlaybackSkinPalette.current
  val fillColor = palette.fill
  val labelColor = palette.muted
  val trackBackgroundColor = palette.track
  val bookmarkDotColor = palette.fill.copy(alpha = 0.78f)
  val bookmarkDotOnFillColor = palette.playFg.copy(alpha = 0.88f)

  val durationMs = duration.inWholeMilliseconds.coerceAtLeast(0L)
  val playedMs = playedTime.inWholeMilliseconds.coerceIn(0L, durationMs)
  val currentOnSeek by rememberUpdatedState(onSeek)

  var isInteracting by remember { mutableStateOf(false) }
  var dragFraction by remember { mutableFloatStateOf(0f) }
  var pendingSeekFraction by remember { mutableStateOf<Float?>(null) }

  // Clear pending hold once playback position catches up or after a short safety timeout
  LaunchedEffect(playedMs, pendingSeekFraction) {
    val target = pendingSeekFraction ?: return@LaunchedEffect
    if (durationMs > 0L) {
      val actualFraction = playedMs.toFloat() / durationMs.toFloat()
      if (kotlin.math.abs(actualFraction - target) < 0.025f) {
        pendingSeekFraction = null
        return@LaunchedEffect
      }
    }
    delay(450)
    pendingSeekFraction = null
  }

  val liveFraction = if (durationMs > 0L) {
    (playedMs.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f)
  } else {
    0f
  }

  val targetFraction = when {
    isInteracting -> dragFraction
    pendingSeekFraction != null -> pendingSeekFraction!!
    else -> liveFraction
  }

  val animatedProgress by animateFloatAsState(
    targetValue = targetFraction,
    animationSpec = tween(durationMillis = 120),
    label = "chapter_progress",
  )
  val displayProgress = if (isInteracting) dragFraction else animatedProgress

  val currentDisplayTimeMs = when {
    isInteracting -> (durationMs * dragFraction.toDouble()).toLong().coerceIn(0L, durationMs)
    pendingSeekFraction != null -> (durationMs * pendingSeekFraction!!.toDouble()).toLong().coerceIn(0L, durationMs)
    else -> playedMs
  }

  val trackHeight by animateDpAsState(
    targetValue = if (isInteracting) 8.dp else 5.5.dp,
    animationSpec = tween(durationMillis = 140),
    label = "chapter_track_thickness",
  )

  Box(
    modifier = modifier
      .fillMaxWidth()
      .padding(horizontal = 24.dp),
  ) {
    Column(modifier = Modifier.fillMaxWidth()) {
      Spacer(modifier = Modifier.height(10.dp))

      Box(
        modifier = Modifier
          .fillMaxWidth()
          .height(8.dp),
        contentAlignment = Alignment.Center,
      ) {
        Canvas(
          modifier = Modifier
            .fillMaxWidth()
            .height(trackHeight),
        ) {
          val h = size.height
          val radius = CornerRadius(h / 2f, h / 2f)
          val fillWidth = (size.width * displayProgress).coerceIn(0f, size.width)
          val capsulePath = Path().apply {
            addRoundRect(
              RoundRect(
                left = 0f,
                top = 0f,
                right = size.width,
                bottom = h,
                cornerRadius = radius,
              ),
            )
          }
          clipPath(capsulePath) {
            drawRect(color = trackBackgroundColor)
            if (fillWidth > 0f) {
              drawRoundRect(
                color = fillColor,
                topLeft = Offset(fillWidth - size.width, 0f),
                size = Size(size.width, h),
                cornerRadius = radius,
              )
            }
          }
          if (bookmarkFractions.isNotEmpty()) {
            val dotRadius = 3.2.dp.toPx()
            val centerY = h / 2f
            bookmarkFractions.forEach { fraction ->
              val x = (size.width * fraction.coerceIn(0.01f, 0.99f))
              val isOnActiveFill = x <= fillWidth
              drawCircle(
                color = if (isOnActiveFill) bookmarkDotOnFillColor else bookmarkDotColor,
                radius = dotRadius,
                center = Offset(x, centerY),
              )
            }
          }
        }
      }

      Spacer(modifier = Modifier.height(6.dp))

      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
      ) {
        Text(
          text = formatTime(currentDisplayTimeMs, durationMs),
          style = MaterialTheme.typography.labelMedium.copy(
            fontSize = 13.sp,
            fontFeatureSettings = "tnum",
          ),
          fontWeight = FontWeight.Medium,
          color = labelColor,
        )
        Text(
          text = formatTime(durationMs, durationMs),
          style = MaterialTheme.typography.labelMedium.copy(
            fontSize = 13.sp,
            fontFeatureSettings = "tnum",
          ),
          fontWeight = FontWeight.Medium,
          color = labelColor,
        )
      }
    }

    // Generous 34.dp touch overlay centered over the capsule bar (bar center sits at y=14.dp)
    Box(
      modifier = Modifier
        .fillMaxWidth()
        .height(34.dp)
        .align(Alignment.TopCenter)
        .pointerInput(durationMs) {
          if (durationMs <= 0L) return@pointerInput
          awaitEachGesture {
            val down = awaitFirstDown(requireUnconsumed = false)
            val widthPx = size.width.toFloat().coerceAtLeast(1f)
            var latestFraction = (down.position.x / widthPx).coerceIn(0f, 1f)
            dragFraction = latestFraction
            isInteracting = true
            down.consume()

            var shouldCommit = false
            try {
              while (true) {
                val event = awaitPointerEvent()
                val change = event.changes.firstOrNull { it.id == down.id } ?: break
                if (change.isConsumed) {
                  break
                }
                if (!change.pressed) {
                  latestFraction = (change.position.x / widthPx).coerceIn(0f, 1f)
                  dragFraction = latestFraction
                  change.consume()
                  shouldCommit = true
                  break
                }
                if (change.positionChanged()) {
                  latestFraction = (change.position.x / widthPx).coerceIn(0f, 1f)
                  dragFraction = latestFraction
                  change.consume()
                }
              }
            } finally {
              isInteracting = false
            }

            if (shouldCommit) {
              pendingSeekFraction = latestFraction
              currentOnSeek((durationMs * latestFraction.toDouble()).toLong().milliseconds)
            }
          }
        },
    )
  }
}

@Composable
internal fun ChapterSliderRow(
  bookTitle: String,
  chapterName: String?,
  duration: Duration,
  playedTime: Duration,
  bookmarkFractions: List<Float>,
  onSeek: (Duration) -> Unit,
  hasChapters: Boolean,
  onToggleChapters: () -> Unit,
) {
  Column(
    modifier = Modifier.fillMaxWidth(),
  ) {
    ChapterTitleHeader(
      bookTitle = bookTitle,
      chapterName = chapterName,
      hasChapters = hasChapters,
      onToggleChapters = onToggleChapters,
    )
    Spacer(modifier = Modifier.height(10.dp))
    ChapterSliderBar(
      duration = duration,
      playedTime = playedTime,
      bookmarkFractions = bookmarkFractions,
      onSeek = onSeek,
    )
  }
}
