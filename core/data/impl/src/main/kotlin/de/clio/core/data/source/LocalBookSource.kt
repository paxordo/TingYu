package de.clio.core.data.source

import de.clio.core.common.AppLocaleHelper
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.ContributesBinding
import dev.zacsweers.metro.ContributesIntoSet
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn

@SingleIn(AppScope::class)
@ContributesIntoSet(AppScope::class)
@Inject
public class LocalBookSource : BookSource {
  override val descriptor: BookSourceDescriptor
    get() = BookSourceDescriptor(
      id = "local",
      displayName = AppLocaleHelper.pick("本地", "Local"),
      type = BookSourceType.Local,
      isAvailable = true,
    )
}

@SingleIn(AppScope::class)
@ContributesBinding(AppScope::class)
@Inject
public class BookSourceRegistryImpl(
  private val sources: Set<@JvmSuppressWildcards BookSource>,
) : BookSourceRegistry {
  override fun allSources(): List<BookSourceDescriptor> = sources
    .map { it.descriptor }
    .sortedBy { it.type.ordinal }
}
