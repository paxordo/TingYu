package de.clio.app

import android.app.ActivityManager
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.content.res.Configuration
import android.content.res.Resources
import android.graphics.drawable.ColorDrawable
import android.os.Build
import android.os.Bundle
import android.os.LocaleList
import android.provider.Settings
import android.view.ContextThemeWrapper
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.appcompat.app.AppCompatDelegate
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionLayout
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.core.net.toUri
import androidx.core.view.WindowCompat
import androidx.datastore.core.DataStore
import androidx.navigation3.runtime.rememberNavBackStack
import androidx.navigation3.scene.DialogSceneStrategy
import androidx.navigation3.ui.NavDisplay
import de.clio.app.navigation.BottomSheetSceneStrategy
import de.clio.app.navigation.NavEntryResolver
import de.clio.app.navigation.PlaybackOverlaySceneStrategy
import de.clio.app.navigation.StartDestinationProvider
import de.clio.core.analytics.api.Analytics
import de.clio.core.common.AppLocaleHelper
import de.clio.core.common.rootGraphAs
import androidx.compose.ui.graphics.toArgb
import de.clio.core.data.AccentPalette
import de.clio.core.data.DarkSchedule
import de.clio.core.data.DarkSurfaceTheme
import de.clio.core.data.LightSurfaceTheme
import de.clio.core.data.ThemeColor
import de.clio.core.data.ThemeMode
import de.clio.core.data.store.AccentPaletteStore
import de.clio.core.data.store.DarkScheduleStore
import de.clio.core.data.store.DarkSurfaceThemeStore
import de.clio.core.data.store.LightSurfaceThemeStore
import de.clio.core.data.store.ThemeColorStore
import de.clio.core.data.store.ThemeModeStore
import de.clio.core.logging.api.Logger
import de.clio.core.scanner.MediaScanTrigger
import de.clio.core.ui.ClioTheme
import de.clio.core.ui.LocalAppReady
import de.clio.core.ui.LocalSharedTransitionScope
import de.clio.core.ui.LocalSuppressGlassRecording
import de.clio.core.ui.resolveIsDarkTheme
import de.clio.core.ui.surfacePalette
import de.clio.features.review.ReviewFeature
import de.clio.navigation.Destination
import de.clio.navigation.NavigationCommand
import de.clio.navigation.Navigator
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.ContributesTo
import dev.zacsweers.metro.Inject
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import java.time.LocalTime
import kotlin.time.Duration.Companion.seconds
import de.clio.core.ui.R as UiR

@ContributesTo(AppScope::class)
interface MainActivityGraph {
  fun inject(activity: MainActivity)
}

class MainActivity : AppCompatActivity() {

  @Inject
  private lateinit var navigator: Navigator

  @Inject
  lateinit var navEntryResolver: NavEntryResolver

  @Inject
  private lateinit var startDestinationProvider: StartDestinationProvider

  @Inject
  private lateinit var analytics: Analytics

  @Inject
  @ThemeModeStore
  private lateinit var themeModeStore: DataStore<ThemeMode>

  @Inject
  @ThemeColorStore
  private lateinit var themeColorStore: DataStore<ThemeColor>

  @Inject
  @DarkScheduleStore
  private lateinit var darkScheduleStore: DataStore<DarkSchedule>

  @Inject
  @LightSurfaceThemeStore
  private lateinit var lightSurfaceThemeStore: DataStore<LightSurfaceTheme>

  @Inject
  @DarkSurfaceThemeStore
  private lateinit var darkSurfaceThemeStore: DataStore<DarkSurfaceTheme>

  @Inject
  @AccentPaletteStore
  private lateinit var accentPaletteStore: DataStore<AccentPalette>

  @Inject
  private lateinit var mediaScanTrigger: MediaScanTrigger

  private var isAppReady = false
  private var removeLocaleListener: (() -> Unit)? = null
  private var activeConfigurationState by mutableStateOf<Configuration?>(null)
  private var onIncomingPlaybackIntent: ((Intent) -> Unit)? = null

