package de.clio.core.data.repo

import de.clio.core.data.BookId
import de.clio.core.data.BookStatistic
import de.clio.core.data.ImportResult
import de.clio.core.data.MonthlyStatistic
import de.clio.core.data.StatisticsDashboard
import de.clio.core.data.StatisticsSummary
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow
import java.io.File

public interface ListeningStatisticRepository {

  public fun getMonthlyStatistics(): Flow<List<MonthlyStatistic>>

  public fun getBookStatistics(): Flow<List<BookStatistic>>

  public fun getTotalListeningTimeSeconds(): Flow<Long>

  public fun getStatisticsSummary(): StateFlow<StatisticsSummary?>

  public fun getStatisticsDashboard(): StateFlow<StatisticsDashboard?>

  public suspend fun recordListeningTime(
    bookId: BookId?,
    bookTitle: String,
    seconds: Long,
  )

  public suspend fun recordListeningInterval(
    bookId: BookId?,
    bookTitle: String,
    startEpochMs: Long,
    endEpochMs: Long,
  ) {
    val seconds = ((endEpochMs - startEpochMs) / 1000L).coerceAtLeast(0L)
    if (seconds > 0L) {
      recordListeningTime(bookId, bookTitle, seconds)
    }
  }

  public suspend fun importSmartAudioBookPlayerXml(
    xmlContent: String,
    coverProvider: (suspend (rawPath: String, bookTitle: String) -> java.io.InputStream?)? = null,
  ): ImportResult

  public suspend fun refreshCoverForBook(
    bookTitle: String,
    sourceCoverFile: File,
  ) {}

  public suspend fun clearStatistics()
}
