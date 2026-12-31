package de.clio.features.widget

import de.clio.core.data.AccentPalette
import de.clio.core.data.Book
import de.clio.core.data.BookContent
import de.clio.core.data.BookId
import de.clio.core.data.Chapter
import de.clio.core.data.ChapterId
import de.clio.core.data.DarkSchedule
import de.clio.core.data.DarkSurfaceTheme
import de.clio.core.data.LightSurfaceTheme
import de.clio.core.data.MarkData
import de.clio.core.data.ThemeMode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZonedDateTime

class WidgetAppearanceResolverTest {

  @Test
  fun `layout variant adapts to compact provider and short height`() {
    assertEquals(
      WidgetLayoutVariant.Compact4x1,
      resolveWidgetLayoutVariant(isCompactProvider = true, minHeightDp = 160),
    )
    assertEquals(
      WidgetLayoutVariant.Compact4x1,
      resolveWidgetLayoutVariant(isCompactProvider = false, minHeightDp = 64),
    )
    assertEquals(
      WidgetLayoutVariant.Standard4x2,
      resolveWidgetLayoutVariant(isCompactProvider = false, minHeightDp = 120),
    )
    assertEquals(
      WidgetLayoutVariant.Standard4x2,
      resolveWidgetLayoutVariant(isCompactProvider = false, minHeightDp = 0),
    )
  }

  @Test
  fun `theme colors follow day night surfaces accent and dark schedule`() {
    val schedule = DarkSchedule(startMinutes = 22 * 60, endMinutes = 7 * 60)

    val dayColors = resolveWidgetThemeColors(
      themeMode = ThemeMode.Scheduled,
      darkSchedule = schedule,
      lightSurfaceTheme = LightSurfaceTheme.WarmPaper,
      darkSurfaceTheme = DarkSurfaceTheme.DeepFogBlue,
      accentPalette = AccentPalette.PineGreen,
      isSystemDark = true,
      now = LocalTime.of(14, 0),
    )
    assertFalse(dayColors.isDark)
    assertEquals(0xFFFBF9F4.toInt(), dayColors.cardBg)
    assertEquals(0xFF2D6A5B.toInt(), dayColors.accentColor)
    assertEquals(0xFF26211B.toInt(), dayColors.playBg)

    val nightColors = resolveWidgetThemeColors(
      themeMode = ThemeMode.Scheduled,
      darkSchedule = schedule,
      lightSurfaceTheme = LightSurfaceTheme.WarmPaper,
      darkSurfaceTheme = DarkSurfaceTheme.PineMistGreen,
      accentPalette = AccentPalette.InkBlue,
      isSystemDark = false,
      now = LocalTime.of(23, 30),
    )
    assertTrue(nightColors.isDark)
    assertEquals(0xFF162420.toInt(), nightColors.cardBg)
    assertEquals(0xFF7CB2D9.toInt(), nightColors.accentColor)
    assertEquals(0xFFE9F2EE.toInt(), nightColors.playBg)
  }

  @Test
  fun `computeChapterProgress returns current mark progress fraction`() {
    val chapterId = ChapterId("chapter-1")
    val chapter = Chapter(
      id = chapterId,
      name = "第 1 集",
      duration = 100_000L,
      fileLastModified = Instant.EPOCH,
      markData = listOf(
        MarkData(startMs = 0L, name = "第 1 集"),
        MarkData(startMs = 40_000L, name = "第 2 集"),
      ),
      fileSize = 0L,
    )
    val book = Book(
      content = BookContent(
        id = BookId("book-1"),
        name = "晚明",
        author = "柯山梦",
        cover = null,
        currentChapter = chapterId,
        chapters = listOf(chapterId),
        positionInChapter = 70_000L,
        playbackSpeed = 1f,
        addedAt = Instant.EPOCH,
        lastPlayedAt = Instant.EPOCH,
        skipSilence = false,
        isActive = true,
        gain = 0f,
        genre = null,
        narrator = null,
        series = null,
        part = null,
      ),
      chapters = listOf(chapter),
    )

    // In mark [40_000, 100_000], position 70_000 is exactly 50% (mark 2 of 2)
    val info = computeWidgetChapterInfo(book)
    assertEquals(0.5f, info.progress, 0.001f)
    assertEquals(30_000L, info.playedMs)
    assertEquals(60_000L, info.durationMs)
    assertEquals(2, info.currentMarkIndex)
    assertEquals(2, info.totalMarks)
    assertEquals(0.5f, computeChapterProgress(book), 0.001f)
  }

