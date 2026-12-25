package com.example.core

import com.example.data.SosRequest

/**
 * Structured technician preparation brief derived from a full SOS diagnosis.
 * Tells the technician what fault they are responding to, which tools to pack,
 * and which spare parts may be needed before accepting the emergency ticket.
 */
data class TechnicianPrepBrief(
    val faultHeadline: String,
    val urgencyLabel: String,
    val recommendedSpecialist: String,
    val estimatedCostRangeEgp: String,
    val requiredTools: List<String>,
    val suggestedSpareParts: List<String>,
    val safetyNote: String?,
    val responseWindowSeconds: Int = 45
)

object DiagnosisToolkit {

    const val DEFAULT_RESPONSE_WINDOW_SECONDS = 45

    fun buildPrepBrief(ticket: SosRequest): TechnicianPrepBrief {
        val combinedText = buildString {
            append(ticket.faultCategory).append(' ')
            append(ticket.descriptionText).append(' ')
            append(ticket.aiDiagnosis.orEmpty()).append(' ')
            append(ticket.obdCodes.orEmpty())
        }.lowercase()

        val tools = linkedSetOf<String>()
        val parts = linkedSetOf<String>()

        when {
            ticket.faultCategory.contains("بطارية") || combinedText.contains("بطارية") || combinedText.contains("مارش") -> {
                tools += listOf(
                    "جهاز قياس البطارية والدينامو (فولتميتر)",
                    "كابلات وصلة شحن ثقيلة (Jumper Cables)",
                    "طقم مفاتيح 10 / 13 مم وصنفرة أصابع",
                    "كشاف فحص ليلي"
                )
                parts += listOf(
                    "بطارية 70 أمبير احتياطية بالضمان",
                    "أصابع بطارية نحاس",
                    "فيوزات رئيسية متنوعة"
                )
            }
            ticket.faultCategory.contains("كاوتش") || combinedText.contains("كاوتش") || combinedText.contains("إطار") -> {
                tools += listOf(
                    "عفريتة هيدروليك سريعة",
                    "مفتاح عجل صليبة / دريل بطارية",
                    "عدة رقعة تيوبلس وكماشة",
                    "كمبريسور هواء 12 فولت ومقياس ضغط"
                )
                parts += listOf(
                    "فتايل رقعة تيوبلس + محلول لحام",
                    "بلف كاوتش احتياطي",
                    "إطار استبن مؤقت (إن لزم)"
                )
            }
            ticket.faultCategory.contains("سخونة") || combinedText.contains("حرارة") || combinedText.contains("ريداتير") || combinedText.contains("تبريد") -> {
                tools += listOf(
                    "جهاز قياس حرارة بالأشعة (IR)",
                    "عدة فك كليبات خراطيم",
                    "جهاز ضغط دورة التبريد",
                    "قفازات حرارية للحماية"
                )
                parts += listOf(
                    "جالون مياه تبريد أصلية حمراء/خضراء",
                    "غطاء ريداتير قياسي",
                    "كليبات وخراطيم مياه مرنة / ثرموستات"
                )
            }
            ticket.faultCategory.contains("كهرباء") || combinedText.contains("كهرباء") || combinedText.contains("دينامو") || combinedText.contains("فيوز") -> {
                tools += listOf(
                    "ملتي ميتر رقمي (Multimeter)",
                    "لمبة اختبار دوائر كهربائية",
                    "قشارة أسلاك وشريط عزل حراري",
                    "جهاز فحص أعطال OBD2"
                )
                parts += listOf(
                    "مجموعة فيوزات وكتاوت (Relays)",
                    "أطراف توصيل كهربائية معزولة",
                    "سير دينامو احتياطي"
                )
            }
            ticket.faultCategory.contains("بنزين") || combinedText.contains("بنزين") || combinedText.contains("طرمبة") || combinedText.contains("وقود") -> {
                tools += listOf(
                    "جركن وقود أمان (10 لتر)",
                    "قمع تعبئة مانع للتسرب",
                    "جهاز قياس ضغط طرمبة البنزين",
                    "طفاية حريق بودرة صغيرة"
                )
                parts += listOf(
                    "وقود بنزين 92 / 95 حسب السيارة",
                    "فلتر بنزين",
                    "خراطيم وقود وكتاوت طرمبة"
                )
            }
            ticket.faultCategory.contains("ونش") -> {
                tools += listOf(
                    "ونش سطحة هيدروليك مجهز",
                    "أحزمة ربط وتأمين عالية التحمل",
                    "عجل تثبيت ومثلث تحذير فسفوري"
                )
                parts += listOf(
                    "لا يلزم قطع غيار — تأمين نقل السيارة للورشة المعتمدة"
                )
            }
            else -> {
                // Default: ميكانيكا
                tools += listOf(
                    "شنطة عدة ميكانيكا كاملة (لقم ومفاتيح)",
                    "جهاز فحص أعطال كمبيوتر (OBD2)",
                    "عفريتة وسندات أمان",
                    "كشاف رأس ومنظف أجزاء (Spray)"
                )
                parts += listOf(
                    "طقم بوجيهات احتياطي",
                    "سير مجموعة (Serpentine Belt)",
                    "كويل إشعال أو حساس كرنك شائع"
                )
            }
        }

        // Enrich dynamically based on keywords & OBD2 codes
        if (combinedText.contains("فرامل") || combinedText.contains("تيل") || combinedText.contains("بريك")) {
            tools += "ضاغط بستم فرامل"
            parts += "طقم تيل فرامل أمامي / زيت باكم DOT4"
        }
        if (combinedText.contains("p030") || combinedText.contains("تقطيع") || combinedText.contains("مباين") || combinedText.contains("بوجي")) {
            tools += "لقمة بوجيهات مغناطيسية"
            parts += "مبينة إشعال (Ignition Coil) + طقم بوجيهات"
        }
        if (combinedText.contains("سير") || combinedText.contains("صوت صفارة")) {
            parts += "سير مجموعة / شداد سير"
        }
        if (combinedText.contains("زيت") || combinedText.contains("تسريب")) {
            tools += "مفتاح فلتر زيت"
            parts += "زيت موتور 5W-30 / 10W-40 للتزويد"
        }
        if (!ticket.obdCodes.isNullOrBlank()) {
            tools += "قارئ أكواد OBD2 Bluetooth (${ticket.obdCodes.take(16)})"
        }

        val urgency = ticket.aiUrgency?.takeIf { it.isNotBlank() } ?: when {
            ticket.faultCategory.contains("سخونة") || ticket.faultCategory.contains("ونش") -> "عاجل جداً"
            ticket.faultCategory.contains("بطارية") || ticket.faultCategory.contains("كاوتش") -> "عاجل"
            else -> "متوسط"
        }

        val specialist = ticket.aiRecommendedRole?.takeIf { it.isNotBlank() } ?: when {
            ticket.faultCategory.contains("ونش") -> "سائق ونش إنقاذ مجهز"
            ticket.faultCategory.contains("بطارية") -> "فني بطاريات وكهرباء"
            ticket.faultCategory.contains("كاوتش") -> "فني إطارات متنقل"
            ticket.faultCategory.contains("كهرباء") -> "كهربائي سيارات محترف"
            else -> "ميكانيكي طوارئ متخصص"
        }

        return TechnicianPrepBrief(
            faultHeadline = "${ticket.faultCategory} — ${ticket.vehicleLabel}",
            urgencyLabel = urgency,
            recommendedSpecialist = specialist,
            estimatedCostRangeEgp = ticket.aiEstimatedEgp?.takeIf { it.isNotBlank() } ?: "حسب الفحص والموافقة",
            requiredTools = tools.toList(),
            suggestedSpareParts = parts.toList(),
            safetyNote = ticket.aiSafetyTip?.takeIf { it.isNotBlank() },
            responseWindowSeconds = DEFAULT_RESPONSE_WINDOW_SECONDS
        )
    }
}
