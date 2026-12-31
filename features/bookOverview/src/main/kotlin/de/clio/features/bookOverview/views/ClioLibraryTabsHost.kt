package de.clio.features.bookOverview.views

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.retain.retain
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import coil.imageLoader
import coil.request.ImageRequest
import de.clio.core.common.rootGraphAs
import de.clio.core.ui.ClioMainTab
import de.clio.core.ui.FloatingGlassMiniPlayer
import de.clio.features.bookOverview.bottomSheet.BottomSheetItem
import de.clio.features.bookOverview.di.BookOverviewGraph
import de.clio.features.bookOverview.editTitle.EditBookTitleDialog
import de.clio.features.bookOverview.overview.LibraryBookItem
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import de.clio.core.strings.R as StringsR

private fun Modifier.keepAliveTabVisibility(visible: Boolean): Modifier =
  layout { measurable, constraints ->
    val placeable = measurable.measure(constraints)
    layout(placeable.width, placeable.height) {
      if (visible) {
        placeable.placeRelative(0, 0)
      }
    }
  }

/**
 * 供 :app 4 栏主框架嵌入的「在听 / 书库」页面宿主，统一管理真毛玻璃悬浮播放条、轻量长按菜单与分类弹窗。
 */
@Composable
fun ClioLibraryTabsHost(
  activeTab: ClioMainTab,
  onNavigateToLibrary: () -> Unit,
  enableSharedElement: Boolean = true,
  modifier: Modifier = Modifier,
) {
  val bookGraph = retain<BookOverviewGraph> {
    rootGraphAs<BookOverviewGraph.Factory.Provider>()
      .bookOverviewGraphProviderFactory.create()
  }
  val viewModel = bookGraph.bookOverviewViewModel
  val editBookTitleViewModel = bookGraph.editBookTitleViewModel
  val fileCoverViewModel = bookGraph.fileCoverViewModel

  LaunchedEffect(Unit) {
    viewModel.attach()
  }
  val viewState = viewModel.state()

  var searchExpanded by rememberSaveable { mutableStateOf(false) }
  var actionMenuBook by remember { mutableStateOf<LibraryBookItem?>(null) }
  var assignCategoryBook by remember { mutableStateOf<LibraryBookItem?>(null) }
  var infoBook by remember { mutableStateOf<LibraryBookItem?>(null) }
  var showAddCategoryDialog by remember { mutableStateOf(false) }
  var showRemoteReservedDialog by remember { mutableStateOf(false) }

  val snackbarHostState = remember { SnackbarHostState() }
  val scope = rememberCoroutineScope()

  val resetToastFmt = stringResource(StringsR.string.library_menu_progress_reset_toast)
  val completedToastFmt = stringResource(StringsR.string.library_menu_marked_completed_toast)
  val categoryToastFmt = stringResource(StringsR.string.library_menu_category_updated_toast)

  val isLibraryOrListening = activeTab == ClioMainTab.Listening || activeTab == ClioMainTab.Library

  BackHandler(enabled = isLibraryOrListening && (searchExpanded || viewState.searchQuery.isNotEmpty())) {
    searchExpanded = false
    viewModel.onSearchQueryChange("")
  }

  val coverPickerLauncher = rememberLauncherForActivityResult(
    contract = ActivityResultContracts.GetContent(),
    onResult = { uri ->
      if (uri != null) {
        fileCoverViewModel.onImagePicked(uri)
      }
    },
  )

  val context = LocalContext.current
  var libraryTabMounted by remember { mutableStateOf(activeTab == ClioMainTab.Library) }

  LaunchedEffect(activeTab) {
    if (activeTab == ClioMainTab.Library) {
      libraryTabMounted = true
    }
  }

  // 主页稳定后静默预热「书库」页与首批书封进内存缓存，消除首次切书库闪烁
  LaunchedEffect(Unit) {
    delay(240L)
    libraryTabMounted = true
  }

  LaunchedEffect(viewState.libraryBooks) {
    if (viewState.libraryBooks.isNotEmpty()) {
      viewState.libraryBooks.take(12).forEach { book ->
        val cover = book.cover ?: return@forEach
        context.imageLoader.enqueue(
          ImageRequest.Builder(context)
            .data(cover)
            .build(),
        )
      }
    }
  }

  val miniPlayer = viewState.miniPlayer
  val density = LocalDensity.current
  val hideThresholdPx = with(density) { 20.dp.toPx() }
  val revealThresholdPx = with(density) { 10.dp.toPx() }
  val hiddenTranslationPx = with(density) { 96.dp.toPx() }

  var miniPlayerVisible by rememberSaveable { mutableStateOf(true) }
  var scrollAccumulator by remember { mutableFloatStateOf(0f) }

  LaunchedEffect(activeTab, miniPlayer?.bookId) {
    miniPlayerVisible = true
    scrollAccumulator = 0f
  }

  val miniPlayerScrollConnection = remember(hideThresholdPx, revealThresholdPx) {
    object : NestedScrollConnection {
      override fun onPreScroll(
        available: Offset,
        source: NestedScrollSource,
      ): Offset {
        if (source != NestedScrollSource.UserInput) return Offset.Zero
        val dy = available.y
        if (dy < -0.5f) {
          // Scrolling down -> accumulate negative delta and hide mini player
          scrollAccumulator = if (scrollAccumulator > 0f) dy else (scrollAccumulator + dy)
          if (scrollAccumulator <= -hideThresholdPx && miniPlayerVisible) {
            miniPlayerVisible = false
          }
        } else if (dy > 0.5f) {
          // Pulling back up -> reveal mini player gently
          scrollAccumulator = if (scrollAccumulator < 0f) dy else (scrollAccumulator + dy)
          if (scrollAccumulator >= revealThresholdPx && !miniPlayerVisible) {
            miniPlayerVisible = true
          }
        }
        return Offset.Zero
      }
    }
  }

  val miniPlayerRevealState = animateFloatAsState(
    targetValue = if (miniPlayerVisible) 1f else 0f,
    animationSpec = tween(durationMillis = 240, easing = FastOutSlowInEasing),
    label = "mini_player_scroll_visibility",
  )
  val showMiniPlayerState = remember(miniPlayer) {
    derivedStateOf { miniPlayer != null && miniPlayerRevealState.value > 0.01f }
  }
  val showMiniPlayer by showMiniPlayerState

  Box(modifier = modifier.fillMaxSize()) {
    // 下层内容区（不再录制离屏毛玻璃背景，滑动更轻快）
    Box(
      modifier = Modifier
        .fillMaxSize()
        .nestedScroll(miniPlayerScrollConnection),
    ) {
      Box(
        modifier = Modifier
          .fillMaxSize()
          .keepAliveTabVisibility(activeTab == ClioMainTab.Listening),
      ) {
        ListeningTabScreen(
          featuredBook = viewState.featuredListeningBook,
          alsoListeningBooks = viewState.alsoListeningBooks,
          hasAnyBooks = viewState.hasAnyBooks,
          isLoading = viewState.isLoading,
          searchQuery = viewState.searchQuery,
          searchExpanded = searchExpanded,
          hasMiniPlayer = miniPlayer != null,
          showPermissionBugCard = viewState.showStoragePermissionBugCard,
          enableSharedElement = enableSharedElement,
          onPermissionBugCardClick = viewModel::onPermissionBugCardClick,
          onToggleSearch = {
            if (searchExpanded) {
              searchExpanded = false
              viewModel.onSearchQueryChange("")
            } else {
              searchExpanded = true
            }
          },
          onSearchQueryChange = viewModel::onSearchQueryChange,
          onBookClick = viewModel::onBookClick,
          onBookLongClick = { actionMenuBook = it },
          onGoToLibrary = onNavigateToLibrary,
          onOpenFolderPicker = viewModel::onOpenFolderPicker,
        )
      }

      if (libraryTabMounted) {
        Box(
          modifier = Modifier
            .fillMaxSize()
            .keepAliveTabVisibility(activeTab == ClioMainTab.Library),
        ) {
          LibraryTabScreen(
            books = viewState.libraryBooks,
            hasAnyBooks = viewState.hasAnyBooks,
            isLoading = viewState.isLoading,
            columnCount = viewState.gridColumnCount,
            sortOrder = viewState.sortOrder,
            statusFilter = viewState.libraryStatusFilter,
            statusCounts = viewState.libraryStatusCounts,
            availableCategories = viewState.availableCategories,
            selectedCategory = viewState.selectedCategory,
            showAuthor = viewState.showAuthor,
            bookSources = viewState.bookSources,
            searchQuery = viewState.searchQuery,
            searchExpanded = searchExpanded,
            hasMiniPlayer = miniPlayer != null,
            showPermissionBugCard = viewState.showStoragePermissionBugCard,
            enableSharedElement = enableSharedElement,
            onPermissionBugCardClick = viewModel::onPermissionBugCardClick,
            onToggleSearch = {
              if (searchExpanded) {
                searchExpanded = false
                viewModel.onSearchQueryChange("")
              } else {
                searchExpanded = true
              }
            },
            onSearchQueryChange = viewModel::onSearchQueryChange,
            onCycleColumns = viewModel::onCycleGridColumnCount,
            onSortOrderChange = viewModel::onSortOrderChange,
            onStatusFilterSelect = viewModel::onLibraryStatusFilterSelect,
            onCategorySelect = viewModel::onFolderCategorySelect,
            onAddCustomCategoryClick = { showAddCategoryDialog = true },
            onRemoteSourceClick = { showRemoteReservedDialog = true },
            onBookClick = viewModel::onBookClick,
            onBookLongClick = { actionMenuBook = it },
            onOpenFolderPicker = viewModel::onOpenFolderPicker,
          )
        }
      }
    }

    // 底部纯净温润浮岛播放条（仅在「在听」与「书库」显示，下滑自动隐藏、往回轻拉弹回）
    if (showMiniPlayer && miniPlayer != null) {
      FloatingGlassMiniPlayer(
        model = miniPlayer.model,
        backdropState = null,
        onOpenPlayer = { if (miniPlayerVisible) viewModel.onBookClick(miniPlayer.bookId) },
        onRewindClick = { if (miniPlayerVisible) viewModel.onRewindClick() },
        onPlayPauseClick = { if (miniPlayerVisible) viewModel.playPause() },
        modifier = Modifier
          .align(Alignment.BottomCenter)
          .padding(start = 16.dp, end = 16.dp, bottom = 12.dp)
          .graphicsLayer {
            val progress = miniPlayerRevealState.value
            translationY = (1f - progress) * hiddenTranslationPx
            alpha = progress
          },
      )
    }

    SnackbarHost(
      hostState = snackbarHostState,
      modifier = Modifier
        .align(Alignment.BottomCenter)
        .padding(bottom = if (miniPlayer != null) 82.dp else 12.dp),
    ) { data ->
      Snackbar(
        snackbarData = data,
        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
        contentColor = MaterialTheme.colorScheme.onSurface,
        actionColor = MaterialTheme.colorScheme.primary,
      )
    }
  }

  // 轻量长按菜单
  actionMenuBook?.let { target ->
    BookQuickActionSheet(
      book = target,
      onDismiss = { actionMenuBook = null },
      onToggleCompleted = {
        if (target.isCompleted) {
          viewModel.onResetBookProgress(target.id)
          scope.launch {
            snackbarHostState.showSnackbar(
              message = String.format(resetToastFmt, target.name),
              duration = SnackbarDuration.Short,
            )
          }
        } else {
          viewModel.onMarkBookCompleted(target.id)
          scope.launch {
            snackbarHostState.showSnackbar(
              message = String.format(completedToastFmt, target.name),
              duration = SnackbarDuration.Short,
            )
          }
        }
      },
      onAssignCategory = { assignCategoryBook = target },
      onResetProgress = {
        viewModel.onResetBookProgress(target.id)
        scope.launch {
          snackbarHostState.showSnackbar(
            message = String.format(resetToastFmt, target.name),
            duration = SnackbarDuration.Short,
          )
        }
      },
      onShowInfo = { infoBook = target },
      onEditTitle = {
        scope.launch {
          editBookTitleViewModel.onItemClick(target.id, BottomSheetItem.Title)
        }
      },
      onChangeCover = {
        scope.launch {
          fileCoverViewModel.onItemClick(target.id, BottomSheetItem.FileCover)
          coverPickerLauncher.launch("image/*")
        }
      },
    )
  }

  // 归入分类弹窗
  assignCategoryBook?.let { target ->
    AssignCategoryDialog(
      book = target,
      availableCategories = viewState.availableCategories,
      onAssign = { category ->
        viewModel.onAssignBookCategory(target.id, category)
        scope.launch {
          snackbarHostState.showSnackbar(
            message = String.format(categoryToastFmt, target.name),
            duration = SnackbarDuration.Short,
          )
        }
      },
      onDismiss = { assignCategoryBook = null },
    )
  }

  // 新建自定义分类弹窗
  if (showAddCategoryDialog) {
    AddCustomCategoryDialog(
      onConfirm = viewModel::onAddCustomCategory,
      onDismiss = { showAddCategoryDialog = false },
    )
  }

  // 书籍信息弹窗
  infoBook?.let { target ->
    BookInfoDialog(
      book = target,
      onDismiss = { infoBook = null },
    )
  }

  // 远端书库预留说明弹窗
  if (showRemoteReservedDialog) {
    AlertDialog(
      onDismissRequest = { showRemoteReservedDialog = false },
      title = { Text(stringResource(StringsR.string.settings_item_remote_library)) },
      text = { Text(stringResource(StringsR.string.settings_remote_library_message)) },
      confirmButton = {
        TextButton(onClick = { showRemoteReservedDialog = false }) {
          Text(stringResource(StringsR.string.common_dialog_ok))
        }
      },
    )
  }

  // 复用既有修改书名弹窗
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
