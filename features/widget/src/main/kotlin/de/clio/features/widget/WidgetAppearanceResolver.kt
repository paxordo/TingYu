package de.clio.features.widget

import de.clio.core.data.AccentPalette
import de.clio.core.data.Book
import de.clio.core.data.DarkSchedule
import de.clio.core.data.DarkSurfaceTheme
import de.clio.core.data.LightSurfaceTheme
import de.clio.core.data.ThemeMode
import de.clio.core.data.durationMs
import de.clio.core.data.markForPosition
import java.time.LocalTime
import java.time.ZonedDateTime

internal enum class WidgetLayoutVariant {
  Standard4x2,
  Compact4x1,
}

internal data class WidgetThemeColors(
  val isDark: Boolean,
  val cardBg: Int,
  val cardBorder: Int,
  val textPrimary: Int,
  val textSecondary: Int,
  val textTertiary: Int,
  val trackBg: Int,
  val accentColor: Int,
  val playBg: Int,
  val playFg: Int,
  val iconTint: Int,
  val coverBorder: Int,
)

internal data class WidgetThemePair(
  val day: WidgetThemeColors,
  val night: WidgetThemeColors,
  val followsSystemDayNight: Boolean,
)

internal data class WidgetChapterInfo(
  val playedMs: Long,
  val durationMs: Long,
  val progress: Float,
  val currentMarkIndex: Int,
  val totalMarks: Int,
)

internal fun resolveWidgetLayoutVariant(
  isCompactProvider: Boolean,
  minHeightDp: Int,
): WidgetLayoutVariant {
  if (isCompactProvider) return WidgetLayoutVariant.Compact4x1
  if (minHeightDp in 1..99) return WidgetLayoutVariant.Compact4x1
  return WidgetLayoutVariant.Standard4x2
}

internal fun resolveWidgetIsDark(
  themeMode: ThemeMode,
  darkSchedule: DarkSchedule,
  isSystemDark: Boolean,
  now: LocalTime = LocalTime.now(),
): Boolean = when (themeMode) {
  ThemeMode.Light -> false
  ThemeMode.FollowSystem, ThemeMode.Dynamic -> isSystemDark
  ThemeMode.Scheduled -> darkSchedule.isDarkAt(now)
  else -> true
}

internal fun resolveWidgetThemePair(
  themeMode: ThemeMode,
  darkSchedule: DarkSchedule,
  lightSurfaceTheme: LightSurfaceTheme,
  darkSurfaceTheme: DarkSurfaceTheme,
  accentPalette: AccentPalette,
  isSystemDark: Boolean,
  now: LocalTime = LocalTime.now(),
): WidgetThemePair {
  return if (themeMode == ThemeMode.FollowSystem || themeMode == ThemeMode.Dynamic) {
    WidgetThemePair(
      day = resolveWidgetThemeColors(
        themeMode = themeMode,
        darkSchedule = darkSchedule,
        lightSurfaceTheme = lightSurfaceTheme,
        darkSurfaceTheme = darkSurfaceTheme,
        accentPalette = accentPalette,
        isSystemDark = false,
        now = now,
      ),
      night = resolveWidgetThemeColors(
        themeMode = themeMode,
        darkSchedule = darkSchedule,
        lightSurfaceTheme = lightSurfaceTheme,
        darkSurfaceTheme = darkSurfaceTheme,
        accentPalette = accentPalette,
        isSystemDark = true,
        now = now,
      ),
      followsSystemDayNight = true,
    )
  } else {
    val fixed = resolveWidgetThemeColors(
      themeMode = themeMode,
      darkSchedule = darkSchedule,
      lightSurfaceTheme = lightSurfaceTheme,
      darkSurfaceTheme = darkSurfaceTheme,
      accentPalette = accentPalette,
      isSystemDark = isSystemDark,
      now = now,
    )
    WidgetThemePair(
      day = fixed,
      night = fixed,
      followsSystemDayNight = false,
    )
  }
}

