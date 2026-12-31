package de.clio.core.data.backup

import androidx.datastore.core.DataStore
import de.clio.core.common.AppInfoProvider
import de.clio.core.data.AccentPalette
import de.clio.core.data.BackButtonBehavior
import de.clio.core.data.Book
import de.clio.core.data.BookContent
import de.clio.core.data.BookId
import de.clio.core.data.Bookmark
import de.clio.core.data.BookStatistic
import de.clio.core.data.Chapter
import de.clio.core.data.ChapterId
import de.clio.core.data.DarkSchedule
import de.clio.core.data.DarkSurfaceTheme
import de.clio.core.data.DayPlaybackSkin
import de.clio.core.data.EndOfBookBehavior
import de.clio.core.data.GridMode
import de.clio.core.data.HourlyListeningStatistic
import de.clio.core.data.HourlyStatistic
import de.clio.core.data.LightSurfaceTheme
import de.clio.core.data.ListeningStatistic
import de.clio.core.data.MonthlyStatistic
import de.clio.core.data.NightPlaybackSkin
import de.clio.core.data.PlaybackBackgroundStyle
import de.clio.core.data.ThemeColor
import de.clio.core.data.ThemeMode
import de.clio.core.data.repo.BookRepository
import de.clio.core.data.repo.UserSettingsRepository
import de.clio.core.data.repo.internals.dao.BookmarkDao
import de.clio.core.data.repo.internals.dao.HourlyListeningStatisticDao
import de.clio.core.data.repo.internals.dao.ListeningStatisticDao
import de.clio.core.data.sleeptimer.SleepTimerPreference
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant
import java.time.LocalTime
import kotlin.time.Duration.Companion.minutes

class BackupRepositoryImplTest {

  private fun createBook(
    id: String,
    title: String,
    author: String?,
    chapterIndex: Int = 0,
    positionMs: Long = 0L,
    lastPlayedMs: Long = 0L,
    speed: Float = 1.0f,
    useGlobalSpeed: Boolean = true,
    skipIntro: Int = 0,
    skipOutro: Int = 0,
    customCategory: String? = null,
  ): Book {
    val chapters = listOf(
      Chapter(ChapterId("$id-c0"), "第 001 集", 600_000L, Instant.EPOCH, 100L, emptyList()),
      Chapter(ChapterId("$id-c1"), "第 002 集", 600_000L, Instant.EPOCH, 100L, emptyList()),
    )
    return Book(
      content = BookContent(
        id = BookId(id),
        playbackSpeed = speed,
        skipSilence = false,
        isActive = true,
        lastPlayedAt = Instant.ofEpochMilli(lastPlayedMs),
        author = author,
        name = title,
        addedAt = Instant.EPOCH,
        chapters = chapters.map { it.id },
        currentChapter = chapters[chapterIndex].id,
        positionInChapter = positionMs,
        cover = null,
        gain = 0f,
        genre = null,
        narrator = "示例演播",
        series = null,
        part = null,
        skipIntroSeconds = skipIntro,
        skipOutroSeconds = skipOutro,
        useGlobalSpeed = useGlobalSpeed,
        customCategory = customCategory,
      ),
      chapters = chapters,
    )
  }

