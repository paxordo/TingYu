package de.clio.features.sleepTimer

import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.PressInteraction
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import de.clio.core.ui.icons.ClioIcons
import kotlinx.coroutines.delay
import kotlin.time.Duration.Companion.milliseconds
import de.clio.core.strings.R as StringsR

@Composable
fun SleepTimerSheetContent(
  viewState: SleepTimerViewState,
  onAcceptSleepTime: (Int) -> Unit,
  onAcceptSleepAtEndOfChapter: () -> Unit,
  onAcceptSleepAfterChapters: (Int) -> Unit = { if (it == 1) onAcceptSleepAtEndOfChapter() },
  onStopTimer: () -> Unit = {},
  onToggleShakeToExtend: (Boolean) -> Unit = {},
  onToggleAutoStartOnPlay: (Boolean) -> Unit = {},
  modifier: Modifier = Modifier,
) {
  var selectedMode by remember {
    mutableStateOf(viewState.activeMode ?: SleepTimerSelectionMode.CHAPTERS)
  }
  var customChapters by remember {
    mutableIntStateOf(viewState.activeChapters?.coerceAtLeast(1) ?: 1)
  }
  var customMinutes by remember {
    mutableIntStateOf(
      (viewState.activeMinutes ?: viewState.customSleepTime.takeIf { it > 0 } ?: 15).coerceIn(5, 180),
    )
  }
  var hasEditedSelection by remember { mutableStateOf(false) }

  val statusText = when {
    !viewState.isTimerActive -> stringResource(StringsR.string.sleep_timer_status_off)
    viewState.activeMode == SleepTimerSelectionMode.CHAPTERS -> stringResource(
      StringsR.string.sleep_timer_remaining_chapters,
      viewState.activeChapters ?: 1,
    )
    viewState.activeMode == SleepTimerSelectionMode.MINUTES -> stringResource(
      StringsR.string.sleep_timer_remaining_minutes,
      viewState.activeMinutes ?: 1,
    )
    else -> stringResource(StringsR.string.sleep_timer_status_off)
  }

  val isDirtyWhileActive = viewState.isTimerActive && hasEditedSelection && (
    viewState.activeMode != selectedMode ||
      (selectedMode == SleepTimerSelectionMode.CHAPTERS && viewState.activeChapters != customChapters) ||
      (selectedMode == SleepTimerSelectionMode.MINUTES && viewState.activeMinutes != customMinutes)
    )

  fun applySelectedTimer() {
    when (selectedMode) {
      SleepTimerSelectionMode.CHAPTERS -> onAcceptSleepAfterChapters(customChapters)
      SleepTimerSelectionMode.MINUTES -> onAcceptSleepTime(customMinutes)
    }
  }

  Column(
    modifier = modifier
      .fillMaxWidth()
      .padding(horizontal = 20.dp),
    verticalArrangement = Arrangement.spacedBy(12.dp),
  ) {
      // Unified sheet header (no divider line, clean spacing matching Speed & SkipIntroOutro sheets)
      Row(
        modifier = Modifier
          .fillMaxWidth()
          .padding(bottom = 2.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Text(
          text = stringResource(StringsR.string.sleep_timer_sheet_title),
          style = MaterialTheme.typography.titleMedium,
          fontWeight = FontWeight.Bold,
          color = MaterialTheme.colorScheme.onSurface,
        )
        Text(
          text = statusText,
          style = MaterialTheme.typography.labelLarge,
          fontWeight = if (viewState.isTimerActive) FontWeight.SemiBold else FontWeight.Normal,
          color = if (viewState.isTimerActive) {
            MaterialTheme.colorScheme.primary
          } else {
            MaterialTheme.colorScheme.onSurfaceVariant
          },
        )
      }

      TimerOptionCard(
        label = stringResource(StringsR.string.sleep_timer_after_chapters, customChapters),
        selected = selectedMode == SleepTimerSelectionMode.CHAPTERS,
        onSelectClick = {
          selectedMode = SleepTimerSelectionMode.CHAPTERS
          hasEditedSelection = true
        },
        onDecrement = {
          selectedMode = SleepTimerSelectionMode.CHAPTERS
          hasEditedSelection = true
          if (customChapters > 1) customChapters--
        },
        onIncrement = {
          selectedMode = SleepTimerSelectionMode.CHAPTERS
          hasEditedSelection = true
          customChapters++
        },
      )

      TimerOptionCard(
        label = minutes(minutes = customMinutes),
        selected = selectedMode == SleepTimerSelectionMode.MINUTES,
        onSelectClick = {
          selectedMode = SleepTimerSelectionMode.MINUTES
          hasEditedSelection = true
        },
        onDecrement = {
          selectedMode = SleepTimerSelectionMode.MINUTES
          hasEditedSelection = true
          if (customMinutes > 5) customMinutes -= 5
        },
        onIncrement = {
          selectedMode = SleepTimerSelectionMode.MINUTES
          hasEditedSelection = true
          if (customMinutes < 180) customMinutes += 5
        },
      )

      Spacer(modifier = Modifier.height(2.dp))

      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
      ) {
        PreferencePillToggle(
          label = stringResource(StringsR.string.sleep_timer_auto_start_on_play),
          selected = viewState.autoStartOnPlay,
          onClick = { onToggleAutoStartOnPlay(!viewState.autoStartOnPlay) },
          modifier = Modifier.weight(1f),
        )
        PreferencePillToggle(
          label = stringResource(StringsR.string.sleep_timer_shake_to_extend),
          selected = viewState.shakeToExtend,
          onClick = { onToggleShakeToExtend(!viewState.shakeToExtend) },
          modifier = Modifier.weight(1f),
        )
      }

      // Bottom primary actions: Start / Stop / Stop + Update
      if (!viewState.isTimerActive) {
        Surface(
          onClick = ::applySelectedTimer,
          modifier = Modifier
            .fillMaxWidth()
            .height(48.dp),
          shape = RoundedCornerShape(14.dp),
          color = MaterialTheme.colorScheme.primary,
          contentColor = MaterialTheme.colorScheme.onPrimary,
        ) {
          Box(contentAlignment = Alignment.Center) {
            Text(
              text = stringResource(StringsR.string.sleep_timer_start),
              style = MaterialTheme.typography.labelLarge,
              fontWeight = FontWeight.SemiBold,
            )
          }
        }
      } else if (!isDirtyWhileActive) {
        Surface(
          onClick = onStopTimer,
          modifier = Modifier
            .fillMaxWidth()
            .height(48.dp),
          shape = RoundedCornerShape(14.dp),
          color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.65f),
          contentColor = MaterialTheme.colorScheme.onErrorContainer,
        ) {
          Box(contentAlignment = Alignment.Center) {
            Text(
              text = stringResource(StringsR.string.sleep_timer_stop),
              style = MaterialTheme.typography.labelLarge,
              fontWeight = FontWeight.SemiBold,
            )
          }
        }
      } else {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
          Surface(
            onClick = onStopTimer,
            modifier = Modifier
              .weight(1f)
              .height(48.dp),
            shape = RoundedCornerShape(14.dp),
            color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.65f),
            contentColor = MaterialTheme.colorScheme.onErrorContainer,
          ) {
            Box(contentAlignment = Alignment.Center) {
              Text(
                text = stringResource(StringsR.string.sleep_timer_stop),
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.SemiBold,
              )
            }
          }
          Surface(
            onClick = ::applySelectedTimer,
            modifier = Modifier
              .weight(1f)
              .height(48.dp),
            shape = RoundedCornerShape(14.dp),
            color = MaterialTheme.colorScheme.primary,
            contentColor = MaterialTheme.colorScheme.onPrimary,
          ) {
            Box(contentAlignment = Alignment.Center) {
              Text(
                text = stringResource(StringsR.string.sleep_timer_update),
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.SemiBold,
              )
            }
          }
        }
      }

      Spacer(modifier = Modifier.height(18.dp))
  }
}

