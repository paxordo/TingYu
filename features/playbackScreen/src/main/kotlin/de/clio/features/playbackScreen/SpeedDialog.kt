package de.clio.features.playbackScreen

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt
import de.clio.core.strings.R as StringsR

@Composable
internal fun SpeedSheetContent(
  dialogState: BookPlayDialogViewState.SpeedDialog,
  viewModel: BookPlayViewModel,
) {
  val presets = listOf(0.8f, 1.0f, 1.25f, 1.5f, 1.75f, 2.0f)

  Column(
    modifier = Modifier
      .fillMaxWidth()
      .padding(horizontal = 20.dp),
    verticalArrangement = Arrangement.spacedBy(12.dp),
  ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Text(
          text = stringResource(id = StringsR.string.playback_speed_title),
          style = MaterialTheme.typography.titleMedium,
          fontWeight = FontWeight.Bold,
        )
        Text(
          text = formatPlaybackSpeed(dialogState.speed),
          style = MaterialTheme.typography.headlineSmall.copy(fontFeatureSettings = "tnum"),
          fontWeight = FontWeight.Bold,
          color = MaterialTheme.colorScheme.primary,
        )
      }

      Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        modifier = Modifier.fillMaxWidth(),
      ) {
        Row(
          modifier = Modifier
            .fillMaxWidth()
            .clickable { viewModel.onUseGlobalSpeedChanged(!dialogState.useGlobalSpeed) }
            .padding(horizontal = 16.dp, vertical = 10.dp),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
              text = stringResource(StringsR.string.playback_speed_follow_global),
              style = MaterialTheme.typography.bodyLarge,
              fontWeight = FontWeight.Medium,
            )
            Text(
              text = stringResource(
                StringsR.string.playback_speed_global_format,
                formatPlaybackSpeed(dialogState.globalSpeed),
              ),
              style = MaterialTheme.typography.labelSmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
          Switch(
            checked = dialogState.useGlobalSpeed,
            onCheckedChange = { viewModel.onUseGlobalSpeedChanged(it) },
          )
        }
      }

      // Clean 3x2 equal-width borderless preset pills
      Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        presets.chunked(3).forEach { rowPresets ->
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            rowPresets.forEach { preset ->
              val selected = !dialogState.useGlobalSpeed && abs(dialogState.speed - preset) < 0.02f
              Surface(
                onClick = { viewModel.onPlaybackSpeedChanged(preset) },
                modifier = Modifier
                  .weight(1f)
                  .height(40.dp),
                shape = RoundedCornerShape(12.dp),
                color = if (selected) {
                  MaterialTheme.colorScheme.secondaryContainer
                } else {
                  MaterialTheme.colorScheme.surfaceContainerHigh
                },
                contentColor = if (selected) {
                  MaterialTheme.colorScheme.primary
                } else {
                  MaterialTheme.colorScheme.onSurfaceVariant
                },
              ) {
                Box(contentAlignment = Alignment.Center) {
                  Text(
                    text = formatPlaybackSpeed(preset),
                    style = MaterialTheme.typography.labelLarge.copy(fontFeatureSettings = "tnum"),
                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                  )
                }
              }
            }
          }
        }
      }

      val valueRange = 0.5F..dialogState.maxSpeed
      Slider(
        valueRange = valueRange,
        value = dialogState.speed.coerceIn(valueRange.start, valueRange.endInclusive),
        onValueChange = { raw ->
          val snapped = ((raw * 20f).roundToInt() / 20f).coerceIn(valueRange.start, valueRange.endInclusive)
          viewModel.onPlaybackSpeedChanged(snapped)
        },
      )

      Spacer(modifier = Modifier.height(14.dp))
  }
}

internal fun formatPlaybackSpeed(speed: Float): String {
  val rounded = (speed * 100f).roundToInt() / 100f
  return when {
    abs(rounded * 10f - (rounded * 10f).roundToInt()) < 0.01f ->
      String.format(Locale.ROOT, "%.1f×", rounded)
    else ->
      String.format(Locale.ROOT, "%.2f×", rounded)
  }
}
