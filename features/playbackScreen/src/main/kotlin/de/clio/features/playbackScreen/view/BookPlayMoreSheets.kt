package de.clio.features.playbackScreen.view

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import de.clio.core.data.EqualizerSetting
import de.clio.core.ui.formatTime
import de.clio.core.ui.icons.ClioCustomIcons
import de.clio.core.ui.icons.ClioIcons
import de.clio.features.playbackScreen.BookPlayViewState
import java.util.Locale
import kotlin.math.roundToInt
import de.clio.core.strings.R as StringsR

@Composable
internal fun PlaybackMoreSheetContent(
  viewState: BookPlayViewState,
  onQuickBookmark: () -> Unit,
  onOpenBookmarks: () -> Unit,
  onOpenAudioTuning: () -> Unit,
  onOpenBookInfo: () -> Unit,
) {
  val currentTimeText = formatTime(
    viewState.playedTime.inWholeMilliseconds,
    viewState.duration.inWholeMilliseconds,
  )
  val isAudioCustom = viewState.skipSilence ||
    viewState.gainDb > 0.05f ||
    !EqualizerSetting(viewState.equalizerBands).isFlat

  Column(
    modifier = Modifier
      .fillMaxWidth()
      .padding(horizontal = 20.dp),
    verticalArrangement = Arrangement.spacedBy(10.dp),
  ) {
      Text(
        text = stringResource(StringsR.string.playback_more_title),
        style = MaterialTheme.typography.titleMedium,
        fontWeight = FontWeight.Bold,
        modifier = Modifier.padding(horizontal = 2.dp, vertical = 2.dp),
      )

      MoreActionCardRow(
        icon = ClioCustomIcons.QuickNotePenSolid,
        iconTint = MaterialTheme.colorScheme.primary,
        title = stringResource(StringsR.string.playback_more_add_bookmark),
        trailing = currentTimeText,
        onClick = onQuickBookmark,
      )
      MoreActionCardRow(
        icon = ClioCustomIcons.BookmarkListSolid,
        iconTint = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.85f),
        title = stringResource(StringsR.string.playback_more_bookmarks),
        trailing = if (viewState.bookmarkCount > 0) {
          stringResource(StringsR.string.playback_more_bookmarks_count, viewState.bookmarkCount)
        } else {
          ""
        },
        showChevron = true,
        onClick = onOpenBookmarks,
      )
      MoreActionCardRow(
        icon = ClioCustomIcons.NavSettingsOutline,
        iconTint = if (isAudioCustom) {
          MaterialTheme.colorScheme.primary
        } else {
          MaterialTheme.colorScheme.onSurface.copy(alpha = 0.85f)
        },
        title = stringResource(StringsR.string.playback_more_audio_tuning),
        trailing = if (isAudioCustom) {
          stringResource(StringsR.string.settings_appearance_theme_custom)
        } else {
          stringResource(StringsR.string.playback_equalizer_preset_flat)
        },
        showChevron = true,
        onClick = onOpenAudioTuning,
      )
      MoreActionCardRow(
        icon = ClioIcons.Book,
        iconTint = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.85f),
        title = stringResource(StringsR.string.playback_more_book_info),
        trailing = "",
        showChevron = true,
        onClick = onOpenBookInfo,
      )

      Spacer(modifier = Modifier.height(14.dp))
  }
}

