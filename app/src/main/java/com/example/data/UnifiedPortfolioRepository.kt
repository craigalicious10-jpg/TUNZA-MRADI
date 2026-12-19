// © 2026 Craig. All rights reserved.
package com.example.data

import android.content.Context
import com.example.R
import com.example.data.local.LocalFileEntity
import com.example.data.local.LocalFolderEntity
import com.example.data.local.LocalStudentEntity
import com.example.data.local.TunzaDao
import com.example.data.local.TunzaDatabase
import com.example.model.AppLanguage
import com.example.model.FirestoreFolderFile
import com.example.model.FirestoreProjectFolder
import com.example.model.FirestoreStudentProfile
import com.example.model.FolderFile
import com.example.model.ProjectFolder
import com.example.model.StudentProfile
import com.example.model.TRASH_RETENTION_MILLIS
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import java.util.UUID

class UnifiedPortfolioRepository(
    private val db: FirebaseFirestore,
    private val dao: TunzaDao,
    private val mediaVault: MediaVaultManager
) {
    constructor(context: Context, mediaVault: MediaVaultManager) : this(
        db = FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        ),
        dao = TunzaDatabase.getInstance(context.applicationContext).tunzaDao(),
        mediaVault = mediaVault
    )

    private val auth = Firebase.auth

    private fun requireGoogleUserId(): String =
        auth.currentUser?.uid
            ?: throw IllegalStateException("Please sign in with Google first.")

    // --- Profile ---
    fun observeProfile(userId: String, isGoogle: Boolean): Flow<StudentProfile?> =
        if (isGoogle) {
            flow {
                val uid = requireGoogleUserId()
                if (uid != userId) return@flow
                val docRef = db.collection("users").document(uid)
                emitAll(
                    docRef.snapshots()
                        .map { snap ->
                            snap.toObject(
                                FirestoreStudentProfile::class.java,
                                DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                            )?.toDomain()
                        }
                        .catch { error ->
                            val fsError = generateSequence(error) { it.cause }
                                .filterIsInstance<FirebaseFirestoreException>()
                                .firstOrNull()
                            if (fsError == null && error is CancellationException) throw error
                            if (auth.currentUser?.uid == uid) {
                                handleFirestoreError(fsError ?: error, OperationType.GET, docRef.path)
                            }
                            throw error
                        }
                )
            }
        } else {
            dao.observeStudent(userId).map { it?.toDomain() }
        }

    suspend fun ensureGoogleProfile(
        displayName: String,
        email: String,
        language: AppLanguage
    ): Result<Unit> {
        var docPath = "users/unauthenticated"
        return try {
            val uid = requireGoogleUserId()
            val docRef = db.collection("users").document(uid)
            docPath = docRef.path
            val existing = docRef.get().await()
            val safeName = displayName.trim().ifBlank { "Student" }.take(80)
            val safeEmail = email.trim().take(160)
            if (existing.exists()) {
                val payload = mutableMapOf<String, Any>(
                    "consentGiven" to true,
                    "language" to language.code,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                if (safeEmail.isNotEmpty()) {
                    payload["email"] = safeEmail
                }
                docRef.update(payload).await()
            } else {
                val payload = mutableMapOf<String, Any>(
                    "userId" to uid,
                    "displayName" to safeName,
                    "consentGiven" to true,
                    "language" to language.code,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                if (safeEmail.isNotEmpty()) {
                    payload["email"] = safeEmail
                }
                docRef.set(payload).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    suspend fun saveLocalStudent(
        userId: String,
        displayName: String,
        language: AppLanguage
    ): Result<Unit> = try {
        val now = System.currentTimeMillis()
        val existing = dao.getStudentOnce(userId)
        dao.upsertStudent(
            LocalStudentEntity(
                userId = userId,
                displayName = displayName.trim().ifBlank { "Student" }.take(80),
                consentGiven = true,
                language = language.code,
                createdAtMillis = existing?.createdAtMillis ?: now,
                updatedAtMillis = now
            )
        )
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Result.failure(e)
    }

    suspend fun updateDisplayName(
        userId: String,
        isGoogle: Boolean,
        newName: String
    ): Result<Unit> {
        val cleanName = newName.trim().take(80)
        if (cleanName.isEmpty()) return Result.failure(IllegalArgumentException("Name cannot be empty"))
        return if (isGoogle) {
            var docPath = "users/$userId"
            try {
                val uid = requireGoogleUserId()
                val docRef = db.collection("users").document(uid)
                docPath = docRef.path
                docRef.update(
                    mapOf(
                        "displayName" to cleanName,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
                Result.success(Unit)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                handleFirestoreError(e, OperationType.UPDATE, docPath)
                Result.failure(e)
            }
        } else {
            try {
                val existing = dao.getStudentOnce(userId)
                    ?: return Result.failure(IllegalArgumentException("Student not found"))
                dao.upsertStudent(existing.copy(displayName = cleanName, updatedAtMillis = System.currentTimeMillis()))
                Result.success(Unit)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Result.failure(e)
            }
        }
    }

    suspend fun updateLanguage(userId: String, isGoogle: Boolean, language: AppLanguage): Result<Unit> {
        return if (isGoogle) {
            var docPath = "users/$userId"
            try {
                val uid = requireGoogleUserId()
                val docRef = db.collection("users").document(uid)
                docPath = docRef.path
                docRef.update(
                    mapOf(
                        "language" to language.code,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
                Result.success(Unit)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                handleFirestoreError(e, OperationType.UPDATE, docPath)
                Result.failure(e)
            }
        } else {
            try {
                val existing = dao.getStudentOnce(userId) ?: return Result.success(Unit)
                dao.upsertStudent(existing.copy(language = language.code, updatedAtMillis = System.currentTimeMillis()))
                Result.success(Unit)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Result.failure(e)
            }
        }
    }

    // --- Folders ---
    fun observeFolders(userId: String, isGoogle: Boolean): Flow<List<ProjectFolder>> =
        if (isGoogle) {
            flow {
                val uid = requireGoogleUserId()
                if (uid != userId) return@flow
                val path = "users/$uid/projects"
                emitAll(
                    db.collection("users").document(uid).collection("projects")
                        .orderBy("createdAt", Query.Direction.DESCENDING)
                        .snapshots()
                        .map { snap ->
                            snap.toObjects(
                                FirestoreProjectFolder::class.java,
                                DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                            ).map { it.toDomain() }
                        }
                        .catch { error ->
                            val fsError = generateSequence(error) { it.cause }
                                .filterIsInstance<FirebaseFirestoreException>()
                                .firstOrNull()
                            if (fsError == null && error is CancellationException) throw error
                            if (auth.currentUser?.uid == uid) {
                                handleFirestoreError(fsError ?: error, OperationType.LIST, path)
                            }
                            throw error
                        }
                )
            }
        } else {
            dao.observeFolders(userId).map { list -> list.map { it.toDomain() } }
        }

    suspend fun createFolder(
        userId: String,
        isGoogle: Boolean,
        title: String,
        subject: String,
        description: String
    ): Result<String> {
        val cleanTitle = title.trim().take(120)
        val cleanSubject = subject.trim().take(80)
        val cleanDesc = description.trim().take(1000)
        if (cleanTitle.isEmpty()) return Result.failure(IllegalArgumentException("Title is required"))
        val folderId = "proj_${UUID.randomUUID().toString().replace("-", "").take(16)}"

        return if (isGoogle) {
            var docPath = "users/$userId/projects/$folderId"
            try {
                val uid = requireGoogleUserId()
                val docRef = db.collection("users").document(uid).collection("projects").document(folderId)
                docPath = docRef.path
                val payload = mapOf(
                    "userId" to uid,
                    "title" to cleanTitle,
                    "subject" to cleanSubject,
                    "description" to cleanDesc,
                    "itemCount" to 0L,
                    "totalBytes" to 0L,
                    "trashed" to false,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                docRef.set(payload).await()
                Result.success(folderId)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                handleFirestoreError(e, OperationType.CREATE, docPath)
                Result.failure(e)
            }
        } else {
            try {
                val now = System.currentTimeMillis()
                dao.upsertFolder(
                    LocalFolderEntity(
                        id = folderId,
                        userId = userId,
                        title = cleanTitle,
                        subject = cleanSubject,
                        description = cleanDesc,
                        itemCount = 0,
                        totalBytes = 0L,
                        coverThumbBase64 = null,
                        trashed = false,
                        trashedAtMillis = null,
                        createdAtMillis = now,
                        updatedAtMillis = now
                    )
                )
                Result.success(folderId)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Result.failure(e)
            }
        }
    }

    suspend fun updateFolderMeta(
        userId: String,
        isGoogle: Boolean,
        folderId: String,
        title: String,
        subject: String,
        description: String
    ): Result<Unit> {
        val cleanTitle = title.trim().take(120)
        val cleanSubject = subject.trim().take(80)
        val cleanDesc = description.trim().take(1000)
        if (cleanTitle.isEmpty()) return Result.failure(IllegalArgumentException("Title is required"))

        return if (isGoogle) {
            var docPath = "users/$userId/projects/$folderId"
            try {
                val uid = requireGoogleUserId()
                val docRef = db.collection("users").document(uid).collection("projects").document(folderId)
                docPath = docRef.path
                docRef.update(
                    mapOf(
                        "title" to cleanTitle,
                        "subject" to cleanSubject,
                        "description" to cleanDesc,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
                Result.success(Unit)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                handleFirestoreError(e, OperationType.UPDATE, docPath)
                Result.failure(e)
            }
        } else {
            try {
                dao.updateFolderMeta(userId, folderId, cleanTitle, cleanSubject, cleanDesc, System.currentTimeMillis())
                Result.success(Unit)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Result.failure(e)
            }
        }
    }

    suspend fun setFolderTrashed(
        userId: String,
        isGoogle: Boolean,
        folderId: String,
        trashed: Boolean
    ): Result<Unit> {
        return if (isGoogle) {
            var docPath = "users/$userId/projects/$folderId"
            try {
                val uid = requireGoogleUserId()
                val docRef = db.collection("users").document(uid).collection("projects").document(folderId)
                docPath = docRef.path
                val payload = mapOf<String, Any>(
                    "trashed" to trashed,
                    "trashedAt" to if (trashed) FieldValue.serverTimestamp() else FieldValue.delete(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                docRef.update(payload).await()
                Result.success(Unit)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                handleFirestoreError(e, OperationType.UPDATE, docPath)
                Result.failure(e)
            }
        } else {
            try {
                val now = System.currentTimeMillis()
                dao.setFolderTrashed(userId, folderId, trashed, if (trashed) now else null, now)
                Result.success(Unit)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Result.failure(e)
            }
        }
    }

    suspend fun deleteFolderForever(
        userId: String,
        isGoogle: Boolean,
        folderId: String
    ): Result<Unit> {
        mediaVault.deleteFolderMedia(userId, folderId)
        return if (isGoogle) {
            var docPath = "users/$userId/projects/$folderId"
            try {
                val uid = requireGoogleUserId()
                val folderRef = db.collection("users").document(uid).collection("projects").document(folderId)
                docPath = folderRef.path
                val itemsSnap = folderRef.collection("items").get().await()
                for (doc in itemsSnap.documents) {
                    doc.reference.delete().await()
                }
                folderRef.delete().await()
                Result.success(Unit)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                handleFirestoreError(e, OperationType.DELETE, docPath)
                Result.failure(e)
            }
        } else {
            try {
                dao.deleteFolder(userId, folderId)
                Result.success(Unit)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Result.failure(e)
            }
        }
    }

    suspend fun purgeExpiredTrash(userId: String, isGoogle: Boolean, allFolders: List<ProjectFolder>) {
        val now = System.currentTimeMillis()
        val expired = allFolders.filter { folder ->
            folder.trashed && folder.trashedAtMillis != null &&
                (now - folder.trashedAtMillis) >= TRASH_RETENTION_MILLIS
        }
        for (folder in expired) {
            deleteFolderForever(userId, isGoogle, folder.id)
        }
    }

    // --- Files ---
    fun observeFiles(userId: String, isGoogle: Boolean, folderId: String): Flow<List<FolderFile>> =
        if (isGoogle) {
            flow {
                val uid = requireGoogleUserId()
                if (uid != userId) return@flow
                val path = "users/$uid/projects/$folderId/items"
                emitAll(
                    db.collection("users").document(uid)
                        .collection("projects").document(folderId)
                        .collection("items")
                        .orderBy("createdAt", Query.Direction.DESCENDING)
                        .snapshots()
                        .map { snap ->
                            snap.toObjects(
                                FirestoreFolderFile::class.java,
                                DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                            ).map { it.toDomain() }
                        }
                        .catch { error ->
                            val fsError = generateSequence(error) { it.cause }
                                .filterIsInstance<FirebaseFirestoreException>()
                                .firstOrNull()
                            if (fsError == null && error is CancellationException) throw error
                            if (auth.currentUser?.uid == uid) {
                                handleFirestoreError(fsError ?: error, OperationType.LIST, path)
                            }
                            throw error
                        }
                )
            }
        } else {
            dao.observeFiles(userId, folderId).map { list -> list.map { it.toDomain() } }
        }

    suspend fun addFile(
        userId: String,
        isGoogle: Boolean,
        folderId: String,
        file: FolderFile
    ): Result<Unit> {
        val safeName = file.fileName.trim().ifBlank { "file" }.take(160)
        return if (isGoogle) {
            var docPath = "users/$userId/projects/$folderId/items/${file.id}"
            try {
                val uid = requireGoogleUserId()
                val itemRef = db.collection("users").document(uid)
                    .collection("projects").document(folderId)
                    .collection("items").document(file.id)
                docPath = itemRef.path
                val payload = mapOf(
                    "userId" to uid,
                    "projectId" to folderId,
                    "kind" to file.kind,
                    "fileName" to safeName,
                    "mimeType" to file.mimeType.take(120),
                    "localUri" to file.localUri.take(600),
                    "thumbBase64" to file.thumbBase64?.takeIf { it.length <= 140_000 },
                    "sizeBytes" to file.sizeBytes.coerceIn(0L, 209_715_200L),
                    "durationSeconds" to file.durationSeconds.coerceIn(0, 3600).toLong(),
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                ).filterValues { it != null }
                itemRef.set(payload).await()
                recomputeFirestoreFolderStats(uid, folderId)
                Result.success(Unit)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                handleFirestoreError(e, OperationType.CREATE, docPath)
                Result.failure(e)
            }
        } else {
            try {
                val now = System.currentTimeMillis()
                dao.upsertFile(
                    LocalFileEntity(
                        id = file.id,
                        userId = userId,
                        projectId = folderId,
                        kind = file.kind,
                        fileName = safeName,
                        mimeType = file.mimeType.take(120),
                        localUri = file.localUri.take(600),
                        thumbBase64 = file.thumbBase64,
                        sizeBytes = file.sizeBytes.coerceAtLeast(0L),
                        durationSeconds = file.durationSeconds.coerceAtLeast(0),
                        createdAtMillis = now,
                        updatedAtMillis = now
                    )
                )
                recomputeLocalFolderStats(userId, folderId)
                Result.success(Unit)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Result.failure(e)
            }
        }
    }

    suspend fun removeFile(
        userId: String,
        isGoogle: Boolean,
        folderId: String,
        file: FolderFile
    ): Result<Unit> {
        mediaVault.deleteLocalUri(file.localUri)
        return if (isGoogle) {
            var docPath = "users/$userId/projects/$folderId/items/${file.id}"
            try {
                val uid = requireGoogleUserId()
                val itemRef = db.collection("users").document(uid)
                    .collection("projects").document(folderId)
                    .collection("items").document(file.id)
                docPath = itemRef.path
                itemRef.delete().await()
                recomputeFirestoreFolderStats(uid, folderId)
                Result.success(Unit)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                handleFirestoreError(e, OperationType.DELETE, docPath)
                Result.failure(e)
            }
        } else {
            try {
                dao.deleteFile(userId, file.id)
                recomputeLocalFolderStats(userId, folderId)
                Result.success(Unit)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Result.failure(e)
            }
        }
    }

    // --- Link name-only local student work to a newly signed-in Google account ---
    suspend fun migrateLocalToGoogle(
        localUserId: String,
        googleName: String,
        googleEmail: String,
        language: AppLanguage
    ): Result<Int> {
        return try {
            val uid = requireGoogleUserId()
            val localStudent = dao.getStudentOnce(localUserId)
            val chosenName = localStudent?.displayName?.takeIf { it.isNotBlank() } ?: googleName
            ensureGoogleProfile(chosenName, googleEmail, language).getOrThrow()

            val localFolders = dao.getFoldersOnce(localUserId)
            for (folder in localFolders) {
                val folderRef = db.collection("users").document(uid)
                    .collection("projects").document(folder.id)
                val folderPayload = mutableMapOf<String, Any>(
                    "userId" to uid,
                    "title" to folder.title.take(120),
                    "subject" to folder.subject.take(80),
                    "description" to folder.description.take(1000),
                    "itemCount" to folder.itemCount.toLong(),
                    "totalBytes" to folder.totalBytes,
                    "trashed" to folder.trashed,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                folder.coverThumbBase64?.takeIf { it.length <= 140_000 }?.let {
                    folderPayload["coverThumbBase64"] = it
                }
                if (folder.trashed) {
                    folderPayload["trashedAt"] = FieldValue.serverTimestamp()
                }
                folderRef.set(folderPayload).await()

                val localFiles = dao.getFilesOnce(localUserId, folder.id)
                for (f in localFiles) {
                    val filePayload = mapOf(
                        "userId" to uid,
                        "projectId" to folder.id,
                        "kind" to f.kind,
                        "fileName" to f.fileName.take(160),
                        "mimeType" to f.mimeType.take(120),
                        "localUri" to f.localUri.take(600),
                        "thumbBase64" to f.thumbBase64?.takeIf { it.length <= 140_000 },
                        "sizeBytes" to f.sizeBytes.coerceIn(0L, 209_715_200L),
                        "durationSeconds" to f.durationSeconds.coerceIn(0, 3600).toLong(),
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    ).filterValues { it != null }
                    folderRef.collection("items").document(f.id).set(filePayload).await()
                }
            }
            dao.deleteAllFoldersForUser(localUserId)
            dao.deleteStudent(localUserId)
            Result.success(localFolders.size)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "users/${auth.currentUser?.uid}/projects")
            Result.failure(e)
        }
    }

    private suspend fun recomputeFirestoreFolderStats(uid: String, folderId: String) {
        val folderRef = db.collection("users").document(uid).collection("projects").document(folderId)
        val items = folderRef.collection("items").get().await().documents
        val totalBytes = items.sumOf { (it.get("sizeBytes") as? Number)?.toLong() ?: 0L }
            .coerceIn(0L, 2_147_483_648L)
        val coverThumb = items.firstNotNullOfOrNull { doc ->
            (doc.get("thumbBase64") as? String)?.takeIf { it.isNotBlank() && it.length <= 140_000 }
        }
        val payload = mutableMapOf<String, Any>(
            "itemCount" to items.size.toLong(),
            "totalBytes" to totalBytes,
            "updatedAt" to FieldValue.serverTimestamp()
        )
        if (coverThumb != null) {
            payload["coverThumbBase64"] = coverThumb
        } else {
            payload["coverThumbBase64"] = FieldValue.delete()
        }
        folderRef.update(payload).await()
    }

    private suspend fun recomputeLocalFolderStats(userId: String, folderId: String) {
        val folder = dao.getFolderOnce(userId, folderId) ?: return
        val files = dao.getFilesOnce(userId, folderId)
        val coverThumb = files.firstOrNull { !it.thumbBase64.isNullOrBlank() }?.thumbBase64
        dao.upsertFolder(
            folder.copy(
                itemCount = files.size,
                totalBytes = files.sumOf { it.sizeBytes }.coerceAtLeast(0L),
                coverThumbBase64 = coverThumb,
                updatedAtMillis = System.currentTimeMillis()
            )
        )
    }
}
