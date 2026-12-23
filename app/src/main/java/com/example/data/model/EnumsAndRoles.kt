package com.example.data.model

enum class UserRole(val code: String, val label: String, val deskripsi: String) {
    SUPER_ADMIN("SUPER_ADMIN", "Super Admin (Pengembang)", "Pengembang aplikasi MY RIMUT dengan akses penuh ke seluruh sistem, akun, konfigurasi, audit, dan modul"),
    ADMIN("ADMIN", "Admin Terpadu", "Mencakup Bendahara, Petugas Zakat, Petugas Pembangunan, santri, ustaz, kelompok kelas, tagihan, kiriman uang, & alumni"),
    PIMPINAN("PIMPINAN", "Pimpinan Pesantren", "Mode kontrol dan pengawasan penuh seluruh laporan tanpa mengubah data"),
    USTAZ("USTAZ", "Ustaz", "Mengelola materi, absensi, hafalan, dan perkembangan santri di kelompok kelasnya"),
    BENDAHARA("BENDAHARA", "Admin Terpadu", "Digabung ke peran Admin Terpadu"),
    PETUGAS_ZAKAT("PETUGAS_ZAKAT", "Admin Terpadu", "Digabung ke peran Admin Terpadu"),
    PETUGAS_PEMBANGUNAN("PETUGAS_PEMBANGUNAN", "Admin Terpadu", "Digabung ke peran Admin Terpadu"),
    WALI_SANTRI("WALI_SANTRI", "Wali Santri", "Memantau progres anak, kirim uang & bukti (SPP/uang jajan/zakat/shodaqoh), bayar tagihan bulanan"),
    ALUMNI("ALUMNI", "Alumni", "Jejaring alumni pesantren, profil kelulusan, info pembangunan, serta kirim zakat & shodaqoh");

    companion object {
        val activeRoles: List<UserRole> = listOf(
            SUPER_ADMIN, ADMIN, PIMPINAN, USTAZ, WALI_SANTRI, ALUMNI
        )

        fun fromCode(code: String): UserRole {
            return when (code) {
                "BENDAHARA", "PETUGAS_ZAKAT", "PETUGAS_PEMBANGUNAN" -> ADMIN
                else -> entries.firstOrNull { it.code == code } ?: WALI_SANTRI
            }
        }
    }
}

object RoleAccess {
    private val adminSet = setOf(UserRole.SUPER_ADMIN, UserRole.ADMIN)

    // Pimpinan is strictly read-only oversight ("hanya mengkontrol")
    fun isReadOnlyMonitor(role: UserRole): Boolean = role == UserRole.PIMPINAN

    fun canManageSantri(role: UserRole): Boolean = role in adminSet
    fun canViewAllSantri(role: UserRole): Boolean = role !in setOf(UserRole.WALI_SANTRI, UserRole.USTAZ, UserRole.ALUMNI)
    fun canManageUstaz(role: UserRole): Boolean = role in adminSet
    fun canManageAbsensi(role: UserRole): Boolean = role in setOf(UserRole.SUPER_ADMIN, UserRole.ADMIN, UserRole.USTAZ)
    fun canApprovePerizinan(role: UserRole): Boolean = role in adminSet
    fun canViewPembinaan(role: UserRole): Boolean = role in setOf(UserRole.SUPER_ADMIN, UserRole.ADMIN, UserRole.PIMPINAN, UserRole.USTAZ)
    fun canManagePembinaan(role: UserRole): Boolean = role in setOf(UserRole.SUPER_ADMIN, UserRole.ADMIN, UserRole.USTAZ)
    fun canManageKitab(role: UserRole): Boolean = role in setOf(UserRole.SUPER_ADMIN, UserRole.ADMIN, UserRole.USTAZ)
    fun canManageMateriAndHafalan(role: UserRole): Boolean = role in setOf(UserRole.SUPER_ADMIN, UserRole.ADMIN, UserRole.USTAZ)
    fun canViewPenilaian(role: UserRole): Boolean = role != UserRole.ALUMNI
    fun canManagePenilaian(role: UserRole): Boolean = role in setOf(UserRole.SUPER_ADMIN, UserRole.ADMIN, UserRole.USTAZ)

    // Bendahara, Petugas Zakat, and Petugas Pembangunan merged into Admin Terpadu
    fun canManageKeuangan(role: UserRole): Boolean = role in adminSet
    fun canViewKeuangan(role: UserRole): Boolean = role in setOf(UserRole.SUPER_ADMIN, UserRole.ADMIN, UserRole.PIMPINAN)
    fun canManageZakat(role: UserRole): Boolean = role in adminSet
    fun canViewZakat(role: UserRole): Boolean = role in setOf(UserRole.SUPER_ADMIN, UserRole.ADMIN, UserRole.PIMPINAN)
    fun canManageShodaqoh(role: UserRole): Boolean = role in adminSet
    fun canManagePembangunan(role: UserRole): Boolean = role in adminSet
    fun canApprovePembangunan(role: UserRole): Boolean = role == UserRole.SUPER_ADMIN
    fun canViewKirimanUang(role: UserRole): Boolean = true
    fun canVerifyKirimanUang(role: UserRole): Boolean = role in adminSet

