package de.clio.features.bookOverview.views

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsBottomHeight
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.retain.retain
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.tooling.preview.PreviewParameter
import androidx.compose.ui.tooling.preview.PreviewParameterProvider
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import de.clio.core.common.rootGraphAs
import de.clio.core.data.BookId
import de.clio.core.data.BookSortOrder
import de.clio.core.ui.ClioTheme
import de.clio.core.ui.icons.ClioIcons
import de.clio.features.bookOverview.bottomSheet.BottomSheetItem
import de.clio.features.bookOverview.deleteBook.DeleteBookDialog
import de.clio.features.bookOverview.di.BookOverviewGraph
import de.clio.features.bookOverview.editTitle.EditBookTitleDialog
import de.clio.features.bookOverview.overview.BookOverviewCategory
import de.clio.features.bookOverview.overview.BookOverviewItemViewState
import de.clio.features.bookOverview.overview.BookOverviewLayoutMode
import de.clio.features.bookOverview.overview.BookOverviewViewState
import de.clio.features.bookOverview.overview.OverviewTab
import de.clio.features.bookOverview.views.topbar.BookOverviewTopBar
import kotlinx.coroutines.launch
import kotlin.math.roundToInt
import kotlin.uuid.Uuid
import de.clio.core.strings.R as StringsR

// BookOverviewProvider 已在 :app 的 ClioMainShell 中统一注册为 4 栏主界面入口。

