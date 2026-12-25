package com.example.core

import android.content.Context
import android.content.Intent
import android.provider.ContactsContract

data class DeviceContactItem(
    val id: String,
    val name: String,
    val phone: String
)

object ContactsInviteHelper {

    fun loadPhoneContacts(context: Context, maxCount: Int = 60): List<DeviceContactItem> {
        val results = mutableListOf<DeviceContactItem>()
        val seenPhones = mutableSetOf<String>()
        return try {
            val projection = arrayOf(
                ContactsContract.CommonDataKinds.Phone._ID,
                ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME,
                ContactsContract.CommonDataKinds.Phone.NUMBER
            )
            context.contentResolver.query(
                ContactsContract.CommonDataKinds.Phone.CONTENT_URI,
                projection,
                null,
                null,
                "${ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME} ASC"
            )?.use { cursor ->
                val idIdx = cursor.getColumnIndexOrThrow(ContactsContract.CommonDataKinds.Phone._ID)
                val nameIdx = cursor.getColumnIndexOrThrow(ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME)
                val numIdx = cursor.getColumnIndexOrThrow(ContactsContract.CommonDataKinds.Phone.NUMBER)
                while (cursor.moveToNext() && results.size < maxCount) {
                    val name = cursor.getString(nameIdx)?.trim().orEmpty()
                    val num = cursor.getString(numIdx)?.trim().orEmpty()
                    val key = num.replace(Regex("[^0-9+]"), "")
                    if (name.isNotEmpty() && key.length >= 6 && seenPhones.add(key)) {
                        results.add(
                            DeviceContactItem(
                                id = cursor.getString(idIdx),
                                name = name,
                                phone = num
                            )
                        )
                    }
                }
            }
            results
        } catch (_: Exception) {
            emptyList()
        }
    }

    fun buildInviteMessage(referralCode: String, rewardText: String): String {
        return "جرّب تطبيق «نجدة مصر» للإنقاذ السريع وخدمات السيارات على الطريق 🚗\n" +
            "استخدم كود الدعوة: $referralCode\n" +
            "واحصل على مكافأة ترحيبية: $rewardText\n" +
            "رابط التطبيق: https://nagda-egypt.com/download?ref=$referralCode"
    }

    fun shareInvite(context: Context, referralCode: String, rewardText: String, targetName: String? = null) {
        val text = buildString {
            if (!targetName.isNullOrBlank()) append("أهلاً $targetName، ")
            append(buildInviteMessage(referralCode, rewardText))
        }
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_TEXT, text)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        try {
            context.startActivity(Intent.createChooser(intent, "مشاركة دعوة نجدة مصر"))
        } catch (_: Exception) {
            // No share handler
        }
    }

    fun openSupportEmailOrShare(context: Context, issueSummary: String) {
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_EMAIL, arrayOf("support@nagda-egypt.com"))
            putExtra(Intent.EXTRA_SUBJECT, "دعم فني — تطبيق نجدة مصر")
            putExtra(Intent.EXTRA_TEXT, issueSummary)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        try {
            context.startActivity(Intent.createChooser(intent, "التواصل مع الدعم الفني"))
        } catch (_: Exception) {
            // Ignore if unavailable
        }
    }
}
