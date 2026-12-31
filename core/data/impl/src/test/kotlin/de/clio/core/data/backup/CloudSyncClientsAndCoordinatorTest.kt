package de.clio.core.data.backup

import de.clio.core.common.DispatcherProvider
import de.clio.core.data.repo.CloudSyncRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.Json
import okhttp3.Interceptor
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Request
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import okio.Buffer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Clock
import java.time.Instant
import java.time.ZoneOffset

class CloudSyncClientsAndCoordinatorTest {

  private val json = Json {
    ignoreUnknownKeys = true
    encodeDefaults = true
  }

  @Test
  fun snapshotFingerprintIgnoresVolatileMetadataAndDetectsDataChanges() {
    val snap1 = ClioBackupSnapshot(
      exportedAtEpochMs = 1_000L,
      appVersion = "1.1.0",
      deviceName = "PhoneA",
      books = listOf(BookBackupEntry(title = "书一", positionInChapterMs = 12_000L)),
    )
    val snap2 = snap1.copy(
      exportedAtEpochMs = 9_999L,
      appVersion = "1.2.0",
      deviceName = "PhoneB",
    )
    val snap3 = snap1.copy(
      books = listOf(BookBackupEntry(title = "书一", positionInChapterMs = 25_000L)),
    )

    assertEquals(SnapshotFingerprint.compute(snap1), SnapshotFingerprint.compute(snap2))
    assertNotEquals(SnapshotFingerprint.compute(snap1), SnapshotFingerprint.compute(snap3))
  }

  @Test
  fun webDavClientUploadsLatestDailyAndPrunesOldDailyArchives() = runTest {
    val recordedRequests = mutableListOf<Pair<String, String>>()
    val client = buildMockClient { req ->
      recordedRequests += req.method to req.url.encodedPath
      when {
        req.method == "MKCOL" -> jsonResponse(req, 201, "")
        req.method == "PUT" -> jsonResponse(req, 201, "")
        req.method == "PROPFIND" -> {
          val xml = """
            <?xml version="1.0" encoding="utf-8"?>
            <d:multistatus xmlns:d="DAV:">
              <d:response><d:href>/dav/TingYuBackup/tingyu-backup-latest.json</d:href></d:response>
              <d:response><d:href>/dav/TingYuBackup/tingyu-backup-2026-12-30.json</d:href></d:response>
              <d:response><d:href>/dav/TingYuBackup/tingyu-backup-2026-12-29.json</d:href></d:response>
              <d:response><d:href>/dav/TingYuBackup/tingyu-backup-2026-12-28.json</d:href></d:response>
              <d:response><d:href>/dav/TingYuBackup/tingyu-backup-2026-12-27.json</d:href></d:response>
              <d:response><d:href>/dav/TingYuBackup/tingyu-backup-2026-12-26.json</d:href></d:response>
              <d:response><d:href>/dav/TingYuBackup/tingyu-backup-2026-12-25.json</d:href></d:response>
            </d:multistatus>
          """.trimIndent()
          xmlResponse(req, 207, xml)
        }
        req.method == "DELETE" -> jsonResponse(req, 204, "")
        else -> jsonResponse(req, 404, "")
      }
    }

    val webDav = WebDavSyncClient(CloudHttpClientProvider(client))
    val config = WebDavConfig(
      serverUrl = "https://dav.example.com/dav",
      username = "u",
      password = "p",
      remoteFolder = "TingYuBackup",
    )
    val result = webDav.uploadSnapshot(
      config = config,
      snapshotJson = """{"schemaVersion":1}""",
      dailyDate = "2026-12-30",
      maxDailyBackups = 5,
    )

    assertTrue(result.isSuccess)
    assertTrue(recordedRequests.any { it == ("PUT" to "/dav/TingYuBackup/tingyu-backup-latest.json") })
    assertTrue(recordedRequests.any { it == ("PUT" to "/dav/TingYuBackup/tingyu-backup-2026-12-30.json") })
    assertTrue(recordedRequests.any { it == ("DELETE" to "/dav/TingYuBackup/tingyu-backup-2026-12-25.json") })
    assertFalse(recordedRequests.any { it == ("DELETE" to "/dav/TingYuBackup/tingyu-backup-2026-12-26.json") })
  }

