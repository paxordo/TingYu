package de.clio.features.playbackScreen.view

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import de.clio.core.ui.LocalIsDarkTheme
import de.clio.core.ui.formatTime
import de.clio.features.playbackScreen.BookPlayViewState.BookPlayChapter
import kotlinx.coroutines.launch
import kotlin.time.Duration
import de.clio.core.strings.R as StringsR

/**
 * v7 定稿目录页：
 * - 当前章节采用方案 A：无边框柔和底色块 + 左侧主题色圆角竖条 + 18sp 加粗标题 + 本集进度条
 * - 普通章节标题放大至 16.5sp（最多 2 行），右侧统一展示每集自身时长（13sp）
 * - 打开自动居中定位当前集；顶部提供「定位当前」快捷按钮
 */
@Composable
internal fun ChaptersOverlay(
  bookTitle: String,
  chapters: List<BookPlayChapter>,
  playedTimeProvider: () -> Duration,
  duration: Duration,
  isPlaying: Boolean,
  onChapterClick: (Int) -> Unit,
  modifier: Modifier = Modifier,
  collapsedBottomInsetFraction: Float = 0f,
  isFullyExpanded: Boolean = false,
  onExpand: () -> Unit = {},
  onCollapse: () -> Unit = {},
  onClose: () -> Unit = {},
) {
  val isDarkSurface = LocalIsDarkTheme.current
  val containerColor = MaterialTheme.colorScheme.surfaceContainerLow
  val onSurfaceColor = MaterialTheme.colorScheme.onSurface
  val secondaryTextColor = MaterialTheme.colorScheme.onSurfaceVariant
  val accentColor = MaterialTheme.colorScheme.primary
  val handleColor = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.52f)
  val dividerColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = if (isDarkSurface) 0.28f else 0.45f)

  val selectedIndex = remember(chapters) { chapters.indexOfFirst { it.active } }
  val initialFirstVisibleIndex = remember(selectedIndex) {
    if (selectedIndex > 0) (selectedIndex - 1).coerceAtLeast(0) else 0
  }
  val listState = rememberLazyListState(initialFirstVisibleItemIndex = initialFirstVisibleIndex)
  val scope = rememberCoroutineScope()
  var viewportHeightPx by remember { mutableFloatStateOf(0f) }
  var hasCenteredInitially by remember(chapters.size) { mutableStateOf(false) }

  suspend fun scrollToCenterCurrent(animated: Boolean) {
    if (selectedIndex < 0) return
    val visibleHeightPx = viewportHeightPx * (1f - collapsedBottomInsetFraction.coerceIn(0f, 0.5f))
    val centerOffset = if (visibleHeightPx > 0f) {
      -(visibleHeightPx * 0.34f).toInt()
    } else {
      0
    }
    if (animated) {
      listState.animateScrollToItem(selectedIndex, centerOffset)
    } else {
      listState.scrollToItem(selectedIndex, centerOffset)
    }
  }

  LaunchedEffect(selectedIndex, viewportHeightPx) {
    if (!hasCenteredInitially && selectedIndex >= 0 && viewportHeightPx > 0f) {
      hasCenteredInitially = true
      scrollToCenterCurrent(animated = false)
    }
  }

  val navBarPadding = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
  val density = LocalDensity.current
  val collapsedExtraBottomPadding = with(density) {
    (viewportHeightPx * collapsedBottomInsetFraction.coerceIn(0f, 0.5f)).toDp()
  }
  val swipeThresholdPx = with(density) { 20.dp.toPx() }
  var dragDistance by remember { mutableFloatStateOf(0f) }
  val draggableState = rememberDraggableState { delta ->
    dragDistance += delta
    if (delta < 0f && dragDistance < -swipeThresholdPx) {
      if (!isFullyExpanded) {
        onExpand()
        dragDistance = 0f
      }
    } else if (delta > 0f && dragDistance > swipeThresholdPx) {
      if (isFullyExpanded) {
        onCollapse()
        dragDistance = 0f
      } else {
        onClose()
      }
    }
  }

  val nestedScrollConnection = remember(isFullyExpanded) {
    object : NestedScrollConnection {
      override fun onPreScroll(
        available: Offset,
        source: NestedScrollSource,
      ): Offset {
        if (!isFullyExpanded && available.y < -15f && source == NestedScrollSource.UserInput) {
          onExpand()
          return Offset.Zero
        }
        return Offset.Zero
      }

      override fun onPostScroll(
        consumed: Offset,
        available: Offset,
        source: NestedScrollSource,
      ): Offset {
        if (available.y > 15f && source == NestedScrollSource.UserInput) {
          if (isFullyExpanded) {
            onCollapse()
          } else {
            onClose()
          }
          return Offset(0f, available.y)
        }
        return Offset.Zero
      }
    }
  }

  Surface(
    modifier = modifier.fillMaxSize(),
    color = containerColor,
    shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
    shadowElevation = 18.dp,
  ) {
    Column(modifier = Modifier.fillMaxSize()) {
      // 可拖动顶栏
      Column(
        modifier = Modifier
          .fillMaxWidth()
          .draggable(
            state = draggableState,
            orientation = Orientation.Vertical,
            onDragStarted = { dragDistance = 0f },
            onDragStopped = { velocity ->
              if (velocity < -120f || dragDistance < -swipeThresholdPx) {
                if (!isFullyExpanded) onExpand()
              } else if (velocity > 120f || dragDistance > swipeThresholdPx) {
                if (isFullyExpanded) onCollapse() else onClose()
              }
              dragDistance = 0f
            },
          ),
      ) {
        Box(
          modifier = Modifier
            .fillMaxWidth()
            .padding(top = 12.dp, bottom = 8.dp),
          contentAlignment = Alignment.Center,
        ) {
          Box(
            modifier = Modifier
              .size(width = 40.dp, height = 4.dp)
              .background(color = handleColor, shape = CircleShape),
          )
        }

        Row(
          modifier = Modifier
            .fillMaxWidth()
            .padding(start = 20.dp, end = 16.dp, top = 2.dp, bottom = 12.dp),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Column(
            modifier = Modifier
              .weight(1f)
              .padding(end = 12.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp),
          ) {
            Text(
              text = stringResource(StringsR.string.playback_chapters_title),
              style = MaterialTheme.typography.titleMedium.copy(fontSize = 18.sp),
              fontWeight = FontWeight.Bold,
              color = onSurfaceColor,
            )
            Text(
              text = stringResource(StringsR.string.playback_chapters_subtitle, bookTitle, chapters.size),
              style = MaterialTheme.typography.labelMedium.copy(fontSize = 13.sp),
              color = secondaryTextColor,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
          }

          if (selectedIndex >= 0) {
            Surface(
              onClick = { scope.launch { scrollToCenterCurrent(animated = true) } },
              shape = CircleShape,
              color = MaterialTheme.colorScheme.surfaceContainerHigh,
              border = BorderStroke(0.75.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)),
            ) {
              Text(
                text = stringResource(StringsR.string.playback_chapters_locate_current),
                fontSize = 12.5.sp,
                fontWeight = FontWeight.Medium,
                color = accentColor,
                modifier = Modifier.padding(horizontal = 13.dp, vertical = 6.dp),
              )
            }
          }
        }

        HorizontalDivider(color = dividerColor, thickness = 0.75.dp)
      }

      LazyColumn(
        state = listState,
        contentPadding = PaddingValues(
          start = 14.dp,
          end = 14.dp,
          top = 10.dp,
          bottom = 20.dp + navBarPadding + collapsedExtraBottomPadding,
        ),
        verticalArrangement = Arrangement.spacedBy(2.dp),
        modifier = Modifier
          .fillMaxSize()
          .onSizeChanged { viewportHeightPx = it.height.toFloat() }
          .nestedScroll(nestedScrollConnection),
      ) {
        itemsIndexed(chapters, key = { _, ch -> ch.number }) { index, chapter ->
          if (chapter.active) {
            ActiveChapterHighlightCard(
              chapter = chapter,
              totalCount = chapters.size,
              playedTimeProvider = playedTimeProvider,
              duration = duration,
              isPlaying = isPlaying,
              onClick = { onChapterClick(chapter.number) },
            )
          } else {
            val isCompleted = selectedIndex in 0 until chapters.size && index < selectedIndex
            val rowAlpha = if (isCompleted) 0.50f else 1f
            Row(
              modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(14.dp))
                .clickable { onChapterClick(chapter.number) }
                .padding(horizontal = 14.dp, vertical = 14.dp),
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Text(
                text = chapter.name,
                style = MaterialTheme.typography.bodyLarge.copy(
                  fontSize = 16.5.sp,
                  lineHeight = 22.sp,
                ),
                fontWeight = if (isCompleted) FontWeight.Normal else FontWeight.Medium,
                color = onSurfaceColor.copy(alpha = rowAlpha),
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
              )
              Spacer(modifier = Modifier.width(12.dp))
              Text(
                text = chapter.time,
                style = MaterialTheme.typography.labelMedium.copy(
                  fontSize = 13.sp,
                  fontFeatureSettings = "tnum",
                ),
                color = secondaryTextColor.copy(alpha = rowAlpha),
              )
            }
          }
        }
      }
    }
  }
}

