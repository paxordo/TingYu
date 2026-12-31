package de.clio.app.di

import android.app.Application
import android.content.res.Resources
import androidx.appcompat.app.AppCompatDelegate
import de.clio.core.common.AppLocaleHelper
import de.clio.core.common.rootGraph
import de.clio.core.initializer.AppInitializer
import de.clio.core.logging.api.Logger
import dev.zacsweers.metro.HasMemberInjections
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.createGraphFactory
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

@HasMemberInjections
open class App : Application() {

  @Inject
  lateinit var appInitializers: Set<AppInitializer>

  override fun onCreate() {
    super.onCreate()
    syncAppLocale()

    rootGraph = createGraph()
      .also { graph ->
        graph.inject(this)
      }

    CoroutineScope(Dispatchers.Default).launch {
      appInitializers.forEach { initializer ->
        try {
          initializer.onAppStart(this@App)
        } catch (e: Exception) {
          Logger.e(e, "AppInitializer failed: ${initializer::class.simpleName}")
        }
      }
    }
  }

  private fun syncAppLocale() {
    val systemLocale = runCatching {
      Resources.getSystem().configuration.locales[0]
    }.getOrNull()
    AppLocaleHelper.setSystemLocale(systemLocale)
    val locales = runCatching { AppCompatDelegate.getApplicationLocales() }.getOrNull()
    val explicit = if (locales != null && !locales.isEmpty) locales[0] else null
    AppLocaleHelper.setOverrideLocale(explicit)
  }

  open fun createGraph(): AppGraph {
    return createGraphFactory<ProductionAppGraph.Factory>().create(this)
  }
}