  @OptIn(ExperimentalSharedTransitionApi::class)
  override fun onCreate(savedInstanceState: Bundle?) {
    rootGraphAs<MainActivityGraph>().inject(this)
    super.onCreate(savedInstanceState)
    val systemLocale = runCatching {
      Resources.getSystem().configuration.locales[0]
    }.getOrNull()
    AppLocaleHelper.setSystemLocale(systemLocale)
    val appLocales = AppCompatDelegate.getApplicationLocales()
    val activeLocale = if (!appLocales.isEmpty) {
      appLocales[0]
    } else {
      null
    }
    AppLocaleHelper.setOverrideLocale(activeLocale)
    refreshActiveLocale(resources.configuration)
    removeLocaleListener = AppLocaleHelper.addLocaleChangeListener {
      runOnUiThread {
        if (!isDestroyed) {
          refreshActiveLocale(activeConfigurationState ?: resources.configuration)
        }
      }
    }

    val initialTheme = runBlocking(Dispatchers.IO) {
      val themeModeDeferred = async { themeModeStore.data.first() }
      val themeColorDeferred = async { themeColorStore.data.first() }
      val darkScheduleDeferred = async { darkScheduleStore.data.first() }
      val lightSurfaceDeferred = async { lightSurfaceThemeStore.data.first() }
      val darkSurfaceDeferred = async { darkSurfaceThemeStore.data.first() }
      val accentDeferred = async { accentPaletteStore.data.first() }
      InitialThemeSnapshot(
        themeMode = themeModeDeferred.await(),
        themeColor = themeColorDeferred.await(),
        darkSchedule = darkScheduleDeferred.await(),
        lightSurfaceTheme = lightSurfaceDeferred.await(),
        darkSurfaceTheme = darkSurfaceDeferred.await(),
        accentPalette = accentDeferred.await(),
      )
    }
    val isSystemDarkNow =
      (resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES
    val initialIsDark = resolveIsDarkTheme(
      themeMode = initialTheme.themeMode,
      darkSchedule = initialTheme.darkSchedule,
      isSystemDark = isSystemDarkNow,
      now = LocalTime.now(),
    )
    val initialWindowBgColor = if (initialIsDark) {
      initialTheme.darkSurfaceTheme.surfacePalette().background.toArgb()
    } else {
      initialTheme.lightSurfaceTheme.surfacePalette().background.toArgb()
    }
    window.setBackgroundDrawable(ColorDrawable(initialWindowBgColor))

    enableEdgeToEdge(
      statusBarStyle = if (initialIsDark) {
        SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
      } else {
        SystemBarStyle.light(android.graphics.Color.TRANSPARENT, android.graphics.Color.TRANSPARENT)
      },
      navigationBarStyle = if (initialIsDark) {
        SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
      } else {
        SystemBarStyle.light(android.graphics.Color.TRANSPARENT, android.graphics.Color.TRANSPARENT)
      },
    )
    val initialInsetsController = WindowCompat.getInsetsController(window, window.decorView)
    initialInsetsController.isAppearanceLightStatusBars = !initialIsDark
    initialInsetsController.isAppearanceLightNavigationBars = !initialIsDark
    if (android.os.Build.VERSION.SDK_INT >= 29) {
      window.isNavigationBarContrastEnforced = false
    }
    if (android.os.Build.VERSION.SDK_INT < 35) {
      @Suppress("DEPRECATION")
      window.navigationBarColor = initialWindowBgColor
    }

    if (savedInstanceState == null) {
      val content: android.view.View = findViewById(android.R.id.content)
      val splashStartTime = android.os.SystemClock.uptimeMillis()
      val minSplashDuration = 100L
      val maxSplashDuration = 1500L
      content.viewTreeObserver.addOnPreDrawListener(
        object : android.view.ViewTreeObserver.OnPreDrawListener {
          override fun onPreDraw(): Boolean {
            val elapsed = android.os.SystemClock.uptimeMillis() - splashStartTime
            return if ((isAppReady && elapsed >= minSplashDuration) || elapsed >= maxSplashDuration) {
              content.viewTreeObserver.removeOnPreDrawListener(this)
              true
            } else {
              false
            }
          }
        },
      )
    } else {
      isAppReady = true
    }

    setContent {
      val localeVersion by AppLocaleHelper.localeVersion.collectAsState()
      val baseConfig = activeConfigurationState ?: LocalConfiguration.current
      val effectiveConfig = remember(baseConfig, localeVersion) {
        buildLocalizedConfiguration(baseConfig)
      }
      val localizedContext = remember(effectiveConfig) {
        LocalizedActivityContext(
          base = this@MainActivity,
          localizedResources = createConfigurationContext(effectiveConfig).resources,
        )
      }

      CompositionLocalProvider(
        LocalConfiguration provides effectiveConfig,
        LocalContext provides localizedContext,
      ) {
      val initialDestinations = remember { startDestinationProvider(intent) }
      @Suppress("UNCHECKED_CAST")
      val backStack = rememberNavBackStack(*initialDestinations.toTypedArray()) as MutableList<Destination.Compose>
      val skipNextPlaybackOpenAnimation = remember {
        mutableStateOf(initialDestinations.lastOrNull() is Destination.Playback)
      }
      val handleIncomingPlaybackIntent: (Intent) -> Unit = { incoming ->
        val wantsPlayback = incoming.getBooleanExtra(NI_GO_TO_BOOK, false) || incoming.action == "playCurrent"
        if (wantsPlayback) {
          val targetDestinations = startDestinationProvider(incoming)
          val targetPlayback = targetDestinations.lastOrNull() as? Destination.Playback
          if (targetPlayback != null && backStack.lastOrNull() != targetPlayback) {
            skipNextPlaybackOpenAnimation.value = true
            if (backStack.firstOrNull() == Destination.BookOverview &&
              targetDestinations.size == 2 &&
              targetDestinations.firstOrNull() == Destination.BookOverview
            ) {
              while (backStack.size > 1) {
                backStack.removeLastOrNull()
              }
              backStack.add(targetPlayback)
            } else {
              backStack.clear()
              backStack.addAll(targetDestinations)
            }
            Snapshot.sendApplyNotifications()
          }
        }
      }
      SideEffect {
        onIncomingPlaybackIntent = handleIncomingPlaybackIntent
      }
      DisposableEffect(Unit) {
        onIncomingPlaybackIntent = handleIncomingPlaybackIntent
        onDispose {
          if (onIncomingPlaybackIntent === handleIncomingPlaybackIntent) {
            onIncomingPlaybackIntent = null
          }
        }
      }
      LaunchedEffect(backStack.last()) {
        analytics.screenView(backStack.last().trackingName)
      }
      val themeMode = themeModeStore.data.collectAsState(initial = initialTheme.themeMode).value
      val themeColor = themeColorStore.data.collectAsState(initial = initialTheme.themeColor).value
      val darkSchedule = darkScheduleStore.data.collectAsState(initial = initialTheme.darkSchedule).value
      val lightSurfaceTheme = lightSurfaceThemeStore.data.collectAsState(initial = initialTheme.lightSurfaceTheme).value
      val darkSurfaceTheme = darkSurfaceThemeStore.data.collectAsState(initial = initialTheme.darkSurfaceTheme).value
      val accentPalette = accentPaletteStore.data.collectAsState(initial = initialTheme.accentPalette).value
      var currentTime by remember { mutableStateOf(LocalTime.now()) }
      LaunchedEffect(themeMode) {
        if (themeMode == ThemeMode.Scheduled) {
          while (true) {
            currentTime = LocalTime.now()
            delay(30.seconds)
          }
        }
      }
      val isDarkTheme = resolveIsDarkTheme(
        themeMode = themeMode,
        darkSchedule = darkSchedule,
        isSystemDark = isSystemInDarkTheme(),
        now = currentTime,
      )
      val currentNavColor = if (isDarkTheme) {
        darkSurfaceTheme.surfacePalette().background.toArgb()
      } else {
        lightSurfaceTheme.surfacePalette().background.toArgb()
      }

      DisposableEffect(themeMode, darkSchedule, lightSurfaceTheme, darkSurfaceTheme, accentPalette, isDarkTheme, localeVersion) {
        window.setBackgroundDrawable(ColorDrawable(currentNavColor))
        enableEdgeToEdge(
          statusBarStyle = if (isDarkTheme) {
            SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
          } else {
            SystemBarStyle.light(android.graphics.Color.TRANSPARENT, android.graphics.Color.TRANSPARENT)
          },
          navigationBarStyle = if (isDarkTheme) {
            SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
          } else {
            SystemBarStyle.light(android.graphics.Color.TRANSPARENT, android.graphics.Color.TRANSPARENT)
          },
        )
        val insetsController = WindowCompat.getInsetsController(window, window.decorView)
        insetsController.isAppearanceLightStatusBars = !isDarkTheme
        insetsController.isAppearanceLightNavigationBars = !isDarkTheme
        window.decorView.post {
          val postController = WindowCompat.getInsetsController(window, window.decorView)
          postController.isAppearanceLightStatusBars = !isDarkTheme
          postController.isAppearanceLightNavigationBars = !isDarkTheme
        }
        if (android.os.Build.VERSION.SDK_INT >= 29) {
          window.isNavigationBarContrastEnforced = false
        }
        if (android.os.Build.VERSION.SDK_INT < 35) {
          @Suppress("DEPRECATION")
          window.navigationBarColor = currentNavColor
        }
        onDispose {}
      }

      ClioTheme(
        themeMode = themeMode,
        themeColor = themeColor,
        darkSchedule = darkSchedule,
        lightSurfaceTheme = lightSurfaceTheme,
        darkSurfaceTheme = darkSurfaceTheme,
        accentPalette = accentPalette,
        resolvedDarkOverride = isDarkTheme,
      ) {
        Surface(
          modifier = Modifier.fillMaxSize(),
          color = MaterialTheme.colorScheme.background,
        ) {
          val bottomSheetStrategy = remember { BottomSheetSceneStrategy<Destination.Compose>() }
          val dialogStrategy = remember { DialogSceneStrategy<Destination.Compose>() }
          val playbackDismissRequests = remember { MutableSharedFlow<Unit>(extraBufferCapacity = 1) }
          val seenPlaybackKeys = remember { mutableSetOf<Any>() }
          val playbackOverlayStrategy = remember(playbackDismissRequests, seenPlaybackKeys, skipNextPlaybackOpenAnimation) {
            PlaybackOverlaySceneStrategy<Destination.Compose>(
              dismissRequests = playbackDismissRequests,
              seenKeys = seenPlaybackKeys,
              skipNextOpenAnimation = skipNextPlaybackOpenAnimation,
              onCommitPop = {
                if (backStack.size > 1) {
                  backStack.removeLastOrNull()
                }
              },
            )
          }

          val isPlaybackOverlayActive = backStack.size >= 2 && backStack.lastOrNull() is Destination.Playback
          val suppressGlassRecordingState = remember { mutableStateOf(isPlaybackOverlayActive) }
          SideEffect {
            suppressGlassRecordingState.value = isPlaybackOverlayActive
          }
          LaunchedEffect(backStack.size, backStack.lastOrNull()) {
            if (backStack.none { it is Destination.Playback }) {
              seenPlaybackKeys.clear()
            }
          }

          val handleBack: () -> Unit = {
            if (backStack.size > 1 && backStack.lastOrNull() is Destination.Playback) {
              playbackDismissRequests.tryEmit(Unit)
            } else if (backStack.size > 1) {
              backStack.removeLastOrNull()
            }
          }

          // 通过稳定 State 通知底层绘制阶段暂停毛玻璃重录，开关播放页时不触发书库整页重组
          CompositionLocalProvider(
            LocalAppReady provides { isAppReady = true },
            LocalSuppressGlassRecording provides suppressGlassRecordingState,
          ) {
            NavDisplay(
              backStack = backStack,
              sceneStrategies = listOf(bottomSheetStrategy, dialogStrategy, playbackOverlayStrategy),
              transitionSpec = {
                if (targetState.destination() is Destination.Playback) {
                  PlaybackOpenEnterTransition togetherWith PlaybackOpenExitTransition
                } else {
                  CrossfadeEnterTransition togetherWith CrossfadeExitTransition
                }
              },
              popTransitionSpec = {
                if (initialState.destination() is Destination.Playback) {
                  PlaybackCloseEnterTransition togetherWith PlaybackCloseExitTransition
                } else {
                  CrossfadeEnterTransition togetherWith CrossfadeExitTransition
                }
              },
              predictivePopTransitionSpec = {
                if (initialState.destination() is Destination.Playback) {
                  PlaybackCloseEnterTransition togetherWith PlaybackCloseExitTransition
                } else {
                  CrossfadeEnterTransition togetherWith CrossfadeExitTransition
                }
              },
              onBack = handleBack,
              entryProvider = { key ->
                navEntryResolver.create(key)
              },
            )
          }

          LaunchedEffect(navigator) {
            navigator.navigationCommands.collect { command ->
              when (command) {
                is NavigationCommand.GoTo -> {
                  when (val destination = command.destination) {
                    is Destination.Compose -> {
                      backStack += destination
                    }
                    is Destination.Activity -> {
                      startActivity(destination.intent)
                    }
                    Destination.BatteryOptimization -> {
                      toBatteryOptimizations()
                    }
                    is Destination.Website -> {
                      try {
                        startActivity(Intent(Intent.ACTION_VIEW, destination.url.toUri()))
                      } catch (exception: ActivityNotFoundException) {
                        Logger.w(exception)
                      }
                    }
                  }
                }
                NavigationCommand.GoBack -> {
                  handleBack()
                }
                NavigationCommand.MinimizeApp -> {
                  moveTaskToBack(true)
                }
                is NavigationCommand.SetRoot -> {
                  backStack.clear()
                  backStack.add(command.root)
                }
                is NavigationCommand.Replace -> {
                  if (backStack.isNotEmpty()) {
                    backStack[backStack.lastIndex] = command.destination
                  } else {
                    backStack += command.destination
                  }
                }
              }
            }
          }

          ReviewFeature()
        }
      }
      }
    }
  }

  override fun onConfigurationChanged(newConfig: Configuration) {
    super.onConfigurationChanged(newConfig)
    refreshActiveLocale(newConfig)
  }

  override fun onNewIntent(intent: Intent) {
    super.onNewIntent(intent)
    setIntent(intent)
    onIncomingPlaybackIntent?.invoke(intent)
  }

  override fun onDestroy() {
    removeLocaleListener?.invoke()
    removeLocaleListener = null
    onIncomingPlaybackIntent = null
    super.onDestroy()
  }

  private fun buildLocalizedConfiguration(base: Configuration): Configuration {
    val systemLocale = runCatching {
      Resources.getSystem().configuration.locales[0]
    }.getOrNull()
    if (systemLocale != null) {
      AppLocaleHelper.setSystemLocale(systemLocale)
    }
    val targetLocale = AppLocaleHelper.overrideLocaleOrNull()
      ?: systemLocale
      ?: AppLocaleHelper.currentLocale()
    return Configuration(base).apply {
      setLocales(LocaleList(targetLocale))
    }
  }

  private fun refreshActiveLocale(baseConfig: Configuration) {
    val updatedConfig = buildLocalizedConfiguration(baseConfig)
    activeConfigurationState = updatedConfig
    applyTaskDescription(createConfigurationContext(updatedConfig))
  }

  private fun applyTaskDescription(localizedContext: Context = this) {
    val label = localizedContext.getString(UiR.string.app_name)
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
      setTaskDescription(
        ActivityManager.TaskDescription.Builder()
          .setLabel(label)
          .setIcon(R.mipmap.ic_launcher)
          .build(),
      )
    } else {
      @Suppress("DEPRECATION")
      setTaskDescription(ActivityManager.TaskDescription(label, R.mipmap.ic_launcher))
    }
  }

  private class LocalizedActivityContext(
    base: Context,
    private val localizedResources: Resources,
  ) : ContextThemeWrapper(base, 0) {
    override fun getResources(): Resources = localizedResources
  }

  override fun onResume() {
    super.onResume()
    mediaScanTrigger.scan()
  }

  private fun toBatteryOptimizations() {
    val intent = Intent()
      .apply {
        @Suppress("BatteryLife")
        action = Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS
        data = "package:$packageName".toUri()
      }
    try {
      startActivity(intent)
    } catch (e: ActivityNotFoundException) {
      Logger.w(e, "Can't request ignoring battery optimizations")
    }
  }

  private data class InitialThemeSnapshot(
    val themeMode: ThemeMode,
    val themeColor: ThemeColor,
    val darkSchedule: DarkSchedule,
    val lightSurfaceTheme: LightSurfaceTheme,
    val darkSurfaceTheme: DarkSurfaceTheme,
    val accentPalette: AccentPalette,
  )

  companion object {

    const val NI_GO_TO_BOOK = "niGotoBook"

    fun goToBookIntent(context: Context) = Intent(context, MainActivity::class.java).apply {
      putExtra(NI_GO_TO_BOOK, true)
      flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP
    }
  }
}
