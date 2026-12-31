package de.clio.core.playback.player

import androidx.datastore.core.DataStore
import androidx.media3.common.C
import androidx.media3.common.ForwardingPlayer
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import de.clio.core.analytics.api.Analytics
import de.clio.core.data.BookContent
import de.clio.core.data.BookId
import de.clio.core.data.EqualizerSetting
import de.clio.core.data.repo.BookRepository
import de.clio.core.data.store.AutoRewindAmountStore
import de.clio.core.data.store.CurrentBookStore
import de.clio.core.data.store.FastForwardTimeStore
import de.clio.core.data.store.GlobalPlaybackSpeedStore
import de.clio.core.data.store.RewindTimeStore
import de.clio.core.data.store.SeekTimeStore
import de.clio.core.logging.api.Logger
import de.clio.core.playback.audio.EqualizerAudioProcessor
import de.clio.core.playback.di.PlaybackScope
import de.clio.core.playback.misc.Decibel
import de.clio.core.playback.misc.VolumeGain
import de.clio.core.playback.session.MediaId
import de.clio.core.playback.session.MediaItemProvider
import de.clio.core.playback.session.bookId
import de.clio.core.playback.session.playbackItemForPosition
import de.clio.core.playback.session.positionInMediaItem
import de.clio.core.playback.session.toMediaIdOrNull
import de.clio.core.sleeptimer.SleepTimer
import de.clio.core.sleeptimer.SleepTimerState
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.time.Instant
import kotlin.time.Duration
import kotlin.time.Duration.Companion.ZERO
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds

