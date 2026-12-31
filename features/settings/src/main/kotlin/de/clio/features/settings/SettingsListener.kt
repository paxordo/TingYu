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
import de.clio.core.data.ThemeMode
import de.clio.core.data.backup.AutoBackupFrequency
import de.clio.core.data.backup.BackupRestoreMode
import java.time.LocalTime

interface SettingsListener {
  fun close()
  fun onThemeModeRowClick()
  fun onDarkScheduleRowClick()
  fun onDayPlaybackSkinRowClick()
  fun onNightPlaybackSkinRowClick()
  fun onLightSurfaceThemeRowClick()
  fun onDarkSurfaceThemeRowClick()
  fun togglePlaybackCoverMist()
  fun onAccentPaletteRowClick()
  fun toggleShowAuthor()
  fun onAppLanguageRowClick()
  fun setAppLanguage(option: AppLanguageOption)
  fun onOpenGitHubClick()
  fun onSeekAmountsRowClick()
  fun onGlobalSpeedRowClick()
  fun onAudioTuningRowClick()
  fun onRemoteLibraryRowClick()
  fun onLocalBackupRowClick()
  fun onCloudBackupRowClick()
  fun onAutoBackupRowClick()
  fun setAutoBackupEnabled(enabled: Boolean)
  fun setAutoBackupFrequency(frequency: AutoBackupFrequency)
  fun setAutoBackupWifiOnly(wifiOnly: Boolean)
  fun retryAutoBackupNow()
  fun onClearStatisticsRowClick()
  fun onConfirmClearStatistics()
  fun suggestedBackupFileName(): String
  fun onExportLocalBackup(writeJson: suspend (String) -> Unit)
  fun onImportBackupFileSelected(readJson: suspend () -> String)
  fun onSelectBackupRestoreMode(mode: BackupRestoreMode)
  fun onConfirmBackupRestore()
  fun onBackupRowClick()
  fun onPlaybackBackgroundStyleRowClick()
  fun onBackButtonBehaviorRowClick()
  fun onEndOfBookBehaviorRowClick()
  fun onCompletionThresholdRowClick()
  fun setThemeMode(themeMode: ThemeMode)
  fun setDarkSchedule(schedule: DarkSchedule)
  fun setDayPlaybackSkin(skin: DayPlaybackSkin)
  fun setNightPlaybackSkin(skin: NightPlaybackSkin)
  fun setLightSurfaceTheme(theme: LightSurfaceTheme)
  fun setDarkSurfaceTheme(theme: DarkSurfaceTheme)
  fun setAccentPalette(palette: AccentPalette)
  fun setGlobalPlaybackSpeed(speed: Float)
  fun setAudioSkipSilence(enabled: Boolean)
  fun setAudioGain(gainDb: Float)
  fun setAudioEqualizerBand(
    index: Int,
    gainDb: Int,
  )
  fun setAudioEqualizerPreset(setting: EqualizerSetting)
  fun resetAudioEqualizer()
  fun setCustomThemeHex(hex: String)
  fun setCustomTheme(
    hex: String,
    hue: Int,
  ) = setCustomThemeHex(hex)
  fun setPlaybackBackgroundStyle(style: PlaybackBackgroundStyle)
  fun setBackButtonBehavior(behavior: BackButtonBehavior)
  fun setEndOfBookBehavior(behavior: EndOfBookBehavior)
  fun completionThresholdChanged(seconds: Int)
  fun toggleGrid()
  fun toggleHideActiveBookInOverview()
  fun toggleRememberSelectedCategory()
  fun rewindAmountChanged(seconds: Int)
  fun onRewindRowClick()
  fun fastForwardAmountChanged(seconds: Int)
  fun onFastForwardRowClick()
  fun autoRewindAmountChang(seconds: Int)
  fun onAutoRewindRowClick()
  fun dismissDialog()
  fun getSupport()
  fun suggestIdea()
  fun openBugReport()
  fun openTranslations()
  fun openFaq()
  fun openSupportVoice()
  fun setAutoSleepTimer(checked: Boolean)
  fun setAutoSleepTimerStart(time: LocalTime)
  fun setAutoSleepTimerEnd(time: LocalTime)
  fun toggleAnalytics()
  fun toggleOpenLastBookOnStartup()
  fun toggleOnlineCover()
  fun openFolderPicker()
  fun onAppVersionClick()
  fun openDeveloperMenu()
  fun openStatistics()
  fun openPlayerControlsSettings()

