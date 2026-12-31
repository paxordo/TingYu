package de.clio.features.widget

import android.app.AlarmManager
import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.res.Configuration
import android.content.res.Resources
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PorterDuff
import android.graphics.PorterDuffColorFilter
import android.graphics.PorterDuffXfermode
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.drawable.Icon
import android.os.Build
import android.view.View
import android.widget.RemoteViews
import androidx.annotation.DrawableRes
import androidx.annotation.IdRes
import androidx.core.content.ContextCompat
import androidx.core.graphics.drawable.toBitmap
import androidx.datastore.core.DataStore
import coil.imageLoader
import coil.request.ImageRequest
import de.clio.app.features.widget.BaseWidgetProvider
import de.clio.app.features.widget.CompactWidgetProvider
import de.clio.core.common.AppLocaleHelper
import de.clio.core.data.AccentPalette
import de.clio.core.data.Book
import de.clio.core.data.BookId
import de.clio.core.data.DarkSchedule
import de.clio.core.data.DarkSurfaceTheme
import de.clio.core.data.LightSurfaceTheme
import de.clio.core.data.ThemeMode
import de.clio.core.data.formatDisplayChapterName
import de.clio.core.data.markForPosition
import de.clio.core.data.repo.BookRepository
import de.clio.core.data.store.AccentPaletteStore
import de.clio.core.data.store.CurrentBookStore
import de.clio.core.data.store.DarkScheduleStore
import de.clio.core.data.store.DarkSurfaceThemeStore
import de.clio.core.data.store.LightSurfaceThemeStore
import de.clio.core.data.store.ThemeModeStore
import de.clio.core.logging.api.Logger
import de.clio.core.playback.notification.MainActivityIntentProvider
import de.clio.core.playback.playstate.PlayStateManager
import de.clio.core.playback.receiver.WidgetButtonReceiver
import de.clio.core.ui.dpToPxRounded
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn
import kotlinx.coroutines.CoroutineExceptionHandler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import java.io.ByteArrayOutputStream
import java.time.ZonedDateTime
import de.clio.core.strings.R as StringsR
import de.clio.core.ui.R as UiR

