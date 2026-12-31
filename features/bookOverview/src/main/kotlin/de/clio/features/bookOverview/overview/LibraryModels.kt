package de.clio.features.bookOverview.overview

import androidx.compose.runtime.Immutable
import de.clio.core.common.AppLocaleHelper
import de.clio.core.data.Book
import de.clio.core.data.BookId
import de.clio.core.ui.FloatingMiniPlayerModel
import java.util.concurrent.TimeUnit
import kotlin.math.roundToInt

enum class LibraryStatusFilter {
  UNBEGUN,
  ALL,
  COMPLETED,
  ;

  companion object {
    fun fromStorage(raw: String): LibraryStatusFilter = entries.firstOrNull { it.name == raw } ?: ALL
  }
}

@Immutable
data class LibraryStatusCounts(
  val unbegun: Int = 0,
  val all: Int = 0,
  val completed: Int = 0,
)

@Immutable
data class LibraryBookItem(
  val id: BookId,
  val name: String,
  val author: String?,
  val narrator: String?,
  val cover: String?,
  val progress: Float,
  val progressPercent: Int,
  val compactRemaining: String,
  val totalDurationFormatted: String,
  val chapterCount: Int,
  val currentChapterName: String,
  val chapterProgress: Float,
  val folderCategory: String?,
  val customCategory: String?,
  val isCompleted: Boolean,
  val isStarted: Boolean,
) {
  val effectiveCategory: String?
    get() = customCategory?.trim()?.takeIf { it.isNotEmpty() }
      ?: folderCategory?.trim()?.takeIf { it.isNotEmpty() }
}

@Immutable
data class MiniPlayerBookState(
  val bookId: BookId,
  val model: FloatingMiniPlayerModel,
)

internal fun Book.toLibraryBookItem(completionThreshold: Int = 30): LibraryBookItem {
  val status = categorizeByStatus(completionThreshold)
  val isCompleted = status == BookOverviewCategory.COMPLETED
  val isStarted = status == BookOverviewCategory.STARTED
  val totalDuration = duration.coerceAtLeast(1L)
  val overallProgress = if (isCompleted) 1f else (position.toFloat() / totalDuration.toFloat()).coerceIn(0f, 1f)
  val pct = if (isCompleted) {
    100
  } else if (position > 0L) {
    (overallProgress * 100f).roundToInt().coerceIn(1, 99)
  } else {
    0
  }
  val remainingMs = if (isCompleted) 0L else (duration - position).coerceAtLeast(0L)
  val chapterDuration = currentChapter.duration.coerceAtLeast(1L)
  val chapterProgress = (content.positionInChapter.toFloat() / chapterDuration.toFloat()).coerceIn(0f, 1f)
  val chapterTitle = currentMark.name?.takeIf { it.isNotBlank() }
    ?: currentChapter.name?.takeIf { it.isNotBlank() }
    ?: content.name

  return LibraryBookItem(
    id = id,
    name = content.name,
    author = content.author?.takeIf { it.isNotBlank() },
    narrator = content.narrator?.takeIf { it.isNotBlank() },
    cover = content.coverUrl,
    progress = overallProgress,
    progressPercent = pct,
    compactRemaining = formatCompactRemainingTime(remainingMs),
    totalDurationFormatted = formatReadableDuration(duration),
    chapterCount = chapters.size,
    currentChapterName = chapterTitle,
    chapterProgress = chapterProgress,
    folderCategory = content.folderCategory?.takeIf { it.isNotBlank() },
    customCategory = content.customCategory?.takeIf { it.isNotBlank() },
    isCompleted = isCompleted,
    isStarted = isStarted,
  )
}

internal fun formatCompactRemainingTime(remainingMs: Long): String {
  val safeMs = remainingMs.coerceAtLeast(0L)
  val totalMinutes = TimeUnit.MILLISECONDS.toMinutes(safeMs)
  val hours = totalMinutes / 60
  val minutes = totalMinutes % 60
  return when {
    hours >= 10 -> "${hours}h"
    hours > 0 && minutes > 0 -> "${hours}h ${minutes}m"
    hours > 0 -> "${hours}h"
    totalMinutes > 0 -> "${totalMinutes}m"
    safeMs > 0L -> "<1m"
    else -> "0m"
  }
}

internal fun formatReadableDuration(durationMs: Long): String {
  val safeMs = durationMs.coerceAtLeast(0L)
  val totalMinutes = TimeUnit.MILLISECONDS.toMinutes(safeMs)
  val hours = totalMinutes / 60
  val minutes = totalMinutes % 60
  return when {
    hours > 0 && minutes > 0 -> AppLocaleHelper.pick("${hours} 小时 ${minutes} 分钟", "${hours}h ${minutes}m")
    hours > 0 -> AppLocaleHelper.pick("${hours} 小时", "${hours}h")
    totalMinutes > 0 -> AppLocaleHelper.pick("${totalMinutes} 分钟", "${totalMinutes}m")
    else -> AppLocaleHelper.pick("不足 1 分钟", "< 1 min")
  }
}