  @Test
  fun webDavTestConnectionMaps401ToFriendlyChinese() = runTest {
    val client = buildMockClient { req -> jsonResponse(req, 401, "Unauthorized") }
    val webDav = WebDavSyncClient(CloudHttpClientProvider(client))
    val res = webDav.testConnection(
      config = WebDavConfig("https://dav.example.com/dav", "u", "wrong", "TingYuBackup"),
      parseSnapshot = { Result.success(ClioBackupSnapshot()) },
    )
    assertTrue(res is CloudConnectionResult.Failure)
    assertTrue((res as CloudConnectionResult.Failure).message.contains("密码"))
  }

  @Test
  fun pocketBaseClientHandlesMfaOtpLoginFlow() = runTest {
    val bodies = mutableListOf<String>()
    val client = buildMockClient { req ->
      bodies += req.readBodyString()
      when (req.url.encodedPath) {
        "/api/collections/users/auth-with-password" ->
          jsonResponse(req, 401, """{"mfaId":"mfa_123","message":"MFA required"}""")
        "/api/collections/users/request-otp" ->
          jsonResponse(req, 200, """{"otpId":"otp_456"}""")
        "/api/collections/users/auth-with-otp" ->
          jsonResponse(req, 200, """{"token":"jwt_789","record":{"id":"user_1","email":"me@example.com"}}""")
        else -> jsonResponse(req, 404, "{}")
      }
    }

    val pb = PocketBaseSyncClient(CloudHttpClientProvider(client))
    val step1 = pb.authWithPassword("https://pb.example.com", "me@example.com", "secret")
    assertTrue(step1 is PocketBaseSyncClient.AuthStepResult.MfaOtpRequired)
    val otpReq = step1 as PocketBaseSyncClient.AuthStepResult.MfaOtpRequired
    assertEquals("mfa_123", otpReq.mfaId)
    assertEquals("otp_456", otpReq.otpId)

    val step2 = pb.authWithOtp("https://pb.example.com", otpReq.mfaId, otpReq.otpId, "654321", "me@example.com")
    assertTrue(step2 is PocketBaseSyncClient.AuthStepResult.Authenticated)
    val auth = step2 as PocketBaseSyncClient.AuthStepResult.Authenticated
    assertEquals("jwt_789", auth.token)
    assertEquals("user_1", auth.userId)
    assertTrue(bodies.last().contains("654321"))
  }

  @Test
  fun pocketBaseClientParsesBothJsonObjectAndStringSnapshotFields() = runTest {
    val client = buildMockClient { req ->
      when (req.url.encodedPath) {
        "/api/collections/tingyu_backups/records/rec_obj" ->
          jsonResponse(req, 200, """{"id":"rec_obj","snapshot_json":{"schemaVersion":1,"books":[]}}""")
        "/api/collections/tingyu_backups/records/rec_str" ->
          jsonResponse(req, 200, """{"id":"rec_str","snapshot_json":"{\"schemaVersion\":1,\"books\":[]}"}""")
        else -> jsonResponse(req, 404, "{}")
      }
    }
    val pb = PocketBaseSyncClient(CloudHttpClientProvider(client))
    val cfg = PocketBaseConfig("https://pb.example.com", "tingyu_backups", "a@b.com", "tok", "u1")

    val objJson = pb.fetchRecordSnapshotJson(cfg, "rec_obj").getOrThrow()
    val strJson = pb.fetchRecordSnapshotJson(cfg, "rec_str").getOrThrow()
    assertEquals(1, json.decodeFromString(ClioBackupSnapshot.serializer(), objJson).schemaVersion)
    assertEquals(1, json.decodeFromString(ClioBackupSnapshot.serializer(), strJson).schemaVersion)
  }

