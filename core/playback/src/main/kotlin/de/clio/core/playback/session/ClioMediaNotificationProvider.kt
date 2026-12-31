package de.clio.core.playback.session

import android.content.Context
import android.os.Bundle
import androidx.media3.common.Player
import androidx.media3.session.CommandButton
import androidx.media3.session.DefaultMediaNotificationProvider
import androidx.media3.session.MediaSession
import androidx.media3.session.SessionCommand
import com.google.common.collect.ImmutableList
import dev.zacsweers.metro.Inject
import de.clio.core.playback.R as PlaybackR
import de.clio.core.strings.R as StringsR

/**
 * v7 定稿方案 A 锁屏 / 状态栏 5 键按钮偏好：
 * 上一集 · 快退 · 播放/暂停 · 快进 · 下一集
 * - 快退/快进占用主左右槽位（SLOT_BACK / SLOT_FORWARD）
 * - 上一集/下一集占用外侧扩展槽位（SLOT_OVERFLOW）
 */
internal fun buildLockScreenMediaButtonPreferences(context: Context): List<CommandButton> = listOf(
  CommandButton.Builder(CommandButton.ICON_SKIP_BACK)
    .setCustomIconResId(PlaybackR.drawable.ic_fast_rewind)
    .setDisplayName(context.getString(StringsR.string.playback_action_rewind))
    .setPlayerCommand(Player.COMMAND_SEEK_BACK)
    .setSlots(CommandButton.SLOT_BACK)
    .build(),
  CommandButton.Builder(CommandButton.ICON_SKIP_FORWARD)
    .setCustomIconResId(PlaybackR.drawable.ic_fast_forward)
    .setDisplayName(context.getString(StringsR.string.playback_action_fast_forward))
    .setPlayerCommand(Player.COMMAND_SEEK_FORWARD)
    .setSlots(CommandButton.SLOT_FORWARD)
    .build(),
  CommandButton.Builder(CommandButton.ICON_PREVIOUS)
    .setCustomIconResId(PlaybackR.drawable.ic_skip_previous_chapter)
    .setDisplayName(context.getString(StringsR.string.playback_chapter_previous))
    .setSessionCommand(SessionCommand(CustomCommand.ACTION_PREVIOUS_CHAPTER, Bundle.EMPTY))
    .setSlots(CommandButton.SLOT_OVERFLOW)
    .build(),
  CommandButton.Builder(CommandButton.ICON_NEXT)
    .setCustomIconResId(PlaybackR.drawable.ic_skip_next_chapter)
    .setDisplayName(context.getString(StringsR.string.playback_chapter_next))
    .setSessionCommand(SessionCommand(CustomCommand.ACTION_NEXT_CHAPTER, Bundle.EMPTY))
    .setSlots(CommandButton.SLOT_OVERFLOW)
    .build(),
)

/**
 * 将通知按钮整理为对称 5 键顺序：[上一集, 快退, 播放/暂停, 快进, 下一集]，
 * 并在紧凑视图（Android 12 及以下）中默认展示中间 3 键（快退 · 播放/暂停 · 快进）。
 */
internal fun orderNotificationMediaButtons(buttons: List<CommandButton>): ImmutableList<CommandButton> {
  fun priority(button: CommandButton): Int = when {
    button.sessionCommand?.customAction == CustomCommand.ACTION_PREVIOUS_CHAPTER -> 0
    button.playerCommand == Player.COMMAND_SEEK_BACK -> 1
    button.playerCommand == Player.COMMAND_PLAY_PAUSE -> 2
    button.playerCommand == Player.COMMAND_SEEK_FORWARD -> 3
    button.sessionCommand?.customAction == CustomCommand.ACTION_NEXT_CHAPTER -> 4
    else -> 5
  }

  val ordered = buttons.sortedBy(::priority)
  var compactSlot = 0
  ordered.forEach { button ->
    val isCompactCore = button.playerCommand == Player.COMMAND_SEEK_BACK ||
      button.playerCommand == Player.COMMAND_PLAY_PAUSE ||
      button.playerCommand == Player.COMMAND_SEEK_FORWARD
    if (isCompactCore && compactSlot < 3) {
      button.extras.putInt(DefaultMediaNotificationProvider.COMMAND_KEY_COMPACT_VIEW_INDEX, compactSlot)
      compactSlot++
    } else {
      button.extras.remove(DefaultMediaNotificationProvider.COMMAND_KEY_COMPACT_VIEW_INDEX)
    }
  }
  return ImmutableList.copyOf(ordered)
}

@Inject
class ClioMediaNotificationProvider(context: Context) : DefaultMediaNotificationProvider(context) {

  override fun getMediaButtons(
    session: MediaSession,
    playerCommands: Player.Commands,
    customLayout: ImmutableList<CommandButton>,
    showPauseButton: Boolean,
  ): ImmutableList<CommandButton> {
    val defaultButtons = super.getMediaButtons(session, playerCommands, customLayout, showPauseButton)
    return orderNotificationMediaButtons(defaultButtons)
  }
}
