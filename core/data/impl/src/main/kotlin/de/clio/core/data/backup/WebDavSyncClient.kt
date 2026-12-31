package de.clio.core.data.backup

import de.clio.core.common.AppLocaleHelper
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.Credentials
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.io.IOException
import java.net.SocketTimeoutException
import java.net.URLDecoder
import java.net.URLEncoder
import java.net.UnknownHostException
import java.util.concurrent.TimeUnit
import javax.net.ssl.SSLException

@SingleIn(AppScope::class)
@Inject
public class WebDavSyncClient(
  httpClientProvider: CloudHttpClientProvider,
) {

  private val httpClient: OkHttpClient = httpClientProvider.client

  internal suspend fun testConnection(
    config: WebDavConfig,
    parseSnapshot: (String) -> Result<ClioBackupSnapshot>,
  ): CloudConnectionResult = withContext(Dispatchers.IO) {
    val validated = validateConfig(config) ?: return@withContext CloudConnectionResult.Failure(
      AppLocaleHelper.pick(
        "请先完整填写服务器地址、账号与密码",
        "Please enter server URL, username, and password",
      ),
    )
    runCatching {
      val rootCheck = propfind(validated, validated.rootUrl, depth = "0")
      if (!rootCheck.isSuccessful && rootCheck.code != 207) {
        return@withContext CloudConnectionResult.Failure(mapHttpError(rootCheck.code, isRoot = true))
      }

      if (validated.folderSegments.isNotEmpty()) {
        val folderOk = ensureFolderChain(validated)
        if (!folderOk.first) {
          return@withContext CloudConnectionResult.Failure(folderOk.second)
        }
      }

      val listResult = listRemoteFileNames(validated)
      if (!listResult.isSuccess) {
        return@withContext CloudConnectionResult.Failure(
          listResult.exceptionOrNull()?.message ?: AppLocaleHelper.pick(
            "无法读取备份目录，请检查目录权限",
            "Cannot read backup folder, please check permissions",
          ),
        )
      }

      val files = listResult.getOrDefault(emptyList())
      val existingLatest = if (LATEST_FILE_NAME in files) {
        runCatching {
          val raw = downloadFile(validated, LATEST_FILE_NAME).getOrThrow()
          val snapshot = parseSnapshot(raw).getOrThrow()
          snapshotToItem(
            slotKey = SLOT_LATEST,
            isLatest = true,
            displayDate = AppLocaleHelper.pick("最新备份", "Latest backup"),
            remotePath = LATEST_FILE_NAME,
            snapshot = snapshot,
          )
        }.getOrNull()
      } else {
        null
      }

      CloudConnectionResult.Success(
        existingRemoteBackup = existingLatest,
        message = AppLocaleHelper.pick("连接成功，目录可正常读写", "Connected — backup folder is ready"),
      )
    }.getOrElse { error ->
      CloudConnectionResult.Failure(mapNetworkError(error))
    }
  }

  internal suspend fun uploadSnapshot(
    config: WebDavConfig,
    snapshotJson: String,
    dailyDate: String,
    maxDailyBackups: Int = 5,
  ): Result<Unit> = withContext(Dispatchers.IO) {
    val validated = validateConfig(config)
      ?: return@withContext Result.failure(
        IllegalArgumentException(AppLocaleHelper.pick("WebDAV 配置不完整", "Incomplete WebDAV configuration")),
      )
    runCatching {
      if (validated.folderSegments.isNotEmpty()) {
        val (ok, message) = ensureFolderChain(validated)
        if (!ok) throw FriendlyWebDavException(message)
      }
      putFile(validated, LATEST_FILE_NAME, snapshotJson).getOrThrow()
      val dailyName = "$DAILY_PREFIX$dailyDate.json"
      putFile(validated, dailyName, snapshotJson).getOrThrow()

      // Best-effort pruning of excess daily archives beyond newest maxDailyBackups.
      try {
        val fileNames = listRemoteFileNames(validated).getOrDefault(emptyList())
        val dailyFiles = fileNames
          .filter { DAILY_FILE_REGEX.matches(it) }
          .sortedDescending()
        if (dailyFiles.size > maxDailyBackups) {
          dailyFiles.drop(maxDailyBackups).forEach { staleFile ->
            deleteFile(validated, staleFile)
          }
        }
      } catch (_: Exception) {
        // Ignore pruning failure; latest & daily backup upload already succeeded.
      }
      Unit
    }.recoverCatching { error ->
      throw IOException(mapNetworkError(error), error)
    }
  }

  internal suspend fun listBackups(
    config: WebDavConfig,
    parseSnapshot: (String) -> Result<ClioBackupSnapshot>,
  ): Result<List<CloudBackupItem>> = withContext(Dispatchers.IO) {
    val validated = validateConfig(config)
      ?: return@withContext Result.failure(
        IllegalArgumentException(AppLocaleHelper.pick("WebDAV 配置不完整", "Incomplete WebDAV configuration")),
      )
    runCatching {
      val fileNames = listRemoteFileNames(validated).getOrThrow()
      val items = mutableListOf<CloudBackupItem>()

      if (LATEST_FILE_NAME in fileNames) {
        val latestSnapshot = runCatching {
          val raw = downloadFile(validated, LATEST_FILE_NAME).getOrThrow()
          parseSnapshot(raw).getOrNull()
        }.getOrNull()
        items += if (latestSnapshot != null) {
          snapshotToItem(
            slotKey = SLOT_LATEST,
            isLatest = true,
            displayDate = AppLocaleHelper.pick("最新备份", "Latest backup"),
            remotePath = LATEST_FILE_NAME,
            snapshot = latestSnapshot,
          )
        } else {
          CloudBackupItem(
            slotKey = SLOT_LATEST,
            isLatest = true,
            displayDate = AppLocaleHelper.pick("最新备份", "Latest backup"),
            exportedAtEpochMs = 0L,
            deviceName = "",
            summary = LATEST_FILE_NAME,
            remotePath = LATEST_FILE_NAME,
          )
        }
      }

      val dailyFiles = fileNames
        .filter { DAILY_FILE_REGEX.matches(it) }
        .sortedDescending()
        .take(5)

      for (dailyFile in dailyFiles) {
        val dateLabel = dailyFile.removePrefix(DAILY_PREFIX).removeSuffix(".json")
        val dailySnapshot = runCatching {
          val raw = downloadFile(validated, dailyFile).getOrThrow()
          parseSnapshot(raw).getOrNull()
        }.getOrNull()
        items += if (dailySnapshot != null) {
          snapshotToItem(
            slotKey = "daily-$dateLabel",
            isLatest = false,
            displayDate = dateLabel,
            remotePath = dailyFile,
            snapshot = dailySnapshot,
          )
        } else {
          CloudBackupItem(
            slotKey = "daily-$dateLabel",
            isLatest = false,
            displayDate = dateLabel,
            exportedAtEpochMs = 0L,
            deviceName = "",
            summary = AppLocaleHelper.pick("历史备份", "Archive backup"),
            remotePath = dailyFile,
          )
        }
      }

      items
    }.recoverCatching { error ->
      throw IOException(mapNetworkError(error), error)
    }
  }

  internal suspend fun downloadBackupJson(
    config: WebDavConfig,
    remoteFileName: String,
  ): Result<String> = withContext(Dispatchers.IO) {
    val validated = validateConfig(config)
      ?: return@withContext Result.failure(
        IllegalArgumentException(AppLocaleHelper.pick("WebDAV 配置不完整", "Incomplete WebDAV configuration")),
      )
    downloadFile(validated, remoteFileName)
  }

  private fun ensureFolderChain(validated: ValidatedWebDav): Pair<Boolean, String> {
    var currentUrl = validated.rootUrl
    for (segment in validated.folderSegments) {
      currentUrl = "$currentUrl${encodeSegment(segment)}/"
      val request = Request.Builder()
        .url(currentUrl)
        .header("Authorization", validated.authHeader)
        .method("MKCOL", null)
        .build()
      httpClient.newCall(request).execute().use { response ->
        val code = response.code
        // 201 Created, 405 Method Not Allowed (already exists), 301/302 (redirect/exists) are acceptable.
        if (code !in setOf(200, 201, 204, 301, 302, 405)) {
          // Some WebDAV servers return 409 or 403 on MKCOL when directory already exists; verify with PROPFIND.
          val check = propfind(validated, currentUrl, depth = "0")
          if (!check.isSuccessful && check.code != 207) {
            return false to mapHttpError(code, isRoot = false)
          }
        }
      }
    }
    return true to ""
  }

  private fun propfind(
    validated: ValidatedWebDav,
    url: String,
    depth: String,
  ): SimpleHttpResult {
    val body = PROPFIND_BODY.toRequestBody(XML_MEDIA_TYPE)
    val request = Request.Builder()
      .url(url)
      .header("Authorization", validated.authHeader)
      .header("Depth", depth)
      .method("PROPFIND", body)
      .build()
    return httpClient.newCall(request).execute().use { response ->
      SimpleHttpResult(
        code = response.code,
        isSuccessful = response.isSuccessful || response.code == 207,
        body = response.body.string(),
      )
    }
  }

  private fun listRemoteFileNames(validated: ValidatedWebDav): Result<List<String>> {
    val res = propfind(validated, validated.targetFolderUrl, depth = "1")
    if (res.code == 404) {
      return Result.success(emptyList())
    }
    if (!res.isSuccessful && res.code != 207) {
      return Result.failure(FriendlyWebDavException(mapHttpError(res.code, isRoot = false)))
    }
    val names = parseFileNamesFromPropfind(res.body)
    return Result.success(names)
  }

  private fun putFile(
    validated: ValidatedWebDav,
    fileName: String,
    jsonBody: String,
  ): Result<Unit> {
    val url = "${validated.targetFolderUrl}${encodeSegment(fileName)}"
    val request = Request.Builder()
      .url(url)
      .header("Authorization", validated.authHeader)
      .put(jsonBody.toRequestBody(JSON_MEDIA_TYPE))
      .build()
    return httpClient.newCall(request).execute().use { response ->
      if (response.isSuccessful || response.code in setOf(200, 201, 204)) {
        Result.success(Unit)
      } else {
        Result.failure(FriendlyWebDavException(mapHttpError(response.code, isRoot = false)))
      }
    }
  }

  private fun downloadFile(
    validated: ValidatedWebDav,
    fileName: String,
  ): Result<String> {
    val url = "${validated.targetFolderUrl}${encodeSegment(fileName)}"
    val request = Request.Builder()
      .url(url)
      .header("Authorization", validated.authHeader)
      .get()
      .build()
    return httpClient.newCall(request).execute().use { response ->
      if (response.isSuccessful) {
        Result.success(response.body.string())
      } else {
        Result.failure(FriendlyWebDavException(mapHttpError(response.code, isRoot = false)))
      }
    }
  }

  private fun deleteFile(
    validated: ValidatedWebDav,
    fileName: String,
  ) {
    val url = "${validated.targetFolderUrl}${encodeSegment(fileName)}"
    val request = Request.Builder()
      .url(url)
      .header("Authorization", validated.authHeader)
      .delete()
      .build()
    httpClient.newCall(request).execute().use { }
  }

  internal fun parseFileNamesFromPropfind(xml: String): List<String> {
    val matches = HREF_REGEX.findAll(xml)
    val result = linkedSetOf<String>()
    for (match in matches) {
      val rawHref = match.groupValues.getOrNull(1)?.trim().orEmpty()
      if (rawHref.isEmpty() || rawHref.endsWith("/")) continue
      val pathOnly = rawHref.substringBefore("?").substringBefore("#")
      val lastSegment = pathOnly.substringAfterLast('/')
      val decoded = runCatching { URLDecoder.decode(lastSegment, "UTF-8") }.getOrDefault(lastSegment)
      if (decoded.endsWith(".json", ignoreCase = true)) {
        result += decoded
      }
    }
    return result.toList()
  }

  private fun snapshotToItem(
    slotKey: String,
    isLatest: Boolean,
    displayDate: String,
    remotePath: String,
    snapshot: ClioBackupSnapshot,
  ): CloudBackupItem {
    val totalListening = snapshot.dailyStatistics.sumOf { it.durationSeconds.coerceAtLeast(0L) }
    return CloudBackupItem(
      slotKey = slotKey,
      isLatest = isLatest,
      displayDate = displayDate,
      exportedAtEpochMs = snapshot.exportedAtEpochMs,
      deviceName = snapshot.deviceName,
      summary = SnapshotFingerprint.formatSummary(snapshot),
      booksCount = snapshot.books.size,
      bookmarksCount = snapshot.bookmarks.size,
      totalListeningSeconds = totalListening,
      remotePath = remotePath,
    )
  }

  private fun validateConfig(config: WebDavConfig): ValidatedWebDav? {
    val trimmedUrl = config.serverUrl.trim()
    if (!trimmedUrl.startsWith("http://", ignoreCase = true) && !trimmedUrl.startsWith("https://", ignoreCase = true)) {
      return null
    }
    if (config.username.isBlank() || config.password.isBlank()) return null
    val rootUrl = trimmedUrl.trimEnd('/') + "/"
    val folderSegments = config.remoteFolder
      .trim()
      .split('/')
      .map { it.trim() }
      .filter { it.isNotEmpty() && it != "." && it != ".." }
    val targetFolderUrl = if (folderSegments.isEmpty()) {
      rootUrl
    } else {
      rootUrl + folderSegments.joinToString("/") { encodeSegment(it) } + "/"
    }
    val authHeader = Credentials.basic(config.username.trim(), config.password, Charsets.UTF_8)
    return ValidatedWebDav(
      rootUrl = rootUrl,
      folderSegments = folderSegments,
      targetFolderUrl = targetFolderUrl,
      authHeader = authHeader,
    )
  }

  private fun encodeSegment(segment: String): String {
    return URLEncoder.encode(segment, "UTF-8").replace("+", "%20")
  }

  private fun mapHttpError(code: Int, isRoot: Boolean): String = when (code) {
    401 -> AppLocaleHelper.pick("账号或应用密码不对，请核对后重试", "Incorrect username or app password")
    403 -> if (isRoot) {
      AppLocaleHelper.pick("没有访问该网盘路径的权限", "Permission denied for this WebDAV path")
    } else {
      AppLocaleHelper.pick("目录没有读写权限，请检查备份目录名", "No read/write access to backup folder")
    }
    404 -> if (isRoot) {
      AppLocaleHelper.pick("服务器地址不存在，请检查拼写", "Server URL not found — check spelling")
    } else {
      AppLocaleHelper.pick("找不到目标目录", "Target folder not found")
    }
    405 -> AppLocaleHelper.pick("服务器不支持当前操作，请检查 WebDAV 地址是否完整", "Method not allowed — check full WebDAV URL")
    409 -> AppLocaleHelper.pick("备份目录路径异常，请检查父目录是否存在", "Invalid backup folder path — check parent directory")
    423 -> AppLocaleHelper.pick("远端文件暂时被锁定，请稍后再试", "Remote file is locked, please retry shortly")
    429 -> AppLocaleHelper.pick("请求过于频繁，请稍后再试", "Too many requests, please try again later")
    in 500..599 -> AppLocaleHelper.pick(
      "服务器暂时开小差了（状态 $code），请稍后重试",
      "Server error (HTTP $code), please retry later",
    )
    else -> AppLocaleHelper.pick("服务器返回异常（状态 $code）", "Unexpected server response (HTTP $code)")
  }

  private fun mapNetworkError(error: Throwable): String {
    if (error is FriendlyWebDavException && !error.message.isNullOrBlank()) {
      return error.message!!
    }
    val msg = error.message.orEmpty()
    return when (error) {
      is UnknownHostException -> AppLocaleHelper.pick(
        "无法连上服务器，请检查地址拼写或网络连接",
        "Cannot reach server — check URL or network connection",
      )
      is SocketTimeoutException -> AppLocaleHelper.pick(
        "连接超时，请检查网络或服务器响应状态",
        "Connection timed out, please check network or server",
      )
      is SSLException -> AppLocaleHelper.pick(
        "安全证书校验失败，请检查服务器 HTTPS 配置",
        "SSL certificate verification failed — check HTTPS settings",
      )
      else -> AppLocaleHelper.pick(
        "网络请求失败：${msg.ifBlank { "请稍后重试" }}",
        "Network error: ${msg.ifBlank { "please try again" }}",
      )
    }
  }

  private class FriendlyWebDavException(message: String) : IOException(message)

  private data class ValidatedWebDav(
    val rootUrl: String,
    val folderSegments: List<String>,
    val targetFolderUrl: String,
    val authHeader: String,
  )

  private data class SimpleHttpResult(
    val code: Int,
    val isSuccessful: Boolean,
    val body: String,
  )

  public companion object {
    internal const val SLOT_LATEST: String = "latest"
    internal const val LATEST_FILE_NAME: String = "tingyu-backup-latest.json"
    internal const val DAILY_PREFIX: String = "tingyu-backup-"
    private val DAILY_FILE_REGEX = Regex("^tingyu-backup-\\d{4}-\\d{2}-\\d{2}\\.json$")
    private val HREF_REGEX = Regex("<(?:[a-zA-Z0-9_-]+:)?href[^>]*>([^<]+)</(?:[a-zA-Z0-9_-]+:)?href>", RegexOption.IGNORE_CASE)
    private val XML_MEDIA_TYPE = "application/xml; charset=utf-8".toMediaType()
    private val JSON_MEDIA_TYPE = "application/json; charset=utf-8".toMediaType()
    private const val PROPFIND_BODY = """<?xml version="1.0" encoding="utf-8"?><d:propfind xmlns:d="DAV:"><d:prop><d:getlastmodified/></d:prop></d:propfind>"""

    internal fun defaultOkHttpClient(): OkHttpClient = OkHttpClient.Builder()
      .connectTimeout(20, TimeUnit.SECONDS)
      .readTimeout(30, TimeUnit.SECONDS)
      .writeTimeout(30, TimeUnit.SECONDS)
      .build()
  }
}