  @Test
  fun autoBackupCoordinatorRespectsWifiCooldownAndAntiClobberGuardrail() = runTest {
    val dispatcher = StandardTestDispatcher(testScheduler)
    val fakeRepo = FakeCloudSyncRepo()
    val fakeNet = FakeNetChecker(online = true, wifi = false)
    val clock = Clock.fixed(Instant.parse("2026-12-30T12:00:00Z"), ZoneOffset.UTC)

    val coordinator = CloudAutoBackupCoordinatorImpl(
      cloudSyncRepository = fakeRepo,
      connectivityChecker = fakeNet,
      clock = clock,
      dispatcherProvider = DispatcherProvider(dispatcher, dispatcher, dispatcher),
    )

    // 1. Wi-Fi only enabled but currently on cellular -> skipped
    fakeRepo.statusFlow.value = CloudSyncStatus(
      activeChannel = CloudSyncChannel.WEBDAV,
      webDavConfig = WebDavConfig("https://dav.example.com", "u", "p"),
      autoBackupConfig = AutoBackupConfig(enabled = true, wifiOnly = true),
      hasSyncedOnce = true,
    )
    assertFalse(coordinator.runAutoBackupIfDue(AutoBackupTrigger.LISTENING_PAUSED))
    assertEquals(0, fakeRepo.syncCalls)

    // 2. Uninitialized device (hasSyncedOnce = false) while remote already has backup -> blocked!
    fakeNet.wifi = true
    fakeRepo.remoteBackups = listOf(
      CloudBackupItem("latest", true, "最新备份", 1_700_000_000_000L, "OldPhone", "10 本书"),
    )
    fakeRepo.statusFlow.value = fakeRepo.statusFlow.value.copy(hasSyncedOnce = false)
    assertFalse(coordinator.runAutoBackupIfDue(AutoBackupTrigger.LISTENING_PAUSED))
    assertEquals(0, fakeRepo.syncCalls)

    // 3. After device synced once -> runs and records success
    fakeRepo.statusFlow.value = fakeRepo.statusFlow.value.copy(hasSyncedOnce = true)
    assertTrue(coordinator.runAutoBackupIfDue(AutoBackupTrigger.LISTENING_PAUSED))
    assertEquals(1, fakeRepo.syncCalls)
    assertEquals(clock.millis(), fakeRepo.statusFlow.value.autoBackupConfig.lastSuccessAtEpochMs)

    // 4. Within 15-minute cooldown -> skipped
    assertFalse(coordinator.runAutoBackupIfDue(AutoBackupTrigger.LISTENING_PAUSED))
    assertEquals(1, fakeRepo.syncCalls)
  }

  @Test
  fun preserveUnmatchedRemoteEntriesKeepsOffShelfBooksAndBookmarks() {
    val local = ClioBackupSnapshot(
      books = listOf(
        BookBackupEntry(title = "晚明", author = "柯山梦", positionInChapterMs = 50_000L, lastPlayedAtEpochMs = 5_000L),
      ),
      bookmarks = listOf(
        BookmarkBackupEntry(bookTitle = "晚明", bookAuthor = "柯山梦", chapterIndex = 0, timeMs = 50_000L, title = "本机书签"),
      ),
    )
    val remote = ClioBackupSnapshot(
      books = listOf(
        BookBackupEntry(title = "晚明", author = "柯山梦", positionInChapterMs = 10_000L, lastPlayedAtEpochMs = 1_000L),
        BookBackupEntry(title = "三体", author = "刘慈欣", positionInChapterMs = 88_000L, lastPlayedAtEpochMs = 3_000L),
      ),
      bookmarks = listOf(
        BookmarkBackupEntry(bookTitle = "晚明", bookAuthor = "柯山梦", chapterIndex = 0, timeMs = 10_000L, title = "旧书签"),
        BookmarkBackupEntry(bookTitle = "三体", bookAuthor = "刘慈欣", chapterIndex = 2, timeMs = 88_000L, title = "离架书签"),
      ),
    )

    val merged = CloudSyncRepositoryImpl.preserveUnmatchedRemoteEntries(local, remote)
    assertEquals(listOf("晚明", "三体"), merged.books.map { it.title })
    assertEquals(50_000L, merged.books.first { it.title == "晚明" }.positionInChapterMs)
    assertEquals(88_000L, merged.books.first { it.title == "三体" }.positionInChapterMs)
    assertEquals(listOf("本机书签", "离架书签"), merged.bookmarks.map { it.title })
  }

