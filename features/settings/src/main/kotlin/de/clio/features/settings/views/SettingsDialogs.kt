package de.clio.features.settings.views

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.RadioButton
import androidx.compose.material3.SheetValue
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import de.clio.core.common.AppLanguageOption
import de.clio.core.data.AccentPalette
import de.clio.core.data.DarkSchedule
import de.clio.core.data.DarkSurfaceTheme
import de.clio.core.data.DayPlaybackSkin
import de.clio.core.data.EqualizerSetting
import de.clio.core.data.LightSurfaceTheme
import de.clio.core.data.NightPlaybackSkin
import de.clio.core.data.ThemeMode
import de.clio.core.data.backup.AutoBackupFrequency
import de.clio.core.data.backup.BackupRestoreMode
import de.clio.core.data.backup.CloudSyncChannel
import de.clio.core.ui.LocalIsDarkTheme
import de.clio.core.ui.accentColor
import de.clio.core.ui.icons.ClioIcons
import de.clio.core.ui.surfacePalette
import de.clio.features.settings.SettingsViewState
import java.time.LocalTime
import java.util.Locale
import kotlin.math.roundToInt
import de.clio.core.strings.R as StringsR

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ClioSettingsBottomSheet(
  title: String,
  onDismiss: () -> Unit,
  trailingHeader: (@Composable () -> Unit)? = null,
  content: @Composable ColumnScope.() -> Unit,
) {
  ModalBottomSheet(
    onDismissRequest = onDismiss,
    sheetState = rememberBottomSheetState(
      initialValue = SheetValue.Hidden,
      enabledValues = setOf(SheetValue.Hidden, SheetValue.Expanded),
    ),
    containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
    shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
  ) {
    Column(
      modifier = Modifier
        .fillMaxWidth()
        .navigationBarsPadding()
        .padding(horizontal = 20.dp),
      verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Text(
          text = title,
          style = MaterialTheme.typography.titleMedium,
          fontWeight = FontWeight.Bold,
          color = MaterialTheme.colorScheme.onSurface,
        )
        trailingHeader?.invoke()
      }

      content()

      Spacer(modifier = Modifier.height(14.dp))
    }
  }
}

@Composable
internal fun MinimalDarkModeDialog(
  selectedThemeMode: ThemeMode,
  onSelect: (ThemeMode) -> Unit,
  onDismiss: () -> Unit,
) {
  val normalizedCurrent = when (selectedThemeMode) {
    ThemeMode.FollowSystem, ThemeMode.Dynamic -> ThemeMode.FollowSystem
    ThemeMode.Light -> ThemeMode.Light
    ThemeMode.Scheduled -> ThemeMode.Scheduled
    else -> ThemeMode.Dark
  }
  val options = listOf(
    ThemeMode.FollowSystem to stringResource(StringsR.string.settings_dark_mode_follow_system),
    ThemeMode.Light to stringResource(StringsR.string.settings_dark_mode_light),
    ThemeMode.Dark to stringResource(StringsR.string.settings_dark_mode_dark),
    ThemeMode.Scheduled to stringResource(StringsR.string.settings_dark_mode_scheduled),
  )

  ClioSettingsBottomSheet(
    title = stringResource(StringsR.string.settings_item_dark_mode),
    onDismiss = onDismiss,
  ) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
      options.forEach { (mode, label) ->
        SheetSelectableRow(
          label = label,
          selected = mode == normalizedCurrent,
          onClick = { onSelect(mode) },
        )
      }
    }
  }
}

@Composable
internal fun AppLanguageSheet(
  selected: AppLanguageOption,
  onSelect: (AppLanguageOption) -> Unit,
  onDismiss: () -> Unit,
) {
  val options = listOf(
    AppLanguageOption.FollowSystem to stringResource(StringsR.string.settings_language_follow_system),
    AppLanguageOption.SimplifiedChinese to stringResource(StringsR.string.settings_language_zh_cn),
    AppLanguageOption.English to stringResource(StringsR.string.settings_language_en),
  )

  ClioSettingsBottomSheet(
    title = stringResource(StringsR.string.settings_item_app_language),
    onDismiss = onDismiss,
  ) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
      options.forEach { (option, label) ->
        SheetSelectableRow(
          label = label,
          selected = option == selected,
          onClick = { onSelect(option) },
        )
      }
    }
  }
}

