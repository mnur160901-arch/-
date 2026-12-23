package com.example.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.example.R
import com.example.data.model.DailyQuote
import com.example.data.model.IslamicArticle
import com.example.data.model.IslamicMedia
import com.example.data.model.RoleAccess
import com.example.ui.components.*
import com.example.ui.theme.*
import com.example.ui.viewmodel.MainViewModel
import com.example.util.ExportHelper
import com.example.util.Formatters
import com.example.util.ProofStorageHelper

@Composable
fun QuotesScreen(vm: MainViewModel) {
    val context = LocalContext.current
    val role by vm.currentRole.collectAsStateWithLifecycle()
    val quotes by vm.quotes.collectAsStateWithLifecycle()
    val canManage = RoleAccess.canManageQuotes(role)
    var showOnlyFav by remember { mutableStateOf(false) }
    var showAdd by remember { mutableStateOf(false) }
    var imagePreview by remember { mutableStateOf<DailyQuote?>(null) }
    var deleteQuoteTarget by remember { mutableStateOf<DailyQuote?>(null) }
    val canDelete = RoleAccess.canDeleteData(role)

    val displayed = if (showOnlyFav) quotes.filter { it.isFavorite } else quotes

    Box(modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        LazyColumn(
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 92.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            if (canManage) {
                item {
                    Surface(shape = RoundedCornerShape(12.dp), color = Emerald50, modifier = Modifier.fillMaxWidth()) {
                        Text(
                            "Khusus Super Admin (Pengembang) & Admin Terpadu: Anda dapat mengunggah quote Islami beserta gambar.",
                            style = MaterialTheme.typography.labelSmall,
                            color = Emerald900,
                            modifier = Modifier.padding(12.dp)
                        )
                    }
                }
            }
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(!showOnlyFav, { showOnlyFav = false }, label = { Text("Semua Quotes") })
                    FilterChip(showOnlyFav, { showOnlyFav = true }, label = { Text("Favorit Saya") })
                }
            }
            if (displayed.isEmpty()) {
                item { EmptyStateCard("Belum Ada Quotes", "Tambahkan atau tandai favorit kutipan Islami terpercaya.") }
            } else {
                items(displayed, key = { "qt_${it.id}" }) { q ->
                    ElevatedCard(shape = RoundedCornerShape(20.dp), modifier = Modifier.fillMaxWidth()) {
                        Column {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 160.dp)
                                    .clip(RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp))
                                    .clickable(enabled = q.imageUri.isNotBlank()) { imagePreview = q }
                            ) {
                                if (q.imageUri.isNotBlank()) {
                                    AsyncImage(
                                        model = q.imageUri,
                                        contentDescription = q.judul,
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier.matchParentSize()
                                    )
                                    Box(
                                        modifier = Modifier
                                            .matchParentSize()
                                            .background(Emerald950.copy(alpha = 0.62f))
                                    )
                                } else {
                                    Image(
                                        painter = painterResource(id = R.drawable.img_quotes_bg),
                                        contentDescription = q.judul,
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier.matchParentSize()
                                    )
                                }
                                Column(modifier = Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(q.judul.uppercase(), style = MaterialTheme.typography.labelSmall, color = Gold200)
                                        if (q.imageUri.isNotBlank()) {
                                            Icon(Icons.Outlined.ZoomIn, contentDescription = "Perbesar gambar quote", tint = Gold200, modifier = Modifier.size(18.dp))
                                        }
                                    }
                                    Text("“${q.kutipan}”", style = MaterialTheme.typography.titleMedium, color = PureWhite, fontWeight = FontWeight.SemiBold)
                                    Text("— ${q.sumber} (${q.referensi})", style = MaterialTheme.typography.labelSmall, color = Emerald100)
                                }
                            }
                            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text(q.penjelasan, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                    Text(Formatters.formatShortDateId(q.tanggal), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                                    Row {
                                        IconButton(onClick = { vm.toggleQuoteFav(q) }) {
                                            Icon(
                                                if (q.isFavorite) Icons.Filled.Favorite else Icons.Outlined.FavoriteBorder,
                                                contentDescription = "Favorit",
                                                tint = if (q.isFavorite) StatusDanger else InkMuted
                                            )
                                        }
                                        IconButton(onClick = {
                                            val text = "“${q.kutipan}”\n— ${q.sumber} (${q.referensi})\n\n${q.penjelasan}\n\n(MY RIMUT - Pondok Pesantren Riyadlul Muttaqien)"
                                            ExportHelper.shareTextWhatsAppOrChooser(context, text, q.judul)
                                        }) {
                                            Icon(Icons.Outlined.Share, contentDescription = "Bagikan WhatsApp", tint = Emerald700)
                                        }
                                        if (canDelete) {
                                            IconButton(
                                                onClick = { deleteQuoteTarget = q },
                                                modifier = Modifier.testTag("delete_quote_${q.id}")
                                            ) {
                                                Icon(Icons.Outlined.DeleteOutline, contentDescription = "Hapus quote ${q.judul}", tint = StatusDanger)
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
        if (canManage) {
            ExtendedFloatingActionButton(
                onClick = { showAdd = true },
                icon = { Icon(Icons.Default.Add, contentDescription = null) },
                text = { Text("Upload Quote") },
                modifier = Modifier.align(Alignment.BottomEnd).padding(16.dp).testTag("fab_upload_quote")
            )
        }
    }

    if (showAdd) {
        var judul by remember { mutableStateOf("") }
        var kutipan by remember { mutableStateOf("") }
        var sumber by remember { mutableStateOf("") }
        var ref by remember { mutableStateOf("") }
        var jelaskan by remember { mutableStateOf("") }
        var imageUri by remember { mutableStateOf("") }

        val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
            if (uri != null) {
                ProofStorageHelper.copyProofImage(context, uri)
                    .onSuccess { imageUri = it }
                    .onFailure { vm.showMessage("Gagal memuat gambar quote.") }
            }
        }

        AlertDialog(
            onDismissRequest = { showAdd = false },
            title = { Text("Upload Quote Islami") },
            text = {
                Column(modifier = Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(judul, { judul = it }, label = { Text("Judul / Tema") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(kutipan, { kutipan = it }, label = { Text("Kutipan (sumber valid)") }, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(sumber, { sumber = it }, label = { Text("Penulis / Perawi") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(ref, { ref = it }, label = { Text("Referensi Ayat / Hadis / Kitab") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(jelaskan, { jelaskan = it }, label = { Text("Penjelasan Singkat") }, modifier = Modifier.fillMaxWidth())

                    OutlinedButton(
                        onClick = { picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
                        modifier = Modifier.fillMaxWidth().testTag("pick_quote_image")
                    ) {
                        Icon(Icons.Outlined.AddPhotoAlternate, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(if (imageUri.isBlank()) "Pilih Gambar Quote (Wajib)" else "Ganti Gambar Quote ✓")
                    }
                    if (imageUri.isNotBlank()) {
                        AsyncImage(
                            model = imageUri,
                            contentDescription = "Pratinjau gambar quote",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(140.dp)
                                .clip(RoundedCornerShape(12.dp))
                        )
                    } else {
                        Text(
                            "Sertakan gambar latar atau poster quote sebelum menerbitkan.",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            },
            confirmButton = {
                Button(
                    enabled = kutipan.isNotBlank() && sumber.isNotBlank() && imageUri.isNotBlank(),
                    onClick = {
                        vm.addQuote(
                            judul = judul.ifBlank { "Hikmah Harian" },
                            kutipan = kutipan.trim(),
                            sumber = sumber.trim(),
                            ref = ref.trim(),
                            penjelasan = jelaskan.trim(),
                            imageUri = imageUri
                        )
                        showAdd = false
                    },
                    modifier = Modifier.testTag("submit_upload_quote")
                ) { Text("Terbitkan") }
            },
            dismissButton = { TextButton(onClick = { showAdd = false }) { Text("Batal") } }
        )
    }

    imagePreview?.let { q ->
        ProofFullscreenDialog(
            uri = q.imageUri,
            title = q.judul,
            subtitle = "— ${q.sumber} (${q.referensi})",
            onDismiss = { imagePreview = null }
        )
    }

    deleteQuoteTarget?.let { q ->
        ConfirmDeleteDialog(
            title = "Hapus Quote Islami?",
            message = "Quote \"${q.judul}\" akan dihapus permanen.",
            confirmTag = "confirm_delete_quote",
            onDismiss = { deleteQuoteTarget = null },
            onConfirm = {
                vm.deleteQuote(q)
                deleteQuoteTarget = null
            }
        )
    }
}

@Composable
fun KajianIslamiScreen(vm: MainViewModel) {
    val context = LocalContext.current
    val role by vm.currentRole.collectAsStateWithLifecycle()
    val articles by vm.articles.collectAsStateWithLifecycle()
    val mediaList by vm.mediaList.collectAsStateWithLifecycle()
    val canManageArtikel = RoleAccess.canManageArtikel(role)
    val canManageMedia = RoleAccess.canManageDakwah(role)

    var tab by remember { mutableStateOf(0) }
    var readerArticle by remember { mutableStateOf<IslamicArticle?>(null) }
    var showAddArticle by remember { mutableStateOf(false) }
    var showAddMedia by remember { mutableStateOf(false) }
    var deleteArticleTarget by remember { mutableStateOf<IslamicArticle?>(null) }
    var deleteMediaTarget by remember { mutableStateOf<IslamicMedia?>(null) }
    val canDelete = RoleAccess.canDeleteData(role)

    Box(modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        LazyColumn(
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 92.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (canManageArtikel && tab == 0) {
                item {
                    Surface(shape = RoundedCornerShape(12.dp), color = Emerald50, modifier = Modifier.fillMaxWidth()) {
                        Text(
                            "Upload Artikel Kajian dibuka untuk Super Admin (Pengembang), Admin Terpadu, Pimpinan, dan Ustaz.",
                            style = MaterialTheme.typography.labelSmall,
                            color = Emerald900,
                            modifier = Modifier.padding(12.dp)
                        )
                    }
                }
            }
            item {
                PrimaryTabRow(selectedTabIndex = tab) {
                    Tab(tab == 0, { tab = 0 }, text = { Text("Artikel Mini") })
                    Tab(tab == 1, { tab = 1 }, text = { Text("Ceramah Audio/Video") })
                }
            }
            if (tab == 0) {
                items(articles, key = { "art_${it.id}" }) { a ->
                    ElevatedCard(
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier.fillMaxWidth().clickable { readerArticle = a }
                    ) {
                        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                StatusPill(a.kategori, Emerald50, Emerald800)
                                Text(if (a.isWeekly) "Mingguan" else "Harian", style = MaterialTheme.typography.labelSmall, color = Gold700, fontWeight = FontWeight.Bold)
                            }
                            Text(a.judul, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            Text(a.isi, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2, overflow = TextOverflow.Ellipsis)
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                Text("${a.penulis} • ${a.estimasiMenit} mnt baca", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                                Row {
                                    IconButton(onClick = { vm.toggleArticleFav(a) }) {
                                        Icon(if (a.isFavorite) Icons.Filled.Favorite else Icons.Outlined.FavoriteBorder, contentDescription = "Favorit", tint = if (a.isFavorite) StatusDanger else InkMuted)
                                    }
                                    IconButton(onClick = {
                                        ExportHelper.shareTextWhatsAppOrChooser(context, "*${a.judul}*\nOleh ${a.penulis}\n\n${a.isi}\n\nReferensi: ${a.referensi}", a.judul)
                                    }) {
                                        Icon(Icons.Outlined.Share, contentDescription = "Bagikan", tint = Emerald700)
                                    }
                                    if (canDelete) {
                                        IconButton(
                                            onClick = { deleteArticleTarget = a },
                                            modifier = Modifier.testTag("delete_artikel_${a.id}")
                                        ) {
                                            Icon(Icons.Outlined.DeleteOutline, contentDescription = "Hapus artikel ${a.judul}", tint = StatusDanger)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            } else {
                items(mediaList, key = { "med_${it.id}" }) { m ->
                    ElevatedCard(shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth()) {
                        Row(modifier = Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = if (m.jenis == "VIDEO") StatusInfoBg else Gold50,
                                modifier = Modifier.size(54.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        if (m.jenis == "VIDEO") Icons.Outlined.PlayCircle else Icons.Outlined.Headphones,
                                        contentDescription = m.jenis,
                                        tint = if (m.jenis == "VIDEO") StatusInfo else Gold700,
                                        modifier = Modifier.size(28.dp)
                                    )
                                }
                            }
                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(m.judul, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                Text("${m.penceramah} • ${m.durasi}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
                                Text(m.deskripsi, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2, overflow = TextOverflow.Ellipsis)
                            }
                            IconButton(onClick = {
                                try {
                                    context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(m.mediaUrl)))
                                } catch (_: Exception) {
                                    vm.showMessage("Tautan media belum aktif pada perangkat.")
                                }
                            }) {
                                Icon(Icons.Outlined.OpenInNew, contentDescription = "Putar")
                            }
                            if (canDelete) {
                                IconButton(
                                    onClick = { deleteMediaTarget = m },
                                    modifier = Modifier.testTag("delete_media_${m.id}")
                                ) {
                                    Icon(Icons.Outlined.DeleteOutline, contentDescription = "Hapus media ${m.judul}", tint = StatusDanger)
                                }
                            }
                        }
                    }
                }
            }
        }
        val showFab = if (tab == 0) canManageArtikel else canManageMedia
        if (showFab) {
            ExtendedFloatingActionButton(
                onClick = { if (tab == 0) showAddArticle = true else showAddMedia = true },
                icon = { Icon(Icons.Default.Add, contentDescription = null) },
                text = { Text(if (tab == 0) "Tulis Artikel" else "Tambah Ceramah") },
                modifier = Modifier.align(Alignment.BottomEnd).padding(16.dp).testTag("fab_kajian_islami")
            )
        }
    }

    readerArticle?.let { a ->
        Dialog(onDismissRequest = { readerArticle = null }) {
            Surface(shape = RoundedCornerShape(22.dp), color = MaterialTheme.colorScheme.surface) {
                Column(modifier = Modifier.padding(20.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    StatusPill(a.kategori, Emerald50, Emerald800)
                    Text(a.judul, style = MaterialTheme.typography.headlineLarge)
                    Text("Oleh ${a.penulis} • ${Formatters.formatDateId(a.tanggalPublikasi)} • ${a.estimasiMenit} mnt", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    Text(a.isi, style = MaterialTheme.typography.bodyMedium)
                    Text("Referensi: ${a.referensi}", style = MaterialTheme.typography.labelSmall, color = Gold700)
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(onClick = { readerArticle = null }, modifier = Modifier.weight(1f)) { Text("Tutup") }
                        Button(onClick = {
                            ExportHelper.shareTextWhatsAppOrChooser(context, "*${a.judul}*\n\n${a.isi}\n\nReferensi: ${a.referensi}", a.judul)
                        }, modifier = Modifier.weight(1f)) { Text("Bagikan WA") }
                    }
                }
            }
        }
    }

    if (showAddArticle) {
        var judul by remember { mutableStateOf("") }
        var kat by remember { mutableStateOf("Akhlak") }
        var ref by remember { mutableStateOf("") }
        var isi by remember { mutableStateOf("") }
        var weekly by remember { mutableStateOf(false) }
        AlertDialog(
            onDismissRequest = { showAddArticle = false },
            title = { Text("Tulis Artikel Kajian") },
            text = {
                Column(modifier = Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(judul, { judul = it }, label = { Text("Judul Artikel") }, modifier = Modifier.fillMaxWidth())
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(listOf("Aqidah", "Fiqih", "Akhlak", "Tasawuf", "Pendidikan Islam", "Hikmah Kitab Kuning")) { k ->
                            FilterChip(kat == k, { kat = k }, label = { Text(k) })
                        }
                    }
                    OutlinedTextField(ref, { ref = it }, label = { Text("Referensi") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(isi, { isi = it }, label = { Text("Isi Artikel") }, minLines = 4, modifier = Modifier.fillMaxWidth())
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(weekly, { weekly = it })
                        Text("Artikel Mingguan")
                    }
                }
            },
            confirmButton = {
                Button(enabled = judul.isNotBlank() && isi.isNotBlank(), onClick = {
                    vm.addArticle(judul, kat, isi, ref, weekly)
                    showAddArticle = false
                }) { Text("Terbitkan") }
            },
            dismissButton = { TextButton(onClick = { showAddArticle = false }) { Text("Batal") } }
        )
    }

    if (showAddMedia) {
        var judul by remember { mutableStateOf("") }
        var penceramah by remember { mutableStateOf("") }
        var jenis by remember { mutableStateOf("AUDIO") }
        var durasi by remember { mutableStateOf("15:00") }
        var url by remember { mutableStateOf("https://") }
        var desk by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showAddMedia = false },
            title = { Text("Tambah Ceramah") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(judul, { judul = it }, label = { Text("Judul Ceramah") }, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(penceramah, { penceramah = it }, label = { Text("Nama Penceramah") }, modifier = Modifier.fillMaxWidth())
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(jenis == "AUDIO", { jenis = "AUDIO" }, label = { Text("Audio") })
                        FilterChip(jenis == "VIDEO", { jenis = "VIDEO" }, label = { Text("Video") })
                    }
                    OutlinedTextField(durasi, { durasi = it }, label = { Text("Durasi") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(url, { url = it }, label = { Text("Tautan URL Audio/Video") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(desk, { desk = it }, label = { Text("Deskripsi") }, modifier = Modifier.fillMaxWidth())
                }
            },
            confirmButton = {
                Button(enabled = judul.isNotBlank() && penceramah.isNotBlank(), onClick = {
                    vm.addMedia(judul, penceramah, jenis, "Nasihat Ulama", durasi, url, desk)
                    showAddMedia = false
                }) { Text("Simpan") }
            },
            dismissButton = { TextButton(onClick = { showAddMedia = false }) { Text("Batal") } }
        )
    }

    deleteArticleTarget?.let { a ->
        ConfirmDeleteDialog(
            title = "Hapus Artikel Kajian?",
            message = "Artikel \"${a.judul}\" akan dihapus permanen.",
            confirmTag = "confirm_delete_artikel",
            onDismiss = { deleteArticleTarget = null },
            onConfirm = {
                vm.deleteArticle(a)
                deleteArticleTarget = null
            }
        )
    }

    deleteMediaTarget?.let { m ->
        ConfirmDeleteDialog(
            title = "Hapus Media Ceramah?",
            message = "Ceramah \"${m.judul}\" akan dihapus permanen.",
            confirmTag = "confirm_delete_media",
            onDismiss = { deleteMediaTarget = null },
            onConfirm = {
                vm.deleteMedia(m)
                deleteMediaTarget = null
            }
        )
    }
}
