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
        targetDistrict: String,
        preferredMode: CampaignType? = null,
        targetAudience: String = "أصحاب السيارات الخاصة",
        budgetEgp: Int = 500
    ): AiMarketingDraft {
        val modeHint = when (preferredMode) {
            CampaignType.PAID -> "إعلان ممول مدفوع (PAID) بميزانية $budgetEgp ج.م"
            CampaignType.ORGANIC -> "نشر مجاني غير مدفوع (ORGANIC) لزيادة الانتشار الطبيعي والبحث"
            null -> "صنّف تلقائياً هل الأفضل أن يكون المحتوى مجانياً توعوياً (ORGANIC) أم إعلاناً ممولاً جغرافياً (PAID)"
        }
        val prompt = """
            أنت مدير التسويق والإعلانات الذاتي في «استوديو نجدة مصر» لخدمات إنقاذ السيارات السريع بالقاهرة الكبرى.
            أنشئ خطة ومحتوى تسويقي احترافي باللهجة المصرية الجذابة والمناسبة للسوق المصري.
            - الموضوع / العرض: $topic
            - المنصة: $platform
            - المنطقة المستهدفة: $targetDistrict
            - الفئة المستهدفة: $targetAudience
            - نوع الحملة المطلوب: $modeHint
            اقترح أفضل وقت نشر في ذروة زحام القاهرة وتقديراً واقعياً للعائد وتكلفة الاستحواذ بالجنيه المصري.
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
        val rawType = json.optString("campaignType", preferredMode?.name ?: "ORGANIC")
        val type = preferredMode ?: if (rawType == "PAID") CampaignType.PAID else CampaignType.ORGANIC

        return AiMarketingDraft(
            campaignType = type,
            copyText = json.getString("copyText"),
            reelScript = json.optString("reelScript", ""),
            ctaText = json.optString("ctaText", "اطلب نجدة مصر الآن"),
            estimatedRoiTag = json.optString("estimatedRoiTag", "وصول محلي مرتفع"),
            publishSlot = json.optString("publishSlot", "5:30 مساءً - ذروة الخروج"),
            classificationReason = json.optString("classificationReason", "")
        )
    }

    private val optimizeSchema = Schema.obj(
        properties = mapOf(
            "headline" to Schema.string(description = "عنوان خطة التحسين"),
            "audienceAdvice" to Schema.string(description = "تحسين الفئة المستهدفة والمناطق"),
            "budgetAndBidAdvice" to Schema.string(description = "توصية الميزانية وتقسيم الصرف أو النشر المجاني"),
            "creativeFix" to Schema.string(description = "تعديل مقترح على النص أو الفيديو لرفع التحويل"),
            "expectedLift" to Schema.string(description = "التحسن المتوقع في الوصول أو الطلبات")
        )
    )

    private val primaryOptimizeModel by lazy {
        buildModel("gemini-4-hydrogen", ThinkingLevel.LOW, optimizeSchema)
    }

    private val fallbackOptimizeModel by lazy {
        buildModel("gemini-3.5-flash-lite", ThinkingLevel.MINIMAL, optimizeSchema)
    }

    suspend fun optimizeCampaignStrategy(
        campaign: MarketingCampaign,
        performanceNotes: String
    ): MarketingOptimizationAdvice {
        val prompt = """
            أنت محرك تحسين حملات تسويق وإعلانات ذاتي لمنصة «نجدة مصر».
            حلل هذه الحملة واقترح تحسينات عملية فورية باللغة العربية (واضحة ومختصرة):
            - النوع: ${if (campaign.typeEnum == CampaignType.PAID) "إعلان ممول مدفوع" else "محتوى مجاني غير مدفوع"}
            - المنصة: ${campaign.platform}
            - المنطقة: ${campaign.targetDistrict}
            - النص الحالي: ${campaign.copyText}
            - الحالة الحالية: ${campaign.statusEnum.labelAr}
            - ملاحظات الأداء والهدف: $performanceNotes
        """.trimIndent()

        val rawJson = runWithFallback(primaryOptimizeModel, fallbackOptimizeModel) { model ->
            val buffer = StringBuilder()
            model.generateContentStream(prompt).collect { chunk ->
                buffer.append(chunk.text.orEmpty())
            }
            buffer.toString()
        }

        if (rawJson.isBlank()) throw IllegalStateException("لم يُرجع الذكاء الاصطناعي خطة تحسين.")
        val json = JSONObject(rawJson)
        return MarketingOptimizationAdvice(
            campaignId = campaign.id,
            headline = json.optString("headline", "توصية تحسين الأداء"),
            audienceAdvice = json.optString("audienceAdvice", "وسّع نطاق الاستهداف للمحاور المرورية الرئيسية."),
            budgetAndBidAdvice = json.optString("budgetAndBidAdvice", "ركز النشر في أوقات الذروة المسائية."),
            creativeFix = json.optString("creativeFix", "أضف عرض الاستجابة خلال 10 دقائق في أول سطر."),
            expectedLift = json.optString("expectedLift", "+25% طلبات محتملة")
        )
    }

    private val catalogImportSchema = Schema.obj(
        properties = mapOf(
            "items" to Schema.array(
                items = Schema.obj(
                    properties = mapOf(
                        "name" to Schema.string(description = "اسم قطعة الغيار بالعربية"),
                        "category" to Schema.enumeration(
                            values = listOf("كهرباء وبطاريات", "ميكانيكا وعفشة", "فلاتر وزيوت", "فرامل"),
                            description = "التصنيف المناسب"
                        ),
                        "compatibleCars" to Schema.string(description = "السيارات المتوافقة"),
                        "oemCode" to Schema.string(description = "كود القطعة إن وجد"),
                        "priceEgp" to Schema.integer(description = "السعر بالجنيه المصري"),
                        "stockQty" to Schema.integer(description = "الكمية المتاحة"),
                        "condition" to Schema.enumeration(
                            values = listOf("جديد", "استيراد"),
                            description = "حالة القطعة"
                        ),
                        "functionLocationAr" to Schema.string(description = "وظيفة القطعة وموقعها الدقيق في السيارة"),
                        "suggestedPriceEgp" to Schema.integer(description = "السعر السوقي المقترح بالجنيه المصري")
                    )
                )
            )
        )
    )

    private val primaryCatalogModel by lazy {
        buildModel("gemini-4-hydrogen", ThinkingLevel.LOW, catalogImportSchema)
    }

    private val fallbackCatalogModel by lazy {
        buildModel("gemini-3.5-flash-lite", ThinkingLevel.MINIMAL, catalogImportSchema)
    }

    suspend fun analyzeCatalogUpload(
        rawText: String,
        catalogImage: Bitmap?
    ): List<MerchantCatalogItem> {
        val prompt = buildString {
            appendLine("أنت محرك المخزن الذكي والتعرف البصري على قطع غيار السيارات في تطبيق «نجدة مصر».")
            appendLine("استخرج كافة قطع الغيار والأسعار والكميات، وحدد وظيفة كل قطعة وموقعها الدقيق في السيارة، واقترح السعر السوقي المناسب بالجنيه المصري.")
            if (rawText.isNotBlank()) {
                appendLine("نص القائمة / الملف المرفوع:")
                appendLine(rawText.take(4000))
            }
            if (catalogImage != null) {
                appendLine("توجد صورة كتالوج أو فاتورة مرفقة؛ حللها بدقة واستخرج الأصناف.")
            }
        }
        val input = content {
            catalogImage?.let { image(it) }
            text(prompt)
        }
        val rawJson = runWithFallback(primaryCatalogModel, fallbackCatalogModel) { model ->
            val buffer = StringBuilder()
            model.generateContentStream(input).collect { chunk ->
                buffer.append(chunk.text.orEmpty())
            }
            buffer.toString()
        }
        if (rawJson.isBlank()) throw IllegalStateException("لم يتم استخراج أصناف من الملف.")
        val arr = JSONObject(rawJson).optJSONArray("items") ?: return emptyList()
        val now = System.currentTimeMillis()
        return (0 until arr.length()).mapNotNull { i ->
            val o = arr.optJSONObject(i) ?: return@mapNotNull null
            val name = o.optString("name").trim()
            if (name.isEmpty()) return@mapNotNull null
            MerchantCatalogItem(
                id = "ai_${now}_$i",
                name = name,
                category = o.optString("category", "ميكانيكا وعفشة"),
                compatibleCars = o.optString("compatibleCars", "متعدد الموديلات"),
                oemCode = o.optString("oemCode", "OEM-AI-${100 + i}"),
                priceEgp = o.optInt("priceEgp", 500).coerceAtLeast(1),
                stockQty = o.optInt("stockQty", 4).coerceAtLeast(1),
                condition = o.optString("condition", "جديد"),
                functionLocationAr = o.optString("functionLocationAr", "تم التحليل تلقائياً عبر الذكاء الاصطناعي"),
                suggestedPriceEgp = o.optInt("suggestedPriceEgp", o.optInt("priceEgp", 500))
            )
        }
    }

    private val autoReplySchema = Schema.obj(
        properties = mapOf(
            "replyText" to Schema.string(description = "رد فوري مهذب ومختصر باللهجة المصرية يتضمن التوافر والسعر وموقع القطعة")
        )
    )

    private val primaryAutoReplyModel by lazy {
        buildModel("gemini-4-hydrogen", ThinkingLevel.MINIMAL, autoReplySchema)
    }

    private val fallbackAutoReplyModel by lazy {
        buildModel("gemini-3.5-flash-lite", ThinkingLevel.MINIMAL, autoReplySchema)
    }

    suspend fun generateMerchantAutoReply(
        question: String,
        inventory: List<MerchantCatalogItem>
    ): String {
        val invSummary = inventory.take(15).joinToString("\n") {
            "- ${it.name} (${it.compatibleCars}) | ${it.priceEgp} ج.م | متوفر: ${it.stockQty} | الحالة: ${it.condition} | ${it.functionLocationAr}"
        }
        val prompt = """
            أنت وكيل الرد التلقائي (24/7) لمتجر قطع غيار سيارات معتمد في «نجدة مصر».
            أجب على سؤال الفني أو العميل بناءً فقط على المخزن التالي وباللهجة المصرية المهذبة:
            المخزن الحالي:
            $invSummary

            السؤال الوارد:
            $question
        """.trimIndent()
        val rawJson = runWithFallback(primaryAutoReplyModel, fallbackAutoReplyModel) { model ->
            val buffer = StringBuilder()
            model.generateContentStream(prompt).collect { chunk ->
                buffer.append(chunk.text.orEmpty())
            }
            buffer.toString()
        }
        return JSONObject(rawJson).optString("replyText", "أهلاً بحضرتك! جاري مراجعة توافر القطعة وإرسال السعر فوراً.")
    }
}

data class MarketingOptimizationAdvice(
    val campaignId: String,
    val headline: String,
    val audienceAdvice: String,
    val budgetAndBidAdvice: String,
    val creativeFix: String,
    val expectedLift: String
)


