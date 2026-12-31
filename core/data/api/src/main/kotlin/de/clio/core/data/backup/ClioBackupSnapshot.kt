package de.clio.core.data.backup

import kotlinx.serialization.Serializable

@Serializable
public data class ClioBackupSnapshot(
  val schemaVersion: Int = CURRENT_SCHEMA_VERSION,
  val appVersion: String = "",
  val exportedAtEpochMs: Long = 0L,
  val deviceName: String = "",
  val currentBook: CurrentBookBackupRef? = null,
  val books: List<BookBackupEntry> = emptyList(),
  val bookmarks: List<BookmarkBackupEntry> = emptyList(),
  val dailyStatistics: List<DailyStatisticBackupEntry> = emptyList(),
  val hourlyStatistics: List<HourlyStatisticBackupEntry> = emptyList(),
  val preferences: PreferencesBackupEntry = PreferencesBackupEntry(),
) {
  public companion object {
    public const val CURRENT_SCHEMA_VERSION: Int = 1
  }
}

@Serializable
public data class CurrentBookBackupRef(
  val title: String,
  val author: String? = null,
  val lastPlayedAtEpochMs: Long = 0L,
)

@Serializable
public data class BookBackupEntry(
  val title: String,
  val author: String? = null,
  val narrator: String? = null,
  val currentChapterName: String? = null,
  val currentChapterIndex: Int = 0,
  val chapterCount: Int = 0,
  val positionInChapterMs: Long = 0L,
  val lastPlayedAtEpochMs: Long = 0L,
  val playbackSpeed: Float = 1.0f,
  val useGlobalSpeed: Boolean = true,
  val skipIntroSeconds: Int = 0,
  val skipOutroSeconds: Int = 0,
  val skipSilence: Boolean = false,
  val gain: Float = 0f,
  val equalizer: String = "",
  val customCategory: String? = null,
)

@Serializable
public data class BookmarkBackupEntry(
  val bookTitle: String,
  val bookAuthor: String? = null,
  val chapterName: String? = null,
  val chapterIndex: Int = 0,
  val timeMs: Long = 0L,
  val title: String? = null,
  val addedAtEpochMs: Long = 0L,
  val setBySleepTimer: Boolean = false,
)

@Serializable
public data class DailyStatisticBackupEntry(
  val bookTitle: String,
  val yearMonth: String,
  val day: String? = null,
  val durationSeconds: Long,
)

@Serializable
public data class HourlyStatisticBackupEntry(
  val date: String,
  val hour: Int,
  val durationSeconds: Long,
)

@Serializable
public data class PreferencesBackupEntry(
  val themeMode: String = "FollowSystem",
  val darkScheduleStartHour: Int = 22,
  val darkScheduleStartMinute: Int = 0,
  val darkScheduleEndHour: Int = 7,
  val darkScheduleEndMinute: Int = 0,
  val dayPlaybackSkin: String = "WarmPaper",
  val nightPlaybackSkin: String = "DeepFogBlue",
  val lightSurfaceTheme: String = "WarmPaper",
  val darkSurfaceTheme: String = "DeepFogBlue",
  val playbackCoverMist: Boolean = false,
  val accentPalette: String = "InkBlue",
  val showAuthor: Boolean = false,
  val globalPlaybackSpeed: Float = 1.0f,
  val defaultEqualizer: String = "",
  val defaultGain: Float = 0f,
  val defaultSkipSilence: Boolean = false,
  val autoRewindAmount: Int = 2,
  val rewindTime: Int = 20,
  val fastForwardTime: Int = 30,
  val gridMode: String = "FOLLOW_DEVICE",
  val sleepTimerDurationMinutes: Long = 20L,
  val sleepTimerAutoEnabled: Boolean = false,
  val sleepTimerStartHour: Int = 22,
  val sleepTimerStartMinute: Int = 0,
  val sleepTimerEndHour: Int = 6,
  val sleepTimerEndMinute: Int = 0,
  val endOfBookBehavior: String = "DoNothing",
  val backButtonBehavior: String = "BookOverview",
  val completionThreshold: Int = 30,
  val openLastBookOnStartup: Boolean = false,
  val rememberSelectedCategory: Boolean = false,
  val lastSelectedCategory: String? = null,
)

public enum class BackupRestoreMode {
  MERGE,
  OVERWRITE,
}

public data class BackupExportResult(
  val json: String,
  val booksCount: Int,
  val bookmarksCount: Int,
  val dailyStatsCount: Int,
  val hourlyStatsCount: Int,
)

public data class BackupPreviewInfo(
  val schemaVersion: Int,
  val exportedAtEpochMs: Long,
  val booksCount: Int,
  val bookmarksCount: Int,
  val dailyStatsCount: Int,
  val hourlyStatsCount: Int,
  val totalListeningSeconds: Long,
)

public data class BackupRestoreResult(
  val matchedBooks: Int,
  val unmatchedBooks: Int,
  val restoredBookmarks: Int,
  val restoredDailyStats: Int,
  val restoredHourlyStats: Int,
  val preferencesRestored: Boolean,
)
