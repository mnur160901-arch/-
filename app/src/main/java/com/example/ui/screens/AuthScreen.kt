package com.example.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import coil.compose.AsyncImage
import com.example.R
import com.example.data.cloud.BOOTSTRAP_SUPER_ADMIN_EMAIL
import com.example.data.cloud.attemptAutoSignIn
import com.example.data.cloud.onGoogleSignInClicked
import com.example.ui.theme.*
import com.example.util.ExportHelper

@Composable
fun AuthScreen(
    customLogoUri: String,
    onAuthSuccess: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    var isLoading by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var showHelpDialog by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        attemptAutoSignIn(
            context = context,
            credentialManager = credentialManager,
            onAuthSuccess = onAuthSuccess,
            onUnauthenticated = {},
            scope = scope
        )
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .windowInsetsPadding(WindowInsets.navigationBars)
        ) {
            // Hero Banner
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(250.dp)
            ) {
                Image(
                    painter = painterResource(id = R.drawable.img_pesantren_hero),
                    contentDescription = "Pondok Pesantren Riyadlul Muttaqien",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                listOf(
                                    Emerald950.copy(alpha = 0.35f),
                                    Emerald900.copy(alpha = 0.90f)
                                )
                            )
                        )
                )
                Column(
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .padding(horizontal = 24.dp, vertical = 22.dp)
                        .windowInsetsPadding(WindowInsets.statusBars),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Surface(
                        shape = CircleShape,
                        color = PureWhite,
                        shadowElevation = 4.dp,
                        modifier = Modifier.size(60.dp)
                    ) {
                        if (customLogoUri.isNotBlank()) {
                            AsyncImage(
                                model = customLogoUri,
                                contentDescription = "Logo Pesantren",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize().clip(CircleShape)
                            )
                        } else {
                            Image(
                                painter = painterResource(id = R.drawable.ic_myrimut_logo),
                                contentDescription = "Logo MY RIMUT",
                                contentScale = ContentScale.Fit,
                                modifier = Modifier.fillMaxSize().padding(3.dp).clip(CircleShape)
                            )
                        }
                    }
                    Text(
                        text = "MY RIMUT Online",
                        style = MaterialTheme.typography.displayMedium,
                        color = PureWhite
                    )
                    Text(
                        text = "Manajemen Informasi Riyadlul Muttaqien",
                        style = MaterialTheme.typography.bodyMedium,
                        color = Gold200
                    )
                }
            }

            // Online Auth Card
            ElevatedCard(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 520.dp)
                    .align(Alignment.CenterHorizontally)
                    .padding(horizontal = 18.dp)
                    .offset(y = (-18).dp),
                shape = RoundedCornerShape(24.dp),
                colors = CardDefaults.elevatedCardColors(containerColor = MaterialTheme.colorScheme.surface),
                elevation = CardDefaults.elevatedCardElevation(defaultElevation = 4.dp)
            ) {
                Column(
                    modifier = Modifier.padding(22.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Surface(
                        color = Emerald50,
                        shape = RoundedCornerShape(999.dp)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                Icons.Outlined.CloudDone,
                                contentDescription = null,
                                tint = Emerald800,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                "Mode Online • Cloud Firestore Aktif",
                                style = MaterialTheme.typography.labelSmall,
                                color = Emerald800,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }

                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            "Masuk / Daftar Akun",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            "Gunakan akun Google (Gmail) Anda untuk masuk atau mendaftar. Nomor HP dapat ditautkan saat pendaftaran untuk sinkronisasi otomatis data santri.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    if (!errorMessage.isNullOrBlank()) {
                        Surface(
                            color = StatusDangerBg,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                errorMessage!!,
                                color = StatusDanger,
                                style = MaterialTheme.typography.bodySmall,
                                modifier = Modifier.padding(12.dp)
                            )
                        }
                    }

                    Button(
                        onClick = {
                            errorMessage = null
                            isLoading = true
                            onGoogleSignInClicked(
                                context = context,
                                credentialManager = credentialManager,
                                onAuthSuccess = {
                                    isLoading = false
                                    onAuthSuccess()
                                },
                                onAuthError = { msg ->
                                    isLoading = false
                                    errorMessage = msg
                                },
                                scope = scope,
                                onAuthCancelled = { isLoading = false }
                            )
                        },
                        enabled = !isLoading,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(52.dp)
                            .testTag("google_sign_in_button"),
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        if (isLoading) {
                            CircularProgressIndicator(
                                color = PureWhite,
                                strokeWidth = 2.dp,
                                modifier = Modifier.size(22.dp)
                            )
                        } else {
                            Icon(
                                Icons.Outlined.AccountCircle,
                                contentDescription = null,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(Modifier.width(10.dp))
                            Text(
                                "Masuk / Daftar dengan Google (Gmail)",
                                style = MaterialTheme.typography.titleSmall
                            )
                        }
                    }

                    TextButton(
                        onClick = { showHelpDialog = true },
                        modifier = Modifier
                            .align(Alignment.CenterHorizontally)
                            .testTag("forgot_password_help_button")
                    ) {
                        Icon(Icons.Outlined.LockReset, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Lupa Sandi / Bantuan Login")
                    }

                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            "Alur Pendaftaran Peran Online",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold
                        )
                        RoleFlowRow(
                            icon = Icons.Outlined.CheckCircle,
                            tint = StatusSuccess,
                            title = "Wali Santri & Alumni",
                            desc = "Langsung aktif tanpa konfirmasi. Wali Santri otomatis sinkron dengan data santri (No. HP / NIS), dan Alumni langsung tercatat di direktori."
                        )
                        RoleFlowRow(
                            icon = Icons.Outlined.HourglassTop,
                            tint = StatusWarning,
                            title = "Admin Terpadu, Pimpinan & Ustaz",
                            desc = "Memerlukan konfirmasi dari Super Admin (Pengembang) sebelum mengakses sistem."
                        )
                        RoleFlowRow(
                            icon = Icons.Outlined.AdminPanelSettings,
                            tint = Emerald800,
                            title = "Super Admin (Pengembang)",
                            desc = "Tersinkron dengan akun Google pengembang ($BOOTSTRAP_SUPER_ADMIN_EMAIL)."
                        )
                    }
                }
            }

            Text(
                text = "MY RIMUT Online • Firebase Auth & Cloud Firestore\nid.riyadlulmuttaqien.myrimut",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier
                    .align(Alignment.CenterHorizontally)
                    .padding(horizontal = 24.dp, vertical = 10.dp)
            )
        }
    }

    if (showHelpDialog) {
        AlertDialog(
            onDismissRequest = { showHelpDialog = false },
            title = { Text("Lupa Sandi & Bantuan Akun") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        "Aplikasi MY RIMUT Online menggunakan autentikasi Google Sign-In (Gmail) yang aman:",
                        style = MaterialTheme.typography.bodySmall
                    )
                    Surface(shape = RoundedCornerShape(12.dp), color = Emerald50, modifier = Modifier.fillMaxWidth()) {
                        Text(
                            "• Jika lupa sandi Gmail Anda, gunakan halaman Pemulihan Akun Google resmi di bawah ini.\n" +
                                "• Nomor HP tetap dapat disimpan & digunakan untuk sinkronisasi otomatis data Wali Santri.\n" +
                                "• Login SMS OTP No. HP & reset sandi Email/Password terpisah memerlukan pengaktifan manual di Firebase Console.",
                            style = MaterialTheme.typography.labelSmall,
                            color = Emerald900,
                            modifier = Modifier.padding(12.dp)
                        )
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val intent = Intent(Intent.ACTION_VIEW, Uri.parse("https://accounts.google.com/signin/recovery"))
                        runCatching { context.startActivity(intent) }
                        showHelpDialog = false
                    },
                    modifier = Modifier.testTag("open_google_recovery")
                ) { Text("Pulihkan Akun Google") }
            },
            dismissButton = {
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    TextButton(onClick = {
                        ExportHelper.shareTextWhatsAppOrChooser(
                            context,
                            "Assalamu'alaikum Super Admin MY RIMUT, saya memerlukan bantuan akses akun.",
                            "Hubungi Super Admin"
                        )
                    }) { Text("Hubungi Admin") }
                    TextButton(onClick = { showHelpDialog = false }) { Text("Tutup") }
                }
            }
        )
    }
}

@Composable
private fun RoleFlowRow(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    tint: androidx.compose.ui.graphics.Color,
    title: String,
    desc: String
) {
    Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.Top) {
        Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(18.dp).padding(top = 2.dp))
        Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
            Text(title, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
            Text(desc, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}
