package com.example

import android.content.Intent
import android.os.Bundle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.credentials.CredentialManager
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.ai.configureAppCheck
import com.example.auth.attemptAutoSignIn
import com.example.auth.signOutSafely
import com.example.data.FirestoreRepository
import com.example.data.PreferencesManager
import com.example.notifications.AlderNotificationHelper
import com.example.security.AppLockManager
import com.example.ui.KlaudApp
import com.example.ui.KlaudViewModel
import com.example.ui.screens.AppLockGateScreen
import com.example.ui.screens.AuthScreen
import com.example.ui.theme.KlaudTheme
import com.example.widget.AlderWidgetContract
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth

class MainActivity : FragmentActivity() {
    private val pendingWidgetAction = mutableStateOf<String?>(null)
    private lateinit var appLockManager: AppLockManager
    private val isUnlockedState = mutableStateOf(false)
    private var backgroundedAtMs: Long = 0L

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // Configure Firebase App Check with launch intent before UI, ViewModels, or Firebase calls.
        configureAppCheck(this, intent)
        AlderNotificationHelper.ensureChannel(this)

        appLockManager = AppLockManager(applicationContext)
        isUnlockedState.value = !appLockManager.state.value.isLockEnabled
        pendingWidgetAction.value = extractWidgetAction(intent)

        enableEdgeToEdge()

        val prefsManager = PreferencesManager(applicationContext)
        val firestoreRepository = FirestoreRepository(applicationContext)

        setContent {
            val preferences by prefsManager.preferences.collectAsStateWithLifecycle()
            val lockState by appLockManager.state.collectAsStateWithLifecycle()
            val isUnlocked by isUnlockedState
            val widgetAction by pendingWidgetAction
            val scope = rememberCoroutineScope()
            val credentialManager = remember { CredentialManager.create(this@MainActivity) }

            var currentUser by remember { mutableStateOf(Firebase.auth.currentUser) }

            DisposableEffect(Unit) {
                val listener = FirebaseAuth.AuthStateListener { auth ->
                    currentUser = auth.currentUser
                }
                Firebase.auth.addAuthStateListener(listener)
                onDispose {
                    Firebase.auth.removeAuthStateListener(listener)
                }
            }

            // If user turns off lock while inside, keep session unlocked.
            LaunchedEffect(lockState.isLockEnabled) {
                if (!lockState.isLockEnabled) {
                    isUnlockedState.value = true
                }
            }

            LaunchedEffect(Unit) {
                if (currentUser == null) {
                    attemptAutoSignIn(
                        context = this@MainActivity,
                        credentialManager = credentialManager,
                        scope = scope,
                        onAuthSuccess = { currentUser = Firebase.auth.currentUser },
                        onUnauthenticated = { /* stay on AuthScreen */ }
                    )
                }
            }

            KlaudTheme(themeMode = preferences.themeMode) {
                val user = currentUser
                when {
                    user == null -> {
                        AuthScreen(
                            onAuthSuccess = {
                                currentUser = Firebase.auth.currentUser
                            }
                        )
                    }

                    lockState.isLockEnabled && !isUnlocked -> {
                        AppLockGateScreen(
                            lockManager = appLockManager,
                            onUnlocked = { isUnlockedState.value = true }
                        )
                    }

                    else -> {
                        val uid = user.uid
                        key(uid) {
                            val alderViewModel: KlaudViewModel = viewModel(
                                key = uid,
                                factory = viewModelFactory {
                                    initializer {
                                        KlaudViewModel(
                                            uid = uid,
                                            repository = firestoreRepository,
                                            prefsManager = prefsManager,
                                            appContext = applicationContext
                                        )
                                    }
                                }
                            )
                            KlaudApp(
                                viewModel = alderViewModel,
                                lockManager = appLockManager,
                                pendingWidgetAction = widgetAction,
                                onConsumeWidgetAction = { pendingWidgetAction.value = null },
                                onSignOutConfirmed = {
                                    signOutSafely(
                                        credentialManager = credentialManager,
                                        scope = scope,
                                        onComplete = {
                                            prefsManager.clearAccountCache()
                                            currentUser = null
                                        }
                                    )
                                }
                            )
                        }
                    }
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        extractWidgetAction(intent)?.let { action ->
            pendingWidgetAction.value = action
        }
    }

    override fun onStop() {
        super.onStop()
        backgroundedAtMs = System.currentTimeMillis()
    }

    override fun onStart() {
        super.onStart()
        if (::appLockManager.isInitialized &&
            appLockManager.state.value.isLockEnabled &&
            backgroundedAtMs > 0L &&
            System.currentTimeMillis() - backgroundedAtMs > RELOCK_TIMEOUT_MS
        ) {
            isUnlockedState.value = false
        }
        backgroundedAtMs = 0L
    }

    private fun extractWidgetAction(intent: Intent?): String? =
        intent?.getStringExtra(AlderWidgetContract.EXTRA_WIDGET_ACTION)?.takeIf { it.isNotBlank() }

    companion object {
        private const val RELOCK_TIMEOUT_MS = 15_000L
    }
}
