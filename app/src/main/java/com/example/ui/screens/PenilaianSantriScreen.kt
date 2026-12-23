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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.model.HafalanKitab
import com.example.data.model.Kitab
import com.example.data.model.PenilaianSantri
import com.example.data.model.RoleAccess
import com.example.data.model.Santri
import com.example.data.model.UserRole
import com.example.ui.components.*
import com.example.ui.theme.*
import com.example.ui.viewmodel.MainViewModel
import com.example.util.ExportHelper
import com.example.util.Formatters

private fun computePredikat(avg: Int): String = when {
    avg >= 90 -> "Mumtaz"
    avg >= 80 -> "Jayyid Jiddan"
    avg >= 70 -> "Jayyid"
    avg >= 60 -> "Maqbul"
    else -> "Perlu Bimbingan"
}

private fun predikatColors(predikat: String): Pair<Color, Color> = when {
    predikat.startsWith("Mumtaz") -> StatusSuccessBg to StatusSuccess
    predikat.startsWith("Jayyid Jiddan") -> Emerald50 to Emerald800
    predikat.startsWith("Jayyid") -> StatusInfoBg to StatusInfo
    predikat.startsWith("Maqbul") -> StatusWarningBg to StatusWarning
    else -> StatusDangerBg to StatusDanger
}

