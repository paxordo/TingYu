package de.clio.core.data.backup

import de.clio.core.common.AppLocaleHelper
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.longOrNull
import kotlinx.serialization.json.put
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.io.IOException
import java.net.SocketTimeoutException
import java.net.URLEncoder
import java.net.UnknownHostException
import javax.net.ssl.SSLException

@SingleIn(AppScope::class)
@Inject
public class PocketBaseSyncClient(
  httpClientProvider: CloudHttpClientProvider,
) {

  private val httpClient: OkHttpClient = httpClientProvider.client

  private val json = Json {
    ignoreUnknownKeys = true
    encodeDefaults = true
  }

  internal sealed interface AuthStepResult {
    data class Authenticated(
      val token: String,
      val userId: String,
      val email: String,
    ) : AuthStepResult

    data class MfaOtpRequired(
      val mfaId: String,
      val otpId: String,
      val email: String,
    ) : AuthStepResult

    data class Failure(val message: String) : AuthStepResult
  }

  internal suspend fun authWithPassword(
    serverUrl: String,
    email: String,
    password: String,
  ): AuthStepResult = withContext(Dispatchers.IO) {
    val base = normalizeBaseUrl(serverUrl)
      ?: return@withContext AuthStepResult.Failure(
        AppLocaleHelper.pick(
          "请输入以 http:// 或 https:// 开头的服务地址",
          "Please enter a server URL starting with http:// or https://",
        ),
      )
    val trimmedEmail = email.trim()
    if (trimmedEmail.isEmpty() || password.isEmpty()) {
      return@withContext AuthStepResult.Failure(
        AppLocaleHelper.pick("请填写登录邮箱与密码", "Please enter your email and password"),
      )
    }

    runCatching {
      val payload = buildJsonObject {
        put("identity", trimmedEmail)
        put("password", password)
      }.toString()
      val request = Request.Builder()
        .url("$base/api/collections/users/auth-with-password")
        .post(payload.toRequestBody(JSON_MEDIA_TYPE))
        .build()
      httpClient.newCall(request).execute().use { response ->
        val bodyStr = response.body.string()
        if (response.isSuccessful) {
          return@withContext parseAuthPayload(bodyStr, trimmedEmail)
        }
        val bodyObj = parseJsonObjectOrNull(bodyStr)
        val mfaId = bodyObj?.get("mfaId")?.jsonPrimitive?.contentOrNull.orEmpty()
        if (response.code == 401 && mfaId.isNotBlank()) {
          return@withContext requestEmailOtp(base, trimmedEmail, mfaId)
        }
        AuthStepResult.Failure(mapAuthError(response.code, bodyObj))
      }
    }.getOrElse { error ->
      AuthStepResult.Failure(mapNetworkError(error))
    }
  }

  internal suspend fun authWithOtp(
    serverUrl: String,
    mfaId: String,
    otpId: String,
    code: String,
    fallbackEmail: String,
  ): AuthStepResult = withContext(Dispatchers.IO) {
    val base = normalizeBaseUrl(serverUrl)
      ?: return@withContext AuthStepResult.Failure(AppLocaleHelper.pick("服务地址无效", "Invalid server URL"))
    val cleanCode = code.trim()
    if (cleanCode.isEmpty()) {
      return@withContext AuthStepResult.Failure(
        AppLocaleHelper.pick("请输入邮箱收到的验证码", "Please enter the verification code from your email"),
      )
    }
    runCatching {
      val payload = buildJsonObject {
        put("otpId", otpId)
        put("password", cleanCode)
        put("mfaId", mfaId)
      }.toString()
      val request = Request.Builder()
        .url("$base/api/collections/users/auth-with-otp")
        .post(payload.toRequestBody(JSON_MEDIA_TYPE))
        .build()
      httpClient.newCall(request).execute().use { response ->
        val bodyStr = response.body.string()
        if (response.isSuccessful) {
          parseAuthPayload(bodyStr, fallbackEmail)
        } else {
          AuthStepResult.Failure(
            AppLocaleHelper.pick("验证码不对或已过期，请核对后重试", "Invalid or expired verification code"),
          )
        }
      }
    }.getOrElse { error ->
      AuthStepResult.Failure(mapNetworkError(error))
    }
  }

  internal suspend fun refreshToken(config: PocketBaseConfig): Result<PocketBaseConfig> = withContext(Dispatchers.IO) {
    val base = normalizeBaseUrl(config.serverUrl)
      ?: return@withContext Result.failure(FriendlyPocketBaseException(AppLocaleHelper.pick("服务地址无效", "Invalid server URL")))
    if (config.authToken.isBlank()) {
      return@withContext Result.failure(
        FriendlyPocketBaseException(AppLocaleHelper.pick("登录已过期，请重新登录", "Session expired, please sign in again")),
      )
    }
    runCatching {
      val request = Request.Builder()
        .url("$base/api/collections/users/auth-refresh")
        .header("Authorization", "Bearer ${config.authToken}")
        .post("{}".toRequestBody(JSON_MEDIA_TYPE))
        .build()
      httpClient.newCall(request).execute().use { response ->
        val bodyStr = response.body.string()
        if (!response.isSuccessful) {
          val msg = if (response.code == 401 || response.code == 403) {
            AppLocaleHelper.pick("登录凭证已过期，请重新登录", "Session expired, please sign in again")
          } else {
            mapRecordError(response.code, config.collectionName)
          }
          throw FriendlyPocketBaseException(msg)
        }
        when (val parsed = parseAuthPayload(bodyStr, config.email)) {
          is AuthStepResult.Authenticated -> config.copy(
            authToken = parsed.token,
            userId = parsed.userId,
            email = parsed.email.ifBlank { config.email },
          )
          is AuthStepResult.Failure -> throw FriendlyPocketBaseException(parsed.message)
          is AuthStepResult.MfaOtpRequired -> throw FriendlyPocketBaseException(
            AppLocaleHelper.pick("登录需要重新验证，请重新登录", "Re-verification required, please sign in again"),
          )
        }
      }
    }.recoverCatching { error ->
      throw IOException(mapNetworkError(error), error)
    }
  }

  internal suspend fun listBackups(config: PocketBaseConfig): Result<List<CloudBackupItem>> = withContext(Dispatchers.IO) {
    val base = normalizeBaseUrl(config.serverUrl)
      ?: return@withContext Result.failure(FriendlyPocketBaseException(AppLocaleHelper.pick("服务地址无效", "Invalid server URL")))
    val collection = sanitizeCollection(config.collectionName)
      ?: return@withContext Result.failure(
        FriendlyPocketBaseException(AppLocaleHelper.pick("数据表名格式不正确", "Invalid collection name")),
      )
    runCatching {
      val filter = encodeQuery("owner='${escapeFilterValue(config.userId)}'")
      val url = "$base/api/collections/$collection/records?perPage=20&sort=-exported_at&filter=($filter)" +
        "&fields=id,slot_key,device_name,app_version,schema_version,exported_at,summary,content_hash"
      val request = Request.Builder()
        .url(url)
        .header("Authorization", "Bearer ${config.authToken}")
        .get()
        .build()
      httpClient.newCall(request).execute().use { response ->
        val bodyStr = response.body.string()
        if (!response.isSuccessful) {
          throw FriendlyPocketBaseException(mapRecordError(response.code, collection))
        }
        val root = json.parseToJsonElement(bodyStr).jsonObject
        val itemsArray = root["items"]?.jsonArray ?: return@use emptyList()
        val parsed = itemsArray.mapNotNull { el ->
          val obj = el.jsonObject
          val id = obj["id"]?.jsonPrimitive?.contentOrNull ?: return@mapNotNull null
          val slotKey = obj["slot_key"]?.jsonPrimitive?.contentOrNull ?: return@mapNotNull null
          val isLatest = slotKey == SLOT_LATEST
          val displayDate = if (isLatest) {
            AppLocaleHelper.pick("最新备份", "Latest backup")
          } else {
            slotKey.removePrefix(DAILY_SLOT_PREFIX)
          }
          CloudBackupItem(
            slotKey = slotKey,
            isLatest = isLatest,
            displayDate = displayDate,
            exportedAtEpochMs = obj["exported_at"]?.jsonPrimitive?.longOrNull ?: 0L,
            deviceName = obj["device_name"]?.jsonPrimitive?.contentOrNull.orEmpty(),
            summary = obj["summary"]?.jsonPrimitive?.contentOrNull.orEmpty(),
            recordId = id,
          )
        }
        // Sort latest first, then daily archives newest first.
        parsed.sortedWith(compareByDescending<CloudBackupItem> { it.isLatest }.thenByDescending { it.exportedAtEpochMs })
      }
    }.recoverCatching { error ->
      throw IOException(mapNetworkError(error), error)
    }
  }

  internal suspend fun fetchRemoteHashForLatest(config: PocketBaseConfig): String? = withContext(Dispatchers.IO) {
    val base = normalizeBaseUrl(config.serverUrl) ?: return@withContext null
    val collection = sanitizeCollection(config.collectionName) ?: return@withContext null
    runCatching {
      val filter = encodeQuery("owner='${escapeFilterValue(config.userId)}' && slot_key='$SLOT_LATEST'")
      val url = "$base/api/collections/$collection/records?perPage=1&filter=($filter)&fields=id,content_hash"
      val request = Request.Builder()
        .url(url)
        .header("Authorization", "Bearer ${config.authToken}")
        .get()
        .build()
      httpClient.newCall(request).execute().use { response ->
        if (!response.isSuccessful) return@use null
        val root = json.parseToJsonElement(response.body.string()).jsonObject
        val first = root["items"]?.jsonArray?.firstOrNull()?.jsonObject ?: return@use null
        first["content_hash"]?.jsonPrimitive?.contentOrNull
      }
    }.getOrNull()
  }

  internal suspend fun fetchRecordSnapshotJson(
    config: PocketBaseConfig,
    recordId: String,
  ): Result<String> = withContext(Dispatchers.IO) {
    val base = normalizeBaseUrl(config.serverUrl)
      ?: return@withContext Result.failure(FriendlyPocketBaseException(AppLocaleHelper.pick("服务地址无效", "Invalid server URL")))
    val collection = sanitizeCollection(config.collectionName)
      ?: return@withContext Result.failure(
        FriendlyPocketBaseException(AppLocaleHelper.pick("数据表名格式不正确", "Invalid collection name")),
      )
    runCatching {
      val request = Request.Builder()
        .url("$base/api/collections/$collection/records/$recordId")
        .header("Authorization", "Bearer ${config.authToken}")
        .get()
        .build()
      httpClient.newCall(request).execute().use { response ->
        val bodyStr = response.body.string()
        if (!response.isSuccessful) {
          throw FriendlyPocketBaseException(mapRecordError(response.code, collection))
        }
        val obj = json.parseToJsonElement(bodyStr).jsonObject
        val snapshotField = obj["snapshot_json"]
          ?: throw FriendlyPocketBaseException(
            AppLocaleHelper.pick("云端记录缺少 snapshot_json 字段", "Cloud record is missing snapshot_json"),
          )
        extractSnapshotJsonString(snapshotField)
          ?: throw FriendlyPocketBaseException(
            AppLocaleHelper.pick("云端备份数据格式异常", "Invalid cloud backup payload"),
          )
      }
    }.recoverCatching { error ->
      throw IOException(mapNetworkError(error), error)
    }
  }

  internal suspend fun uploadSnapshot(
    config: PocketBaseConfig,
    snapshot: ClioBackupSnapshot,
    snapshotJsonString: String,
    contentHash: String,
    summary: String,
    dailyDate: String,
    maxDailyBackups: Int = 5,
  ): Result<Unit> = withContext(Dispatchers.IO) {
    val base = normalizeBaseUrl(config.serverUrl)
      ?: return@withContext Result.failure(FriendlyPocketBaseException(AppLocaleHelper.pick("服务地址无效", "Invalid server URL")))
    val collection = sanitizeCollection(config.collectionName)
      ?: return@withContext Result.failure(
        FriendlyPocketBaseException(AppLocaleHelper.pick("数据表名格式不正确", "Invalid collection name")),
      )
    runCatching {
      val snapshotElement = json.parseToJsonElement(snapshotJsonString)
      upsertSlot(
        base = base,
        collection = collection,
        config = config,
        slotKey = SLOT_LATEST,
        snapshot = snapshot,
        snapshotElement = snapshotElement,
        contentHash = contentHash,
        summary = summary,
      )
      upsertSlot(
        base = base,
        collection = collection,
        config = config,
        slotKey = "$DAILY_SLOT_PREFIX$dailyDate",
        snapshot = snapshot,
        snapshotElement = snapshotElement,
        contentHash = contentHash,
        summary = summary,
      )

      // Best-effort prune oldest daily records beyond maxDailyBackups.
      try {
        val all = listBackups(config).getOrDefault(emptyList())
        val staleDaily = all
          .filter { !it.isLatest && it.slotKey.startsWith(DAILY_SLOT_PREFIX) }
          .sortedByDescending { it.slotKey }
          .drop(maxDailyBackups)
        for (item in staleDaily) {
          val id = item.recordId ?: continue
          val deleteReq = Request.Builder()
            .url("$base/api/collections/$collection/records/$id")
            .header("Authorization", "Bearer ${config.authToken}")
            .delete()
            .build()
          httpClient.newCall(deleteReq).execute().use { }
        }
      } catch (_: Exception) {
        // Ignore pruning failure; latest & daily backup upload already succeeded.
      }
      Unit
    }.recoverCatching { error ->
      throw IOException(mapNetworkError(error), error)
    }
  }

  private fun upsertSlot(
    base: String,
    collection: String,
    config: PocketBaseConfig,
    slotKey: String,
    snapshot: ClioBackupSnapshot,
    snapshotElement: JsonElement,
    contentHash: String,
    summary: String,
  ) {
    val existingId = findRecordIdBySlot(base, collection, config, slotKey)
    val bodyJson = buildJsonObject {
      put("owner", config.userId)
      put("slot_key", slotKey)
      put("device_name", snapshot.deviceName)
      put("app_version", snapshot.appVersion)
      put("schema_version", snapshot.schemaVersion)
      put("exported_at", snapshot.exportedAtEpochMs)
      put("summary", summary)
      put("content_hash", contentHash)
      put("snapshot_json", snapshotElement)
    }.toString()

    val requestBuilder = Request.Builder()
      .header("Authorization", "Bearer ${config.authToken}")

    val request = if (existingId != null) {
      requestBuilder
        .url("$base/api/collections/$collection/records/$existingId")
        .patch(bodyJson.toRequestBody(JSON_MEDIA_TYPE))
        .build()
    } else {
      requestBuilder
        .url("$base/api/collections/$collection/records")
        .post(bodyJson.toRequestBody(JSON_MEDIA_TYPE))
        .build()
    }

    httpClient.newCall(request).execute().use { response ->
      if (!response.isSuccessful) {
        throw FriendlyPocketBaseException(mapRecordError(response.code, collection))
      }
    }
  }

  private fun findRecordIdBySlot(
    base: String,
    collection: String,
    config: PocketBaseConfig,
    slotKey: String,
  ): String? {
    val filter = encodeQuery("owner='${escapeFilterValue(config.userId)}' && slot_key='${escapeFilterValue(slotKey)}'")
    val url = "$base/api/collections/$collection/records?perPage=1&filter=($filter)&fields=id"
    val request = Request.Builder()
      .url(url)
      .header("Authorization", "Bearer ${config.authToken}")
      .get()
      .build()
    return httpClient.newCall(request).execute().use { response ->
      if (!response.isSuccessful) return@use null
      val root = json.parseToJsonElement(response.body.string()).jsonObject
      root["items"]?.jsonArray?.firstOrNull()?.jsonObject?.get("id")?.jsonPrimitive?.contentOrNull
    }
  }

  private fun requestEmailOtp(
    base: String,
    email: String,
    mfaId: String,
  ): AuthStepResult {
    val payload = buildJsonObject {
      put("email", email)
    }.toString()
    val request = Request.Builder()
      .url("$base/api/collections/users/request-otp")
      .post(payload.toRequestBody(JSON_MEDIA_TYPE))
      .build()
    return httpClient.newCall(request).execute().use { response ->
      val bodyStr = response.body.string()
      if (!response.isSuccessful) {
        return@use AuthStepResult.Failure(
          AppLocaleHelper.pick(
            "已触发二步验证，但发送邮箱验证码失败，请稍后重试",
            "MFA triggered, but failed to send email verification code",
          ),
        )
      }
      val otpId = parseJsonObjectOrNull(bodyStr)?.get("otpId")?.jsonPrimitive?.contentOrNull.orEmpty()
      if (otpId.isBlank()) {
        AuthStepResult.Failure(
          AppLocaleHelper.pick(
            "未能获取验证码编号，请确认邮箱已正确配置",
            "Failed to obtain OTP ID, please check server mail configuration",
          ),
        )
      } else {
        AuthStepResult.MfaOtpRequired(mfaId = mfaId, otpId = otpId, email = email)
      }
    }
  }

  private fun parseAuthPayload(bodyStr: String, fallbackEmail: String): AuthStepResult {
    val root = parseJsonObjectOrNull(bodyStr)
      ?: return AuthStepResult.Failure(AppLocaleHelper.pick("登录返回格式异常", "Unexpected sign-in response"))
    val token = root["token"]?.jsonPrimitive?.contentOrNull.orEmpty()
    val record = root["record"]?.jsonObject
    val userId = record?.get("id")?.jsonPrimitive?.contentOrNull.orEmpty()
    val email = record?.get("email")?.jsonPrimitive?.contentOrNull.orEmpty().ifBlank { fallbackEmail }
    return if (token.isNotBlank() && userId.isNotBlank()) {
      AuthStepResult.Authenticated(token = token, userId = userId, email = email)
    } else {
      AuthStepResult.Failure(AppLocaleHelper.pick("登录凭证不完整，请重试", "Incomplete auth token, please retry"))
    }
  }

  internal fun extractSnapshotJsonString(element: JsonElement): String? {
    return when (element) {
      is JsonObject -> element.toString()
      is JsonPrimitive -> element.contentOrNull?.takeIf { it.trim().startsWith("{") }
      else -> null
    }
  }

  private fun parseJsonObjectOrNull(raw: String): JsonObject? {
    return runCatching { json.parseToJsonElement(raw).jsonObject }.getOrNull()
  }

  private fun normalizeBaseUrl(serverUrl: String): String? {
    val trimmed = serverUrl.trim().trimEnd('/')
    if (!trimmed.startsWith("http://", ignoreCase = true) && !trimmed.startsWith("https://", ignoreCase = true)) {
      return null
    }
    return trimmed
  }

  private fun sanitizeCollection(name: String): String? {
    val trimmed = name.trim()
    if (trimmed.isEmpty() || !COLLECTION_REGEX.matches(trimmed)) return null
    return trimmed
  }

  private fun encodeQuery(value: String): String = URLEncoder.encode(value, "UTF-8")

  private fun escapeFilterValue(value: String): String = value.replace("\\", "\\\\").replace("'", "\\'")

  private fun mapAuthError(code: Int, body: JsonObject?): String = when (code) {
    400 -> AppLocaleHelper.pick("邮箱或密码不对，请核对后重试", "Incorrect email or password")
    401 -> AppLocaleHelper.pick("认证失败，请重新登录", "Authentication failed, please sign in again")
    403 -> AppLocaleHelper.pick("账号未获授权访问", "Account is not authorized")
    404 -> AppLocaleHelper.pick("找不到 PocketBase 登录接口，请检查服务地址", "PocketBase auth endpoint not found — check server URL")
    429 -> AppLocaleHelper.pick("尝试次数过多，请稍后再试", "Too many attempts, please try again later")
    in 500..599 -> AppLocaleHelper.pick("服务器暂时不可用（状态 $code）", "Server temporarily unavailable (HTTP $code)")
    else -> body?.get("message")?.jsonPrimitive?.contentOrNull?.takeIf { it.isNotBlank() }
      ?: AppLocaleHelper.pick("登录失败（状态 $code）", "Sign-in failed (HTTP $code)")
  }

  private fun mapRecordError(code: Int, collection: String): String = when (code) {
    400 -> AppLocaleHelper.pick(
      "数据字段校验未通过，请确认「$collection」表字段及大小设置",
      "Validation failed — check fields and max size for \"$collection\"",
    )
    401 -> AppLocaleHelper.pick("登录凭证已过期，请重新登录", "Session expired, please sign in again")
    403 -> AppLocaleHelper.pick(
      "数据表权限未放行，请检查「$collection」的访问规则",
      "Access denied — check API rules for \"$collection\"",
    )
    404 -> AppLocaleHelper.pick(
      "找不到数据表「$collection」，请先在后台新建该表",
      "Collection \"$collection\" not found — create it in PocketBase Admin first",
    )
    413 -> AppLocaleHelper.pick(
      "备份数据超出上限，请在后台调大 snapshot_json 的 Max size",
      "Backup too large — increase snapshot_json Max size in PocketBase",
    )
    429 -> AppLocaleHelper.pick("请求过于频繁，请稍后再试", "Too many requests, please try again later")
    in 500..599 -> AppLocaleHelper.pick("服务器暂时开小差了（状态 $code）", "Server error (HTTP $code)")
    else -> AppLocaleHelper.pick("云端请求失败（状态 $code）", "Cloud request failed (HTTP $code)")
  }

  private fun mapNetworkError(error: Throwable): String {
    if (error is FriendlyPocketBaseException && !error.message.isNullOrBlank()) {
      return error.message!!
    }
    val msg = error.message.orEmpty()
    return when (error) {
      is UnknownHostException -> AppLocaleHelper.pick(
        "无法连上服务器，请检查地址拼写或网络连接",
        "Cannot reach server — check URL or network connection",
      )
      is SocketTimeoutException -> AppLocaleHelper.pick(
        "连接超时，请检查网络状态",
        "Connection timed out, please check your network",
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

  private class FriendlyPocketBaseException(message: String) : IOException(message)

  internal companion object {
    const val SLOT_LATEST: String = "latest"
    const val DAILY_SLOT_PREFIX: String = "daily-"
    private val COLLECTION_REGEX = Regex("^[a-zA-Z0-9_]+$")
    private val JSON_MEDIA_TYPE = "application/json; charset=utf-8".toMediaType()
  }
}
