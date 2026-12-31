package de.clio.core.common

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import java.util.Locale
import java.util.concurrent.CopyOnWriteArrayList

public enum class AppLanguageOption(public val languageTag: String) {
  FollowSystem(""),
  SimplifiedChinese("zh-CN"),
  English("en"),
  ;

  public companion object {
    public fun fromLanguageTag(tag: String?): AppLanguageOption {
      val normalized = tag?.trim().orEmpty()
      if (normalized.isEmpty()) return FollowSystem
      return when {
        normalized.startsWith("zh", ignoreCase = true) -> SimplifiedChinese
        normalized.startsWith("en", ignoreCase = true) -> English
        else -> FollowSystem
      }
    }
  }
}

public object AppLocaleHelper {
  @Volatile
  private var overrideLocale: Locale? = null

  @Volatile
  private var systemLocale: Locale? = null

  private val localeChangeListeners = CopyOnWriteArrayList<() -> Unit>()

  public val localeVersion: StateFlow<Int>
    field = MutableStateFlow(0)

  public fun setSystemLocale(locale: Locale?) {
    val previousTag = systemLocale?.toLanguageTag()
    val nextTag = locale?.toLanguageTag()
    systemLocale = locale
    if (overrideLocale == null && previousTag != nextTag) {
      notifyLocaleChanged()
    }
  }

  public fun setOverrideLocale(
    locale: Locale?,
    forceNotify: Boolean = false,
  ) {
    val previousTag = overrideLocale?.toLanguageTag()
    val nextTag = locale?.toLanguageTag()
    overrideLocale = locale
    if (forceNotify || previousTag != nextTag) {
      notifyLocaleChanged()
    }
  }

  public fun notifyLocaleChanged() {
    localeVersion.value = localeVersion.value + 1
    localeChangeListeners.forEach { listener ->
      try {
        listener()
      } catch (_: Exception) {
      }
    }
  }

  public fun addLocaleChangeListener(listener: () -> Unit): () -> Unit {
    localeChangeListeners.add(listener)
    return { localeChangeListeners.remove(listener) }
  }

  public fun overrideLocaleOrNull(): Locale? = overrideLocale

  public fun currentLocale(): Locale = overrideLocale ?: systemLocale ?: Locale.getDefault()

  public fun isChinese(locale: Locale = currentLocale()): Boolean =
    locale.language.equals("zh", ignoreCase = true)

  public fun pick(
    zh: String,
    en: String,
    locale: Locale = currentLocale(),
  ): String = if (isChinese(locale)) zh else en
}
