// © 2026 Craig. All rights reserved.
package com.example.data.local

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import com.example.model.LearnerProfile
import com.example.model.PortfolioItem
import com.example.model.PortfolioProject

@Entity(tableName = "learner_profiles")
data class LearnerProfileEntity(
    @PrimaryKey val id: String = "local_learner",
    val displayName: String,
    val grade: Int,
    val pathway: String,
    val schoolName: String,
    val schoolCode: String,
    val birthYear: Int,
    val minorAccount: Boolean,
    val consentGiven: Boolean,
    val guardianName: String,
    val consentMethod: String,
    val consentAtMillis: Long?,
    val consentWithdrawn: Boolean,
    val language: String,
    val storageUsedBytes: Long,
    val createdAtMillis: Long,
    val updatedAtMillis: Long
) {
    fun toDomain(): LearnerProfile = LearnerProfile(
        id = id,
        userId = id,
        displayName = displayName,
        grade = grade,
        pathway = pathway,
        schoolName = schoolName,
        schoolCode = schoolCode,
        birthYear = birthYear,
        minorAccount = minorAccount,
        consentGiven = consentGiven,
        guardianName = guardianName,
        consentMethod = consentMethod,
        consentAtMillis = consentAtMillis,
        consentWithdrawn = consentWithdrawn,
        language = language,
        storageUsedBytes = storageUsedBytes,
        createdAtMillis = createdAtMillis,
        updatedAtMillis = updatedAtMillis
    )

    companion object {
        fun fromDomain(profile: LearnerProfile): LearnerProfileEntity = LearnerProfileEntity(
            id = "local_learner",
            displayName = profile.displayName.trim().take(80),
            grade = profile.grade.coerceIn(1, 12),
            pathway = profile.pathway,
            schoolName = profile.schoolName.trim().take(100),
            schoolCode = profile.schoolCode.trim().take(32),
            birthYear = profile.birthYear.coerceIn(1990, 2022),
            minorAccount = profile.minorAccount,
            consentGiven = profile.consentGiven,
            guardianName = profile.guardianName.trim().take(80),
            consentMethod = profile.consentMethod,
            consentAtMillis = profile.consentAtMillis,
            consentWithdrawn = profile.consentWithdrawn,
            language = profile.language,
            storageUsedBytes = profile.storageUsedBytes.coerceAtLeast(0L),
            createdAtMillis = profile.createdAtMillis,
            updatedAtMillis = profile.updatedAtMillis
        )
    }
}

@Entity(tableName = "portfolio_projects")
data class PortfolioProjectEntity(
    @PrimaryKey val id: String,
    val title: String,
    val description: String,
    val learningAreaId: String,
    val learningAreaName: String,
    val pathway: String,
    val grade: Int,
    val term: Int,
    val schoolYear: Int,
    val competencyIdsCsv: String,
    val reflection: String,
    val selfRating: String,
    val itemKindsCsv: String,
    val itemCount: Int,
    val totalBytes: Long,
    val coverThumbBase64: String?,
    val trashed: Boolean,
    val trashedAtMillis: Long?,
    val createdAtMillis: Long,
    val updatedAtMillis: Long
) {
    fun toDomain(): PortfolioProject = PortfolioProject(
        id = id,
        userId = "local_learner",
        title = title,
        description = description,
        learningAreaId = learningAreaId,
        learningAreaName = learningAreaName,
        pathway = pathway,
        grade = grade,
        term = term,
        schoolYear = schoolYear,
        competencyIds = competencyIdsCsv.split(",").filter { it.isNotBlank() },
        reflection = reflection,
        selfRating = selfRating,
        itemKinds = itemKindsCsv.split(",").filter { it.isNotBlank() },
        itemCount = itemCount,
        totalBytes = totalBytes,
        coverThumbBase64 = coverThumbBase64,
        trashed = trashed,
        trashedAtMillis = trashedAtMillis,
        createdAtMillis = createdAtMillis,
        updatedAtMillis = updatedAtMillis
    )

    companion object {
        fun fromDomain(project: PortfolioProject): PortfolioProjectEntity = PortfolioProjectEntity(
            id = project.id,
            title = project.title.trim().take(120),
            description = project.description.trim().take(1000),
            learningAreaId = project.learningAreaId,
            learningAreaName = project.learningAreaName,
            pathway = project.pathway,
            grade = project.grade.coerceIn(1, 12),
            term = project.term.coerceIn(1, 3),
            schoolYear = project.schoolYear,
            competencyIdsCsv = project.competencyIds.distinct().take(3).joinToString(","),
            reflection = project.reflection.trim().take(1500),
            selfRating = project.selfRating,
            itemKindsCsv = project.itemKinds.distinct().take(4).joinToString(","),
            itemCount = project.itemCount.coerceAtLeast(0),
            totalBytes = project.totalBytes.coerceAtLeast(0L),
            coverThumbBase64 = project.coverThumbBase64,
            trashed = project.trashed,
            trashedAtMillis = project.trashedAtMillis,
            createdAtMillis = project.createdAtMillis,
            updatedAtMillis = project.updatedAtMillis
        )
    }
}

@Entity(
    tableName = "portfolio_items",
    foreignKeys = [
        ForeignKey(
            entity = PortfolioProjectEntity::class,
            parentColumns = ["id"],
            childColumns = ["projectId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("projectId")]
)
data class PortfolioItemEntity(
    @PrimaryKey val id: String,
    val projectId: String,
    val kind: String,
    val title: String,
    val caption: String,
    val noteContent: String,
    val mimeType: String,
    val fileName: String,
    val localUri: String,
    val thumbBase64: String?,
    val sizeBytes: Long,
    val durationSeconds: Int,
    val syncStatus: String,
    val exifStripped: Boolean,
    val createdAtMillis: Long,
    val updatedAtMillis: Long
) {
    fun toDomain(): PortfolioItem = PortfolioItem(
        id = id,
        userId = "local_learner",
        projectId = projectId,
        kind = kind,
        title = title,
        caption = caption,
        noteContent = noteContent,
        mimeType = mimeType,
        fileName = fileName,
        localUri = localUri,
        thumbBase64 = thumbBase64,
        sizeBytes = sizeBytes,
        durationSeconds = durationSeconds,
        syncStatus = syncStatus,
        exifStripped = exifStripped,
        createdAtMillis = createdAtMillis,
        updatedAtMillis = updatedAtMillis
    )

    companion object {
        fun fromDomain(item: PortfolioItem): PortfolioItemEntity = PortfolioItemEntity(
            id = item.id,
            projectId = item.projectId,
            kind = item.kind,
            title = item.title.trim().take(120),
            caption = item.caption.trim().take(500),
            noteContent = item.noteContent.take(100_000),
            mimeType = item.mimeType,
            fileName = item.fileName,
            localUri = item.localUri,
            thumbBase64 = item.thumbBase64,
            sizeBytes = item.sizeBytes.coerceAtLeast(0L),
            durationSeconds = item.durationSeconds.coerceIn(0, 120),
            syncStatus = item.syncStatus,
            exifStripped = item.exifStripped,
            createdAtMillis = item.createdAtMillis,
            updatedAtMillis = item.updatedAtMillis
        )
    }
}