@Composable
private fun MoreActionCardRow(
  icon: ImageVector,
  iconTint: Color,
  title: String,
  trailing: String,
  showChevron: Boolean = false,
  onClick: () -> Unit,
) {
  Surface(
    onClick = onClick,
    shape = RoundedCornerShape(16.dp),
    color = MaterialTheme.colorScheme.surfaceContainerHigh,
    modifier = Modifier.fillMaxWidth(),
  ) {
    Row(
      modifier = Modifier
        .fillMaxWidth()
        .padding(horizontal = 16.dp, vertical = 14.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      Icon(
        imageVector = icon,
        contentDescription = null,
        tint = iconTint,
        modifier = Modifier.size(20.dp),
      )
      Text(
        text = title,
        style = MaterialTheme.typography.bodyLarge,
        fontWeight = FontWeight.Medium,
        color = MaterialTheme.colorScheme.onSurface,
        modifier = Modifier.weight(1f),
      )
      if (trailing.isNotEmpty()) {
        Text(
          text = trailing,
          style = MaterialTheme.typography.bodyMedium.copy(fontFeatureSettings = "tnum"),
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      }
      if (showChevron) {
        Icon(
          imageVector = ClioIcons.ChevronRight,
          contentDescription = null,
          tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.65f),
          modifier = Modifier.size(18.dp),
        )
      }
    }
  }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun PlaybackAudioTuningSheetContent(
  skipSilence: Boolean,
  gainDb: Float,
  equalizerBands: List<Int>,
  onSkipSilenceChange: (Boolean) -> Unit,
  onGainChange: (Float) -> Unit,
  onBandChange: (Int, Int) -> Unit,
  onPresetSelected: (EqualizerSetting) -> Unit,
  onReset: () -> Unit,
) {
  val presets = listOf(
    EqualizerSetting.Flat to stringResource(StringsR.string.playback_equalizer_preset_flat),
    EqualizerSetting.VocalClarity to stringResource(StringsR.string.playback_equalizer_preset_vocal_clarity),
    EqualizerSetting.TrebleBoost to stringResource(StringsR.string.playback_equalizer_preset_treble_boost),
    EqualizerSetting.BassCut to stringResource(StringsR.string.playback_equalizer_preset_bass_cut),
    EqualizerSetting.DeEsser to stringResource(StringsR.string.playback_equalizer_preset_de_esser),
  )
  val bandLabels = listOf("60Hz", "230Hz", "910Hz", "3.6kHz", "14kHz")

  Column(
    modifier = Modifier
      .fillMaxWidth()
      .padding(horizontal = 20.dp)
      .verticalScroll(rememberScrollState()),
    verticalArrangement = Arrangement.spacedBy(12.dp),
  ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Text(
          text = stringResource(StringsR.string.playback_more_audio_tuning),
          style = MaterialTheme.typography.titleMedium,
          fontWeight = FontWeight.Bold,
        )
        TextButton(onClick = onReset) {
          Text(stringResource(StringsR.string.playback_equalizer_reset))
        }
      }

      Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        modifier = Modifier.fillMaxWidth(),
      ) {
        Row(
          modifier = Modifier
            .fillMaxWidth()
            .clickable { onSkipSilenceChange(!skipSilence) }
            .padding(horizontal = 16.dp, vertical = 10.dp),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Text(
            text = stringResource(StringsR.string.playback_option_skip_silence),
            style = MaterialTheme.typography.bodyLarge,
            fontWeight = FontWeight.Medium,
          )
          Switch(
            checked = skipSilence,
            onCheckedChange = onSkipSilenceChange,
          )
        }
      }

      Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        modifier = Modifier.fillMaxWidth(),
      ) {
        Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)) {
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
          ) {
            Text(
              text = stringResource(StringsR.string.playback_option_volume_boost),
              style = MaterialTheme.typography.bodyLarge,
              fontWeight = FontWeight.Medium,
            )
            Text(
              text = String.format(Locale.ROOT, "+%.1f dB", gainDb),
              style = MaterialTheme.typography.bodyMedium,
              fontWeight = FontWeight.SemiBold,
              color = MaterialTheme.colorScheme.primary,
            )
          }
          Slider(
            value = gainDb.coerceIn(0f, 20f),
            onValueChange = { onGainChange((it * 2f).roundToInt() / 2f) },
            valueRange = 0f..20f,
          )
        }
      }

      FlowRow(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
      ) {
        presets.forEach { (preset, label) ->
          FilterChip(
            selected = equalizerBands == preset.bands,
            onClick = { onPresetSelected(preset) },
            label = { Text(label) },
          )
        }
      }

      equalizerBands.forEachIndexed { index, bandDb ->
        Row(
          modifier = Modifier.fillMaxWidth(),
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Text(
            text = bandLabels.getOrElse(index) { "" },
            style = MaterialTheme.typography.labelMedium,
            modifier = Modifier.width(48.dp),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
          Slider(
            value = bandDb.toFloat(),
            onValueChange = { onBandChange(index, it.roundToInt()) },
            valueRange = -12f..12f,
            modifier = Modifier.weight(1f),
          )
          Text(
            text = if (bandDb > 0) "+$bandDb" else "$bandDb",
            style = MaterialTheme.typography.labelMedium,
            modifier = Modifier.width(30.dp),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
      }

      Spacer(modifier = Modifier.height(16.dp))
  }
}

@Composable
internal fun PlaybackBookInfoSheetContent(
  viewState: BookPlayViewState,
) {
  val unknown = stringResource(StringsR.string.library_info_unknown)
  val totalMs = viewState.totalDuration.inWholeMilliseconds.coerceAtLeast(0L)
  val playedMs = viewState.totalPlayedTime.inWholeMilliseconds.coerceIn(0L, totalMs)
  val percent = if (totalMs > 0L) ((playedMs * 100L) / totalMs).toInt().coerceIn(0, 100) else 0

  Column(
    modifier = Modifier
      .fillMaxWidth()
      .padding(horizontal = 20.dp),
    verticalArrangement = Arrangement.spacedBy(10.dp),
  ) {
    Text(
      text = stringResource(StringsR.string.library_info_title),
      style = MaterialTheme.typography.titleMedium,
      fontWeight = FontWeight.Bold,
    )
    Surface(
      shape = RoundedCornerShape(18.dp),
      color = MaterialTheme.colorScheme.surfaceContainerHigh,
      modifier = Modifier.fillMaxWidth(),
    ) {
      Column(
        modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        PlaybackInfoRow(stringResource(StringsR.string.library_info_book_name), viewState.title)
        PlaybackInfoRow(stringResource(StringsR.string.library_info_author), viewState.author ?: unknown)
        PlaybackInfoRow(stringResource(StringsR.string.library_info_narrator), viewState.narrator ?: unknown)
        PlaybackInfoRow(stringResource(StringsR.string.library_info_category), viewState.category ?: unknown)
        PlaybackInfoRow(
          stringResource(StringsR.string.library_info_chapters),
          stringResource(StringsR.string.library_info_chapters_count, viewState.chapterCount),
        )
        PlaybackInfoRow(stringResource(StringsR.string.library_info_duration), formatTime(totalMs, totalMs))
        PlaybackInfoRow(stringResource(StringsR.string.library_info_progress), "$percent%")
      }
    }
    Spacer(modifier = Modifier.height(16.dp))
  }
}

@Composable
private fun PlaybackInfoRow(
  label: String,
  value: String,
) {
  Row(
    modifier = Modifier.fillMaxWidth(),
    horizontalArrangement = Arrangement.SpaceBetween,
    verticalAlignment = Alignment.Top,
  ) {
    Text(
      text = label,
      fontSize = 13.5.sp,
      color = MaterialTheme.colorScheme.onSurfaceVariant,
      modifier = Modifier.padding(end = 16.dp),
    )
    Text(
      text = value,
      fontSize = 14.sp,
      fontWeight = FontWeight.Medium,
      color = MaterialTheme.colorScheme.onSurface,
      modifier = Modifier.weight(1f, fill = false),
    )
  }
}
