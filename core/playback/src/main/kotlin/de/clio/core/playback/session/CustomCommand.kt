package de.clio.core.playback.session

import android.os.Bundle
import androidx.media3.session.MediaController
import androidx.media3.session.SessionCommand
import de.clio.core.playback.misc.Decibel
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

@Serializable
internal sealed interface CustomCommand {

  @Serializable
  data object ForceSeekToNext : CustomCommand

  @Serializable
  data object ForceSeekToPrevious : CustomCommand

  @Serializable
  data class SetSkipSilence(val skipSilence: Boolean) : CustomCommand

  @Serializable
  data class SetGain(val gain: Decibel) : CustomCommand

  @Serializable
  data class SetEqualizer(val bands: List<Int>) : CustomCommand

  @Serializable
  data class SetBookSpeedPreference(
    val useGlobal: Boolean,
    val speed: Float,
  ) : CustomCommand

  @Serializable
  data class SetSkipIntroOutro(
    val introSeconds: Int,
    val outroSeconds: Int,
  ) : CustomCommand

  @Serializable
  data class ApplyGlobalSpeed(
    val speed: Float,
  ) : CustomCommand

  companion object {

    const val CUSTOM_COMMAND_ACTION = "voiceCommandAction"
    const val ACTION_PREVIOUS_CHAPTER = "de.clio.playback.ACTION_PREVIOUS_CHAPTER"
    const val ACTION_NEXT_CHAPTER = "de.clio.playback.ACTION_NEXT_CHAPTER"
    internal const val CUSTOM_COMMAND_EXTRA = "voiceCommandExtra"
    internal fun parse(
      command: SessionCommand,
      args: Bundle,
    ): CustomCommand? {
      return when (command.customAction) {
        ACTION_PREVIOUS_CHAPTER -> ForceSeekToPrevious
        ACTION_NEXT_CHAPTER -> ForceSeekToNext
        CUSTOM_COMMAND_ACTION -> {
          val json = args.getString(CUSTOM_COMMAND_EXTRA) ?: return null
          Json.decodeFromString(serializer(), json)
        }
        else -> null
      }
    }
  }
}

internal fun MediaController.sendCustomCommand(command: CustomCommand) {
  val json = Json.encodeToString(CustomCommand.serializer(), command)
  sendCustomCommand(
    SessionCommand(CustomCommand.CUSTOM_COMMAND_ACTION, Bundle.EMPTY),
    Bundle().apply {
      putString(CustomCommand.CUSTOM_COMMAND_EXTRA, json)
    },
  )
}
