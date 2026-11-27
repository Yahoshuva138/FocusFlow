package com.example

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.auth.AuthScreen
import com.example.auth.authStateFlow
import com.example.data.FocusFlowRepository
import com.example.data.ThemeMode
import com.example.data.ThemePreferencesRepository
import com.example.ui.FocusFlowAuthenticatedShell
import com.example.ui.theme.FocusFlowTheme
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow

class MainActivity : ComponentActivity() {
    private val _pendingShareCode = MutableStateFlow<String?>(null)
    private val pendingShareCode = _pendingShareCode.asStateFlow()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        handleIncomingIntent(intent)

        setContent {
            val context = LocalContext.current
            val themeRepo = remember(context) { ThemePreferencesRepository(context) }
            val themeMode by themeRepo.themeModeFlow.collectAsStateWithLifecycle(initialValue = ThemeMode.SYSTEM)
            val shareCode by pendingShareCode.collectAsStateWithLifecycle()

            FocusFlowTheme(themeMode = themeMode) {
                FocusFlowRoot(
                    currentThemeMode = themeMode,
                    pendingShareCode = shareCode,
                    onPendingShareCodeConsumed = { _pendingShareCode.value = null }
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handleIncomingIntent(intent)
    }

    private fun handleIncomingIntent(intent: Intent?) {
        val data = intent?.data ?: return
        if (data.scheme == "focusflow" && data.host == "share") {
            val code = FocusFlowRepository.extractShareCode(data.toString())
            if (code.isNotBlank()) {
                _pendingShareCode.value = code
            }
        }
    }
}

@Composable
private fun FocusFlowRoot(
    currentThemeMode: ThemeMode,
    pendingShareCode: String?,
    onPendingShareCodeConsumed: () -> Unit
) {
    val auth = Firebase.auth
    val currentUser by auth.authStateFlow().collectAsStateWithLifecycle(initialValue = auth.currentUser)
    val user = currentUser

    if (user == null) {
        AuthScreen(
            pendingShareCode = pendingShareCode,
            onAuthSuccess = { /* AuthStateListener transitions automatically */ }
        )
    } else {
        key(user.uid) {
            FocusFlowAuthenticatedShell(
                currentUserId = user.uid,
                currentThemeMode = currentThemeMode,
                pendingShareCode = pendingShareCode,
                onPendingShareCodeConsumed = onPendingShareCodeConsumed
            )
        }
    }
}
