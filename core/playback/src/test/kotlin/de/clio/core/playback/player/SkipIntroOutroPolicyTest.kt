package de.clio.core.playback.player

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class SkipIntroOutroPolicyTest {

  @Test
  fun `short chapter protection blocks skip when duration is too short`() {
    assertFalse(
      SkipIntroOutroPolicy.isChapterEligible(
        chapterDurationMs = 25_000L,
        introSeconds = 10,
        outroSeconds = 10,
      ),
    )
    assertTrue(
      SkipIntroOutroPolicy.isChapterEligible(
        chapterDurationMs = 26_000L,
        introSeconds = 10,
        outroSeconds = 10,
      ),
    )
  }

  @Test
  fun `intro skip target returns intro milliseconds when eligible and before intro`() {
    assertEquals(
      expected = 12_000L,
      actual = SkipIntroOutroPolicy.computeIntroSkipTargetMs(
        chapterDurationMs = 120_000L,
        currentPositionMs = 0L,
        introSeconds = 12,
        outroSeconds = 0,
        manualOverrideActive = false,
      ),
    )
  }

  @Test
  fun `intro skip is suppressed when manual override is active`() {
    assertNull(
      SkipIntroOutroPolicy.computeIntroSkipTargetMs(
        chapterDurationMs = 120_000L,
        currentPositionMs = 2_000L,
        introSeconds = 12,
        outroSeconds = 0,
        manualOverrideActive = true,
      ),
    )
  }

  @Test
  fun `outro skip triggers at boundary and respects manual override`() {
    assertFalse(
      SkipIntroOutroPolicy.shouldSkipOutro(
        chapterDurationMs = 60_000L,
        currentPositionMs = 49_999L,
        introSeconds = 0,
        outroSeconds = 10,
        manualOverrideActive = false,
      ),
    )
    assertTrue(
      SkipIntroOutroPolicy.shouldSkipOutro(
        chapterDurationMs = 60_000L,
        currentPositionMs = 50_000L,
        introSeconds = 0,
        outroSeconds = 10,
        manualOverrideActive = false,
      ),
    )
    assertFalse(
      SkipIntroOutroPolicy.shouldSkipOutro(
        chapterDurationMs = 60_000L,
        currentPositionMs = 55_000L,
        introSeconds = 0,
        outroSeconds = 10,
        manualOverrideActive = true,
      ),
    )
  }

  @Test
  fun `effective chapter end subtracts outro only when chapter is eligible`() {
    assertEquals(
      expected = 50_000L,
      actual = SkipIntroOutroPolicy.effectiveChapterEndMs(
        chapterDurationMs = 60_000L,
        introSeconds = 5,
        outroSeconds = 10,
      ),
    )
    assertEquals(
      expected = 15_000L,
      actual = SkipIntroOutroPolicy.effectiveChapterEndMs(
        chapterDurationMs = 15_000L,
        introSeconds = 5,
        outroSeconds = 10,
      ),
    )
  }
}
