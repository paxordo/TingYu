package de.clio.core.data.repo

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId

class ListeningTimeSplitterTest {

  private val zone = ZoneId.of("Asia/Shanghai")

  private fun epochMs(
    year: Int,
    month: Int,
    day: Int,
    hour: Int,
    minute: Int,
    second: Int,
  ): Long = LocalDateTime.of(year, month, day, hour, minute, second).atZone(zone).toInstant().toEpochMilli()

  @Test
  fun `single hour interval returns one slice`() {
    val start = epochMs(2026, 12, 25, 21, 10, 0)
    val end = epochMs(2026, 12, 25, 21, 10, 15)

    val slices = ListeningTimeSplitter.splitByHour(start, end, zone)

    assertEquals(
      listOf(HourlyTimeSlice(LocalDate.of(2026, 12, 25), 21, 15L)),
      slices,
    )
  }

  @Test
  fun `interval crossing hour boundary splits accurately`() {
    val start = epochMs(2026, 12, 25, 22, 59, 50)
    val end = epochMs(2026, 12, 25, 23, 0, 5)

    val slices = ListeningTimeSplitter.splitByHour(start, end, zone)

    assertEquals(
      listOf(
        HourlyTimeSlice(LocalDate.of(2026, 12, 25), 22, 10L),
        HourlyTimeSlice(LocalDate.of(2026, 12, 25), 23, 5L),
      ),
      slices,
    )
  }

  @Test
  fun `interval crossing midnight splits across both dates`() {
    val start = epochMs(2026, 12, 25, 23, 59, 45)
    val end = epochMs(2026, 12, 26, 0, 0, 15)

    val slices = ListeningTimeSplitter.splitByHour(start, end, zone)

    assertEquals(
      listOf(
        HourlyTimeSlice(LocalDate.of(2026, 12, 25), 23, 15L),
        HourlyTimeSlice(LocalDate.of(2026, 12, 26), 0, 15L),
      ),
      slices,
    )
  }

  @Test
  fun `abnormal clock jump is capped at one hour`() {
    val start = epochMs(2026, 12, 25, 10, 0, 0)
    val end = epochMs(2026, 12, 25, 15, 0, 0)

    val slices = ListeningTimeSplitter.splitByHour(start, end, zone)

    assertEquals(3600L, slices.sumOf { it.seconds })
  }

  @Test
  fun `non positive interval returns empty list`() {
    val t = epochMs(2026, 12, 25, 10, 0, 0)
    assertTrue(ListeningTimeSplitter.splitByHour(t, t, zone).isEmpty())
    assertTrue(ListeningTimeSplitter.splitByHour(t + 5000L, t, zone).isEmpty())
  }
}