  @Test
  fun `export and restore roundtrip with MERGE preserves newer progress and deduplicates bookmarks and stats`() = runTest {
    val bookA = createBook(
      id = "source-a",
      title = "晚明",
      author = "柯山梦",
      chapterIndex = 1,
      positionMs = 120_000L,
      lastPlayedMs = 2_000L,
      speed = 1.35f,
      useGlobalSpeed = false,
      skipIntro = 15,
      skipOutro = 20,
      customCategory = "历史最爱",
    )
    val sourceBookRepo = FakeBookRepository(mutableListOf(bookA))
    val sourceBookmarkDao = FakeBookmarkDao(
      mutableListOf(
        Bookmark(
          bookId = bookA.id,
          chapterId = bookA.chapters[1].id,
          title = "精彩段落",
          time = 120_500L,
          addedAt = Instant.ofEpochMilli(2_000L),
          setBySleepTimer = false,
          id = Bookmark.Id.random(),
        ),
      ),
    )
    val sourceStatDao = FakeListeningStatisticDao(
      mutableListOf(
        ListeningStatistic(1L, bookA.id, "晚明", "2026-12", "2026-12-25", 3600L),
      ),
    )
    val sourceHourlyDao = FakeHourlyStatisticDao(
      mutableListOf(
        HourlyListeningStatistic(1L, "2026-12-25", 22, 1800L),
      ),
    )
    val sourceSettings = FakeUserSettingsRepository().apply {
      themeMode.value = ThemeMode.Scheduled
      darkSchedule.value = DarkSchedule.of(LocalTime.of(21, 30), LocalTime.of(6, 30))
      lightSurfaceTheme.value = LightSurfaceTheme.SageMist
      darkSurfaceTheme.value = DarkSurfaceTheme.WarmCharcoal
      playbackCoverMist.value = true
      globalPlaybackSpeed.value = 1.25f
      showAuthor.value = true
    }
    val sourceCurrentBookStore = FakeDataStore<BookId?>(bookA.id)
    val appInfo = FakeAppInfoProvider()

    val exporter = BackupRepositoryImpl(
      bookRepository = sourceBookRepo,
      bookmarkDao = sourceBookmarkDao,
      statisticDao = sourceStatDao,
      hourlyStatisticDao = sourceHourlyDao,
      userSettingsRepository = sourceSettings,
      currentBookStore = sourceCurrentBookStore,
      appInfoProvider = appInfo,
    )

    val exported = exporter.exportBackup()
    assertEquals(1, exported.booksCount)
    assertEquals(1, exported.bookmarksCount)

    // Restore onto a "new phone" with different BookId/ChapterId but same title & chapter names
    val targetBook = createBook(
      id = "new-phone-a",
      title = "晚明",
      author = "柯山梦",
      chapterIndex = 0,
      positionMs = 0L,
      lastPlayedMs = 0L,
    )
    val targetBookRepo = FakeBookRepository(mutableListOf(targetBook))
    val targetBookmarkDao = FakeBookmarkDao(mutableListOf())
    val targetStatDao = FakeListeningStatisticDao(
      mutableListOf(
        ListeningStatistic(10L, targetBook.id, "晚明", "2026-12", "2026-12-25", 1200L),
      ),
    )
    val targetHourlyDao = FakeHourlyStatisticDao(
      mutableListOf(
        HourlyListeningStatistic(10L, "2026-12-25", 22, 2400L),
      ),
    )
    val targetSettings = FakeUserSettingsRepository()
    val targetCurrentBookStore = FakeDataStore<BookId?>(null)

    val importer = BackupRepositoryImpl(
      bookRepository = targetBookRepo,
      bookmarkDao = targetBookmarkDao,
      statisticDao = targetStatDao,
      hourlyStatisticDao = targetHourlyDao,
      userSettingsRepository = targetSettings,
      currentBookStore = targetCurrentBookStore,
      appInfoProvider = appInfo,
    )

    val parsed = importer.parseSnapshot(exported.json).getOrThrow()
    val preview = importer.previewSnapshot(parsed)
    assertEquals(1, preview.booksCount)
    assertEquals(3600L, preview.totalListeningSeconds)

    val firstResult = importer.restoreSnapshot(parsed, BackupRestoreMode.MERGE)
    assertEquals(1, firstResult.matchedBooks)
    assertEquals(0, firstResult.unmatchedBooks)
    assertEquals(1, firstResult.restoredBookmarks)

    val restoredBook = targetBookRepo.get(targetBook.id)!!
    assertEquals(targetBook.chapters[1].id, restoredBook.content.currentChapter)
    assertEquals(120_000L, restoredBook.content.positionInChapter)
    assertEquals(1.35f, restoredBook.content.playbackSpeed, 0.001f)
    assertEquals(false, restoredBook.content.useGlobalSpeed)
    assertEquals(15, restoredBook.content.skipIntroSeconds)
    assertEquals(20, restoredBook.content.skipOutroSeconds)
    assertEquals("历史最爱", restoredBook.content.customCategory)
    assertEquals(targetBook.id, targetCurrentBookStore.value)

    // MERGE takes maxOf for daily & hourly stats (1200 vs 3600 -> 3600; 2400 vs 1800 -> 2400)
    assertEquals(3600L, targetStatDao.getAll().single().durationSeconds)
    assertEquals(2400L, targetHourlyDao.getAll().single().durationSeconds)

    // Preferences restored
    assertEquals(ThemeMode.Scheduled, targetSettings.themeMode.value)
    assertEquals(DarkSchedule.of(LocalTime.of(21, 30), LocalTime.of(6, 30)), targetSettings.darkSchedule.value)
    assertEquals(LightSurfaceTheme.SageMist, targetSettings.lightSurfaceTheme.value)
    assertEquals(DarkSurfaceTheme.WarmCharcoal, targetSettings.darkSurfaceTheme.value)
    assertEquals(true, targetSettings.playbackCoverMist.value)
    assertEquals(1.25f, targetSettings.globalPlaybackSpeed.value, 0.001f)
    assertEquals(true, targetSettings.showAuthor.value)

    // Second MERGE import must not duplicate bookmarks or inflate stats
    val secondResult = importer.restoreSnapshot(parsed, BackupRestoreMode.MERGE)
    assertEquals(0, secondResult.restoredBookmarks)
    assertEquals(1, targetBookmarkDao.getAll().size)
    assertEquals(3600L, targetStatDao.getAll().single().durationSeconds)
  }

