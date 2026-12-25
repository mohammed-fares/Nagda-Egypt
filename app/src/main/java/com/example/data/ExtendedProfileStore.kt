package com.example.data

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

val DEFAULT_TECH_SKILL_OPTIONS = listOf(
    "ميكانيكا محركات",
    "كهرباء وضفائر",
    "بطاريات ودينامو",
    "كاوتش وإطارات",
    "تكييف وتبريد",
    "فرامل وعفشة",
    "فحص كمبيوتر OBD-II",
    "برمجة مفاتيح",
    "ونش وسحب",
    "فتيس أوتوماتيك",
    "سيارات هايبرد وكهرباء",
    "سمكرة سريعة"
)

data class ExtendedProfile(
    val fullName: String = "",
    val phone: String = "",
    val whatsapp: String = "",
    val email: String = "",
    val address: String = "",
    val district: String = "مدينة نصر",
    val preferredContact: String = "واتساب",
    // Customer payment & emergency
    val paymentMethod: String = "كاش",
    val paymentAccountRef: String = "",
    val emergencyContactName: String = "",
    val emergencyContactPhone: String = "",
    // Technician payout, skills & service profile
    val techSpecialty: String = "ميكانيكا عامة وطوارئ",
    val techExperienceYears: String = "7 سنوات خبرة",
    val techSkills: List<String> = listOf("ميكانيكا محركات", "بطاريات ودينامو", "فحص كمبيوتر OBD-II"),
    val techServicesSummary: String = "إصلاح فوري على الطريق، شحن وتغيير بطاريات، وفحص كمبيوتر شامل.",
    val techVehicleMode: String = "موتوسيكل سريع",
    val workshopName: String = "",
    val coverageDistricts: String = "مدينة نصر، مصر الجديدة، التجمع الخامس",
    val techAvailable: Boolean = true,
    // Payout / earnings receiving (shared between Technician & Merchant)
    val payoutMethod: String = "إنستاباي",
    val payoutAccountNumber: String = "",
    val payoutAccountHolder: String = "",
    // Merchant store profile & optional VAT invoicing
    val storeName: String = "",
    val commercialReg: String = "",
    val taxNumber: String = "",
    val commercialRegFileName: String = "",
    val commercialRegUri: String = "",
    val vatEnabled: Boolean = true,
    val workingHours: String = "يومياً 9 ص – 11 م",
    val merchantCategories: String = "فرامل، كهرباء، تبريد، سيور وفلاتر",
    val merchantDeliveryAvailable: Boolean = true,
    val acceptedPaymentMethods: String = "كاش، إنستاباي، فودافون كاش",
    val aiAutoReplyEnabled: Boolean = true,
    // Admin profile
    val adminTitle: String = "مدير العمليات المركزية",
    val adminCriticalAlerts: Boolean = true
)

