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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.data.MediaVaultManager
import com.example.data.PortfolioRepository
import com.example.ui.PortfolioViewModel
import com.example.ui.UiState
import com.example.ui.screens.CreateFolderScreen
import com.example.ui.screens.EnterScreen
import com.example.ui.screens.FolderDetailScreen
import com.example.ui.screens.MyPortfolioScreen
import com.example.ui.theme.TunzaMradiTheme

private sealed interface AppScreen {
    data object Portfolio : AppScreen
    data object CreateFolder : AppScreen
    data class FolderDetail(val folderId: String) : AppScreen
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
    val viewModel: PortfolioViewModel = viewModel(
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY]) {
                    "APPLICATION_KEY missing from CreationExtras"
                }
                PortfolioViewModel(
                    repository = PortfolioRepository(app),
                    mediaVault = MediaVaultManager(app)
                )
            }
        }
    )

    val profileState by viewModel.profileState.collectAsStateWithLifecycle()
    val foldersState by viewModel.foldersState.collectAsStateWithLifecycle()
    val busyMessage by viewModel.busyMessage.collectAsStateWithLifecycle()
    val snackbarMessage by viewModel.snackbarMessage.collectAsStateWithLifecycle()

    val snackbarHostState = remember { SnackbarHostState() }
    LaunchedEffect(snackbarMessage) {
        val msg = snackbarMessage
        if (msg != null) {
            snackbarHostState.showSnackbar(msg)
            viewModel.clearSnackbar()
        }
    }

    var currentScreen by remember { mutableStateOf<AppScreen>(AppScreen.Portfolio) }

    TunzaMradiTheme {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background)
        ) {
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
                    val profile = pState.data
                    val needsEnter = profile == null ||
                        !profile.consentGiven ||
                        profile.displayName.isBlank()

                    if (needsEnter) {
                        EnterScreen(
                            onEnter = { name ->
                                viewModel.enterPortfolio(name)
                            }
                        )
                    } else {
                        val folders = (foldersState as? UiState.Success)?.data.orEmpty()

                        when (val screen = currentScreen) {
                            is AppScreen.Portfolio -> {
                                MyPortfolioScreen(
                                    learnerName = profile.displayName,
                                    folders = folders,
                                    onOpenFolder = { id ->
                                        currentScreen = AppScreen.FolderDetail(id)
                                    },
                                    onCreateFolder = {
                                        currentScreen = AppScreen.CreateFolder
                                    }
                                )
                            }

                            is AppScreen.CreateFolder -> {
                                CreateFolderScreen(
                                    mediaVault = viewModel.mediaVault,
                                    busyMessage = busyMessage,
                                    onBack = { currentScreen = AppScreen.Portfolio },
                                    onSaveFolder = { title, subject, description, files ->
                                        viewModel.createFolder(
                                            title = title,
                                            subject = subject,
                                            description = description,
                                            fileUris = files,
                                            onCreated = {
                                                currentScreen = AppScreen.Portfolio
                                            }
                                        )
                                    }
                                )
                            }

                            is AppScreen.FolderDetail -> {
                                val folder = folders.firstOrNull { it.id == screen.folderId }
                                val filesState by remember(screen.folderId) {
                                    viewModel.observeItems(screen.folderId)
                                }.collectAsStateWithLifecycle(initialValue = UiState.Loading)

                                if (folder != null) {
                                    FolderDetailScreen(
                                        folder = folder,
                                        files = (filesState as? UiState.Success)?.data.orEmpty(),
                                        mediaVault = viewModel.mediaVault,
                                        busyMessage = busyMessage,
                                        onBack = { currentScreen = AppScreen.Portfolio },
                                        onAddFiles = { uris ->
                                            viewModel.addFilesToFolder(folder.id, uris)
                                        },
                                        onDeleteFile = { item ->
                                            viewModel.deleteFile(folder.id, item)
                                        },
                                        onDeleteFolder = {
                                            viewModel.deleteFolder(folder.id) {
                                                currentScreen = AppScreen.Portfolio
                                            }
                                        },
                                        onMessage = viewModel::showMessage
                                    )
                                } else {
                                    currentScreen = AppScreen.Portfolio
                                }
                            }
                        }
                    }
                }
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
