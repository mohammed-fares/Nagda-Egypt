package com.example.data

import android.graphics.Bitmap
import android.util.Log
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

private const val TAG = "NagdaAiService"
private const val PRIMARY_TIMEOUT_MS = 25_000L
private const val FALLBACK_TIMEOUT_MS = 35_000L

private val TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:429|503|504)\\b")
private val NON_TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:400|401|403)\\b")
private val TRANSIENT_PHRASES = listOf(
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

class NagdaAiService {

    private val diagnosisSchema = Schema.obj(
        properties = mapOf(
            "diagnosisSummary" to Schema.string(description = "تشخيص واضح بالعامية المصرية المهذبة"),
            "urgencyLabel" to Schema.enumeration(
                values = listOf("عاجل جداً", "متوسط", "وقائي"),
                description = "درجة الاستعجال"
            ),
            "recommendedSpecialist" to Schema.string(description = "التخصص المناسب مثل كهربائي أو ميكانيكي أو كاوتش أو ونش"),
            "estimatedCostRangeEgp" to Schema.string(description = "تقدير مبدئي للتكلفة بالجنيه المصري"),
            "safetyTip" to Schema.string(description = "نصيحة سلامة فورية للسائق على طرق القاهرة"),
            "likelyParts" to Schema.array(
                items = Schema.string(),
                description = "أهم القطع أو الأدوات المحتملة ليحضرها الصنايعي"
            )
        )
    )

    private val marketingSchema = Schema.obj(
        properties = mapOf(
            "campaignType" to Schema.enumeration(
                values = listOf("ORGANIC", "PAID"),
                description = "تصنيف الحملة: مجاني توعوي ORGANIC أو إعلان ممول جغرافي PAID"
            ),
            "copyText" to Schema.string(description = "نص تسويقي جذاب باللهجة المصرية"),
            "reelScript" to Schema.string(description = "سكريبت فيديو قصير Reel/TikTok من 3 مشاهد"),
            "ctaText" to Schema.string(description = "عبارة دعوة لاتخاذ إجراء"),
            "estimatedRoiTag" to Schema.string(description = "تقدير العائد أو تكلفة الطلب المتوقعة بالجنيه المصري"),
            "publishSlot" to Schema.string(description = "أفضل وقت نشر خلال ذروة القاهرة"),
            "classificationReason" to Schema.string(description = "سبب تصنيف الحملة كمجانية أو مدفوعة")
        )
    )

    private fun buildModel(modelName: String, level: ThinkingLevel, schema: Schema): GenerativeModel =
        Firebase.ai.generativeModel(
            modelName = modelName,
            generationConfig = generationConfig {
                responseMimeType = "application/json"
                responseSchema = schema
                maxOutputTokens = 4096
                thinkingConfig = thinkingConfig {
                    thinkingLevel = level
                }
            }
        )

    private val primaryDiagnosisModel by lazy {
        buildModel("gemini-4-hydrogen", ThinkingLevel.LOW, diagnosisSchema)
    }

    private val fallbackDiagnosisModel by lazy {
        buildModel("gemini-3.5-flash-lite", ThinkingLevel.MINIMAL, diagnosisSchema)
    }

    private val primaryMarketingModel by lazy {
        buildModel("gemini-4-hydrogen", ThinkingLevel.LOW, marketingSchema)
    }

    private val fallbackMarketingModel by lazy {
        buildModel("gemini-3.5-flash-lite", ThinkingLevel.MINIMAL, marketingSchema)
    }

    private fun isTransientFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) return true
        if (e is ServerException) {
            val msg = e.message.orEmpty().lowercase()
            if ("app check" in msg || NON_TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(msg)) return false
            return TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(msg) ||
                TRANSIENT_PHRASES.any { it in msg }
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
            Log.w(TAG, "Primary model timed out; failing over to gemini-3.5-flash-lite", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientFailure(e)) throw e
            Log.w(TAG, "Primary model hit transient error; failing over", e)
        }
        return withTimeout(FALLBACK_TIMEOUT_MS) { block(fallback) }
    }

    suspend fun diagnoseBreakdown(
        description: String,
        faultCategory: String,
        vehicleLabel: String,
        district: String,
        photoBitmap: Bitmap?
    ): AiDiagnosisResult {
        val promptText = buildString {
            appendLine("أنت خبير تشخيص أعطال سيارات ذكي في منصة «نجدة إيجيبت» بالقاهرة الكبرى.")
            appendLine("بيانات الحالة:")
            appendLine("- السيارة: $vehicleLabel")
            appendLine("- المنطقة: $district")
            appendLine("- التصنيف السريع: $faultCategory")
            appendLine("- وصف العميل: $description")
            if (photoBitmap != null) {
                appendLine("- توجد صورة مرفقة من العميل للعطل أو لمبة التابلوه؛ حللها بدقة مع الوصف.")
            }
            appendLine("أجب باللغة العربية الواضحة (أسلوب مصري مهني مطمئن) بالتشخيص والتكلفة التقديرية بالجنيه المصري.")
        }

        val inputContent = content {
            photoBitmap?.let { image(it) }
            text(promptText)
        }

        val rawJson = runWithFallback(primaryDiagnosisModel, fallbackDiagnosisModel) { model ->
            val buffer = StringBuilder()
            model.generateContentStream(inputContent).collect { chunk ->
                buffer.append(chunk.text.orEmpty())
            }
            buffer.toString()
        }

        if (rawJson.isBlank()) throw IllegalStateException("لم يُرجع نموذج الذكاء الاصطناعي استجابة صالحة.")

        val json = JSONObject(rawJson)
        val partsArr = json.optJSONArray("likelyParts")
        val parts = if (partsArr != null) {
            (0 until partsArr.length()).map { partsArr.optString(it) }.filter { it.isNotBlank() }
        } else {
            emptyList()
        }

        return AiDiagnosisResult(
            diagnosisSummary = json.getString("diagnosisSummary"),
            urgencyLabel = json.optString("urgencyLabel", "متوسط"),
            recommendedSpecialist = json.optString("recommendedSpecialist", "فني صيانة متنقلة"),
            estimatedCostRangeEgp = json.optString("estimatedCostRangeEgp", "250 - 600 ج.م"),
            safetyTip = json.optString("safetyTip", "شغّل أضواء الانتظار وتوقف في أقصى اليمين."),
            likelyParts = parts
        )
    }

    suspend fun generateMarketingCampaign(
        topic: String,
        platform: String,
        targetDistrict: String
    ): AiMarketingDraft {
        val prompt = """
            أنت مدير التسويق الذكي في «استوديو نجدة إيجيبت» لخدمات إنقاذ السيارات السريع بالقاهرة الكبرى.
            أنشئ محتوى تسويقي احترافي باللهجة المصرية الجذابة والمناسبة للسوق المصري.
            الموضوع: $topic
            المنصة: $platform
            المنطقة المستهدفة: $targetDistrict
            صنّف تلقائياً هل الأفضل أن يكون المحتوى مجانياً توعوياً (ORGANIC) مثل نصائح الصيانة والقصص الواقعية، أم إعلاناً ممولاً جغرافياً (PAID) مثل عروض الاستغاثة السريعة والاستهداف المكاني، مع اقتراح أفضل وقت نشر في ذروة زحام القاهرة.
        """.trimIndent()

        val rawJson = runWithFallback(primaryMarketingModel, fallbackMarketingModel) { model ->
            val buffer = StringBuilder()
            model.generateContentStream(prompt).collect { chunk ->
                buffer.append(chunk.text.orEmpty())
            }
            buffer.toString()
        }

        if (rawJson.isBlank()) throw IllegalStateException("لم يتم توليد الحملة التسويقية.")

        val json = JSONObject(rawJson)
        val rawType = json.optString("campaignType", "ORGANIC")
        val type = if (rawType == "PAID") CampaignType.PAID else CampaignType.ORGANIC

        return AiMarketingDraft(
            campaignType = type,
            copyText = json.getString("copyText"),
            reelScript = json.optString("reelScript", ""),
            ctaText = json.optString("ctaText", "اطلب نجدة إيجيبت الآن"),
            estimatedRoiTag = json.optString("estimatedRoiTag", "وصول محلي مرتفع"),
            publishSlot = json.optString("publishSlot", "5:30 مساءً - ذروة الخروج"),
            classificationReason = json.optString("classificationReason", "")
        )
    }
}