@Composable
fun BookOverviewScreen(modifier: Modifier = Modifier) {
  val bookGraph = retain<BookOverviewGraph> {
    rootGraphAs<BookOverviewGraph.Factory.Provider>()
      .bookOverviewGraphProviderFactory.create()
  }
  val bookOverviewViewModel = bookGraph.bookOverviewViewModel
  val editBookTitleViewModel = bookGraph.editBookTitleViewModel
  val bottomSheetViewModel = bookGraph.bottomSheetViewModel
  val deleteBookViewModel = bookGraph.deleteBookViewModel
  val fileCoverViewModel = bookGraph.fileCoverViewModel

  LaunchedEffect(Unit) {
    bookOverviewViewModel.attach()
  }
  val viewState = bookOverviewViewModel.state()

  BackHandler(enabled = viewState.inSelectionMode) {
    bookOverviewViewModel.onClearSelection()
  }

  BackHandler(enabled = !viewState.inSelectionMode && viewState.selectedTab == OverviewTab.Queue) {
    bookOverviewViewModel.onTabSelected(OverviewTab.Books)
  }

  BackHandler(enabled = !viewState.inSelectionMode && viewState.selectedTab == OverviewTab.Books && viewState.searchQuery.isNotEmpty()) {
    bookOverviewViewModel.onSearchQueryChange("")
  }

  val getContentLauncher = rememberLauncherForActivityResult(
    contract = ActivityResultContracts.GetContent(),
    onResult = { uri ->
      if (uri != null) {
        fileCoverViewModel.onImagePicked(uri)
      }
    },
  )

  val snackbarHostState = remember { SnackbarHostState() }
  val scope = rememberCoroutineScope()
  val queueSnackbarOne = stringResource(StringsR.string.queue_added_snackbar_one)
  val queueSnackbarMany = stringResource(StringsR.string.queue_added_snackbar_many)
  val queueTitle = stringResource(StringsR.string.queue_title)

  BookOverview(
    viewState = viewState,
    onSettingsClick = bookOverviewViewModel::onSettingsClick,
    onBookClick = bookOverviewViewModel::onBookClick,
    onBookLongClick = bookOverviewViewModel::onBookLongClick,
    onClearSelection = bookOverviewViewModel::onClearSelection,
    onSelectAllClick = { bookOverviewViewModel.onSelectAllClick(viewState.allBookIds) },
    onDeleteSelectedClick = {
      if (viewState.selectedTab == OverviewTab.Queue) {
        bookOverviewViewModel.onDeleteSelectedFromQueue()
      } else {
        deleteBookViewModel.onDeleteMultiple(
          bookIds = viewState.selectedBookIds,
          onDeleted = bookOverviewViewModel::onClearSelection,
        )
      }
    },
    onAddToQueueClick = {
      val count = viewState.selectedBookIds.size
      bookOverviewViewModel.onAddSelectedToQueue()
      val message = if (count == 1) {
        queueSnackbarOne
      } else {
        java.lang.String.format(queueSnackbarMany, count)
      }
      scope.launch {
        val result = snackbarHostState.showSnackbar(
          message = message,
          actionLabel = queueTitle,
          duration = SnackbarDuration.Short,
        )
        if (result == SnackbarResult.ActionPerformed) {
          bookOverviewViewModel.onTabSelected(OverviewTab.Queue)
        }
      }
    },
    onTabSelect = bookOverviewViewModel::onTabSelected,
    onReorderQueue = bookOverviewViewModel::onReorderQueue,
    onBookMoreClick = bottomSheetViewModel::bookSelected,
    selectedBookId = bottomSheetViewModel.selectedBookId,
    menuItems = bottomSheetViewModel.state.value.items,
    onMenuItemClick = { bookId, item ->
      if (item == BottomSheetItem.FileCover) {
        getContentLauncher.launch("image/*")
      }
      bottomSheetViewModel.onItemClick(item)
    },
    onBookFolderClick = bookOverviewViewModel::onBookFolderClick,
    onFolderPickerMovedDialogDismiss = bookOverviewViewModel::onFolderPickerMovedDialogDismiss,
    onSearchQueryChange = bookOverviewViewModel::onSearchQueryChange,
    onPermissionBugCardClick = bookOverviewViewModel::onPermissionBugCardClick,
    onGridColumnCountChange = bookOverviewViewModel::onGridColumnCountChange,
    onSortOrderChange = bookOverviewViewModel::onSortOrderChange,
    onCategorySelect = bookOverviewViewModel::onCategorySelected,
    onPlayPauseClick = bookOverviewViewModel::playPause,
    modifier = modifier,
    snackbarHostState = snackbarHostState,
  )
  val deleteBookViewState = deleteBookViewModel.state.value
  if (deleteBookViewState != null) {
    DeleteBookDialog(
      viewState = deleteBookViewState,
      onDismiss = deleteBookViewModel::onDismiss,
      onConfirmDeletion = deleteBookViewModel::onConfirmDeletion,
    )
  }

  val editBookTitleState = editBookTitleViewModel.state.value
  if (editBookTitleState != null) {
    EditBookTitleDialog(
      onDismissEditTitleClick = editBookTitleViewModel::onDismissEditTitle,
      onConfirmEditTitle = editBookTitleViewModel::onConfirmEditTitle,
      viewState = editBookTitleState,
      onUpdateEditTitle = editBookTitleViewModel::onUpdateEditTitle,
    )
  }
}

