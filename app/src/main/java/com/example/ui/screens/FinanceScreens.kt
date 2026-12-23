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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.example.data.model.*
import com.example.ui.components.*
import com.example.ui.theme.*
import com.example.ui.viewmodel.MainViewModel
import com.example.ui.viewmodel.ReceiptPreviewData
import com.example.util.Formatters
import com.example.util.ProofStorageHelper

@Composable
fun KeuanganScreen(vm: MainViewModel) {
    val context = LocalContext.current
    val role by vm.currentRole.collectAsStateWithLifecycle()
    val allTx by vm.transactions.collectAsStateWithLifecycle()
    val bills by vm.bills.collectAsStateWithLifecycle()
    val santriList by vm.santriList.collectAsStateWithLifecycle()
    val journals by vm.journals.collectAsStateWithLifecycle()
    val kirimanList by vm.kirimanUangList.collectAsStateWithLifecycle()
    val linkedIds = vm.linkedSantriIdsForCurrent()

    val canManage = RoleAccess.canManageKeuangan(role)
    val isWali = role == UserRole.WALI_SANTRI
    val isMonitor = RoleAccess.isReadOnlyMonitor(role)

    val opsTxs = allTx.filter { it.fundType == FundType.OPERASIONAL.code }
    val activeOps = opsTxs.filter { !it.isVoided }
    val totalMasuk = activeOps.filter { it.tipe == "MASUK" }.sumOf { it.nominal }
    val totalKeluar = activeOps.filter { it.tipe == "KELUAR" }.sumOf { it.nominal }
    val saldoKas = totalMasuk - totalKeluar

    val visibleBills = if (isWali) bills.filter { it.santriId in linkedIds } else bills
    val totalTunggakan = visibleBills.sumOf { (it.nominal - it.terbayar).coerceAtLeast(0L) }

    var tab by remember { mutableStateOf(if (isWali) 2 else 0) }
    var filterSantriJenis by remember { mutableStateOf("Semua") }
    var showAddTx by remember { mutableStateOf(false) }
    var showBulkBill by remember { mutableStateOf(false) }
    var showSingleBill by remember { mutableStateOf(false) }
    var payTarget by remember { mutableStateOf<StudentBill?>(null) }
    var uploadProofTarget by remember { mutableStateOf<StudentBill?>(null) }
    var rejectProofTarget by remember { mutableStateOf<StudentBill?>(null) }
    var proofPreviewBill by remember { mutableStateOf<StudentBill?>(null) }
    var voidTarget by remember { mutableStateOf<FinanceTransaction?>(null) }
    var deleteBillTarget by remember { mutableStateOf<StudentBill?>(null) }
    var deleteTxTarget by remember { mutableStateOf<FinanceTransaction?>(null) }
    var deleteJournalTarget by remember { mutableStateOf<JournalEntry?>(null) }
    var deleteKirimanTarget by remember { mutableStateOf<KirimanUang?>(null) }
    val canDelete = RoleAccess.canDeleteData(role)

    val santriTransfers = remember(kirimanList) {
        kirimanList.filter { SantriFinanceHelper.isKeuanganSantri(it.keperluan) }
    }
    val totalSantriBulanan = remember(santriTransfers) {
        santriTransfers.filter {
            it.status == "Diterima" &&
                SantriFinanceHelper.classifyJenis(it.jenisKiriman) == SantriFinanceHelper.KATEGORI_BULANAN
        }.sumOf { it.nominal }
    }
    val totalSantriJajan = remember(santriTransfers) {
        santriTransfers.filter {
            it.status == "Diterima" &&
                SantriFinanceHelper.classifyJenis(it.jenisKiriman) == SantriFinanceHelper.KATEGORI_JAJAN
        }.sumOf { it.nominal }
    }
    val groupedSantriTransfers = remember(santriTransfers, filterSantriJenis) {
        santriTransfers
            .filter {
                filterSantriJenis == "Semua" ||
                    SantriFinanceHelper.classifyJenis(it.jenisKiriman) == filterSantriJenis
            }
            .groupBy {
                if (it.santriId > 0) "id_${it.santriId}"
                else "${it.santriNama.trim().lowercase()}_${it.nis.trim().lowercase()}"
            }
            .values
            .sortedBy { it.first().santriNama.lowercase() }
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
                            "Mode Kontrol Pimpinan: memantau Keuangan Santri, Kas Operasional, rincian tagihan, dan bukti pembayaran (hanya lihat).",
                            style = MaterialTheme.typography.labelSmall,
                            color = StatusInfo,
                            modifier = Modifier.padding(12.dp)
                        )
                    }
                }
            }
            if (!isWali) {
                item {
                    Surface(shape = RoundedCornerShape(12.dp), color = Emerald50, modifier = Modifier.fillMaxWidth()) {
                        Text(
                            "Pembukuan Terpisah: Keuangan Santri (Uang Bulanan & Jajan per santri), Kas Operasional, Zakat, Shodaqoh, dan Pembangunan dicatat terpisah.",
                            style = MaterialTheme.typography.labelSmall,
                            color = Emerald900,
                            modifier = Modifier.padding(12.dp)
                        )
                    }
                }
                item {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        RimutStatCard("Saldo Kas Ops", Formatters.formatRupiahCompact(saldoKas), "Terpisah dr Zakat/Santri", Icons.Outlined.AccountBalanceWallet, Emerald700, Modifier.weight(1f))
                        RimutStatCard("Tunggakan", Formatters.formatRupiahCompact(totalTunggakan), "${visibleBills.count { it.status != "Lunas" }} tagihan", Icons.Outlined.ReceiptLong, StatusDanger, Modifier.weight(1f))
                    }
                }
                item {
                    PrimaryTabRow(selectedTabIndex = tab) {
                        Tab(tab == 0, { tab = 0 }, text = { Text("Santri", maxLines = 1) }, modifier = Modifier.testTag("tab_keuangan_santri"))
                        Tab(tab == 1, { tab = 1 }, text = { Text("Kas Ops", maxLines = 1) }, modifier = Modifier.testTag("tab_buku_kas"))
                        Tab(tab == 2, { tab = 2 }, text = { Text("Tagihan", maxLines = 1) }, modifier = Modifier.testTag("tab_tagihan_bulanan"))
                        Tab(tab == 3, { tab = 3 }, text = { Text("Akuntansi", maxLines = 1) }, modifier = Modifier.testTag("tab_akuntansi"))
                    }
                }
            } else {
                item {
                    SectionHeader(
                        "Tagihan Bulanan Anak",
                        "Rincian Bulanan (Syahriah), Uang Makan, Uang Jajan & unggah bukti pembayaran"
                    )
                }
            }

            when (tab) {
                0 -> {
                    item {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            RimutStatCard("Uang Bulanan", Formatters.formatRupiahCompact(totalSantriBulanan), "Diterima per santri", Icons.Outlined.Payments, Emerald800, Modifier.weight(1f))
                            RimutStatCard("Uang Jajan", Formatters.formatRupiahCompact(totalSantriJajan), "Diterima per santri", Icons.Outlined.ChildCare, Gold700, Modifier.weight(1f))
                        }
                    }
                    item {
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(listOf("Semua", SantriFinanceHelper.KATEGORI_BULANAN, SantriFinanceHelper.KATEGORI_JAJAN), key = { "fks_$it" }) { f ->
                                FilterChip(
                                    selected = filterSantriJenis == f,
                                    onClick = { filterSantriJenis = f },
                                    label = { Text(f) }
                                )
                            }
                        }
                    }
                    item {
                        SectionHeader(
                            "Rekap Keuangan Per Santri (${groupedSantriTransfers.size})",
                            "Tidak digabung antar santri; dibedakan Uang Bulanan vs Uang Jajan"
                        )
                    }
                    if (groupedSantriTransfers.isEmpty()) {
                        item {
                            EmptyStateCard(
                                "Belum Ada Keuangan Santri",
                                "Kiriman Uang Bulanan atau Uang Jajan dari Wali Santri akan langsung tercatat per nama santri di sini.",
                                Icons.Outlined.Person
                            )
                        }
                    } else {
                        items(groupedSantriTransfers, key = { list -> "ks_${list.first().santriId}_${list.first().santriNama}" }) { entries ->
                            val first = entries.first()
                            SantriKeuanganDetailCard(
                                santriNama = first.santriNama.ifBlank { "Santri" },
                                nis = first.nis,
                                entries = entries,
                                canDelete = canDelete,
                                onDeleteEntry = { deleteKirimanTarget = it }
                            )
                        }
                    }
                }
                1 -> {
                    item {
                        ElevatedCard(shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth()) {
                            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text("Ringkasan Kas Operasional (Masuk vs Keluar)", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                BarMetricChart(
                                    items = listOf("Masuk" to totalMasuk.toFloat(), "Keluar" to totalKeluar.toFloat(), "Saldo" to saldoKas.coerceAtLeast(0L).toFloat()),
                                    colors = listOf(StatusSuccess, StatusDanger, Emerald700)
                                )
                            }
                        }
                    }
                    items(opsTxs, key = { "tx_${it.id}" }) { tx ->
                        ElevatedCard(shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth()) {
                            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                    Text(tx.kategori, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                    Text(
                                        (if (tx.tipe == "MASUK") "+ " else "- ") + Formatters.formatRupiah(tx.nominal),
                                        style = MaterialTheme.typography.titleSmall,
                                        color = if (tx.isVoided) InkMuted else if (tx.tipe == "MASUK") StatusSuccess else StatusDanger,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                                Text(tx.keterangan, style = MaterialTheme.typography.bodySmall)
                                Text("${tx.nomorTransaksi} • ${Formatters.formatShortDateId(tx.tanggal)} • ${tx.metodePembayaran}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                if (tx.isVoided) {
                                    StatusPill("DIBATALKAN: ${tx.auditNote}", StatusDangerBg, StatusDanger)
                                }
                                if (canManage || canDelete) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        if (canManage && !tx.isVoided) {
                                            TextButton(onClick = { voidTarget = tx }, contentPadding = PaddingValues(0.dp)) {
                                                Text("Batalkan / Koreksi (Audit)", color = StatusWarning, style = MaterialTheme.typography.labelSmall)
                                            }
                                        } else {
                                            Spacer(Modifier.width(1.dp))
                                        }
                                        if (canDelete) {
                                            TextButton(
                                                onClick = { deleteTxTarget = tx },
                                                modifier = Modifier.testTag("delete_tx_${tx.id}")
                                            ) {
                                                Icon(Icons.Outlined.DeleteOutline, contentDescription = "Hapus transaksi", tint = StatusDanger, modifier = Modifier.size(16.dp))
                                                Spacer(Modifier.width(4.dp))
                                                Text("Hapus", color = StatusDanger, style = MaterialTheme.typography.labelSmall)
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
                2 -> {
                    if (canManage) {
                        item {
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedButton(
                                    onClick = { showBulkBill = true },
                                    modifier = Modifier.weight(1f).testTag("btn_bulk_bill")
                                ) {
                                    Icon(Icons.Outlined.LibraryAdd, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("Tagihan Massal", maxLines = 1)
                                }
                                Button(
                                    onClick = { showSingleBill = true },
                                    modifier = Modifier.weight(1f).testTag("btn_single_bill")
                                ) {
                                    Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("Per Santri", maxLines = 1)
                                }
                            }
                        }
                    }
                    if (visibleBills.isEmpty()) {
                        item { EmptyStateCard("Belum Ada Tagihan", "Tagihan bulanan santri akan muncul di sini.") }
                    } else {
                        items(visibleBills, key = { "bill_${it.id}" }) { b ->
                            val sisa = (b.nominal - b.terbayar).coerceAtLeast(0L)
                            val hasBreakdown = b.komponenBulanan > 0L || b.komponenUangMakan > 0L || b.komponenUangJajan > 0L
                            ElevatedCard(shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth()) {
                                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(b.santriNama, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                            Text("${b.judulTagihan} • ${b.nis}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                        }
                                        val (bg, fg) = semanticStatusColors(b.status)
                                        StatusPill(b.status, bg, fg)
                                    }

                                    // Itemized Monthly Breakdown (Bulanan + Uang Makan + Uang Jajan)
                                    if (hasBreakdown) {
                                        Surface(
                                            shape = RoundedCornerShape(10.dp),
                                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                                            modifier = Modifier.fillMaxWidth()
                                        ) {
                                            Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                                if (b.komponenBulanan > 0L) BreakdownRow("Uang Bulanan (Syahriah)", b.komponenBulanan)
                                                if (b.komponenUangMakan > 0L) BreakdownRow("Uang Makan", b.komponenUangMakan)
                                                if (b.komponenUangJajan > 0L) BreakdownRow("Uang Jajan", b.komponenUangJajan)
                                                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant, modifier = Modifier.padding(vertical = 2.dp))
                                                BreakdownRow("Jumlah Total Tagihan", b.nominal, bold = true)
                                            }
                                        }
                                    }

                                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                        Text("Terbayar: ${Formatters.formatRupiah(b.terbayar)}", style = MaterialTheme.typography.labelMedium, color = StatusSuccess)
                                        Text("Sisa: ${Formatters.formatRupiah(sisa)}", style = MaterialTheme.typography.labelMedium, color = if (sisa == 0L) StatusSuccess else StatusDanger, fontWeight = FontWeight.Bold)
                                    }

                                    // Verification badge & proof thumbnail
                                    if (b.statusVerifikasi == "MENUNGGU") {
                                        StatusPill("Menunggu Verifikasi Bukti Pembayaran", StatusWarningBg, StatusWarning)
                                    } else if (b.statusVerifikasi == "DITOLAK") {
                                        StatusPill("Bukti Ditolak: ${b.catatanPembayaran.ifBlank { "Periksa ulang" }}", StatusDangerBg, StatusDanger)
                                    }

                                    if (b.buktiBayarUri.isNotBlank()) {
                                        ProofImageThumbnail(
                                            uri = b.buktiBayarUri,
                                            label = "Bukti Pembayaran (${b.bulanPeriode})",
                                            onClick = { proofPreviewBill = b }
                                        )
                                    }

                                    // Action buttons
                                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        if (isWali && sisa > 0L) {
                                            Button(
                                                onClick = { uploadProofTarget = b },
                                                modifier = Modifier.testTag("upload_bill_proof_${b.id}")
                                            ) {
                                                Icon(Icons.Outlined.UploadFile, contentDescription = null, modifier = Modifier.size(16.dp))
                                                Spacer(Modifier.width(4.dp))
                                                Text(if (b.buktiBayarUri.isBlank()) "Kirim Bukti Bayar" else "Kirim Ulang Bukti")
                                            }
                                        }
                                        if (canManage && sisa > 0L) {
                                            Button(onClick = { payTarget = b }) {
                                                Text(if (b.statusVerifikasi == "MENUNGGU") "Verifikasi & Lunas" else "Bayar / Cicil")
                                            }
                                            if (b.statusVerifikasi == "MENUNGGU") {
                                                OutlinedButton(onClick = { rejectProofTarget = b }) {
                                                    Text("Tolak", color = StatusDanger)
                                                }
                                            }
                                        }
                                    }
                                    if (b.terbayar > 0L || canDelete) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            if (b.terbayar > 0L) {
                                                TextButton(
                                                    onClick = {
                                                        vm.showReceipt(
                                                            ReceiptPreviewData(
                                                                title = "Kuitansi Pembayaran Bulanan",
                                                                nomorKuitansi = "BILL-${b.id}",
                                                                namaPihak = "${b.santriNama} (${b.nis})",
                                                                tanggal = Formatters.formatDateId(b.jatuhTempo),
                                                                nominal = b.terbayar,
                                                                tujuan = buildString {
                                                                    append(b.judulTagihan)
                                                                    if (hasBreakdown) {
                                                                        append(" [Bulanan: ${Formatters.formatRupiah(b.komponenBulanan)}, ")
                                                                        append("Makan: ${Formatters.formatRupiah(b.komponenUangMakan)}, ")
                                                                        append("Jajan: ${Formatters.formatRupiah(b.komponenUangJajan)}]")
                                                                    }
                                                                },
                                                                metode = "Transfer/Tunai",
                                                                petugas = b.verifikasiOleh.ifBlank { "Admin Terpadu" }
                                                            )
                                                        )
                                                    },
                                                    contentPadding = PaddingValues(0.dp)
                                                ) { Text("Lihat & Bagikan Kuitansi") }
                                            } else {
                                                Spacer(Modifier.width(1.dp))
                                            }
                                            if (canDelete) {
                                                TextButton(
                                                    onClick = { deleteBillTarget = b },
                                                    modifier = Modifier.testTag("delete_bill_${b.id}")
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
                3 -> {
                    val opsJournals = journals.filter { it.fundType == FundType.OPERASIONAL.code }
                    val sumDebit = opsJournals.sumOf { it.nominal }
                    item {
                        ElevatedCard(shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth()) {
                            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text("Neraca Saldo Jurnal Kas Operasional", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                    Text("Total Debit: ${Formatters.formatRupiah(sumDebit)}", style = MaterialTheme.typography.labelMedium, color = Emerald700)
                                    Text("Total Kredit: ${Formatters.formatRupiah(sumDebit)}", style = MaterialTheme.typography.labelMedium, color = Emerald700)
                                }
                                StatusPill("Status: SEIMBANG (Debit = Kredit)", StatusSuccessBg, StatusSuccess)
                            }
                        }
                    }
                    items(opsJournals, key = { "jrn_${it.id}" }) { j ->
                        OutlinedCard(shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth()) {
                            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                    Text(j.nomorJurnal, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                                    Text(Formatters.formatShortDateId(j.tanggal), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                Text(j.keterangan, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold)
                                Text("D: ${j.akunDebit}  •  ${Formatters.formatRupiah(j.nominal)}", style = MaterialTheme.typography.labelSmall, color = StatusSuccess)
                                Text("K: ${j.akunKredit}  •  ${Formatters.formatRupiah(j.nominal)}", style = MaterialTheme.typography.labelSmall, color = StatusDanger)
                                if (canDelete) {
                                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                                        TextButton(
                                            onClick = { deleteJournalTarget = j },
                                            modifier = Modifier.testTag("delete_journal_${j.id}")
                                        ) {
                                            Icon(Icons.Outlined.DeleteOutline, contentDescription = "Hapus jurnal", tint = StatusDanger, modifier = Modifier.size(16.dp))
                                            Spacer(Modifier.width(4.dp))
                                            Text("Hapus", color = StatusDanger, style = MaterialTheme.typography.labelSmall)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        if (canManage && tab == 1) {
            ExtendedFloatingActionButton(
                onClick = { showAddTx = true },
                icon = { Icon(Icons.Default.Add, contentDescription = null) },
                text = { Text("Catat Kas") },
                modifier = Modifier.align(Alignment.BottomEnd).padding(16.dp).testTag("fab_catat_kas")
            )
        }
    }

    if (showAddTx) {
        var tipe by remember { mutableStateOf("MASUK") }
        var kategori by remember { mutableStateOf("SPP") }
        var ket by remember { mutableStateOf("") }
        var nominalStr by remember { mutableStateOf("") }
        var metode by remember { mutableStateOf("Transfer") }
        val masukCats = listOf("SPP", "Bulanan", "Pendaftaran", "Pendidikan", "Infak", "Usaha Pesantren", "Lainnya")
        val keluarCats = listOf("Konsumsi", "Dapur", "Listrik", "Air", "Honorarium", "Pendidikan", "Pemeliharaan", "Operasional")
        AlertDialog(
            onDismissRequest = { showAddTx = false },
            title = { Text("Catat Kas Operasional") },
            text = {
                Column(modifier = Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(tipe == "MASUK", { tipe = "MASUK"; kategori = masukCats.first() }, label = { Text("Pemasukan") })
                        FilterChip(tipe == "KELUAR", { tipe = "KELUAR"; kategori = keluarCats.first() }, label = { Text("Pengeluaran") })
                    }
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(if (tipe == "MASUK") masukCats else keluarCats) { c ->
                            FilterChip(kategori == c, { kategori = c }, label = { Text(c) })
                        }
                    }
                    OutlinedTextField(nominalStr, { nominalStr = it.filter { ch -> ch.isDigit() } }, label = { Text("Nominal (Rp)") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), singleLine = true)
                    OutlinedTextField(ket, { ket = it }, label = { Text("Keterangan") })
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf("Tunai", "Transfer").forEach { m -> FilterChip(metode == m, { metode = m }, label = { Text(m) }) }
                    }
                }
            },
            confirmButton = {
                val nom = nominalStr.toLongOrNull() ?: 0L
                Button(enabled = nom > 0L && ket.isNotBlank(), onClick = {
                    vm.addOperationalTx(tipe, kategori, ket, nom, metode)
                    showAddTx = false
                }) { Text("Simpan") }
            },
            dismissButton = { TextButton(onClick = { showAddTx = false }) { Text("Batal") } }
        )
    }

    if (showBulkBill) {
        val defaultPeriod = Formatters.currentMonthPeriod()
        var periode by remember { mutableStateOf(defaultPeriod) }
        var bulananStr by remember { mutableStateOf("250000") }
        var makanStr by remember { mutableStateOf("400000") }
        var jajanStr by remember { mutableStateOf("200000") }
        val bulanan = bulananStr.toLongOrNull() ?: 0L
        val makan = makanStr.toLongOrNull() ?: 0L
        val jajan = jajanStr.toLongOrNull() ?: 0L
        val total = bulanan + makan + jajan
        AlertDialog(
            onDismissRequest = { showBulkBill = false },
            title = { Text("Buat Tagihan Bulanan Massal") },
            text = {
                Column(modifier = Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(periode, { periode = it }, label = { Text("Periode Bulan") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(bulananStr, { bulananStr = it.filter { c -> c.isDigit() } }, label = { Text("Uang Bulanan / Syahriah (Rp)") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(makanStr, { makanStr = it.filter { c -> c.isDigit() } }, label = { Text("Uang Makan (Rp)") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(jajanStr, { jajanStr = it.filter { c -> c.isDigit() } }, label = { Text("Uang Jajan (Rp)") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), singleLine = true, modifier = Modifier.fillMaxWidth())
                    Surface(shape = RoundedCornerShape(10.dp), color = Emerald50, modifier = Modifier.fillMaxWidth()) {
                        Text("Total per Santri: ${Formatters.formatRupiah(total)}", style = MaterialTheme.typography.titleSmall, color = Emerald900, fontWeight = FontWeight.Bold, modifier = Modifier.padding(10.dp))
                    }
                }
            },
            confirmButton = {
                Button(enabled = total > 0L && periode.isNotBlank(), onClick = {
                    vm.generateBulkBills("Tagihan Bulanan $periode", "Bulanan", periode, total, bulanan, makan, jajan)
                    showBulkBill = false
                }) { Text("Terbitkan Massal") }
            },
            dismissButton = { TextButton(onClick = { showBulkBill = false }) { Text("Batal") } }
        )
    }

    if (showSingleBill) {
        val activeSantri = santriList.filter { it.status == "Aktif" }
        if (activeSantri.isNotEmpty()) {
            var sIdx by remember { mutableStateOf(0) }
            var periode by remember { mutableStateOf(Formatters.currentMonthPeriod()) }
            var bulananStr by remember { mutableStateOf("250000") }
            var makanStr by remember { mutableStateOf("400000") }
            var jajanStr by remember { mutableStateOf("200000") }
            val bulanan = bulananStr.toLongOrNull() ?: 0L
            val makan = makanStr.toLongOrNull() ?: 0L
            val jajan = jajanStr.toLongOrNull() ?: 0L
            val total = bulanan + makan + jajan
            AlertDialog(
                onDismissRequest = { showSingleBill = false },
                title = { Text("Buat Tagihan Bulanan Santri") },
                text = {
                    Column(modifier = Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("Pilih Santri:", style = MaterialTheme.typography.labelMedium)
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            items(activeSantri.indices.toList()) { i ->
                                FilterChip(sIdx == i, { sIdx = i }, label = { Text(activeSantri[i].namaLengkap.split(" ").first()) })
                            }
                        }
                        OutlinedTextField(periode, { periode = it }, label = { Text("Periode Bulan") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                        OutlinedTextField(bulananStr, { bulananStr = it.filter { c -> c.isDigit() } }, label = { Text("Uang Bulanan / Syahriah (Rp)") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), singleLine = true, modifier = Modifier.fillMaxWidth())
                        OutlinedTextField(makanStr, { makanStr = it.filter { c -> c.isDigit() } }, label = { Text("Uang Makan (Rp)") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), singleLine = true, modifier = Modifier.fillMaxWidth())
                        OutlinedTextField(jajanStr, { jajanStr = it.filter { c -> c.isDigit() } }, label = { Text("Uang Jajan (Rp)") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), singleLine = true, modifier = Modifier.fillMaxWidth())
                        Surface(shape = RoundedCornerShape(10.dp), color = Emerald50, modifier = Modifier.fillMaxWidth()) {
                            Text("Jumlah Total: ${Formatters.formatRupiah(total)}", style = MaterialTheme.typography.titleSmall, color = Emerald900, fontWeight = FontWeight.Bold, modifier = Modifier.padding(10.dp))
                        }
                    }
                },
                confirmButton = {
                    Button(enabled = total > 0L && periode.isNotBlank(), onClick = {
                        vm.createSingleBill(activeSantri[sIdx], "Tagihan Bulanan $periode", periode, bulanan, makan, jajan)
                        showSingleBill = false
                    }) { Text("Simpan Tagihan") }
                },
                dismissButton = { TextButton(onClick = { showSingleBill = false }) { Text("Batal") } }
            )
        }
    }

    uploadProofTarget?.let { bill ->
        val sisa = (bill.nominal - bill.terbayar).coerceAtLeast(0L)
        var proofUri by remember { mutableStateOf(bill.buktiBayarUri) }
        var catatan by remember { mutableStateOf("") }
        val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
            if (uri != null) {
                ProofStorageHelper.copyProofImage(context, uri)
                    .onSuccess { proofUri = it }
                    .onFailure { vm.showMessage("Gagal memuat foto bukti.") }
            }
        }
        AlertDialog(
            onDismissRequest = { uploadProofTarget = null },
            title = { Text("Unggah Bukti Pembayaran") },
            text = {
                Column(modifier = Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("${bill.santriNama} • ${bill.judulTagihan}", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    Text("Sisa tagihan: ${Formatters.formatRupiah(sisa)}", style = MaterialTheme.typography.bodySmall, color = StatusDanger)
                    if (bill.komponenBulanan > 0L || bill.komponenUangMakan > 0L || bill.komponenUangJajan > 0L) {
                        Text(
                            "Rincian: Bulanan ${Formatters.formatRupiah(bill.komponenBulanan)} • Makan ${Formatters.formatRupiah(bill.komponenUangMakan)} • Jajan ${Formatters.formatRupiah(bill.komponenUangJajan)}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    OutlinedTextField(catatan, { catatan = it }, label = { Text("Catatan Transfer (Bank / Atas Nama)") }, modifier = Modifier.fillMaxWidth())
                    OutlinedButton(
                        onClick = { picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Outlined.AddAPhoto, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(if (proofUri.isBlank()) "Pilih Foto Bukti Pembayaran" else "Ganti Foto Bukti ✓")
                    }
                    if (proofUri.isNotBlank()) {
                        AsyncImage(
                            model = proofUri,
                            contentDescription = "Pratinjau bukti pembayaran",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxWidth().height(150.dp).clip(RoundedCornerShape(12.dp))
                        )
                    }
                }
            },
            confirmButton = {
                Button(enabled = proofUri.isNotBlank(), onClick = {
                    vm.submitBillProof(bill, proofUri, catatan)
                    uploadProofTarget = null
                }) { Text("Kirim Bukti") }
            },
            dismissButton = { TextButton(onClick = { uploadProofTarget = null }) { Text("Batal") } }
        )
    }

    rejectProofTarget?.let { bill ->
        var alasan by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { rejectProofTarget = null },
            title = { Text("Tolak Bukti Pembayaran") },
            text = { OutlinedTextField(alasan, { alasan = it }, label = { Text("Alasan penolakan") }, modifier = Modifier.fillMaxWidth()) },
            confirmButton = {
                Button(enabled = alasan.isNotBlank(), onClick = {
                    vm.rejectBillProof(bill, alasan)
                    rejectProofTarget = null
                }) { Text("Tolak") }
            },
            dismissButton = { TextButton(onClick = { rejectProofTarget = null }) { Text("Batal") } }
        )
    }

    proofPreviewBill?.let { b ->
        ProofFullscreenDialog(
            uri = b.buktiBayarUri,
            title = "Bukti Bayar — ${b.judulTagihan}",
            subtitle = "${b.santriNama} • Total ${Formatters.formatRupiah(b.nominal)}",
            onDismiss = { proofPreviewBill = null }
        )
    }

    payTarget?.let { bill ->
        val sisa = (bill.nominal - bill.terbayar).coerceAtLeast(0L)
        var bayarStr by remember { mutableStateOf(sisa.toString()) }
        var metode by remember { mutableStateOf("Transfer") }
        AlertDialog(
            onDismissRequest = { payTarget = null },
            title = { Text("Verifikasi / Bayar Tagihan") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(bill.santriNama, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    Text("Sisa tagihan: ${Formatters.formatRupiah(sisa)}", style = MaterialTheme.typography.bodySmall, color = StatusDanger)
                    OutlinedTextField(bayarStr, { bayarStr = it.filter { ch -> ch.isDigit() } }, label = { Text("Nominal Diterima (Rp)") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), singleLine = true)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf("Tunai", "Transfer").forEach { m -> FilterChip(metode == m, { metode = m }, label = { Text(m) }) }
                    }
                }
            },
            confirmButton = {
                val nom = bayarStr.toLongOrNull() ?: 0L
                Button(enabled = nom in 1..sisa, onClick = {
                    vm.payBill(bill, nom, metode)
                    payTarget = null
                }) { Text("Proses & Kuitansi") }
            },
            dismissButton = { TextButton(onClick = { payTarget = null }) { Text("Batal") } }
        )
    }

    deleteBillTarget?.let { b ->
        ConfirmDeleteDialog(
            title = "Hapus Tagihan Santri?",
            message = "Tagihan \"${b.judulTagihan}\" untuk ${b.santriNama} (${Formatters.formatRupiah(b.nominal)}) akan dihapus permanen.",
            confirmTag = "confirm_delete_bill",
            onDismiss = { deleteBillTarget = null },
            onConfirm = {
                vm.deleteBill(b)
                deleteBillTarget = null
            }
        )
    }

    voidTarget?.let { tx ->
        var reason by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { voidTarget = null },
            title = { Text("Batalkan Transaksi (Audit)") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Koreksi transaksi dengan menyimpan jejak audit pembatalan.", style = MaterialTheme.typography.bodySmall)
                    OutlinedTextField(reason, { reason = it }, label = { Text("Alasan Pembatalan / Koreksi") })
                }
            },
            confirmButton = {
                Button(enabled = reason.isNotBlank(), onClick = {
                    vm.voidTransaction(tx, reason)
                    voidTarget = null
                }) { Text("Batalkan") }
            },
            dismissButton = { TextButton(onClick = { voidTarget = null }) { Text("Tutup") } }
        )
    }

    deleteTxTarget?.let { tx ->
        ConfirmDeleteDialog(
            title = "Hapus Transaksi Kas?",
            message = "Transaksi ${tx.nomorTransaksi} (${tx.kategori} • ${Formatters.formatRupiah(tx.nominal)}) akan dihapus permanen dan dicatat di log audit.",
            confirmTag = "confirm_delete_tx",
            onDismiss = { deleteTxTarget = null },
            onConfirm = {
                vm.deleteTransaction(tx)
                deleteTxTarget = null
            }
        )
    }

    deleteJournalTarget?.let { j ->
        ConfirmDeleteDialog(
            title = "Hapus Jurnal Akuntansi?",
            message = "Jurnal ${j.nomorJurnal} (${Formatters.formatRupiah(j.nominal)}) akan dihapus permanen dan dicatat di log audit.",
            confirmTag = "confirm_delete_journal",
            onDismiss = { deleteJournalTarget = null },
            onConfirm = {
                vm.deleteJournalEntry(j)
                deleteJournalTarget = null
            }
        )
    }

    deleteKirimanTarget?.let { k ->
        ConfirmDeleteDialog(
            title = "Hapus Kiriman Santri?",
            message = "Kiriman ${k.nomorKiriman} untuk ${k.santriNama} (${Formatters.formatRupiah(k.nominal)}) akan dihapus permanen.",
            confirmTag = "confirm_delete_kiriman_finance",
            onDismiss = { deleteKirimanTarget = null },
            onConfirm = {
                vm.deleteKirimanUang(k)
                deleteKirimanTarget = null
            }
        )
    }
}

@Composable
private fun BreakdownRow(label: String, amount: Long, bold: Boolean = false) {
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(label, style = MaterialTheme.typography.labelSmall, fontWeight = if (bold) FontWeight.Bold else FontWeight.Normal)
        Text(Formatters.formatRupiah(amount), style = MaterialTheme.typography.labelSmall, fontWeight = if (bold) FontWeight.Bold else FontWeight.SemiBold, color = if (bold) Emerald900 else MaterialTheme.colorScheme.onSurface)
    }
}
