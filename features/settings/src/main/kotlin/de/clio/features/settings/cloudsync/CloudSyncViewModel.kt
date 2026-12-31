package de.clio.features.settings.cloudsync

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import de.clio.core.common.AppLocaleHelper
import de.clio.core.common.DispatcherProvider
import de.clio.core.common.MainScope
import de.clio.core.data.backup.BackupRestoreMode
import de.clio.core.data.backup.CloudBackupItem
import de.clio.core.data.backup.CloudConnectionResult
import de.clio.core.data.backup.CloudSyncChannel
import de.clio.core.data.backup.PocketBaseAuthResult
import de.clio.core.data.backup.PocketBaseConfig
import de.clio.core.data.backup.WebDavConfig
import de.clio.core.data.repo.BackupRepository
import de.clio.core.data.repo.CloudSyncRepository
import de.clio.navigation.Navigator
import dev.zacsweers.metro.Inject
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter

@Inject
class CloudSyncViewModel(
  private val cloudSyncRepository: CloudSyncRepository,
  private val backupRepository: BackupRepository,
  private val navigator: Navigator,
  dispatcherProvider: DispatcherProvider,
) {
  private val mainScope = MainScope(dispatcherProvider)
  internal val viewEffects: SharedFlow<CloudSyncViewEffect>
    field = MutableSharedFlow<CloudSyncViewEffect>(extraBufferCapacity = 4)

  private val initialStatus = cloudSyncRepository.status.value
  private val selectedChannel = mutableStateOf(
    when (initialStatus.activeChannel) {
      CloudSyncChannel.POCKETBASE -> CloudSyncChannel.POCKETBASE
      else -> CloudSyncChannel.WEBDAV
    },
  )
  private val webDavUrl = mutableStateOf(initialStatus.webDavConfig.serverUrl)
  private val webDavUsername = mutableStateOf(initialStatus.webDavConfig.username)
  private val webDavPassword = mutableStateOf(initialStatus.webDavConfig.password)
  private val webDavFolder = mutableStateOf(
    initialStatus.webDavConfig.remoteFolder.ifBlank { WebDavConfig.DEFAULT_REMOTE_FOLDER },
  )

  private val pbUrl = mutableStateOf(initialStatus.pocketBaseConfig.serverUrl)
  private val pbCollection = mutableStateOf(
    initialStatus.pocketBaseConfig.collectionName.ifBlank { PocketBaseConfig.DEFAULT_COLLECTION },
  )
  private val pbEmail = mutableStateOf(initialStatus.pocketBaseConfig.email)
  private val pbPassword = mutableStateOf("")

  private val pendingOtp = mutableStateOf<CloudSyncViewState.PendingOtpState?>(null)
  private val otpCodeInput = mutableStateOf("")
  private val busyAction = mutableStateOf<CloudSyncViewState.BusyAction?>(null)
  private val remoteFoundPrompt = mutableStateOf<CloudSyncViewState.RemoteFoundPrompt?>(null)
  private val historySheet = mutableStateOf<CloudSyncViewState.HistorySheetState?>(null)
  private var userHasEditedForm = false

  @Composable
  fun viewState(): CloudSyncViewState {
    val _ = AppLocaleHelper.localeVersion.collectAsState().value
    val status by cloudSyncRepository.status.collectAsState()

    LaunchedEffect(status) {
      if (!userHasEditedForm) {
        if (status.activeChannel == CloudSyncChannel.POCKETBASE) {
          selectedChannel.value = CloudSyncChannel.POCKETBASE
        } else if (status.activeChannel == CloudSyncChannel.WEBDAV) {
          selectedChannel.value = CloudSyncChannel.WEBDAV
        }
        if (webDavUrl.value.isBlank() && status.webDavConfig.serverUrl.isNotBlank()) {
          webDavUrl.value = status.webDavConfig.serverUrl
        }
        if (webDavUsername.value.isBlank() && status.webDavConfig.username.isNotBlank()) {
          webDavUsername.value = status.webDavConfig.username
        }
        if (webDavPassword.value.isBlank() && status.webDavConfig.password.isNotBlank()) {
          webDavPassword.value = status.webDavConfig.password
        }
        if (status.webDavConfig.remoteFolder.isNotBlank()) {
          webDavFolder.value = status.webDavConfig.remoteFolder
        }
        if (pbUrl.value.isBlank() && status.pocketBaseConfig.serverUrl.isNotBlank()) {
          pbUrl.value = status.pocketBaseConfig.serverUrl
        }
        if (status.pocketBaseConfig.collectionName.isNotBlank()) {
          pbCollection.value = status.pocketBaseConfig.collectionName
        }
        if (pbEmail.value.isBlank() && status.pocketBaseConfig.email.isNotBlank()) {
          pbEmail.value = status.pocketBaseConfig.email
        }
      }
    }

    val activeReady = when (selectedChannel.value) {
      CloudSyncChannel.WEBDAV -> status.activeChannel == CloudSyncChannel.WEBDAV && status.webDavConfig.isConfigured
      CloudSyncChannel.POCKETBASE -> status.activeChannel == CloudSyncChannel.POCKETBASE && status.pocketBaseConfig.isLoggedIn
      CloudSyncChannel.NONE -> false
    }

    return CloudSyncViewState(
      selectedChannel = selectedChannel.value,
      isChannelReady = activeReady,
      webDavUrl = webDavUrl.value,
      webDavUsername = webDavUsername.value,
      webDavPassword = webDavPassword.value,
      webDavFolder = webDavFolder.value,
      pbUrl = pbUrl.value,
      pbCollection = pbCollection.value,
      pbEmail = pbEmail.value,
      pbPassword = pbPassword.value,
      pbLoggedIn = status.pocketBaseConfig.isLoggedIn,
      pendingOtp = pendingOtp.value,
      otpCodeInput = otpCodeInput.value,
      lastSyncTimeFormatted = formatSyncTime(status.lastSyncAtEpochMs),
      lastSyncSummary = status.lastSyncSummary,
      lastSyncError = status.lastSyncError,
      isBusy = busyAction.value != null,
      busyAction = busyAction.value,
      remoteFoundPrompt = remoteFoundPrompt.value,
      historySheet = historySheet.value,
    )
  }

  fun close() {
    navigator.goBack()
  }

  fun onSelectChannel(channel: CloudSyncChannel) {
    if (busyAction.value != null) return
    userHasEditedForm = true
    selectedChannel.value = channel
    pendingOtp.value = null
    otpCodeInput.value = ""
    mainScope.launch {
      val current = cloudSyncRepository.status.value
      val shouldActivate = when (channel) {
        CloudSyncChannel.WEBDAV -> current.webDavConfig.isConfigured
        CloudSyncChannel.POCKETBASE -> current.pocketBaseConfig.isLoggedIn
        CloudSyncChannel.NONE -> false
      }
      if (shouldActivate && current.activeChannel != channel) {
        cloudSyncRepository.selectChannel(channel)
      }
    }
  }

  fun onWebDavUrlChange(value: String) {
    userHasEditedForm = true
    webDavUrl.value = value
  }

  fun onWebDavUsernameChange(value: String) {
    userHasEditedForm = true
    webDavUsername.value = value
  }

  fun onWebDavPasswordChange(value: String) {
    userHasEditedForm = true
    webDavPassword.value = value
  }

  fun onWebDavFolderChange(value: String) {
    userHasEditedForm = true
    webDavFolder.value = value
  }

  fun onPbUrlChange(value: String) {
    userHasEditedForm = true
    pbUrl.value = value
  }

  fun onPbCollectionChange(value: String) {
    userHasEditedForm = true
    pbCollection.value = value
  }

  fun onPbEmailChange(value: String) {
    userHasEditedForm = true
    pbEmail.value = value
  }

  fun onPbPasswordChange(value: String) {
    userHasEditedForm = true
    pbPassword.value = value
  }

  fun onOtpCodeChange(value: String) {
    otpCodeInput.value = value.filter { it.isDigit() }.take(8)
  }

  fun onSaveAndTestWebDav() {
    if (busyAction.value != null) return
    busyAction.value = CloudSyncViewState.BusyAction.TESTING
    mainScope.launch {
      try {
        cloudSyncRepository.saveWebDavConfig(
          serverUrl = webDavUrl.value,
          username = webDavUsername.value,
          password = webDavPassword.value,
          remoteFolder = webDavFolder.value,
        )
        when (val res = cloudSyncRepository.testWebDavConnection()) {
          is CloudConnectionResult.Success -> {
            val status = cloudSyncRepository.status.value
            val existing = res.existingRemoteBackup
            if (existing != null && !status.hasSyncedOnce) {
              remoteFoundPrompt.value = CloudSyncViewState.RemoteFoundPrompt(
                item = existing,
                formattedTime = formatSyncTime(existing.exportedAtEpochMs),
              )
            } else {
              viewEffects.emit(CloudSyncViewEffect.Message(res.message))
            }
          }
          is CloudConnectionResult.Failure -> {
            viewEffects.emit(CloudSyncViewEffect.Message(res.message))
          }
        }
      } finally {
        busyAction.value = null
      }
    }
  }

  fun onLoginPocketBase() {
    if (busyAction.value != null) return
    busyAction.value = CloudSyncViewState.BusyAction.LOGGING_IN
    mainScope.launch {
      try {
        val result = cloudSyncRepository.loginPocketBase(
          serverUrl = pbUrl.value,
          collectionName = pbCollection.value,
          email = pbEmail.value,
          password = pbPassword.value,
        )
        handlePocketBaseAuthResult(result)
      } finally {
        busyAction.value = null
      }
    }
  }

  fun onConfirmPocketBaseOtp() {
    val otp = pendingOtp.value ?: return
    if (busyAction.value != null) return
    busyAction.value = CloudSyncViewState.BusyAction.LOGGING_IN
    mainScope.launch {
      try {
        val result = cloudSyncRepository.verifyPocketBaseOtp(
          mfaId = otp.mfaId,
          otpId = otp.otpId,
          code = otpCodeInput.value,
        )
        handlePocketBaseAuthResult(result)
      } finally {
        busyAction.value = null
      }
    }
  }

  fun onTestPocketBaseConnection() {
    if (busyAction.value != null) return
    busyAction.value = CloudSyncViewState.BusyAction.TESTING
    mainScope.launch {
      try {
        cloudSyncRepository.savePocketBaseConfig(
          serverUrl = pbUrl.value,
          collectionName = pbCollection.value,
          email = pbEmail.value,
        )
        when (val res = cloudSyncRepository.testPocketBaseConnection()) {
          is CloudConnectionResult.Success -> {
            val status = cloudSyncRepository.status.value
            val existing = res.existingRemoteBackup
            if (existing != null && !status.hasSyncedOnce) {
              remoteFoundPrompt.value = CloudSyncViewState.RemoteFoundPrompt(
                item = existing,
                formattedTime = formatSyncTime(existing.exportedAtEpochMs),
              )
            } else {
              viewEffects.emit(CloudSyncViewEffect.Message(res.message))
            }
          }
          is CloudConnectionResult.Failure -> {
            viewEffects.emit(CloudSyncViewEffect.Message(res.message))
          }
        }
      } finally {
        busyAction.value = null
      }
    }
  }

  fun onLogoutPocketBase() {
    if (busyAction.value != null) return
    mainScope.launch {
      cloudSyncRepository.logoutPocketBase()
      pbPassword.value = ""
      pendingOtp.value = null
      otpCodeInput.value = ""
      viewEffects.emit(
        CloudSyncViewEffect.Message(
          AppLocaleHelper.pick("已退出登录并清除本机凭证", "Signed out and cleared local token"),
        ),
      )
    }
  }

  fun onSyncNow() {
    if (busyAction.value != null) return
    busyAction.value = CloudSyncViewState.BusyAction.SYNCING
    mainScope.launch {
      try {
        val result = cloudSyncRepository.syncNow(forceUpload = false)
        result.fold(
          onSuccess = { outcome ->
            val msg = when {
              outcome.mergedFromCloud && outcome.uploaded -> AppLocaleHelper.pick(
                "已完成智能合并并上传最新备份",
                "Merged cloud changes and uploaded latest backup",
              )
              outcome.mergedFromCloud -> AppLocaleHelper.pick(
                "已从云端智能合并最新进度",
                "Merged latest progress from cloud",
              )
              outcome.skippedUnchanged -> AppLocaleHelper.pick(
                "云端与本机已是最新，无需重复上传",
                "Already up to date",
              )
              else -> AppLocaleHelper.pick(
                "已上传最新备份到云端",
                "Uploaded latest backup to cloud",
              )
            }
            viewEffects.emit(CloudSyncViewEffect.Message(msg))
          },
          onFailure = { err ->
            viewEffects.emit(
              CloudSyncViewEffect.Message(
                err.message ?: AppLocaleHelper.pick("同步失败，请稍后重试", "Sync failed, please try again"),
              ),
            )
          },
        )
      } finally {
        busyAction.value = null
      }
    }
  }

  fun onUploadBackupNow() {
    if (busyAction.value != null) return
    busyAction.value = CloudSyncViewState.BusyAction.UPLOADING
    mainScope.launch {
      try {
        val result = cloudSyncRepository.uploadBackupNow(force = true)
        result.fold(
          onSuccess = {
            viewEffects.emit(
              CloudSyncViewEffect.Message(
                AppLocaleHelper.pick("已上传最新备份到云端", "Uploaded latest backup to cloud"),
              ),
            )
          },
          onFailure = { err ->
            viewEffects.emit(
              CloudSyncViewEffect.Message(
                err.message ?: AppLocaleHelper.pick("上传失败，请稍后重试", "Upload failed, please try again"),
              ),
            )
          },
        )
      } finally {
        busyAction.value = null
      }
    }
  }

  fun onOpenRemoteHistory() {
    if (busyAction.value != null) return
    busyAction.value = CloudSyncViewState.BusyAction.LOADING_HISTORY
    mainScope.launch {
      try {
        val result = cloudSyncRepository.listRemoteBackups()
        result.fold(
          onSuccess = { items ->
            if (items.isEmpty()) {
              viewEffects.emit(
                CloudSyncViewEffect.Message(
                  AppLocaleHelper.pick("云端暂时还没有备份记录", "No cloud backups found yet"),
                ),
              )
            } else {
              historySheet.value = CloudSyncViewState.HistorySheetState(
                items = items,
                selectedSlotKey = items.first().slotKey,
                restoreMode = BackupRestoreMode.MERGE,
              )
            }
          },
          onFailure = { err ->
            viewEffects.emit(
              CloudSyncViewEffect.Message(
                err.message ?: AppLocaleHelper.pick("读取云端备份列表失败", "Failed to load cloud backups"),
              ),
            )
          },
        )
      } finally {
        busyAction.value = null
      }
    }
  }

  fun onSelectHistoryItem(slotKey: String) {
    historySheet.value = historySheet.value?.copy(selectedSlotKey = slotKey)
  }

  fun onSelectRestoreMode(mode: BackupRestoreMode) {
    historySheet.value = historySheet.value?.copy(restoreMode = mode)
  }

  fun onDismissHistorySheet() {
    if (busyAction.value == CloudSyncViewState.BusyAction.RESTORING) return
    historySheet.value = null
  }

  fun onConfirmRestoreSelected() {
    val sheet = historySheet.value ?: return
    val item = sheet.items.firstOrNull { it.slotKey == sheet.selectedSlotKey } ?: return
    restoreItem(item, sheet.restoreMode)
  }

  fun onDismissRemoteFoundPrompt() {
    remoteFoundPrompt.value = null
  }

  fun onRestoreFromRemoteFoundPrompt() {
    val item = remoteFoundPrompt.value?.item ?: return
    remoteFoundPrompt.value = null
    historySheet.value = CloudSyncViewState.HistorySheetState(
      items = listOf(item),
      selectedSlotKey = item.slotKey,
      restoreMode = BackupRestoreMode.MERGE,
    )
  }

  private fun restoreItem(
    item: CloudBackupItem,
    mode: BackupRestoreMode,
  ) {
    if (busyAction.value != null) return
    busyAction.value = CloudSyncViewState.BusyAction.RESTORING
    mainScope.launch {
      try {
        val snapshot = cloudSyncRepository.downloadRemoteSnapshot(item).getOrThrow()
        val result = backupRepository.restoreSnapshot(snapshot, mode)
        cloudSyncRepository.markInitialSyncAcknowledged(
          exportedAtEpochMs = item.exportedAtEpochMs.takeIf { it > 0L } ?: System.currentTimeMillis(),
          summary = item.summary,
        )
        historySheet.value = null
        viewEffects.emit(
          CloudSyncViewEffect.Restored(
            matchedBooks = result.matchedBooks,
            unmatchedBooks = result.unmatchedBooks,
            restoredBookmarks = result.restoredBookmarks,
            restoredStats = result.restoredDailyStats + result.restoredHourlyStats,
          ),
        )
      } catch (e: Exception) {
        viewEffects.emit(
          CloudSyncViewEffect.Message(
            e.message ?: AppLocaleHelper.pick("恢复云端备份失败", "Failed to restore cloud backup"),
          ),
        )
      } finally {
        busyAction.value = null
      }
    }
  }

  private suspend fun handlePocketBaseAuthResult(result: PocketBaseAuthResult) {
    when (result) {
      is PocketBaseAuthResult.Success -> {
        pbPassword.value = ""
        pendingOtp.value = null
        otpCodeInput.value = ""
        val existing = result.existingRemoteBackup
        if (existing != null) {
          remoteFoundPrompt.value = CloudSyncViewState.RemoteFoundPrompt(
            item = existing,
            formattedTime = formatSyncTime(existing.exportedAtEpochMs),
          )
        } else {
          viewEffects.emit(
            CloudSyncViewEffect.Message(
              AppLocaleHelper.pick("登录成功，凭证已安全保存", "Signed in and saved token securely"),
            ),
          )
        }
      }
      is PocketBaseAuthResult.OtpRequired -> {
        pendingOtp.value = CloudSyncViewState.PendingOtpState(
          mfaId = result.mfaId,
          otpId = result.otpId,
          email = result.email,
        )
        otpCodeInput.value = ""
        viewEffects.emit(
          CloudSyncViewEffect.Message(
            AppLocaleHelper.pick("已发送 6 位邮箱验证码，请查收", "A 6-digit verification code was sent to your email"),
          ),
        )
      }
      is PocketBaseAuthResult.Failure -> {
        viewEffects.emit(CloudSyncViewEffect.Message(result.message))
      }
    }
  }

  companion object {
    private val timeOnlyFormatter = DateTimeFormatter.ofPattern("HH:mm")
    private val fullDateFormatter = DateTimeFormatter.ofPattern("MM-dd HH:mm")

    fun formatSyncTime(epochMs: Long): String {
      if (epochMs <= 0L) return ""
      val zone = ZoneId.systemDefault()
      val zoned = Instant.ofEpochMilli(epochMs).atZone(zone)
      val today = LocalDate.now(zone)
      val timeStr = zoned.format(timeOnlyFormatter)
      return when (zoned.toLocalDate()) {
        today -> AppLocaleHelper.pick("今天 $timeStr", "Today $timeStr")
        today.minusDays(1) -> AppLocaleHelper.pick("昨天 $timeStr", "Yesterday $timeStr")
        else -> zoned.format(fullDateFormatter)
      }
    }
  }
}
