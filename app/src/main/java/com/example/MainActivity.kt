package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.core.configureAppCheck
import com.example.data.auth.authStateFlow
import com.example.ui.auth.SignInScreen
import com.example.ui.session.AuthenticatedShell
import com.example.ui.theme.SafePlateTheme
import com.google.firebase.Firebase
import com.google.firebase.auth.auth

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // Configure Firebase App Check with launch intent before any UI, ViewModels, or Firebase calls.
        configureAppCheck(this, intent)

        enableEdgeToEdge()
        setContent {
            SafePlateTheme {
                SafePlateApp()
            }
        }
    }
}

@Composable
private fun SafePlateApp() {
    val auth = Firebase.auth
    val currentUser by auth.authStateFlow().collectAsStateWithLifecycle(initialValue = auth.currentUser)
    val user = currentUser

    if (user == null) {
        SignInScreen(onAuthSuccess = {})
    } else {
        // Key by UID so sign-out or account switch cleanly disposes all authenticated state & listeners.
        key(user.uid) {
            AuthenticatedShell(user = user)
        }
    }
}
