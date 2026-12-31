package de.clio.features.settings

internal sealed interface SettingsViewEffect {
  data object DeveloperMenuUnlocked : SettingsViewEffect

  data class BackupExported(
    val booksCount: Int,
    val bookmarksCount: Int,
  ) : SettingsViewEffect

  data class BackupExportFailed(val reason: String) : SettingsViewEffect

  data object BackupImportInvalid : SettingsViewEffect

  data class BackupImportFailed(val reason: String) : SettingsViewEffect

  data class BackupRestored(
    val matchedBooks: Int,
    val unmatchedBooks: Int,
    val restoredBookmarks: Int,
    val restoredStats: Int,
  ) : SettingsViewEffect

  data object StatisticsCleared : SettingsViewEffect

  data class AutoBackupMessage(val message: String) : SettingsViewEffect

  data object GitHubLinkNotConfigured : SettingsViewEffect
}
