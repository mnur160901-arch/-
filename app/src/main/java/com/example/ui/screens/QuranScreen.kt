package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.data.quran.QuranQariCatalog
import com.example.data.quran.SurahDetail
import com.example.data.quran.SurahSummary
import com.example.ui.components.*
import com.example.ui.theme.*
import com.example.ui.viewmodel.AudioPlaybackState
import com.example.ui.viewmodel.QuranViewModel
import com.example.util.ExportHelper
import kotlinx.coroutines.launch

@Composable
fun QuranScreen(
    onNotify: (String) -> Unit,
    quranVm: QuranViewModel = viewModel()
) {
    val surahList by quranVm.surahList.collectAsStateWithLifecycle()
    val isLoadingList by quranVm.isLoadingList.collectAsStateWithLifecycle()
    val isOffline by quranVm.isOfflineFallback.collectAsStateWithLifecycle()
    val selectedSurah by quranVm.selectedSurah.collectAsStateWithLifecycle()
    val isLoadingDetail by quranVm.isLoadingDetail.collectAsStateWithLifecycle()
    val tafsirItems by quranVm.tafsirItems.collectAsStateWithLifecycle()
    val isLoadingTafsir by quranVm.isLoadingTafsir.collectAsStateWithLifecycle()
    val readerPrefs by quranVm.readerPrefs.collectAsStateWithLifecycle()
    val audioState by quranVm.audioState.collectAsStateWithLifecycle()

    LaunchedEffect(Unit) {
        quranVm.errorNotice.collect { onNotify(it) }
    }

    var jumpToAyat by remember { mutableStateOf<Int?>(null) }

    BackHandler(enabled = selectedSurah != null) {
        quranVm.closeSurah()
        jumpToAyat = null
    }

    Box(modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        if (selectedSurah != null) {
            SurahReaderView(
                surah = selectedSurah!!,
                isLoadingTafsir = isLoadingTafsir,
                readerPrefs = readerPrefs,
                audioState = audioState,
                jumpToAyat = jumpToAyat,
                onJumpConsumed = { jumpToAyat = null },
                onBack = { quranVm.closeSurah() },
                onPlayFull = {
                    val url = selectedSurah!!.audioFull[readerPrefs.qariId] ?: selectedSurah!!.audioFull.values.firstOrNull()
                    quranVm.playAudio(url, "QS. ${selectedSurah!!.namaLatin} (Penuh)")
                },
                onPlayAyah = { ayat ->
                    val url = ayat.audio[readerPrefs.qariId] ?: ayat.audio.values.firstOrNull()
                    quranVm.playAudio(url, "QS. ${selectedSurah!!.namaLatin} : ${ayat.nomorAyat}")
                },
                onBookmark = { ayatNo -> quranVm.toggleBookmark(selectedSurah!!.nomor, selectedSurah!!.namaLatin, ayatNo) },
                onMarkLastRead = { ayatNo -> quranVm.markLastRead(selectedSurah!!.nomor, selectedSurah!!.namaLatin, ayatNo) },
                onOpenTafsir = { quranVm.loadTafsir(selectedSurah!!.nomor) },
                onUpdateDisplay = quranVm::updateDisplaySettings
            )
        } else {
            SurahDirectoryView(
                surahList = surahList,
                isLoading = isLoadingList,
                isOffline = isOffline,
                readerPrefs = readerPrefs,
                onRefresh = { quranVm.loadSurahList() },
                onOpenSurah = { nomor, targetAyat ->
                    jumpToAyat = targetAyat
                    quranVm.openSurah(nomor)
                },
                onRemoveBookmark = { b -> quranVm.toggleBookmark(b.surahNomor, b.surahName, b.ayatNomor) }
            )
        }

        if (isLoadingDetail) {
            Box(
                modifier = Modifier.fillMaxSize().background(Emerald950.copy(alpha = 0.25f)),
                contentAlignment = Alignment.Center
            ) {
                Surface(shape = RoundedCornerShape(16.dp), color = MaterialTheme.colorScheme.surface) {
                    Row(modifier = Modifier.padding(18.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        CircularProgressIndicator(modifier = Modifier.size(22.dp), strokeWidth = 2.dp)
                        Text("Memuat ayat Al-Qur'an...", style = MaterialTheme.typography.bodyMedium)
                    }
                }
            }
        }

        // Mini Murottal Player Bar
        if (audioState.label.isNotBlank() && (audioState.isPlaying || audioState.isBuffering)) {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = Emerald900,
                shadowElevation = 6.dp,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .padding(12.dp)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.weight(1f)) {
                        if (audioState.isBuffering) {
                            CircularProgressIndicator(color = Gold200, strokeWidth = 2.dp, modifier = Modifier.size(20.dp))
                        } else {
                            Icon(Icons.Outlined.GraphicEq, contentDescription = null, tint = Gold200)
                        }
                        Column {
                            Text(audioState.label, color = PureWhite, style = MaterialTheme.typography.labelLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            val qariName = QuranQariCatalog.list.firstOrNull { it.id == readerPrefs.qariId }?.name ?: "Qari"
                            Text(if (audioState.isBuffering) "Memuat audio..." else qariName, color = Emerald100, style = MaterialTheme.typography.labelSmall, maxLines = 1)
                        }
                    }
                    Row {
                        IconButton(onClick = { quranVm.togglePause() }) {
                            Icon(if (audioState.isPlaying) Icons.Outlined.PauseCircle else Icons.Outlined.PlayCircle, contentDescription = "Jeda/Putar", tint = Gold200)
                        }
                        IconButton(onClick = { quranVm.stopAudio() }) {
                            Icon(Icons.Outlined.StopCircle, contentDescription = "Hentikan", tint = PureWhite)
                        }
                    }
                }
            }
        }
    }

    if (tafsirItems.isNotEmpty() && selectedSurah != null) {
        Dialog(onDismissRequest = { quranVm.clearTafsir() }) {
            Surface(shape = RoundedCornerShape(22.dp), color = MaterialTheme.colorScheme.surface) {
                Column(modifier = Modifier.padding(18.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Tafsir QS. ${selectedSurah!!.namaLatin}", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                    Text("Sumber: Kementerian Agama RI (EQuran.id)", style = MaterialTheme.typography.labelSmall, color = Gold700)
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    tafsirItems.take(15).forEach { t ->
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text("Ayat ${t.ayat}", style = MaterialTheme.typography.labelLarge, color = Emerald800)
                            Text(t.teks, style = MaterialTheme.typography.bodySmall)
                        }
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    }
                    Button(onClick = { quranVm.clearTafsir() }, modifier = Modifier.fillMaxWidth()) {
                        Text("Tutup Tafsir")
                    }
                }
            }
        }
    }
}

