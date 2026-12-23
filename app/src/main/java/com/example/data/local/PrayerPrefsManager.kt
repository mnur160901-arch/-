package com.example.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.doublePreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.myRimutDataStore: DataStore<Preferences> by preferencesDataStore(name = "my_rimut_prefs")

data class PersonalPrayerSettings(
    val locationMode: String = "MANUAL", // AUTO / MANUAL / SAVED
    val latitude: Double = -6.8586,
    val longitude: Double = 107.9207,
    val province: String = "Jawa Barat",
    val city: String = "Kab. Sumedang",
    val district: String = "Sumedang Utara",
    val timezoneId: String = "Asia/Jakarta",
    val calculationMethod: String = "KEMENAG", // KEMENAG / MWL / UMM_AL_QURA
    val asrMethod: String = "SHAFII", // SHAFII / HANAFI
    val offsetSubuh: Int = 2,
    val offsetDzuhur: Int = 2,
    val offsetAshar: Int = 2,
    val offsetMaghrib: Int = 2,
    val offsetIsya: Int = 2,
    val alarmSubuh: Boolean = true,
    val alarmDzuhur: Boolean = true,
    val alarmAshar: Boolean = true,
    val alarmMaghrib: Boolean = true,
    val alarmIsya: Boolean = true,
    val reminderMinutes: Int = 10, // 0, 5, 10, 15
    val soundMode: String = "ADZAN", // ADZAN / PENGINGAT / SENYAP
    val lastUpdatedLabel: String = "Belum diperbarui",
    val googleTimeSynced: Boolean = false,
    val hijriAdjustment: Int = 0, // -2..+2 hari untuk penyesuaian Sidang Isbat / LF PBNU (NU Online)
    val hijriAutoMaghrib: Boolean = true, // Pergantian hari Hijriyah saat Maghrib
    val syncedHijriDate: String = "",
    val syncedHijriBaseIso: String = "",
    val hijriSource: String = "Kalkulasi Lokal",
    val syncedPrayerDateIso: String = "",
    val syncedImsak: String = "",
    val syncedSubuh: String = "",
    val syncedTerbit: String = "",
    val syncedDzuhur: String = "",
    val syncedAshar: String = "",
    val syncedMaghrib: String = "",
    val syncedIsya: String = "",
    val prayerSource: String = "Kalkulasi Astronomis"
)

data class AppConfigPrefs(
    val activeUserId: Int = -1,
    val customLogoUri: String = "",
    val waliCanRequestIzin: Boolean = true,
    val notifQuotes: Boolean = true,
    val notifArtikel: Boolean = true,
    val notifPengumuman: Boolean = true,
    val notifSholat: Boolean = true,
    val darkMode: Boolean = false
)

class PrayerPrefsManager(private val context: Context) {

    private fun keyPrefix(userId: Int) = "u_${if (userId > 0) userId else 0}_"

    fun observePrayerSettings(userId: Int): Flow<PersonalPrayerSettings> {
        val p = keyPrefix(userId)
        return context.myRimutDataStore.data.map { prefs ->
            PersonalPrayerSettings(
                locationMode = prefs[stringPreferencesKey("${p}loc_mode")] ?: "MANUAL",
                latitude = prefs[doublePreferencesKey("${p}lat")] ?: -6.8586,
                longitude = prefs[doublePreferencesKey("${p}lng")] ?: 107.9207,
                province = prefs[stringPreferencesKey("${p}prov")] ?: "Jawa Barat",
                city = prefs[stringPreferencesKey("${p}city")] ?: "Kab. Sumedang",
                district = prefs[stringPreferencesKey("${p}dist")] ?: "Sumedang Utara",
                timezoneId = prefs[stringPreferencesKey("${p}tz")] ?: "Asia/Jakarta",
                calculationMethod = prefs[stringPreferencesKey("${p}calc")] ?: "KEMENAG",
                asrMethod = prefs[stringPreferencesKey("${p}asr")] ?: "SHAFII",
                offsetSubuh = prefs[intPreferencesKey("${p}off_subuh")] ?: 2,
                offsetDzuhur = prefs[intPreferencesKey("${p}off_dzuhur")] ?: 2,
                offsetAshar = prefs[intPreferencesKey("${p}off_ashar")] ?: 2,
                offsetMaghrib = prefs[intPreferencesKey("${p}off_maghrib")] ?: 2,
                offsetIsya = prefs[intPreferencesKey("${p}off_isya")] ?: 2,
                alarmSubuh = prefs[booleanPreferencesKey("${p}al_subuh")] ?: true,
                alarmDzuhur = prefs[booleanPreferencesKey("${p}al_dzuhur")] ?: true,
                alarmAshar = prefs[booleanPreferencesKey("${p}al_ashar")] ?: true,
                alarmMaghrib = prefs[booleanPreferencesKey("${p}al_maghrib")] ?: true,
                alarmIsya = prefs[booleanPreferencesKey("${p}al_isya")] ?: true,
                reminderMinutes = prefs[intPreferencesKey("${p}rem_min")] ?: 10,
                soundMode = prefs[stringPreferencesKey("${p}sound")] ?: "ADZAN",
                lastUpdatedLabel = prefs[stringPreferencesKey("${p}updated")] ?: "Default lokal",
                googleTimeSynced = prefs[booleanPreferencesKey("google_time_synced")] ?: false,
                hijriAdjustment = prefs[intPreferencesKey("${p}hijri_adj")] ?: 0,
                hijriAutoMaghrib = prefs[booleanPreferencesKey("${p}hijri_maghrib")] ?: true,
                syncedHijriDate = prefs[stringPreferencesKey("${p}hijri_val")] ?: "",
                syncedHijriBaseIso = prefs[stringPreferencesKey("${p}hijri_iso")] ?: "",
                hijriSource = prefs[stringPreferencesKey("${p}hijri_src")] ?: "Kalkulasi Lokal",
                syncedPrayerDateIso = prefs[stringPreferencesKey("${p}sp_iso")] ?: "",
                syncedImsak = prefs[stringPreferencesKey("${p}sp_imsak")] ?: "",
                syncedSubuh = prefs[stringPreferencesKey("${p}sp_subuh")] ?: "",
                syncedTerbit = prefs[stringPreferencesKey("${p}sp_terbit")] ?: "",
                syncedDzuhur = prefs[stringPreferencesKey("${p}sp_dzuhur")] ?: "",
                syncedAshar = prefs[stringPreferencesKey("${p}sp_ashar")] ?: "",
                syncedMaghrib = prefs[stringPreferencesKey("${p}sp_maghrib")] ?: "",
                syncedIsya = prefs[stringPreferencesKey("${p}sp_isya")] ?: "",
                prayerSource = prefs[stringPreferencesKey("${p}sp_src")] ?: "Kalkulasi Astronomis"
            )
        }
    }

