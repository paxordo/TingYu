package de.clio.features.settings.views

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsBottomHeight
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.retain.retain
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.navigation3.runtime.NavEntry
import de.clio.core.common.AppLanguageOption
import de.clio.core.common.rootGraphAs
import de.clio.core.data.backup.AutoBackupFrequency
import de.clio.core.data.backup.CloudSyncChannel
import de.clio.core.ui.ClioTheme
import de.clio.core.ui.LocalIsDarkTheme
import de.clio.core.ui.accentColor
import de.clio.core.ui.icons.ClioIcons
import de.clio.core.ui.R as UiR
import de.clio.features.settings.SettingsListener
import de.clio.features.settings.SettingsViewEffect
import de.clio.features.settings.SettingsViewModel
import de.clio.features.settings.SettingsViewState
import de.clio.navigation.Destination
import de.clio.navigation.NavEntryProvider
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.ContributesTo
import dev.zacsweers.metro.IntoSet
import dev.zacsweers.metro.Provides
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import de.clio.core.strings.R as StringsR

@Composable
@Preview
private fun SettingsPreview() {
  ClioTheme {
    Settings(
      SettingsViewState.preview(),
      SettingsListener.noop(),
    )
  }
}

@Composable
private fun Settings(
  viewState: SettingsViewState,
  listener: SettingsListener,
  showBackButton: Boolean = true,
  snackbarHostState: SnackbarHostState = remember { SnackbarHostState() },
) {
  val scrollBehavior = TopAppBarDefaults.pinnedScrollBehavior()
  val isDark = LocalIsDarkTheme.current

  Scaffold(
    modifier = Modifier
      .fillMaxSize()
      .nestedScroll(scrollBehavior.nestedScrollConnection),
    containerColor = MaterialTheme.colorScheme.background,
    snackbarHost = {
      SnackbarHost(hostState = snackbarHostState)
    },
    topBar = {
      TopAppBar(
        scrollBehavior = scrollBehavior,
        colors = TopAppBarDefaults.topAppBarColors(
          containerColor = MaterialTheme.colorScheme.background,
          scrolledContainerColor = MaterialTheme.colorScheme.background,
        ),
        title = {
          Text(
            text = stringResource(StringsR.string.settings_title),
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.Bold,
          )
        },
        navigationIcon = {
          if (showBackButton) {
            IconButton(onClick = listener::close) {
              Icon(
                imageVector = ClioIcons.ArrowBack,
                contentDescription = stringResource(StringsR.string.common_action_close),
              )
            }
          }
        },
      )
    },
    bottomBar = {
      if (showBackButton) {
        Spacer(
          Modifier
            .fillMaxWidth()
            .windowInsetsBottomHeight(WindowInsets.navigationBars)
            .background(MaterialTheme.colorScheme.background),
        )
      }
    },
    contentWindowInsets = if (showBackButton) WindowInsets.navigationBars else WindowInsets(0, 0, 0, 0),
  ) { contentPadding ->
    LazyColumn(
      modifier = Modifier.fillMaxSize(),
      contentPadding = PaddingValues(
        start = 16.dp,
        end = 16.dp,
        top = contentPadding.calculateTopPadding() + 8.dp,
        bottom = contentPadding.calculateBottomPadding() + 28.dp,
      ),
      verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
      // 1. 外观设置
      item(key = "group_appearance") {
        CollapsibleSettingsGroupCard(
          title = stringResource(StringsR.string.settings_group_appearance),
        ) {
          MinimalSettingRow(
            title = stringResource(StringsR.string.settings_item_dark_mode),
            value = viewState.themeMode.minimalLabel(),
            onClick = listener::onThemeModeRowClick,
          )
          MinimalRowDivider()
          MinimalSettingRow(
            title = stringResource(StringsR.string.settings_item_dark_schedule),
            value = viewState.darkSchedule.formattedRange(),
            onClick = listener::onDarkScheduleRowClick,
          )
          MinimalRowDivider()
          MinimalSettingRow(
            title = stringResource(StringsR.string.settings_item_light_surface),
            value = viewState.lightSurfaceTheme.label(),
            valueLeadingDot = viewState.lightSurfaceTheme.swatchColor(),
            onClick = listener::onLightSurfaceThemeRowClick,
          )
          MinimalRowDivider()
          MinimalSettingRow(
            title = stringResource(StringsR.string.settings_item_dark_surface),
            value = viewState.darkSurfaceTheme.label(),
            valueLeadingDot = viewState.darkSurfaceTheme.swatchColor(),
            onClick = listener::onDarkSurfaceThemeRowClick,
          )
          MinimalRowDivider()
          MinimalSettingRow(
            title = stringResource(StringsR.string.settings_item_accent_palette),
            value = viewState.accentPalette.label(),
            valueLeadingDot = viewState.accentPalette.accentColor(isDark),
            onClick = listener::onAccentPaletteRowClick,
          )
          MinimalRowDivider()
          MinimalSwitchRow(
            title = stringResource(StringsR.string.settings_item_cover_mist),
            checked = viewState.playbackCoverMist,
            onToggle = listener::togglePlaybackCoverMist,
          )
          MinimalRowDivider()
          MinimalSwitchRow(
            title = stringResource(StringsR.string.settings_item_show_author),
            checked = viewState.showAuthor,
            onToggle = listener::toggleShowAuthor,
          )
          MinimalRowDivider()
          MinimalSettingRow(
            title = stringResource(StringsR.string.settings_item_app_language),
            value = when (viewState.appLanguage) {
              AppLanguageOption.FollowSystem -> stringResource(StringsR.string.settings_language_follow_system)
              AppLanguageOption.SimplifiedChinese -> stringResource(StringsR.string.settings_language_zh_cn)
              AppLanguageOption.English -> stringResource(StringsR.string.settings_language_en)
            },
            onClick = listener::onAppLanguageRowClick,
          )
        }
      }

      // 2. 播放设置
      item(key = "group_playback") {
        CollapsibleSettingsGroupCard(
          title = stringResource(StringsR.string.settings_group_playback),
        ) {
          val rewindLabel = pluralStringResource(
            StringsR.plurals.duration_seconds,
            viewState.rewindTimeInSeconds,
            viewState.rewindTimeInSeconds,
          )
          val ffLabel = pluralStringResource(
            StringsR.plurals.duration_seconds,
            viewState.fastForwardTimeInSeconds,
            viewState.fastForwardTimeInSeconds,
          )
          MinimalSettingRow(
            title = stringResource(StringsR.string.settings_item_seek_amounts),
            value = "$rewindLabel · $ffLabel",
            onClick = listener::onSeekAmountsRowClick,
          )
          MinimalRowDivider()
          MinimalSettingRow(
            title = stringResource(StringsR.string.settings_item_global_speed),
            value = formatSpeedLabel(viewState.globalPlaybackSpeed),
            onClick = listener::onGlobalSpeedRowClick,
          )
          MinimalRowDivider()
          val autoRewindValue = if (viewState.autoRewindInSeconds > 0) {
            pluralStringResource(
              StringsR.plurals.duration_seconds,
              viewState.autoRewindInSeconds,
              viewState.autoRewindInSeconds,
            )
          } else {
            stringResource(StringsR.string.playback_skip_intro_outro_summary_off)
          }
          MinimalSettingRow(
            title = stringResource(StringsR.string.settings_item_auto_rewind),
            value = autoRewindValue,
            onClick = listener::onAutoRewindRowClick,
          )
          MinimalRowDivider()
          MinimalSettingRow(
            title = stringResource(StringsR.string.settings_item_audio_tuning),
            value = if (viewState.audioTuning.isCustomized) {
              stringResource(StringsR.string.playback_equalizer_preset_vocal_clarity).takeIf {
                viewState.audioTuning.equalizerBands == de.clio.core.data.EqualizerSetting.VocalClarity.bands &&
                  !viewState.audioTuning.skipSilence &&
                  viewState.audioTuning.gainDb <= 0.05f
              } ?: stringResource(StringsR.string.settings_appearance_theme_custom)
            } else {
              stringResource(StringsR.string.playback_equalizer_preset_flat)
            },
            onClick = listener::onAudioTuningRowClick,
          )
        }
      }

      // 3. 书库管理
      item(key = "group_library") {
        CollapsibleSettingsGroupCard(
          title = stringResource(StringsR.string.settings_group_library),
        ) {
          MinimalSettingRow(
            title = stringResource(StringsR.string.settings_item_local_folders),
            value = "",
            showChevron = true,
            onClick = listener::openFolderPicker,
          )
          MinimalRowDivider()
          MinimalSettingRow(
            title = stringResource(StringsR.string.settings_item_remote_library),
            value = stringResource(StringsR.string.settings_remote_library_coming_soon),
            onClick = listener::onRemoteLibraryRowClick,
          )
        }
      }

      // 4. 数据备份
      item(key = "group_backup") {
        CollapsibleSettingsGroupCard(
          title = stringResource(StringsR.string.settings_group_backup),
        ) {
          MinimalSettingRow(
            title = stringResource(StringsR.string.settings_item_local_backup),
            value = stringResource(StringsR.string.settings_backup_local_value),
            valueAccent = true,
            onClick = listener::onLocalBackupRowClick,
          )
          MinimalRowDivider()
          val cloudStatusText = when {
            viewState.cloudSync.activeChannel == CloudSyncChannel.WEBDAV && viewState.cloudSync.isReady ->
              stringResource(StringsR.string.cloud_sync_status_webdav_ready)
            viewState.cloudSync.activeChannel == CloudSyncChannel.POCKETBASE && viewState.cloudSync.isReady ->
              stringResource(StringsR.string.cloud_sync_status_pb_ready)
            viewState.cloudSync.pocketBaseConfiguredButLoggedOut ->
              stringResource(StringsR.string.cloud_sync_status_pb_logged_out)
            else ->
              stringResource(StringsR.string.cloud_sync_status_unconfigured)
          }
          MinimalSettingRow(
            title = stringResource(StringsR.string.settings_item_cloud_sync),
            value = cloudStatusText,
            valueAccent = viewState.cloudSync.isReady,
            showChevron = true,
            onClick = listener::onCloudBackupRowClick,
          )
          MinimalRowDivider()
          val autoBackupStatusText = if (!viewState.autoBackup.enabled || !viewState.cloudSync.isReady) {
            stringResource(StringsR.string.auto_backup_status_off)
          } else {
            val freqLabel = when (viewState.autoBackup.frequency) {
              AutoBackupFrequency.AFTER_LISTENING -> stringResource(StringsR.string.auto_backup_status_after_listening)
              AutoBackupFrequency.EVERY_6_HOURS -> stringResource(StringsR.string.auto_backup_status_every_6h)
              AutoBackupFrequency.DAILY -> stringResource(StringsR.string.auto_backup_status_daily)
            }
            if (viewState.autoBackup.wifiOnly) {
              "$freqLabel · ${stringResource(StringsR.string.auto_backup_status_wifi_suffix)}"
            } else {
              freqLabel
            }
          }
          MinimalSettingRow(
            title = stringResource(StringsR.string.settings_item_auto_backup),
            value = autoBackupStatusText,
            onClick = listener::onAutoBackupRowClick,
          )
          MinimalRowDivider()
          MinimalSettingRow(
            title = stringResource(StringsR.string.statistics_clear_all),
            value = "",
            titleColor = MaterialTheme.colorScheme.error,
            onClick = listener::onClearStatisticsRowClick,
          )
        }
      }

      if (viewState.showDeveloperMenu && !viewState.kioskMode) {
        item(key = "developer_menu") {
          DeveloperMenuItem(onClick = listener::openDeveloperMenu)
        }
      }

      item(key = "app_version") {
        Row(
          modifier = Modifier
            .fillMaxWidth()
            .padding(top = 6.dp),
          horizontalArrangement = Arrangement.Center,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          val footerColor = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.65f)
          Text(
            text = "${stringResource(UiR.string.app_name)} v${viewState.appVersion}",
            style = MaterialTheme.typography.bodySmall,
            color = footerColor,
            modifier = Modifier
              .clip(RoundedCornerShape(8.dp))
              .clickable(onClick = listener::onAppVersionClick)
              .padding(horizontal = 8.dp, vertical = 8.dp),
          )
          Text(
            text = "·",
            style = MaterialTheme.typography.bodySmall,
            color = footerColor.copy(alpha = 0.7f),
          )
          Text(
            text = stringResource(StringsR.string.settings_footer_github),
            style = MaterialTheme.typography.bodySmall,
            color = footerColor,
            modifier = Modifier
              .clip(RoundedCornerShape(8.dp))
              .clickable(onClick = listener::onOpenGitHubClick)
              .padding(horizontal = 8.dp, vertical = 8.dp),
          )
        }
      }
    }
    Dialog(viewState, listener)
  }
}