internal fun resolveWidgetThemeColors(
  themeMode: ThemeMode,
  darkSchedule: DarkSchedule,
  lightSurfaceTheme: LightSurfaceTheme,
  darkSurfaceTheme: DarkSurfaceTheme,
  accentPalette: AccentPalette,
  isSystemDark: Boolean,
  now: LocalTime = LocalTime.now(),
): WidgetThemeColors {
  val isDark = resolveWidgetIsDark(
    themeMode = themeMode,
    darkSchedule = darkSchedule,
    isSystemDark = isSystemDark,
    now = now,
  )
  val accent = when (accentPalette) {
    AccentPalette.InkBlue -> if (isDark) 0xFF7CB2D9.toInt() else 0xFF2B5B7C.toInt()
    AccentPalette.WarmTea -> if (isDark) 0xFFD9A782.toInt() else 0xFF8A5A3B.toInt()
    AccentPalette.PineGreen -> if (isDark) 0xFF7FB69E.toInt() else 0xFF2D6A5B.toInt()
    AccentPalette.TwilightPlum -> if (isDark) 0xFFC09FD6.toInt() else 0xFF6B4E7C.toInt()
    AccentPalette.Terracotta -> if (isDark) 0xFFE29280.toInt() else 0xFF9E4B3B.toInt()
  }

  return if (!isDark) {
    when (lightSurfaceTheme) {
      LightSurfaceTheme.WarmPaper -> WidgetThemeColors(
        isDark = false,
        cardBg = 0xFFFBF9F4.toInt(),
        cardBorder = 0x1C26211B,
        textPrimary = 0xFF26211B.toInt(),
        textSecondary = 0xFF6E6458.toInt(),
        textTertiary = 0xFF8E8376.toInt(),
        trackBg = 0x1F26211B,
        accentColor = accent,
        playBg = 0xFF26211B.toInt(),
        playFg = 0xFFFAF7F2.toInt(),
        iconTint = 0xDB26211B.toInt(),
        coverBorder = 0x2226211B,
      )
      LightSurfaceTheme.PorcelainGray -> WidgetThemeColors(
        isDark = false,
        cardBg = 0xFFFFFFFF.toInt(),
        cardBorder = 0x1A1D222B,
        textPrimary = 0xFF1D222B.toInt(),
        textSecondary = 0xFF666F7D.toInt(),
        textTertiary = 0xFF8992A0.toInt(),
        trackBg = 0x1F1D222B,
        accentColor = accent,
        playBg = 0xFF1D222B.toInt(),
        playFg = 0xFFFFFFFF.toInt(),
        iconTint = 0xDB1D222B.toInt(),
        coverBorder = 0x221D222B,
      )
      LightSurfaceTheme.SageMist -> WidgetThemeColors(
        isDark = false,
        cardBg = 0xFFF7FBF8.toInt(),
        cardBorder = 0x1F213026,
        textPrimary = 0xFF213026.toInt(),
        textSecondary = 0xFF5A6D5F.toInt(),
        textTertiary = 0xFF7B8E80.toInt(),
        trackBg = 0x21213026,
        accentColor = accent,
        playBg = 0xFF213026.toInt(),
        playFg = 0xFFF5FAF6.toInt(),
        iconTint = 0xDB213026.toInt(),
        coverBorder = 0x24213026,
      )
    }
  } else {
    when (darkSurfaceTheme) {
      DarkSurfaceTheme.DeepFogBlue -> WidgetThemeColors(
        isDark = true,
        cardBg = 0xFF161C26.toInt(),
        cardBorder = 0x1CFFFFFF,
        textPrimary = 0xFFEFF3F8.toInt(),
        textSecondary = 0xFF96A5B8.toInt(),
        textTertiary = 0xFF74849A.toInt(),
        trackBg = 0x26FFFFFF,
        accentColor = accent,
        playBg = 0xFFEEF2F7.toInt(),
        playFg = 0xFF101620.toInt(),
        iconTint = 0xDCEFF3F8.toInt(),
        coverBorder = 0x1CFFFFFF,
      )
      DarkSurfaceTheme.WarmCharcoal -> WidgetThemeColors(
        isDark = true,
        cardBg = 0xFF23201D.toInt(),
        cardBorder = 0x1CFFFFFF,
        textPrimary = 0xFFEFE9E0.toInt(),
        textSecondary = 0xFFA89F93.toInt(),
        textTertiary = 0xFF847B70.toInt(),
        trackBg = 0x26FFFFFF,
        accentColor = accent,
        playBg = 0xFFEFE9E0.toInt(),
        playFg = 0xFF1B1815.toInt(),
        iconTint = 0xDCEFE9E0.toInt(),
        coverBorder = 0x1CFFFFFF,
      )
      DarkSurfaceTheme.PineMistGreen -> WidgetThemeColors(
        isDark = true,
        cardBg = 0xFF162420.toInt(),
        cardBorder = 0x1CFFFFFF,
        textPrimary = 0xFFE9F2EE.toInt(),
        textSecondary = 0xFF93ACA3.toInt(),
        textTertiary = 0xFF708A81.toInt(),
        trackBg = 0x26FFFFFF,
        accentColor = accent,
        playBg = 0xFFE9F2EE.toInt(),
        playFg = 0xFF0E1916.toInt(),
        iconTint = 0xDCE9F2EE.toInt(),
        coverBorder = 0x1CFFFFFF,
      )
      DarkSurfaceTheme.SoftGraphite -> WidgetThemeColors(
        isDark = true,
        cardBg = 0xFF1D1F24.toInt(),
        cardBorder = 0x1CFFFFFF,
        textPrimary = 0xFFECEEF2.toInt(),
        textSecondary = 0xFF9A9FAB.toInt(),
        textTertiary = 0xFF787D8A.toInt(),
        trackBg = 0x26FFFFFF,
        accentColor = accent,
        playBg = 0xFFECEEF2.toInt(),
        playFg = 0xFF141518.toInt(),
        iconTint = 0xDCECEEF2.toInt(),
        coverBorder = 0x1CFFFFFF,
      )
    }
  }
}

