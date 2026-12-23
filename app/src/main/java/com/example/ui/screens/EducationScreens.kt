package com.example.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.example.data.cloud.AccountStatus
import com.example.data.cloud.CloudUserProfile
import com.example.data.cloud.normalizePhone
import com.example.data.model.RoleAccess
import com.example.data.model.Santri
import com.example.data.model.UserRole
import com.example.data.model.Ustaz
import com.example.ui.components.*
import com.example.ui.theme.*
import com.example.ui.viewmodel.MainViewModel
import com.example.util.Formatters

@Composable
fun SantriScreen(vm: MainViewModel) {
    val role by vm.currentRole.collectAsStateWithLifecycle()
    val allSantri by vm.santriList.collectAsStateWithLifecycle()
    val allUstaz by vm.ustazList.collectAsStateWithLifecycle()
    val cloudUsers by vm.cloudUsers.collectAsStateWithLifecycle()
    val canManage = RoleAccess.canManageSantri(role)
    val isMonitor = RoleAccess.isReadOnlyMonitor(role)

    val visibleBase = remember(allSantri, allUstaz, role) {
        vm.santriForCurrentRole(allSantri, allUstaz)
    }

    var search by remember { mutableStateOf("") }
    var filterStatus by remember { mutableStateOf("Semua") }
    var showAddDialog by remember { mutableStateOf(false) }
    var editingSantri by remember { mutableStateOf<Santri?>(null) }
    var selectedSantri by remember { mutableStateOf<Santri?>(null) }
    var graduateTarget by remember { mutableStateOf<Santri?>(null) }
    var deleteTarget by remember { mutableStateOf<Santri?>(null) }
    val canDelete = RoleAccess.canDeleteData(role)

    val filtered = remember(visibleBase, search, filterStatus) {
        visibleBase.filter { s ->
            val matchQ = search.isBlank() ||
                s.namaLengkap.contains(search, true) ||
                s.nis.contains(search, true) ||
                s.kelas.contains(search, true) ||
                s.ustazPengampuNama.contains(search, true) ||
                s.kelompokKajian.contains(search, true)
            val matchS = filterStatus == "Semua" || s.status == filterStatus
            matchQ && matchS
        }
    }

    Box(modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        LazyColumn(
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 92.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (isMonitor) {
                item {
                    Surface(shape = RoundedCornerShape(12.dp), color = StatusInfoBg, modifier = Modifier.fillMaxWidth()) {
                        Text(
                            "Mode Kontrol Pimpinan: memantau data santri & pengelompokan kelas ustaz.",
                            style = MaterialTheme.typography.labelSmall,
                            color = StatusInfo,
                            modifier = Modifier.padding(12.dp)
                        )
                    }
                }
            }
            if (role == UserRole.USTAZ) {
                val uProf = vm.currentUstazProfile(allUstaz)
                item {
                    Surface(shape = RoundedCornerShape(12.dp), color = Emerald50, modifier = Modifier.fillMaxWidth()) {
                        Text(
                            "Kelompok Kelas Anda: ${uProf?.kelompokKajian ?: "Belum ditentukan"} (${visibleBase.size} santri)",
                            style = MaterialTheme.typography.labelSmall,
                            color = Emerald900,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.padding(12.dp)
                        )
                    }
                }
            }
            item { SearchBarField(search, { search = it }, "Cari NIS, nama, kelas, atau ustaz...") }
            item {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(listOf("Semua", "Aktif", "Tidak Aktif", "Alumni")) { st ->
                        FilterChip(selected = filterStatus == st, onClick = { filterStatus = st }, label = { Text(st) })
                    }
                }
            }
            if (filtered.isEmpty()) {
                item { EmptyStateCard("Data Santri Kosong", "Tidak ditemukan santri yang sesuai filter.") }
            } else {
                items(filtered, key = { "santri_${it.id}" }) { santri ->
                    ElevatedCard(
                        shape = RoundedCornerShape(16.dp),
                        onClick = { selectedSantri = santri },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(48.dp)
                                    .clip(CircleShape)
                                    .background(Emerald100),
                                contentAlignment = Alignment.Center
                            ) {
                                if (santri.photoUri.isNotBlank()) {
                                    AsyncImage(santri.photoUri, contentDescription = santri.namaLengkap, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
                                } else {
                                    Text(
                                        santri.namaLengkap.take(1).uppercase(),
                                        style = MaterialTheme.typography.titleLarge,
                                        color = Emerald900
                                    )
                                }
                            }
                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(santri.namaLengkap, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                Text("${santri.nis} • Kelas ${santri.kelas}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Text(
                                    "${santri.kelompokKajian}${if (santri.ustazPengampuNama.isNotBlank()) " • ${santri.ustazPengampuNama}" else ""}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                            val (bg, fg) = semanticStatusColors(santri.status)
                            StatusPill(santri.status, bg, fg)
                            if (canDelete) {
                                IconButton(
                                    onClick = { deleteTarget = santri },
                                    modifier = Modifier.testTag("delete_santri_${santri.id}")
                                ) {
                                    Icon(
                                        Icons.Outlined.DeleteOutline,
                                        contentDescription = "Hapus santri ${santri.namaLengkap}",
                                        tint = StatusDanger,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        if (canManage) {
            ExtendedFloatingActionButton(
                onClick = { showAddDialog = true },
                icon = { Icon(Icons.Default.Add, contentDescription = null) },
                text = { Text("Tambah Santri") },
                modifier = Modifier.align(Alignment.BottomEnd).padding(16.dp).testTag("fab_add_santri")
            )
        }
    }

    if (showAddDialog) {
        SantriFormDialog(
            initial = null,
            ustazList = allUstaz.filter { it.isActive },
            onDismiss = { showAddDialog = false },
            onSave = { s ->
                vm.addSantri(s)
                showAddDialog = false
            }
        )
    }

    editingSantri?.let { existing ->
        SantriFormDialog(
            initial = existing,
            ustazList = allUstaz.filter { it.isActive },
            onDismiss = { editingSantri = null },
            onSave = { updated ->
                vm.updateSantri(updated)
                editingSantri = null
            }
        )
    }

    selectedSantri?.let { s ->
        val linkedWalis = remember(s, cloudUsers) {
            val sNis = s.nis.trim().lowercase()
            val sPhoneNorm = normalizePhone(s.noHpWali)
            cloudUsers.filter { w ->
                w.roleCode == UserRole.WALI_SANTRI.code && w.status == AccountStatus.APPROVED && (
                    (sNis.isNotBlank() && sNis in w.linkedSantriNis.split(",").map { it.trim().lowercase() }.filter { it.isNotBlank() }) ||
                        (sPhoneNorm.length >= 6 && w.phoneNormalized == sPhoneNorm)
                    )
            }
        }
        SantriDetailCardDialog(
            santri = s,
            linkedWalis = linkedWalis,
            canManage = canManage,
            showWaliSync = RoleAccess.canManageUsers(role),
            onDismiss = { selectedSantri = null },
            onEdit = {
                selectedSantri = null
                editingSantri = s
            },
            onGraduate = {
                selectedSantri = null
                graduateTarget = s
            },
            onDeactivate = {
                vm.deactivateSantri(s)
                selectedSantri = null
            },
            onDelete = {
                selectedSantri = null
                deleteTarget = s
            }
        )
    }

    deleteTarget?.let { s ->
        ConfirmDeleteDialog(
            title = "Hapus Data Santri?",
            message = "Data santri \"${s.namaLengkap}\" (${s.nis}) akan dihapus permanen. Setelah menghapus, Anda dapat menekan Sinkronkan Data Santri di menu Pengguna agar tautan Wali Santri online ikut diperbarui.",
            confirmTag = "confirm_delete_santri",
            onDismiss = { deleteTarget = null },
            onConfirm = {
                vm.deleteSantri(s)
                deleteTarget = null
            }
        )
    }

    graduateTarget?.let { s ->
        var tahunLulus by remember { mutableStateOf("2026") }
        var pekerjaan by remember { mutableStateOf("Mahasiswa / Mengabdi") }
        var kota by remember { mutableStateOf(s.alamatWali) }
        AlertDialog(
            onDismissRequest = { graduateTarget = null },
            title = { Text("Luluskan ke Alumni") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("${s.namaLengkap} (${s.nis}) akan ditandai Alumni dan masuk ke Direktori Alumni.", style = MaterialTheme.typography.bodySmall)
                    OutlinedTextField(tahunLulus, { tahunLulus = it.filter { c -> c.isDigit() } }, label = { Text("Tahun Lulus") }, singleLine = true)
                    OutlinedTextField(pekerjaan, { pekerjaan = it }, label = { Text("Aktivitas / Pekerjaan") }, singleLine = true)
                    OutlinedTextField(kota, { kota = it }, label = { Text("Kota Domisili") }, singleLine = true)
                }
            },
            confirmButton = {
                Button(enabled = tahunLulus.isNotBlank(), onClick = {
                    vm.graduateSantriToAlumni(s, tahunLulus, pekerjaan, kota)
                    graduateTarget = null
                }) { Text("Luluskan") }
            },
            dismissButton = { TextButton(onClick = { graduateTarget = null }) { Text("Batal") } }
        )
    }
}

@Composable
private fun SantriFormDialog(
    initial: Santri?,
    ustazList: List<Ustaz>,
    onDismiss: () -> Unit,
    onSave: (Santri) -> Unit
) {
    var nis by remember { mutableStateOf(initial?.nis ?: "RM-2026-${(100..999).random()}") }
    var nama by remember { mutableStateOf(initial?.namaLengkap ?: "") }
    var jk by remember { mutableStateOf(initial?.jenisKelamin ?: "L") }
    var kelas by remember { mutableStateOf(initial?.kelas ?: "Ula A") }
    var selectedUstazId by remember { mutableStateOf(initial?.ustazPengampuId ?: (ustazList.firstOrNull()?.id ?: 0)) }
    val selectedUstaz = ustazList.firstOrNull { it.id == selectedUstazId }
    var kelompok by remember { mutableStateOf(initial?.kelompokKajian ?: (selectedUstaz?.kelompokKajian ?: "Halaqoh Imam Syafi'i")) }
    var ayah by remember { mutableStateOf(initial?.namaAyah ?: "") }
    var hpWali by remember { mutableStateOf(initial?.noHpWali ?: "") }
    var alamat by remember { mutableStateOf(initial?.alamat ?: "") }
    var photoUri by remember { mutableStateOf(initial?.photoUri ?: "") }

    val photoPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) photoUri = uri.toString()
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initial == null) "Tambah Data Santri" else "Kelompokkan / Edit Santri") },
        text = {
            Column(modifier = Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(nis, { nis = it }, label = { Text("NIS") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(nama, { nama = it }, label = { Text("Nama Lengkap") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(selected = jk == "L", onClick = { jk = "L" }, label = { Text("Putra (L)") })
                    FilterChip(selected = jk == "P", onClick = { jk = "P" }, label = { Text("Putri (P)") })
                }
                OutlinedTextField(kelas, { kelas = it }, label = { Text("Kelas (Ula / Wustha / Ulya)") }, singleLine = true, modifier = Modifier.fillMaxWidth())

                if (ustazList.isNotEmpty()) {
                    Text("Kelompokkan ke Kelas Ustaz:", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(ustazList, key = { "u_pick_${it.id}" }) { u ->
                            FilterChip(
                                selected = selectedUstazId == u.id,
                                onClick = {
                                    selectedUstazId = u.id
                                    kelompok = u.kelompokKajian
                                },
                                label = { Text(u.namaLengkap.replace("Ust. ", "").replace("Ustadzah ", "").split(",").first()) }
                            )
                        }
                    }
                }

                OutlinedTextField(kelompok, { kelompok = it }, label = { Text("Kelompok Kajian / Halaqoh") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(ayah, { ayah = it }, label = { Text("Nama Ayah / Wali") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(hpWali, { hpWali = it }, label = { Text("No. HP Wali") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(alamat, { alamat = it }, label = { Text("Alamat") }, modifier = Modifier.fillMaxWidth())
                OutlinedButton(
                    onClick = { photoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Outlined.AddAPhoto, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(if (photoUri.isBlank()) "Pilih Foto Santri" else "Foto Dipilih ✓")
                }
            }
        },
        confirmButton = {
            Button(
                enabled = nis.isNotBlank() && nama.isNotBlank(),
                onClick = {
                    val saved = (initial ?: Santri(
                        nis = nis.trim(), namaLengkap = nama.trim(), jenisKelamin = jk,
                        tempatLahir = "Sumedang", tanggalLahir = "2012-01-01",
                        alamat = alamat, noHp = hpWali, namaAyah = ayah, namaIbu = "-",
                        noHpWali = hpWali, alamatWali = alamat, kelas = kelas,
                        kelompokKajian = kelompok, tanggalMasuk = Formatters.todayIso(),
                        photoUri = photoUri
                    )).copy(
                        nis = nis.trim(),
                        namaLengkap = nama.trim(),
                        jenisKelamin = jk,
                        kelas = kelas.trim(),
                        kelompokKajian = kelompok.trim(),
                        ustazPengampuId = selectedUstaz?.id ?: 0,
                        ustazPengampuNama = selectedUstaz?.namaLengkap ?: "",
                        namaAyah = ayah.trim(),
                        noHpWali = hpWali.trim(),
                        alamat = alamat.trim(),
                        alamatWali = alamat.trim(),
                        photoUri = photoUri
                    )
                    onSave(saved)
                }
            ) { Text("Simpan") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Batal") } }
    )
}

@Composable
private fun SantriDetailCardDialog(
    santri: Santri,
    linkedWalis: List<CloudUserProfile>,
    canManage: Boolean,
    showWaliSync: Boolean,
    onDismiss: () -> Unit,
    onEdit: () -> Unit,
    onGraduate: () -> Unit,
    onDeactivate: () -> Unit,
    onDelete: () -> Unit
) {
    Dialog(onDismissRequest = onDismiss) {
        Surface(shape = RoundedCornerShape(22.dp), color = MaterialTheme.colorScheme.surface) {
            Column(modifier = Modifier.fillMaxWidth()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(Brush.linearGradient(listOf(Emerald900, Emerald700)))
                        .padding(18.dp)
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text("KARTU IDENTITAS SANTRI • MY RIMUT", style = MaterialTheme.typography.labelSmall, color = Gold200)
                        Text(santri.namaLengkap, style = MaterialTheme.typography.titleLarge, color = PureWhite, fontWeight = FontWeight.Bold)
                        Text("NIS: ${santri.nis}  •  ${santri.kelas}", style = MaterialTheme.typography.bodySmall, color = Emerald100)
                    }
                }
                Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    InfoLine("Kelompok Kajian", santri.kelompokKajian)
                    InfoLine("Ustaz Pengampu", santri.ustazPengampuNama.ifBlank { "Belum dikelompokkan" })
                    InfoLine("Jenis Kelamin", if (santri.jenisKelamin == "L") "Putra" else "Putri")
                    InfoLine("Wali / Orang Tua", "${santri.namaAyah} (${santri.noHpWali})")
                    if (showWaliSync) {
                        val waliSummary = if (linkedWalis.isNotEmpty()) {
                            linkedWalis.joinToString("\n") { "${it.fullName} (${it.email})" }
                        } else {
                            "Belum ada akun Wali tertaut"
                        }
                        InfoLine("Akun Wali Online", waliSummary)
                    }
                    InfoLine("Alamat", santri.alamat)
                    InfoLine("Tanggal Masuk", Formatters.formatDateId(santri.tanggalMasuk))
                    InfoLine("Status", santri.status)
                    if (santri.catatan.isNotBlank()) InfoLine("Catatan", santri.catatan)
                    if (canManage) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(onClick = onEdit, modifier = Modifier.weight(1f)) {
                                Text("Atur Kelas")
                            }
                            if (santri.status == "Aktif") {
                                FilledTonalButton(onClick = onGraduate, modifier = Modifier.weight(1f)) {
                                    Text("Luluskan")
                                }
                            }
                        }
                    }
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (canManage && santri.status == "Aktif") {
                            TextButton(onClick = onDeactivate, modifier = Modifier.weight(1f)) {
                                Text("Nonaktifkan", color = StatusWarning)
                            }
                        }
                        if (canManage) {
                            TextButton(onClick = onDelete, modifier = Modifier.weight(1f).testTag("detail_delete_santri")) {
                                Text("Hapus", color = StatusDanger)
                            }
                        }
                        Button(onClick = onDismiss, modifier = Modifier.weight(1f)) { Text("Tutup") }
                    }
                }
            }
        }
    }
}

@Composable
fun UstazScreen(vm: MainViewModel) {
    val role by vm.currentRole.collectAsStateWithLifecycle()
    val ustazList by vm.ustazList.collectAsStateWithLifecycle()
    val santriList by vm.santriList.collectAsStateWithLifecycle()
    val canManage = RoleAccess.canManageUstaz(role)
    val isMonitor = RoleAccess.isReadOnlyMonitor(role)
    var search by remember { mutableStateOf("") }
    var showAdd by remember { mutableStateOf(false) }
    var deleteUstazTarget by remember { mutableStateOf<Ustaz?>(null) }
    val canDelete = RoleAccess.canDeleteData(role)

    val filtered = ustazList.filter { search.isBlank() || it.namaLengkap.contains(search, true) || it.keahlian.contains(search, true) || it.kelompokKajian.contains(search, true) }

    Box(modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        LazyColumn(
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 92.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (isMonitor) {
                item {
                    Surface(shape = RoundedCornerShape(12.dp), color = StatusInfoBg, modifier = Modifier.fillMaxWidth()) {
                        Text("Mode Kontrol Pimpinan: memantau daftar ustaz dan jumlah santri per kelompok.", style = MaterialTheme.typography.labelSmall, color = StatusInfo, modifier = Modifier.padding(12.dp))
                    }
                }
            }
            item { SearchBarField(search, { search = it }, "Cari nama ustaz, bidang, atau halaqoh...") }
            items(filtered, key = { "ustaz_${it.id}" }) { u ->
                val members = santriList.filter {
                    it.status == "Aktif" && (it.ustazPengampuId == u.id || it.kelompokKajian.equals(u.kelompokKajian, ignoreCase = true))
                }
                ElevatedCard(shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(u.namaLengkap, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                Text("${u.kodeUstaz} • ${u.keahlian}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
                            }
                            val st = if (u.isActive) "Aktif" else "Tidak Aktif"
                            val (bg, fg) = semanticStatusColors(st)
                            StatusPill(st, bg, fg)
                        }
                        Text("Kelompok: ${u.kelompokKajian} • HP: ${u.noHp}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Surface(shape = RoundedCornerShape(10.dp), color = Emerald50, modifier = Modifier.fillMaxWidth()) {
                            Text(
                                "Santri Binaan (${members.size}): " +
                                    if (members.isEmpty()) "Belum ada santri dikelompokkan" else members.joinToString(", ") { it.namaLengkap.split(" ").first() },
                                style = MaterialTheme.typography.labelSmall,
                                color = Emerald900,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                            )
                        }
                        if (canManage) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                TextButton(onClick = { vm.toggleUstazActive(u) }, contentPadding = PaddingValues(0.dp)) {
                                    Text(if (u.isActive) "Nonaktifkan" else "Aktifkan Kembali", color = if (u.isActive) StatusWarning else StatusSuccess)
                                }
                                if (canDelete) {
                                    TextButton(
                                        onClick = { deleteUstazTarget = u },
                                        modifier = Modifier.testTag("delete_ustaz_${u.id}")
                                    ) {
                                        Icon(Icons.Outlined.DeleteOutline, contentDescription = null, tint = StatusDanger, modifier = Modifier.size(18.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text("Hapus", color = StatusDanger)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
        if (canManage) {
            ExtendedFloatingActionButton(
                onClick = { showAdd = true },
                icon = { Icon(Icons.Default.Add, contentDescription = null) },
                text = { Text("Tambah Ustaz") },
                modifier = Modifier.align(Alignment.BottomEnd).padding(16.dp)
            )
        }
    }

    if (showAdd) {
        var kode by remember { mutableStateOf("UST-0${ustazList.size + 1}") }
        var nama by remember { mutableStateOf("") }
        var hp by remember { mutableStateOf("") }
        var keahlian by remember { mutableStateOf("Fiqih & Nahwu") }
        var kelompok by remember { mutableStateOf("Halaqoh Baru") }
        AlertDialog(
            onDismissRequest = { showAdd = false },
            title = { Text("Tambah Data Ustaz") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(kode, { kode = it }, label = { Text("ID Ustaz") }, singleLine = true)
                    OutlinedTextField(nama, { nama = it }, label = { Text("Nama Lengkap") }, singleLine = true)
                    OutlinedTextField(hp, { hp = it }, label = { Text("No. HP") }, singleLine = true)
                    OutlinedTextField(keahlian, { keahlian = it }, label = { Text("Keahlian / Mata Pelajaran") }, singleLine = true)
                    OutlinedTextField(kelompok, { kelompok = it }, label = { Text("Kelompok Kelas / Halaqoh") }, singleLine = true)
                }
            },
            confirmButton = {
                Button(enabled = nama.isNotBlank(), onClick = {
                    vm.addUstaz(Ustaz(kodeUstaz = kode, namaLengkap = nama, jenisKelamin = "L", noHp = hp, alamat = "Pesantren", keahlian = keahlian, kelompokKajian = kelompok))
                    showAdd = false
                }) { Text("Simpan") }
            },
            dismissButton = { TextButton(onClick = { showAdd = false }) { Text("Batal") } }
        )
    }

    deleteUstazTarget?.let { u ->
        ConfirmDeleteDialog(
            title = "Hapus Data Ustaz?",
            message = "Data ustaz \"${u.namaLengkap}\" (${u.kodeUstaz}) akan dihapus permanen dari daftar pengampu.",
            confirmTag = "confirm_delete_ustaz",
            onDismiss = { deleteUstazTarget = null },
            onConfirm = {
                vm.deleteUstaz(u)
                deleteUstazTarget = null
            }
        )
    }
}

@Composable
internal fun InfoLine(label: String, value: String) {
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(label, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.weight(0.38f))
        Text(value, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Medium, modifier = Modifier.weight(0.62f))
    }
}
