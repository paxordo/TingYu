package de.clio.features.playbackScreen

import android.content.res.Configuration.ORIENTATION_LANDSCAPE
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.runtime.retain.RetainedEffect
import androidx.compose.runtime.retain.retain
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.navigation3.runtime.NavEntry
import de.clio.core.common.rootGraphAs
import de.clio.core.data.BookId
import de.clio.core.sleeptimer.SleepTimerState
import de.clio.core.ui.ClioInPageBottomSheetHost
import de.clio.core.ui.LocalAppReady
import de.clio.features.playbackScreen.view.BookPlayView
import de.clio.features.playbackScreen.view.PlaybackAudioTuningSheetContent
import de.clio.features.playbackScreen.view.PlaybackBookInfoSheetContent
import de.clio.features.playbackScreen.view.PlaybackMoreSheetContent
import de.clio.features.playbackScreen.view.QueueBottomSheet
import de.clio.features.sleepTimer.SleepTimerSelectionMode
import de.clio.features.sleepTimer.SleepTimerSheetContent
import de.clio.navigation.Destination
import de.clio.navigation.NavEntryProvider
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.ContributesTo
import dev.zacsweers.metro.IntoSet
import dev.zacsweers.metro.Provides
import de.clio.core.strings.R as StringsR

@Composable
fun BookPlayScreen(bookId: BookId) {
  val viewModel = retain(bookId.value) {
    rootGraphAs<BookPlayGraph>()
      .bookPlayViewModelFactory
      .create(bookId)
  }
  RetainedEffect(viewModel) {
    onRetire(viewModel::close)
  }
  val snackbarHostState = remember { SnackbarHostState() }
  val dialogState = viewModel.dialogState.value
  val viewState = viewModel.viewState()
  if (viewState == null) {
    Box(
      modifier = Modifier
        .fillMaxSize()
        .background(MaterialTheme.colorScheme.background),
    )
    return
  }

  BackHandler {
    viewModel.onSystemBackClick()
  }

  val onAppReady = LocalAppReady.current
  SideEffect {
    onAppReady()
  }

  val lifecycleOwner = LocalLifecycleOwner.current
  DisposableEffect(lifecycleOwner, viewModel) {
    var hasPaused = false
    val observer = LifecycleEventObserver { _, event ->
      when (event) {
        Lifecycle.Event.ON_PAUSE -> hasPaused = true
        Lifecycle.Event.ON_RESUME -> {
          if (hasPaused) {
            hasPaused = false
            viewModel.refreshBookmarks()
          }
        }
        else -> Unit
      }
    }
    lifecycleOwner.lifecycle.addObserver(observer)
    onDispose {
      lifecycleOwner.lifecycle.removeObserver(observer)
    }
  }

  val bookmarkAddedMessage = stringResource(StringsR.string.bookmark_added_snackbar)
  val batteryOptimizationMessage = stringResource(StringsR.string.playback_battery_optimization_rationale)
  val batteryOptimizationAction = stringResource(StringsR.string.playback_battery_optimization_action)
  LaunchedEffect(viewModel) {
    viewModel.viewEffects.collect { viewEffect ->
      when (viewEffect) {
        BookPlayViewEffect.BookmarkAdded -> {
          snackbarHostState.showSnackbar(message = bookmarkAddedMessage)
        }
        BookPlayViewEffect.RequestIgnoreBatteryOptimization -> {
          val result = snackbarHostState.showSnackbar(
            message = batteryOptimizationMessage,
            duration = SnackbarDuration.Long,
            actionLabel = batteryOptimizationAction,
          )
          if (result == SnackbarResult.ActionPerformed) {
            viewModel.onBatteryOptimizationRequested()
          }
        }
      }
    }
  }
  val inPageSheetState = when (dialogState) {
    is BookPlayDialogViewState.SpeedDialog,
    is BookPlayDialogViewState.SkipIntroOutroDialog,
    is BookPlayDialogViewState.MoreActionsSheet,
    is BookPlayDialogViewState.AudioTuningSheet,
    is BookPlayDialogViewState.BookInfoSheet,
    is BookPlayDialogViewState.SleepTimer,
    -> dialogState
    else -> null
  }

  Box(modifier = Modifier.fillMaxSize()) {
    BookPlayView(
      viewState,
      bookId = bookId,
      onPlayClick = viewModel::playPause,
      onFastForwardClick = viewModel::fastForward,
      onRewindClick = viewModel::rewind,
      onSeek = viewModel::seekTo,
      onChapterSeek = viewModel::seekToChapter,
      onSkipToNext = viewModel::next,
      onSkipToPrevious = viewModel::previous,
      onSleepTimerClick = viewModel::openSleepTimerSheet,
      onSpeedChangeClick = viewModel::onPlaybackSpeedIconClick,
      onSkipIntroOutroClick = viewModel::onSkipIntroOutroIconClick,
      onMoreClick = viewModel::onMoreActionsClick,
      onCloseClick = viewModel::onCloseClick,
      onQueueClick = viewModel::onQueueClick,
      onChapterClick = viewModel::onChapterClick,
      useLandscapeLayout = LocalConfiguration.current.orientation == ORIENTATION_LANDSCAPE,
      snackbarHostState = snackbarHostState,
    )

    // 统一使用同页面顺滑底部浮层（与目录一致），彻底消除系统弹窗 Window 切换闪动
    ClioInPageBottomSheetHost(
      targetState = inPageSheetState,
      onDismissRequest = viewModel::dismissDialog,
    ) { activeSheet, sessionKey, requestDismiss ->
      when (activeSheet) {
        is BookPlayDialogViewState.SpeedDialog -> {
          SpeedSheetContent(activeSheet, viewModel)
        }
        is BookPlayDialogViewState.SkipIntroOutroDialog -> {
          SkipIntroOutroSheetContent(
            dialogState = activeSheet,
            bookTitle = viewState.title,
            onValuesChange = viewModel::onSkipIntroOutroChanged,
            onDismiss = requestDismiss,
          )
        }
        is BookPlayDialogViewState.MoreActionsSheet -> {
          PlaybackMoreSheetContent(
            viewState = viewState,
            onQuickBookmark = {
              requestDismiss()
              viewModel.onBookmarkLongClick()
            },
            onOpenBookmarks = {
              requestDismiss()
              viewModel.onBookmarkClick()
            },
            onOpenAudioTuning = viewModel::onOpenAudioTuningSheet,
            onOpenBookInfo = viewModel::onOpenBookInfoSheet,
          )
        }
        is BookPlayDialogViewState.AudioTuningSheet -> {
          PlaybackAudioTuningSheetContent(
            skipSilence = viewState.skipSilence,
            gainDb = viewState.gainDb,
            equalizerBands = viewState.equalizerBands,
            onSkipSilenceChange = viewModel::onSkipSilenceChanged,
            onGainChange = viewModel::onAudioGainChanged,
            onBandChange = viewModel::onAudioEqualizerBandChanged,
            onPresetSelected = viewModel::onAudioEqualizerPresetSelected,
            onReset = viewModel::onAudioEqualizerReset,
          )
        }
        is BookPlayDialogViewState.BookInfoSheet -> {
          PlaybackBookInfoSheetContent(viewState = viewState)
        }
        is BookPlayDialogViewState.SleepTimer -> {
          val currentSleepTimerState by viewModel.sleepTimerState.collectAsState()
          val shakeToExtend by viewModel.shakeToExtendEnabled.collectAsState()
          val autoStartOnPlay by viewModel.autoStartOnPlay.collectAsState()
          val activeMode = when (currentSleepTimerState) {
            is SleepTimerState.Enabled.WithChapters,
            SleepTimerState.Enabled.WithEndOfChapter,
            -> SleepTimerSelectionMode.CHAPTERS
            is SleepTimerState.Enabled.WithDuration -> SleepTimerSelectionMode.MINUTES
            SleepTimerState.Disabled -> null
          }
          val activeChapters = when (val s = currentSleepTimerState) {
            is SleepTimerState.Enabled.WithChapters -> s.leftChapters.coerceAtLeast(1)
            SleepTimerState.Enabled.WithEndOfChapter -> 1
            else -> null
          }
          val activeMinutes = when (val s = currentSleepTimerState) {
            is SleepTimerState.Enabled.WithDuration -> ((s.leftDuration.inWholeSeconds + 59L) / 60L).toInt().coerceAtLeast(1)
            else -> null
          }
          key(sessionKey) {
            SleepTimerSheetContent(
              viewState = activeSheet.viewState.copy(
                isTimerActive = currentSleepTimerState.enabled,
                activeMode = activeMode,
                activeChapters = activeChapters,
                activeMinutes = activeMinutes,
                shakeToExtend = shakeToExtend,
                autoStartOnPlay = autoStartOnPlay,
              ),
              onAcceptSleepTime = viewModel::onAcceptSleepTime,
              onAcceptSleepAtEndOfChapter = viewModel::onAcceptSleepAtEndOfChapter,
              onAcceptSleepAfterChapters = viewModel::onAcceptSleepAfterChapters,
              onStopTimer = viewModel::stopSleepTimer,
              onToggleShakeToExtend = viewModel::setShakeToExtend,
              onToggleAutoStartOnPlay = viewModel::setAutoStartOnPlay,
            )
          }
        }
        else -> Unit
      }
    }
  }

  when (dialogState) {
    is BookPlayDialogViewState.VolumeGainDialog -> {
      VolumeGainDialog(dialogState, viewModel)
    }
    is BookPlayDialogViewState.SelectChapterDialog -> {
      SelectChapterDialog(dialogState, viewModel)
    }
    is BookPlayDialogViewState.EqualizerDialog -> {
      EqualizerDialog(dialogState, viewModel)
    }
    is BookPlayDialogViewState.QueueSheet -> {
      QueueBottomSheet(
        dialogState = dialogState,
        onDismiss = viewModel::dismissDialog,
        onBookClick = viewModel::onQueueBookClick,
        onRemoveFromQueue = viewModel::onRemoveFromQueue,
        onClearQueue = viewModel::onClearQueue,
        onReorderQueue = viewModel::onReorderQueue,
      )
    }
    else -> Unit
  }
}

@ContributesTo(AppScope::class)
interface BookPlayGraph {
  val bookPlayViewModelFactory: BookPlayViewModel.Factory
}

@ContributesTo(AppScope::class)
interface BookPlayProvider {

  @Provides
  @IntoSet
  fun bookPlayNavEntryProvider(): NavEntryProvider<*> = NavEntryProvider<Destination.Playback> { key ->
    NavEntry(key) {
      BookPlayScreen(bookId = key.bookId)
    }
  }
}
