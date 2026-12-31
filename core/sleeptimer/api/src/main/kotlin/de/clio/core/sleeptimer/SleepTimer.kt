package de.clio.core.sleeptimer

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlin.time.Duration

interface SleepTimer {
  val state: StateFlow<SleepTimerState>
  val shakeToExtendEnabled: StateFlow<Boolean>
    get() = MutableStateFlow(true)
  val autoStartOnPlay: StateFlow<Boolean>
    get() = MutableStateFlow(false)

  fun enable(mode: SleepTimerMode)
  fun disable()
  fun onChapterCompleted() {}
  fun onFinalChapterEnded() {
    disable()
  }
  fun setShakeToExtend(enabled: Boolean) {}
  fun setAutoStartOnPlay(enabled: Boolean) {}
}

sealed interface SleepTimerState {

  data object Disabled : SleepTimerState
  sealed interface Enabled : SleepTimerState {
    data object WithEndOfChapter : Enabled
    data class WithChapters(val leftChapters: Int) : Enabled

    @JvmInline
    value class WithDuration(val leftDuration: Duration) : Enabled
  }

  val enabled: Boolean
    get() = when (this) {
      Disabled -> false
      is Enabled -> true
    }
}

sealed interface SleepTimerMode {
  data class TimedWithDuration(val duration: Duration) : SleepTimerMode
  data object TimedWithDefault : SleepTimerMode
  object EndOfChapter : SleepTimerMode
  data class EndOfChapters(val chapters: Int) : SleepTimerMode
}
