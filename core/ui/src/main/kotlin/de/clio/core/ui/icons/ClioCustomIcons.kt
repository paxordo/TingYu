package de.clio.core.ui.icons

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.unit.dp

object ClioCustomIcons {

  /** 柔和圆角实心播放三角（原型 v6 精确路径） */
  val RoundedPlay: ImageVector by lazy {
    ImageVector.Builder(
      name = "RoundedPlay",
      defaultWidth = 24.dp,
      defaultHeight = 24.dp,
      viewportWidth = 24f,
      viewportHeight = 24f,
    ).apply {
      path(
        fill = SolidColor(Color.Black),
        pathFillType = PathFillType.NonZero,
      ) {
        moveTo(7.8f, 7.2f)
        curveTo(7.8f, 5.65f, 9.5f, 4.7f, 10.82f, 5.52f)
        lineTo(18.1f, 10.32f)
        curveTo(19.32f, 11.1f, 19.32f, 12.9f, 18.1f, 13.68f)
        lineTo(10.82f, 18.48f)
        curveTo(9.5f, 19.3f, 7.8f, 18.35f, 7.8f, 16.8f)
        close()
      }
    }.build()
  }

  /** 柔和圆角实心暂停双竖条 */
  val RoundedPause: ImageVector by lazy {
    ImageVector.Builder(
      name = "RoundedPause",
      defaultWidth = 24.dp,
      defaultHeight = 24.dp,
      viewportWidth = 24f,
      viewportHeight = 24f,
    ).apply {
      path(fill = SolidColor(Color.Black)) {
        // Left pill bar
        moveTo(7.5f, 5.4f)
        curveTo(6.5f, 5.4f, 5.7f, 6.2f, 5.7f, 7.2f)
        verticalLineTo(16.8f)
        curveTo(5.7f, 17.8f, 6.5f, 18.6f, 7.5f, 18.6f)
        horizontalLineTo(8.7f)
        curveTo(9.7f, 18.6f, 10.5f, 17.8f, 10.5f, 16.8f)
        verticalLineTo(7.2f)
        curveTo(10.5f, 6.2f, 9.7f, 5.4f, 8.7f, 5.4f)
        close()
        // Right pill bar
        moveTo(15.3f, 5.4f)
        curveTo(14.3f, 5.4f, 13.5f, 6.2f, 13.5f, 7.2f)
        verticalLineTo(16.8f)
        curveTo(13.5f, 17.8f, 14.3f, 18.6f, 15.3f, 18.6f)
        horizontalLineTo(16.5f)
        curveTo(17.5f, 18.6f, 18.3f, 17.8f, 18.3f, 16.8f)
        verticalLineTo(7.2f)
        curveTo(18.3f, 6.2f, 17.5f, 5.4f, 16.5f, 5.4f)
        close()
      }
    }.build()
  }

  /** 圆角实心上一集（原型 v6 精确路径） */
  val SkipPreviousSolid: ImageVector by lazy {
    ImageVector.Builder(
      name = "SkipPreviousSolid",
      defaultWidth = 24.dp,
      defaultHeight = 24.dp,
      viewportWidth = 24f,
      viewportHeight = 24f,
    ).apply {
      path(fill = SolidColor(Color.Black)) {
        // Left vertical pill bar: (3.5, 5.2, 2.6x13.6, rx=1.3)
        moveTo(3.5f, 6.5f)
        arcTo(1.3f, 1.3f, 0f, false, true, 6.1f, 6.5f)
        verticalLineTo(17.5f)
        arcTo(1.3f, 1.3f, 0f, false, true, 3.5f, 17.5f)
        close()
        // Rounded left-pointing triangle
        moveTo(18.1f, 6.1f)
        curveTo(19.2f, 5.45f, 20.5f, 6.25f, 20.5f, 7.52f)
        verticalLineTo(16.48f)
        curveTo(20.5f, 17.75f, 19.2f, 18.55f, 18.1f, 17.9f)
        lineTo(10.2f, 13.42f)
        curveTo(9.12f, 12.8f, 9.12f, 11.2f, 10.2f, 10.58f)
        lineTo(18.1f, 6.1f)
        close()
      }
    }.build()
  }

