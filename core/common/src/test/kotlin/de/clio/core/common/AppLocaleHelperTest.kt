package de.clio.core.common

import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Locale

class AppLocaleHelperTest {

  @After
  fun tearDown() {
    AppLocaleHelper.setSystemLocale(null)
    AppLocaleHelper.setOverrideLocale(null)
  }

  @Test
  fun `fromLanguageTag maps empty, zh, and en cleanly`() {
    assertEquals(AppLanguageOption.FollowSystem, AppLanguageOption.fromLanguageTag(null))
    assertEquals(AppLanguageOption.FollowSystem, AppLanguageOption.fromLanguageTag(""))
    assertEquals(AppLanguageOption.SimplifiedChinese, AppLanguageOption.fromLanguageTag("zh-CN"))
    assertEquals(AppLanguageOption.SimplifiedChinese, AppLanguageOption.fromLanguageTag("zh-Hans-CN"))
    assertEquals(AppLanguageOption.English, AppLanguageOption.fromLanguageTag("en"))
    assertEquals(AppLanguageOption.English, AppLanguageOption.fromLanguageTag("en-US"))
    assertEquals(AppLanguageOption.FollowSystem, AppLanguageOption.fromLanguageTag("fr"))
  }

  @Test
  fun `pick switches cleanly between Chinese and English override locales`() {
    AppLocaleHelper.setOverrideLocale(Locale.SIMPLIFIED_CHINESE)
    assertTrue(AppLocaleHelper.isChinese())
    assertEquals("本地", AppLocaleHelper.pick("本地", "Local"))

    AppLocaleHelper.setOverrideLocale(Locale.ENGLISH)
    assertFalse(AppLocaleHelper.isChinese())
    assertEquals("Local", AppLocaleHelper.pick("本地", "Local"))
  }

  @Test
  fun `locale change listener fires on changes and forceNotify, incrementing localeVersion`() {
    var notifications = 0
    val startVersion = AppLocaleHelper.localeVersion.value
    val removeListener = AppLocaleHelper.addLocaleChangeListener { notifications++ }
    try {
      AppLocaleHelper.setOverrideLocale(Locale.ENGLISH)
      assertEquals(1, notifications)
      assertEquals(startVersion + 1, AppLocaleHelper.localeVersion.value)

      AppLocaleHelper.setOverrideLocale(Locale.ENGLISH)
      assertEquals(1, notifications)

      AppLocaleHelper.setOverrideLocale(Locale.ENGLISH, forceNotify = true)
      assertEquals(2, notifications)
      assertEquals(startVersion + 2, AppLocaleHelper.localeVersion.value)

      AppLocaleHelper.setSystemLocale(Locale.SIMPLIFIED_CHINESE)
      AppLocaleHelper.setOverrideLocale(null)
      assertEquals(3, notifications)
      assertTrue(AppLocaleHelper.isChinese())
    } finally {
      removeListener()
    }
  }
}