@Composable
private fun CollapsibleSettingsGroupCard(
  title: String,
  initiallyExpanded: Boolean = true,
  content: @Composable ColumnScope.() -> Unit,
) {
  var expanded by rememberSaveable(title) { mutableStateOf(initiallyExpanded) }
  val chevronRotation by animateFloatAsState(
    targetValue = if (expanded) 180f else 0f,
    animationSpec = tween(durationMillis = 200),
    label = "group_chevron_$title",
  )

  Surface(
    modifier = Modifier.fillMaxWidth(),
    shape = RoundedCornerShape(20.dp),
    color = MaterialTheme.colorScheme.surfaceContainerLow,
    border = BorderStroke(
      width = 0.75.dp,
      color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f),
    ),
  ) {
    Column(modifier = Modifier.fillMaxWidth()) {
      Row(
        modifier = Modifier
          .fillMaxWidth()
          .clickable { expanded = !expanded }
          .padding(horizontal = 18.dp, vertical = 14.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Text(
          text = title,
          style = MaterialTheme.typography.titleSmall,
          fontWeight = FontWeight.SemiBold,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Icon(
          imageVector = ClioIcons.ExpandMore,
          contentDescription = null,
          tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.75f),
          modifier = Modifier
            .size(18.dp)
            .rotate(chevronRotation),
        )
      }

      AnimatedVisibility(
        visible = expanded,
        enter = expandVertically(tween(200)) + fadeIn(tween(150)),
        exit = shrinkVertically(tween(200)) + fadeOut(tween(150)),
      ) {
        Column(modifier = Modifier.fillMaxWidth()) {
          HorizontalDivider(
            modifier = Modifier.padding(horizontal = 18.dp),
            thickness = 0.5.dp,
            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f),
          )
          content()
        }
      }
    }
  }
}

