package de.clio.core.data.repo

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.temporal.ChronoUnit

public data class HourlyTimeSlice(
  val date: LocalDate,
  val hour: Int,
  val seconds: Long,
)

/**
 * Splits a real wall-clock listening interval into exact per-date, per-hour slices
 * so listening across hour boundaries or midnight is attributed accurately.
 */
public object ListeningTimeSplitter {

  private const val MAX_SINGLE_INTERVAL_MS: Long = 3_600_000L // Guard against abnormal NTP/clock jumps

  public fun splitByHour(
    startEpochMs: Long,
    endEpochMs: Long,
    zoneId: ZoneId = ZoneId.systemDefault(),
  ): List<HourlyTimeSlice> {
    if (endEpochMs <= startEpochMs) return emptyList()
    val clampedStartMs = if (endEpochMs - startEpochMs > MAX_SINGLE_INTERVAL_MS) {
      endEpochMs - MAX_SINGLE_INTERVAL_MS
    } else {
      startEpochMs
    }
    val totalSeconds = (endEpochMs - clampedStartMs) / 1000L
    if (totalSeconds <= 0L) return emptyList()

    val slices = mutableListOf<HourlyTimeSlice>()
    var cursorMs = clampedStartMs
    var remainingSeconds = totalSeconds

    while (cursorMs < endEpochMs && remainingSeconds > 0L) {
      val cursorZdt = Instant.ofEpochMilli(cursorMs).atZone(zoneId)
      val nextHourStartMs = cursorZdt
        .truncatedTo(ChronoUnit.HOURS)
        .plusHours(1)
        .toInstant()
        .toEpochMilli()
      val segmentEndMs = minOf(endEpochMs, nextHourStartMs)
      val segmentSeconds = if (segmentEndMs >= endEpochMs) {
        remainingSeconds
      } else {
        ((segmentEndMs - cursorMs) / 1000L).coerceAtMost(remainingSeconds)
      }
      if (segmentSeconds > 0L) {
        slices += HourlyTimeSlice(
          date = cursorZdt.toLocalDate(),
          hour = cursorZdt.hour,
          seconds = segmentSeconds,
        )
        remainingSeconds -= segmentSeconds
      }
      if (segmentEndMs <= cursorMs) break
      cursorMs = segmentEndMs
    }

    return slices
  }
}
