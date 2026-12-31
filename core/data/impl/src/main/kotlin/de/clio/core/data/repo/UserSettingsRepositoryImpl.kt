package de.clio.core.data.repo

import androidx.datastore.core.DataStore
import de.clio.core.common.DispatcherProvider
import de.clio.core.common.MainScope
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
import de.clio.core.data.store.AccentPaletteStore
import de.clio.core.data.store.AnalyticsConsentStore
import de.clio.core.data.store.AutoRewindAmountStore
import de.clio.core.data.store.BackButtonBehaviorStore
import de.clio.core.data.store.CompletionThresholdStore
import de.clio.core.data.store.DarkScheduleStore
import de.clio.core.data.store.DarkSurfaceThemeStore
import de.clio.core.data.store.DayPlaybackSkinStore
import de.clio.core.data.store.DefaultEqualizerStore
import de.clio.core.data.store.DefaultGainStore
import de.clio.core.data.store.DefaultSkipSilenceStore
import de.clio.core.data.store.DeveloperMenuUnlockedStore
import de.clio.core.data.store.EndOfBookBehaviorStore
import de.clio.core.data.store.FastForwardTimeStore
import de.clio.core.data.store.GlobalPlaybackSpeedStore
import de.clio.core.data.store.GridModeStore
import de.clio.core.data.store.HideActiveBookInOverviewStore
import de.clio.core.data.store.LastSelectedCategoryStore
import de.clio.core.data.store.LightSurfaceThemeStore
import de.clio.core.data.store.NightPlaybackSkinStore
import de.clio.core.data.store.OnlineCoverEnabledStore
import de.clio.core.data.store.OpenLastBookOnStartupStore
import de.clio.core.data.store.PlaybackBackgroundStyleStore
import de.clio.core.data.store.PlaybackCoverMistStore
import de.clio.core.data.store.RememberSelectedCategoryStore
import de.clio.core.data.store.RewindTimeStore
import de.clio.core.data.store.ShowAuthorStore
import de.clio.core.data.store.SleepTimerPreferenceStore
import de.clio.core.data.store.ThemeColorStore
import de.clio.core.data.store.ThemeModeStore
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.ContributesBinding
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn

