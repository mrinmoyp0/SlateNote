package com.slatenote.app

import android.content.Intent
import android.os.Bundle
import android.view.InputDevice
import android.view.KeyEvent
import android.view.MotionEvent
import android.view.Window
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.isSystemInDarkTheme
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
import com.slatenote.app.ui.editor.AppUpdateAvailableDialog
import com.slatenote.app.ui.editor.EditorScreen
import com.slatenote.app.ui.editor.TextDocumentScreen
import com.slatenote.app.ui.library.LibraryScreen
import com.slatenote.app.ui.theme.SlateNoteTheme
import com.slatenote.app.ui.theme.VeloStudioBackdropCanvas
import com.slatenote.app.ui.theme.VeloThemes

class MainActivity : ComponentActivity() {

    private val viewModel: SlateNoteViewModel by viewModels()

    /**
     * Registered by the active canvas so Window-level stylus button KeyEvents and
     * GenericMotionEvents can be intercepted before Android triggers system menus.
     */
    var activeStylusKeyInterceptor: ((KeyEvent) -> Boolean)? = null
    var activeStylusMotionInterceptor: ((MotionEvent) -> Boolean)? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        installWindowStylusInterceptor()
        handleIncomingPdfIntent(intent)

        setContent {
            val uiState by viewModel.uiState.collectAsStateWithLifecycle()
            val preset = VeloThemes.resolveWithContext(
                context = this,
                id = uiState.config.studioThemeId,
                isSystemDark = isSystemInDarkTheme()
            )

            LaunchedEffect(preset.isDark) {
                val barStyle = if (preset.isDark) {
                    SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
                } else {
                    SystemBarStyle.light(
                        android.graphics.Color.TRANSPARENT,
                        android.graphics.Color.TRANSPARENT
                    )
                }
                enableEdgeToEdge(statusBarStyle = barStyle, navigationBarStyle = barStyle)
            }

            SlateNoteTheme(studioThemeId = uiState.config.studioThemeId) {
                val snackbarHostState = remember { SnackbarHostState() }

                LaunchedEffect(uiState.statusMessage) {
                    val msg = uiState.statusMessage
                    if (msg != null) {
                        snackbarHostState.showSnackbar(msg)
                        viewModel.clearStatusMessage()
                    }
                }

                Box(modifier = Modifier.fillMaxSize()) {
                    VeloStudioBackdropCanvas(preset = preset, modifier = Modifier.fillMaxSize())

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

                        if (uiState.updateUiState.availableRelease != null) {
                            AppUpdateAvailableDialog(
                                uiState = uiState,
                                viewModel = viewModel
                            )
                        }
                    }
                }
            }
        }
    }

    private fun installWindowStylusInterceptor() {
        val baseCallback = window.callback ?: return
        window.callback = object : Window.Callback by baseCallback {
            override fun dispatchKeyEvent(event: KeyEvent): Boolean {
                val interceptor = activeStylusKeyInterceptor
                if (interceptor != null && interceptor(event)) {
                    return true
                }
                return baseCallback.dispatchKeyEvent(event)
            }

            override fun dispatchGenericMotionEvent(event: MotionEvent): Boolean {
                val isStylusEvent = event.isFromSource(InputDevice.SOURCE_STYLUS) ||
                    (event.pointerCount > 0 && (
                        event.getToolType(0) == MotionEvent.TOOL_TYPE_STYLUS ||
                            event.getToolType(0) == MotionEvent.TOOL_TYPE_ERASER
                        ))
                if (isStylusEvent &&
                    (event.actionMasked == MotionEvent.ACTION_BUTTON_PRESS ||
                        event.actionMasked == MotionEvent.ACTION_BUTTON_RELEASE ||
                        (event.buttonState and (MotionEvent.BUTTON_STYLUS_PRIMARY or MotionEvent.BUTTON_STYLUS_SECONDARY)) != 0)
                ) {
                    val interceptor = activeStylusMotionInterceptor
                    if (interceptor != null && interceptor(event)) {
                        return true
                    }
                }
                return baseCallback.dispatchGenericMotionEvent(event)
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
