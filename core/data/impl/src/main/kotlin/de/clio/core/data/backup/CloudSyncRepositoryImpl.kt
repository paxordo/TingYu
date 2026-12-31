package de.clio.core.data.backup

import androidx.datastore.core.DataStore
import de.clio.core.common.AppLocaleHelper
import de.clio.core.common.DispatcherProvider
import de.clio.core.common.MainScope
import de.clio.core.data.repo.BackupRepository
import de.clio.core.data.repo.CloudSyncRepository
import de.clio.core.data.store.CloudSyncStateStore
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.ContributesBinding
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.json.Json
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

@ContributesBinding(AppScope::class)
@SingleIn(AppScope::class)
@Inject
public class CloudSyncRepositoryImpl(
  @CloudSyncStateStore
  private val cloudSyncStateStore: DataStore<CloudSyncStatus>,
  private val backupRepository: BackupRepository,
  private val webDavClient: WebDavSyncClient,
  private val pocketBaseClient: PocketBaseSyncClient,
  private val secretCipher: CloudSecretCipher,
  dispatcherProvider: DispatcherProvider = DispatcherProvider(),
) : CloudSyncRepository {

  private val scope: CoroutineScope = MainScope(dispatcherProvider)
  private val syncMutex = Mutex()
  private val dailyFormatter = DateTimeFormatter.ofPattern("yyyy-MM-dd")
  private val snapshotJson = Json {
    prettyPrint = true
    ignoreUnknownKeys = true
    encodeDefaults = true
  }

  override val status: StateFlow<CloudSyncStatus> = cloudSyncStateStore.data
    .map { decryptSecrets(it) }
    .stateIn(scope, SharingStarted.Eagerly, CloudSyncStatus())

  override suspend fun selectChannel(channel: CloudSyncChannel) {
    updateEncryptedState { current ->
      val channelChanged = current.activeChannel != channel
      current.copy(
        activeChannel = channel,
        hasSyncedOnce = if (channelChanged) false else current.hasSyncedOnce,
        lastSyncError = null,
      )
    }
  }

  override suspend fun saveWebDavConfig(
    serverUrl: String,
    username: String,
    password: String,
    remoteFolder: String,
  ) {
    updateEncryptedState { current ->
      val normalizedUrl = serverUrl.trim()
      val normalizedUser = username.trim()
      val normalizedFolder = remoteFolder.trim()
      val endpointChanged = current.webDavConfig.serverUrl != normalizedUrl ||
        current.webDavConfig.username != normalizedUser ||
        current.webDavConfig.remoteFolder != normalizedFolder
      current.copy(
        activeChannel = CloudSyncChannel.WEBDAV,
        webDavConfig = WebDavConfig(
          serverUrl = normalizedUrl,
          username = normalizedUser,
          password = password,
          remoteFolder = normalizedFolder,
        ),
        hasSyncedOnce = if (endpointChanged) false else current.hasSyncedOnce,
        lastSyncError = null,
      )
    }
  }

  override suspend fun testWebDavConnection(): CloudConnectionResult {
    val current = currentDecryptedState()
    return webDavClient.testConnection(
      config = current.webDavConfig,
      parseSnapshot = backupRepository::parseSnapshot,
    )
  }

  override suspend fun savePocketBaseConfig(
    serverUrl: String,
    collectionName: String,
    email: String,
  ) {
    updateEncryptedState { current ->
      val normalizedUrl = serverUrl.trim()
      val normalizedCollection = collectionName.trim().ifBlank { PocketBaseConfig.DEFAULT_COLLECTION }
      val normalizedEmail = email.trim()
      val serverChanged = current.pocketBaseConfig.serverUrl != normalizedUrl ||
        current.pocketBaseConfig.email != normalizedEmail
      current.copy(
        activeChannel = CloudSyncChannel.POCKETBASE,
        pocketBaseConfig = current.pocketBaseConfig.copy(
          serverUrl = normalizedUrl,
          collectionName = normalizedCollection,
          email = normalizedEmail,
          authToken = if (serverChanged) "" else current.pocketBaseConfig.authToken,
          userId = if (serverChanged) "" else current.pocketBaseConfig.userId,
        ),
        hasSyncedOnce = if (serverChanged) false else current.hasSyncedOnce,
        lastSyncError = null,
      )
    }
  }

  override suspend fun loginPocketBase(
    serverUrl: String,
    collectionName: String,
    email: String,
    password: String,
  ): PocketBaseAuthResult {
    val normalizedUrl = serverUrl.trim()
    val normalizedCollection = collectionName.trim().ifBlank { PocketBaseConfig.DEFAULT_COLLECTION }
    val normalizedEmail = email.trim()

    savePocketBaseConfig(normalizedUrl, normalizedCollection, normalizedEmail)

    return when (val step = pocketBaseClient.authWithPassword(normalizedUrl, normalizedEmail, password)) {
      is PocketBaseSyncClient.AuthStepResult.Authenticated -> {
        completePocketBaseLogin(
          serverUrl = normalizedUrl,
          collectionName = normalizedCollection,
          email = step.email,
          userId = step.userId,
          token = step.token,
        )
      }
      is PocketBaseSyncClient.AuthStepResult.MfaOtpRequired -> {
        PocketBaseAuthResult.OtpRequired(
          mfaId = step.mfaId,
          otpId = step.otpId,
          email = step.email,
        )
      }
      is PocketBaseSyncClient.AuthStepResult.Failure -> {
        PocketBaseAuthResult.Failure(step.message)
      }
    }
  }

  override suspend fun verifyPocketBaseOtp(
    mfaId: String,
    otpId: String,
    code: String,
  ): PocketBaseAuthResult {
    val current = currentDecryptedState().pocketBaseConfig
    return when (
      val step = pocketBaseClient.authWithOtp(
        serverUrl = current.serverUrl,
        mfaId = mfaId,
        otpId = otpId,
        code = code,
        fallbackEmail = current.email,
      )
    ) {
      is PocketBaseSyncClient.AuthStepResult.Authenticated -> {
        completePocketBaseLogin(
          serverUrl = current.serverUrl,
          collectionName = current.collectionName,
          email = step.email,
          userId = step.userId,
          token = step.token,
        )
      }
      is PocketBaseSyncClient.AuthStepResult.MfaOtpRequired -> {
        PocketBaseAuthResult.Failure(
          AppLocaleHelper.pick("验证未完成，请重新登录", "Verification incomplete, please sign in again"),
        )
      }
      is PocketBaseSyncClient.AuthStepResult.Failure -> {
        PocketBaseAuthResult.Failure(step.message)
      }
    }
  }

  override suspend fun logoutPocketBase() {
    updateEncryptedState { current ->
      current.copy(
        pocketBaseConfig = current.pocketBaseConfig.copy(
          authToken = "",
          userId = "",
        ),
        hasSyncedOnce = false,
        lastSyncError = null,
      )
    }
  }

  override suspend fun testPocketBaseConnection(): CloudConnectionResult {
    val current = currentDecryptedState()
    if (!current.pocketBaseConfig.isLoggedIn) {
      return CloudConnectionResult.Failure(
        AppLocaleHelper.pick("请先登录 PocketBase 账号", "Please sign in to your PocketBase account first"),
      )
    }
    val refreshed = refreshPocketBaseIfNeeded(current.pocketBaseConfig)
      .getOrElse {
        return CloudConnectionResult.Failure(
          it.message ?: AppLocaleHelper.pick("登录已过期，请重新登录", "Session expired, please sign in again"),
        )
      }
    val listResult = pocketBaseClient.listBackups(refreshed)
    return listResult.fold(
      onSuccess = { items ->
        val latest = items.firstOrNull { it.isLatest } ?: items.firstOrNull()
        CloudConnectionResult.Success(
          existingRemoteBackup = latest,
          message = AppLocaleHelper.pick("连接成功，数据表可正常读写", "Connected — collection is ready"),
        )
      },
      onFailure = { err ->
        CloudConnectionResult.Failure(
          err.message ?: AppLocaleHelper.pick(
            "连接失败，请检查服务地址与表配置",
            "Connection failed, please check server URL and collection settings",
          ),
        )
      },
    )
  }

  override suspend fun syncNow(forceUpload: Boolean): Result<CloudSyncOutcome> = syncMutex.withLock {
    val state = currentDecryptedState()
    if (!state.isActiveChannelReady) {
      return@withLock Result.failure(
        IllegalStateException(
          AppLocaleHelper.pick("请先在云端同步页完成通道配置", "Please configure a cloud sync channel first"),
        ),
      )
    }

    runCatching {
      val localBefore = backupRepository.createSnapshot()
      val localHashBefore = SnapshotFingerprint.compute(localBefore)

      var mergedFromCloud = false
      var restoreResult: BackupRestoreResult? = null
      var remoteHash: String? = null
      var remoteSnapshot: ClioBackupSnapshot? = null

      val remoteLatestItem = fetchLatestBackupItemInternal(state)
      if (remoteLatestItem != null) {
        remoteSnapshot = downloadRemoteSnapshotInternal(state, remoteLatestItem).getOrNull()
        val downloaded = remoteSnapshot
        if (downloaded != null) {
          remoteHash = SnapshotFingerprint.compute(downloaded)
          val remoteHasNewData = remoteHash != localHashBefore &&
            (!state.hasSyncedOnce || remoteHash != state.lastSyncHash)
          if (remoteHasNewData) {
            restoreResult = backupRepository.restoreSnapshot(downloaded, BackupRestoreMode.MERGE)
            mergedFromCloud = true
          }
        }
      }

      val localAfterRaw = if (mergedFromCloud) backupRepository.createSnapshot() else localBefore
      val localAfter = preserveUnmatchedRemoteEntries(localAfterRaw, remoteSnapshot)
      val localHashAfter = SnapshotFingerprint.compute(localAfter)
      val summary = SnapshotFingerprint.formatSummary(localAfter)

      val shouldUpload = forceUpload || remoteHash == null || remoteHash != localHashAfter
      if (shouldUpload) {
        val encoded = snapshotJson.encodeToString(ClioBackupSnapshot.serializer(), localAfter)
        val dailyDate = formatDailyDate(localAfter.exportedAtEpochMs)
        uploadInternal(
          state = currentDecryptedState(),
          snapshot = localAfter,
          snapshotJsonString = encoded,
          contentHash = localHashAfter,
          summary = summary,
          dailyDate = dailyDate,
        ).getOrThrow()
      }

      val syncedAt = System.currentTimeMillis()
      updateEncryptedState { current ->
        current.copy(
          lastSyncAtEpochMs = syncedAt,
          lastSyncSummary = summary,
          lastSyncHash = localHashAfter,
          hasSyncedOnce = true,
          lastSyncError = null,
        )
      }

      CloudSyncOutcome(
        uploaded = shouldUpload,
        mergedFromCloud = mergedFromCloud,
        skippedUnchanged = !shouldUpload && !mergedFromCloud,
        matchedBooks = restoreResult?.matchedBooks ?: 0,
        unmatchedBooks = restoreResult?.unmatchedBooks ?: 0,
        restoredBookmarks = restoreResult?.restoredBookmarks ?: 0,
        restoredStats = (restoreResult?.restoredDailyStats ?: 0) + (restoreResult?.restoredHourlyStats ?: 0),
        summary = summary,
        exportedAtEpochMs = syncedAt,
      )
    }.onFailure { err ->
      updateEncryptedState { current ->
        current.copy(lastSyncError = err.message ?: AppLocaleHelper.pick("同步失败", "Sync failed"))
      }
    }
  }

  override suspend fun uploadBackupNow(force: Boolean): Result<CloudSyncOutcome> = syncMutex.withLock {
    val state = currentDecryptedState()
    if (!state.isActiveChannelReady) {
      return@withLock Result.failure(
        IllegalStateException(
          AppLocaleHelper.pick("请先在云端同步页完成通道配置", "Please configure a cloud sync channel first"),
        ),
      )
    }
    runCatching {
      val snapshot = backupRepository.createSnapshot()
      val hash = SnapshotFingerprint.compute(snapshot)
      val summary = SnapshotFingerprint.formatSummary(snapshot)
      if (!force && state.hasSyncedOnce && state.lastSyncHash == hash) {
        return@runCatching CloudSyncOutcome(
          uploaded = false,
          mergedFromCloud = false,
          skippedUnchanged = true,
          summary = summary,
          exportedAtEpochMs = state.lastSyncAtEpochMs,
        )
      }
      val encoded = snapshotJson.encodeToString(ClioBackupSnapshot.serializer(), snapshot)
      val dailyDate = formatDailyDate(snapshot.exportedAtEpochMs)
      uploadInternal(
        state = state,
        snapshot = snapshot,
        snapshotJsonString = encoded,
        contentHash = hash,
        summary = summary,
        dailyDate = dailyDate,
      ).getOrThrow()

      val syncedAt = System.currentTimeMillis()
      updateEncryptedState { current ->
        current.copy(
          lastSyncAtEpochMs = syncedAt,
          lastSyncSummary = summary,
          lastSyncHash = hash,
          hasSyncedOnce = true,
          lastSyncError = null,
        )
      }

      CloudSyncOutcome(
        uploaded = true,
        mergedFromCloud = false,
        skippedUnchanged = false,
        summary = summary,
        exportedAtEpochMs = syncedAt,
      )
    }.onFailure { err ->
      updateEncryptedState { current ->
        current.copy(lastSyncError = err.message ?: AppLocaleHelper.pick("上传失败", "Upload failed"))
      }
    }
  }

  override suspend fun listRemoteBackups(): Result<List<CloudBackupItem>> {
    val state = currentDecryptedState()
    return when (state.activeChannel) {
      CloudSyncChannel.WEBDAV -> {
        if (!state.webDavConfig.isConfigured) {
          Result.failure(
            IllegalStateException(
              AppLocaleHelper.pick("请先配置 WebDAV 服务器", "Please configure your WebDAV server first"),
            ),
          )
        } else {
          webDavClient.listBackups(state.webDavConfig, backupRepository::parseSnapshot)
        }
      }
      CloudSyncChannel.POCKETBASE -> {
        if (!state.pocketBaseConfig.isLoggedIn) {
          Result.failure(
            IllegalStateException(
              AppLocaleHelper.pick("请先登录 PocketBase 账号", "Please sign in to your PocketBase account first"),
            ),
          )
        } else {
          val refreshed = refreshPocketBaseIfNeeded(state.pocketBaseConfig)
            .getOrElse { return Result.failure(it) }
          pocketBaseClient.listBackups(refreshed)
        }
      }
      CloudSyncChannel.NONE -> Result.failure(
        IllegalStateException(
          AppLocaleHelper.pick("尚未配置云端通道", "Cloud sync channel not configured"),
        ),
      )
    }
  }

  override suspend fun downloadRemoteSnapshot(item: CloudBackupItem): Result<ClioBackupSnapshot> {
    val state = currentDecryptedState()
    return downloadRemoteSnapshotInternal(state, item)
  }

  override suspend fun markInitialSyncAcknowledged(
    exportedAtEpochMs: Long,
    summary: String,
  ) {
    val currentSnapshot = runCatching { backupRepository.createSnapshot() }.getOrNull()
    val currentHash = currentSnapshot?.let { SnapshotFingerprint.compute(it) }.orEmpty()
    val resolvedSummary = summary.ifBlank { currentSnapshot?.let { SnapshotFingerprint.formatSummary(it) }.orEmpty() }
    updateEncryptedState { current ->
      current.copy(
        hasSyncedOnce = true,
        lastSyncAtEpochMs = exportedAtEpochMs,
        lastSyncSummary = resolvedSummary.ifBlank { current.lastSyncSummary },
        lastSyncHash = currentHash.ifBlank { current.lastSyncHash },
        lastSyncError = null,
      )
    }
  }

  override suspend fun updateAutoBackupConfig(transform: (AutoBackupConfig) -> AutoBackupConfig) {
    updateEncryptedState { current ->
      current.copy(autoBackupConfig = transform(current.autoBackupConfig))
    }
  }

  private suspend fun completePocketBaseLogin(
    serverUrl: String,
    collectionName: String,
    email: String,
    userId: String,
    token: String,
  ): PocketBaseAuthResult {
    val newConfig = PocketBaseConfig(
      serverUrl = serverUrl,
      collectionName = collectionName,
      email = email,
      authToken = token,
      userId = userId,
    )
    updateEncryptedState { current ->
      current.copy(
        activeChannel = CloudSyncChannel.POCKETBASE,
        pocketBaseConfig = newConfig,
        hasSyncedOnce = false,
        lastSyncError = null,
      )
    }
    val listResult = pocketBaseClient.listBackups(newConfig)
    val existing = listResult.getOrNull()?.let { items ->
      items.firstOrNull { it.isLatest } ?: items.firstOrNull()
    }
    return PocketBaseAuthResult.Success(
      email = email,
      userId = userId,
      existingRemoteBackup = existing,
    )
  }

  private suspend fun refreshPocketBaseIfNeeded(config: PocketBaseConfig): Result<PocketBaseConfig> {
    val refreshed = pocketBaseClient.refreshToken(config)
    val updated = refreshed.getOrNull()
    if (updated != null && (updated.authToken != config.authToken || updated.userId != config.userId)) {
      updateEncryptedState { current ->
        current.copy(pocketBaseConfig = updated)
      }
    }
    return refreshed
  }

  private suspend fun fetchLatestBackupItemInternal(state: CloudSyncStatus): CloudBackupItem? {
    val items = when (state.activeChannel) {
      CloudSyncChannel.WEBDAV -> webDavClient.listBackups(state.webDavConfig, backupRepository::parseSnapshot).getOrNull()
      CloudSyncChannel.POCKETBASE -> {
        val refreshed = refreshPocketBaseIfNeeded(state.pocketBaseConfig).getOrNull() ?: return null
        pocketBaseClient.listBackups(refreshed).getOrNull()
      }
      CloudSyncChannel.NONE -> null
    } ?: return null
    return items.firstOrNull { it.isLatest } ?: items.firstOrNull()
  }

  private suspend fun downloadRemoteSnapshotInternal(
    state: CloudSyncStatus,
    item: CloudBackupItem,
  ): Result<ClioBackupSnapshot> {
    val jsonResult = when (state.activeChannel) {
      CloudSyncChannel.WEBDAV -> {
        val fileName = item.remotePath ?: WebDavSyncClient.LATEST_FILE_NAME
        webDavClient.downloadBackupJson(state.webDavConfig, fileName)
      }
      CloudSyncChannel.POCKETBASE -> {
        val recordId = item.recordId
          ?: return Result.failure(
            IllegalArgumentException(AppLocaleHelper.pick("缺少云端记录标识", "Missing cloud record ID")),
          )
        val refreshed = refreshPocketBaseIfNeeded(state.pocketBaseConfig)
          .getOrElse { return Result.failure(it) }
        pocketBaseClient.fetchRecordSnapshotJson(refreshed, recordId)
      }
      CloudSyncChannel.NONE -> Result.failure(
        IllegalStateException(AppLocaleHelper.pick("尚未配置云端通道", "Cloud sync channel not configured")),
      )
    }
    return jsonResult.mapCatching { raw ->
      backupRepository.parseSnapshot(raw).getOrThrow()
    }
  }

  private suspend fun uploadInternal(
    state: CloudSyncStatus,
    snapshot: ClioBackupSnapshot,
    snapshotJsonString: String,
    contentHash: String,
    summary: String,
    dailyDate: String,
  ): Result<Unit> {
    return when (state.activeChannel) {
      CloudSyncChannel.WEBDAV -> {
        webDavClient.uploadSnapshot(
          config = state.webDavConfig,
          snapshotJson = snapshotJsonString,
          dailyDate = dailyDate,
          maxDailyBackups = MAX_DAILY_BACKUPS,
        )
      }
      CloudSyncChannel.POCKETBASE -> {
        val refreshed = refreshPocketBaseIfNeeded(state.pocketBaseConfig)
          .getOrElse { return Result.failure(it) }
        pocketBaseClient.uploadSnapshot(
          config = refreshed,
          snapshot = snapshot,
          snapshotJsonString = snapshotJsonString,
          contentHash = contentHash,
          summary = summary,
          dailyDate = dailyDate,
          maxDailyBackups = MAX_DAILY_BACKUPS,
        )
      }
      CloudSyncChannel.NONE -> Result.failure(
        IllegalStateException(AppLocaleHelper.pick("尚未配置云端通道", "Cloud sync channel not configured")),
      )
    }
  }

  private suspend fun currentDecryptedState(): CloudSyncStatus {
    return decryptSecrets(cloudSyncStateStore.data.first())
  }

  private suspend fun updateEncryptedState(transform: (CloudSyncStatus) -> CloudSyncStatus) {
    cloudSyncStateStore.updateData { stored ->
      val decrypted = decryptSecrets(stored)
      encryptSecrets(transform(decrypted))
    }
  }

  private fun encryptSecrets(state: CloudSyncStatus): CloudSyncStatus {
    return state.copy(
      webDavConfig = state.webDavConfig.copy(
        password = secretCipher.encrypt(state.webDavConfig.password),
      ),
      pocketBaseConfig = state.pocketBaseConfig.copy(
        authToken = secretCipher.encrypt(state.pocketBaseConfig.authToken),
      ),
    )
  }

  private fun decryptSecrets(state: CloudSyncStatus): CloudSyncStatus {
    return state.copy(
      webDavConfig = state.webDavConfig.copy(
        password = secretCipher.decrypt(state.webDavConfig.password),
      ),
      pocketBaseConfig = state.pocketBaseConfig.copy(
        authToken = secretCipher.decrypt(state.pocketBaseConfig.authToken),
      ),
    )
  }

  private fun formatDailyDate(epochMs: Long): String {
    val safeMs = if (epochMs > 0L) epochMs else System.currentTimeMillis()
    return Instant.ofEpochMilli(safeMs).atZone(ZoneId.systemDefault()).format(dailyFormatter)
  }

  internal companion object {
    private const val MAX_DAILY_BACKUPS = 5

    internal fun preserveUnmatchedRemoteEntries(
      localSnapshot: ClioBackupSnapshot,
      remoteSnapshot: ClioBackupSnapshot?,
    ): ClioBackupSnapshot {
      if (remoteSnapshot == null) return localSnapshot

      val preservedBooks = remoteSnapshot.books.filter { remoteBook ->
        BackupSoftMatcher.matchBookEntry(
          entries = localSnapshot.books,
          title = remoteBook.title,
          author = remoteBook.author,
        ) == null
      }

      val seenBookmarkKeys = localSnapshot.bookmarks.mapTo(mutableSetOf()) { bookmarkEntryKey(it) }
      val preservedBookmarks = remoteSnapshot.bookmarks.filter { remoteBookmark ->
        val belongsToLocalBook = BackupSoftMatcher.matchBookEntry(
          entries = localSnapshot.books,
          title = remoteBookmark.bookTitle,
          author = remoteBookmark.bookAuthor,
        ) != null
        !belongsToLocalBook && seenBookmarkKeys.add(bookmarkEntryKey(remoteBookmark))
      }

      if (preservedBooks.isEmpty() && preservedBookmarks.isEmpty()) {
        return localSnapshot
      }

      return localSnapshot.copy(
        books = localSnapshot.books + preservedBooks,
        bookmarks = localSnapshot.bookmarks + preservedBookmarks,
      )
    }

    private fun bookmarkEntryKey(entry: BookmarkBackupEntry): String {
      val secBucket = entry.timeMs / 1000L
      return "${BackupSoftMatcher.normalize(entry.bookTitle)}|" +
        "${BackupSoftMatcher.normalize(entry.chapterName)}|" +
        "${entry.chapterIndex}|$secBucket|${BackupSoftMatcher.normalize(entry.title)}"
    }
  }
}