@Composable
fun PenilaianSantriScreen(vm: MainViewModel) {
    val context = LocalContext.current
    val role by vm.currentRole.collectAsStateWithLifecycle()
    val user by vm.currentUser.collectAsStateWithLifecycle()
    val allSantri by vm.santriList.collectAsStateWithLifecycle()
    val allUstaz by vm.ustazList.collectAsStateWithLifecycle()
    val allKitab by vm.kitabList.collectAsStateWithLifecycle()
    val allHafalan by vm.hafalanList.collectAsStateWithLifecycle()
    val allPenilaian by vm.penilaianList.collectAsStateWithLifecycle()

    if (!RoleAccess.canViewPenilaian(role)) {
        Box(modifier = Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
            EmptyStateCard(
                "Akses Terbatas",
                "Penilaian santri binaan hanya dapat diakses oleh Ustaz, Admin Terpadu, Super Admin (Pengembang), Pimpinan, dan Wali Santri.",
                Icons.Outlined.Lock
            )
        }
        return
    }

    val isUstaz = role == UserRole.USTAZ
    val isWali = role == UserRole.WALI_SANTRI
    val isMonitor = RoleAccess.isReadOnlyMonitor(role)
    val canManage = RoleAccess.canManagePenilaian(role)

    val myUstaz = remember(allUstaz, user?.id) { vm.currentUstazProfile(allUstaz) }
    val scopedSantri = remember(allSantri, allUstaz, role, user?.id) {
        vm.santriForCurrentRole(allSantri, allUstaz).filter { it.status == "Aktif" }
    }
    val scopedIds = remember(scopedSantri) { scopedSantri.map { it.id }.toSet() }

    val scopedKitab = remember(allKitab, role, myUstaz) {
        if (isUstaz && myUstaz != null) {
            val own = allKitab.filter {
                it.kelompokKajian.equals(myUstaz.kelompokKajian, true) ||
                    it.ustazPengampu.contains(myUstaz.namaLengkap.split(",").first(), true)
            }
            if (own.isNotEmpty()) own else allKitab
        } else allKitab
    }

    val visibleEvaluations = remember(allPenilaian, role, scopedIds, myUstaz?.id) {
        when (role) {
            UserRole.WALI_SANTRI -> allPenilaian.filter { it.santriId in scopedIds }
            UserRole.USTAZ -> allPenilaian.filter { it.santriId in scopedIds || (myUstaz != null && it.ustazId == myUstaz.id) }
            else -> allPenilaian
        }
    }
    val visibleHafalan = remember(allHafalan, role, scopedIds) {
        when (role) {
            UserRole.WALI_SANTRI, UserRole.USTAZ -> allHafalan.filter { it.santriId in scopedIds }
            else -> allHafalan
        }
    }

    var tab by remember { mutableStateOf(0) }
    var search by remember { mutableStateOf("") }
    var filterPredikat by remember { mutableStateOf("Semua") }
    var showForm by remember { mutableStateOf(false) }
    var showAddHafalan by remember { mutableStateOf(false) }
    val canDelete = RoleAccess.canDeleteData(role)
    var editingItem by remember { mutableStateOf<PenilaianSantri?>(null) }
    var deleteTarget by remember { mutableStateOf<PenilaianSantri?>(null) }
    var deleteHafalanTarget by remember { mutableStateOf<HafalanKitab?>(null) }

    val filtered = remember(visibleEvaluations, search, filterPredikat) {
        visibleEvaluations.filter { p ->
            val matchQ = search.isBlank() ||
                p.santriNama.contains(search, true) ||
                p.periode.contains(search, true) ||
                p.ustazNama.contains(search, true) ||
                p.kitabDikaji.contains(search, true) ||
                p.kitabDihafal.contains(search, true)
            val matchP = filterPredikat == "Semua" || p.predikat == filterPredikat
            matchQ && matchP
        }
    }
    val filteredHafalan = remember(visibleHafalan, search) {
        visibleHafalan.filter { h ->
            search.isBlank() ||
                h.santriNama.contains(search, true) ||
                h.kitabNama.contains(search, true) ||
                h.babBagian.contains(search, true)
        }
    }

    val avgAll = if (visibleEvaluations.isEmpty()) 0 else visibleEvaluations.map { it.rataRata }.average().toInt()
    val unggulCount = visibleEvaluations.count { it.rataRata >= 80 }

    Box(modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        LazyColumn(
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 92.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (isMonitor) {
                item {
                    Surface(shape = RoundedCornerShape(12.dp), color = StatusInfoBg, modifier = Modifier.fillMaxWidth()) {
                        Text(
                            "Mode Kontrol Pimpinan: hanya dapat memantau penilaian & hafalan kitab santri binaan tanpa mengubah data.",
                            style = MaterialTheme.typography.labelSmall,
                            color = StatusInfo,
                            modifier = Modifier.padding(12.dp)
                        )
                    }
                }
            }
            if (isUstaz) {
                item {
                    Surface(shape = RoundedCornerShape(12.dp), color = Emerald50, modifier = Modifier.fillMaxWidth()) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(Icons.Outlined.School, contentDescription = null, tint = Emerald800, modifier = Modifier.size(18.dp))
                            Text(
                                "Kelompok Binaan: ${myUstaz?.kelompokKajian ?: "Belum ditentukan"} (${scopedSantri.size} santri aktif). Kelola penilaian, kitab dikaji, dan hafalan kitab santri binaan.",
                                style = MaterialTheme.typography.labelSmall,
                                color = Emerald900
                            )
                        }
                    }
                }
            }

            item {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    RimutStatCard(
                        "Rata-Rata Nilai",
                        if (visibleEvaluations.isEmpty()) "-" else "$avgAll",
                        if (visibleEvaluations.isEmpty()) "Belum dinilai" else "$unggulCount nilai ≥ 80",
                        Icons.Outlined.Grading,
                        Emerald700,
                        Modifier.weight(1f)
                    )
                    RimutStatCard(
                        "Hafalan Kitab",
                        visibleHafalan.size.toString(),
                        "${visibleHafalan.count { it.status == "Lancar" }} lancar",
                        Icons.Outlined.MenuBook,
                        Gold600,
                        Modifier.weight(1f)
                    )
                }
            }

            item {
                PrimaryTabRow(selectedTabIndex = tab) {
                    Tab(tab == 0, { tab = 0 }, text = { Text("Penilaian & Rapor") })
                    Tab(tab == 1, { tab = 1 }, text = { Text("Hafalan Kitab (${visibleHafalan.size})") })
                }
            }

            item { SearchBarField(search, { search = it }, if (tab == 0) "Cari santri, kitab dikaji/dihafal, atau periode..." else "Cari santri, kitab, atau bab hafalan...") }

            when (tab) {
                0 -> {
                    item {
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(listOf("Semua", "Mumtaz", "Jayyid Jiddan", "Jayyid", "Maqbul", "Perlu Bimbingan")) { pr ->
                                FilterChip(selected = filterPredikat == pr, onClick = { filterPredikat = pr }, label = { Text(pr) })
                            }
                        }
                    }

                    item {
                        SectionHeader(
                            when {
                                isWali -> "Rapor Penilaian & Hafalan Anak"
                                isUstaz -> "Penilaian Santri Binaan"
                                else -> "Rekap Penilaian Santri"
                            },
                            "Mencakup kitab yang dikaji, kitab yang dihafal, dan evaluasi 5 aspek"
                        )
                    }

                    if (filtered.isEmpty()) {
                        item {
                            EmptyStateCard(
                                "Belum Ada Penilaian",
                                if (canManage) {
                                    "Tekan tombol Nilai Santri untuk memberikan penilaian beserta kitab yang dikaji & dihafal."
                                } else {
                                    "Belum ada rapor penilaian dari ustaz pembimbing pada filter ini."
                                },
                                Icons.Outlined.Grading
                            )
                        }
                    } else {
                        items(filtered, key = { "pnl_${it.id}" }) { p ->
                            val (bg, fg) = predikatColors(p.predikat)
                            val latestSetoran = visibleHafalan.firstOrNull { it.santriId == p.santriId }
                            ElevatedCard(shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth()) {
                                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(50.dp)
                                                .clip(CircleShape)
                                                .background(bg),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Text(
                                                p.rataRata.toString(),
                                                style = MaterialTheme.typography.titleMedium,
                                                fontWeight = FontWeight.Bold,
                                                color = fg
                                            )
                                        }
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(p.santriNama, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                            Text("${p.kelas} • ${p.kelompokKajian}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                            Text("Periode: ${p.periode} • ${Formatters.formatShortDateId(p.tanggal)}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                                        }
                                        StatusPill(p.predikat, bg, fg)
                                    }

                                    // Kitab Dikaji & Kitab Dihafal
                                    if (p.kitabDikaji.isNotBlank() || p.kitabDihafal.isNotBlank() || p.capaianHafalanKitab.isNotBlank() || latestSetoran != null) {
                                        Surface(shape = RoundedCornerShape(12.dp), color = StatusInfoBg, modifier = Modifier.fillMaxWidth()) {
                                            Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                                if (p.kitabDikaji.isNotBlank()) {
                                                    Text("Kitab Dikaji: ${p.kitabDikaji}", style = MaterialTheme.typography.labelSmall, color = StatusInfo, fontWeight = FontWeight.Bold)
                                                }
                                                if (p.kitabDihafal.isNotBlank()) {
                                                    Text("Kitab Dihafal: ${p.kitabDihafal}", style = MaterialTheme.typography.labelSmall, color = Gold700, fontWeight = FontWeight.Bold)
                                                }
                                                val capaian = p.capaianHafalanKitab.ifBlank {
                                                    latestSetoran?.let { "${it.kitabNama} — ${it.babBagian} (${it.status}, nilai ${it.nilai})" }.orEmpty()
                                                }
                                                if (capaian.isNotBlank()) {
                                                    Text("Capaian Hafalan: $capaian", style = MaterialTheme.typography.bodySmall, color = InkDark)
                                                }
                                            }
                                        }
                                    }

                                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                        ScoreBarRow("Adab & Akhlak", p.nilaiAdab, Emerald700)
                                        ScoreBarRow("Ibadah & Disiplin", p.nilaiIbadah, FundZakat)
                                        ScoreBarRow("Keilmuan & Kitab", p.nilaiAkademik, FundPembangunan)
                                        ScoreBarRow("Hafalan Kitab/Qur'an", p.nilaiHafalan, Gold600)
                                        ScoreBarRow("Kebersihan & Mandiri", p.nilaiKebersihan, FundWakaf)
                                    }

                                    if (p.catatanUstaz.isNotBlank()) {
                                        Surface(shape = RoundedCornerShape(10.dp), color = Emerald50, modifier = Modifier.fillMaxWidth()) {
                                            Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                                Text("Catatan ${p.ustazNama}:", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, color = Emerald900)
                                                Text(p.catatanUstaz, style = MaterialTheme.typography.bodySmall, color = Emerald900)
                                            }
                                        }
                                    }
                                    if (p.tindakLanjut.isNotBlank()) {
                                        Surface(shape = RoundedCornerShape(10.dp), color = Gold50, modifier = Modifier.fillMaxWidth()) {
                                            Text(
                                                "Target / Tindak Lanjut: ${p.tindakLanjut}",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = Gold700,
                                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                            )
                                        }
                                    }

                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        OutlinedButton(onClick = {
                                            val msg = buildString {
                                                appendLine("*RAPOR PENILAIAN SANTRI — MY RIMUT*")
                                                appendLine("Pondok Pesantren Riyadlul Muttaqien")
                                                appendLine()
                                                appendLine("Nama Santri : ${p.santriNama} (${p.nis})")
                                                appendLine("Kelas/Kajian: ${p.kelas} / ${p.kelompokKajian}")
                                                appendLine("Periode     : ${p.periode}")
                                                appendLine("Penilai     : ${p.ustazNama}")
                                                if (p.kitabDikaji.isNotBlank()) appendLine("Kitab Dikaji: ${p.kitabDikaji}")
                                                if (p.kitabDihafal.isNotBlank()) appendLine("Kitab Dihafal: ${p.kitabDihafal}")
                                                if (p.capaianHafalanKitab.isNotBlank()) appendLine("Hafalan Kitab: ${p.capaianHafalanKitab}")
                                                appendLine()
                                                appendLine("Adab & Akhlak       : ${p.nilaiAdab}")
                                                appendLine("Ibadah & Disiplin   : ${p.nilaiIbadah}")
                                                appendLine("Keilmuan & Kitab    : ${p.nilaiAkademik}")
                                                appendLine("Hafalan Kitab/Qur'an: ${p.nilaiHafalan}")
                                                appendLine("Kebersihan & Mandiri: ${p.nilaiKebersihan}")
                                                appendLine()
                                                appendLine("Rata-Rata: ${p.rataRata} (${p.predikat})")
                                                if (p.catatanUstaz.isNotBlank()) appendLine("Catatan  : ${p.catatanUstaz}")
                                                if (p.tindakLanjut.isNotBlank()) appendLine("Target   : ${p.tindakLanjut}")
                                            }
                                            ExportHelper.shareTextWhatsAppOrChooser(context, msg, "Bagikan Rapor Santri")
                                        }) {
                                            Icon(Icons.Outlined.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                                            Spacer(Modifier.width(4.dp))
                                            Text("Bagikan WA")
                                        }
                                        if (canManage) {
                                            TextButton(onClick = { editingItem = p }) {
                                                Icon(Icons.Outlined.Edit, contentDescription = null, modifier = Modifier.size(16.dp))
                                                Spacer(Modifier.width(4.dp))
                                                Text("Edit")
                                            }
                                            TextButton(onClick = { deleteTarget = p }) {
                                                Icon(Icons.Outlined.DeleteOutline, contentDescription = null, tint = StatusDanger, modifier = Modifier.size(16.dp))
                                                Spacer(Modifier.width(2.dp))
                                                Text("Hapus", color = StatusDanger)
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
                else -> {
                    item {
                        SectionHeader(
                            "Setoran Hafalan Kitab Santri Binaan",
                            "Riwayat hafalan matan & nilai setoran dari ustaz pembimbing"
                        )
                    }
                    if (filteredHafalan.isEmpty()) {
                        item {
                            EmptyStateCard(
                                "Belum Ada Setoran Hafalan",
                                if (canManage) "Tekan tombol Catat Hafalan untuk menambahkan setoran hafalan kitab santri binaan." else "Belum ada setoran hafalan kitab.",
                                Icons.Outlined.MenuBook
                            )
                        }
                    } else {
                        items(filteredHafalan, key = { "phfl_${it.id}" }) { h ->
                            ElevatedCard(shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth()) {
                                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(h.santriNama, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                            Text("${h.kitabNama} • ${h.babBagian}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
                                        }
                                        val (bg, fg) = semanticStatusColors(h.status)
                                        StatusPill(h.status, bg, fg)
                                    }
                                    Text("Target: ${h.targetHafalan} • Hasil: ${h.hasilHafalan}", style = MaterialTheme.typography.bodySmall)
                                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                        Text("Nilai Akhir: ${h.nilai} (${h.predikat})", style = MaterialTheme.typography.labelLarge, color = Emerald800)
                                        Text(Formatters.formatShortDateId(h.tanggalSetoran), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                    Text("Pemeriksa: ${h.ustazPemeriksa}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    if (canDelete) {
                                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                                            TextButton(
                                                onClick = { deleteHafalanTarget = h },
                                                modifier = Modifier.testTag("delete_hafalan_${h.id}")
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
            }
        }

        val showFab = if (tab == 0) {
            canManage && scopedSantri.isNotEmpty()
        } else {
            canManage && scopedSantri.isNotEmpty() && scopedKitab.isNotEmpty()
        }
        if (showFab) {
            ExtendedFloatingActionButton(
                onClick = { if (tab == 0) showForm = true else showAddHafalan = true },
                icon = { Icon(Icons.Default.Add, contentDescription = null) },
                text = { Text(if (tab == 0) "Nilai Santri" else "Catat Hafalan") },
                modifier = Modifier.align(Alignment.BottomEnd).padding(16.dp).testTag("fab_nilai_santri")
            )
        }
    }

    if (showForm && scopedSantri.isNotEmpty()) {
        PenilaianFormDialog(
            initial = null,
            santriCandidates = scopedSantri,
            kitabList = scopedKitab,
            hafalanList = visibleHafalan,
            defaultUstazId = myUstaz?.id ?: 0,
            defaultUstazNama = myUstaz?.namaLengkap ?: (user?.fullName ?: "Ustaz Pembimbing"),
            onDismiss = { showForm = false },
            onSave = { item ->
                vm.addPenilaianSantri(item)
                showForm = false
            }
        )
    }

    editingItem?.let { existing ->
        PenilaianFormDialog(
            initial = existing,
            santriCandidates = scopedSantri,
            kitabList = scopedKitab,
            hafalanList = visibleHafalan,
            defaultUstazId = existing.ustazId,
            defaultUstazNama = existing.ustazNama,
            onDismiss = { editingItem = null },
            onSave = { updated ->
                vm.updatePenilaianSantri(updated)
                editingItem = null
            }
        )
    }

    if (showAddHafalan && scopedSantri.isNotEmpty() && scopedKitab.isNotEmpty()) {
        val hafalChoices = remember(scopedKitab) {
            scopedKitab.sortedByDescending { it.jenisPembelajaran.contains("Hafal") }
        }
        var sIdx by remember { mutableStateOf(0) }
        var kIdx by remember { mutableStateOf(0) }
        var bab by remember { mutableStateOf("") }
        var target by remember { mutableStateOf("10 bait") }
        var hasil by remember { mutableStateOf("Lancar") }
        var nilaiHafalan by remember { mutableStateOf(88f) }
        var status by remember { mutableStateOf("Lancar") }
        var catatan by remember { mutableStateOf("") }

        AlertDialog(
            onDismissRequest = { showAddHafalan = false },
            title = { Text("Catat Hafalan Kitab Binaan") },
            text = {
                Column(modifier = Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Santri Binaan:", style = MaterialTheme.typography.labelMedium)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(scopedSantri.indices.toList()) { i ->
                            FilterChip(sIdx == i, { sIdx = i }, label = { Text(scopedSantri[i].namaLengkap.split(" ").first()) })
                        }
                    }
                    Text("Kitab yang Dihafal:", style = MaterialTheme.typography.labelMedium)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(hafalChoices.indices.toList()) { i ->
                            FilterChip(kIdx == i, { kIdx = i }, label = { Text(hafalChoices[i].namaKitab.take(16)) })
                        }
                    }
                    OutlinedTextField(bab, { bab = it }, label = { Text("Bab / Bagian Hafalan") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(target, { target = it }, label = { Text("Target Hafalan") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(hasil, { hasil = it }, label = { Text("Hasil Setoran") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    Text("Nilai Setoran: ${nilaiHafalan.toInt()}", style = MaterialTheme.typography.labelMedium)
                    Slider(nilaiHafalan, { nilaiHafalan = it }, valueRange = 50f..100f)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(listOf("Lancar", "Sudah disetorkan", "Sedang menghafal", "Perlu pengulangan")) { st ->
                            FilterChip(status == st, { status = st }, label = { Text(st) })
                        }
                    }
                    OutlinedTextField(catatan, { catatan = it }, label = { Text("Catatan Ustaz (opsional)") }, modifier = Modifier.fillMaxWidth())
                }
            },
            confirmButton = {
                Button(enabled = bab.isNotBlank(), onClick = {
                    val v = nilaiHafalan.toInt()
                    vm.addHafalan(
                        scopedSantri[sIdx], hafalChoices[kIdx], bab.trim(), target.trim(), hasil.trim(),
                        v, v, v, v, v, status, catatan.trim()
                    )
                    showAddHafalan = false
                }) { Text("Simpan Setoran") }
            },
            dismissButton = { TextButton(onClick = { showAddHafalan = false }) { Text("Batal") } }
        )
    }

    deleteTarget?.let { target ->
        AlertDialog(
            onDismissRequest = { deleteTarget = null },
            title = { Text("Hapus Penilaian?") },
            text = { Text("Hapus penilaian ${target.santriNama} periode ${target.periode}?") },
            confirmButton = {
                Button(
                    colors = ButtonDefaults.buttonColors(containerColor = StatusDanger),
                    onClick = {
                        vm.deletePenilaianSantri(target)
                        deleteTarget = null
                    }
                ) { Text("Hapus") }
            },
            dismissButton = { TextButton(onClick = { deleteTarget = null }) { Text("Batal") } }
        )
    }

    deleteHafalanTarget?.let { h ->
        ConfirmDeleteDialog(
            title = "Hapus Setoran Hafalan?",
            message = "Setoran hafalan ${h.santriNama} (${h.kitabNama} — ${h.babBagian}) akan dihapus permanen.",
            confirmTag = "confirm_delete_hafalan",
            onDismiss = { deleteHafalanTarget = null },
            onConfirm = {
                vm.deleteHafalanKitab(h)
                deleteHafalanTarget = null
            }
        )
    }
}

@Composable
private fun ScoreBarRow(label: String, score: Int, color: Color) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Text(label, style = MaterialTheme.typography.labelSmall, modifier = Modifier.weight(0.46f), maxLines = 1)
        LinearProgressIndicator(
            progress = { (score.coerceIn(0, 100)) / 100f },
            color = color,
            trackColor = color.copy(alpha = 0.14f),
            modifier = Modifier.weight(0.42f).height(7.dp).clip(RoundedCornerShape(4.dp))
        )
        Text(
            score.toString(),
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.Bold,
            color = color,
            modifier = Modifier.weight(0.12f)
        )
    }
}

@Composable
private fun ScoreSliderField(label: String, value: Int, color: Color, onValueChange: (Int) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(0.dp)) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(label, style = MaterialTheme.typography.labelMedium)
            Text("$value", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold, color = color)
        }
        Slider(
            value = value.toFloat(),
            onValueChange = { onValueChange(it.toInt()) },
            valueRange = 0f..100f,
            steps = 99
        )
    }
}

@Composable
private fun PenilaianFormDialog(
    initial: PenilaianSantri?,
    santriCandidates: List<Santri>,
    kitabList: List<Kitab>,
    hafalanList: List<HafalanKitab>,
    defaultUstazId: Int,
    defaultUstazNama: String,
    onDismiss: () -> Unit,
    onSave: (PenilaianSantri) -> Unit
) {
    var selectedIdx by remember {
        mutableStateOf(
            if (initial != null) {
                santriCandidates.indexOfFirst { it.id == initial.santriId }.coerceAtLeast(0)
            } else 0
        )
    }
    val selectedSantri = initial?.let { null } ?: santriCandidates.getOrNull(selectedIdx)
    val kajiChoices = remember(kitabList) { kitabList.filter { it.jenisPembelajaran.contains("Dikaji") }.ifEmpty { kitabList } }
    val hafalChoices = remember(kitabList) { kitabList.filter { it.jenisPembelajaran.contains("Hafal") }.ifEmpty { kitabList } }

    var periode by remember { mutableStateOf(initial?.periode ?: "Desember 2026") }
    var kitabDikaji by remember { mutableStateOf(initial?.kitabDikaji ?: kajiChoices.firstOrNull()?.namaKitab.orEmpty()) }
    var kitabDihafal by remember { mutableStateOf(initial?.kitabDihafal ?: hafalChoices.firstOrNull()?.namaKitab.orEmpty()) }
    var capaianHafalan by remember {
        mutableStateOf(
            initial?.capaianHafalanKitab ?: selectedSantri?.let { s ->
                hafalanList.firstOrNull { it.santriId == s.id }?.let { "${it.babBagian} — ${it.targetHafalan} (${it.status})" }
            }.orEmpty()
        )
    }

    var adab by remember { mutableStateOf(initial?.nilaiAdab ?: 85) }
    var ibadah by remember { mutableStateOf(initial?.nilaiIbadah ?: 85) }
    var akademik by remember { mutableStateOf(initial?.nilaiAkademik ?: 80) }
    var hafalan by remember { mutableStateOf(initial?.nilaiHafalan ?: 80) }
    var kebersihan by remember { mutableStateOf(initial?.nilaiKebersihan ?: 82) }
    var catatan by remember { mutableStateOf(initial?.catatanUstaz ?: "") }
    var tindakLanjut by remember { mutableStateOf(initial?.tindakLanjut ?: "") }

    val avg = (adab + ibadah + akademik + hafalan + kebersihan) / 5
    val predikat = computePredikat(avg)
    val (pBg, pFg) = predikatColors(predikat)

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initial == null) "Nilai & Hafalan Santri Binaan" else "Edit Penilaian Santri") },
        text = {
            Column(modifier = Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (initial == null) {
                    Text("Pilih Santri Binaan:", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(santriCandidates.indices.toList()) { i ->
                            FilterChip(
                                selected = selectedIdx == i,
                                onClick = {
                                    selectedIdx = i
                                    val s = santriCandidates[i]
                                    hafalanList.firstOrNull { it.santriId == s.id }?.let { latest ->
                                        kitabDihafal = latest.kitabNama
                                        capaianHafalan = "${latest.babBagian} — ${latest.targetHafalan} (${latest.status})"
                                        hafalan = latest.nilai
                                    }
                                },
                                label = { Text(santriCandidates[i].namaLengkap.split(" ").first()) }
                            )
                        }
                    }
                } else {
                    Text("Santri: ${initial.santriNama} (${initial.kelas})", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                }

                OutlinedTextField(periode, { periode = it }, label = { Text("Periode Penilaian (mis. Desember 2026)") }, singleLine = true, modifier = Modifier.fillMaxWidth())

                // Kitab Dikaji picker + custom input
                Text("Kitab yang Dikaji:", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                if (kajiChoices.isNotEmpty()) {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(kajiChoices) { k ->
                            FilterChip(
                                selected = kitabDikaji == k.namaKitab,
                                onClick = { kitabDikaji = k.namaKitab },
                                label = { Text(k.namaKitab.take(18)) }
                            )
                        }
                    }
                }
                OutlinedTextField(kitabDikaji, { kitabDikaji = it }, label = { Text("Nama Kitab Dikaji") }, singleLine = true, modifier = Modifier.fillMaxWidth())

                // Kitab Dihafal picker + custom input
                Text("Kitab yang Dihafal:", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                if (hafalChoices.isNotEmpty()) {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(hafalChoices) { k ->
                            FilterChip(
                                selected = kitabDihafal == k.namaKitab,
                                onClick = { kitabDihafal = k.namaKitab },
                                label = { Text(k.namaKitab.take(18)) }
                            )
                        }
                    }
                }
                OutlinedTextField(kitabDihafal, { kitabDihafal = it }, label = { Text("Nama Kitab Dihafal") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(capaianHafalan, { capaianHafalan = it }, label = { Text("Capaian / Bab Hafalan Kitab") }, singleLine = true, modifier = Modifier.fillMaxWidth())

                Surface(shape = RoundedCornerShape(12.dp), color = pBg, modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Rata-Rata: $avg / 100", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = pFg)
                        StatusPill(predikat, pBg, pFg)
                    }
                }

                ScoreSliderField("Adab & Akhlak", adab, Emerald700) { adab = it }
                ScoreSliderField("Ibadah & Disiplin", ibadah, FundZakat) { ibadah = it }
                ScoreSliderField("Keilmuan & Kitab", akademik, FundPembangunan) { akademik = it }
                ScoreSliderField("Hafalan Kitab / Qur'an", hafalan, Gold600) { hafalan = it }
                ScoreSliderField("Kebersihan & Mandiri", kebersihan, FundWakaf) { kebersihan = it }

                OutlinedTextField(catatan, { catatan = it }, label = { Text("Catatan / Evaluasi Ustaz") }, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(tindakLanjut, { tindakLanjut = it }, label = { Text("Target / Tindak Lanjut (opsional)") }, modifier = Modifier.fillMaxWidth())
            }
        },
        confirmButton = {
            Button(
                enabled = periode.isNotBlank() && (initial != null || santriCandidates.isNotEmpty()),
                onClick = {
                    val saved = if (initial != null) {
                        initial.copy(
                            periode = periode.trim(),
                            kitabDikaji = kitabDikaji.trim(),
                            kitabDihafal = kitabDihafal.trim(),
                            capaianHafalanKitab = capaianHafalan.trim(),
                            nilaiAdab = adab,
                            nilaiIbadah = ibadah,
                            nilaiAkademik = akademik,
                            nilaiHafalan = hafalan,
                            nilaiKebersihan = kebersihan,
                            rataRata = avg,
                            predikat = predikat,
                            catatanUstaz = catatan.trim(),
                            tindakLanjut = tindakLanjut.trim()
                        )
                    } else {
                        val s = santriCandidates[selectedIdx]
                        PenilaianSantri(
                            santriId = s.id,
                            santriNama = s.namaLengkap,
                            nis = s.nis,
                            kelas = s.kelas,
                            kelompokKajian = s.kelompokKajian,
                            ustazId = if (defaultUstazId > 0) defaultUstazId else s.ustazPengampuId,
                            ustazNama = defaultUstazNama,
                            periode = periode.trim(),
                            tanggal = Formatters.todayIso(),
                            kitabDikaji = kitabDikaji.trim(),
                            kitabDihafal = kitabDihafal.trim(),
                            capaianHafalanKitab = capaianHafalan.trim(),
                            nilaiAdab = adab,
                            nilaiIbadah = ibadah,
                            nilaiAkademik = akademik,
                            nilaiHafalan = hafalan,
                            nilaiKebersihan = kebersihan,
                            rataRata = avg,
                            predikat = predikat,
                            catatanUstaz = catatan.trim(),
                            tindakLanjut = tindakLanjut.trim()
                        )
                    }
                    onSave(saved)
                },
                modifier = Modifier.testTag("submit_penilaian_santri")
            ) { Text("Simpan Penilaian") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Batal") } }
    )
}
