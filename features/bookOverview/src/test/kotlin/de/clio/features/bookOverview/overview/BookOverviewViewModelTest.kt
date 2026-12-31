package de.clio.features.bookOverview.overview

import androidx.datastore.core.DataStore
import app.cash.molecule.RecompositionMode
import app.cash.molecule.launchMolecule
import app.cash.turbine.test
import de.clio.core.common.AppInfoProvider
import de.clio.core.common.DispatcherProvider
import de.clio.core.data.Book
import de.clio.core.data.BookContent
import de.clio.core.data.BookId
import de.clio.core.data.BookSortOrder
import de.clio.core.data.GridMode
import de.clio.core.data.KioskModeDemoData
import de.clio.core.data.repo.BookRepository
import de.clio.core.data.source.BookSourceDescriptor
import de.clio.core.data.source.BookSourceRegistry
import de.clio.core.data.source.BookSourceType
import de.clio.core.featureflag.MemoryFeatureFlag
import de.clio.core.playback.LivePlaybackState
import de.clio.core.playback.PlayerController
import de.clio.core.playback.overlay
import de.clio.core.playback.playstate.PlayStateManager
import de.clio.core.scanner.DeviceHasStoragePermissionBug
import de.clio.core.scanner.MediaScanTrigger
import de.clio.core.ui.GridCount
import de.clio.features.bookOverview.book
import de.clio.features.bookOverview.chapter
import de.clio.navigation.Destination
import de.clio.navigation.Navigator
import io.mockk.Runs
import io.mockk.every
import io.mockk.just
import io.mockk.mockk
import io.mockk.verify
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.flow.updateAndGet
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.yield
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.time.Instant

class BookOverviewViewModelTest {

  private val testDispatcher = UnconfinedTestDispatcher()
  private val dispatcherProvider = DispatcherProvider(testDispatcher, testDispatcher, testDispatcher)

  private val fakeSourceRegistry = object : BookSourceRegistry {
    override fun allSources(): List<BookSourceDescriptor> = listOf(
      BookSourceDescriptor(
        id = "local",
        displayName = "本地",
        type = BookSourceType.Local,
      ),
    )
  }

  @Test
  fun `state updates the current book item from live playback`() = runTest {
    val currentBook = book(name = "Current", time = 1_000)
    val otherBook = book(name = "Other", time = 2_000)
    val livePlaybackFlow = MutableStateFlow<LivePlaybackState?>(null)
    val viewModel = createViewModel(
      books = listOf(currentBook, otherBook),
      currentBookId = currentBook.id,
      playerController = mockk<PlayerController> {
        every { livePlaybackStateFlow(currentBook.id) } returns livePlaybackFlow
      },
      experimentalPlaybackPersistenceFeatureFlag = MemoryFeatureFlag(true),
    )

    backgroundScope.launchMolecule(RecompositionMode.Immediate) {
      viewModel.state()
    }.test {
      val initial = awaitItem()
      val initialCurrentItem = initial.currentBook(currentBook.id)
      val initialOtherItem = initial.currentBook(otherBook.id)
      val initialKeys = initial.books.values.flatMap { it.keys }

      assertEquals(expected = currentBook.toItemViewState(), actual = initialCurrentItem)
      assertEquals(expected = otherBook.toItemViewState(), actual = initialOtherItem)

      val livePlaybackState = LivePlaybackState(
        bookId = currentBook.id,
        chapterId = currentBook.chapters.first().id,
        positionMs = 6_000,
        isPlaying = true,
        playbackSpeed = 1F,
      )
      livePlaybackFlow.value = livePlaybackState
      val updated = awaitItem()
      assertEquals(expected = initialKeys, actual = updated.books.values.flatMap { it.keys })
      assertEquals(expected = currentBook.overlay(livePlaybackState).toItemViewState(), actual = updated.currentBook(currentBook.id))
      assertEquals(expected = initialOtherItem, actual = updated.currentBook(otherBook.id))
      assertEquals(expected = 0.6f, actual = updated.miniPlayer?.model?.chapterProgress)
    }
  }

