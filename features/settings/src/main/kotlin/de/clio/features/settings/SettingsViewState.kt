package de.clio.features.settings

import de.clio.core.common.AppLanguageOption
import de.clio.core.data.AccentPalette
import de.clio.core.data.BackButtonBehavior
import de.clio.core.data.DarkSchedule
import de.clio.core.data.DarkSurfaceTheme
import de.clio.core.data.DayPlaybackSkin
import de.clio.core.data.EndOfBookBehavior
import de.clio.core.data.EqualizerSetting
import de.clio.core.data.LightSurfaceTheme
import de.clio.core.data.NightPlaybackSkin
import de.clio.core.data.PlaybackBackgroundStyle
import de.clio.core.data.ThemeColor
import de.clio.core.data.ThemeMode
import de.clio.core.data.backup.AutoBackupFrequency
import de.clio.core.data.backup.BackupRestoreMode
import de.clio.core.data.backup.CloudSyncChannel
import java.time.LocalTime

data class SettingsViewState(
  val themeMode: ThemeMode,
  val customThemeColor: ThemeColor,
  val darkSchedule: DarkSchedule = DarkSchedule.Default,
  val dayPlaybackSkin: DayPlaybackSkin = DayPlaybackSkin.WarmPaper,
  val nightPlaybackSkin: NightPlaybackSkin = NightPlaybackSkin.DeepFogBlue,
  val lightSurfaceTheme: LightSurfaceTheme = LightSurfaceTheme.WarmPaper,
  val darkSurfaceTheme: DarkSurfaceTheme = DarkSurfaceTheme.DeepFogBlue,
  val playbackCoverMist: Boolean = false,
  val accentPalette: AccentPalette = AccentPalette.InkBlue,
  val showAuthor: Boolean = false,
  val appLanguage: AppLanguageOption = AppLanguageOption.FollowSystem,
  val globalPlaybackSpeed: Float = 1.0f,
  val audioTuning: AudioTuningViewState = AudioTuningViewState(),
  val backupBusy: Boolean = false,
  val pendingBackupRestore: PendingBackupRestoreViewState? = null,
  val cloudSync: CloudSyncSummaryViewState = CloudSyncSummaryViewState(),
  val autoBackup: AutoBackupViewState = AutoBackupViewState(),
  val playbackBackgroundStyle: PlaybackBackgroundStyle,
  val backButtonBehavior: BackButtonBehavior,
  val endOfBookBehavior: EndOfBookBehavior,
  val completionThresholdInSeconds: Int,
  val hideActiveBookInOverview: Boolean,
  val rememberSelectedCategory: Boolean,
  val rewindTimeInSeconds: Int,
  val fastForwardTimeInSeconds: Int,
  val autoRewindInSeconds: Int,
  val appVersion: String,
  val dialog: Dialog?,
  val useGrid: Boolean,
  val autoSleepTimer: AutoSleepTimerViewState,
  val showAnalyticSetting: Boolean,
  val analyticsEnabled: Boolean,
  val openLastBookOnStartup: Boolean,
  val onlineCoverEnabled: Boolean,
  val showDeveloperMenu: Boolean,
  val showSupportDevelopment: Boolean,
  val kioskMode: Boolean,
) {

  enum class Dialog {
    AutoRewindAmount,
    RewindTime,
    FastForwardTime,
    SeekAmounts,
    Theme,
    DarkSchedule,
    DayPlaybackSkin,
    NightPlaybackSkin,
    LightSurfaceTheme,
    DarkSurfaceTheme,
    AccentPalette,
    AppLanguage,
    GlobalSpeed,
    AudioTuning,
    RemoteLibraryInfo,
    LocalBackup,
    AutoBackup,
    ConfirmBackupRestore,
    ConfirmClearStatistics,
    CloudBackupPending,
    BackupComingSoon,
    BackgroundStyle,
    BackButtonBehavior,
    EndOfBookBehavior,
    CompletionThreshold,
  }

  data class PendingBackupRestoreViewState(
    val exportedAtFormatted: String,
    val booksCount: Int,
    val bookmarksCount: Int,
    val totalListeningFormatted: String,
    val selectedMode: BackupRestoreMode = BackupRestoreMode.MERGE,
  )

  data class CloudSyncSummaryViewState(
    val activeChannel: CloudSyncChannel = CloudSyncChannel.NONE,
    val isReady: Boolean = false,
    val pocketBaseConfiguredButLoggedOut: Boolean = false,
  )

  data class AutoBackupViewState(
    val enabled: Boolean = false,
    val frequency: AutoBackupFrequency = AutoBackupFrequency.AFTER_LISTENING,
    val wifiOnly: Boolean = true,
    val lastSuccessFormatted: String = "",
    val lastError: String? = null,
    val retrying: Boolean = false,
  )

  data class AudioTuningViewState(
    val activeBookTitle: String? = null,
    val skipSilence: Boolean = false,
    val gainDb: Float = 0f,
    val equalizerBands: List<Int> = EqualizerSetting.Flat.bands,
  ) {
    val isCustomized: Boolean
      get() = skipSilence || gainDb > 0.05f || !EqualizerSetting(equalizerBands).isFlat
  }

  companion object {
    fun preview(): SettingsViewState {
      return SettingsViewState(
        themeMode = ThemeMode.FollowSystem,
        customThemeColor = ThemeColor(),
        darkSchedule = DarkSchedule.Default,
        dayPlaybackSkin = DayPlaybackSkin.WarmPaper,
        nightPlaybackSkin = NightPlaybackSkin.DeepFogBlue,
        accentPalette = AccentPalette.InkBlue,
        showAuthor = false,
        globalPlaybackSpeed = 1.25f,
        audioTuning = AudioTuningViewState(activeBookTitle = "示例有声书"),
        playbackBackgroundStyle = PlaybackBackgroundStyle.Solid,
        backButtonBehavior = BackButtonBehavior.BookOverview,
        endOfBookBehavior = EndOfBookBehavior.DoNothing,
        completionThresholdInSeconds = 30,
        hideActiveBookInOverview = true,
        rememberSelectedCategory = false,
        rewindTimeInSeconds = 20,
        fastForwardTimeInSeconds = 30,
        autoRewindInSeconds = 2,
        dialog = null,
        appVersion = "2.0.0",
        useGrid = true,
        autoSleepTimer = AutoSleepTimerViewState.preview(),
        analyticsEnabled = false,
        openLastBookOnStartup = false,
        onlineCoverEnabled = false,
        showAnalyticSetting = false,
        showDeveloperMenu = false,
        showSupportDevelopment = false,
        kioskMode = false,
      )
    }
  }

  data class AutoSleepTimerViewState(
    val enabled: Boolean,
    val startTime: LocalTime,
    val endTime: LocalTime,
  ) {
    companion object {
      fun preview(): AutoSleepTimerViewState {
        return AutoSleepTimerViewState(
          enabled = false,
          startTime = LocalTime.of(22, 0),
          endTime = LocalTime.of(6, 0),
        )
      }
    }
  }
}
