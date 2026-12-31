package de.clio.features.settings

import app.cash.molecule.RecompositionMode
import app.cash.molecule.launchMolecule
import app.cash.turbine.test
import de.clio.core.common.AppInfoProvider
import de.clio.core.common.DispatcherProvider
import androidx.datastore.core.DataStore
import de.clio.core.data.AccentPalette
import de.clio.core.data.BackButtonBehavior
import de.clio.core.data.BookId
import de.clio.core.data.DarkSchedule
import de.clio.core.data.DarkSurfaceTheme
import de.clio.core.data.DayPlaybackSkin
import de.clio.core.data.EndOfBookBehavior
import de.clio.core.data.GridMode
import de.clio.core.data.LightSurfaceTheme
import de.clio.core.data.NightPlaybackSkin
import de.clio.core.data.PlaybackBackgroundStyle
import de.clio.core.data.ThemeColor
import de.clio.core.data.ThemeMode
import de.clio.core.data.backup.AutoBackupConfig
import de.clio.core.data.backup.AutoBackupFrequency
import de.clio.core.data.backup.AutoBackupTrigger
import de.clio.core.data.backup.BackupExportResult
import de.clio.core.data.backup.BackupPreviewInfo
import de.clio.core.data.backup.BackupRestoreMode
import de.clio.core.data.backup.BackupRestoreResult
import de.clio.core.data.backup.CloudBackupItem
import de.clio.core.data.backup.CloudConnectionResult
import de.clio.core.data.backup.CloudSyncChannel
import de.clio.core.data.backup.CloudSyncOutcome
import de.clio.core.data.backup.CloudSyncStatus
import de.clio.core.data.backup.ClioBackupSnapshot
import de.clio.core.data.backup.PocketBaseAuthResult
import de.clio.core.data.repo.BackupRepository
import de.clio.core.data.repo.BookRepository
import de.clio.core.data.repo.CloudAutoBackupCoordinator
import de.clio.core.data.repo.CloudSyncRepository
import de.clio.core.data.repo.ListeningStatisticRepository
import de.clio.core.data.repo.UserSettingsRepository
import de.clio.core.data.sleeptimer.SleepTimerPreference
import de.clio.core.featureflag.MemoryFeatureFlag
import de.clio.core.playback.PlayerController
import de.clio.core.ui.GridCount
import de.clio.navigation.Destination
import de.clio.navigation.Navigator
import io.mockk.Runs
import io.mockk.every
import io.mockk.just
import io.mockk.mockk
import io.mockk.verify
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.time.Instant

class SettingsViewModelTest {

  private val scope = TestScope()
  private val userSettingsRepository = MemoryUserSettingsRepository()
  private val navigator = mockk<Navigator> {
    every { goTo(any()) } just Runs
  }
  private val appInfoProvider = mockk<AppInfoProvider> {
    every { versionName } returns "1.2.3"
    every { analyticsIncluded } returns true
    every { supportDevelopmentIncluded } returns true
    every { installTime } returns Instant.parse("2026-06-01T00:00:00Z")
  }
  private val gridCount = mockk<GridCount> {
    every { useGridAsDefault() } returns true
  }
  private val kioskModeFeatureFlag = MemoryFeatureFlag(false)

  private val currentBookStore = mockk<DataStore<BookId?>> {
    every { data } returns MutableStateFlow(null)
  }
  private val bookRepository = mockk<BookRepository>(relaxed = true)
  private val playerController = mockk<PlayerController>(relaxed = true)
  private val backupRepository = FakeSettingsBackupRepository()
  private val cloudSyncRepository = FakeSettingsCloudSyncRepository()
  private val cloudAutoBackupCoordinator = mockk<CloudAutoBackupCoordinator>(relaxed = true)
  private val listeningStatisticRepository = mockk<ListeningStatisticRepository>(relaxed = true)

  private val viewModel = SettingsViewModel(
    userSettingsRepository = userSettingsRepository,
    navigator = navigator,
    appInfoProvider = appInfoProvider,
    gridCount = gridCount,
    kioskModeFeatureFlag = kioskModeFeatureFlag,
    currentBookStore = currentBookStore,
    bookRepository = bookRepository,
    playerController = playerController,
    backupRepository = backupRepository,
    cloudSyncRepository = cloudSyncRepository,
    cloudAutoBackupCoordinator = cloudAutoBackupCoordinator,
    listeningStatisticRepository = listeningStatisticRepository,
    dispatcherProvider = DispatcherProvider(scope.coroutineContext, scope.coroutineContext, scope.coroutineContext),
  )