  @Test
  fun `onSearchQueryChange filters books in-place`() = runTest {
    val book1 = book(name = "Harry Potter", time = 1_000)
    val book2 = book(name = "Lord of the Rings", time = 2_000)
    val viewModel = createViewModel(books = listOf(book1, book2))

    backgroundScope.launchMolecule(RecompositionMode.Immediate) {
      viewModel.state()
    }.test {
      val initial = awaitItem()
      assertEquals(expected = listOf(book1.id, book2.id), actual = initial.books.values.flatMap { it.keys })

      viewModel.onSearchQueryChange("potter")
      val filtered = awaitItem()
      assertEquals(expected = "potter", actual = filtered.searchQuery)
      assertEquals(expected = listOf(book1.id), actual = filtered.books.values.flatMap { it.keys })
      assertEquals(expected = listOf(book1.id), actual = filtered.libraryBooks.map { it.id })

      viewModel.onSearchQueryChange("")
      val reset = awaitItem()
      assertEquals(expected = listOf(book1.id, book2.id), actual = reset.books.values.flatMap { it.keys })
    }
  }

  @Test
  fun `state uses demo books in kiosk mode`() = runTest {
    val viewModel = createViewModel(kioskModeFeatureFlag = MemoryFeatureFlag(true))

    backgroundScope.launchMolecule(RecompositionMode.Immediate) {
      viewModel.state()
    }.test {
      val state = awaitItem()
      assertEquals(
        expected = KioskModeDemoData.demoAudiobooks.map { it.id },
        actual = state.books.getValue(BookOverviewCategory.OVERVIEW).keys.toList(),
      )
      assertEquals(expected = "Echoes of Tomorrow", actual = state.currentBook(KioskModeDemoData.currentlyPlaying.id).name)
    }
  }

  @Test
  fun `folder picker icon is hidden when folder picker in settings flag is true`() = runTest {
    val viewModel = createViewModel(
      folderPickerInSettingsFeatureFlag = MemoryFeatureFlag(true),
      folderPickerMovedDialogShownStore = MemoryDataStore(false),
    )

    backgroundScope.launchMolecule(RecompositionMode.Immediate) {
      viewModel.state()
    }.test {
      assertEquals(expected = false, actual = awaitItem().showFolderPickerIcon)
    }
  }

  @Test
  fun `folder picker icon is shown once when flag is false`() = runTest {
    val viewModel = createViewModel(
      folderPickerInSettingsFeatureFlag = MemoryFeatureFlag(false),
      folderPickerMovedDialogShownStore = MemoryDataStore(false),
    )

    backgroundScope.launchMolecule(RecompositionMode.Immediate) {
      viewModel.state()
    }.test {
      assertEquals(expected = true, actual = awaitItem().showFolderPickerIcon)
    }
  }

  @Test
  fun `folder picker icon is hidden when moved dialog was shown`() = runTest {
    val viewModel = createViewModel(
      folderPickerInSettingsFeatureFlag = MemoryFeatureFlag(false),
      folderPickerMovedDialogShownStore = MemoryDataStore(true),
    )

    backgroundScope.launchMolecule(RecompositionMode.Immediate) {
      viewModel.state()
    }.test {
      assertEquals(expected = false, actual = awaitItem().showFolderPickerIcon)
    }
  }

  @Test
  fun `folder picker icon is hidden for installs on migration cutoff date`() = runTest {
    val viewModel = createViewModel(
      folderPickerInSettingsFeatureFlag = MemoryFeatureFlag(false),
      folderPickerMovedDialogShownStore = MemoryDataStore(false),
      appInfoProvider = appInfoProvider(installTime = Instant.parse("2026-06-17T00:00:00Z")),
    )

    backgroundScope.launchMolecule(RecompositionMode.Immediate) {
      viewModel.state()
    }.test {
      assertEquals(expected = false, actual = awaitItem().showFolderPickerIcon)
    }
  }

