package de.clio.features.playbackScreen

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import de.clio.core.ui.icons.ClioIcons
import kotlinx.coroutines.delay
import kotlin.time.Duration.Companion.milliseconds
import de.clio.core.strings.R as StringsR

private const val MAX_SKIP_SECONDS = 600

private enum class SkipEditTarget {
  Intro,
  Outro,
}

/**
 * v7 定稿「跳过片头尾」极简双卡片底部抽屉：
 * - 两侧 −/+ 支持 1 秒精细步进（长按自动提速至 5 秒步进）
 * - 点击秒数可直接手动输入 0～600 任意整数秒
 */
@Composable
internal fun SkipIntroOutroSheetContent(
  dialogState: BookPlayDialogViewState.SkipIntroOutroDialog,
  bookTitle: String = "",
  onValuesChange: (introSeconds: Int, outroSeconds: Int) -> Unit,
  onDismiss: () -> Unit,
) {
  var editingTarget by remember { mutableStateOf<SkipEditTarget?>(null) }

  Column(
    modifier = Modifier
      .fillMaxWidth()
      .padding(horizontal = 20.dp),
    verticalArrangement = Arrangement.spacedBy(12.dp),
  ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Text(
          text = stringResource(StringsR.string.playback_skip_intro_outro_sheet_title),
          style = MaterialTheme.typography.titleMedium,
          fontWeight = FontWeight.Bold,
        )
        if (bookTitle.isNotBlank()) {
          Text(
            text = bookTitle,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(start = 12.dp),
          )
        }
      }

      SkipStepperCard(
        label = stringResource(StringsR.string.playback_skip_intro_outro_intro),
        seconds = dialogState.introSeconds,
        onValueClick = { editingTarget = SkipEditTarget.Intro },
        onStep = { delta ->
          onValuesChange(
            (dialogState.introSeconds + delta).coerceIn(0, MAX_SKIP_SECONDS),
            dialogState.outroSeconds,
          )
        },
      )

      SkipStepperCard(
        label = stringResource(StringsR.string.playback_skip_intro_outro_outro),
        seconds = dialogState.outroSeconds,
        onValueClick = { editingTarget = SkipEditTarget.Outro },
        onStep = { delta ->
          onValuesChange(
            dialogState.introSeconds,
            (dialogState.outroSeconds + delta).coerceIn(0, MAX_SKIP_SECONDS),
          )
        },
      )

      Spacer(modifier = Modifier.height(2.dp))

      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
      ) {
        val hasAny = dialogState.introSeconds > 0 || dialogState.outroSeconds > 0
        Surface(
          onClick = { onValuesChange(0, 0) },
          enabled = hasAny,
          modifier = Modifier
            .weight(1f)
            .height(46.dp),
          shape = RoundedCornerShape(14.dp),
          color = MaterialTheme.colorScheme.surfaceContainerHigh,
          contentColor = if (hasAny) {
            MaterialTheme.colorScheme.onSurface
          } else {
            MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.45f)
          },
        ) {
          Box(contentAlignment = Alignment.Center) {
            Text(
              text = stringResource(StringsR.string.playback_skip_intro_outro_reset_all),
              style = MaterialTheme.typography.labelLarge,
              fontWeight = FontWeight.Medium,
            )
          }
        }

        Surface(
          onClick = onDismiss,
          modifier = Modifier
            .weight(1f)
            .height(46.dp),
          shape = RoundedCornerShape(14.dp),
          color = MaterialTheme.colorScheme.primaryContainer,
          contentColor = MaterialTheme.colorScheme.primary,
        ) {
          Box(contentAlignment = Alignment.Center) {
            Text(
              text = stringResource(StringsR.string.playback_skip_intro_outro_done),
              style = MaterialTheme.typography.labelLarge,
              fontWeight = FontWeight.SemiBold,
            )
          }
        }
      }

      Spacer(modifier = Modifier.height(18.dp))
  }

  editingTarget?.let { target ->
    val initialSeconds = when (target) {
      SkipEditTarget.Intro -> dialogState.introSeconds
      SkipEditTarget.Outro -> dialogState.outroSeconds
    }
    val title = when (target) {
      SkipEditTarget.Intro -> stringResource(StringsR.string.playback_skip_intro_outro_intro)
      SkipEditTarget.Outro -> stringResource(StringsR.string.playback_skip_intro_outro_outro)
    }
    SkipSecondsInputDialog(
      title = title,
      initialSeconds = initialSeconds,
      onConfirm = { newSec ->
        when (target) {
          SkipEditTarget.Intro -> onValuesChange(newSec, dialogState.outroSeconds)
          SkipEditTarget.Outro -> onValuesChange(dialogState.introSeconds, newSec)
        }
        editingTarget = null
      },
      onDismiss = { editingTarget = null },
    )
  }
}

