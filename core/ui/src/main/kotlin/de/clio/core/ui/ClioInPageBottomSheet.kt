package de.clio.core.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch

private val InPageSheetEasing = FastOutSlowInEasing

/**
 * 同页面原生底部浮层宿主（与目录抽屉同源）：
 * - 不创建独立系统弹窗 Window，彻底消除打开/关闭时的暗幕闪动与状态栏跳变
 * - 单帧离屏完成首次测量，再以纯 GPU translationY 顺滑上滑/下滑
 * - 支持点暗幕关闭、系统返回键关闭与顶部手柄下滑关闭
 */
@Composable
fun <T : Any> ClioInPageBottomSheetHost(
  targetState: T?,
  onDismissRequest: () -> Unit,
  modifier: Modifier = Modifier,
  content: @Composable ColumnScope.(state: T, sessionKey: Int, requestDismiss: () -> Unit) -> Unit,
) {
  val scope = rememberCoroutineScope()
  val openAnim = remember { Animatable(0f) }
  var renderedState by remember { mutableStateOf<T?>(null) }
  var sessionKey by remember { mutableIntStateOf(0) }
  var sheetHeightPx by remember { mutableFloatStateOf(0f) }
  var dragOffsetPx by remember { mutableFloatStateOf(0f) }

  if (targetState != null) {
    if (renderedState == null) {
      sessionKey++
    }
    renderedState = targetState
  }

  val isVisible = targetState != null

  LaunchedEffect(isVisible) {
    if (isVisible) {
      dragOffsetPx = 0f
      if (openAnim.value <= 0.001f) {
        withFrameNanos { }
      }
      openAnim.animateTo(
        targetValue = 1f,
        animationSpec = tween(durationMillis = 280, easing = InPageSheetEasing),
      )
    } else if (renderedState != null) {
      openAnim.animateTo(
        targetValue = 0f,
        animationSpec = tween(durationMillis = 220, easing = InPageSheetEasing),
      )
      dragOffsetPx = 0f
      renderedState = null
    }
  }

  fun animateAndDismiss() {
    onDismissRequest()
  }

  BackHandler(enabled = isVisible) {
    animateAndDismiss()
  }

  val activeState = renderedState ?: return

  Box(modifier = modifier.fillMaxSize()) {
    // 柔暗遮罩（32% 透明度，与目录抽屉一致）
    Box(
      modifier = Modifier
        .fillMaxSize()
        .graphicsLayer {
          val dragFactor = if (sheetHeightPx > 1f) {
            (1f - dragOffsetPx / sheetHeightPx).coerceIn(0f, 1f)
          } else {
            1f
          }
          alpha = (openAnim.value * dragFactor).coerceIn(0f, 1f)
        }
        .background(Color.Black.copy(alpha = 0.32f))
        .clickable(
          interactionSource = remember { MutableInteractionSource() },
          indication = null,
          onClick = ::animateAndDismiss,
        ),
    )

    // 底部圆角浮层卡片
    Surface(
      modifier = Modifier
        .align(Alignment.BottomCenter)
        .fillMaxWidth()
        .statusBarsPadding()
        .imePadding()
        .onSizeChanged { sheetHeightPx = it.height.toFloat() }
        .graphicsLayer {
          val progress = openAnim.value.coerceIn(0f, 1f)
          translationY = size.height * (1f - progress) + dragOffsetPx.coerceAtLeast(0f)
          alpha = if (progress > 0.001f) 1f else 0f
        }
        .clickable(
          interactionSource = remember { MutableInteractionSource() },
          indication = null,
          onClick = {},
        ),
      shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
      color = MaterialTheme.colorScheme.surfaceContainerLow,
    ) {
      Column(
        modifier = Modifier
          .fillMaxWidth()
          .navigationBarsPadding(),
      ) {
        // 顶部柔和拖动手柄（支持下拉关闭）
        Box(
          modifier = Modifier
            .fillMaxWidth()
            .pointerInput(Unit) {
              detectVerticalDragGestures(
                onVerticalDrag = { _, dragAmount ->
                  dragOffsetPx = (dragOffsetPx + dragAmount).coerceAtLeast(0f)
                },
                onDragEnd = {
                  val dismissThreshold = (sheetHeightPx * 0.25f).coerceAtLeast(96f)
                  if (dragOffsetPx > dismissThreshold) {
                    animateAndDismiss()
                  } else {
                    scope.launch {
                      val start = dragOffsetPx
                      val snap = Animatable(start)
                      snap.animateTo(
                        targetValue = 0f,
                        animationSpec = tween(durationMillis = 180, easing = InPageSheetEasing),
                      ) {
                        dragOffsetPx = value
                      }
                    }
                  }
                },
                onDragCancel = {
                  dragOffsetPx = 0f
                },
              )
            }
            .padding(top = 12.dp, bottom = 10.dp),
          contentAlignment = Alignment.Center,
        ) {
          Box(
            modifier = Modifier
              .width(36.dp)
              .height(4.dp)
              .clip(RoundedCornerShape(999.dp))
              .background(MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.34f)),
          )
        }

        content(activeState, sessionKey, ::animateAndDismiss)
      }
    }
  }
}
