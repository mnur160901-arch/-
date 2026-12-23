package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.model.Absensi
import com.example.data.model.Pembinaan
import com.example.data.model.Perizinan
import com.example.data.model.RoleAccess
import com.example.data.model.UserRole
import com.example.ui.components.*
import com.example.ui.theme.*
import com.example.ui.viewmodel.MainViewModel
import com.example.util.Formatters

@Composable
fun AbsensiScreen(vm: MainViewModel) {
    val role by vm.currentRole.collectAsStateWithLifecycle()
    val santriList by vm.santriList.collectAsStateWithLifecycle()
    val ustazList by vm.ustazList.collectAsStateWithLifecycle()
    val absensiList by vm.absensiList.collectAsStateWithLifecycle()
    val canManage = RoleAccess.canManageAbsensi(role)
    val isMonitor = RoleAccess.isReadOnlyMonitor(role)

    val scopedSantri = remember(santriList, ustazList, role) { vm.santriForCurrentRole(santriList, ustazList) }
    val scopedSantriIds = remember(scopedSantri) { scopedSantri.map { it.id }.toSet() }
    val visibleAbsen = remember(absensiList, role, scopedSantriIds) {
        if (role == UserRole.WALI_SANTRI || role == UserRole.USTAZ) {
            absensiList.filter { it.santriId in scopedSantriIds }
        } else absensiList
    }
    var showAdd by remember { mutableStateOf(false) }
    var deleteAbsensiTarget by remember { mutableStateOf<Absensi?>(null) }
    val canDelete = RoleAccess.canDeleteData(role)

    val hadir = visibleAbsen.count { it.status == "Hadir" }
    val izin = visibleAbsen.count { it.status == "Izin" }
    val sakit = visibleAbsen.count { it.status == "Sakit" }
    val alpha = visibleAbsen.count { it.status == "Tanpa Keterangan" }

    Box(modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        LazyColumn(
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 92.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                ElevatedCard(shape = RoundedCornerShape(18.dp), modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text("Rekap Kehadiran Santri", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                        BarMetricChart(
                            items = listOf(
                                "Hadir ($hadir)" to hadir.toFloat(),
                                "Izin ($izin)" to izin.toFloat(),
                                "Sakit ($sakit)" to sakit.toFloat(),
                                "Alpha ($alpha)" to alpha.toFloat()
                            ),
                            colors = listOf(StatusSuccess, StatusWarning, StatusInfo, StatusDanger)
                        )
                    }
                }
            }
            item { SectionHeader("Riwayat Absensi Harian", "Anti absensi ganda per santri, tanggal, dan sesi") }
            if (visibleAbsen.isEmpty()) {
                item { EmptyStateCard("Belum Ada Absensi", "Catatan kehadiran akan tampil di sini.") }
            } else {
                items(visibleAbsen, key = { it.id }) { a ->
                    ElevatedCard(shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth()) {
                        Row(
                            modifier = Modifier.padding(14.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(a.santriNama, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                Text("${Formatters.formatShortDateId(a.tanggal)} • Sesi ${a.sesi} • ${a.kelas}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                if (a.keterangan.isNotBlank()) Text(a.keterangan, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                            }
                            val (bg, fg) = semanticStatusColors(a.status)
                            StatusPill(a.status, bg, fg)
                            if (canDelete) {
                                IconButton(
                                    onClick = { deleteAbsensiTarget = a },
                                    modifier = Modifier.testTag("delete_absensi_${a.id}")
                                ) {
                                    Icon(Icons.Outlined.DeleteOutline, contentDescription = "Hapus absensi ${a.santriNama}", tint = StatusDanger, modifier = Modifier.size(20.dp))
                                }
                            }
                        }
                    }
                }
            }
        }
        if (canManage && scopedSantri.isNotEmpty()) {
            ExtendedFloatingActionButton(
                onClick = { showAdd = true },
                icon = { Icon(Icons.Default.Add, contentDescription = null) },
                text = { Text("Catat Absensi") },
                modifier = Modifier.align(Alignment.BottomEnd).padding(16.dp)
            )
        }
    }

    if (showAdd && scopedSantri.isNotEmpty()) {
        var selectedIdx by remember { mutableStateOf(0) }
        var sesi by remember { mutableStateOf("Subuh") }
        var status by remember { mutableStateOf("Hadir") }
        var ket by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showAdd = false },
            title = { Text(if (role == UserRole.USTAZ) "Absen Santri Kelompok Anda" else "Catat Absensi Santri") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Pilih Santri:", style = MaterialTheme.typography.labelMedium)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(scopedSantri.indices.toList()) { i ->
                            FilterChip(selected = selectedIdx == i, onClick = { selectedIdx = i }, label = { Text(scopedSantri[i].namaLengkap.split(" ").first()) })
                        }
                    }
                    Text("Sesi Kajian / Jamaah:", style = MaterialTheme.typography.labelMedium)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(listOf("Subuh", "Dhuha", "Ashar", "Maghrib", "Isya")) { s ->
                            FilterChip(selected = sesi == s, onClick = { sesi = s }, label = { Text(s) })
                        }
                    }
                    Text("Status Kehadiran:", style = MaterialTheme.typography.labelMedium)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(listOf("Hadir", "Izin", "Sakit", "Tanpa Keterangan")) { st ->
                            FilterChip(selected = status == st, onClick = { status = st }, label = { Text(st) })
                        }
                    }
                    OutlinedTextField(ket, { ket = it }, label = { Text("Keterangan (opsional)") }, singleLine = true)
                }
            },
            confirmButton = {
                Button(onClick = {
                    vm.recordAbsensi(scopedSantri[selectedIdx], Formatters.todayIso(), sesi, status, ket)
                    showAdd = false
                }) { Text("Simpan") }
            },
            dismissButton = { TextButton(onClick = { showAdd = false }) { Text("Batal") } }
        )
    }

    deleteAbsensiTarget?.let { a ->
        ConfirmDeleteDialog(
            title = "Hapus Catatan Absensi?",
            message = "Absensi ${a.santriNama} pada ${Formatters.formatShortDateId(a.tanggal)} (sesi ${a.sesi}) akan dihapus permanen.",
            confirmTag = "confirm_delete_absensi",
            onDismiss = { deleteAbsensiTarget = null },
            onConfirm = {
                vm.deleteAbsensi(a)
                deleteAbsensiTarget = null
            }
        )
    }
}

