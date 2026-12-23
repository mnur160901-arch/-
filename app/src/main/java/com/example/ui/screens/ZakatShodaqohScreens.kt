package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.model.Mustahik
import com.example.data.model.RoleAccess
import com.example.data.model.ShodaqohReceipt
import com.example.data.model.ZakatDistribution
import com.example.data.model.ZakatReceipt
import com.example.ui.components.*
import com.example.ui.theme.*
import com.example.ui.viewmodel.MainViewModel
import com.example.ui.viewmodel.ReceiptPreviewData
import com.example.util.Formatters

@Composable
fun ZakatScreen(vm: MainViewModel) {
    val role by vm.currentRole.collectAsStateWithLifecycle()
    val receipts by vm.zakatReceipts.collectAsStateWithLifecycle()
    val mustahik by vm.mustahikList.collectAsStateWithLifecycle()
    val distributions by vm.zakatDistributions.collectAsStateWithLifecycle()
    val canManage = RoleAccess.canManageZakat(role)

    val totalMasuk = receipts.sumOf { it.nominal }
    val totalKeluar = distributions.sumOf { it.nominal }
    val saldo = totalMasuk - totalKeluar

    var tab by remember { mutableStateOf(0) }
    var showAddReceipt by remember { mutableStateOf(false) }
    var showAddMustahik by remember { mutableStateOf(false) }
    var showAddDist by remember { mutableStateOf(false) }
    var deleteReceiptTarget by remember { mutableStateOf<ZakatReceipt?>(null) }
    var deleteMustahikTarget by remember { mutableStateOf<Mustahik?>(null) }
    var deleteDistTarget by remember { mutableStateOf<ZakatDistribution?>(null) }
    val canDelete = RoleAccess.canDeleteData(role)

    val asnafList = listOf("Fakir", "Miskin", "Amil", "Mualaf", "Riqab", "Gharimin", "Fisabilillah", "Ibnu Sabil")

    Box(modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        LazyColumn(
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 92.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                Surface(shape = RoundedCornerShape(12.dp), color = FundZakat.copy(alpha = 0.12f), modifier = Modifier.fillMaxWidth()) {
                    Text("Pembukuan Khusus Zakat (Maal, Fitrah & Fidyah) — Terpisah mutlak dari kas operasional.", style = MaterialTheme.typography.labelSmall, color = FundZakat, modifier = Modifier.padding(12.dp))
                }
            }
            item {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    RimutStatCard("Terkumpul", Formatters.formatRupiahCompact(totalMasuk), "${receipts.size} muzaki", Icons.Outlined.VolunteerActivism, FundZakat, Modifier.weight(1f))
                    RimutStatCard("Saldo Zakat", Formatters.formatRupiahCompact(saldo), "Tersalur ${Formatters.formatRupiahCompact(totalKeluar)}", Icons.Outlined.Savings, Emerald700, Modifier.weight(1f))
                }
            }
            item {
                PrimaryTabRow(selectedTabIndex = tab) {
                    Tab(tab == 0, { tab = 0 }, text = { Text("Penerimaan") })
                    Tab(tab == 1, { tab = 1 }, text = { Text("Mustahik") })
                    Tab(tab == 2, { tab = 2 }, text = { Text("Penyaluran") })
                }
            }

            when (tab) {
                0 -> items(receipts, key = { it.id }) { r ->
                    ElevatedCard(shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth()) {
                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text(r.namaMuzaki, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                Text(Formatters.formatRupiah(r.nominal), style = MaterialTheme.typography.titleSmall, color = FundZakat, fontWeight = FontWeight.Bold)
                            }
                            Text("${r.kategoriUtama} • ${r.jenisZakat} (${r.bentuk})", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
                            Text("${r.nomorTransaksi} • ${Formatters.formatShortDateId(r.tanggal)} • ${r.metode}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                TextButton(onClick = {
                                    vm.showReceipt(ReceiptPreviewData("Kuitansi Penerimaan ${r.kategoriUtama}", r.nomorTransaksi, r.namaMuzaki, Formatters.formatDateId(r.tanggal), r.nominal, r.jenisZakat, r.metode, r.petugas, r.catatan))
                                }, contentPadding = PaddingValues(0.dp)) { Text("Lihat & Bagikan Kuitansi") }
                                if (canDelete) {
                                    TextButton(onClick = { deleteReceiptTarget = r }, modifier = Modifier.testTag("delete_zakat_${r.id}")) {
                                        Icon(Icons.Outlined.DeleteOutline, contentDescription = null, tint = StatusDanger, modifier = Modifier.size(18.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text("Hapus", color = StatusDanger)
                                    }
                                }
                            }
                        }
                    }
                }
                1 -> items(mustahik, key = { "mst_${it.id}" }) { m ->
                    ElevatedCard(shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth()) {
                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                Text(m.nama, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                StatusPill(m.asnaf, Gold50, Gold700)
                            }
                            Text(m.alamat, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text(m.kondisi, style = MaterialTheme.typography.labelSmall)
                            if (canDelete) {
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                                    TextButton(onClick = { deleteMustahikTarget = m }, modifier = Modifier.testTag("delete_mustahik_${m.id}")) {
                                        Icon(Icons.Outlined.DeleteOutline, contentDescription = null, tint = StatusDanger, modifier = Modifier.size(18.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text("Hapus", color = StatusDanger)
                                    }
                                }
                            }
                        }
                    }
                }
                2 -> items(distributions, key = { "zdist_${it.id}" }) { d ->
                    ElevatedCard(shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth()) {
                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text(d.penerimaNama, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                Text(Formatters.formatRupiah(d.nominal), style = MaterialTheme.typography.titleSmall, color = StatusDanger, fontWeight = FontWeight.Bold)
                            }
                            Text("Asnaf ${d.asnaf} • ${d.jenisZakat}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
                            Text("${d.tujuan} • ${Formatters.formatShortDateId(d.tanggal)}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            if (canDelete) {
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                                    TextButton(onClick = { deleteDistTarget = d }, modifier = Modifier.testTag("delete_zdist_${d.id}")) {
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
                onClick = { when (tab) { 0 -> showAddReceipt = true; 1 -> showAddMustahik = true; else -> showAddDist = true } },
                icon = { Icon(Icons.Default.Add, contentDescription = null) },
                text = { Text(when (tab) { 0 -> "Terima Zakat"; 1 -> "Data Mustahik"; else -> "Salurkan" }) },
                modifier = Modifier.align(Alignment.BottomEnd).padding(16.dp)
            )
        }
    }

    if (showAddReceipt) {
        var nama by remember { mutableStateOf("") }
        var hp by remember { mutableStateOf("") }
        var kat by remember { mutableStateOf("Zakat Maal") }
        var jenis by remember { mutableStateOf("Zakat Penghasilan/Profesi") }
        var nominalStr by remember { mutableStateOf("") }
        var metode by remember { mutableStateOf("Transfer") }
        var cat by remember { mutableStateOf("") }
        val jenisList = listOf("Zakat Penghasilan/Profesi", "Zakat Emas", "Zakat Perak", "Zakat Uang & Tabungan", "Zakat Perdagangan", "Zakat Pertanian", "Zakat Fitrah", "Fidyah")
        AlertDialog(
            onDismissRequest = { showAddReceipt = false },
            title = { Text("Catat Penerimaan Zakat") },
            text = {
                Column(modifier = Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(nama, { nama = it }, label = { Text("Nama Muzaki") }, singleLine = true)
                    OutlinedTextField(hp, { hp = it }, label = { Text("No. HP") }, singleLine = true)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(listOf("Zakat Maal", "Zakat Fitrah", "Fidyah")) { k -> FilterChip(kat == k, { kat = k }, label = { Text(k) }) }
                    }
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(jenisList) { j -> FilterChip(jenis == j, { jenis = j }, label = { Text(j) }) }
                    }
                    OutlinedTextField(nominalStr, { nominalStr = it.filter { ch -> ch.isDigit() } }, label = { Text("Nominal (Rp)") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), singleLine = true)
                    OutlinedTextField(cat, { cat = it }, label = { Text("Catatan") })
                }
            },
            confirmButton = {
                val nom = nominalStr.toLongOrNull() ?: 0L
                Button(enabled = nama.isNotBlank() && nom > 0L, onClick = {
                    vm.addZakatReceipt(nama, hp, kat, jenis, "Uang", nom, metode, cat)
                    showAddReceipt = false
                }) { Text("Simpan & Kuitansi") }
            },
            dismissButton = { TextButton(onClick = { showAddReceipt = false }) { Text("Batal") } }
        )
    }

    if (showAddMustahik) {
        var nama by remember { mutableStateOf("") }
        var alamat by remember { mutableStateOf("") }
        var hp by remember { mutableStateOf("") }
        var asnaf by remember { mutableStateOf("Fakir") }
        var kondisi by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showAddMustahik = false },
            title = { Text("Tambah Data Mustahik") },
            text = {
                Column(modifier = Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(nama, { nama = it }, label = { Text("Nama Mustahik") }, singleLine = true)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(asnafList) { a -> FilterChip(asnaf == a, { asnaf = a }, label = { Text(a) }) }
                    }
                    OutlinedTextField(alamat, { alamat = it }, label = { Text("Alamat") })
                    OutlinedTextField(hp, { hp = it }, label = { Text("No. HP") }, singleLine = true)
                    OutlinedTextField(kondisi, { kondisi = it }, label = { Text("Kondisi Kelayakan") })
                }
            },
            confirmButton = {
                Button(enabled = nama.isNotBlank(), onClick = {
                    vm.addMustahik(nama, alamat, hp, asnaf, kondisi)
                    showAddMustahik = false
                }) { Text("Simpan") }
            },
            dismissButton = { TextButton(onClick = { showAddMustahik = false }) { Text("Batal") } }
        )
    }

    if (showAddDist) {
        var penerima by remember { mutableStateOf(mustahik.firstOrNull()?.nama ?: "") }
        var asnaf by remember { mutableStateOf(mustahik.firstOrNull()?.asnaf ?: "Fakir") }
        var nominalStr by remember { mutableStateOf("") }
        var tujuan by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showAddDist = false },
            title = { Text("Catat Penyaluran Zakat") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(penerima, { penerima = it }, label = { Text("Nama Penerima") }, singleLine = true)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(asnafList) { a -> FilterChip(asnaf == a, { asnaf = a }, label = { Text(a) }) }
                    }
                    OutlinedTextField(nominalStr, { nominalStr = it.filter { ch -> ch.isDigit() } }, label = { Text("Nominal (Rp)") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), singleLine = true)
                    OutlinedTextField(tujuan, { tujuan = it }, label = { Text("Tujuan Penyaluran") })
                }
            },
            confirmButton = {
                val nom = nominalStr.toLongOrNull() ?: 0L
                Button(enabled = penerima.isNotBlank() && nom > 0L, onClick = {
                    vm.addZakatDistribution(penerima, asnaf, "Zakat Maal", nom, tujuan)
                    showAddDist = false
                }) { Text("Salurkan") }
            },
            dismissButton = { TextButton(onClick = { showAddDist = false }) { Text("Batal") } }
        )
    }

    deleteReceiptTarget?.let { r ->
        ConfirmDeleteDialog(
            title = "Hapus Penerimaan Zakat?",
            message = "Transaksi zakat ${r.nomorTransaksi} dari ${r.namaMuzaki} akan dihapus permanen.",
            confirmTag = "confirm_delete_zakat",
            onDismiss = { deleteReceiptTarget = null },
            onConfirm = { vm.deleteZakatReceipt(r); deleteReceiptTarget = null }
        )
    }
    deleteMustahikTarget?.let { m ->
        ConfirmDeleteDialog(
            title = "Hapus Data Mustahik?",
            message = "Data mustahik \"${m.nama}\" (${m.asnaf}) akan dihapus permanen.",
            confirmTag = "confirm_delete_mustahik",
            onDismiss = { deleteMustahikTarget = null },
            onConfirm = { vm.deleteMustahik(m); deleteMustahikTarget = null }
        )
    }
    deleteDistTarget?.let { d ->
        ConfirmDeleteDialog(
            title = "Hapus Penyaluran Zakat?",
            message = "Penyaluran zakat ke ${d.penerimaNama} (${Formatters.formatRupiah(d.nominal)}) akan dihapus permanen.",
            confirmTag = "confirm_delete_zdist",
            onDismiss = { deleteDistTarget = null },
            onConfirm = { vm.deleteZakatDistribution(d); deleteDistTarget = null }
        )
    }
}

