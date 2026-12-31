package de.clio.features.bookOverview.views

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.SheetValue
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import de.clio.core.data.BookId
import de.clio.core.data.BookSortOrder
import de.clio.core.data.source.BookSourceDescriptor
import de.clio.core.ui.LocalIsDarkTheme
import de.clio.core.ui.icons.ClioCustomIcons
import de.clio.core.ui.icons.ClioIcons
import de.clio.core.ui.sharedCoverElementModifier
import de.clio.core.ui.softWarmCoverShadow
import de.clio.features.bookOverview.overview.LibraryBookItem
import de.clio.features.bookOverview.overview.LibraryStatusCounts
import de.clio.features.bookOverview.overview.LibraryStatusFilter
import de.clio.core.strings.R as StringsR
import de.clio.core.ui.R as UiR

@Composable
internal fun LibraryTabScreen(
  books: List<LibraryBookItem>,
  hasAnyBooks: Boolean,
  isLoading: Boolean = false,
  columnCount: Int,
  sortOrder: BookSortOrder,
  statusFilter: LibraryStatusFilter,
  statusCounts: LibraryStatusCounts,
  availableCategories: List<String>,
  selectedCategory: String?,
  showAuthor: Boolean,
  bookSources: List<BookSourceDescriptor>,
  searchQuery: String,
  searchExpanded: Boolean,
  hasMiniPlayer: Boolean,
  showPermissionBugCard: Boolean,
  enableSharedElement: Boolean = true,
  onPermissionBugCardClick: () -> Unit,
  onToggleSearch: () -> Unit,
  onSearchQueryChange: (String) -> Unit,
  onCycleColumns: () -> Unit,
  onSortOrderChange: (BookSortOrder) -> Unit,
  onStatusFilterSelect: (LibraryStatusFilter) -> Unit,
  onCategorySelect: (String?) -> Unit,
  onAddCustomCategoryClick: () -> Unit,
  onRemoteSourceClick: () -> Unit,
  onBookClick: (BookId) -> Unit,
  onBookLongClick: (LibraryBookItem) -> Unit,
  onOpenFolderPicker: () -> Unit,
  modifier: Modifier = Modifier,
) {
  var sortSheetVisible by remember { mutableStateOf(false) }
  var sourceMenuExpanded by remember { mutableStateOf(false) }

  Column(
    modifier = modifier
      .fillMaxSize()
      .background(MaterialTheme.colorScheme.background)
      .windowInsetsPadding(WindowInsets.statusBars),
  ) {
    // 顶栏：「书库」+ 搜索 / 1-2-3 列切换 / 排序
    Row(
      modifier = Modifier
        .fillMaxWidth()
        .padding(start = 20.dp, end = 8.dp, top = 12.dp, bottom = 6.dp),
      horizontalArrangement = Arrangement.SpaceBetween,
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Text(
        text = stringResource(StringsR.string.nav_tab_library),
        fontSize = 24.sp,
        fontWeight = FontWeight.Bold,
        letterSpacing = (-0.3).sp,
        color = MaterialTheme.colorScheme.onBackground,
      )

      Row(
        verticalAlignment = Alignment.CenterVertically,
      ) {
        IconButton(onClick = onToggleSearch) {
          Icon(
            imageVector = if (searchExpanded) ClioIcons.Close else ClioCustomIcons.SearchFlat,
            contentDescription = stringResource(StringsR.string.library_search_placeholder),
            tint = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.85f),
            modifier = Modifier.size(23.dp),
          )
        }

        IconButton(onClick = onCycleColumns) {
          val columnIcon = when (columnCount) {
            1 -> ClioCustomIcons.ColumnsOneFlat
            3 -> ClioCustomIcons.ColumnsThreeFlat
            else -> ClioCustomIcons.ColumnsTwoFlat
          }
          Icon(
            imageVector = columnIcon,
            contentDescription = stringResource(StringsR.string.library_columns_switch),
            tint = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.85f),
            modifier = Modifier.size(23.dp),
          )
        }

        IconButton(onClick = { sortSheetVisible = true }) {
          Icon(
            imageVector = ClioCustomIcons.SortFlat,
            contentDescription = stringResource(StringsR.string.book_sort_title),
            tint = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.85f),
            modifier = Modifier.size(23.dp),
          )
        }
      }
    }

    AnimatedVisibility(
      visible = searchExpanded,
      enter = expandVertically(tween(180)) + fadeIn(tween(150)),
      exit = shrinkVertically(tween(160)) + fadeOut(tween(120)),
    ) {
      MinimalInlineSearchBar(
        query = searchQuery,
        onQueryChange = onSearchQueryChange,
        onClear = { onSearchQueryChange("") },
        modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp),
      )
    }

    // 第一行筛选：全部 / 未听 / 已听完 + 右侧「本地 ▾ / 远端书库」入口
    Row(
      modifier = Modifier
        .fillMaxWidth()
        .padding(horizontal = 16.dp, vertical = 6.dp),
      horizontalArrangement = Arrangement.SpaceBetween,
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Row(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        StatusPillChip(
          label = "${stringResource(StringsR.string.library_status_all)} ${statusCounts.all}",
          selected = statusFilter == LibraryStatusFilter.ALL,
          onClick = { onStatusFilterSelect(LibraryStatusFilter.ALL) },
        )
        StatusPillChip(
          label = "${stringResource(StringsR.string.library_status_unbegun)} ${statusCounts.unbegun}",
          selected = statusFilter == LibraryStatusFilter.UNBEGUN,
          onClick = { onStatusFilterSelect(LibraryStatusFilter.UNBEGUN) },
        )
        StatusPillChip(
          label = "${stringResource(StringsR.string.library_status_completed)} ${statusCounts.completed}",
          selected = statusFilter == LibraryStatusFilter.COMPLETED,
          onClick = { onStatusFilterSelect(LibraryStatusFilter.COMPLETED) },
        )
      }

      Box {
        val firstSource = bookSources.firstOrNull()
        val localSourceLabel = if (firstSource == null || firstSource.type == de.clio.core.data.source.BookSourceType.Local) {
          stringResource(StringsR.string.library_source_local)
        } else {
          firstSource.displayName
        }
        Surface(
          shape = CircleShape,
          color = MaterialTheme.colorScheme.surfaceContainerLow,
          border = androidx.compose.foundation.BorderStroke(
            width = 0.75.dp,
            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f),
          ),
          modifier = Modifier
            .clip(CircleShape)
            .clickable { sourceMenuExpanded = true },
        ) {
          Text(
            text = "$localSourceLabel ▾",
            fontSize = 12.5.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 11.dp, vertical = 6.dp),
          )
        }

        DropdownMenu(
          expanded = sourceMenuExpanded,
          onDismissRequest = { sourceMenuExpanded = false },
          containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
          shape = RoundedCornerShape(16.dp),
        ) {
          DropdownMenuItem(
            text = {
              Text(
                text = localSourceLabel,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.primary,
              )
            },
            trailingIcon = {
              Icon(
                imageVector = ClioIcons.Check,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(18.dp),
              )
            },
            onClick = { sourceMenuExpanded = false },
          )
          DropdownMenuItem(
            text = {
              Text(
                text = stringResource(StringsR.string.library_source_remote_reserved),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            },
            onClick = {
              sourceMenuExpanded = false
              onRemoteSourceClick()
            },
          )
        }
      }
    }

    // 第二行分类：文件夹自动分类 + 自定义分类 + 末尾 "+"（单层目录且无自定义分类时自动隐藏）
    if (availableCategories.isNotEmpty()) {
      Row(
        modifier = Modifier
          .fillMaxWidth()
          .horizontalScroll(rememberScrollState())
          .padding(horizontal = 16.dp, vertical = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        CategoryPillChip(
          label = stringResource(StringsR.string.library_category_all_folders),
          selected = selectedCategory == null,
          onClick = { onCategorySelect(null) },
        )
        availableCategories.forEach { category ->
          CategoryPillChip(
            label = category,
            selected = selectedCategory == category,
            onClick = { onCategorySelect(category) },
          )
        }
        CategoryPillChip(
          label = "+",
          selected = false,
          onClick = onAddCustomCategoryClick,
        )
      }
      Spacer(modifier = Modifier.height(4.dp))
    }

    if (showPermissionBugCard) {
      Box(modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp)) {
        PermissionBugCard(onPermissionBugCardClick = onPermissionBugCardClick)
      }
    }

    // 主内容区
    val bottomPadding = if (hasMiniPlayer) 108.dp else 28.dp
    if (books.isEmpty()) {
      if (isLoading && !hasAnyBooks && searchQuery.isBlank()) {
        Box(
          modifier = Modifier
            .fillMaxSize()
            .padding(bottom = bottomPadding),
        )
      } else {
        LibraryEmptyState(
          hasAnyBooks = hasAnyBooks,
          searchQuery = searchQuery,
          onOpenFolderPicker = onOpenFolderPicker,
          modifier = Modifier
            .fillMaxSize()
            .padding(bottom = bottomPadding),
        )
      }
    } else if (columnCount == 1) {
      LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(
          start = 18.dp,
          end = 18.dp,
          top = 4.dp,
          bottom = bottomPadding,
        ),
      ) {
        itemsIndexed(books, key = { _, b -> b.id.value }) { index, book ->
          LibraryFramelessListRow(
            book = book,
            showAuthor = showAuthor,
            enableSharedElement = enableSharedElement,
            onClick = { onBookClick(book.id) },
            onLongClick = { onBookLongClick(book) },
          )
          if (index < books.lastIndex) {
            HorizontalDivider(
              modifier = Modifier.padding(start = 86.dp),
              thickness = 0.5.dp,
              color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f),
            )
          }
        }
      }
    } else {
      val spacing = if (columnCount == 2) 14.dp else 11.dp
      LazyVerticalGrid(
        columns = GridCells.Fixed(columnCount),
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(
          start = 16.dp,
          end = 16.dp,
          top = 6.dp,
          bottom = bottomPadding,
        ),
        horizontalArrangement = Arrangement.spacedBy(spacing),
        verticalArrangement = Arrangement.spacedBy(if (columnCount == 2) 18.dp else 15.dp),
      ) {
        items(books, key = { it.id.value }) { book ->
          LibraryGridBookCard(
            book = book,
            columnCount = columnCount,
            showAuthor = showAuthor,
            enableSharedElement = enableSharedElement,
            onClick = { onBookClick(book.id) },
            onLongClick = { onBookLongClick(book) },
          )
        }
      }
    }
  }

  if (sortSheetVisible) {
    LibrarySortBottomSheet(
      selectedOrder = sortOrder,
      onSelect = { order ->
        sortSheetVisible = false
        onSortOrderChange(order)
      },
      onDismiss = { sortSheetVisible = false },
    )
  }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun LibrarySortBottomSheet(
  selectedOrder: BookSortOrder,
  onSelect: (BookSortOrder) -> Unit,
  onDismiss: () -> Unit,
) {
  ModalBottomSheet(
    onDismissRequest = onDismiss,
    sheetState = rememberBottomSheetState(
      initialValue = SheetValue.Hidden,
      enabledValues = setOf(SheetValue.Hidden, SheetValue.Expanded),
    ),
    containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
    shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
  ) {
    Column(
      modifier = Modifier
        .fillMaxWidth()
        .navigationBarsPadding()
        .padding(horizontal = 20.dp),
      verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
      Text(
        text = stringResource(StringsR.string.library_sort_sheet_title),
        style = MaterialTheme.typography.titleMedium,
        fontWeight = FontWeight.Bold,
        modifier = Modifier.padding(bottom = 4.dp),
      )

      BookSortOrder.entries.forEach { order ->
        val selected = order == selectedOrder
        Surface(
          onClick = { onSelect(order) },
          shape = RoundedCornerShape(16.dp),
          color = if (selected) {
            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.72f)
          } else {
            MaterialTheme.colorScheme.surfaceContainerHigh
          },
          modifier = Modifier.fillMaxWidth(),
        ) {
          Row(
            modifier = Modifier
              .fillMaxWidth()
              .padding(horizontal = 16.dp, vertical = 14.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Text(
              text = order.displayLabel(),
              style = MaterialTheme.typography.bodyLarge,
              fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
              color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
            )
            if (selected) {
              Icon(
                imageVector = ClioIcons.Check,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(19.dp),
              )
            }
          }
        }
      }

      Spacer(modifier = Modifier.height(14.dp))
    }
  }
}

