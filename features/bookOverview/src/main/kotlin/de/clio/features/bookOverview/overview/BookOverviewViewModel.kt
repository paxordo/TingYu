package de.clio.features.bookOverview.overview

import android.content.Intent
import android.os.Build
import android.provider.Settings
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.core.net.toUri
import androidx.datastore.core.DataStore
import de.clio.core.common.AppInfoProvider
import de.clio.core.common.AppLocaleHelper
import de.clio.core.common.DispatcherProvider
import de.clio.core.common.MainScope
import de.clio.core.common.comparator.NaturalOrderComparator
import de.clio.core.data.Book
import de.clio.core.data.BookId
import de.clio.core.data.BookSortOrder
import de.clio.core.data.GridMode
import de.clio.core.data.KioskModeDemoData
import de.clio.core.data.repo.BookQueueRepository
import de.clio.core.data.repo.BookRepository
import de.clio.core.data.source.BookSourceRegistry
import de.clio.core.data.store.BookSortOrderStore
import de.clio.core.data.store.CompletionThresholdStore
import de.clio.core.data.store.CurrentBookStore
import de.clio.core.data.store.CustomCategoriesStore
import de.clio.core.data.store.FolderPickerMovedDialogShownStore
import de.clio.core.data.store.GridColumnCountStore
import de.clio.core.data.store.GridModeStore
import de.clio.core.data.store.HideActiveBookInOverviewStore
import de.clio.core.data.store.LastSelectedCategoryStore
import de.clio.core.data.store.LibraryStatusFilterStore
import de.clio.core.data.store.RememberSelectedCategoryStore
import de.clio.core.data.store.ShowAuthorStore
import de.clio.core.featureflag.ExperimentalPlaybackPersistenceQualifier
import de.clio.core.featureflag.FeatureFlag
import de.clio.core.featureflag.FolderPickerInSettingsFeatureFlagQualifier
import de.clio.core.featureflag.KioskModeFeatureFlagQualifier
import de.clio.core.playback.LivePlaybackState
import de.clio.core.playback.PlayerController
import de.clio.core.playback.overlay
import de.clio.core.playback.playstate.PlayStateManager
import de.clio.core.scanner.DeviceHasStoragePermissionBug
import de.clio.core.scanner.MediaScanTrigger
import de.clio.core.ui.FloatingMiniPlayerModel
import de.clio.core.ui.GridCount
import de.clio.features.bookOverview.di.BookOverviewScope
import de.clio.navigation.Destination
import de.clio.navigation.Navigator
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn
import kotlinx.coroutines.launch
import kotlin.time.Instant

