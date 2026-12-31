package de.clio.core.data.repo

import de.clio.core.data.backup.AutoBackupTrigger

public interface CloudAutoBackupCoordinator {

  public fun onAppOpened()

  public fun onListeningSessionEnded()

  public suspend fun runAutoBackupIfDue(trigger: AutoBackupTrigger): Boolean
}