  @Test
  fun `OVERWRITE clears existing bookmarks and statistics and overwrites book progress`() = runTest {
    val targetBook = createBook(
      id = "local-a",
      title = "晚明",
      author = "柯山梦",
      chapterIndex = 1,
      positionMs = 500_000L,
      lastPlayedMs = 9_999L,
    )
    val targetBookRepo = FakeBookRepository(mutableListOf(targetBook))
    val targetBookmarkDao = FakeBookmarkDao(
      mutableListOf(
        Bookmark(targetBook.id, targetBook.chapters[0].id, "旧书签", 10_000L, Instant.EPOCH, false, Bookmark.Id.random()),
      ),
    )
    val targetStatDao = FakeListeningStatisticDao(
      mutableListOf(
        ListeningStatistic(1L, targetBook.id, "旧书", "2026-11", "2026-11-10", 9999L),
      ),
    )
    val targetHourlyDao = FakeHourlyStatisticDao(
      mutableListOf(
        HourlyListeningStatistic(1L, "2026-11-10", 8, 9999L),
      ),
    )
    val importer = BackupRepositoryImpl(
      bookRepository = targetBookRepo,
      bookmarkDao = targetBookmarkDao,
      statisticDao = targetStatDao,
      hourlyStatisticDao = targetHourlyDao,
      userSettingsRepository = FakeUserSettingsRepository(),
      currentBookStore = FakeDataStore(null),
      appInfoProvider = FakeAppInfoProvider(),
    )

    val snapshot = ClioBackupSnapshot(
      schemaVersion = 1,
      exportedAtEpochMs = 1_000L,
      books = listOf(
        BookBackupEntry(
          title = "晚明",
          author = "柯山梦",
          currentChapterName = "第 001 集",
          currentChapterIndex = 0,
          positionInChapterMs = 30_000L,
          lastPlayedAtEpochMs = 1_000L,
        ),
      ),
      bookmarks = emptyList(),
      dailyStatistics = listOf(DailyStatisticBackupEntry("晚明", "2026-12", "2026-12-25", 600L)),
      hourlyStatistics = listOf(HourlyStatisticBackupEntry("2026-12-25", 21, 600L)),
    )

    val overwriteResult = importer.restoreSnapshot(snapshot, BackupRestoreMode.OVERWRITE)
    assertEquals(1, overwriteResult.matchedBooks)

    val restored = targetBookRepo.get(targetBook.id)!!
    assertEquals(targetBook.chapters[0].id, restored.content.currentChapter)
    assertEquals(30_000L, restored.content.positionInChapter)
    assertTrue(targetBookmarkDao.getAll().isEmpty())
    assertEquals(listOf("晚明"), targetStatDao.getAll().map { it.bookTitle })
    assertEquals(listOf(21), targetHourlyDao.getAll().map { it.hour })
  }