@Composable
internal fun DarkScheduleDialog(
  schedule: DarkSchedule,
  onScheduleChange: (DarkSchedule) -> Unit,
  onDismiss: () -> Unit,
) {
  var editingStart by remember { mutableStateOf(false) }
  var editingEnd by remember { mutableStateOf(false) }

  if (editingStart) {
    TimePickerDialog(
      initialHour = schedule.startHour,
      initialMinute = schedule.startMinute,
      onConfirm = { state ->
        onScheduleChange(
          DarkSchedule.of(
            start = LocalTime.of(state.hour, state.minute),
            end = schedule.endTime(),
          ),
        )
        editingStart = false
      },
      onDismiss = { editingStart = false },
    )
  }

  if (editingEnd) {
    TimePickerDialog(
      initialHour = schedule.endHour,
      initialMinute = schedule.endMinute,
      onConfirm = { state ->
        onScheduleChange(
          DarkSchedule.of(
            start = schedule.startTime(),
            end = LocalTime.of(state.hour, state.minute),
          ),
        )
        editingEnd = false
      },
      onDismiss = { editingEnd = false },
    )
  }

  ClioSettingsBottomSheet(
    title = stringResource(StringsR.string.settings_item_dark_schedule),
    onDismiss = onDismiss,
  ) {
    ScheduleTimeRow(
      label = stringResource(StringsR.string.settings_dark_schedule_start),
      timeText = String.format(Locale.ROOT, "%02d:%02d", schedule.startHour, schedule.startMinute),
      onClick = { editingStart = true },
    )
    ScheduleTimeRow(
      label = stringResource(StringsR.string.settings_dark_schedule_end),
      timeText = String.format(Locale.ROOT, "%02d:%02d", schedule.endHour, schedule.endMinute),
      onClick = { editingEnd = true },
    )
  }
}

@Composable
private fun ScheduleTimeRow(
  label: String,
  timeText: String,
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
        .padding(horizontal = 18.dp, vertical = 15.dp),
      horizontalArrangement = Arrangement.SpaceBetween,
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Text(text = label, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium)
      Text(
        text = timeText,
        style = MaterialTheme.typography.titleMedium,
        fontWeight = FontWeight.SemiBold,
        color = MaterialTheme.colorScheme.primary,
      )
    }
  }
}

@Composable
internal fun LightSurfaceThemeSheet(
  selected: LightSurfaceTheme,
  onSelect: (LightSurfaceTheme) -> Unit,
  onDismiss: () -> Unit,
) {
  val items = LightSurfaceTheme.entries.map { theme ->
    Triple(theme, theme.label(), theme.swatchColor())
  }
  SkinSelectionSheet(
    title = stringResource(StringsR.string.settings_item_light_surface),
    items = items,
    selected = selected,
    onSelect = onSelect,
    onDismiss = onDismiss,
  )
}

@Composable
internal fun DarkSurfaceThemeSheet(
  selected: DarkSurfaceTheme,
  onSelect: (DarkSurfaceTheme) -> Unit,
  onDismiss: () -> Unit,
) {
  val items = DarkSurfaceTheme.entries.map { theme ->
    Triple(theme, theme.label(), theme.swatchColor())
  }
  SkinSelectionSheet(
    title = stringResource(StringsR.string.settings_item_dark_surface),
    items = items,
    selected = selected,
    onSelect = onSelect,
    onDismiss = onDismiss,
  )
}

@Composable
internal fun DayPlaybackSkinDialog(
  selected: DayPlaybackSkin,
  onSelect: (DayPlaybackSkin) -> Unit,
  onDismiss: () -> Unit,
) {
  val items = listOf(
    Triple(DayPlaybackSkin.WarmPaper, stringResource(StringsR.string.settings_day_skin_warm_paper), Color(0xFFF6F2EA)),
    Triple(DayPlaybackSkin.LightMist, stringResource(StringsR.string.settings_day_skin_light_mist), Color(0xFFEBE4D8)),
  )
  SkinSelectionSheet(
    title = stringResource(StringsR.string.settings_item_day_skin),
    items = items,
    selected = selected,
    onSelect = onSelect,
    onDismiss = onDismiss,
  )
}

