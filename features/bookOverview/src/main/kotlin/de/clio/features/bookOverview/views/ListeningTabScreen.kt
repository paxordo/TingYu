package de.clio.features.bookOverview.views

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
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
import de.clio.core.ui.LocalIsDarkTheme
import de.clio.core.ui.icons.ClioCustomIcons
import de.clio.core.ui.icons.ClioIcons
import de.clio.core.ui.rememberCoverAtmosphereColor
import de.clio.core.ui.sharedCoverElementModifier
import de.clio.core.ui.softWarmCoverShadow
import de.clio.features.bookOverview.overview.LibraryBookItem
import de.clio.core.strings.R as StringsR
import de.clio.core.ui.R as UiR

@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun ListeningTabScreen(
  featuredBook: LibraryBookItem?,
  alsoListeningBooks: List<LibraryBookItem>,
  hasAnyBooks: Boolean,
  isLoading: Boolean = false,
  searchQuery: String,
  searchExpanded: Boolean,
  hasMiniPlayer: Boolean,
  showPermissionBugCard: Boolean,
  enableSharedElement: Boolean = true,
  onPermissionBugCardClick: () -> Unit,
  onToggleSearch: () -> Unit,
  onSearchQueryChange: (String) -> Unit,
  onBookClick: (BookId) -> Unit,
  onBookLongClick: (LibraryBookItem) -> Unit,
  onGoToLibrary: () -> Unit,
  onOpenFolderPicker: () -> Unit,
  modifier: Modifier = Modifier,
) {
  Column(
    modifier = modifier
      .fillMaxSize()
      .background(MaterialTheme.colorScheme.background)
      .windowInsetsPadding(WindowInsets.statusBars),
  ) {
    // 顶部栏：2 字大标题「在听」+ 搜索按钮
    Row(
      modifier = Modifier
        .fillMaxWidth()
        .padding(start = 20.dp, end = 12.dp, top = 12.dp, bottom = 6.dp),
      horizontalArrangement = Arrangement.SpaceBetween,
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Text(
        text = stringResource(StringsR.string.nav_tab_listening),
        fontSize = 24.sp,
        fontWeight = FontWeight.Bold,
        letterSpacing = (-0.3).sp,
        color = MaterialTheme.colorScheme.onBackground,
      )
      if (hasAnyBooks) {
        IconButton(onClick = onToggleSearch) {
          Icon(
            imageVector = if (searchExpanded) ClioIcons.Close else ClioCustomIcons.SearchFlat,
            contentDescription = stringResource(StringsR.string.library_search_placeholder),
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

    if (featuredBook == null && alsoListeningBooks.isEmpty()) {
      if (isLoading && !hasAnyBooks && searchQuery.isBlank()) {
        // Initial library load or scan in progress: keep canvas calm instead of flashing import prompt
        Box(
          modifier = Modifier
            .fillMaxSize()
            .padding(bottom = if (hasMiniPlayer) 96.dp else 24.dp),
        )
      } else {
        ListeningEmptyState(
          hasAnyBooks = hasAnyBooks,
          isSearching = searchQuery.isNotBlank(),
          searchQuery = searchQuery,
          onGoToLibrary = onGoToLibrary,
          onOpenFolderPicker = onOpenFolderPicker,
          modifier = Modifier
            .fillMaxSize()
            .padding(bottom = if (hasMiniPlayer) 96.dp else 24.dp),
        )
      }
    } else {
      LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(
          start = 18.dp,
          end = 18.dp,
          top = 6.dp,
          bottom = if (hasMiniPlayer) 108.dp else 28.dp,
        ),
        verticalArrangement = Arrangement.spacedBy(24.dp),
      ) {
        if (showPermissionBugCard) {
          item(key = "permission_bug") {
            PermissionBugCard(onPermissionBugCardClick = onPermissionBugCardClick)
          }
        }

        if (featuredBook != null) {
          item(key = "atmosphere_stage_${featuredBook.id.value}") {
            AtmosphereStageHero(
              book = featuredBook,
              enableSharedElement = enableSharedElement,
              onClick = { onBookClick(featuredBook.id) },
              onLongClick = { onBookLongClick(featuredBook) },
            )
          }
        }

        if (alsoListeningBooks.isNotEmpty()) {
          item(key = "also_listening_section") {
            Column(
              modifier = Modifier.fillMaxWidth(),
              verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
              Text(
                text = stringResource(StringsR.string.listening_section_also_listening),
                fontSize = 14.sp,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )

              alsoListeningBooks.chunked(3).forEach { rowBooks ->
                Row(
                  modifier = Modifier.fillMaxWidth(),
                  horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                  rowBooks.forEach { book ->
                    AlsoListeningBookCard(
                      book = book,
                      enableSharedElement = enableSharedElement,
                      onClick = { onBookClick(book.id) },
                      onLongClick = { onBookLongClick(book) },
                      modifier = Modifier.weight(1f),
                    )
                  }
                  repeat(3 - rowBooks.size) {
                    Spacer(modifier = Modifier.weight(1f))
                  }
                }
              }
            }
          }
        }
      }
    }
  }
}

/**
 * 定稿顶卡（1. 氛围展台）：单张居中大封面 + 封面取色径向氛围光晕 + 细进度条与剩余时长（不重复展示书名和集数）。
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun AtmosphereStageHero(
  book: LibraryBookItem,
  enableSharedElement: Boolean,
  onClick: () -> Unit,
  onLongClick: () -> Unit,
) {
  val isDark = LocalIsDarkTheme.current
  val fallbackAura = if (isDark) Color(0xFFA8806C) else Color(0xFFC4A686)
  val rawAura = rememberCoverAtmosphereColor(book.cover, fallbackAura)
  val auraColor by animateColorAsState(
    targetValue = rawAura,
    animationSpec = tween(550),
    label = "stage_aura_color",
  )

  val coverShape = RoundedCornerShape(22.dp)
  val trackColor = MaterialTheme.colorScheme.onSurface.copy(alpha = if (isDark) 0.14f else 0.12f)
  val accentColor = MaterialTheme.colorScheme.primary
  val rawProgress = book.progress.coerceIn(0f, 1f)
  val displayProgress = if (rawProgress > 0f) maxOf(rawProgress, 0.05f) else 0f
  val progressText = if (book.isCompleted) {
    stringResource(StringsR.string.listening_stage_completed_format)
  } else {
    stringResource(
      StringsR.string.listening_stage_progress_format,
      book.progressPercent,
      book.compactRemaining,
    )
  }

  Column(
    modifier = Modifier
      .fillMaxWidth()
      .clip(RoundedCornerShape(28.dp))
      .drawBehind {
        drawRect(
          brush = Brush.radialGradient(
            colors = listOf(
              auraColor.copy(alpha = if (isDark) 0.28f else 0.24f),
              auraColor.copy(alpha = if (isDark) 0.10f else 0.09f),
              Color.Transparent,
            ),
            center = Offset(size.width * 0.5f, size.height * 0.42f),
            radius = size.width * 0.72f,
          ),
        )
      }
      .padding(vertical = 22.dp, horizontal = 12.dp),
    horizontalAlignment = Alignment.CenterHorizontally,
  ) {
    Box(
      modifier = Modifier
        .size(228.dp)
        .softWarmCoverShadow(
          cornerRadius = 22.dp,
          isDark = isDark,
          blurRadius = 12.dp,
          offsetY = 4.dp,
          lightAlpha = 0.14f,
          darkAlpha = 0.34f,
        )
        .clip(coverShape)
        .then(if (enableSharedElement) Modifier.sharedCoverElementModifier(book.id, cornerRadius = 22.dp) else Modifier)
        .combinedClickable(
          onClick = onClick,
          onLongClick = onLongClick,
        ),
    ) {
      AsyncImage(
        model = book.cover,
        contentDescription = book.name,
        contentScale = ContentScale.Crop,
        error = painterResource(id = UiR.drawable.album_art),
        fallback = painterResource(id = UiR.drawable.album_art),
        modifier = Modifier
          .fillMaxSize()
          .background(MaterialTheme.colorScheme.surfaceContainerHigh),
      )
    }

    Spacer(modifier = Modifier.height(16.dp))

    Row(
      modifier = Modifier.width(228.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
      Box(
        modifier = Modifier
          .weight(1f)
          .height(5.dp)
          .clip(CircleShape)
          .background(trackColor),
      ) {
        if (displayProgress > 0f) {
          Box(
            modifier = Modifier
              .fillMaxHeight()
              .fillMaxWidth(displayProgress)
              .clip(CircleShape)
              .background(accentColor),
          )
        }
      }
      Text(
        text = progressText,
        style = TextStyle(
          fontSize = 12.5.sp,
          fontFeatureSettings = "tnum",
        ),
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        maxLines = 1,
      )
    }
  }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun AlsoListeningBookCard(
  book: LibraryBookItem,
  enableSharedElement: Boolean,
  onClick: () -> Unit,
  onLongClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val isDark = LocalIsDarkTheme.current
  val coverShape = RoundedCornerShape(16.dp)
  val trackColor = MaterialTheme.colorScheme.onSurface.copy(alpha = if (isDark) 0.14f else 0.12f)
  val accentColor = MaterialTheme.colorScheme.primary
  val rawProgress = book.progress.coerceIn(0f, 1f)
  val displayProgress = if (rawProgress > 0f) maxOf(rawProgress, 0.06f) else 0f

  Column(
    modifier = modifier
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
          cornerRadius = 16.dp,
          isDark = isDark,
          blurRadius = 6.dp,
          offsetY = 1.5.dp,
          lightAlpha = 0.11f,
        )
        .clip(coverShape)
        .background(MaterialTheme.colorScheme.surfaceContainerHigh)
        .then(if (enableSharedElement) Modifier.sharedCoverElementModifier(book.id, cornerRadius = 16.dp) else Modifier),
    )

    Spacer(modifier = Modifier.height(7.dp))

    Text(
      text = book.name,
      fontSize = 12.5.sp,
      fontWeight = FontWeight.Medium,
      color = MaterialTheme.colorScheme.onBackground,
      maxLines = 1,
      overflow = TextOverflow.Ellipsis,
    )

    Spacer(modifier = Modifier.height(5.dp))

    Box(
      modifier = Modifier
        .fillMaxWidth()
        .height(3.5.dp)
        .clip(CircleShape)
        .background(trackColor),
    ) {
      if (displayProgress > 0f) {
        Box(
          modifier = Modifier
            .fillMaxHeight()
            .fillMaxWidth(displayProgress)
            .clip(CircleShape)
            .background(accentColor),
        )
      }
    }
  }
}

@Composable
private fun ListeningEmptyState(
  hasAnyBooks: Boolean,
  isSearching: Boolean,
  searchQuery: String,
  onGoToLibrary: () -> Unit,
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
        text = if (isSearching) {
          stringResource(StringsR.string.search_no_results, searchQuery)
        } else {
          stringResource(StringsR.string.listening_empty_title)
        },
        fontSize = 17.sp,
        fontWeight = FontWeight.SemiBold,
        color = MaterialTheme.colorScheme.onBackground,
        textAlign = TextAlign.Center,
      )
      if (!isSearching) {
        Text(
          text = stringResource(StringsR.string.listening_empty_subtitle),
          fontSize = 14.sp,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
          textAlign = TextAlign.Center,
        )
        Spacer(modifier = Modifier.height(8.dp))
        Button(
          onClick = if (hasAnyBooks) onGoToLibrary else onOpenFolderPicker,
          shape = CircleShape,
          colors = ButtonDefaults.buttonColors(
            containerColor = MaterialTheme.colorScheme.primary,
            contentColor = MaterialTheme.colorScheme.onPrimary,
          ),
          contentPadding = PaddingValues(horizontal = 24.dp, vertical = 10.dp),
        ) {
          Text(
            text = stringResource(
              if (hasAnyBooks) {
                StringsR.string.listening_empty_action_library
              } else {
                StringsR.string.listening_empty_action_add_folder
              },
            ),
            fontSize = 14.sp,
            fontWeight = FontWeight.SemiBold,
          )
        }
      }
    }
  }
}

@Composable
internal fun MinimalInlineSearchBar(
  query: String,
  onQueryChange: (String) -> Unit,
  onClear: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val shape = RoundedCornerShape(14.dp)
  Row(
    modifier = modifier
      .fillMaxWidth()
      .height(44.dp)
      .clip(shape)
      .background(MaterialTheme.colorScheme.surfaceContainerLow)
      .border(
        width = 0.75.dp,
        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f),
        shape = shape,
      )
      .padding(horizontal = 14.dp),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(8.dp),
  ) {
    Icon(
      imageVector = ClioCustomIcons.SearchFlat,
      contentDescription = null,
      tint = MaterialTheme.colorScheme.onSurfaceVariant,
      modifier = Modifier.size(18.dp),
    )
    Box(modifier = Modifier.weight(1f)) {
      if (query.isEmpty()) {
        Text(
          text = stringResource(StringsR.string.library_search_placeholder),
          fontSize = 14.sp,
          color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
      }
      BasicTextField(
        value = query,
        onValueChange = onQueryChange,
        singleLine = true,
        textStyle = TextStyle(
          color = MaterialTheme.colorScheme.onSurface,
          fontSize = 14.sp,
        ),
        cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
        modifier = Modifier.fillMaxWidth(),
      )
    }
    if (query.isNotEmpty()) {
      IconButton(
        onClick = onClear,
        modifier = Modifier.size(28.dp),
      ) {
        Icon(
          imageVector = ClioIcons.Close,
          contentDescription = stringResource(StringsR.string.common_action_close),
          tint = MaterialTheme.colorScheme.onSurfaceVariant,
          modifier = Modifier.size(16.dp),
        )
      }
    }
  }
}
