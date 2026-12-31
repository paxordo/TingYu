package de.clio.core.data.backup

import kotlinx.serialization.Serializable

@Serializable
public enum class CloudSyncChannel {
  NONE,
  WEBDAV,
  POCKETBASE,
}

@Serializable
public enum class AutoBackupFrequency {
  AFTER_LISTENING,
  EVERY_6_HOURS,
  DAILY,
}

@Serializable
public data class WebDavConfig(
  val serverUrl: String = "",
  val username: String = "",
  val password: String = "",
  val remoteFolder: String = DEFAULT_REMOTE_FOLDER,
) {
  public val isConfigured: Boolean
    get() = serverUrl.isNotBlank() && username.isNotBlank() && password.isNotBlank()

  public companion object {
    public const val DEFAULT_REMOTE_FOLDER: String = "TingYuBackup"
  }
}

@Serializable
public data class PocketBaseConfig(
  val serverUrl: String = "",
  val collectionName: String = DEFAULT_COLLECTION,
  val email: String = "",
  val authToken: String = "",
  val userId: String = "",
) {
  public val isLoggedIn: Boolean
    get() = serverUrl.isNotBlank() &&
      collectionName.isNotBlank() &&
      authToken.isNotBlank() &&
      userId.isNotBlank()

  public companion object {
    public const val DEFAULT_COLLECTION: String = "tingyu_backups"
  }
}

@Serializable
public data class AutoBackupConfig(
  val enabled: Boolean = false,
  val frequency: AutoBackupFrequency = AutoBackupFrequency.AFTER_LISTENING,
  val wifiOnly: Boolean = true,
  val lastAttemptAtEpochMs: Long = 0L,
  val lastSuccessAtEpochMs: Long = 0L,
  val lastError: String? = null,
)

@Serializable
public data class CloudSyncStatus(
  val activeChannel: CloudSyncChannel = CloudSyncChannel.NONE,
  val webDavConfig: WebDavConfig = WebDavConfig(),
  val pocketBaseConfig: PocketBaseConfig = PocketBaseConfig(),
  val autoBackupConfig: AutoBackupConfig = AutoBackupConfig(),
  val lastSyncAtEpochMs: Long = 0L,
  val lastSyncSummary: String = "",
  val lastSyncHash: String = "",
  val hasSyncedOnce: Boolean = false,
  val lastSyncError: String? = null,
) {
  public val isActiveChannelReady: Boolean
    get() = when (activeChannel) {
      CloudSyncChannel.NONE -> false
      CloudSyncChannel.WEBDAV -> webDavConfig.isConfigured
      CloudSyncChannel.POCKETBASE -> pocketBaseConfig.isLoggedIn
    }
}

public data class CloudBackupItem(
  val slotKey: String,
  val isLatest: Boolean,
  val displayDate: String,
  val exportedAtEpochMs: Long,
  val deviceName: String,
  val summary: String,
  val booksCount: Int = 0,
  val bookmarksCount: Int = 0,
  val totalListeningSeconds: Long = 0L,
  val recordId: String? = null,
  val remotePath: String? = null,
)

public sealed interface CloudConnectionResult {
  public data class Success(
    val existingRemoteBackup: CloudBackupItem? = null,
    val message: String,
  ) : CloudConnectionResult

  public data class Failure(
    val message: String,
  ) : CloudConnectionResult
}

public sealed interface PocketBaseAuthResult {
  public data class Success(
    val email: String,
    val userId: String,
    val existingRemoteBackup: CloudBackupItem? = null,
  ) : PocketBaseAuthResult

  public data class OtpRequired(
    val mfaId: String,
    val otpId: String,
    val email: String,
  ) : PocketBaseAuthResult

  public data class Failure(
    val message: String,
  ) : PocketBaseAuthResult
}

public data class CloudSyncOutcome(
  val uploaded: Boolean,
  val mergedFromCloud: Boolean,
  val skippedUnchanged: Boolean,
  val matchedBooks: Int = 0,
  val unmatchedBooks: Int = 0,
  val restoredBookmarks: Int = 0,
  val restoredStats: Int = 0,
  val summary: String = "",
  val exportedAtEpochMs: Long = 0L,
)

public enum class AutoBackupTrigger {
  APP_OPEN,
  LISTENING_PAUSED,
  MANUAL_RETRY,
}