@Composable
internal fun NightPlaybackSkinDialog(
  selected: NightPlaybackSkin,
  onSelect: (NightPlaybackSkin) -> Unit,
  onDismiss: () -> Unit,
) {
  val items = listOf(
    Triple(NightPlaybackSkin.DeepFogBlue, stringResource(StringsR.string.settings_night_skin_deep_fog_blue), Color(0xFF0E131A)),
    Triple(NightPlaybackSkin.CoverMist, stringResource(StringsR.string.settings_night_skin_cover_mist), Color(0xFF1F2837)),
    Triple(NightPlaybackSkin.WarmCharcoal, stringResource(StringsR.string.settings_night_skin_warm_charcoal), Color(0xFF1B1917)),
    Triple(NightPlaybackSkin.PineMistGreen, stringResource(StringsR.string.settings_night_skin_pine_mist_green), Color(0xFF131D1A)),
  )
  SkinSelectionSheet(
    title = stringResource(StringsR.string.settings_item_night_skin),
    items = items,
    selected = selected,
    onSelect = onSelect,
    onDismiss = onDismiss,
  )
}

@Composable
internal fun AccentPaletteDialog(
  selected: AccentPalette,
  onSelect: (AccentPalette) -> Unit,
  onDismiss: () -> Unit,
) {
  val isDark = LocalIsDarkTheme.current
  val items = AccentPalette.entries.map { palette ->
    Triple(palette, palette.label(), palette.accentColor(isDark))
  }
  SkinSelectionSheet(
    title = stringResource(StringsR.string.settings_item_accent_palette),
    items = items,
    selected = selected,
    onSelect = onSelect,
    onDismiss = onDismiss,
  )
}

@Composable
private fun <T> SkinSelectionSheet(
  title: String,
  items: List<Triple<T, String, Color>>,
  selected: T,
  onSelect: (T) -> Unit,
  onDismiss: () -> Unit,
) {
  ClioSettingsBottomSheet(
    title = title,
    onDismiss = onDismiss,
  ) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
      items.forEach { (item, label, swatchColor) ->
        SheetSelectableRow(
          label = label,
          selected = item == selected,
          swatchColor = swatchColor,
          onClick = { onSelect(item) },
        )
      }
    }
  }
}

@Composable
private fun SheetSelectableRow(
  label: String,
  selected: Boolean,
  swatchColor: Color? = null,
  onClick: () -> Unit,
) {
  val containerColor = if (selected) {
    MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.72f)
  } else {
    MaterialTheme.colorScheme.surfaceContainerHigh
  }
  Surface(
    onClick = onClick,
    shape = RoundedCornerShape(16.dp),
    color = containerColor,
    modifier = Modifier.fillMaxWidth(),
  ) {
    Row(
      modifier = Modifier
        .fillMaxWidth()
        .padding(horizontal = 16.dp, vertical = 14.dp),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      if (swatchColor != null) {
        Box(
          modifier = Modifier
            .size(22.dp)
            .clip(CircleShape)
            .background(swatchColor)
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, CircleShape),
        )
        Spacer(Modifier.width(12.dp))
      }
      Text(
        text = label,
        style = MaterialTheme.typography.bodyLarge,
        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
        color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
        modifier = Modifier.weight(1f),
      )
      if (selected) {
        Icon(
          imageVector = ClioIcons.Check,
          contentDescription = null,
          tint = MaterialTheme.colorScheme.primary,
          modifier = Modifier.size(19.dp),
        )
      }
    }
  }
}

