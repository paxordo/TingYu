package de.clio.features.widget

import de.clio.app.features.widget.BaseWidgetProvider
import de.clio.app.features.widget.CompactWidgetProvider

interface WidgetGraph {
  fun inject(target: BaseWidgetProvider)
  fun inject(target: CompactWidgetProvider)
}
