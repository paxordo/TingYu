package de.clio.core.playback

import android.annotation.SuppressLint
import android.content.ComponentName
import android.content.Context
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import androidx.datastore.core.DataStore
import androidx.media3.common.C
import androidx.media3.common.Player
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import de.clio.core.data.BookId
import de.clio.core.data.ChapterId
import de.clio.core.data.repo.BookRepository
import de.clio.core.data.store.CurrentBookStore
import de.clio.core.logging.api.Logger
import de.clio.core.playback.misc.Decibel
import de.clio.core.playback.session.CustomCommand
import de.clio.core.playback.session.MediaItemProvider
import de.clio.core.playback.session.PlaybackService
import de.clio.core.playback.session.bookId
import de.clio.core.playback.session.playbackItemForPosition
import de.clio.core.playback.session.positionInMediaItem
import de.clio.core.playback.session.sendCustomCommand
import de.clio.core.playback.session.toMediaIdOrNull
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.guava.asDeferred
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlin.time.Duration
import kotlin.time.Duration.Companion.milliseconds

@SingleIn(AppScope::class)
@Inject
class PlayerController(
  private val context: Context,
  @CurrentBookStore
  private val currentBookStoreId: DataStore<BookId?>,
  private val bookRepository: BookRepository,
  private val mediaItemProvider: MediaItemProvider,
) {

  private var _controller: Deferred<MediaController> = newControllerAsync()

  private fun newControllerAsync() = MediaController
    .Builder(context, SessionToken(context, ComponentName(context, PlaybackService::class.java)))
    .buildAsync()
    .asDeferred()

  private val controller: Deferred<MediaController>
    get() {
      if (_controller.isCompleted) {
        if (_controller.getCompletionExceptionOrNull() != null) {
          _controller = newControllerAsync()
        } else {
          val completedController = _controller.getCompleted()
          if (!completedController.isConnected) {
            completedController.release()
            _controller = newControllerAsync()
          }
        }
      }
      return _controller
    }
  private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

  @Volatile
  private var cachedCurrentBookId: BookId? = null

  init {
    scope.launch {
      currentBookStoreId.data.collect { bookId ->
        cachedCurrentBookId = bookId
      }
    }
  }

  /**
   * 静默预加载当前打开的书籍到播放器，避免首次点击播放时再查库与构建播放列表。
   */
  fun prepareBook(id: BookId) {
    scope.launch {
      val controller = awaitConnect() ?: return@launch
      if (controller.currentBookId() == id &&
        controller.playbackState in listOf(Player.STATE_READY, Player.STATE_BUFFERING)
      ) {
        return@launch
      }
      val book = bookRepository.get(id) ?: return@launch
      controller.setMediaItem(mediaItemProvider.mediaItem(book))
      controller.prepare()
    }
  }

  fun setPosition(
    time: Long,
    id: ChapterId,
  ) = executeAfterPrepare { controller ->
    val bookId = currentBookStoreId.data.first() ?: return@executeAfterPrepare
    val book = bookRepository.get(bookId) ?: return@executeAfterPrepare
    val playbackItem = book.playbackItemForPosition(
      chapterId = id,
      positionInChapterMs = time,
    )
    if (playbackItem != null) {
      controller.seekTo(playbackItem.index, playbackItem.positionInMediaItem(time))
    }
  }

  fun pauseIfCurrentBookDifferentFrom(id: BookId) {
    scope.launch {
      val controller = awaitConnect() ?: return@launch
      if (currentBookStoreId.data.first() == id) {
        return@launch
      }
      val currentBookId = controller.currentBookId()
      if (currentBookId != null && currentBookId != id) {
        controller.pause()
      }
    }
  }

  fun skipSilence(skip: Boolean) = executeAfterPrepare { controller ->
    controller.sendCustomCommand(CustomCommand.SetSkipSilence(skip))
  }

  fun fastForward() = executeAfterPrepare { controller ->
    controller.seekForward()
  }

  fun rewind() = executeAfterPrepare { controller ->
    controller.seekBack()
  }

  fun previous() = executeAfterPrepare { controller ->
    controller.sendCustomCommand(CustomCommand.ForceSeekToPrevious)
  }

  fun next() = executeAfterPrepare { controller ->
    controller.sendCustomCommand(CustomCommand.ForceSeekToNext)
  }

  fun play() = executeAfterPrepare { controller ->
    controller.play()
  }

  fun playNextChapterForExtend() = executeAfterPrepare { controller ->
    val nextIndex = controller.nextMediaItemIndex
    if (nextIndex != C.INDEX_UNSET) {
      controller.seekTo(nextIndex, 0L)
    } else if (controller.playbackState == Player.STATE_ENDED) {
      controller.seekTo(controller.currentMediaItemIndex.coerceAtLeast(0), 0L)
    }
    controller.play()
  }

  fun playPause() {
    // 快路径：MediaController 已连接且当前书已就绪时，主线程零等待直接切播/停
    if (_controller.isCompleted && _controller.getCompletionExceptionOrNull() == null) {
      val readyController = _controller.getCompleted()
      val currentBookId = cachedCurrentBookId
      if (readyController.isConnected &&
        currentBookId != null &&
        readyController.currentBookId() == currentBookId &&
        readyController.playbackState in listOf(Player.STATE_READY, Player.STATE_BUFFERING)
      ) {
        if (readyController.playWhenReady) {
          readyController.pause()
        } else {
          readyController.play()
        }
        return
      }
    }
    executeAfterPrepare { controller ->
      if (controller.playWhenReady) {
        controller.pause()
      } else {
        controller.play()
      }
    }
  }

  fun pauseCleanly() = executeAfterPrepare { controller ->
    controller.pause()
  }

  @SuppressLint("MissingPermission")
  fun vibrateShort() {
    try {
      val vibrator = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        val manager = context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager
        manager?.defaultVibrator
      } else {
        @Suppress("DEPRECATION")
        context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
      }
      if (vibrator?.hasVibrator() == true) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
          vibrator.vibrate(VibrationEffect.createOneShot(60L, VibrationEffect.DEFAULT_AMPLITUDE))
        } else {
          @Suppress("DEPRECATION")
          vibrator.vibrate(60L)
        }
      }
    } catch (_: Exception) {
    }
  }

  fun remainingInCurrentItemMsFlow(): Flow<Long?> = callbackFlow {
    val controller = awaitConnect()
    if (controller == null) {
      trySend(null)
      close()
      return@callbackFlow
    }
    while (isActive) {
      val isPlaying = controller.playbackState != Player.STATE_ENDED &&
        controller.playbackState != Player.STATE_IDLE &&
        controller.playWhenReady
      if (isPlaying) {
        val duration = controller.duration
        val pos = controller.currentPosition
        if (duration != C.TIME_UNSET && duration > 0L && pos >= 0L) {
          val book = currentBookStoreId.data.first()?.let { bookRepository.get(it) }
          val effectiveEndMs = if (book != null) {
            de.clio.core.playback.player.SkipIntroOutroPolicy.effectiveChapterEndMs(
              chapterDurationMs = duration,
              introSeconds = book.content.skipIntroSeconds,
              outroSeconds = book.content.skipOutroSeconds,
            )
          } else {
            duration
          }
          val speed = controller.playbackParameters.speed.coerceAtLeast(0.1f)
          val remainingRealMs = ((effectiveEndMs - pos).coerceAtLeast(0L) / speed).toLong()
          trySend(remainingRealMs)
        } else {
          trySend(null)
        }
      }
      delay(200.milliseconds)
    }
    awaitClose { }
  }

  private suspend fun maybePrepare(controller: MediaController): Boolean {
    val bookId = cachedCurrentBookId ?: currentBookStoreId.data.first() ?: return false
    if (controller.currentBookId() == bookId &&
      controller.playbackState in listOf(Player.STATE_READY, Player.STATE_BUFFERING)
    ) {
      return true
    }
    val book = bookRepository.get(bookId) ?: return false
    controller.setMediaItem(mediaItemProvider.mediaItem(book))
    controller.prepare()
    return true
  }

  private fun MediaController.currentBookId(): BookId? {
    val currentMediaItem = currentMediaItem ?: return null
    val mediaId = currentMediaItem.mediaId.toMediaIdOrNull() ?: return null
    return mediaId.bookId
  }

  fun pauseWithRewind(rewind: Duration) = executeAfterPrepare { controller ->
    controller.pause()
    controller.seekBackBy(
      rewind = rewind,
      crossMediaItems = false,
    )
  }

  private fun MediaController.seekBackBy(
    rewind: Duration,
    crossMediaItems: Boolean,
  ) {
    var currentPosition = currentPosition.takeUnless { it == C.TIME_UNSET }
      ?.milliseconds
      ?: return
    var remaining = rewind
    var mediaItemIndex = currentMediaItemIndex.takeUnless { it == C.INDEX_UNSET } ?: return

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
      currentPosition = getMediaItemAt(previousMediaItemIndex).mediaMetadata.durationMs?.milliseconds ?: return
      mediaItemIndex = previousMediaItemIndex
    }

    seekTo(mediaItemIndex, (currentPosition - remaining).inWholeMilliseconds)
  }

  fun setSpeed(speed: Float) = executeAfterPrepare { controller ->
    controller.setPlaybackSpeed(speed)
  }

  fun setBookSpeedPreference(
    useGlobal: Boolean,
    speed: Float,
  ) = executeAfterPrepare { controller ->
    controller.sendCustomCommand(CustomCommand.SetBookSpeedPreference(useGlobal, speed))
  }

  fun setSkipIntroOutro(
    introSeconds: Int,
    outroSeconds: Int,
  ) = executeAfterPrepare { controller ->
    controller.sendCustomCommand(CustomCommand.SetSkipIntroOutro(introSeconds, outroSeconds))
  }

  fun notifyGlobalSpeedChanged(speed: Float) = executeAfterPrepare { controller ->
    controller.sendCustomCommand(CustomCommand.ApplyGlobalSpeed(speed))
  }

  fun setGain(gain: Decibel) = executeAfterPrepare { controller ->
    controller.sendCustomCommand(CustomCommand.SetGain(gain))
  }

  fun setEqualizer(bands: List<Int>) = executeAfterPrepare { controller ->
    controller.sendCustomCommand(CustomCommand.SetEqualizer(bands))
  }

  fun setVolume(volume: Float) = executeAfterPrepare {
    require(volume in 0F..1F)
    it.volume = volume
  }

  suspend fun livePlaybackState(bookId: BookId? = null): LivePlaybackState? {
    val controller = awaitConnect() ?: return null
    return controller.livePlaybackStateSnapshot(bookId)
  }

  fun livePlaybackStateFlow(bookId: BookId? = null): Flow<LivePlaybackState?> = callbackFlow {
    val controller = awaitConnect()
    if (controller == null) {
      trySend(null)
      close()
      return@callbackFlow
    }

    fun emitSnapshot() {
      trySend(controller.livePlaybackStateSnapshot(bookId))
    }

    var tickJob: Job? = null
    fun updateTicking() {
      val isPlaying = when {
        controller.playbackState == Player.STATE_ENDED || controller.playbackState == Player.STATE_IDLE -> false
        else -> controller.playWhenReady
      }
      if (!isPlaying) {
        tickJob?.cancel()
        return
      }
      if (tickJob?.isActive == true) {
        return
      }
      tickJob = launch {
        while (isActive) {
          delay(500.milliseconds)
          emitSnapshot()
        }
      }
    }

    val listener = object : Player.Listener {
      override fun onEvents(
        player: Player,
        events: Player.Events,
      ) {
        if (events.containsAny(
            Player.EVENT_PLAY_WHEN_READY_CHANGED,
            Player.EVENT_MEDIA_ITEM_TRANSITION,
            Player.EVENT_PLAYBACK_STATE_CHANGED,
          )
        ) {
          emitSnapshot()
          updateTicking()
        }
        if (events.containsAny(
            Player.EVENT_POSITION_DISCONTINUITY,
            Player.EVENT_PLAYBACK_PARAMETERS_CHANGED,
          )
        ) {
          emitSnapshot()
        }
      }
    }

    controller.addListener(listener)
    emitSnapshot()
    updateTicking()
    awaitClose {
      tickJob?.cancel()
      controller.removeListener(listener)
    }
  }

  fun playbackEndedFlow(): Flow<BookId> = callbackFlow {
    val controller = awaitConnect()
    if (controller == null) {
      close()
      return@callbackFlow
    }

    val listener = object : Player.Listener {
      override fun onPlaybackStateChanged(playbackState: Int) {
        if (playbackState == Player.STATE_ENDED) {
          launch {
            val bookId = controller.currentBookId() ?: currentBookStoreId.data.first()
            if (bookId != null) {
              trySend(bookId)
            }
          }
        }
      }
    }

    controller.addListener(listener)
    awaitClose {
      controller.removeListener(listener)
    }
  }

  private inline fun executeAfterPrepare(crossinline action: suspend (MediaController) -> Unit) {
    scope.launch {
      val controller = awaitConnect() ?: return@launch
      if (maybePrepare(controller)) {
        action(controller)
      }
    }
  }

  @IgnorableReturnValue
  suspend fun awaitConnect(): MediaController? {
    return try {
      controller.await()
    } catch (e: Exception) {
      if (e is CancellationException) currentCoroutineContext().ensureActive()
      Logger.w(e, "Error while connecting to media controller")
      null
    }
  }
}
