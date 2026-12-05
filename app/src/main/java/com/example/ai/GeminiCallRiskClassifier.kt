package com.example.ai

import android.content.Context
import android.util.Log
import com.example.R
import java.util.Locale
import com.example.data.local.RiskLevel
import com.example.data.local.StirShakenStatus
import com.google.firebase.Firebase
import com.google.firebase.FirebaseApp
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.withTimeout
import org.json.JSONObject

data class IncomingCallMetadata(
  val phoneNumber: String,
  val countryRegion: String,
  val hourOfDay: Int,
  val recentCallCount24h: Int,
  val cnapDisplayName: String?,
  val stirShakenStatus: StirShakenStatus,
)

data class AiRiskClassification(
  val riskLevel: RiskLevel,
  val reason: String,
  val category: String,
  val fromAi: Boolean,
)

class GeminiCallRiskClassifier(private val context: Context) {

  private val riskSchema by lazy {
    Schema.obj(
      properties =
        mapOf(
          "riskLevel" to
            Schema.enumeration(
              values = listOf("LOW", "MEDIUM", "HIGH"),
              description = "Spam risk level: LOW, MEDIUM, or HIGH",
            ),
          "category" to
            Schema.string(
              description = "Short category label such as Spam, Telemarketing, Delivery, Unknown, or Legitimate"
            ),
          "reason" to
            Schema.string(
              description = "Brief 1-sentence reason in the device language"
            ),
        )
    )
  }

  private fun buildConfig(level: ThinkingLevel) = generationConfig {
    responseMimeType = "application/json"
    responseSchema = riskSchema
    maxOutputTokens = 1024
    thinkingConfig = thinkingConfig { thinkingLevel = level }
  }

  // Ultra-fast model for strict 1.5-second CallScreeningService SLA
  private val fastModel: GenerativeModel by lazy {
    Firebase.ai.generativeModel(
      modelName = "gemini-3.5-flash-lite",
      generationConfig = buildConfig(ThinkingLevel.MINIMAL),
      systemInstruction =
        content {
          text(
            "You are a mobile call-screening risk classifier. Evaluate ONLY the call metadata and return JSON with riskLevel (LOW, MEDIUM, HIGH), category, and a short 1-sentence reason in the language matching the prompt locale."
          )
        },
    )
  }

  /**
   * Evaluates unknown caller metadata with Gemini within [SCREENING_AI_TIMEOUT_MS] (1500 ms).
   * Returns null on timeout or unavailable App Check/Firebase so CallScreeningService never misses
   * Telecom's strict screening deadline.
   */
  suspend fun classifyForCallScreening(metadata: IncomingCallMetadata): AiRiskClassification? {
    if (FirebaseApp.getApps(context).isEmpty()) {
      return null
    }
    return try {
      withTimeout(SCREENING_AI_TIMEOUT_MS) {
        val responseText = collectStreamedJson(fastModel, buildPrompt(metadata))
        parseJsonResult(responseText, fromAi = true)
      }
    } catch (e: TimeoutCancellationException) {
      Log.w(TAG, "Gemini screening timed out at ${SCREENING_AI_TIMEOUT_MS}ms", e)
      null
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      Log.e(TAG, "Gemini call screening classification failed", e)
      null
    }
  }

  /**
   * Evaluates metadata for the interactive Privacy tester UI, preserving real exceptions
   * (e.g., TimeoutCancellationException, App Check, or network errors) so errors surface transparently.
   */
  suspend fun evaluateForDiagnostics(metadata: IncomingCallMetadata): Result<AiRiskClassification> {
    return try {
      val result =
        withTimeout(SCREENING_AI_TIMEOUT_MS) {
          val responseText = collectStreamedJson(fastModel, buildPrompt(metadata))
          parseJsonResult(responseText, fromAi = true)
        }
      Result.success(result)
    } catch (e: TimeoutCancellationException) {
      Log.e(TAG, "Gemini diagnostic evaluation timed out after ${SCREENING_AI_TIMEOUT_MS}ms", e)
      Result.failure(e)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      Log.e(TAG, "Gemini diagnostic evaluation failed", e)
      Result.failure(e)
    }
  }