@Inject
@SingleIn(PlaybackScope::class)
class ClioPlayer(
  private val player: Player,
  private val repo: BookRepository,
  @CurrentBookStore
  private val currentBookStoreId: DataStore<BookId?>,
  @RewindTimeStore
  private val rewindTimeStore: DataStore<Int>,
  @FastForwardTimeStore
  private val fastForwardTimeStore: DataStore<Int>,
  @AutoRewindAmountStore
  private val autoRewindAmountStore: DataStore<Int>,
  @GlobalPlaybackSpeedStore
  private val globalPlaybackSpeedStore: DataStore<Float>,
  private val mediaItemProvider: MediaItemProvider,
  private val scope: CoroutineScope,
  private val volumeGain: VolumeGain,
  private val equalizerAudioProcessor: EqualizerAudioProcessor,
  private val sleepTimer: SleepTimer,
  private val analytics: Analytics,
) : ForwardingPlayer(player) {

  private var cachedAutoRewindSeconds: Int? = null
  private var pausedAtWallTimeMs: Long = 0L
  private var setBookJob: Job? = null
  private var outroWatcherJob: Job? = null
  private var currentSkipIntroSeconds: Int = 0
  private var currentSkipOutroSeconds: Int = 0
  private var currentUseGlobalSpeed: Boolean = true
  private var manualOverrideMediaItemIndex: Int = C.INDEX_UNSET
  private var isInternalSkipSeek: Boolean = false
  internal var currentTimeMsProvider: () -> Long = { System.currentTimeMillis() }

  private val endOfChapterSleepTimerListener = object : Player.Listener {
    override fun onPositionDiscontinuity(
      oldPosition: Player.PositionInfo,
      newPosition: Player.PositionInfo,
      reason: Int,
    ) {
      val changedItem = oldPosition.mediaItemIndex != newPosition.mediaItemIndex
      if (changedItem && manualOverrideMediaItemIndex != newPosition.mediaItemIndex) {
        manualOverrideMediaItemIndex = C.INDEX_UNSET
      }

      if (reason == DISCONTINUITY_REASON_AUTO_TRANSITION) {
        val pausedBySleepTimer = pauseAndDisableSleepTimerIfEndOfChapter()
        if (!pausedBySleepTimer) {
          applyIntroSkipIfNeeded()
        }
      } else if (reason == DISCONTINUITY_REASON_SEEK && !isInternalSkipSeek) {
        if (!changedItem) {
          manualOverrideMediaItemIndex = newPosition.mediaItemIndex
        } else if (newPosition.positionMs > 0L) {
          manualOverrideMediaItemIndex = newPosition.mediaItemIndex
        } else {
          applyIntroSkipIfNeeded()
        }
      }
      updateOutroWatcher()
    }

    override fun onPlaybackStateChanged(playbackState: Int) {
      if (playbackState == STATE_ENDED) {
        pauseAndDisableSleepTimerIfEndOfChapter()
      }
      if (playbackState == STATE_READY) {
        applyIntroSkipIfNeeded()
      }
      updateOutroWatcher()
    }

    override fun onPlayWhenReadyChanged(
      playWhenReady: Boolean,
      reason: Int,
    ) {
      Logger.d("onPlayWhenReadyChanged: playWhenReady=$playWhenReady, reason=$reason")
      if (!playWhenReady) {
        pausedAtWallTimeMs = currentTimeMsProvider()
      } else {
        performAutoRewind()
        applyIntroSkipIfNeeded()
      }
      updateOutroWatcher()
    }
  }

  @IgnorableReturnValue
  private fun pauseAndDisableSleepTimerIfEndOfChapter(): Boolean {
    return when (val current = sleepTimer.state.value) {
      is SleepTimerState.Enabled.WithEndOfChapter -> {
        Logger.v("Pausing due to EndOfChapter")
        sleepTimer.onFinalChapterEnded()
        player.pause()
        true
      }
      is SleepTimerState.Enabled.WithChapters -> {
        if (current.leftChapters <= 1) {
          Logger.v("Pausing due to EndOfChapters")
          sleepTimer.onFinalChapterEnded()
          player.pause()
          true
        } else {
          sleepTimer.onChapterCompleted()
          false
        }
      }
      else -> false
    }
  }

  init {
    player.addListener(endOfChapterSleepTimerListener)
  }

  fun onGlobalSpeedUpdated(speed: Float) {
    if (currentUseGlobalSpeed && player.playbackState != STATE_IDLE) {
      super.setPlaybackSpeed(speed.coerceIn(0.5f, 3.0f))
    }
  }

  private fun currentItemDurationMs(index: Int = player.currentMediaItemIndex): Long {
    if (index == C.INDEX_UNSET || index !in 0 until player.mediaItemCount) return C.TIME_UNSET
    if (index == player.currentMediaItemIndex) {
      val liveDuration = player.duration
      if (liveDuration != C.TIME_UNSET && liveDuration > 0L) return liveDuration
    }
    return player.getMediaItemAt(index).mediaMetadata.durationMs ?: C.TIME_UNSET
  }

  private fun internalSeekTo(
    mediaItemIndex: Int,
    positionMs: Long,
  ) {
    isInternalSkipSeek = true
    try {
      player.seekTo(mediaItemIndex, positionMs)
    } finally {
      isInternalSkipSeek = false
    }
  }

  private fun applyIntroSkipIfNeeded() {
    val index = player.currentMediaItemIndex
    if (index == C.INDEX_UNSET) return
    val durationMs = currentItemDurationMs(index)
    if (durationMs == C.TIME_UNSET || durationMs <= 0L) return
    val targetMs = SkipIntroOutroPolicy.computeIntroSkipTargetMs(
      chapterDurationMs = durationMs,
      currentPositionMs = player.currentPosition.coerceAtLeast(0L),
      introSeconds = currentSkipIntroSeconds,
      outroSeconds = currentSkipOutroSeconds,
      manualOverrideActive = manualOverrideMediaItemIndex == index,
    ) ?: return
    internalSeekTo(index, targetMs)
  }

  @IgnorableReturnValue
  internal fun checkAndSkipOutroNow(): Boolean {
    val index = player.currentMediaItemIndex
    if (index == C.INDEX_UNSET) return false
    val durationMs = currentItemDurationMs(index)
    if (durationMs == C.TIME_UNSET || durationMs <= 0L) return false
    val posMs = player.currentPosition.coerceAtLeast(0L)
    val shouldSkip = SkipIntroOutroPolicy.shouldSkipOutro(
      chapterDurationMs = durationMs,
      currentPositionMs = posMs,
      introSeconds = currentSkipIntroSeconds,
      outroSeconds = currentSkipOutroSeconds,
      manualOverrideActive = manualOverrideMediaItemIndex == index,
    )
    if (!shouldSkip) return false

    val pausedBySleepTimer = pauseAndDisableSleepTimerIfEndOfChapter()
    val nextIndex = player.nextMediaItemIndex.takeUnless { it == C.INDEX_UNSET }
    manualOverrideMediaItemIndex = C.INDEX_UNSET

    if (nextIndex != null) {
      val nextDurationMs = currentItemDurationMs(nextIndex)
      val nextStartMs = if (nextDurationMs != C.TIME_UNSET && nextDurationMs > 0L) {
        SkipIntroOutroPolicy.computeIntroSkipTargetMs(
          chapterDurationMs = nextDurationMs,
          currentPositionMs = 0L,
          introSeconds = currentSkipIntroSeconds,
          outroSeconds = currentSkipOutroSeconds,
          manualOverrideActive = false,
        ) ?: 0L
      } else {
        0L
      }
      internalSeekTo(nextIndex, nextStartMs)
      if (pausedBySleepTimer) {
        player.pause()
      }
    } else {
      internalSeekTo(index, durationMs)
      if (pausedBySleepTimer) {
        player.pause()
      }
    }
    return true
  }

  private fun updateOutroWatcher() {
    val shouldWatch = player.playWhenReady &&
      player.playbackState == STATE_READY &&
      currentSkipOutroSeconds > 0
    if (!shouldWatch) {
      outroWatcherJob?.cancel()
      outroWatcherJob = null
      return
    }
    if (outroWatcherJob?.isActive == true) return
    outroWatcherJob = scope.launch {
      while (isActive && player.playWhenReady && currentSkipOutroSeconds > 0) {
        checkAndSkipOutroNow()
        delay(OUTRO_POLL_INTERVAL_MS)
      }
    }
  }

  fun forceSeekToNext() {
    pausedAtWallTimeMs = 0L
    scope.launch {
      val nextMediaItemIndex = player.nextMediaItemIndex.takeUnless { it == C.INDEX_UNSET }
        ?: return@launch
      manualOverrideMediaItemIndex = C.INDEX_UNSET
      val nextDuration = currentItemDurationMs(nextMediaItemIndex)
      val startMs = if (nextDuration != C.TIME_UNSET && nextDuration > 0L) {
        SkipIntroOutroPolicy.computeIntroSkipTargetMs(
          chapterDurationMs = nextDuration,
          currentPositionMs = 0L,
          introSeconds = currentSkipIntroSeconds,
          outroSeconds = currentSkipOutroSeconds,
          manualOverrideActive = false,
        ) ?: 0L
      } else {
        0L
      }
      internalSeekTo(nextMediaItemIndex, startMs)
    }
  }

  fun forceSeekToPrevious() {
    pausedAtWallTimeMs = 0L
    scope.launch {
      val currentPosition = player.currentPosition
      val currentIndex = player.currentMediaItemIndex
      val introFloorMs = if (currentSkipIntroSeconds > 0 && currentIndex != C.INDEX_UNSET) {
        val dur = currentItemDurationMs(currentIndex)
        if (dur != C.TIME_UNSET && SkipIntroOutroPolicy.isChapterEligible(dur, currentSkipIntroSeconds, currentSkipOutroSeconds)) {
          currentSkipIntroSeconds * 1_000L
        } else {
          0L
        }
      } else {
        0L
      }
      if (currentPosition > introFloorMs + THRESHOLD_FOR_BACK_SEEK_MS) {
        manualOverrideMediaItemIndex = currentIndex
        internalSeekTo(currentIndex, 0L)
      } else {
        val previousMediaItemIndex = player.previousMediaItemIndex.takeUnless { it == C.INDEX_UNSET }
        if (previousMediaItemIndex != null) {
          manualOverrideMediaItemIndex = C.INDEX_UNSET
          val prevDuration = currentItemDurationMs(previousMediaItemIndex)
          val startMs = if (prevDuration != C.TIME_UNSET && prevDuration > 0L) {
            SkipIntroOutroPolicy.computeIntroSkipTargetMs(
              chapterDurationMs = prevDuration,
              currentPositionMs = 0L,
              introSeconds = currentSkipIntroSeconds,
              outroSeconds = currentSkipOutroSeconds,
              manualOverrideActive = false,
            ) ?: 0L
          } else {
            0L
          }
          internalSeekTo(previousMediaItemIndex, startMs)
        } else {
          manualOverrideMediaItemIndex = currentIndex
          internalSeekTo(currentIndex.coerceAtLeast(0), 0L)
        }
      }
    }
  }

  override fun getAvailableCommands(): Player.Commands {
    return super.getAvailableCommands()
      .buildUpon()
      .addAll(
        COMMAND_SEEK_TO_PREVIOUS_MEDIA_ITEM,
        COMMAND_SEEK_TO_PREVIOUS,
        COMMAND_SEEK_TO_NEXT,
        COMMAND_SEEK_TO_NEXT_MEDIA_ITEM,
      )
      .build()
  }

  override fun seekToPreviousMediaItem() {
    seekBack()
  }

  override fun seekToNextMediaItem() {
    seekForward()
  }

  override fun seekToPrevious() {
    seekBack()
  }

  override fun seekToNext() {
    seekForward()
  }

  override fun seekBack() {
    pausedAtWallTimeMs = 0L
    scope.launch {
      seekBackBy(rewindTimeStore.data.first().seconds)
    }
  }

  private fun seekBackBy(skipAmount: Duration) {
    seekBackBy(
      skipAmount = skipAmount,
      crossMediaItems = true,
    )
  }

  private fun seekBackBy(
    skipAmount: Duration,
    crossMediaItems: Boolean,
  ) {
    var currentPosition = player.currentPosition.takeUnless { it == C.TIME_UNSET }
      ?.milliseconds
      ?.coerceAtLeast(ZERO)
      ?: return
    var remaining = skipAmount
    var mediaItemIndex = player.currentMediaItemIndex.takeUnless { it == C.INDEX_UNSET } ?: return

    while (remaining > currentPosition) {
      if (!crossMediaItems) {
        seekTo(mediaItemIndex, 0)
        return
      }
      remaining -= currentPosition
      val previousMediaItemIndex = mediaItemIndex - 1
      if (previousMediaItemIndex < 0) {
        seekTo(0)
        return
      }
      val previousMediaItem = player.getMediaItemAt(previousMediaItemIndex)
      currentPosition = previousMediaItem.mediaMetadata.durationMs?.milliseconds ?: return
      mediaItemIndex = previousMediaItemIndex
    }

    player.seekTo(mediaItemIndex, (currentPosition - remaining).inWholeMilliseconds)
  }

  override fun seekForward() {
    pausedAtWallTimeMs = 0L
    scope.launch {
      val skipAmount = fastForwardTimeStore.data.first().seconds

      val currentPosition = player.currentPosition.takeUnless { it == C.TIME_UNSET }
        ?.milliseconds
        ?.coerceAtLeast(ZERO)
        ?: return@launch
      val newPosition = currentPosition + skipAmount

      val duration = player.duration.takeUnless { it == C.TIME_UNSET }
        ?.milliseconds
        ?: return@launch

      if (newPosition > duration) {
        val nextMediaItemIndex = nextMediaItemIndex.takeUnless { it == C.INDEX_UNSET }
          ?: return@launch
        player.seekTo(nextMediaItemIndex, (duration - newPosition).absoluteValue.inWholeMilliseconds)
      } else {
        player.seekTo(newPosition.inWholeMilliseconds)
      }
    }
  }

  override fun play() {
    playWhenReady = true
  }

  override fun setPlayWhenReady(playWhenReady: Boolean) {
    Logger.d("setPlayWhenReady=$playWhenReady")
    analytics.event(if (playWhenReady) "play" else "pause")

    if (playWhenReady) {
      updateLastPlayedAt()
      performAutoRewind()
    } else {
      pausedAtWallTimeMs = currentTimeMsProvider()
      scope.launch {
        cachedAutoRewindSeconds = autoRewindAmountStore.data.first().coerceAtLeast(0)
      }
    }
    super.setPlayWhenReady(playWhenReady)
  }

  private fun performAutoRewind() {
    val pausedAt = pausedAtWallTimeMs
    pausedAtWallTimeMs = 0L
    if (pausedAt <= 0L) return
    val pauseDurationMs = currentTimeMsProvider() - pausedAt
    Logger.d("performAutoRewind: pauseDurationMs=$pauseDurationMs, threshold=$AUTO_REWIND_THRESHOLD_MS")
    if (pauseDurationMs >= AUTO_REWIND_THRESHOLD_MS) {
      val cached = cachedAutoRewindSeconds
      if (cached != null) {
        Logger.d("performAutoRewind: rewinding synchronously by $cached seconds")
        if (cached > 0) {
          seekBackBy(
            skipAmount = cached.seconds,
            crossMediaItems = false,
          )
        }
      } else {
        scope.launch {
          val autoRewindSec = autoRewindAmountStore.data.first().coerceAtLeast(0)
          cachedAutoRewindSeconds = autoRewindSec
          Logger.d("performAutoRewind: rewinding by $autoRewindSec seconds")
          if (autoRewindSec > 0) {
            seekBackBy(
              skipAmount = autoRewindSec.seconds,
              crossMediaItems = false,
            )
          }
        }
      }
    }
  }

  override fun pause() {
    playWhenReady = false
  }

  private fun updateLastPlayedAt() {
    scope.launch {
      currentBookStoreId.data.first()?.let { bookId ->
        repo.updateBook(bookId) {
          val lastPlayedAt = Instant.now()
          Logger.v("Update ${it.name}: lastPlayedAt to $lastPlayedAt")
          it.copy(lastPlayedAt = lastPlayedAt)
        }
      }
    }
  }

  override fun getPlaybackState(): Int = when (val state = super.getPlaybackState()) {
    STATE_BUFFERING -> STATE_READY
    else -> state
  }

  override fun setMediaItem(
    mediaItem: MediaItem,
    startPositionMs: Long,
  ) {
    setBook(mediaItem)
  }

  override fun setMediaItem(
    mediaItem: MediaItem,
    resetPosition: Boolean,
  ) {
    setBook(mediaItem)
  }

  override fun setMediaItems(mediaItems: List<MediaItem>) {
    val first = mediaItems.firstOrNull() ?: return
    setBook(first)
  }

  override fun setMediaItems(
    mediaItems: List<MediaItem>,
    resetPosition: Boolean,
  ) {
    val first = mediaItems.firstOrNull() ?: return
    setBook(first)
  }

  override fun setMediaItem(mediaItem: MediaItem) {
    setBook(mediaItem)
  }

  override fun setMediaItems(
    mediaItems: List<MediaItem>,
    startIndex: Int,
    startPositionMs: Long,
  ) {
    val first = mediaItems.firstOrNull() ?: return
    setBook(first)
  }

  private fun setBook(mediaItem: MediaItem) {
    Logger.v("setBook(${mediaItem.mediaId})")
    val mediaId = mediaItem.mediaId.toMediaIdOrNull()
    if (mediaId != null) {
      val targetBookId = mediaId.bookId
      if (targetBookId != null) {
        val currentBookId = player.currentMediaItem?.mediaId?.toMediaIdOrNull()?.bookId
        if (currentBookId == targetBookId && player.playbackState != STATE_IDLE) {
          Logger.d("setBook($targetBookId): Book already loaded and active, ignoring reload")
          return
        }
        pausedAtWallTimeMs = 0L
        setBookJob?.cancel()
        setBookJob = scope.launch {
          val book = repo.get(targetBookId)
          if (book != null) {
            currentSkipIntroSeconds = book.content.skipIntroSeconds
            currentSkipOutroSeconds = book.content.skipOutroSeconds
            currentUseGlobalSpeed = book.content.useGlobalSpeed
            manualOverrideMediaItemIndex = C.INDEX_UNSET

            val effectiveSpeed = if (book.content.useGlobalSpeed) {
              globalPlaybackSpeedStore.data.first()
            } else {
              book.content.playbackSpeed
            }.coerceIn(0.5f, 3.0f)
            player.setPlaybackSpeed(effectiveSpeed)
            setSkipSilenceEnabled(book.content.skipSilence)
            volumeGain.gain = Decibel(book.content.gain)
            equalizerAudioProcessor.setSetting(book.content.equalizerSetting)
            val currentPlaybackItem = book.playbackItemForPosition(
              chapterId = book.content.currentChapter,
              positionInChapterMs = book.content.positionInChapter,
            ) ?: return@launch
            val mediaItems = mediaItemProvider.playbackItems(book)
            val rawStartPositionMs = currentPlaybackItem.positionInMediaItem(book.content.positionInChapter)
            val itemDurationMs = mediaItems.getOrNull(currentPlaybackItem.index)?.mediaMetadata?.durationMs ?: C.TIME_UNSET
            val adjustedStartMs = if (rawStartPositionMs == 0L && itemDurationMs != C.TIME_UNSET && itemDurationMs > 0L) {
              SkipIntroOutroPolicy.computeIntroSkipTargetMs(
                chapterDurationMs = itemDurationMs,
                currentPositionMs = 0L,
                introSeconds = currentSkipIntroSeconds,
                outroSeconds = currentSkipOutroSeconds,
                manualOverrideActive = false,
              ) ?: 0L
            } else {
              rawStartPositionMs
            }
            player.setMediaItems(
              mediaItems,
              currentPlaybackItem.index,
              adjustedStartMs,
            )
            updateOutroWatcher()
          }
        }
      } else {
        Logger.w("Unexpected mediaId=$mediaId")
      }
    }
  }

  override fun setPlaybackSpeed(speed: Float) {
    val clamped = speed.coerceIn(0.5f, 3.0f)
    currentUseGlobalSpeed = false
    super.setPlaybackSpeed(clamped)
    scope.launch {
      updateBook { it.copy(playbackSpeed = clamped, useGlobalSpeed = false) }
    }
  }

  fun setBookSpeedPreference(
    useGlobal: Boolean,
    speed: Float,
  ) {
    val clamped = speed.coerceIn(0.5f, 3.0f)
    currentUseGlobalSpeed = useGlobal
    scope.launch {
      val effective = if (useGlobal) {
        globalPlaybackSpeedStore.data.first().coerceIn(0.5f, 3.0f)
      } else {
        clamped
      }
      super.setPlaybackSpeed(effective)
      updateBook {
        it.copy(
          useGlobalSpeed = useGlobal,
          playbackSpeed = if (useGlobal) it.playbackSpeed else clamped,
        )
      }
    }
  }

  fun setSkipIntroOutro(
    introSeconds: Int,
    outroSeconds: Int,
  ) {
    currentSkipIntroSeconds = introSeconds.coerceAtLeast(0)
    currentSkipOutroSeconds = outroSeconds.coerceAtLeast(0)
    manualOverrideMediaItemIndex = C.INDEX_UNSET
    scope.launch {
      updateBook {
        it.copy(
          skipIntroSeconds = currentSkipIntroSeconds,
          skipOutroSeconds = currentSkipOutroSeconds,
        )
      }
    }
    updateOutroWatcher()
  }

  fun setSkipSilenceEnabled(enabled: Boolean) {
    scope.launch {
      updateBook { it.copy(skipSilence = enabled) }
    }
    if (player is ExoPlayer) {
      player.skipSilenceEnabled = enabled
    }
  }

  fun setGain(gain: Decibel) {
    volumeGain.gain = gain
    scope.launch {
      updateBook { it.copy(gain = gain.value) }
    }
  }

  fun setEqualizer(bands: List<Int>) {
    val setting = EqualizerSetting(bands)
    val wasFlat = equalizerAudioProcessor.getSetting().isFlat
    equalizerAudioProcessor.setSetting(setting)
    if (wasFlat != setting.isFlat && player.playbackState != Player.STATE_IDLE) {
      player.seekTo(player.currentPosition)
    }
    scope.launch {
      updateBook { it.copy(equalizer = setting.serialize()) }
    }
  }

  private suspend fun updateBook(update: (BookContent) -> BookContent) {
    val bookId = currentBookStoreId.data.first() ?: return
    repo.updateBook(bookId, update)
  }
}

private const val THRESHOLD_FOR_BACK_SEEK_MS = 2000
private const val OUTRO_POLL_INTERVAL_MS = 250L
internal const val AUTO_REWIND_THRESHOLD_MS = 10_000L
