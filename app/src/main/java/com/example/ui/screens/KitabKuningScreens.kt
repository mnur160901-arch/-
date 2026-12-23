package com.example.ui.screens

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.data.model.HafalanKitab
import com.example.data.model.Kitab
import com.example.data.model.MateriKajian
import com.example.data.model.RoleAccess
import com.example.data.model.UserRole
import com.example.ui.components.*
import com.example.ui.theme.*
import com.example.ui.viewmodel.MainViewModel
import com.example.util.Formatters

fun jenisKitabColors(jenis: String): Pair<Color, Color> = when (jenis) {
    "Dihafal" -> Gold50 to Gold700
    "Dikaji" -> StatusInfoBg to StatusInfo
    else -> Emerald50 to Emerald800
}

@Composable
fun KitabKuningScreen(vm: MainViewModel) {
    val user by vm.currentUser.collectAsStateWithLifecycle()
    val role by vm.currentRole.collectAsStateWithLifecycle()
    val kitabList by vm.kitabList.collectAsStateWithLifecycle()
    val materiList by vm.materiList.collectAsStateWithLifecycle()
    val hafalanList by vm.hafalanList.collectAsStateWithLifecycle()
    val santriList by vm.santriList.collectAsStateWithLifecycle()
    val ustazList by vm.ustazList.collectAsStateWithLifecycle()
    val canManageKitab = RoleAccess.canManageKitab(role)
    val canManageMateri = RoleAccess.canManageMateriAndHafalan(role)
    val linkedIds = vm.linkedSantriIdsForCurrent()

    val scopedSantri = remember(santriList, ustazList, role) { vm.santriForCurrentRole(santriList, ustazList) }
    val scopedSantriIds = remember(scopedSantri) { scopedSantri.map { it.id }.toSet() }
    val uProfile = remember(ustazList, role) { vm.currentUstazProfile(ustazList) }

    var tab by remember { mutableStateOf(0) }
    var jenisFilter by remember { mutableStateOf("Semua") }
    var bidangFilter by remember { mutableStateOf("Semua") }
    var showAddKitab by remember { mutableStateOf(false) }
    var showAddMateri by remember { mutableStateOf(false) }
    var showAddHafalan by remember { mutableStateOf(false) }
    var deleteKitabTarget by remember { mutableStateOf<Kitab?>(null) }
    var deleteMateriTarget by remember { mutableStateOf<MateriKajian?>(null) }
    var deleteHafalanTarget by remember { mutableStateOf<HafalanKitab?>(null) }
    val canDelete = RoleAccess.canDeleteData(role)

    val bidangOptions = listOf("Semua", "Fiqih", "Nahwu", "Sharaf", "Akhlak", "Tauhid", "Tafsir", "Hadis", "Tasawuf", "Ushul Fiqih", "Balaghah")
    val jenisOptions = listOf("Semua", "Dikaji", "Dihafal", "Dikaji & Dihafal")

    val visibleKitab = remember(kitabList, role, uProfile) {
        if (role == UserRole.USTAZ && uProfile != null) {
            kitabList.filter {
                it.kelompokKajian.equals(uProfile.kelompokKajian, ignoreCase = true) ||
                    it.ustazPengampu.contains(uProfile.namaLengkap.split(",").first(), true)
            }
        } else kitabList
    }
    val visibleKitabIds = remember(visibleKitab) { visibleKitab.map { it.id }.toSet() }
    val visibleMateri = remember(materiList, role, visibleKitabIds) {
        if (role == UserRole.USTAZ) materiList.filter { it.kitabId in visibleKitabIds } else materiList
    }
    val visibleHafalan = remember(hafalanList, role, linkedIds, scopedSantriIds) {
        when (role) {
            UserRole.WALI_SANTRI -> hafalanList.filter { it.santriId in linkedIds }
            UserRole.USTAZ -> hafalanList.filter { it.santriId in scopedSantriIds }
            else -> hafalanList
        }
    }

    Box(modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        LazyColumn(
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 92.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Hero Banner
            item {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(140.dp)
                        .clip(RoundedCornerShape(20.dp))
                ) {
                    Image(
                        painter = painterResource(id = R.drawable.img_kitab_kuning),
                        contentDescription = "Kajian Kitab Kuning",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(Brush.horizontalGradient(listOf(Emerald950.copy(0.88f), Emerald900.copy(0.35f))))
                    )
                    Column(
                        modifier = Modifier.align(Alignment.CenterStart).padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text("KURIKULUM UTAMA PESANTREN", style = MaterialTheme.typography.labelSmall, color = Gold200)
                        Text("Kajian & Hafalan Kitab", style = MaterialTheme.typography.headlineLarge, color = PureWhite)
                        val dikajiCount = visibleKitab.count { it.jenisPembelajaran == "Dikaji" || it.jenisPembelajaran == "Dikaji & Dihafal" }
                        val dihafalCount = visibleKitab.count { it.jenisPembelajaran == "Dihafal" || it.jenisPembelajaran == "Dikaji & Dihafal" }
                        Text("$dikajiCount dikaji • $dihafalCount dihafal • ${visibleHafalan.size} setoran santri", style = MaterialTheme.typography.bodySmall, color = Emerald100)
                    }
                }
            }

            if (role == UserRole.USTAZ) {
                item {
                    Surface(shape = RoundedCornerShape(12.dp), color = Emerald50, modifier = Modifier.fillMaxWidth()) {
                        Text(
                            "Kelompok ${uProfile?.kelompokKajian ?: "Anda"}: Anda dapat memasukkan kitab yang dikaji, kitab yang dihafal, materi kajian, serta setoran hafalan santri binaan.",
                            style = MaterialTheme.typography.labelSmall,
                            color = Emerald900,
                            modifier = Modifier.padding(12.dp)
                        )
                    }
                }
            }

            item {
                PrimaryTabRow(selectedTabIndex = tab) {
                    Tab(selected = tab == 0, onClick = { tab = 0 }, text = { Text("Data Kitab") })
                    Tab(selected = tab == 1, onClick = { tab = 1 }, text = { Text("Materi") })
                    Tab(selected = tab == 2, onClick = { tab = 2 }, text = { Text("Hafalan Santri") })
                }
            }

            when (tab) {
                0 -> {
                    item {
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            items(jenisOptions) { j ->
                                FilterChip(selected = jenisFilter == j, onClick = { jenisFilter = j }, label = { Text(j) })
                            }
                        }
                    }
                    item {
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            items(bidangOptions) { b ->
                                FilterChip(selected = bidangFilter == b, onClick = { bidangFilter = b }, label = { Text(b) })
                            }
                        }
                    }
                    val filteredKitab = visibleKitab.filter {
                        (jenisFilter == "Semua" || it.jenisPembelajaran == jenisFilter) &&
                            (bidangFilter == "Semua" || it.bidang == bidangFilter)
                    }
                    if (filteredKitab.isEmpty()) {
                        item {
                            EmptyStateCard(
                                "Belum Ada Kitab",
                                if (canManageKitab) "Tekan Tambah Kitab untuk memasukkan kitab yang dikaji atau dihafal kelompok Anda." else "Belum ada kitab pada filter ini."
                            )
                        }
                    } else {
                        items(filteredKitab, key = { "ktb_${it.id}" }) { k ->
                            val (jBg, jFg) = jenisKitabColors(k.jenisPembelajaran)
                            ElevatedCard(shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth()) {
                                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                        Text(k.namaKitab, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                                        StatusPill(k.jenisPembelajaran, jBg, jFg)
                                    }
                                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                                        StatusPill(k.bidang, Gold50, Gold700)
                                        Text("Tingkat ${k.tingkatan}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                    Text("Pengarang: ${k.pengarang.ifBlank { "-" }}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    Text("Pengampu: ${k.ustazPengampu}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                                    Text("${k.kelompokKajian} • Jadwal: ${k.jadwal}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    if (canDelete) {
                                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                                            TextButton(
                                                onClick = { deleteKitabTarget = k },
                                                modifier = Modifier.testTag("delete_kitab_${k.id}")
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
                1 -> {
                    if (visibleMateri.isEmpty()) {
                        item { EmptyStateCard("Belum Ada Materi", "Tambahkan materi kajian kitab yang sedang diajarkan.") }
                    } else {
                        items(visibleMateri, key = { "mtr_${it.id}" }) { m ->
                            ElevatedCard(shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth()) {
                                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                        Text(m.kitabNama, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
                                        Text("${m.progresPersen}%", style = MaterialTheme.typography.labelMedium, color = Emerald700, fontWeight = FontWeight.Bold)
                                    }
                                    Text("${m.bab} — ${m.judulMateri}", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                    Text("${m.halaman} • ${m.baitBagian}", style = MaterialTheme.typography.labelSmall, color = Gold700)
                                    Text(m.ringkasan, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    Text("Pengajar: ${m.ustazNama} • ${Formatters.formatShortDateId(m.tanggal)}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    LinearProgressIndicator(
                                        progress = { (m.progresPersen / 100f).coerceIn(0f, 1f) },
                                        modifier = Modifier.fillMaxWidth().height(7.dp).clip(RoundedCornerShape(8.dp)),
                                        color = Emerald700,
                                        trackColor = Emerald100
                                    )
                                    if (canDelete) {
                                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                                            TextButton(
                                                onClick = { deleteMateriTarget = m },
                                                modifier = Modifier.testTag("delete_materi_${m.id}")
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
                2 -> {
                    if (visibleHafalan.isEmpty()) {
                        item { EmptyStateCard("Belum Ada Setoran Hafalan", "Setoran hafalan matan kitab kuning santri binaan akan muncul di sini.") }
                    } else {
                        items(visibleHafalan, key = { "hfl_${it.id}" }) { h ->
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
                                    Text(
                                        "Kelancaran ${h.kelancaran} | Bacaan ${h.ketepatanBacaan} | Matan ${h.ketepatanMatan} | Faham ${h.pemahaman} | Jelaskan ${h.kemampuanMenjelaskan}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    if (canDelete) {
                                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                                            TextButton(
                                                onClick = { deleteHafalanTarget = h },
                                                modifier = Modifier.testTag("delete_hafalan_${h.id}")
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
        }

        val showFab = when (tab) {
            0 -> canManageKitab
            1 -> canManageMateri && visibleKitab.isNotEmpty()
            else -> canManageMateri && scopedSantri.isNotEmpty() && visibleKitab.isNotEmpty()
        }
        if (showFab) {
            ExtendedFloatingActionButton(
                onClick = {
                    when (tab) {
                        0 -> showAddKitab = true
                        1 -> showAddMateri = true
                        else -> showAddHafalan = true
                    }
                },
                icon = { Icon(Icons.Default.Add, contentDescription = null) },
                text = { Text(when (tab) { 0 -> "Tambah Kitab"; 1 -> "Tambah Materi"; else -> "Catat Setoran" }) },
                modifier = Modifier.align(Alignment.BottomEnd).padding(16.dp).testTag("fab_kitab_kuning")
            )
        }
    }

    deleteKitabTarget?.let { k ->
        ConfirmDeleteDialog(
            title = "Hapus Data Kitab?",
            message = "Kitab \"${k.namaKitab}\" (${k.kelompokKajian}) akan dihapus permanen.",
            confirmTag = "confirm_delete_kitab",
            onDismiss = { deleteKitabTarget = null },
            onConfirm = { vm.deleteKitab(k); deleteKitabTarget = null }
        )
    }
    deleteMateriTarget?.let { m ->
        ConfirmDeleteDialog(
            title = "Hapus Materi Kajian?",
            message = "Materi \"${m.judulMateri}\" pada kitab ${m.kitabNama} akan dihapus permanen.",
            confirmTag = "confirm_delete_materi",
            onDismiss = { deleteMateriTarget = null },
            onConfirm = { vm.deleteMateriKajian(m); deleteMateriTarget = null }
        )
    }
    deleteHafalanTarget?.let { h ->
        ConfirmDeleteDialog(
            title = "Hapus Setoran Hafalan?",
            message = "Setoran hafalan ${h.santriNama} (${h.kitabNama}) akan dihapus permanen.",
            confirmTag = "confirm_delete_hafalan",
            onDismiss = { deleteHafalanTarget = null },
            onConfirm = { vm.deleteHafalanKitab(h); deleteHafalanTarget = null }
        )
    }

    if (showAddKitab) {
        var nama by remember { mutableStateOf("") }
        var pengarang by remember { mutableStateOf("") }
        var jenisPembelajaran by remember { mutableStateOf("Dikaji") }
        var bidang by remember { mutableStateOf("Fiqih") }
        var tingkat by remember { mutableStateOf("Ula") }
        var ustaz by remember { mutableStateOf(uProfile?.namaLengkap ?: user?.fullName ?: "Ust. Abdul Halim, Lc.") }
        var kelompok by remember { mutableStateOf(uProfile?.kelompokKajian ?: "Halaqoh Riyadlul Muttaqien") }
        var jadwal by remember { mutableStateOf("Senin & Kamis, 06:00") }
        AlertDialog(
            onDismissRequest = { showAddKitab = false },
            title = { Text("Input Kitab Dikaji / Dihafal") },
            text = {
                Column(modifier = Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Kategori Pembelajaran:", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(listOf("Dikaji", "Dihafal", "Dikaji & Dihafal")) { jp ->
                            FilterChip(jenisPembelajaran == jp, { jenisPembelajaran = jp }, label = { Text(jp) })
                        }
                    }
                    OutlinedTextField(nama, { nama = it }, label = { Text("Nama Kitab") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(pengarang, { pengarang = it }, label = { Text("Pengarang / Muallif") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    Text("Bidang Keilmuan:", style = MaterialTheme.typography.labelMedium)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(bidangOptions.drop(1)) { b -> FilterChip(bidang == b, { bidang = b }, label = { Text(b) }) }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf("Ula", "Wustha", "Ulya").forEach { t -> FilterChip(tingkat == t, { tingkat = t }, label = { Text(t) }) }
                    }
                    OutlinedTextField(kelompok, { kelompok = it }, label = { Text("Kelompok Kajian / Kelas") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(ustaz, { ustaz = it }, label = { Text("Ustaz Pengampu") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(jadwal, { jadwal = it }, label = { Text("Jadwal Kajian / Setoran") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                }
            },
            confirmButton = {
                Button(enabled = nama.isNotBlank(), onClick = {
                    vm.addKitab(
                        nama = nama.trim(),
                        pengarang = pengarang.trim(),
                        bidang = bidang,
                        tingkatan = tingkat,
                        ustaz = ustaz.trim(),
                        kelompok = kelompok.trim(),
                        jadwal = jadwal.trim(),
                        jenisPembelajaran = jenisPembelajaran
                    )
                    showAddKitab = false
                }, modifier = Modifier.testTag("submit_tambah_kitab")) { Text("Simpan") }
            },
            dismissButton = { TextButton(onClick = { showAddKitab = false }) { Text("Batal") } }
        )
    }

    if (showAddMateri && visibleKitab.isNotEmpty()) {
        var kIdx by remember { mutableStateOf(0) }
        var bab by remember { mutableStateOf("") }
        var judul by remember { mutableStateOf("") }
        var halaman by remember { mutableStateOf("Hal. 1–5") }
        var bait by remember { mutableStateOf("") }
        var ringkasan by remember { mutableStateOf("") }
        var progres by remember { mutableStateOf(50f) }
        AlertDialog(
            onDismissRequest = { showAddMateri = false },
            title = { Text("Tambah Materi Kajian") },
            text = {
                Column(modifier = Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(visibleKitab.indices.toList()) { i -> FilterChip(kIdx == i, { kIdx = i }, label = { Text(visibleKitab[i].namaKitab.take(16)) }) }
                    }
                    OutlinedTextField(bab, { bab = it }, label = { Text("Bab") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(judul, { judul = it }, label = { Text("Judul Materi") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(halaman, { halaman = it }, label = { Text("Halaman") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(bait, { bait = it }, label = { Text("Bait / Bagian Kitab") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(ringkasan, { ringkasan = it }, label = { Text("Ringkasan Materi") }, modifier = Modifier.fillMaxWidth())
                    Text("Progres Pembelajaran: ${progres.toInt()}%", style = MaterialTheme.typography.labelMedium)
                    Slider(value = progres, onValueChange = { progres = it }, valueRange = 0f..100f)
                }
            },
            confirmButton = {
                Button(enabled = judul.isNotBlank(), onClick = {
                    vm.addMateri(visibleKitab[kIdx], bab, judul, halaman, bait, ringkasan, progres.toInt())
                    showAddMateri = false
                }) { Text("Simpan") }
            },
            dismissButton = { TextButton(onClick = { showAddMateri = false }) { Text("Batal") } }
        )
    }

    if (showAddHafalan && scopedSantri.isNotEmpty() && visibleKitab.isNotEmpty()) {
        var sIdx by remember { mutableStateOf(0) }
        val hafalChoices = remember(visibleKitab) {
            visibleKitab.sortedByDescending { it.jenisPembelajaran.contains("Hafal") }
        }
        var kIdx by remember { mutableStateOf(0) }
        var bab by remember { mutableStateOf("") }
        var target by remember { mutableStateOf("10 bait") }
        var hasil by remember { mutableStateOf("Lancar") }
        var kelancaran by remember { mutableStateOf(88f) }
        var bacaan by remember { mutableStateOf(85f) }
        var matan by remember { mutableStateOf(86f) }
        var pemahaman by remember { mutableStateOf(84f) }
        var menjelaskan by remember { mutableStateOf(85f) }
        var status by remember { mutableStateOf("Lancar") }
        AlertDialog(
            onDismissRequest = { showAddHafalan = false },
            title = { Text("Catat Setoran Hafalan Kitab") },
            text = {
                Column(modifier = Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Santri Binaan:", style = MaterialTheme.typography.labelMedium)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(scopedSantri.indices.toList()) { i -> FilterChip(sIdx == i, { sIdx = i }, label = { Text(scopedSantri[i].namaLengkap.split(" ").first()) }) }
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
                    Text("Kelancaran: ${kelancaran.toInt()}", style = MaterialTheme.typography.labelSmall)
                    Slider(kelancaran, { kelancaran = it }, valueRange = 50f..100f)
                    Text("Ketepatan Bacaan: ${bacaan.toInt()}", style = MaterialTheme.typography.labelSmall)
                    Slider(bacaan, { bacaan = it }, valueRange = 50f..100f)
                    Text("Ketepatan Matan: ${matan.toInt()}", style = MaterialTheme.typography.labelSmall)
                    Slider(matan, { matan = it }, valueRange = 50f..100f)
                    Text("Pemahaman: ${pemahaman.toInt()}", style = MaterialTheme.typography.labelSmall)
                    Slider(pemahaman, { pemahaman = it }, valueRange = 50f..100f)
                    Text("Kemampuan Menjelaskan: ${menjelaskan.toInt()}", style = MaterialTheme.typography.labelSmall)
                    Slider(menjelaskan, { menjelaskan = it }, valueRange = 50f..100f)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(listOf("Lancar", "Sudah disetorkan", "Sedang menghafal", "Perlu pengulangan")) { st ->
                            FilterChip(status == st, { status = st }, label = { Text(st) })
                        }
                    }
                }
            },
            confirmButton = {
                Button(enabled = bab.isNotBlank(), onClick = {
                    vm.addHafalan(
                        scopedSantri[sIdx], hafalChoices[kIdx], bab, target, hasil,
                        kelancaran.toInt(), bacaan.toInt(), matan.toInt(), pemahaman.toInt(), menjelaskan.toInt(),
                        status, ""
                    )
                    showAddHafalan = false
                }) { Text("Simpan Nilai") }
            },
            dismissButton = { TextButton(onClick = { showAddHafalan = false }) { Text("Batal") } }
        )
    }
}