  /** 圆角实心下一集（原型 v6 精确路径） */
  val SkipNextSolid: ImageVector by lazy {
    ImageVector.Builder(
      name = "SkipNextSolid",
      defaultWidth = 24.dp,
      defaultHeight = 24.dp,
      viewportWidth = 24f,
      viewportHeight = 24f,
    ).apply {
      path(fill = SolidColor(Color.Black)) {
        // Right vertical pill bar: (17.9, 5.2, 2.6x13.6, rx=1.3)
        moveTo(17.9f, 6.5f)
        arcTo(1.3f, 1.3f, 0f, false, true, 20.5f, 6.5f)
        verticalLineTo(17.5f)
        arcTo(1.3f, 1.3f, 0f, false, true, 17.9f, 17.5f)
        close()
        // Rounded right-pointing triangle
        moveTo(5.9f, 6.1f)
        curveTo(4.8f, 5.45f, 3.5f, 6.25f, 3.5f, 7.52f)
        verticalLineTo(16.48f)
        curveTo(3.5f, 17.75f, 4.8f, 18.55f, 5.9f, 17.9f)
        lineTo(13.8f, 13.42f)
        curveTo(14.88f, 12.8f, 14.88f, 11.2f, 13.8f, 10.58f)
        lineTo(5.9f, 6.1f)
        close()
      }
    }.build()
  }

  /** 逆时针大开口半弧箭快退（平滑几何圆弧 + 切线对称圆角箭头） */
  val RewindArc: ImageVector by lazy {
    ImageVector.Builder(
      name = "RewindArc",
      defaultWidth = 24.dp,
      defaultHeight = 24.dp,
      viewportWidth = 24f,
      viewportHeight = 24f,
    ).apply {
      path(
        stroke = SolidColor(Color.Black),
        strokeLineWidth = 2.15f,
        strokeLineCap = StrokeCap.Round,
        strokeLineJoin = StrokeJoin.Round,
      ) {
        moveTo(4.7f, 13.8f)
        arcTo(
          horizontalEllipseRadius = 7.4f,
          verticalEllipseRadius = 7.4f,
          theta = 0f,
          isMoreThanHalf = true,
          isPositiveArc = false,
          x1 = 6.77f,
          y1 = 7.57f,
        )
      }
      path(
        stroke = SolidColor(Color.Black),
        strokeLineWidth = 2.15f,
        strokeLineCap = StrokeCap.Round,
        strokeLineJoin = StrokeJoin.Round,
      ) {
        moveTo(6.77f, 3.97f)
        lineTo(6.77f, 7.57f)
        lineTo(10.37f, 7.57f)
      }
    }.build()
  }

  /** 顺时针大开口半弧箭快进（平滑几何圆弧 + 切线对称圆角箭头） */
  val FastForwardArc: ImageVector by lazy {
    ImageVector.Builder(
      name = "FastForwardArc",
      defaultWidth = 24.dp,
      defaultHeight = 24.dp,
      viewportWidth = 24f,
      viewportHeight = 24f,
    ).apply {
      path(
        stroke = SolidColor(Color.Black),
        strokeLineWidth = 2.15f,
        strokeLineCap = StrokeCap.Round,
        strokeLineJoin = StrokeJoin.Round,
      ) {
        moveTo(19.3f, 13.8f)
        arcTo(
          horizontalEllipseRadius = 7.4f,
          verticalEllipseRadius = 7.4f,
          theta = 0f,
          isMoreThanHalf = true,
          isPositiveArc = true,
          x1 = 17.23f,
          y1 = 7.57f,
        )
      }
      path(
        stroke = SolidColor(Color.Black),
        strokeLineWidth = 2.15f,
        strokeLineCap = StrokeCap.Round,
        strokeLineJoin = StrokeJoin.Round,
      ) {
        moveTo(17.23f, 3.97f)
        lineTo(17.23f, 7.57f)
        lineTo(13.63f, 7.57f)
      }
    }.build()
  }

  /** 水平三圆点「更多」(⋯) */
  val MoreHorizontalSolid: ImageVector by lazy {
    ImageVector.Builder(
      name = "MoreHorizontalSolid",
      defaultWidth = 24.dp,
      defaultHeight = 24.dp,
      viewportWidth = 24f,
      viewportHeight = 24f,
    ).apply {
      path(fill = SolidColor(Color.Black)) {
        listOf(5.5f, 12.0f, 18.5f).forEach { cx ->
          moveTo(cx + 1.85f, 12f)
          arcTo(1.85f, 1.85f, 0f, true, true, cx - 1.85f, 12f)
          arcTo(1.85f, 1.85f, 0f, true, true, cx + 1.85f, 12f)
          close()
        }
      }
    }.build()
  }

