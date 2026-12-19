// © 2026 Craig. All rights reserved.
package com.example.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

enum class ItemKind(val code: String) {
    PHOTO("photo"),
    VIDEO("video"),
    DOCUMENT("document"),
    NOTE("note");

    companion object {
        fun fromCode(raw: String?): ItemKind =
            entries.firstOrNull { it.code == raw } ?: DOCUMENT
    }
}

enum class AppLanguage(val code: String) {
    EN("en"),
    SW("sw");

    companion object {
        fun fromCode(raw: String?): AppLanguage =
            entries.firstOrNull { it.code == raw } ?: EN
    }
}

// Unified UI domain models (shared by both Google/Firestore mode and local name-only backup mode)
data class StudentProfile(
    val userId: String = "",
    val displayName: String = "",
    val email: String = "",
    val consentGiven: Boolean = false,
    val language: String = AppLanguage.EN.code,
    val isGoogleLinked: Boolean = false,
    val createdAtMillis: Long = System.currentTimeMillis(),
    val updatedAtMillis: Long = System.currentTimeMillis()
)

data class ProjectFolder(
    val id: String = "",
    val userId: String = "",
    val title: String = "",
    val subject: String = "",
    val description: String = "",
    val itemCount: Int = 0,
    val totalBytes: Long = 0L,
    val coverThumbBase64: String? = null,
    val trashed: Boolean = false,
    val trashedAtMillis: Long? = null,
    val createdAtMillis: Long = System.currentTimeMillis(),
    val updatedAtMillis: Long = System.currentTimeMillis()
)

data class FolderFile(
    val id: String = "",
    val userId: String = "",
    val projectId: String = "",
    val kind: String = ItemKind.DOCUMENT.code,
    val fileName: String = "",
    val mimeType: String = "",
    val localUri: String = "",
    val thumbBase64: String? = null,
    val sizeBytes: Long = 0L,
    val durationSeconds: Int = 0,
    val createdAtMillis: Long = System.currentTimeMillis(),
    val updatedAtMillis: Long = System.currentTimeMillis()
)

// Firestore DTOs (@Keep + @IgnoreExtraProperties + default values + ServerTimestamp)
@Keep
@IgnoreExtraProperties
data class FirestoreStudentProfile(
    val userId: String = "",
    val displayName: String = "",
    val email: String? = null,
    val consentGiven: Boolean = false,
    val language: String = AppLanguage.EN.code,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun toDomain(): StudentProfile = StudentProfile(
        userId = userId,
        displayName = displayName,
        email = email.orEmpty(),
        consentGiven = consentGiven,
        language = language,
        isGoogleLinked = true,
        createdAtMillis = createdAt?.toDate()?.time ?: System.currentTimeMillis(),
        updatedAtMillis = updatedAt?.toDate()?.time ?: System.currentTimeMillis()
    )
}

@Keep
@IgnoreExtraProperties
data class FirestoreProjectFolder(
    @DocumentId val id: String = "",
    val userId: String = "",
    val title: String = "",
    val subject: String = "",
    val description: String = "",
    val itemCount: Long = 0L,
    val totalBytes: Long = 0L,
    val coverThumbBase64: String? = null,
    val trashed: Boolean = false,
    val trashedAt: Timestamp? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun toDomain(): ProjectFolder = ProjectFolder(
        id = id,
        userId = userId,
        title = title,
        subject = subject,
        description = description,
        itemCount = itemCount.toInt().coerceAtLeast(0),
        totalBytes = totalBytes.coerceAtLeast(0L),
        coverThumbBase64 = coverThumbBase64,
        trashed = trashed,
        trashedAtMillis = trashedAt?.toDate()?.time,
        createdAtMillis = createdAt?.toDate()?.time ?: System.currentTimeMillis(),
        updatedAtMillis = updatedAt?.toDate()?.time ?: System.currentTimeMillis()
    )
}

@Keep
@IgnoreExtraProperties
data class FirestoreFolderFile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val projectId: String = "",
    val kind: String = ItemKind.DOCUMENT.code,
    val fileName: String = "",
    val mimeType: String = "",
    val localUri: String = "",
    val thumbBase64: String? = null,
    val sizeBytes: Long = 0L,
    val durationSeconds: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun toDomain(): FolderFile = FolderFile(
        id = id,
        userId = userId,
        projectId = projectId,
        kind = kind,
        fileName = fileName,
        mimeType = mimeType,
        localUri = localUri,
        thumbBase64 = thumbBase64,
        sizeBytes = sizeBytes.coerceAtLeast(0L),
        durationSeconds = durationSeconds.toInt().coerceAtLeast(0),
        createdAtMillis = createdAt?.toDate()?.time ?: System.currentTimeMillis(),
        updatedAtMillis = updatedAt?.toDate()?.time ?: System.currentTimeMillis()
    )
}

const val TRASH_RETENTION_DAYS = 30L
const val TRASH_RETENTION_MILLIS = TRASH_RETENTION_DAYS * 24L * 60L * 60L * 1000L

fun daysUntilPermanentDelete(trashedAtMillis: Long?, nowMillis: Long = System.currentTimeMillis()): Int {
    if (trashedAtMillis == null) return TRASH_RETENTION_DAYS.toInt()
    val elapsed = (nowMillis - trashedAtMillis).coerceAtLeast(0L)
    val remainingMs = (TRASH_RETENTION_MILLIS - elapsed).coerceAtLeast(0L)
    return ((remainingMs + 86_399_999L) / 86_400_000L).toInt().coerceIn(0, TRASH_RETENTION_DAYS.toInt())
}