  @Test
  fun `theme pair returns distinct day and night palettes for follow system and identical pair for fixed modes`() {
    val followPair = resolveWidgetThemePair(
      themeMode = ThemeMode.FollowSystem,
      darkSchedule = DarkSchedule.Default,
      lightSurfaceTheme = LightSurfaceTheme.WarmPaper,
      darkSurfaceTheme = DarkSurfaceTheme.SoftGraphite,
      accentPalette = AccentPalette.PineGreen,
      isSystemDark = false,
    )
    assertTrue(followPair.followsSystemDayNight)
    assertFalse(followPair.day.isDark)
    assertTrue(followPair.night.isDark)
    assertEquals(0xFFFBF9F4.toInt(), followPair.day.cardBg)
    assertEquals(0xFF1D1F24.toInt(), followPair.night.cardBg)
    assertEquals(0xFF2D6A5B.toInt(), followPair.day.accentColor)
    assertEquals(0xFF7FB69E.toInt(), followPair.night.accentColor)

    val forcedLightPair = resolveWidgetThemePair(
      themeMode = ThemeMode.Light,
      darkSchedule = DarkSchedule.Default,
      lightSurfaceTheme = LightSurfaceTheme.PorcelainGray,
      darkSurfaceTheme = DarkSurfaceTheme.DeepFogBlue,
      accentPalette = AccentPalette.InkBlue,
      isSystemDark = true,
    )
    assertFalse(forcedLightPair.followsSystemDayNight)
    assertEquals(forcedLightPair.day, forcedLightPair.night)
    assertFalse(forcedLightPair.night.isDark)
    assertEquals(0xFFFFFFFF.toInt(), forcedLightPair.night.cardBg)
  }

  @Test
  fun `formatWidgetTime formats mm ss and h mm ss cleanly`() {
    assertEquals("00:00", formatWidgetTime(0L))
    assertEquals("09:36", formatWidgetTime(9 * 60_000L + 36_000L))
    assertEquals("1:05:08", formatWidgetTime(3600_000L + 5 * 60_000L + 8_000L))
    assertEquals("09:36 / 21:36", formatWidgetTimePair(576_000L, 1_296_000L))
  }

  @Test
  fun `computeNextScheduledWidgetRefreshMillis picks nearest upcoming boundary`() {
    val zone = ZoneId.of("Asia/Shanghai")
    val schedule = DarkSchedule(startMinutes = 22 * 60, endMinutes = 7 * 60)

    // Morning at 06:30 -> next boundary is 07:00 (+2s cushion) today
    val at0630 = ZonedDateTime.of(LocalDate.of(2026, 12, 31), LocalTime.of(6, 30), zone)
    val expected0700 = ZonedDateTime.of(LocalDate.of(2026, 12, 31), LocalTime.of(7, 0, 2), zone).toInstant().toEpochMilli()
    assertEquals(expected0700, computeNextScheduledWidgetRefreshMillis(schedule, at0630))

    // Afternoon at 14:00 -> next boundary is 22:00 (+2s cushion) today
    val at1400 = ZonedDateTime.of(LocalDate.of(2026, 12, 31), LocalTime.of(14, 0), zone)
    val expected2200 = ZonedDateTime.of(LocalDate.of(2026, 12, 31), LocalTime.of(22, 0, 2), zone).toInstant().toEpochMilli()
    assertEquals(expected2200, computeNextScheduledWidgetRefreshMillis(schedule, at1400))

    // Late night at 23:00 -> next boundary is 07:00 (+2s cushion) tomorrow
    val at2300 = ZonedDateTime.of(LocalDate.of(2026, 12, 31), LocalTime.of(23, 0), zone)
    val expectedNextDay0700 = ZonedDateTime.of(LocalDate.of(2027, 1, 1), LocalTime.of(7, 0, 2), zone).toInstant().toEpochMilli()
    assertEquals(expectedNextDay0700, computeNextScheduledWidgetRefreshMillis(schedule, at2300))

    // Degenerate equal start/end returns null
    assertNull(computeNextScheduledWidgetRefreshMillis(DarkSchedule(600, 600), at1400))
  }
}