  private fun TestScope.viewStateFlow(): Flow<SettingsViewState> = backgroundScope.launchMolecule(RecompositionMode.Immediate) {
    viewModel.viewState()
  }.filterNotNull()

  @Test
  fun `view state defaults to follow system and voice blue`() = scope.runTest {
    viewStateFlow().test {
      awaitItem().let {
        assertEquals(expected = ThemeMode.FollowSystem, actual = it.themeMode)
      }
    }
  }

  @Test
  fun `theme mode changes update view state`() = scope.runTest {
    viewStateFlow().test {
      assertEquals(expected = ThemeMode.FollowSystem, actual = awaitItem().themeMode)

      viewModel.setThemeMode(ThemeMode.Dark)
      assertEquals(expected = ThemeMode.Dark, actual = awaitItem().themeMode)

      viewModel.setThemeMode(ThemeMode.Light)
      assertEquals(expected = ThemeMode.Light, actual = awaitItem().themeMode)

      viewModel.setThemeMode(ThemeMode.Amoled)
      assertEquals(expected = ThemeMode.Amoled, actual = awaitItem().themeMode)

      viewModel.setThemeMode(ThemeMode.CatppuccinMocha)
      assertEquals(expected = ThemeMode.CatppuccinMocha, actual = awaitItem().themeMode)

      viewModel.setThemeMode(ThemeMode.FollowSystem)
      assertEquals(expected = ThemeMode.FollowSystem, actual = awaitItem().themeMode)
    }
  }

  @Test
  fun `theme presets store correctly`() = scope.runTest {
    viewModel.setThemeMode(ThemeMode.CatppuccinMocha)
    testScheduler.advanceUntilIdle()

    assertEquals(expected = ThemeMode.CatppuccinMocha, actual = userSettingsRepository.themeMode.first())
  }

  @Test
  fun `setCustomThemeHex updates themeColorStore and sets theme mode to custom`() = scope.runTest {
    viewModel.setCustomThemeHex("#123456")
    testScheduler.advanceUntilIdle()

    assertEquals(expected = "#123456", actual = userSettingsRepository.themeColor.first().hex)
    assertEquals(expected = ThemeMode.Custom, actual = userSettingsRepository.themeMode.first())
  }

  @Test
  fun `developer menu is hidden until app version tapped 13 times`() = scope.runTest {
    viewStateFlow().test {
      assertEquals(expected = false, actual = awaitItem().showDeveloperMenu)

      repeat(13) {
        viewModel.onAppVersionClick()
      }

      assertEquals(expected = true, actual = awaitItem().showDeveloperMenu)
    }
  }

  @Test
  fun `developer menu unlock emits snackbar effect`() = scope.runTest {
    viewModel.viewEffects.test {
      repeat(13) {
        viewModel.onAppVersionClick()
      }

      assertIs<SettingsViewEffect.DeveloperMenuUnlocked>(awaitItem())
    }
  }

  @Test
  fun `openDeveloperMenu navigates to developer settings`() {
    viewModel.openDeveloperMenu()

    verify(exactly = 1) {
      navigator.goTo(Destination.DeveloperSettings)
    }
  }

  @Test
  fun `openSupportVoice navigates to support screen`() {
    viewModel.openSupportVoice()

    verify(exactly = 1) {
      navigator.goTo(Destination.SupportVoice)
    }
  }

  @Test
  fun `openFolderPicker navigates to folder picker`() {
    viewModel.openFolderPicker()

    verify(exactly = 1) {
      navigator.goTo(Destination.FolderPicker)
    }
  }

  @Test
  fun `view state shows support development when included`() = scope.runTest {
    every { appInfoProvider.supportDevelopmentIncluded } returns true

    viewStateFlow().test {
      assertEquals(expected = true, actual = awaitItem().showSupportDevelopment)
    }
  }

  @Test
  fun `view state hides support development when not included`() = scope.runTest {
    every { appInfoProvider.supportDevelopmentIncluded } returns false

    viewStateFlow().test {
      assertEquals(expected = false, actual = awaitItem().showSupportDevelopment)
    }
  }

  @Test
  fun `view state exposes kiosk mode`() = scope.runTest {
    kioskModeFeatureFlag.value = true

    viewStateFlow().test {
      awaitItem().let {
        assertEquals(expected = true, actual = it.kioskMode)
      }
    }
  }

