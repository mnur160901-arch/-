package com.example.ui.screens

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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.model.Alumni
import com.example.data.model.KirimanUang
import com.example.data.model.RoleAccess
import com.example.ui.components.*
import com.example.ui.theme.*
import com.example.ui.viewmodel.MainViewModel
import com.example.util.ExportHelper
import com.example.util.Formatters

@Composable
fun AlumniScreen(
    vm: MainViewModel,
    onOpenKirimUang: (String) -> Unit = {}
) {
    val context = LocalContext.current
    val user by vm.currentUser.collectAsStateWithLifecycle()
    val role by vm.currentRole.collectAsStateWithLifecycle()
    val alumniList by vm.alumniList.collectAsStateWithLifecycle()
    val allKiriman by vm.kirimanUangList.collectAsStateWithLifecycle()

    if (!RoleAccess.canViewAlumni(role)) {
        Box(modifier = Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
            EmptyStateCard(
                "Akses Khusus Alumni & Pengurus",
                "Menu Alumni tersedia untuk Super Admin (Pengembang), Admin Terpadu, Pimpinan, Ustaz, dan Alumni Pesantren.",
                Icons.Outlined.Lock
            )
        }
        return
    }

    val canManage = RoleAccess.canManageAlumni(role)
    val isSelfAlumni = RoleAccess.canSelfUpdateAlumni(role)
    val isMonitor = RoleAccess.isReadOnlyMonitor(role)

    val alumniContributions = remember(allKiriman) {
        allKiriman.filter { it.nis == "ALUMNI" && it.santriId == 0 }
    }
    val totalAlumniKontribusi = alumniContributions.filter { it.status == "Diterima" }.sumOf { it.nominal }

    var search by remember { mutableStateOf("") }
    var filterAngkatan by remember { mutableStateOf("Semua") }
    var showAddAlumni by remember { mutableStateOf(false) }
    var editingAlumni by remember { mutableStateOf<Alumni?>(null) }
    var deleteAlumniTarget by remember { mutableStateOf<Alumni?>(null) }
    var deleteKirimanTarget by remember { mutableStateOf<KirimanUang?>(null) }
    var proofPreview by remember { mutableStateOf<KirimanUang?>(null) }
    val canDelete = RoleAccess.canDeleteData(role)

    val angkatanList = remember(alumniList) {
        listOf("Semua") + alumniList.map { it.angkatan }.distinct().sortedDescending()
    }
    val filtered = remember(alumniList, search, filterAngkatan) {
        alumniList.filter { a ->
            val matchQ = search.isBlank() ||
                a.namaLengkap.contains(search, true) ||
                a.pekerjaan.contains(search, true) ||
                a.kotaDomisili.contains(search, true) ||
                a.angkatan.contains(search, true)
            val matchA = filterAngkatan == "Semua" || a.angkatan == filterAngkatan
            matchQ && matchA
        }
    }
    val totalKota = alumniList.map { it.kotaDomisili }.filter { it.isNotBlank() }.distinct().size
    val totalAngkatan = alumniList.map { it.angkatan }.distinct().size

    Box(modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        LazyColumn(
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 92.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Hero Header
            item {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(20.dp))
                        .background(Brush.linearGradient(listOf(Emerald950, Emerald800)))
                        .padding(18.dp)
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text("IKATAN KELUARGA ALUMNI", style = MaterialTheme.typography.labelSmall, color = Gold200)
                        Text("Alumni Riyadlul Muttaqien", style = MaterialTheme.typography.headlineLarge, color = PureWhite)
                        Text(
                            "Jejaring silaturahmi, data profesi, angkatan, serta penyaluran Zakat & Shodaqoh alumni. Setiap akun yang mendaftar sebagai Alumni langsung tercatat otomatis di sini.",
                            style = MaterialTheme.typography.bodySmall,
                            color = Emerald100
                        )
                    }
                }
            }

            if (isMonitor) {
                item {
                    Surface(shape = RoundedCornerShape(12.dp), color = StatusInfoBg, modifier = Modifier.fillMaxWidth()) {
                        Text(
                            "Mode Kontrol Pimpinan: hanya dapat memantau direktori dan kontribusi alumni.",
                            style = MaterialTheme.typography.labelSmall,
                            color = StatusInfo,
                            modifier = Modifier.padding(12.dp)
                        )
                    }
                }
            }

            item {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    RimutStatCard("Total Alumni", alumniList.size.toString(), "$totalAngkatan angkatan • $totalKota kota", Icons.Outlined.Groups, Emerald700, Modifier.weight(1f))
                    RimutStatCard("Zakat & Shodaqoh", Formatters.formatRupiahCompact(totalAlumniKontribusi), "${alumniContributions.size} kiriman", Icons.Outlined.VolunteerActivism, Gold600, Modifier.weight(1f))
                }
            }

            // Kirim Uang Alumni (Zakat atau Shodaqoh)
            if (!isMonitor) {
                item {
                    ElevatedCard(
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.elevatedCardColors(containerColor = Emerald50),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Icon(Icons.Outlined.VolunteerActivism, contentDescription = null, tint = Emerald800)
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("Kirim Uang Alumni", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = Emerald900)
                                    Text("Salurkan Zakat atau Shodaqoh langsung ke pesantren beserta foto bukti transfer.", style = MaterialTheme.typography.bodySmall, color = Emerald800)
                                }
                            }
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Button(
                                    onClick = { onOpenKirimUang("Zakat") },
                                    modifier = Modifier.weight(1f).testTag("alumni_kirim_zakat")
                                ) {
                                    Icon(Icons.Outlined.VolunteerActivism, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("Kirim Zakat", maxLines = 1)
                                }
                                FilledTonalButton(
                                    onClick = { onOpenKirimUang("Shodaqoh") },
                                    modifier = Modifier.weight(1f).testTag("alumni_kirim_shodaqoh")
                                ) {
                                    Icon(Icons.Outlined.CardGiftcard, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("Kirim Shodaqoh", maxLines = 1)
                                }
                            }
                        }
                    }
                }
            }

            if (alumniContributions.isNotEmpty()) {
                item {
                    SectionHeader("Riwayat Zakat & Shodaqoh Alumni", "Kiriman dana umat terverifikasi & menunggu pengecekan")
                }
                items(alumniContributions.take(3), key = { "akrm_${it.id}" }) { k ->
                    OutlinedCard(shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth()) {
                        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("${k.keperluan} — ${k.jenisKiriman}", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                    Text("${k.waliNama} • ${Formatters.formatShortDateId(k.tanggal)}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                val (bg, fg) = semanticStatusColors(k.status)
                                StatusPill(k.status, bg, fg)
                            }
                            Text(Formatters.formatRupiah(k.nominal), style = MaterialTheme.typography.titleSmall, color = Emerald800, fontWeight = FontWeight.Bold)
                            if (k.buktiUri.isNotBlank()) {
                                ProofImageThumbnail(
                                    uri = k.buktiUri,
                                    label = "Bukti ${k.keperluan} (${k.nomorKiriman})",
                                    onClick = { proofPreview = k }
                                )
                            }
                            if (canDelete) {
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                                    TextButton(
                                        onClick = { deleteKirimanTarget = k },
                                        modifier = Modifier.testTag("delete_alumni_kiriman_${k.id}")
                                    ) {
                                        Icon(Icons.Outlined.DeleteOutline, contentDescription = null, tint = StatusDanger, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text("Hapus", color = StatusDanger)
                                    }
                                }
                            }
                        }
                    }
                }
            }

            item { SectionHeader("Direktori Alumni", "Cari teman seangkatan & perluas silaturahmi") }
            item { SearchBarField(search, { search = it }, "Cari nama, angkatan, profesi, atau kota...") }
            item {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(angkatanList) { ang ->
                        FilterChip(selected = filterAngkatan == ang, onClick = { filterAngkatan = ang }, label = { Text(ang) })
                    }
                }
            }

            if (filtered.isEmpty()) {
                item { EmptyStateCard("Belum Ada Data Alumni", "Data alumni yang sesuai filter belum tersedia.", Icons.Outlined.School) }
            } else {
                items(filtered, key = { "alm_${it.id}" }) { a ->
                    val canEditThis = canManage || (isSelfAlumni && a.userId == user?.id)
                    ElevatedCard(shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth()) {
                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(46.dp)
                                        .clip(CircleShape)
                                        .background(Gold50),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(a.namaLengkap.take(1).uppercase(), style = MaterialTheme.typography.titleMedium, color = Gold700, fontWeight = FontWeight.Bold)
                                }
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(a.namaLengkap, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                    Text("${a.angkatan} • Lulus ${a.tahunLulus} • ${a.kelasTerakhir}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                                }
                                StatusPill("Alumni", StatusInfoBg, StatusInfo)
                            }
                            if (a.pekerjaan.isNotBlank() || a.instansi.isNotBlank()) {
                                Text(
                                    "${a.pekerjaan}${if (a.instansi.isNotBlank()) " — ${a.instansi}" else ""}",
                                    style = MaterialTheme.typography.bodySmall,
                                    fontWeight = FontWeight.Medium
                                )
                            }
                            Text(
                                "Domisili: ${a.kotaDomisili.ifBlank { "-" }} • HP: ${a.noHp.ifBlank { "-" }}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            if (a.pesanTestimoni.isNotBlank()) {
                                Surface(shape = RoundedCornerShape(10.dp), color = Emerald50, modifier = Modifier.fillMaxWidth()) {
                                    Text(
                                        "\"${a.pesanTestimoni}\"",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = Emerald900,
                                        modifier = Modifier.padding(10.dp)
                                    )
                                }
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                if (a.noHp.isNotBlank()) {
                                    OutlinedButton(onClick = {
                                        val msg = "Assalamu'alaikum ${a.namaLengkap} (${a.angkatan}), salam silaturahmi dari Alumni MY RIMUT Pondok Pesantren Riyadlul Muttaqien."
                                        ExportHelper.shareTextWhatsAppOrChooser(context, msg, "Hubungi Alumni")
                                    }) {
                                        Icon(Icons.Outlined.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text("Silaturahmi WA")
                                    }
                                }
                                if (canEditThis) {
                                    TextButton(onClick = { editingAlumni = a }) {
                                        Icon(Icons.Outlined.Edit, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text("Edit Profil")
                                    }
                                }
                                if (canDelete) {
                                    TextButton(
                                        onClick = { deleteAlumniTarget = a },
                                        modifier = Modifier.testTag("delete_alumni_${a.id}")
                                    ) {
                                        Icon(Icons.Outlined.DeleteOutline, contentDescription = null, tint = StatusDanger, modifier = Modifier.size(16.dp))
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
                onClick = { showAddAlumni = true },
                icon = { Icon(Icons.Default.Add, contentDescription = null) },
                text = { Text("Tambah Alumni") },
                modifier = Modifier.align(Alignment.BottomEnd).padding(16.dp).testTag("fab_add_alumni")
            )
        }
    }

    if (showAddAlumni) {
        AlumniFormDialog(
            initial = null,
            ownerUserId = 0,
            onDismiss = { showAddAlumni = false },
            onSave = { newItem ->
                vm.addAlumni(newItem)
                showAddAlumni = false
            }
        )
    }

    deleteKirimanTarget?.let { k ->
        ConfirmDeleteDialog(
            title = "Hapus Riwayat ${k.keperluan}?",
            message = "Kiriman ${k.nomorKiriman} sebesar ${Formatters.formatRupiah(k.nominal)} dari ${k.waliNama} akan dihapus permanen.",
            confirmTag = "confirm_delete_alumni_kiriman",
            onDismiss = { deleteKirimanTarget = null },
            onConfirm = {
                vm.deleteKirimanUang(k)
                deleteKirimanTarget = null
            }
        )
    }

    deleteAlumniTarget?.let { a ->
        ConfirmDeleteDialog(
            title = "Hapus Data Alumni?",
            message = "Data alumni \"${a.namaLengkap}\" (${a.angkatan}) akan dihapus permanen dari daftar lokal.",
            confirmTag = "confirm_delete_alumni",
            onDismiss = { deleteAlumniTarget = null },
            onConfirm = {
                vm.deleteAlumni(a)
                deleteAlumniTarget = null
            }
        )
    }

    editingAlumni?.let { existing ->
        AlumniFormDialog(
            initial = existing,
            ownerUserId = existing.userId,
            onDismiss = { editingAlumni = null },
            onSave = { updated ->
                vm.updateAlumni(updated)
                editingAlumni = null
            }
        )
    }

    proofPreview?.let { item ->
        ProofFullscreenDialog(
            uri = item.buktiUri,
            title = "Bukti ${item.keperluan} ${item.nomorKiriman}",
            subtitle = "${item.waliNama} • ${Formatters.formatRupiah(item.nominal)} (${item.jenisKiriman})",
            onDismiss = { proofPreview = null }
        )
    }
}

@Composable
private fun AlumniFormDialog(
    initial: Alumni?,
    ownerUserId: Int,
    onDismiss: () -> Unit,
    onSave: (Alumni) -> Unit
) {
    var nis by remember { mutableStateOf(initial?.nis ?: "RM-ALM-${(100..999).random()}") }
    var nama by remember { mutableStateOf(initial?.namaLengkap ?: "") }
    var jk by remember { mutableStateOf(initial?.jenisKelamin ?: "L") }
    var thnMasuk by remember { mutableStateOf(initial?.tahunMasuk ?: "2018") }
    var thnLulus by remember { mutableStateOf(initial?.tahunLulus ?: "2024") }
    var kelas by remember { mutableStateOf(initial?.kelasTerakhir ?: "Ulya A") }
    var pekerjaan by remember { mutableStateOf(initial?.pekerjaan ?: "") }
    var instansi by remember { mutableStateOf(initial?.instansi ?: "") }
    var kota by remember { mutableStateOf(initial?.kotaDomisili ?: "") }
    var hp by remember { mutableStateOf(initial?.noHp ?: "") }
    var email by remember { mutableStateOf(initial?.email ?: "") }
    var pesan by remember { mutableStateOf(initial?.pesanTestimoni ?: "") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initial == null) "Tambah Data Alumni" else "Edit Profil Alumni") },
        text = {
            Column(modifier = Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(nama, { nama = it }, label = { Text("Nama Lengkap") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(nis, { nis = it }, label = { Text("NIS / No. Alumni") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(jk == "L", { jk = "L" }, label = { Text("Alumni Putra") })
                    FilterChip(jk == "P", { jk = "P" }, label = { Text("Alumni Putri") })
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(thnMasuk, { thnMasuk = it.filter { c -> c.isDigit() } }, label = { Text("Thn Masuk") }, singleLine = true, modifier = Modifier.weight(1f))
                    OutlinedTextField(thnLulus, { thnLulus = it.filter { c -> c.isDigit() } }, label = { Text("Thn Lulus") }, singleLine = true, modifier = Modifier.weight(1f))
                }
                OutlinedTextField(kelas, { kelas = it }, label = { Text("Kelas Terakhir") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(pekerjaan, { pekerjaan = it }, label = { Text("Pekerjaan / Profesi") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(instansi, { instansi = it }, label = { Text("Instansi / Kampus / Usaha") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(kota, { kota = it }, label = { Text("Kota Domisili") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(hp, { hp = it }, label = { Text("No. HP / WhatsApp") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(email, { email = it }, label = { Text("Email (opsional)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(pesan, { pesan = it }, label = { Text("Pesan / Kesan untuk Pesantren") }, modifier = Modifier.fillMaxWidth())
            }
        },
        confirmButton = {
            Button(
                enabled = nama.isNotBlank() && thnLulus.isNotBlank(),
                onClick = {
                    val saved = (initial ?: Alumni(
                        userId = ownerUserId,
                        nis = nis.trim(),
                        namaLengkap = nama.trim(),
                        tahunMasuk = thnMasuk.trim(),
                        tahunLulus = thnLulus.trim(),
                        angkatan = "Angkatan ${thnLulus.trim()}",
                        kelasTerakhir = kelas.trim()
                    )).copy(
                        nis = nis.trim(),
                        namaLengkap = nama.trim(),
                        jenisKelamin = jk,
                        tahunMasuk = thnMasuk.trim(),
                        tahunLulus = thnLulus.trim(),
                        angkatan = "Angkatan ${thnLulus.trim()}",
                        kelasTerakhir = kelas.trim(),
                        pekerjaan = pekerjaan.trim(),
                        instansi = instansi.trim(),
                        kotaDomisili = kota.trim(),
                        noHp = hp.trim(),
                        email = email.trim(),
                        pesanTestimoni = pesan.trim()
                    )
                    onSave(saved)
                }
            ) { Text("Simpan") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Batal") } }
    )
}
