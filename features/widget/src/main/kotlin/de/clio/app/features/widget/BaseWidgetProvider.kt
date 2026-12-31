package de.clio.app.features.widget

import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.Context
import android.content.Intent
import android.os.Bundle
import de.clio.core.common.rootGraph
import de.clio.features.widget.WidgetGraph
import de.clio.features.widget.WidgetUpdater
import dev.zacsweers.metro.Inject

class BaseWidgetProvider : AppWidgetProvider() {

  @Inject
  lateinit var widgetUpdater: WidgetUpdater

  override fun onReceive(
    context: Context,
    intent: Intent?,
  ) {
    (rootGraph as WidgetGraph).inject(this)
    if (intent?.action == ACTION_SCHEDULED_THEME_REFRESH) {
      val pendingResult = goAsync()
      val _ = widgetUpdater.updateAsync().invokeOnCompletion {
        pendingResult.finish()
      }
      return
    }
    super.onReceive(context, intent)
  }

  override fun onUpdate(
    context: Context,
    appWidgetManager: AppWidgetManager,
    appWidgetIds: IntArray,
  ) {
    widgetUpdater.update()
  }

  override fun onAppWidgetOptionsChanged(
    context: Context,
    appWidgetManager: AppWidgetManager,
    appWidgetId: Int,
    newOptions: Bundle,
  ) {
    widgetUpdater.update()
  }

  companion object {
    const val ACTION_SCHEDULED_THEME_REFRESH: String = "de.clio.action.WIDGET_SCHEDULED_THEME_REFRESH"
  }
}
