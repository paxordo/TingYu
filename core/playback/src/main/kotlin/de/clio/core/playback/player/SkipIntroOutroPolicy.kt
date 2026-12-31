package de.clio.core.playback.player

internal object SkipIntroOutroPolicy {

  const val SHORT_CHAPTER_BUFFER_MS: Long = 5_000L
  private const val INTRO_TOLERANCE_MS: Long = 300L

  fun isChapterEligible(
    chapterDurationMs: Long,
    introSeconds: Int,
    outroSeconds: Int,
  ): Boolean {
    val safeIntro = introSeconds.coerceAtLeast(0)
    val safeOutro = outroSeconds.coerceAtLeast(0)
    if (safeIntro == 0 && safeOutro == 0) return false
    if (chapterDurationMs <= 0L) return false
    val minRequiredMs = (safeIntro + safeOutro) * 1_000L + SHORT_CHAPTER_BUFFER_MS
    return chapterDurationMs > minRequiredMs
  }

  fun computeIntroSkipTargetMs(
    chapterDurationMs: Long,
    currentPositionMs: Long,
    introSeconds: Int,
    outroSeconds: Int,
    manualOverrideActive: Boolean,
  ): Long? {
    if (manualOverrideActive || introSeconds <= 0) return null
    if (!isChapterEligible(chapterDurationMs, introSeconds, outroSeconds)) return null
    val introMs = introSeconds * 1_000L
    return if (currentPositionMs < introMs - INTRO_TOLERANCE_MS) introMs else null
  }

  fun shouldSkipOutro(
    chapterDurationMs: Long,
    currentPositionMs: Long,
    introSeconds: Int,
    outroSeconds: Int,
    manualOverrideActive: Boolean,
  ): Boolean {
    if (manualOverrideActive || outroSeconds <= 0) return false
    if (!isChapterEligible(chapterDurationMs, introSeconds, outroSeconds)) return false
    val outroStartMs = chapterDurationMs - outroSeconds * 1_000L
    return currentPositionMs >= outroStartMs
  }

  fun effectiveChapterEndMs(
    chapterDurationMs: Long,
    introSeconds: Int,
    outroSeconds: Int,
  ): Long {
    if (outroSeconds <= 0 || !isChapterEligible(chapterDurationMs, introSeconds, outroSeconds)) {
      return chapterDurationMs
    }
    return (chapterDurationMs - outroSeconds * 1_000L).coerceAtLeast(0L)
  }
}