  @Test
  fun `folder picker click shows moved dialog instead of navigating`() = runTest {
    val navigator = mockk<Navigator>(relaxed = true)
    val viewModel = createViewModel(
      navigator = navigator,
      folderPickerInSettingsFeatureFlag = MemoryFeatureFlag(false),
      folderPickerMovedDialogShownStore = MemoryDataStore(false),
    )

    backgroundScope.launchMolecule(RecompositionMode.Immediate) {
      viewModel.state()
    }.test {
      assertEquals(expected = null, actual = awaitItem().dialog)

      viewModel.onBookFolderClick()

      assertEquals(expected = BookOverviewViewState.Dialog.FolderPickerMovedToSettings, actual = awaitItem().dialog)
      verify(exactly = 0) {
        navigator.goTo(Destination.FolderPicker)
      }
    }
  }

  @Test
  fun `dismissing moved dialog marks it shown and hides folder picker icon`() = runTest {
    val folderPickerMovedDialogShownStore = MemoryDataStore(false)
    val viewModel = createViewModel(
      folderPickerInSettingsFeatureFlag = MemoryFeatureFlag(false),
      folderPickerMovedDialogShownStore = folderPickerMovedDialogShownStore,
    )

    backgroundScope.launchMolecule(RecompositionMode.Immediate) {
      viewModel.state()
    }.test {
      assertEquals(expected = true, actual = awaitItem().showFolderPickerIcon)

      viewModel.onBookFolderClick()
      assertEquals(expected = BookOverviewViewState.Dialog.FolderPickerMovedToSettings, actual = awaitItem().dialog)

      viewModel.onFolderPickerMovedDialogDismiss()

      val dismissed = awaitItem()
      assertEquals(expected = null, actual = dismissed.dialog)
      if (dismissed.showFolderPickerIcon) {
        assertEquals(expected = false, actual = awaitItem().showFolderPickerIcon)
      } else {
        assertEquals(expected = false, actual = dismissed.showFolderPickerIcon)
      }
    }
  }

  @Test
  fun `onSortOrderChange updates sort order and sorts books accordingly`() = runTest {
    val bookA = book(name = "Alpha", lastPlayedAt = java.time.Instant.ofEpochMilli(100))
    val bookZ = book(name = "Zeta", lastPlayedAt = java.time.Instant.ofEpochMilli(200))
    val viewModel = createViewModel(books = listOf(bookA, bookZ))

    backgroundScope.launchMolecule(RecompositionMode.Immediate) {
      viewModel.state()
    }.test {
      val initial = awaitItem()
      assertEquals(BookSortOrder.BY_LAST_PLAYED, initial.sortOrder)
      assertEquals(listOf(bookZ.id, bookA.id), initial.libraryBooks.map { it.id })

      viewModel.onSortOrderChange(BookSortOrder.BY_NAME_ASC)
      val updated = awaitItem()
      assertEquals(BookSortOrder.BY_NAME_ASC, updated.sortOrder)
      assertEquals(listOf(bookA.id, bookZ.id), updated.libraryBooks.map { it.id })
    }
  }

  @Test
  fun `listening tab separates featured hero and also listening shelf`() = runTest {
    val ch = chapter(duration = 100_000L)
    val current = book(
      name = "晚明",
      chapters = listOf(ch),
      time = 40_000L,
      lastPlayedAt = java.time.Instant.ofEpochMilli(300),
    )
    val recent = book(
      name = "三岛由纪夫传",
      chapters = listOf(ch),
      time = 20_000L,
      lastPlayedAt = java.time.Instant.ofEpochMilli(250),
    )
    val older = book(
      name = "十分钟冥想",
      chapters = listOf(ch),
      time = 10_000L,
      lastPlayedAt = java.time.Instant.ofEpochMilli(100),
    )
    val unbegun = book(
      name = "人类简史",
      chapters = listOf(ch),
      time = 0L,
      lastPlayedAt = java.time.Instant.EPOCH,
    )
    val completed = book(
      name = "已完结",
      chapters = listOf(ch),
      time = 100_000L,
      lastPlayedAt = java.time.Instant.ofEpochMilli(500),
    )

    val viewModel = createViewModel(
      books = listOf(current, recent, older, unbegun, completed),
      currentBookId = current.id,
    )

    backgroundScope.launchMolecule(RecompositionMode.Immediate) {
      viewModel.state()
    }.test {
      val state = awaitItem()
      assertEquals(expected = current.id, actual = state.featuredListeningBook?.id)
      assertEquals(expected = listOf(recent.id, older.id), actual = state.alsoListeningBooks.map { it.id })
      assertNotNull(state.miniPlayer)
      assertEquals(expected = "晚明", actual = state.miniPlayer.model.title)
    }
  }