/**
 * 方案 A：无边框柔和底色块 + 左侧主题色圆角竖条 + 18sp 加粗标题 + 本集进度条。
 * - 左侧主题色竖条使用 drawBehind 纯绘制，彻底去除 IntrinsicSize.Min 双遍测量开销
 * - 播放时间与进度条隔离为叶子节点，列表滑动期间零整表重组
 */
@Composable
private fun ActiveChapterHighlightCard(
  chapter: BookPlayChapter,
  totalCount: Int,
  playedTimeProvider: () -> Duration,
  duration: Duration,
  isPlaying: Boolean,
  onClick: () -> Unit,
) {
  val isDark = LocalIsDarkTheme.current
  val accentColor = MaterialTheme.colorScheme.primary
  val durationMs = duration.inWholeMilliseconds.coerceAtLeast(0L)
  val containerBg = MaterialTheme.colorScheme.primaryContainer.copy(alpha = if (isDark) 0.42f else 0.56f)
  val trackBg = MaterialTheme.colorScheme.onSurface.copy(alpha = if (isDark) 0.14f else 0.11f)

  Surface(
    onClick = onClick,
    modifier = Modifier
      .fillMaxWidth()
      .padding(vertical = 6.dp),
    shape = RoundedCornerShape(18.dp),
    color = containerBg,
  ) {
    Column(
      modifier = Modifier
        .fillMaxWidth()
        .drawBehind {
          val barWidth = 3.5.dp.toPx()
          val insetX = 12.dp.toPx()
          val insetY = 16.dp.toPx()
          val barHeight = (size.height - insetY * 2f).coerceAtLeast(0f)
          val radius = barWidth / 2f
          drawRoundRect(
            color = accentColor,
            topLeft = Offset(insetX, insetY),
            size = Size(barWidth, barHeight),
            cornerRadius = CornerRadius(radius, radius),
          )
        }
        .padding(start = 27.5.dp, end = 16.dp, top = 14.dp, bottom = 14.dp),
      verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(7.dp),
        ) {
          AnimatedEqualizerBars(color = accentColor, isPlaying = isPlaying)
          Text(
            text = stringResource(StringsR.string.playback_chapters_playing_badge, chapter.number, totalCount),
            style = MaterialTheme.typography.labelMedium.copy(
              fontSize = 12.5.sp,
              fontFeatureSettings = "tnum",
            ),
            fontWeight = FontWeight.SemiBold,
            color = accentColor,
          )
        }
        ActiveChapterTimeText(
          playedTimeProvider = playedTimeProvider,
          durationMs = durationMs,
          color = accentColor,
        )
      }

      Text(
        text = chapter.name,
        style = MaterialTheme.typography.titleMedium.copy(
          fontSize = 18.sp,
          lineHeight = 24.sp,
        ),
        fontWeight = FontWeight.Bold,
        color = MaterialTheme.colorScheme.onSurface,
        maxLines = 2,
        overflow = TextOverflow.Ellipsis,
      )

      ActiveChapterProgressBar(
        playedTimeProvider = playedTimeProvider,
        durationMs = durationMs,
        trackBg = trackBg,
        accentColor = accentColor,
      )
    }
  }
}

