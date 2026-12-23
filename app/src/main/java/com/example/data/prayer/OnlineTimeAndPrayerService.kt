package com.example.data.prayer

import com.example.data.local.PersonalPrayerSettings
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale
import java.util.TimeZone
import java.util.concurrent.TimeUnit

data class SyncedPrayerTimings(
    val dateIso: String,
    val imsak: String,
    val subuh: String,
    val terbit: String,
    val dzuhur: String,
    val ashar: String,
    val maghrib: String,
    val isya: String
)

data class HijriSyncData(
    val formatted: String,
    val day: Int,
    val monthNumber: Int,
    val year: Int,
    val source: String
)

data class OnlineSyncResult(
    val googleTimeSynced: Boolean,
    val timeOffsetMs: Long,
    val todayIso: String,
    val hijriBaseIso: String,
    val hijri: HijriSyncData?,
    val prayerTimings: SyncedPrayerTimings?,
    val prayerSource: String,
    val syncedAtLabel: String,
    val errorSummary: String? = null
)

/**
 * Synchronizes:
 * 1) Real Gregorian date & year from Google's HTTP Date header (no API key required).
 * 2) Official Indonesian Hijri date from MyQuran API v3 (Kemenag RI / LF PBNU compatible),
 *    falling back to Aladhan Hijri metadata when unavailable.
 * 3) Exact prayer timings for the user's GPS/Google-Maps coordinates from Aladhan API
 *    (method=20 Kementerian Agama Republik Indonesia by default).
 */
object OnlineTimeAndPrayerService {