@Composable
internal fun CombinedSeekAmountsDialog(
  rewindSeconds: Int,
  fastForwardSeconds: Int,
  onConfirm: (rewind: Int, fastForward: Int) -> Unit,
  onDismiss: () -> Unit,
) {
  var rewind by remember(rewindSeconds) { mutableIntStateOf(rewindSeconds.coerceIn(5, 60)) }
  var fastForward by remember(fastForwardSeconds) { mutableIntStateOf(fastForwardSeconds.coerceIn(5, 60)) }

  ClioSettingsBottomSheet(
    title = stringResource(StringsR.string.settings_item_seek_amounts),
    onDismiss = onDismiss,
  ) {
    Surface(
      shape = RoundedCornerShape(16.dp),
      color = MaterialTheme.colorScheme.surfaceContainerHigh,
      modifier = Modifier.fillMaxWidth(),
    ) {
      Column(
        modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
      ) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
        ) {
          Text(stringResource(StringsR.string.settings_seek_rewind_label), fontWeight = FontWeight.Medium)
          Text(
            text = pluralStringResource(StringsR.plurals.duration_seconds, rewind, rewind),
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.primary,
          )
        }
        Slider(
          value = rewind.toFloat(),
          onValueChange = { rewind = (it / 5f).roundToInt() * 5 },
          valueRange = 5f..60f,
          steps = 10,
        )
      }
    }

    Surface(
      shape = RoundedCornerShape(16.dp),
      color = MaterialTheme.colorScheme.surfaceContainerHigh,
      modifier = Modifier.fillMaxWidth(),
    ) {
      Column(
        modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
      ) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
        ) {
          Text(stringResource(StringsR.string.settings_seek_fast_forward_label), fontWeight = FontWeight.Medium)
          Text(
            text = pluralStringResource(StringsR.plurals.duration_seconds, fastForward, fastForward),
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.primary,
          )
        }
        Slider(
          value = fastForward.toFloat(),
          onValueChange = { fastForward = (it / 5f).roundToInt() * 5 },
          valueRange = 5f..60f,
          steps = 10,
        )
      }
    }

    Surface(
      onClick = {
        onConfirm(rewind, fastForward)
        onDismiss()
      },
      modifier = Modifier
        .fillMaxWidth()
        .height(46.dp),
      shape = RoundedCornerShape(14.dp),
      color = MaterialTheme.colorScheme.primaryContainer,
      contentColor = MaterialTheme.colorScheme.primary,
    ) {
      Box(contentAlignment = Alignment.Center) {
        Text(
          text = stringResource(StringsR.string.common_dialog_confirm),
          style = MaterialTheme.typography.labelLarge,
          fontWeight = FontWeight.SemiBold,
        )
      }
    }
  }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun GlobalSpeedDialog(
  currentSpeed: Float,
  onSpeedChange: (Float) -> Unit,
  onDismiss: () -> Unit,
) {
  var speed by remember(currentSpeed) { mutableFloatStateOf(currentSpeed.coerceIn(0.5f, 3.0f)) }
  val presets = listOf(0.8f, 1.0f, 1.25f, 1.5f, 1.75f, 2.0f)

  ClioSettingsBottomSheet(
    title = stringResource(StringsR.string.settings_item_global_speed),
    onDismiss = onDismiss,
    trailingHeader = {
      Text(
        text = formatSpeedLabel(speed),
        style = MaterialTheme.typography.titleLarge,
        fontWeight = FontWeight.Bold,
        color = MaterialTheme.colorScheme.primary,
      )
    },
  ) {
    FlowRow(
      horizontalArrangement = Arrangement.spacedBy(8.dp),
      verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
      presets.forEach { preset ->
        val selected = kotlin.math.abs(speed - preset) < 0.02f
        FilterChip(
          selected = selected,
          onClick = {
            speed = preset
            onSpeedChange(preset)
          },
          label = { Text(formatSpeedLabel(preset)) },
        )
      }
    }
    Slider(
      value = speed,
      onValueChange = { raw ->
        val snapped = ((raw * 20f).roundToInt() / 20f).coerceIn(0.5f, 3.0f)
        speed = snapped
        onSpeedChange(snapped)
      },
      valueRange = 0.5f..3.0f,
      steps = 49,
    )
  }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun AudioTuningDialog(
  state: SettingsViewState.AudioTuningViewState,
  onSkipSilenceChange: (Boolean) -> Unit,
  onGainChange: (Float) -> Unit,
  onEqualizerBandChange: (Int, Int) -> Unit,
  onEqualizerPresetSelected: (EqualizerSetting) -> Unit,
  onEqualizerReset: () -> Unit,
  onDismiss: () -> Unit,
) {
  val presets = listOf(
    EqualizerSetting.Flat to stringResource(StringsR.string.playback_equalizer_preset_flat),
    EqualizerSetting.VocalClarity to stringResource(StringsR.string.playback_equalizer_preset_vocal_clarity),
    EqualizerSetting.TrebleBoost to stringResource(StringsR.string.playback_equalizer_preset_treble_boost),
    EqualizerSetting.BassCut to stringResource(StringsR.string.playback_equalizer_preset_bass_cut),
    EqualizerSetting.DeEsser to stringResource(StringsR.string.playback_equalizer_preset_de_esser),
  )
  val bandLabels = listOf("60Hz", "230Hz", "910Hz", "3.6kHz", "14kHz")

  ClioSettingsBottomSheet(
    title = stringResource(StringsR.string.settings_item_audio_tuning),
    onDismiss = onDismiss,
    trailingHeader = {
      TextButton(onClick = onEqualizerReset) {
        Text(stringResource(StringsR.string.playback_equalizer_reset))
      }
    },
  ) {
    Column(
      modifier = Modifier.verticalScroll(rememberScrollState()),
      verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        modifier = Modifier.fillMaxWidth(),
      ) {
        Row(
          modifier = Modifier
            .fillMaxWidth()
            .clickable { onSkipSilenceChange(!state.skipSilence) }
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
            checked = state.skipSilence,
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
              text = String.format(Locale.ROOT, "+%.1f dB", state.gainDb),
              style = MaterialTheme.typography.bodyMedium,
              fontWeight = FontWeight.SemiBold,
              color = MaterialTheme.colorScheme.primary,
            )
          }
          Slider(
            value = state.gainDb.coerceIn(0f, 20f),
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
            selected = state.equalizerBands == preset.bands,
            onClick = { onEqualizerPresetSelected(preset) },
            label = { Text(label) },
          )
        }
      }

      state.equalizerBands.forEachIndexed { index, bandDb ->
        val freq = bandLabels.getOrElse(index) { "" }
        Row(
          modifier = Modifier.fillMaxWidth(),
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Text(
            text = freq,
            style = MaterialTheme.typography.labelMedium,
            modifier = Modifier.width(48.dp),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
          Slider(
            value = bandDb.toFloat(),
            onValueChange = { onEqualizerBandChange(index, it.roundToInt()) },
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
    }
  }
}

@Composable
internal fun LocalBackupDialog(
  isBusy: Boolean,
  onExportClick: () -> Unit,
  onImportClick: () -> Unit,
  onDismiss: () -> Unit,
) {
  ClioSettingsBottomSheet(
    title = stringResource(StringsR.string.settings_backup_local_dialog_title),
    onDismiss = { if (!isBusy) onDismiss() },
  ) {
    if (isBusy) {
      Box(
        modifier = Modifier
          .fillMaxWidth()
          .padding(vertical = 18.dp),
        contentAlignment = Alignment.Center,
      ) {
        CircularProgressIndicator(modifier = Modifier.size(28.dp), strokeWidth = 2.5.dp)
      }
    } else {
      Surface(
        onClick = onExportClick,
        modifier = Modifier
          .fillMaxWidth()
          .height(50.dp),
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.primaryContainer,
        contentColor = MaterialTheme.colorScheme.primary,
      ) {
        Box(contentAlignment = Alignment.Center) {
          Text(
            text = stringResource(StringsR.string.settings_backup_action_export),
            style = MaterialTheme.typography.bodyLarge,
            fontWeight = FontWeight.SemiBold,
          )
        }
      }
      Surface(
        onClick = onImportClick,
        modifier = Modifier
          .fillMaxWidth()
          .height(50.dp),
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        contentColor = MaterialTheme.colorScheme.onSurface,
      ) {
        Box(contentAlignment = Alignment.Center) {
          Text(
            text = stringResource(StringsR.string.settings_backup_action_import),
            style = MaterialTheme.typography.bodyLarge,
            fontWeight = FontWeight.Medium,
          )
        }
      }
    }
  }
}

@Composable
internal fun ConfirmBackupRestoreDialog(
  state: SettingsViewState.PendingBackupRestoreViewState,
  isBusy: Boolean,
  onSelectMode: (BackupRestoreMode) -> Unit,
  onConfirm: () -> Unit,
  onDismiss: () -> Unit,
) {
  AlertDialog(
    onDismissRequest = { if (!isBusy) onDismiss() },
    title = { Text(stringResource(StringsR.string.settings_backup_restore_title)) },
    text = {
      Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Surface(
          modifier = Modifier.fillMaxWidth(),
          shape = RoundedCornerShape(12.dp),
          color = MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = 0.55f),
        ) {
          Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
          ) {
            Text(
              text = stringResource(StringsR.string.settings_backup_restore_exported_at, state.exportedAtFormatted),
              style = MaterialTheme.typography.labelMedium,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
              text = stringResource(
                StringsR.string.settings_backup_restore_summary,
                state.booksCount,
                state.bookmarksCount,
                state.totalListeningFormatted,
              ),
              style = MaterialTheme.typography.bodyMedium,
              fontWeight = FontWeight.Medium,
              color = MaterialTheme.colorScheme.onSurface,
            )
          }
        }

        val options = listOf(
          Triple(
            BackupRestoreMode.MERGE,
            stringResource(StringsR.string.settings_backup_restore_mode_merge),
            stringResource(StringsR.string.settings_backup_restore_mode_merge_desc),
          ),
          Triple(
            BackupRestoreMode.OVERWRITE,
            stringResource(StringsR.string.settings_backup_restore_mode_overwrite),
            stringResource(StringsR.string.settings_backup_restore_mode_overwrite_desc),
          ),
        )
        options.forEach { (mode, title, desc) ->
          Row(
            modifier = Modifier
              .fillMaxWidth()
              .clip(RoundedCornerShape(12.dp))
              .clickable(enabled = !isBusy) { onSelectMode(mode) }
              .padding(horizontal = 4.dp, vertical = 6.dp),
            verticalAlignment = Alignment.Top,
          ) {
            RadioButton(
              selected = state.selectedMode == mode,
              onClick = null,
            )
            Spacer(Modifier.width(10.dp))
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
              Text(
                text = title,
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.Medium,
                color = MaterialTheme.colorScheme.onSurface,
              )
              Text(
                text = desc,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
          }
        }
      }
    },
    confirmButton = {
      TextButton(
        onClick = onConfirm,
        enabled = !isBusy,
      ) {
        if (isBusy) {
          CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
        } else {
          Text(stringResource(StringsR.string.settings_backup_restore_confirm_button))
        }
      }
    },
    dismissButton = {
      TextButton(
        onClick = onDismiss,
        enabled = !isBusy,
      ) {
        Text(stringResource(StringsR.string.common_dialog_cancel))
      }
    },
  )
}

