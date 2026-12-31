package de.clio.core.data.repo

import de.clio.core.data.AccentPalette
import de.clio.core.data.BackButtonBehavior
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
import de.clio.core.data.sleeptimer.SleepTimerPreference
import kotlinx.coroutines.flow.StateFlow

public interface UserSettingsRepository {
  public val themeMode: StateFlow<ThemeMode>
  public val themeColor: StateFlow<ThemeColor>
  public val darkSchedule: StateFlow<DarkSchedule>
  public val dayPlaybackSkin: StateFlow<DayPlaybackSkin>
  public val nightPlaybackSkin: StateFlow<NightPlaybackSkin>
  public val lightSurfaceTheme: StateFlow<LightSurfaceTheme>
  public val darkSurfaceTheme: StateFlow<DarkSurfaceTheme>
  public val playbackCoverMist: StateFlow<Boolean>
  public val accentPalette: StateFlow<AccentPalette>
  public val showAuthor: StateFlow<Boolean>
  public val globalPlaybackSpeed: StateFlow<Float>
  public val defaultEqualizer: StateFlow<String>
  public val defaultGain: StateFlow<Float>
  public val defaultSkipSilence: StateFlow<Boolean>
  public val autoRewindAmount: StateFlow<Int>
  public val rewindTime: StateFlow<Int>
  public val fastForwardTime: StateFlow<Int>
  public val gridMode: StateFlow<GridMode>
  public val sleepTimerPreference: StateFlow<SleepTimerPreference>
  public val analyticsConsent: StateFlow<Boolean>
  public val openLastBookOnStartup: StateFlow<Boolean>
  public val playbackBackgroundStyle: StateFlow<PlaybackBackgroundStyle>
  public val backButtonBehavior: StateFlow<BackButtonBehavior>
  public val endOfBookBehavior: StateFlow<EndOfBookBehavior>
  public val developerMenuUnlocked: StateFlow<Boolean>
  public val onlineCoverEnabled: StateFlow<Boolean>
  public val completionThreshold: StateFlow<Int>
  public val hideActiveBookInOverview: StateFlow<Boolean>
  public val rememberSelectedCategory: StateFlow<Boolean>
  public val lastSelectedCategory: StateFlow<String?>

  public suspend fun setThemeMode(themeMode: ThemeMode)
  public suspend fun setThemeColor(themeColor: ThemeColor)
  public suspend fun setDarkSchedule(schedule: DarkSchedule)
  public suspend fun setDayPlaybackSkin(skin: DayPlaybackSkin)
  public suspend fun setNightPlaybackSkin(skin: NightPlaybackSkin)
  public suspend fun setLightSurfaceTheme(theme: LightSurfaceTheme)
  public suspend fun setDarkSurfaceTheme(theme: DarkSurfaceTheme)
  public suspend fun setPlaybackCoverMist(enabled: Boolean)
  public suspend fun setAccentPalette(palette: AccentPalette)
  public suspend fun setShowAuthor(show: Boolean)
  public suspend fun setGlobalPlaybackSpeed(speed: Float)
  public suspend fun setDefaultEqualizer(serialized: String)
  public suspend fun setDefaultGain(gain: Float)
  public suspend fun setDefaultSkipSilence(skipSilence: Boolean)
  public suspend fun setAutoRewindAmount(seconds: Int)
  public suspend fun setRewindTime(seconds: Int)
  public suspend fun setFastForwardTime(seconds: Int)
  public suspend fun setGridMode(gridMode: GridMode)
  public suspend fun setSleepTimerPreference(preference: SleepTimerPreference)
  public suspend fun setAnalyticsConsent(enabled: Boolean)
  public suspend fun setOpenLastBookOnStartup(enabled: Boolean)
  public suspend fun setPlaybackBackgroundStyle(style: PlaybackBackgroundStyle)
  public suspend fun setBackButtonBehavior(behavior: BackButtonBehavior)
  public suspend fun setEndOfBookBehavior(behavior: EndOfBookBehavior)
  public suspend fun setDeveloperMenuUnlocked(unlocked: Boolean)
  public suspend fun setOnlineCoverEnabled(enabled: Boolean)
  public suspend fun setCompletionThreshold(seconds: Int)
  public suspend fun setHideActiveBookInOverview(hide: Boolean)
  public suspend fun setRememberSelectedCategory(remember: Boolean)
  public suspend fun setLastSelectedCategory(category: String?)
}
