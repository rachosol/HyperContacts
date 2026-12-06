package com.example

import android.app.NotificationManager
import android.content.Context
import android.content.res.Configuration
import android.os.LocaleList
import androidx.test.core.app.ApplicationProvider
import com.example.ai.GeminiCallRiskClassifier
import java.util.Locale
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.xmlpull.v1.XmlPullParser

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], application = HyperContactsApp::class)
class LocalizationRobolectricTest {

  private fun localizedContext(base: Context, languageTag: String): Context {
    val locale = Locale.forLanguageTag(languageTag)
    val config = Configuration(base.resources.configuration)
    config.setLocales(LocaleList(locale))
    return base.createConfigurationContext(config)
  }

  @Test
  fun localesConfigDeclaresAllTenSupportedLocales() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val parser = context.resources.getXml(R.xml.locales_config)
    val declared = mutableListOf<String>()
    var event = parser.eventType
    while (event != XmlPullParser.END_DOCUMENT) {
      if (event == XmlPullParser.START_TAG && parser.name == "locale") {
        val name = parser.getAttributeValue("http://schemas.android.com/apk/res/android", "name")
        if (!name.isNullOrBlank()) {
          declared.add(name)
        }
      }
      event = parser.next()
    }
    assertEquals(
      listOf("es", "en", "pt", "fr", "de", "it", "zh-CN", "ja", "ko", "ru"),
      declared,
    )
  }

  @Test
  fun allTenLocalesResolveCoreStringsAndPlurals() {
    val base = ApplicationProvider.getApplicationContext<Context>()
    val expectedCredits =
      mapOf(
        "es" to "Creado por Ramiro Choperena",
        "en" to "Created by Ramiro Choperena",
        "pt" to "Criado por Ramiro Choperena",
        "fr" to "Créé par Ramiro Choperena",
        "de" to "Erstellt von Ramiro Choperena",
        "it" to "Creato da Ramiro Choperena",
        "zh-CN" to "由 Ramiro Choperena 创建",
        "ja" to "作成者: Ramiro Choperena",
        "ko" to "제작: Ramiro Choperena",
        "ru" to "Создано Ramiro Choperena",
      )

    for ((tag, expectedCredit) in expectedCredits) {
      val ctx = localizedContext(base, tag)
      assertEquals("Credits mismatch for $tag", expectedCredit, ctx.getString(R.string.credits_created_by))
      assertTrue("Ongoing call channel empty for $tag", ctx.getString(R.string.channel_ongoing_call_name).isNotBlank())
      assertTrue("Rule prefix empty for $tag", ctx.getString(R.string.rule_type_prefix).isNotBlank())
      assertTrue("Local/national empty for $tag", ctx.getString(R.string.region_local_national).isNotBlank())

      val pluralOne = ctx.resources.getQuantityString(R.plurals.contacts_count_subtitle, 1, 1)
      val pluralFive = ctx.resources.getQuantityString(R.plurals.contacts_count_subtitle, 5, 5)
      assertTrue("Plural(1) should contain 1 for $tag: $pluralOne", pluralOne.contains("1"))
      assertTrue("Plural(5) should contain 5 for $tag: $pluralFive", pluralFive.contains("5"))

      assertTrue("Sources button empty for $tag", ctx.getString(R.string.contacts_sources_btn).isNotBlank())
      assertTrue("Simulator title empty for $tag", ctx.getString(R.string.sim_dialog_title).isNotBlank())
      assertTrue("Filtered alerts tab empty for $tag", ctx.getString(R.string.filtered_tab_alerts).isNotBlank())
      val attemptsTwo = ctx.resources.getQuantityString(R.plurals.filtered_attempts_count, 2, 2)
      assertTrue("Attempts plural(2) should contain 2 for $tag: $attemptsTwo", attemptsTwo.contains("2"))
      val srcCount = ctx.resources.getQuantityString(R.plurals.contacts_source_count, 3, 3)
      assertTrue("Source count plural(3) should contain 3 for $tag: $srcCount", srcCount.contains("3"))
    }
  }

  @Test
  fun russianPluralsFollowSlavicCldrForms() {
    val base = ApplicationProvider.getApplicationContext<Context>()
    val ruCtx = localizedContext(base, "ru")

    val one = ruCtx.resources.getQuantityString(R.plurals.contacts_count_subtitle, 1, 1)
    val few = ruCtx.resources.getQuantityString(R.plurals.contacts_count_subtitle, 2, 2)
    val many = ruCtx.resources.getQuantityString(R.plurals.contacts_count_subtitle, 5, 5)
    val twentyOne = ruCtx.resources.getQuantityString(R.plurals.contacts_count_subtitle, 21, 21)
    val twentyFour = ruCtx.resources.getQuantityString(R.plurals.contacts_count_subtitle, 24, 24)
    val twentyFive = ruCtx.resources.getQuantityString(R.plurals.contacts_count_subtitle, 25, 25)

    assertTrue("Expected singular 'контакт ' in $one", one.contains("1 контакт "))
    assertTrue("Expected paucal 'контакта' in $few", few.contains("2 контакта"))
    assertTrue("Expected genitive plural 'контактов' in $many", many.contains("5 контактов"))
    assertTrue("Expected singular form for 21 in $twentyOne", twentyOne.contains("21 контакт "))
    assertTrue("Expected paucal form for 24 in $twentyFour", twentyFour.contains("24 контакта"))
    assertTrue("Expected genitive plural for 25 in $twentyFive", twentyFive.contains("25 контактов"))

    assertEquals("1 попытка", ruCtx.resources.getQuantityString(R.plurals.filtered_attempts_count, 1, 1))
    assertEquals("3 попытки", ruCtx.resources.getQuantityString(R.plurals.filtered_attempts_count, 3, 3))
    assertEquals("5 попыток", ruCtx.resources.getQuantityString(R.plurals.filtered_attempts_count, 5, 5))
  }

  @Test
  fun englishAndSpanishPluralsDistinguishSingularAndPlural() {
    val base = ApplicationProvider.getApplicationContext<Context>()
    val enCtx = localizedContext(base, "en")
    val esCtx = localizedContext(base, "es")

    assertEquals("1 recording deleted", enCtx.resources.getQuantityString(R.plurals.msg_recordings_deleted_count, 1, 1))
    assertEquals("3 recordings deleted", enCtx.resources.getQuantityString(R.plurals.msg_recordings_deleted_count, 3, 3))

    assertEquals("1 grabación eliminada", esCtx.resources.getQuantityString(R.plurals.msg_recordings_deleted_count, 1, 1))
    assertEquals("3 grabaciones eliminadas", esCtx.resources.getQuantityString(R.plurals.msg_recordings_deleted_count, 3, 3))

    assertEquals("1 attempt", enCtx.resources.getQuantityString(R.plurals.filtered_attempts_count, 1, 1))
    assertEquals("4 attempts", enCtx.resources.getQuantityString(R.plurals.filtered_attempts_count, 4, 4))
    assertEquals("1 intento", esCtx.resources.getQuantityString(R.plurals.filtered_attempts_count, 1, 1))
    assertEquals("4 intentos", esCtx.resources.getQuantityString(R.plurals.filtered_attempts_count, 4, 4))
  }

  @Test
  fun inferCountryRegionUsesActiveLocale() {
    val base = ApplicationProvider.getApplicationContext<Context>()
    val enCtx = localizedContext(base, "en")
    val esCtx = localizedContext(base, "es")
    val ruCtx = localizedContext(base, "ru")

    assertEquals("Spain (+34)", GeminiCallRiskClassifier.inferCountryRegion("+34612345678", enCtx))
    assertEquals("España (+34)", GeminiCallRiskClassifier.inferCountryRegion("+34612345678", esCtx))
    assertEquals("Испания (+34)", GeminiCallRiskClassifier.inferCountryRegion("+34612345678", ruCtx))
    assertEquals("Local / National", GeminiCallRiskClassifier.inferCountryRegion("612345678", enCtx))
    assertEquals("Local / Nacional", GeminiCallRiskClassifier.inferCountryRegion("612345678", esCtx))
  }

  @Test
  fun liveLocaleConfigurationChangeUpdatesLocaleTagAndNotificationChannels() {
    val app = ApplicationProvider.getApplicationContext<HyperContactsApp>()
    val nm = app.getSystemService(NotificationManager::class.java)
    val initialTag = app.localeTag.value

    val ruConfig = Configuration(app.resources.configuration)
    ruConfig.setLocales(LocaleList(Locale.forLanguageTag("ru")))
    @Suppress("DEPRECATION")
    app.resources.updateConfiguration(ruConfig, app.resources.displayMetrics)
    app.onLocaleConfigurationChanged(ruConfig)

    assertNotEquals(initialTag, app.localeTag.value)
    assertTrue(app.localeTag.value.startsWith("ru"))
    val channel = nm.getNotificationChannel(HyperContactsApp.CHANNEL_ONGOING_CALL)
    assertEquals("Текущие вызовы", channel?.name?.toString())
  }

  @Test
  fun allTenLocalesProvideOfflineHyperShieldAndOptionalGeminiApiKeyStrings() {
    val tags = listOf("en", "es", "pt", "fr", "de", "it", "zh-CN", "ja", "ko", "ru")
    val base = ApplicationProvider.getApplicationContext<Context>()
    val resIds =
      listOf(
        R.string.sim_try_another_btn,
        R.string.sim_detail_gemini_no_key_offline,
        R.string.privacy_gemini_api_key_title,
        R.string.privacy_gemini_api_key_hint,
        R.string.privacy_gemini_api_key_note,
        R.string.privacy_gemini_api_key_status_offline,
        R.string.privacy_gemini_api_key_status_configured,
        R.string.privacy_gemini_api_key_clear_btn,
        R.string.cd_toggle_api_key_visibility,
      )
    for (tag in tags) {
      val cfg = Configuration(base.resources.configuration)
      cfg.setLocales(LocaleList(Locale.forLanguageTag(tag)))
      val locCtx = base.createConfigurationContext(cfg)
      for (id in resIds) {
        val text = locCtx.getString(id)
        assertTrue("Expected non-blank string for $tag / $id", text.isNotBlank())
      }
    }
  }
}