    private val client: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(10, TimeUnit.SECONDS)
            .readTimeout(12, TimeUnit.SECONDS)
            .followRedirects(true)
            .build()
    }

    val indoHijriMonths = arrayOf(
        "Muharram", "Safar", "Rabi'ul Awal", "Rabi'ul Akhir",
        "Jumadil Awal", "Jumadil Akhir", "Rajab", "Sya'ban",
        "Ramadhan", "Syawal", "Dzulqa'dah", "Dzulhijjah"
    )

    private val rfc1123Formats = listOf(
        "EEE, dd MMM yyyy HH:mm:ss z",
        "EEEE, dd-MMM-yy HH:mm:ss z",
        "EEE MMM d HH:mm:ss yyyy"
    )

    suspend fun fetchGoogleServerTimeMillis(): Result<Long> = withContext(Dispatchers.IO) {
        val urls = listOf(
            "https://www.google.com/generate_204",
            "https://www.google.com",
            "https://api.aladhan.com/v1/currentTimestamp?zone=UTC"
        )
        var lastError: Exception? = null
        for (url in urls) {
            try {
                val req = Request.Builder()
                    .url(url)
                    .head()
                    .build()
                client.newCall(req).execute().use { resp ->
                    val dateHeader = resp.header("Date")
                    if (!dateHeader.isNullOrBlank()) {
                        parseHttpDate(dateHeader)?.let { return@withContext Result.success(it) }
                    }
                }
            } catch (e: Exception) {
                lastError = e
            }
        }
        Result.failure(lastError ?: Exception("Tidak dapat menjangkau server waktu Google."))
    }

    private fun parseHttpDate(header: String): Long? {
        for (pattern in rfc1123Formats) {
            try {
                val sdf = SimpleDateFormat(pattern, Locale.US).apply {
                    timeZone = TimeZone.getTimeZone("GMT")
                }
                val parsed = sdf.parse(header)
                if (parsed != null) return parsed.time
            } catch (_: Exception) {
                // try next pattern
            }
        }
        return null
    }

    private fun cleanTime(raw: String): String {
        val firstToken = raw.trim().split(" ").firstOrNull().orEmpty()
        return if (Regex("^\\d{2}:\\d{2}$").matches(firstToken)) firstToken else firstToken.take(5)
    }

    private fun formatHijriIndonesian(day: Int, monthNumber: Int, year: Int): String {
        val safeMonth = indoHijriMonths.getOrElse((monthNumber - 1).coerceIn(0, 11)) { "Muharram" }
        return "$day $safeMonth $year H"
    }

    suspend fun fetchMyQuranHijri(
        isoDate: String,
        adjustmentDays: Int,
        timezoneId: String
    ): Result<HijriSyncData> = withContext(Dispatchers.IO) {
        // Primary: MyQuran v3 (Kemenag RI / Indonesian Hijri standard)
        val v3Url = "https://api.myquran.com/v3/cal/hijr/$isoDate?adj=$adjustmentDays&tz=$timezoneId"
        try {
            val req = Request.Builder().url(v3Url).get().build()
            client.newCall(req).execute().use { resp ->
                if (resp.isSuccessful) {
                    val body = resp.body?.string().orEmpty()
                    val root = JSONObject(body)
                    if (root.optBoolean("status", false)) {
                        val hijriObj = root.optJSONObject("data")?.optJSONObject("hijri")
                        if (hijriObj != null) {
                            val d = hijriObj.optInt("day", 0)
                            val m = hijriObj.optInt("month", 0)
                            val y = hijriObj.optInt("year", 0)
                            if (d in 1..30 && m in 1..12 && y > 1400) {
                                return@withContext Result.success(
                                    HijriSyncData(
                                        formatted = formatHijriIndonesian(d, m, y),
                                        day = d,
                                        monthNumber = m,
                                        year = y,
                                        source = "MyQuran • Kemenag RI"
                                    )
                                )
                            }
                        }
                    }
                }
            }
        } catch (_: Exception) {
            // Fall through to v2
        }

        // Secondary: MyQuran v2 legacy endpoint
        val v2Url = "https://api.myquran.com/v2/cal/hijr/?adj=$adjustmentDays"
        try {
            val req = Request.Builder().url(v2Url).get().build()
            client.newCall(req).execute().use { resp ->
                if (resp.isSuccessful) {
                    val body = resp.body?.string().orEmpty()
                    val root = JSONObject(body)
                    if (root.optBoolean("status", false)) {
                        val text = root.optJSONObject("data")?.optString("hijriah").orEmpty().trim()
                        if (text.isNotBlank()) {
                            return@withContext Result.success(
                                HijriSyncData(
                                    formatted = if (text.endsWith("H")) text else "$text H",
                                    day = 0,
                                    monthNumber = 0,
                                    year = 0,
                                    source = "MyQuran • Kemenag RI"
                                )
                            )
                        }
                    }
                }
            }
            Result.failure(Exception("Respons kalender Hijriyah MyQuran kosong."))
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun fetchAladhanSchedule(
        latitude: Double,
        longitude: Double,
        isoDate: String,
        calculationMethod: String,
        asrMethod: String,
        timezoneId: String,
        hijriAdjustment: Int
    ): Result<Pair<SyncedPrayerTimings, HijriSyncData?>> = withContext(Dispatchers.IO) {
        try {
            val parts = isoDate.split("-")
            if (parts.size != 3) {
                return@withContext Result.failure(Exception("Format tanggal tidak valid: $isoDate"))
            }
            val ddMmYyyy = "${parts[2]}-${parts[1]}-${parts[0]}"
            val methodId = when (calculationMethod) {
                "MWL" -> 3
                "UMM_AL_QURA" -> 4
                else -> 20 // Kementerian Agama Republik Indonesia (KEMENAG)
            }
            val schoolId = if (asrMethod == "HANAFI") 1 else 0
            val latStr = String.format(Locale.US, "%.6f", latitude)
            val lngStr = String.format(Locale.US, "%.6f", longitude)

            val url = "https://api.aladhan.com/v1/timings/$ddMmYyyy" +
                "?latitude=$latStr&longitude=$lngStr" +
                "&method=$methodId&school=$schoolId" +
                "&timezonestring=$timezoneId&adjustment=$hijriAdjustment"

            val req = Request.Builder().url(url).get().build()
            client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) {
                    return@withContext Result.failure(Exception("Server Aladhan HTTP ${resp.code}"))
                }
                val body = resp.body?.string().orEmpty()
                val root = JSONObject(body)
                val data = root.optJSONObject("data")
                    ?: return@withContext Result.failure(Exception("Data jadwal sholat tidak tersedia."))
                val timingsObj = data.optJSONObject("timings")
                    ?: return@withContext Result.failure(Exception("Jam sholat tidak tersedia."))

                val timings = SyncedPrayerTimings(
                    dateIso = isoDate,
                    imsak = cleanTime(timingsObj.optString("Imsak")),
                    subuh = cleanTime(timingsObj.optString("Fajr")),
                    terbit = cleanTime(timingsObj.optString("Sunrise")),
                    dzuhur = cleanTime(timingsObj.optString("Dhuhr")),
                    ashar = cleanTime(timingsObj.optString("Asr")),
                    maghrib = cleanTime(timingsObj.optString("Maghrib")),
                    isya = cleanTime(timingsObj.optString("Isha"))
                )

                if (timings.subuh.length < 5 || timings.maghrib.length < 5) {
                    return@withContext Result.failure(Exception("Format jam sholat tidak lengkap."))
                }

                val hijriObj = data.optJSONObject("date")?.optJSONObject("hijri")
                val hijriData = if (hijriObj != null) {
                    val d = hijriObj.optString("day").toIntOrNull() ?: 0
                    val m = hijriObj.optJSONObject("month")?.optInt("number", 0) ?: 0
                    val y = hijriObj.optString("year").toIntOrNull() ?: 0
                    if (d in 1..30 && m in 1..12 && y > 1400) {
                        HijriSyncData(
                            formatted = formatHijriIndonesian(d, m, y),
                            day = d,
                            monthNumber = m,
                            year = y,
                            source = "Aladhan • Kemenag RI"
                        )
                    } else null
                } else null

                Result.success(timings to hijriData)
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun syncAll(
        settings: PersonalPrayerSettings,
        previousOffsetMs: Long
    ): OnlineSyncResult = coroutineScope {
        val deviceNow = System.currentTimeMillis()
        val googleTimeResult = fetchGoogleServerTimeMillis()
        val googleOk = googleTimeResult.isSuccess
        val effectiveOffsetMs = googleTimeResult.getOrNull()?.let { it - deviceNow } ?: previousOffsetMs
        val effectiveNowMs = deviceNow + effectiveOffsetMs

        val tz = TimeZone.getTimeZone(settings.timezoneId)
        val calNow = Calendar.getInstance(tz).apply { timeInMillis = effectiveNowMs }
        val todayIso = SimpleDateFormat("yyyy-MM-dd", Locale.US).apply { timeZone = tz }.format(calNow.time)

        val aladhanDeferred = async {
            fetchAladhanSchedule(
                latitude = settings.latitude,
                longitude = settings.longitude,
                isoDate = todayIso,
                calculationMethod = settings.calculationMethod,
                asrMethod = settings.asrMethod,
                timezoneId = settings.timezoneId,
                hijriAdjustment = settings.hijriAdjustment
            )
        }

        val aladhanRes = aladhanDeferred.await()
        val timings = aladhanRes.getOrNull()?.first
        val aladhanHijri = aladhanRes.getOrNull()?.second

        // Determine if current Google-synced time is already past Maghrib (Islamic day rollover used by NU Online)
        val maghribStr = timings?.maghrib ?: settings.syncedMaghrib
        val isAfterMaghrib = settings.hijriAutoMaghrib && isTimePastHm(calNow, maghribStr)
        val hijriTargetCal = Calendar.getInstance(tz).apply {
            timeInMillis = effectiveNowMs
            if (isAfterMaghrib) add(Calendar.DAY_OF_MONTH, 1)
        }
        val hijriBaseIso = SimpleDateFormat("yyyy-MM-dd", Locale.US).apply { timeZone = tz }.format(hijriTargetCal.time)

        // Fetch MyQuran Hijri for the effective Hijri date (respects Maghrib rollover & adj)
        val myQuranRes = fetchMyQuranHijri(hijriBaseIso, settings.hijriAdjustment, settings.timezoneId)
        val finalHijri = myQuranRes.getOrNull() ?: if (!isAfterMaghrib) aladhanHijri else {
            // If MyQuran failed after Maghrib, fetch Aladhan for tomorrow's Hijri date as fallback
            fetchAladhanSchedule(
                latitude = settings.latitude,
                longitude = settings.longitude,
                isoDate = hijriBaseIso,
                calculationMethod = settings.calculationMethod,
                asrMethod = settings.asrMethod,
                timezoneId = settings.timezoneId,
                hijriAdjustment = settings.hijriAdjustment
            ).getOrNull()?.second
        }

        val stampFmt = SimpleDateFormat("dd MMM yyyy, HH:mm", Locale("in", "ID")).apply { timeZone = tz }
        val syncedAt = stampFmt.format(calNow.time)

        val methodLabel = when (settings.calculationMethod) {
            "MWL" -> "MWL"
            "UMM_AL_QURA" -> "Umm al-Qura"
            else -> "Kemenag RI"
        }

        val errors = mutableListOf<String>()
        if (!googleOk) errors.add("Waktu Google")
        if (timings == null) errors.add("Jadwal Sholat Online")
        if (finalHijri == null) errors.add("Kalender Hijriyah")

        OnlineSyncResult(
            googleTimeSynced = googleOk,
            timeOffsetMs = effectiveOffsetMs,
            todayIso = todayIso,
            hijriBaseIso = hijriBaseIso,
            hijri = finalHijri,
            prayerTimings = timings,
            prayerSource = if (timings != null) "Aladhan • $methodLabel" else "Kalkulasi Astronomis",
            syncedAtLabel = syncedAt,
            errorSummary = if (errors.isEmpty()) null else "Offline/gagal sinkron: ${errors.joinToString(", ")}"
        )
    }

    fun isTimePastHm(calNow: Calendar, hm: String): Boolean {
        val parts = hm.trim().split(":")
        if (parts.size < 2) return false
        val h = parts[0].toIntOrNull() ?: return false
        val m = parts[1].toIntOrNull() ?: return false
        val nowMins = calNow.get(Calendar.HOUR_OF_DAY) * 60 + calNow.get(Calendar.MINUTE)
        return nowMins >= (h * 60 + m)
    }
}
