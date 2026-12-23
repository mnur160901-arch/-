package com.example.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.example.data.model.KirimanUang
import com.example.data.model.MutasiRekening
import com.example.data.model.RekeningPesantren
import com.example.data.model.RoleAccess
import com.example.data.model.SantriFinanceHelper
import com.example.data.model.UserRole
import com.example.ui.components.*
import com.example.ui.theme.*
import com.example.ui.viewmodel.MainViewModel
import com.example.ui.viewmodel.ReceiptPreviewData
import com.example.util.Formatters
import com.example.util.ProofStorageHelper

private fun keperluanBadgeColors(keperluan: String): Pair<Color, Color> {
    return when (keperluan) {
        "Zakat" -> FundZakat.copy(alpha = 0.14f) to FundZakat
        "Shodaqoh" -> Gold50 to Gold700
        else -> Emerald50 to Emerald800
    }
}

private fun copyAccountNumber(context: Context, label: String, number: String, onDone: () -> Unit) {
    val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
    clipboard?.setPrimaryClip(ClipData.newPlainText(label, number))
    onDone()
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun KirimanUangScreen(vm: MainViewModel) {
    val context = LocalContext.current
    val user by vm.currentUser.collectAsStateWithLifecycle()
    val role by vm.currentRole.collectAsStateWithLifecycle()
    val allSantri by vm.santriList.collectAsStateWithLifecycle()
    val allKiriman by vm.kirimanUangList.collectAsStateWithLifecycle()
    val rekeningList by vm.rekeningList.collectAsStateWithLifecycle()
    val mutasiList by vm.mutasiList.collectAsStateWithLifecycle()
    val presetKeperluan by vm.kirimanPresetKeperluan.collectAsStateWithLifecycle()
    val linkedIds = vm.linkedSantriIdsForCurrent()

    val isWali = role == UserRole.WALI_SANTRI
    val isAlumni = role == UserRole.ALUMNI
    val isUstaz = role == UserRole.USTAZ
    val isPimpinan = role == UserRole.PIMPINAN
    val isZakatShodaqohOnly = isAlumni || isUstaz || isPimpinan
    val canVerify = RoleAccess.canVerifyKirimanUang(role)
    val canDelete = RoleAccess.canDeleteData(role)
    val canSend = true
    val isMonitor = RoleAccess.isReadOnlyMonitor(role)
    val showRekeningTab = canVerify || isMonitor
    val showRekapSantriTab = showRekeningTab || isWali

    val activeRekening = remember(rekeningList) { rekeningList.filter { it.isActive } }

    val visibleItems = remember(allKiriman, role, linkedIds, user?.id) {
        when {
            isWali -> allKiriman.filter { (it.santriId > 0 && it.santriId in linkedIds) || it.waliUserId == user?.id }
            isAlumni || isUstaz -> allKiriman.filter { it.waliUserId == user?.id }
            else -> allKiriman
        }
    }
    val sendCandidates = remember(allSantri, role, linkedIds) {
        when {
            isWali -> allSantri.filter { it.id in linkedIds }
            isZakatShodaqohOnly -> emptyList()
            else -> allSantri.filter { it.status == "Aktif" }
        }
    }

    val allowedKeperluanOptions = remember(role, sendCandidates) {
        when {
            isZakatShodaqohOnly -> listOf("Zakat", "Shodaqoh")
            sendCandidates.isEmpty() -> listOf("Zakat", "Shodaqoh")
            else -> listOf("Kirim Uang Anak", "Zakat", "Shodaqoh")
        }
    }

    val senderRekeningPreview = remember(activeRekening, allowedKeperluanOptions) {
        activeRekening.filter { it.peruntukan == "Semua" || it.peruntukan in allowedKeperluanOptions }
            .ifEmpty { activeRekening }
    }

    var tab by remember { mutableStateOf(0) }
    var filterKeperluan by remember { mutableStateOf("Semua") }
    var filterStatus by remember { mutableStateOf("Semua") }
    var filterRekapJenis by remember { mutableStateOf("Semua") }
    var showAddDialog by remember { mutableStateOf(false) }
    var showAddRekeningDialog by remember { mutableStateOf(false) }
    var showMutasiDialog by remember { mutableStateOf(false) }
    var editRekeningTarget by remember { mutableStateOf<RekeningPesantren?>(null) }
    var deleteRekeningTarget by remember { mutableStateOf<RekeningPesantren?>(null) }
    var deleteKirimanTarget by remember { mutableStateOf<KirimanUang?>(null) }
    var deleteMutasiTarget by remember { mutableStateOf<MutasiRekening?>(null) }
    var initialKeperluan by remember(role) { mutableStateOf(allowedKeperluanOptions.first()) }
    var proofPreview by remember { mutableStateOf<KirimanUang?>(null) }
    var rejectTarget by remember { mutableStateOf<KirimanUang?>(null) }

    LaunchedEffect(showRekeningTab, showRekapSantriTab) {
        val maxTab = when {
            showRekeningTab -> 2
            showRekapSantriTab -> 1
            else -> 0
        }
        if (tab > maxTab) tab = 0
    }

    LaunchedEffect(presetKeperluan) {
        if (!presetKeperluan.isNullOrBlank()) {
            val target = presetKeperluan!!
            initialKeperluan = if (target in allowedKeperluanOptions) target else allowedKeperluanOptions.first()
            tab = 0
            showAddDialog = true
            vm.requestKirimanPreset(null)
        }
    }

    val filtered = remember(visibleItems, filterKeperluan, filterStatus) {
        visibleItems.filter { item ->
            val matchKeperluan = when (filterKeperluan) {
                "Semua" -> true
                SantriFinanceHelper.KATEGORI_BULANAN ->
                    SantriFinanceHelper.isKeuanganSantri(item.keperluan) &&
                        SantriFinanceHelper.classifyJenis(item.jenisKiriman) == SantriFinanceHelper.KATEGORI_BULANAN
                SantriFinanceHelper.KATEGORI_JAJAN ->
                    SantriFinanceHelper.isKeuanganSantri(item.keperluan) &&
                        SantriFinanceHelper.classifyJenis(item.jenisKiriman) == SantriFinanceHelper.KATEGORI_JAJAN
                else -> item.keperluan == filterKeperluan
            }
            matchKeperluan && (filterStatus == "Semua" || item.status == filterStatus)
        }
    }
    val acceptedItems = remember(visibleItems) { visibleItems.filter { it.status == "Diterima" } }
    val totalBulananDiterima = acceptedItems
        .filter {
            SantriFinanceHelper.isKeuanganSantri(it.keperluan) &&
                SantriFinanceHelper.classifyJenis(it.jenisKiriman) == SantriFinanceHelper.KATEGORI_BULANAN
        }.sumOf { it.nominal }
    val totalJajanDiterima = acceptedItems
        .filter {
            SantriFinanceHelper.isKeuanganSantri(it.keperluan) &&
                SantriFinanceHelper.classifyJenis(it.jenisKiriman) == SantriFinanceHelper.KATEGORI_JAJAN
        }.sumOf { it.nominal }
    val totalZakatDiterima = acceptedItems.filter { it.keperluan == "Zakat" }.sumOf { it.nominal }
    val totalShodaqohDiterima = acceptedItems.filter { it.keperluan == "Shodaqoh" }.sumOf { it.nominal }
    val menungguCount = visibleItems.count { it.status == "Menunggu" }

    val santriKeuanganItems = remember(visibleItems, filterRekapJenis) {
        visibleItems.filter {
            SantriFinanceHelper.isKeuanganSantri(it.keperluan) &&
                (filterRekapJenis == "Semua" || SantriFinanceHelper.classifyJenis(it.jenisKiriman) == filterRekapJenis)
        }
    }
    val groupedBySantri = remember(santriKeuanganItems) {
        santriKeuanganItems
            .groupBy {
                if (it.santriId > 0) "id_${it.santriId}"
                else "${it.santriNama.trim().lowercase()}_${it.nis.trim().lowercase()}"
            }
            .values
            .sortedBy { list -> list.first().santriNama.lowercase() }
    }

    Box(modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        Column(modifier = Modifier.fillMaxSize()) {
            if (showRekapSantriTab) {
                PrimaryTabRow(selectedTabIndex = tab) {
                    Tab(
                        selected = tab == 0,
                        onClick = { tab = 0 },
                        text = { Text("Kiriman", maxLines = 1) },
                        modifier = Modifier.testTag("tab_kiriman_uang")
                    )
                    Tab(
                        selected = tab == 1,
                        onClick = { tab = 1 },
                        text = { Text("Per Santri", maxLines = 1) },
                        modifier = Modifier.testTag("tab_rekap_per_santri")
                    )
                    if (showRekeningTab) {
                        Tab(
                            selected = tab == 2,
                            onClick = { tab = 2 },
                            text = { Text("Rekening", maxLines = 1) },
                            modifier = Modifier.testTag("tab_rekening_mutasi")
                        )
                    }
                }
            }

            if (tab == 0 || !showRekeningTab) {
                LazyColumn(
                    modifier = Modifier.weight(1f),
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 92.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    if (isMonitor) {
                        item(key = "info_monitor") {
                            Surface(shape = RoundedCornerShape(12.dp), color = StatusInfoBg, modifier = Modifier.fillMaxWidth()) {
                                Text(
                                    "Mode Kontrol Pimpinan: memantau seluruh kiriman uang, rekening resmi, mutasi masuk, serta dapat mengirim Zakat & Shodaqoh.",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = StatusInfo,
                                    modifier = Modifier.padding(12.dp)
                                )
                            }
                        }
                    }
                    if (isUstaz) {
                        item(key = "info_ustaz") {
                            Surface(shape = RoundedCornerShape(12.dp), color = Emerald50, modifier = Modifier.fillMaxWidth()) {
                                Text(
                                    "Khusus Ustaz: layanan Kirim Uang tersedia untuk menyalurkan Zakat & Shodaqoh beserta foto bukti transfer.",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Emerald900,
                                    modifier = Modifier.padding(12.dp)
                                )
                            }
                        }
                    }
                    item(key = "stat_row_kiriman") {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            if (!isZakatShodaqohOnly) {
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                    RimutStatCard(
                                        "Uang Bulanan",
                                        Formatters.formatRupiahCompact(totalBulananDiterima),
                                        "Terpisah per santri",
                                        Icons.Outlined.Payments,
                                        Emerald800,
                                        Modifier.weight(1f)
                                    )
                                    RimutStatCard(
                                        "Uang Jajan",
                                        Formatters.formatRupiahCompact(totalJajanDiterima),
                                        "Terpisah per santri",
                                        Icons.Outlined.ChildCare,
                                        Gold700,
                                        Modifier.weight(1f)
                                    )
                                }
                            }
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                RimutStatCard(
                                    "Dana Zakat",
                                    Formatters.formatRupiahCompact(totalZakatDiterima),
                                    "Rekap terpisah",
                                    Icons.Outlined.VolunteerActivism,
                                    FundZakat,
                                    Modifier.weight(1f)
                                )
                                RimutStatCard(
                                    "Dana Shodaqoh",
                                    Formatters.formatRupiahCompact(totalShodaqohDiterima),
                                    if (menungguCount > 0) "$menungguCount menunggu cek" else "Rekap terpisah",
                                    Icons.Outlined.CardGiftcard,
                                    FundShodaqoh,
                                    Modifier.weight(1f)
                                )
                            }
                            if (menungguCount > 0) {
                                Surface(shape = RoundedCornerShape(10.dp), color = StatusWarningBg, modifier = Modifier.fillMaxWidth()) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Icon(Icons.Outlined.HourglassTop, contentDescription = null, tint = StatusWarning, modifier = Modifier.size(16.dp))
                                        Text(
                                            "$menungguCount kiriman menunggu konfirmasi masuk rekening",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = StatusWarning,
                                            fontWeight = FontWeight.SemiBold
                                        )
                                    }
                                }
                            }
                        }
                    }

                    if (!showRekeningTab && senderRekeningPreview.isNotEmpty()) {
                        item(key = "header_rek_sender") {
                            SectionHeader(
                                "Rekening Resmi Tujuan",
                                "Transfer sesuai keperluan lalu lampirkan bukti pengiriman"
                            )
                        }
                        item(key = "row_rek_sender") {
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                items(senderRekeningPreview, key = { "rekp_${it.id}" }) { rek ->
                                    val (kpBg, kpFg) = keperluanBadgeColors(rek.peruntukan)
                                    ElevatedCard(
                                        shape = RoundedCornerShape(14.dp),
                                        modifier = Modifier.width(248.dp)
                                    ) {
                                        Column(
                                            modifier = Modifier.padding(12.dp),
                                            verticalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.SpaceBetween,
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Text(
                                                    rek.namaBank,
                                                    style = MaterialTheme.typography.titleSmall,
                                                    fontWeight = FontWeight.Bold,
                                                    color = Emerald800
                                                )
                                                StatusPill(rek.peruntukan, kpBg, kpFg)
                                            }
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.SpaceBetween
                                            ) {
                                                Column(modifier = Modifier.weight(1f)) {
                                                    Text(
                                                        rek.nomorRekening,
                                                        style = MaterialTheme.typography.titleMedium,
                                                        fontWeight = FontWeight.Bold
                                                    )
                                                    Text(
                                                        "a.n. ${rek.atasNama}",
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                        maxLines = 1
                                                    )
                                                }
                                                IconButton(
                                                    onClick = {
                                                        copyAccountNumber(context, "No. Rekening ${rek.namaBank}", rek.nomorRekening) {
                                                            vm.showMessage("Nomor rekening ${rek.namaBank} disalin.")
                                                        }
                                                    },
                                                    modifier = Modifier.testTag("copy_rek_sender_${rek.id}")
                                                ) {
                                                    Icon(
                                                        Icons.Outlined.ContentCopy,
                                                        contentDescription = "Salin nomor rekening ${rek.namaBank}",
                                                        tint = Emerald800,
                                                        modifier = Modifier.size(20.dp)
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    if (canSend) {
                        item(key = "quick_send_row") {
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                items(allowedKeperluanOptions, key = { "qopt_$it" }) { opt ->
                                    val icon = when (opt) {
                                        "Zakat" -> Icons.Outlined.VolunteerActivism
                                        "Shodaqoh" -> Icons.Outlined.CardGiftcard
                                        else -> Icons.Outlined.ChildCare
                                    }
                                    FilledTonalButton(
                                        onClick = {
                                            initialKeperluan = opt
                                            showAddDialog = true
                                        },
                                        modifier = Modifier.testTag("quick_send_${opt.lowercase().replace(" ", "_")}")
                                    ) {
                                        Icon(icon, contentDescription = null, modifier = Modifier.size(18.dp))
                                        Spacer(Modifier.width(6.dp))
                                        Text(if (opt == "Kirim Uang Anak") "Uang Anak" else "Kirim $opt")
                                    }
                                }
                            }
                        }
                    }

                    item(key = "filter_keperluan_row") {
                        val filterChoices = if (isAlumni || isUstaz) {
                            listOf("Semua", "Zakat", "Shodaqoh")
                        } else {
                            listOf(
                                "Semua",
                                SantriFinanceHelper.KATEGORI_BULANAN,
                                SantriFinanceHelper.KATEGORI_JAJAN,
                                "Zakat",
                                "Shodaqoh"
                            )
                        }
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(filterChoices, key = { "fkp_$it" }) { kp ->
                                FilterChip(
                                    selected = filterKeperluan == kp,
                                    onClick = { filterKeperluan = kp },
                                    label = { Text(kp) }
                                )
                            }
                        }
                    }
                    item(key = "filter_status_row") {
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(listOf("Semua", "Menunggu", "Diterima", "Ditolak"), key = { "fst_$it" }) { st ->
                                FilterChip(selected = filterStatus == st, onClick = { filterStatus = st }, label = { Text(st) })
                            }
                        }
                    }
                    item(key = "section_riwayat_kiriman") {
                        SectionHeader(
                            when {
                                isAlumni || isUstaz -> "Riwayat Kiriman Zakat & Shodaqoh Anda"
                                isWali -> "Riwayat Kiriman Uang & Dana Umat"
                                else -> "Daftar Kiriman Uang, Zakat & Shodaqoh"
                            },
                            "Otomatis terkonfirmasi jika dana sudah tercatat masuk rekening"
                        )
                    }
                    if (filtered.isEmpty()) {
                        item(key = "empty_kiriman") {
                            EmptyStateCard(
                                "Belum Ada Kiriman Uang",
                                if (isZakatShodaqohOnly) {
                                    "Tekan Kirim Zakat atau Kirim Shodaqoh untuk menyalurkan kontribusi beserta bukti transfer."
                                } else {
                                    "Tekan tombol Kirim Uang untuk mengirim Uang Bulanan, Uang Jajan, Zakat, atau Shodaqoh beserta bukti transfer."
                                },
                                Icons.Outlined.AccountBalanceWallet
                            )
                        }
                    } else {
                        items(filtered, key = { "krm_${it.id}" }) { k ->
                            KirimanUangCard(
                                item = k,
                                canVerify = canVerify,
                                canDelete = canDelete,
                                onPreviewProof = { proofPreview = k },
                                onAccept = {
                                    val autoNote = when (k.keperluan) {
                                        "Zakat" -> "Dana masuk rekening, tercatat di Dana Zakat."
                                        "Shodaqoh" -> "Dana masuk rekening, tercatat di Dana Shodaqoh."
                                        else -> "Dana masuk rekening, tercatat di Keuangan Santri (${SantriFinanceHelper.classifyJenis(k.jenisKiriman)} - ${k.santriNama})."
                                    }
                                    vm.verifyKirimanUang(k, "Diterima", autoNote)
                                },
                                onReject = { rejectTarget = k },
                                onDelete = { deleteKirimanTarget = k },
                                onOpenReceipt = {
                                    val isAnak = k.keperluan == "Kirim Uang Anak"
                                    val tujuanDetail = buildString {
                                        append("${k.keperluan} — ${k.jenisKiriman}")
                                        if (k.nominalBulanan > 0L || k.nominalUangMakan > 0L) {
                                            append(" (Bulanan: ${Formatters.formatRupiah(k.nominalBulanan)}, Makan: ${Formatters.formatRupiah(k.nominalUangMakan)})")
                                        }
                                        if (k.rekeningTujuan.isNotBlank()) {
                                            append(" • Ke: ${k.rekeningTujuan}")
                                        }
                                    }
                                    vm.showReceipt(
                                        ReceiptPreviewData(
                                            title = "Tanda Terima ${k.keperluan}",
                                            nomorKuitansi = k.nomorKiriman,
                                            namaPihak = if (isAnak) "${k.waliNama} (untuk ${k.santriNama})" else k.waliNama,
                                            tanggal = Formatters.formatDateId(k.tanggal),
                                            nominal = k.nominal,
                                            tujuan = tujuanDetail,
                                            metode = k.metode,
                                            petugas = k.verifikasiOleh.ifBlank { "Admin Terpadu" },
                                            note = k.catatanAdmin
                                        )
                                    )
                                }
                            )
                        }
                    }
                }
            } else if (tab == 1 && showRekapSantriTab) {
                LazyColumn(
                    modifier = Modifier.weight(1f),
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 92.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    item(key = "info_rekap_per_santri") {
                        Surface(shape = RoundedCornerShape(12.dp), color = Emerald50, modifier = Modifier.fillMaxWidth()) {
                            Text(
                                "Rekap Keuangan Santri tidak digabung antar santri maupun dengan Zakat/Shodaqoh. Setiap kiriman langsung tercatat pada nama santri sebagai Uang Bulanan atau Uang Jajan.",
                                style = MaterialTheme.typography.labelSmall,
                                color = Emerald900,
                                modifier = Modifier.padding(12.dp)
                            )
                        }
                    }
                    item(key = "stat_rekap_santri") {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            RimutStatCard(
                                "Total Uang Bulanan",
                                Formatters.formatRupiahCompact(totalBulananDiterima),
                                "Khusus Bulanan",
                                Icons.Outlined.Payments,
                                Emerald800,
                                Modifier.weight(1f)
                            )
                            RimutStatCard(
                                "Total Uang Jajan",
                                Formatters.formatRupiahCompact(totalJajanDiterima),
                                "Khusus Jajan",
                                Icons.Outlined.ChildCare,
                                Gold700,
                                Modifier.weight(1f)
                            )
                        }
                    }
                    item(key = "filter_rekap_santri_jenis") {
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(listOf("Semua", SantriFinanceHelper.KATEGORI_BULANAN, SantriFinanceHelper.KATEGORI_JAJAN), key = { "frj_$it" }) { f ->
                                FilterChip(
                                    selected = filterRekapJenis == f,
                                    onClick = { filterRekapJenis = f },
                                    label = { Text(f) },
                                    modifier = Modifier.testTag("filter_rekap_${f.lowercase().replace(" ", "_")}")
                                )
                            }
                        }
                    }
                    item(key = "hdr_rekap_per_santri") {
                        SectionHeader(
                            "Rekap Terpisah Per Santri (${groupedBySantri.size})",
                            "Menampilkan rincian Uang Bulanan & Uang Jajan masing-masing santri"
                        )
                    }
                    if (groupedBySantri.isEmpty()) {
                        item(key = "empty_rekap_santri") {
                            EmptyStateCard(
                                "Belum Ada Kiriman Santri",
                                "Kiriman Uang Bulanan atau Uang Jajan dari Wali Santri akan langsung terdata per nama santri di sini.",
                                Icons.Outlined.Person
                            )
                        }
                    } else {
                        items(groupedBySantri, key = { list -> "grp_${list.first().santriId}_${list.first().santriNama}" }) { entries ->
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
            } else {
                RekeningDanMutasiTab(
                    rekeningList = rekeningList,
                    mutasiList = mutasiList,
                    canManage = canVerify,
                    canDelete = canDelete,
                    onCopyAccount = { rek ->
                        copyAccountNumber(context, "No. Rekening ${rek.namaBank}", rek.nomorRekening) {
                            vm.showMessage("Nomor rekening ${rek.namaBank} disalin.")
                        }
                    },
                    onAddRekening = { showAddRekeningDialog = true },
                    onRecordMutasi = {
                        if (activeRekening.isEmpty()) {
                            vm.showMessage("Tambahkan atau aktifkan minimal satu rekening terlebih dahulu.")
                        } else {
                            showMutasiDialog = true
                        }
                    },
                    onToggleActive = { vm.toggleRekeningActive(it) },
                    onEditRekening = { editRekeningTarget = it },
                    onDeleteRekening = { deleteRekeningTarget = it },
                    onDeleteMutasi = { deleteMutasiTarget = it },
                    modifier = Modifier.weight(1f)
                )
            }
        }

        if (tab == 0 || (tab == 1 && isWali) || !showRekapSantriTab) {
            if (canSend) {
                ExtendedFloatingActionButton(
                    onClick = {
                        initialKeperluan = allowedKeperluanOptions.first()
                        showAddDialog = true
                    },
                    icon = { Icon(Icons.Default.Add, contentDescription = null) },
                    text = { Text(if (isZakatShodaqohOnly) "Zakat / Shodaqoh" else "Kirim Uang") },
                    modifier = Modifier.align(Alignment.BottomEnd).padding(16.dp).testTag("fab_kirim_uang")
                )
            }
        } else if (showRekeningTab && tab == 2 && canVerify) {
            ExtendedFloatingActionButton(
                onClick = {
                    if (activeRekening.isEmpty()) showAddRekeningDialog = true
                    else showMutasiDialog = true
                },
                icon = { Icon(Icons.Outlined.Sync, contentDescription = null) },
                text = { Text(if (activeRekening.isEmpty()) "Tambah Rekening" else "Mutasi Masuk") },
                modifier = Modifier.align(Alignment.BottomEnd).padding(16.dp).testTag("fab_mutasi_masuk")
            )
        }
    }

    if (showAddDialog) {
        KirimUangFormDialog(
            initialKeperluan = initialKeperluan,
            allowedKeperluanOptions = allowedKeperluanOptions,
            sendCandidates = sendCandidates,
            activeRekening = activeRekening,
            isZakatShodaqohOnly = isZakatShodaqohOnly,
            onCopyAccount = { rek ->
                copyAccountNumber(context, "No. Rekening ${rek.namaBank}", rek.nomorRekening) {
                    vm.showMessage("Nomor rekening ${rek.namaBank} disalin.")
                }
            },
            onLoadError = { vm.showMessage("Gagal memuat foto bukti.") },
            onDismiss = { showAddDialog = false },
            onSubmit = { keperluan, targetSantri, finalJenis, totalNominal, nomBulanan, nomMakan, metode, rekening, catatan, proofUri ->
                vm.addKirimanUang(
                    keperluan = keperluan,
                    santri = targetSantri,
                    jenis = finalJenis,
                    nominal = totalNominal,
                    nominalBulanan = nomBulanan,
                    nominalUangMakan = nomMakan,
                    metode = metode,
                    rekening = rekening,
                    catatan = catatan,
                    buktiUri = proofUri
                )
                showAddDialog = false
            }
        )
    }

    if (showAddRekeningDialog) {
        RekeningFormDialog(
            existing = null,
            onDismiss = { showAddRekeningDialog = false },
            onSave = { bank, nomor, atasNama, peruntukan, catatan ->
                vm.addRekening(bank, nomor, atasNama, peruntukan, catatan)
                showAddRekeningDialog = false
            }
        )
    }

    editRekeningTarget?.let { rek ->
        RekeningFormDialog(
            existing = rek,
            onDismiss = { editRekeningTarget = null },
            onSave = { bank, nomor, atasNama, peruntukan, catatan ->
                vm.updateRekening(rek, bank, nomor, atasNama, peruntukan, catatan)
                editRekeningTarget = null
            }
        )
    }

    if (showMutasiDialog && activeRekening.isNotEmpty()) {
        RecordMutasiDialog(
            activeRekening = activeRekening,
            onDismiss = { showMutasiDialog = false },
            onSave = { rek, nominal, pengirim, refKode ->
                vm.recordMutasiDanSinkron(rek, nominal, pengirim, refKode)
                showMutasiDialog = false
            }
        )
    }

    deleteRekeningTarget?.let { rek ->
        AlertDialog(
            onDismissRequest = { deleteRekeningTarget = null },
            title = { Text("Hapus Rekening ${rek.namaBank}?") },
            text = {
                Text("Rekening ${rek.nomorRekening} a.n. ${rek.atasNama} akan dihapus dari daftar rekening resmi.")
            },
            confirmButton = {
                Button(
                    onClick = {
                        vm.deleteRekening(rek)
                        deleteRekeningTarget = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = StatusDanger),
                    modifier = Modifier.testTag("confirm_delete_rekening")
                ) { Text("Hapus") }
            },
            dismissButton = { TextButton(onClick = { deleteRekeningTarget = null }) { Text("Batal") } }
        )
    }

    proofPreview?.let { item ->
        ProofFullscreenDialog(
            uri = item.buktiUri,
            title = "Bukti ${item.keperluan} ${item.nomorKiriman}",
            subtitle = "${if (item.santriId > 0) item.santriNama else item.waliNama} • ${Formatters.formatRupiah(item.nominal)} (${item.jenisKiriman})",
            onDismiss = { proofPreview = null }
        )
    }

    rejectTarget?.let { item ->
        var alasan by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { rejectTarget = null },
            title = { Text("Tolak Kiriman ${item.nomorKiriman}") },
            text = {
                OutlinedTextField(alasan, { alasan = it }, label = { Text("Alasan Penolakan (mis. bukti buram)") }, modifier = Modifier.fillMaxWidth())
            },
            confirmButton = {
                Button(enabled = alasan.isNotBlank(), onClick = {
                    vm.verifyKirimanUang(item, "Ditolak", alasan)
                    rejectTarget = null
                }) { Text("Tolak") }
            },
            dismissButton = { TextButton(onClick = { rejectTarget = null }) { Text("Batal") } }
        )
    }

    deleteKirimanTarget?.let { item ->
        ConfirmDeleteDialog(
            title = "Hapus Kiriman ${item.nomorKiriman}?",
            message = "Data kiriman ${item.keperluan} sebesar ${Formatters.formatRupiah(item.nominal)} dari ${item.waliNama} akan dihapus permanen dan dicatat di log audit.",
            confirmTag = "confirm_delete_kiriman",
            onDismiss = { deleteKirimanTarget = null },
            onConfirm = {
                vm.deleteKirimanUang(item)
                deleteKirimanTarget = null
            }
        )
    }

    deleteMutasiTarget?.let { m ->
        ConfirmDeleteDialog(
            title = "Hapus Mutasi Rekening?",
            message = "Mutasi masuk ${Formatters.formatRupiah(m.nominal)} pada ${m.namaBank} (${m.nomorRekening}) akan dihapus permanen dan dicatat di log audit.",
            confirmTag = "confirm_delete_mutasi",
            onDismiss = { deleteMutasiTarget = null },
            onConfirm = {
                vm.deleteMutasi(m)
                deleteMutasiTarget = null
            }
        )
    }
}

