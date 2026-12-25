package com.example.data

import android.net.Uri
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.storage.FirebaseStorage
import com.google.firebase.storage.StorageMetadata
import kotlinx.coroutines.tasks.await

/**
 * Uploads private user media to the UID-scoped paths defined in storage.rules.
 * Firebase Storage must be enabled and app/google-services.json must target
 * the com.nagda.egypt Android app in the com-nagda-egypt Firebase project.
 */
class NagdaStorageRepository(
    private val storage: FirebaseStorage = FirebaseStorage.getInstance(),
    private val auth: FirebaseAuth = FirebaseAuth.getInstance()
) {
    suspend fun uploadProfileImage(uri: Uri, fileName: String): String =
        upload("users", "profiles", uri, fileName, "image/*", 5L * MB)

    suspend fun uploadSosImage(ticketId: String, uri: Uri, fileName: String): String =
        uploadSos(ticketId, "images", uri, fileName, "image/*", 12L * MB)

    suspend fun uploadSosVideo(ticketId: String, uri: Uri, fileName: String): String =
        uploadSos(ticketId, "videos", uri, fileName, "video/*", 50L * MB)

    suspend fun uploadTechnicianDocument(uri: Uri, fileName: String, contentType: String): String {
        require(contentType == "application/pdf" || contentType.startsWith("image/")) {
            "نوع المستند غير مدعوم."
        }
        return upload("technicians", "documents", uri, fileName, contentType, 10L * MB)
    }

    suspend fun uploadMerchantProductImage(uri: Uri, fileName: String): String =
        upload("merchants", "products", uri, fileName, "image/*", 8L * MB)

    private suspend fun uploadSos(
        ticketId: String,
        mediaFolder: String,
        uri: Uri,
        fileName: String,
        contentType: String,
        maxBytes: Long
    ): String {
        requireSafeSegment(ticketId)
        val uid = requireUid()
        return uploadAt("users/$uid/sos/$ticketId/$mediaFolder/$fileName", uri, fileName, contentType, maxBytes)
    }

    private suspend fun upload(
        root: String,
        folder: String,
        uri: Uri,
        fileName: String,
        contentType: String,
        maxBytes: Long
    ): String {
        val uid = requireUid()
        return uploadAt("$root/$uid/$folder/$fileName", uri, fileName, contentType, maxBytes)
    }

    private suspend fun uploadAt(
        path: String,
        uri: Uri,
        fileName: String,
        contentType: String,
        maxBytes: Long
    ): String {
        requireSafeSegment(fileName)
        val metadata = StorageMetadata.Builder()
            .setContentType(contentType)
            .setCustomMetadata("originalFileName", fileName)
            .build()
        val ref = storage.reference.child(path)
        ref.putFile(uri, metadata).await()
        return ref.downloadUrl.await().toString()
    }

    private fun requireUid(): String =
        auth.currentUser?.uid ?: throw IllegalStateException("يجب تسجيل الدخول أولاً.")

    private fun requireSafeSegment(value: String) {
        require(value.matches(Regex("^[A-Za-z0-9._-]{1,120}$"))) {
            "اسم الملف أو المعرّف غير صالح."
        }
    }

    private companion object {
        const val MB = 1024L * 1024L
    }
}