  companion object {
    fun noop() = object : SettingsListener {
      override fun close() {}
      override fun onThemeModeRowClick() {}
      override fun onDarkScheduleRowClick() {}
      override fun onDayPlaybackSkinRowClick() {}
      override fun onNightPlaybackSkinRowClick() {}
      override fun onLightSurfaceThemeRowClick() {}
      override fun onDarkSurfaceThemeRowClick() {}
      override fun togglePlaybackCoverMist() {}
      override fun onAccentPaletteRowClick() {}
      override fun toggleShowAuthor() {}
      override fun onAppLanguageRowClick() {}
      override fun setAppLanguage(option: AppLanguageOption) {}
      override fun onOpenGitHubClick() {}
      override fun onSeekAmountsRowClick() {}
      override fun onGlobalSpeedRowClick() {}
      override fun onAudioTuningRowClick() {}
      override fun onRemoteLibraryRowClick() {}
      override fun onLocalBackupRowClick() {}
      override fun onCloudBackupRowClick() {}
      override fun onAutoBackupRowClick() {}
      override fun setAutoBackupEnabled(enabled: Boolean) {}
      override fun setAutoBackupFrequency(frequency: AutoBackupFrequency) {}
      override fun setAutoBackupWifiOnly(wifiOnly: Boolean) {}
      override fun retryAutoBackupNow() {}
      override fun onClearStatisticsRowClick() {}
      override fun onConfirmClearStatistics() {}
      override fun suggestedBackupFileName(): String = "tingyu-backup.json"
      override fun onExportLocalBackup(writeJson: suspend (String) -> Unit) {}
      override fun onImportBackupFileSelected(readJson: suspend () -> String) {}
      override fun onSelectBackupRestoreMode(mode: BackupRestoreMode) {}
      override fun onConfirmBackupRestore() {}
      override fun onBackupRowClick() {}
      override fun onPlaybackBackgroundStyleRowClick() {}
      override fun onBackButtonBehaviorRowClick() {}
      override fun onEndOfBookBehaviorRowClick() {}
      override fun onCompletionThresholdRowClick() {}
      override fun setThemeMode(themeMode: ThemeMode) {}
      override fun setDarkSchedule(schedule: DarkSchedule) {}
      override fun setDayPlaybackSkin(skin: DayPlaybackSkin) {}
      override fun setNightPlaybackSkin(skin: NightPlaybackSkin) {}
      override fun setLightSurfaceTheme(theme: LightSurfaceTheme) {}
      override fun setDarkSurfaceTheme(theme: DarkSurfaceTheme) {}
      override fun setAccentPalette(palette: AccentPalette) {}
      override fun setGlobalPlaybackSpeed(speed: Float) {}
      override fun setAudioSkipSilence(enabled: Boolean) {}
      override fun setAudioGain(gainDb: Float) {}
      override fun setAudioEqualizerBand(
        index: Int,
        gainDb: Int,
      ) {}
      override fun setAudioEqualizerPreset(setting: EqualizerSetting) {}
      override fun resetAudioEqualizer() {}
      override fun setCustomThemeHex(hex: String) {}
      override fun setPlaybackBackgroundStyle(style: PlaybackBackgroundStyle) {}
      override fun setBackButtonBehavior(behavior: BackButtonBehavior) {}
      override fun setEndOfBookBehavior(behavior: EndOfBookBehavior) {}
      override fun completionThresholdChanged(seconds: Int) {}
      override fun toggleGrid() {}
      override fun toggleHideActiveBookInOverview() {}
      override fun toggleRememberSelectedCategory() {}
      override fun rewindAmountChanged(seconds: Int) {}
      override fun onRewindRowClick() {}
      override fun fastForwardAmountChanged(seconds: Int) {}
      override fun onFastForwardRowClick() {}
      override fun autoRewindAmountChang(seconds: Int) {}
      override fun onAutoRewindRowClick() {}
      override fun dismissDialog() {}
      override fun getSupport() {}
      override fun suggestIdea() {}
      override fun openBugReport() {}
      override fun openTranslations() {}
      override fun openFaq() {}
      override fun openSupportVoice() {}
      override fun setAutoSleepTimer(checked: Boolean) {}
      override fun setAutoSleepTimerStart(time: LocalTime) {}
      override fun setAutoSleepTimerEnd(time: LocalTime) {}
      override fun toggleAnalytics() {}
      override fun toggleOpenLastBookOnStartup() {}
      override fun toggleOnlineCover() {}
      override fun openFolderPicker() {}
      override fun onAppVersionClick() {}
      override fun openDeveloperMenu() {}
      override fun openStatistics() {}
      override fun openPlayerControlsSettings() {}
    }
  }
}