    fun canManageQuotes(role: UserRole): Boolean = role in adminSet
    fun canManageArtikel(role: UserRole): Boolean = role in setOf(UserRole.SUPER_ADMIN, UserRole.ADMIN, UserRole.PIMPINAN, UserRole.USTAZ)
    fun canManageDakwah(role: UserRole): Boolean = role in setOf(UserRole.SUPER_ADMIN, UserRole.ADMIN, UserRole.USTAZ)
    fun canManageKegiatan(role: UserRole): Boolean = role in adminSet
    fun canManagePengumuman(role: UserRole): Boolean = role in adminSet
    fun canManageUsers(role: UserRole): Boolean = role in adminSet
    fun canPromoteAdmin(role: UserRole): Boolean = role == UserRole.SUPER_ADMIN
    fun canViewAuditLog(role: UserRole): Boolean = role in setOf(UserRole.SUPER_ADMIN, UserRole.ADMIN, UserRole.PIMPINAN)

    fun canViewAlumni(role: UserRole): Boolean = role != UserRole.WALI_SANTRI
    fun canManageAlumni(role: UserRole): Boolean = role in adminSet
    fun canSelfUpdateAlumni(role: UserRole): Boolean = role == UserRole.ALUMNI
    fun canDeleteData(role: UserRole): Boolean = role in adminSet
    fun canViewExecutiveStats(role: UserRole): Boolean = role in setOf(UserRole.SUPER_ADMIN, UserRole.ADMIN, UserRole.PIMPINAN)
}

enum class FundType(val code: String, val label: String) {
    OPERASIONAL("OPERASIONAL", "Dana Operasional"),
    KEUANGAN_SANTRI("KEUANGAN_SANTRI", "Keuangan Santri"),
    ZAKAT("ZAKAT", "Dana Zakat"),
    SHODAQOH("SHODAQOH", "Dana Shodaqoh"),
    PEMBANGUNAN("PEMBANGUNAN", "Dana Pembangunan"),
    WAKAF("WAKAF", "Dana Wakaf");

    companion object {
        fun fromCode(code: String): FundType = entries.firstOrNull { it.code == code } ?: OPERASIONAL
    }
}

object SantriFinanceHelper {
    const val KATEGORI_BULANAN = "Uang Bulanan"
    const val KATEGORI_JAJAN = "Uang Jajan"
    val transferOptions: List<String> = listOf(KATEGORI_BULANAN, KATEGORI_JAJAN)

    fun classifyJenis(jenisKiriman: String): String {
        return if (jenisKiriman.contains("Jajan", ignoreCase = true)) KATEGORI_JAJAN else KATEGORI_BULANAN
    }

    fun isKeuanganSantri(keperluan: String): Boolean = keperluan == "Kirim Uang Anak"
}

data class IndonesianCity(
    val province: String,
    val city: String,
    val district: String,
    val latitude: Double,
    val longitude: Double,
    val timezoneId: String,
    val tzLabel: String
)

