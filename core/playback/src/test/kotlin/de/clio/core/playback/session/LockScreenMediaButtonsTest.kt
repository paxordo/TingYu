package de.clio.core.playback.session

import android.os.Bundle
import androidx.media3.common.Player
import androidx.media3.session.CommandButton
import androidx.media3.session.DefaultMediaNotificationProvider
import androidx.media3.session.SessionCommand
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class LockScreenMediaButtonsTest {

  @Test
  fun `buildLockScreenMediaButtonPreferences exposes rewind forward and previous next chapter slots`() {
    val context = ApplicationProvider.getApplicationContext<android.content.Context>()
    val buttons = buildLockScreenMediaButtonPreferences(context)

    assertEquals(4, buttons.size)
    assertEquals(Player.COMMAND_SEEK_BACK, buttons[0].playerCommand)
    assertEquals(CommandButton.SLOT_BACK, buttons[0].slots.get(0))

    assertEquals(Player.COMMAND_SEEK_FORWARD, buttons[1].playerCommand)
    assertEquals(CommandButton.SLOT_FORWARD, buttons[1].slots.get(0))

    assertEquals(CustomCommand.ACTION_PREVIOUS_CHAPTER, buttons[2].sessionCommand?.customAction)
    assertEquals(CommandButton.SLOT_OVERFLOW, buttons[2].slots.get(0))

    assertEquals(CustomCommand.ACTION_NEXT_CHAPTER, buttons[3].sessionCommand?.customAction)
    assertEquals(CommandButton.SLOT_OVERFLOW, buttons[3].slots.get(0))
  }

  @Test
  fun `orderNotificationMediaButtons places 5 keys in symmetric order and marks center 3 compact`() {
    val playPause = CommandButton.Builder(CommandButton.ICON_PLAY)
      .setDisplayName("Play")
      .setPlayerCommand(Player.COMMAND_PLAY_PAUSE)
      .build()
    val rewind = CommandButton.Builder(CommandButton.ICON_SKIP_BACK)
      .setDisplayName("Rewind")
      .setPlayerCommand(Player.COMMAND_SEEK_BACK)
      .build()
    val forward = CommandButton.Builder(CommandButton.ICON_SKIP_FORWARD)
      .setDisplayName("Forward")
      .setPlayerCommand(Player.COMMAND_SEEK_FORWARD)
      .build()
    val prevChapter = CommandButton.Builder(CommandButton.ICON_PREVIOUS)
      .setDisplayName("Previous")
      .setSessionCommand(SessionCommand(CustomCommand.ACTION_PREVIOUS_CHAPTER, Bundle.EMPTY))
      .build()
    val nextChapter = CommandButton.Builder(CommandButton.ICON_NEXT)
      .setDisplayName("Next")
      .setSessionCommand(SessionCommand(CustomCommand.ACTION_NEXT_CHAPTER, Bundle.EMPTY))
      .build()

    val ordered = orderNotificationMediaButtons(listOf(forward, nextChapter, playPause, prevChapter, rewind))

    assertEquals(5, ordered.size)
    assertEquals(CustomCommand.ACTION_PREVIOUS_CHAPTER, ordered[0].sessionCommand?.customAction)
    assertEquals(Player.COMMAND_SEEK_BACK, ordered[1].playerCommand)
    assertEquals(Player.COMMAND_PLAY_PAUSE, ordered[2].playerCommand)
    assertEquals(Player.COMMAND_SEEK_FORWARD, ordered[3].playerCommand)
    assertEquals(CustomCommand.ACTION_NEXT_CHAPTER, ordered[4].sessionCommand?.customAction)

    assertFalse(ordered[0].extras.containsKey(DefaultMediaNotificationProvider.COMMAND_KEY_COMPACT_VIEW_INDEX))
    assertEquals(0, ordered[1].extras.getInt(DefaultMediaNotificationProvider.COMMAND_KEY_COMPACT_VIEW_INDEX))
    assertEquals(1, ordered[2].extras.getInt(DefaultMediaNotificationProvider.COMMAND_KEY_COMPACT_VIEW_INDEX))
    assertEquals(2, ordered[3].extras.getInt(DefaultMediaNotificationProvider.COMMAND_KEY_COMPACT_VIEW_INDEX))
    assertFalse(ordered[4].extras.containsKey(DefaultMediaNotificationProvider.COMMAND_KEY_COMPACT_VIEW_INDEX))
  }

  @Test
  fun `custom command parser maps chapter actions directly`() {
    val prev = CustomCommand.parse(SessionCommand(CustomCommand.ACTION_PREVIOUS_CHAPTER, Bundle.EMPTY), Bundle.EMPTY)
    val next = CustomCommand.parse(SessionCommand(CustomCommand.ACTION_NEXT_CHAPTER, Bundle.EMPTY), Bundle.EMPTY)

    assertTrue(prev is CustomCommand.ForceSeekToPrevious)
    assertTrue(next is CustomCommand.ForceSeekToNext)
  }
}
