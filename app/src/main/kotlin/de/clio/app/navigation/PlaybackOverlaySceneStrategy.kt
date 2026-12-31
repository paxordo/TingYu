package de.clio.app.navigation

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.rememberLifecycleOwner
import androidx.navigation3.runtime.NavEntry
import androidx.navigation3.runtime.get
import androidx.navigation3.scene.OverlayScene
import androidx.navigation3.scene.Scene
import androidx.navigation3.scene.SceneStrategy
import androidx.navigation3.scene.SceneStrategyScope
import de.clio.navigation.Destination
import kotlinx.coroutines.flow.Flow

// 均衡柔缓曲线：1× 系统动画速度下避免前段过急吞帧或起步迟滞，全程顺滑可见
private val OverlayOpenEasing = CubicBezierEasing(0.24f, 0.58f, 0.24f, 1f)
private val OverlayCloseEasing = CubicBezierEasing(0.25f, 0.46f, 0.30f, 1f)
private val OverlaySheetShape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)

/**
 * 全屏叠层播放页策略：
 * - 将播放页以 OverlayScene 覆盖在「在听 / 书库」之上，打开播放页时底层书库全程保活不被销毁重建；
 * - 打开时先在屏外完成首帧布局与图层预热，再从 0% 顺滑减速滑入，滑动期间复用固定顶部圆角零分配；
 * - 关闭时第一帧即跟手下滑，退场完成后再提交出栈，底层书库与毛玻璃悬浮条零重建、零闪变。
 */
internal class PlaybackOverlaySceneStrategy<T : Any>(
  private val dismissRequests: Flow<Unit>,
  private val seenKeys: MutableSet<Any>,
  private val skipNextOpenAnimation: MutableState<Boolean>,
  private val onCommitPop: () -> Unit,
) : SceneStrategy<T> {

  override fun SceneStrategyScope<T>.calculateScene(entries: List<NavEntry<T>>): Scene<T>? {
    if (entries.size < 2) return null
    val lastEntry = entries.lastOrNull() ?: return null
    if (lastEntry.metadata[DestinationMetadataKey] !is Destination.Playback) return null

    @Suppress("UNCHECKED_CAST")
    return PlaybackOverlayScene(
      key = lastEntry.contentKey as T,
      previousEntries = entries.dropLast(1),
      overlaidEntries = entries.dropLast(1),
      entry = lastEntry,
      dismissRequests = dismissRequests,
      seenKeys = seenKeys,
      skipNextOpenAnimation = skipNextOpenAnimation,
      onCommitPop = onCommitPop,
    )
  }
}

private data class PlaybackOverlayScene<T : Any>(
  override val key: T,
  override val previousEntries: List<NavEntry<T>>,
  override val overlaidEntries: List<NavEntry<T>>,
  private val entry: NavEntry<T>,
  private val dismissRequests: Flow<Unit>,
  private val seenKeys: MutableSet<Any>,
  private val skipNextOpenAnimation: MutableState<Boolean>,
  private val onCommitPop: () -> Unit,
) : OverlayScene<T> {

  override val entries: List<NavEntry<T>> = listOf(entry)

  override val content: @Composable (() -> Unit) = {
    val lifecycleOwner = rememberLifecycleOwner()
    val alreadyVisible = remember(key) {
      val seen = seenKeys.isNotEmpty() || skipNextOpenAnimation.value
      skipNextOpenAnimation.value = false
      seenKeys.add(key)
      seen
    }
    val progress = remember(key) { Animatable(if (alreadyVisible) 1f else 0f) }
    var isDismissing by remember(key) { mutableStateOf(false) }

    LaunchedEffect(key) {
      if (!alreadyVisible) {
        // 先在屏幕底边等待 2 帧完成首帧布局与 GPU 图层预热，再从 0% 顺滑展开
        withFrameNanos { }
        withFrameNanos { }
        if (!isDismissing) {
          progress.animateTo(
            targetValue = 1f,
            animationSpec = tween(
              durationMillis = 340,
              easing = OverlayOpenEasing,
            ),
          )
        }
      }
    }

    LaunchedEffect(key, dismissRequests) {
      dismissRequests.collect {
        if (!isDismissing) {
          isDismissing = true
          progress.animateTo(
            targetValue = 0f,
            animationSpec = tween(
              durationMillis = 280,
              easing = OverlayCloseEasing,
            ),
          )
          seenKeys.clear()
          onCommitPop()
        }
      }
    }

    Box(modifier = Modifier.fillMaxSize()) {
      Box(
        modifier = Modifier
          .fillMaxSize()
          .graphicsLayer {
            alpha = progress.value.coerceIn(0f, 1f) * 0.28f
          }
          .background(Color.Black),
      )

      Box(
        modifier = Modifier
          .fillMaxSize()
          .graphicsLayer {
            val p = progress.value.coerceIn(0f, 1f)
            translationY = size.height * (1f - p)
            if (p < 0.995f) {
              shape = OverlaySheetShape
              clip = true
            } else {
              clip = false
            }
          },
      ) {
        CompositionLocalProvider(LocalLifecycleOwner provides lifecycleOwner) {
          entry.Content()
        }
      }
    }
  }
}