  private fun buildMockClient(handler: (Request) -> Response): OkHttpClient {
    return OkHttpClient.Builder()
      .addInterceptor(Interceptor { chain -> handler(chain.request()) })
      .build()
  }

  private fun jsonResponse(request: Request, code: Int, body: String): Response {
    return Response.Builder()
      .request(request)
      .protocol(Protocol.HTTP_1_1)
      .code(code)
      .message("OK")
      .body(body.toResponseBody("application/json; charset=utf-8".toMediaType()))
      .build()
  }

  private fun xmlResponse(request: Request, code: Int, body: String): Response {
    return Response.Builder()
      .request(request)
      .protocol(Protocol.HTTP_1_1)
      .code(code)
      .message("Multi-Status")
      .body(body.toResponseBody("application/xml; charset=utf-8".toMediaType()))
      .build()
  }

  private fun Request.readBodyString(): String {
    val sink = Buffer()
    body?.writeTo(sink)
    return sink.readUtf8()
  }
}

private class FakeNetChecker(
  var online: Boolean,
  var wifi: Boolean,
) : NetworkConnectivityChecker {
  override fun isOnline(): Boolean = online
  override fun isWifiConnected(): Boolean = wifi
}

private class FakeCloudSyncRepo : CloudSyncRepository {
  val statusFlow = MutableStateFlow(CloudSyncStatus())
  override val status: StateFlow<CloudSyncStatus> = statusFlow
  var remoteBackups: List<CloudBackupItem> = emptyList()
  var syncCalls: Int = 0

  override suspend fun selectChannel(channel: CloudSyncChannel) {}
  override suspend fun saveWebDavConfig(serverUrl: String, username: String, password: String, remoteFolder: String) {}
  override suspend fun testWebDavConnection(): CloudConnectionResult = CloudConnectionResult.Success(null, "ok")
  override suspend fun savePocketBaseConfig(serverUrl: String, collectionName: String, email: String) {}
  override suspend fun loginPocketBase(serverUrl: String, collectionName: String, email: String, password: String): PocketBaseAuthResult =
    PocketBaseAuthResult.Failure("not used")
  override suspend fun verifyPocketBaseOtp(mfaId: String, otpId: String, code: String): PocketBaseAuthResult =
    PocketBaseAuthResult.Failure("not used")
  override suspend fun logoutPocketBase() {}
  override suspend fun testPocketBaseConnection(): CloudConnectionResult = CloudConnectionResult.Success(null, "ok")
  override suspend fun syncNow(forceUpload: Boolean): Result<CloudSyncOutcome> {
    syncCalls++
    return Result.success(CloudSyncOutcome(uploaded = true, mergedFromCloud = false, skippedUnchanged = false))
  }
  override suspend fun uploadBackupNow(force: Boolean): Result<CloudSyncOutcome> = syncNow(force)
  override suspend fun listRemoteBackups(): Result<List<CloudBackupItem>> = Result.success(remoteBackups)
  override suspend fun downloadRemoteSnapshot(item: CloudBackupItem): Result<ClioBackupSnapshot> =
    Result.success(ClioBackupSnapshot())
  override suspend fun markInitialSyncAcknowledged(exportedAtEpochMs: Long, summary: String) {}
  override suspend fun updateAutoBackupConfig(transform: (AutoBackupConfig) -> AutoBackupConfig) {
    statusFlow.value = statusFlow.value.copy(autoBackupConfig = transform(statusFlow.value.autoBackupConfig))
  }
}