@Composable
internal fun BookOverview(
  viewState: BookOverviewViewState,
  onSettingsClick: () -> Unit,
  onBookClick: (BookId) -> Unit,
  onBookLongClick: (BookId) -> Unit,
  onClearSelection: () -> Unit,
  onSelectAllClick: () -> Unit,
  onDeleteSelectedClick: () -> Unit,
  onBookMoreClick: (BookId) -> Unit,
  selectedBookId: BookId?,
  menuItems: List<BottomSheetItem>,
  onMenuItemClick: (BookId, BottomSheetItem) -> Unit,
  onBookFolderClick: () -> Unit,
  onFolderPickerMovedDialogDismiss: () -> Unit,
  onSearchQueryChange: (String) -> Unit,
  onPermissionBugCardClick: () -> Unit,
  modifier: Modifier = Modifier,
  onAddToQueueClick: () -> Unit = {},
  onTabSelect: (OverviewTab) -> Unit = {},
  onReorderQueue: (List<BookId>) -> Unit = {},
  snackbarHostState: SnackbarHostState = remember { SnackbarHostState() },
  onGridColumnCountChange: (Int) -> Unit = {},
  onSortOrderChange: (BookSortOrder) -> Unit = {},
  onCategorySelect: (de.clio.features.bookOverview.overview.BookOverviewCategory?) -> Unit = {},
  onPlayPauseClick: () -> Unit = {},
) {
  val density = LocalDensity.current
  val statusBarTop = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
  val initialTopBarHeightDp = statusBarTop + 72.dp

  var topBarHeightPx by remember { mutableFloatStateOf(0f) }
  var topBarOffsetHeightPx by remember { mutableFloatStateOf(0f) }

  val topBarHeightDp = remember(topBarHeightPx, density) {
    if (topBarHeightPx > 0f) with(density) { topBarHeightPx.toDp() } else initialTopBarHeightDp
  }

  val nestedScrollConnection = remember {
    object : NestedScrollConnection {
      override fun onPreScroll(
        available: Offset,
        source: NestedScrollSource,
      ): Offset {
        val delta = available.y
        val maxOffset = if (topBarHeightPx > 0f) topBarHeightPx else with(density) { initialTopBarHeightDp.toPx() }
        if (delta > 0f && maxOffset > 0f && topBarOffsetHeightPx < 0f) {
          topBarOffsetHeightPx = (topBarOffsetHeightPx + delta).coerceIn(-maxOffset, 0f)
        }
        return Offset.Zero
      }

      override fun onPostScroll(
        consumed: Offset,
        available: Offset,
        source: NestedScrollSource,
      ): Offset {
        val maxOffset = if (topBarHeightPx > 0f) topBarHeightPx else with(density) { initialTopBarHeightDp.toPx() }
        if (consumed.y < 0f && maxOffset > 0f) {
          topBarOffsetHeightPx = (topBarOffsetHeightPx + consumed.y).coerceIn(-maxOffset, 0f)
        }
        return Offset.Zero
      }
    }
  }

  LaunchedEffect(viewState.searchQuery.isNotEmpty(), viewState.inSelectionMode, viewState.selectedTab) {
    if (viewState.searchQuery.isNotEmpty() || viewState.inSelectionMode || viewState.selectedTab == OverviewTab.Queue) {
      topBarOffsetHeightPx = 0f
    }
  }

  Scaffold(
    modifier = modifier,
    snackbarHost = {
      SnackbarHost(snackbarHostState) { data ->
        Snackbar(
          snackbarData = data,
          containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
          contentColor = MaterialTheme.colorScheme.onSurface,
          actionColor = MaterialTheme.colorScheme.primary,
        )
      }
    },
    bottomBar = {
      if (viewState.inSelectionMode && viewState.selectedTab == OverviewTab.Books) {
        Surface(
          color = MaterialTheme.colorScheme.surfaceContainer,
          tonalElevation = 3.dp,
          shadowElevation = 8.dp,
        ) {
          Column(
            modifier = Modifier
              .fillMaxWidth()
              .windowInsetsPadding(WindowInsets.navigationBars)
              .padding(horizontal = 16.dp, vertical = 12.dp),
          ) {
            Button(
              onClick = onAddToQueueClick,
              modifier = Modifier.fillMaxWidth(),
            ) {
              Icon(
                imageVector = ClioIcons.PlaylistAdd,
                contentDescription = null,
                modifier = Modifier.padding(end = 8.dp),
              )
              Text(text = stringResource(StringsR.string.queue_action_add_to_queue))
            }
          }
        }
      } else {
        Spacer(
          Modifier
            .fillMaxWidth()
            .windowInsetsBottomHeight(WindowInsets.navigationBars)
            .background(MaterialTheme.colorScheme.background),
        )
      }
    },
    contentWindowInsets = WindowInsets(0, 0, 0, 0),
  ) { contentPadding ->
    Box(
      Modifier
        .fillMaxSize()
        .padding(contentPadding)
        .consumeWindowInsets(contentPadding),
    ) {
      @Composable
      fun TopBarContent() {
        BookOverviewTopBar(
          viewState = viewState,
          onBookFolderClick = onBookFolderClick,
          onSettingsClick = onSettingsClick,
          onQueryChange = onSearchQueryChange,
          onGridColumnCountChange = onGridColumnCountChange,
        )
      }

      val hasBooks = if (viewState.selectedTab == OverviewTab.Queue) {
        viewState.queueBooks.isNotEmpty()
      } else {
        viewState.books.values.any { it.isNotEmpty() }
      }
      val showFloatingPlayButton = viewState.playButtonState != null && !viewState.inSelectionMode

      Box(
        modifier = Modifier
          .fillMaxSize()
          .nestedScroll(nestedScrollConnection),
      ) {
        val listContentPadding = PaddingValues(
          top = topBarHeightDp + 4.dp,
          start = 12.dp,
          end = 12.dp,
          bottom = if (showFloatingPlayButton) 128.dp else 44.dp,
        )
        if (!hasBooks && viewState.searchQuery.isNotBlank()) {
          Box(
            modifier = Modifier
              .fillMaxSize()
              .padding(listContentPadding)
              .padding(horizontal = 32.dp, vertical = 64.dp),
            contentAlignment = Alignment.TopCenter,
          ) {
            Text(
              text = stringResource(StringsR.string.search_no_results, viewState.searchQuery),
              style = MaterialTheme.typography.bodyLarge,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
              textAlign = TextAlign.Center,
            )
          }
        } else if (viewState.selectedTab == OverviewTab.Queue) {
          QueueBooksList(
            books = viewState.queueBooks,
            onBookClick = onBookClick,
            onBookLongClick = onBookLongClick,
            selectedBookIds = viewState.selectedBookIds,
            inSelectionMode = viewState.inSelectionMode,
            selectedTab = viewState.selectedTab,
            onTabSelect = onTabSelect,
            queueCount = viewState.queueCount,
            allBookIds = viewState.allBookIds,
            onSelectAllClick = onSelectAllClick,
            onDeleteSelectedClick = onDeleteSelectedClick,
            onReorderQueue = onReorderQueue,
            contentPadding = listContentPadding,
            isSearching = viewState.searchQuery.isNotBlank(),
            currentBook = viewState.currentBook,
          )
        } else {
          when (viewState.layoutMode) {
            BookOverviewLayoutMode.List -> {
              ListBooks(
                books = viewState.books,
                onBookClick = onBookClick,
                onBookLongClick = onBookLongClick,
                selectedBookIds = viewState.selectedBookIds,
                allBookIds = viewState.allBookIds,
                inSelectionMode = viewState.inSelectionMode,
                onSelectAllClick = onSelectAllClick,
                onDeleteSelectedClick = onDeleteSelectedClick,
                onBookMoreClick = onBookMoreClick,
                selectedBookId = selectedBookId,
                menuItems = menuItems,
                onMenuItemClick = onMenuItemClick,
                showPermissionBugCard = viewState.showStoragePermissionBugCard,
                onPermissionBugCardClick = onPermissionBugCardClick,
                sortOrder = viewState.sortOrder,
                onSortOrderChange = onSortOrderChange,
                hideActiveBookInOverview = viewState.hideActiveBookInOverview,
                initialCategory = viewState.initialCategory,
                onCategorySelect = onCategorySelect,
                selectedTab = viewState.selectedTab,
                onTabSelect = onTabSelect,
                queueCount = viewState.queueCount,
                contentPadding = listContentPadding,
                currentBook = viewState.currentBook,
              )
            }
            BookOverviewLayoutMode.Grid -> {
              GridBooks(
                books = viewState.books,
                gridColumnCount = viewState.gridColumnCount,
                onBookClick = onBookClick,
                onBookLongClick = onBookLongClick,
                selectedBookIds = viewState.selectedBookIds,
                allBookIds = viewState.allBookIds,
                inSelectionMode = viewState.inSelectionMode,
                onSelectAllClick = onSelectAllClick,
                onDeleteSelectedClick = onDeleteSelectedClick,
                onBookMoreClick = onBookMoreClick,
                selectedBookId = selectedBookId,
                menuItems = menuItems,
                onMenuItemClick = onMenuItemClick,
                showPermissionBugCard = viewState.showStoragePermissionBugCard,
                onPermissionBugCardClick = onPermissionBugCardClick,
                sortOrder = viewState.sortOrder,
                onSortOrderChange = onSortOrderChange,
                hideActiveBookInOverview = viewState.hideActiveBookInOverview,
                initialCategory = viewState.initialCategory,
                onCategorySelect = onCategorySelect,
                selectedTab = viewState.selectedTab,
                onTabSelect = onTabSelect,
                queueCount = viewState.queueCount,
                contentPadding = listContentPadding,
                currentBook = viewState.currentBook,
              )
            }
          }
        }

        Box(
          modifier = Modifier
            .fillMaxWidth()
            .align(Alignment.TopCenter)
            .offset { IntOffset(0, topBarOffsetHeightPx.roundToInt()) }
            .onSizeChanged { topBarHeightPx = it.height.toFloat() },
        ) {
          Column(modifier = Modifier.fillMaxWidth()) {
            TopBarContent()
            Spacer(
              modifier = Modifier
                .fillMaxWidth()
                .height(16.dp)
                .background(
                  Brush.verticalGradient(
                    colors = listOf(
                      MaterialTheme.colorScheme.background,
                      Color.Transparent,
                    ),
                  ),
                ),
            )
          }
        }

        Spacer(
          modifier = Modifier
            .fillMaxWidth()
            .align(Alignment.BottomCenter)
            .height(36.dp)
            .background(
              Brush.verticalGradient(
                colors = listOf(
                  Color.Transparent,
                  MaterialTheme.colorScheme.background,
                ),
              ),
            ),
        )

        if (showFloatingPlayButton) {
          val isPlaying = viewState.playButtonState == BookOverviewViewState.PlayButtonState.Playing
          val isDarkTheme = MaterialTheme.colorScheme.background.luminance() < 0.5f
          val buttonContainerColor = if (isDarkTheme) Color(0xFF282D37) else Color(0xFF2B303A)
          val buttonContentColor = if (isDarkTheme) Color(0xFFE6EAF0) else Color.White

          Surface(
            onClick = onPlayPauseClick,
            modifier = Modifier
              .align(Alignment.BottomEnd)
              .padding(end = 34.dp, bottom = 46.dp)
              .size(72.dp)
              .semantics {
                contentDescription = if (isPlaying) "Pause" else "Play"
              },
            shape = RoundedCornerShape(22.dp),
            color = buttonContainerColor,
            contentColor = buttonContentColor,
            tonalElevation = 0.dp,
            shadowElevation = 8.dp,
          ) {
            Box(contentAlignment = Alignment.Center) {
              PlayPauseGlyph(
                isPlaying = isPlaying,
                modifier = Modifier.size(32.dp),
              )
            }
          }
        }
      }
    }
  }
  Dialog(
    dialog = viewState.dialog,
    onFolderPickerMovedDialogDismiss = onFolderPickerMovedDialogDismiss,
  )
}