class ExtendedProfileStore(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences(
        "nagda_extended_profiles",
        Context.MODE_PRIVATE
    )

    fun load(
        edition: AppEdition,
        fallbackName: String,
        fallbackContact: String,
        fallbackDistrict: String
    ): ExtendedProfile {
        val raw = prefs.getString("profile_${edition.roleKey}", null)
        val isPhone = fallbackContact.any(Char::isDigit) && !fallbackContact.contains("@")
        if (raw.isNullOrBlank()) {
            return ExtendedProfile(
                fullName = fallbackName,
                phone = if (isPhone) fallbackContact else "",
                whatsapp = if (isPhone) fallbackContact else "",
                email = if (!isPhone) fallbackContact else "",
                district = fallbackDistrict
            )
        }
        return try {
            val j = JSONObject(raw)
            val skillsArr = j.optJSONArray("techSkills")
            val skills = if (skillsArr != null) {
                (0 until skillsArr.length()).mapNotNull { skillsArr.optString(it).takeIf(String::isNotBlank) }
            } else {
                listOf("ميكانيكا محركات", "بطاريات ودينامو", "فحص كمبيوتر OBD-II")
            }
            ExtendedProfile(
                fullName = j.optString("fullName", fallbackName).ifBlank { fallbackName },
                phone = j.optString("phone", if (isPhone) fallbackContact else ""),
                whatsapp = j.optString("whatsapp", if (isPhone) fallbackContact else ""),
                email = j.optString("email", if (!isPhone) fallbackContact else ""),
                address = j.optString("address", ""),
                district = j.optString("district", fallbackDistrict),
                preferredContact = j.optString("preferredContact", "واتساب"),
                paymentMethod = j.optString("paymentMethod", "كاش"),
                paymentAccountRef = j.optString("paymentAccountRef", ""),
                emergencyContactName = j.optString("emergencyContactName", ""),
                emergencyContactPhone = j.optString("emergencyContactPhone", ""),
                techSpecialty = j.optString("techSpecialty", "ميكانيكا عامة وطوارئ"),
                techExperienceYears = j.optString("techExperienceYears", "7 سنوات خبرة"),
                techSkills = skills,
                techServicesSummary = j.optString(
                    "techServicesSummary",
                    "إصلاح فوري على الطريق، شحن وتغيير بطاريات، وفحص كمبيوتر شامل."
                ),
                techVehicleMode = j.optString("techVehicleMode", "موتوسيكل سريع"),
                workshopName = j.optString("workshopName", ""),
                coverageDistricts = j.optString("coverageDistricts", "مدينة نصر، مصر الجديدة، التجمع الخامس"),
                techAvailable = j.optBoolean("techAvailable", true),
                payoutMethod = j.optString("payoutMethod", "إنستاباي"),
                payoutAccountNumber = j.optString("payoutAccountNumber", ""),
                payoutAccountHolder = j.optString("payoutAccountHolder", ""),
                storeName = j.optString("storeName", ""),
                commercialReg = j.optString("commercialReg", ""),
                taxNumber = j.optString("taxNumber", ""),
                commercialRegFileName = j.optString("commercialRegFileName", ""),
                commercialRegUri = j.optString("commercialRegUri", ""),
                vatEnabled = j.optBoolean("vatEnabled", true),
                workingHours = j.optString("workingHours", "يومياً 9 ص – 11 م"),
                merchantCategories = j.optString("merchantCategories", "فرامل، كهرباء، تبريد، سيور وفلاتر"),
                merchantDeliveryAvailable = j.optBoolean("merchantDeliveryAvailable", true),
                acceptedPaymentMethods = j.optString("acceptedPaymentMethods", "كاش، إنستاباي، فودافون كاش"),
                aiAutoReplyEnabled = j.optBoolean("aiAutoReplyEnabled", true),
                adminTitle = j.optString("adminTitle", "مدير العمليات المركزية"),
                adminCriticalAlerts = j.optBoolean("adminCriticalAlerts", true)
            )
        } catch (_: Exception) {
            ExtendedProfile(
                fullName = fallbackName,
                phone = if (isPhone) fallbackContact else "",
                email = if (!isPhone) fallbackContact else "",
                district = fallbackDistrict
            )
        }
    }

    fun save(edition: AppEdition, profile: ExtendedProfile) {
        val skillsArr = JSONArray().apply {
            profile.techSkills.distinct().forEach { put(it) }
        }
        val json = JSONObject().apply {
            put("fullName", profile.fullName.trim())
            put("phone", profile.phone.trim())
            put("whatsapp", profile.whatsapp.trim())
            put("email", profile.email.trim())
            put("address", profile.address.trim())
            put("district", profile.district.trim())
            put("preferredContact", profile.preferredContact)
            put("paymentMethod", profile.paymentMethod)
            put("paymentAccountRef", profile.paymentAccountRef.trim())
            put("emergencyContactName", profile.emergencyContactName.trim())
            put("emergencyContactPhone", profile.emergencyContactPhone.trim())
            put("techSpecialty", profile.techSpecialty.trim())
            put("techExperienceYears", profile.techExperienceYears.trim())
            put("techSkills", skillsArr)
            put("techServicesSummary", profile.techServicesSummary.trim())
            put("techVehicleMode", profile.techVehicleMode.trim())
            put("workshopName", profile.workshopName.trim())
            put("coverageDistricts", profile.coverageDistricts.trim())
            put("techAvailable", profile.techAvailable)
            put("payoutMethod", profile.payoutMethod)
            put("payoutAccountNumber", profile.payoutAccountNumber.trim())
            put("payoutAccountHolder", profile.payoutAccountHolder.trim())
            put("storeName", profile.storeName.trim())
            put("commercialReg", profile.commercialReg.trim())
            put("taxNumber", profile.taxNumber.trim())
            put("commercialRegFileName", profile.commercialRegFileName.trim())
            put("commercialRegUri", profile.commercialRegUri.trim())
            put("vatEnabled", profile.vatEnabled)
            put("workingHours", profile.workingHours.trim())
            put("merchantCategories", profile.merchantCategories.trim())
            put("merchantDeliveryAvailable", profile.merchantDeliveryAvailable)
            put("acceptedPaymentMethods", profile.acceptedPaymentMethods.trim())
            put("aiAutoReplyEnabled", profile.aiAutoReplyEnabled)
            put("adminTitle", profile.adminTitle.trim())
            put("adminCriticalAlerts", profile.adminCriticalAlerts)
        }
        prefs.edit().putString("profile_${edition.roleKey}", json.toString()).apply()
    }
}
