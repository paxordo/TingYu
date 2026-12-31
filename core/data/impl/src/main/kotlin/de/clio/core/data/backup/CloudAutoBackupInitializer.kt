package de.clio.core.data.backup

import android.app.Application
import de.clio.core.data.repo.CloudAutoBackupCoordinator
import de.clio.core.initializer.AppInitializer
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.ContributesIntoSet
import dev.zacsweers.metro.Inject

@ContributesIntoSet(AppScope::class)
@Inject
public class CloudAutoBackupInitializer(
  private val coordinator: CloudAutoBackupCoordinator,
) : AppInitializer {

  override fun onAppStart(application: Application) {
    coordinator.onAppOpened()
  }
}
