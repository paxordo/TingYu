package de.clio.features.playbackScreen.view

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.min
import androidx.compose.ui.unit.sp
import de.clio.core.data.BookId
import de.clio.core.ui.formatTime
import de.clio.core.ui.icons.ClioCustomIcons
import de.clio.features.playbackScreen.BookPlayViewState
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlin.time.Duration
import de.clio.core.strings.R as StringsR

private val ChaptersSlideEasing = FastOutSlowInEasing

@Composable
internal fun BookPlayContent(
  contentPadding: PaddingValues,
  viewState: BookPlayViewState,
  bookId: BookId,
  onPlayClick: () -> Unit,
  onRewindClick: () -> Unit,
  onFastForwardClick: () -> Unit,
  onSkipToNext: () -> Unit,
  onSkipToPrevious: () -> Unit,
  onChapterSeek: (Duration) -> Unit,
  onSpeedClick: () -> Unit,
  onSleepTimerClick: () -> Unit,
  onSkipIntroOutroClick: () -> Unit,
  onCloseClick: () -> Unit,
  useLandscapeLayout: Boolean,
  onChapterClick: (Int) -> Unit = {},
) {
  var isChaptersOpen by rememberSaveable { mutableStateOf(false) }
  var isChaptersFullyExpanded by rememberSaveable { mutableStateOf(false) }

  BackHandler(enabled = isChaptersOpen) {
    if (isChaptersFullyExpanded) {
      isChaptersFullyExpanded = false
    } else {
      isChaptersOpen = false
    }
  }

  val chaptersOpenAnim = remember { Animatable(0f) }
  var isChaptersMounted by remember { mutableStateOf(false) }

  LaunchedEffect(isChaptersOpen) {
    if (isChaptersOpen) {
      isChaptersMounted = true
      if (chaptersOpenAnim.value <= 0.001f) {
        // 单帧离屏完成目录首帧排版与当前集定位，再顺滑升起，避免等待过长或前段闪跳
        withFrameNanos { }
      }
      chaptersOpenAnim.animateTo(
        targetValue = 1f,
        animationSpec = tween(durationMillis = 300, easing = ChaptersSlideEasing),
      )
    } else if (isChaptersMounted) {
      chaptersOpenAnim.animateTo(
        targetValue = 0f,
        animationSpec = tween(durationMillis = 240, easing = ChaptersSlideEasing),
      )
      isChaptersMounted = false
    }
  }

  val expandProgressState = animateFloatAsState(
    targetValue = if (isChaptersFullyExpanded) 1f else 0f,
    animationSpec = tween(durationMillis = 280, easing = ChaptersSlideEasing),
    label = "chapters_expand_progress",
  )

  val showChapters = isChaptersMounted

  // 稳定 Lambda 隔离每 500ms 播放进度刷新，确保目录列表滚动期间零整表重组
  val latestPlayedTime = rememberUpdatedState(viewState.playedTime)
  val playedTimeProvider = remember { { latestPlayedTime.value } }

  if (useLandscapeLayout) {
    Row(
      modifier = Modifier
        .fillMaxSize()
        .padding(contentPadding)
        .navigationBarsPadding()
        .padding(horizontal = 20.dp, vertical = 8.dp),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      CoverRow(
        bookId = bookId,
        cover = viewState.cover,
        onPlayClick = onPlayClick,
        onSwipeDownToClose = onCloseClick,
        modifier = Modifier
          .fillMaxHeight()
          .weight(0.95f)
          .padding(12.dp),
      )

      Column(
        modifier = Modifier
          .fillMaxHeight()
          .weight(1.05f),
        verticalArrangement = Arrangement.Center,
      ) {
        Box(
          modifier = Modifier
            .fillMaxWidth()
            .weight(1f, fill = false),
        ) {
          Column(
            modifier = Modifier
              .fillMaxWidth()
              .graphicsLayer {
                alpha = (1f - chaptersOpenAnim.value * 1.5f).coerceIn(0f, 1f)
              },
          ) {
            ChapterSliderRow(
              bookTitle = viewState.title,
              chapterName = viewState.chapterName,
              duration = viewState.duration,
              playedTime = viewState.playedTime,
              bookmarkFractions = viewState.chapterBookmarkFractions,
              onSeek = onChapterSeek,
              hasChapters = viewState.hasChapters,
              onToggleChapters = { isChaptersOpen = !isChaptersOpen },
            )
            Spacer(modifier = Modifier.height(10.dp))
            PlaybackRow(
              playing = viewState.playing,
              showPreviousNextButtons = viewState.showPreviousNextButtons,
              onPlayClick = onPlayClick,
              onRewindClick = onRewindClick,
              onFastForwardClick = onFastForwardClick,
              onSkipToNext = onSkipToNext,
              onSkipToPrevious = onSkipToPrevious,
            )
            Spacer(modifier = Modifier.height(14.dp))
            PlaybackBottomActionBar(
              effectiveSpeed = viewState.effectiveSpeed,
              sleepTimerState = viewState.sleepTimerState,
              hasSkipIntroOrOutro = viewState.hasSkipIntroOrOutro,
              onSpeedClick = onSpeedClick,
              onSleepTimerClick = onSleepTimerClick,
              onSkipIntroOutroClick = onSkipIntroOutroClick,
            )
          }

          if (showChapters) {
            Box(
              modifier = Modifier
                .matchParentSize()
                .clipToBounds()
                .graphicsLayer {
                  val progress = chaptersOpenAnim.value.coerceIn(0f, 1f)
                  alpha = progress
                  translationY = -size.height * (1f - progress)
                },
            ) {
              ChaptersOverlay(
                bookTitle = viewState.title,
                chapters = viewState.chapters,
                playedTimeProvider = playedTimeProvider,
                duration = viewState.duration,
                isPlaying = viewState.playing,
                onChapterClick = { number ->
                  onChapterClick(number)
                  isChaptersOpen = false
                },
              )
            }
          }
        }
      }
    }
  } else {
    Box(modifier = Modifier.fillMaxSize()) {
      BoxWithConstraints(
        modifier = Modifier
          .fillMaxSize()
          .padding(top = contentPadding.calculateTopPadding())
          .navigationBarsPadding(),
      ) {
        val availableCoverWidth = (maxWidth - 68.dp).coerceAtLeast(160.dp)
        val reservedControlsHeight = 310.dp
        val coverSide = min(
          availableCoverWidth,
          (maxHeight - reservedControlsHeight).coerceAtLeast(180.dp),
        )
        val extraSlack = (maxHeight - reservedControlsHeight - coverSide).coerceAtLeast(0.dp)

        Column(
          modifier = Modifier.fillMaxSize(),
          horizontalAlignment = Alignment.CenterHorizontally,
        ) {
          Spacer(modifier = Modifier.height(10.dp + extraSlack * 0.40f))

          CoverRow(
            bookId = bookId,
            cover = viewState.cover,
            onPlayClick = onPlayClick,
            onSwipeDownToClose = onCloseClick,
            contentAlignment = Alignment.Center,
            modifier = Modifier
              .fillMaxWidth()
              .height(coverSide)
              .padding(horizontal = 34.dp),
          )

          Spacer(modifier = Modifier.height(14.dp + extraSlack * 0.36f))

          ChapterSliderRow(
            bookTitle = viewState.title,
            chapterName = viewState.chapterName,
            duration = viewState.duration,
            playedTime = viewState.playedTime,
            bookmarkFractions = viewState.chapterBookmarkFractions,
            onSeek = onChapterSeek,
            hasChapters = viewState.hasChapters,
            onToggleChapters = { isChaptersOpen = !isChaptersOpen },
          )

          Spacer(modifier = Modifier.height(24.dp + extraSlack * 0.12f))

          PlaybackRow(
            playing = viewState.playing,
            showPreviousNextButtons = viewState.showPreviousNextButtons,
            onPlayClick = onPlayClick,
            onRewindClick = onRewindClick,
            onFastForwardClick = onFastForwardClick,
            onSkipToNext = onSkipToNext,
            onSkipToPrevious = onSkipToPrevious,
          )

          Spacer(modifier = Modifier.height(22.dp + extraSlack * 0.12f))

          PlaybackBottomActionBar(
            effectiveSpeed = viewState.effectiveSpeed,
            sleepTimerState = viewState.sleepTimerState,
            hasSkipIntroOrOutro = viewState.hasSkipIntroOrOutro,
            onSpeedClick = onSpeedClick,
            onSleepTimerClick = onSleepTimerClick,
            onSkipIntroOutroClick = onSkipIntroOutroClick,
          )

          Spacer(modifier = Modifier.height(12.dp))
        }
      }

      if (showChapters) {
        Box(
          modifier = Modifier
            .fillMaxSize()
            .graphicsLayer {
              alpha = chaptersOpenAnim.value.coerceIn(0f, 1f)
            }
            .background(Color.Black.copy(alpha = 0.32f))
            .clickable(
              interactionSource = remember { MutableInteractionSource() },
              indication = null,
            ) {
              if (isChaptersFullyExpanded) {
                isChaptersFullyExpanded = false
              } else {
                isChaptersOpen = false
              }
            },
        )

        // 固定容器最大高度、纯 GPU translationY 位移控制打开/半屏/全屏，消除拉动时的列表每帧重排
        Box(
          modifier = Modifier
            .fillMaxSize()
            .padding(top = contentPadding.calculateTopPadding())
            .graphicsLayer {
              val openProgress = chaptersOpenAnim.value.coerceIn(0f, 1f)
              val expandProgress = expandProgressState.value.coerceIn(0f, 1f)
              val visibleTopFraction = 0.28f * (1f - expandProgress)
              val currentTopFraction = visibleTopFraction + (1f - visibleTopFraction) * (1f - openProgress)
              translationY = size.height * currentTopFraction
              alpha = if (openProgress > 0.001f) 1f else 0f
            },
        ) {
          ChaptersOverlay(
            bookTitle = viewState.title,
            chapters = viewState.chapters,
            playedTimeProvider = playedTimeProvider,
            duration = viewState.duration,
            isPlaying = viewState.playing,
            collapsedBottomInsetFraction = if (isChaptersFullyExpanded) 0f else 0.28f,
            isFullyExpanded = isChaptersFullyExpanded,
            onExpand = { isChaptersFullyExpanded = true },
            onCollapse = { isChaptersFullyExpanded = false },
            onClose = {
              isChaptersOpen = false
              isChaptersFullyExpanded = false
            },
            onChapterClick = { number ->
              onChapterClick(number)
              isChaptersOpen = false
              isChaptersFullyExpanded = false
            },
          )
        }
      }
    }
  }
}

