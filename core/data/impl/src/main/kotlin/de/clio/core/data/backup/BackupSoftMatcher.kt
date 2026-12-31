package de.clio.core.data.backup

import de.clio.core.data.Book
import de.clio.core.data.Chapter

/**
 * Path-independent soft matcher for restoring progress and bookmarks across
 * device switches or moved local audiobook directories.
 */
public object BackupSoftMatcher {

  private val multiSpaceRegex = Regex("\\s+")

  public fun normalize(value: String?): String {
    if (value.isNullOrBlank()) return ""
    return value.trim().replace(multiSpaceRegex, " ").lowercase()
  }

  public fun matchBook(
    books: List<Book>,
    title: String,
    author: String?,
  ): Book? {
    val normTitle = normalize(title)
    if (normTitle.isEmpty()) return null
    val normAuthor = normalize(author)

    if (normAuthor.isNotEmpty()) {
      val exactTitleAndAuthor = books.firstOrNull {
        normalize(it.content.name) == normTitle && normalize(it.content.author) == normAuthor
      }
      if (exactTitleAndAuthor != null) return exactTitleAndAuthor
    }

    return books.firstOrNull { normalize(it.content.name) == normTitle }
  }

  public fun matchBookEntry(
    entries: List<BookBackupEntry>,
    title: String,
    author: String?,
  ): BookBackupEntry? {
    val normTitle = normalize(title)
    if (normTitle.isEmpty()) return null
    val normAuthor = normalize(author)

    if (normAuthor.isNotEmpty()) {
      val exactTitleAndAuthor = entries.firstOrNull {
        normalize(it.title) == normTitle && normalize(it.author) == normAuthor
      }
      if (exactTitleAndAuthor != null) return exactTitleAndAuthor
    }

    return entries.firstOrNull { normalize(it.title) == normTitle }
  }

  public fun matchChapter(
    chapters: List<Chapter>,
    chapterName: String?,
    chapterIndex: Int,
  ): Chapter? {
    if (chapters.isEmpty()) return null

    val normName = normalize(chapterName)
    if (normName.isNotEmpty()) {
      val byName = chapters.firstOrNull { normalize(it.name) == normName }
      if (byName != null) return byName
    }

    chapters.getOrNull(chapterIndex)?.let { return it }

    return if (chapterIndex >= chapters.size) {
      chapters.last()
    } else {
      chapters.first()
    }
  }
}