@Composable
private fun SkipStepperCard(
  label: String,
  seconds: Int,
  onValueClick: () -> Unit,
  onStep: (Int) -> Unit,
) {
  val valueText = if (seconds == 0) {
    stringResource(StringsR.string.playback_skip_intro_outro_summary_off)
  } else {
    pluralStringResource(StringsR.plurals.duration_seconds, seconds, seconds)
  }

  Surface(
    modifier = Modifier.fillMaxWidth(),
    shape = RoundedCornerShape(18.dp),
    color = MaterialTheme.colorScheme.surfaceContainerHigh,
    contentColor = MaterialTheme.colorScheme.onSurface,
  ) {
    Row(
      modifier = Modifier
        .fillMaxWidth()
        .padding(start = 18.dp, end = 10.dp, top = 10.dp, bottom = 10.dp),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Column(
        modifier = Modifier
          .weight(1f)
          .clip(RoundedCornerShape(10.dp))
          .clickable(onClick = onValueClick)
          .padding(vertical = 2.dp),
        verticalArrangement = Arrangement.spacedBy(3.dp),
      ) {
        Text(
          text = label,
          style = MaterialTheme.typography.labelMedium,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          Text(
            text = valueText,
            style = MaterialTheme.typography.titleMedium.copy(fontFeatureSettings = "tnum"),
            fontWeight = FontWeight.SemiBold,
            color = if (seconds > 0) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
          )
          Text(
            text = stringResource(StringsR.string.playback_skip_intro_outro_tap_to_edit),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.72f),
          )
        }
      }

      Row(
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        SkipStepperButton(
          onStep = { stepSize -> onStep(-stepSize) },
          icon = ClioIcons.Remove,
          contentDescription = stringResource(StringsR.string.sleep_timer_dialog_action_decrement),
        )
        SkipStepperButton(
          onStep = { stepSize -> onStep(stepSize) },
          icon = ClioIcons.Add,
          contentDescription = stringResource(StringsR.string.sleep_timer_dialog_action_increment),
        )
      }
    }
  }
}

@Composable
private fun SkipStepperButton(
  onStep: (stepSize: Int) -> Unit,
  icon: ImageVector,
  contentDescription: String,
) {
  val latestStep by rememberUpdatedState(onStep)
  var isPressed by remember { mutableStateOf(false) }

  LaunchedEffect(isPressed) {
    if (isPressed) {
      delay(400.milliseconds)
      var ticks = 0
      while (isPressed) {
        val step = if (ticks >= 10) 5 else 1
        latestStep(step)
        ticks++
        delay(95.milliseconds)
      }
    }
  }
  val interactionSource = remember { MutableInteractionSource() }
  Box(
    modifier = Modifier
      .size(42.dp)
      .clip(RoundedCornerShape(12.dp))
      .background(MaterialTheme.colorScheme.surfaceContainerHighest)
      .combinedClickable(
        interactionSource = interactionSource,
        indication = ripple(),
        onClick = { latestStep(1) },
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
      if (interaction is PressInteraction.Release || interaction is PressInteraction.Cancel) {
        isPressed = false
      }
    }
  }
}

@Composable
private fun SkipSecondsInputDialog(
  title: String,
  initialSeconds: Int,
  onConfirm: (Int) -> Unit,
  onDismiss: () -> Unit,
) {
  val initialText = if (initialSeconds > 0) initialSeconds.toString() else ""
  var input by remember(initialSeconds) {
    mutableStateOf(TextFieldValue(text = initialText, selection = TextRange(initialText.length)))
  }
  val focusRequester = remember { FocusRequester() }

  LaunchedEffect(Unit) {
    delay(80)
    focusRequester.requestFocus()
  }

  fun submit() {
    val parsed = input.text.trim().toIntOrNull() ?: 0
    onConfirm(parsed.coerceIn(0, MAX_SKIP_SECONDS))
  }

  AlertDialog(
    onDismissRequest = onDismiss,
    title = { Text(text = title) },
    text = {
      OutlinedTextField(
        value = input,
        onValueChange = { updated ->
          val digitsOnly = updated.text.filter { it.isDigit() }.take(3)
          input = updated.copy(text = digitsOnly, selection = TextRange(digitsOnly.length))
        },
        singleLine = true,
        label = { Text(stringResource(StringsR.string.playback_skip_intro_outro_input_label)) },
        placeholder = { Text("0–$MAX_SKIP_SECONDS") },
        keyboardOptions = KeyboardOptions(
          keyboardType = KeyboardType.Number,
          imeAction = ImeAction.Done,
        ),
        keyboardActions = KeyboardActions(onDone = { submit() }),
        modifier = Modifier
          .fillMaxWidth()
          .focusRequester(focusRequester),
      )
    },
    confirmButton = {
      TextButton(onClick = ::submit) {
        Text(stringResource(StringsR.string.common_dialog_ok))
      }
    },
    dismissButton = {
      TextButton(onClick = onDismiss) {
        Text(stringResource(StringsR.string.common_dialog_cancel))
      }
    },
  )
}