@Composable
private fun KirimanUangCard(
    item: KirimanUang,
    canVerify: Boolean,
    canDelete: Boolean,
    onPreviewProof: () -> Unit,
    onAccept: () -> Unit,
    onReject: () -> Unit,
    onDelete: () -> Unit,
    onOpenReceipt: () -> Unit
) {
    val (kpBg, kpFg) = keperluanBadgeColors(item.keperluan)
    val isAnak = item.keperluan == "Kirim Uang Anak"

    ElevatedCard(shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                        StatusPill(item.keperluan, kpBg, kpFg)
                        if (isAnak) {
                            val jenisLabel = SantriFinanceHelper.classifyJenis(item.jenisKiriman)
                            val isJajan = jenisLabel == SantriFinanceHelper.KATEGORI_JAJAN
                            StatusPill(
                                jenisLabel,
                                if (isJajan) Gold50 else Emerald50,
                                if (isJajan) Gold700 else Emerald800
                            )
                        }
                        Text(item.nomorKiriman, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Text(
                        if (isAnak) item.santriNama else item.jenisKiriman,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        if (isAnak) "NIS: ${item.nis.ifBlank { "-" }} • ${item.jenisKiriman}" else "Tujuan: Pesantren Riyadlul Muttaqien",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
                val (bg, fg) = semanticStatusColors(item.status)
                StatusPill(item.status, bg, fg)
            }

            if (item.rekeningTujuan.isNotBlank()) {
                Surface(shape = RoundedCornerShape(10.dp), color = StatusInfoBg, modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            Icons.Outlined.AccountBalance,
                            contentDescription = null,
                            tint = StatusInfo,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            "Rek. Tujuan: ${item.rekeningTujuan}",
                            style = MaterialTheme.typography.labelSmall,
                            color = StatusInfo
                        )
                    }
                }
            }

            if (item.sudahMasukRekening) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = StatusSuccess.copy(alpha = 0.12f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            Icons.Outlined.Verified,
                            contentDescription = null,
                            tint = StatusSuccess,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            buildString {
                                append("Masuk Rekening • Terkonfirmasi")
                                if (item.tanggalKonfirmasi.isNotBlank()) {
                                    append(" (${Formatters.formatShortDateId(item.tanggalKonfirmasi)})")
                                }
                            },
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = StatusSuccess
                        )
                    }
                }
            }

            if (item.nominalBulanan > 0L || item.nominalUangMakan > 0L) {
                Surface(shape = RoundedCornerShape(10.dp), color = Emerald50, modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            "Bulanan: ${Formatters.formatRupiah(item.nominalBulanan)}",
                            style = MaterialTheme.typography.labelSmall,
                            color = Emerald900
                        )
                        Text(
                            "Uang Makan: ${Formatters.formatRupiah(item.nominalUangMakan)}",
                            style = MaterialTheme.typography.labelSmall,
                            color = Emerald900
                        )
                    }
                }
            }

            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text(
                    Formatters.formatRupiah(item.nominal),
                    style = MaterialTheme.typography.titleMedium,
                    color = Emerald800,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    "${Formatters.formatShortDateId(item.tanggal)} • ${item.metode}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Text("Pengirim: ${item.waliNama}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            if (item.catatan.isNotBlank()) {
                Text("Catatan: ${item.catatan}", style = MaterialTheme.typography.bodySmall)
            }

            ProofImageThumbnail(
                uri = item.buktiUri,
                label = "Bukti Pengiriman (${item.nomorKiriman})",
                onClick = onPreviewProof
            )

            if (item.verifikasiOleh.isNotBlank()) {
                Text(
                    "Dikonfirmasi oleh ${item.verifikasiOleh}${if (item.catatanAdmin.isNotBlank()) " — ${item.catatanAdmin}" else ""}",
                    style = MaterialTheme.typography.labelSmall,
                    color = if (item.status == "Ditolak") StatusDanger else StatusSuccess
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (canVerify && item.status == "Menunggu") {
                        Button(
                            onClick = onAccept,
                            modifier = Modifier.testTag("verify_accept_${item.id}")
                        ) { Text("Terima") }
                        OutlinedButton(onClick = onReject) {
                            Text("Tolak", color = StatusDanger)
                        }
                    }
                    if (item.status == "Diterima") {
                        OutlinedButton(onClick = onOpenReceipt) { Text("Kuitansi") }
                    }
                }
                if (canDelete) {
                    TextButton(
                        onClick = onDelete,
                        modifier = Modifier.testTag("delete_kiriman_${item.id}")
                    ) {
                        Icon(
                            Icons.Outlined.DeleteOutline,
                            contentDescription = "Hapus kiriman ${item.nomorKiriman}",
                            tint = StatusDanger,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(4.dp))
                        Text("Hapus", color = StatusDanger)
                    }
                }
            }
        }
    }
}

