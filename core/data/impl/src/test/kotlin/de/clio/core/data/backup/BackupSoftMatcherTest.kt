package de.clio.core.data.backup

import de.clio.core.data.Book
import de.clio.core.data.BookContent
import de.clio.core.data.BookId
import de.clio.core.data.Chapter
import de.clio.core.data.ChapterId
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.Instant

class BackupSoftMatcherTest {

  private fun sampleBook(
    id: String,
    title: String,
    author: String?,
    chapterNames: List<String> = listOf("第 001 集", "第 002 集"),
  ): Book {
    val chapters = chapterNames.mapIndexed { idx, name ->
      Chapter(
        id = ChapterId("$id-ch-$idx"),
        name = name,
        duration = 600_000L,
        fileLastModified = Instant.EPOCH,
        fileSize = 1024L,
        markData = emptyList(),
      )
    }
    return Book(
      content = BookContent(
        id = BookId(id),
        playbackSpeed = 1.0f,
        skipSilence = false,
        isActive = true,
        lastPlayedAt = Instant.EPOCH,
        author = author,
        name = title,
        addedAt = Instant.EPOCH,
        chapters = chapters.map { it.id },
        currentChapter = chapters.first().id,
        positionInChapter = 0L,
        cover = null,
        gain = 0f,
        genre = null,
        narrator = null,
        series = null,
        part = null,
      ),
      chapters = chapters,
    )
  }

  @Test
  fun `matchBook prefers title and author match over title only`() {
    val book1 = sampleBook("b1", "晚明", "柯山梦")
    val book2 = sampleBook("b2", "晚明", "另一位作者")

    val matched = BackupSoftMatcher.matchBook(listOf(book1, book2), "  晚明 ", "另一位作者")
    assertEquals(book2.id, matched?.id)
  }

  @Test
  fun `matchBook falls back to normalized title when author differs or missing`() {
    val book1 = sampleBook("b1", "人类 简史", "尤瓦尔·赫拉利")

    val matched = BackupSoftMatcher.matchBook(listOf(book1), "人类简史".replace("简", " 简"), null)
    assertEquals(book1.id, matched?.id)
    assertNull(BackupSoftMatcher.matchBook(listOf(book1), "不存在的书", null))
  }

  @Test
  fun `matchChapter prefers chapter name and falls back to index`() {
    val book = sampleBook("b1", "晚明", "柯山梦", listOf("序言", "第 001 集 抢西边", "第 002 集"))

    val byName = BackupSoftMatcher.matchChapter(book.chapters, "第 001 集 抢西边", chapterIndex = 0)
    assertEquals("b1-ch-1", byName?.id?.value)

    val byIndex = BackupSoftMatcher.matchChapter(book.chapters, "已改名的章节", chapterIndex = 2)
    assertEquals("b1-ch-2", byIndex?.id?.value)

    val clamped = BackupSoftMatcher.matchChapter(book.chapters, null, chapterIndex = 99)
    assertEquals("b1-ch-2", clamped?.id?.value)
  }
}
