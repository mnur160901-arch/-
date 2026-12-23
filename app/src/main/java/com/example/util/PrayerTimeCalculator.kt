package com.example.util

import com.example.data.local.PersonalPrayerSettings
import java.util.Calendar
import java.util.TimeZone
import kotlin.math.*

data class PrayerScheduleDay(
    val dateLabel: String,
    val subuh: String,
    val terbit: String,
    val dzuhur: String,
    val ashar: String,
    val maghrib: String,
    val isya: String,
    val timesMinutes: List<Pair<String, Int>>,
    val imsak: String = "",
    val isOnlineSynced: Boolean = false
)

/**
 * Pure Kotlin astronomical solar-position prayer time calculator.
 * Calculates schedules strictly from each user's latitude, longitude, and timezone.
 */
object PrayerTimeCalculator {

    fun calculate(
        settings: PersonalPrayerSettings,
        calendar: Calendar = Formatters.nowCalendar(TimeZone.getTimeZone(settings.timezoneId))
    ): PrayerScheduleDay {
        val tz = TimeZone.getTimeZone(settings.timezoneId)
        val cal = Calendar.getInstance(tz).apply { timeInMillis = calendar.timeInMillis }
        val year = cal.get(Calendar.YEAR)
        val month = cal.get(Calendar.MONTH) + 1
        val day = cal.get(Calendar.DAY_OF_MONTH)
        val tzOffsetHours = tz.getOffset(cal.timeInMillis) / 3_600_000.0
        val dateStr = String.format("%04d-%02d-%02d", year, month, day)

        // Prefer official online-synced Aladhan/Kemenag schedule when available for this date
        if (settings.syncedPrayerDateIso == dateStr &&
            settings.syncedSubuh.length >= 5 &&
            settings.syncedDzuhur.length >= 5 &&
            settings.syncedAshar.length >= 5 &&
            settings.syncedMaghrib.length >= 5 &&
            settings.syncedIsya.length >= 5
        ) {
            val mSubuh = parseMinutes(settings.syncedSubuh)
            val mDzuhur = parseMinutes(settings.syncedDzuhur)
            val mAshar = parseMinutes(settings.syncedAshar)
            val mMaghrib = parseMinutes(settings.syncedMaghrib)
            val mIsya = parseMinutes(settings.syncedIsya)
            if (mSubuh != null && mDzuhur != null && mAshar != null && mMaghrib != null && mIsya != null) {
                val terbitStr = settings.syncedTerbit.ifBlank { formatMinutes(mSubuh + 75) }
                return PrayerScheduleDay(
                    dateLabel = Formatters.formatShortDateId(dateStr),
                    subuh = settings.syncedSubuh,
                    terbit = terbitStr,
                    dzuhur = settings.syncedDzuhur,
                    ashar = settings.syncedAshar,
                    maghrib = settings.syncedMaghrib,
                    isya = settings.syncedIsya,
                    timesMinutes = listOf(
                        "Subuh" to mSubuh,
                        "Dzuhur" to mDzuhur,
                        "Ashar" to mAshar,
                        "Maghrib" to mMaghrib,
                        "Isya" to mIsya
                    ),
                    imsak = settings.syncedImsak.ifBlank { formatMinutes(mSubuh - 10) },
                    isOnlineSynced = true
                )
            }
        }

        val jd = julianDate(year, month, day) - settings.longitude / (15.0 * 24.0)
        val (decl, eqTime) = sunPosition(jd)

        val (fajrAngle, ishaAngle) = when (settings.calculationMethod) {
            "MWL" -> 18.0 to 17.0
            "UMM_AL_QURA" -> 18.5 to 18.5
            else -> 20.0 to 18.0 // Kemenag RI standard
        }
        val asrFactor = if (settings.asrMethod == "HANAFI") 2.0 else 1.0

        val noon = fixHour(12.0 + tzOffsetHours - settings.longitude / 15.0 - eqTime)
        val sunrise = noon - hourAngle(settings.latitude, decl, 0.833) / 15.0
        val sunset = noon + hourAngle(settings.latitude, decl, 0.833) / 15.0
        val fajr = noon - hourAngle(settings.latitude, decl, fajrAngle) / 15.0
        val isha = noon + hourAngle(settings.latitude, decl, ishaAngle) / 15.0
        val asr = noon + asrHourAngle(settings.latitude, decl, asrFactor) / 15.0

        val mSubuh = toMinutes(fajr) + settings.offsetSubuh
        val mTerbit = toMinutes(sunrise)
        val mDzuhur = toMinutes(noon) + settings.offsetDzuhur
        val mAshar = toMinutes(asr) + settings.offsetAshar
        val mMaghrib = toMinutes(sunset) + settings.offsetMaghrib
        val mIsya = toMinutes(isha) + settings.offsetIsya

        return PrayerScheduleDay(
            dateLabel = Formatters.formatShortDateId(dateStr),
            subuh = formatMinutes(mSubuh),
            terbit = formatMinutes(mTerbit),
            dzuhur = formatMinutes(mDzuhur),
            ashar = formatMinutes(mAshar),
            maghrib = formatMinutes(mMaghrib),
            isya = formatMinutes(mIsya),
            timesMinutes = listOf(
                "Subuh" to mSubuh,
                "Dzuhur" to mDzuhur,
                "Ashar" to mAshar,
                "Maghrib" to mMaghrib,
                "Isya" to mIsya
            ),
            imsak = formatMinutes(mSubuh - 10),
            isOnlineSynced = false
        )
    }