@Composable
private fun TimerOptionCard(
  label: String,
  selected: Boolean,
  onSelectClick: () -> Unit,
  onDecrement: () -> Unit,
  onIncrement: () -> Unit,
) {
  val containerColor = if (selected) {
    MaterialTheme.colorScheme.secondaryContainer
  } else {
    MaterialTheme.colorScheme.surfaceContainerHigh
  }
  val labelColor = if (selected) {
    MaterialTheme.colorScheme.primary
  } else {
    MaterialTheme.colorScheme.onSurface
  }
  val dotColor = if (selected) {
    MaterialTheme.colorScheme.primary
  } else {
    MaterialTheme.colorScheme.outline.copy(alpha = 0.35f)
  }

  Surface(
    onClick = onSelectClick,
    modifier = Modifier.fillMaxWidth(),
    shape = RoundedCornerShape(18.dp),
    color = containerColor,
    contentColor = labelColor,
  ) {
    Row(
      modifier = Modifier
        .fillMaxWidth()
        .padding(start = 18.dp, end = 10.dp, top = 8.dp, bottom = 8.dp),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Box(
        modifier = Modifier
          .size(7.dp)
          .clip(CircleShape)
          .background(dotColor),
      )
      Spacer(modifier = Modifier.width(10.dp))
      Text(
        text = label,
        style = MaterialTheme.typography.titleMedium,
        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
        color = labelColor,
        modifier = Modifier.weight(1f),
      )
      Row(
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        StepperPillButton(
          onEmit = onDecrement,
          icon = ClioIcons.Remove,
          selectedParent = selected,
          contentDescription = stringResource(id = StringsR.string.sleep_timer_dialog_action_decrement),
        )
        StepperPillButton(
          onEmit = onIncrement,
          icon = ClioIcons.Add,
          selectedParent = selected,
          contentDescription = stringResource(id = StringsR.string.sleep_timer_dialog_action_increment),
        )
      }
    }
  }
}