@SingleIn(AppScope::class)
@Inject
class WidgetUpdater(
  private val context: Context,
  private val repo: BookRepository,
  @CurrentBookStore
  private val currentBookStore: DataStore<BookId?>,
  @ThemeModeStore
  private val themeModeStore: DataStore<ThemeMode>,
  @DarkScheduleStore
  private val darkScheduleStore: DataStore<DarkSchedule>,
  @LightSurfaceThemeStore
  private val lightSurfaceThemeStore: DataStore<LightSurfaceTheme>,
  @DarkSurfaceThemeStore
  private val darkSurfaceThemeStore: DataStore<DarkSurfaceTheme>,
  @AccentPaletteStore
  private val accentPaletteStore: DataStore<AccentPalette>,
  private val playStateManager: PlayStateManager,
  private val mainActivityIntentProvider: MainActivityIntentProvider,
) {

  private val appWidgetManager = AppWidgetManager.getInstance(context)

  private val scope = CoroutineScope(
    SupervisorJob() + Dispatchers.IO + CoroutineExceptionHandler { _, throwable ->
      Logger.e(throwable, "Widget update failed")
    },
  )
  private val jobLock = Any()
  private var updateJob: Job? = null

  fun update() {
    val _ = updateAsync()
  }

  fun updateAsync(): Job {
    return synchronized(jobLock) {
      val previousJob = updateJob
      val job = scope.launch {
        previousJob?.cancelAndJoin()
        performUpdate()
      }
      updateJob = job
      job
    }
  }

  private suspend fun performUpdate() {
    val standardIds = appWidgetManager.getAppWidgetIds(
      ComponentName(context, BaseWidgetProvider::class.java),
    )
    val compactIds = appWidgetManager.getAppWidgetIds(
      ComponentName(context, CompactWidgetProvider::class.java),
    )
    val themeMode = themeModeStore.data.first()
    val darkSchedule = darkScheduleStore.data.first()
    val hasWidgets = standardIds.isNotEmpty() || compactIds.isNotEmpty()
    syncScheduledThemeAlarm(
      themeMode = themeMode,
      darkSchedule = darkSchedule,
      hasWidgets = hasWidgets,
    )
    if (!hasWidgets) {
      return
    }

    val book = currentBookStore.data.first()?.let { repo.get(it) }
    val isSystemDark =
      (context.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES
    val themePair = resolveWidgetThemePair(
      themeMode = themeMode,
      darkSchedule = darkSchedule,
      lightSurfaceTheme = lightSurfaceThemeStore.data.first(),
      darkSurfaceTheme = darkSurfaceThemeStore.data.first(),
      accentPalette = accentPaletteStore.data.first(),
      isSystemDark = isSystemDark,
    )
    val stringContext = localizedContext()
    val isPlaying = playStateManager.playState == PlayStateManager.PlayState.Playing

    for (widgetId in standardIds) {
      updateWidgetForId(
        book = book,
        widgetId = widgetId,
        isCompactProvider = false,
        themePair = themePair,
        isSystemDark = isSystemDark,
        isPlaying = isPlaying,
        stringContext = stringContext,
      )
    }
    for (widgetId in compactIds) {
      updateWidgetForId(
        book = book,
        widgetId = widgetId,
        isCompactProvider = true,
        themePair = themePair,
        isSystemDark = isSystemDark,
        isPlaying = isPlaying,
        stringContext = stringContext,
      )
    }
  }

  private fun localizedContext(): Context {
    val systemLocale = runCatching {
      Resources.getSystem().configuration.locales[0]
    }.getOrNull()
    val targetLocale = AppLocaleHelper.overrideLocaleOrNull()
      ?: systemLocale
      ?: AppLocaleHelper.currentLocale()
    return try {
      val config = Configuration(context.resources.configuration)
      config.setLocale(targetLocale)
      context.createConfigurationContext(config)
    } catch (_: Exception) {
      context
    }
  }

  private fun syncScheduledThemeAlarm(
    themeMode: ThemeMode,
    darkSchedule: DarkSchedule,
    hasWidgets: Boolean,
  ) {
    val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
    val intent = Intent(context, BaseWidgetProvider::class.java).apply {
      action = BaseWidgetProvider.ACTION_SCHEDULED_THEME_REFRESH
    }
    val pendingIntent = PendingIntent.getBroadcast(
      context,
      SCHEDULED_REFRESH_REQUEST_CODE,
      intent,
      PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
    )
    if (!hasWidgets || themeMode != ThemeMode.Scheduled) {
      try {
        alarmManager.cancel(pendingIntent)
      } catch (_: Exception) {
      }
      return
    }
    val triggerAtMillis = computeNextScheduledWidgetRefreshMillis(darkSchedule, ZonedDateTime.now())
      ?: run {
        try {
          alarmManager.cancel(pendingIntent)
        } catch (_: Exception) {
        }
        return
      }
    try {
      alarmManager.setAndAllowWhileIdle(AlarmManager.RTC, triggerAtMillis, pendingIntent)
    } catch (_: Exception) {
    }
  }

  private suspend fun updateWidgetForId(
    book: Book?,
    widgetId: Int,
    isCompactProvider: Boolean,
    themePair: WidgetThemePair,
    isSystemDark: Boolean,
    isPlaying: Boolean,
    stringContext: Context,
  ) {
    val options = appWidgetManager.getAppWidgetOptions(widgetId)
    val minWidthDp = options.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, 0)
    val minHeightDp = options.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT, 0)
    val variant = resolveWidgetLayoutVariant(
      isCompactProvider = isCompactProvider,
      minHeightDp = minHeightDp,
    )
    val isStandard = variant == WidgetLayoutVariant.Standard4x2
    val layoutRes = if (isStandard) R.layout.widget else R.layout.widget_compact
    val remoteViews = RemoteViews(context.packageName, layoutRes)

    val defaultWidthDp = 316
    val defaultHeightDp = if (isStandard) 146 else 68
    val cardWidthDp = minWidthDp.takeIf { it >= 160 } ?: defaultWidthDp
    val cardHeightDp = minHeightDp.takeIf { it >= 48 } ?: defaultHeightDp
    val cardRadiusDp = if (isStandard) 24f else 20f

    // Render card, progress capsule, and controls as compact PNG Bitmaps.
    // On Android 12+ when following system day/night, provide both light and dark Icons/colors
    // so OEM launchers (e.g. HyperOS) switch instantaneously at 0ms even when the app is killed.
    val rawCardW = context.dpToPxRounded(cardWidthDp.toFloat())
    val rawCardH = context.dpToPxRounded(cardHeightDp.toFloat())
    val rawCardR = context.dpToPxRounded(cardRadiusDp).toFloat()
    val scale = if (rawCardW > MAX_CARD_RENDER_WIDTH_PX) {
      MAX_CARD_RENDER_WIDTH_PX.toFloat() / rawCardW.toFloat()
    } else {
      1f
    }
    val cardW = (rawCardW * scale).toInt().coerceAtLeast(16)
    val cardH = (rawCardH * scale).toInt().coerceAtLeast(16)
    val cardR = rawCardR * scale

    remoteViews.applyThemedBitmap(R.id.widgetCardBg, themePair, isSystemDark) { colors ->
      renderRoundedCardBitmap(
        widthPx = cardW,
        heightPx = cardH,
        radiusPx = cardR,
        fillColor = colors.cardBg,
      )
    }

    remoteViews.applyThemedTextColor(R.id.title, themePair, isSystemDark) { it.textPrimary }
    remoteViews.applyThemedTextColor(R.id.summary, themePair, isSystemDark) { it.textSecondary }
    if (isStandard) {
      remoteViews.applyThemedTextColor(R.id.chapterMeta, themePair, isSystemDark) { it.textTertiary }
      remoteViews.applyThemedTextColor(R.id.timeText, themePair, isSystemDark) { it.textTertiary }
    }

    val wholeWidgetClickPI = mainActivityIntentProvider.toCurrentBook()
    remoteViews.setOnClickPendingIntent(R.id.wholeWidget, wholeWidgetClickPI)

    if (book != null) {
      bindPresentBook(
        remoteViews = remoteViews,
        book = book,
        variant = variant,
        themePair = themePair,
        isSystemDark = isSystemDark,
        isPlaying = isPlaying,
        stringContext = stringContext,
      )
    } else {
      bindAbsentBook(
        remoteViews = remoteViews,
        variant = variant,
        themePair = themePair,
        isSystemDark = isSystemDark,
        stringContext = stringContext,
      )
    }

    appWidgetManager.updateAppWidget(widgetId, remoteViews)
  }

  private suspend fun bindPresentBook(
    remoteViews: RemoteViews,
    book: Book,
    variant: WidgetLayoutVariant,
    themePair: WidgetThemePair,
    isSystemDark: Boolean,
    isPlaying: Boolean,
    stringContext: Context,
  ) {
    val isStandard = variant == WidgetLayoutVariant.Standard4x2
    val coverDp = if (isStandard) 66f else 42f
    val coverRadiusDp = if (isStandard) 12f else 11f
    val coverBitmap = loadRoundedCoverBitmap(
      coverFile = book.content.cover,
      sizePx = context.dpToPxRounded(coverDp),
      radiusPx = context.dpToPxRounded(coverRadiusDp).toFloat(),
    )
    if (coverBitmap != null) {
      remoteViews.setImageViewBitmap(R.id.imageView, coverBitmap)
    } else {
      remoteViews.setImageViewResource(R.id.imageView, UiR.drawable.album_art)
    }

    val currentMark = book.currentChapter.markForPosition(book.content.positionInChapter)
    val chapterTitle = formatDisplayChapterName(
      chapterName = currentMark.name ?: book.currentChapter.name,
      bookName = book.content.name,
      chapterUri = book.currentChapter.id.value,
      author = book.content.author,
    ) ?: book.currentChapter.name.orEmpty()

    remoteViews.setTextViewText(R.id.title, book.content.name)
    remoteViews.setTextViewText(R.id.summary, chapterTitle)

    val activeColors = if (isSystemDark) themePair.night else themePair.day
    val chapterInfo = computeWidgetChapterInfo(book)
    val barWidthPx = context.dpToPxRounded(if (isStandard) 232f else 284f)
    val barHeightPx = context.dpToPxRounded(if (isStandard) 4f else 3f).coerceAtLeast(3)
    remoteViews.setViewVisibility(R.id.progressBar, View.VISIBLE)
    // 动态进度条必须使用同步 setImageViewBitmap，避免澎湃 OS 桌面缓存 setImageIcon 导致进度条卡死单色不动
    remoteViews.setImageViewBitmap(
      R.id.progressBar,
      renderProgressCapsuleBitmap(
        widthPx = barWidthPx,
        heightPx = barHeightPx,
        progress = chapterInfo.progress,
        trackColor = activeColors.trackBg,
        fillColor = activeColors.accentColor,
      ),
    )

    if (isStandard) {
      if (chapterInfo.totalMarks > 1) {
        remoteViews.setViewVisibility(R.id.chapterMeta, View.VISIBLE)
        remoteViews.setTextViewText(
          R.id.chapterMeta,
          stringContext.getString(
            StringsR.string.widget_chapter_progress,
            chapterInfo.currentMarkIndex,
            chapterInfo.totalMarks,
          ),
        )
      } else {
        remoteViews.setViewVisibility(R.id.chapterMeta, View.GONE)
      }

      if (chapterInfo.durationMs > 0L) {
        remoteViews.setViewVisibility(R.id.timeText, View.VISIBLE)
        remoteViews.setTextViewText(
          R.id.timeText,
          formatWidgetTimePair(chapterInfo.playedMs, chapterInfo.durationMs),
        )
      } else {
        remoteViews.setViewVisibility(R.id.timeText, View.GONE)
      }
    }

    val playButtonSizePx = context.dpToPxRounded(if (isStandard) 46f else 36f)
    val playIconSizePx = context.dpToPxRounded(if (isStandard) 22f else 18f)
    val playOpticalOffsetX = context.dpToPxRounded(1f).toFloat()
    val playPauseIntent = WidgetButtonReceiver.pendingIntent(context, WidgetButtonReceiver.Action.PlayPause)

    // 播/停主按钮采用同步 setImageViewBitmap + 双图标位显隐切换，消除 setImageIcon 异步解码闪白与澎湃 OS 缓存问题
    remoteViews.setImageViewBitmap(
      R.id.playButton,
      renderWidgetPlayButtonBitmap(
        buttonSizePx = playButtonSizePx,
        iconSizePx = playIconSizePx,
        isPlaying = false,
        bgColor = activeColors.playBg,
        fgColor = activeColors.playFg,
        opticalOffsetX = playOpticalOffsetX,
      ),
    )
    remoteViews.setImageViewBitmap(
      R.id.pauseButton,
      renderWidgetPlayButtonBitmap(
        buttonSizePx = playButtonSizePx,
        iconSizePx = playIconSizePx,
        isPlaying = true,
        bgColor = activeColors.playBg,
        fgColor = activeColors.playFg,
        opticalOffsetX = 0f,
      ),
    )
    remoteViews.setViewVisibility(R.id.playButton, if (isPlaying) View.GONE else View.VISIBLE)
    remoteViews.setViewVisibility(R.id.pauseButton, if (isPlaying) View.VISIBLE else View.GONE)
    remoteViews.setOnClickPendingIntent(R.id.playButton, playPauseIntent)
    remoteViews.setOnClickPendingIntent(R.id.pauseButton, playPauseIntent)

    val seekIconPx = context.dpToPxRounded(if (isStandard) 23f else 20f)
    remoteViews.setViewVisibility(R.id.rewind, View.VISIBLE)
    remoteViews.applyThemedBitmap(R.id.rewind, themePair, isSystemDark) { colors ->
      renderTintedVectorBitmap(R.drawable.ic_widget_rewind, seekIconPx, colors.iconTint)
    }
    remoteViews.setOnClickPendingIntent(
      R.id.rewind,
      WidgetButtonReceiver.pendingIntent(context, WidgetButtonReceiver.Action.Rewind),
    )

    remoteViews.setViewVisibility(R.id.fastForward, View.VISIBLE)
    remoteViews.applyThemedBitmap(R.id.fastForward, themePair, isSystemDark) { colors ->
      renderTintedVectorBitmap(R.drawable.ic_widget_forward, seekIconPx, colors.iconTint)
    }
    remoteViews.setOnClickPendingIntent(
      R.id.fastForward,
      WidgetButtonReceiver.pendingIntent(context, WidgetButtonReceiver.Action.FastForward),
    )

    if (isStandard) {
      val chapterIconPx = context.dpToPxRounded(21f)
      remoteViews.setViewVisibility(R.id.skipPrevious, View.VISIBLE)
      remoteViews.applyThemedBitmap(R.id.skipPrevious, themePair, isSystemDark) { colors ->
        renderTintedVectorBitmap(R.drawable.ic_widget_prev, chapterIconPx, colors.iconTint)
      }
      remoteViews.setOnClickPendingIntent(
        R.id.skipPrevious,
        WidgetButtonReceiver.pendingIntent(context, WidgetButtonReceiver.Action.SkipPrevious),
      )

      remoteViews.setViewVisibility(R.id.skipNext, View.VISIBLE)
      remoteViews.applyThemedBitmap(R.id.skipNext, themePair, isSystemDark) { colors ->
        renderTintedVectorBitmap(R.drawable.ic_widget_next, chapterIconPx, colors.iconTint)
      }
      remoteViews.setOnClickPendingIntent(
        R.id.skipNext,
        WidgetButtonReceiver.pendingIntent(context, WidgetButtonReceiver.Action.SkipNext),
      )
    }
  }

  private suspend fun bindAbsentBook(
    remoteViews: RemoteViews,
    variant: WidgetLayoutVariant,
    themePair: WidgetThemePair,
    isSystemDark: Boolean,
    stringContext: Context,
  ) {
    val isStandard = variant == WidgetLayoutVariant.Standard4x2
    val coverDp = if (isStandard) 66f else 42f
    val coverRadiusDp = if (isStandard) 12f else 11f
    val fallbackBitmap = loadRoundedCoverBitmap(
      coverFile = null,
      sizePx = context.dpToPxRounded(coverDp),
      radiusPx = context.dpToPxRounded(coverRadiusDp).toFloat(),
    )
    if (fallbackBitmap != null) {
      remoteViews.setImageViewBitmap(R.id.imageView, fallbackBitmap)
    } else {
      remoteViews.setImageViewResource(R.id.imageView, UiR.drawable.album_art)
    }

    remoteViews.setTextViewText(R.id.title, stringContext.getString(StringsR.string.widget_no_book_title))
    remoteViews.setTextViewText(R.id.summary, stringContext.getString(StringsR.string.widget_no_book_summary))
    remoteViews.setViewVisibility(R.id.progressBar, View.INVISIBLE)
    remoteViews.setViewVisibility(R.id.rewind, View.INVISIBLE)
    remoteViews.setViewVisibility(R.id.fastForward, View.INVISIBLE)
    if (isStandard) {
      remoteViews.setViewVisibility(R.id.chapterMeta, View.GONE)
      remoteViews.setViewVisibility(R.id.timeText, View.GONE)
      remoteViews.setViewVisibility(R.id.skipPrevious, View.INVISIBLE)
      remoteViews.setViewVisibility(R.id.skipNext, View.INVISIBLE)
    }

    val activeColors = if (isSystemDark) themePair.night else themePair.day
    val playButtonSizePx = context.dpToPxRounded(if (isStandard) 46f else 36f)
    val playIconSizePx = context.dpToPxRounded(if (isStandard) 22f else 18f)
    remoteViews.setViewVisibility(R.id.playButton, View.VISIBLE)
    remoteViews.setViewVisibility(R.id.pauseButton, View.GONE)
    remoteViews.setImageViewBitmap(
      R.id.playButton,
      renderWidgetPlayButtonBitmap(
        buttonSizePx = playButtonSizePx,
        iconSizePx = playIconSizePx,
        isPlaying = false,
        bgColor = activeColors.playBg,
        fgColor = activeColors.playFg,
        opticalOffsetX = context.dpToPxRounded(1f).toFloat(),
      ),
    )
    remoteViews.setOnClickPendingIntent(R.id.playButton, mainActivityIntentProvider.toCurrentBook())
  }

  private fun RemoteViews.applyThemedTextColor(
    @IdRes viewId: Int,
    themePair: WidgetThemePair,
    isSystemDark: Boolean,
    selector: (WidgetThemeColors) -> Int,
  ) {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && themePair.followsSystemDayNight) {
      setColorInt(viewId, "setTextColor", selector(themePair.day), selector(themePair.night))
    } else {
      val active = if (isSystemDark) themePair.night else themePair.day
      setTextColor(viewId, selector(active))
    }
  }

  private fun RemoteViews.applyThemedBitmap(
    @IdRes viewId: Int,
    themePair: WidgetThemePair,
    isSystemDark: Boolean,
    renderer: (WidgetThemeColors) -> Bitmap,
  ) {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && themePair.followsSystemDayNight) {
      val dayIcon = renderer(themePair.day).toCompactPngIcon()
      val nightIcon = renderer(themePair.night).toCompactPngIcon()
      setIcon(viewId, "setImageIcon", dayIcon, nightIcon)
    } else {
      val active = if (isSystemDark) themePair.night else themePair.day
      setImageViewBitmap(viewId, renderer(active))
    }
  }

  private fun Bitmap.toCompactPngIcon(): Icon {
    val stream = ByteArrayOutputStream()
    compress(Bitmap.CompressFormat.PNG, 100, stream)
    val bytes = stream.toByteArray()
    return Icon.createWithData(bytes, 0, bytes.size)
  }

  private suspend fun loadRoundedCoverBitmap(
    coverFile: java.io.File?,
    sizePx: Int,
    radiusPx: Float,
  ): Bitmap? {
    val rawBitmap = if (coverFile != null) {
      context.imageLoader
        .execute(
          ImageRequest.Builder(context)
            .data(coverFile)
            .size(sizePx, sizePx)
            .fallback(UiR.drawable.album_art)
            .error(UiR.drawable.album_art)
            .allowHardware(false)
            .build(),
        )
        .drawable
        ?.toBitmap(sizePx, sizePx)
    } else {
      ContextCompat.getDrawable(context, UiR.drawable.album_art)?.toBitmap(sizePx, sizePx)
    } ?: return null
    return rawBitmap.toRoundedBitmap(radiusPx)
  }

  private fun Bitmap.toRoundedBitmap(radiusPx: Float): Bitmap {
    val output = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(output)
    val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    val rect = Rect(0, 0, width, height)
    val rectF = RectF(rect)
    canvas.drawRoundRect(rectF, radiusPx, radiusPx, paint)
    paint.xfermode = PorterDuffXfermode(PorterDuff.Mode.SRC_IN)
    canvas.drawBitmap(this, rect, rect, paint)
    return output
  }

  private fun renderRoundedCardBitmap(
    widthPx: Int,
    heightPx: Int,
    radiusPx: Float,
    fillColor: Int,
  ): Bitmap {
    val w = widthPx.coerceAtLeast(16)
    val h = heightPx.coerceAtLeast(16)
    val bitmap = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(bitmap)
    val rectF = RectF(0f, 0f, w.toFloat(), h.toFloat())
    val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
      style = Paint.Style.FILL
      color = fillColor
    }
    canvas.drawRoundRect(rectF, radiusPx, radiusPx, fillPaint)
    return bitmap
  }

  private fun renderProgressCapsuleBitmap(
    widthPx: Int,
    heightPx: Int,
    progress: Float,
    trackColor: Int,
    fillColor: Int,
  ): Bitmap {
    val w = widthPx.coerceAtLeast(16)
    val h = heightPx.coerceAtLeast(3)
    val bitmap = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(bitmap)
    val radius = h / 2f
    val paint = Paint(Paint.ANTI_ALIAS_FLAG)

    paint.color = trackColor
    canvas.drawRoundRect(RectF(0f, 0f, w.toFloat(), h.toFloat()), radius, radius, paint)

    val clamped = progress.coerceIn(0f, 1f)
    if (clamped > 0.002f) {
      val fillWidth = (w * clamped).coerceAtLeast(h.toFloat())
      paint.color = fillColor
      canvas.drawRoundRect(RectF(0f, 0f, fillWidth, h.toFloat()), radius, radius, paint)
    }
    return bitmap
  }

  private fun renderTintedVectorBitmap(
    @DrawableRes iconRes: Int,
    sizePx: Int,
    tintColor: Int,
  ): Bitmap {
    val size = sizePx.coerceAtLeast(12)
    val bitmap = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(bitmap)
    val drawable = ContextCompat.getDrawable(context, iconRes)?.mutate()
    if (drawable != null) {
      drawable.colorFilter = PorterDuffColorFilter(tintColor, PorterDuff.Mode.SRC_IN)
      drawable.setBounds(0, 0, size, size)
      drawable.draw(canvas)
    }
    return bitmap
  }

  private companion object {
    private const val SCHEDULED_REFRESH_REQUEST_CODE = 4201
    private const val MAX_CARD_RENDER_WIDTH_PX = 640
  }
}

