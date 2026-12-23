package com.example.ui.screens

import android.Manifest
import android.annotation.SuppressLint
import android.content.Intent
import android.content.pm.PackageManager
import android.location.Geocoder
import android.media.AudioManager
import android.media.ToneGenerator
import android.net.Uri
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.model.IndonesianCities
import com.example.ui.components.*
import com.example.ui.theme.*
import com.example.ui.viewmodel.MainViewModel
import com.example.util.Formatters
import com.example.util.PrayerTimeCalculator
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import com.google.android.gms.tasks.CancellationTokenSource
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.Locale
import java.util.TimeZone

@Composable
fun PrayerScheduleScreen(vm: MainViewModel) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val settings by vm.prayerSettings.collectAsStateWithLifecycle()
    val currentUser by vm.currentUser.collectAsStateWithLifecycle()
    val isSyncing by vm.isSyncingTimePrayer.collectAsStateWithLifecycle()

    var tab by remember { mutableStateOf(0) }
    var showCityPicker by remember { mutableStateOf(false) }
    val todaySchedule = remember(settings) { PrayerTimeCalculator.calculate(settings) }
    val weeklySchedule = remember(settings) { PrayerTimeCalculator.calculateNextDays(settings, 7) }
    var nextPrayer by remember(settings) { mutableStateOf(PrayerTimeCalculator.getNextPrayerAndCountdown(settings)) }
    var hijriInfo by remember(settings, todaySchedule) {
        mutableStateOf(Formatters.resolveHijriDisplay(settings, todaySchedule.maghrib))
    }

    LaunchedEffect(settings) {
        while (true) {
            nextPrayer = PrayerTimeCalculator.getNextPrayerAndCountdown(settings)
            hijriInfo = Formatters.resolveHijriDisplay(settings, todaySchedule.maghrib)
            delay(1000L)
        }
    }

    fun applyResolvedLocation(lat: Double, lng: Double) {
        scope.launch {
            val (prov, city, dist) = withContext(Dispatchers.IO) {
                try {
                    @Suppress("DEPRECATION")
                    val addrs = Geocoder(context, Locale("in", "ID")).getFromLocation(lat, lng, 1)
                    val a = addrs?.firstOrNull()
                    Triple(
                        a?.adminArea ?: "Indonesia",
                        a?.subAdminArea ?: a?.locality ?: "Lokasi GPS",
                        a?.subLocality ?: ""
                    )
                } catch (_: Exception) {
                    Triple(
                        "Indonesia",
                        "GPS (${String.format(Locale.US, "%.2f", lat)}, ${String.format(Locale.US, "%.2f", lng)})",
                        ""
                    )
                }
            }
            val tzId = TimeZone.getDefault().id
            vm.updatePrayerSettings(
                settings.copy(
                    locationMode = "AUTO",
                    latitude = lat,
                    longitude = lng,
                    province = prov,
                    city = city,
                    district = dist,
                    timezoneId = tzId
                ),
                autoSyncOnline = true
            )
        }
    }

    @SuppressLint("MissingPermission")
    fun fetchDeviceLocation() {
        val client = LocationServices.getFusedLocationProviderClient(context)
        val cts = CancellationTokenSource()
        vm.showMessage("Mengambil koordinat GPS & menyinkronkan jadwal sholat...")
        client.getCurrentLocation(Priority.PRIORITY_BALANCED_POWER_ACCURACY, cts.token)
            .addOnSuccessListener { currentLoc ->
                if (currentLoc != null) {
                    applyResolvedLocation(currentLoc.latitude, currentLoc.longitude)
                } else {
                    client.lastLocation.addOnSuccessListener { lastLoc ->
                        if (lastLoc != null) {
                            applyResolvedLocation(lastLoc.latitude, lastLoc.longitude)
                        } else {
                            vm.showMessage("GPS belum mendapatkan koordinat terbaru. Silakan pilih kota manual.")
                        }
                    }.addOnFailureListener {
                        vm.showMessage("Gagal membaca lokasi perangkat. Gunakan pilihan kota manual.")
                    }
                }
            }
            .addOnFailureListener {
                client.lastLocation.addOnSuccessListener { lastLoc ->
                    if (lastLoc != null) {
                        applyResolvedLocation(lastLoc.latitude, lastLoc.longitude)
                    } else {
                        vm.showMessage("Gagal membaca lokasi perangkat. Gunakan pilihan kota manual.")
                    }
                }.addOnFailureListener {
                    vm.showMessage("Gagal membaca lokasi perangkat. Gunakan pilihan kota manual.")
                }
            }
    }

    fun openInGoogleMaps() {
        val label = Uri.encode("${settings.city}, ${settings.province}")
        val geoUri = Uri.parse("geo:${settings.latitude},${settings.longitude}?q=${settings.latitude},${settings.longitude}($label)")
        val mapsIntent = Intent(Intent.ACTION_VIEW, geoUri).apply {
            setPackage("com.google.android.apps.maps")
        }
        try {
            context.startActivity(mapsIntent)
        } catch (_: Exception) {
            try {
                val webUri = Uri.parse("https://maps.google.com/?q=${settings.latitude},${settings.longitude}")
                context.startActivity(Intent(Intent.ACTION_VIEW, webUri))
            } catch (_: Exception) {
                vm.showMessage("Tidak dapat membuka Google Maps pada perangkat ini.")
            }
        }
    }

    fun openNuOnlineCalendar() {
        try {
            context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://islam.nu.or.id/kalender")))
        } catch (_: Exception) {
            vm.showMessage("Tidak dapat membuka browser untuk kalender NU Online.")
        }
    }

    val locationPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            fetchDeviceLocation()
        } else {
            vm.showMessage("Izin lokasi ditolak. Anda tetap dapat memilih lokasi manual.")
            showCityPicker = true
        }
    }

    val notifPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        vm.showMessage(if (granted) "Notifikasi pengingat adzan diaktifkan." else "Izin notifikasi belum diberikan.")
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Hero Next Prayer Card
        item {
            Surface(
                shape = RoundedCornerShape(22.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(Brush.linearGradient(listOf(Emerald950, Emerald800, Emerald700)))
                        .padding(20.dp)
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("JADWAL PERSONAL • ${currentUser?.fullName?.uppercase() ?: "PENGGUNA"}", style = MaterialTheme.typography.labelSmall, color = Gold200)
                                Text(settings.city, style = MaterialTheme.typography.headlineLarge, color = PureWhite)
                                Text("${settings.province} • Mode ${settings.locationMode} • ${settings.timezoneId}", style = MaterialTheme.typography.bodySmall, color = Emerald100)
                            }
                            Icon(Icons.Outlined.Mosque, contentDescription = null, tint = Gold200, modifier = Modifier.size(34.dp))
                        }
                        HorizontalDivider(color = PureWhite.copy(0.2f))
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.Bottom) {
                            Column {
                                Text("Sholat Berikutnya", style = MaterialTheme.typography.labelSmall, color = Emerald100)
                                Text("${nextPrayer.first} • ${nextPrayer.second}", style = MaterialTheme.typography.headlineMedium, color = PureWhite)
                            }
                            Text(nextPrayer.third, style = MaterialTheme.typography.headlineLarge, color = Gold200, fontWeight = FontWeight.Bold)
                        }
                        val masehiToday = Formatters.formatDateId(
                            Formatters.todayIso(TimeZone.getTimeZone(settings.timezoneId))
                        )
                        Text(
                            "$masehiToday  •  ${hijriInfo.first}${if (hijriInfo.second) " (Ba'da Maghrib)" else ""}",
                            style = MaterialTheme.typography.labelSmall,
                            color = Emerald100
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                            StatusPill(
                                if (settings.googleTimeSynced) "Waktu Google ✓" else "Waktu Perangkat",
                                if (settings.googleTimeSynced) Gold500.copy(alpha = 0.25f) else PureWhite.copy(alpha = 0.14f),
                                Gold200
                            )
                            StatusPill(
                                if (todaySchedule.isOnlineSynced) "Jadwal Online ✓" else "Mode Lokal",
                                if (todaySchedule.isOnlineSynced) PureWhite.copy(alpha = 0.20f) else PureWhite.copy(alpha = 0.12f),
                                PureWhite
                            )
                        }
                    }
                }
            }
        }

        // Location Mode & Sync Controls
        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = {
                            val hasPerm = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED
                            if (hasPerm) fetchDeviceLocation() else locationPermissionLauncher.launch(Manifest.permission.ACCESS_COARSE_LOCATION)
                        },
                        modifier = Modifier.weight(1f).testTag("btn_gps_otomatis")
                    ) {
                        Icon(Icons.Outlined.MyLocation, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("GPS Otomatis", maxLines = 1)
                    }
                    OutlinedButton(
                        onClick = { showCityPicker = true },
                        modifier = Modifier.weight(1f).testTag("btn_pilih_kota")
                    ) {
                        Icon(Icons.Outlined.LocationCity, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Pilih Kota", maxLines = 1)
                    }
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilledTonalButton(
                        onClick = { vm.syncOnlineTimeAndPrayer(silent = false) },
                        enabled = !isSyncing,
                        modifier = Modifier.weight(1f).testTag("btn_sinkron_online")
                    ) {
                        if (isSyncing) {
                            CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                        } else {
                            Icon(Icons.Outlined.Sync, contentDescription = null, modifier = Modifier.size(18.dp))
                        }
                        Spacer(Modifier.width(6.dp))
                        Text(if (isSyncing) "Menyinkronkan..." else "Sinkron Google", maxLines = 1)
                    }
                    OutlinedButton(
                        onClick = { openInGoogleMaps() },
                        modifier = Modifier.weight(1f).testTag("btn_buka_maps")
                    ) {
                        Icon(Icons.Outlined.Map, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Buka Maps", maxLines = 1)
                    }
                }
                Text(
                    "Diperbarui: ${settings.lastUpdatedLabel} • Koordinat: ${String.format(Locale.US, "%.4f, %.4f", settings.latitude, settings.longitude)} (${settings.prayerSource})",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        item {
            PrimaryTabRow(selectedTabIndex = tab) {
                Tab(tab == 0, { tab = 0 }, text = { Text("Hari Ini") })
                Tab(tab == 1, { tab = 1 }, text = { Text("7 Hari") })
                Tab(tab == 2, { tab = 2 }, text = { Text("Alarm Adzan") })
            }
        }

        when (tab) {
            0 -> {
                val rows = buildList {
                    if (todaySchedule.imsak.isNotBlank()) add(Triple("Imsak", todaySchedule.imsak, false))
                    add(Triple("Subuh", todaySchedule.subuh, settings.alarmSubuh))
                    add(Triple("Terbit", todaySchedule.terbit, false))
                    add(Triple("Dzuhur", todaySchedule.dzuhur, settings.alarmDzuhur))
                    add(Triple("Ashar", todaySchedule.ashar, settings.alarmAshar))
                    add(Triple("Maghrib", todaySchedule.maghrib, settings.alarmMaghrib))
                    add(Triple("Isya", todaySchedule.isya, settings.alarmIsya))
                }
                items(rows) { (name, time, alarmOn) ->
                    val isNext = name == nextPrayer.first
                    ElevatedCard(
                        shape = RoundedCornerShape(14.dp),
                        colors = CardDefaults.elevatedCardColors(
                            containerColor = if (isNext) Emerald50 else MaterialTheme.colorScheme.surface
                        ),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                Icon(
                                    if (alarmOn) Icons.Outlined.NotificationsActive else Icons.Outlined.NotificationsOff,
                                    contentDescription = null,
                                    tint = if (isNext) Emerald900 else if (alarmOn) Emerald700 else InkMuted
                                )
                                Text(name, style = MaterialTheme.typography.titleMedium, fontWeight = if (isNext) FontWeight.Bold else FontWeight.Medium)
                            }
                            Text(time, style = MaterialTheme.typography.titleLarge, color = if (isNext) Emerald900 else MaterialTheme.colorScheme.onSurface, fontWeight = FontWeight.Bold)
                        }
                    }
                }
                item {
                    ElevatedCard(shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth()) {
                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text("Kalender Masehi & Hijriyah", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                            Surface(shape = RoundedCornerShape(10.dp), color = StatusInfoBg, modifier = Modifier.fillMaxWidth()) {
                                Text(
                                    "Masehi disinkronkan dari server waktu Google. Karena NU Online belum menyediakan API publik terbuka, Hijriyah disinkronkan dari standar Kemenag RI (${settings.hijriSource}) dan dapat dikoreksi manual agar persis mengikuti NU Online / Sidang Isbat.",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = StatusInfo,
                                    modifier = Modifier.padding(10.dp)
                                )
                            }
                            Text("Koreksi Tanggal Hijriyah (hari)", style = MaterialTheme.typography.labelMedium)
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                items(listOf(-2, -1, 0, 1, 2)) { adj ->
                                    val label = when {
                                        adj > 0 -> "+$adj"
                                        else -> adj.toString()
                                    }
                                    FilterChip(
                                        selected = settings.hijriAdjustment == adj,
                                        onClick = {
                                            vm.updatePrayerSettings(settings.copy(hijriAdjustment = adj), autoSyncOnline = true)
                                        },
                                        label = { Text(label) },
                                        modifier = Modifier.testTag("chip_hijri_adj_${if (adj < 0) "m${-adj}" else "p$adj"}")
                                    )
                                }
                            }
                            AlarmToggleRow(
                                "Ganti tanggal Hijriyah saat Maghrib",
                                settings.hijriAutoMaghrib
                            ) { enabled ->
                                vm.updatePrayerSettings(settings.copy(hijriAutoMaghrib = enabled), autoSyncOnline = true)
                            }
                            OutlinedButton(
                                onClick = { openNuOnlineCalendar() },
                                modifier = Modifier.fillMaxWidth().testTag("btn_cek_nu_online")
                            ) {
                                Icon(Icons.Outlined.CalendarMonth, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Bandingkan dengan Kalender NU Online")
                            }
                        }
                    }
                }
                item {
                    ElevatedCard(shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth()) {
                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text("Metode Perhitungan", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                items(listOf("KEMENAG" to "Kemenag RI", "MWL" to "MWL", "UMM_AL_QURA" to "Umm al-Qura")) { (code, label) ->
                                    FilterChip(
                                        settings.calculationMethod == code,
                                        { vm.updatePrayerSettings(settings.copy(calculationMethod = code), autoSyncOnline = true) },
                                        label = { Text(label) }
                                    )
                                }
                            }
                            Text("Mazhab Ashar", style = MaterialTheme.typography.labelMedium)
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                FilterChip(
                                    settings.asrMethod == "SHAFII",
                                    { vm.updatePrayerSettings(settings.copy(asrMethod = "SHAFII"), autoSyncOnline = true) },
                                    label = { Text("Syafi'i / Jumhur") }
                                )
                                FilterChip(
                                    settings.asrMethod == "HANAFI",
                                    { vm.updatePrayerSettings(settings.copy(asrMethod = "HANAFI"), autoSyncOnline = true) },
                                    label = { Text("Hanafi") }
                                )
                            }
                        }
                    }
                }
            }
            1 -> {
                items(weeklySchedule) { d ->
                    ElevatedCard(shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth()) {
                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(d.dateLabel, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                SmallTimeCol("Subuh", d.subuh)
                                SmallTimeCol("Dzuhur", d.dzuhur)
                                SmallTimeCol("Ashar", d.ashar)
                                SmallTimeCol("Maghrib", d.maghrib)
                                SmallTimeCol("Isya", d.isya)
                            }
                        }
                    }
                }
            }
            2 -> {
                item {
                    ElevatedCard(shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth()) {
                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text("Pengingat Alarm Sholat Personal", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                            Text("Setiap pengguna memiliki pengaturan alarm tersendiri mengikuti jadwal kotanya (${settings.city}).", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                OutlinedButton(onClick = { notifPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS) }, modifier = Modifier.fillMaxWidth()) {
                                    Icon(Icons.Outlined.Notifications, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("Aktifkan Izin Notifikasi Android")
                                }
                            }
                            AlarmToggleRow("Alarm Subuh (${todaySchedule.subuh})", settings.alarmSubuh) { vm.updatePrayerSettings(settings.copy(alarmSubuh = it)) }
                            AlarmToggleRow("Alarm Dzuhur (${todaySchedule.dzuhur})", settings.alarmDzuhur) { vm.updatePrayerSettings(settings.copy(alarmDzuhur = it)) }
                            AlarmToggleRow("Alarm Ashar (${todaySchedule.ashar})", settings.alarmAshar) { vm.updatePrayerSettings(settings.copy(alarmAshar = it)) }
                            AlarmToggleRow("Alarm Maghrib (${todaySchedule.maghrib})", settings.alarmMaghrib) { vm.updatePrayerSettings(settings.copy(alarmMaghrib = it)) }
                            AlarmToggleRow("Alarm Isya (${todaySchedule.isya})", settings.alarmIsya) { vm.updatePrayerSettings(settings.copy(alarmIsya = it)) }
                        }
                    }
                }
                item {
                    ElevatedCard(shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth()) {
                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text("Pengingat Sebelum Adzan", style = MaterialTheme.typography.labelLarge)
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                items(listOf(0 to "Tepat Waktu", 5 to "5 Menit", 10 to "10 Menit", 15 to "15 Menit")) { (m, label) ->
                                    FilterChip(settings.reminderMinutes == m, { vm.updatePrayerSettings(settings.copy(reminderMinutes = m)) }, label = { Text(label) })
                                }
                            }
                            Text("Mode Suara", style = MaterialTheme.typography.labelLarge)
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                items(listOf("ADZAN" to "Suara Alarm/Adzan", "PENGINGAT" to "Pengingat Biasa", "SENYAP" to "Mode Senyap")) { (code, label) ->
                                    FilterChip(settings.soundMode == code, { vm.updatePrayerSettings(settings.copy(soundMode = code)) }, label = { Text(label) })
                                }
                            }
                            Button(
                                onClick = {
                                    if (settings.soundMode == "SENYAP") {
                                        vm.showMessage("Mode senyap aktif — tidak ada suara diputar.")
                                    } else {
                                        try {
                                            val tg = ToneGenerator(AudioManager.STREAM_ALARM, 70)
                                            tg.startTone(ToneGenerator.TONE_PROP_BEEP2, 350)
                                            vm.showMessage("Uji suara pengingat sholat diputar.")
                                        } catch (_: Exception) {
                                            vm.showMessage("Suara sistem tidak tersedia pada perangkat ini.")
                                        }
                                    }
                                },
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Icon(Icons.Outlined.VolumeUp, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Uji Suara Pengingat")
                            }
                        }
                    }
                }
            }
        }
    }

    if (showCityPicker) {
        var filterQ by remember { mutableStateOf("") }
        val cities = IndonesianCities.list.filter { filterQ.isBlank() || it.city.contains(filterQ, true) || it.province.contains(filterQ, true) }
        AlertDialog(
            onDismissRequest = { showCityPicker = false },
            title = { Text("Pilih Kota / Kabupaten") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    SearchBarField(filterQ, { filterQ = it }, "Cari Sumedang, Bandung, Jakarta...")
                    Column(modifier = Modifier.heightIn(max = 320.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        cities.forEach { c ->
                            TextButton(
                                onClick = {
                                    vm.updatePrayerSettings(
                                        settings.copy(
                                            locationMode = "MANUAL",
                                            latitude = c.latitude,
                                            longitude = c.longitude,
                                            province = c.province,
                                            city = c.city,
                                            district = c.district,
                                            timezoneId = c.timezoneId
                                        ),
                                        autoSyncOnline = true
                                    )
                                    showCityPicker = false
                                },
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                    Text("${c.city} (${c.province})", style = MaterialTheme.typography.bodySmall)
                                    Text(c.tzLabel, style = MaterialTheme.typography.labelSmall, color = Gold700)
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { showCityPicker = false }) { Text("Tutup") } }
        )
    }
}

@Composable
private fun SmallTimeCol(label: String, time: String) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(time, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
    }
}

@Composable
internal fun AlarmToggleRow(label: String, checked: Boolean, onCheckedChange: (Boolean) -> Unit) {
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
        Text(label, style = MaterialTheme.typography.bodyMedium)
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}
