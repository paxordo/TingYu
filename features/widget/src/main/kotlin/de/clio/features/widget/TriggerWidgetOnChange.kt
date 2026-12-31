package de.clio.features.widget

import android.app.Application
import android.content.BroadcastReceiver
import android.content.ComponentCallbacks
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.res.Configuration
import android.content.res.Resources
import androidx.core.content.ContextCompat
import androidx.datastore.core.DataStore
import de.clio.core.common.AppLocaleHelper
import de.clio.core.data.AccentPalette
import de.clio.core.data.Book
import de.clio.core.data.BookId
import de.clio.core.data.DarkSchedule
import de.clio.core.data.DarkSurfaceTheme
import de.clio.core.data.LightSurfaceTheme
import de.clio.core.data.ThemeMode
import de.clio.core.data.repo.BookRepository
import de.clio.core.data.store.AccentPaletteStore
import de.clio.core.data.store.CurrentBookStore
import de.clio.core.data.store.DarkScheduleStore
import de.clio.core.data.store.DarkSurfaceThemeStore
import de.clio.core.data.store.LightSurfaceThemeStore
import de.clio.core.data.store.ThemeModeStore
import de.clio.core.initializer.AppInitializer
import de.clio.core.playback.playstate.PlayStateManager
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.ContributesIntoSet
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.merge
import kotlinx.coroutines.flow.onEach
import kotlin.math.roundToInt

@ContributesIntoSet(AppScope::class)
class TriggerWidgetOnChange(
  @CurrentBookStore
  private val currentBookStore: DataStore<BookId?>,
  @ThemeModeStore
  private val themeModeStore: DataStore<ThemeMode>,
  @DarkScheduleStore
  private val darkScheduleStore: DataStore<DarkSchedule>,
  @LightSurfaceThemeStore
  private val lightSurfaceThemeStore: DataStore<LightSurfaceTheme>,
  @DarkSurfaceThemeStore
  private val darkSurfaceThemeStore: DataStore<DarkSurfaceTheme>,
  @AccentPaletteStore
  private val accentPaletteStore: DataStore<AccentPalette>,
  private val repo: BookRepository,
  private val playStateManager: PlayStateManager,
  private val widgetUpdater: WidgetUpdater,
  private val scope: CoroutineScope,
) : AppInitializer {

  private val systemConfigTriggers = MutableSharedFlow<Unit>(extraBufferCapacity = 1)
  private var lastNightMode: Int = Configuration.UI_MODE_NIGHT_UNDEFINED
  private var lastLocaleTags: String = ""

  override fun onAppStart(application: Application) {
    lastNightMode = application.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK
    lastLocaleTags = application.resources.configuration.locales.toLanguageTags()
    registerSystemThemeListeners(application)
    val _ = AppLocaleHelper.addLocaleChangeListener {
      widgetUpdater.update()
    }

    // 播放/暂停状态变更通过直连回调零延迟同步刷新小插件
    val _ = playStateManager.addPlayStateListener {
      widgetUpdater.update()
    }
    widgetUpdater.update()

    anythingChanged()
      .debounce(150L)
      .onEach {
        widgetUpdater.update()
      }
      .launchIn(scope)
  }

  private fun registerSystemThemeListeners(application: Application) {
    application.registerComponentCallbacks(
      object : ComponentCallbacks {
        override fun onConfigurationChanged(newConfig: Configuration) {
          val newNightMode = newConfig.uiMode and Configuration.UI_MODE_NIGHT_MASK
          val newLocaleTags = newConfig.locales.toLanguageTags()
          val systemLocale = runCatching {
            Resources.getSystem().configuration.locales[0]
          }.getOrNull()
          if (systemLocale != null) {
            AppLocaleHelper.setSystemLocale(systemLocale)
          }
          if (newNightMode != lastNightMode || newLocaleTags != lastLocaleTags) {
            lastNightMode = newNightMode
            lastLocaleTags = newLocaleTags
            systemConfigTriggers.tryEmit(Unit)
          }
        }

        @Deprecated("Deprecated in Java")
        override fun onLowMemory() = Unit
      },
    )

    val receiver = object : BroadcastReceiver() {
      override fun onReceive(
        context: Context,
        intent: Intent?,
      ) {
        systemConfigTriggers.tryEmit(Unit)
      }
    }
    val filter = IntentFilter().apply {
      addAction(Intent.ACTION_CONFIGURATION_CHANGED)
      addAction(Intent.ACTION_TIME_CHANGED)
      addAction(Intent.ACTION_TIMEZONE_CHANGED)
    }
    ContextCompat.registerReceiver(
      application,
      receiver,
      filter,
      ContextCompat.RECEIVER_NOT_EXPORTED,
    )
  }

  private fun anythingChanged(): Flow<Any?> {
    return merge(
      currentBookChanged(),
      bookIdChanged(),
      themeModeStore.data.distinctUntilChanged(),
      darkScheduleStore.data.distinctUntilChanged(),
      lightSurfaceThemeStore.data.distinctUntilChanged(),
      darkSurfaceThemeStore.data.distinctUntilChanged(),
      accentPaletteStore.data.distinctUntilChanged(),
      systemConfigTriggers,
    )
  }

  private fun bookIdChanged(): Flow<BookId?> {
    return currentBookStore.data.distinctUntilChanged()
  }

  private fun currentBookChanged(): Flow<Book> {
    return currentBookStore.data.filterNotNull()
      .flatMapLatest { id ->
        repo.flow(id)
      }
      .filterNotNull()
      .distinctUntilChanged { previous, current ->
        previous.id == current.id &&
          previous.content.name == current.content.name &&
          previous.content.cover == current.content.cover &&
          previous.content.chapters == current.content.chapters &&
          previous.content.currentChapter == current.content.currentChapter &&
          (previous.content.positionInChapter / 5_000L) ==
          (current.content.positionInChapter / 5_000L) &&
          (computeChapterProgress(previous) * 100f).roundToInt() ==
          (computeChapterProgress(current) * 100f).roundToInt()
      }
  }
}
