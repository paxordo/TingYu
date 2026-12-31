package de.clio.core.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import de.clio.core.ui.icons.ClioCustomIcons
import de.clio.core.strings.R as StringsR

enum class ClioMainTab {
  Listening,
  Library,
  Summary,
  Settings,
}

/**
 * 定稿 4 栏纯图标底栏（无文字、无圆点、无胶囊底框；25.dp 图标 + 上 14.dp / 下 20.dp 黄金呼吸比例，总高约 59.dp）。
 */
@Composable
fun ClioBottomNavBar(
  selectedTab: ClioMainTab,
  onSelectTab: (ClioMainTab) -> Unit,
  modifier: Modifier = Modifier,
) {
  val backgroundColor = MaterialTheme.colorScheme.background
  val dividerColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.32f)
  val activeColor = MaterialTheme.colorScheme.primary
  val inactiveColor = MaterialTheme.colorScheme.onSurfaceVariant
  val navBarBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
  val bottomCushion = if (navBarBottom >= 32.dp) {
    navBarBottom + 10.dp
  } else {
    maxOf(navBarBottom, 20.dp)
  }
  val rowHeight = 14.dp + 25.dp + bottomCushion

  Column(
    modifier = modifier
      .fillMaxWidth()
      .background(backgroundColor)
      .windowInsetsPadding(WindowInsets.navigationBars.only(WindowInsetsSides.Horizontal)),
  ) {
    HorizontalDivider(
      thickness = 0.5.dp,
      color = dividerColor,
    )
    Row(
      modifier = Modifier
        .fillMaxWidth()
        .height(rowHeight),
      horizontalArrangement = Arrangement.SpaceEvenly,
      verticalAlignment = Alignment.Top,
    ) {
      ClioMainTab.entries.forEach { tab ->
        val isSelected = tab == selectedTab
        val label = when (tab) {
          ClioMainTab.Listening -> stringResource(StringsR.string.nav_tab_listening)
          ClioMainTab.Library -> stringResource(StringsR.string.nav_tab_library)
          ClioMainTab.Summary -> stringResource(StringsR.string.nav_tab_summary)
          ClioMainTab.Settings -> stringResource(StringsR.string.nav_tab_settings)
        }
        val icon = when (tab) {
          ClioMainTab.Listening -> if (isSelected) ClioCustomIcons.NavListeningFilled else ClioCustomIcons.NavListeningOutline
          ClioMainTab.Library -> if (isSelected) ClioCustomIcons.NavLibraryFilled else ClioCustomIcons.NavLibraryOutline
          ClioMainTab.Summary -> if (isSelected) ClioCustomIcons.NavSummaryFilled else ClioCustomIcons.PieSummary
          ClioMainTab.Settings -> if (isSelected) ClioCustomIcons.NavSettingsFilled else ClioCustomIcons.NavSettingsOutline
        }
        val interactionSource = remember { MutableInteractionSource() }
        Box(
          modifier = Modifier
            .weight(1f)
            .height(rowHeight)
            .semantics {
              contentDescription = label
              selected = isSelected
            }
            .clickable(
              interactionSource = interactionSource,
              indication = null,
              role = Role.Tab,
              onClick = { onSelectTab(tab) },
            )
            .padding(top = 14.dp, bottom = bottomCushion),
          contentAlignment = Alignment.Center,
        ) {
          Icon(
            imageVector = icon,
            contentDescription = null,
            tint = if (isSelected) activeColor else inactiveColor,
            modifier = Modifier.size(25.dp),
          )
        }
      }
    }
  }
}