  /** 3 条纯横杠实心扁平目录图标（原型 v6 精确路径） */
  val ChapterListSolid: ImageVector by lazy {
    ImageVector.Builder(
      name = "ChapterListSolid",
      defaultWidth = 24.dp,
      defaultHeight = 24.dp,
      viewportWidth = 24f,
      viewportHeight = 24f,
    ).apply {
      path(fill = SolidColor(Color.Black)) {
        // Bar 1: (3, 5, 18x2.4, r=1.2)
        moveTo(4.2f, 5.0f)
        horizontalLineTo(19.8f)
        arcTo(1.2f, 1.2f, 0f, false, true, 19.8f, 7.4f)
        horizontalLineTo(4.2f)
        arcTo(1.2f, 1.2f, 0f, false, true, 4.2f, 5.0f)
        close()
        // Bar 2: (3, 10.8, 18x2.4, r=1.2)
        moveTo(4.2f, 10.8f)
        horizontalLineTo(19.8f)
        arcTo(1.2f, 1.2f, 0f, false, true, 19.8f, 13.2f)
        horizontalLineTo(4.2f)
        arcTo(1.2f, 1.2f, 0f, false, true, 4.2f, 10.8f)
        close()
        // Bar 3: (3, 16.6, 12x2.4, r=1.2)
        moveTo(4.2f, 16.6f)
        horizontalLineTo(13.8f)
        arcTo(1.2f, 1.2f, 0f, false, true, 13.8f, 19.0f)
        horizontalLineTo(4.2f)
        arcTo(1.2f, 1.2f, 0f, false, true, 4.2f, 16.6f)
        close()
      }
    }.build()
  }

  /** 实心扁平书签列表图标（原型 v6 精确路径） */
  val BookmarkListSolid: ImageVector by lazy {
    ImageVector.Builder(
      name = "BookmarkListSolid",
      defaultWidth = 24.dp,
      defaultHeight = 24.dp,
      viewportWidth = 24f,
      viewportHeight = 24f,
    ).apply {
      path(fill = SolidColor(Color.Black)) {
        moveTo(5.5f, 4.2f)
        arcTo(2.2f, 2.2f, 0f, false, true, 7.7f, 2.0f)
        horizontalLineTo(16.3f)
        arcTo(2.2f, 2.2f, 0f, false, true, 18.5f, 4.2f)
        verticalLineTo(20.7f)
        arcTo(0.9f, 0.9f, 0f, false, true, 17.1f, 21.45f)
        lineTo(12.0f, 17.95f)
        lineTo(6.9f, 21.45f)
        arcTo(0.9f, 0.9f, 0f, false, true, 5.5f, 20.7f)
        verticalLineTo(4.2f)
        close()
      }
    }.build()
  }

  /** 实心速记笔图标（原型 v6 精确路径） */
  val QuickNotePenSolid: ImageVector by lazy {
    ImageVector.Builder(
      name = "QuickNotePenSolid",
      defaultWidth = 24.dp,
      defaultHeight = 24.dp,
      viewportWidth = 24f,
      viewportHeight = 24f,
    ).apply {
      path(fill = SolidColor(Color.Black)) {
        moveTo(17.2f, 2.9f)
        arcTo(2.5f, 2.5f, 0f, false, true, 20.75f, 6.45f)
        lineTo(9.3f, 17.9f)
        arcTo(3.4f, 3.4f, 0f, false, true, 7.65f, 18.8f)
        lineTo(3.65f, 19.8f)
        arcTo(0.8f, 0.8f, 0f, false, true, 2.7f, 18.85f)
        lineTo(3.7f, 14.85f)
        arcTo(3.4f, 3.4f, 0f, false, true, 4.6f, 13.2f)
        lineTo(17.2f, 2.9f)
        close()
      }
    }.build()
  }

