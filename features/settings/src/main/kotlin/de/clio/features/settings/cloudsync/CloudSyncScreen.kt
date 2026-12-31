package de.clio.features.settings.cloudsync

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsBottomHeight
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SheetValue
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.retain.retain
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.navigation3.runtime.NavEntry
import de.clio.core.common.rootGraphAs
import de.clio.core.data.backup.BackupRestoreMode
import de.clio.core.data.backup.CloudSyncChannel
import de.clio.core.ui.icons.ClioIcons
import de.clio.navigation.Destination
import de.clio.navigation.NavEntryProvider
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.ContributesTo
import dev.zacsweers.metro.IntoSet
import dev.zacsweers.metro.Provides
import de.clio.core.strings.R as StringsR

@ContributesTo(AppScope::class)
interface CloudSyncGraph {
  val cloudSyncViewModel: CloudSyncViewModel
}

@ContributesTo(AppScope::class)
interface CloudSyncProvider {

  @Provides
  @IntoSet
  fun cloudSyncNavEntryProvider(): NavEntryProvider<*> = NavEntryProvider<Destination.CloudSync> { key ->
    NavEntry(key) {
      CloudSyncScreen()
    }
  }
}

@Composable
fun CloudSyncScreen() {
  val viewModel = retain<CloudSyncViewModel> { rootGraphAs<CloudSyncGraph>().cloudSyncViewModel }
  val viewState = viewModel.viewState()
  val snackbarHostState = remember { SnackbarHostState() }
  val context = LocalContext.current

  LaunchedEffect(viewModel) {
    viewModel.viewEffects.collect { effect ->
      when (effect) {
        is CloudSyncViewEffect.Message -> snackbarHostState.showSnackbar(effect.text)
        is CloudSyncViewEffect.Restored -> {
          val msg = if (effect.unmatchedBooks > 0) {
            context.getString(
              StringsR.string.settings_backup_restore_success_with_unmatched,
              effect.matchedBooks,
              effect.unmatchedBooks,
              effect.restoredBookmarks,
            )
          } else {
            context.getString(
              StringsR.string.settings_backup_restore_success,
              effect.matchedBooks,
              effect.restoredBookmarks,
              effect.restoredStats,
            )
          }
          snackbarHostState.showSnackbar(msg)
        }
      }
    }
  }

  CloudSyncContent(
    state = viewState,
    snackbarHostState = snackbarHostState,
    onClose = viewModel::close,
    onSelectChannel = viewModel::onSelectChannel,
    onWebDavUrlChange = viewModel::onWebDavUrlChange,
    onWebDavUsernameChange = viewModel::onWebDavUsernameChange,
    onWebDavPasswordChange = viewModel::onWebDavPasswordChange,
    onWebDavFolderChange = viewModel::onWebDavFolderChange,
    onSaveAndTestWebDav = viewModel::onSaveAndTestWebDav,
    onPbUrlChange = viewModel::onPbUrlChange,
    onPbCollectionChange = viewModel::onPbCollectionChange,
    onPbEmailChange = viewModel::onPbEmailChange,
    onPbPasswordChange = viewModel::onPbPasswordChange,
    onOtpCodeChange = viewModel::onOtpCodeChange,
    onLoginPocketBase = viewModel::onLoginPocketBase,
    onConfirmPocketBaseOtp = viewModel::onConfirmPocketBaseOtp,
    onTestPocketBaseConnection = viewModel::onTestPocketBaseConnection,
    onLogoutPocketBase = viewModel::onLogoutPocketBase,
    onSyncNow = viewModel::onSyncNow,
    onUploadBackupNow = viewModel::onUploadBackupNow,
    onOpenRemoteHistory = viewModel::onOpenRemoteHistory,
    onSelectHistoryItem = viewModel::onSelectHistoryItem,
    onSelectRestoreMode = viewModel::onSelectRestoreMode,
    onConfirmRestoreSelected = viewModel::onConfirmRestoreSelected,
    onDismissHistorySheet = viewModel::onDismissHistorySheet,
    onRestoreFromRemoteFoundPrompt = viewModel::onRestoreFromRemoteFoundPrompt,
    onDismissRemoteFoundPrompt = viewModel::onDismissRemoteFoundPrompt,
  )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun CloudSyncContent(
  state: CloudSyncViewState,
  snackbarHostState: SnackbarHostState,
  onClose: () -> Unit,
  onSelectChannel: (CloudSyncChannel) -> Unit,
  onWebDavUrlChange: (String) -> Unit,
  onWebDavUsernameChange: (String) -> Unit,
  onWebDavPasswordChange: (String) -> Unit,
  onWebDavFolderChange: (String) -> Unit,
  onSaveAndTestWebDav: () -> Unit,
  onPbUrlChange: (String) -> Unit,
  onPbCollectionChange: (String) -> Unit,
  onPbEmailChange: (String) -> Unit,
  onPbPasswordChange: (String) -> Unit,
  onOtpCodeChange: (String) -> Unit,
  onLoginPocketBase: () -> Unit,
  onConfirmPocketBaseOtp: () -> Unit,
  onTestPocketBaseConnection: () -> Unit,
  onLogoutPocketBase: () -> Unit,
  onSyncNow: () -> Unit,
  onUploadBackupNow: () -> Unit,
  onOpenRemoteHistory: () -> Unit,
  onSelectHistoryItem: (String) -> Unit,
  onSelectRestoreMode: (BackupRestoreMode) -> Unit,
  onConfirmRestoreSelected: () -> Unit,
  onDismissHistorySheet: () -> Unit,
  onRestoreFromRemoteFoundPrompt: () -> Unit,
  onDismissRemoteFoundPrompt: () -> Unit,
) {
  Scaffold(
    modifier = Modifier
      .fillMaxSize()
      .imePadding(),
    containerColor = MaterialTheme.colorScheme.background,
    snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
    topBar = {
      TopAppBar(
        colors = TopAppBarDefaults.topAppBarColors(
          containerColor = MaterialTheme.colorScheme.background,
          scrolledContainerColor = MaterialTheme.colorScheme.background,
        ),
        title = {
          Text(
            text = stringResource(StringsR.string.cloud_sync_title),
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.Bold,
          )
        },
        navigationIcon = {
          IconButton(onClick = onClose) {
            Icon(
              imageVector = ClioIcons.ArrowBack,
              contentDescription = stringResource(StringsR.string.common_action_close),
            )
          }
        },
      )
    },
    bottomBar = {
      Spacer(
        Modifier
          .fillMaxWidth()
          .windowInsetsBottomHeight(WindowInsets.navigationBars)
          .background(MaterialTheme.colorScheme.background),
      )
    },
  ) { contentPadding ->
    LazyColumn(
      modifier = Modifier.fillMaxSize(),
      contentPadding = PaddingValues(
        start = 16.dp,
        end = 16.dp,
        top = contentPadding.calculateTopPadding() + 8.dp,
        bottom = contentPadding.calculateBottomPadding() + 28.dp,
      ),
      verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
      item(key = "channel_switcher") {
        ChannelSegmentBar(
          selected = state.selectedChannel,
          enabled = !state.isBusy,
          onSelect = onSelectChannel,
        )
      }

      item(key = "channel_config") {
        if (state.selectedChannel == CloudSyncChannel.POCKETBASE) {
          PocketBaseConfigCard(
            state = state,
            onUrlChange = onPbUrlChange,
            onCollectionChange = onPbCollectionChange,
            onEmailChange = onPbEmailChange,
            onPasswordChange = onPbPasswordChange,
            onOtpCodeChange = onOtpCodeChange,
            onLogin = onLoginPocketBase,
            onConfirmOtp = onConfirmPocketBaseOtp,
            onTest = onTestPocketBaseConnection,
            onLogout = onLogoutPocketBase,
          )
        } else {
          WebDavConfigCard(
            state = state,
            onUrlChange = onWebDavUrlChange,
            onUsernameChange = onWebDavUsernameChange,
            onPasswordChange = onWebDavPasswordChange,
            onFolderChange = onWebDavFolderChange,
            onSaveAndTest = onSaveAndTestWebDav,
          )
        }
      }

      item(key = "sync_actions") {
        SyncActionsCard(
          state = state,
          onSyncNow = onSyncNow,
          onUpload = onUploadBackupNow,
          onRestore = onOpenRemoteHistory,
        )
      }
    }
  }

  val remotePrompt = state.remoteFoundPrompt
  if (remotePrompt != null) {
    RemoteBackupDetectedSheet(
      prompt = remotePrompt,
      onRestore = onRestoreFromRemoteFoundPrompt,
      onDismiss = onDismissRemoteFoundPrompt,
    )
  }

  val history = state.historySheet
  if (history != null) {
    RemoteHistoryRestoreSheet(
      sheet = history,
      isBusy = state.busyAction == CloudSyncViewState.BusyAction.RESTORING,
      onSelectItem = onSelectHistoryItem,
      onSelectMode = onSelectRestoreMode,
      onConfirm = onConfirmRestoreSelected,
      onDismiss = onDismissHistorySheet,
    )
  }
}

@Composable
private fun ChannelSegmentBar(
  selected: CloudSyncChannel,
  enabled: Boolean,
  onSelect: (CloudSyncChannel) -> Unit,
) {
  Surface(
    modifier = Modifier.fillMaxWidth(),
    shape = RoundedCornerShape(16.dp),
    color = MaterialTheme.colorScheme.surfaceContainerHigh,
  ) {
    Row(
      modifier = Modifier
        .fillMaxWidth()
        .padding(4.dp),
      horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
      val items = listOf(
        CloudSyncChannel.WEBDAV to stringResource(StringsR.string.cloud_sync_channel_webdav),
        CloudSyncChannel.POCKETBASE to stringResource(StringsR.string.cloud_sync_channel_pocketbase),
      )
      items.forEach { (channel, label) ->
        val isSelected = selected == channel
        Surface(
          onClick = { if (enabled) onSelect(channel) },
          modifier = Modifier
            .weight(1f)
            .height(40.dp),
          shape = RoundedCornerShape(12.dp),
          color = if (isSelected) MaterialTheme.colorScheme.surfaceContainerLow else Color.Transparent,
        ) {
          Box(contentAlignment = Alignment.Center) {
            Text(
              text = label,
              style = MaterialTheme.typography.bodyMedium,
              fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium,
              color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
        }
      }
    }
  }
}

@Composable
private fun WebDavConfigCard(
  state: CloudSyncViewState,
  onUrlChange: (String) -> Unit,
  onUsernameChange: (String) -> Unit,
  onPasswordChange: (String) -> Unit,
  onFolderChange: (String) -> Unit,
  onSaveAndTest: () -> Unit,
) {
  var showPassword by remember { mutableStateOf(false) }

  SettingsCardContainer {
    Text(
      text = stringResource(StringsR.string.cloud_sync_webdav_section_title),
      style = MaterialTheme.typography.labelLarge,
      fontWeight = FontWeight.SemiBold,
      color = MaterialTheme.colorScheme.onSurfaceVariant,
    )

    CloudInputField(
      value = state.webDavUrl,
      onValueChange = onUrlChange,
      label = stringResource(StringsR.string.cloud_sync_webdav_url_label),
      placeholder = stringResource(StringsR.string.cloud_sync_webdav_url_placeholder),
      enabled = !state.isBusy,
      keyboardType = KeyboardType.Uri,
    )

    CloudInputField(
      value = state.webDavUsername,
      onValueChange = onUsernameChange,
      label = stringResource(StringsR.string.cloud_sync_webdav_username_label),
      enabled = !state.isBusy,
    )

    CloudInputField(
      value = state.webDavPassword,
      onValueChange = onPasswordChange,
      label = stringResource(StringsR.string.cloud_sync_webdav_password_label),
      enabled = !state.isBusy,
      isPassword = !showPassword,
      trailingText = stringResource(
        if (showPassword) StringsR.string.cloud_sync_password_hide else StringsR.string.cloud_sync_password_show,
      ),
      onTrailingClick = { showPassword = !showPassword },
    )

    CloudInputField(
      value = state.webDavFolder,
      onValueChange = onFolderChange,
      label = stringResource(StringsR.string.cloud_sync_webdav_folder_label),
      enabled = !state.isBusy,
    )

    SecondaryActionButton(
      text = stringResource(StringsR.string.cloud_sync_webdav_save_and_test),
      loading = state.busyAction == CloudSyncViewState.BusyAction.TESTING,
      enabled = !state.isBusy,
      accentText = true,
      onClick = onSaveAndTest,
    )
  }
}

@Composable
private fun PocketBaseConfigCard(
  state: CloudSyncViewState,
  onUrlChange: (String) -> Unit,
  onCollectionChange: (String) -> Unit,
  onEmailChange: (String) -> Unit,
  onPasswordChange: (String) -> Unit,
  onOtpCodeChange: (String) -> Unit,
  onLogin: () -> Unit,
  onConfirmOtp: () -> Unit,
  onTest: () -> Unit,
  onLogout: () -> Unit,
) {
  var showPassword by remember { mutableStateOf(false) }

  SettingsCardContainer {
    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.SpaceBetween,
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Text(
        text = stringResource(StringsR.string.cloud_sync_pb_section_title),
        style = MaterialTheme.typography.labelLarge,
        fontWeight = FontWeight.SemiBold,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )

      val badgeText = when {
        state.pendingOtp != null -> stringResource(StringsR.string.cloud_sync_pb_badge_pending_otp)
        state.pbLoggedIn -> stringResource(StringsR.string.cloud_sync_pb_badge_logged_in)
        else -> stringResource(StringsR.string.cloud_sync_pb_badge_logged_out)
      }
      val badgeBg = if (state.pbLoggedIn || state.pendingOtp != null) {
        MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.72f)
      } else {
        MaterialTheme.colorScheme.surfaceContainerHigh
      }
      val badgeColor = if (state.pbLoggedIn || state.pendingOtp != null) {
        MaterialTheme.colorScheme.primary
      } else {
        MaterialTheme.colorScheme.onSurfaceVariant
      }
      Surface(
        shape = RoundedCornerShape(999.dp),
        color = badgeBg,
      ) {
        Text(
          text = badgeText,
          style = MaterialTheme.typography.labelSmall,
          fontWeight = FontWeight.SemiBold,
          color = badgeColor,
          modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
        )
      }
    }

    CloudInputField(
      value = state.pbUrl,
      onValueChange = onUrlChange,
      label = stringResource(StringsR.string.cloud_sync_pb_url_label),
      placeholder = stringResource(StringsR.string.cloud_sync_pb_url_placeholder),
      enabled = !state.isBusy,
      keyboardType = KeyboardType.Uri,
    )

    CloudInputField(
      value = state.pbCollection,
      onValueChange = onCollectionChange,
      label = stringResource(StringsR.string.cloud_sync_pb_collection_label),
      enabled = !state.isBusy,
    )

    CloudInputField(
      value = state.pbEmail,
      onValueChange = onEmailChange,
      label = stringResource(StringsR.string.cloud_sync_pb_email_label),
      enabled = !state.isBusy,
      keyboardType = KeyboardType.Email,
    )

    if (!state.pbLoggedIn) {
      CloudInputField(
        value = state.pbPassword,
        onValueChange = onPasswordChange,
        label = stringResource(StringsR.string.cloud_sync_pb_password_label),
        enabled = !state.isBusy,
        isPassword = !showPassword,
        trailingText = stringResource(
          if (showPassword) StringsR.string.cloud_sync_password_hide else StringsR.string.cloud_sync_password_show,
        ),
        onTrailingClick = { showPassword = !showPassword },
      )
    }

    val pendingOtp = state.pendingOtp
    if (pendingOtp != null) {
      Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f),
        modifier = Modifier.fillMaxWidth(),
      ) {
        Column(
          modifier = Modifier.padding(12.dp),
          verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          Text(
            text = stringResource(StringsR.string.cloud_sync_pb_otp_prompt, pendingOtp.email),
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.Medium,
            color = MaterialTheme.colorScheme.primary,
          )
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
          ) {
            CloudInputField(
              value = state.otpCodeInput,
              onValueChange = onOtpCodeChange,
              label = stringResource(StringsR.string.cloud_sync_pb_otp_placeholder),
              enabled = !state.isBusy,
              keyboardType = KeyboardType.Number,
              modifier = Modifier.weight(1f),
            )
            Surface(
              onClick = onConfirmOtp,
              enabled = !state.isBusy && state.otpCodeInput.isNotBlank(),
              shape = RoundedCornerShape(12.dp),
              color = MaterialTheme.colorScheme.primary,
              contentColor = MaterialTheme.colorScheme.onPrimary,
              modifier = Modifier.height(50.dp),
            ) {
              Box(
                modifier = Modifier.padding(horizontal = 18.dp),
                contentAlignment = Alignment.Center,
              ) {
                if (state.busyAction == CloudSyncViewState.BusyAction.LOGGING_IN) {
                  CircularProgressIndicator(
                    modifier = Modifier.size(18.dp),
                    strokeWidth = 2.dp,
                    color = MaterialTheme.colorScheme.onPrimary,
                  )
                } else {
                  Text(
                    text = stringResource(StringsR.string.cloud_sync_pb_otp_confirm),
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold,
                  )
                }
              }
            }
          }
        }
      }
    }

    if (state.pbLoggedIn) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        SecondaryActionButton(
          text = stringResource(StringsR.string.cloud_sync_pb_test_connection),
          loading = state.busyAction == CloudSyncViewState.BusyAction.TESTING,
          enabled = !state.isBusy,
          accentText = true,
          onClick = onTest,
          modifier = Modifier.weight(1f),
        )
        Surface(
          onClick = onLogout,
          enabled = !state.isBusy,
          shape = RoundedCornerShape(14.dp),
          color = MaterialTheme.colorScheme.surfaceContainerHigh,
          modifier = Modifier.height(44.dp),
        ) {
          Box(
            modifier = Modifier.padding(horizontal = 18.dp),
            contentAlignment = Alignment.Center,
          ) {
            Text(
              text = stringResource(StringsR.string.cloud_sync_pb_logout),
              style = MaterialTheme.typography.bodyMedium,
              fontWeight = FontWeight.Medium,
              color = MaterialTheme.colorScheme.error,
            )
          }
        }
      }
    } else {
      SecondaryActionButton(
        text = stringResource(StringsR.string.cloud_sync_pb_login_and_test),
        loading = state.busyAction == CloudSyncViewState.BusyAction.LOGGING_IN && state.pendingOtp == null,
        enabled = !state.isBusy,
        accentText = true,
        onClick = onLogin,
      )
    }
  }
}

