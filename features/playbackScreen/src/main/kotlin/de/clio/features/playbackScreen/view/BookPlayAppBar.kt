package de.clio.features.playbackScreen.view

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import de.clio.core.ui.icons.ClioCustomIcons
import de.clio.core.strings.R as StringsR

@Composable
internal fun BookPlayAppBar(
  onCloseClick: () -> Unit,
  onMoreClick: () -> Unit,
) {
  val palette = LocalPlaybackSkinPalette.current

  Row(
    modifier = Modifier
      .fillMaxWidth()
      .statusBarsPadding()
      .padding(horizontal = 15.dp, vertical = 4.dp),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.SpaceBetween,
  ) {
    IconButton(
      onClick = onCloseClick,
      modifier = Modifier.size(44.dp),
    ) {
      Icon(
        imageVector = ClioCustomIcons.ChevronDownLight,
        contentDescription = stringResource(StringsR.string.playback_action_collapse),
        tint = palette.text.copy(alpha = 0.85f),
        modifier = Modifier.size(27.dp),
      )
    }

    IconButton(
      onClick = onMoreClick,
      modifier = Modifier.size(44.dp),
    ) {
      Icon(
        imageVector = ClioCustomIcons.MoreHorizontalSolid,
        contentDescription = stringResource(StringsR.string.playback_action_more),
        tint = palette.text.copy(alpha = 0.85f),
        modifier = Modifier.size(25.dp),
      )
    }
  }
}