    suspend fun savePrayerSettings(userId: Int, s: PersonalPrayerSettings) {
        val p = keyPrefix(userId)
        context.myRimutDataStore.edit { prefs ->
            prefs[stringPreferencesKey("${p}loc_mode")] = s.locationMode
            prefs[doublePreferencesKey("${p}lat")] = s.latitude
            prefs[doublePreferencesKey("${p}lng")] = s.longitude
            prefs[stringPreferencesKey("${p}prov")] = s.province
            prefs[stringPreferencesKey("${p}city")] = s.city
            prefs[stringPreferencesKey("${p}dist")] = s.district
            prefs[stringPreferencesKey("${p}tz")] = s.timezoneId
            prefs[stringPreferencesKey("${p}calc")] = s.calculationMethod
            prefs[stringPreferencesKey("${p}asr")] = s.asrMethod
            prefs[intPreferencesKey("${p}off_subuh")] = s.offsetSubuh
            prefs[intPreferencesKey("${p}off_dzuhur")] = s.offsetDzuhur
            prefs[intPreferencesKey("${p}off_ashar")] = s.offsetAshar
            prefs[intPreferencesKey("${p}off_maghrib")] = s.offsetMaghrib
            prefs[intPreferencesKey("${p}off_isya")] = s.offsetIsya
            prefs[booleanPreferencesKey("${p}al_subuh")] = s.alarmSubuh
            prefs[booleanPreferencesKey("${p}al_dzuhur")] = s.alarmDzuhur
            prefs[booleanPreferencesKey("${p}al_ashar")] = s.alarmAshar
            prefs[booleanPreferencesKey("${p}al_maghrib")] = s.alarmMaghrib
            prefs[booleanPreferencesKey("${p}al_isya")] = s.alarmIsya
            prefs[intPreferencesKey("${p}rem_min")] = s.reminderMinutes
            prefs[stringPreferencesKey("${p}sound")] = s.soundMode
            prefs[stringPreferencesKey("${p}updated")] = s.lastUpdatedLabel
            prefs[intPreferencesKey("${p}hijri_adj")] = s.hijriAdjustment.coerceIn(-2, 2)
            prefs[booleanPreferencesKey("${p}hijri_maghrib")] = s.hijriAutoMaghrib
            prefs[stringPreferencesKey("${p}hijri_val")] = s.syncedHijriDate
            prefs[stringPreferencesKey("${p}hijri_iso")] = s.syncedHijriBaseIso
            prefs[stringPreferencesKey("${p}hijri_src")] = s.hijriSource
            prefs[stringPreferencesKey("${p}sp_iso")] = s.syncedPrayerDateIso
            prefs[stringPreferencesKey("${p}sp_imsak")] = s.syncedImsak
            prefs[stringPreferencesKey("${p}sp_subuh")] = s.syncedSubuh
            prefs[stringPreferencesKey("${p}sp_terbit")] = s.syncedTerbit
            prefs[stringPreferencesKey("${p}sp_dzuhur")] = s.syncedDzuhur
            prefs[stringPreferencesKey("${p}sp_ashar")] = s.syncedAshar
            prefs[stringPreferencesKey("${p}sp_maghrib")] = s.syncedMaghrib
            prefs[stringPreferencesKey("${p}sp_isya")] = s.syncedIsya
            prefs[stringPreferencesKey("${p}sp_src")] = s.prayerSource
        }
    }