    private fun parseMinutes(hm: String): Int? {
        val parts = hm.trim().split(":")
        if (parts.size < 2) return null
        val h = parts[0].toIntOrNull() ?: return null
        val m = parts[1].toIntOrNull() ?: return null
        if (h !in 0..23 || m !in 0..59) return null
        return h * 60 + m
    }

    fun calculateNextDays(settings: PersonalPrayerSettings, days: Int = 7): List<PrayerScheduleDay> {
        val tz = TimeZone.getTimeZone(settings.timezoneId)
        val base = Formatters.nowCalendar(tz)
        return (0 until days).map { offset ->
            val cal = Calendar.getInstance(tz).apply {
                timeInMillis = base.timeInMillis
                add(Calendar.DAY_OF_MONTH, offset)
            }
            calculate(settings, cal)
        }
    }

    fun getNextPrayerAndCountdown(settings: PersonalPrayerSettings): Triple<String, String, String> {
        val tz = TimeZone.getTimeZone(settings.timezoneId)
        val now = Formatters.nowCalendar(tz)
        val schedule = calculate(settings, now)
        val nowMinutes = now.get(Calendar.HOUR_OF_DAY) * 60 + now.get(Calendar.MINUTE)
        val nowSec = now.get(Calendar.SECOND)

        val next = schedule.timesMinutes.firstOrNull { it.second > nowMinutes }
        val (name, diffMinutes) = if (next != null) {
            next.first to (next.second - nowMinutes)
        } else {
            val subuh = schedule.timesMinutes.first()
            subuh.first to ((24 * 60 - nowMinutes) + subuh.second)
        }

        val totalSec = (diffMinutes * 60 - nowSec).coerceAtLeast(0)
        val h = totalSec / 3600
        val m = (totalSec % 3600) / 60
        val s = totalSec % 60
        val timeText = schedule.timesMinutes.firstOrNull { it.first == name }?.let { formatMinutes(it.second) } ?: "--:--"
        val countdown = String.format("%02d:%02d:%02d", h, m, s)
        return Triple(name, timeText, countdown)
    }

    private fun julianDate(year: Int, month: Int, day: Int): Double {
        var y = year
        var m = month
        if (m <= 2) {
            y -= 1
            m += 12
        }
        val a = floor(y / 100.0)
        val b = 2.0 - a + floor(a / 4.0)
        return floor(365.25 * (y + 4716)) + floor(30.6001 * (m + 1)) + day + b - 1524.5
    }

    private fun sunPosition(jd: Double): Pair<Double, Double> {
        val d = jd - 2451545.0
        val g = fixAngle(357.529 + 0.98560028 * d)
        val q = fixAngle(280.459 + 0.98564736 * d)
        val l = fixAngle(q + 1.915 * sinDeg(g) + 0.020 * sinDeg(2 * g))
        val e = 23.439 - 0.00000036 * d
        val ra = atan2(cosDeg(e) * sinDeg(l), cosDeg(l)) * 180.0 / PI / 15.0
        val decl = asin(sinDeg(e) * sinDeg(l)) * 180.0 / PI
        val eqTime = q / 15.0 - fixHour(ra)
        return decl to eqTime
    }

    private fun hourAngle(lat: Double, decl: Double, angle: Double): Double {
        val cosH = (-sinDeg(angle) - sinDeg(lat) * sinDeg(decl)) / (cosDeg(lat) * cosDeg(decl))
        return acos(cosH.coerceIn(-1.0, 1.0)) * 180.0 / PI
    }

    private fun asrHourAngle(lat: Double, decl: Double, shadowFactor: Double): Double {
        val angleRad = -atan(1.0 / (shadowFactor + tan(abs(lat - decl) * PI / 180.0)))
        val cosH = (sin(angleRad) - sinDeg(lat) * sinDeg(decl)) / (cosDeg(lat) * cosDeg(decl))
        return acos(cosH.coerceIn(-1.0, 1.0)) * 180.0 / PI
    }

    private fun toMinutes(hour: Double): Int = ((fixHour(hour) * 60.0).roundToInt()) % (24 * 60)

    private fun formatMinutes(minutes: Int): String {
        val normalized = ((minutes % 1440) + 1440) % 1440
        return String.format("%02d:%02d", normalized / 60, normalized % 60)
    }

    private fun sinDeg(d: Double) = sin(d * PI / 180.0)
    private fun cosDeg(d: Double) = cos(d * PI / 180.0)
    private fun fixAngle(a: Double): Double {
        var r = a % 360.0
        if (r < 0) r += 360.0
        return r
    }
    private fun fixHour(h: Double): Double {
        var r = h % 24.0
        if (r < 0) r += 24.0
        return r
    }
}
