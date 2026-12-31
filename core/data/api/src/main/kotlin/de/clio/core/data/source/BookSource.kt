package de.clio.core.data.source

public enum class BookSourceType {
  Local,
  Audiobookshelf,
}

public data class BookSourceDescriptor(
  val id: String,
  val displayName: String,
  val type: BookSourceType,
  val isAvailable: Boolean = true,
)

/**
 * 书库来源抽象：当前提供本地目录实现，预留后续接入 Audiobookshelf (ABS) 远端书库。
 */
public interface BookSource {
  public val descriptor: BookSourceDescriptor
}

public interface BookSourceRegistry {
  public fun allSources(): List<BookSourceDescriptor>
}