@Composable
private fun StatusPillChip(
  label: String,
  selected: Boolean,
  onClick: () -> Unit,
) {
  val bg = if (selected) {
    MaterialTheme.colorScheme.primaryContainer
  } else {
    MaterialTheme.colorScheme.surfaceContainerLow
  }
  val fg = if (selected) {
    MaterialTheme.colorScheme.primary
  } else {
    MaterialTheme.colorScheme.onSurfaceVariant
  }
  Box(
    modifier = Modifier
      .clip(CircleShape)
      .background(bg)
      .clickable(onClick = onClick)
      .padding(horizontal = 12.dp, vertical = 6.dp),
  ) {
    Text(
      text = label,
      style = TextStyle(
        fontSize = 13.sp,
        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
        fontFeatureSettings = "tnum",
      ),
      color = fg,
    )
  }
}

@Composable
private fun CategoryPillChip(
  label: String,
  selected: Boolean,
  onClick: () -> Unit,
) {
  val bg = if (selected) {
    MaterialTheme.colorScheme.surfaceContainerHighest
  } else {
    MaterialTheme.colorScheme.surfaceContainerLow
  }
  val fg = if (selected) {
    MaterialTheme.colorScheme.onSurface
  } else {
    MaterialTheme.colorScheme.onSurfaceVariant
  }
  Box(
    modifier = Modifier
      .clip(CircleShape)
      .background(bg)
      .clickable(onClick = onClick)
      .padding(horizontal = 11.dp, vertical = 5.dp),
  ) {
    Text(
      text = label,
      fontSize = 12.5.sp,
      fontWeight = if (selected) FontWeight.Medium else FontWeight.Normal,
      color = fg,
      maxLines = 1,
    )
  }
}

