package de.clio.core.sleeptimer.impl

import de.clio.core.common.DispatcherProvider
import de.clio.core.data.sleeptimer.SleepTimerPreference
import de.clio.core.logging.api.LogWriter
import de.clio.core.logging.api.Logger
import de.clio.core.playback.PlayerController
import de.clio.core.playback.playstate.PlayStateManager
import de.clio.core.sleeptimer.ShakeDetector
import de.clio.core.sleeptimer.SleepTimer
import de.clio.core.sleeptimer.SleepTimerImpl
import de.clio.core.sleeptimer.SleepTimerMode
import de.clio.core.sleeptimer.SleepTimerState
import io.mockk.Runs
import io.mockk.coVerify
import io.mockk.every
import io.mockk.just
import io.mockk.mockk
import io.mockk.verify
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.yield
import org.junit.BeforeClass
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds

private class TestShakeDetector : ShakeDetector {
  private val shakes = Channel<Unit>(capacity = Channel.UNLIMITED)
  override suspend fun detect() {
    shakes.receive()
  }

  fun shake() {
    shakes.trySend(Unit)
  }
}

class SleepTimerImplTest {

  private val playStateManager = PlayStateManager().apply {
    playState = PlayStateManager.PlayState.Playing
  }
  private val shakeDetector = TestShakeDetector()
  private val sleepTimerPreferenceStore = MemoryDataStore(SleepTimerPreference.Default)
  private val setVolumeSlots = mutableListOf<Float>()
  private val playerController = mockk<PlayerController>(relaxed = true) {
    every { setVolume(capture(setVolumeSlots)) } just Runs
    every { remainingInCurrentItemMsFlow() } returns emptyFlow()
    every { pauseWithRewind(any()) } answers {
      playStateManager.playState = PlayStateManager.PlayState.Paused
    }
    every {
      play()
    } answers {
      playStateManager.playState = PlayStateManager.PlayState.Playing
    }
  }

  private val fadeOutStore = MemoryDataStore(2.seconds)
  private val testDispatcher = StandardTestDispatcher()
  private val testScope = TestScope(testDispatcher)

  private val sleepTimer: SleepTimer

  init {
    val dispatcherProvider = DispatcherProvider(testDispatcher, testDispatcher, testDispatcher)
    sleepTimer = SleepTimerImpl(
      playStateManager,
      shakeDetector,
      sleepTimerPreferenceStore,
      playerController,
      fadeOutStore,
      dispatcherProvider,
      tracker = mockk(relaxed = true),
    )
  }

  @Test
  fun `initial state is disabled`() {
    assertEquals(expected = SleepTimerState.Disabled, actual = sleepTimer.state.value)
  }

  @Test
  fun `enable with fixed duration eventually disables and pauses playback`() = testScope.runTest {
    sleepTimer.enable(SleepTimerMode.TimedWithDuration(1.seconds))

    advanceTimeBy(2.seconds)
    assertEquals(expected = SleepTimerState.Disabled, actual = sleepTimer.state.value)
    coVerify(exactly = 1) { playerController.pauseWithRewind(any()) }
  }

  @Test
  fun `enable with EndOfChapter sets state`() = testScope.runTest {
    sleepTimer.enable(SleepTimerMode.EndOfChapter)

    advanceTimeBy(1)
    assertEquals(expected = SleepTimerState.Enabled.WithChapters(1), actual = sleepTimer.state.value)
  }

  @Test
  fun `disable cancels timer and resets state`() = testScope.runTest {
    sleepTimer.enable(SleepTimerMode.TimedWithDuration(5.seconds))
    advanceTimeBy(1.seconds)

    sleepTimer.disable()

    assertEquals(expected = SleepTimerState.Disabled, actual = sleepTimer.state.value)
  }

  @Test
  fun withDurationResetsVolume() = testScope.runTest {
    sleepTimer.enable(SleepTimerMode.TimedWithDuration(35.seconds))
    advanceTimeBy(3.seconds)
    yield()

    // Before entering the 30s fade-out window, volume stays at 1.0f
    assertEquals(expected = setOf(1F), actual = setVolumeSlots.toSet())

    setVolumeSlots.clear()
    advanceTimeBy(5.seconds)
    yield()
    // Now in the fade-out phase, volume decreases monotonically
    assertTrue(setVolumeSlots.isNotEmpty())
    assertTrue(setVolumeSlots.first() > setVolumeSlots.last())

    // After the timer finishes, volume is restored to 1.0f
    setVolumeSlots.clear()
    advanceTimeBy(30.seconds)
    yield()
    assertEquals(expected = 1f, actual = setVolumeSlots.last())
  }

  @Test
  fun shake_does_not_cancel_second_countdown_after_window() = testScope.runTest {
    val initialDuration = 10.seconds

    sleepTimer.enable(SleepTimerMode.TimedWithDuration(initialDuration))

    // 1) Let the first countdown finish and enter the shake grace window
    advanceTimeBy(initialDuration + 1.seconds)
    runCurrent()
    coVerify(exactly = 1) { playerController.pauseWithRewind(any()) }
    assertEquals(expected = SleepTimerState.Disabled, actual = sleepTimer.state.value)

    // 2) Trigger the shake -> playback resumes with a 10-minute extension
    shakeDetector.shake()
    runCurrent()
    verify(exactly = 1) { playerController.play() }
    assertEquals(expected = SleepTimerState.Enabled.WithDuration(10.minutes), actual = sleepTimer.state.value)

    // 3) Advance past the grace window and full 10-minute extension
    advanceTimeBy(SleepTimerImpl.SHAKE_GRACE_TIME + 10.minutes + 2.seconds)
    runCurrent()

    // The extended countdown completes normally
    coVerify(exactly = 2) { playerController.pauseWithRewind(any()) }
    assertEquals(expected = SleepTimerState.Disabled, actual = sleepTimer.state.value)
  }

  companion object {

    @BeforeClass
    @JvmStatic
    fun setup() {
      Logger.install(
        object : LogWriter {
          override fun log(
            severity: Logger.Severity,
            message: String,
            throwable: Throwable?,
          ) {
            println(
              buildString {
                append("${severity.name}: ")
                append(message)
                if (throwable != null) {
                  append(", $throwable")
                }
              },
            )
          }
        },
      )
    }
  }
}
