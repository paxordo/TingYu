package de.clio.core.playback.playstate

import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import java.util.concurrent.CopyOnWriteArrayList

@SingleIn(AppScope::class)
@Inject
class PlayStateManager {

  val playStateFlow: StateFlow<PlayState>
    field = MutableStateFlow(PlayState.Paused)

  private val playStateListeners = CopyOnWriteArrayList<(PlayState) -> Unit>()

  var playState: PlayState
    set(value) {
      val previous = playStateFlow.value
      playStateFlow.value = value
      if (previous != value) {
        playStateListeners.forEach { listener ->
          try {
            listener(value)
          } catch (_: Exception) {
          }
        }
      }
    }
    get() = playStateFlow.value

  fun addPlayStateListener(listener: (PlayState) -> Unit): () -> Unit {
    playStateListeners.add(listener)
    return { playStateListeners.remove(listener) }
  }

  enum class PlayState {
    Playing,
    Paused,
  }
}