@SingleIn(BookOverviewScope::class)
@Inject
class BookOverviewViewModel(
  private val repo: BookRepository,
  private val queueRepo: BookQueueRepository,
  private val mediaScanner: MediaScanTrigger,
  private val playStateManager: PlayStateManager,
  private val playerController: PlayerController,
  @CurrentBookStore
  private val currentBookStoreDataStore: DataStore<BookId?>,
  @FolderPickerMovedDialogShownStore
  private val folderPickerMovedDialogShownStore: DataStore<Boolean>,
  @GridModeStore
  private val gridModeStore: DataStore<GridMode>,
  @GridColumnCountStore
  private val gridColumnCountStore: DataStore<Int>,
  @BookSortOrderStore
  private val bookSortOrderStore: DataStore<BookSortOrder>,
  @RememberSelectedCategoryStore
  private val rememberSelectedCategoryStore: DataStore<Boolean>,
  @LastSelectedCategoryStore
  private val lastSelectedCategoryStore: DataStore<String?>,
  @CompletionThresholdStore
  private val completionThresholdStore: DataStore<Int>,
  @HideActiveBookInOverviewStore
  private val hideActiveBookInOverviewStore: DataStore<Boolean>,
  @ShowAuthorStore
  private val showAuthorStore: DataStore<Boolean>,
  @CustomCategoriesStore
  private val customCategoriesStore: DataStore<List<String>>,
  @LibraryStatusFilterStore
  private val libraryStatusFilterStore: DataStore<String>,
  private val bookSourceRegistry: BookSourceRegistry,
  private val gridCount: GridCount,
  private val navigator: Navigator,
  private val appInfoProvider: AppInfoProvider,
  private val deviceHasStoragePermissionBug: DeviceHasStoragePermissionBug,
  @FolderPickerInSettingsFeatureFlagQualifier
  private val folderPickerInSettingsFeatureFlag: FeatureFlag<Boolean>,
  @ExperimentalPlaybackPersistenceQualifier
  private val experimentalPlaybackPersistenceFeatureFlag: FeatureFlag<Boolean>,
  @KioskModeFeatureFlagQualifier
  private val kioskModeFeatureFlag: FeatureFlag<Boolean>,
  dispatcherProvider: DispatcherProvider,
) {

  private val scope = MainScope(dispatcherProvider)
  private var query by mutableStateOf("")
  private var dialog by mutableStateOf<BookOverviewViewState.Dialog?>(null)
  private var selectedBookIds by mutableStateOf<Set<BookId>>(emptySet())
  private var selectedTab by mutableStateOf(OverviewTab.Books)
  private var selectedFolderCategory by mutableStateOf<String?>(null)

  private var lastGridMode: GridMode? = null
  private var lastGridColumnCount: Int = 2
  private var lastBooks: List<Book> = emptyList()
  private var hasLoadedBooks by mutableStateOf(false)
  private var lastCurrentBookId: BookId? = null
  private var lastPlayState = PlayStateManager.PlayState.Paused
  private var lastScannerActive = false
  private var lastFolderPickerMovedDialogShown = false
  private var lastQueueIds: List<BookId> = emptyList()
  private var lastShowAuthor = false
  private var lastCustomCategories: List<String> = emptyList()
  private var lastLibraryStatusFilterRaw = LibraryStatusFilter.ALL.name
  private var lastSortOrder = BookSortOrder.Default
  private var lastCompletionThreshold = 30

  init {
    scope.launch {
      gridModeStore.data.collect { lastGridMode = it }
    }
    scope.launch {
      gridColumnCountStore.data.collect { lastGridColumnCount = it }
    }
    scope.launch {
      repo.flow().collect {
        lastBooks = it
        hasLoadedBooks = true
      }
    }
    scope.launch {
      currentBookStoreDataStore.data.collect { lastCurrentBookId = it }
    }
    scope.launch {
      playStateManager.playStateFlow.collect { lastPlayState = it }
    }
    scope.launch {
      mediaScanner.scannerActive.collect { lastScannerActive = it }
    }
    scope.launch {
      folderPickerMovedDialogShownStore.data.collect { lastFolderPickerMovedDialogShown = it }
    }
    scope.launch {
      queueRepo.queueFlow.collect { lastQueueIds = it }
    }
    scope.launch {
      showAuthorStore.data.collect { lastShowAuthor = it }
    }
    scope.launch {
      customCategoriesStore.data.collect { lastCustomCategories = it }
    }
    scope.launch {
      libraryStatusFilterStore.data.collect { lastLibraryStatusFilterRaw = it }
    }
    scope.launch {
      bookSortOrderStore.data.collect { lastSortOrder = it }
    }
    scope.launch {
      completionThresholdStore.data.collect { lastCompletionThreshold = it }
    }
  }

  fun attach() {
    mediaScanner.scan()
  }

  @Composable
  fun state(): BookOverviewViewState {
    val _ = AppLocaleHelper.localeVersion.collectAsState().value
    val kioskMode = remember { kioskModeFeatureFlag.get() }
    if (kioskMode) return kioskModeState()

    val playState = remember { playStateManager.playStateFlow }
      .collectAsState(initial = lastPlayState).value
    val hasStoragePermissionBug = remember { deviceHasStoragePermissionBug.hasBug }
      .collectAsState().value
    val books = remember { repo.flow() }
      .collectAsState(initial = lastBooks).value
    val currentBookId = remember { currentBookStoreDataStore.data }
      .collectAsState(initial = lastCurrentBookId).value
    val scannerActive = remember { mediaScanner.scannerActive }
      .collectAsState(initial = lastScannerActive).value
    val folderPickerMovedDialogShown = remember { folderPickerMovedDialogShownStore.data }
      .collectAsState(initial = lastFolderPickerMovedDialogShown).value
    val gridMode = remember { gridModeStore.data }
      .collectAsState(initial = lastGridMode).value
      ?: return BookOverviewViewState.Loading
    val gridColumnCount = remember { gridColumnCountStore.data }
      .collectAsState(initial = lastGridColumnCount).value.coerceIn(1, 3)
    val showAuthor = remember { showAuthorStore.data }
      .collectAsState(initial = lastShowAuthor).value
    val customCategories = remember { customCategoriesStore.data }
      .collectAsState(initial = lastCustomCategories).value
    val libraryStatusFilterRaw = remember { libraryStatusFilterStore.data }
      .collectAsState(initial = lastLibraryStatusFilterRaw).value
    val libraryStatusFilter = remember(libraryStatusFilterRaw) {
      LibraryStatusFilter.fromStorage(libraryStatusFilterRaw)
    }

    val isInitialBooksLoading = !hasLoadedBooks
    val noBooks = hasLoadedBooks && !scannerActive && books.isEmpty()

    val layoutMode = when (gridMode) {
      GridMode.LIST -> BookOverviewLayoutMode.List
      GridMode.GRID -> BookOverviewLayoutMode.Grid
      GridMode.FOLLOW_DEVICE -> if (gridCount.useGridAsDefault()) {
        BookOverviewLayoutMode.Grid
      } else {
        BookOverviewLayoutMode.List
      }
    }

    val experimentalPlaybackPersistence = experimentalPlaybackPersistenceFeatureFlag.get()
    val livePlaybackState: State<LivePlaybackState?> = if (experimentalPlaybackPersistence && currentBookId != null) {
      remember(currentBookId) {
        playerController.livePlaybackStateFlow(currentBookId)
      }.collectAsState(null)
    } else {
      remember { mutableStateOf(null) }
    }

    val resolvedBooks = books.map { book ->
      val livePlayback = if (book.id == currentBookId) livePlaybackState.value else null
      if (livePlayback != null && livePlayback.bookId == book.id) {
        book.overlay(livePlayback)
      } else {
        book
      }
    }

    val filteredBooks = if (query.isNotBlank()) {
      val q = query.trim().lowercase()
      resolvedBooks.filter { book ->
        book.content.name.lowercase().contains(q) ||
          (book.content.author?.lowercase()?.contains(q) == true) ||
          (book.content.series?.lowercase()?.contains(q) == true) ||
          (book.content.narrator?.lowercase()?.contains(q) == true) ||
          (book.content.folderCategory?.lowercase()?.contains(q) == true) ||
          (book.content.customCategory?.lowercase()?.contains(q) == true)
      }
    } else {
      resolvedBooks
    }

    val sortOrder = remember { bookSortOrderStore.data }
      .collectAsState(initial = lastSortOrder).value

    val rememberSelectedCategory = remember { rememberSelectedCategoryStore.data }
      .collectAsState(initial = false).value

    val lastSelectedCategoryName = remember { lastSelectedCategoryStore.data }
      .collectAsState(initial = null).value

    val initialCategory = remember(rememberSelectedCategory, lastSelectedCategoryName) {
      if (rememberSelectedCategory && lastSelectedCategoryName != null) {
        runCatching { BookOverviewCategory.valueOf(lastSelectedCategoryName) }.getOrNull()
      } else {
        null
      }
    }

    val completionThreshold = remember { completionThresholdStore.data }
      .collectAsState(initial = lastCompletionThreshold).value

    val hideActiveBookInOverview = remember { hideActiveBookInOverviewStore.data }
      .collectAsState(initial = true).value

    val queueIds = remember { queueRepo.queueFlow }
      .collectAsState(initial = lastQueueIds).value

    val filteredBookMap = remember(filteredBooks) { filteredBooks.associateBy { it.id } }
    val queueBooks = queueIds.mapNotNull { bookId ->
      filteredBookMap[bookId]?.toItemViewState(completionThreshold)
    }

    val currentBook = currentBookId?.let { id ->
      resolvedBooks.firstOrNull { it.id == id }
    }?.takeUnless {
      it.categorizeByStatus(completionThreshold) == BookOverviewCategory.COMPLETED
    }?.toItemViewState(completionThreshold)

    // ===== 第 3 场：「在听」页状态 =====
    val startedBooksSorted = resolvedBooks
      .filter { it.categorizeByStatus(completionThreshold) == BookOverviewCategory.STARTED }
      .sortedByDescending { it.content.lastPlayedAt }

    val currentResolvedBook = currentBookId?.let { id ->
      resolvedBooks.firstOrNull { it.id == id }
    }
    val featuredBookEntity = when {
      currentResolvedBook != null && currentResolvedBook.categorizeByStatus(completionThreshold) != BookOverviewCategory.COMPLETED -> {
        currentResolvedBook
      }
      startedBooksSorted.isNotEmpty() -> startedBooksSorted.first()
      currentResolvedBook != null -> currentResolvedBook
      else -> null
    }

    val listeningFilteredSource = if (query.isNotBlank()) filteredBooks else resolvedBooks
    val featuredListeningBook = featuredBookEntity
      ?.takeIf { entity -> query.isBlank() || filteredBookMap.containsKey(entity.id) }
      ?.toLibraryBookItem(completionThreshold)
    val alsoListeningBooks = listeningFilteredSource
      .filter { book ->
        book.id != featuredBookEntity?.id &&
          book.categorizeByStatus(completionThreshold) == BookOverviewCategory.STARTED
      }
      .sortedByDescending { it.content.lastPlayedAt }
      .map { it.toLibraryBookItem(completionThreshold) }

    val miniPlayerBook = currentResolvedBook ?: featuredBookEntity
    val isPlaying = playState == PlayStateManager.PlayState.Playing
    val miniPlayer = miniPlayerBook?.let { book ->
      val item = book.toLibraryBookItem(completionThreshold)
      MiniPlayerBookState(
        bookId = book.id,
        model = FloatingMiniPlayerModel(
          title = item.name,
          chapterName = item.currentChapterName,
          coverUrl = item.cover,
          chapterProgress = item.chapterProgress,
          isPlaying = isPlaying,
        ),
      )
    }

    // ===== 第 3 场：「书库」页分类、状态与列数状态 =====
    val availableCategories = remember(books, customCategories) {
      buildSet {
        books.forEach { book ->
          book.content.folderCategory?.trim()?.takeIf { it.isNotEmpty() }?.let(::add)
          book.content.customCategory?.trim()?.takeIf { it.isNotEmpty() }?.let(::add)
        }
        customCategories.forEach { cat ->
          cat.trim().takeIf { it.isNotEmpty() }?.let(::add)
        }
      }.sortedWith(NaturalOrderComparator.stringComparator)
    }

    val effectiveSelectedCategory = selectedFolderCategory?.takeIf { it in availableCategories }

    val categoryScopedBooks = if (effectiveSelectedCategory != null) {
      filteredBooks.filter { book ->
        val eff = book.content.customCategory?.trim()?.takeIf { it.isNotEmpty() }
          ?: book.content.folderCategory?.trim()?.takeIf { it.isNotEmpty() }
        eff == effectiveSelectedCategory
      }
    } else {
      filteredBooks
    }

    var unbegunCount = 0
    var completedCount = 0
    categoryScopedBooks.forEach { book ->
      when (book.categorizeByStatus(completionThreshold)) {
        BookOverviewCategory.UNBEGUN -> unbegunCount++
        BookOverviewCategory.COMPLETED -> completedCount++
        else -> Unit
      }
    }
    val libraryStatusCounts = LibraryStatusCounts(
      unbegun = unbegunCount,
      all = categoryScopedBooks.size,
      completed = completedCount,
    )

    val libraryBooks = categoryScopedBooks
      .filter { book ->
        val status = book.categorizeByStatus(completionThreshold)
        when (libraryStatusFilter) {
          LibraryStatusFilter.UNBEGUN -> status == BookOverviewCategory.UNBEGUN
          LibraryStatusFilter.ALL -> true
          LibraryStatusFilter.COMPLETED -> status == BookOverviewCategory.COMPLETED
        }
      }
      .sortedWith(sortOrder)
      .map { it.toLibraryBookItem(completionThreshold) }

    val sourceDescriptors = remember(bookSourceRegistry) {
      bookSourceRegistry.allSources()
    }

    return BookOverviewViewState(
      layoutMode = layoutMode,
      gridColumnCount = gridColumnCount,
      sortOrder = sortOrder,
      selectedTab = selectedTab,
      queueBooks = queueBooks,
      queueCount = queueIds.size,
      currentBook = currentBook,
      hideActiveBookInOverview = hideActiveBookInOverview,
      initialCategory = initialCategory,
      books = books
        .filter { query.isBlank() || filteredBookMap.containsKey(it.id) }
        .groupBy { book ->
          val livePlayback = if (book.id == currentBookId) livePlaybackState.value else null
          val actualBook = if (livePlayback != null) book.overlay(livePlayback) else book
          actualBook.categorizeByStatus(completionThreshold)
        }
        .mapValues { (_, categoryBooks) ->
          categoryBooks
            .sortedWith(sortOrder)
            .associate { book ->
              book.id to book.itemViewState(
                currentBookId = currentBookId,
                livePlaybackState = { livePlaybackState.value },
                completionThreshold = completionThreshold,
              )
            }
        }
        .toSortedMap(),
      playButtonState = if (isPlaying) {
        BookOverviewViewState.PlayButtonState.Playing
      } else {
        BookOverviewViewState.PlayButtonState.Paused
      }.takeIf { currentBookId != null },
      showAddBookHint = if (hasStoragePermissionBug) {
        false
      } else {
        noBooks
      },
      showSearchIcon = books.isNotEmpty(),
      isLoading = isInitialBooksLoading || scannerActive,
      searchQuery = query,
      showStoragePermissionBugCard = hasStoragePermissionBug,
      showFolderPickerIcon = !folderPickerInSettingsFeatureFlag.get() &&
        !folderPickerMovedDialogShown &&
        appInfoProvider.installTime < FolderPickerMigrationInstallTimeCutoff,
      dialog = dialog,
      selectedBookIds = selectedBookIds,
      featuredListeningBook = featuredListeningBook,
      alsoListeningBooks = alsoListeningBooks,
      libraryBooks = libraryBooks,
      libraryStatusFilter = libraryStatusFilter,
      libraryStatusCounts = libraryStatusCounts,
      availableCategories = availableCategories,
      selectedCategory = effectiveSelectedCategory,
      showAuthor = showAuthor,
      miniPlayer = miniPlayer,
      bookSources = sourceDescriptors,
      hasAnyBooks = books.isNotEmpty(),
    )
  }

  fun onTabSelected(tab: OverviewTab) {
    selectedTab = tab
    selectedBookIds = emptySet()
  }

  fun onDeleteSelectedFromQueue() {
    val selected = selectedBookIds
    if (selected.isNotEmpty()) {
      scope.launch {
        queueRepo.removeFromQueue(selected)
      }
      onClearSelection()
    }
  }

  fun onReorderQueue(bookIds: List<BookId>) {
    scope.launch {
      queueRepo.reorder(bookIds)
    }
  }

  fun onSortOrderChange(order: BookSortOrder) {
    scope.launch {
      bookSortOrderStore.updateData { order }
    }
  }

  fun onCategorySelected(category: BookOverviewCategory?) {
    scope.launch {
      lastSelectedCategoryStore.updateData { category?.name }
    }
  }

  fun onLibraryStatusFilterSelect(filter: LibraryStatusFilter) {
    scope.launch {
      libraryStatusFilterStore.updateData { filter.name }
    }
  }

  fun onFolderCategorySelect(category: String?) {
    selectedFolderCategory = category
  }

  fun onAddCustomCategory(name: String) {
    val trimmed = name.trim()
    if (trimmed.isEmpty()) return
    scope.launch {
      customCategoriesStore.updateData { existing ->
        if (trimmed in existing) existing else existing + trimmed
      }
    }
  }

  fun onAssignBookCategory(
    bookId: BookId,
    category: String?,
  ) {
    val normalized = category?.trim()?.takeIf { it.isNotEmpty() }
    scope.launch {
      if (normalized != null) {
        customCategoriesStore.updateData { existing ->
          if (normalized in existing) existing else existing + normalized
        }
      }
      repo.updateBook(bookId) { content ->
        content.copy(customCategory = normalized)
      }
    }
  }

  fun onMarkBookCompleted(bookId: BookId) {
    scope.launch {
      val book = repo.get(bookId) ?: return@launch
      val lastChapter = book.chapters.lastOrNull() ?: return@launch
      repo.updateBook(bookId) { content ->
        content.copy(
          currentChapter = lastChapter.id,
          positionInChapter = lastChapter.duration,
        )
      }
    }
  }

  fun onResetBookProgress(bookId: BookId) {
    scope.launch {
      val book = repo.get(bookId) ?: return@launch
      val firstChapter = book.chapters.firstOrNull() ?: return@launch
      repo.updateBook(bookId) { content ->
        content.copy(
          currentChapter = firstChapter.id,
          positionInChapter = 0L,
          lastPlayedAt = java.time.Instant.EPOCH,
        )
      }
    }
  }

  fun onGridColumnCountChange(count: Int) {
    scope.launch {
      gridColumnCountStore.updateData { count.coerceIn(1, 3) }
    }
  }

  fun onCycleGridColumnCount() {
    val next = when (lastGridColumnCount.coerceIn(1, 3)) {
      1 -> 2
      2 -> 3
      else -> 1
    }
    onGridColumnCountChange(next)
  }

  fun onOpenFolderPicker() {
    navigator.goTo(Destination.FolderPicker)
  }

  fun onRewindClick() {
    playerController.rewind()
  }

  private fun kioskModeState(): BookOverviewViewState {
    val demoBooks = KioskModeDemoData.demoAudiobooks
    val filteredBooks = if (query.isNotBlank()) {
      val q = query.trim().lowercase()
      demoBooks.filter {
        it.title.lowercase().contains(q) || it.author.lowercase().contains(q)
      }
    } else {
      demoBooks
    }
    return BookOverviewViewState(
      layoutMode = BookOverviewLayoutMode.List,
      books = mapOf(
        BookOverviewCategory.OVERVIEW to filteredBooks.associate { book ->
          book.id to mutableStateOf(
            BookOverviewItemViewState(
              name = book.title,
              author = book.author,
              cover = book.coverUrl,
              progress = book.progress / 100F,
              id = book.id,
              remainingTime = book.remaining,
            ),
          )
        },
      ),
      playButtonState = BookOverviewViewState.PlayButtonState.Paused,
      showAddBookHint = false,
      showSearchIcon = true,
      isLoading = false,
      searchQuery = query,
      showStoragePermissionBugCard = false,
      showFolderPickerIcon = false,
      dialog = null,
      selectedBookIds = emptySet(),
      hasAnyBooks = demoBooks.isNotEmpty(),
    )
  }

  fun onSettingsClick() {
    navigator.goTo(Destination.Settings)
  }

  fun onBookClick(id: BookId) {
    if (selectedBookIds.isNotEmpty()) {
      toggleSelection(id)
    } else {
      navigator.goTo(Destination.Playback(id))
    }
  }

  fun onBookLongClick(id: BookId) {
    toggleSelection(id)
  }

  private fun toggleSelection(id: BookId) {
    selectedBookIds = if (id in selectedBookIds) {
      selectedBookIds - id
    } else {
      selectedBookIds + id
    }
  }

  fun onSelectAllClick(allIds: Set<BookId>) {
    selectedBookIds = if (selectedBookIds.size == allIds.size && allIds.isNotEmpty()) {
      emptySet()
    } else {
      allIds
    }
  }

  fun onClearSelection() {
    selectedBookIds = emptySet()
  }

  fun onAddSelectedToQueue() {
    val selected = selectedBookIds.toList()
    if (selected.isNotEmpty()) {
      scope.launch {
        queueRepo.addToQueue(selected)
      }
      onClearSelection()
    }
  }

  fun onBookFolderClick() {
    dialog = BookOverviewViewState.Dialog.FolderPickerMovedToSettings
  }

  fun onFolderPickerMovedDialogDismiss() {
    dialog = null
    scope.launch {
      folderPickerMovedDialogShownStore.updateData { true }
    }
  }

  fun onSearchQueryChange(query: String) {
    this.query = query
  }

  fun playPause() {
    playerController.playPause()
  }

  fun onPermissionBugCardClick() {
    if (Build.VERSION.SDK_INT >= 30) {
      navigator.goTo(
        Destination.Activity(
          Intent(Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION)
            .setData("package:com.android.externalstorage".toUri()),
        ),
      )
    }
  }
}

private val FolderPickerMigrationInstallTimeCutoff = Instant.parse("2026-06-17T00:00:00Z")

@Composable
private fun Book.itemViewState(
  currentBookId: BookId?,
  livePlaybackState: () -> LivePlaybackState?,
  completionThreshold: Int,
): State<BookOverviewItemViewState> {
  if (id != currentBookId) {
    return rememberUpdatedState(toItemViewState(completionThreshold))
  }
  val currentPlaybackState by rememberUpdatedState(livePlaybackState)
  return remember(this, currentBookId, completionThreshold) {
    derivedStateOf {
      val livePlayback = currentPlaybackState()
      if (livePlayback != null) {
        overlay(livePlayback)
      } else {
        this
      }.toItemViewState(completionThreshold)
    }
  }
}