internal fun computeWidgetChapterInfo(book: Book): WidgetChapterInfo {
  val mark = book.currentChapter.markForPosition(book.content.positionInChapter)
  val durationMs = if (mark.endMs > mark.startMs) (mark.endMs - mark.startMs + 1L) else 0L
  val playedMs = (book.content.positionInChapter - mark.startMs).coerceIn(0L, durationMs)
  val progress = if (durationMs > 0L) (playedMs.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f) else 0f

  val currentChapterIdx = book.content.currentChapterIndex.coerceIn(0, (book.chapters.size - 1).coerceAtLeast(0))
  val marksBefore = book.chapters.take(currentChapterIdx).sumOf { it.chapterMarks.size }
  val markOffsetInChapter = book.currentChapter.chapterMarks.indexOf(mark).coerceAtLeast(0)
  val totalMarks = book.chapters.sumOf { it.chapterMarks.size }.coerceAtLeast(1)
  val currentMarkIndex = (marksBefore + markOffsetInChapter + 1).coerceIn(1, totalMarks)

  return WidgetChapterInfo(
    playedMs = playedMs,
    durationMs = durationMs,
    progress = progress,
    currentMarkIndex = currentMarkIndex,
    totalMarks = totalMarks,
  )
}

internal fun computeChapterProgress(book: Book): Float = computeWidgetChapterInfo(book).progress

internal fun formatWidgetTime(ms: Long): String {
  val totalSeconds = (ms.coerceAtLeast(0L) / 1000L)
  val hours = totalSeconds / 3600L
  val minutes = (totalSeconds % 3600L) / 60L
  val seconds = totalSeconds % 60L
  return if (hours > 0L) {
    "%d:%02d:%02d".format(hours, minutes, seconds)
  } else {
    "%02d:%02d".format(minutes, seconds)
  }
}

internal fun formatWidgetTimePair(
  playedMs: Long,
  durationMs: Long,
): String = "${formatWidgetTime(playedMs)} / ${formatWidgetTime(durationMs)}"

internal fun computeNextScheduledWidgetRefreshMillis(
  schedule: DarkSchedule,
  now: ZonedDateTime = ZonedDateTime.now(),
): Long? {
  if (schedule.startMinutes == schedule.endMinutes) return null
  val today = now.toLocalDate()
  val zone = now.zone
  val candidates = listOf(
    today.atTime(schedule.startTime()).atZone(zone),
    today.atTime(schedule.endTime()).atZone(zone),
    today.plusDays(1).atTime(schedule.startTime()).atZone(zone),
    today.plusDays(1).atTime(schedule.endTime()).atZone(zone),
  )
  val nextBoundary = candidates
    .filter { it.isAfter(now) }
    .minByOrNull { it.toInstant() }
    ?: return null
  return nextBoundary.plusSeconds(2L).toInstant().toEpochMilli()
}