@Composable
private fun RekeningDanMutasiTab(
    rekeningList: List<RekeningPesantren>,
    mutasiList: List<MutasiRekening>,
    canManage: Boolean,
    canDelete: Boolean,
    onCopyAccount: (RekeningPesantren) -> Unit,
    onAddRekening: () -> Unit,
    onRecordMutasi: () -> Unit,
    onToggleActive: (RekeningPesantren) -> Unit,
    onEditRekening: (RekeningPesantren) -> Unit,
    onDeleteRekening: (RekeningPesantren) -> Unit,
    onDeleteMutasi: (MutasiRekening) -> Unit,
    modifier: Modifier = Modifier
) {
    val activeCount = rekeningList.count { it.isActive }
    val totalSaldo = rekeningList.sumOf { it.saldoTercatat }
    val cocokCount = mutasiList.count { it.statusCocok == "Otomatis Cocok" }

    LazyColumn(
        modifier = modifier.fillMaxWidth(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 92.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item(key = "info_sync_honest") {
            Surface(shape = RoundedCornerShape(12.dp), color = StatusInfoBg, modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier.padding(12.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.Top
                ) {
                    Icon(Icons.Outlined.Sync, contentDescription = null, tint = StatusInfo, modifier = Modifier.size(18.dp))
                    Text(
                        "Konfirmasi otomatis mencocokkan transfer dengan mutasi rekening yang dicatat/disinkronkan Super Admin & Admin Terpadu di aplikasi (belum terhubung ke API bank langsung).",
                        style = MaterialTheme.typography.labelSmall,
                        color = StatusInfo
                    )
                }
            }
        }

        item(key = "stat_rekening") {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                RimutStatCard(
                    "Rekening Aktif",
                    activeCount.toString(),
                    "Dari ${rekeningList.size} rekening terdaftar",
                    Icons.Outlined.AccountBalance,
                    Emerald800,
                    Modifier.weight(1f)
                )
                RimutStatCard(
                    "Saldo Tercatat",
                    Formatters.formatRupiahCompact(totalSaldo),
                    "$cocokCount mutasi otomatis cocok",
                    Icons.Outlined.Savings,
                    StatusSuccess,
                    Modifier.weight(1f)
                )
            }
        }

        if (canManage) {
            item(key = "manage_rekening_actions") {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Button(
                        onClick = onAddRekening,
                        modifier = Modifier.weight(1f).testTag("btn_tambah_rekening")
                    ) {
                        Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Tambah Rekening", maxLines = 1)
                    }
                    FilledTonalButton(
                        onClick = onRecordMutasi,
                        modifier = Modifier.weight(1f).testTag("btn_catat_mutasi")
                    ) {
                        Icon(Icons.Outlined.Sync, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Mutasi Masuk", maxLines = 1)
                    }
                }
            }
        }

        item(key = "header_daftar_rek") {
            SectionHeader(
                "Daftar Rekening Resmi Pesantren",
                "Ditampilkan otomatis pada formulir Kirim Uang sesuai peruntukan"
            )
        }

        if (rekeningList.isEmpty()) {
            item(key = "empty_rekening") {
                EmptyStateCard(
                    "Belum Ada Rekening Resmi",
                    "Tambahkan rekening resmi pesantren agar pengirim memilih tujuan transfer yang benar.",
                    Icons.Outlined.AccountBalance
                )
            }
        } else {
            items(rekeningList, key = { "rek_${it.id}" }) { rek ->
                val (kpBg, kpFg) = keperluanBadgeColors(rek.peruntukan)
                ElevatedCard(shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                                Text(rek.namaBank, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = Emerald800)
                                StatusPill(rek.peruntukan, kpBg, kpFg)
                            }
                            val stBg = if (rek.isActive) StatusSuccess.copy(alpha = 0.14f) else MaterialTheme.colorScheme.surfaceVariant
                            val stFg = if (rek.isActive) StatusSuccess else MaterialTheme.colorScheme.onSurfaceVariant
                            StatusPill(if (rek.isActive) "Aktif" else "Nonaktif", stBg, stFg)
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(rek.nomorRekening, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                Text("a.n. ${rek.atasNama}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            IconButton(
                                onClick = { onCopyAccount(rek) },
                                modifier = Modifier.testTag("copy_rek_${rek.id}")
                            ) {
                                Icon(
                                    Icons.Outlined.ContentCopy,
                                    contentDescription = "Salin nomor rekening ${rek.namaBank}",
                                    tint = Emerald800,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }

                        Surface(shape = RoundedCornerShape(10.dp), color = Emerald50, modifier = Modifier.fillMaxWidth()) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text("Saldo Tercatat", style = MaterialTheme.typography.labelSmall, color = Emerald900)
                                Text(
                                    Formatters.formatRupiah(rek.saldoTercatat),
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = Emerald800
                                )
                            }
                        }

                        if (rek.catatan.isNotBlank()) {
                            Text(rek.catatan, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }

                        if (canManage) {
                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Text("Aktif", style = MaterialTheme.typography.labelMedium)
                                    Switch(
                                        checked = rek.isActive,
                                        onCheckedChange = { onToggleActive(rek) },
                                        modifier = Modifier.testTag("switch_rek_${rek.id}")
                                    )
                                }
                                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                    TextButton(
                                        onClick = { onEditRekening(rek) },
                                        modifier = Modifier.testTag("edit_rek_${rek.id}")
                                    ) {
                                        Icon(
                                            Icons.Outlined.Edit,
                                            contentDescription = null,
                                            tint = Emerald800,
                                            modifier = Modifier.size(18.dp)
                                        )
                                        Spacer(Modifier.width(4.dp))
                                        Text("Ubah", color = Emerald800)
                                    }
                                    TextButton(
                                        onClick = { onDeleteRekening(rek) },
                                        modifier = Modifier.testTag("delete_rek_${rek.id}")
                                    ) {
                                        Icon(
                                            Icons.Outlined.DeleteOutline,
                                            contentDescription = null,
                                            tint = StatusDanger,
                                            modifier = Modifier.size(18.dp)
                                        )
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

        item(key = "header_riwayat_mutasi") {
            SectionHeader(
                "Riwayat Mutasi Rekening",
                "Setiap mutasi masuk otomatis mencocokkan kiriman yang menunggu"
            )
        }

        if (mutasiList.isEmpty()) {
            item(key = "empty_mutasi") {
                EmptyStateCard(
                    "Belum Ada Mutasi Tercatat",
                    "Catat mutasi dana masuk dari rekening resmi agar kiriman yang cocok langsung terkonfirmasi otomatis.",
                    Icons.Outlined.ReceiptLong
                )
            }
        } else {
            items(mutasiList, key = { "mts_${it.id}" }) { m ->
                val isCocok = m.statusCocok == "Otomatis Cocok"
                ElevatedCard(shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    "${m.namaBank} • ${m.nomorRekening}",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    Formatters.formatShortDateId(m.tanggal),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            StatusPill(
                                m.statusCocok,
                                if (isCocok) StatusSuccess.copy(alpha = 0.14f) else StatusWarning.copy(alpha = 0.16f),
                                if (isCocok) StatusSuccess else StatusWarning
                            )
                        }
                        Text(
                            "+${Formatters.formatRupiah(m.nominal)}",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = StatusSuccess
                        )
                        if (m.pengirim.isNotBlank()) {
                            Text("Pengirim: ${m.pengirim}", style = MaterialTheme.typography.bodySmall)
                        }
                        if (m.kodeReferensi.isNotBlank()) {
                            Text("Ref: ${m.kodeReferensi}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        if (m.matchedKirimanNomor.isNotBlank()) {
                            Text(
                                "Cocok dengan: ${m.matchedKirimanNomor}",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = StatusSuccess
                            )
                        }
                        if (canDelete) {
                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.End
                            ) {
                                TextButton(
                                    onClick = { onDeleteMutasi(m) },
                                    modifier = Modifier.testTag("delete_mutasi_${m.id}")
                                ) {
                                    Icon(
                                        Icons.Outlined.DeleteOutline,
                                        contentDescription = "Hapus mutasi ${m.namaBank}",
                                        tint = StatusDanger,
                                        modifier = Modifier.size(18.dp)
                                    )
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

@Composable
private fun KirimUangFormDialog(
    initialKeperluan: String,
    allowedKeperluanOptions: List<String>,
    sendCandidates: List<com.example.data.model.Santri>,
    activeRekening: List<RekeningPesantren>,
    isZakatShodaqohOnly: Boolean,
    onCopyAccount: (RekeningPesantren) -> Unit,
    onLoadError: () -> Unit,
    onDismiss: () -> Unit,
    onSubmit: (
        keperluan: String,
        targetSantri: com.example.data.model.Santri?,
        finalJenis: String,
        totalNominal: Long,
        nomBulanan: Long,
        nomMakan: Long,
        metode: String,
        rekening: RekeningPesantren?,
        catatan: String,
        proofUri: String
    ) -> Unit
) {
    val context = LocalContext.current
    var keperluan by remember(initialKeperluan) { mutableStateOf(initialKeperluan) }
    var selectedIdx by remember { mutableStateOf(0) }
    var jenisAnak by remember { mutableStateOf(SantriFinanceHelper.KATEGORI_BULANAN) }
    var jenisZakat by remember { mutableStateOf("Zakat Maal") }
    var jenisShodaqoh by remember { mutableStateOf("Shodaqoh Umum") }
    var nominalStr by remember { mutableStateOf("200000") }
    var metodeManual by remember { mutableStateOf("Transfer BSI") }
    var selectedRekId by remember { mutableStateOf(0) }
    var catatan by remember { mutableStateOf("") }
    var proofUri by remember { mutableStateOf("") }

    val matchingRekening = remember(activeRekening, keperluan) {
        activeRekening.filter { it.peruntukan == "Semua" || it.peruntukan == keperluan }
            .ifEmpty { activeRekening }
    }

    LaunchedEffect(matchingRekening) {
        if (matchingRekening.none { it.id == selectedRekId }) {
            selectedRekId = matchingRekening.firstOrNull()?.id ?: 0
        }
    }

    val selectedRekening = matchingRekening.firstOrNull { it.id == selectedRekId }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) {
            ProofStorageHelper.copyProofImage(context, uri)
                .onSuccess { proofUri = it }
                .onFailure { onLoadError() }
        }
    }

    val totalNominal = nominalStr.toLongOrNull() ?: 0L
    val hasTarget = keperluan != "Kirim Uang Anak" || sendCandidates.isNotEmpty()

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (isZakatShodaqohOnly) "Kirim Zakat / Shodaqoh" else "Kirim Uang") },
        text = {
            Column(modifier = Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("Keperluan Pengiriman:", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(allowedKeperluanOptions, key = { "dlg_kp_$it" }) { opt ->
                        FilterChip(
                            selected = keperluan == opt,
                            onClick = { keperluan = opt },
                            label = { Text(opt) }
                        )
                    }
                }

                when (keperluan) {
                    "Kirim Uang Anak" -> {
                        if (sendCandidates.isNotEmpty()) {
                            Text("Pilih Anak / Santri:", style = MaterialTheme.typography.labelMedium)
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                items(sendCandidates.indices.toList(), key = { "snt_$it" }) { i ->
                                    FilterChip(
                                        selected = selectedIdx == i,
                                        onClick = { selectedIdx = i },
                                        label = { Text(sendCandidates[i].namaLengkap.split(" ").first()) }
                                    )
                                }
                            }
                        }
                        Text("Jenis Uang Santri (Tidak Digabung):", style = MaterialTheme.typography.labelMedium)
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            items(SantriFinanceHelper.transferOptions, key = { "ja_$it" }) { j ->
                                FilterChip(
                                    selected = jenisAnak == j,
                                    onClick = { jenisAnak = j },
                                    label = { Text(j) },
                                    modifier = Modifier.testTag("jenis_anak_${j.lowercase().replace(" ", "_")}")
                                )
                            }
                        }
                        if (sendCandidates.isNotEmpty()) {
                            val targetName = sendCandidates.getOrElse(selectedIdx) { sendCandidates.first() }.namaLengkap
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = if (jenisAnak == SantriFinanceHelper.KATEGORI_JAJAN) Gold50 else Emerald50,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    "Tercatat ke: $targetName — $jenisAnak",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = if (jenisAnak == SantriFinanceHelper.KATEGORI_JAJAN) Gold700 else Emerald900,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                                )
                            }
                        }
                        OutlinedTextField(
                            value = nominalStr,
                            onValueChange = { nominalStr = it.filter { ch -> ch.isDigit() } },
                            label = { Text("Nominal $jenisAnak (Rp)") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth().testTag("input_nominal_kiriman_anak")
                        )
                    }
                    "Zakat" -> {
                        Text("Jenis Zakat:", style = MaterialTheme.typography.labelMedium)
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            items(listOf("Zakat Maal", "Zakat Fitrah", "Fidyah"), key = { "jz_$it" }) { j ->
                                FilterChip(selected = jenisZakat == j, onClick = { jenisZakat = j }, label = { Text(j) })
                            }
                        }
                        OutlinedTextField(
                            value = nominalStr,
                            onValueChange = { nominalStr = it.filter { ch -> ch.isDigit() } },
                            label = { Text("Nominal Zakat (Rp)") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                    else -> {
                        Text("Jenis Shodaqoh:", style = MaterialTheme.typography.labelMedium)
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            items(listOf("Shodaqoh Umum", "Shodaqoh Pembangunan", "Shodaqoh Jumat", "Wakaf Tunai"), key = { "js_$it" }) { j ->
                                FilterChip(selected = jenisShodaqoh == j, onClick = { jenisShodaqoh = j }, label = { Text(j) })
                            }
                        }
                        OutlinedTextField(
                            value = nominalStr,
                            onValueChange = { nominalStr = it.filter { ch -> ch.isDigit() } },
                            label = { Text("Nominal Shodaqoh (Rp)") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }

                if (matchingRekening.isNotEmpty()) {
                    Text("Rekening Resmi Tujuan:", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(matchingRekening, key = { "dlg_rek_${it.id}" }) { rek ->
                            FilterChip(
                                selected = selectedRekening?.id == rek.id,
                                onClick = { selectedRekId = rek.id },
                                label = { Text(rek.namaBank) }
                            )
                        }
                    }
                    selectedRekening?.let { rek ->
                        Surface(shape = RoundedCornerShape(12.dp), color = Emerald50, modifier = Modifier.fillMaxWidth()) {
                            Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text("${rek.namaBank} • ${rek.peruntukan}", style = MaterialTheme.typography.labelSmall, color = Emerald900)
                                        Text(rek.nomorRekening, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = Emerald800)
                                        Text("a.n. ${rek.atasNama}", style = MaterialTheme.typography.labelSmall, color = Emerald900)
                                    }
                                    IconButton(
                                        onClick = { onCopyAccount(rek) },
                                        modifier = Modifier.testTag("copy_rek_dialog")
                                    ) {
                                        Icon(
                                            Icons.Outlined.ContentCopy,
                                            contentDescription = "Salin nomor rekening ${rek.namaBank}",
                                            tint = Emerald800,
                                            modifier = Modifier.size(20.dp)
                                        )
                                    }
                                }
                                Text(
                                    "Jika dana sudah tercatat masuk mutasi rekening ini, status langsung terkonfirmasi otomatis.",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = StatusInfo
                                )
                            }
                        }
                    }
                } else {
                    Text("Metode Pengiriman:", style = MaterialTheme.typography.labelMedium)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(listOf("Transfer BSI", "Transfer BRI", "Transfer BCA", "Transfer Mandiri", "Tunai"), key = { "mtd_$it" }) { m ->
                            FilterChip(selected = metodeManual == m, onClick = { metodeManual = m }, label = { Text(m) })
                        }
                    }
                }

                OutlinedTextField(
                    catatan,
                    { catatan = it },
                    label = {
                        Text(
                            when (keperluan) {
                                "Zakat" -> "Doa / Catatan Muzaki"
                                "Shodaqoh" -> "Niat / Peruntukan / Catatan"
                                else -> "Catatan untuk Anak / Admin"
                            }
                        )
                    },
                    modifier = Modifier.fillMaxWidth()
                )

                OutlinedButton(
                    onClick = { picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
                    modifier = Modifier.fillMaxWidth().testTag("pick_proof_kiriman")
                ) {
                    Icon(Icons.Outlined.AddAPhoto, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(if (proofUri.isBlank()) "Lampirkan Foto Bukti Pengiriman" else "Ganti Foto Bukti ✓")
                }
                if (proofUri.isNotBlank()) {
                    AsyncImage(
                        model = proofUri,
                        contentDescription = "Pratinjau bukti pengiriman",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(140.dp)
                            .clip(RoundedCornerShape(12.dp))
                    )
                }
            }
        },
        confirmButton = {
            Button(
                enabled = totalNominal > 0L && proofUri.isNotBlank() && hasTarget,
                onClick = {
                    val finalJenis = when (keperluan) {
                        "Zakat" -> jenisZakat
                        "Shodaqoh" -> jenisShodaqoh
                        else -> jenisAnak
                    }
                    val targetSantri = if (keperluan == "Kirim Uang Anak") sendCandidates[selectedIdx] else null
                    val finalMetode = selectedRekening?.let { "Transfer ${it.namaBank}" } ?: metodeManual
                    onSubmit(
                        keperluan,
                        targetSantri,
                        finalJenis,
                        totalNominal,
                        0L,
                        0L,
                        finalMetode,
                        selectedRekening,
                        catatan,
                        proofUri
                    )
                },
                modifier = Modifier.testTag("submit_kirim_uang")
            ) { Text("Kirim & Simpan") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Batal") } }
    )
}

@Composable
private fun RekeningFormDialog(
    existing: RekeningPesantren?,
    onDismiss: () -> Unit,
    onSave: (bank: String, nomor: String, atasNama: String, peruntukan: String, catatan: String) -> Unit
) {
    val isEdit = existing != null
    var namaBank by remember(existing?.id) { mutableStateOf(existing?.namaBank ?: "BSI") }
    var nomorRek by remember(existing?.id) { mutableStateOf(existing?.nomorRekening.orEmpty()) }
    var atasNama by remember(existing?.id) { mutableStateOf(existing?.atasNama ?: "Ponpes Riyadlul Muttaqien") }
    var peruntukan by remember(existing?.id) { mutableStateOf(existing?.peruntukan ?: "Semua") }
    var catatan by remember(existing?.id) { mutableStateOf(existing?.catatan.orEmpty()) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (isEdit) "Ubah Rekening Resmi" else "Tambah Rekening Resmi") },
        text = {
            Column(modifier = Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("Pilih / Ketik Bank:", style = MaterialTheme.typography.labelMedium)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(listOf("BSI", "BRI", "Mandiri", "BCA", "BNI", "BJB"), key = { "bk_$it" }) { b ->
                        FilterChip(selected = namaBank == b, onClick = { namaBank = b }, label = { Text(b) })
                    }
                }
                OutlinedTextField(
                    value = namaBank,
                    onValueChange = { namaBank = it },
                    label = { Text("Nama Bank") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("input_nama_bank")
                )
                OutlinedTextField(
                    value = nomorRek,
                    onValueChange = { nomorRek = it.filter { ch -> ch.isDigit() || ch == '-' || ch == ' ' } },
                    label = { Text("Nomor Rekening") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("input_nomor_rekening")
                )
                OutlinedTextField(
                    value = atasNama,
                    onValueChange = { atasNama = it },
                    label = { Text("Atas Nama Rekening") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("input_atas_nama")
                )
                Text("Peruntukan Rekening:", style = MaterialTheme.typography.labelMedium)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(listOf("Semua", "Kirim Uang Anak", "Zakat", "Shodaqoh"), key = { "pr_$it" }) { p ->
                        FilterChip(selected = peruntukan == p, onClick = { peruntukan = p }, label = { Text(p) })
                    }
                }
                OutlinedTextField(
                    value = catatan,
                    onValueChange = { catatan = it },
                    label = { Text("Catatan (Opsional)") },
                    modifier = Modifier.fillMaxWidth()
                )
                if (isEdit) {
                    Text(
                        "Saldo tercatat tetap aman dan tidak berubah saat detail rekening diperbarui.",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        },
        confirmButton = {
            Button(
                enabled = namaBank.isNotBlank() && nomorRek.isNotBlank() && atasNama.isNotBlank(),
                onClick = { onSave(namaBank, nomorRek, atasNama, peruntukan, catatan) },
                modifier = Modifier.testTag("submit_tambah_rekening")
            ) { Text(if (isEdit) "Simpan Perubahan" else "Simpan Rekening") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Batal") } }
    )
}

@Composable
private fun RecordMutasiDialog(
    activeRekening: List<RekeningPesantren>,
    onDismiss: () -> Unit,
    onSave: (rekening: RekeningPesantren, nominal: Long, pengirim: String, kodeRef: String) -> Unit
) {
    var selectedIdx by remember { mutableStateOf(0) }
    var nominalStr by remember { mutableStateOf("") }
    var pengirim by remember { mutableStateOf("") }
    var kodeRef by remember { mutableStateOf("") }
    val selectedRek = activeRekening.getOrElse(selectedIdx) { activeRekening.first() }
    val nominal = nominalStr.toLongOrNull() ?: 0L

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Catat Mutasi Rekening Masuk") },
        text = {
            Column(modifier = Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Surface(shape = RoundedCornerShape(10.dp), color = Emerald50, modifier = Modifier.fillMaxWidth()) {
                    Text(
                        "Jika nominal/kode referensi cocok dengan kiriman berstatus Menunggu, kiriman langsung TERKONFIRMASI otomatis.",
                        style = MaterialTheme.typography.labelSmall,
                        color = Emerald900,
                        modifier = Modifier.padding(10.dp)
                    )
                }
                Text("Pilih Rekening Penerima:", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(activeRekening.indices.toList(), key = { "mts_rek_$it" }) { i ->
                        val r = activeRekening[i]
                        FilterChip(
                            selected = selectedIdx == i,
                            onClick = { selectedIdx = i },
                            label = { Text("${r.namaBank} (${r.peruntukan})") }
                        )
                    }
                }
                Text(
                    "${selectedRek.namaBank} • ${selectedRek.nomorRekening} a.n. ${selectedRek.atasNama}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                OutlinedTextField(
                    value = nominalStr,
                    onValueChange = { nominalStr = it.filter { ch -> ch.isDigit() } },
                    label = { Text("Nominal Masuk (Rp)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("input_nominal_mutasi")
                )
                OutlinedTextField(
                    value = pengirim,
                    onValueChange = { pengirim = it },
                    label = { Text("Nama Pengirim di Mutasi") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = kodeRef,
                    onValueChange = { kodeRef = it },
                    label = { Text("Kode Referensi / No. Kiriman (Opsional)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                enabled = nominal > 0L,
                onClick = { onSave(selectedRek, nominal, pengirim, kodeRef) },
                modifier = Modifier.testTag("submit_catat_mutasi")
            ) { Text("Catat & Sinkronkan") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Batal") } }
    )
}
