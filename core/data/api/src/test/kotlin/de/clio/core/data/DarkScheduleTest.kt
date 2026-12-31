package de.clio.core.data

import java.time.LocalTime
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class DarkScheduleTest {

  @Test
  fun `overnight schedule matches evening and early morning`() {
    val schedule = DarkSchedule.of(LocalTime.of(22, 0), LocalTime.of(7, 0))
    assertEquals("22:00–07:00", schedule.formattedRange())
    assertTrue(schedule.isDarkAt(LocalTime.of(22, 0)))
    assertTrue(schedule.isDarkAt(LocalTime.of(23, 45)))
    assertTrue(schedule.isDarkAt(LocalTime.of(3, 15)))
    assertTrue(schedule.isDarkAt(LocalTime.of(6, 59)))
    assertFalse(schedule.isDarkAt(LocalTime.of(7, 0)))
    assertFalse(schedule.isDarkAt(LocalTime.of(14, 30)))
    assertFalse(schedule.isDarkAt(LocalTime.of(21, 59)))
  }

  @Test
  fun `same-day schedule matches only inside range`() {
    val schedule = DarkSchedule.of(LocalTime.of(13, 0), LocalTime.of(16, 30))
    assertFalse(schedule.isDarkAt(LocalTime.of(12, 59)))
    assertTrue(schedule.isDarkAt(LocalTime.of(13, 0)))
    assertTrue(schedule.isDarkAt(LocalTime.of(15, 0)))
    assertFalse(schedule.isDarkAt(LocalTime.of(16, 30)))
    assertFalse(schedule.isDarkAt(LocalTime.of(23, 0)))
  }

  @Test
  fun `equal start and end never activates dark mode`() {
    val schedule = DarkSchedule.of(LocalTime.of(22, 0), LocalTime.of(22, 0))
    assertFalse(schedule.isDarkAt(LocalTime.of(22, 0)))
    assertFalse(schedule.isDarkAt(LocalTime.of(0, 0)))
  }
}