@Composable
private fun MinimalSettingRow(
  title: String,
  value: String,
  valueLeadingDot: Color? = null,
  valueAccent: Boolean = false,
  showChevron: Boolean = false,
  titleColor: Color = MaterialTheme.colorScheme.onSurface,
  onClick: () -> Unit,
) {
  Row(
    modifier = Modifier
      .fillMaxWidth()
      .clickable(onClick = onClick)
      .padding(horizontal = 18.dp, vertical = 15.dp),
    horizontalArrangement = Arrangement.SpaceBetween,
    verticalAlignment = Alignment.CenterVertically,
  ) {
    Text(
      text = title,
      modifier = Modifier
        .weight(1f, fill = false)
        .padding(end = 12.dp),
      style = MaterialTheme.typography.bodyLarge,
      fontWeight = FontWeight.Medium,
      color = titleColor,
      maxLines = 1,
      overflow = TextOverflow.Ellipsis,
    )
    Row(
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
      if (valueLeadingDot != null) {
        Box(
          modifier = Modifier
            .size(12.dp)
            .clip(CircleShape)
            .background(valueLeadingDot)
            .border(0.75.dp, MaterialTheme.colorScheme.outlineVariant, CircleShape),
        )
      }
      if (value.isNotEmpty()) {
        Text(
          text = value,
          style = MaterialTheme.typography.bodyMedium,
          color = if (valueAccent) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
          fontWeight = if (valueAccent) FontWeight.Medium else FontWeight.Normal,
          maxLines = 1,
          softWrap = false,
          overflow = TextOverflow.Ellipsis,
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

@Composable
private fun MinimalSwitchRow(
  title: String,
  checked: Boolean,
  onToggle: () -> Unit,
) {
  Row(
    modifier = Modifier
      .fillMaxWidth()
      .clickable(onClick = onToggle)
      .padding(horizontal = 18.dp, vertical = 10.dp),
    horizontalArrangement = Arrangement.SpaceBetween,
    verticalAlignment = Alignment.CenterVertically,
  ) {
    Text(
      text = title,
      style = MaterialTheme.typography.bodyLarge,
      fontWeight = FontWeight.Medium,
      color = MaterialTheme.colorScheme.onSurface,
    )
    Switch(
      checked = checked,
      onCheckedChange = { onToggle() },
    )
  }
}

@Composable
private fun MinimalRowDivider() {
  HorizontalDivider(
    modifier = Modifier.padding(horizontal = 18.dp),
    thickness = 0.5.dp,
    color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f),
  )
}

@ContributesTo(AppScope::class)
interface SettingsGraph {
  val settingsViewModel: SettingsViewModel
}

@ContributesTo(AppScope::class)
interface SettingsProvider {

  @Provides
  @IntoSet
  fun settingsNavEntryProvider(): NavEntryProvider<*> = NavEntryProvider<Destination.Settings> { key ->
    NavEntry(key) {
      Settings()
    }
  }
}

@Composable
fun Settings(showBackButton: Boolean = true) {
  val viewModel = retain<SettingsViewModel> { rootGraphAs<SettingsGraph>().settingsViewModel }
  val snackbarHostState = remember { SnackbarHostState() }
  val context = LocalContext.current
  val viewState = viewModel.viewState()
  val currentDeveloperMenuUnlockedMessage = rememberUpdatedState(
    stringResource(StringsR.string.settings_developer_menu_unlocked),
  )
  LaunchedEffect(viewModel) {
    viewModel.viewEffects.collect { viewEffect ->
      when (viewEffect) {
        SettingsViewEffect.DeveloperMenuUnlocked -> {
          snackbarHostState.showSnackbar(currentDeveloperMenuUnlockedMessage.value)
        }
        is SettingsViewEffect.BackupExported -> {
          snackbarHostState.showSnackbar(
            context.getString(
              StringsR.string.settings_backup_export_success,
              viewEffect.booksCount,
              viewEffect.bookmarksCount,
            ),
          )
        }
        is SettingsViewEffect.BackupExportFailed -> {
          snackbarHostState.showSnackbar(
            context.getString(StringsR.string.settings_backup_export_error, viewEffect.reason),
          )
        }
        SettingsViewEffect.BackupImportInvalid -> {
          snackbarHostState.showSnackbar(
            context.getString(StringsR.string.settings_backup_import_invalid),
          )
        }
        is SettingsViewEffect.BackupImportFailed -> {
          snackbarHostState.showSnackbar(
            context.getString(StringsR.string.settings_backup_import_error, viewEffect.reason),
          )
        }
        is SettingsViewEffect.BackupRestored -> {
          val msg = if (viewEffect.unmatchedBooks > 0) {
            context.getString(
              StringsR.string.settings_backup_restore_success_with_unmatched,
              viewEffect.matchedBooks,
              viewEffect.unmatchedBooks,
              viewEffect.restoredBookmarks,
            )
          } else {
            context.getString(
              StringsR.string.settings_backup_restore_success,
              viewEffect.matchedBooks,
              viewEffect.restoredBookmarks,
              viewEffect.restoredStats,
            )
          }
          snackbarHostState.showSnackbar(msg)
        }
        SettingsViewEffect.StatisticsCleared -> {
          snackbarHostState.showSnackbar(
            context.getString(StringsR.string.statistics_cleared),
          )
        }
        is SettingsViewEffect.AutoBackupMessage -> {
          snackbarHostState.showSnackbar(viewEffect.message)
        }
        SettingsViewEffect.GitHubLinkNotConfigured -> {
          snackbarHostState.showSnackbar(
            context.getString(StringsR.string.settings_footer_github_not_configured),
          )
        }
      }
    }
  }
  Settings(viewState, viewModel, showBackButton, snackbarHostState)
}

@Composable
private fun Dialog(
  viewState: SettingsViewState,
  listener: SettingsListener,
) {
  val context = LocalContext.current
  val createBackupLauncher = rememberLauncherForActivityResult(
    contract = ActivityResultContracts.CreateDocument("application/json"),
  ) { uri ->
    if (uri != null) {
      listener.onExportLocalBackup { json ->
        withContext(Dispatchers.IO) {
          val stream = context.contentResolver.openOutputStream(uri, "wt")
            ?: error(context.getString(StringsR.string.settings_backup_error_open_output))
          stream.use { it.write(json.toByteArray(Charsets.UTF_8)) }
        }
      }
    }
  }
  val openBackupLauncher = rememberLauncherForActivityResult(
    contract = ActivityResultContracts.OpenDocument(),
  ) { uri ->
    if (uri != null) {
      listener.onImportBackupFileSelected {
        withContext(Dispatchers.IO) {
          val stream = context.contentResolver.openInputStream(uri)
            ?: error(context.getString(StringsR.string.settings_backup_error_open_input))
          stream.bufferedReader(Charsets.UTF_8).use { it.readText() }
        }
      }
    }
  }

  val dialog = viewState.dialog ?: return
  when (dialog) {
    SettingsViewState.Dialog.Theme -> {
      MinimalDarkModeDialog(
        selectedThemeMode = viewState.themeMode,
        onSelect = listener::setThemeMode,
        onDismiss = listener::dismissDialog,
      )
    }
    SettingsViewState.Dialog.DarkSchedule -> {
      DarkScheduleDialog(
        schedule = viewState.darkSchedule,
        onScheduleChange = listener::setDarkSchedule,
        onDismiss = listener::dismissDialog,
      )
    }
    SettingsViewState.Dialog.DayPlaybackSkin -> {
      DayPlaybackSkinDialog(
        selected = viewState.dayPlaybackSkin,
        onSelect = listener::setDayPlaybackSkin,
        onDismiss = listener::dismissDialog,
      )
    }
    SettingsViewState.Dialog.NightPlaybackSkin -> {
      NightPlaybackSkinDialog(
        selected = viewState.nightPlaybackSkin,
        onSelect = listener::setNightPlaybackSkin,
        onDismiss = listener::dismissDialog,
      )
    }
    SettingsViewState.Dialog.LightSurfaceTheme -> {
      LightSurfaceThemeSheet(
        selected = viewState.lightSurfaceTheme,
        onSelect = listener::setLightSurfaceTheme,
        onDismiss = listener::dismissDialog,
      )
    }
    SettingsViewState.Dialog.DarkSurfaceTheme -> {
      DarkSurfaceThemeSheet(
        selected = viewState.darkSurfaceTheme,
        onSelect = listener::setDarkSurfaceTheme,
        onDismiss = listener::dismissDialog,
      )
    }
    SettingsViewState.Dialog.AccentPalette -> {
      AccentPaletteDialog(
        selected = viewState.accentPalette,
        onSelect = listener::setAccentPalette,
        onDismiss = listener::dismissDialog,
      )
    }
    SettingsViewState.Dialog.AppLanguage -> {
      AppLanguageSheet(
        selected = viewState.appLanguage,
        onSelect = listener::setAppLanguage,
        onDismiss = listener::dismissDialog,
      )
    }
    SettingsViewState.Dialog.SeekAmounts -> {
      CombinedSeekAmountsDialog(
        rewindSeconds = viewState.rewindTimeInSeconds,
        fastForwardSeconds = viewState.fastForwardTimeInSeconds,
        onConfirm = { rewind, fastForward ->
          listener.rewindAmountChanged(rewind)
          listener.fastForwardAmountChanged(fastForward)
        },
        onDismiss = listener::dismissDialog,
      )
    }
    SettingsViewState.Dialog.GlobalSpeed -> {
      GlobalSpeedDialog(
        currentSpeed = viewState.globalPlaybackSpeed,
        onSpeedChange = listener::setGlobalPlaybackSpeed,
        onDismiss = listener::dismissDialog,
      )
    }
    SettingsViewState.Dialog.AudioTuning -> {
      AudioTuningDialog(
        state = viewState.audioTuning,
        onSkipSilenceChange = listener::setAudioSkipSilence,
        onGainChange = listener::setAudioGain,
        onEqualizerBandChange = listener::setAudioEqualizerBand,
        onEqualizerPresetSelected = listener::setAudioEqualizerPreset,
        onEqualizerReset = listener::resetAudioEqualizer,
        onDismiss = listener::dismissDialog,
      )
    }
    SettingsViewState.Dialog.RemoteLibraryInfo -> {
      SimpleInfoDialog(
        title = stringResource(StringsR.string.settings_item_remote_library),
        message = stringResource(StringsR.string.settings_remote_library_message),
        onDismiss = listener::dismissDialog,
      )
    }
    SettingsViewState.Dialog.LocalBackup -> {
      LocalBackupDialog(
        isBusy = viewState.backupBusy,
        onExportClick = { createBackupLauncher.launch(listener.suggestedBackupFileName()) },
        onImportClick = { openBackupLauncher.launch(arrayOf("application/json", "text/plain", "*/*")) },
        onDismiss = listener::dismissDialog,
      )
    }
    SettingsViewState.Dialog.AutoBackup -> {
      AutoBackupSheet(
        cloudSync = viewState.cloudSync,
        state = viewState.autoBackup,
        onEnabledChange = listener::setAutoBackupEnabled,
        onFrequencySelect = listener::setAutoBackupFrequency,
        onWifiOnlyChange = listener::setAutoBackupWifiOnly,
        onRetryNow = listener::retryAutoBackupNow,
        onGoConfigureCloud = listener::onCloudBackupRowClick,
        onDismiss = listener::dismissDialog,
      )
    }
    SettingsViewState.Dialog.ConfirmBackupRestore -> {
      val pending = viewState.pendingBackupRestore
      if (pending != null) {
        ConfirmBackupRestoreDialog(
          state = pending,
          isBusy = viewState.backupBusy,
          onSelectMode = listener::onSelectBackupRestoreMode,
          onConfirm = listener::onConfirmBackupRestore,
          onDismiss = listener::dismissDialog,
        )
      }
    }
    SettingsViewState.Dialog.ConfirmClearStatistics -> {
      ConfirmClearStatisticsDialog(
        onConfirm = listener::onConfirmClearStatistics,
        onDismiss = listener::dismissDialog,
      )
    }
    SettingsViewState.Dialog.CloudBackupPending,
    SettingsViewState.Dialog.BackupComingSoon,
    -> {
      SimpleInfoDialog(
        title = stringResource(StringsR.string.settings_item_cloud_sync),
        message = stringResource(StringsR.string.settings_backup_cloud_pending_message),
        onDismiss = listener::dismissDialog,
      )
    }
    SettingsViewState.Dialog.AutoRewindAmount -> {
      AutoRewindAmountDialog(
        currentSeconds = viewState.autoRewindInSeconds,
        onSecondsConfirm = listener::autoRewindAmountChang,
        onDismiss = listener::dismissDialog,
      )
    }
    SettingsViewState.Dialog.RewindTime -> {
      SeekAmountDialog(
        title = stringResource(StringsR.string.playback_action_rewind),
        currentSeconds = viewState.rewindTimeInSeconds,
        onSecondsConfirm = listener::rewindAmountChanged,
        onDismiss = listener::dismissDialog,
      )
    }
    SettingsViewState.Dialog.FastForwardTime -> {
      SeekAmountDialog(
        title = stringResource(StringsR.string.playback_action_fast_forward),
        currentSeconds = viewState.fastForwardTimeInSeconds,
        onSecondsConfirm = listener::fastForwardAmountChanged,
        onDismiss = listener::dismissDialog,
      )
    }
    SettingsViewState.Dialog.BackgroundStyle -> {
      PlaybackBackgroundStyleDialog(
        selectedStyle = viewState.playbackBackgroundStyle,
        onStyleSelect = listener::setPlaybackBackgroundStyle,
        onDismiss = listener::dismissDialog,
      )
    }
    SettingsViewState.Dialog.BackButtonBehavior -> {
      BackButtonBehaviorDialog(
        selectedBehavior = viewState.backButtonBehavior,
        onBehaviorSelect = listener::setBackButtonBehavior,
        onDismiss = listener::dismissDialog,
      )
    }
    SettingsViewState.Dialog.EndOfBookBehavior -> {
      EndOfBookBehaviorDialog(
        selectedBehavior = viewState.endOfBookBehavior,
        onBehaviorSelect = listener::setEndOfBookBehavior,
        onDismiss = listener::dismissDialog,
      )
    }
    SettingsViewState.Dialog.CompletionThreshold -> {
      CompletionThresholdDialog(
        currentSeconds = viewState.completionThresholdInSeconds,
        onSecondsConfirm = listener::completionThresholdChanged,
        onDismiss = listener::dismissDialog,
      )
    }
  }
}
