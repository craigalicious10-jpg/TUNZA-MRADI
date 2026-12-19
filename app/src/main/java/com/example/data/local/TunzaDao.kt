// © 2026 Craig. All rights reserved.
package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface TunzaDao {
    @Query("SELECT * FROM local_students WHERE userId = :userId LIMIT 1")
    fun observeStudent(userId: String): Flow<LocalStudentEntity?>

    @Query("SELECT * FROM local_students WHERE userId = :userId LIMIT 1")
    suspend fun getStudentOnce(userId: String): LocalStudentEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertStudent(student: LocalStudentEntity)

    @Query("DELETE FROM local_students WHERE userId = :userId")
    suspend fun deleteStudent(userId: String)

    @Query("SELECT * FROM local_folders WHERE userId = :userId ORDER BY createdAtMillis DESC")
    fun observeFolders(userId: String): Flow<List<LocalFolderEntity>>

    @Query("SELECT * FROM local_folders WHERE userId = :userId ORDER BY createdAtMillis DESC")
    suspend fun getFoldersOnce(userId: String): List<LocalFolderEntity>

    @Query("SELECT * FROM local_folders WHERE id = :folderId AND userId = :userId LIMIT 1")
    suspend fun getFolderOnce(userId: String, folderId: String): LocalFolderEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertFolder(folder: LocalFolderEntity)

    @Query("UPDATE local_folders SET title = :title, subject = :subject, description = :description, updatedAtMillis = :updatedAt WHERE id = :folderId AND userId = :userId")
    suspend fun updateFolderMeta(
        userId: String,
        folderId: String,
        title: String,
        subject: String,
        description: String,
        updatedAt: Long
    )

    @Query("UPDATE local_folders SET trashed = :trashed, trashedAtMillis = :trashedAt, updatedAtMillis = :updatedAt WHERE id = :folderId AND userId = :userId")
    suspend fun setFolderTrashed(
        userId: String,
        folderId: String,
        trashed: Boolean,
        trashedAt: Long?,
        updatedAt: Long
    )

    @Query("DELETE FROM local_folders WHERE id = :folderId AND userId = :userId")
    suspend fun deleteFolder(userId: String, folderId: String)

    @Query("DELETE FROM local_folders WHERE userId = :userId")
    suspend fun deleteAllFoldersForUser(userId: String)

    @Query("SELECT * FROM local_files WHERE projectId = :folderId AND userId = :userId ORDER BY createdAtMillis DESC")
    fun observeFiles(userId: String, folderId: String): Flow<List<LocalFileEntity>>

    @Query("SELECT * FROM local_files WHERE projectId = :folderId AND userId = :userId ORDER BY createdAtMillis DESC")
    suspend fun getFilesOnce(userId: String, folderId: String): List<LocalFileEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertFile(file: LocalFileEntity)

    @Query("DELETE FROM local_files WHERE id = :fileId AND userId = :userId")
    suspend fun deleteFile(userId: String, fileId: String)
}
