package de.clio.core.data.repo

import de.clio.core.data.backup.AutoBackupConfig
import de.clio.core.data.backup.CloudBackupItem
import de.clio.core.data.backup.CloudConnectionResult
import de.clio.core.data.backup.CloudSyncChannel
import de.clio.core.data.backup.CloudSyncOutcome
import de.clio.core.data.backup.CloudSyncStatus
import de.clio.core.data.backup.ClioBackupSnapshot
import de.clio.core.data.backup.PocketBaseAuthResult
import kotlinx.coroutines.flow.StateFlow

public interface CloudSyncRepository {

  public val status: StateFlow<CloudSyncStatus>

  public suspend fun selectChannel(channel: CloudSyncChannel)

  public suspend fun saveWebDavConfig(
    serverUrl: String,
    username: String,
    password: String,
    remoteFolder: String,
  )

  public suspend fun testWebDavConnection(): CloudConnectionResult

  public suspend fun savePocketBaseConfig(
    serverUrl: String,
    collectionName: String,
    email: String,
  )

  public suspend fun loginPocketBase(
    serverUrl: String,
    collectionName: String,
    email: String,
    password: String,
  ): PocketBaseAuthResult

  public suspend fun verifyPocketBaseOtp(
    mfaId: String,
    otpId: String,
    code: String,
  ): PocketBaseAuthResult

  public suspend fun logoutPocketBase()

  public suspend fun testPocketBaseConnection(): CloudConnectionResult

  public suspend fun syncNow(forceUpload: Boolean = false): Result<CloudSyncOutcome>

  public suspend fun uploadBackupNow(force: Boolean = true): Result<CloudSyncOutcome>

  public suspend fun listRemoteBackups(): Result<List<CloudBackupItem>>

  public suspend fun downloadRemoteSnapshot(item: CloudBackupItem): Result<ClioBackupSnapshot>

  public suspend fun markInitialSyncAcknowledged(
    exportedAtEpochMs: Long = System.currentTimeMillis(),
    summary: String = "",
  )

  public suspend fun updateAutoBackupConfig(transform: (AutoBackupConfig) -> AutoBackupConfig)
}
