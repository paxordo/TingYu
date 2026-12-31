package de.clio.features.bookOverview.overview

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.State
import de.clio.core.data.BookId
import de.clio.core.data.BookSortOrder
import de.clio.core.data.source.BookSourceDescriptor

@Immutable
data class BookOverviewViewState(
  val books: Map<BookOverviewCategory, Map<BookId, State<BookOverviewItemViewState>>>,
  val layoutMode: BookOverviewLayoutMode,
  val playButtonState: PlayButtonState?,
  val showAddBookHint: Boolean,
  val showSearchIcon: Boolean,
  val isLoading: Boolean,
  val searchQuery: String,
  val showStoragePermissionBugCard: Boolean,
  val showFolderPickerIcon: Boolean,
  val dialog: Dialog?,
  val selectedBookIds: Set<BookId> = emptySet(),
  val gridColumnCount: Int = 2,
  val sortOrder: BookSortOrder = BookSortOrder.Default,
  val selectedTab: OverviewTab = OverviewTab.Books,
  val queueBooks: List<BookOverviewItemViewState> = emptyList(),
  val queueCount: Int = 0,
  val currentBook: BookOverviewItemViewState? = null,
  val hideActiveBookInOverview: Boolean = true,
  val initialCategory: BookOverviewCategory? = null,
  // 第 3 场：在听 / 书库 / 分类 / 毛玻璃悬浮播放条状态
  val featuredListeningBook: LibraryBookItem? = null,
  val alsoListeningBooks: List<LibraryBookItem> = emptyList(),
  val libraryBooks: List<LibraryBookItem> = emptyList(),
  val libraryStatusFilter: LibraryStatusFilter = LibraryStatusFilter.ALL,
  val libraryStatusCounts: LibraryStatusCounts = LibraryStatusCounts(),
  val availableCategories: List<String> = emptyList(),
  val selectedCategory: String? = null,
  val showAuthor: Boolean = false,
  val miniPlayer: MiniPlayerBookState? = null,
  val bookSources: List<BookSourceDescriptor> = emptyList(),
  val hasAnyBooks: Boolean = false,
) {

  val inSelectionMode: Boolean = selectedBookIds.isNotEmpty()
  val allBookIds: Set<BookId> get() = if (selectedTab == OverviewTab.Queue) {
    queueBooks.map { it.id }.toSet()
  } else {
    books.values.flatMap { it.keys }.toSet()
  }

  companion object {
    val Loading = BookOverviewViewState(
      books = mapOf(),
      layoutMode = BookOverviewLayoutMode.List,
      playButtonState = null,
      showAddBookHint = false,
      showSearchIcon = false,
      isLoading = true,
      searchQuery = "",
      showStoragePermissionBugCard = false,
      showFolderPickerIcon = true,
      dialog = null,
      gridColumnCount = 2,
    )
  }

  enum class PlayButtonState {
    Playing,
    Paused,
  }

  enum class Dialog {
    FolderPickerMovedToSettings,
  }
}
