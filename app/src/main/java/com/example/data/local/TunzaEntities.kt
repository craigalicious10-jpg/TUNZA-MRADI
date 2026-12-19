// © 2026 Craig. All rights reserved.
package com.example.data.local

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import com.example.model.FolderFile
import com.example.model.ProjectFolder
import com.example.model.StudentProfile

@Entity(tableName = "local_students")
data class LocalStudentEntity(
    @PrimaryKey val userId: String,
    val displayName: String,
    val consentGiven: Boolean,
    val language: String,
    val createdAtMillis: Long,
    val updatedAtMillis: Long
) {
    fun toDomain(): StudentProfile = StudentProfile(
        userId = userId,
        displayName = displayName,
        email = "",
        consentGiven = consentGiven,
        language = language,
        isGoogleLinked = false,
        createdAtMillis = createdAtMillis,
        updatedAtMillis = updatedAtMillis
    )
}

@Entity(tableName = "local_folders", indices = [Index("userId")])
data class LocalFolderEntity(
    @PrimaryKey val id: String,
    val userId: String,
    val title: String,
    val subject: String,
    val description: String,
    val itemCount: Int,
    val totalBytes: Long,
    val coverThumbBase64: String?,
    val trashed: Boolean,
    val trashedAtMillis: Long?,
    val createdAtMillis: Long,
    val updatedAtMillis: Long
) {
    fun toDomain(): ProjectFolder = ProjectFolder(
        id = id,
        userId = userId,
        title = title,
        subject = subject,
        description = description,
        itemCount = itemCount,
        totalBytes = totalBytes,
        coverThumbBase64 = coverThumbBase64,
        trashed = trashed,
        trashedAtMillis = trashedAtMillis,
        createdAtMillis = createdAtMillis,
        updatedAtMillis = updatedAtMillis
    )
}

@Entity(
    tableName = "local_files",
    foreignKeys = [
        ForeignKey(
            entity = LocalFolderEntity::class,
            parentColumns = ["id"],
            childColumns = ["projectId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("projectId"), Index("userId")]
)
data class LocalFileEntity(
    @PrimaryKey val id: String,
    val userId: String,
    val projectId: String,
    val kind: String,
    val fileName: String,
    val mimeType: String,
    val localUri: String,
    val thumbBase64: String?,
    val sizeBytes: Long,
    val durationSeconds: Int,
    val createdAtMillis: Long,
    val updatedAtMillis: Long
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
        sizeBytes = sizeBytes,
        durationSeconds = durationSeconds,
        createdAtMillis = createdAtMillis,
        updatedAtMillis = updatedAtMillis
    )
}
