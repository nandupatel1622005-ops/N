package com.example.ai

import android.util.Log
import com.example.data.AppRule
import com.example.data.InstalledAppUsage
import com.example.data.WebCategory
import com.example.data.WebFilterAction
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withTimeout
import org.json.JSONObject

data class WebsiteSafetyAnalysis(
    val domain: String,
    val category: WebCategory,
    val safetyRating: String,
    val adultContentDetected: Boolean,
    val recommendedAction: WebFilterAction,
    val ageRecommendation: String,
    val reason: String,
)

class GeminiSafetyAssistant {

    private val websiteSchema = Schema.obj(
        properties = mapOf(
            "domain" to Schema.string(description = "Normalized lowercase hostname without scheme or path"),
            "category" to Schema.enumeration(
                values = listOf("ADULT", "SOCIAL", "GAMING", "GAMBLING", "VIDEO", "SHOPPING", "FORUMS", "CUSTOM"),
                description = "Primary website category"
            ),
            "safetyRating" to Schema.enumeration(
                values = listOf("SAFE", "CAUTION", "BLOCK"),
                description = "Child safety assessment rating"
            ),
            "adultContentDetected" to Schema.boolean(description = "True if the domain is likely associated with adult, explicit, or NSFW content"),
            "recommendedAction" to Schema.enumeration(
                values = listOf("BLOCK", "ALLOW"),
                description = "Recommended parental control action"
            ),
            "ageRecommendation" to Schema.string(description = "Short age guideline such as All Ages, 13+, or 18+"),
            "reason" to Schema.string(description = "Concise 1-2 sentence explanation for parents"),
        )
    )

    private fun websiteConfig(level: ThinkingLevel) = generationConfig {
        responseMimeType = "application/json"
        responseSchema = websiteSchema
        maxOutputTokens = 4096
        thinkingConfig = thinkingConfig {
            thinkingLevel = level
        }
    }

    private fun coachConfig(level: ThinkingLevel) = generationConfig {
        maxOutputTokens = 1024
        thinkingConfig = thinkingConfig {
            thinkingLevel = level
        }
    }