  @Test
  fun `parseSnapshot rejects invalid json`() {
    val repo = BackupRepositoryImpl(
      bookRepository = FakeBookRepository(mutableListOf()),
      bookmarkDao = FakeBookmarkDao(mutableListOf()),
      statisticDao = FakeListeningStatisticDao(mutableListOf()),
      hourlyStatisticDao = FakeHourlyStatisticDao(mutableListOf()),
      userSettingsRepository = FakeUserSettingsRepository(),
      currentBookStore = FakeDataStore(null),
      appInfoProvider = FakeAppInfoProvider(),
    )
    assertTrue(repo.parseSnapshot("not json").isFailure)
    assertTrue(repo.parseSnapshot("""{"schemaVersion": 0}""").isFailure)
  }

  @Test
  fun `createSnapshot preserves inactive books with progress or bookmarks and skips untouched deleted books`() = runTest {
    val activeBook = createBook(
      id = "active-a",
      title = "晚明",
      author = "柯山梦",
      chapterIndex = 1,
      positionMs = 90_000L,
      lastPlayedMs = 5_000L,
    )
    val deletedDuplicateOfActive = createBook(
      id = "deleted-a-old",
      title = "晚明",
      author = "柯山梦",
      chapterIndex = 0,
      positionMs = 10_000L,
      lastPlayedMs = 1_000L,
    ).update { it.copy(isActive = false) }
    val deletedWithProgress = createBook(
      id = "deleted-b",
      title = "三体",
      author = "刘慈欣",
      chapterIndex = 1,
      positionMs = 45_000L,
      lastPlayedMs = 4_000L,
      skipIntro = 12,
    ).update { it.copy(isActive = false) }
    val deletedUntouched = createBook(
      id = "deleted-c",
      title = "未听过就删掉的书",
      author = "某作者",
    ).update { it.copy(isActive = false) }

    val repo = BackupRepositoryImpl(
      bookRepository = FakeBookRepository(
        mutableListOf(activeBook, deletedDuplicateOfActive, deletedWithProgress, deletedUntouched),
      ),
      bookmarkDao = FakeBookmarkDao(
        mutableListOf(
          Bookmark(
            bookId = deletedWithProgress.id,
            chapterId = deletedWithProgress.chapters[1].id,
            title = "删书前打的书签",
            time = 45_000L,
            addedAt = Instant.ofEpochMilli(4_000L),
            setBySleepTimer = false,
            id = Bookmark.Id.random(),
          ),
        ),
      ),
      statisticDao = FakeListeningStatisticDao(mutableListOf()),
      hourlyStatisticDao = FakeHourlyStatisticDao(mutableListOf()),
      userSettingsRepository = FakeUserSettingsRepository(),
      currentBookStore = FakeDataStore(activeBook.id),
      appInfoProvider = FakeAppInfoProvider(),
    )

    val snapshot = repo.createSnapshot()
    assertEquals(listOf("晚明", "三体"), snapshot.books.map { it.title })
    assertEquals(90_000L, snapshot.books.first { it.title == "晚明" }.positionInChapterMs)
    assertEquals(45_000L, snapshot.books.first { it.title == "三体" }.positionInChapterMs)
    assertEquals(12, snapshot.books.first { it.title == "三体" }.skipIntroSeconds)
    assertEquals(1, snapshot.bookmarks.size)
    assertEquals("三体", snapshot.bookmarks.first().bookTitle)
    assertEquals("删书前打的书签", snapshot.bookmarks.first().title)
  }
}