@ContributesBinding(AppScope::class)
@SingleIn(AppScope::class)
@Inject
public class UserSettingsRepositoryImpl(
  @ThemeModeStore
  private val themeModeStore: DataStore<ThemeMode>,
  @ThemeColorStore
  private val themeColorStore: DataStore<ThemeColor>,
  @DarkScheduleStore
  private val darkScheduleStore: DataStore<DarkSchedule>,
  @DayPlaybackSkinStore
  private val dayPlaybackSkinStore: DataStore<DayPlaybackSkin>,
  @NightPlaybackSkinStore
  private val nightPlaybackSkinStore: DataStore<NightPlaybackSkin>,
  @LightSurfaceThemeStore
  private val lightSurfaceThemeStore: DataStore<LightSurfaceTheme>,
  @DarkSurfaceThemeStore
  private val darkSurfaceThemeStore: DataStore<DarkSurfaceTheme>,
  @PlaybackCoverMistStore
  private val playbackCoverMistStore: DataStore<Boolean>,
  @AccentPaletteStore
  private val accentPaletteStore: DataStore<AccentPalette>,
  @ShowAuthorStore
  private val showAuthorStore: DataStore<Boolean>,
  @GlobalPlaybackSpeedStore
  private val globalPlaybackSpeedStore: DataStore<Float>,
  @DefaultEqualizerStore
  private val defaultEqualizerStore: DataStore<String>,
  @DefaultGainStore
  private val defaultGainStore: DataStore<Float>,
  @DefaultSkipSilenceStore
  private val defaultSkipSilenceStore: DataStore<Boolean>,
  @AutoRewindAmountStore
  private val autoRewindAmountStore: DataStore<Int>,
  @RewindTimeStore
  private val rewindTimeStore: DataStore<Int>,
  @FastForwardTimeStore
  private val fastForwardTimeStore: DataStore<Int>,
  @GridModeStore
  private val gridModeStore: DataStore<GridMode>,
  @SleepTimerPreferenceStore
  private val sleepTimerPreferenceStore: DataStore<SleepTimerPreference>,
  @AnalyticsConsentStore
  private val analyticsConsentStore: DataStore<Boolean>,
  @OpenLastBookOnStartupStore
  private val openLastBookOnStartupStore: DataStore<Boolean>,
  @OnlineCoverEnabledStore
  private val onlineCoverEnabledStore: DataStore<Boolean>,
  @PlaybackBackgroundStyleStore
  private val playbackBackgroundStyleStore: DataStore<PlaybackBackgroundStyle>,
  @BackButtonBehaviorStore
  private val backButtonBehaviorStore: DataStore<BackButtonBehavior>,
  @EndOfBookBehaviorStore
  private val endOfBookBehaviorStore: DataStore<EndOfBookBehavior>,
  @CompletionThresholdStore
  private val completionThresholdStore: DataStore<Int>,
  @HideActiveBookInOverviewStore
  private val hideActiveBookInOverviewStore: DataStore<Boolean>,
  @DeveloperMenuUnlockedStore
  private val developerMenuUnlockedStore: DataStore<Boolean>,
  @RememberSelectedCategoryStore
  private val rememberSelectedCategoryStore: DataStore<Boolean>,
  @LastSelectedCategoryStore
  private val lastSelectedCategoryStore: DataStore<String?>,
  dispatcherProvider: DispatcherProvider = DispatcherProvider(),
) : UserSettingsRepository {

  private val scope: CoroutineScope = MainScope(dispatcherProvider)

  override val themeMode: StateFlow<ThemeMode> = themeModeStore.data
    .stateIn(scope, SharingStarted.Eagerly, ThemeMode.FollowSystem)

  override val themeColor: StateFlow<ThemeColor> = themeColorStore.data
    .stateIn(scope, SharingStarted.Eagerly, ThemeColor())

  override val darkSchedule: StateFlow<DarkSchedule> = darkScheduleStore.data
    .stateIn(scope, SharingStarted.Eagerly, DarkSchedule.Default)

  override val dayPlaybackSkin: StateFlow<DayPlaybackSkin> = dayPlaybackSkinStore.data
    .stateIn(scope, SharingStarted.Eagerly, DayPlaybackSkin.WarmPaper)

  override val nightPlaybackSkin: StateFlow<NightPlaybackSkin> = nightPlaybackSkinStore.data
    .stateIn(scope, SharingStarted.Eagerly, NightPlaybackSkin.DeepFogBlue)

  override val lightSurfaceTheme: StateFlow<LightSurfaceTheme> = lightSurfaceThemeStore.data
    .stateIn(scope, SharingStarted.Eagerly, LightSurfaceTheme.WarmPaper)

  override val darkSurfaceTheme: StateFlow<DarkSurfaceTheme> = darkSurfaceThemeStore.data
    .stateIn(scope, SharingStarted.Eagerly, DarkSurfaceTheme.DeepFogBlue)

  override val playbackCoverMist: StateFlow<Boolean> = playbackCoverMistStore.data
    .stateIn(scope, SharingStarted.Eagerly, false)

  override val accentPalette: StateFlow<AccentPalette> = accentPaletteStore.data
    .stateIn(scope, SharingStarted.Eagerly, AccentPalette.InkBlue)

  override val showAuthor: StateFlow<Boolean> = showAuthorStore.data
    .stateIn(scope, SharingStarted.Eagerly, false)

  override val globalPlaybackSpeed: StateFlow<Float> = globalPlaybackSpeedStore.data
    .stateIn(scope, SharingStarted.Eagerly, 1.0f)

  override val defaultEqualizer: StateFlow<String> = defaultEqualizerStore.data
    .stateIn(scope, SharingStarted.Eagerly, "")

  override val defaultGain: StateFlow<Float> = defaultGainStore.data
    .stateIn(scope, SharingStarted.Eagerly, 0f)

  override val defaultSkipSilence: StateFlow<Boolean> = defaultSkipSilenceStore.data
    .stateIn(scope, SharingStarted.Eagerly, false)

  override val autoRewindAmount: StateFlow<Int> = autoRewindAmountStore.data
    .stateIn(scope, SharingStarted.Eagerly, 2)

  override val rewindTime: StateFlow<Int> = rewindTimeStore.data
    .stateIn(scope, SharingStarted.Eagerly, 20)

  override val fastForwardTime: StateFlow<Int> = fastForwardTimeStore.data
    .stateIn(scope, SharingStarted.Eagerly, 30)

  override val gridMode: StateFlow<GridMode> = gridModeStore.data
    .stateIn(scope, SharingStarted.Eagerly, GridMode.FOLLOW_DEVICE)

  override val sleepTimerPreference: StateFlow<SleepTimerPreference> = sleepTimerPreferenceStore.data
    .stateIn(scope, SharingStarted.Eagerly, SleepTimerPreference.Default)

  override val analyticsConsent: StateFlow<Boolean> = analyticsConsentStore.data
    .stateIn(scope, SharingStarted.Eagerly, false)

  override val openLastBookOnStartup: StateFlow<Boolean> = openLastBookOnStartupStore.data
    .stateIn(scope, SharingStarted.Eagerly, false)

  override val playbackBackgroundStyle: StateFlow<PlaybackBackgroundStyle> = playbackBackgroundStyleStore.data
    .stateIn(scope, SharingStarted.Eagerly, PlaybackBackgroundStyle.Solid)

  override val backButtonBehavior: StateFlow<BackButtonBehavior> = backButtonBehaviorStore.data
    .stateIn(scope, SharingStarted.Eagerly, BackButtonBehavior.BookOverview)

  override val endOfBookBehavior: StateFlow<EndOfBookBehavior> = endOfBookBehaviorStore.data
    .stateIn(scope, SharingStarted.Eagerly, EndOfBookBehavior.DoNothing)

  override val developerMenuUnlocked: StateFlow<Boolean> = developerMenuUnlockedStore.data
    .stateIn(scope, SharingStarted.Eagerly, false)

  override val completionThreshold: StateFlow<Int> = completionThresholdStore.data
    .stateIn(scope, SharingStarted.Eagerly, 30)

  override val hideActiveBookInOverview: StateFlow<Boolean> = hideActiveBookInOverviewStore.data
    .stateIn(scope, SharingStarted.Eagerly, true)

  override val onlineCoverEnabled: StateFlow<Boolean> = onlineCoverEnabledStore.data
    .stateIn(scope, SharingStarted.Eagerly, false)

  override val rememberSelectedCategory: StateFlow<Boolean> = rememberSelectedCategoryStore.data
    .stateIn(scope, SharingStarted.Eagerly, false)

  override val lastSelectedCategory: StateFlow<String?> = lastSelectedCategoryStore.data
    .stateIn(scope, SharingStarted.Eagerly, null)

  override suspend fun setThemeMode(themeMode: ThemeMode) {
    themeModeStore.updateData { themeMode }
  }

  override suspend fun setThemeColor(themeColor: ThemeColor) {
    themeColorStore.updateData { themeColor }
  }

  override suspend fun setDarkSchedule(schedule: DarkSchedule) {
    darkScheduleStore.updateData { schedule }
  }

  override suspend fun setDayPlaybackSkin(skin: DayPlaybackSkin) {
    dayPlaybackSkinStore.updateData { skin }
  }

  override suspend fun setNightPlaybackSkin(skin: NightPlaybackSkin) {
    nightPlaybackSkinStore.updateData { skin }
  }

  override suspend fun setLightSurfaceTheme(theme: LightSurfaceTheme) {
    lightSurfaceThemeStore.updateData { theme }
  }

  override suspend fun setDarkSurfaceTheme(theme: DarkSurfaceTheme) {
    darkSurfaceThemeStore.updateData { theme }
  }

  override suspend fun setPlaybackCoverMist(enabled: Boolean) {
    playbackCoverMistStore.updateData { enabled }
  }

  override suspend fun setAccentPalette(palette: AccentPalette) {
    accentPaletteStore.updateData { palette }
  }

  override suspend fun setShowAuthor(show: Boolean) {
    showAuthorStore.updateData { show }
  }

  override suspend fun setGlobalPlaybackSpeed(speed: Float) {
    globalPlaybackSpeedStore.updateData { speed.coerceIn(0.5f, 3.0f) }
  }

  override suspend fun setDefaultEqualizer(serialized: String) {
    defaultEqualizerStore.updateData { serialized }
  }

  override suspend fun setDefaultGain(gain: Float) {
    defaultGainStore.updateData { gain }
  }

  override suspend fun setDefaultSkipSilence(skipSilence: Boolean) {
    defaultSkipSilenceStore.updateData { skipSilence }
  }

  override suspend fun setAutoRewindAmount(seconds: Int) {
    autoRewindAmountStore.updateData { seconds }
  }

  override suspend fun setRewindTime(seconds: Int) {
    rewindTimeStore.updateData { seconds }
  }

  override suspend fun setFastForwardTime(seconds: Int) {
    fastForwardTimeStore.updateData { seconds }
  }

  override suspend fun setGridMode(gridMode: GridMode) {
    gridModeStore.updateData { gridMode }
  }

  override suspend fun setSleepTimerPreference(preference: SleepTimerPreference) {
    sleepTimerPreferenceStore.updateData { preference }
  }

  override suspend fun setAnalyticsConsent(enabled: Boolean) {
    analyticsConsentStore.updateData { enabled }
  }

  override suspend fun setOpenLastBookOnStartup(enabled: Boolean) {
    openLastBookOnStartupStore.updateData { enabled }
  }

  override suspend fun setPlaybackBackgroundStyle(style: PlaybackBackgroundStyle) {
    playbackBackgroundStyleStore.updateData { style }
  }

  override suspend fun setBackButtonBehavior(behavior: BackButtonBehavior) {
    backButtonBehaviorStore.updateData { behavior }
  }

  override suspend fun setEndOfBookBehavior(behavior: EndOfBookBehavior) {
    endOfBookBehaviorStore.updateData { behavior }
  }

  override suspend fun setDeveloperMenuUnlocked(unlocked: Boolean) {
    developerMenuUnlockedStore.updateData { unlocked }
  }

  override suspend fun setOnlineCoverEnabled(enabled: Boolean) {
    onlineCoverEnabledStore.updateData { enabled }
  }

  override suspend fun setCompletionThreshold(seconds: Int) {
    completionThresholdStore.updateData { seconds }
  }

  override suspend fun setHideActiveBookInOverview(hide: Boolean) {
    hideActiveBookInOverviewStore.updateData { hide }
  }

  override suspend fun setRememberSelectedCategory(remember: Boolean) {
    rememberSelectedCategoryStore.updateData { remember }
  }

  override suspend fun setLastSelectedCategory(category: String?) {
    lastSelectedCategoryStore.updateData { category }
  }
}