  @Test
  fun `rewind amount changes and row click`() = scope.runTest {
    viewStateFlow().test {
      assertEquals(expected = 20, actual = awaitItem().rewindTimeInSeconds)

      viewModel.rewindAmountChanged(15)
      assertEquals(expected = 15, actual = awaitItem().rewindTimeInSeconds)

      viewModel.onRewindRowClick()
      assertEquals(expected = SettingsViewState.Dialog.RewindTime, actual = awaitItem().dialog)
    }
  }

  @Test
  fun `fast forward amount changes and row click`() = scope.runTest {
    viewStateFlow().test {
      assertEquals(expected = 30, actual = awaitItem().fastForwardTimeInSeconds)

      viewModel.fastForwardAmountChanged(45)
      assertEquals(expected = 45, actual = awaitItem().fastForwardTimeInSeconds)

      viewModel.onFastForwardRowClick()
      assertEquals(expected = SettingsViewState.Dialog.FastForwardTime, actual = awaitItem().dialog)
    }
  }

  @Test
  fun `back button behavior updates and row click opens dialog`() = scope.runTest {
    viewStateFlow().test {
      assertEquals(expected = BackButtonBehavior.BookOverview, actual = awaitItem().backButtonBehavior)

      viewModel.setBackButtonBehavior(BackButtonBehavior.MinimizeApp)
      assertEquals(expected = BackButtonBehavior.MinimizeApp, actual = awaitItem().backButtonBehavior)

      viewModel.onBackButtonBehaviorRowClick()
      assertEquals(expected = SettingsViewState.Dialog.BackButtonBehavior, actual = awaitItem().dialog)
    }
  }

  @Test
  fun `end of book behavior updates and row click opens dialog`() = scope.runTest {
    viewStateFlow().test {
      assertEquals(expected = EndOfBookBehavior.DoNothing, actual = awaitItem().endOfBookBehavior)

      viewModel.setEndOfBookBehavior(EndOfBookBehavior.ContinueQueue)
      assertEquals(expected = EndOfBookBehavior.ContinueQueue, actual = awaitItem().endOfBookBehavior)

      viewModel.onEndOfBookBehaviorRowClick()
      assertEquals(expected = SettingsViewState.Dialog.EndOfBookBehavior, actual = awaitItem().dialog)
    }
  }

  @Test
  fun `completion threshold updates and row click opens dialog`() = scope.runTest {
    viewStateFlow().test {
      assertEquals(expected = 30, actual = awaitItem().completionThresholdInSeconds)

      viewModel.completionThresholdChanged(45)
      assertEquals(expected = 45, actual = awaitItem().completionThresholdInSeconds)

      viewModel.onCompletionThresholdRowClick()
      assertEquals(expected = SettingsViewState.Dialog.CompletionThreshold, actual = awaitItem().dialog)
    }
  }

  @Test
  fun `toggle hide active book in overview`() = scope.runTest {
    viewStateFlow().test {
      assertEquals(expected = true, actual = awaitItem().hideActiveBookInOverview)

      viewModel.toggleHideActiveBookInOverview()
      assertEquals(expected = false, actual = awaitItem().hideActiveBookInOverview)
    }
  }

  @Test
  fun `toggle remember selected category`() = scope.runTest {
    viewStateFlow().test {
      assertEquals(expected = false, actual = awaitItem().rememberSelectedCategory)

      viewModel.toggleRememberSelectedCategory()
      assertEquals(expected = true, actual = awaitItem().rememberSelectedCategory)
    }
  }