@Composable
internal fun ConfirmClearStatisticsDialog(
  onConfirm: () -> Unit,
  onDismiss: () -> Unit,
) {
  AlertDialog(
    onDismissRequest = onDismiss,
    title = { Text(stringResource(StringsR.string.statistics_clear_all)) },
    text = { Text(stringResource(StringsR.string.statistics_clear_confirm)) },
    confirmButton = {
      TextButton(onClick = onConfirm) {
        Text(
          text = stringResource(StringsR.string.common_dialog_confirm),
          color = MaterialTheme.colorScheme.error,
        )
      }
    },
    dismissButton = {
      TextButton(onClick = onDismiss) {
        Text(stringResource(StringsR.string.common_dialog_cancel))
      }
    },
  )
}

@Composable
internal fun SimpleInfoDialog(
  title: String,
  message: String,
  onDismiss: () -> Unit,
) {
  ClioSettingsBottomSheet(
    title = title,
    onDismiss = onDismiss,
  ) {
    Text(
      text = message,
      style = MaterialTheme.typography.bodyMedium,
      color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
  }
}

@Composable
internal fun AutoBackupSheet(
  cloudSync: SettingsViewState.CloudSyncSummaryViewState,
  state: SettingsViewState.AutoBackupViewState,
  onEnabledChange: (Boolean) -> Unit,
  onFrequencySelect: (AutoBackupFrequency) -> Unit,
  onWifiOnlyChange: (Boolean) -> Unit,
  onRetryNow: () -> Unit,
  onGoConfigureCloud: () -> Unit,
  onDismiss: () -> Unit,
) {
  ClioSettingsBottomSheet(
    title = stringResource(StringsR.string.auto_backup_sheet_title),
    onDismiss = onDismiss,
  ) {
    if (!cloudSync.isReady) {
      Text(
        text = stringResource(StringsR.string.auto_backup_unconfigured_hint),
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )
      Surface(
        onClick = onGoConfigureCloud,
        modifier = Modifier
          .fillMaxWidth()
          .height(48.dp),
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.primary,
        contentColor = MaterialTheme.colorScheme.onPrimary,
      ) {
        Box(contentAlignment = Alignment.Center) {
          Text(
            text = stringResource(StringsR.string.auto_backup_go_configure),
            style = MaterialTheme.typography.bodyLarge,
            fontWeight = FontWeight.SemiBold,
          )
        }
      }
      return@ClioSettingsBottomSheet
    }

    val channelName = when (cloudSync.activeChannel) {
      CloudSyncChannel.WEBDAV -> stringResource(StringsR.string.cloud_sync_channel_webdav)
      CloudSyncChannel.POCKETBASE -> stringResource(StringsR.string.cloud_sync_channel_pocketbase)
      CloudSyncChannel.NONE -> ""
    }

    Surface(
      shape = RoundedCornerShape(16.dp),
      color = MaterialTheme.colorScheme.surfaceContainerHigh,
      modifier = Modifier.fillMaxWidth(),
    ) {
      Row(
        modifier = Modifier
          .fillMaxWidth()
          .clickable { onEnabledChange(!state.enabled) }
          .padding(horizontal = 16.dp, vertical = 12.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
          Text(
            text = stringResource(StringsR.string.auto_backup_toggle_title),
            style = MaterialTheme.typography.bodyLarge,
            fontWeight = FontWeight.SemiBold,
          )
          Text(
            text = stringResource(StringsR.string.auto_backup_channel_subtitle, channelName),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
        Switch(
          checked = state.enabled,
          onCheckedChange = onEnabledChange,
        )
      }
    }

    Text(
      text = stringResource(StringsR.string.auto_backup_frequency_title),
      style = MaterialTheme.typography.labelLarge,
      fontWeight = FontWeight.SemiBold,
      color = MaterialTheme.colorScheme.onSurfaceVariant,
      modifier = Modifier.padding(top = 2.dp),
    )

    val freqOptions = listOf(
      Triple(
        AutoBackupFrequency.AFTER_LISTENING,
        stringResource(StringsR.string.auto_backup_status_after_listening),
        stringResource(StringsR.string.auto_backup_freq_after_listening_desc),
      ),
      Triple(
        AutoBackupFrequency.EVERY_6_HOURS,
        stringResource(StringsR.string.auto_backup_status_every_6h),
        stringResource(StringsR.string.auto_backup_freq_every_6h_desc),
      ),
      Triple(
        AutoBackupFrequency.DAILY,
        stringResource(StringsR.string.auto_backup_status_daily),
        stringResource(StringsR.string.auto_backup_freq_daily_desc),
      ),
    )

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
      freqOptions.forEach { (freq, title, desc) ->
        val selected = state.frequency == freq
        Surface(
          onClick = { onFrequencySelect(freq) },
          shape = RoundedCornerShape(16.dp),
          color = if (selected) {
            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.72f)
          } else {
            MaterialTheme.colorScheme.surfaceContainerHigh
          },
          modifier = Modifier.fillMaxWidth(),
        ) {
          Row(
            modifier = Modifier
              .fillMaxWidth()
              .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Column(
              modifier = Modifier.weight(1f),
              verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
              Text(
                text = title,
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
              )
              Text(
                text = desc,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
            if (selected) {
              Icon(
                imageVector = ClioIcons.Check,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(19.dp),
              )
            }
          }
        }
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
          .clickable { onWifiOnlyChange(!state.wifiOnly) }
          .padding(horizontal = 16.dp, vertical = 10.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Text(
          text = stringResource(StringsR.string.auto_backup_wifi_only),
          style = MaterialTheme.typography.bodyLarge,
          fontWeight = FontWeight.Medium,
        )
        Switch(
          checked = state.wifiOnly,
          onCheckedChange = onWifiOnlyChange,
        )
      }
    }

    Row(
      modifier = Modifier
        .fillMaxWidth()
        .padding(horizontal = 4.dp),
      horizontalArrangement = Arrangement.SpaceBetween,
      verticalAlignment = Alignment.CenterVertically,
    ) {
      val statusText = when {
        !state.lastError.isNullOrBlank() -> state.lastError
        state.lastSuccessFormatted.isNotBlank() -> stringResource(
          StringsR.string.auto_backup_last_success,
          state.lastSuccessFormatted,
        )
        else -> stringResource(StringsR.string.auto_backup_last_never)
      }
      Text(
        text = statusText,
        style = MaterialTheme.typography.bodySmall,
        color = if (!state.lastError.isNullOrBlank()) {
          MaterialTheme.colorScheme.error
        } else {
          MaterialTheme.colorScheme.onSurfaceVariant
        },
        modifier = Modifier.weight(1f),
      )
      if (!state.lastError.isNullOrBlank()) {
        TextButton(
          onClick = onRetryNow,
          enabled = !state.retrying,
        ) {
          if (state.retrying) {
            CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
          } else {
            Text(stringResource(StringsR.string.auto_backup_retry))
          }
        }
      } else if (state.lastSuccessFormatted.isNotBlank()) {
        Text(
          text = stringResource(StringsR.string.auto_backup_last_status_ok),
          style = MaterialTheme.typography.labelMedium,
          fontWeight = FontWeight.SemiBold,
          color = MaterialTheme.colorScheme.primary,
        )
      }
    }
  }
}

@Composable
internal fun ThemeMode.minimalLabel(): String = when (this) {
  ThemeMode.FollowSystem, ThemeMode.Dynamic -> stringResource(StringsR.string.settings_dark_mode_follow_system)
  ThemeMode.Light -> stringResource(StringsR.string.settings_dark_mode_light)
  ThemeMode.Scheduled -> stringResource(StringsR.string.settings_dark_mode_scheduled)
  else -> stringResource(StringsR.string.settings_dark_mode_dark)
}

@Composable
internal fun LightSurfaceTheme.label(): String = when (this) {
  LightSurfaceTheme.WarmPaper -> stringResource(StringsR.string.settings_light_surface_warm_paper)
  LightSurfaceTheme.PorcelainGray -> stringResource(StringsR.string.settings_light_surface_porcelain_gray)
  LightSurfaceTheme.SageMist -> stringResource(StringsR.string.settings_light_surface_sage_mist)
}

internal fun LightSurfaceTheme.swatchColor(): Color = surfacePalette().background

@Composable
internal fun DarkSurfaceTheme.label(): String = when (this) {
  DarkSurfaceTheme.DeepFogBlue -> stringResource(StringsR.string.settings_dark_surface_deep_fog_blue)
  DarkSurfaceTheme.WarmCharcoal -> stringResource(StringsR.string.settings_dark_surface_warm_charcoal)
  DarkSurfaceTheme.PineMistGreen -> stringResource(StringsR.string.settings_dark_surface_pine_mist_green)
  DarkSurfaceTheme.SoftGraphite -> stringResource(StringsR.string.settings_dark_surface_soft_graphite)
}

internal fun DarkSurfaceTheme.swatchColor(): Color = surfacePalette().background

@Composable
internal fun DayPlaybackSkin.label(): String = when (this) {
  DayPlaybackSkin.WarmPaper -> stringResource(StringsR.string.settings_day_skin_warm_paper)
  DayPlaybackSkin.LightMist -> stringResource(StringsR.string.settings_day_skin_light_mist)
}

@Composable
internal fun NightPlaybackSkin.label(): String = when (this) {
  NightPlaybackSkin.DeepFogBlue -> stringResource(StringsR.string.settings_night_skin_deep_fog_blue)
  NightPlaybackSkin.CoverMist -> stringResource(StringsR.string.settings_night_skin_cover_mist)
  NightPlaybackSkin.WarmCharcoal -> stringResource(StringsR.string.settings_night_skin_warm_charcoal)
  NightPlaybackSkin.PineMistGreen -> stringResource(StringsR.string.settings_night_skin_pine_mist_green)
}

@Composable
internal fun AccentPalette.label(): String = when (this) {
  AccentPalette.InkBlue -> stringResource(StringsR.string.settings_accent_ink_blue)
  AccentPalette.WarmTea -> stringResource(StringsR.string.settings_accent_warm_tea)
  AccentPalette.PineGreen -> stringResource(StringsR.string.settings_accent_pine_green)
  AccentPalette.TwilightPlum -> stringResource(StringsR.string.settings_accent_twilight_plum)
  AccentPalette.Terracotta -> stringResource(StringsR.string.settings_accent_terracotta)
}

internal fun formatSpeedLabel(speed: Float): String {
  val rounded = (speed * 100f).roundToInt() / 100f
  return when {
    kotlin.math.abs(rounded * 10f - (rounded * 10f).roundToInt()) < 0.01f ->
      String.format(Locale.ROOT, "%.1f×", rounded)
    else ->
      String.format(Locale.ROOT, "%.2f×", rounded)
  }
}