internal fun renderWidgetPlayButtonBitmap(
  buttonSizePx: Int,
  iconSizePx: Int,
  isPlaying: Boolean,
  bgColor: Int,
  fgColor: Int,
  opticalOffsetX: Float,
): Bitmap {
  val size = buttonSizePx.coerceAtLeast(16)
  val bitmap = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
  val canvas = Canvas(bitmap)
  val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
    style = Paint.Style.FILL
    color = bgColor
  }
  val half = size / 2f
  canvas.drawCircle(half, half, half, bgPaint)

  val fgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
    style = Paint.Style.FILL
    color = fgColor
  }
  val glyphSize = iconSizePx.toFloat().coerceAtLeast(8f)
  val left = (size - glyphSize) / 2f + opticalOffsetX
  val top = (size - glyphSize) / 2f
  val scale = glyphSize / 24f

  if (isPlaying) {
    val radius = 1.5f * scale
    val barTop = top + 5.0f * scale
    val barBottom = top + 19.0f * scale
    canvas.drawRoundRect(
      RectF(left + 6.5f * scale, barTop, left + 10.3f * scale, barBottom),
      radius,
      radius,
      fgPaint,
    )
    canvas.drawRoundRect(
      RectF(left + 13.7f * scale, barTop, left + 17.5f * scale, barBottom),
      radius,
      radius,
      fgPaint,
    )
  } else {
    val path = Path().apply {
      moveTo(left + 7.8f * scale, top + 7.2f * scale)
      cubicTo(
        left + 7.8f * scale,
        top + 5.65f * scale,
        left + 9.5f * scale,
        top + 4.7f * scale,
        left + 10.82f * scale,
        top + 5.52f * scale,
      )
      lineTo(left + 18.1f * scale, top + 10.32f * scale)
      cubicTo(
        left + 19.32f * scale,
        top + 11.1f * scale,
        left + 19.32f * scale,
        top + 12.9f * scale,
        left + 18.1f * scale,
        top + 13.68f * scale,
      )
      lineTo(left + 10.82f * scale, top + 18.48f * scale)
      cubicTo(
        left + 9.5f * scale,
        top + 19.3f * scale,
        left + 7.8f * scale,
        top + 18.35f * scale,
        left + 7.8f * scale,
        top + 16.8f * scale,
      )
      close()
    }
    canvas.drawPath(path, fgPaint)
  }
  return bitmap
}