@Composable
private fun SyncActionsCard(
  state: CloudSyncViewState,
  onSyncNow: () -> Unit,
  onUpload: () -> Unit,
  onRestore: () -> Unit,
) {
  SettingsCardContainer {
    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.SpaceBetween,
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Text(
        text = stringResource(StringsR.string.cloud_sync_action_last_sync),
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )
      Text(
        text = state.lastSyncTimeFormatted.ifBlank { stringResource(StringsR.string.cloud_sync_action_never_synced) },
        style = MaterialTheme.typography.bodyMedium,
        fontWeight = FontWeight.Medium,
        color = if (state.lastSyncTimeFormatted.isNotBlank()) {
          MaterialTheme.colorScheme.primary
        } else {
          MaterialTheme.colorScheme.onSurfaceVariant
        },
      )
    }

    if (state.lastSyncSummary.isNotBlank()) {
      Text(
        text = state.lastSyncSummary,
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
      )
    }

    if (!state.lastSyncError.isNullOrBlank()) {
      Text(
        text = state.lastSyncError,
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.error,
      )
    }

    // 主按钮：立即同步
    Surface(
      onClick = onSyncNow,
      enabled = state.isChannelReady && !state.isBusy,
      modifier = Modifier
        .fillMaxWidth()
        .height(48.dp),
      shape = RoundedCornerShape(14.dp),
      color = if (state.isChannelReady) {
        MaterialTheme.colorScheme.primary
      } else {
        MaterialTheme.colorScheme.surfaceContainerHigh
      },
      contentColor = if (state.isChannelReady) {
        MaterialTheme.colorScheme.onPrimary
      } else {
        MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.55f)
      },
    ) {
      Box(contentAlignment = Alignment.Center) {
        if (state.busyAction == CloudSyncViewState.BusyAction.SYNCING) {
          CircularProgressIndicator(
            modifier = Modifier.size(20.dp),
            strokeWidth = 2.dp,
            color = MaterialTheme.colorScheme.onPrimary,
          )
        } else {
          Text(
            text = stringResource(StringsR.string.cloud_sync_action_sync_now),
            style = MaterialTheme.typography.bodyLarge,
            fontWeight = FontWeight.SemiBold,
          )
        }
      }
    }

    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
      SecondaryActionButton(
        text = stringResource(StringsR.string.cloud_sync_action_upload),
        loading = state.busyAction == CloudSyncViewState.BusyAction.UPLOADING,
        enabled = state.isChannelReady && !state.isBusy,
        accentText = false,
        onClick = onUpload,
        modifier = Modifier.weight(1f),
      )
      SecondaryActionButton(
        text = stringResource(StringsR.string.cloud_sync_action_restore),
        loading = state.busyAction == CloudSyncViewState.BusyAction.LOADING_HISTORY,
        enabled = state.isChannelReady && !state.isBusy,
        accentText = false,
        onClick = onRestore,
        modifier = Modifier.weight(1f),
      )
    }
  }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun RemoteBackupDetectedSheet(
  prompt: CloudSyncViewState.RemoteFoundPrompt,
  onRestore: () -> Unit,
  onDismiss: () -> Unit,
) {
  ModalBottomSheet(
    onDismissRequest = onDismiss,
    sheetState = rememberBottomSheetState(
      initialValue = SheetValue.Hidden,
      enabledValues = setOf(SheetValue.Hidden, SheetValue.Expanded),
    ),
    containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
    shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
  ) {
    Column(
      modifier = Modifier
        .fillMaxWidth()
        .navigationBarsPadding()
        .padding(horizontal = 20.dp),
      verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      Text(
        text = stringResource(StringsR.string.cloud_sync_remote_found_title),
        style = MaterialTheme.typography.titleMedium,
        fontWeight = FontWeight.Bold,
        color = MaterialTheme.colorScheme.onSurface,
      )
      Text(
        text = stringResource(StringsR.string.cloud_sync_remote_found_desc),
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )

      Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        modifier = Modifier.fillMaxWidth(),
      ) {
        Column(
          modifier = Modifier.padding(14.dp),
          verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
          if (prompt.formattedTime.isNotBlank()) {
            Text(
              text = prompt.formattedTime,
              style = MaterialTheme.typography.labelMedium,
              fontWeight = FontWeight.SemiBold,
              color = MaterialTheme.colorScheme.primary,
            )
          }
          if (prompt.item.summary.isNotBlank()) {
            Text(
              text = prompt.item.summary,
              style = MaterialTheme.typography.bodyMedium,
              color = MaterialTheme.colorScheme.onSurface,
            )
          }
          if (prompt.item.deviceName.isNotBlank()) {
            Text(
              text = stringResource(StringsR.string.cloud_sync_history_from_device, prompt.item.deviceName),
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
        }
      }

      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        Surface(
          onClick = onDismiss,
          modifier = Modifier
            .weight(1f)
            .height(46.dp),
          shape = RoundedCornerShape(14.dp),
          color = MaterialTheme.colorScheme.surfaceContainerHigh,
        ) {
          Box(contentAlignment = Alignment.Center) {
            Text(
              text = stringResource(StringsR.string.cloud_sync_remote_found_later),
              style = MaterialTheme.typography.bodyMedium,
              fontWeight = FontWeight.Medium,
            )
          }
        }
        Surface(
          onClick = onRestore,
          modifier = Modifier
            .weight(1f)
            .height(46.dp),
          shape = RoundedCornerShape(14.dp),
          color = MaterialTheme.colorScheme.primary,
          contentColor = MaterialTheme.colorScheme.onPrimary,
        ) {
          Box(contentAlignment = Alignment.Center) {
            Text(
              text = stringResource(StringsR.string.cloud_sync_remote_found_restore),
              style = MaterialTheme.typography.bodyMedium,
              fontWeight = FontWeight.SemiBold,
            )
          }
        }
      }

      Spacer(modifier = Modifier.height(14.dp))
    }
  }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun RemoteHistoryRestoreSheet(
  sheet: CloudSyncViewState.HistorySheetState,
  isBusy: Boolean,
  onSelectItem: (String) -> Unit,
  onSelectMode: (BackupRestoreMode) -> Unit,
  onConfirm: () -> Unit,
  onDismiss: () -> Unit,
) {
  ModalBottomSheet(
    onDismissRequest = { if (!isBusy) onDismiss() },
    sheetState = rememberBottomSheetState(
      initialValue = SheetValue.Hidden,
      enabledValues = setOf(SheetValue.Hidden, SheetValue.Expanded),
    ),
    containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
    shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
  ) {
    Column(
      modifier = Modifier
        .fillMaxWidth()
        .navigationBarsPadding()
        .padding(horizontal = 20.dp),
      verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      Text(
        text = stringResource(StringsR.string.cloud_sync_history_title),
        style = MaterialTheme.typography.titleMedium,
        fontWeight = FontWeight.Bold,
        color = MaterialTheme.colorScheme.onSurface,
      )

      Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        sheet.items.forEach { item ->
          val selected = item.slotKey == sheet.selectedSlotKey
          val timeText = CloudSyncViewModel.formatSyncTime(item.exportedAtEpochMs)
          val titleText = if (item.isLatest) {
            if (timeText.isNotBlank()) "${item.displayDate} · $timeText" else item.displayDate
          } else {
            item.displayDate
          }
          Surface(
            onClick = { if (!isBusy) onSelectItem(item.slotKey) },
            shape = RoundedCornerShape(16.dp),
            color = if (selected) {
              MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.72f)
            } else {
              MaterialTheme.colorScheme.surfaceContainerHigh
            },
            modifier = Modifier.fillMaxWidth(),
          ) {
            Column(
              modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
              verticalArrangement = Arrangement.spacedBy(3.dp),
            ) {
              Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
              ) {
                Text(
                  text = titleText,
                  style = MaterialTheme.typography.bodyMedium,
                  fontWeight = FontWeight.SemiBold,
                  color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                )
                if (selected) {
                  Icon(
                    imageVector = ClioIcons.Check,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(18.dp),
                  )
                } else {
                  Text(
                    text = stringResource(
                      if (item.isLatest) StringsR.string.cloud_sync_history_latest_tag else StringsR.string.cloud_sync_history_daily_tag,
                    ),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                  )
                }
              }
              if (item.summary.isNotBlank()) {
                Text(
                  text = item.summary,
                  style = MaterialTheme.typography.bodySmall,
                  color = MaterialTheme.colorScheme.onSurface,
                  maxLines = 1,
                  overflow = TextOverflow.Ellipsis,
                )
              }
              if (item.deviceName.isNotBlank()) {
                Text(
                  text = stringResource(StringsR.string.cloud_sync_history_from_device, item.deviceName),
                  style = MaterialTheme.typography.labelSmall,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
              }
            }
          }
        }
      }

      Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        modifier = Modifier.fillMaxWidth(),
      ) {
        Column(modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)) {
          val modes = listOf(
            Triple(
              BackupRestoreMode.MERGE,
              stringResource(StringsR.string.settings_backup_restore_mode_merge),
              stringResource(StringsR.string.settings_backup_restore_mode_merge_desc),
            ),
            Triple(
              BackupRestoreMode.OVERWRITE,
              stringResource(StringsR.string.settings_backup_restore_mode_overwrite),
              stringResource(StringsR.string.settings_backup_restore_mode_overwrite_desc),
            ),
          )
          modes.forEach { (mode, title, desc) ->
            Row(
              modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .clickable(enabled = !isBusy) { onSelectMode(mode) }
                .padding(horizontal = 4.dp, vertical = 6.dp),
              verticalAlignment = Alignment.Top,
            ) {
              RadioButton(
                selected = sheet.restoreMode == mode,
                onClick = null,
              )
              Spacer(Modifier.width(8.dp))
              Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                  text = title,
                  style = MaterialTheme.typography.bodyMedium,
                  fontWeight = FontWeight.SemiBold,
                  color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                  text = desc,
                  style = MaterialTheme.typography.bodySmall,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
              }
            }
          }
        }
      }

      Surface(
        onClick = onConfirm,
        enabled = !isBusy,
        modifier = Modifier
          .fillMaxWidth()
          .height(48.dp),
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.primary,
        contentColor = MaterialTheme.colorScheme.onPrimary,
      ) {
        Box(contentAlignment = Alignment.Center) {
          if (isBusy) {
            CircularProgressIndicator(
              modifier = Modifier.size(20.dp),
              strokeWidth = 2.dp,
              color = MaterialTheme.colorScheme.onPrimary,
            )
          } else {
            Text(
              text = stringResource(StringsR.string.cloud_sync_history_confirm_button),
              style = MaterialTheme.typography.bodyLarge,
              fontWeight = FontWeight.SemiBold,
            )
          }
        }
      }

      Spacer(modifier = Modifier.height(14.dp))
    }
  }
}