  @Test
  fun `library filters by status and folder or custom categories`() = runTest {
    val ch = chapter(duration = 100_000L)
    val bLitUnbegun = book(
      name = "晚明",
      chapters = listOf(ch),
      time = 0L,
      folderCategory = "01 文学艺术",
    )
    val bHistStarted = book(
      name = "人类简史",
      chapters = listOf(ch),
      time = 30_000L,
      folderCategory = "02 历史文明",
    )
    val bEconCompleted = book(
      name = "金融的本质",
      chapters = listOf(ch),
      time = 100_000L,
      folderCategory = "04 经济金融",
    )
    val repo = FakeBookRepository(listOf(bLitUnbegun, bHistStarted, bEconCompleted))
    val viewModel = createViewModel(bookRepo = repo)

    backgroundScope.launchMolecule(RecompositionMode.Immediate) {
      viewModel.state()
    }.test {
      val initial = awaitItem()
      assertEquals(LibraryStatusFilter.ALL, initial.libraryStatusFilter)
      assertEquals(LibraryStatusCounts(unbegun = 1, all = 3, completed = 1), initial.libraryStatusCounts)
      assertEquals(listOf("01 文学艺术", "02 历史文明", "04 经济金融"), initial.availableCategories)
      assertEquals(3, initial.libraryBooks.size)

      viewModel.onLibraryStatusFilterSelect(LibraryStatusFilter.UNBEGUN)
      val unbegunState = awaitItem()
      assertEquals(listOf(bLitUnbegun.id), unbegunState.libraryBooks.map { it.id })

      viewModel.onLibraryStatusFilterSelect(LibraryStatusFilter.ALL)
      awaitItem()

      viewModel.onFolderCategorySelect("02 历史文明")
      val histState = awaitItem()
      assertEquals(listOf(bHistStarted.id), histState.libraryBooks.map { it.id })

      viewModel.onAssignBookCategory(bLitUnbegun.id, "睡前常听")
      val afterAssign = awaitItem()
      assertEquals(true, "睡前常听" in afterAssign.availableCategories)

      viewModel.onFolderCategorySelect("睡前常听")
      val customCatState = awaitItem()
      assertEquals(listOf(bLitUnbegun.id), customCatState.libraryBooks.map { it.id })
    }
  }

  @Test
  fun `column cycling and mark completed or reset progress update state`() = runTest {
    val ch = chapter(duration = 100_000L)
    val b = book(name = "晚明", chapters = listOf(ch), time = 25_000L)
    val repo = FakeBookRepository(listOf(b))
    val viewModel = createViewModel(bookRepo = repo)

    backgroundScope.launchMolecule(RecompositionMode.Immediate) {
      viewModel.state()
    }.test {
      val initial = awaitItem()
      assertEquals(2, initial.gridColumnCount)
      assertEquals(false, initial.libraryBooks.single().isCompleted)

      viewModel.onCycleGridColumnCount()
      assertEquals(3, awaitItem().gridColumnCount)
      viewModel.onCycleGridColumnCount()
      assertEquals(1, awaitItem().gridColumnCount)
      viewModel.onCycleGridColumnCount()
      assertEquals(2, awaitItem().gridColumnCount)

      viewModel.onMarkBookCompleted(b.id)
      val completedState = awaitItem()
      assertEquals(true, completedState.libraryBooks.single().isCompleted)

      viewModel.onResetBookProgress(b.id)
      val resetState = awaitItem()
      assertEquals(false, resetState.libraryBooks.single().isCompleted)
      assertEquals(0, resetState.libraryBooks.single().progressPercent)
      assertNull(resetState.featuredListeningBook)
    }
  }

