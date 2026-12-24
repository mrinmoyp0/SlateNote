package com.slatenote.app

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.slatenote.app.model.DocumentKind
import com.slatenote.app.ui.SlateNoteViewModel
import com.slatenote.app.ui.editor.EditorScreen
import com.slatenote.app.ui.editor.TextDocumentScreen
import com.slatenote.app.ui.library.LibraryScreen
import com.slatenote.app.ui.theme.SlateNoteTheme

class MainActivity : ComponentActivity() {

    private val viewModel: SlateNoteViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        handleIncomingPdfIntent(intent)

        setContent {
            SlateNoteTheme {
                val uiState by viewModel.uiState.collectAsStateWithLifecycle()
                val snackbarHostState = remember { SnackbarHostState() }

                LaunchedEffect(uiState.statusMessage) {
                    val msg = uiState.statusMessage
                    if (msg != null) {
                        snackbarHostState.showSnackbar(msg)
                        viewModel.clearStatusMessage()
                    }
                }

                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .systemBarsPadding()
                ) {
                    if (!uiState.isInitialized) {
                        CircularProgressIndicator(modifier = Modifier.align(Alignment.Center))
                    } else if (uiState.openNotebook != null && uiState.currentPage != null) {
                        if (uiState.openNotebook?.documentKind == DocumentKind.TEXT_DOCUMENT) {
                            TextDocumentScreen(uiState = uiState, viewModel = viewModel)
                        } else {
                            EditorScreen(uiState = uiState, viewModel = viewModel)
                        }
                    } else {
                        LibraryScreen(uiState = uiState, viewModel = viewModel)
                    }

                    SnackbarHost(
                        hostState = snackbarHostState,
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .padding(16.dp)
                    )
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handleIncomingPdfIntent(intent)
    }

    private fun handleIncomingPdfIntent(intent: Intent?) {
        if (intent?.action == Intent.ACTION_VIEW) {
            val uri = intent.data ?: return
            viewModel.importPdfFromUri(this, uri)
        }
    }
}