  /** 实心月亮图标（原型 v6 精确路径） */
  val MoonSolid: ImageVector by lazy {
    ImageVector.Builder(
      name = "MoonSolid",
      defaultWidth = 24.dp,
      defaultHeight = 24.dp,
      viewportWidth = 24f,
      viewportHeight = 24f,
    ).apply {
      path(fill = SolidColor(Color.Black)) {
        moveTo(21.1f, 14.9f)
        arcTo(9.2f, 9.2f, 0f, true, true, 9.1f, 2.9f)
        arcTo(0.85f, 0.85f, 0f, false, true, 10.12f, 3.98f)
        arcTo(7.4f, 7.4f, 0f, false, false, 20.02f, 13.88f)
        arcTo(0.85f, 0.85f, 0f, false, true, 21.1f, 14.9f)
        close()
      }
    }.build()
  }

  /** 实心「区间截断」图标 (|▪|) - 原型 v6 精确路径 */
  val TrimIntervalSolid: ImageVector by lazy {
    ImageVector.Builder(
      name = "TrimIntervalSolid",
      defaultWidth = 24.dp,
      defaultHeight = 24.dp,
      viewportWidth = 24f,
      viewportHeight = 24f,
    ).apply {
      path(fill = SolidColor(Color.Black)) {
        // Left vertical cut bar: (2.2, 4.5, 2.6x15, r=1.3)
        moveTo(2.2f, 5.8f)
        arcTo(1.3f, 1.3f, 0f, false, true, 4.8f, 5.8f)
        verticalLineTo(18.2f)
        arcTo(1.3f, 1.3f, 0f, false, true, 2.2f, 18.2f)
        close()

        // Center solid rounded block: (7, 6.8, 10x10.4, r=2.8)
        moveTo(9.8f, 6.8f)
        horizontalLineTo(14.2f)
        arcTo(2.8f, 2.8f, 0f, false, true, 17.0f, 9.6f)
        verticalLineTo(14.4f)
        arcTo(2.8f, 2.8f, 0f, false, true, 14.2f, 17.2f)
        horizontalLineTo(9.8f)
        arcTo(2.8f, 2.8f, 0f, false, true, 7.0f, 14.4f)
        verticalLineTo(9.6f)
        arcTo(2.8f, 2.8f, 0f, false, true, 9.8f, 6.8f)
        close()

        // Right vertical cut bar: (19.2, 4.5, 2.6x15, r=1.3)
        moveTo(19.2f, 5.8f)
        arcTo(1.3f, 1.3f, 0f, false, true, 21.8f, 5.8f)
        verticalLineTo(18.2f)
        arcTo(1.3f, 1.3f, 0f, false, true, 19.2f, 18.2f)
        close()
      }
    }.build()
  }

  /** 分离扇形占比圆图标（原型 v6 精确路径，线宽 1.9f） */
  val PieSummary: ImageVector by lazy {
    ImageVector.Builder(
      name = "PieSummary",
      defaultWidth = 24.dp,
      defaultHeight = 24.dp,
      viewportWidth = 24f,
      viewportHeight = 24f,
    ).apply {
      path(
        stroke = SolidColor(Color.Black),
        strokeLineWidth = 1.9f,
        strokeLineCap = StrokeCap.Round,
        strokeLineJoin = StrokeJoin.Round,
      ) {
        moveTo(21f, 12f)
        arcTo(9f, 9f, 0f, true, true, 12f, 3f)
        verticalLineTo(12f)
        horizontalLineTo(21f)
        close()
      }
      path(
        stroke = SolidColor(Color.Black),
        strokeLineWidth = 1.9f,
        strokeLineCap = StrokeCap.Round,
        strokeLineJoin = StrokeJoin.Round,
      ) {
        moveTo(15.5f, 3.7f)
        arcTo(9f, 9f, 0f, false, true, 20.3f, 8.5f)
        horizontalLineTo(15.5f)
        verticalLineTo(3.7f)
        close()
      }
    }.build()
  }

  /** 轻量下折角收起图标（原型 v6 精确路径） */
  val ChevronDownLight: ImageVector by lazy {
    ImageVector.Builder(
      name = "ChevronDownLight",
      defaultWidth = 24.dp,
      defaultHeight = 24.dp,
      viewportWidth = 24f,
      viewportHeight = 24f,
    ).apply {
      path(
        stroke = SolidColor(Color.Black),
        strokeLineWidth = 2.1f,
        strokeLineCap = StrokeCap.Round,
        strokeLineJoin = StrokeJoin.Round,
      ) {
        moveTo(5.5f, 9.0f)
        lineTo(12.0f, 15.5f)
        lineTo(18.5f, 9.0f)
      }
    }.build()
  }

