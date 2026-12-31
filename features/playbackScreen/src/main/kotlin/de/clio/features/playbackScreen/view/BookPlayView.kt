package de.clio.features.playbackScreen.view

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.tooling.preview.Preview
import de.clio.core.data.BookId
import de.clio.core.data.PlaybackBackgroundStyle
import de.clio.core.ui.ClioTheme
import de.clio.core.ui.LocalClioSurfacePalette
import de.clio.core.ui.LocalIsDarkTheme
import de.clio.features.playbackScreen.BookPlayViewState
import kotlin.time.Duration
import kotlin.time.Duration.Companion.minutes

@Composable
internal fun BookPlayView(
  viewState: BookPlayViewState,
  bookId: BookId,
  useLandscapeLayout: Boolean,
  onPlayClick: () -> Unit,
  onRewindClick: () -> Unit,
  onFastForwardClick: () -> Unit,
  onSeek: (Duration) -> Unit,
  onChapterSeek: (Duration) -> Unit,
  onSkipToNext: () -> Unit,
  onSkipToPrevious: () -> Unit,
  onQueueClick: () -> Unit,
  onSleepTimerClick: () -> Unit,
  onSpeedChangeClick: () -> Unit,
  onSkipIntroOutroClick: () -> Unit,
  onMoreClick: () -> Unit,
  onCloseClick: () -> Unit,
  onChapterClick: (Int) -> Unit = {},
  snackbarHostState: SnackbarHostState = remember { SnackbarHostState() },
) {
  @Suppress("UNUSED_VARIABLE")
  val unusedSeek = onSeek
  @Suppress("UNUSED_VARIABLE")
  val unusedQueue = onQueueClick

  val isDarkTheme = LocalIsDarkTheme.current
  val surfacePalette = LocalClioSurfacePalette.current
  val accentColor = MaterialTheme.colorScheme.primary

  val skinPalette = remember(isDarkTheme, surfacePalette, accentColor) {
    resolvePlaybackSkinPalette(
      isDarkTheme = isDarkTheme,
      surfacePalette = surfacePalette,
      accentColor = accentColor,
    )
  }

  CompositionLocalProvider(LocalPlaybackSkinPalette provides skinPalette) {
    Box(modifier = Modifier.fillMaxSize()) {
      PlaybackBackground(
        cover = viewState.cover,
        isDarkTheme = isDarkTheme,
        surfacePalette = surfacePalette,
        enableCoverMist = viewState.playbackCoverMist,
      )
      Scaffold(
        containerColor = Color.Transparent,
        snackbarHost = {
          SnackbarHost(hostState = snackbarHostState) { data ->
            Snackbar(
              snackbarData = data,
              containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
              contentColor = MaterialTheme.colorScheme.onSurface,
              actionColor = MaterialTheme.colorScheme.primary,
            )
          }
        },
        topBar = {
          BookPlayAppBar(
            onCloseClick = onCloseClick,
            onMoreClick = onMoreClick,
          )
        },
        content = { padding ->
          BookPlayContent(
            contentPadding = padding,
            viewState = viewState,
            bookId = bookId,
            onPlayClick = onPlayClick,
            onRewindClick = onRewindClick,
            onFastForwardClick = onFastForwardClick,
            onSkipToNext = onSkipToNext,
            onSkipToPrevious = onSkipToPrevious,
            onChapterSeek = onChapterSeek,
            onSpeedClick = onSpeedChangeClick,
            onSleepTimerClick = onSleepTimerClick,
            onSkipIntroOutroClick = onSkipIntroOutroClick,
            onCloseClick = onCloseClick,
            useLandscapeLayout = useLandscapeLayout,
            onChapterClick = onChapterClick,
          )
        },
      )
    }
  }
}

@Composable
@Preview
private fun BookPlayPreview() {
  ClioTheme {
    BookPlayView(
      viewState = BookPlayViewState(
        chapterName = "第一章 初见",
        showPreviousNextButtons = true,
        cover = null,
        duration = 15.minutes,
        playedTime = 4.minutes,
        totalDuration = 120.minutes,
        totalPlayedTime = 24.minutes,
        playing = true,
        skipSilence = false,
        sleepTimerState = BookPlayViewState.SleepTimerViewState.Enabled.WithChapters(1),
        effectiveSpeed = 1.25f,
        skipIntroSeconds = 15,
        chapterBookmarkFractions = listOf(0.22f, 0.65f),
        isLocked = false,
        backgroundStyle = PlaybackBackgroundStyle.Solid,
        title = "示例有声书",
      ),
      bookId = BookId("preview"),
      onPlayClick = {},
      onRewindClick = {},
      onFastForwardClick = {},
      onSeek = {},
      onChapterSeek = {},
      onSkipToNext = {},
      onSkipToPrevious = {},
      onQueueClick = {},
      onSleepTimerClick = {},
      onSpeedChangeClick = {},
      onSkipIntroOutroClick = {},
      onMoreClick = {},
      onCloseClick = {},
      useLandscapeLayout = false,
    )
  }
}
