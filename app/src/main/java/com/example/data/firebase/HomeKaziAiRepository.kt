package com.example.data.firebase

import android.graphics.Bitmap
import android.util.Log
import com.example.data.model.Booking
import com.example.data.model.ChatMessage
import com.example.data.model.ServiceCategory
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withTimeout
import org.json.JSONObject

data class AiJobEstimate(
    val recommendedCategory: String,
    val estimatedHours: Int,
    val estimatedPriceRange: String,
    val checklistTasks: List<String>,
    val matchingTip: String
)

data class AiListingDraft(
    val title: String,
    val description: String,
    val bio: String,
    val suggestedPrice: Int,
    val portfolioTags: List<String>
)

class HomeKaziAiRepository {

    private companion object {
        const val TAG = "HomeKaziAI"
        const val PRIMARY_MODEL = "gemini-4-hydrogen"
        const val FALLBACK_MODEL = "gemini-3.5-flash-lite"
        const val PRIMARY_TIMEOUT_MS = 25_000L
        const val FALLBACK_TIMEOUT_MS = 35_000L

        val TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:429|503|504)\\b")
        val NON_TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:400|401|403)\\b")
        val TRANSIENT_SERVER_ERROR_PHRASES = listOf(
            "unavailable",
            "overloaded",
            "high demand",
            "resource exhausted",
            "resource_exhausted",
            "quota",
            "rate limit",
            "too many requests",
            "deadline exceeded"
        )
    }

    private val jobEstimateSchema = Schema.obj(
        properties = mapOf(
            "recommendedCategory" to Schema.enumeration(
                values = listOf("house_cleaning", "laundry", "landscaping"),
                description = "Best matching HomeKazi service category key"
            ),
            "estimatedHours" to Schema.integer(description = "Estimated hours required (1 to 10)"),
            "estimatedPriceRange" to Schema.string(description = "Estimated price range in USD like '$50 - $80'"),
            "checklistTasks" to Schema.array(
                items = Schema.string(),
                description = "4 to 6 concise actionable tasks for the service worker"
            ),
            "matchingTip" to Schema.string(description = "Brief tip for booking the right pro")
        )
    )

    private val listingDraftSchema = Schema.obj(
        properties = mapOf(
            "title" to Schema.string(description = "Clear, inviting marketplace listing title under 75 characters"),
            "description" to Schema.string(description = "Detailed 2-3 sentence service description"),
            "bio" to Schema.string(description = "Trust-building 1-2 sentence worker bio"),
            "suggestedPrice" to Schema.integer(description = "Suggested price in USD (integer)"),
            "portfolioTags" to Schema.array(
                items = Schema.string(),
                description = "3 to 5 short highlight tags (each under 24 characters)"
            )
        )
    )

    private fun estimateConfig(level: ThinkingLevel) = generationConfig {
        responseMimeType = "application/json"
        responseSchema = jobEstimateSchema
        maxOutputTokens = 4096
        thinkingConfig = thinkingConfig {
            thinkingLevel = level
        }
    }

    private fun listingConfig(level: ThinkingLevel) = generationConfig {
        responseMimeType = "application/json"
        responseSchema = listingDraftSchema
        maxOutputTokens = 4096
        thinkingConfig = thinkingConfig {
            thinkingLevel = level
        }
    }

    private val primaryEstimateModel by lazy {
        Firebase.ai.generativeModel(
            modelName = PRIMARY_MODEL,
            generationConfig = estimateConfig(ThinkingLevel.LOW),
            systemInstruction = content {
                text("You are a practical home services estimator for HomeKazi (House Cleaning, Laundry Care, Landscaping). Be accurate, concise, and helpful.")
            }
        )
    }

    private val fallbackEstimateModel by lazy {
        Firebase.ai.generativeModel(
            modelName = FALLBACK_MODEL,
            generationConfig = estimateConfig(ThinkingLevel.MINIMAL),
            systemInstruction = content {
                text("You are a practical home services estimator for HomeKazi (House Cleaning, Laundry Care, Landscaping). Be accurate, concise, and helpful.")
            }
        )
    }

    private val primaryListingModel by lazy {
        Firebase.ai.generativeModel(
            modelName = PRIMARY_MODEL,
            generationConfig = listingConfig(ThinkingLevel.LOW),
            systemInstruction = content {
                text("You write clear, trustworthy home service marketplace listings for HomeKazi workers.")
            }
        )
    }

    private val fallbackListingModel by lazy {
        Firebase.ai.generativeModel(
            modelName = FALLBACK_MODEL,
            generationConfig = listingConfig(ThinkingLevel.MINIMAL),
            systemInstruction = content {
                text("You write clear, trustworthy home service marketplace listings for HomeKazi workers.")
            }
        )
    }

    private val primaryReplyModel by lazy {
        Firebase.ai.generativeModel(
            modelName = PRIMARY_MODEL,
            generationConfig = generationConfig {
                thinkingConfig = thinkingConfig {
                    thinkingLevel = ThinkingLevel.LOW
                }
            },
            systemInstruction = content {
                text("You draft short, polite, clear chat messages for HomeKazi home-service bookings. Return only the reply text with no quotes.")
            }
        )
    }

    private val fallbackReplyModel by lazy {
        Firebase.ai.generativeModel(
            modelName = FALLBACK_MODEL,
            generationConfig = generationConfig {
                thinkingConfig = thinkingConfig {
                    thinkingLevel = ThinkingLevel.MINIMAL
                }
            },
            systemInstruction = content {
                text("You draft short, polite, clear chat messages for HomeKazi home-service bookings. Return only the reply text with no quotes.")
            }
        )
    }

    private fun isTransientAiFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) {
            return true
        }
        if (e is ServerException) {
            val message = e.message.orEmpty().lowercase()
            if ("app check" in message || NON_TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message)) {
                return false
            }
            return TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message) ||
                TRANSIENT_SERVER_ERROR_PHRASES.any { phrase -> phrase in message }
        }
        return false
    }

    private suspend fun <T> runWithFallback(
        primary: GenerativeModel,
        fallback: GenerativeModel,
        block: suspend (GenerativeModel) -> T
    ): T {
        try {
            return withTimeout(PRIMARY_TIMEOUT_MS) { block(primary) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary model timed out after ${PRIMARY_TIMEOUT_MS}ms; falling back", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientAiFailure(e)) {
                throw e
            }
            Log.w(TAG, "Primary model hit transient error; falling back", e)
        }
        return withTimeout(FALLBACK_TIMEOUT_MS) { block(fallback) }
    }

    suspend fun estimateHomeJob(
        userPrompt: String,
        photoBitmap: Bitmap?
    ): AiJobEstimate {
        val cleanPrompt = userPrompt.trim()
        require(cleanPrompt.isNotBlank() || photoBitmap != null) {
            "Describe the task or attach a photo first."
        }
        val inputContent = content {
            if (photoBitmap != null) {
                image(photoBitmap)
            }
            text(
                buildString {
                    append("Analyze this home service request")
                    if (photoBitmap != null) append(" and attached photo")
                    append(": ")
                    append(cleanPrompt.ifBlank { "Assess the space shown in the photo and recommend the right HomeKazi service." })
                }
            )
        }

        val jsonText = runWithFallback(primaryEstimateModel, fallbackEstimateModel) { model ->
            val buffer = StringBuilder()
            model.generateContentStream(inputContent).collect { chunk ->
                buffer.append(chunk.text.orEmpty())
            }
            buffer.toString()
        }

        if (jsonText.isBlank()) {
            throw IllegalStateException("Gemini returned an empty response.")
        }

        val json = JSONObject(jsonText)
        val rawCat = json.optString("recommendedCategory", ServiceCategory.HOUSE_CLEANING.key)
        val category = ServiceCategory.fromKey(rawCat).key
        val hours = json.optInt("estimatedHours", 2).coerceIn(1, 12)
        val priceRange = json.optString("estimatedPriceRange", "$40 - $70")
        val tasksArr = json.optJSONArray("checklistTasks")
        val tasks = buildList {
            if (tasksArr != null) {
                for (i in 0 until tasksArr.length()) {
                    val item = tasksArr.optString(i).trim()
                    if (item.isNotEmpty()) add(item)
                }
            }
        }
        val tip = json.optString("matchingTip", "Look for a Verified Pro in your neighborhood.")
        return AiJobEstimate(
            recommendedCategory = category,
            estimatedHours = hours,
            estimatedPriceRange = priceRange,
            checklistTasks = tasks,
            matchingTip = tip
        )
    }

    suspend fun generateWorkerListingDraft(
        categoryKey: String,
        workerNotes: String,
        pricingTypeKey: String
    ): AiListingDraft {
        val catName = ServiceCategory.fromKey(categoryKey).displayName
        val prompt = """
            Create a HomeKazi service listing for category "$catName" with pricing model "$pricingTypeKey".
            Worker skills & notes: ${workerNotes.trim().ifBlank { "Experienced, punctual, reliable home care specialist." }}
        """.trimIndent()

        val jsonText = runWithFallback(primaryListingModel, fallbackListingModel) { model ->
            val buffer = StringBuilder()
            model.generateContentStream(prompt).collect { chunk ->
                buffer.append(chunk.text.orEmpty())
            }
            buffer.toString()
        }

        if (jsonText.isBlank()) {
            throw IllegalStateException("Gemini returned an empty listing draft.")
        }

        val json = JSONObject(jsonText)
        val tagsArr = json.optJSONArray("portfolioTags")
        val tags = buildList {
            if (tagsArr != null) {
                for (i in 0 until tagsArr.length()) {
                    val t = tagsArr.optString(i).trim()
                    if (t.isNotEmpty()) add(t)
                }
            }
        }.take(6)

        return AiListingDraft(
            title = json.optString("title", "$catName Specialist").take(100),
            description = json.optString("description", "").take(600),
            bio = json.optString("bio", "").take(400),
            suggestedPrice = json.optInt("suggestedPrice", 30).coerceIn(10, 500),
            portfolioTags = tags
        )
    }

    suspend fun streamSuggestedChatReply(
        booking: Booking,
        recentMessages: List<ChatMessage>,
        isWorkerSender: Boolean,
        onPartial: (String) -> Unit
    ): String {
        val historySummary = recentMessages.takeLast(5).joinToString("\n") {
            "${it.senderName}: ${it.text}"
        }.ifBlank { "No messages sent yet." }

        val roleText = if (isWorkerSender) "the hired Worker (${booking.workerName})" else "the Employer (${booking.employerName})"
        val prompt = """
            Draft a helpful, concise 1-2 sentence chat message from $roleText regarding booking "${booking.serviceTitle}" scheduled for ${booking.scheduledDate} at ${booking.scheduledTime} (status: ${booking.status}).
            Recent thread:
            $historySummary
        """.trimIndent()

        val reply = runWithFallback(primaryReplyModel, fallbackReplyModel) { model ->
            val buffer = StringBuilder()
            model.generateContentStream(prompt).collect { chunk ->
                val delta = chunk.text
                if (!delta.isNullOrEmpty()) {
                    buffer.append(delta)
                    onPartial(buffer.toString())
                }
            }
            buffer.toString().trim()
        }
        if (reply.isBlank()) {
            throw IllegalStateException("Gemini returned an empty reply.")
        }
        return reply
    }
}
