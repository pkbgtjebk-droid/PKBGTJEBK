package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.platform.LocalContext
import androidx.credentials.CredentialManager
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.core.util.NetworkMonitor
import com.example.data.local.AppPreferences
import com.example.data.local.KasLocalDatabase
import com.example.data.local.UserPrefsStore
import com.example.data.remote.AuthOrgRepository
import com.example.data.remote.FinanceRepository
import com.example.domain.BackupManager
import com.example.ui.KasAppShell
import com.example.ui.KasViewModel
import com.example.ui.auth.AuthScreen
import com.example.ui.auth.signOutUser
import com.example.ui.theme.KasOrganisasiTheme
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.auth
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        setContent {
            val context = LocalContext.current.applicationContext
            val prefsStore = remember { UserPrefsStore(context) }
            val prefs by prefsStore.preferencesFlow.collectAsStateWithLifecycle(initialValue = AppPreferences())

            val authStateFlow = remember {
                callbackFlow<FirebaseUser?> {
                    val auth = Firebase.auth
                    val listener = FirebaseAuth.AuthStateListener { trySend(it.currentUser) }
                    auth.addAuthStateListener(listener)
                    awaitClose { auth.removeAuthStateListener(listener) }
                }
            }
            val currentUser by authStateFlow.collectAsStateWithLifecycle(initialValue = Firebase.auth.currentUser)
            val scope = rememberCoroutineScope()
            val activityContext = LocalContext.current
            val credentialManager = remember { CredentialManager.create(activityContext) }

            KasOrganisasiTheme(darkTheme = prefs.darkTheme) {
                val user = currentUser
                if (user == null) {
                    AuthScreen(
                        language = prefs.language,
                        onLanguageChange = { lang -> scope.launch { prefsStore.setLanguage(lang) } },
                        onAuthSuccess = {}
                    )
                } else {
                    val uid = user.uid
                    key(uid) {
                        val localDb = remember { KasLocalDatabase.getInstance(context) }
                        val networkMonitor = remember { NetworkMonitor(context) }
                        DisposableEffect(networkMonitor) {
                            onDispose { networkMonitor.release() }
                        }

                        val kasViewModel: KasViewModel = viewModel(
                            key = uid,
                            factory = viewModelFactory {
                                initializer {
                                    KasViewModel(
                                        currentUserId = uid,
                                        currentUserEmail = user.email ?: "",
                                        firebaseUser = user,
                                        authOrgRepo = AuthOrgRepository(context),
                                        financeRepo = FinanceRepository(context, localDb.offlineQueueDao()),
                                        prefsStore = prefsStore,
                                        backupDao = localDb.backupRecordDao(),
                                        backupManager = BackupManager(context, localDb.backupRecordDao()),
                                        networkMonitor = networkMonitor
                                    )
                                }
                            }
                        )

                        KasAppShell(
                            currentUid = uid,
                            viewModel = kasViewModel,
                            onSignOut = {
                                signOutUser(
                                    credentialManager = credentialManager,
                                    scope = scope
                                )
                            }
                        )
                    }
                }
            }
        }
    }
}
