package de.clio.features.settings.cloudsync

import de.clio.core.data.backup.BackupRestoreMode
import de.clio.core.data.backup.CloudBackupItem
import de.clio.core.data.backup.CloudSyncChannel

data class CloudSyncViewState(
  val selectedChannel: CloudSyncChannel = CloudSyncChannel.WEBDAV,
  val isChannelReady: Boolean = false,
  val webDavUrl: String = "",
  val webDavUsername: String = "",
  val webDavPassword: String = "",
  val webDavFolder: String = "TingYuBackup",
  val pbUrl: String = "",
  val pbCollection: String = "tingyu_backups",
  val pbEmail: String = "",
  val pbPassword: String = "",
  val pbLoggedIn: Boolean = false,
  val pendingOtp: PendingOtpState? = null,
  val otpCodeInput: String = "",
  val lastSyncTimeFormatted: String = "",
  val lastSyncSummary: String = "",
  val lastSyncError: String? = null,
  val isBusy: Boolean = false,
  val busyAction: BusyAction? = null,
  val remoteFoundPrompt: RemoteFoundPrompt? = null,
  val historySheet: HistorySheetState? = null,
) {
  enum class BusyAction {
    TESTING,
    LOGGING_IN,
    SYNCING,
    UPLOADING,
    LOADING_HISTORY,
    RESTORING,
  }

  data class PendingOtpState(
    val mfaId: String,
    val otpId: String,
    val email: String,
  )

  data class RemoteFoundPrompt(
    val item: CloudBackupItem,
    val formattedTime: String,
  )

  data class HistorySheetState(
    val items: List<CloudBackupItem>,
    val selectedSlotKey: String,
    val restoreMode: BackupRestoreMode = BackupRestoreMode.MERGE,
  )
}

internal sealed interface CloudSyncViewEffect {
  data class Message(val text: String) : CloudSyncViewEffect
  data class Restored(
    val matchedBooks: Int,
    val unmatchedBooks: Int,
    val restoredBookmarks: Int,
    val restoredStats: Int,
  ) : CloudSyncViewEffect
}