  @Test
  fun `appearance and global speed settings update view state`() = scope.runTest {
    viewStateFlow().test {
      val initial = awaitItem()
      assertEquals(expected = DayPlaybackSkin.WarmPaper, actual = initial.dayPlaybackSkin)
      assertEquals(expected = NightPlaybackSkin.DeepFogBlue, actual = initial.nightPlaybackSkin)
      assertEquals(expected = AccentPalette.InkBlue, actual = initial.accentPalette)
      assertEquals(expected = false, actual = initial.showAuthor)
      assertEquals(expected = 1.0f, actual = initial.globalPlaybackSpeed)

      viewModel.setDayPlaybackSkin(DayPlaybackSkin.LightMist)
      assertEquals(expected = DayPlaybackSkin.LightMist, actual = awaitItem().dayPlaybackSkin)

      viewModel.setNightPlaybackSkin(NightPlaybackSkin.WarmCharcoal)
      assertEquals(expected = NightPlaybackSkin.WarmCharcoal, actual = awaitItem().nightPlaybackSkin)

      viewModel.setLightSurfaceTheme(LightSurfaceTheme.SageMist)
      assertEquals(expected = LightSurfaceTheme.SageMist, actual = awaitItem().lightSurfaceTheme)

      viewModel.setDarkSurfaceTheme(DarkSurfaceTheme.SoftGraphite)
      assertEquals(expected = DarkSurfaceTheme.SoftGraphite, actual = awaitItem().darkSurfaceTheme)

      viewModel.togglePlaybackCoverMist()
      assertEquals(expected = true, actual = awaitItem().playbackCoverMist)

      viewModel.setAccentPalette(AccentPalette.PineGreen)
      assertEquals(expected = AccentPalette.PineGreen, actual = awaitItem().accentPalette)

      viewModel.toggleShowAuthor()
      assertEquals(expected = true, actual = awaitItem().showAuthor)

      viewModel.setGlobalPlaybackSpeed(1.35f)
      assertEquals(expected = 1.35f, actual = awaitItem().globalPlaybackSpeed)
    }
  }

  @Test
  fun `local backup export and restore dialogs work end to end`() = scope.runTest {
    val snapshot = ClioBackupSnapshot(schemaVersion = 1, exportedAtEpochMs = 1_700_000_000_000L)
    backupRepository.exportResult = BackupExportResult("{}", 2, 3, 4, 5)
    backupRepository.parseResult = Result.success(snapshot)
    backupRepository.previewResult = BackupPreviewInfo(1, 1_700_000_000_000L, 2, 3, 4, 5, 3600L)
    backupRepository.restoreResult = BackupRestoreResult(2, 0, 3, 4, 5, true)

    var writtenJson: String? = null
    viewStateFlow().test {
      awaitItem()

      viewModel.onCloudBackupRowClick()
      verify(exactly = 1) { navigator.goTo(Destination.CloudSync) }

      viewModel.onAutoBackupRowClick()
      assertEquals(SettingsViewState.Dialog.AutoBackup, awaitItem().dialog)

      viewModel.setAutoBackupEnabled(true)
      assertEquals(true, awaitItem().autoBackup.enabled)

      viewModel.setAutoBackupFrequency(AutoBackupFrequency.DAILY)
      assertEquals(AutoBackupFrequency.DAILY, awaitItem().autoBackup.frequency)

      viewModel.setAutoBackupWifiOnly(false)
      assertEquals(false, awaitItem().autoBackup.wifiOnly)

      viewModel.onLocalBackupRowClick()
      assertEquals(SettingsViewState.Dialog.LocalBackup, awaitItem().dialog)

      viewModel.onExportLocalBackup { writtenJson = it }
      var state = awaitItem()
      while (state.backupBusy || state.dialog != null) {
        state = awaitItem()
      }
      assertEquals("{}", writtenJson)

      viewModel.onImportBackupFileSelected { "{}" }
      state = awaitItem()
      while (state.dialog != SettingsViewState.Dialog.ConfirmBackupRestore) {
        state = awaitItem()
      }
      assertEquals(BackupRestoreMode.MERGE, state.pendingBackupRestore?.selectedMode)

      viewModel.onSelectBackupRestoreMode(BackupRestoreMode.OVERWRITE)
      assertEquals(BackupRestoreMode.OVERWRITE, awaitItem().pendingBackupRestore?.selectedMode)

      viewModel.onConfirmBackupRestore()
      state = awaitItem()
      while (state.backupBusy || state.dialog != null) {
        state = awaitItem()
      }
      assertEquals(BackupRestoreMode.OVERWRITE, backupRepository.lastRestoredMode)
      assertEquals(1, backupRepository.restoreCalls)
    }
  }
}

private class FakeSettingsBackupRepository : BackupRepository {
  var exportResult: BackupExportResult = BackupExportResult("{}", 0, 0, 0, 0)
  var parseResult: Result<ClioBackupSnapshot> = Result.success(ClioBackupSnapshot())
  var previewResult: BackupPreviewInfo = BackupPreviewInfo(1, 0L, 0, 0, 0, 0, 0L)
  var restoreResult: BackupRestoreResult = BackupRestoreResult(0, 0, 0, 0, 0, true)
  var lastRestoredMode: BackupRestoreMode? = null
  var restoreCalls: Int = 0