  // ===== 底栏 4 图标（套装 B · 圆润三角 · 严格对齐原型 v6 24x24 路径） =====

  /** 在听（未选中：圆环 + 圆润播放三角线框） */
  val NavListeningOutline: ImageVector by lazy {
    ImageVector.Builder(
      name = "NavListeningOutline",
      defaultWidth = 24.dp,
      defaultHeight = 24.dp,
      viewportWidth = 24f,
      viewportHeight = 24f,
    ).apply {
      path(
        stroke = SolidColor(Color.Black),
        strokeLineWidth = 1.9f,
        strokeLineCap = StrokeCap.Round,
        strokeLineJoin = StrokeJoin.Round,
      ) {
        // Circle(12, 12, r=8.6)
        moveTo(20.6f, 12f)
        arcTo(8.6f, 8.6f, 0f, true, true, 3.4f, 12f)
        arcTo(8.6f, 8.6f, 0f, true, true, 20.6f, 12f)
        close()
      }
      path(
        stroke = SolidColor(Color.Black),
        strokeLineWidth = 1.9f,
        strokeLineCap = StrokeCap.Round,
        strokeLineJoin = StrokeJoin.Round,
      ) {
        moveTo(9.9f, 9.5f)
        curveTo(9.9f, 8.55f, 10.95f, 8.0f, 11.75f, 8.5f)
        lineTo(15.45f, 10.95f)
        curveTo(16.15f, 11.42f, 16.15f, 12.58f, 15.45f, 13.05f)
        lineTo(11.75f, 15.5f)
        curveTo(10.95f, 16.0f, 9.9f, 15.45f, 9.9f, 14.5f)
        close()
      }
    }.build()
  }

  /** 在听（选中：实心圆 + 镂空圆润播放三角） */
  val NavListeningFilled: ImageVector by lazy {
    ImageVector.Builder(
      name = "NavListeningFilled",
      defaultWidth = 24.dp,
      defaultHeight = 24.dp,
      viewportWidth = 24f,
      viewportHeight = 24f,
    ).apply {
      path(
        fill = SolidColor(Color.Black),
        pathFillType = PathFillType.EvenOdd,
      ) {
        moveTo(12f, 2.5f)
        arcTo(9.5f, 9.5f, 0f, true, true, 12f, 21.5f)
        arcTo(9.5f, 9.5f, 0f, true, true, 12f, 2.5f)
        close()
        moveTo(9.7f, 9.35f)
        curveTo(9.7f, 8.2f, 10.95f, 7.55f, 11.9f, 8.18f)
        lineTo(15.95f, 10.82f)
        curveTo(16.82f, 11.38f, 16.82f, 12.62f, 15.95f, 13.18f)
        lineTo(11.9f, 15.82f)
        curveTo(10.95f, 16.45f, 9.7f, 15.8f, 9.7f, 14.65f)
        close()
      }
    }.build()
  }

  /** 书库（未选中：四格圆角方框线框） */
  val NavLibraryOutline: ImageVector by lazy {
    ImageVector.Builder(
      name = "NavLibraryOutline",
      defaultWidth = 24.dp,
      defaultHeight = 24.dp,
      viewportWidth = 24f,
      viewportHeight = 24f,
    ).apply {
      val boxes = listOf(
        Pair(3.5f, 3.5f),
        Pair(13.5f, 3.5f),
        Pair(3.5f, 13.5f),
        Pair(13.5f, 13.5f),
      )
      boxes.forEach { (x, y) ->
        path(
          stroke = SolidColor(Color.Black),
          strokeLineWidth = 1.9f,
          strokeLineCap = StrokeCap.Round,
          strokeLineJoin = StrokeJoin.Round,
        ) {
          addRoundedRectPath(x, y, 7f, 7f, 2f)
        }
      }
    }.build()
  }

