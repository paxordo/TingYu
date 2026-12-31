package de.clio.core.data.backup

import android.os.Build
import androidx.datastore.core.DataStore
import de.clio.core.common.AppInfoProvider
import de.clio.core.data.AccentPalette
import de.clio.core.data.BackButtonBehavior
import de.clio.core.data.Book
import de.clio.core.data.BookId
import de.clio.core.data.Bookmark
import de.clio.core.data.DarkSchedule
import de.clio.core.data.DarkSurfaceTheme
import de.clio.core.data.DayPlaybackSkin
import de.clio.core.data.EndOfBookBehavior
import de.clio.core.data.GridMode
import de.clio.core.data.HourlyListeningStatistic
import de.clio.core.data.LightSurfaceTheme
import de.clio.core.data.ListeningStatistic
import de.clio.core.data.NightPlaybackSkin
import de.clio.core.data.ThemeMode
import de.clio.core.data.repo.BackupRepository
import de.clio.core.data.repo.BookRepository
import de.clio.core.data.repo.UserSettingsRepository
import de.clio.core.data.repo.internals.dao.BookmarkDao
import de.clio.core.data.repo.internals.dao.HourlyListeningStatisticDao
import de.clio.core.data.repo.internals.dao.ListeningStatisticDao
import de.clio.core.data.sleeptimer.SleepTimerPreference
import de.clio.core.data.store.CurrentBookStore
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.ContributesBinding
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import java.time.Instant
import java.time.LocalTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import kotlin.time.Duration.Companion.minutes