/**
 * v7 定稿极简 3 键底栏：单书倍速 / 睡眠定时（原位变数字）/ 跳过片头尾。
 * 主题强调色仅点亮已开启状态（非 1.0x 倍速、开启中的睡眠定时、已设置的跳头尾）。
 */
@Composable
private fun PlaybackBottomActionBar(
  effectiveSpeed: Float,
  sleepTimerState: BookPlayViewState.SleepTimerViewState,
  hasSkipIntroOrOutro: Boolean,
  onSpeedClick: () -> Unit,
  onSleepTimerClick: () -> Unit,
  onSkipIntroOutroClick: () -> Unit,
) {
  val palette = LocalPlaybackSkinPalette.current
  val baseColor = palette.text.copy(alpha = 0.85f)
  val activeColor = palette.accent

  Row(
    modifier = Modifier
      .fillMaxWidth()
      .padding(horizontal = 32.dp),
    horizontalArrangement = Arrangement.SpaceAround,
    verticalAlignment = Alignment.CenterVertically,
  ) {
    // 1. 单书倍速（如 1.25×）
    Box(
      modifier = Modifier
        .height(48.dp)
        .clickable(
          interactionSource = remember { MutableInteractionSource() },
          indication = null,
          onClick = onSpeedClick,
        )
        .padding(horizontal = 12.dp),
      contentAlignment = Alignment.Center,
    ) {
      val speedDigits = formatSpeedDigits(effectiveSpeed)
      val isNonDefaultSpeed = abs(effectiveSpeed - 1.0f) >= 0.02f
      Text(
        text = buildAnnotatedString {
          withStyle(
            SpanStyle(
              fontSize = 18.sp,
              fontWeight = FontWeight.SemiBold,
              fontFeatureSettings = "tnum",
            ),
          ) {
            append(speedDigits)
          }
          withStyle(
            SpanStyle(
              fontSize = 15.sp,
              fontWeight = FontWeight.SemiBold,
              fontFeatureSettings = "tnum",
            ),
          ) {
            append("×")
          }
        },
        color = if (isNonDefaultSpeed) activeColor else baseColor,
        maxLines = 1,
      )
    }

    // 2. 实心月亮（睡眠定时：开启态原位变数字 15:00 或 1章）
    Box(
      modifier = Modifier
        .height(48.dp)
        .clickable(
          interactionSource = remember { MutableInteractionSource() },
          indication = null,
          onClick = onSleepTimerClick,
        )
        .padding(horizontal = 12.dp),
      contentAlignment = Alignment.Center,
    ) {
      when (sleepTimerState) {
        BookPlayViewState.SleepTimerViewState.Disabled -> {
          Icon(
            imageVector = ClioCustomIcons.MoonSolid,
            contentDescription = stringResource(StringsR.string.sleep_timer_action_open),
            tint = baseColor,
            modifier = Modifier.size(27.dp),
          )
        }
        is BookPlayViewState.SleepTimerViewState.Enabled.WithDuration -> {
          Text(
            text = formatTime(sleepTimerState.leftDuration.inWholeMilliseconds),
            style = MaterialTheme.typography.bodyLarge.copy(
              fontSize = 18.sp,
              fontWeight = FontWeight.SemiBold,
              fontFeatureSettings = "tnum",
            ),
            color = activeColor,
            maxLines = 1,
          )
        }
        BookPlayViewState.SleepTimerViewState.Enabled.WithEndOfChapter -> {
          ChapterCountdownText(chapters = 1, color = activeColor)
        }
        is BookPlayViewState.SleepTimerViewState.Enabled.WithChapters -> {
          ChapterCountdownText(chapters = sleepTimerState.leftChapters, color = activeColor)
        }
      }
    }

    // 3. 实心「区间截断」图标（跳过片头/片尾）
    Box(
      modifier = Modifier
        .size(48.dp)
        .clickable(
          interactionSource = remember { MutableInteractionSource() },
          indication = null,
          onClick = onSkipIntroOutroClick,
        ),
      contentAlignment = Alignment.Center,
    ) {
      Icon(
        imageVector = ClioCustomIcons.TrimIntervalSolid,
        contentDescription = stringResource(StringsR.string.playback_skip_intro_outro_content_description),
        tint = if (hasSkipIntroOrOutro) activeColor else baseColor,
        modifier = Modifier.size(27.dp),
      )
    }
  }
}

@Composable
private fun ChapterCountdownText(
  chapters: Int,
  color: androidx.compose.ui.graphics.Color,
) {
  val full = stringResource(StringsR.string.sleep_timer_short_chapters, chapters)
  val digits = chapters.toString()
  val suffix = full.removePrefix(digits)
  Text(
    text = buildAnnotatedString {
      withStyle(
        SpanStyle(
          fontSize = 18.sp,
          fontWeight = FontWeight.SemiBold,
          fontFeatureSettings = "tnum",
        ),
      ) {
        append(digits)
      }
      if (suffix.isNotEmpty()) {
        withStyle(SpanStyle(fontSize = 14.sp, fontWeight = FontWeight.Medium)) {
          append(suffix)
        }
      }
    },
    color = color,
    maxLines = 1,
  )
}

private fun formatSpeedDigits(speed: Float): String {
  val rounded = (speed * 100f).roundToInt() / 100f
  return when {
    abs(rounded * 10f - (rounded * 10f).roundToInt()) < 0.01f ->
      String.format(Locale.ROOT, "%.1f", rounded)
    else ->
      String.format(Locale.ROOT, "%.2f", rounded)
  }
}