private class FakeBookRepository(private val books: MutableList<Book>) : BookRepository {
  override fun flow(): Flow<List<Book>> = flowOf(books.filter { it.content.isActive })
  override suspend fun all(): List<Book> = books.filter { it.content.isActive }
  override suspend fun allIncludingInactive(): List<Book> = books.toList()
  override fun flow(id: BookId): Flow<Book?> = flowOf(books.firstOrNull { it.id == id })
  override suspend fun get(id: BookId): Book? = books.firstOrNull { it.id == id }
  override suspend fun updateBook(id: BookId, update: (BookContent) -> BookContent) {
    val idx = books.indexOfFirst { it.id == id }
    if (idx >= 0) {
      books[idx] = books[idx].update(update)
    }
  }
}

private class FakeBookmarkDao(private val items: MutableList<Bookmark>) : BookmarkDao {
  override suspend fun deleteBookmark(id: Bookmark.Id) {
    items.removeAll { it.id == id }
  }
  override suspend fun addBookmark(bookmark: Bookmark) {
    items.removeAll { it.id == bookmark.id }
    items.add(bookmark)
  }
  override suspend fun allForChapters(chapters: List<ChapterId>): List<Bookmark> = items.filter { it.chapterId in chapters }
  override suspend fun getAll(): List<Bookmark> = items.toList()
  override suspend fun deleteAll() {
    items.clear()
  }
}

private class FakeListeningStatisticDao(private val items: MutableList<ListeningStatistic>) : ListeningStatisticDao {
  private var nextId = 100L
  override suspend fun insert(statistic: ListeningStatistic) {
    val withId = if (statistic.id == 0L) statistic.copy(id = nextId++) else statistic
    items.removeAll { it.id == withId.id }
    items.add(withId)
  }
  override suspend fun insertAll(statistics: List<ListeningStatistic>) {
    statistics.forEach { insert(it) }
  }
  override suspend fun findByBookAndDay(bookTitle: String, day: String): ListeningStatistic? =
    items.firstOrNull { it.bookTitle == bookTitle && it.day == day }
  override suspend fun findLegacyByBookAndMonth(bookTitle: String, yearMonth: String): ListeningStatistic? =
    items.firstOrNull { it.bookTitle == bookTitle && it.yearMonth == yearMonth && it.day == null }
  override suspend fun findByBookAndMonth(bookTitle: String, yearMonth: String): ListeningStatistic? =
    items.firstOrNull { it.bookTitle == bookTitle && it.yearMonth == yearMonth }
  override suspend fun addDuration(id: Long, additionalSeconds: Long) {
    val idx = items.indexOfFirst { it.id == id }
    if (idx >= 0) items[idx] = items[idx].copy(durationSeconds = items[idx].durationSeconds + additionalSeconds)
  }
  override suspend fun updateDuration(id: Long, durationSeconds: Long) {
    val idx = items.indexOfFirst { it.id == id }
    if (idx >= 0) items[idx] = items[idx].copy(durationSeconds = durationSeconds)
  }
  override fun getMonthlyStatisticsFlow(): Flow<List<MonthlyStatistic>> = flowOf(emptyList())
  override fun getBookStatisticsFlow(): Flow<List<BookStatistic>> = flowOf(emptyList())
  override suspend fun updateCoverForBook(bookTitle: String, coverUrl: String) {}
  override fun getTotalSecondsFlow(): Flow<Long> = flowOf(items.sumOf { it.durationSeconds })
  override fun getMonthSecondsFlow(yearMonth: String): Flow<Long> = flowOf(0L)
  override fun getDistinctBooksCountFlow(): Flow<Int> = flowOf(items.map { it.bookTitle }.distinct().size)
  override suspend fun getAll(): List<ListeningStatistic> = items.toList()
  override fun getAllFlow(): Flow<List<ListeningStatistic>> = flowOf(items.toList())
  override suspend fun clearAll() {
    items.clear()
  }
}