@Composable
fun ShodaqohScreen(vm: MainViewModel) {
    val role by vm.currentRole.collectAsStateWithLifecycle()
    val receipts by vm.shodaqohReceipts.collectAsStateWithLifecycle()
    val canManage = RoleAccess.canManageShodaqoh(role)
    val total = receipts.sumOf { it.nominal }
    var showAdd by remember { mutableStateOf(false) }
    var deleteShodaqohTarget by remember { mutableStateOf<ShodaqohReceipt?>(null) }
    val canDelete = RoleAccess.canDeleteData(role)

    val kategoriList = listOf("Shodaqoh Umum", "Shodaqoh Jumat", "Shodaqoh Pendidikan Santri", "Shodaqoh Konsumsi Santri", "Shodaqoh Kegiatan Keagamaan", "Shodaqoh Sosial", "Shodaqoh Kemanusiaan", "Shodaqoh Khusus")

    Box(modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        LazyColumn(
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 92.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                Surface(shape = RoundedCornerShape(12.dp), color = Gold50, modifier = Modifier.fillMaxWidth()) {
                    Text("Dana Shodaqoh dicatat terpisah dari Zakat dan Kas Operasional Pesantren.", style = MaterialTheme.typography.labelSmall, color = Gold700, modifier = Modifier.padding(12.dp))
                }
            }
            item {
                RimutStatCard("Total Saldo Shodaqoh", Formatters.formatRupiah(total), "${receipts.size} transaksi donasi", Icons.Outlined.CardGiftcard, FundShodaqoh, Modifier.fillMaxWidth())
            }
            items(receipts, key = { it.id }) { s ->
                ElevatedCard(shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text(if (s.isAnonim) "Hamba Allah (Anonim)" else s.namaDonatur, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                            Text(Formatters.formatRupiah(s.nominal), style = MaterialTheme.typography.titleSmall, color = FundShodaqoh, fontWeight = FontWeight.Bold)
                        }
                        Text("${s.kategori} • ${s.peruntukan}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
                        Text("${s.nomorTransaksi} • ${Formatters.formatShortDateId(s.tanggal)} • ${s.metode}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            TextButton(onClick = {
                                vm.showReceipt(ReceiptPreviewData("Kuitansi Shodaqoh", s.nomorTransaksi, if (s.isAnonim) "Hamba Allah" else s.namaDonatur, Formatters.formatDateId(s.tanggal), s.nominal, "${s.kategori} - ${s.peruntukan}", s.metode, s.petugas))
                            }, contentPadding = PaddingValues(0.dp)) { Text("Lihat & Bagikan Kuitansi") }
                            if (canDelete) {
                                TextButton(onClick = { deleteShodaqohTarget = s }, modifier = Modifier.testTag("delete_shodaqoh_${s.id}")) {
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
        if (canManage) {
            ExtendedFloatingActionButton(
                onClick = { showAdd = true },
                icon = { Icon(Icons.Default.Add, contentDescription = null) },
                text = { Text("Terima Shodaqoh") },
                modifier = Modifier.align(Alignment.BottomEnd).padding(16.dp)
            )
        }
    }

    if (showAdd) {
        var isAnonim by remember { mutableStateOf(false) }
        var nama by remember { mutableStateOf("") }
        var hp by remember { mutableStateOf("") }
        var kat by remember { mutableStateOf("Shodaqoh Jumat") }
        var nominalStr by remember { mutableStateOf("") }
        var peruntukan by remember { mutableStateOf("Konsumsi & kegiatan santri") }
        var metode by remember { mutableStateOf("Transfer") }
        AlertDialog(
            onDismissRequest = { showAdd = false },
            title = { Text("Catat Penerimaan Shodaqoh") },
            text = {
                Column(modifier = Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Checkbox(checked = isAnonim, onCheckedChange = { isAnonim = it })
                        Text("Donatur Anonim (Hamba Allah)")
                    }
                    if (!isAnonim) {
                        OutlinedTextField(nama, { nama = it }, label = { Text("Nama Donatur") }, singleLine = true)
                        OutlinedTextField(hp, { hp = it }, label = { Text("No. HP (opsional)") }, singleLine = true)
                    }
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(kategoriList) { k -> FilterChip(kat == k, { kat = k }, label = { Text(k) }) }
                    }
                    OutlinedTextField(nominalStr, { nominalStr = it.filter { ch -> ch.isDigit() } }, label = { Text("Nominal (Rp)") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), singleLine = true)
                    OutlinedTextField(peruntukan, { peruntukan = it }, label = { Text("Peruntukan Donasi") })
                }
            },
            confirmButton = {
                val nom = nominalStr.toLongOrNull() ?: 0L
                Button(enabled = nom > 0L && (isAnonim || nama.isNotBlank()), onClick = {
                    vm.addShodaqohReceipt(nama, isAnonim, hp, kat, nom, metode, peruntukan)
                    showAdd = false
                }) { Text("Simpan & Kuitansi") }
            },
            dismissButton = { TextButton(onClick = { showAdd = false }) { Text("Batal") } }
        )
    }

    deleteShodaqohTarget?.let { s ->
        ConfirmDeleteDialog(
            title = "Hapus Penerimaan Shodaqoh?",
            message = "Transaksi shodaqoh ${s.nomorTransaksi} (${Formatters.formatRupiah(s.nominal)}) akan dihapus permanen.",
            confirmTag = "confirm_delete_shodaqoh",
            onDismiss = { deleteShodaqohTarget = null },
            onConfirm = { vm.deleteShodaqohReceipt(s); deleteShodaqohTarget = null }
        )
    }
}