/**
 * v7 定稿书库 1 列：放大 72dp 封面 + 无外框清爽行。
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun LibraryFramelessListRow(
  book: LibraryBookItem,
  showAuthor: Boolean,
  enableSharedElement: Boolean,
  onClick: () -> Unit,
  onLongClick: () -> Unit,
) {
  val isDark = LocalIsDarkTheme.current
  val coverShape = RoundedCornerShape(16.dp)
  val statusLabel = book.progressShortLabel()
  val secondarySubtitle = remember(book.author, showAuthor, book.isCompleted, book.progressPercent, book.compactRemaining, book.totalDurationFormatted) {
    when {
      showAuthor && !book.author.isNullOrBlank() -> book.author
      book.isCompleted -> book.totalDurationFormatted
      book.progressPercent > 0 -> book.compactRemaining
      else -> book.totalDurationFormatted
    }
  }

  Row(
    modifier = Modifier
      .fillMaxWidth()
      .combinedClickable(
        interactionSource = remember { MutableInteractionSource() },
        indication = null,
        onClick = onClick,
        onLongClick = onLongClick,
      )
      .padding(vertical = 11.dp),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(14.dp),
  ) {
    AsyncImage(
      model = book.cover,
      contentDescription = book.name,
      contentScale = ContentScale.Crop,
      error = painterResource(id = UiR.drawable.album_art),
      fallback = painterResource(id = UiR.drawable.album_art),
      modifier = Modifier
        .size(72.dp)
        .softWarmCoverShadow(
          cornerRadius = 16.dp,
          isDark = isDark,
          blurRadius = 5.5.dp,
          offsetY = 1.5.dp,
          lightAlpha = 0.11f,
        )
        .clip(coverShape)
        .background(MaterialTheme.colorScheme.surfaceContainerHigh)
        .then(if (enableSharedElement) Modifier.sharedCoverElementModifier(book.id, cornerRadius = 16.dp) else Modifier),
    )

    Column(
      modifier = Modifier.weight(1f),
      verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
      Text(
        text = book.name,
        fontSize = 15.5.sp,
        fontWeight = FontWeight.SemiBold,
        color = MaterialTheme.colorScheme.onBackground,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
      )
      if (secondarySubtitle.isNotBlank()) {
        Text(
          text = secondarySubtitle,
          fontSize = 12.5.sp,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
      }
      Spacer(modifier = Modifier.height(3.dp))
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        val rawProgress = book.progress.coerceIn(0f, 1f)
        val displayProgress = if (rawProgress > 0f) maxOf(rawProgress, 0.05f) else 0f
        val trackColor = MaterialTheme.colorScheme.onSurface.copy(alpha = if (isDark) 0.14f else 0.12f)
        Box(
          modifier = Modifier
            .weight(1f)
            .height(4.dp)
            .clip(CircleShape)
            .background(trackColor),
        ) {
          if (displayProgress > 0f) {
            Box(
              modifier = Modifier
                .fillMaxHeight()
                .fillMaxWidth(displayProgress)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.primary),
            )
          }
        }
        Text(
          text = statusLabel,
          style = TextStyle(
            fontSize = 11.5.sp,
            fontFeatureSettings = "tnum",
          ),
          color = MaterialTheme.colorScheme.onSurfaceVariant,
          maxLines = 1,
        )
      }
    }
  }
}

/**
 * v7 定稿书库 2 列 / 3 列：外层底角不裁切进度条，确保进度条头尾完整显示；已听进度保底可见宽度。
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun LibraryGridBookCard(
  book: LibraryBookItem,
  columnCount: Int,
  showAuthor: Boolean,
  enableSharedElement: Boolean,
  onClick: () -> Unit,
  onLongClick: () -> Unit,
) {
  val isDark = LocalIsDarkTheme.current
  val isTwoCols = columnCount == 2
  val cornerDp = if (isTwoCols) 18.dp else 15.dp
  val coverShape = RoundedCornerShape(cornerDp)
  val trackColor = MaterialTheme.colorScheme.onSurface.copy(alpha = if (isDark) 0.14f else 0.12f)
  val rawProgress = book.progress.coerceIn(0f, 1f)
  val displayProgress = if (rawProgress > 0f) maxOf(rawProgress, 0.06f) else 0f

  Column(
    modifier = Modifier
      .fillMaxWidth()
      .combinedClickable(
        interactionSource = remember { MutableInteractionSource() },
        indication = null,
        onClick = onClick,
        onLongClick = onLongClick,
      )
      .padding(bottom = 2.dp),
  ) {
    AsyncImage(
      model = book.cover,
      contentDescription = book.name,
      contentScale = ContentScale.Crop,
      error = painterResource(id = UiR.drawable.album_art),
      fallback = painterResource(id = UiR.drawable.album_art),
      modifier = Modifier
        .fillMaxWidth()
        .aspectRatio(1f)
        .softWarmCoverShadow(
          cornerRadius = cornerDp,
          isDark = isDark,
          blurRadius = 6.dp,
          offsetY = 1.5.dp,
          lightAlpha = 0.11f,
        )
        .clip(coverShape)
        .background(MaterialTheme.colorScheme.surfaceContainerHigh)
        .then(if (enableSharedElement) Modifier.sharedCoverElementModifier(book.id, cornerRadius = cornerDp) else Modifier),
    )

    Spacer(modifier = Modifier.height(7.dp))

    Text(
      text = book.name,
      fontSize = if (isTwoCols) 14.sp else 12.5.sp,
      fontWeight = FontWeight.SemiBold,
      color = MaterialTheme.colorScheme.onBackground,
      maxLines = 1,
      overflow = TextOverflow.Ellipsis,
    )

    if (showAuthor && !book.author.isNullOrBlank()) {
      Text(
        text = book.author,
        fontSize = if (isTwoCols) 12.sp else 11.sp,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
      )
    }

    Spacer(modifier = Modifier.height(6.dp))

    Box(
      modifier = Modifier
        .fillMaxWidth()
        .height(if (isTwoCols) 4.dp else 3.5.dp)
        .clip(CircleShape)
        .background(trackColor),
    ) {
      if (displayProgress > 0f) {
        Box(
          modifier = Modifier
            .fillMaxHeight()
            .fillMaxWidth(displayProgress)
            .clip(CircleShape)
            .background(MaterialTheme.colorScheme.primary),
        )
      }
    }
  }
}

@Composable
private fun LibraryEmptyState(
  hasAnyBooks: Boolean,
  searchQuery: String,
  onOpenFolderPicker: () -> Unit,
  modifier: Modifier = Modifier,
) {
  Box(
    modifier = modifier.padding(horizontal = 32.dp),
    contentAlignment = Alignment.Center,
  ) {
    Column(
      horizontalAlignment = Alignment.CenterHorizontally,
      verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
      Text(
        text = when {
          searchQuery.isNotBlank() -> stringResource(StringsR.string.search_no_results, searchQuery)
          !hasAnyBooks -> stringResource(StringsR.string.folder_type_book_example_empty)
          else -> stringResource(StringsR.string.library_empty_filtered)
        },
        fontSize = 15.sp,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        textAlign = TextAlign.Center,
      )
      if (!hasAnyBooks) {
        Spacer(modifier = Modifier.height(6.dp))
        Button(
          onClick = onOpenFolderPicker,
          shape = CircleShape,
          colors = ButtonDefaults.buttonColors(
            containerColor = MaterialTheme.colorScheme.primary,
            contentColor = MaterialTheme.colorScheme.onPrimary,
          ),
        ) {
          Text(stringResource(StringsR.string.listening_empty_action_add_folder))
        }
      }
    }
  }
}

@Composable
private fun LibraryBookItem.progressShortLabel(): String = when {
  isCompleted -> stringResource(StringsR.string.library_book_completed_short)
  progressPercent <= 0 -> stringResource(StringsR.string.library_book_unstarted)
  else -> "${progressPercent}%"
}

@Composable
private fun BookSortOrder.displayLabel(): String = when (this) {
  BookSortOrder.BY_LAST_PLAYED -> stringResource(StringsR.string.book_sort_by_last_played)
  BookSortOrder.BY_ADDED_AT -> stringResource(StringsR.string.book_sort_by_added_at)
  BookSortOrder.BY_NAME_ASC -> stringResource(StringsR.string.book_sort_by_name_asc)
  BookSortOrder.BY_NAME_DESC -> stringResource(StringsR.string.book_sort_by_name_desc)
  BookSortOrder.BY_AUTHOR -> stringResource(StringsR.string.book_sort_by_author)
  BookSortOrder.BY_DURATION_ASC -> stringResource(StringsR.string.book_sort_by_duration_asc)
  BookSortOrder.BY_DURATION_DESC -> stringResource(StringsR.string.book_sort_by_duration_desc)
}
