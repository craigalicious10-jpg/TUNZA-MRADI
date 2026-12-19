// © 2026 Craig. All rights reserved.
package com.example.data

import android.content.Context
import com.example.data.local.LearnerProfileEntity
import com.example.data.local.PortfolioItemEntity
import com.example.data.local.PortfolioProjectEntity
import com.example.data.local.TunzaDao
import com.example.data.local.TunzaDatabase
import com.example.model.AppLanguage
import com.example.model.CbcCatalog
import com.example.model.CbcPathway
import com.example.model.LearnerProfile
import com.example.model.PortfolioItem
import com.example.model.PortfolioProject
import com.example.model.SelfRating
import com.example.model.SyncStatus
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.util.UUID

class PortfolioRepository(
    private val dao: TunzaDao
) {
    constructor(context: Context) : this(
        TunzaDatabase.getInstance(context.applicationContext).tunzaDao()
    )

    fun observeProfile(): Flow<LearnerProfile?> =
        dao.observeProfile().map { it?.toDomain() }

    fun observeProjects(): Flow<List<PortfolioProject>> =
        dao.observeProjects().map { list -> list.map { it.toDomain() } }

    fun observeProject(projectId: String): Flow<PortfolioProject?> =
        dao.observeProject(projectId).map { it?.toDomain() }

    fun observeItems(projectId: String): Flow<List<PortfolioItem>> =
        dao.observeItems(projectId).map { list -> list.map { it.toDomain() } }

    suspend fun saveProfile(profile: LearnerProfile, isNew: Boolean): Result<Unit> {
        return try {
            require(profile.displayName.trim().isNotEmpty()) { "Name is required" }
            val now = System.currentTimeMillis()
            val existing = dao.getProfileOnce()
            val consentAt = if (profile.consentGiven) {
                existing?.consentAtMillis ?: now
            } else {
                null
            }
            val entity = LearnerProfileEntity.fromDomain(
                profile.copy(
                    id = "local_learner",
                    userId = "local_learner",
                    consentAtMillis = consentAt,
                    storageUsedBytes = existing?.storageUsedBytes ?: profile.storageUsedBytes,
                    createdAtMillis = if (isNew || existing == null) now else existing.createdAtMillis,
                    updatedAtMillis = now
                )
            )
            dao.upsertProfile(entity)
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun updateLanguage(language: AppLanguage): Result<Unit> {
        return try {
            dao.updateLanguage(language.code, System.currentTimeMillis())
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun withdrawConsent(): Result<Unit> {
        return try {
            dao.withdrawConsent(System.currentTimeMillis())
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun createProject(project: PortfolioProject): Result<String> {
        return try {
            require(project.title.trim().isNotEmpty()) { "Project title is required" }
            val now = System.currentTimeMillis()
            val projectId = "proj_${UUID.randomUUID().toString().replace("-", "").take(16)}"
            val entity = PortfolioProjectEntity.fromDomain(
                project.copy(
                    id = projectId,
                    userId = "local_learner",
                    createdAtMillis = now,
                    updatedAtMillis = now
                )
            )
            dao.upsertProject(entity)
            Result.success(projectId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun updateProject(
        projectId: String,
        title: String,
        description: String,
        learningAreaId: String,
        learningAreaName: String,
        pathway: CbcPathway,
        grade: Int,
        term: Int,
        schoolYear: Int,
        competencyIds: List<String>,
        reflection: String,
        selfRating: SelfRating
    ): Result<Unit> {
        return try {
            require(title.trim().isNotEmpty()) { "Title cannot be empty" }
            require(competencyIds.isNotEmpty()) { "Pick 1 to 3 competencies" }
            val existing = dao.getProjectOnce(projectId)
                ?: return Result.failure(IllegalArgumentException("Project not found"))
            val updated = existing.copy(
                title = title.trim().take(120),
                description = description.trim().take(1000),
                learningAreaId = learningAreaId,
                learningAreaName = learningAreaName,
                pathway = pathway.code,
                grade = grade.coerceIn(1, 12),
                term = term.coerceIn(1, 3),
                schoolYear = schoolYear,
                competencyIdsCsv = competencyIds.distinct().take(3).joinToString(","),
                reflection = reflection.trim().take(1500),
                selfRating = selfRating.code,
                updatedAtMillis = System.currentTimeMillis()
            )
            dao.upsertProject(updated)
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun setProjectTrashed(projectId: String, trashed: Boolean): Result<Unit> {
        return try {
            val now = System.currentTimeMillis()
            dao.setProjectTrashed(
                projectId = projectId,
                trashed = trashed,
                trashedAtMillis = if (trashed) now else null,
                updatedAtMillis = now
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun addItem(projectId: String, itemId: String, item: PortfolioItem): Result<String> {
        return try {
            require(item.title.trim().isNotEmpty()) { "Item title required" }
            val now = System.currentTimeMillis()
            val entity = PortfolioItemEntity.fromDomain(
                item.copy(
                    id = itemId,
                    userId = "local_learner",
                    projectId = projectId,
                    createdAtMillis = now,
                    updatedAtMillis = now
                )
            )
            dao.upsertItem(entity)
            recomputeProjectAndQuotaStats(projectId, item.thumbBase64)
            Result.success(itemId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun updateNoteItem(
        projectId: String,
        itemId: String,
        title: String,
        noteContent: String,
        syncStatus: SyncStatus
    ): Result<Unit> {
        return try {
            val cleanTitle = title.trim().ifEmpty { "Study Note" }.take(120)
            val cleanContent = noteContent.take(100_000)
            val bytes = cleanContent.toByteArray(Charsets.UTF_8).size.toLong()
            val caption = cleanContent.lineSequence().firstOrNull().orEmpty().take(140)
            dao.updateNoteItem(
                itemId = itemId,
                title = cleanTitle,
                noteContent = cleanContent,
                caption = caption,
                sizeBytes = bytes,
                syncStatus = syncStatus.code,
                updatedAtMillis = System.currentTimeMillis()
            )
            recomputeProjectAndQuotaStats(projectId, null)
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun markItemSynced(itemId: String): Result<Unit> {
        return try {
            dao.updateItemSyncStatus(itemId, SyncStatus.SYNCED.code, System.currentTimeMillis())
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun deleteItem(projectId: String, itemId: String): Result<Unit> {
        return try {
            dao.deleteItemById(itemId)
            recomputeProjectAndQuotaStats(projectId, null)
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun deleteProjectPermanently(projectId: String): Result<Unit> {
        return try {
            dao.deleteProjectById(projectId)
            recomputeUserStorageQuota()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun fetchAllItemsForExport(
        projects: List<PortfolioProject>
    ): Map<String, List<PortfolioItem>> {
        val result = mutableMapOf<String, List<PortfolioItem>>()
        for (project in projects) {
            result[project.id] = dao.getItemsForProjectOnce(project.id).map { it.toDomain() }
        }
        return result
    }

    suspend fun fetchAllQueuedItems(): List<PortfolioItem> =
        dao.getQueuedItemsOnce().map { it.toDomain() }

    suspend fun deleteAllLocalData(): Result<Unit> {
        return try {
            dao.deleteAllProjects()
            dao.deleteAllProfiles()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    private suspend fun recomputeProjectAndQuotaStats(projectId: String, newCoverThumb: String?) {
        val existing = dao.getProjectOnce(projectId) ?: return
        val items = dao.getItemsForProjectOnce(projectId)
        val kinds = items.map { it.kind }.distinct().take(4)
        val totalBytes = items.sumOf { it.sizeBytes }.coerceIn(0L, CbcCatalog.QUOTA_BYTES)
        val thumb = newCoverThumb
            ?: items.firstOrNull { !it.thumbBase64.isNullOrBlank() }?.thumbBase64
        dao.upsertProject(
            existing.copy(
                itemKindsCsv = kinds.joinToString(","),
                itemCount = items.size,
                totalBytes = totalBytes,
                coverThumbBase64 = thumb,
                updatedAtMillis = System.currentTimeMillis()
            )
        )
        recomputeUserStorageQuota()
    }

    private suspend fun recomputeUserStorageQuota() {
        val totalUsed = dao.getAllProjectsOnce()
            .sumOf { it.totalBytes }
            .coerceIn(0L, CbcCatalog.QUOTA_BYTES)
        dao.updateStorageUsed(totalUsed, System.currentTimeMillis())
    }
}
