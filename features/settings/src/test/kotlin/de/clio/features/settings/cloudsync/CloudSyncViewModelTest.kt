package de.clio.features.settings.cloudsync

import app.cash.molecule.RecompositionMode
import app.cash.molecule.launchMolecule
import app.cash.turbine.test
import de.clio.core.common.DispatcherProvider
import de.clio.core.data.backup.AutoBackupConfig
import de.clio.core.data.backup.BackupExportResult
import de.clio.core.data.backup.BackupPreviewInfo
import de.clio.core.data.backup.BackupRestoreMode
import de.clio.core.data.backup.BackupRestoreResult
import de.clio.core.data.backup.CloudBackupItem
import de.clio.core.data.backup.CloudConnectionResult
import de.clio.core.data.backup.CloudSyncChannel
import de.clio.core.data.backup.CloudSyncOutcome
import de.clio.core.data.backup.CloudSyncStatus
import de.clio.core.data.backup.ClioBackupSnapshot
import de.clio.core.data.backup.PocketBaseAuthResult
import de.clio.core.data.backup.PocketBaseConfig
import de.clio.core.data.backup.WebDavConfig
import de.clio.core.data.repo.BackupRepository
import de.clio.core.data.repo.CloudSyncRepository
import de.clio.navigation.Navigator
import io.mockk.mockk
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull

class CloudSyncViewModelTest {

  private val scope = TestScope()
  private val cloudRepo = FakeCloudSyncViewModelRepo()
  private val backupRepo = FakeCloudBackupRepo()
  private val navigator = mockk<Navigator>(relaxed = true)

  private val viewModel = CloudSyncViewModel(
    cloudSyncRepository = cloudRepo,
    backupRepository = backupRepo,
    navigator = navigator,
    dispatcherProvider = DispatcherProvider(scope.coroutineContext, scope.coroutineContext, scope.coroutineContext),
  )

  private fun TestScope.stateFlow() = backgroundScope.launchMolecule(RecompositionMode.Immediate) {
    viewModel.viewState()
  }

  @Test
  fun `webdav save and test prompts restore when remote backup exists on fresh device`() = scope.runTest {
    val existing = CloudBackupItem("latest", true, "最新备份", 1_700_000_000_000L, "OldPhone", "12 本书")
    cloudRepo.testWebDavResult = CloudConnectionResult.Success(existing, "连接成功")

    stateFlow().test {
      awaitItem()
      viewModel.onWebDavUrlChange("https://dav.example.com/dav/")
      viewModel.onWebDavUsernameChange("user")
      viewModel.onWebDavPasswordChange("pass")
      viewModel.onSaveAndTestWebDav()

      var state = awaitItem()
      while (state.isBusy || state.remoteFoundPrompt == null) {
        state = awaitItem()
      }
      assertEquals("OldPhone", state.remoteFoundPrompt.item.deviceName)
    }
  }

  @Test
  fun `pocketbase mfa otp flow signs in and clears password field`() = scope.runTest {
    cloudRepo.loginPbResult = PocketBaseAuthResult.OtpRequired("mfa_1", "otp_1", "me@example.com")
    cloudRepo.verifyOtpResult = PocketBaseAuthResult.Success("me@example.com", "user_1", null)

    stateFlow().test {
      awaitItem()
      viewModel.onSelectChannel(CloudSyncChannel.POCKETBASE)
      viewModel.onPbUrlChange("https://pb.example.com")
      viewModel.onPbEmailChange("me@example.com")
      viewModel.onPbPasswordChange("my-secret")
      viewModel.onLoginPocketBase()

      var state = awaitItem()
      while (state.pendingOtp == null || state.isBusy) {
        state = awaitItem()
      }
      assertEquals("mfa_1", state.pendingOtp.mfaId)

      viewModel.onOtpCodeChange("123456")
      viewModel.onConfirmPocketBaseOtp()

      state = awaitItem()
      while (state.pendingOtp != null || state.isBusy) {
        state = awaitItem()
      }
      assertEquals("", state.pbPassword)
      assertEquals(true, state.pbLoggedIn)
    }
  }

  @Test
  fun `remote history selection restores chosen backup and acknowledges initial sync`() = scope.runTest {
    cloudRepo.statusFlow.value = CloudSyncStatus(
      activeChannel = CloudSyncChannel.WEBDAV,
      webDavConfig = WebDavConfig("https://dav.example.com", "u", "p"),
    )
    cloudRepo.remoteList = listOf(
      CloudBackupItem("latest", true, "最新备份", 2000L, "PhoneA", "10 本书", remotePath = "tingyu-backup-latest.json"),
      CloudBackupItem("daily-2026-12-29", false, "2026-12-29", 1000L, "PhoneA", "9 本书", remotePath = "tingyu-backup-2026-12-29.json"),
    )

    stateFlow().test {
      awaitItem()
      viewModel.onOpenRemoteHistory()

      var state = awaitItem()
      while (state.historySheet == null || state.isBusy) {
        state = awaitItem()
      }
      assertNotNull(state.historySheet)

      viewModel.onSelectHistoryItem("daily-2026-12-29")
      viewModel.onSelectRestoreMode(BackupRestoreMode.MERGE)
      viewModel.onConfirmRestoreSelected()

      state = awaitItem()
      while (state.historySheet != null || state.isBusy) {
        state = awaitItem()
      }
      assertNull(state.historySheet)
      assertEquals(1, backupRepo.restoreCalls)
      assertEquals(BackupRestoreMode.MERGE, backupRepo.lastMode)
      assertEquals(1, cloudRepo.acknowledgedCalls)
    }
  }
}

