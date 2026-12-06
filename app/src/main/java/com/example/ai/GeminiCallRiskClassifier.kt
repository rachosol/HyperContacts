package com.example.ai

import android.content.Context
import android.util.Log
import com.example.R
import com.example.data.local.RiskLevel
import com.example.data.local.StirShakenStatus
import java.io.BufferedReader
import java.io.InputStreamReader
import java.io.OutputStreamWriter
import java.net.HttpURLConnection
import java.net.URL
import java.nio.charset.StandardCharsets
import java.util.Locale
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import org.json.JSONArray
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

class NoGeminiApiKeyException : Exception("No Gemini API key configured")

class GeminiCallRiskClassifier(private val context: Context) {

  /**
   * Evaluates unknown caller metadata with Gemini within [SCREENING_AI_TIMEOUT_MS] (1500 ms) when
   * the user has configured an optional Google AI Studio API key.
   *
   * When [customApiKey] is blank, returns `null` immediately with zero network traffic so
   * HyperShield runs 100% free and offline via the local rule/heuristic engine.
   */
  suspend fun classifyForCallScreening(
    metadata: IncomingCallMetadata,
    customApiKey: String = "",
  ): AiRiskClassification? =
    withContext(Dispatchers.IO) {
      val trimmedKey = customApiKey.trim()
      if (trimmedKey.isEmpty()) {
        return@withContext null
      }
      try {
        withTimeout(SCREENING_AI_TIMEOUT_MS) {
          val responseText = callGeminiRestApi(apiKey = trimmedKey, prompt = buildPrompt(metadata))
          parseJsonResult(responseText, fromAi = true)
        }
      } catch (e: TimeoutCancellationException) {
        Log.w(TAG, "Gemini screening timed out at ${SCREENING_AI_TIMEOUT_MS}ms")
        null
      } catch (e: CancellationException) {
        throw e
      } catch (t: Throwable) {
        Log.w(TAG, "Gemini call screening classification failed: ${t.javaClass.simpleName}")
        null
      }
    }

  /**
   * Evaluates metadata for the interactive Privacy Simulator UI on Dispatchers.IO with a strict
   * 1.5s timeout, catching all network/API/runtime failures so the caller always falls back cleanly
   * to the local heuristic engine without ever throwing or closing the modal.
   */
  suspend fun evaluateForDiagnostics(
    metadata: IncomingCallMetadata,
    customApiKey: String = "",
  ): Result<AiRiskClassification> =
    withContext(Dispatchers.IO) {
      val trimmedKey = customApiKey.trim()
      if (trimmedKey.isEmpty()) {
        return@withContext Result.failure(NoGeminiApiKeyException())
      }
      try {
        val result =
          withTimeout(SCREENING_AI_TIMEOUT_MS) {
            val responseText =
              callGeminiRestApi(apiKey = trimmedKey, prompt = buildPrompt(metadata))
            parseJsonResult(responseText, fromAi = true)
          }
        Result.success(result)
      } catch (e: TimeoutCancellationException) {
        Log.w(TAG, "Gemini diagnostic evaluation timed out after ${SCREENING_AI_TIMEOUT_MS}ms")
        Result.failure(e)
      } catch (e: CancellationException) {
        throw e
      } catch (t: Throwable) {
        Log.w(TAG, "Gemini diagnostic evaluation failed: ${t.javaClass.simpleName}")
        Result.failure(
          if (t is Exception) t else RuntimeException(t.message ?: t.javaClass.simpleName, t)
        )
      }
    }

  internal fun callGeminiRestApi(apiKey: String, prompt: String): String {
    val connection = (URL(GEMINI_REST_ENDPOINT).openConnection() as HttpURLConnection)
    return try {
      connection.requestMethod = "POST"
      connection.connectTimeout = SCREENING_AI_TIMEOUT_MS.toInt()
      connection.readTimeout = SCREENING_AI_TIMEOUT_MS.toInt()
      connection.doOutput = true
      connection.setRequestProperty("Content-Type", "application/json; charset=UTF-8")
      connection.setRequestProperty("x-goog-api-key", apiKey)

      val payload = buildRestRequestBody(prompt)
      OutputStreamWriter(connection.outputStream, StandardCharsets.UTF_8).use { writer ->
        writer.write(payload)
        writer.flush()
      }

      val statusCode = connection.responseCode
      val stream = if (statusCode in 200..299) connection.inputStream else connection.errorStream
      val rawBody =
        if (stream != null) {
          BufferedReader(InputStreamReader(stream, StandardCharsets.UTF_8)).use { it.readText() }
        } else {
          ""
        }

      if (statusCode !in 200..299) {
        val errorMsg =
          runCatching { JSONObject(rawBody).optJSONObject("error")?.optString("message") }
            .getOrNull()
            ?.takeIf { it.isNotBlank() } ?: "HTTP $statusCode"
        throw IllegalStateException("Gemini API error ($statusCode): $errorMsg")
      }

      extractTextFromRestResponse(rawBody)
    } finally {
      connection.disconnect()
    }
  }

  private fun buildRestRequestBody(prompt: String): String {
    val systemPart =
      JSONObject()
        .put(
          "text",
          "You are a mobile call-screening risk classifier. Evaluate ONLY the call metadata and return valid JSON with keys riskLevel (LOW, MEDIUM, or HIGH), category (short label), and reason (brief 1-sentence reason in the language matching the prompt locale).",
        )
    val systemInstruction = JSONObject().put("parts", JSONArray().put(systemPart))
    val userContent =
      JSONObject()
        .put("role", "user")
        .put("parts", JSONArray().put(JSONObject().put("text", prompt)))
    val generationConfig =
      JSONObject()
        .put("responseMimeType", "application/json")
        .put("maxOutputTokens", 256)
        .put("temperature", 0.1)

    return JSONObject()
      .put("systemInstruction", systemInstruction)
      .put("contents", JSONArray().put(userContent))
      .put("generationConfig", generationConfig)
      .toString()
  }

  internal fun extractTextFromRestResponse(rawBody: String): String {
    val root = JSONObject(rawBody)
    val candidates = root.optJSONArray("candidates")
    val firstCandidate = candidates?.optJSONObject(0)
    val parts = firstCandidate?.optJSONObject("content")?.optJSONArray("parts")
    val sb = StringBuilder()
    if (parts != null) {
      for (i in 0 until parts.length()) {
        val partText = parts.optJSONObject(i)?.optString("text").orEmpty()
        if (partText.isNotEmpty()) sb.append(partText)
      }
    }
    return sb.toString().trim()
  }

  internal fun parseJsonResult(jsonString: String, fromAi: Boolean): AiRiskClassification {
    val cleaned =
      jsonString
        .trim()
        .removePrefix("```json")
        .removePrefix("```")
        .removeSuffix("```")
        .trim()
    require(cleaned.isNotBlank()) { "Model returned an empty response." }
    val obj = JSONObject(cleaned)
    val level =
      when (obj.optString("riskLevel", "MEDIUM").uppercase(Locale.ROOT)) {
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
    private const val GEMINI_REST_ENDPOINT =
      "https://generativelanguage.googleapis.com/v1beta/models/gemini-2.5-flash-lite:generateContent"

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
