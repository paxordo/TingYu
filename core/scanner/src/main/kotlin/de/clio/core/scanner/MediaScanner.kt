package de.clio.core.scanner

import de.clio.core.data.BookId
import de.clio.core.data.folders.FolderType
import de.clio.core.data.isAudioFile
import de.clio.core.data.repo.BookContentRepo
import de.clio.core.documentfile.CachedDocumentFile
import de.clio.core.documentfile.walk
import de.clio.core.logging.api.Logger
import dev.zacsweers.metro.Inject
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit

@Inject
internal class MediaScanner(
  private val contentRepo: BookContentRepo,
  private val chapterParser: ChapterParser,
  private val bookParser: BookParser,
  private val deviceHasPermissionBug: DeviceHasStoragePermissionBug,
) {

  private data class ScannedBookEntry(
    val file: CachedDocumentFile,
    val folderCategory: String?,
  )

  suspend fun scan(folders: Map<FolderType, List<CachedDocumentFile>>) {
    val entries = folders.flatMap { (folderType, files) ->
      when (folderType) {
        FolderType.SingleFile, FolderType.SingleFolder -> {
          files.map { ScannedBookEntry(file = it, folderCategory = null) }
        }
        FolderType.Root -> {
          val useRootNameAsCategory = files.size > 1
          files.flatMap { folder ->
            val category = if (useRootNameAsCategory) folder.name?.trim()?.takeIf { it.isNotEmpty() } else null
            folder.children.map { child ->
              ScannedBookEntry(file = child, folderCategory = category)
            }
          }
        }
        FolderType.Author -> {
          files.flatMap { folder ->
            folder.children.flatMap { categoryOrAuthor ->
              if (categoryOrAuthor.isFile) {
                listOf(ScannedBookEntry(file = categoryOrAuthor, folderCategory = null))
              } else {
                val category = categoryOrAuthor.name?.trim()?.takeIf { it.isNotEmpty() }
                categoryOrAuthor.children.map { bookFile ->
                  ScannedBookEntry(file = bookFile, folderCategory = category)
                }
              }
            }
          }
        }
      }
    }

    contentRepo.setAllInactiveExcept(entries.map { BookId(it.file.uri) })

    val probeFile = folders.values.flatten().findProbeFile()
    if (probeFile != null) {
      if (deviceHasPermissionBug.checkForBugAndSet(probeFile)) {
        Logger.w("Device has permission bug, aborting scan! Probed $probeFile")
        return
      }
    }

    val concurrency = (Runtime.getRuntime().availableProcessors() * 2).coerceIn(4, 16)
    val semaphore = Semaphore(concurrency)
    coroutineScope {
      entries
        .map { entry ->
          async(Dispatchers.IO) {
            semaphore.withPermit {
              scan(entry.file, entry.folderCategory)
            }
          }
        }
        .awaitAll()
    }
  }

  private fun List<CachedDocumentFile>.findProbeFile(): CachedDocumentFile? {
    return asSequence().flatMap { it.walk() }
      .firstOrNull { child ->
        child.isAudioFile() && child.uri.authority == "com.android.externalstorage.documents"
      }
  }

  private suspend fun scan(
    file: CachedDocumentFile,
    folderCategory: String?,
  ) {
    val parseResult = chapterParser.parse(file)
    val chapters = parseResult.chapters
    if (chapters.isEmpty()) return

    val content = bookParser.parseAndStore(
      chapters = chapters,
      file = file,
      firstChapterMetadata = parseResult.firstChapterMetadata,
      folderCategory = folderCategory,
    )

    val chapterIds = chapters.map { it.id }
    val currentChapterGone = content.currentChapter !in chapterIds
    val currentChapter = if (currentChapterGone) chapterIds.first() else content.currentChapter
    val positionInChapter = if (currentChapterGone) 0 else content.positionInChapter
    val updated = content.copy(
      chapters = chapterIds,
      currentChapter = currentChapter,
      positionInChapter = positionInChapter,
      isActive = true,
      folderCategory = folderCategory,
    )
    if (content != updated) {
      validateIntegrity(updated, chapters)
      contentRepo.put(updated)
    }
  }
}
