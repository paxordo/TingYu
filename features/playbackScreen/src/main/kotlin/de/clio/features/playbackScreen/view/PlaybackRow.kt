package de.clio.features.playbackScreen.view

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import de.clio.core.ui.PlayButton
import de.clio.core.ui.icons.ClioCustomIcons
import de.clio.core.strings.R as StringsR

@Composable
internal fun PlaybackRow(
  playing: Boolean,
  showPreviousNextButtons: Boolean,
  onPlayClick: () -> Unit,
  onRewindClick: () -> Unit,
  onFastForwardClick: () -> Unit,
  onSkipToNext: () -> Unit,
  onSkipToPrevious: () -> Unit,
) {
  val palette = LocalPlaybackSkinPalette.current

  Row(
    modifier = Modifier
      .fillMaxWidth()
      .padding(horizontal = 16.dp),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.SpaceBetween,
  ) {
    PlaybackIconButton(
      imageVector = ClioCustomIcons.SkipPreviousSolid,
      contentDescription = stringResource(id = StringsR.string.playback_chapter_previous),
      enabled = showPreviousNextButtons,
      tint = palette.text.copy(alpha = 0.85f),
      onClick = onSkipToPrevious,
      size = 32.dp,
    )

    PlaybackIconButton(
      imageVector = ClioCustomIcons.RewindArc,
      contentDescription = stringResource(id = StringsR.string.playback_action_rewind),
      tint = palette.text.copy(alpha = 0.90f),
      onClick = onRewindClick,
      size = 36.dp,
    )

    PlayButton(
      playing = playing,
      fabSize = 72.dp,
      iconSize = 38.dp,
      containerColor = palette.playBg,
      contentColor = palette.playFg,
      onPlayClick = onPlayClick,
    )

    PlaybackIconButton(
      imageVector = ClioCustomIcons.FastForwardArc,
      contentDescription = stringResource(id = StringsR.string.playback_action_fast_forward),
      tint = palette.text.copy(alpha = 0.90f),
      onClick = onFastForwardClick,
      size = 36.dp,
    )

    PlaybackIconButton(
      imageVector = ClioCustomIcons.SkipNextSolid,
      contentDescription = stringResource(id = StringsR.string.playback_chapter_next),
      enabled = showPreviousNextButtons,
      tint = palette.text.copy(alpha = 0.85f),
      onClick = onSkipToNext,
      size = 32.dp,
    )
  }
}
