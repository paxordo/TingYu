package de.clio.core.data.repo

import android.content.Context
import de.clio.core.data.BookId
import de.clio.core.data.BookStatistic
import de.clio.core.data.HourlyListeningStatistic
import de.clio.core.data.ImportResult
import de.clio.core.data.ListeningStatistic
import de.clio.core.data.MonthlyStatistic
import de.clio.core.data.StatisticsDashboard
import de.clio.core.data.StatisticsSummary
import de.clio.core.data.repo.internals.SmartAudioBookPlayerXmlParser
import de.clio.core.data.repo.internals.dao.HourlyListeningStatisticDao
import de.clio.core.data.repo.internals.dao.ListeningStatisticDao
import de.clio.core.logging.api.Logger
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.ContributesBinding
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.withContext
import java.io.File
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter

@ContributesBinding(AppScope::class)
@SingleIn(AppScope::class)
@Inject
public class ListeningStatisticRepositoryImpl(
  private val dao: ListeningStatisticDao,
  private val hourlyDao: HourlyListeningStatisticDao,
  private val bookRepository: BookRepository,
  private val context: Context,
) : ListeningStatisticRepository {

  private val yearMonthFormatter = DateTimeFormatter.ofPattern("yyyy-MM")
  private val dayFormatter = DateTimeFormatter.ofPattern("yyyy-MM-dd")
  private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

  private val summaryStateFlow: StateFlow<StatisticsSummary?> = flow {
    val currentYearMonth = LocalDate.now().format(yearMonthFormatter)
    emitAll(
      combine(
        dao.getTotalSecondsFlow(),
        dao.getMonthSecondsFlow(currentYearMonth),
        dao.getDistinctBooksCountFlow(),
        dao.getMonthlyStatisticsFlow(),
        dao.getBookStatisticsFlow(),
      ) { totalSeconds, thisMonthSeconds, booksCount, monthlyStats, bookStats ->
        val resolvedBookStats = bookStats.map { book ->
          if (book.coverUrl.isNullOrEmpty()) {
            val matchingBook = book.bookId?.let { bookRepository.get(it) }
              ?: bookRepository.all().firstOrNull { it.content.name == book.bookTitle }
            val coverUrl = getOrPersistCover(book.bookTitle, matchingBook?.content?.cover)
            if (coverUrl != null) {
              dao.updateCoverForBook(book.bookTitle, coverUrl)
              book.copy(coverUrl = coverUrl)
            } else {
              book
            }
          } else {
            book
          }
        }
        StatisticsSummary(
          totalSeconds = totalSeconds,
          thisMonthSeconds = thisMonthSeconds,
          booksCount = booksCount,
          monthlyStats = monthlyStats,
          bookStats = resolvedBookStats,
        )
      },
    )
  }.stateIn(
    scope = scope,
    started = SharingStarted.Eagerly,
    initialValue = null,
  )

  private val dashboardStateFlow: StateFlow<StatisticsDashboard?> = combine(
    dao.getAllFlow(),
    hourlyDao.getAllFlow(),
  ) { rawRecords, hourlyRecords ->
    var cachedAllBooks: List<de.clio.core.data.Book>? = null
    val resolvedCovers = mutableMapOf<String, String?>()

    val resolvedRecords = rawRecords.map { record ->
      if (!record.coverUrl.isNullOrEmpty()) {
        record
      } else {
        val coverUrl = if (resolvedCovers.containsKey(record.bookTitle)) {
          resolvedCovers[record.bookTitle]
        } else {
          val matchingBook = record.bookId?.let { bookRepository.get(it) }
            ?: (cachedAllBooks ?: bookRepository.all().also { cachedAllBooks = it })
              .firstOrNull { it.content.name == record.bookTitle }
          val persisted = getOrPersistCover(record.bookTitle, matchingBook?.content?.cover)
          if (persisted != null) {
            dao.updateCoverForBook(record.bookTitle, persisted)
          }
          resolvedCovers[record.bookTitle] = persisted
          persisted
        }
        if (coverUrl != null) record.copy(coverUrl = coverUrl) else record
      }
    }

    val today = LocalDate.now()
    val todayStr = today.format(dayFormatter)
    val start7DaysStr = today.minusDays(6).format(dayFormatter)

    val totalSeconds = resolvedRecords.sumOf { it.durationSeconds }
    val todaySeconds = resolvedRecords
      .filter { it.day == todayStr }
      .sumOf { it.durationSeconds }
    val last7DaysSeconds = resolvedRecords
      .filter { record ->
        val day = record.day
        day != null && day >= start7DaysStr && day <= todayStr
      }
      .sumOf { it.durationSeconds }

    StatisticsDashboard(
      totalSeconds = totalSeconds,
      todaySeconds = todaySeconds,
      last7DaysSeconds = last7DaysSeconds,
      records = resolvedRecords,
      hourlyRecords = hourlyRecords,
    )
  }
    .flowOn(Dispatchers.IO)
    .stateIn(
      scope = scope,
      started = SharingStarted.Eagerly,
      initialValue = null,
    )

  override fun getMonthlyStatistics(): Flow<List<MonthlyStatistic>> {
    return dao.getMonthlyStatisticsFlow().flowOn(Dispatchers.IO)
  }

  override fun getBookStatistics(): Flow<List<BookStatistic>> {
    return dao.getBookStatisticsFlow().flowOn(Dispatchers.IO)
  }

  override fun getTotalListeningTimeSeconds(): Flow<Long> {
    return dao.getTotalSecondsFlow().flowOn(Dispatchers.IO)
  }

  override fun getStatisticsSummary(): StateFlow<StatisticsSummary?> {
    return summaryStateFlow
  }

  override fun getStatisticsDashboard(): StateFlow<StatisticsDashboard?> {
    return dashboardStateFlow
  }

  override suspend fun recordListeningTime(
    bookId: BookId?,
    bookTitle: String,
    seconds: Long,
  ) {
    if (seconds <= 0L || bookTitle.isBlank()) return
    val endEpochMs = System.currentTimeMillis()
    val startEpochMs = endEpochMs - seconds * 1000L
    recordListeningInterval(
      bookId = bookId,
      bookTitle = bookTitle,
      startEpochMs = startEpochMs,
      endEpochMs = endEpochMs,
    )
  }

  override suspend fun recordListeningInterval(
    bookId: BookId?,
    bookTitle: String,
    startEpochMs: Long,
    endEpochMs: Long,
  ) {
    if (bookTitle.isBlank() || endEpochMs <= startEpochMs) return
    val slices = ListeningTimeSplitter.splitByHour(
      startEpochMs = startEpochMs,
      endEpochMs = endEpochMs,
      zoneId = ZoneId.systemDefault(),
    )
    if (slices.isEmpty()) return

    withContext(Dispatchers.IO) {
      val book = bookId?.let { bookRepository.get(it) }
        ?: bookRepository.all().firstOrNull { it.content.name == bookTitle }
      val coverUrl = getOrPersistCover(bookTitle, book?.content?.cover)

      val secondsByDate = slices.groupBy { it.date }.mapValues { (_, items) ->
        items.sumOf { it.seconds }
      }

      for ((date, daySeconds) in secondsByDate) {
        if (daySeconds <= 0L) continue
        val dayStr = date.format(dayFormatter)
        val yearMonthStr = date.format(yearMonthFormatter)
        val existing = dao.findByBookAndDay(bookTitle, dayStr)
        if (existing != null) {
          dao.addDuration(existing.id, daySeconds)
          if (coverUrl != null && existing.coverUrl.isNullOrEmpty()) {
            dao.updateCoverForBook(bookTitle, coverUrl)
          }
        } else {
          dao.insert(
            ListeningStatistic(
              bookId = bookId,
              bookTitle = bookTitle,
              yearMonth = yearMonthStr,
              day = dayStr,
              durationSeconds = daySeconds,
              coverUrl = coverUrl,
            ),
          )
        }
      }

      for (slice in slices) {
        if (slice.seconds <= 0L) continue
        val dateStr = slice.date.format(dayFormatter)
        val existingHourly = hourlyDao.findByDateAndHour(dateStr, slice.hour)
        if (existingHourly != null) {
          hourlyDao.addDuration(existingHourly.id, slice.seconds)
        } else {
          hourlyDao.insert(
            HourlyListeningStatistic(
              date = dateStr,
              hour = slice.hour,
              durationSeconds = slice.seconds,
            ),
          )
        }
      }

      Logger.d("Recorded ${slices.sumOf { it.seconds }}s for '$bookTitle' across ${slices.size} hour slice(s)")
    }
  }

  override suspend fun importSmartAudioBookPlayerXml(
    xmlContent: String,
    coverProvider: (suspend (rawPath: String, bookTitle: String) -> java.io.InputStream?)?,
  ): ImportResult {
    return withContext(Dispatchers.IO) {
      val parsedBooks = SmartAudioBookPlayerXmlParser.parseDetailed(xmlContent)
      if (parsedBooks.isEmpty()) {
        return@withContext ImportResult(booksImported = 0, totalSecondsImported = 0L)
      }

      val allBooks = bookRepository.all()
      val distinctBookTitles = mutableSetOf<String>()
      var totalSeconds = 0L

      for (parsedBook in parsedBooks) {
        distinctBookTitles.add(parsedBook.bookTitle)

        var coverUrl: String? = null
        if (coverProvider != null) {
          try {
            val stream = coverProvider(parsedBook.rawPath, parsedBook.bookTitle)
            if (stream != null) {
              coverUrl = persistCoverStream(parsedBook.bookTitle, stream)
            }
          } catch (e: Exception) {
            Logger.w(e, "Error loading cover from provider for ${parsedBook.bookTitle}")
          }
        }

        val matchedBook = allBooks.firstOrNull { it.content.name == parsedBook.bookTitle }
        if (coverUrl == null) {
          coverUrl = getOrPersistCover(parsedBook.bookTitle, matchedBook?.content?.cover)
        }

        for (stat in parsedBook.statistics) {
          totalSeconds += stat.durationSeconds
          val statDay = stat.day
          val existing = if (statDay != null) {
            dao.findByBookAndDay(stat.bookTitle, statDay)
          } else {
            dao.findLegacyByBookAndMonth(stat.bookTitle, stat.yearMonth)
          }
          if (existing != null) {
            val newDuration = maxOf(existing.durationSeconds, stat.durationSeconds)
            dao.updateDuration(existing.id, newDuration)
            if (coverUrl != null) {
              dao.updateCoverForBook(stat.bookTitle, coverUrl)
            }
          } else {
            dao.insert(
              stat.copy(
                bookId = matchedBook?.id,
                coverUrl = coverUrl,
              ),
            )
          }
        }
      }

      Logger.i("Imported ${distinctBookTitles.size} books (${totalSeconds / 3600} hours) from statistics")
      ImportResult(
        booksImported = distinctBookTitles.size,
        totalSecondsImported = totalSeconds,
      )
    }
  }

  private fun persistCoverStream(
    bookTitle: String,
    stream: java.io.InputStream,
  ): String? {
    return try {
      val coversDir = File(context.filesDir, "statisticCovers").also { it.mkdirs() }
      val safeFileName = "stat_cover_" + (bookTitle.hashCode().toString().replace('-', 'n')) + ".png"
      val destFile = File(coversDir, safeFileName)
      stream.use { input ->
        destFile.outputStream().use { output ->
          input.copyTo(output)
        }
      }
      destFile.toURI().toString()
    } catch (e: Exception) {
      Logger.w(e, "Error saving cover stream for $bookTitle")
      null
    }
  }

  override suspend fun refreshCoverForBook(
    bookTitle: String,
    sourceCoverFile: File,
  ) {
    if (bookTitle.isBlank() || !sourceCoverFile.exists() || sourceCoverFile.length() <= 0L) return
    withContext(Dispatchers.IO) {
      val hasStatsForBook = dao.getAll().any { it.bookTitle == bookTitle }
      if (!hasStatsForBook) return@withContext
      val refreshedUrl = persistCoverFile(
        bookTitle = bookTitle,
        sourceCoverFile = sourceCoverFile,
        forceOverwrite = true,
      )
      if (refreshedUrl != null) {
        dao.updateCoverForBook(bookTitle, refreshedUrl)
      }
    }
  }

  override suspend fun clearStatistics() {
    withContext(Dispatchers.IO) {
      dao.clearAll()
      hourlyDao.clearAll()
      try {
        File(context.filesDir, "statisticCovers").deleteRecursively()
      } catch (e: Exception) {
        Logger.w(e, "Error clearing statistic covers")
      }
    }
  }

  private fun getOrPersistCover(
    bookTitle: String,
    sourceCoverFile: File?,
  ): String? {
    return persistCoverFile(
      bookTitle = bookTitle,
      sourceCoverFile = sourceCoverFile,
      forceOverwrite = false,
    )
  }

  private fun persistCoverFile(
    bookTitle: String,
    sourceCoverFile: File?,
    forceOverwrite: Boolean,
  ): String? {
    try {
      val coversDir = File(context.filesDir, "statisticCovers").also { it.mkdirs() }
      val basePrefix = "stat_cover_" + (bookTitle.hashCode().toString().replace('-', 'n'))
      val existingFiles = coversDir.listFiles { file ->
        file.isFile && (file.name == "$basePrefix.png" || file.name.startsWith("${basePrefix}_"))
      }?.toList().orEmpty()

      if (!forceOverwrite) {
        val latestExisting = existingFiles
          .filter { it.length() > 0L }
          .maxByOrNull { it.lastModified() }
        if (latestExisting != null) {
          return latestExisting.toURI().toString()
        }
      }

      if (sourceCoverFile != null && sourceCoverFile.exists() && sourceCoverFile.length() > 0L) {
        val destFile = if (forceOverwrite) {
          File(coversDir, "${basePrefix}_${System.currentTimeMillis()}.png")
        } else {
          File(coversDir, "$basePrefix.png")
        }
        sourceCoverFile.copyTo(destFile, overwrite = true)
        if (forceOverwrite) {
          existingFiles
            .filter { it.absolutePath != destFile.absolutePath }
            .forEach { oldFile -> oldFile.delete() }
        }
        return destFile.toURI().toString()
      }
    } catch (e: Exception) {
      Logger.w(e, "Could not persist cover for statistic of $bookTitle")
    }
    return null
  }
}
