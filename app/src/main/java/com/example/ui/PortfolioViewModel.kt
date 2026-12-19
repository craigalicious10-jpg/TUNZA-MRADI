// © 2026 Craig. All rights reserved.
package com.example.ui

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.MediaVaultManager
import com.example.data.PreferencesRepository
import com.example.data.UnifiedPortfolioRepository
import com.example.model.AppLanguage
import com.example.model.FolderFile
import com.example.model.ProjectFolder
import com.example.model.StudentProfile
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

class PortfolioViewModel(
    val userId: String,
    val isGoogle: Boolean,
    private val repository: UnifiedPortfolioRepository,
    private val prefs: PreferencesRepository,
    val mediaVault: MediaVaultManager
) : ViewModel() {

    val profileState: StateFlow<UiState<StudentProfile?>> =
        repository.observeProfile(userId, isGoogle)
            .map<StudentProfile?, UiState<StudentProfile?>> { UiState.Success(it) }
            .catch { error ->
                val fsError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (fsError == null && error is CancellationException) throw error
                emit(UiState.Error((fsError ?: error).message ?: "Failed to load profile"))
            }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), UiState.Loading)

    private val allFoldersState: StateFlow<UiState<List<ProjectFolder>>> =
        repository.observeFolders(userId, isGoogle)
            .map<List<ProjectFolder>, UiState<List<ProjectFolder>>> { UiState.Success(it) }
            .catch { error ->
                val fsError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (fsError == null && error is CancellationException) throw error
                emit(UiState.Error((fsError ?: error).message ?: "Failed to load folders"))
            }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), UiState.Loading)

    val foldersState: StateFlow<UiState<List<ProjectFolder>>> = allFoldersState

    val activeFolders: StateFlow<List<ProjectFolder>> = allFoldersState
        .map { state -> (state as? UiState.Success)?.data.orEmpty().filter { !it.trashed } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), emptyList())

    val trashedFolders: StateFlow<List<ProjectFolder>> = allFoldersState
        .map { state ->
            (state as? UiState.Success)?.data.orEmpty()
                .filter { it.trashed }
                .sortedByDescending { it.trashedAtMillis ?: it.updatedAtMillis }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), emptyList())

    // Only subjects the student has already used (sorted alphabetically, case-insensitive distinct)
    val usedSubjects: StateFlow<List<String>> = activeFolders
        .map { list ->
            val seen = linkedSetOf<String>()
            list.forEach { folder ->
                val trimmed = folder.subject.trim()
                if (trimmed.isNotEmpty() && seen.none { it.equals(trimmed, ignoreCase = true) }) {
                    seen.add(trimmed)
                }
            }
            seen.sortedBy { it.lowercase() }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), emptyList())

    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    private val _selectedSubject = MutableStateFlow<String?>(null)
    val selectedSubject: StateFlow<String?> = _selectedSubject.asStateFlow()

    val filteredFolders: StateFlow<List<ProjectFolder>> = combine(
        activeFolders,
        _searchQuery,
        _selectedSubject
    ) { folders, query, subject ->
        folders.filter { folder ->
            val matchesSearch = query.isBlank() ||
                folder.title.contains(query.trim(), ignoreCase = true)
            val matchesSubject = subject == null ||
                folder.subject.trim().equals(subject, ignoreCase = true)
            matchesSearch && matchesSubject
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), emptyList())

    private val _busyMessage = MutableStateFlow<String?>(null)
    val busyMessage: StateFlow<String?> = _busyMessage.asStateFlow()

    private val _snackbarMessage = MutableStateFlow<String?>(null)
    val snackbarMessage: StateFlow<String?> = _snackbarMessage.asStateFlow()

    private var purgedOnce = false

    init {
        viewModelScope.launch {
            allFoldersState.collect { state ->
                if (!purgedOnce && state is UiState.Success) {
                    purgedOnce = true
                    repository.purgeExpiredTrash(userId, isGoogle, state.data)
                }
            }
        }
    }

    fun updateSearchQuery(query: String) {
        _searchQuery.value = query
    }

    fun selectSubject(subject: String?) {
        _selectedSubject.value = subject
    }

    fun clearSnackbar() {
        _snackbarMessage.value = null
    }

    fun showMessage(message: String) {
        _snackbarMessage.value = message
    }

    fun setLanguage(language: AppLanguage) {
        viewModelScope.launch {
            prefs.setLanguage(language)
            repository.updateLanguage(userId, isGoogle, language)
        }
    }

    fun updateDisplayName(newName: String, successToast: String, onDone: () -> Unit = {}) {
        viewModelScope.launch {
            repository.updateDisplayName(userId, isGoogle, newName)
                .onSuccess {
                    if (!isGoogle) {
                        prefs.setLocalSession(com.example.data.LocalSession(userId, newName.trim()))
                    }
                    _snackbarMessage.value = successToast
                    onDone()
                }
                .onFailure { err ->
                    _snackbarMessage.value = err.localizedMessage ?: "Could not update name"
                }
        }
    }

    fun observeFiles(folderId: String): Flow<UiState<List<FolderFile>>> =
        repository.observeFiles(userId, isGoogle, folderId)
            .map<List<FolderFile>, UiState<List<FolderFile>>> { UiState.Success(it) }
            .catch { error ->
                val fsError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (fsError == null && error is CancellationException) throw error
                emit(UiState.Error((fsError ?: error).message ?: "Failed to load files"))
            }

    fun createFolder(
        title: String,
        subject: String,
        description: String,
        fileUris: List<Uri>,
        busyLabel: String,
        savedToast: String,
        onCreated: () -> Unit
    ) {
        viewModelScope.launch {
            _busyMessage.value = busyLabel
            repository.createFolder(userId, isGoogle, title, subject, description)
                .onSuccess { folderId ->
                    fileUris.forEachIndexed { index, uri ->
                        if (fileUris.size > 1) {
                            _busyMessage.value = "$busyLabel (${index + 1}/${fileUris.size})"
                        }
                        val itemId = mediaVault.newId("file")
                        mediaVault.importAnyFile(uri, userId, folderId, itemId)
                            .onSuccess { media ->
                                val fileRecord = FolderFile(
                                    id = itemId,
                                    userId = userId,
                                    projectId = folderId,
                                    kind = media.kind.code,
                                    fileName = media.fileName,
                                    mimeType = media.mimeType,
                                    localUri = media.localUri,
                                    thumbBase64 = media.thumbBase64,
                                    sizeBytes = media.sizeBytes,
                                    durationSeconds = media.durationSeconds
                                )
                                repository.addFile(userId, isGoogle, folderId, fileRecord)
                            }
                    }
                    _busyMessage.value = null
                    _snackbarMessage.value = savedToast
                    onCreated()
                }
                .onFailure { err ->
                    _busyMessage.value = null
                    _snackbarMessage.value = err.localizedMessage ?: "Could not save folder"
                }
        }
    }

    fun editFolder(
        folderId: String,
        title: String,
        subject: String,
        description: String,
        updatedToast: String,
        onDone: () -> Unit
    ) {
        viewModelScope.launch {
            repository.updateFolderMeta(userId, isGoogle, folderId, title, subject, description)
                .onSuccess {
                    // If the active subject filter no longer exists after editing, reset to All
                    val currentFilter = _selectedSubject.value
                    if (currentFilter != null &&
                        activeFolders.value.none { it.subject.trim().equals(currentFilter, ignoreCase = true) }
                    ) {
                        _selectedSubject.value = null
                    }
                    _snackbarMessage.value = updatedToast
                    onDone()
                }
                .onFailure { err ->
                    _snackbarMessage.value = err.localizedMessage ?: "Could not update folder"
                }
        }
    }

    fun addFilesToFolder(
        folderId: String,
        uris: List<Uri>,
        busyLabel: String,
        resultToastBuilder: (added: Int, failed: Int) -> String
    ) {
        if (uris.isEmpty()) return
        viewModelScope.launch {
            var added = 0
            var failed = 0
            uris.forEachIndexed { index, uri ->
                _busyMessage.value = if (uris.size > 1) "$busyLabel (${index + 1}/${uris.size})" else busyLabel
                val itemId = mediaVault.newId("file")
                mediaVault.importAnyFile(uri, userId, folderId, itemId)
                    .onSuccess { media ->
                        val fileRecord = FolderFile(
                            id = itemId,
                            userId = userId,
                            projectId = folderId,
                            kind = media.kind.code,
                            fileName = media.fileName,
                            mimeType = media.mimeType,
                            localUri = media.localUri,
                            thumbBase64 = media.thumbBase64,
                            sizeBytes = media.sizeBytes,
                            durationSeconds = media.durationSeconds
                        )
                        repository.addFile(userId, isGoogle, folderId, fileRecord)
                            .onSuccess { added++ }
                            .onFailure { failed++ }
                    }
                    .onFailure { failed++ }
            }
            _busyMessage.value = null
            _snackbarMessage.value = resultToastBuilder(added, failed)
        }
    }

    fun removeFile(folderId: String, file: FolderFile, removedToast: String) {
        viewModelScope.launch {
            repository.removeFile(userId, isGoogle, folderId, file)
                .onSuccess { _snackbarMessage.value = removedToast }
                .onFailure { err ->
                    _snackbarMessage.value = err.localizedMessage ?: "Could not remove file"
                }
        }
    }

    fun moveFolderToTrash(folderId: String, toast: String, onDone: () -> Unit) {
        viewModelScope.launch {
            repository.setFolderTrashed(userId, isGoogle, folderId, true)
                .onSuccess {
                    _snackbarMessage.value = toast
                    onDone()
                }
                .onFailure { err ->
                    _snackbarMessage.value = err.localizedMessage ?: "Could not delete folder"
                }
        }
    }

    fun restoreFolder(folderId: String, toast: String) {
        viewModelScope.launch {
            repository.setFolderTrashed(userId, isGoogle, folderId, false)
                .onSuccess { _snackbarMessage.value = toast }
                .onFailure { err ->
                    _snackbarMessage.value = err.localizedMessage ?: "Could not restore folder"
                }
        }
    }

    fun deleteFolderForever(folderId: String, toast: String) {
        viewModelScope.launch {
            repository.deleteFolderForever(userId, isGoogle, folderId)
                .onSuccess { _snackbarMessage.value = toast }
                .onFailure { err ->
                    _snackbarMessage.value = err.localizedMessage ?: "Could not delete folder"
                }
        }
    }

    fun migrateLocalToGoogle(
        localUserId: String,
        googleName: String,
        googleEmail: String,
        language: AppLanguage,
        busyLabel: String,
        successToast: String,
        onComplete: () -> Unit
    ) {
        viewModelScope.launch {
            _busyMessage.value = busyLabel
            repository.migrateLocalToGoogle(localUserId, googleName, googleEmail, language)
                .onSuccess {
                    prefs.setLocalSession(null)
                    _busyMessage.value = null
                    _snackbarMessage.value = successToast
                    onComplete()
                }
                .onFailure { err ->
                    _busyMessage.value = null
                    _snackbarMessage.value = err.localizedMessage ?: "Could not link Google account"
                }
        }
    }

    private companion object {
        const val STOP_TIMEOUT_MILLIS = 5000L
    }
}
