package de.clio.features.settings

import android.os.Build
import androidx.appcompat.app.AppCompatDelegate
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.core.net.toUri
import androidx.core.os.LocaleListCompat
import androidx.datastore.core.DataStore
import de.clio.core.common.AppInfoProvider
import de.clio.core.common.AppLanguageOption
import de.clio.core.common.AppLocaleHelper
import de.clio.core.common.DispatcherProvider
import de.clio.core.common.MainScope
import de.clio.core.data.AccentPalette
import de.clio.core.data.BackButtonBehavior
import de.clio.core.data.BookId
import de.clio.core.data.DarkSchedule
import de.clio.core.data.DarkSurfaceTheme
import de.clio.core.data.DayPlaybackSkin
import de.clio.core.data.EndOfBookBehavior
import de.clio.core.data.EqualizerSetting
import de.clio.core.data.GridMode
import de.clio.core.data.LightSurfaceTheme
import de.clio.core.data.NightPlaybackSkin
import de.clio.core.data.PlaybackBackgroundStyle
import de.clio.core.data.ThemeMode
import de.clio.core.data.backup.AutoBackupFrequency
import de.clio.core.data.backup.AutoBackupTrigger
import de.clio.core.data.backup.BackupRestoreMode
import de.clio.core.data.backup.CloudSyncChannel
import de.clio.core.data.backup.ClioBackupSnapshot
import de.clio.core.data.repo.BackupRepository
import de.clio.core.data.repo.BookRepository
import de.clio.core.data.repo.CloudAutoBackupCoordinator
import de.clio.core.data.repo.CloudSyncRepository
import de.clio.core.data.repo.ListeningStatisticRepository
import de.clio.core.data.repo.UserSettingsRepository
import de.clio.core.data.store.CurrentBookStore
import de.clio.core.featureflag.FeatureFlag
import de.clio.core.featureflag.KioskModeFeatureFlagQualifier
import de.clio.core.logging.api.Logger
import de.clio.core.playback.PlayerController
import de.clio.core.playback.misc.Decibel
import de.clio.core.ui.GridCount
import de.clio.features.settings.cloudsync.CloudSyncViewModel
import de.clio.features.settings.statistics.StatisticsViewModel
import de.clio.navigation.Destination
import de.clio.navigation.Navigator
import dev.zacsweers.metro.Inject
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.LocalTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import kotlin.math.roundToInt

