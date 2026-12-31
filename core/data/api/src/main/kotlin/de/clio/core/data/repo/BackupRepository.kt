package de.clio.core.data.repo

import de.clio.core.data.backup.BackupExportResult
import de.clio.core.data.backup.BackupPreviewInfo
import de.clio.core.data.backup.BackupRestoreMode
import de.clio.core.data.backup.BackupRestoreResult
import de.clio.core.data.backup.ClioBackupSnapshot

/**
 * Unified snapshot export/restore contract shared by local file backup
 * and future self-hosted PocketBase cloud backup.
 */
public interface BackupRepository {

  public suspend fun createSnapshot(): ClioBackupSnapshot

  public suspend fun exportBackup(): BackupExportResult

  public fun parseSnapshot(json: String): Result<ClioBackupSnapshot>

  public fun previewSnapshot(snapshot: ClioBackupSnapshot): BackupPreviewInfo

  public suspend fun restoreSnapshot(
    snapshot: ClioBackupSnapshot,
    mode: BackupRestoreMode,
  ): BackupRestoreResult

  public fun suggestedBackupFileName(epochMs: Long = System.currentTimeMillis()): String
}
