package de.clio.core.scanner

import android.content.Context
import de.clio.core.data.Book
import de.clio.core.data.BookId
import de.clio.core.data.isImageFile
import de.clio.core.data.toUri
import de.clio.core.documentfile.CachedDocumentFile
import de.clio.core.documentfile.CachedDocumentFileFactory
import de.clio.core.logging.api.Logger
import dev.zacsweers.metro.Inject
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import java.io.IOException

@Inject
internal class CoverScanner(
  private val context: Context,
  private val coverSaver: CoverSaver,
  private val coverExtractor: CoverExtractor,
  private val documentFileFactory: CachedDocumentFileFactory,
) {

  suspend fun scan(books: List<Book>): Unit = coroutineScope {
    val concurrency = (Runtime.getRuntime().availableProcessors() * 2).coerceIn(4, 16)
    val semaphore = Semaphore(concurrency)
    books.map { book ->
      async(Dispatchers.IO) {
        semaphore.withPermit {
          findCoverForBook(book)
        }
      }
    }.awaitAll()
  }

  private suspend fun findCoverForBook(book: Book) {
    val coverFile = book.content.cover
    val hasExistingCover = coverFile != null && coverFile.exists()
    val cachedLastModified = if (hasExistingCover) coverFile.lastModified() else 0L
    val diskImage = findDiskImageFile(book)

    if (!hasExistingCover) {
      if (diskImage != null && saveDiskImageAsCover(diskImage, book.id)) {
        return
      }
      scanForEmbeddedCover(book)
      return
    }

    if (diskImage != null && diskImage.lastModified > cachedLastModified + COVER_REFRESH_GRACE_MS) {
      if (!saveDiskImageAsCover(diskImage, book.id)) {
        Logger.w("Failed to refresh disk cover for ${book.content.name}")
      }
      return
    }

    val newestAudioModifiedMs = book.chapters
      .take(5)
      .maxOfOrNull { it.fileLastModified.toEpochMilli() }
      ?: 0L
    if (diskImage == null && newestAudioModifiedMs > cachedLastModified + COVER_REFRESH_GRACE_MS) {
      scanForEmbeddedCover(book)
    }
  }

  private suspend fun findDiskImageFile(book: Book): CachedDocumentFile? = withContext(Dispatchers.IO) {
    val documentFile = try {
      documentFileFactory.create(book.id.toUri())
    } catch (_: IllegalArgumentException) {
      null
    } ?: return@withContext null

    if (!documentFile.isDirectory) {
      return@withContext null
    }

    val images = documentFile.children.filter { it.isImageFile() }
    images.firstOrNull { file ->
      val baseName = file.name?.substringBeforeLast('.')?.lowercase().orEmpty()
      baseName == "cover" || baseName == "folder"
    } ?: images.firstOrNull()
  }

  private suspend fun saveDiskImageAsCover(
    imageFile: CachedDocumentFile,
    bookId: BookId,
  ): Boolean = withContext(Dispatchers.IO) {
    val coverFile = coverSaver.newBookCoverFile()
    val worked = try {
      context.contentResolver.openInputStream(imageFile.uri)?.use { input ->
        coverFile.outputStream().use { output ->
          input.copyTo(output)
        }
      } != null
    } catch (e: IOException) {
      Logger.w(e, "Error while copying the cover from ${imageFile.uri}")
      false
    } catch (e: IllegalStateException) {
      // On some Samsung Devices, openInputStream throws this exception, though it should not.
      Logger.w(e, "Error while copying the cover from ${imageFile.uri}")
      false
    }
    if (worked && coverFile.exists() && coverFile.length() > 0L) {
      coverSaver.setBookCover(coverFile, bookId)
      return@withContext true
    }
    coverFile.delete()
    false
  }

  private suspend fun scanForEmbeddedCover(book: Book) {
    val coverFile = coverSaver.newBookCoverFile()
    book.chapters
      .take(5).forEach { chapter ->
        val success = coverExtractor.extractCover(
          input = chapter.id.toUri(),
          outputFile = coverFile,
        )
        if (success && coverFile.exists() && coverFile.length() > 0) {
          coverSaver.setBookCover(coverFile, bookId = book.id)
          return
        }
      }
    coverFile.delete()
  }

  private companion object {
    private const val COVER_REFRESH_GRACE_MS = 2_000L
  }
}