  /** 书库（选中：四格实心圆角方块） */
  val NavLibraryFilled: ImageVector by lazy {
    ImageVector.Builder(
      name = "NavLibraryFilled",
      defaultWidth = 24.dp,
      defaultHeight = 24.dp,
      viewportWidth = 24f,
      viewportHeight = 24f,
    ).apply {
      path(fill = SolidColor(Color.Black)) {
        addRoundedRectPath(3f, 3f, 8f, 8f, 2.4f)
        addRoundedRectPath(13f, 3f, 8f, 8f, 2.4f)
        addRoundedRectPath(3f, 13f, 8f, 8f, 2.4f)
        addRoundedRectPath(13f, 13f, 8f, 8f, 2.4f)
      }
    }.build()
  }

  /** 总结（选中：实心分离扇形占比圆） */
  val NavSummaryFilled: ImageVector by lazy {
    ImageVector.Builder(
      name = "NavSummaryFilled",
      defaultWidth = 24.dp,
      defaultHeight = 24.dp,
      viewportWidth = 24f,
      viewportHeight = 24f,
    ).apply {
      path(fill = SolidColor(Color.Black)) {
        moveTo(11f, 3.1f)
        arcTo(9f, 9f, 0f, true, false, 20.9f, 13f)
        horizontalLineTo(11f)
        verticalLineTo(3.1f)
        close()
      }
      path(fill = SolidColor(Color.Black)) {
        moveTo(13f, 2.5f)
        verticalLineTo(11f)
        horizontalLineTo(21.5f)
        arcTo(8.5f, 8.5f, 0f, false, false, 13f, 2.5f)
        close()
      }
    }.build()
  }

  /** 设置（未选中：双滑杆线框） */
  val NavSettingsOutline: ImageVector by lazy {
    ImageVector.Builder(
      name = "NavSettingsOutline",
      defaultWidth = 24.dp,
      defaultHeight = 24.dp,
      viewportWidth = 24f,
      viewportHeight = 24f,
    ).apply {
      path(
        stroke = SolidColor(Color.Black),
        strokeLineWidth = 1.9f,
        strokeLineCap = StrokeCap.Round,
        strokeLineJoin = StrokeJoin.Round,
      ) {
        moveTo(4f, 7f)
        horizontalLineTo(14f)
        moveTo(18f, 7f)
        horizontalLineTo(20f)
        moveTo(4f, 17f)
        horizontalLineTo(8f)
        moveTo(12f, 17f)
        horizontalLineTo(20f)
      }
      path(
        stroke = SolidColor(Color.Black),
        strokeLineWidth = 1.9f,
        strokeLineCap = StrokeCap.Round,
        strokeLineJoin = StrokeJoin.Round,
      ) {
        moveTo(18f, 7f)
        arcTo(2f, 2f, 0f, true, true, 14f, 7f)
        arcTo(2f, 2f, 0f, true, true, 18f, 7f)
        close()
        moveTo(12f, 17f)
        arcTo(2f, 2f, 0f, true, true, 8f, 17f)
        arcTo(2f, 2f, 0f, true, true, 12f, 17f)
        close()
      }
    }.build()
  }

  /** 设置（选中：双滑杆实心） */
  val NavSettingsFilled: ImageVector by lazy {
    ImageVector.Builder(
      name = "NavSettingsFilled",
      defaultWidth = 24.dp,
      defaultHeight = 24.dp,
      viewportWidth = 24f,
      viewportHeight = 24f,
    ).apply {
      path(fill = SolidColor(Color.Black)) {
        addRoundedRectPath(3f, 6f, 10f, 2.2f, 1.1f)
        moveTo(19.5f, 7.1f)
        arcTo(3f, 3f, 0f, true, true, 13.5f, 7.1f)
        arcTo(3f, 3f, 0f, true, true, 19.5f, 7.1f)
        close()
        addRoundedRectPath(11f, 15.8f, 10f, 2.2f, 1.1f)
        moveTo(10.5f, 16.9f)
        arcTo(3f, 3f, 0f, true, true, 4.5f, 16.9f)
        arcTo(3f, 3f, 0f, true, true, 10.5f, 16.9f)
        close()
      }
    }.build()
  }

  // ===== 顶栏极简线框图标（1.9f 统一线宽） =====

