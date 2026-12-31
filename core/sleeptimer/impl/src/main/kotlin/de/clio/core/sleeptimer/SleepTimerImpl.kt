package de.clio.core.sleeptimer

import androidx.datastore.core.DataStore
import androidx.interpolator.view.animation.FastOutSlowInInterpolator
import de.clio.core.common.DispatcherProvider
import de.clio.core.common.MainScope
import de.clio.core.data.sleeptimer.SleepTimerPreference
import de.clio.core.data.store.FadeOutStore
import de.clio.core.data.store.SleepTimerPreferenceStore
import de.clio.core.logging.api.Logger
import de.clio.core.playback.PlayerController
import de.clio.core.playback.playstate.PlayStateManager
import de.clio.core.playback.playstate.PlayStateManager.PlayState.Playing
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.ContributesBinding
import dev.zacsweers.metro.SingleIn
import kotlinx.coroutines.Job
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.math.max
import kotlin.time.Duration
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds

@SingleIn(AppScope::class)
@ContributesBinding(AppScope::class)
class SleepTimerImpl internal constructor(
  private val playStateManager: PlayStateManager,
  private val shakeDetector: ShakeDetector,
  @SleepTimerPreferenceStore
  private val sleepTimerPreferenceStore: DataStore<SleepTimerPreference>,
  private val playerController: PlayerController,
  @FadeOutStore
  private val fadeOutStore: DataStore<Duration>,
  dispatcherProvider: DispatcherProvider,
  private val tracker: SleepTimerTracker,
) : SleepTimer {

  private val scope = MainScope(dispatcherProvider)
  private val interpolator = FastOutSlowInInterpolator()

  override val state: StateFlow<SleepTimerState>
    field = MutableStateFlow<SleepTimerState>(SleepTimerState.Disabled)

  override val shakeToExtendEnabled: StateFlow<Boolean>
    field = MutableStateFlow(true)

  override val autoStartOnPlay: StateFlow<Boolean>
    field = MutableStateFlow(false)

  private var lastSavedMode: SleepTimerMode = SleepTimerMode.EndOfChapters(1)
  private var job: Job? = null
  private var volumeRampJob: Job? = null
  private var currentVolume: Float = 1f
  private var suppressAutoStartUntilMs: Long = 0L

  init {
    scope.launch {
      var wasPlaying = playStateManager.playState == Playing
      playStateManager.playStateFlow.collect { playState ->
        val isPlaying = playState == Playing
        if (isPlaying && !wasPlaying) {
          val now = System.currentTimeMillis()
          if (autoStartOnPlay.value &&
            state.value is SleepTimerState.Disabled &&
            now > suppressAutoStartUntilMs
          ) {
            Logger.i("Auto-starting sleep timer on playback: $lastSavedMode")
            enable(lastSavedMode)
          }
        }
        wasPlaying = isPlaying
      }
    }
  }

  override fun setShakeToExtend(enabled: Boolean) {
    shakeToExtendEnabled.value = enabled
  }

  override fun setAutoStartOnPlay(enabled: Boolean) {
    autoStartOnPlay.value = enabled
  }

  override fun enable(mode: SleepTimerMode) {
    lastSavedMode = mode
    tracker.enabled(mode)
    cancelJobOnly()

    job = scope.launch {
      when (mode) {
        is SleepTimerMode.TimedWithDuration -> startTimedCountdown(mode.duration)
        SleepTimerMode.TimedWithDefault -> {
          val pref = sleepTimerPreferenceStore.data.first()
          startTimedCountdown(pref.duration)
        }
        SleepTimerMode.EndOfChapter -> startChapterCountdown(1)
        is SleepTimerMode.EndOfChapters -> startChapterCountdown(mode.chapters.coerceAtLeast(1))
      }
    }
  }

  override fun onChapterCompleted() {
    val current = state.value
    if (current is SleepTimerState.Enabled.WithChapters) {
      val remaining = current.leftChapters - 1
      if (remaining <= 0) {
        onFinalChapterEnded()
      } else {
        state.value = SleepTimerState.Enabled.WithChapters(remaining)
      }
    }
  }

  override fun onFinalChapterEnded() {
    cancelJobOnly()
    suppressAutoStartUntilMs = System.currentTimeMillis() + 2000L
    job = scope.launch {
      enterChapterGracePeriod()
    }
  }

  override fun disable() {
    tracker.disabled()
    cancelJobOnly()
    state.value = SleepTimerState.Disabled
  }

  private fun cancelJobOnly() {
    volumeRampJob?.cancel()
    volumeRampJob = null
    job?.cancel()
    job = null
    applyVolume(1F)
  }

  private fun applyVolume(vol: Float) {
    val clamped = vol.coerceIn(0f, 1f)
    currentVolume = clamped
    playerController.setVolume(clamped)
  }

  private fun smoothRestoreVolume(
    startFrom: Float = currentVolume,
    durationMs: Long = 1000L,
  ) {
    volumeRampJob?.cancel()
    val initial = startFrom.coerceIn(0f, 1f)
    if (initial >= 0.99f) {
      applyVolume(1f)
      return
    }
    applyVolume(initial)
    volumeRampJob = scope.launch {
      val stepMs = 50L
      val steps = (durationMs / stepMs).coerceAtLeast(1L)
      for (step in 1..steps) {
        delay(stepMs.milliseconds)
        val fraction = step.toFloat() / steps.toFloat()
        val eased = interpolator.getInterpolation(fraction)
        applyVolume(initial + (1f - initial) * eased)
      }
      applyVolume(1f)
    }
  }

  private tailrec suspend fun startTimedCountdown(duration: Duration) {
    Logger.d("startTimedCountdown(duration=$duration)")
    var left = duration
    state.value = SleepTimerState.Enabled.WithDuration(left)
    if (volumeRampJob?.isActive != true) {
      applyVolume(1F)
    }

    val configuredFadeOut = fadeOutStore.data.first()
    val fadeOutDuration = maxOf(configuredFadeOut, 30.seconds)

    coroutineScope {
      val shakeJob = launch {
        while (isActive) {
          shakeDetector.detect()
          if (shakeToExtendEnabled.value && playStateManager.playState == Playing && left > Duration.ZERO) {
            Logger.i("Shake detected during countdown, adding 10 minutes")
            playerController.vibrateShort()
            left += 10.minutes
            smoothRestoreVolume(startFrom = currentVolume, durationMs = 1000L)
            state.value = SleepTimerState.Enabled.WithDuration(left)
            delay(1500.milliseconds)
          }
        }
      }

      try {
        while (left > Duration.ZERO) {
          suspendUntilPlaying()
          if (left <= fadeOutDuration) {
            volumeRampJob?.cancel()
            updateVolume(left, fadeOutDuration)
          } else if (volumeRampJob?.isActive != true) {
            applyVolume(1F)
          }
          delay(200.milliseconds)
          left = max((left - 200.milliseconds).inWholeMilliseconds, 0L).milliseconds
          state.value = SleepTimerState.Enabled.WithDuration(left)
        }
      } finally {
        shakeJob.cancel()
      }
    }

    volumeRampJob?.cancel()
    suppressAutoStartUntilMs = System.currentTimeMillis() + 2000L
    state.value = SleepTimerState.Disabled
    playerController.pauseWithRewind(fadeOutDuration)
    applyVolume(1F)

    if (shakeToExtendEnabled.value) {
      val shakeDetected = detectShakeWithTimeout(SHAKE_GRACE_TIME)
      if (shakeDetected && shakeToExtendEnabled.value) {
        Logger.i("Shake detected in grace period, extending 10 minutes")
        playerController.vibrateShort()
        smoothRestoreVolume(startFrom = 0.15f, durationMs = 1200L)
        suppressAutoStartUntilMs = System.currentTimeMillis() + 2000L
        playerController.play()
        startTimedCountdown(10.minutes)
      }
    }
  }

  private tailrec suspend fun startChapterCountdown(initialChapters: Int) {
    Logger.d("startChapterCountdown(chapters=$initialChapters)")
    state.value = SleepTimerState.Enabled.WithChapters(initialChapters)
    if (volumeRampJob?.isActive != true) {
      applyVolume(1F)
    }

    val startedAtMs = System.currentTimeMillis()
    var pausedEarly = false

    coroutineScope {
      val shakeJob = launch {
        while (isActive) {
          shakeDetector.detect()
          val current = state.value
          if (shakeToExtendEnabled.value &&
            playStateManager.playState == Playing &&
            current is SleepTimerState.Enabled.WithChapters
          ) {
            Logger.i("Shake detected during chapter timer, adding 1 chapter")
            playerController.vibrateShort()
            smoothRestoreVolume(startFrom = currentVolume, durationMs = 1000L)
            state.value = SleepTimerState.Enabled.WithChapters(current.leftChapters + 1)
            delay(1500.milliseconds)
          }
        }
      }

      try {
        playerController.remainingInCurrentItemMsFlow().collect { remainingMs ->
          val current = state.value
          if (current !is SleepTimerState.Enabled.WithChapters) {
            return@collect
          }
          if (System.currentTimeMillis() - startedAtMs < 1200L) {
            return@collect
          }
          if (current.leftChapters <= 1 && remainingMs != null) {
            when {
              remainingMs in 1L..350L -> {
                Logger.i("Pausing cleanly 0.3s before chapter end")
                volumeRampJob?.cancel()
                suppressAutoStartUntilMs = System.currentTimeMillis() + 2000L
                playerController.pauseCleanly()
                applyVolume(1F)
                pausedEarly = true
                throw EarlyPauseSignal()
              }
              remainingMs <= 30_000L -> {
                volumeRampJob?.cancel()
                val percentage = ((remainingMs - 300L).coerceAtLeast(0L) / 29_700f).coerceIn(0f, 1f)
                val volume = 1f - interpolator.getInterpolation(1f - percentage)
                applyVolume(volume)
              }
              else -> if (volumeRampJob?.isActive != true) {
                applyVolume(1F)
              }
            }
          } else if (volumeRampJob?.isActive != true) {
            applyVolume(1F)
          }
        }
      } catch (_: EarlyPauseSignal) {
        // Expected break when pausing 0.3s early
      } finally {
        shakeJob.cancel()
      }
    }

    if (pausedEarly) {
      val resumedByShake = enterChapterGracePeriodAndReturnIfShaken()
      if (resumedByShake) {
        startChapterCountdown(1)
      }
    }
  }

  private suspend fun enterChapterGracePeriod() {
    val resumedByShake = enterChapterGracePeriodAndReturnIfShaken()
    if (resumedByShake) {
      startChapterCountdown(1)
    }
  }

  private suspend fun enterChapterGracePeriodAndReturnIfShaken(): Boolean {
    state.value = SleepTimerState.Disabled
    applyVolume(1F)

    if (!shakeToExtendEnabled.value) return false

    val shakeDetected = detectShakeWithTimeout(SHAKE_GRACE_TIME)
    if (shakeDetected && shakeToExtendEnabled.value) {
      Logger.i("Shake detected after chapter end, extending 1 chapter")
      playerController.vibrateShort()
      smoothRestoreVolume(startFrom = 0.15f, durationMs = 1200L)
      suppressAutoStartUntilMs = System.currentTimeMillis() + 2000L
      playerController.playNextChapterForExtend()
      delay(400.milliseconds)
      return true
    }
    return false
  }

  private suspend fun detectShakeWithTimeout(timeout: Duration): Boolean {
    Logger.d("Waiting $timeout for shake...")
    return withTimeoutOrNull(timeout) {
      shakeDetector.detect()
      true
    } ?: false
  }

  private fun updateVolume(
    left: Duration,
    fadeOutDuration: Duration,
  ) {
    val percentage = (left / fadeOutDuration).toFloat().coerceIn(0f, 1f)
    val volume = 1 - interpolator.getInterpolation(1 - percentage)
    applyVolume(volume)
  }

  private suspend fun suspendUntilPlaying() {
    if (playStateManager.playState != Playing) {
      Logger.i("Not playing. Waiting for playback to continue.")
      playStateManager.playStateFlow.first { it == Playing }
      Logger.i("Playback resumed.")
    }
  }

  private class EarlyPauseSignal : Exception()

  internal companion object {
    val SHAKE_GRACE_TIME = 60.seconds
  }
}