@Composable
private fun PlayPauseGlyph(
  isPlaying: Boolean,
  modifier: Modifier = Modifier,
) {
  val color = LocalContentColor.current
  Canvas(modifier = modifier) {
    if (isPlaying) {
      val barWidth = size.width * 0.24f
      val barHeight = size.height * 0.72f
      val top = (size.height - barHeight) / 2f
      val gap = size.width * 0.20f
      val leftX = (size.width - barWidth * 2f - gap) / 2f
      val rightX = leftX + barWidth + gap
      val radius = CornerRadius(barWidth / 2f, barWidth / 2f)
      drawRoundRect(
        color = color,
        topLeft = Offset(leftX, top),
        size = Size(barWidth, barHeight),
        cornerRadius = radius,
      )
      drawRoundRect(
        color = color,
        topLeft = Offset(rightX, top),
        size = Size(barWidth, barHeight),
        cornerRadius = radius,
      )
    } else {
      val path = Path().apply {
        moveTo(size.width * 0.30f, size.height * 0.295f)
        quadraticTo(
          size.width * 0.30f,
          size.height * 0.18f,
          size.width * 0.394f,
          size.height * 0.238f,
        )
        lineTo(size.width * 0.726f, size.height * 0.442f)
        quadraticTo(
          size.width * 0.82f,
          size.height * 0.50f,
          size.width * 0.726f,
          size.height * 0.558f,
        )
        lineTo(size.width * 0.394f, size.height * 0.762f)
        quadraticTo(
          size.width * 0.30f,
          size.height * 0.82f,
          size.width * 0.30f,
          size.height * 0.705f,
        )
        close()
      }
      drawPath(path = path, color = color)
    }
  }
}

