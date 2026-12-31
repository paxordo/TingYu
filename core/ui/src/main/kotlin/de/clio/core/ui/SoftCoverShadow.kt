package de.clio.core.ui

import android.graphics.BlurMaskFilter
import android.graphics.Paint
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

private val WarmLightShadowBase = Color(0xFF4A3D2E)

/**
 * 四周均匀柔和的暖调弥散投影，避免系统硬件 elevation 仅在底边发灰或被外层裁切。
 * 深色模式下默认不绘制封面投影（仅在传入 darkAlpha > 0f 时用于悬浮卡或展台主封面）。
 */
fun Modifier.softWarmCoverShadow(
  cornerRadius: Dp,
  isDark: Boolean,
  blurRadius: Dp = 6.dp,
  offsetY: Dp = 1.5.dp,
  lightAlpha: Float = 0.11f,
  darkAlpha: Float = 0f,
): Modifier {
  val alpha = if (isDark) darkAlpha else lightAlpha
  if (alpha <= 0f || blurRadius <= 0.dp) return this
  val shadowColor = (if (isDark) Color.Black else WarmLightShadowBase).copy(alpha = alpha)

  return this.drawWithCache {
    val blurPx = blurRadius.toPx().coerceAtLeast(1f)
    val offsetYPx = offsetY.toPx()
    val cornerPx = cornerRadius.toPx()
    val frameworkPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
      color = shadowColor.toArgb()
      maskFilter = BlurMaskFilter(blurPx, BlurMaskFilter.Blur.NORMAL)
    }
    onDrawBehind {
      drawContext.canvas.nativeCanvas.drawRoundRect(
        0f,
        offsetYPx,
        size.width,
        size.height + offsetYPx,
        cornerPx,
        cornerPx,
        frameworkPaint,
      )
    }
  }
}