private class FakeHourlyStatisticDao(private val items: MutableList<HourlyListeningStatistic>) : HourlyListeningStatisticDao {
  private var nextId = 100L
  override suspend fun insert(statistic: HourlyListeningStatistic) {
    val withId = if (statistic.id == 0L) statistic.copy(id = nextId++) else statistic
    items.removeAll { it.id == withId.id }
    items.add(withId)
  }
  override suspend fun insertAll(statistics: List<HourlyListeningStatistic>) {
    statistics.forEach { insert(it) }
  }
  override suspend fun findByDateAndHour(date: String, hour: Int): HourlyListeningStatistic? =
    items.firstOrNull { it.date == date && it.hour == hour }
  override suspend fun addDuration(id: Long, additionalSeconds: Long) {
    val idx = items.indexOfFirst { it.id == id }
    if (idx >= 0) items[idx] = items[idx].copy(durationSeconds = items[idx].durationSeconds + additionalSeconds)
  }
  override suspend fun updateDuration(id: Long, durationSeconds: Long) {
    val idx = items.indexOfFirst { it.id == id }
    if (idx >= 0) items[idx] = items[idx].copy(durationSeconds = durationSeconds)
  }
  override fun getAllHourlyStatisticsFlow(): Flow<List<HourlyStatistic>> = flowOf(emptyList())
  override fun getHourlyStatisticsSinceFlow(startDate: String): Flow<List<HourlyStatistic>> = flowOf(emptyList())
  override suspend fun getAll(): List<HourlyListeningStatistic> = items.toList()
  override fun getAllFlow(): Flow<List<HourlyListeningStatistic>> = flowOf(items.toList())
  override suspend fun clearAll() {
    items.clear()
  }
}

private class FakeDataStore<T>(initial: T) : DataStore<T> {
  private val state = MutableStateFlow(initial)
  val value: T get() = state.value
  override val data: Flow<T> = state
  override suspend fun updateData(transform: suspend (t: T) -> T): T {
    val updated = transform(state.value)
    state.value = updated
    return updated
  }
}

private class FakeAppInfoProvider : AppInfoProvider {
  override val versionName: String = "1.0.9"
  override val analyticsIncluded: Boolean = false
  override val supportDevelopmentIncluded: Boolean = false
  override val installTime: kotlin.time.Instant = kotlin.time.Instant.parse("2026-12-01T00:00:00Z")
}

private class FakeUserSettingsRepository : UserSettingsRepository {
  override val themeMode = MutableStateFlow(ThemeMode.FollowSystem)
  override val themeColor = MutableStateFlow(ThemeColor())
  override val darkSchedule = MutableStateFlow(DarkSchedule.Default)
  override val dayPlaybackSkin = MutableStateFlow(DayPlaybackSkin.WarmPaper)
  override val nightPlaybackSkin = MutableStateFlow(NightPlaybackSkin.DeepFogBlue)
  override val lightSurfaceTheme = MutableStateFlow(LightSurfaceTheme.WarmPaper)
  override val darkSurfaceTheme = MutableStateFlow(DarkSurfaceTheme.DeepFogBlue)
  override val playbackCoverMist = MutableStateFlow(false)
  override val accentPalette = MutableStateFlow(AccentPalette.InkBlue)
  override val showAuthor = MutableStateFlow(false)
  override val globalPlaybackSpeed = MutableStateFlow(1.0f)
  override val defaultEqualizer = MutableStateFlow("")
  override val defaultGain = MutableStateFlow(0f)
  override val defaultSkipSilence = MutableStateFlow(false)
  override val autoRewindAmount = MutableStateFlow(2)
  override val rewindTime = MutableStateFlow(20)
  override val fastForwardTime = MutableStateFlow(30)
  override val gridMode = MutableStateFlow(GridMode.FOLLOW_DEVICE)
  override val sleepTimerPreference = MutableStateFlow(SleepTimerPreference.Default)
  override val analyticsConsent = MutableStateFlow(false)
  override val openLastBookOnStartup = MutableStateFlow(false)
  override val playbackBackgroundStyle = MutableStateFlow(PlaybackBackgroundStyle.Solid)
  override val backButtonBehavior = MutableStateFlow(BackButtonBehavior.BookOverview)
  override val endOfBookBehavior = MutableStateFlow(EndOfBookBehavior.DoNothing)
  override val developerMenuUnlocked = MutableStateFlow(false)
  override val onlineCoverEnabled = MutableStateFlow(false)
  override val completionThreshold = MutableStateFlow(30)
  override val hideActiveBookInOverview = MutableStateFlow(true)
  override val rememberSelectedCategory = MutableStateFlow(false)
  override val lastSelectedCategory = MutableStateFlow<String?>(null)