  private suspend fun collectStreamedJson(model: GenerativeModel, prompt: String): String {
    val buffer = StringBuilder()
    model.generateContentStream(prompt).collect { chunk ->
      val delta = chunk.text
      if (!delta.isNullOrEmpty()) {
        buffer.append(delta)
      }
    }
    return buffer.toString().trim()
  }

  private fun parseJsonResult(jsonString: String, fromAi: Boolean): AiRiskClassification {
    require(jsonString.isNotBlank()) { "Model returned an empty response." }
    val obj = JSONObject(jsonString)
    val level =
      when (obj.optString("riskLevel", "MEDIUM").uppercase()) {
        "HIGH" -> RiskLevel.HIGH
        "LOW" -> RiskLevel.SAFE
        else -> RiskLevel.CAUTION
      }
    val category = obj.optString("category", context.getString(R.string.cat_unclassified))
    val reason =
      obj.optString("reason").ifBlank {
        when (level) {
          RiskLevel.HIGH -> context.getString(R.string.ai_reason_high_default)
          RiskLevel.CAUTION -> context.getString(R.string.ai_reason_medium_default)
          RiskLevel.SAFE -> context.getString(R.string.ai_reason_low_default)
        }
      }
    return AiRiskClassification(
      riskLevel = level,
      reason = reason,
      category = category,
      fromAi = fromAi,
    )
  }

  private fun buildPrompt(metadata: IncomingCallMetadata): String {
    val lang = context.resources.configuration.locales[0]?.language ?: "es"
    return buildString {
      appendLine("Locale language code: $lang")
      appendLine("Incoming number: ${metadata.phoneNumber}")
      appendLine("Country/Region: ${metadata.countryRegion}")
      appendLine("Local hour (0-23): ${metadata.hourOfDay}")
      appendLine("Recent calls from this number (last 24h): ${metadata.recentCallCount24h}")
      appendLine("Carrier CNAP label: ${metadata.cnapDisplayName ?: "none"}")
      appendLine("STIR/SHAKEN attestation: ${metadata.stirShakenStatus.name}")
      appendLine(
        "Classify riskLevel as HIGH (likely spam/robocall/telemarketing/scam), MEDIUM (unknown suspicious or commercial), or LOW (likely legitimate)."
      )
    }
  }

  companion object {
    private const val TAG = "GeminiCallRisk"
    const val SCREENING_AI_TIMEOUT_MS = 1_500L

    private val dialPrefixToIso: List<Pair<String, String>> =
      listOf(
        "+351" to "PT",
        "+34" to "ES",
        "+52" to "MX",
        "+54" to "AR",
        "+57" to "CO",
        "+56" to "CL",
        "+51" to "PE",
        "+44" to "GB",
        "+33" to "FR",
        "+49" to "DE",
        "+39" to "IT",
        "+55" to "BR",
        "+86" to "CN",
        "+81" to "JP",
        "+82" to "KR",
        "+7" to "RU",
      )

    fun inferCountryRegion(phoneNumber: String, context: Context? = null): String {
      val clean = phoneNumber.trim().replace(" ", "")
      val effectiveLocale =
        context?.resources?.configuration?.locales?.takeIf { !it.isEmpty }?.get(0)
          ?: Locale.getDefault()

      if (clean.startsWith("+1")) {
        val label =
          if (effectiveLocale.language == "en") "North America"
          else Locale("", "US").getDisplayCountry(effectiveLocale).ifBlank { "North America" }
        return context?.getString(R.string.region_country_code_format, label, "+1")
          ?: "$label (+1)"
      }

      for ((prefix, iso) in dialPrefixToIso) {
        if (clean.startsWith(prefix)) {
          val countryName =
            Locale("", iso).getDisplayCountry(effectiveLocale).ifBlank { iso }
          return context?.getString(R.string.region_country_code_format, countryName, prefix)
            ?: "$countryName ($prefix)"
        }
      }

      return if (clean.startsWith("+")) {
        val code = clean.take(4)
        context?.getString(R.string.region_international_format, code)
          ?: "International ($code)"
      } else {
        context?.getString(R.string.region_local_national) ?: "Local / National"
      }
    }
  }
}
