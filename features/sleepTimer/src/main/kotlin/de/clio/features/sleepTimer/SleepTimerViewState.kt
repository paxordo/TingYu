package de.clio.features.sleepTimer

enum class SleepTimerSelectionMode {
  CHAPTERS,
  MINUTES,
}

data class SleepTimerViewState(
  val customSleepTime: Int,
  val isTimerActive: Boolean = false,
  val activeMode: SleepTimerSelectionMode? = null,
  val activeChapters: Int? = null,
  val activeMinutes: Int? = null,
  val shakeToExtend: Boolean = true,
  val autoStartOnPlay: Boolean = false,
)
