package de.clio.features.bookOverview.views

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SheetValue
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import de.clio.core.ui.icons.ClioIcons
import de.clio.features.bookOverview.overview.LibraryBookItem
import de.clio.core.strings.R as StringsR
import de.clio.core.ui.R as UiR

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun BookQuickActionSheet(
  book: LibraryBookItem,
  onDismiss: () -> Unit,
  onToggleCompleted: () -> Unit,
  onAssignCategory: () -> Unit,
  onResetProgress: () -> Unit,
  onShowInfo: () -> Unit,
  onEditTitle: () -> Unit,
  onChangeCover: () -> Unit,
) {
  val sheetState = rememberBottomSheetState(
    initialValue = SheetValue.Hidden,
    enabledValues = setOf(SheetValue.Hidden, SheetValue.Expanded),
  )
  ModalBottomSheet(
    onDismissRequest = onDismiss,
    sheetState = sheetState,
    containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
    shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
  ) {
    Column(
      modifier = Modifier
        .fillMaxWidth()
        .navigationBarsPadding()
        .padding(bottom = 16.dp),
    ) {
      // 书籍精简头部
      Row(
        modifier = Modifier
          .fillMaxWidth()
          .padding(horizontal = 20.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
      ) {
        AsyncImage(
          model = book.cover,
          contentDescription = null,
          contentScale = ContentScale.Crop,
          placeholder = painterResource(id = UiR.drawable.album_art),
          error = painterResource(id = UiR.drawable.album_art),
          fallback = painterResource(id = UiR.drawable.album_art),
          modifier = Modifier
            .size(46.dp)
            .clip(RoundedCornerShape(10.dp)),
        )
        Column(modifier = Modifier.weight(1f)) {
          Text(
            text = book.name,
            fontSize = 16.sp,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
          val sub = listOfNotNull(book.author, book.effectiveCategory).joinToString(" · ")
          if (sub.isNotEmpty()) {
            Text(
              text = sub,
              fontSize = 12.5.sp,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
          }
        }
      }

      Spacer(modifier = Modifier.height(6.dp))

      // 核心 4 项
      SheetMenuRow(
        title = stringResource(
          if (book.isCompleted) StringsR.string.library_menu_mark_unbegun else StringsR.string.library_menu_mark_completed,
        ),
        icon = ClioIcons.Check,
        onClick = {
          onDismiss()
          onToggleCompleted()
        },
      )
      SheetMenuRow(
        title = stringResource(StringsR.string.library_menu_assign_category),
        icon = ClioIcons.Folder,
        onClick = {
          onDismiss()
          onAssignCategory()
        },
      )
      SheetMenuRow(
        title = stringResource(StringsR.string.library_menu_reset_progress),
        icon = ClioIcons.Undo,
        onClick = {
          onDismiss()
          onResetProgress()
        },
      )
      SheetMenuRow(
        title = stringResource(StringsR.string.library_menu_book_info),
        icon = ClioIcons.Book,
        onClick = {
          onDismiss()
          onShowInfo()
        },
      )

      HorizontalDivider(
        modifier = Modifier.padding(horizontal = 20.dp, vertical = 6.dp),
        thickness = 0.5.dp,
        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f),
      )

      // 底部附带 2 项实用微调
      SheetMenuRow(
        title = stringResource(StringsR.string.library_menu_edit_title),
        icon = ClioIcons.Title,
        muted = true,
        onClick = {
          onDismiss()
          onEditTitle()
        },
      )
      SheetMenuRow(
        title = stringResource(StringsR.string.library_menu_change_cover),
        icon = ClioIcons.Image,
        muted = true,
        onClick = {
          onDismiss()
          onChangeCover()
        },
      )
    }
  }
}

@Composable
private fun SheetMenuRow(
  title: String,
  icon: androidx.compose.ui.graphics.vector.ImageVector,
  muted: Boolean = false,
  onClick: () -> Unit,
) {
  Row(
    modifier = Modifier
      .fillMaxWidth()
      .clickable(onClick = onClick)
      .padding(horizontal = 22.dp, vertical = 14.dp),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(14.dp),
  ) {
    Icon(
      imageVector = icon,
      contentDescription = null,
      tint = if (muted) {
        MaterialTheme.colorScheme.onSurfaceVariant
      } else {
        MaterialTheme.colorScheme.onSurface.copy(alpha = 0.88f)
      },
      modifier = Modifier.size(21.dp),
    )
    Text(
      text = title,
      fontSize = 15.5.sp,
      fontWeight = if (muted) FontWeight.Normal else FontWeight.Medium,
      color = if (muted) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface,
    )
  }
}

@Composable
internal fun AddCustomCategoryDialog(
  onConfirm: (String) -> Unit,
  onDismiss: () -> Unit,
) {
  var name by remember { mutableStateOf("") }
  AlertDialog(
    onDismissRequest = onDismiss,
    title = { Text(stringResource(StringsR.string.library_category_add_custom)) },
    text = {
      OutlinedTextField(
        value = name,
        onValueChange = { name = it },
        singleLine = true,
        placeholder = { Text(stringResource(StringsR.string.library_category_add_custom_hint)) },
        modifier = Modifier.fillMaxWidth(),
      )
    },
    confirmButton = {
      TextButton(
        onClick = {
          val trimmed = name.trim()
          if (trimmed.isNotEmpty()) {
            onConfirm(trimmed)
          }
          onDismiss()
        },
        enabled = name.trim().isNotEmpty(),
      ) {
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

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun AssignCategoryDialog(
  book: LibraryBookItem,
  availableCategories: List<String>,
  onAssign: (String?) -> Unit,
  onDismiss: () -> Unit,
) {
  var newCategoryInput by remember { mutableStateOf("") }
  val currentSelection = book.customCategory ?: book.folderCategory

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
        .padding(horizontal = 20.dp)
        .verticalScroll(rememberScrollState()),
      verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Text(
          text = stringResource(StringsR.string.library_category_assign_title),
          style = MaterialTheme.typography.titleMedium,
          fontWeight = FontWeight.Bold,
        )
        if (book.customCategory != null) {
          TextButton(
            onClick = {
              onAssign(null)
              onDismiss()
            },
          ) {
            Text(stringResource(StringsR.string.library_category_clear_custom))
          }
        }
      }

      availableCategories.forEach { category ->
        val selected = category == currentSelection
        Surface(
          onClick = {
            onAssign(category)
            onDismiss()
          },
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
              text = category,
              fontSize = 15.sp,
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

      Spacer(modifier = Modifier.height(4.dp))

      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        OutlinedTextField(
          value = newCategoryInput,
          onValueChange = { newCategoryInput = it },
          singleLine = true,
          placeholder = { Text(stringResource(StringsR.string.library_category_add_custom_hint)) },
          modifier = Modifier.weight(1f),
        )
        TextButton(
          onClick = {
            val trimmed = newCategoryInput.trim()
            if (trimmed.isNotEmpty()) {
              onAssign(trimmed)
              onDismiss()
            }
          },
          enabled = newCategoryInput.trim().isNotEmpty(),
        ) {
          Text(stringResource(StringsR.string.library_category_add_custom))
        }
      }

      Spacer(modifier = Modifier.height(16.dp))
    }
  }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun BookInfoDialog(
  book: LibraryBookItem,
  onDismiss: () -> Unit,
) {
  val unknown = stringResource(StringsR.string.library_info_unknown)
  val progressValue = if (book.isCompleted) {
    stringResource(StringsR.string.library_book_completed_short)
  } else if (book.progressPercent <= 0) {
    stringResource(StringsR.string.library_book_unstarted)
  } else {
    stringResource(
      StringsR.string.listening_stage_progress_format,
      book.progressPercent,
      book.compactRemaining,
    )
  }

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
      verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
      Text(
        text = stringResource(StringsR.string.library_info_title),
        style = MaterialTheme.typography.titleMedium,
        fontWeight = FontWeight.Bold,
      )
      Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        modifier = Modifier.fillMaxWidth(),
      ) {
        Column(
          modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
          verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
          InfoRow(label = stringResource(StringsR.string.library_info_book_name), value = book.name)
          InfoRow(label = stringResource(StringsR.string.library_info_author), value = book.author ?: unknown)
          InfoRow(label = stringResource(StringsR.string.library_info_narrator), value = book.narrator ?: unknown)
          InfoRow(label = stringResource(StringsR.string.library_info_category), value = book.effectiveCategory ?: unknown)
          InfoRow(
            label = stringResource(StringsR.string.library_info_chapters),
            value = stringResource(StringsR.string.library_info_chapters_count, book.chapterCount),
          )
          InfoRow(label = stringResource(StringsR.string.library_info_duration), value = book.totalDurationFormatted)
          InfoRow(label = stringResource(StringsR.string.library_info_progress), value = progressValue)
        }
      }
      Spacer(modifier = Modifier.height(16.dp))
    }
  }
}

@Composable
private fun InfoRow(
  label: String,
  value: String,
) {
  Row(
    modifier = Modifier.fillMaxWidth(),
    horizontalArrangement = Arrangement.SpaceBetween,
    verticalAlignment = Alignment.Top,
  ) {
    Text(
      text = label,
      fontSize = 13.5.sp,
      color = MaterialTheme.colorScheme.onSurfaceVariant,
      modifier = Modifier.padding(end = 16.dp),
    )
    Text(
      text = value,
      fontSize = 14.sp,
      fontWeight = FontWeight.Medium,
      color = MaterialTheme.colorScheme.onSurface,
      modifier = Modifier.weight(1f, fill = false),
    )
  }
}