@Composable
private fun ActiveChapterTimeText(
  playedTimeProvider: () -> Duration,
  durationMs: Long,
  color: Color,
) {
  val playedMs = playedTimeProvider().inWholeMilliseconds.coerceIn(0L, durationMs)
  Text(
    text = "${formatTime(playedMs, durationMs)} / ${formatTime(durationMs, durationMs)}",
    style = MaterialTheme.typography.labelSmall.copy(
      fontSize = 12.5.sp,
      fontFeatureSettings = "tnum",
    ),
    fontWeight = FontWeight.Medium,
    color = color,
  )
}

@Composable
private fun ActiveChapterProgressBar(
  playedTimeProvider: () -> Duration,
  durationMs: Long,
  trackBg: Color,
  accentColor: Color,
) {
  Canvas(
    modifier = Modifier
      .fillMaxWidth()
      .height(4.dp),
  ) {
    val playedMs = playedTimeProvider().inWholeMilliseconds.coerceIn(0L, durationMs)
    val rawProgress = if (durationMs > 0L) (playedMs.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f) else 0f
    val displayProgress = if (rawProgress > 0f) maxOf(rawProgress, 0.04f) else 0f
    val radius = CornerRadius(size.height / 2f, size.height / 2f)
    drawRoundRect(
      color = trackBg,
      size = size,
      cornerRadius = radius,
    )
    if (displayProgress > 0f) {
      drawRoundRect(
        color = accentColor,
        size = Size(size.width * displayProgress, size.height),
        cornerRadius = radius,
      )
    }
  }
}

