package de.clio.core.data

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import java.time.LocalTime
import java.util.Locale

@Serializable
public data class DarkSchedule(
  val startMinutes: Int = DEFAULT_START_MINUTES,
  val endMinutes: Int = DEFAULT_END_MINUTES,
) {
  public val startHour: Int get() = (startMinutes.coerceIn(0, MAX_MINUTES) / 60)
  public val startMinute: Int get() = (startMinutes.coerceIn(0, MAX_MINUTES) % 60)
  public val endHour: Int get() = (endMinutes.coerceIn(0, MAX_MINUTES) / 60)
  public val endMinute: Int get() = (endMinutes.coerceIn(0, MAX_MINUTES) % 60)

  public fun startTime(): LocalTime = LocalTime.of(startHour, startMinute)

  public fun endTime(): LocalTime = LocalTime.of(endHour, endMinute)

  public fun isDarkAt(time: LocalTime): Boolean {
    val current = time.hour * 60 + time.minute
    val start = startMinutes.coerceIn(0, MAX_MINUTES)
    val end = endMinutes.coerceIn(0, MAX_MINUTES)
    return if (start == end) {
      false
    } else if (start < end) {
      current in start until end
    } else {
      current >= start || current < end
    }
  }

  public fun formattedRange(): String {
    return String.format(
      Locale.ROOT,
      "%02d:%02d–%02d:%02d",
      startHour,
      startMinute,
      endHour,
      endMinute,
    )
  }

  public companion object {
    public const val DEFAULT_START_MINUTES: Int = 22 * 60
    public const val DEFAULT_END_MINUTES: Int = 7 * 60
    private const val MAX_MINUTES: Int = 24 * 60 - 1

    public val Default: DarkSchedule = DarkSchedule()

    public fun of(
      start: LocalTime,
      end: LocalTime,
    ): DarkSchedule = DarkSchedule(
      startMinutes = start.hour * 60 + start.minute,
      endMinutes = end.hour * 60 + end.minute,
    )
  }
}

@Serializable
public enum class DayPlaybackSkin {
  @SerialName("WarmPaper")
  WarmPaper,

  @SerialName("LightMist")
  LightMist,
}

@Serializable
public enum class NightPlaybackSkin {
  @SerialName("DeepFogBlue")
  DeepFogBlue,

  @SerialName("CoverMist")
  CoverMist,

  @SerialName("WarmCharcoal")
  WarmCharcoal,

  @SerialName("PineMistGreen")
  PineMistGreen,
}

@Serializable
public enum class LightSurfaceTheme {
  @SerialName("WarmPaper")
  WarmPaper,

  @SerialName("PorcelainGray")
  PorcelainGray,

  @SerialName("SageMist")
  SageMist,
}

@Serializable
public enum class DarkSurfaceTheme {
  @SerialName("DeepFogBlue")
  DeepFogBlue,

  @SerialName("WarmCharcoal")
  WarmCharcoal,

  @SerialName("PineMistGreen")
  PineMistGreen,

  @SerialName("SoftGraphite")
  SoftGraphite,
}

@Serializable
public enum class AccentPalette {
  @SerialName("InkBlue")
  InkBlue,

  @SerialName("WarmTea")
  WarmTea,

  @SerialName("PineGreen")
  PineGreen,

  @SerialName("TwilightPlum")
  TwilightPlum,

  @SerialName("Terracotta")
  Terracotta,
}