@ContributesBinding(AppScope::class)
@SingleIn(AppScope::class)
@Inject
public class BackupRepositoryImpl(
  private val bookRepository: BookRepository,
  private val bookmarkDao: BookmarkDao,
  private val statisticDao: ListeningStatisticDao,
  private val hourlyStatisticDao: HourlyListeningStatisticDao,
  private val userSettingsRepository: UserSettingsRepository,
  @CurrentBookStore
  private val currentBookStore: DataStore<BookId?>,
  private val appInfoProvider: AppInfoProvider,
) : BackupRepository {

  private val json = Json {
    prettyPrint = true
    ignoreUnknownKeys = true
    encodeDefaults = true
  }

  private val fileNameFormatter = DateTimeFormatter.ofPattern("yyyyMMdd-HHmm")

  override suspend fun createSnapshot(): ClioBackupSnapshot = withContext(Dispatchers.IO) {
    val activeBooks = bookRepository.all()
    val allCandidateBooks = bookRepository.allIncludingInactive()
    val allBookmarks = bookmarkDao.getAll()
    val bookIdsWithBookmarks = allBookmarks.mapTo(mutableSetOf()) { it.bookId }

    val exportableBooks = selectBooksForExport(
      allBooks = allCandidateBooks,
      bookIdsWithBookmarks = bookIdsWithBookmarks,
    )
    val allBooksById = allCandidateBooks.associateBy { it.id }
    val allDailyStats = statisticDao.getAll()
    val allHourlyStats = hourlyStatisticDao.getAll()
    val currentBookId = currentBookStore.data.first()
    val currentBook = currentBookId?.let { id ->
      activeBooks.firstOrNull { it.id == id } ?: allBooksById[id]
    }

    val bookEntries = exportableBooks.map { book ->
      val content = book.content
      val currentChapter = book.currentChapter
      BookBackupEntry(
        title = content.name,
        author = content.author,
        narrator = content.narrator,
        currentChapterName = currentChapter.name,
        currentChapterIndex = content.currentChapterIndex.coerceAtLeast(0),
        chapterCount = book.chapters.size,
        positionInChapterMs = content.positionInChapter,
        lastPlayedAtEpochMs = content.lastPlayedAt.toEpochMilli(),
        playbackSpeed = content.playbackSpeed,
        useGlobalSpeed = content.useGlobalSpeed,
        skipIntroSeconds = content.skipIntroSeconds,
        skipOutroSeconds = content.skipOutroSeconds,
        skipSilence = content.skipSilence,
        gain = content.gain,
        equalizer = content.equalizer,
        customCategory = content.customCategory,
      )
    }

    val seenBookmarkKeys = mutableSetOf<String>()
    val bookmarkEntries = allBookmarks.mapNotNull { bm ->
      val book = allBooksById[bm.bookId] ?: return@mapNotNull null
      val chapterIndex = book.chapters.indexOfFirst { it.id == bm.chapterId }.coerceAtLeast(0)
      val chapterName = book.chapters.getOrNull(chapterIndex)?.name
      val entry = BookmarkBackupEntry(
        bookTitle = book.content.name,
        bookAuthor = book.content.author,
        chapterName = chapterName,
        chapterIndex = chapterIndex,
        timeMs = bm.time,
        title = bm.title,
        addedAtEpochMs = bm.addedAt.toEpochMilli(),
        setBySleepTimer = bm.setBySleepTimer,
      )
      val dedupKey = exportedBookmarkDedupKey(entry)
      if (!seenBookmarkKeys.add(dedupKey)) return@mapNotNull null
      entry
    }

    val dailyStatEntries = allDailyStats
      .filter { it.durationSeconds > 0L }
      .map { stat ->
        DailyStatisticBackupEntry(
          bookTitle = stat.bookTitle,
          yearMonth = stat.yearMonth,
          day = stat.day,
          durationSeconds = stat.durationSeconds,
        )
      }

    val hourlyStatEntries = allHourlyStats
      .filter { it.durationSeconds > 0L && it.hour in 0..23 }
      .map { stat ->
        HourlyStatisticBackupEntry(
          date = stat.date,
          hour = stat.hour,
          durationSeconds = stat.durationSeconds,
        )
      }

    val darkSchedule = userSettingsRepository.darkSchedule.value
    val sleepPref = userSettingsRepository.sleepTimerPreference.value
    val preferencesEntry = PreferencesBackupEntry(
      themeMode = userSettingsRepository.themeMode.value.name,
      darkScheduleStartHour = darkSchedule.startHour,
      darkScheduleStartMinute = darkSchedule.startMinute,
      darkScheduleEndHour = darkSchedule.endHour,
      darkScheduleEndMinute = darkSchedule.endMinute,
      dayPlaybackSkin = userSettingsRepository.dayPlaybackSkin.value.name,
      nightPlaybackSkin = userSettingsRepository.nightPlaybackSkin.value.name,
      lightSurfaceTheme = userSettingsRepository.lightSurfaceTheme.value.name,
      darkSurfaceTheme = userSettingsRepository.darkSurfaceTheme.value.name,
      playbackCoverMist = userSettingsRepository.playbackCoverMist.value,
      accentPalette = userSettingsRepository.accentPalette.value.name,
      showAuthor = userSettingsRepository.showAuthor.value,
      globalPlaybackSpeed = userSettingsRepository.globalPlaybackSpeed.value,
      defaultEqualizer = userSettingsRepository.defaultEqualizer.value,
      defaultGain = userSettingsRepository.defaultGain.value,
      defaultSkipSilence = userSettingsRepository.defaultSkipSilence.value,
      autoRewindAmount = userSettingsRepository.autoRewindAmount.value,
      rewindTime = userSettingsRepository.rewindTime.value,
      fastForwardTime = userSettingsRepository.fastForwardTime.value,
      gridMode = userSettingsRepository.gridMode.value.name,
      sleepTimerDurationMinutes = sleepPref.duration.inWholeMinutes.coerceIn(1L, 480L),
      sleepTimerAutoEnabled = sleepPref.autoSleepTimerEnabled,
      sleepTimerStartHour = sleepPref.autoSleepStartTime.hour,
      sleepTimerStartMinute = sleepPref.autoSleepStartTime.minute,
      sleepTimerEndHour = sleepPref.autoSleepEndTime.hour,
      sleepTimerEndMinute = sleepPref.autoSleepEndTime.minute,
      endOfBookBehavior = userSettingsRepository.endOfBookBehavior.value.name,
      backButtonBehavior = userSettingsRepository.backButtonBehavior.value.name,
      completionThreshold = userSettingsRepository.completionThreshold.value,
      openLastBookOnStartup = userSettingsRepository.openLastBookOnStartup.value,
      rememberSelectedCategory = userSettingsRepository.rememberSelectedCategory.value,
      lastSelectedCategory = userSettingsRepository.lastSelectedCategory.value,
    )

    val deviceName = listOfNotNull(Build.MANUFACTURER, Build.MODEL)
      .map { it.trim() }
      .filter { it.isNotEmpty() }
      .distinct()
      .joinToString(" ")

    ClioBackupSnapshot(
      schemaVersion = ClioBackupSnapshot.CURRENT_SCHEMA_VERSION,
      appVersion = appInfoProvider.versionName,
      exportedAtEpochMs = System.currentTimeMillis(),
      deviceName = deviceName,
      currentBook = currentBook?.let {
        CurrentBookBackupRef(
          title = it.content.name,
          author = it.content.author,
          lastPlayedAtEpochMs = it.content.lastPlayedAt.toEpochMilli(),
        )
      },
      books = bookEntries,
      bookmarks = bookmarkEntries,
      dailyStatistics = dailyStatEntries,
      hourlyStatistics = hourlyStatEntries,
      preferences = preferencesEntry,
    )
  }

  override suspend fun exportBackup(): BackupExportResult {
    val snapshot = createSnapshot()
    val encoded = json.encodeToString(ClioBackupSnapshot.serializer(), snapshot)
    return BackupExportResult(
      json = encoded,
      booksCount = snapshot.books.size,
      bookmarksCount = snapshot.bookmarks.size,
      dailyStatsCount = snapshot.dailyStatistics.size,
      hourlyStatsCount = snapshot.hourlyStatistics.size,
    )
  }

  override fun parseSnapshot(json: String): Result<ClioBackupSnapshot> {
    return runCatching {
      val trimmed = json.trim()
      require(trimmed.startsWith("{")) { "Not a JSON object" }
      val parsed = this.json.decodeFromString(ClioBackupSnapshot.serializer(), trimmed)
      require(parsed.schemaVersion >= 1) { "Unsupported schema version: ${parsed.schemaVersion}" }
      parsed
    }
  }

  override fun previewSnapshot(snapshot: ClioBackupSnapshot): BackupPreviewInfo {
    return BackupPreviewInfo(
      schemaVersion = snapshot.schemaVersion,
      exportedAtEpochMs = snapshot.exportedAtEpochMs,
      booksCount = snapshot.books.size,
      bookmarksCount = snapshot.bookmarks.size,
      dailyStatsCount = snapshot.dailyStatistics.size,
      hourlyStatsCount = snapshot.hourlyStatistics.size,
      totalListeningSeconds = snapshot.dailyStatistics.sumOf { it.durationSeconds.coerceAtLeast(0L) },
    )
  }

  override suspend fun restoreSnapshot(
    snapshot: ClioBackupSnapshot,
    mode: BackupRestoreMode,
  ): BackupRestoreResult = withContext(Dispatchers.IO) {
    val localBooks = bookRepository.all()

    // 1. Restore books (progress + per-book playback & category settings)
    var matchedBooks = 0
    var unmatchedBooks = 0
    for (entry in snapshot.books) {
      val localBook = BackupSoftMatcher.matchBook(localBooks, entry.title, entry.author)
      if (localBook == null) {
        unmatchedBooks++
        continue
      }
      matchedBooks++
      applyBookRestore(localBook, entry, mode)
    }

    // 2. Restore current book pointer
    val backupCurrentBook = snapshot.currentBook
    if (backupCurrentBook != null) {
      val matchedCurrent = BackupSoftMatcher.matchBook(
        books = localBooks,
        title = backupCurrentBook.title,
        author = backupCurrentBook.author,
      )
      if (matchedCurrent != null) {
        val existingCurrentId = currentBookStore.data.first()
        val existingCurrent = existingCurrentId?.let { id -> localBooks.firstOrNull { it.id == id } }
        val shouldReplace = mode == BackupRestoreMode.OVERWRITE ||
          existingCurrent == null ||
          backupCurrentBook.lastPlayedAtEpochMs > existingCurrent.content.lastPlayedAt.toEpochMilli()
        if (shouldReplace) {
          currentBookStore.updateData { matchedCurrent.id }
        }
      }
    }

    // 3. Restore bookmarks (with deduplication in MERGE mode)
    val restoredBookmarks = restoreBookmarks(
      localBooks = localBooks,
      entries = snapshot.bookmarks,
      mode = mode,
    )

    // 4. Restore listening statistics (daily/monthly + hourly)
    val restoredDailyStats = restoreDailyStatistics(
      localBooks = localBooks,
      entries = snapshot.dailyStatistics,
      mode = mode,
    )
    val restoredHourlyStats = restoreHourlyStatistics(
      entries = snapshot.hourlyStatistics,
      mode = mode,
    )

    // 5. Restore global preferences
    restorePreferences(snapshot.preferences)

    BackupRestoreResult(
      matchedBooks = matchedBooks,
      unmatchedBooks = unmatchedBooks,
      restoredBookmarks = restoredBookmarks,
      restoredDailyStats = restoredDailyStats,
      restoredHourlyStats = restoredHourlyStats,
      preferencesRestored = true,
    )
  }

  override fun suggestedBackupFileName(epochMs: Long): String {
    val stamp = Instant.ofEpochMilli(epochMs)
      .atZone(ZoneId.systemDefault())
      .format(fileNameFormatter)
    return "tingyu-backup-$stamp.json"
  }

  private suspend fun applyBookRestore(
    localBook: Book,
    entry: BookBackupEntry,
    mode: BackupRestoreMode,
  ) {
    val matchedChapter = BackupSoftMatcher.matchChapter(
      chapters = localBook.chapters,
      chapterName = entry.currentChapterName,
      chapterIndex = entry.currentChapterIndex,
    ) ?: return
    val clampedPosition = entry.positionInChapterMs.coerceIn(0L, matchedChapter.duration.coerceAtLeast(0L))
    val backupLastPlayed = Instant.ofEpochMilli(entry.lastPlayedAtEpochMs.coerceAtLeast(0L))

    bookRepository.updateBook(localBook.id) { current ->
      val localPlayedMs = current.lastPlayedAt.toEpochMilli()
      val backupIsNewer = entry.lastPlayedAtEpochMs > localPlayedMs
      val localUnplayed = localPlayedMs <= 0L && current.positionInChapter == 0L && current.currentChapterIndex == 0

      if (mode == BackupRestoreMode.OVERWRITE) {
        current.copy(
          currentChapter = matchedChapter.id,
          positionInChapter = clampedPosition,
          lastPlayedAt = backupLastPlayed,
          playbackSpeed = entry.playbackSpeed.coerceIn(0.5f, 3.0f),
          useGlobalSpeed = entry.useGlobalSpeed,
          skipIntroSeconds = entry.skipIntroSeconds.coerceAtLeast(0),
          skipOutroSeconds = entry.skipOutroSeconds.coerceAtLeast(0),
          skipSilence = entry.skipSilence,
          gain = entry.gain.coerceIn(0f, 20f),
          equalizer = entry.equalizer,
          customCategory = entry.customCategory,
        )
      } else {
        // MERGE mode: adopt newer/unplayed progress & fill or update per-book customizations
        val adoptProgress = backupIsNewer || localUnplayed
        current.copy(
          currentChapter = if (adoptProgress) matchedChapter.id else current.currentChapter,
          positionInChapter = if (adoptProgress) clampedPosition else current.positionInChapter,
          lastPlayedAt = if (adoptProgress) backupLastPlayed else current.lastPlayedAt,
          playbackSpeed = if (backupIsNewer || (current.useGlobalSpeed && !entry.useGlobalSpeed)) {
            entry.playbackSpeed.coerceIn(0.5f, 3.0f)
          } else {
            current.playbackSpeed
          },
          useGlobalSpeed = if (backupIsNewer || (current.useGlobalSpeed && !entry.useGlobalSpeed)) {
            entry.useGlobalSpeed
          } else {
            current.useGlobalSpeed
          },
          skipIntroSeconds = if (backupIsNewer || (current.skipIntroSeconds == 0 && entry.skipIntroSeconds > 0)) {
            entry.skipIntroSeconds.coerceAtLeast(0)
          } else {
            current.skipIntroSeconds
          },
          skipOutroSeconds = if (backupIsNewer || (current.skipOutroSeconds == 0 && entry.skipOutroSeconds > 0)) {
            entry.skipOutroSeconds.coerceAtLeast(0)
          } else {
            current.skipOutroSeconds
          },
          skipSilence = if (backupIsNewer) entry.skipSilence else (current.skipSilence || entry.skipSilence),
          gain = if (backupIsNewer || (current.gain <= 0f && entry.gain > 0f)) {
            entry.gain.coerceIn(0f, 20f)
          } else {
            current.gain
          },
          equalizer = if (backupIsNewer || (current.equalizer.isBlank() && entry.equalizer.isNotBlank())) {
            entry.equalizer
          } else {
            current.equalizer
          },
          customCategory = if (backupIsNewer || current.customCategory.isNullOrBlank()) {
            entry.customCategory ?: current.customCategory
          } else {
            current.customCategory
          },
        )
      }
    }
  }

  private suspend fun restoreBookmarks(
    localBooks: List<Book>,
    entries: List<BookmarkBackupEntry>,
    mode: BackupRestoreMode,
  ): Int {
    if (mode == BackupRestoreMode.OVERWRITE) {
      bookmarkDao.deleteAll()
    }
    val existingKeys = if (mode == BackupRestoreMode.MERGE) {
      bookmarkDao.getAll().mapTo(mutableSetOf()) { bm ->
        bookmarkDedupKey(bm.bookId.value, bm.chapterId.value, bm.time, bm.title)
      }
    } else {
      mutableSetOf()
    }

    var restored = 0
    for (entry in entries) {
      val localBook = BackupSoftMatcher.matchBook(localBooks, entry.bookTitle, entry.bookAuthor) ?: continue
      val matchedChapter = BackupSoftMatcher.matchChapter(
        chapters = localBook.chapters,
        chapterName = entry.chapterName,
        chapterIndex = entry.chapterIndex,
      ) ?: continue
      val clampedTime = entry.timeMs.coerceIn(0L, matchedChapter.duration.coerceAtLeast(0L))
      val dedupKey = bookmarkDedupKey(localBook.id.value, matchedChapter.id.value, clampedTime, entry.title)
      if (!existingKeys.add(dedupKey)) continue

      bookmarkDao.addBookmark(
        Bookmark(
          bookId = localBook.id,
          chapterId = matchedChapter.id,
          title = entry.title,
          time = clampedTime,
          addedAt = Instant.ofEpochMilli(entry.addedAtEpochMs.coerceAtLeast(0L)),
          setBySleepTimer = entry.setBySleepTimer,
          id = Bookmark.Id.random(),
        ),
      )
      restored++
    }
    return restored
  }

  private fun bookmarkDedupKey(
    bookId: String,
    chapterId: String,
    timeMs: Long,
    title: String?,
  ): String {
    val secBucket = timeMs / 1000L
    return "$bookId|$chapterId|$secBucket|${BackupSoftMatcher.normalize(title)}"
  }

  private suspend fun restoreDailyStatistics(
    localBooks: List<Book>,
    entries: List<DailyStatisticBackupEntry>,
    mode: BackupRestoreMode,
  ): Int {
    if (mode == BackupRestoreMode.OVERWRITE) {
      statisticDao.clearAll()
    }

    var count = 0
    for (entry in entries) {
      if (entry.bookTitle.isBlank() || entry.durationSeconds <= 0L) continue
      val matchedBook = BackupSoftMatcher.matchBook(localBooks, entry.bookTitle, null)
      val coverUrl = matchedBook?.content?.coverUrl

      val entryDay = entry.day
      val existing = if (entryDay != null) {
        statisticDao.findByBookAndDay(entry.bookTitle, entryDay)
      } else {
        statisticDao.findLegacyByBookAndMonth(entry.bookTitle, entry.yearMonth)
      }

      if (existing != null) {
        val targetDuration = if (mode == BackupRestoreMode.OVERWRITE) {
          entry.durationSeconds
        } else {
          maxOf(existing.durationSeconds, entry.durationSeconds)
        }
        if (targetDuration != existing.durationSeconds) {
          statisticDao.updateDuration(existing.id, targetDuration)
        }
        if (coverUrl != null && existing.coverUrl.isNullOrEmpty()) {
          statisticDao.updateCoverForBook(entry.bookTitle, coverUrl)
        }
      } else {
        statisticDao.insert(
          ListeningStatistic(
            bookId = matchedBook?.id,
            bookTitle = entry.bookTitle,
            yearMonth = entry.yearMonth,
            day = entry.day,
            durationSeconds = entry.durationSeconds,
            coverUrl = coverUrl,
          ),
        )
      }
      count++
    }
    return count
  }

  private suspend fun restoreHourlyStatistics(
    entries: List<HourlyStatisticBackupEntry>,
    mode: BackupRestoreMode,
  ): Int {
    if (mode == BackupRestoreMode.OVERWRITE) {
      hourlyStatisticDao.clearAll()
    }

    var count = 0
    for (entry in entries) {
      if (entry.date.isBlank() || entry.hour !in 0..23 || entry.durationSeconds <= 0L) continue
      val existing = hourlyStatisticDao.findByDateAndHour(entry.date, entry.hour)
      if (existing != null) {
        val targetDuration = if (mode == BackupRestoreMode.OVERWRITE) {
          entry.durationSeconds
        } else {
          maxOf(existing.durationSeconds, entry.durationSeconds)
        }
        if (targetDuration != existing.durationSeconds) {
          hourlyStatisticDao.updateDuration(existing.id, targetDuration)
        }
      } else {
        hourlyStatisticDao.insert(
          HourlyListeningStatistic(
            date = entry.date,
            hour = entry.hour,
            durationSeconds = entry.durationSeconds,
          ),
        )
      }
      count++
    }
    return count
  }

  private suspend fun restorePreferences(prefs: PreferencesBackupEntry) {
    safeEnum<ThemeMode>(prefs.themeMode)?.let { userSettingsRepository.setThemeMode(it) }
    userSettingsRepository.setDarkSchedule(
      DarkSchedule.of(
        start = LocalTime.of(
          prefs.darkScheduleStartHour.coerceIn(0, 23),
          prefs.darkScheduleStartMinute.coerceIn(0, 59),
        ),
        end = LocalTime.of(
          prefs.darkScheduleEndHour.coerceIn(0, 23),
          prefs.darkScheduleEndMinute.coerceIn(0, 59),
        ),
      ),
    )
    safeEnum<DayPlaybackSkin>(prefs.dayPlaybackSkin)?.let { userSettingsRepository.setDayPlaybackSkin(it) }
    safeEnum<NightPlaybackSkin>(prefs.nightPlaybackSkin)?.let { userSettingsRepository.setNightPlaybackSkin(it) }
    safeEnum<LightSurfaceTheme>(prefs.lightSurfaceTheme)?.let { userSettingsRepository.setLightSurfaceTheme(it) }
    safeEnum<DarkSurfaceTheme>(prefs.darkSurfaceTheme)?.let { userSettingsRepository.setDarkSurfaceTheme(it) }
    userSettingsRepository.setPlaybackCoverMist(prefs.playbackCoverMist)
    safeEnum<AccentPalette>(prefs.accentPalette)?.let { userSettingsRepository.setAccentPalette(it) }
    userSettingsRepository.setShowAuthor(prefs.showAuthor)
    userSettingsRepository.setGlobalPlaybackSpeed(prefs.globalPlaybackSpeed.coerceIn(0.5f, 3.0f))
    userSettingsRepository.setDefaultEqualizer(prefs.defaultEqualizer)
    userSettingsRepository.setDefaultGain(prefs.defaultGain.coerceIn(0f, 20f))
    userSettingsRepository.setDefaultSkipSilence(prefs.defaultSkipSilence)
    userSettingsRepository.setAutoRewindAmount(prefs.autoRewindAmount.coerceIn(0, 60))
    userSettingsRepository.setRewindTime(prefs.rewindTime.coerceIn(5, 120))
    userSettingsRepository.setFastForwardTime(prefs.fastForwardTime.coerceIn(5, 120))
    safeEnum<GridMode>(prefs.gridMode)?.let { userSettingsRepository.setGridMode(it) }
    userSettingsRepository.setSleepTimerPreference(
      SleepTimerPreference(
        duration = prefs.sleepTimerDurationMinutes.coerceIn(1L, 480L).minutes,
        autoSleepTimerEnabled = prefs.sleepTimerAutoEnabled,
        autoSleepStartTime = LocalTime.of(
          prefs.sleepTimerStartHour.coerceIn(0, 23),
          prefs.sleepTimerStartMinute.coerceIn(0, 59),
        ),
        autoSleepEndTime = LocalTime.of(
          prefs.sleepTimerEndHour.coerceIn(0, 23),
          prefs.sleepTimerEndMinute.coerceIn(0, 59),
        ),
      ),
    )
    safeEnum<EndOfBookBehavior>(prefs.endOfBookBehavior)?.let { userSettingsRepository.setEndOfBookBehavior(it) }
    safeEnum<BackButtonBehavior>(prefs.backButtonBehavior)?.let { userSettingsRepository.setBackButtonBehavior(it) }
    userSettingsRepository.setCompletionThreshold(prefs.completionThreshold.coerceIn(0, 600))
    userSettingsRepository.setOpenLastBookOnStartup(prefs.openLastBookOnStartup)
    userSettingsRepository.setRememberSelectedCategory(prefs.rememberSelectedCategory)
    userSettingsRepository.setLastSelectedCategory(prefs.lastSelectedCategory)
  }

  private fun selectBooksForExport(
    allBooks: List<Book>,
    bookIdsWithBookmarks: Set<BookId>,
  ): List<Book> {
    val eligible = allBooks.filter { book ->
      book.content.isActive || hasMeaningfulUserState(book, bookIdsWithBookmarks)
    }
    val prioritized = eligible.sortedWith(
      compareByDescending<Book> { it.content.isActive }
        .thenByDescending { it.content.lastPlayedAt.toEpochMilli() }
        .thenByDescending { it.content.currentChapterIndex }
        .thenByDescending { it.content.positionInChapter },
    )
    val seenKeys = mutableSetOf<String>()
    return prioritized.filter { book ->
      val key = "${BackupSoftMatcher.normalize(book.content.name)}|${BackupSoftMatcher.normalize(book.content.author)}"
      seenKeys.add(key)
    }
  }

  private fun hasMeaningfulUserState(
    book: Book,
    bookIdsWithBookmarks: Set<BookId>,
  ): Boolean {
    val content = book.content
    return content.lastPlayedAt.toEpochMilli() > 0L ||
      content.positionInChapter > 0L ||
      content.currentChapterIndex > 0 ||
      content.id in bookIdsWithBookmarks ||
      !content.useGlobalSpeed ||
      content.skipIntroSeconds > 0 ||
      content.skipOutroSeconds > 0 ||
      content.skipSilence ||
      content.gain > 0f ||
      content.equalizer.isNotBlank() ||
      !content.customCategory.isNullOrBlank()
  }

  private fun exportedBookmarkDedupKey(entry: BookmarkBackupEntry): String {
    val secBucket = entry.timeMs / 1000L
    return "${BackupSoftMatcher.normalize(entry.bookTitle)}|" +
      "${BackupSoftMatcher.normalize(entry.chapterName)}|" +
      "${entry.chapterIndex}|$secBucket|${BackupSoftMatcher.normalize(entry.title)}"
  }

  private inline fun <reified T : Enum<T>> safeEnum(name: String): T? {
    return enumValues<T>().firstOrNull { it.name == name }
  }
}