/**
 * 纯 Canvas 绘制声波柱：
 * - 暂停时不启动动画，零空转
 * - 播放时仅在 DrawScope 读取动画帧值，零重组、零布局重排
 */
@Composable
private fun AnimatedEqualizerBars(
  color: Color,
  isPlaying: Boolean,
) {
  if (!isPlaying) {
    Canvas(modifier = Modifier.size(width = 12.5.dp, height = 14.dp)) {
      val barWidth = 2.5.dp.toPx()
      val gap = 2.5.dp.toPx()
      val radius = CornerRadius(barWidth / 2f, barWidth / 2f)
      val fractions = floatArrayOf(0.45f, 0.72f, 0.55f)
      for (i in fractions.indices) {
        val barH = size.height * fractions[i]
        drawRoundRect(
          color = color,
          topLeft = Offset(i * (barWidth + gap), size.height - barH),
          size = Size(barWidth, barH),
          cornerRadius = radius,
        )
      }
    }
    return
  }

  val transition = rememberInfiniteTransition(label = "chapter_eq")
  val bar1 = transition.animateFloat(
    initialValue = 0.35f,
    targetValue = 1f,
    animationSpec = infiniteRepeatable(tween(420), RepeatMode.Reverse),
    label = "eq1",
  )
  val bar2 = transition.animateFloat(
    initialValue = 0.95f,
    targetValue = 0.35f,
    animationSpec = infiniteRepeatable(tween(520), RepeatMode.Reverse),
    label = "eq2",
  )
  val bar3 = transition.animateFloat(
    initialValue = 0.45f,
    targetValue = 0.9f,
    animationSpec = infiniteRepeatable(tween(360), RepeatMode.Reverse),
    label = "eq3",
  )

  Canvas(modifier = Modifier.size(width = 12.5.dp, height = 14.dp)) {
    val barWidth = 2.5.dp.toPx()
    val gap = 2.5.dp.toPx()
    val radius = CornerRadius(barWidth / 2f, barWidth / 2f)
    val f1 = bar1.value
    val f2 = bar2.value
    val f3 = bar3.value
    val h1 = size.height * f1
    val h2 = size.height * f2
    val h3 = size.height * f3
    drawRoundRect(color = color, topLeft = Offset(0f, size.height - h1), size = Size(barWidth, h1), cornerRadius = radius)
    drawRoundRect(color = color, topLeft = Offset(barWidth + gap, size.height - h2), size = Size(barWidth, h2), cornerRadius = radius)
    drawRoundRect(color = color, topLeft = Offset(2f * (barWidth + gap), size.height - h3), size = Size(barWidth, h3), cornerRadius = radius)
  }
}
