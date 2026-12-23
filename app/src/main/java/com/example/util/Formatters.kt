package com.example.util

import com.example.data.local.PersonalPrayerSettings
import java.security.MessageDigest
import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import kotlin.math.floor

object Formatters {
    private val localeId = Locale("in", "ID")
    private val rupiahFormat = NumberFormat.getCurrencyInstance(localeId).apply {
        maximumFractionDigits = 0
        minimumFractionDigits = 0
    }

    @Volatile
    private var serverTimeOffsetMs: Long = 0L

    fun setServerTimeOffsetMs(offsetMs: Long) {
        serverTimeOffsetMs = offsetMs
    }

    fun getServerTimeOffsetMs(): Long = serverTimeOffsetMs

    fun nowMillis(): Long = System.currentTimeMillis() + serverTimeOffsetMs

    fun nowDate(): Date = Date(nowMillis())

    fun nowCalendar(timeZone: TimeZone = TimeZone.getDefault()): Calendar =
        Calendar.getInstance(timeZone).apply { timeInMillis = nowMillis() }

    fun formatRupiah(amount: Long): String {
        val raw = rupiahFormat.format(amount)
        return raw.replace("Rp", "Rp ").replace("  ", " ").trim()
    }

    fun formatRupiahCompact(amount: Long): String {
        return when {
            amount >= 1_000_000_000L -> String.format(localeId, "Rp %.1f M", amount / 1_000_000_000.0)
            amount >= 1_000_000L -> String.format(localeId, "Rp %.1f Jt", amount / 1_000_000.0)
            amount >= 1_000L -> String.format(localeId, "Rp %.0f Rb", amount / 1_000.0)
            else -> formatRupiah(amount)
        }
    }

    fun todayIso(timeZone: TimeZone = TimeZone.getDefault()): String =
        SimpleDateFormat("yyyy-MM-dd", Locale.US).apply { this.timeZone = timeZone }.format(nowDate())

    fun nowTimestampLabel(timeZone: TimeZone = TimeZone.getDefault()): String =
        SimpleDateFormat("dd MMM yyyy, HH:mm", localeId).apply { this.timeZone = timeZone }.format(nowDate())

    fun formatDateId(isoDate: String): String {
        return try {
            val parsed = SimpleDateFormat("yyyy-MM-dd", Locale.US).parse(isoDate)
            if (parsed != null) SimpleDateFormat("dd MMMM yyyy", localeId).format(parsed) else isoDate
        } catch (_: Exception) {
            isoDate
        }
    }

    fun formatShortDateId(isoDate: String): String {
        return try {
            val parsed = SimpleDateFormat("yyyy-MM-dd", Locale.US).parse(isoDate)
            if (parsed != null) SimpleDateFormat("dd MMM yyyy", localeId).format(parsed) else isoDate
        } catch (_: Exception) {
            isoDate
        }
    }

    fun currentMonthPeriod(timeZone: TimeZone = TimeZone.getDefault()): String =
        SimpleDateFormat("MMMM yyyy", localeId).apply { this.timeZone = timeZone }.format(nowDate())

    fun generateTrxNumber(prefix: String): String {
        val stamp = SimpleDateFormat("yyMMddHHmmss", Locale.US).format(Date())
        val rand = (10..99).random()
        return "$prefix-$stamp-$rand"
    }

    /**
     * Converts an integer Rupiah amount to formal Indonesian words (Terbilang) for official receipts.
     */
    fun terbilang(nilai: Long): String {
        if (nilai == 0L) return "Nol Rupiah"
        val prefix = if (nilai < 0) "Minus " else ""
        return (prefix + terbilangRaw(kotlin.math.abs(nilai)).trim().replace(Regex("\\s+"), " ") + " Rupiah")
    }

    private fun terbilangRaw(n: Long): String {
        val satuan = arrayOf(
            "", "Satu", "Dua", "Tiga", "Empat", "Lima",
            "Enam", "Tujuh", "Delapan", "Sembilan", "Sepuluh", "Sebelas"
        )
        return when {
            n < 12 -> satuan[n.toInt()]
            n < 20 -> "${terbilangRaw(n - 10)} Belas"
            n < 100 -> "${terbilangRaw(n / 10)} Puluh ${terbilangRaw(n % 10)}"
            n < 200 -> "Seratus ${terbilangRaw(n - 100)}"
            n < 1000 -> "${terbilangRaw(n / 100)} Ratus ${terbilangRaw(n % 100)}"
            n < 2000 -> "Seribu ${terbilangRaw(n - 1000)}"
            n < 1_000_000 -> "${terbilangRaw(n / 1000)} Ribu ${terbilangRaw(n % 1000)}"
            n < 1_000_000_000 -> "${terbilangRaw(n / 1_000_000)} Juta ${terbilangRaw(n % 1_000_000)}"
            n < 1_000_000_000_000L -> "${terbilangRaw(n / 1_000_000_000)} Miliar ${terbilangRaw(n % 1_000_000_000)}"
            else -> n.toString()
        }
    }

