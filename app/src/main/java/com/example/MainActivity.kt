// © 2026 Craig. All rights reserved.
package com.example

import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.auth.signOutGoogle
import com.example.data.LocalSession
import com.example.data.MediaVaultManager
import com.example.data.PreferencesRepository
import com.example.data.UnifiedPortfolioRepository
import com.example.i18n.AppStrings
import com.example.i18n.stringsFor
import com.example.model.AppLanguage
import com.example.model.StudentProfile
import com.example.ui.PortfolioViewModel
import com.example.ui.UiState
import com.example.ui.screens.BusyOverlay
import com.example.ui.screens.CreateFolderScreen
import com.example.ui.screens.FolderDetailScreen
import com.example.ui.screens.MenuScreen
import com.example.ui.screens.MyPortfolioScreen
import com.example.ui.screens.RecentlyDeletedScreen
import com.example.ui.screens.StartScreen
import com.example.ui.theme.TunzaMradiTheme
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import kotlinx.coroutines.launch
import java.util.UUID

private sealed interface AppScreen {
    data object Portfolio : AppScreen
    data object CreateFolder : AppScreen
    data class FolderDetail(val folderId: String) : AppScreen
    data object Menu : AppScreen
    data object RecentlyDeleted : AppScreen
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.BLACK),
            navigationBarStyle = SystemBarStyle.dark(Color.BLACK)
        )
        setContent {
            TunzaMradiApp()
        }
    }
}

@Composable
fun TunzaMradiApp() {
    val context = LocalContext.current
    val appContext = remember(context) { context.applicationContext }
    val scope = rememberCoroutineScope()

    val prefs = remember(appContext) { PreferencesRepository(appContext) }
    val mediaVault = remember(appContext) { MediaVaultManager(appContext) }
    val repository = remember(appContext) { UnifiedPortfolioRepository(appContext, mediaVault) }
    val credentialManager = remember(context) { CredentialManager.create(context) }

    val language by prefs.languageFlow.collectAsStateWithLifecycle(initialValue = AppLanguage.EN)
    val localSession by prefs.localSessionFlow.collectAsStateWithLifecycle(initialValue = null)
    val strings = remember(language) { stringsFor(language) }

    val auth = remember { Firebase.auth }
    var firebaseUser by remember { mutableStateOf(auth.currentUser) }

    DisposableEffect(auth) {
        val listener = FirebaseAuth.AuthStateListener { firebaseAuth ->
            firebaseUser = firebaseAuth.currentUser
        }
        auth.addAuthStateListener(listener)
        onDispose { auth.removeAuthStateListener(listener) }
    }

    val snackbarHostState = remember { SnackbarHostState() }
    var globalBusyMessage by remember { mutableStateOf<String?>(null) }

    val showToast: (String) -> Unit = { msg ->
        scope.launch {
            snackbarHostState.showSnackbar(msg)
        }
    }

    val activeGoogleUser = firebaseUser
    val activeLocalSession = localSession

    TunzaMradiTheme {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background)
        ) {
            when {
                activeGoogleUser != null && globalBusyMessage == null -> {
                    val accountKey = "google_${activeGoogleUser.uid}"
                    key(accountKey) {
                        SignedInPortfolioShell(
                            accountKey = accountKey,
                            userId = activeGoogleUser.uid,
                            isGoogle = true,
                            fallbackName = activeGoogleUser.displayName.orEmpty(),
                            fallbackEmail = activeGoogleUser.email.orEmpty(),
                            language = language,
                            strings = strings,
                            repository = repository,
                            prefs = prefs,
                            mediaVault = mediaVault,
                            snackbarHostState = snackbarHostState,
                            onLanguageChange = { newLang ->
                                scope.launch {
                                    prefs.setLanguage(newLang)
                                    repository.updateLanguage(activeGoogleUser.uid, true, newLang)
                                }
                            },
                            onLinkGoogleSuccess = { _, _, _ -> },
                            onSwitchAccount = {
                                globalBusyMessage = strings.switchAccount
                                signOutGoogle(credentialManager, scope) {
                                    scope.launch {
                                        prefs.setLocalSession(null)
                                        globalBusyMessage = null
                                    }
                                }
                            },
                            onError = showToast
                        )
                    }
                }

                activeLocalSession != null && globalBusyMessage == null -> {
                    val accountKey = "local_${activeLocalSession.userId}"
                    key(accountKey) {
                        SignedInPortfolioShell(
                            accountKey = accountKey,
                            userId = activeLocalSession.userId,
                            isGoogle = false,
                            fallbackName = activeLocalSession.displayName,
                            fallbackEmail = "",
                            language = language,
                            strings = strings,
                            repository = repository,
                            prefs = prefs,
                            mediaVault = mediaVault,
                            snackbarHostState = snackbarHostState,
                            onLanguageChange = { newLang ->
                                scope.launch {
                                    prefs.setLanguage(newLang)
                                    repository.updateLanguage(activeLocalSession.userId, false, newLang)
                                }
                            },
                            onLinkGoogleSuccess = { _, displayName, email ->
                                scope.launch {
                                    globalBusyMessage = strings.linkingGoogle
                                    repository.migrateLocalToGoogle(
                                        localUserId = activeLocalSession.userId,
                                        googleName = displayName,
                                        googleEmail = email,
                                        language = language
                                    ).onSuccess {
                                        prefs.setLocalSession(null)
                                        globalBusyMessage = null
                                        showToast(strings.linkedGoogleToast)
                                    }.onFailure { err ->
                                        globalBusyMessage = null
                                        showToast(err.localizedMessage ?: "Could not link Google account")
                                    }
                                }
                            },
                            onSwitchAccount = {
                                scope.launch {
                                    prefs.setLocalSession(null)
                                }
                            },
                            onError = showToast
                        )
                    }
                }

                globalBusyMessage == null -> {
                    StartScreen(
                        language = language,
                        strings = strings,
                        onLanguageChange = { newLang ->
                            scope.launch { prefs.setLanguage(newLang) }
                        },
                        onGoogleSignedIn = { _, displayName, email ->
                            scope.launch {
                                globalBusyMessage = strings.signingIn
                                repository.ensureGoogleProfile(
                                    displayName = displayName,
                                    email = email,
                                    language = language
                                ).onSuccess {
                                    prefs.setLocalSession(null)
                                    globalBusyMessage = null
                                }.onFailure { err ->
                                    globalBusyMessage = null
                                    showToast(err.localizedMessage ?: "Sign in failed")
                                }
                            }
                        },
                        onEnterWithNameOnly = { name ->
                            scope.launch {
                                val localId = "local_${UUID.randomUUID().toString().replace("-", "").take(12)}"
                                repository.saveLocalStudent(localId, name, language)
                                    .onSuccess {
                                        prefs.setLocalSession(LocalSession(localId, name))
                                    }
                                    .onFailure { err ->
                                        showToast(err.localizedMessage ?: "Could not enter portfolio")
                                    }
                            }
                        },
                        onError = showToast
                    )
                }
            }

            globalBusyMessage?.let { msg ->
                BusyOverlay(message = msg)
            }

            SnackbarHost(
                hostState = snackbarHostState,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .navigationBarsPadding()
                    .padding(bottom = 84.dp, start = 16.dp, end = 16.dp)
            ) { data ->
                Snackbar(
                    snackbarData = data,
                    containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                    contentColor = MaterialTheme.colorScheme.onBackground
                )
            }
        }
    }
}

