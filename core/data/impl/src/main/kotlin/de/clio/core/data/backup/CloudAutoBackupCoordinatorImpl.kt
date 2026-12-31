package de.clio.core.data.backup

import de.clio.core.common.AppLocaleHelper
import de.clio.core.common.DispatcherProvider
import de.clio.core.data.repo.CloudAutoBackupCoordinator
import de.clio.core.data.repo.CloudSyncRepository
import de.clio.core.logging.api.Logger
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.ContributesBinding
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.time.Clock
import java.time.Instant
import java.time.ZoneId
import kotlin.time.Duration.Companion.hours
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds

@ContributesBinding(AppScope::class)
@SingleIn(AppScope::class)
@Inject
public class CloudAutoBackupCoordinatorImpl(
  private val cloudSyncRepository: CloudSyncRepository,
  private val connectivityChecker: NetworkConnectivityChecker,
  private val clock: Clock,
  dispatcherProvider: DispatcherProvider = DispatcherProvider(),
) : CloudAutoBackupCoordinator {

  private val scope = CoroutineScope(SupervisorJob() + dispatcherProvider.io)
  private var pauseDebounceJob: Job? = null
  private var appOpenJob: Job? = null

  override fun onAppOpened() {
    appOpenJob?.cancel()
    appOpenJob = scope.launch {
      // Wait briefly after cold start so startup rendering stays completely unaffected.
      delay(APP_OPEN_DELAY)
      val triggered = runAutoBackupIfDue(AutoBackupTrigger.APP_OPEN)
      if (triggered) Logger.d("Auto-backup completed on app open")
    }
  }

  override fun onListeningSessionEnded() {
    pauseDebounceJob?.cancel()
    pauseDebounceJob = scope.launch {
      delay(PAUSE_DEBOUNCE)
      val triggered = runAutoBackupIfDue(AutoBackupTrigger.LISTENING_PAUSED)
      if (triggered) Logger.d("Auto-backup completed after listening paused")
    }
  }

  override suspend fun runAutoBackupIfDue(trigger: AutoBackupTrigger): Boolean {
    val status = cloudSyncRepository.status.value
    val autoConfig = status.autoBackupConfig
    if (!autoConfig.enabled && trigger != AutoBackupTrigger.MANUAL_RETRY) return false
    if (!status.isActiveChannelReady) return false

    if (trigger != AutoBackupTrigger.MANUAL_RETRY) {
      if (!connectivityChecker.isOnline()) return false
      if (autoConfig.wifiOnly && !connectivityChecker.isWifiConnected()) return false
      if (!isDue(autoConfig, trigger, clock.millis())) return false
    } else {
      if (!connectivityChecker.isOnline()) {
        cloudSyncRepository.updateAutoBackupConfig {
          it.copy(
            lastAttemptAtEpochMs = clock.millis(),
            lastError = AppLocaleHelper.pick("当前未连接网络", "No network connection"),
          )
        }
        return false
      }
    }

    // Anti-clobber guardrail for brand-new devices that have never synced/restored yet:
    // if remote already contains a backup, do not silently auto-upload until user acknowledges/restores.
    if (!status.hasSyncedOnce && trigger != AutoBackupTrigger.MANUAL_RETRY) {
      val existingRemote = cloudSyncRepository.listRemoteBackups().getOrNull()
      if (!existingRemote.isNullOrEmpty()) {
        Logger.i("Skipping auto-backup on uninitialized device because remote backup already exists")
        return false
      }
    }

    val attemptAt = clock.millis()
    cloudSyncRepository.updateAutoBackupConfig {
      it.copy(lastAttemptAtEpochMs = attemptAt)
    }

    val result = cloudSyncRepository.syncNow(forceUpload = false)
    return result.fold(
      onSuccess = { outcome ->
        cloudSyncRepository.updateAutoBackupConfig {
          it.copy(
            lastSuccessAtEpochMs = clock.millis(),
            lastError = null,
          )
        }
        Logger.i("Auto-backup completed: uploaded=${outcome.uploaded}, merged=${outcome.mergedFromCloud}, skipped=${outcome.skippedUnchanged}")
        true
      },
      onFailure = { error ->
        val message = error.message ?: AppLocaleHelper.pick("自动备份失败", "Auto backup failed")
        cloudSyncRepository.updateAutoBackupConfig {
          it.copy(lastError = message)
        }
        Logger.w(error, "Auto-backup failed")
        false
      },
    )
  }

  internal fun isDue(
    config: AutoBackupConfig,
    trigger: AutoBackupTrigger,
    nowMs: Long,
  ): Boolean {
    val lastSuccess = config.lastSuccessAtEpochMs
    if (lastSuccess <= 0L) return true
    val elapsedMs = (nowMs - lastSuccess).coerceAtLeast(0L)
    return when (config.frequency) {
      AutoBackupFrequency.AFTER_LISTENING -> {
        if (trigger == AutoBackupTrigger.LISTENING_PAUSED) {
          elapsedMs >= AFTER_LISTENING_COOLDOWN.inWholeMilliseconds
        } else {
          // On app open, only catch up if it has been at least 6 hours since last backup.
          elapsedMs >= SIX_HOURS.inWholeMilliseconds
        }
      }
      AutoBackupFrequency.EVERY_6_HOURS -> elapsedMs >= SIX_HOURS.inWholeMilliseconds
      AutoBackupFrequency.DAILY -> {
        val zone = ZoneId.systemDefault()
        val lastDate = Instant.ofEpochMilli(lastSuccess).atZone(zone).toLocalDate()
        val nowDate = Instant.ofEpochMilli(nowMs).atZone(zone).toLocalDate()
        nowDate.isAfter(lastDate) || elapsedMs >= ONE_DAY.inWholeMilliseconds
      }
    }
  }

  private companion object {
    private val APP_OPEN_DELAY = 6.seconds
    private val PAUSE_DEBOUNCE = 10.seconds
    private val AFTER_LISTENING_COOLDOWN = 15.minutes
    private val SIX_HOURS = 6.hours
    private val ONE_DAY = 24.hours
  }
}