    /**
     * Resolves the best Hijri date string for display:
     * uses online-synced MyQuran/Aladhan Kemenag date if valid for the effective date (respecting Maghrib rollover),
     * otherwise falls back to tabular calculation adjusted by hijriAdjustment days.
     */
    fun resolveHijriDisplay(
        settings: PersonalPrayerSettings,
        todayMaghribHm: String = settings.syncedMaghrib
    ): Pair<String, Boolean> {
        val tz = TimeZone.getTimeZone(settings.timezoneId)
        val calNow = nowCalendar(tz)
        val isAfterMaghrib = settings.hijriAutoMaghrib && isPastTimeHm(calNow, todayMaghribHm)
        val effectiveCal = Calendar.getInstance(tz).apply {
            timeInMillis = calNow.timeInMillis
            if (isAfterMaghrib) add(Calendar.DAY_OF_MONTH, 1)
        }
        val effectiveIso = SimpleDateFormat("yyyy-MM-dd", Locale.US).apply { timeZone = tz }.format(effectiveCal.time)
        val text = if (settings.syncedHijriDate.isNotBlank() && settings.syncedHijriBaseIso == effectiveIso) {
            settings.syncedHijriDate
        } else {
            getHijriDateString(effectiveCal, settings.hijriAdjustment)
        }
        return text to isAfterMaghrib
    }

    private fun isPastTimeHm(calNow: Calendar, hm: String): Boolean {
        val parts = hm.trim().split(":")
        if (parts.size < 2) return false
        val h = parts[0].toIntOrNull() ?: return false
        val m = parts[1].toIntOrNull() ?: return false
        val nowMins = calNow.get(Calendar.HOUR_OF_DAY) * 60 + calNow.get(Calendar.MINUTE)
        return nowMins >= (h * 60 + m)
    }

    /**
     * Tabular Hijri date with day adjustment (offline fallback for Indonesian/NU Online display).
     */
    fun getHijriDateString(
        calendar: Calendar = nowCalendar(),
        adjustmentDays: Int = 0
    ): String {
        val adjusted = Calendar.getInstance(calendar.timeZone).apply {
            timeInMillis = calendar.timeInMillis
            if (adjustmentDays != 0) add(Calendar.DAY_OF_MONTH, adjustmentDays)
        }
        val d = adjusted.get(Calendar.DAY_OF_MONTH)
        val m = adjusted.get(Calendar.MONTH) + 1
        val y = adjusted.get(Calendar.YEAR)

        var jd = if (m > 2) {
            floor(365.25 * (y + 4716)) + floor(30.6001 * (m + 1)) + d - 1524.5
        } else {
            floor(365.25 * (y - 1 + 4716)) + floor(30.6001 * (m + 13)) + d - 1524.5
        }
        val a = floor(y / 100.0)
        val b = 2 - a + floor(a / 4.0)
        jd += b

        val l = floor(jd - 1948440.0 + 10632.0)
        val n = floor((l - 1.0) / 10631.0)
        val l2 = l - 10631.0 * n + 354.0
        val j = (floor((10985.0 - l2) / 5316.0)) * (floor((50.0 * l2) / 17719.0)) +
            (floor(l2 / 5670.0)) * (floor((43.0 * l2) / 15238.0))
        val l3 = l2 - (floor((30.0 - j) / 15.0)) * (floor((17719.0 * j) / 50.0)) -
            (floor(j / 16.0)) * (floor((15238.0 * j) / 43.0)) + 29.0
        val hMonth = floor((24.0 * l3) / 709.0).toInt()
        val hDay = (l3 - floor((709.0 * hMonth) / 24.0)).toInt()
        val hYear = (30.0 * n + j - 30.0).toInt()

        val monthNames = arrayOf(
            "Muharram", "Safar", "Rabi'ul Awal", "Rabi'ul Akhir",
            "Jumadil Awal", "Jumadil Akhir", "Rajab", "Sya'ban",
            "Ramadhan", "Syawal", "Dzulqa'dah", "Dzulhijjah"
        )
        val safeMonth = monthNames.getOrElse((hMonth - 1).coerceIn(0, 11)) { "Muharram" }
        return "$hDay $safeMonth $hYear H"
    }

    /**
     * Computes salted SHA-256 hash so passwords are never stored in plain text.
     */
    fun hashPassword(plain: String, salt: String = "MYRIMUT_RM_2026"): String {
        val digest = MessageDigest.getInstance("SHA-256")
        val bytes = digest.digest("$salt:$plain".toByteArray(Charsets.UTF_8))
        return bytes.joinToString("") { "%02x".format(it) }
    }

    fun predikatNilai(nilai: Int): String = when {
        nilai >= 90 -> "Mumtaz"
        nilai >= 80 -> "Jayyid Jiddan"
        nilai >= 70 -> "Jayyid"
        nilai >= 60 -> "Maqbul"
        else -> "Perlu Pengulangan"
    }
}
