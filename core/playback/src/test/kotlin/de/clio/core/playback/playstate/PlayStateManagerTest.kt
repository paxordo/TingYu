package de.clio.core.playback.playstate

import org.junit.Assert.assertEquals
import org.junit.Test

class PlayStateManagerTest {

  @Test
  fun `play state listeners receive synchronous notifications only on transitions`() {
    val manager = PlayStateManager()
    val observed = mutableListOf<PlayStateManager.PlayState>()
    val remove = manager.addPlayStateListener { observed += it }

    manager.playState = PlayStateManager.PlayState.Paused
    manager.playState = PlayStateManager.PlayState.Playing
    manager.playState = PlayStateManager.PlayState.Playing
    manager.playState = PlayStateManager.PlayState.Paused
    remove()
    manager.playState = PlayStateManager.PlayState.Playing

    assertEquals(
      listOf(
        PlayStateManager.PlayState.Playing,
        PlayStateManager.PlayState.Paused,
      ),
      observed,
    )
  }
}