  val SearchFlat: ImageVector by lazy {
    ImageVector.Builder(
      name = "SearchFlat",
      defaultWidth = 24.dp,
      defaultHeight = 24.dp,
      viewportWidth = 24f,
      viewportHeight = 24f,
    ).apply {
      path(
        stroke = SolidColor(Color.Black),
        strokeLineWidth = 1.9f,
        strokeLineCap = StrokeCap.Round,
        strokeLineJoin = StrokeJoin.Round,
      ) {
        moveTo(18f, 11f)
        arcTo(7f, 7f, 0f, true, true, 4f, 11f)
        arcTo(7f, 7f, 0f, true, true, 18f, 11f)
        close()
        moveTo(21f, 21f)
        lineTo(16.7f, 16.7f)
      }
    }.build()
  }

  val SortFlat: ImageVector by lazy {
    ImageVector.Builder(
      name = "SortFlat",
      defaultWidth = 24.dp,
      defaultHeight = 24.dp,
      viewportWidth = 24f,
      viewportHeight = 24f,
    ).apply {
      path(
        stroke = SolidColor(Color.Black),
        strokeLineWidth = 1.9f,
        strokeLineCap = StrokeCap.Round,
        strokeLineJoin = StrokeJoin.Round,
      ) {
        moveTo(4f, 7f)
        horizontalLineTo(20f)
        moveTo(7f, 12f)
        horizontalLineTo(17f)
        moveTo(10f, 17f)
        horizontalLineTo(14f)
      }
    }.build()
  }

  val ColumnsOneFlat: ImageVector by lazy {
    ImageVector.Builder(
      name = "ColumnsOneFlat",
      defaultWidth = 24.dp,
      defaultHeight = 24.dp,
      viewportWidth = 24f,
      viewportHeight = 24f,
    ).apply {
      path(
        stroke = SolidColor(Color.Black),
        strokeLineWidth = 1.9f,
        strokeLineCap = StrokeCap.Round,
        strokeLineJoin = StrokeJoin.Round,
      ) {
        addRoundedRectPath(3.5f, 4.5f, 17f, 6f, 2f)
        addRoundedRectPath(3.5f, 13.5f, 17f, 6f, 2f)
      }
    }.build()
  }

  val ColumnsTwoFlat: ImageVector by lazy {
    ImageVector.Builder(
      name = "ColumnsTwoFlat",
      defaultWidth = 24.dp,
      defaultHeight = 24.dp,
      viewportWidth = 24f,
      viewportHeight = 24f,
    ).apply {
      path(
        stroke = SolidColor(Color.Black),
        strokeLineWidth = 1.9f,
        strokeLineCap = StrokeCap.Round,
        strokeLineJoin = StrokeJoin.Round,
      ) {
        addRoundedRectPath(3.5f, 3.5f, 7f, 7f, 1.8f)
        addRoundedRectPath(13.5f, 3.5f, 7f, 7f, 1.8f)
        addRoundedRectPath(3.5f, 13.5f, 7f, 7f, 1.8f)
        addRoundedRectPath(13.5f, 13.5f, 7f, 7f, 1.8f)
      }
    }.build()
  }

  val ColumnsThreeFlat: ImageVector by lazy {
    ImageVector.Builder(
      name = "ColumnsThreeFlat",
      defaultWidth = 24.dp,
      defaultHeight = 24.dp,
      viewportWidth = 24f,
      viewportHeight = 24f,
    ).apply {
      path(
        stroke = SolidColor(Color.Black),
        strokeLineWidth = 1.8f,
        strokeLineCap = StrokeCap.Round,
        strokeLineJoin = StrokeJoin.Round,
      ) {
        val cols = listOf(3.2f, 9.75f, 16.3f)
        val rows = listOf(5.2f, 13.3f)
        rows.forEach { y ->
          cols.forEach { x ->
            addRoundedRectPath(x, y, 4.5f, 5.5f, 1.2f)
          }
        }
      }
    }.build()
  }
}

private fun androidx.compose.ui.graphics.vector.PathBuilder.addRoundedRectPath(
  x: Float,
  y: Float,
  width: Float,
  height: Float,
  radius: Float,
) {
  val r = radius.coerceAtMost(minOf(width, height) / 2f)
  moveTo(x + r, y)
  horizontalLineTo(x + width - r)
  arcTo(r, r, 0f, false, true, x + width, y + r)
  verticalLineTo(y + height - r)
  arcTo(r, r, 0f, false, true, x + width - r, y + height)
  horizontalLineTo(x + r)
  arcTo(r, r, 0f, false, true, x, y + height - r)
  verticalLineTo(y + r)
  arcTo(r, r, 0f, false, true, x + r, y)
  close()
}