private class FakeCloudSyncViewModelRepo : CloudSyncRepository {
  val statusFlow = MutableStateFlow(CloudSyncStatus())
  override val status: StateFlow<CloudSyncStatus> = statusFlow

  var testWebDavResult: CloudConnectionResult = CloudConnectionResult.Success(null, "ok")
  var loginPbResult: PocketBaseAuthResult = PocketBaseAuthResult.Success("me@example.com", "u1", null)
  var verifyOtpResult: PocketBaseAuthResult = PocketBaseAuthResult.Success("me@example.com", "u1", null)
  var remoteList: List<CloudBackupItem> = emptyList()
  var acknowledgedCalls: Int = 0

  override suspend fun selectChannel(channel: CloudSyncChannel) {
    statusFlow.value = statusFlow.value.copy(activeChannel = channel)
  }

  override suspend fun saveWebDavConfig(serverUrl: String, username: String, password: String, remoteFolder: String) {
    statusFlow.value = statusFlow.value.copy(
      activeChannel = CloudSyncChannel.WEBDAV,
      webDavConfig = WebDavConfig(serverUrl, username, password, remoteFolder),
    )
  }

  override suspend fun testWebDavConnection(): CloudConnectionResult = testWebDavResult

  override suspend fun savePocketBaseConfig(serverUrl: String, collectionName: String, email: String) {
    statusFlow.value = statusFlow.value.copy(
      activeChannel = CloudSyncChannel.POCKETBASE,
      pocketBaseConfig = statusFlow.value.pocketBaseConfig.copy(
        serverUrl = serverUrl,
        collectionName = collectionName,
        email = email,
      ),
    )
  }

  override suspend fun loginPocketBase(serverUrl: String, collectionName: String, email: String, password: String): PocketBaseAuthResult {
    savePocketBaseConfig(serverUrl, collectionName, email)
    if (loginPbResult is PocketBaseAuthResult.Success) {
      statusFlow.value = statusFlow.value.copy(
        pocketBaseConfig = PocketBaseConfig(serverUrl, collectionName, email, "tok", "u1"),
      )
    }
    return loginPbResult
  }

  override suspend fun verifyPocketBaseOtp(mfaId: String, otpId: String, code: String): PocketBaseAuthResult {
    if (verifyOtpResult is PocketBaseAuthResult.Success) {
      statusFlow.value = statusFlow.value.copy(
        pocketBaseConfig = statusFlow.value.pocketBaseConfig.copy(authToken = "tok", userId = "u1"),
      )
    }
    return verifyOtpResult
  }

  override suspend fun logoutPocketBase() {
    statusFlow.value = statusFlow.value.copy(
      pocketBaseConfig = statusFlow.value.pocketBaseConfig.copy(authToken = "", userId = ""),
    )
  }

  override suspend fun testPocketBaseConnection(): CloudConnectionResult = CloudConnectionResult.Success(null, "ok")

  override suspend fun syncNow(forceUpload: Boolean): Result<CloudSyncOutcome> =
    Result.success(CloudSyncOutcome(uploaded = true, mergedFromCloud = false, skippedUnchanged = false))

  override suspend fun uploadBackupNow(force: Boolean): Result<CloudSyncOutcome> = syncNow(force)

  override suspend fun listRemoteBackups(): Result<List<CloudBackupItem>> = Result.success(remoteList)

  override suspend fun downloadRemoteSnapshot(item: CloudBackupItem): Result<ClioBackupSnapshot> =
    Result.success(ClioBackupSnapshot())

  override suspend fun markInitialSyncAcknowledged(exportedAtEpochMs: Long, summary: String) {
    acknowledgedCalls++
    statusFlow.value = statusFlow.value.copy(hasSyncedOnce = true)
  }

  override suspend fun updateAutoBackupConfig(transform: (AutoBackupConfig) -> AutoBackupConfig) {
    statusFlow.value = statusFlow.value.copy(autoBackupConfig = transform(statusFlow.value.autoBackupConfig))
  }
}

private class FakeCloudBackupRepo : BackupRepository {
  var restoreCalls = 0
  var lastMode: BackupRestoreMode? = null

  override suspend fun createSnapshot(): ClioBackupSnapshot = ClioBackupSnapshot()
  override suspend fun exportBackup(): BackupExportResult = BackupExportResult("{}", 0, 0, 0, 0)
  override fun parseSnapshot(json: String): Result<ClioBackupSnapshot> = Result.success(ClioBackupSnapshot())
  override fun previewSnapshot(snapshot: ClioBackupSnapshot): BackupPreviewInfo =
    BackupPreviewInfo(1, 0L, 0, 0, 0, 0, 0L)
  override suspend fun restoreSnapshot(snapshot: ClioBackupSnapshot, mode: BackupRestoreMode): BackupRestoreResult {
    restoreCalls++
    lastMode = mode
    return BackupRestoreResult(1, 0, 2, 3, 4, true)
  }
  override fun suggestedBackupFileName(epochMs: Long): String = "tingyu-backup.json"
}