@Inject
class SettingsViewModel(
  private val userSettingsRepository: UserSettingsRepository,
  private val navigator: Navigator,
  private val appInfoProvider: AppInfoProvider,
  private val gridCount: GridCount,
  @KioskModeFeatureFlagQualifier
  private val kioskModeFeatureFlag: FeatureFlag<Boolean>,
  @CurrentBookStore
  private val currentBookStore: DataStore<BookId?>,
  private val bookRepository: BookRepository,
  private val playerController: PlayerController,
  private val backupRepository: BackupRepository,
  private val cloudSyncRepository: CloudSyncRepository,
  private val cloudAutoBackupCoordinator: CloudAutoBackupCoordinator,
  private val listeningStatisticRepository: ListeningStatisticRepository,
  dispatcherProvider: DispatcherProvider,
) : SettingsListener {

  private val mainScope = MainScope(dispatcherProvider)
  internal val viewEffects: SharedFlow<SettingsViewEffect>
    field = MutableSharedFlow<SettingsViewEffect>(extraBufferCapacity = 4)
  private val dialog = mutableStateOf<SettingsViewState.Dialog?>(null)
  private val selectedAppLanguage = mutableStateOf(readCurrentAppLanguage())
  private val backupBusy = mutableStateOf(false)
  private val autoBackupRetrying = mutableStateOf(false)
  private val pendingBackupRestore = mutableStateOf<SettingsViewState.PendingBackupRestoreViewState?>(null)
  private var pendingBackupSnapshot: ClioBackupSnapshot? = null
  private var appVersionTapCount = 0
  private val backupTimeFormatter = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm")

  @Composable
  fun viewState(): SettingsViewState {
    val _ = AppLocaleHelper.localeVersion.collectAsState().value
    val themeMode by userSettingsRepository.themeMode.collectAsState()
    val customThemeColor by userSettingsRepository.themeColor.collectAsState()
    val darkSchedule by userSettingsRepository.darkSchedule.collectAsState()
    val dayPlaybackSkin by userSettingsRepository.dayPlaybackSkin.collectAsState()
    val nightPlaybackSkin by userSettingsRepository.nightPlaybackSkin.collectAsState()
    val lightSurfaceTheme by userSettingsRepository.lightSurfaceTheme.collectAsState()
    val darkSurfaceTheme by userSettingsRepository.darkSurfaceTheme.collectAsState()
    val playbackCoverMist by userSettingsRepository.playbackCoverMist.collectAsState()
    val accentPalette by userSettingsRepository.accentPalette.collectAsState()
    val showAuthor by userSettingsRepository.showAuthor.collectAsState()
    val globalPlaybackSpeed by userSettingsRepository.globalPlaybackSpeed.collectAsState()
    val defaultEqualizer by userSettingsRepository.defaultEqualizer.collectAsState()
    val defaultGain by userSettingsRepository.defaultGain.collectAsState()
    val defaultSkipSilence by userSettingsRepository.defaultSkipSilence.collectAsState()

    val currentBookId by remember(currentBookStore) {
      currentBookStore.data
    }.collectAsState(initial = null)
    val currentBook by remember(currentBookId, bookRepository) {
      if (currentBookId != null) {
        bookRepository.flow(currentBookId!!)
      } else {
        flowOf(null)
      }
    }.collectAsState(initial = null)

    val autoRewindAmount by userSettingsRepository.autoRewindAmount.collectAsState()
    val rewindTime by userSettingsRepository.rewindTime.collectAsState()
    val fastForwardTime by userSettingsRepository.fastForwardTime.collectAsState()
    val gridMode by userSettingsRepository.gridMode.collectAsState()
    val autoSleepTimer by userSettingsRepository.sleepTimerPreference.collectAsState()
    val analyticsEnabled by userSettingsRepository.analyticsConsent.collectAsState()
    val openLastBookOnStartup by userSettingsRepository.openLastBookOnStartup.collectAsState()
    val playbackBackgroundStyle by userSettingsRepository.playbackBackgroundStyle.collectAsState()
    val backButtonBehavior by userSettingsRepository.backButtonBehavior.collectAsState()
    val endOfBookBehavior by userSettingsRepository.endOfBookBehavior.collectAsState()
    val completionThreshold by userSettingsRepository.completionThreshold.collectAsState()
    val hideActiveBookInOverview by userSettingsRepository.hideActiveBookInOverview.collectAsState()
    val rememberSelectedCategory by userSettingsRepository.rememberSelectedCategory.collectAsState()
    val showDeveloperMenu by userSettingsRepository.developerMenuUnlocked.collectAsState()
    val cloudStatus by cloudSyncRepository.status.collectAsState()
    val kioskMode = remember {
      kioskModeFeatureFlag.get()
    }

    val cloudSyncSummary = SettingsViewState.CloudSyncSummaryViewState(
      activeChannel = cloudStatus.activeChannel,
      isReady = cloudStatus.isActiveChannelReady,
      pocketBaseConfiguredButLoggedOut = cloudStatus.activeChannel == CloudSyncChannel.POCKETBASE &&
        !cloudStatus.pocketBaseConfig.isLoggedIn &&
        cloudStatus.pocketBaseConfig.serverUrl.isNotBlank(),
    )
    val autoBackupState = SettingsViewState.AutoBackupViewState(
      enabled = cloudStatus.autoBackupConfig.enabled,
      frequency = cloudStatus.autoBackupConfig.frequency,
      wifiOnly = cloudStatus.autoBackupConfig.wifiOnly,
      lastSuccessFormatted = CloudSyncViewModel.formatSyncTime(cloudStatus.autoBackupConfig.lastSuccessAtEpochMs),
      lastError = cloudStatus.autoBackupConfig.lastError,
      retrying = autoBackupRetrying.value,
    )

    val audioTuning = SettingsViewState.AudioTuningViewState(
      activeBookTitle = currentBook?.content?.name,
      skipSilence = currentBook?.content?.skipSilence ?: defaultSkipSilence,
      gainDb = currentBook?.content?.gain ?: defaultGain,
      equalizerBands = currentBook?.content?.equalizerSetting?.bands
        ?: EqualizerSetting.fromString(defaultEqualizer).bands,
    )

    return SettingsViewState(
      themeMode = themeMode,
      customThemeColor = customThemeColor,
      darkSchedule = darkSchedule,
      dayPlaybackSkin = dayPlaybackSkin,
      nightPlaybackSkin = nightPlaybackSkin,
      lightSurfaceTheme = lightSurfaceTheme,
      darkSurfaceTheme = darkSurfaceTheme,
      playbackCoverMist = playbackCoverMist,
      accentPalette = accentPalette,
      showAuthor = showAuthor,
      appLanguage = selectedAppLanguage.value,
      globalPlaybackSpeed = globalPlaybackSpeed,
      audioTuning = audioTuning,
      backupBusy = backupBusy.value,
      pendingBackupRestore = pendingBackupRestore.value,
      cloudSync = cloudSyncSummary,
      autoBackup = autoBackupState,
      playbackBackgroundStyle = playbackBackgroundStyle,
      backButtonBehavior = backButtonBehavior,
      endOfBookBehavior = endOfBookBehavior,
      completionThresholdInSeconds = completionThreshold,
      hideActiveBookInOverview = hideActiveBookInOverview,
      rememberSelectedCategory = rememberSelectedCategory,
      rewindTimeInSeconds = rewindTime,
      fastForwardTimeInSeconds = fastForwardTime,
      autoRewindInSeconds = autoRewindAmount,
      dialog = dialog.value,
      appVersion = appInfoProvider.versionName,
      useGrid = when (gridMode) {
        GridMode.LIST -> false
        GridMode.GRID -> true
        GridMode.FOLLOW_DEVICE -> gridCount.useGridAsDefault()
      },
      autoSleepTimer = SettingsViewState.AutoSleepTimerViewState(
        enabled = autoSleepTimer.autoSleepTimerEnabled,
        startTime = autoSleepTimer.autoSleepStartTime,
        endTime = autoSleepTimer.autoSleepEndTime,
      ),
      analyticsEnabled = analyticsEnabled,
      openLastBookOnStartup = openLastBookOnStartup,
      onlineCoverEnabled = userSettingsRepository.onlineCoverEnabled.collectAsState().value,
      showAnalyticSetting = appInfoProvider.analyticsIncluded,
      showDeveloperMenu = showDeveloperMenu,
      showSupportDevelopment = appInfoProvider.supportDevelopmentIncluded,
      kioskMode = kioskMode,
    )
  }

  override fun close() {
    navigator.goBack()
  }

  override fun onThemeModeRowClick() {
    dialog.value = SettingsViewState.Dialog.Theme
  }

  override fun onDarkScheduleRowClick() {
    dialog.value = SettingsViewState.Dialog.DarkSchedule
  }

  override fun onDayPlaybackSkinRowClick() {
    dialog.value = SettingsViewState.Dialog.DayPlaybackSkin
  }

  override fun onNightPlaybackSkinRowClick() {
    dialog.value = SettingsViewState.Dialog.NightPlaybackSkin
  }

  override fun onLightSurfaceThemeRowClick() {
    dialog.value = SettingsViewState.Dialog.LightSurfaceTheme
  }

  override fun onDarkSurfaceThemeRowClick() {
    dialog.value = SettingsViewState.Dialog.DarkSurfaceTheme
  }

  override fun togglePlaybackCoverMist() {
    mainScope.launch {
      userSettingsRepository.setPlaybackCoverMist(!userSettingsRepository.playbackCoverMist.value)
    }
  }

  override fun onAccentPaletteRowClick() {
    dialog.value = SettingsViewState.Dialog.AccentPalette
  }

  override fun toggleShowAuthor() {
    mainScope.launch {
      userSettingsRepository.setShowAuthor(!userSettingsRepository.showAuthor.value)
    }
  }

  override fun onAppLanguageRowClick() {
    selectedAppLanguage.value = readCurrentAppLanguage()
    dialog.value = SettingsViewState.Dialog.AppLanguage
  }

  override fun setAppLanguage(option: AppLanguageOption) {
    dialog.value = null
    selectedAppLanguage.value = option
    val locales = if (option.languageTag.isEmpty()) {
      LocaleListCompat.getEmptyLocaleList()
    } else {
      LocaleListCompat.forLanguageTags(option.languageTag)
    }
    try {
      AppCompatDelegate.setApplicationLocales(locales)
    } catch (_: Exception) {
    }
    AppLocaleHelper.setOverrideLocale(
      locale = if (locales.isEmpty) null else locales[0],
      forceNotify = true,
    )
  }

  override fun onOpenGitHubClick() {
    if (TINGYU_GITHUB_URL.isNotBlank()) {
      navigator.goTo(Destination.Website(TINGYU_GITHUB_URL))
    } else {
      mainScope.launch {
        viewEffects.emit(SettingsViewEffect.GitHubLinkNotConfigured)
      }
    }
  }

  override fun onSeekAmountsRowClick() {
    dialog.value = SettingsViewState.Dialog.SeekAmounts
  }

  override fun onGlobalSpeedRowClick() {
    dialog.value = SettingsViewState.Dialog.GlobalSpeed
  }

  override fun onAudioTuningRowClick() {
    dialog.value = SettingsViewState.Dialog.AudioTuning
  }

  override fun onRemoteLibraryRowClick() {
    dialog.value = SettingsViewState.Dialog.RemoteLibraryInfo
  }

  override fun onLocalBackupRowClick() {
    dialog.value = SettingsViewState.Dialog.LocalBackup
  }

  override fun onCloudBackupRowClick() {
    dialog.value = null
    navigator.goTo(Destination.CloudSync)
  }

  override fun onAutoBackupRowClick() {
    dialog.value = SettingsViewState.Dialog.AutoBackup
  }

  override fun setAutoBackupEnabled(enabled: Boolean) {
    mainScope.launch {
      cloudSyncRepository.updateAutoBackupConfig { it.copy(enabled = enabled) }
    }
  }

  override fun setAutoBackupFrequency(frequency: AutoBackupFrequency) {
    mainScope.launch {
      cloudSyncRepository.updateAutoBackupConfig { it.copy(frequency = frequency) }
    }
  }

  override fun setAutoBackupWifiOnly(wifiOnly: Boolean) {
    mainScope.launch {
      cloudSyncRepository.updateAutoBackupConfig { it.copy(wifiOnly = wifiOnly) }
    }
  }

  override fun retryAutoBackupNow() {
    if (autoBackupRetrying.value) return
    autoBackupRetrying.value = true
    mainScope.launch {
      try {
        val ok = cloudAutoBackupCoordinator.runAutoBackupIfDue(AutoBackupTrigger.MANUAL_RETRY)
        val msg = if (ok) {
          AppLocaleHelper.pick("自动备份已完成", "Auto backup finished")
        } else {
          cloudSyncRepository.status.value.autoBackupConfig.lastError
            ?: AppLocaleHelper.pick(
              "自动备份失败，请检查云端同步设置",
              "Auto backup failed, please check cloud sync settings",
            )
        }
        viewEffects.emit(SettingsViewEffect.AutoBackupMessage(msg))
      } finally {
        autoBackupRetrying.value = false
      }
    }
  }

  override fun onClearStatisticsRowClick() {
    dialog.value = SettingsViewState.Dialog.ConfirmClearStatistics
  }

  override fun onConfirmClearStatistics() {
    dialog.value = null
    mainScope.launch {
      listeningStatisticRepository.clearStatistics()
      viewEffects.emit(SettingsViewEffect.StatisticsCleared)
    }
  }

  override fun suggestedBackupFileName(): String = backupRepository.suggestedBackupFileName()

  override fun onExportLocalBackup(writeJson: suspend (String) -> Unit) {
    if (backupBusy.value) return
    backupBusy.value = true
    mainScope.launch {
      try {
        val exported = backupRepository.exportBackup()
        writeJson(exported.json)
        dialog.value = null
        viewEffects.emit(
          SettingsViewEffect.BackupExported(
            booksCount = exported.booksCount,
            bookmarksCount = exported.bookmarksCount,
          ),
        )
      } catch (e: Exception) {
        Logger.w(e, "Failed to export local backup")
        viewEffects.emit(
          SettingsViewEffect.BackupExportFailed(
            e.message ?: AppLocaleHelper.pick("写入失败", "Write failed"),
          ),
        )
      } finally {
        backupBusy.value = false
      }
    }
  }

  override fun onImportBackupFileSelected(readJson: suspend () -> String) {
    if (backupBusy.value) return
    backupBusy.value = true
    mainScope.launch {
      try {
        val rawJson = readJson()
        val parsedResult = backupRepository.parseSnapshot(rawJson)
        val snapshot = parsedResult.getOrNull()
        if (snapshot == null) {
          viewEffects.emit(SettingsViewEffect.BackupImportInvalid)
          return@launch
        }
        val preview = backupRepository.previewSnapshot(snapshot)
        val exportedAtText = if (preview.exportedAtEpochMs > 0L) {
          Instant.ofEpochMilli(preview.exportedAtEpochMs)
            .atZone(ZoneId.systemDefault())
            .format(backupTimeFormatter)
        } else {
          "—"
        }
        pendingBackupSnapshot = snapshot
        pendingBackupRestore.value = SettingsViewState.PendingBackupRestoreViewState(
          exportedAtFormatted = exportedAtText,
          booksCount = preview.booksCount,
          bookmarksCount = preview.bookmarksCount,
          totalListeningFormatted = StatisticsViewModel.formatChineseDuration(preview.totalListeningSeconds),
          selectedMode = BackupRestoreMode.MERGE,
        )
        dialog.value = SettingsViewState.Dialog.ConfirmBackupRestore
      } catch (e: Exception) {
        Logger.w(e, "Failed to read local backup file")
        viewEffects.emit(
          SettingsViewEffect.BackupImportFailed(
            e.message ?: AppLocaleHelper.pick("读取失败", "Read failed"),
          ),
        )
      } finally {
        backupBusy.value = false
      }
    }
  }

  override fun onSelectBackupRestoreMode(mode: BackupRestoreMode) {
    pendingBackupRestore.value = pendingBackupRestore.value?.copy(selectedMode = mode)
  }

  override fun onConfirmBackupRestore() {
    if (backupBusy.value) return
    val snapshot = pendingBackupSnapshot ?: return
    val mode = pendingBackupRestore.value?.selectedMode ?: BackupRestoreMode.MERGE
    backupBusy.value = true
    mainScope.launch {
      try {
        val result = backupRepository.restoreSnapshot(snapshot, mode)
        pendingBackupSnapshot = null
        pendingBackupRestore.value = null
        dialog.value = null
        viewEffects.emit(
          SettingsViewEffect.BackupRestored(
            matchedBooks = result.matchedBooks,
            unmatchedBooks = result.unmatchedBooks,
            restoredBookmarks = result.restoredBookmarks,
            restoredStats = result.restoredDailyStats + result.restoredHourlyStats,
          ),
        )
      } catch (e: Exception) {
        Logger.w(e, "Failed to restore local backup")
        viewEffects.emit(
          SettingsViewEffect.BackupImportFailed(
            e.message ?: AppLocaleHelper.pick("恢复失败", "Restore failed"),
          ),
        )
      } finally {
        backupBusy.value = false
      }
    }
  }

  override fun onBackupRowClick() {
    onAutoBackupRowClick()
  }

  override fun onPlaybackBackgroundStyleRowClick() {
    dialog.value = SettingsViewState.Dialog.BackgroundStyle
  }

  override fun onBackButtonBehaviorRowClick() {
    dialog.value = SettingsViewState.Dialog.BackButtonBehavior
  }

  override fun onEndOfBookBehaviorRowClick() {
    dialog.value = SettingsViewState.Dialog.EndOfBookBehavior
  }

  override fun onCompletionThresholdRowClick() {
    dialog.value = SettingsViewState.Dialog.CompletionThreshold
  }

  override fun completionThresholdChanged(seconds: Int) {
    mainScope.launch {
      userSettingsRepository.setCompletionThreshold(seconds)
    }
  }

  override fun setThemeMode(themeMode: ThemeMode) {
    mainScope.launch {
      userSettingsRepository.setThemeMode(themeMode)
    }
    dialog.value = null
  }

  override fun setDarkSchedule(schedule: DarkSchedule) {
    mainScope.launch {
      userSettingsRepository.setDarkSchedule(schedule)
    }
  }

  override fun setDayPlaybackSkin(skin: DayPlaybackSkin) {
    mainScope.launch {
      userSettingsRepository.setDayPlaybackSkin(skin)
    }
    dialog.value = null
  }

  override fun setNightPlaybackSkin(skin: NightPlaybackSkin) {
    mainScope.launch {
      userSettingsRepository.setNightPlaybackSkin(skin)
    }
    dialog.value = null
  }

  override fun setLightSurfaceTheme(theme: LightSurfaceTheme) {
    mainScope.launch {
      userSettingsRepository.setLightSurfaceTheme(theme)
    }
    dialog.value = null
  }

  override fun setDarkSurfaceTheme(theme: DarkSurfaceTheme) {
    mainScope.launch {
      userSettingsRepository.setDarkSurfaceTheme(theme)
    }
    dialog.value = null
  }

  override fun setAccentPalette(palette: AccentPalette) {
    mainScope.launch {
      userSettingsRepository.setAccentPalette(palette)
    }
    dialog.value = null
  }

  override fun setGlobalPlaybackSpeed(speed: Float) {
    val snapped = ((speed * 20f).roundToInt() / 20f).coerceIn(0.5f, 3.0f)
    mainScope.launch {
      userSettingsRepository.setGlobalPlaybackSpeed(snapped)
      playerController.notifyGlobalSpeedChanged(snapped)
    }
  }

  override fun setAudioSkipSilence(enabled: Boolean) {
    mainScope.launch {
      userSettingsRepository.setDefaultSkipSilence(enabled)
      val activeId = currentBookStore.data.first()
      if (activeId != null) {
        bookRepository.updateBook(activeId) { it.copy(skipSilence = enabled) }
        playerController.skipSilence(enabled)
      }
    }
  }

  override fun setAudioGain(gainDb: Float) {
    val clamped = gainDb.coerceIn(0f, 20f)
    mainScope.launch {
      userSettingsRepository.setDefaultGain(clamped)
      val activeId = currentBookStore.data.first()
      if (activeId != null) {
        bookRepository.updateBook(activeId) { it.copy(gain = clamped) }
        playerController.setGain(Decibel(clamped))
      }
    }
  }

  override fun setAudioEqualizerBand(
    index: Int,
    gainDb: Int,
  ) {
    mainScope.launch {
      val activeId = currentBookStore.data.first()
      val activeBook = activeId?.let { bookRepository.get(it) }
      val currentBands = (
        activeBook?.content?.equalizerSetting?.bands
          ?: EqualizerSetting.fromString(userSettingsRepository.defaultEqualizer.value).bands
        ).toMutableList()
      if (index !in currentBands.indices) return@launch
      currentBands[index] = gainDb.coerceIn(-12, 12)
      val serialized = EqualizerSetting(currentBands).serialize()
      userSettingsRepository.setDefaultEqualizer(serialized)
      if (activeId != null) {
        bookRepository.updateBook(activeId) { it.copy(equalizer = serialized) }
        playerController.setEqualizer(currentBands)
      }
    }
  }

  override fun setAudioEqualizerPreset(setting: EqualizerSetting) {
    mainScope.launch {
      val serialized = setting.serialize()
      userSettingsRepository.setDefaultEqualizer(serialized)
      val activeId = currentBookStore.data.first()
      if (activeId != null) {
        bookRepository.updateBook(activeId) { it.copy(equalizer = serialized) }
        playerController.setEqualizer(setting.bands)
      }
    }
  }

  override fun resetAudioEqualizer() {
    setAudioEqualizerPreset(EqualizerSetting.Flat)
  }

  override fun setBackButtonBehavior(behavior: BackButtonBehavior) {
    mainScope.launch {
      userSettingsRepository.setBackButtonBehavior(behavior)
    }
    dialog.value = null
  }

  override fun setEndOfBookBehavior(behavior: EndOfBookBehavior) {
    mainScope.launch {
      userSettingsRepository.setEndOfBookBehavior(behavior)
    }
    dialog.value = null
  }

  override fun setCustomTheme(
    hex: String,
    hue: Int,
  ) {
    val formatted = if (hex.startsWith("#")) hex else "#$hex"
    mainScope.launch {
      userSettingsRepository.setThemeColor(userSettingsRepository.themeColor.value.copy(hex = formatted, hue = hue))
      userSettingsRepository.setThemeMode(ThemeMode.Custom)
    }
    dialog.value = null
  }

  override fun setCustomThemeHex(hex: String) {
    val clean = hex.removePrefix("#").trim()
    val colorInt = try {
      (0xFF000000L or clean.toLong(16)).toInt()
    } catch (_: Exception) {
      0
    }
    val hsv = FloatArray(3)
    android.graphics.Color.colorToHSV(colorInt, hsv)
    val hue = if (hsv[1] >= 0.12f) hsv[0].toInt() else 212
    setCustomTheme(hex, hue)
  }

  override fun setPlaybackBackgroundStyle(style: PlaybackBackgroundStyle) {
    mainScope.launch {
      userSettingsRepository.setPlaybackBackgroundStyle(style)
    }
    dialog.value = null
  }

  override fun toggleGrid() {
    mainScope.launch {
      val currentMode = userSettingsRepository.gridMode.value
      val nextMode = when (currentMode) {
        GridMode.LIST -> GridMode.GRID
        GridMode.GRID -> GridMode.LIST
        GridMode.FOLLOW_DEVICE -> if (gridCount.useGridAsDefault()) {
          GridMode.LIST
        } else {
          GridMode.GRID
        }
      }
      userSettingsRepository.setGridMode(nextMode)
    }
  }

  override fun toggleHideActiveBookInOverview() {
    mainScope.launch {
      val current = userSettingsRepository.hideActiveBookInOverview.value
      userSettingsRepository.setHideActiveBookInOverview(!current)
    }
  }

  override fun toggleRememberSelectedCategory() {
    mainScope.launch {
      val current = userSettingsRepository.rememberSelectedCategory.value
      userSettingsRepository.setRememberSelectedCategory(!current)
    }
  }

  override fun rewindAmountChanged(seconds: Int) {
    mainScope.launch {
      userSettingsRepository.setRewindTime(seconds)
    }
  }

  override fun onRewindRowClick() {
    dialog.value = SettingsViewState.Dialog.RewindTime
  }

  override fun fastForwardAmountChanged(seconds: Int) {
    mainScope.launch {
      userSettingsRepository.setFastForwardTime(seconds)
    }
  }

  override fun onFastForwardRowClick() {
    dialog.value = SettingsViewState.Dialog.FastForwardTime
  }

  override fun autoRewindAmountChang(seconds: Int) {
    mainScope.launch {
      userSettingsRepository.setAutoRewindAmount(seconds)
    }
  }

  override fun onAutoRewindRowClick() {
    dialog.value = SettingsViewState.Dialog.AutoRewindAmount
  }

  override fun dismissDialog() {
    if (backupBusy.value) return
    dialog.value = null
    pendingBackupSnapshot = null
    pendingBackupRestore.value = null
  }

  override fun getSupport() {
    if (TINGYU_GITHUB_URL.isNotBlank()) {
      navigator.goTo(Destination.Website("$TINGYU_GITHUB_URL/discussions"))
    }
  }

  override fun suggestIdea() {
    if (TINGYU_GITHUB_URL.isNotBlank()) {
      navigator.goTo(Destination.Website("$TINGYU_GITHUB_URL/discussions"))
    }
  }

  override fun openBugReport() {
    if (TINGYU_GITHUB_URL.isBlank()) return
    val url = "$TINGYU_GITHUB_URL/issues/new".toUri()
      .buildUpon()
      .appendQueryParameter("template", "bug.yml")
      .appendQueryParameter("version", appInfoProvider.versionName)
      .appendQueryParameter("androidversion", Build.VERSION.SDK_INT.toString())
      .appendQueryParameter("device", Build.MODEL)
      .toString()
    navigator.goTo(Destination.Website(url))
  }

  private fun readCurrentAppLanguage(): AppLanguageOption {
    val tags = runCatching { AppCompatDelegate.getApplicationLocales().toLanguageTags() }.getOrNull()
    return AppLanguageOption.fromLanguageTag(tags)
  }

  internal companion object {
    internal const val TINGYU_GITHUB_URL: String = "https://github.com/paxordo/TingYu"
  }

  override fun openTranslations() {
    dismissDialog()
    navigator.goTo(Destination.Website("https://hosted.weblate.org/engage/voice/"))
  }

  override fun openFaq() {
    navigator.goTo(Destination.Website("https://voice.woitaschek.de/faq/"))
  }

  override fun openSupportVoice() {
    navigator.goTo(Destination.SupportVoice)
  }

  override fun openStatistics() {
    navigator.goTo(Destination.Statistics)
  }

  override fun openFolderPicker() {
    navigator.goTo(Destination.FolderPicker)
  }

  override fun setAutoSleepTimer(checked: Boolean) {
    mainScope.launch {
      val currentPrefs = userSettingsRepository.sleepTimerPreference.value
      userSettingsRepository.setSleepTimerPreference(currentPrefs.copy(autoSleepTimerEnabled = checked))
    }
  }

  override fun setAutoSleepTimerStart(time: LocalTime) {
    mainScope.launch {
      val currentPrefs = userSettingsRepository.sleepTimerPreference.value
      userSettingsRepository.setSleepTimerPreference(currentPrefs.copy(autoSleepStartTime = time))
    }
  }

  override fun setAutoSleepTimerEnd(time: LocalTime) {
    mainScope.launch {
      val currentPrefs = userSettingsRepository.sleepTimerPreference.value
      userSettingsRepository.setSleepTimerPreference(currentPrefs.copy(autoSleepEndTime = time))
    }
  }

  override fun toggleAnalytics() {
    mainScope.launch {
      userSettingsRepository.setAnalyticsConsent(!userSettingsRepository.analyticsConsent.value)
    }
  }

  override fun toggleOpenLastBookOnStartup() {
    mainScope.launch {
      userSettingsRepository.setOpenLastBookOnStartup(!userSettingsRepository.openLastBookOnStartup.value)
    }
  }

  override fun toggleOnlineCover() {
    mainScope.launch {
      userSettingsRepository.setOnlineCoverEnabled(!userSettingsRepository.onlineCoverEnabled.value)
    }
  }

  override fun onAppVersionClick() {
    mainScope.launch {
      if (userSettingsRepository.developerMenuUnlocked.value) {
        return@launch
      }
      if (++appVersionTapCount >= 13) {
        userSettingsRepository.setDeveloperMenuUnlocked(true)
        viewEffects.emit(SettingsViewEffect.DeveloperMenuUnlocked)
      }
    }
  }

  override fun openDeveloperMenu() {
    navigator.goTo(Destination.DeveloperSettings)
  }

  override fun openPlayerControlsSettings() {
    navigator.goTo(Destination.PlayerControlsSettings)
  }
}