@Composable
private fun SettingsCardContainer(
  content: @Composable () -> Unit,
) {
  Surface(
    modifier = Modifier.fillMaxWidth(),
    shape = RoundedCornerShape(20.dp),
    color = MaterialTheme.colorScheme.surfaceContainerLow,
    border = BorderStroke(
      width = 0.75.dp,
      color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f),
    ),
  ) {
    Column(
      modifier = Modifier
        .fillMaxWidth()
        .padding(16.dp),
      verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      content()
    }
  }
}

@Composable
private fun CloudInputField(
  value: String,
  onValueChange: (String) -> Unit,
  label: String,
  modifier: Modifier = Modifier,
  placeholder: String = "",
  enabled: Boolean = true,
  isPassword: Boolean = false,
  keyboardType: KeyboardType = KeyboardType.Text,
  trailingText: String? = null,
  onTrailingClick: (() -> Unit)? = null,
) {
  OutlinedTextField(
    value = value,
    onValueChange = onValueChange,
    enabled = enabled,
    singleLine = true,
    label = { Text(label) },
    placeholder = if (placeholder.isNotBlank()) {
      { Text(placeholder, color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.55f)) }
    } else {
      null
    },
    visualTransformation = if (isPassword) PasswordVisualTransformation() else VisualTransformation.None,
    keyboardOptions = KeyboardOptions(keyboardType = keyboardType),
    trailingIcon = if (trailingText != null && onTrailingClick != null) {
      {
        TextButton(onClick = onTrailingClick) {
          Text(
            text = trailingText,
            style = MaterialTheme.typography.labelMedium,
          )
        }
      }
    } else {
      null
    },
    shape = RoundedCornerShape(14.dp),
    colors = OutlinedTextFieldDefaults.colors(
      focusedContainerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
      unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
      disabledContainerColor = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.6f),
      focusedBorderColor = MaterialTheme.colorScheme.primary,
      unfocusedBorderColor = Color.Transparent,
      disabledBorderColor = Color.Transparent,
    ),
    modifier = modifier.fillMaxWidth(),
  )
}

@Composable
private fun SecondaryActionButton(
  text: String,
  loading: Boolean,
  enabled: Boolean,
  accentText: Boolean,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  Surface(
    onClick = onClick,
    enabled = enabled,
    modifier = modifier
      .fillMaxWidth()
      .height(44.dp),
    shape = RoundedCornerShape(14.dp),
    color = MaterialTheme.colorScheme.surfaceContainerHigh,
    contentColor = when {
      !enabled -> MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f)
      accentText -> MaterialTheme.colorScheme.primary
      else -> MaterialTheme.colorScheme.onSurface
    },
  ) {
    Box(contentAlignment = Alignment.Center) {
      if (loading) {
        CircularProgressIndicator(
          modifier = Modifier.size(18.dp),
          strokeWidth = 2.dp,
        )
      } else {
        Text(
          text = text,
          style = MaterialTheme.typography.bodyMedium,
          fontWeight = if (accentText) FontWeight.SemiBold else FontWeight.Medium,
        )
      }
    }
  }
}