  private fun BookOverviewViewState.currentBook(bookId: BookId): BookOverviewItemViewState {
    return books.values.firstNotNullOf { it[bookId]?.value }
  }

  private fun createViewModel(
    books: List<Book> = emptyList(),
    bookRepo: BookRepository = FakeBookRepository(books),
    currentBookId: BookId? = null,
    playerController: PlayerController = mockk(relaxed = true),
    folderPickerInSettingsFeatureFlag: MemoryFeatureFlag<Boolean> = MemoryFeatureFlag(false),
    folderPickerMovedDialogShownStore: DataStore<Boolean> = MemoryDataStore(false),
    experimentalPlaybackPersistenceFeatureFlag: MemoryFeatureFlag<Boolean> = MemoryFeatureFlag(false),
    kioskModeFeatureFlag: MemoryFeatureFlag<Boolean> = MemoryFeatureFlag(false),
    navigator: Navigator = mockk(relaxed = true),
    appInfoProvider: AppInfoProvider = appInfoProvider(),
  ): BookOverviewViewModel {
    return BookOverviewViewModel(
      queueRepo = FakeBookQueueRepository(),
      repo = bookRepo,
      mediaScanner = mockk<MediaScanTrigger> {
        every { scannerActive } returns MutableStateFlow(false)
        every { scan(any()) } just Runs
      },
      playStateManager = PlayStateManager(),
      playerController = playerController,
      currentBookStoreDataStore = MemoryDataStore(currentBookId),
      folderPickerMovedDialogShownStore = folderPickerMovedDialogShownStore,
      gridModeStore = MemoryDataStore(GridMode.LIST),
      gridColumnCountStore = MemoryDataStore(2),
      bookSortOrderStore = MemoryDataStore(BookSortOrder.Default),
      rememberSelectedCategoryStore = MemoryDataStore(false),
      lastSelectedCategoryStore = MemoryDataStore(null),
      completionThresholdStore = MemoryDataStore(30),
      hideActiveBookInOverviewStore = MemoryDataStore(true),
      showAuthorStore = MemoryDataStore(false),
      customCategoriesStore = MemoryDataStore(emptyList()),
      libraryStatusFilterStore = MemoryDataStore(LibraryStatusFilter.ALL.name),
      bookSourceRegistry = fakeSourceRegistry,
      gridCount = mockk<GridCount> {
        every { useGridAsDefault() } returns false
      },
      navigator = navigator,
      appInfoProvider = appInfoProvider,
      deviceHasStoragePermissionBug = mockk<DeviceHasStoragePermissionBug> {
        every { hasBug } returns MutableStateFlow(false)
      },
      folderPickerInSettingsFeatureFlag = folderPickerInSettingsFeatureFlag,
      experimentalPlaybackPersistenceFeatureFlag = experimentalPlaybackPersistenceFeatureFlag,
      kioskModeFeatureFlag = kioskModeFeatureFlag,
      dispatcherProvider = dispatcherProvider,
    )
  }

  private fun appInfoProvider(installTime: Instant = Instant.parse("2026-06-16T00:00:00Z")): AppInfoProvider {
    return mockk {
      every { this@mockk.installTime } returns installTime
    }
  }
}

private class FakeBookRepository(initial: List<Book>) : BookRepository {

  private val state = MutableStateFlow(initial)

  override fun flow(): Flow<List<Book>> = state

  override suspend fun all(): List<Book> = state.value

  override fun flow(id: BookId): Flow<Book?> = state.map { list -> list.firstOrNull { it.id == id } }

  override suspend fun get(id: BookId): Book? = state.value.firstOrNull { it.id == id }

  override suspend fun updateBook(
    id: BookId,
    update: (BookContent) -> BookContent,
  ) {
    state.update { list ->
      list.map { book ->
        if (book.id == id) book.update(update) else book
      }
    }
  }
}

private class MemoryDataStore<T>(initial: T) : DataStore<T> {

  private val value = MutableStateFlow(initial)

  override val data: Flow<T> get() = value

  override suspend fun updateData(transform: suspend (t: T) -> T): T {
    return value.updateAndGet { transform(it) }
  }
}