@Composable
private fun SignedInPortfolioShell(
    accountKey: String,
    userId: String,
    isGoogle: Boolean,
    fallbackName: String,
    fallbackEmail: String,
    language: AppLanguage,
    strings: AppStrings,
    repository: UnifiedPortfolioRepository,
    prefs: PreferencesRepository,
    mediaVault: MediaVaultManager,
    snackbarHostState: SnackbarHostState,
    onLanguageChange: (AppLanguage) -> Unit,
    onLinkGoogleSuccess: (uid: String, displayName: String, email: String) -> Unit,
    onSwitchAccount: () -> Unit,
    onError: (String) -> Unit
) {
    val viewModel: PortfolioViewModel = viewModel(
        key = accountKey,
        factory = viewModelFactory {
            initializer {
                PortfolioViewModel(
                    userId = userId,
                    isGoogle = isGoogle,
                    repository = repository,
                    prefs = prefs,
                    mediaVault = mediaVault
                )
            }
        }
    )

    val profileState by viewModel.profileState.collectAsStateWithLifecycle()
    val allFoldersState by viewModel.foldersState.collectAsStateWithLifecycle()
    val activeFolders by viewModel.activeFolders.collectAsStateWithLifecycle()
    val filteredFolders by viewModel.filteredFolders.collectAsStateWithLifecycle()
    val trashedFolders by viewModel.trashedFolders.collectAsStateWithLifecycle()
    val usedSubjects by viewModel.usedSubjects.collectAsStateWithLifecycle()
    val searchQuery by viewModel.searchQuery.collectAsStateWithLifecycle()
    val selectedSubject by viewModel.selectedSubject.collectAsStateWithLifecycle()
    val busyMessage by viewModel.busyMessage.collectAsStateWithLifecycle()
    val snackbarMessage by viewModel.snackbarMessage.collectAsStateWithLifecycle()

    LaunchedEffect(snackbarMessage) {
        val msg = snackbarMessage
        if (msg != null) {
            snackbarHostState.showSnackbar(msg)
            viewModel.clearSnackbar()
        }
    }

    var currentScreen by remember(accountKey) { mutableStateOf<AppScreen>(AppScreen.Portfolio) }

    when (val pState = profileState) {
        is UiState.Loading -> {
            Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.Center
            ) {
                CircularProgressIndicator(color = MaterialTheme.colorScheme.onBackground)
            }
        }

        is UiState.Error -> {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(24.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = pState.message,
                    color = MaterialTheme.colorScheme.error,
                    style = MaterialTheme.typography.bodyLarge
                )
            }
        }

        is UiState.Success -> {
            val profile = pState.data ?: StudentProfile(
                userId = userId,
                displayName = fallbackName.ifBlank { "Student" },
                email = fallbackEmail,
                isGoogleLinked = isGoogle,
                consentGiven = true,
                language = language.code
            )

            // Wait for initial folder snapshot before showing empty states on brand-new launch
            if (allFoldersState is UiState.Loading && currentScreen is AppScreen.Portfolio) {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center
                ) {
                    CircularProgressIndicator(color = MaterialTheme.colorScheme.onBackground)
                }
                return
            }

            when (val screen = currentScreen) {
                is AppScreen.Portfolio -> {
                    MyPortfolioScreen(
                        strings = strings,
                        learnerName = profile.displayName,
                        isGoogleLinked = profile.isGoogleLinked,
                        folders = filteredFolders,
                        totalActiveCount = activeFolders.size,
                        usedSubjects = usedSubjects,
                        searchQuery = searchQuery,
                        selectedSubject = selectedSubject,
                        onSearchChange = viewModel::updateSearchQuery,
                        onSelectSubject = viewModel::selectSubject,
                        onOpenMenu = { currentScreen = AppScreen.Menu },
                        onOpenFolder = { id -> currentScreen = AppScreen.FolderDetail(id) },
                        onCreateFolder = { currentScreen = AppScreen.CreateFolder }
                    )
                }

                is AppScreen.CreateFolder -> {
                    CreateFolderScreen(
                        strings = strings,
                        mediaVault = viewModel.mediaVault,
                        busyMessage = busyMessage,
                        onBack = { currentScreen = AppScreen.Portfolio },
                        onSaveFolder = { title, subject, description, files ->
                            viewModel.createFolder(
                                title = title,
                                subject = subject,
                                description = description,
                                fileUris = files,
                                busyLabel = strings.savingFolderBusy,
                                savedToast = strings.folderSavedToast,
                                onCreated = { currentScreen = AppScreen.Portfolio }
                            )
                        }
                    )
                }

                is AppScreen.FolderDetail -> {
                    val folder = activeFolders.firstOrNull { it.id == screen.folderId }
                    val filesState by remember(accountKey, screen.folderId) {
                        viewModel.observeFiles(screen.folderId)
                    }.collectAsStateWithLifecycle(initialValue = UiState.Loading)

                    if (folder != null) {
                        FolderDetailScreen(
                            folder = folder,
                            files = (filesState as? UiState.Success)?.data.orEmpty(),
                            strings = strings,
                            mediaVault = viewModel.mediaVault,
                            busyMessage = busyMessage,
                            onBack = { currentScreen = AppScreen.Portfolio },
                            onEditFolder = { title, subject, description ->
                                viewModel.editFolder(
                                    folderId = folder.id,
                                    title = title,
                                    subject = subject,
                                    description = description,
                                    updatedToast = strings.folderUpdatedToast,
                                    onDone = {}
                                )
                            },
                            onAddFiles = { uris ->
                                viewModel.addFilesToFolder(
                                    folderId = folder.id,
                                    uris = uris,
                                    busyLabel = strings.addingFilesBusy,
                                    resultToastBuilder = strings::filesAddedToast
                                )
                            },
                            onRemoveFile = { file ->
                                viewModel.removeFile(
                                    folderId = folder.id,
                                    file = file,
                                    removedToast = strings.fileRemovedToast
                                )
                            },
                            onMoveToTrash = {
                                viewModel.moveFolderToTrash(
                                    folderId = folder.id,
                                    toast = strings.movedToTrashToast,
                                    onDone = { currentScreen = AppScreen.Portfolio }
                                )
                            },
                            onMessage = viewModel::showMessage
                        )
                    } else {
                        LaunchedEffect(screen.folderId) {
                            currentScreen = AppScreen.Portfolio
                        }
                    }
                }

                is AppScreen.Menu -> {
                    MenuScreen(
                        profile = profile,
                        language = language,
                        strings = strings,
                        trashedCount = trashedFolders.size,
                        onBack = { currentScreen = AppScreen.Portfolio },
                        onLanguageChange = onLanguageChange,
                        onSaveName = { newName ->
                            viewModel.updateDisplayName(newName, strings.nameUpdatedToast)
                        },
                        onOpenRecentlyDeleted = { currentScreen = AppScreen.RecentlyDeleted },
                        onLinkGoogleSuccess = onLinkGoogleSuccess,
                        onSwitchAccount = onSwitchAccount,
                        onError = onError
                    )
                }

                is AppScreen.RecentlyDeleted -> {
                    RecentlyDeletedScreen(
                        trashedFolders = trashedFolders,
                        strings = strings,
                        onBack = { currentScreen = AppScreen.Menu },
                        onRestore = { folderId ->
                            viewModel.restoreFolder(folderId, strings.folderRestoredToast)
                        },
                        onDeleteForever = { folderId ->
                            viewModel.deleteFolderForever(folderId, strings.folderDeletedForeverToast)
                        }
                    )
                }
            }
        }
    }
}
