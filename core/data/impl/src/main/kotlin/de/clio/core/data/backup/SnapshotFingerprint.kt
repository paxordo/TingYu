package de.clio.core.data.backup

import de.clio.core.common.AppLocaleHelper
import kotlinx.serialization.json.Json
import java.security.MessageDigest

internal object SnapshotFingerprint {

  private val canonicalJson = Json {
    prettyPrint = false
    encodeDefaults = true
    ignoreUnknownKeys = true
  }

  fun compute(snapshot: ClioBackupSnapshot): String {
    val normalized = snapshot.copy(
      exportedAtEpochMs = 0L,
      appVersion = "",
      deviceName = "",
      books = snapshot.books.sortedWith(compareBy({ it.title }, { it.author.orEmpty() })),
      bookmarks = snapshot.bookmarks.sortedWith(
        compareBy({ it.bookTitle }, { it.chapterIndex }, { it.timeMs }, { it.title.orEmpty() }),
      ),
      dailyStatistics = snapshot.dailyStatistics.sortedWith(
        compareBy({ it.bookTitle }, { it.yearMonth }, { it.day.orEmpty() }),
      ),
      hourlyStatistics = snapshot.hourlyStatistics.sortedWith(
        compareBy({ it.date }, { it.hour }),
      ),
    )
    val bytes = canonicalJson.encodeToString(ClioBackupSnapshot.serializer(), normalized)
      .toByteArray(Charsets.UTF_8)
    val digest = MessageDigest.getInstance("SHA-256").digest(bytes)
    return digest.joinToString("") { "%02x".format(it) }
  }

  fun formatSummary(snapshot: ClioBackupSnapshot): String {
    val totalSeconds = snapshot.dailyStatistics.sumOf { it.durationSeconds.coerceAtLeast(0L) }
    val durationText = formatDuration(totalSeconds)
    return AppLocaleHelper.pick(
      zh = "${snapshot.books.size} 本书 · ${snapshot.bookmarks.size} 条书签 · 累计 $durationText",
      en = "${snapshot.books.size} books · ${snapshot.bookmarks.size} bookmarks · $durationText",
    )
  }

  fun formatDuration(totalSeconds: Long): String {
    val safe = totalSeconds.coerceAtLeast(0L)
    if (safe < 60L) return AppLocaleHelper.pick("${safe}秒", "${safe}s")
    val totalMinutes = safe / 60L
    if (totalMinutes < 60L) return AppLocaleHelper.pick("${totalMinutes}分钟", "${totalMinutes}m")
    val hours = totalMinutes / 60L
    val minutes = totalMinutes % 60L
    return if (minutes == 0L) {
      AppLocaleHelper.pick("${hours}小时", "${hours}h")
    } else {
      AppLocaleHelper.pick("${hours}小时${minutes}分", "${hours}h ${minutes}m")
    }
  }
}