  override suspend fun createSnapshot(): ClioBackupSnapshot = ClioBackupSnapshot()
  override suspend fun exportBackup(): BackupExportResult = exportResult
  override fun parseSnapshot(json: String): Result<ClioBackupSnapshot> = parseResult
  override fun previewSnapshot(snapshot: ClioBackupSnapshot): BackupPreviewInfo = previewResult
  override suspend fun restoreSnapshot(
    snapshot: ClioBackupSnapshot,
    mode: BackupRestoreMode,
  ): BackupRestoreResult {
    restoreCalls++
    lastRestoredMode = mode
    return restoreResult
  }
  override fun suggestedBackupFileName(epochMs: Long): String = "tingyu-backup-20261225-1700.json"
}

private class FakeSettingsCloudSyncRepository : CloudSyncRepository {
  val state = MutableStateFlow(CloudSyncStatus())
  override val status = state

  override suspend fun selectChannel(channel: CloudSyncChannel) {
    state.value = state.value.copy(activeChannel = channel)
  }
  override suspend fun saveWebDavConfig(serverUrl: String, username: String, password: String, remoteFolder: String) {}
  override suspend fun testWebDavConnection(): CloudConnectionResult = CloudConnectionResult.Success(null, "ok")
  override suspend fun savePocketBaseConfig(serverUrl: String, collectionName: String, email: String) {}
  override suspend fun loginPocketBase(serverUrl: String, collectionName: String, email: String, password: String): PocketBaseAuthResult =
    PocketBaseAuthResult.Failure("noop")
  override suspend fun verifyPocketBaseOtp(mfaId: String, otpId: String, code: String): PocketBaseAuthResult =
    PocketBaseAuthResult.Failure("noop")
  override suspend fun logoutPocketBase() {}
  override suspend fun testPocketBaseConnection(): CloudConnectionResult = CloudConnectionResult.Success(null, "ok")
  override suspend fun syncNow(forceUpload: Boolean): Result<CloudSyncOutcome> =
    Result.success(CloudSyncOutcome(uploaded = true, mergedFromCloud = false, skippedUnchanged = false))
  override suspend fun uploadBackupNow(force: Boolean): Result<CloudSyncOutcome> = syncNow(force)
  override suspend fun listRemoteBackups(): Result<List<CloudBackupItem>> = Result.success(emptyList())
  override suspend fun downloadRemoteSnapshot(item: CloudBackupItem): Result<ClioBackupSnapshot> =
    Result.success(ClioBackupSnapshot())
  override suspend fun markInitialSyncAcknowledged(exportedAtEpochMs: Long, summary: String) {}
  override suspend fun updateAutoBackupConfig(transform: (AutoBackupConfig) -> AutoBackupConfig) {
    state.value = state.value.copy(autoBackupConfig = transform(state.value.autoBackupConfig))
  }
}

private class MemoryUserSettingsRepository : UserSettingsRepository {
  override val themeMode = MutableStateFlow(ThemeMode.FollowSystem)
  override val themeColor = MutableStateFlow(ThemeColor())
  override val darkSchedule = MutableStateFlow(DarkSchedule.Default)
  override val dayPlaybackSkin = MutableStateFlow(DayPlaybackSkin.WarmPaper)
  override val nightPlaybackSkin = MutableStateFlow(NightPlaybackSkin.DeepFogBlue)
  override val lightSurfaceTheme = MutableStateFlow(LightSurfaceTheme.WarmPaper)
  override val darkSurfaceTheme = MutableStateFlow(DarkSurfaceTheme.DeepFogBlue)
  override val playbackCoverMist = MutableStateFlow(false)
  override val accentPalette = MutableStateFlow(AccentPalette.InkBlue)
  override val showAuthor = MutableStateFlow(false)
  override val globalPlaybackSpeed = MutableStateFlow(1.0f)
  override val defaultEqualizer = MutableStateFlow("")
  override val defaultGain = MutableStateFlow(0f)
  override val defaultSkipSilence = MutableStateFlow(false)
  override val autoRewindAmount = MutableStateFlow(10)
  override val rewindTime = MutableStateFlow(20)
  override val fastForwardTime = MutableStateFlow(30)
  override val gridMode = MutableStateFlow(GridMode.GRID)
  override val sleepTimerPreference = MutableStateFlow(SleepTimerPreference.Default)
  override val analyticsConsent = MutableStateFlow(false)
  override val openLastBookOnStartup = MutableStateFlow(false)
  override val playbackBackgroundStyle = MutableStateFlow(PlaybackBackgroundStyle.Solid)
  override val backButtonBehavior = MutableStateFlow(BackButtonBehavior.BookOverview)
  override val endOfBookBehavior = MutableStateFlow(EndOfBookBehavior.DoNothing)
  override val developerMenuUnlocked = MutableStateFlow(false)
  override val onlineCoverEnabled = MutableStateFlow(false)
  override val completionThreshold = MutableStateFlow(30)
  override val hideActiveBookInOverview = MutableStateFlow(true)
  override val rememberSelectedCategory = MutableStateFlow(false)
  override val lastSelectedCategory = MutableStateFlow<String?>(null)

