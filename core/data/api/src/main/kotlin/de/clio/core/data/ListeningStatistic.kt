package de.clio.core.data

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
  tableName = "listening_statistics",
  indices = [
    Index(value = ["yearMonth"]),
    Index(value = ["bookTitle"]),
    Index(value = ["day"]),
  ],
)
public data class ListeningStatistic(
  @PrimaryKey(autoGenerate = true)
  val id: Long = 0,
  val bookId: BookId? = null,
  val bookTitle: String,
  val yearMonth: String,
  val day: String? = null,
  val durationSeconds: Long,
  val coverUrl: String? = null,
)

@Entity(
  tableName = "listening_statistics_hourly",
  indices = [
    Index(value = ["date"]),
    Index(value = ["hour"]),
    Index(value = ["date", "hour"], unique = true),
  ],
)
public data class HourlyListeningStatistic(
  @PrimaryKey(autoGenerate = true)
  val id: Long = 0,
  val date: String,
  val hour: Int,
  val durationSeconds: Long,
)

public data class HourlyStatistic(
  val hour: Int,
  val totalSeconds: Long,
)

public data class MonthlyStatistic(
  val yearMonth: String,
  val totalSeconds: Long,
)

public data class DailyStatistic(
  val day: String,
  val totalSeconds: Long,
)

public data class BookStatistic(
  val bookTitle: String,
  val bookId: BookId?,
  val totalSeconds: Long,
  val coverUrl: String? = null,
)

public data class StatisticsSummary(
  val totalSeconds: Long,
  val thisMonthSeconds: Long,
  val booksCount: Int,
  val monthlyStats: List<MonthlyStatistic>,
  val bookStats: List<BookStatistic>,
)

public data class StatisticsDashboard(
  val totalSeconds: Long,
  val todaySeconds: Long,
  val last7DaysSeconds: Long,
  val records: List<ListeningStatistic>,
  val hourlyRecords: List<HourlyListeningStatistic>,
)

public data class ImportResult(
  val booksImported: Int,
  val totalSecondsImported: Long,
)