  override suspend fun setThemeMode(themeMode: ThemeMode) { this.themeMode.value = themeMode }
  override suspend fun setThemeColor(themeColor: ThemeColor) { this.themeColor.value = themeColor }
  override suspend fun setDarkSchedule(schedule: DarkSchedule) { this.darkSchedule.value = schedule }
  override suspend fun setDayPlaybackSkin(skin: DayPlaybackSkin) { this.dayPlaybackSkin.value = skin }
  override suspend fun setNightPlaybackSkin(skin: NightPlaybackSkin) { this.nightPlaybackSkin.value = skin }
  override suspend fun setLightSurfaceTheme(theme: LightSurfaceTheme) { this.lightSurfaceTheme.value = theme }
  override suspend fun setDarkSurfaceTheme(theme: DarkSurfaceTheme) { this.darkSurfaceTheme.value = theme }
  override suspend fun setPlaybackCoverMist(enabled: Boolean) { this.playbackCoverMist.value = enabled }
  override suspend fun setAccentPalette(palette: AccentPalette) { this.accentPalette.value = palette }
  override suspend fun setShowAuthor(show: Boolean) { this.showAuthor.value = show }
  override suspend fun setGlobalPlaybackSpeed(speed: Float) { this.globalPlaybackSpeed.value = speed }
  override suspend fun setDefaultEqualizer(serialized: String) { this.defaultEqualizer.value = serialized }
  override suspend fun setDefaultGain(gain: Float) { this.defaultGain.value = gain }
  override suspend fun setDefaultSkipSilence(skipSilence: Boolean) { this.defaultSkipSilence.value = skipSilence }
  override suspend fun setAutoRewindAmount(seconds: Int) { this.autoRewindAmount.value = seconds }
  override suspend fun setRewindTime(seconds: Int) { this.rewindTime.value = seconds }
  override suspend fun setFastForwardTime(seconds: Int) { this.fastForwardTime.value = seconds }
  override suspend fun setGridMode(gridMode: GridMode) { this.gridMode.value = gridMode }
  override suspend fun setSleepTimerPreference(preference: SleepTimerPreference) { this.sleepTimerPreference.value = preference }
  override suspend fun setAnalyticsConsent(enabled: Boolean) { this.analyticsConsent.value = enabled }
  override suspend fun setOpenLastBookOnStartup(enabled: Boolean) { this.openLastBookOnStartup.value = enabled }
  override suspend fun setPlaybackBackgroundStyle(style: PlaybackBackgroundStyle) { this.playbackBackgroundStyle.value = style }
  override suspend fun setBackButtonBehavior(behavior: BackButtonBehavior) { this.backButtonBehavior.value = behavior }
  override suspend fun setEndOfBookBehavior(behavior: EndOfBookBehavior) { this.endOfBookBehavior.value = behavior }
  override suspend fun setDeveloperMenuUnlocked(unlocked: Boolean) { this.developerMenuUnlocked.value = unlocked }
  override suspend fun setOnlineCoverEnabled(enabled: Boolean) { this.onlineCoverEnabled.value = enabled }
  override suspend fun setCompletionThreshold(seconds: Int) { this.completionThreshold.value = seconds }
  override suspend fun setHideActiveBookInOverview(hide: Boolean) { this.hideActiveBookInOverview.value = hide }
  override suspend fun setRememberSelectedCategory(remember: Boolean) { this.rememberSelectedCategory.value = remember }
  override suspend fun setLastSelectedCategory(category: String?) { this.lastSelectedCategory.value = category }
}