@Composable
private fun Dialog(
  dialog: BookOverviewViewState.Dialog?,
  onFolderPickerMovedDialogDismiss: () -> Unit,
) {
  when (dialog) {
    BookOverviewViewState.Dialog.FolderPickerMovedToSettings -> {
      AlertDialog(
        onDismissRequest = onFolderPickerMovedDialogDismiss,
        icon = {
          Row {
            Icon(imageVector = ClioIcons.ArrowForward, contentDescription = null)
            Icon(imageVector = ClioIcons.Settings, contentDescription = null)
            Icon(imageVector = ClioIcons.ArrowBack, contentDescription = null)
          }
        },
        title = {
          Text(stringResource(StringsR.string.library_folders_moved_dialog_title))
        },
        text = {
          Text(stringResource(StringsR.string.library_folders_moved_dialog_message))
        },
        confirmButton = {
          TextButton(onClick = onFolderPickerMovedDialogDismiss) {
            Text(stringResource(StringsR.string.common_dialog_ok))
          }
        },
      )
    }
    null -> Unit
  }
}

@Suppress("ktlint:compose:preview-public-check")
@Preview
@Composable
fun BookOverviewPreview(
  @PreviewParameter(BookOverviewPreviewParameterProvider::class)
  viewState: BookOverviewViewState,
) {
  ClioTheme {
    BookOverview(
      viewState = viewState,
      onSettingsClick = {},
      onBookClick = {},
      onBookLongClick = {},
      onClearSelection = {},
      onSelectAllClick = {},
      onDeleteSelectedClick = {},
      onBookMoreClick = {},
      selectedBookId = null,
      menuItems = emptyList(),
      onMenuItemClick = { _, _ -> },
      onBookFolderClick = {},
      onFolderPickerMovedDialogDismiss = {},
      onSearchQueryChange = {},
      onPermissionBugCardClick = {},
    )
  }
}

internal class BookOverviewPreviewParameterProvider : PreviewParameterProvider<BookOverviewViewState> {

  fun book(): BookOverviewItemViewState {
    return BookOverviewItemViewState(
      name = "Book",
      author = "Author",
      cover = null,
      progress = 0.8F,
      id = BookId(Uuid.random().toString()),
      remainingTime = "01:04",
    )
  }

  override val values = sequenceOf(
    BookOverviewViewState(
      books = mapOf(
        BookOverviewCategory.OVERVIEW to buildMap {
          repeat(10) {
            put(
              BookId(Uuid.random().toString()),
              mutableStateOf(book()),
            )
          }
        },
      ),
      layoutMode = BookOverviewLayoutMode.List,
      playButtonState = BookOverviewViewState.PlayButtonState.Paused,
      showAddBookHint = false,
      showSearchIcon = true,
      isLoading = true,
      searchQuery = "",
      showStoragePermissionBugCard = false,
      showFolderPickerIcon = true,
      dialog = null,
    ),
  )
}