  override suspend fun setThemeMode(themeMode: ThemeMode) {
    this.themeMode.value = themeMode
  }

  override suspend fun setThemeColor(themeColor: ThemeColor) {
    this.themeColor.value = themeColor
  }

  override suspend fun setDarkSchedule(schedule: DarkSchedule) {
    this.darkSchedule.value = schedule
  }

  override suspend fun setDayPlaybackSkin(skin: DayPlaybackSkin) {
    this.dayPlaybackSkin.value = skin
  }

  override suspend fun setNightPlaybackSkin(skin: NightPlaybackSkin) {
    this.nightPlaybackSkin.value = skin
  }

  override suspend fun setLightSurfaceTheme(theme: LightSurfaceTheme) {
    this.lightSurfaceTheme.value = theme
  }

  override suspend fun setDarkSurfaceTheme(theme: DarkSurfaceTheme) {
    this.darkSurfaceTheme.value = theme
  }

  override suspend fun setPlaybackCoverMist(enabled: Boolean) {
    this.playbackCoverMist.value = enabled
  }

  override suspend fun setAccentPalette(palette: AccentPalette) {
    this.accentPalette.value = palette
  }

  override suspend fun setShowAuthor(show: Boolean) {
    this.showAuthor.value = show
  }

  override suspend fun setGlobalPlaybackSpeed(speed: Float) {
    this.globalPlaybackSpeed.value = speed
  }

  override suspend fun setDefaultEqualizer(serialized: String) {
    this.defaultEqualizer.value = serialized
  }

  override suspend fun setDefaultGain(gain: Float) {
    this.defaultGain.value = gain
  }

  override suspend fun setDefaultSkipSilence(skipSilence: Boolean) {
    this.defaultSkipSilence.value = skipSilence
  }

  override suspend fun setAutoRewindAmount(seconds: Int) {
    this.autoRewindAmount.value = seconds
  }

  override suspend fun setRewindTime(seconds: Int) {
    this.rewindTime.value = seconds
  }

  override suspend fun setFastForwardTime(seconds: Int) {
    this.fastForwardTime.value = seconds
  }

  override suspend fun setGridMode(gridMode: GridMode) {
    this.gridMode.value = gridMode
  }

  override suspend fun setSleepTimerPreference(preference: SleepTimerPreference) {
    this.sleepTimerPreference.value = preference
  }

  override suspend fun setAnalyticsConsent(enabled: Boolean) {
    this.analyticsConsent.value = enabled
  }

  override suspend fun setOpenLastBookOnStartup(enabled: Boolean) {
    this.openLastBookOnStartup.value = enabled
  }

  override suspend fun setPlaybackBackgroundStyle(style: PlaybackBackgroundStyle) {
    this.playbackBackgroundStyle.value = style
  }

  override suspend fun setBackButtonBehavior(behavior: BackButtonBehavior) {
    this.backButtonBehavior.value = behavior
  }

  override suspend fun setEndOfBookBehavior(behavior: EndOfBookBehavior) {
    this.endOfBookBehavior.value = behavior
  }

  override suspend fun setDeveloperMenuUnlocked(unlocked: Boolean) {
    this.developerMenuUnlocked.value = unlocked
  }

  override suspend fun setOnlineCoverEnabled(enabled: Boolean) {
    this.onlineCoverEnabled.value = enabled
  }

  override suspend fun setCompletionThreshold(seconds: Int) {
    this.completionThreshold.value = seconds
  }

  override suspend fun setHideActiveBookInOverview(hide: Boolean) {
    this.hideActiveBookInOverview.value = hide
  }

  override suspend fun setRememberSelectedCategory(remember: Boolean) {
    this.rememberSelectedCategory.value = remember
  }

  override suspend fun setLastSelectedCategory(category: String?) {
    this.lastSelectedCategory.value = category
  }
}