@Composable
private fun SurahDirectoryView(
    surahList: List<SurahSummary>,
    isLoading: Boolean,
    isOffline: Boolean,
    readerPrefs: com.example.data.local.QuranReaderPrefs,
    onRefresh: () -> Unit,
    onOpenSurah: (Int, Int?) -> Unit,
    onRemoveBookmark: (com.example.data.quran.QuranBookmarkItem) -> Unit
) {
    var tab by remember { mutableStateOf(0) }
    var search by remember { mutableStateOf("") }
    var filterPlace by remember { mutableStateOf("Semua") }
    val bookmarks = readerPrefs.bookmarkList()

    val filtered = remember(surahList, search, filterPlace) {
        surahList.filter { s ->
            val matchQ = search.isBlank() ||
                s.namaLatin.contains(search, true) ||
                s.arti.contains(search, true) ||
                s.nomor.toString() == search.trim()
            val matchP = filterPlace == "Semua" || s.tempatTurun.equals(filterPlace, true)
            matchQ && matchP
        }
    }

    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Last Read Hero Banner
        item {
            Surface(
                shape = RoundedCornerShape(22.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onOpenSurah(readerPrefs.lastSurahNomor, readerPrefs.lastAyatNomor) }
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(Brush.linearGradient(listOf(Emerald950, Emerald800, Emerald700)))
                        .padding(20.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp), modifier = Modifier.weight(1f)) {
                            Text("TERAKHIR DIBACA", style = MaterialTheme.typography.labelSmall, color = Gold200)
                            Text("QS. ${readerPrefs.lastSurahName}", style = MaterialTheme.typography.headlineLarge, color = PureWhite)
                            Text("Ayat ${readerPrefs.lastAyatNomor} • Ketuk untuk melanjutkan", style = MaterialTheme.typography.bodySmall, color = Emerald100)
                        }
                        Surface(shape = CircleShape, color = Gold500.copy(alpha = 0.22f), modifier = Modifier.size(52.dp)) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(Icons.Outlined.MenuBook, contentDescription = null, tint = Gold200, modifier = Modifier.size(26.dp))
                            }
                        }
                    }
                }
            }
        }

        if (isOffline) {
            item {
                Surface(shape = RoundedCornerShape(12.dp), color = Gold50, modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            "Mode offline: menampilkan surat pilihan. Hubungkan internet untuk 114 surat lengkap & audio.",
                            style = MaterialTheme.typography.labelSmall,
                            color = Gold700,
                            modifier = Modifier.weight(1f)
                        )
                        TextButton(onClick = onRefresh) { Text("Muat Ulang") }
                    }
                }
            }
        }

        item {
            PrimaryTabRow(selectedTabIndex = tab) {
                Tab(tab == 0, { tab = 0 }, text = { Text("Surat (${surahList.size})") })
                Tab(tab == 1, { tab = 1 }, text = { Text("Penanda (${bookmarks.size})") })
            }
        }

        if (tab == 0) {
            item { SearchBarField(search, { search = it }, "Cari surat (Al-Fatihah, Yasin, 36...)") }
            item {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(listOf("Semua", "Mekah", "Madinah")) { p ->
                        FilterChip(filterPlace == p, { filterPlace = p }, label = { Text(p) })
                    }
                }
            }
            if (isLoading && surahList.isEmpty()) {
                item {
                    Box(modifier = Modifier.fillMaxWidth().padding(32.dp), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator()
                    }
                }
            } else {
                items(filtered, key = { it.nomor }) { s ->
                    ElevatedCard(
                        shape = RoundedCornerShape(16.dp),
                        onClick = { onOpenSurah(s.nomor, null) },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(40.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(Emerald50),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(s.nomor.toString(), style = MaterialTheme.typography.titleSmall, color = Emerald900, fontWeight = FontWeight.Bold)
                            }
                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(s.namaLatin, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                Text("${s.arti} • ${s.tempatTurun} • ${s.jumlahAyat} ayat", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            Text(
                                text = s.nama,
                                fontFamily = ArabicFontFamily,
                                fontSize = 22.sp,
                                color = Emerald800
                            )
                        }
                    }
                }
            }
        } else {
            if (bookmarks.isEmpty()) {
                item {
                    EmptyStateCard(
                        "Belum Ada Penanda Ayat",
                        "Tekan ikon bookmark pada ayat saat membaca untuk menyimpannya di sini.",
                        Icons.Outlined.BookmarkBorder
                    )
                }
            } else {
                items(bookmarks, key = { it.encode() }) { b ->
                    ElevatedCard(
                        shape = RoundedCornerShape(14.dp),
                        onClick = { onOpenSurah(b.surahNomor, b.ayatNomor) },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(14.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column {
                                Text("QS. ${b.surahName}", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                Text("Ayat ${b.ayatNomor}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
                            }
                            IconButton(onClick = { onRemoveBookmark(b) }) {
                                Icon(Icons.Filled.Bookmark, contentDescription = "Hapus penanda", tint = Gold600)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SurahReaderView(
    surah: SurahDetail,
    isLoadingTafsir: Boolean,
    readerPrefs: com.example.data.local.QuranReaderPrefs,
    audioState: AudioPlaybackState,
    jumpToAyat: Int?,
    onJumpConsumed: () -> Unit,
    onBack: () -> Unit,
    onPlayFull: () -> Unit,
    onPlayAyah: (com.example.data.quran.QuranAyah) -> Unit,
    onBookmark: (Int) -> Unit,
    onMarkLastRead: (Int) -> Unit,
    onOpenTafsir: () -> Unit,
    onUpdateDisplay: (String, Int, Boolean, Boolean) -> Unit
) {
    val context = LocalContext.current
    val listState = rememberLazyListState()
    val scope = rememberCoroutineScope()
    var showSettings by remember { mutableStateOf(false) }
    val bookmarkSet = remember(readerPrefs.bookmarksRaw) {
        readerPrefs.bookmarkList().filter { it.surahNomor == surah.nomor }.map { it.ayatNomor }.toSet()
    }

    LaunchedEffect(jumpToAyat, surah.nomor) {
        if (jumpToAyat != null && jumpToAyat in 1..surah.ayat.size) {
            scope.launch { listState.animateScrollToItem(jumpToAyat) }
            onJumpConsumed()
        }
    }

    LazyColumn(
        state = listState,
        contentPadding = PaddingValues(start = 14.dp, end = 14.dp, top = 12.dp, bottom = 96.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Header + Controls
        item {
            Surface(shape = RoundedCornerShape(22.dp), modifier = Modifier.fillMaxWidth()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(Brush.linearGradient(listOf(Emerald950, Emerald800)))
                        .padding(16.dp)
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            IconButton(onClick = onBack) {
                                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Kembali", tint = PureWhite)
                            }
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Text(surah.namaLatin, style = MaterialTheme.typography.titleLarge, color = PureWhite, fontWeight = FontWeight.Bold)
                                Text("${surah.arti} • ${surah.tempatTurun} • ${surah.jumlahAyat} ayat", style = MaterialTheme.typography.labelSmall, color = Emerald100)
                            }
                            IconButton(onClick = { showSettings = true }) {
                                Icon(Icons.Outlined.Tune, contentDescription = "Pengaturan baca", tint = Gold200)
                            }
                        }
                        if (surah.nomor != 1 && surah.nomor != 9) {
                            Text(
                                text = "بِسْمِ اللّٰهِ الرَّحْمٰنِ الرَّحِيْمِ",
                                fontFamily = ArabicFontFamily,
                                fontSize = 26.sp,
                                color = Gold200,
                                textAlign = TextAlign.Center
                            )
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            FilledTonalButton(
                                onClick = onPlayFull,
                                colors = ButtonDefaults.filledTonalButtonColors(containerColor = Gold500, contentColor = Emerald950)
                            ) {
                                Icon(Icons.Outlined.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Murottal")
                            }
                            OutlinedButton(
                                onClick = onOpenTafsir,
                                enabled = !isLoadingTafsir,
                                colors = ButtonDefaults.outlinedButtonColors(contentColor = PureWhite)
                            ) {
                                Icon(Icons.Outlined.LibraryBooks, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text(if (isLoadingTafsir) "Memuat..." else "Tafsir")
                            }
                        }
                    }
                }
            }
        }

        // Ayat List
        items(surah.ayat, key = { it.nomorAyat }) { ayat ->
            val isBookmarked = ayat.nomorAyat in bookmarkSet
            val isLastRead = readerPrefs.lastSurahNomor == surah.nomor && readerPrefs.lastAyatNomor == ayat.nomorAyat
            val isThisPlaying = audioState.label == "QS. ${surah.namaLatin} : ${ayat.nomorAyat}" && audioState.isPlaying

            ElevatedCard(
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.elevatedCardColors(
                    containerColor = if (isThisPlaying) Emerald50 else MaterialTheme.colorScheme.surface
                ),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                modifier = Modifier.size(32.dp).clip(CircleShape).background(Emerald100),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(ayat.nomorAyat.toString(), style = MaterialTheme.typography.labelLarge, color = Emerald900, fontWeight = FontWeight.Bold)
                            }
                            if (isLastRead) {
                                StatusPill("Terakhir", Gold50, Gold700)
                            }
                        }
                        Row {
                            IconButton(onClick = { onPlayAyah(ayat) }) {
                                Icon(
                                    if (isThisPlaying) Icons.Outlined.PauseCircle else Icons.Outlined.PlayCircle,
                                    contentDescription = "Putar ayat ${ayat.nomorAyat}",
                                    tint = Emerald700
                                )
                            }
                            IconButton(onClick = { onBookmark(ayat.nomorAyat) }) {
                                Icon(
                                    if (isBookmarked) Icons.Filled.Bookmark else Icons.Outlined.BookmarkBorder,
                                    contentDescription = "Penanda ayat",
                                    tint = if (isBookmarked) Gold600 else InkMuted
                                )
                            }
                            IconButton(onClick = { onMarkLastRead(ayat.nomorAyat) }) {
                                Icon(Icons.Outlined.Flag, contentDescription = "Tandai terakhir dibaca", tint = if (isLastRead) Emerald800 else InkMuted)
                            }
                            IconButton(onClick = {
                                val text = "${ayat.teksArab}\n\n${ayat.teksLatin}\n\n\"${ayat.teksIndonesia}\"\n— QS. ${surah.namaLatin} : ${ayat.nomorAyat}\n(MY RIMUT)"
                                ExportHelper.shareTextWhatsAppOrChooser(context, text, "QS. ${surah.namaLatin}:${ayat.nomorAyat}")
                            }) {
                                Icon(Icons.Outlined.Share, contentDescription = "Bagikan ayat", tint = InkMuted)
                            }
                        }
                    }

                    Text(
                        text = ayat.teksArab,
                        style = MaterialTheme.typography.bodyLarge.copy(
                            fontFamily = ArabicFontFamily,
                            fontSize = readerPrefs.arabicFontSp.sp,
                            lineHeight = (readerPrefs.arabicFontSp * 1.95f).sp,
                            textDirection = TextDirection.Rtl
                        ),
                        textAlign = TextAlign.End,
                        modifier = Modifier.fillMaxWidth()
                    )

                    if (readerPrefs.showLatin) {
                        Text(ayat.teksLatin, style = MaterialTheme.typography.bodySmall, color = Emerald700, fontWeight = FontWeight.Medium)
                    }
                    if (readerPrefs.showTranslation) {
                        Text(ayat.teksIndonesia, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurface)
                    }
                }
            }
        }
    }

    if (showSettings) {
        var fontSp by remember { mutableStateOf(readerPrefs.arabicFontSp.toFloat()) }
        var showLatin by remember { mutableStateOf(readerPrefs.showLatin) }
        var showTrans by remember { mutableStateOf(readerPrefs.showTranslation) }
        var qariId by remember { mutableStateOf(readerPrefs.qariId) }

        AlertDialog(
            onDismissRequest = { showSettings = false },
            title = { Text("Pengaturan Tampilan & Qari") },
            text = {
                Column(modifier = Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Ukuran Huruf Arab: ${fontSp.toInt()} sp", style = MaterialTheme.typography.labelLarge)
                    Slider(fontSp, { fontSp = it }, valueRange = 22f..38f)
                    AlarmToggleRow("Tampilkan Latin (Transliterasi)", showLatin) { showLatin = it }
                    AlarmToggleRow("Tampilkan Terjemahan Indonesia", showTrans) { showTrans = it }
                    Text("Pilih Qari Murottal", style = MaterialTheme.typography.labelLarge)
                    QuranQariCatalog.list.forEach { q ->
                        Row(
                            modifier = Modifier.fillMaxWidth().clickable { qariId = q.id }.padding(vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            RadioButton(selected = qariId == q.id, onClick = { qariId = q.id })
                            Text(q.name, style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }
            },
            confirmButton = {
                Button(onClick = {
                    onUpdateDisplay(qariId, fontSp.toInt(), showLatin, showTrans)
                    showSettings = false
                }) { Text("Terapkan") }
            },
            dismissButton = { TextButton(onClick = { showSettings = false }) { Text("Batal") } }
        )
    }
}