    val googleTimeOffsetMs: Flow<Long> = context.myRimutDataStore.data.map { prefs ->
        prefs[longPreferencesKey("google_time_offset_ms")] ?: 0L
    }

    suspend fun saveGoogleTimeSync(offsetMs: Long, synced: Boolean) {
        context.myRimutDataStore.edit { prefs ->
            prefs[longPreferencesKey("google_time_offset_ms")] = offsetMs
            prefs[booleanPreferencesKey("google_time_synced")] = synced
        }
    }

    val appConfig: Flow<AppConfigPrefs> = context.myRimutDataStore.data.map { prefs ->
        AppConfigPrefs(
            activeUserId = prefs[intPreferencesKey("active_user_id")] ?: -1,
            customLogoUri = prefs[stringPreferencesKey("custom_logo_uri")] ?: "",
            waliCanRequestIzin = prefs[booleanPreferencesKey("wali_req_izin")] ?: true,
            notifQuotes = prefs[booleanPreferencesKey("notif_quotes")] ?: true,
            notifArtikel = prefs[booleanPreferencesKey("notif_artikel")] ?: true,
            notifPengumuman = prefs[booleanPreferencesKey("notif_pengumuman")] ?: true,
            notifSholat = prefs[booleanPreferencesKey("notif_sholat")] ?: true,
            darkMode = prefs[booleanPreferencesKey("dark_mode")] ?: false
        )
    }

    suspend fun setActiveUserId(id: Int) {
        context.myRimutDataStore.edit { it[intPreferencesKey("active_user_id")] = id }
    }

    suspend fun setCustomLogoUri(uri: String) {
        context.myRimutDataStore.edit { it[stringPreferencesKey("custom_logo_uri")] = uri }
    }

    suspend fun setWaliCanRequestIzin(allowed: Boolean) {
        context.myRimutDataStore.edit { it[booleanPreferencesKey("wali_req_izin")] = allowed }
    }

    suspend fun setNotifPref(key: String, enabled: Boolean) {
        context.myRimutDataStore.edit { it[booleanPreferencesKey(key)] = enabled }
    }

    suspend fun setDarkMode(enabled: Boolean) {
        context.myRimutDataStore.edit { it[booleanPreferencesKey("dark_mode")] = enabled }
    }

    // Al-Qur'an Reader Preferences (per device/session)
    val quranPrefs: Flow<QuranReaderPrefs> = context.myRimutDataStore.data.map { prefs ->
        QuranReaderPrefs(
            lastSurahNomor = prefs[intPreferencesKey("quran_last_surah")] ?: 1,
            lastSurahName = prefs[stringPreferencesKey("quran_last_surah_name")] ?: "Al-Fatihah",
            lastAyatNomor = prefs[intPreferencesKey("quran_last_ayat")] ?: 1,
            qariId = prefs[stringPreferencesKey("quran_qari_id")] ?: "05",
            arabicFontSp = prefs[intPreferencesKey("quran_font_sp")] ?: 28,
            showLatin = prefs[booleanPreferencesKey("quran_show_latin")] ?: true,
            showTranslation = prefs[booleanPreferencesKey("quran_show_translation")] ?: true,
            bookmarksRaw = prefs[stringPreferencesKey("quran_bookmarks")] ?: ""
        )
    }

    suspend fun saveQuranLastRead(surahNomor: Int, surahName: String, ayatNomor: Int) {
        context.myRimutDataStore.edit { prefs ->
            prefs[intPreferencesKey("quran_last_surah")] = surahNomor
            prefs[stringPreferencesKey("quran_last_surah_name")] = surahName
            prefs[intPreferencesKey("quran_last_ayat")] = ayatNomor
        }
    }

    suspend fun saveQuranDisplay(qariId: String, fontSp: Int, showLatin: Boolean, showTranslation: Boolean) {
        context.myRimutDataStore.edit { prefs ->
            prefs[stringPreferencesKey("quran_qari_id")] = qariId
            prefs[intPreferencesKey("quran_font_sp")] = fontSp.coerceIn(20, 40)
            prefs[booleanPreferencesKey("quran_show_latin")] = showLatin
            prefs[booleanPreferencesKey("quran_show_translation")] = showTranslation
        }
    }

    suspend fun saveQuranBookmarksRaw(raw: String) {
        context.myRimutDataStore.edit { prefs ->
            prefs[stringPreferencesKey("quran_bookmarks")] = raw
        }
    }
}

data class QuranReaderPrefs(
    val lastSurahNomor: Int = 1,
    val lastSurahName: String = "Al-Fatihah",
    val lastAyatNomor: Int = 1,
    val qariId: String = "05",
    val arabicFontSp: Int = 28,
    val showLatin: Boolean = true,
    val showTranslation: Boolean = true,
    val bookmarksRaw: String = ""
) {
    fun bookmarkList(): List<com.example.data.quran.QuranBookmarkItem> =
        bookmarksRaw.split("|").mapNotNull {
            if (it.isBlank()) null else com.example.data.quran.QuranBookmarkItem.decode(it)
        }
}
