package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.*
import androidx.compose.ui.platform.LocalContext
import androidx.credentials.CredentialManager
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.data.cloud.AccountStatus
import com.example.data.cloud.CloudUserProfile
import com.example.data.cloud.signOutGoogle
import com.example.ui.MyRimutRoot
import com.example.ui.screens.AuthScreen
import com.example.ui.screens.CloudLoadingScreen
import com.example.ui.screens.CompleteRegistrationScreen
import com.example.ui.screens.PendingApprovalScreen
import com.example.ui.screens.RejectedAccountScreen
import com.example.ui.theme.MyRimutTheme
import com.example.ui.viewmodel.MainViewModel
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val app = application as MyRimutApp
            val appConfig by app.prefsManager.appConfig.collectAsStateWithLifecycle(
                initialValue = com.example.data.local.AppConfigPrefs()
            )
            var firebaseUser by remember { mutableStateOf(Firebase.auth.currentUser) }

            DisposableEffect(Unit) {
                val listener = FirebaseAuth.AuthStateListener { auth ->
                    firebaseUser = auth.currentUser
                }
                Firebase.auth.addAuthStateListener(listener)
                onDispose { Firebase.auth.removeAuthStateListener(listener) }
            }

            MyRimutTheme(darkTheme = appConfig.darkMode) {
                if (firebaseUser == null) {
                    AuthScreen(
                        customLogoUri = appConfig.customLogoUri,
                        onAuthSuccess = { firebaseUser = Firebase.auth.currentUser }
                    )
                } else {
                    val uid = firebaseUser!!.uid
                    key(uid) {
                        AuthenticatedCloudGate(
                            app = app,
                            firebaseUser = firebaseUser!!,
                            onSignedOut = { firebaseUser = null }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun AuthenticatedCloudGate(
    app: MyRimutApp,
    firebaseUser: FirebaseUser,
    onSignedOut: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }
    val cloudRepo = app.cloudRepository
    val vm: MainViewModel = viewModel(key = firebaseUser.uid)

    var profileLoaded by remember(firebaseUser.uid) { mutableStateOf(false) }
    var profile by remember(firebaseUser.uid) { mutableStateOf<CloudUserProfile?>(null) }
    var profileError by remember(firebaseUser.uid) { mutableStateOf<String?>(null) }
    var isSubmitting by remember { mutableStateOf(false) }
    var formError by remember { mutableStateOf<String?>(null) }

    val doSignOut: () -> Unit = {
        vm.detachListenersBeforeSignOut()
        signOutGoogle(credentialManager, scope) {
            onSignedOut()
        }
    }

    // Bootstrap Super Admin (Pengembang) synced to Google AI Studio account when eligible
    LaunchedEffect(firebaseUser.uid) {
        if (cloudRepo.isBootstrapSuperAdmin(firebaseUser)) {
            cloudRepo.bootstrapSuperAdminIfEligible(firebaseUser)
                .onFailure { profileError = it.message }
        }
    }

    // Live profile observation (gated to authenticated UID)
    LaunchedEffect(firebaseUser.uid) {
        cloudRepo.observeUserProfile(firebaseUser.uid)
            .catch { error ->
                val fsErr = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (fsErr == null && error is CancellationException) throw error
                profileError = (fsErr ?: error).message ?: "Gagal memuat profil online."
                profileLoaded = true
            }
            .collect { doc ->
                profile = doc
                profileLoaded = true
                profileError = null
            }
    }

    when {
        !profileLoaded -> CloudLoadingScreen("Memeriksa status akun online...")
        profile == null -> CompleteRegistrationScreen(
            firebaseUser = firebaseUser,
            isSubmitting = isSubmitting,
            errorMessage = formError ?: profileError,
            onLookupNis = { nisRaw -> cloudRepo.previewSantriByNis(nisRaw) },
            onSubmit = { fullName, phone, role, nis, thnMasuk, thnLulus, kelas, jk, job, instansi, kota, pesan ->
                scope.launch {
                    isSubmitting = true
                    formError = null
                    cloudRepo.registerOnlineAccount(
                        user = firebaseUser,
                        fullName = fullName,
                        phone = phone,
                        role = role,
                        santriNisInput = nis,
                        alumniTahunMasuk = thnMasuk,
                        alumniTahunLulus = thnLulus,
                        alumniKelasTerakhir = kelas,
                        alumniJenisKelamin = jk,
                        alumniPekerjaan = job,
                        alumniInstansi = instansi,
                        alumniKota = kota,
                        alumniPesan = pesan
                    ).onSuccess { created ->
                        profile = created
                    }.onFailure { err ->
                        formError = err.message ?: "Pendaftaran gagal disimpan."
                    }
                    isSubmitting = false
                }
            },
            onSignOut = doSignOut
        )
        profile!!.status == AccountStatus.PENDING -> PendingApprovalScreen(
            profile = profile!!,
            onSignOut = doSignOut
        )
        profile!!.status == AccountStatus.REJECTED -> RejectedAccountScreen(
            profile = profile!!,
            isSubmitting = isSubmitting,
            onResubmitAsRole = { newRole ->
                scope.launch {
                    isSubmitting = true
                    cloudRepo.resubmitAfterRejection(
                        user = firebaseUser,
                        fullName = profile!!.fullName,
                        phone = profile!!.phone,
                        role = newRole
                    )
                    isSubmitting = false
                }
            },
            onSignOut = doSignOut
        )
        else -> {
            LaunchedEffect(firebaseUser.uid, profile) {
                vm.attachCloudSession(firebaseUser, profile!!)
            }
            val localUser by vm.currentUser.collectAsStateWithLifecycle()
            if (localUser == null) {
                CloudLoadingScreen("Menyiapkan ruang kerja ${profile!!.fullName}...")
            } else {
                MyRimutRoot(vm = vm, onSignOut = doSignOut)
            }
        }
    }
}
