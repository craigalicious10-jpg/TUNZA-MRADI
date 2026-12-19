// © 2026 Craig. All rights reserved.
package com.example.ui

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.MediaVaultManager
import com.example.data.PortfolioRepository
import com.example.model.ConsentMethod
import com.example.model.LearnerProfile
import com.example.model.PortfolioItem
import com.example.model.PortfolioProject
import com.example.model.SyncStatus
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

class PortfolioViewModel(
    private val repository: PortfolioRepository,
    val mediaVault: MediaVaultManager
) : ViewModel() {

    private val ownerId = "local_learner"

    val profileState: StateFlow<UiState<LearnerProfile?>> = repository.observeProfile()
        .map<LearnerProfile?, UiState<LearnerProfile?>> { UiState.Success(it) }
        .catch { emit(UiState.Error(it.message ?: "Failed to load profile")) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), UiState.Loading)

    val foldersState: StateFlow<UiState<List<PortfolioProject>>> = repository.observeProjects()
        .map<List<PortfolioProject>, UiState<List<PortfolioProject>>> { UiState.Success(it) }
        .catch { emit(UiState.Error(it.message ?: "Failed to load folders")) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), UiState.Loading)

    private val _busyMessage = MutableStateFlow<String?>(null)
    val busyMessage: StateFlow<String?> = _busyMessage.asStateFlow()

    private val _snackbarMessage = MutableStateFlow<String?>(null)
    val snackbarMessage: StateFlow<String?> = _snackbarMessage.asStateFlow()

    fun clearSnackbar() {
        _snackbarMessage.value = null
    }

    fun showMessage(message: String) {
        _snackbarMessage.value = message
    }

    fun observeItems(folderId: String): Flow<UiState<List<PortfolioItem>>> =
        repository.observeItems(folderId)
            .map<List<PortfolioItem>, UiState<List<PortfolioItem>>> { UiState.Success(it) }
            .catch { emit(UiState.Error(it.message ?: "Failed to load files")) }

    fun enterPortfolio(name: String) {
        val cleanName = name.trim()
        if (cleanName.isEmpty()) return
        viewModelScope.launch {
            val profile = LearnerProfile(
                id = ownerId,
                userId = ownerId,
                displayName = cleanName,
                minorAccount = true,
                consentGiven = true,
                consentMethod = ConsentMethod.IN_APP_GUARDIAN.code,
                consentWithdrawn = false
            )
            repository.saveProfile(profile, isNew = true)
                .onFailure { err ->
                    _snackbarMessage.value = err.localizedMessage ?: "Could not save your name"
                }
        }
    }

    fun createFolder(
        title: String,
        subject: String,
        description: String,
        fileUris: List<Uri>,
        onCreated: () -> Unit
    ) {
        val cleanTitle = title.trim()
        if (cleanTitle.isEmpty()) return
        viewModelScope.launch {
            _busyMessage.value = if (fileUris.isEmpty()) "Saving folder…" else "Saving folder and files…"
            val project = PortfolioProject(
                userId = ownerId,
                title = cleanTitle,
                learningAreaName = subject.trim(),
                description = description.trim()
            )
            val created = repository.createProject(project)
            created.onSuccess { folderId ->
                var failCount = 0
                fileUris.forEachIndexed { index, uri ->
                    if (fileUris.size > 1) {
                        _busyMessage.value = "Saving file ${index + 1} of ${fileUris.size}…"
                    }
                    val itemId = mediaVault.newId("file")
                    val processed = mediaVault.importAnyFile(uri, ownerId, folderId, itemId)
                    processed.onSuccess { media ->
                        val item = PortfolioItem(
                            id = itemId,
                            userId = ownerId,
                            projectId = folderId,
                            kind = media.kind.code,
                            title = media.fileName,
                            caption = "",
                            mimeType = media.mimeType,
                            fileName = media.fileName,
                            localUri = media.localUri,
                            thumbBase64 = media.thumbBase64,
                            sizeBytes = media.sizeBytes,
                            durationSeconds = media.durationSeconds,
                            syncStatus = SyncStatus.LOCAL_ONLY.code,
                            exifStripped = media.exifStripped
                        )
                        repository.addItem(folderId, itemId, item)
                            .onFailure { failCount++ }
                    }.onFailure {
                        failCount++
                    }
                }
                _busyMessage.value = null
                if (failCount > 0) {
                    _snackbarMessage.value = "Folder saved ($failCount file(s) could not be copied)"
                } else {
                    _snackbarMessage.value = "Folder saved"
                }
                onCreated()
            }.onFailure { err ->
                _busyMessage.value = null
                _snackbarMessage.value = err.localizedMessage ?: "Could not save folder"
            }
        }
    }

    fun addFilesToFolder(folderId: String, fileUris: List<Uri>) {
        if (fileUris.isEmpty()) return
        viewModelScope.launch {
            var addedCount = 0
            var failCount = 0
            fileUris.forEachIndexed { index, uri ->
                _busyMessage.value = if (fileUris.size > 1) {
                    "Adding file ${index + 1} of ${fileUris.size}…"
                } else {
                    "Adding file…"
                }
                val itemId = mediaVault.newId("file")
                val processed = mediaVault.importAnyFile(uri, ownerId, folderId, itemId)
                processed.onSuccess { media ->
                    val item = PortfolioItem(
                        id = itemId,
                        userId = ownerId,
                        projectId = folderId,
                        kind = media.kind.code,
                        title = media.fileName,
                        caption = "",
                        mimeType = media.mimeType,
                        fileName = media.fileName,
                        localUri = media.localUri,
                        thumbBase64 = media.thumbBase64,
                        sizeBytes = media.sizeBytes,
                        durationSeconds = media.durationSeconds,
                        syncStatus = SyncStatus.LOCAL_ONLY.code,
                        exifStripped = media.exifStripped
                    )
                    repository.addItem(folderId, itemId, item)
                        .onSuccess { addedCount++ }
                        .onFailure { failCount++ }
                }.onFailure {
                    failCount++
                }
            }
            _busyMessage.value = null
            _snackbarMessage.value = when {
                failCount > 0 && addedCount > 0 -> "Added $addedCount file(s); $failCount failed"
                failCount > 0 -> "Could not add selected file(s)"
                addedCount == 1 -> "1 file added"
                else -> "$addedCount files added"
            }
        }
    }

    fun deleteFile(folderId: String, item: PortfolioItem) {
        viewModelScope.launch {
            mediaVault.deleteLocalUri(item.localUri)
            repository.deleteItem(folderId, item.id)
                .onSuccess { _snackbarMessage.value = "File removed" }
                .onFailure { err ->
                    _snackbarMessage.value = err.localizedMessage ?: "Could not remove file"
                }
        }
    }

    fun deleteFolder(folderId: String, onDone: () -> Unit) {
        viewModelScope.launch {
            mediaVault.deleteFolderMedia(ownerId, folderId)
            repository.deleteProjectPermanently(folderId)
                .onSuccess {
                    _snackbarMessage.value = "Folder deleted"
                    onDone()
                }
                .onFailure { err ->
                    _snackbarMessage.value = err.localizedMessage ?: "Could not delete folder"
                }
        }
    }

    private companion object {
        const val STOP_TIMEOUT_MILLIS = 5000L
    }
}
