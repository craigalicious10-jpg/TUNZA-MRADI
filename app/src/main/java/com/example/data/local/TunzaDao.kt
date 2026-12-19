// © 2026 Craig. All rights reserved.
package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface TunzaDao {
    @Query("SELECT * FROM learner_profiles WHERE id = 'local_learner' LIMIT 1")
    fun observeProfile(): Flow<LearnerProfileEntity?>

    @Query("SELECT * FROM learner_profiles WHERE id = 'local_learner' LIMIT 1")
    suspend fun getProfileOnce(): LearnerProfileEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertProfile(profile: LearnerProfileEntity)

    @Query("UPDATE learner_profiles SET language = :language, updatedAtMillis = :updatedAtMillis WHERE id = 'local_learner'")
    suspend fun updateLanguage(language: String, updatedAtMillis: Long)

    @Query("UPDATE learner_profiles SET consentGiven = 0, consentWithdrawn = 1, updatedAtMillis = :updatedAtMillis WHERE id = 'local_learner'")
    suspend fun withdrawConsent(updatedAtMillis: Long)

    @Query("UPDATE learner_profiles SET storageUsedBytes = :bytes, updatedAtMillis = :updatedAtMillis WHERE id = 'local_learner'")
    suspend fun updateStorageUsed(bytes: Long, updatedAtMillis: Long)

    @Query("DELETE FROM learner_profiles")
    suspend fun deleteAllProfiles()

    @Query("SELECT * FROM portfolio_projects WHERE trashed = 0 ORDER BY createdAtMillis DESC")
    fun observeProjects(): Flow<List<PortfolioProjectEntity>>

    @Query("SELECT * FROM portfolio_projects WHERE id = :projectId LIMIT 1")
    fun observeProject(projectId: String): Flow<PortfolioProjectEntity?>

    @Query("SELECT * FROM portfolio_projects WHERE id = :projectId LIMIT 1")
    suspend fun getProjectOnce(projectId: String): PortfolioProjectEntity?

    @Query("SELECT * FROM portfolio_projects")
    suspend fun getAllProjectsOnce(): List<PortfolioProjectEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertProject(project: PortfolioProjectEntity)

    @Query("UPDATE portfolio_projects SET trashed = :trashed, trashedAtMillis = :trashedAtMillis, updatedAtMillis = :updatedAtMillis WHERE id = :projectId")
    suspend fun setProjectTrashed(
        projectId: String,
        trashed: Boolean,
        trashedAtMillis: Long?,
        updatedAtMillis: Long
    )

    @Query("DELETE FROM portfolio_projects WHERE id = :projectId")
    suspend fun deleteProjectById(projectId: String)

    @Query("DELETE FROM portfolio_projects")
    suspend fun deleteAllProjects()

    @Query("SELECT * FROM portfolio_items WHERE projectId = :projectId ORDER BY createdAtMillis DESC")
    fun observeItems(projectId: String): Flow<List<PortfolioItemEntity>>

    @Query("SELECT * FROM portfolio_items WHERE projectId = :projectId ORDER BY createdAtMillis DESC")
    suspend fun getItemsForProjectOnce(projectId: String): List<PortfolioItemEntity>

    @Query("SELECT * FROM portfolio_items WHERE syncStatus != 'synced' ORDER BY createdAtMillis DESC")
    suspend fun getQueuedItemsOnce(): List<PortfolioItemEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertItem(item: PortfolioItemEntity)

    @Query("UPDATE portfolio_items SET title = :title, noteContent = :noteContent, caption = :caption, sizeBytes = :sizeBytes, syncStatus = :syncStatus, updatedAtMillis = :updatedAtMillis WHERE id = :itemId")
    suspend fun updateNoteItem(
        itemId: String,
        title: String,
        noteContent: String,
        caption: String,
        sizeBytes: Long,
        syncStatus: String,
        updatedAtMillis: Long
    )

    @Query("UPDATE portfolio_items SET syncStatus = :syncStatus, updatedAtMillis = :updatedAtMillis WHERE id = :itemId")
    suspend fun updateItemSyncStatus(itemId: String, syncStatus: String, updatedAtMillis: Long)

    @Query("DELETE FROM portfolio_items WHERE id = :itemId")
    suspend fun deleteItemById(itemId: String)
}