@Composable
fun PerizinanScreen(vm: MainViewModel) {
    val role by vm.currentRole.collectAsStateWithLifecycle()
    val config by vm.appConfig.collectAsStateWithLifecycle()
    val santriList by vm.santriList.collectAsStateWithLifecycle()
    val perizinanList by vm.perizinanList.collectAsStateWithLifecycle()
    val canApprove = RoleAccess.canApprovePerizinan(role)
    val linkedIds = vm.linkedSantriIdsForCurrent()
    val canRequest = !RoleAccess.isReadOnlyMonitor(role) && (role != UserRole.WALI_SANTRI || config.waliCanRequestIzin)

    val visibleItems = if (role == UserRole.WALI_SANTRI) perizinanList.filter { it.santriId in linkedIds } else perizinanList
    val requestCandidates = if (role == UserRole.WALI_SANTRI) santriList.filter { it.id in linkedIds } else santriList
    var showAdd by remember { mutableStateOf(false) }
    var deleteIzinTarget by remember { mutableStateOf<Perizinan?>(null) }
    val canDelete = RoleAccess.canDeleteData(role)

    Box(modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        LazyColumn(
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 92.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item { SectionHeader("Daftar Perizinan Santri", if (canApprove) "Setujui atau tandai santri sudah kembali" else "Riwayat pengajuan izin keluar pesantren") }
            if (visibleItems.isEmpty()) {
                item { EmptyStateCard("Belum Ada Perizinan", "Pengajuan izin santri akan tampil di sini.") }
            } else {
                items(visibleItems, key = { it.id }) { p ->
                    ElevatedCard(shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth()) {
                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                Text(p.santriNama, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                                val (bg, fg) = semanticStatusColors(p.status)
                                StatusPill(p.status, bg, fg)
                            }
                            Text("Alasan: ${p.alasan}", style = MaterialTheme.typography.bodySmall)
                            Text("Keluar: ${p.tanggalKeluar} ${p.jamKeluar} • Kembali: ${p.tanggalKembali} ${p.jamKembali}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text("Penanggung Jawab: ${p.penanggungJawab}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                            if (canApprove || canDelete) {
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                                    if (canApprove) {
                                        if (p.status == "Menunggu") {
                                            FilledTonalButton(onClick = { vm.updatePerizinanStatus(p, "Disetujui") }) { Text("Setujui") }
                                            OutlinedButton(onClick = { vm.updatePerizinanStatus(p, "Ditolak") }) { Text("Tolak", color = StatusDanger) }
                                        } else if (p.status == "Disetujui") {
                                            FilledTonalButton(onClick = { vm.updatePerizinanStatus(p, "Sudah Kembali") }) { Text("Tandai Kembali") }
                                        }
                                    }
                                    if (canDelete) {
                                        TextButton(
                                            onClick = { deleteIzinTarget = p },
                                            modifier = Modifier.testTag("delete_izin_${p.id}")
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
        }
        if (canRequest && requestCandidates.isNotEmpty()) {
            ExtendedFloatingActionButton(
                onClick = { showAdd = true },
                icon = { Icon(Icons.Default.Add, contentDescription = null) },
                text = { Text("Ajukan Izin") },
                modifier = Modifier.align(Alignment.BottomEnd).padding(16.dp)
            )
        }
    }

    if (showAdd && requestCandidates.isNotEmpty()) {
        var selectedIdx by remember { mutableStateOf(0) }
        var alasan by remember { mutableStateOf("") }
        var pj by remember { mutableStateOf("") }
        var jamKeluar by remember { mutableStateOf("08:00") }
        var jamKembali by remember { mutableStateOf("16:00") }
        AlertDialog(
            onDismissRequest = { showAdd = false },
            title = { Text("Ajukan Perizinan Santri") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(requestCandidates.indices.toList()) { i ->
                            FilterChip(selected = selectedIdx == i, onClick = { selectedIdx = i }, label = { Text(requestCandidates[i].namaLengkap.split(" ").first()) })
                        }
                    }
                    OutlinedTextField(alasan, { alasan = it }, label = { Text("Alasan Izin") }, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(pj, { pj = it }, label = { Text("Penanggung Jawab / Penjemput") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(jamKeluar, { jamKeluar = it }, label = { Text("Jam Keluar") }, singleLine = true, modifier = Modifier.weight(1f))
                        OutlinedTextField(jamKembali, { jamKembali = it }, label = { Text("Jam Kembali") }, singleLine = true, modifier = Modifier.weight(1f))
                    }
                }
            },
            confirmButton = {
                Button(enabled = alasan.isNotBlank() && pj.isNotBlank(), onClick = {
                    val today = Formatters.todayIso()
                    vm.addPerizinan(requestCandidates[selectedIdx], today, jamKeluar, today, jamKembali, alasan, pj)
                    showAdd = false
                }) { Text("Kirim Pengajuan") }
            },
            dismissButton = { TextButton(onClick = { showAdd = false }) { Text("Batal") } }
        )
    }

    deleteIzinTarget?.let { p ->
        ConfirmDeleteDialog(
            title = "Hapus Data Perizinan?",
            message = "Riwayat izin ${p.santriNama} (${p.tanggalKeluar}) akan dihapus permanen.",
            confirmTag = "confirm_delete_izin",
            onDismiss = { deleteIzinTarget = null },
            onConfirm = {
                vm.deletePerizinan(p)
                deleteIzinTarget = null
            }
        )
    }
}

@Composable
fun PembinaanScreen(vm: MainViewModel) {
    val role by vm.currentRole.collectAsStateWithLifecycle()
    if (!RoleAccess.canViewPembinaan(role)) {
        Box(modifier = Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
            EmptyStateCard(
                "Akses Terbatas",
                "Catatan kedisiplinan dan pembinaan santri hanya dapat dilihat oleh Pimpinan, Admin, dan Ustaz berwenang.",
                Icons.Outlined.Lock
            )
        }
        return
    }

    val santriList by vm.santriList.collectAsStateWithLifecycle()
    val ustazList by vm.ustazList.collectAsStateWithLifecycle()
    val items by vm.pembinaanList.collectAsStateWithLifecycle()
    val canManage = RoleAccess.canManagePembinaan(role)
    val scopedSantri = remember(santriList, ustazList, role) { vm.santriForCurrentRole(santriList, ustazList) }
    val scopedIds = remember(scopedSantri) { scopedSantri.map { it.id }.toSet() }
    val visibleItems = remember(items, role, scopedIds) {
        if (role == UserRole.USTAZ) items.filter { it.santriId in scopedIds } else items
    }
    var showAdd by remember { mutableStateOf(false) }
    var deletePembinaanTarget by remember { mutableStateOf<Pembinaan?>(null) }
    val canDelete = RoleAccess.canDeleteData(role)

    Box(modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        LazyColumn(
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 92.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item { SectionHeader("Kedisiplinan & Pembinaan", if (role == UserRole.USTAZ) "Catatan perkembangan & pembinaan kelompok kelas Anda" else "Bersifat terbatas khusus pihak berwenang") }
            if (visibleItems.isEmpty()) {
                item { EmptyStateCard("Belum Ada Catatan", "Semua santri dalam keadaan tertib.") }
            } else {
                items(visibleItems, key = { "pmb_${it.id}" }) { p ->
                    ElevatedCard(shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth()) {
                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text(p.santriNama, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                                val (bg, fg) = semanticStatusColors(p.statusPenyelesaian)
                                StatusPill(p.statusPenyelesaian, bg, fg)
                            }
                            Text("${p.jenisPelanggaran} • Tingkat ${p.tingkat}", style = MaterialTheme.typography.labelMedium, color = StatusWarning)
                            Text(p.kronologi, style = MaterialTheme.typography.bodySmall)
                            Text("Pembinaan: ${p.tindakan}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
                            if (canManage || canDelete) {
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                                    if (canManage && p.statusPenyelesaian != "Selesai") {
                                        TextButton(onClick = { vm.completePembinaan(p, "Telah dibina dan dievaluasi oleh ustaz.") }) {
                                            Text("Tandai Selesai")
                                        }
                                    }
                                    if (canDelete) {
                                        TextButton(
                                            onClick = { deletePembinaanTarget = p },
                                            modifier = Modifier.testTag("delete_pembinaan_${p.id}")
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
        }
        if (canManage && scopedSantri.isNotEmpty()) {
            ExtendedFloatingActionButton(
                onClick = { showAdd = true },
                icon = { Icon(Icons.Default.Add, contentDescription = null) },
                text = { Text("Catat Pembinaan") },
                modifier = Modifier.align(Alignment.BottomEnd).padding(16.dp)
            )
        }
    }

    if (showAdd && scopedSantri.isNotEmpty()) {
        var idx by remember { mutableStateOf(0) }
        var jenis by remember { mutableStateOf("") }
        var tingkat by remember { mutableStateOf("Ringan") }
        var kronologi by remember { mutableStateOf("") }
        var tindakan by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showAdd = false },
            title = { Text("Catat Pembinaan Santri") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(scopedSantri.indices.toList()) { i ->
                            FilterChip(selected = idx == i, onClick = { idx = i }, label = { Text(scopedSantri[i].namaLengkap.split(" ").first()) })
                        }
                    }
                    OutlinedTextField(jenis, { jenis = it }, label = { Text("Jenis Catatan / Pelanggaran") }, singleLine = true)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf("Ringan", "Sedang", "Berat").forEach { t ->
                            FilterChip(selected = tingkat == t, onClick = { tingkat = t }, label = { Text(t) })
                        }
                    }
                    OutlinedTextField(kronologi, { kronologi = it }, label = { Text("Kronologi / Perkembangan") })
                    OutlinedTextField(tindakan, { tindakan = it }, label = { Text("Tindakan Pembinaan") })
                }
            },
            confirmButton = {
                Button(enabled = jenis.isNotBlank() && tindakan.isNotBlank(), onClick = {
                    vm.addPembinaan(scopedSantri[idx], jenis, tingkat, kronologi, tindakan)
                    showAdd = false
                }) { Text("Simpan") }
            },
            dismissButton = { TextButton(onClick = { showAdd = false }) { Text("Batal") } }
        )
    }

    deletePembinaanTarget?.let { p ->
        ConfirmDeleteDialog(
            title = "Hapus Catatan Pembinaan?",
            message = "Catatan pembinaan ${p.santriNama} (${p.jenisPelanggaran}) akan dihapus permanen.",
            confirmTag = "confirm_delete_pembinaan",
            onDismiss = { deletePembinaanTarget = null },
            onConfirm = {
                vm.deletePembinaan(p)
                deletePembinaanTarget = null
            }
        )
    }
}
