package de.clio.app.navigation

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.layout
import androidx.navigation3.runtime.NavEntry
import de.clio.core.ui.ClioBottomNavBar
import de.clio.core.ui.ClioMainTab
import de.clio.core.ui.LocalAppReady
import de.clio.core.ui.LocalSuppressGlassRecording
import de.clio.features.bookOverview.views.ClioLibraryTabsHost
import de.clio.features.settings.statistics.StatisticsScreen
import de.clio.features.settings.views.Settings
import de.clio.navigation.Destination
import de.clio.navigation.NavEntryProvider
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.ContributesTo
import dev.zacsweers.metro.IntoSet
import dev.zacsweers.metro.Provides
import kotlinx.coroutines.delay

@ContributesTo(AppScope::class)
interface MainShellProvider {

  @Provides
  @IntoSet
  fun mainShellNavEntryProvider(): NavEntryProvider<*> = NavEntryProvider<Destination.BookOverview> { key ->
    NavEntry(key) {
      ClioMainShellScreen()
    }
  }
}

/**
 * 保持离屏 Tab 的组合状态、滚动位置与图片缓存常驻不销毁，切换底栏时 0 毫秒瞬间显现、零闪烁，
 * 且隐藏时不参与绘制与触摸命中。
 */
private fun Modifier.keepAliveVisibility(visible: Boolean): Modifier =
  layout { measurable, constraints ->
    val placeable = measurable.measure(constraints)
    layout(placeable.width, placeable.height) {
      if (visible) {
        placeable.placeRelative(0, 0)
      }
    }
  }

/**
 * 4 栏纯图标底栏主壳：在听 / 书库 / 总结 / 设置。
 * 四个底栏页统一常驻保活并错峰静默预热，根治首次与反复切换底栏时的闪动与重载。
 */
@Composable
fun ClioMainShellScreen(modifier: Modifier = Modifier) {
  val onAppReady = LocalAppReady.current
  val suppressGlassRecording = LocalSuppressGlassRecording.current
  LaunchedEffect(Unit) {
    if (!suppressGlassRecording.value) {
      onAppReady()
    }
  }

  var activeTab by rememberSaveable { mutableStateOf(ClioMainTab.Listening) }
  var summaryMounted by remember { mutableStateOf(activeTab == ClioMainTab.Summary) }
  var settingsMounted by remember { mutableStateOf(activeTab == ClioMainTab.Settings) }

  LaunchedEffect(activeTab) {
    when (activeTab) {
      ClioMainTab.Summary -> summaryMounted = true
      ClioMainTab.Settings -> settingsMounted = true
      else -> Unit
    }
  }

  // 主页稳定后错峰在后台静默预热「总结 / 设置」，让首次点底栏同样零闪烁秒开
  LaunchedEffect(Unit) {
    delay(450L)
    summaryMounted = true
    delay(200L)
    settingsMounted = true
  }

  BackHandler(enabled = activeTab != ClioMainTab.Listening) {
    activeTab = ClioMainTab.Listening
  }

  Column(
    modifier = modifier
      .fillMaxSize()
      .background(MaterialTheme.colorScheme.background),
  ) {
    Box(
      modifier = Modifier
        .weight(1f)
        .fillMaxSize(),
    ) {
      val isLibraryOrListening = activeTab == ClioMainTab.Listening || activeTab == ClioMainTab.Library
      Box(
        modifier = Modifier
          .fillMaxSize()
          .keepAliveVisibility(isLibraryOrListening),
      ) {
        ClioLibraryTabsHost(
          activeTab = activeTab,
          onNavigateToLibrary = { activeTab = ClioMainTab.Library },
          enableSharedElement = false,
        )
      }

      if (summaryMounted) {
        Box(
          modifier = Modifier
            .fillMaxSize()
            .keepAliveVisibility(activeTab == ClioMainTab.Summary),
        ) {
          StatisticsScreen(showBackButton = false)
        }
      }

      if (settingsMounted) {
        Box(
          modifier = Modifier
            .fillMaxSize()
            .keepAliveVisibility(activeTab == ClioMainTab.Settings),
        ) {
          Settings(showBackButton = false)
        }
      }
    }

    ClioBottomNavBar(
      selectedTab = activeTab,
      onSelectTab = { activeTab = it },
    )
  }
}
