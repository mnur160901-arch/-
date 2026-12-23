package com.example.ui.screens

import androidx.compose.foundation.Image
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.data.model.DevelopmentDonation
import com.example.data.model.DevelopmentExpense
import com.example.data.model.DevelopmentProject
import com.example.data.model.RoleAccess
import com.example.ui.components.*
import com.example.ui.theme.*
import com.example.ui.viewmodel.MainViewModel
import com.example.ui.viewmodel.ReceiptPreviewData
import com.example.util.ExportHelper
import com.example.util.Formatters

@Composable
fun PembangunanScreen(vm: MainViewModel) {
    val context = LocalContext.current
    val role by vm.currentRole.collectAsStateWithLifecycle()
    val projects by vm.devProjects.collectAsStateWithLifecycle()
    val donations by vm.devDonations.collectAsStateWithLifecycle()
    val expenses by vm.devExpenses.collectAsStateWithLifecycle()
    val canManage = RoleAccess.canManagePembangunan(role)
    val canApprove = RoleAccess.canApprovePembangunan(role)

    val totalTarget = projects.sumOf { it.targetAnggaran }
    val totalMasuk = donations.sumOf { it.nominal }
    val totalKeluar = expenses.sumOf { it.nominal }
    val saldo = totalMasuk - totalKeluar
    val sisaTarget = (totalTarget - totalMasuk).coerceAtLeast(0L)
    val pct = if (totalTarget > 0) ((totalMasuk * 100) / totalTarget).toInt().coerceIn(0, 100) else 0

    var tab by remember { mutableStateOf(0) }
    var showAddProject by remember { mutableStateOf(false) }
    var showAddDonation by remember { mutableStateOf(false) }
    var showAddExpense by remember { mutableStateOf(false) }
    var deleteProjectTarget by remember { mutableStateOf<DevelopmentProject?>(null) }
    var deleteDonationTarget by remember { mutableStateOf<DevelopmentDonation?>(null) }
    var deleteExpenseTarget by remember { mutableStateOf<DevelopmentExpense?>(null) }
    val canDelete = RoleAccess.canDeleteData(role)

    Box(modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        LazyColumn(
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 92.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                Box(modifier = Modifier.fillMaxWidth().height(155.dp).clip(RoundedCornerShape(20.dp))) {
                    Image(
                        painter = painterResource(id = R.drawable.img_pembangunan_masjid),
                        contentDescription = "Program Pembangunan Riyadlul Muttaqien",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                    Box(modifier = Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(Emerald950.copy(0.25f), FundPembangunan.copy(0.92f)))))
                    Column(modifier = Modifier.align(Alignment.BottomStart).padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text("DANA TERIKAT PEMBANGUNAN PESANTREN", style = MaterialTheme.typography.labelSmall, color = Gold200)
                        Text("Terkumpul $pct% dari Target", style = MaterialTheme.typography.headlineLarge, color = PureWhite)
                        LinearProgressIndicator(
                            progress = { pct / 100f },
                            color = Gold500,
                            trackColor = PureWhite.copy(0.28f),
                            modifier = Modifier.fillMaxWidth().height(8.dp).clip(RoundedCornerShape(8.dp))
                        )
                    }
                }
            }
            item {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    RimutStatCard("Terkumpul", Formatters.formatRupiahCompact(totalMasuk), "Target ${Formatters.formatRupiahCompact(totalTarget)}", Icons.Outlined.TrendingUp, FundPembangunan, Modifier.weight(1f))
                    RimutStatCard("Saldo Dana", Formatters.formatRupiahCompact(saldo), "Sisa target ${Formatters.formatRupiahCompact(sisaTarget)}", Icons.Outlined.AccountBalance, Emerald700, Modifier.weight(1f))
                }
            }
            item {
                OutlinedButton(
                    onClick = {
                        // Transparency report hiding private donor phone numbers
                        val summary = buildString {
                            appendLine("*LAPORAN TRANSPARANSI DANA PEMBANGUNAN*")
                            appendLine("Pondok Pesantren Riyadlul Muttaqien")
                            appendLine("Target: ${Formatters.formatRupiah(totalTarget)}")
                            appendLine("Terkumpul: ${Formatters.formatRupiah(totalMasuk)} ($pct%)")
                            appendLine("Digunakan: ${Formatters.formatRupiah(totalKeluar)}")
                            appendLine("Saldo Tersedia: ${Formatters.formatRupiah(saldo)}")
                            appendLine("\nProgram Aktif:")
                            projects.forEach { p ->
                                val dIn = donations.filter { it.projectId == p.id }.sumOf { it.nominal }
                                appendLine("• ${p.namaProgram}: ${Formatters.formatRupiah(dIn)} / ${Formatters.formatRupiah(p.targetAnggaran)} (Fisik ${p.progresFisikPersen}%)")
                            }
                            appendLine("\n*Kontak pribadi donatur dilindungi demi privasi.*")
                        }
                        ExportHelper.shareTextWhatsAppOrChooser(context, summary, "Laporan Transparansi Pembangunan")
                    },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Outlined.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Bagikan Laporan Transparansi (Tanpa Data Pribadi)")
                }
            }
            item {
                PrimaryTabRow(selectedTabIndex = tab) {
                    Tab(tab == 0, { tab = 0 }, text = { Text("Program") })
                    Tab(tab == 1, { tab = 1 }, text = { Text("Donasi") })
                    Tab(tab == 2, { tab = 2 }, text = { Text("Pengeluaran") })
                }
            }

            when (tab) {
                0 -> items(projects, key = { it.id }) { p ->
                    val dIn = donations.filter { it.projectId == p.id }.sumOf { it.nominal }
                    val dOut = expenses.filter { it.projectId == p.id }.sumOf { it.nominal }
                    val pPct = if (p.targetAnggaran > 0) ((dIn * 100) / p.targetAnggaran).toInt().coerceIn(0, 100) else 0
                    ElevatedCard(shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth()) {
                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                Text(p.namaProgram, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                                StatusPill(p.kategori, StatusInfoBg, FundPembangunan)
                            }
                            Text(p.deskripsi, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text("Dana: ${Formatters.formatRupiahCompact(dIn)} ($pPct%)", style = MaterialTheme.typography.labelMedium, color = FundPembangunan)
                                Text("Terpakai: ${Formatters.formatRupiahCompact(dOut)}", style = MaterialTheme.typography.labelMedium, color = StatusDanger)
                            }
                            Text("Sisa dana terikat: ${Formatters.formatRupiah(dIn - dOut)} • Fisik: ${p.progresFisikPersen}%", style = MaterialTheme.typography.labelSmall, color = Emerald700)
                            LinearProgressIndicator(
                                progress = { pPct / 100f },
                                modifier = Modifier.fillMaxWidth().height(7.dp).clip(RoundedCornerShape(8.dp)),
                                color = FundPembangunan,
                                trackColor = StatusInfoBg
                            )
                            if (canDelete) {
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                                    TextButton(onClick = { deleteProjectTarget = p }, modifier = Modifier.testTag("delete_project_${p.id}")) {
                                        Icon(Icons.Outlined.DeleteOutline, contentDescription = null, tint = StatusDanger, modifier = Modifier.size(18.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text("Hapus", color = StatusDanger)
                                    }
                                }
                            }
                        }
                    }
                }
                1 -> items(donations, key = { "don_${it.id}" }) { d ->
                    ElevatedCard(shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth()) {
                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text(d.namaDonatur, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                Text(Formatters.formatRupiah(d.nominal), style = MaterialTheme.typography.titleSmall, color = FundPembangunan, fontWeight = FontWeight.Bold)
                            }
                            Text("${d.projectNama} • ${d.jenisDonatur}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
                            Text("Peruntukan: ${d.peruntukan} • ${Formatters.formatShortDateId(d.tanggal)}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                TextButton(onClick = {
                                    vm.showReceipt(ReceiptPreviewData("Kuitansi Donasi Pembangunan", d.nomorTransaksi, d.namaDonatur, Formatters.formatDateId(d.tanggal), d.nominal, "${d.projectNama} — ${d.peruntukan}", d.metode, d.petugas, "Dana terikat khusus program ${d.projectNama}"))
                                }, contentPadding = PaddingValues(0.dp)) { Text("Lihat & Bagikan Kuitansi") }
                                if (canDelete) {
                                    TextButton(onClick = { deleteDonationTarget = d }, modifier = Modifier.testTag("delete_donation_${d.id}")) {
                                        Icon(Icons.Outlined.DeleteOutline, contentDescription = null, tint = StatusDanger, modifier = Modifier.size(18.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text("Hapus", color = StatusDanger)
                                    }
                                }
                            }
                        }
                    }
                }
                2 -> items(expenses, key = { "exp_${it.id}" }) { e ->
                    ElevatedCard(shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth()) {
                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                Text(e.kategori, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                Text(Formatters.formatRupiah(e.nominal), style = MaterialTheme.typography.titleSmall, color = StatusDanger, fontWeight = FontWeight.Bold)
                            }
                            Text("[${e.projectNama}] ${e.uraian}", style = MaterialTheme.typography.bodySmall)
                            Text("Vendor: ${e.vendor} • ${Formatters.formatShortDateId(e.tanggal)}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                                    if (e.disetujuiPimpinan) {
                                        StatusPill("Disetujui Pimpinan", StatusSuccessBg, StatusSuccess)
                                    } else {
                                        StatusPill("Menunggu Persetujuan", StatusWarningBg, StatusWarning)
                                        if (canApprove) {
                                            TextButton(onClick = { vm.approveDevExpense(e) }) { Text("Setujui") }
                                        }
                                    }
                                }
                                if (canDelete) {
                                    TextButton(onClick = { deleteExpenseTarget = e }, modifier = Modifier.testTag("delete_expense_${e.id}")) {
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
                onClick = { when (tab) { 0 -> showAddProject = true; 1 -> showAddDonation = true; else -> showAddExpense = true } },
                icon = { Icon(Icons.Default.Add, contentDescription = null) },
                text = { Text(when (tab) { 0 -> "Program Baru"; 1 -> "Terima Donasi"; else -> "Belanja" }) },
                modifier = Modifier.align(Alignment.BottomEnd).padding(16.dp)
            )
        }
    }

    deleteProjectTarget?.let { p ->
        ConfirmDeleteDialog(
            title = "Hapus Program Pembangunan?",
            message = "Program \"${p.namaProgram}\" akan dihapus permanen.",
            confirmTag = "confirm_delete_project",
            onDismiss = { deleteProjectTarget = null },
            onConfirm = { vm.deleteDevelopmentProject(p); deleteProjectTarget = null }
        )
    }
    deleteDonationTarget?.let { d ->
        ConfirmDeleteDialog(
            title = "Hapus Donasi Pembangunan?",
            message = "Donasi ${d.nomorTransaksi} dari ${d.namaDonatur} akan dihapus permanen.",
            confirmTag = "confirm_delete_donation",
            onDismiss = { deleteDonationTarget = null },
            onConfirm = { vm.deleteDevelopmentDonation(d); deleteDonationTarget = null }
        )
    }
    deleteExpenseTarget?.let { e ->
        ConfirmDeleteDialog(
            title = "Hapus Belanja Pembangunan?",
            message = "Pengeluaran ${e.kategori} (${Formatters.formatRupiah(e.nominal)}) akan dihapus permanen.",
            confirmTag = "confirm_delete_expense",
            onDismiss = { deleteExpenseTarget = null },
            onConfirm = { vm.deleteDevelopmentExpense(e); deleteExpenseTarget = null }
        )
    }

    if (showAddProject) {
        var nama by remember { mutableStateOf("") }
        var kat by remember { mutableStateOf("Asrama Santri") }
        var desk by remember { mutableStateOf("") }
        var targetStr by remember { mutableStateOf("100000000") }
        AlertDialog(
            onDismissRequest = { showAddProject = false },
            title = { Text("Program Pembangunan Baru") },
            text = {
                Column(modifier = Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(nama, { nama = it }, label = { Text("Nama Program") })
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(listOf("Asrama Santri", "Ruang Kelas", "Masjid/Mushola", "Kamar Mandi & WC", "Dapur", "Perpustakaan", "Renovasi")) { k ->
                            FilterChip(kat == k, { kat = k }, label = { Text(k) })
                        }
                    }
                    OutlinedTextField(targetStr, { targetStr = it.filter { ch -> ch.isDigit() } }, label = { Text("Target Anggaran (Rp)") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), singleLine = true)
                    OutlinedTextField(desk, { desk = it }, label = { Text("Deskripsi") })
                }
            },
            confirmButton = {
                val target = targetStr.toLongOrNull() ?: 0L
                Button(enabled = nama.isNotBlank() && target > 0L, onClick = {
                    vm.addDevProject(nama, kat, desk, target, "2027-12-31")
                    showAddProject = false
                }) { Text("Simpan") }
            },
            dismissButton = { TextButton(onClick = { showAddProject = false }) { Text("Batal") } }
        )
    }

    if (showAddDonation && projects.isNotEmpty()) {
        var pIdx by remember { mutableStateOf(0) }
        var nama by remember { mutableStateOf("") }
        var jenis by remember { mutableStateOf("Individu") }
        var hp by remember { mutableStateOf("") }
        var nominalStr by remember { mutableStateOf("") }
        var peruntukan by remember { mutableStateOf("Wakaf / Donasi Material") }
        AlertDialog(
            onDismissRequest = { showAddDonation = false },
            title = { Text("Catat Donasi Pembangunan") },
            text = {
                Column(modifier = Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(projects.indices.toList()) { i -> FilterChip(pIdx == i, { pIdx = i }, label = { Text(projects[i].namaProgram.take(16)) }) }
                    }
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(listOf("Individu", "Keluarga", "Alumni", "Lembaga", "Organisasi", "Perusahaan", "Anonim")) { j ->
                            FilterChip(jenis == j, { jenis = j }, label = { Text(j) })
                        }
                    }
                    if (jenis != "Anonim") {
                        OutlinedTextField(nama, { nama = it }, label = { Text("Nama Donatur") }, singleLine = true)
                        OutlinedTextField(hp, { hp = it }, label = { Text("No. HP / WhatsApp") }, singleLine = true)
                    }
                    OutlinedTextField(nominalStr, { nominalStr = it.filter { ch -> ch.isDigit() } }, label = { Text("Nominal (Rp)") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), singleLine = true)
                    OutlinedTextField(peruntukan, { peruntukan = it }, label = { Text("Peruntukan Dana") })
                }
            },
            confirmButton = {
                val nom = nominalStr.toLongOrNull() ?: 0L
                Button(enabled = nom > 0L && (jenis == "Anonim" || nama.isNotBlank()), onClick = {
                    vm.addDevDonation(projects[pIdx], nama, jenis, hp, nom, "Transfer", peruntukan)
                    showAddDonation = false
                }) { Text("Simpan & Kuitansi") }
            },
            dismissButton = { TextButton(onClick = { showAddDonation = false }) { Text("Batal") } }
        )
    }

    if (showAddExpense && projects.isNotEmpty()) {
        var pIdx by remember { mutableStateOf(0) }
        var kat by remember { mutableStateOf("Material bangunan") }
        var uraian by remember { mutableStateOf("") }
        var vendor by remember { mutableStateOf("") }
        var nominalStr by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showAddExpense = false },
            title = { Text("Catat Pengeluaran Pembangunan") },
            text = {
                Column(modifier = Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(projects.indices.toList()) { i -> FilterChip(pIdx == i, { pIdx = i }, label = { Text(projects[i].namaProgram.take(16)) }) }
                    }
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(listOf("Material bangunan", "Upah pekerja", "Jasa tukang", "Sewa alat", "Instalasi listrik", "Instalasi air")) { k ->
                            FilterChip(kat == k, { kat = k }, label = { Text(k) })
                        }
                    }
                    OutlinedTextField(uraian, { uraian = it }, label = { Text("Uraian Pengeluaran") })
                    OutlinedTextField(vendor, { vendor = it }, label = { Text("Nama Toko / Vendor") }, singleLine = true)
                    OutlinedTextField(nominalStr, { nominalStr = it.filter { ch -> ch.isDigit() } }, label = { Text("Nominal (Rp)") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), singleLine = true)
                }
            },
            confirmButton = {
                val nom = nominalStr.toLongOrNull() ?: 0L
                Button(enabled = nom > 0L && uraian.isNotBlank(), onClick = {
                    vm.addDevExpense(projects[pIdx], kat, uraian, vendor, nom, "Transfer")
                    showAddExpense = false
                }) { Text("Simpan") }
            },
            dismissButton = { TextButton(onClick = { showAddExpense = false }) { Text("Batal") } }
        )
    }
}