    private val primaryWebsiteModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-4-hydrogen",
            generationConfig = websiteConfig(ThinkingLevel.LOW)
        )
    }

    private val fallbackWebsiteModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-3.5-flash-lite",
            generationConfig = websiteConfig(ThinkingLevel.MINIMAL)
        )
    }

    private val primaryCoachModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-4-hydrogen",
            generationConfig = coachConfig(ThinkingLevel.LOW)
        )
    }

    private val fallbackCoachModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-3.5-flash-lite",
            generationConfig = coachConfig(ThinkingLevel.MINIMAL)
        )
    }

    private fun isTransientAiFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) return true
        if (e is ServerException) {
            val message = e.message.orEmpty().lowercase()
            if ("app check" in message || NON_TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message)) {
                return false
            }
            return TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message) ||
                TRANSIENT_SERVER_ERROR_PHRASES.any { it in message }
        }
        return false
    }

    private suspend fun <T> runWithFallback(
        primary: GenerativeModel,
        fallback: GenerativeModel,
        block: suspend (GenerativeModel) -> T,
    ): T {
        try {
            return withTimeout(PRIMARY_TIMEOUT_MS) { block(primary) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary model timed out after ${PRIMARY_TIMEOUT_MS}ms; falling back", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientAiFailure(e)) throw e
            Log.w(TAG, "Primary model hit transient error; falling back", e)
        }
        return withTimeout(FALLBACK_TIMEOUT_MS) { block(fallback) }
    }

    suspend fun analyzeWebsite(rawUrl: String): Result<WebsiteSafetyAnalysis> {
        val domain = normalizeDomain(rawUrl)
        if (domain.length < 3) {
            return Result.failure(IllegalArgumentException("Please enter a valid website URL or domain."))
        }
        return try {
            val prompt = """
                You are a family internet safety analyst for a parental control app called Nandu.
                Assess the following website domain for child & teen safety:
                Domain: $domain
                Return accurate categorization, whether it likely contains adult/explicit/gambling/unsafe content,
                a safety rating (SAFE, CAUTION, or BLOCK), a recommended action (BLOCK or ALLOW),
                an age guideline, and a concise 1-2 sentence reason for parents.
            """.trimIndent()

            val jsonText = runWithFallback(primaryWebsiteModel, fallbackWebsiteModel) { model ->
                val buffer = StringBuilder()
                model.generateContentStream(prompt).collect { chunk ->
                    val delta = chunk.text
                    if (!delta.isNullOrEmpty()) {
                        buffer.append(delta)
                    }
                }
                buffer.toString()
            }

            if (jsonText.isBlank()) {
                return Result.failure(IllegalStateException("Gemini returned an empty response."))
            }

            val json = JSONObject(jsonText)
            val analysis = WebsiteSafetyAnalysis(
                domain = json.optString("domain", domain).ifBlank { domain }.lowercase(),
                category = WebCategory.fromRaw(json.optString("category", "CUSTOM")),
                safetyRating = json.optString("safetyRating", "CAUTION").uppercase(),
                adultContentDetected = json.optBoolean("adultContentDetected", false),
                recommendedAction = WebFilterAction.fromRaw(json.optString("recommendedAction", "BLOCK")),
                ageRecommendation = json.optString("ageRecommendation", "13+"),
                reason = json.optString("reason", "Review before allowing access."),
            )
            Result.success(analysis)
        } catch (e: TimeoutCancellationException) {
            Log.e(TAG, "Website analysis timed out", e)
            Result.failure(Exception("Website check timed out. Please try again."))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Website analysis failed", e)
            Result.failure(e)
        }
    }

    suspend fun streamUsageInsight(
        childName: String,
        dailyLimitMinutes: Int,
        installedApps: List<InstalledAppUsage>,
        appRules: List<AppRule>,
        onChunk: (String) -> Unit,
    ): Result<String> {
        val mergedSummary = if (installedApps.isNotEmpty()) {
            installedApps
                .filter { it.usedTodayMinutes > 0 }
                .take(8)
                .joinToString("\n") { "- ${it.appName} (${it.category}): ${it.usedTodayMinutes} min today" }
        } else {
            ""
        }
        val rulesSummary = appRules
            .take(8)
            .joinToString("\n") { "- ${it.appName} (${it.category}): ${it.usedTodayMinutes} min used / ${it.dailyLimitMinutes} min limit (${if (it.allowed) "allowed" else "paused"})" }

        val prompt = """
            You are a warm, supportive digital wellbeing coach inside the Nandu parental control app.
            Child name: $childName
            Daily screen time goal: $dailyLimitMinutes minutes.
            Today's app usage:
            ${mergedSummary.ifBlank { "No foreground usage minutes recorded yet today." }}
            Active app rules:
            ${rulesSummary.ifBlank { "No per-app limits set yet." }}

            Provide a concise summary (3 short bullet points) for the parent:
            1) Key screen time takeaway
            2) One healthy habit or limit suggestion
            3) One encouraging conversation starter with $childName
            Keep it under 110 words and friendly.
        """.trimIndent()

        return try {
            val fullText = runWithFallback(primaryCoachModel, fallbackCoachModel) { model ->
                val accumulated = StringBuilder()
                model.generateContentStream(prompt).collect { chunk ->
                    val delta = chunk.text
                    if (!delta.isNullOrEmpty()) {
                        accumulated.append(delta)
                        onChunk(accumulated.toString())
                    }
                }
                accumulated.toString()
            }
            if (fullText.isBlank()) {
                Result.failure(IllegalStateException("Gemini returned an empty response."))
            } else {
                Result.success(fullText)
            }
        } catch (e: TimeoutCancellationException) {
            Log.e(TAG, "Usage insight timed out", e)
            Result.failure(Exception("AI insight timed out. Please try again."))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Usage insight failed", e)
            Result.failure(e)
        }
    }

    companion object {
        private const val TAG = "GeminiSafety"
        private const val PRIMARY_TIMEOUT_MS = 25_000L
        private const val FALLBACK_TIMEOUT_MS = 35_000L
        private val TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:429|503|504)\\b")
        private val NON_TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:400|401|403)\\b")
        private val TRANSIENT_SERVER_ERROR_PHRASES = listOf(
            "unavailable", "overloaded", "high demand", "resource exhausted",
            "resource_exhausted", "quota", "rate limit", "too many requests",
            "deadline exceeded",
        )

        fun normalizeDomain(raw: String): String {
            val cleaned = raw.trim()
                .lowercase()
                .removePrefix("https://")
                .removePrefix("http://")
                .removePrefix("www.")
                .substringBefore('/')
                .substringBefore('?')
                .substringBefore('#')
                .substringBefore(':')
            return cleaned.take(150)
        }
    }
}