object IndonesianCities {
    val list: List<IndonesianCity> = listOf(
        IndonesianCity("Jawa Barat", "Kab. Sumedang", "Sumedang Utara", -6.8586, 107.9207, "Asia/Jakarta", "WIB"),
        IndonesianCity("Jawa Barat", "Kota Bandung", "Coblong", -6.9175, 107.6191, "Asia/Jakarta", "WIB"),
        IndonesianCity("Jawa Barat", "Kab. Garut", "Garut Kota", -7.2279, 107.9087, "Asia/Jakarta", "WIB"),
        IndonesianCity("Jawa Barat", "Kota Tasikmalaya", "Tawang", -7.3274, 108.2207, "Asia/Jakarta", "WIB"),
        IndonesianCity("Jawa Barat", "Kota Cirebon", "Kejaksan", -6.7320, 108.5523, "Asia/Jakarta", "WIB"),
        IndonesianCity("Jawa Barat", "Kota Bogor", "Bogor Tengah", -6.5971, 106.8060, "Asia/Jakarta", "WIB"),
        IndonesianCity("Jawa Barat", "Kota Bekasi", "Bekasi Selatan", -6.2383, 106.9756, "Asia/Jakarta", "WIB"),
        IndonesianCity("Jawa Barat", "Kota Depok", "Beji", -6.4025, 106.7942, "Asia/Jakarta", "WIB"),
        IndonesianCity("DKI Jakarta", "Jakarta Pusat", "Menteng", -6.2088, 106.8456, "Asia/Jakarta", "WIB"),
        IndonesianCity("Banten", "Kota Serang", "Serang", -6.1200, 106.1503, "Asia/Jakarta", "WIB"),
        IndonesianCity("Jawa Tengah", "Kota Semarang", "Semarang Tengah", -6.9932, 110.4203, "Asia/Jakarta", "WIB"),
        IndonesianCity("DI Yogyakarta", "Kota Yogyakarta", "Gondokusuman", -7.7956, 110.3695, "Asia/Jakarta", "WIB"),
        IndonesianCity("Jawa Tengah", "Kota Surakarta", "Laweyan", -7.5755, 110.8243, "Asia/Jakarta", "WIB"),
        IndonesianCity("Jawa Timur", "Kota Surabaya", "Genteng", -7.2575, 112.7521, "Asia/Jakarta", "WIB"),
        IndonesianCity("Jawa Timur", "Kota Malang", "Klojen", -7.9666, 112.6326, "Asia/Jakarta", "WIB"),
        IndonesianCity("Jawa Timur", "Kab. Jombang", "Jombang", -7.5468, 112.2331, "Asia/Jakarta", "WIB"),
        IndonesianCity("Sumatera Utara", "Kota Medan", "Medan Baru", 3.5952, 98.6722, "Asia/Jakarta", "WIB"),
        IndonesianCity("Sumatera Barat", "Kota Padang", "Padang Barat", -0.9471, 100.4172, "Asia/Jakarta", "WIB"),
        IndonesianCity("Sumatera Selatan", "Kota Palembang", "Ilir Timur", -2.9761, 104.7754, "Asia/Jakarta", "WIB"),
        IndonesianCity("Aceh", "Kota Banda Aceh", "Baiturrahman", 5.5483, 95.3238, "Asia/Jakarta", "WIB"),
        IndonesianCity("Lampung", "Kota Bandar Lampung", "Tanjung Karang", -5.3971, 105.2668, "Asia/Jakarta", "WIB"),
        IndonesianCity("Kalimantan Selatan", "Kota Banjarmasin", "Banjarmasin Tengah", -3.3194, 114.5908, "Asia/Makassar", "WITA"),
        IndonesianCity("Kalimantan Timur", "Kota Balikpapan", "Balikpapan Kota", -1.2379, 116.8529, "Asia/Makassar", "WITA"),
        IndonesianCity("Sulawesi Selatan", "Kota Makassar", "Ujung Pandang", -5.1477, 119.4327, "Asia/Makassar", "WITA"),
        IndonesianCity("Bali", "Kota Denpasar", "Denpasar Barat", -8.6705, 115.2126, "Asia/Makassar", "WITA"),
        IndonesianCity("Nusa Tenggara Barat", "Kota Mataram", "Mataram", -8.5833, 116.1167, "Asia/Makassar", "WITA"),
        IndonesianCity("Papua", "Kota Jayapura", "Jayapura Utara", -2.5916, 140.6690, "Asia/Jayapura", "WIT")
    )
}

enum class AppRoute(val route: String, val label: String) {
    DASHBOARD("dashboard", "Dashboard"),
    SANTRI("santri", "Data Santri"),
    USTAZ("ustaz", "Data Ustaz"),
    ABSENSI("absensi", "Absensi"),
    PERIZINAN("perizinan", "Perizinan"),
    PEMBINAAN("pembinaan", "Pembinaan"),
    KITAB_KUNING("kitab_kuning", "Kajian Kitab Kuning"),
    PENILAIAN("penilaian", "Penilaian Santri"),
    KEUANGAN("keuangan", "Keuangan & Tagihan"),
    KIRIMAN_UANG("kiriman_uang", "Kirim Uang"),
    ZAKAT("zakat", "Zakat"),
    SHODAQOH("shodaqoh", "Shodaqoh"),
    PEMBANGUNAN("pembangunan", "Dana Pembangunan"),
    ALUMNI("alumni", "Alumni Pesantren"),
    JADWAL_SHOLAT("jadwal_sholat", "Jadwal Sholat"),
    AL_QURAN("al_quran", "Al-Qur'an"),
    QUOTES("quotes", "Quotes Islami"),
    KAJIAN_ISLAMI("kajian_islami", "Kajian Islami"),
    KEGIATAN("kegiatan", "Kegiatan"),
    PENGUMUMAN("pengumuman", "Pengumuman"),
    PENGGUNA("pengguna", "Pengguna"),
    LAPORAN("laporan", "Laporan & Ekspor"),
    PENGATURAN("pengaturan", "Pengaturan")
}