@Composable
private fun StepperPillButton(
  onEmit: () -> Unit,
  icon: ImageVector,
  selectedParent: Boolean,
  contentDescription: String,
) {
  var isPressed by remember { mutableStateOf(false) }

  LaunchedEffect(isPressed, onEmit) {
    if (isPressed) {
      delay(500.milliseconds)
      while (isPressed) {
        onEmit()
        delay(100.milliseconds)
      }
    }
  }
  val interactionSource = remember { MutableInteractionSource() }
  val bgColor = if (selectedParent) {
    MaterialTheme.colorScheme.surfaceContainerLow
  } else {
    MaterialTheme.colorScheme.surfaceContainerHighest
  }
  Box(
    modifier = Modifier
      .size(42.dp)
      .clip(RoundedCornerShape(12.dp))
      .background(bgColor)
      .combinedClickable(
        interactionSource = interactionSource,
        indication = ripple(),
        onClick = onEmit,
        onLongClick = { isPressed = true },
      ),
    contentAlignment = Alignment.Center,
  ) {
    Icon(
      imageVector = icon,
      contentDescription = contentDescription,
      modifier = Modifier.size(20.dp),
      tint = MaterialTheme.colorScheme.onSurfaceVariant,
    )
  }
  LaunchedEffect(interactionSource) {
    interactionSource.interactions.collect { interaction ->
      if (interaction is PressInteraction.Release ||
        interaction is PressInteraction.Cancel
      ) {
        isPressed = false
      }
    }
  }
}

@Composable
private fun PreferencePillToggle(
  label: String,
  selected: Boolean,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val containerColor = if (selected) {
    MaterialTheme.colorScheme.secondaryContainer
  } else {
    MaterialTheme.colorScheme.surfaceContainerHigh
  }
  val contentColor = if (selected) {
    MaterialTheme.colorScheme.onSecondaryContainer
  } else {
    MaterialTheme.colorScheme.onSurfaceVariant
  }
  val dotColor = if (selected) {
    MaterialTheme.colorScheme.primary
  } else {
    MaterialTheme.colorScheme.outline.copy(alpha = 0.35f)
  }

  Surface(
    onClick = onClick,
    modifier = modifier.height(46.dp),
    shape = RoundedCornerShape(14.dp),
    color = containerColor,
    contentColor = contentColor,
  ) {
    Row(
      modifier = Modifier.padding(horizontal = 14.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.Center,
    ) {
      Box(
        modifier = Modifier
          .size(6.dp)
          .clip(CircleShape)
          .background(dotColor),
      )
      Spacer(modifier = Modifier.width(8.dp))
      Text(
        text = label,
        style = MaterialTheme.typography.labelLarge,
        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
      )
    }
  }
}

@Composable
@ReadOnlyComposable
private fun minutes(minutes: Int): String {
  return pluralStringResource(StringsR.plurals.duration_minutes, minutes, minutes)
}
