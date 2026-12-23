package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import com.example.data.model.*
import com.example.util.Formatters
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

private val seedMutex = Mutex()

@Database(
    entities = [
        UserAccount::class,
        Santri::class,
        Ustaz::class,
        Absensi::class,
        Perizinan::class,
        Pembinaan::class,
        Kitab::class,
        MateriKajian::class,
        HafalanKitab::class,
        FinanceTransaction::class,
        StudentBill::class,
        JournalEntry::class,
        ZakatReceipt::class,
        Mustahik::class,
        ZakatDistribution::class,
        ShodaqohReceipt::class,
        DevelopmentProject::class,
        DevelopmentDonation::class,
        DevelopmentExpense::class,
        DailyQuote::class,
        IslamicArticle::class,
        IslamicMedia::class,
        Kegiatan::class,
        Pengumuman::class,
        AuditLog::class,
        KirimanUang::class,
        Alumni::class,
        PenilaianSantri::class,
        RekeningPesantren::class,
        MutasiRekening::class
    ],
    version = 7,
    exportSchema = false
)
abstract class MyRimutDatabase : RoomDatabase() {
    abstract fun educationDao(): EducationDao
    abstract fun financeDao(): FinanceDao
    abstract fun dakwahSystemDao(): DakwahSystemDao

    companion object {
        @Volatile
        private var INSTANCE: MyRimutDatabase? = null

        private val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE santri ADD COLUMN ustazPengampuId INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE santri ADD COLUMN ustazPengampuNama TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE student_bills ADD COLUMN komponenBulanan INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE student_bills ADD COLUMN komponenUangMakan INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE student_bills ADD COLUMN komponenUangJajan INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE student_bills ADD COLUMN buktiBayarUri TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE student_bills ADD COLUMN statusVerifikasi TEXT NOT NULL DEFAULT 'BELUM_BAYAR'")
                db.execSQL("ALTER TABLE student_bills ADD COLUMN tanggalKirimBukti TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE student_bills ADD COLUMN catatanPembayaran TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE student_bills ADD COLUMN verifikasiOleh TEXT NOT NULL DEFAULT ''")
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `kiriman_uang` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `nomorKiriman` TEXT NOT NULL,
                        `santriId` INTEGER NOT NULL,
                        `santriNama` TEXT NOT NULL,
                        `nis` TEXT NOT NULL,
                        `waliUserId` INTEGER NOT NULL,
                        `waliNama` TEXT NOT NULL,
                        `jenisKiriman` TEXT NOT NULL,
                        `nominal` INTEGER NOT NULL,
                        `tanggal` TEXT NOT NULL,
                        `metode` TEXT NOT NULL,
                        `catatan` TEXT NOT NULL,
                        `buktiUri` TEXT NOT NULL,
                        `status` TEXT NOT NULL,
                        `verifikasiOleh` TEXT NOT NULL,
                        `catatanAdmin` TEXT NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `alumni` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `userId` INTEGER NOT NULL,
                        `nis` TEXT NOT NULL,
                        `namaLengkap` TEXT NOT NULL,
                        `jenisKelamin` TEXT NOT NULL,
                        `tahunMasuk` TEXT NOT NULL,
                        `tahunLulus` TEXT NOT NULL,
                        `angkatan` TEXT NOT NULL,
                        `kelasTerakhir` TEXT NOT NULL,
                        `pekerjaan` TEXT NOT NULL,
                        `instansi` TEXT NOT NULL,
                        `kotaDomisili` TEXT NOT NULL,
                        `noHp` TEXT NOT NULL,
                        `email` TEXT NOT NULL,
                        `pesanTestimoni` TEXT NOT NULL,
                        `statusKabar` TEXT NOT NULL,
                        `isVerified` INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
            }
        }

        private val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE kiriman_uang ADD COLUMN keperluan TEXT NOT NULL DEFAULT 'Kirim Uang Anak'")
                db.execSQL("ALTER TABLE kiriman_uang ADD COLUMN nominalBulanan INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE kiriman_uang ADD COLUMN nominalUangMakan INTEGER NOT NULL DEFAULT 0")
            }
        }

        private val MIGRATION_3_4 = object : Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `penilaian_santri` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `santriId` INTEGER NOT NULL,
                        `santriNama` TEXT NOT NULL,
                        `nis` TEXT NOT NULL,
                        `kelas` TEXT NOT NULL,
                        `kelompokKajian` TEXT NOT NULL,
                        `ustazId` INTEGER NOT NULL,
                        `ustazNama` TEXT NOT NULL,
                        `periode` TEXT NOT NULL,
                        `tanggal` TEXT NOT NULL,
                        `nilaiAdab` INTEGER NOT NULL,
                        `nilaiIbadah` INTEGER NOT NULL,
                        `nilaiAkademik` INTEGER NOT NULL,
                        `nilaiHafalan` INTEGER NOT NULL,
                        `nilaiKebersihan` INTEGER NOT NULL,
                        `rataRata` INTEGER NOT NULL,
                        `predikat` TEXT NOT NULL,
                        `catatanUstaz` TEXT NOT NULL,
                        `tindakLanjut` TEXT NOT NULL
                    )
                    """.trimIndent()
                )
            }
        }

        private val MIGRATION_4_5 = object : Migration(4, 5) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE kitab ADD COLUMN jenisPembelajaran TEXT NOT NULL DEFAULT 'Dikaji & Dihafal'")
                db.execSQL("ALTER TABLE penilaian_santri ADD COLUMN kitabDikaji TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE penilaian_santri ADD COLUMN kitabDihafal TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE penilaian_santri ADD COLUMN capaianHafalanKitab TEXT NOT NULL DEFAULT ''")
            }
        }

        private val MIGRATION_5_6 = object : Migration(5, 6) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE daily_quotes ADD COLUMN imageUri TEXT NOT NULL DEFAULT ''")
            }
        }

        private val MIGRATION_6_7 = object : Migration(6, 7) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE kiriman_uang ADD COLUMN rekeningId INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE kiriman_uang ADD COLUMN rekeningTujuan TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE kiriman_uang ADD COLUMN sudahMasukRekening INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE kiriman_uang ADD COLUMN tanggalKonfirmasi TEXT NOT NULL DEFAULT ''")
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `rekening_pesantren` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `namaBank` TEXT NOT NULL,
                        `nomorRekening` TEXT NOT NULL,
                        `atasNama` TEXT NOT NULL,
                        `peruntukan` TEXT NOT NULL,
                        `saldoTercatat` INTEGER NOT NULL,
                        `catatan` TEXT NOT NULL,
                        `isActive` INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `mutasi_rekening` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `rekeningId` INTEGER NOT NULL,
                        `namaBank` TEXT NOT NULL,
                        `nomorRekening` TEXT NOT NULL,
                        `nominal` INTEGER NOT NULL,
                        `tanggal` TEXT NOT NULL,
                        `pengirim` TEXT NOT NULL,
                        `kodeReferensi` TEXT NOT NULL,
                        `statusCocok` TEXT NOT NULL,
                        `matchedKirimanNomor` TEXT NOT NULL
                    )
                    """.trimIndent()
                )
            }
        }

        fun getInstance(context: Context): MyRimutDatabase {
            return INSTANCE ?: synchronized(this) {
                val instance = Room.databaseBuilder(
                    context.applicationContext,
                    MyRimutDatabase::class.java,
                    "my_rimut_db"
                )
                    .addMigrations(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4, MIGRATION_4_5, MIGRATION_5_6, MIGRATION_6_7)
                    .addCallback(SeedCallback(context.applicationContext))
                    .fallbackToDestructiveMigration(true)
                    .build()
                INSTANCE = instance
                instance
            }
        }
    }

    private class SeedCallback(private val context: Context) : Callback() {
        override fun onCreate(db: SupportSQLiteDatabase) {
            super.onCreate(db)
            CoroutineScope(Dispatchers.IO).launch {
                val database = getInstance(context)
                seedInitialData(database)
            }
        }

        override fun onOpen(db: SupportSQLiteDatabase) {
            super.onOpen(db)
            CoroutineScope(Dispatchers.IO).launch {
                val database = getInstance(context)
                if (database.dakwahSystemDao().findUserByIdentifier("superadmin") != null) {
                    ensureV2SupplementSeed(database)
                }
            }
        }
    }
}

private suspend fun seedInitialData(db: MyRimutDatabase) {
    val edu = db.educationDao()
    val fin = db.financeDao()
    val sys = db.dakwahSystemDao()
    val today = Formatters.todayIso()
    val defaultPass = Formatters.hashPassword("myrimut123")

    // 1. Seed 8 Roles Accounts (hashed password, NEVER plaintext!)
    sys.insertUser(
        UserAccount(
            fullName = "Pengembang MY RIMUT", username = "superadmin",
            email = "superadmin@riyadlulmuttaqien.id", passwordHash = defaultPass,
            roleCode = UserRole.SUPER_ADMIN.code, phone = "081220001001"
        )
    )
    sys.insertUser(
        UserAccount(
            fullName = "Ust. Rahmat Hidayat", username = "admin",
            email = "admin@riyadlulmuttaqien.id", passwordHash = defaultPass,
            roleCode = UserRole.ADMIN.code, phone = "081220001002"
        )
    )
    sys.insertUser(
        UserAccount(
            fullName = "KH. M. Zainuddin", username = "pimpinan",
            email = "pimpinan@riyadlulmuttaqien.id", passwordHash = defaultPass,
            roleCode = UserRole.PIMPINAN.code, phone = "081220001003"
        )
    )
    sys.insertUser(
        UserAccount(
            fullName = "Ust. Abdul Halim, Lc.", username = "ustaz",
            email = "ustaz@riyadlulmuttaqien.id", passwordHash = defaultPass,
            roleCode = UserRole.USTAZ.code, phone = "081220001004",
            linkedUstazName = "Ust. Abdul Halim, Lc."
        )
    )
    sys.insertUser(
        UserAccount(
            fullName = "Hj. Siti Nurhayati", username = "bendahara",
            email = "bendahara@riyadlulmuttaqien.id", passwordHash = defaultPass,
            roleCode = UserRole.BENDAHARA.code, phone = "081220001005"
        )
    )
    sys.insertUser(
        UserAccount(
            fullName = "Ust. Deden Mulyana", username = "zakat",
            email = "zakat@riyadlulmuttaqien.id", passwordHash = defaultPass,
            roleCode = UserRole.PETUGAS_ZAKAT.code, phone = "081220001006"
        )
    )
    sys.insertUser(
        UserAccount(
            fullName = "Ir. H. Agus Salim", username = "pembangunan",
            email = "pembangunan@riyadlulmuttaqien.id", passwordHash = defaultPass,
            roleCode = UserRole.PETUGAS_PEMBANGUNAN.code, phone = "081220001007"
        )
    )

    // 2. Seed Santri (linked to Wali Santri & Ustaz Pengampu)
    val s1 = edu.insertSantri(
        Santri(
            nis = "RM-2026-001", namaLengkap = "Muhammad Farhan Al-Aziz", jenisKelamin = "L",
            tempatLahir = "Sumedang", tanggalLahir = "2011-03-14",
            alamat = "Jl. Prabu Geusan Ulun No. 42, Sumedang", noHp = "081311220001",
            namaAyah = "H. Suryana", namaIbu = "Hj. Aminah", noHpWali = "081221112233",
            alamatWali = "Sumedang Utara", kelas = "Wustha A", kelompokKajian = "Halaqoh Imam Syafi'i",
            ustazPengampuId = 1, ustazPengampuNama = "Ust. Abdul Halim, Lc.",
            tanggalMasuk = "2024-07-12", status = "Aktif", catatan = "Tekun mengaji kitab Nahwu"
        )
    ).toInt()
    val s2 = edu.insertSantri(
        Santri(
            nis = "RM-2026-002", namaLengkap = "Aisyah Humaira Putri", jenisKelamin = "P",
            tempatLahir = "Bandung", tanggalLahir = "2012-08-21",
            alamat = "Jl. Dipatiukur No. 15, Bandung", noHp = "081311220002",
            namaAyah = "H. Suryana", namaIbu = "Hj. Aminah", noHpWali = "081221112233",
            alamatWali = "Sumedang Utara", kelas = "Ula B", kelompokKajian = "Halaqoh Al-Ghazali",
            ustazPengampuId = 3, ustazPengampuNama = "Ustadzah Hj. Mariyam",
            tanggalMasuk = "2025-07-10", status = "Aktif", catatan = "Aktif di kegiatan pidato"
        )
    ).toInt()
    val s3 = edu.insertSantri(
        Santri(
            nis = "RM-2026-003", namaLengkap = "Ahmad Firdaus Ma'ruf", jenisKelamin = "L",
            tempatLahir = "Garut", tanggalLahir = "2010-11-05",
            alamat = "Tarogong Kidul, Garut", noHp = "081311220003",
            namaAyah = "H. Dedi Kurnia", namaIbu = "Lilis Suryani", noHpWali = "081221112244",
            alamatWali = "Garut Kota", kelas = "Ulya A", kelompokKajian = "Halaqoh Imam Nawawi",
            ustazPengampuId = 2, ustazPengampuNama = "Ust. M. Taufiqurrahman",
            tanggalMasuk = "2023-07-15", status = "Aktif", catatan = "Ketua organisasi santri"
        )
    ).toInt()
    val s4 = edu.insertSantri(
        Santri(
            nis = "RM-2026-004", namaLengkap = "Fatimah Az-Zahra", jenisKelamin = "P",
            tempatLahir = "Tasikmalaya", tanggalLahir = "2011-01-19",
            alamat = "Cihideung, Tasikmalaya", noHp = "081311220004",
            namaAyah = "Drs. Ujang Rohman", namaIbu = "Neng Sari", noHpWali = "081221112255",
            alamatWali = "Tasikmalaya", kelas = "Wustha B", kelompokKajian = "Halaqoh Al-Ghazali",
            ustazPengampuId = 3, ustazPengampuNama = "Ustadzah Hj. Mariyam",
            tanggalMasuk = "2024-07-12", status = "Aktif"
        )
    ).toInt()
    val s5 = edu.insertSantri(
        Santri(
            nis = "RM-2026-005", namaLengkap = "Zidane Al-Farisi", jenisKelamin = "L",
            tempatLahir = "Cirebon", tanggalLahir = "2012-05-02",
            alamat = "Kesambi, Cirebon", noHp = "081311220005",
            namaAyah = "Budi Santoso", namaIbu = "Yanti", noHpWali = "081221112266",
            alamatWali = "Cirebon", kelas = "Ula A", kelompokKajian = "Halaqoh Imam Syafi'i",
            ustazPengampuId = 1, ustazPengampuNama = "Ust. Abdul Halim, Lc.",
            tanggalMasuk = "2025-07-10", status = "Aktif"
        )
    ).toInt()
    val s6 = edu.insertSantri(
        Santri(
            nis = "RM-2025-018", namaLengkap = "Ridwan Kamiluddin", jenisKelamin = "L",
            tempatLahir = "Bogor", tanggalLahir = "2009-09-12",
            alamat = "Cibinong, Bogor", noHp = "081311220006",
            namaAyah = "H. Mamat", namaIbu = "Iis Rohimah", noHpWali = "081221112277",
            alamatWali = "Bogor", kelas = "Ulya B", kelompokKajian = "Halaqoh Imam Nawawi",
            ustazPengampuId = 2, ustazPengampuNama = "Ust. M. Taufiqurrahman",
            tanggalMasuk = "2022-07-14", status = "Tidak Aktif", catatan = "Cuti sementara"
        )
    ).toInt()

    // Wali Santri account linked to TWO children (s1 and s2)
    sys.insertUser(
        UserAccount(
            fullName = "H. Suryana (Wali)", username = "wali",
            email = "wali@riyadlulmuttaqien.id", passwordHash = defaultPass,
            roleCode = UserRole.WALI_SANTRI.code, phone = "081221112233",
            linkedSantriIds = "$s1,$s2"
        )
    )

    // 3. Seed Ustaz
    edu.insertUstaz(
        Ustaz(
            kodeUstaz = "UST-01", namaLengkap = "Ust. Abdul Halim, Lc.", jenisKelamin = "L",
            noHp = "081220001004", alamat = "Komplek Pesantren Riyadlul Muttaqien",
            keahlian = "Fiqih & Ushul Fiqih", kelompokKajian = "Halaqoh Imam Syafi'i",
            catatan = "Pengampu Fathul Qorib dan Alfiyah"
        )
    )
    edu.insertUstaz(
        Ustaz(
            kodeUstaz = "UST-02", namaLengkap = "Ust. M. Taufiqurrahman", jenisKelamin = "L",
            noHp = "081220001012", alamat = "Sumedang Selatan",
            keahlian = "Nahwu, Sharaf & Balaghah", kelompokKajian = "Halaqoh Imam Nawawi",
            catatan = "Koordinator Bahthul Masail"
        )
    )
    edu.insertUstaz(
        Ustaz(
            kodeUstaz = "Ustadzah Hj. Mariyam", namaLengkap = "Ustadzah Hj. Mariyam", jenisKelamin = "P",
            noHp = "081220001019", alamat = "Komplek Asrama Putri",
            keahlian = "Akhlak, Tasawuf & Hadis", kelompokKajian = "Halaqoh Al-Ghazali",
            catatan = "Pembimbing santri putri"
        )
    )

    // 4. Seed Absensi
    edu.upsertAbsensi(Absensi(santriId = s1, santriNama = "Muhammad Farhan Al-Aziz", nis = "RM-2026-001", kelas = "Wustha A", kelompokKajian = "Halaqoh Imam Syafi'i", tanggal = today, sesi = "Subuh", status = "Hadir", pencatat = "Ust. Abdul Halim, Lc."))
    edu.upsertAbsensi(Absensi(santriId = s2, santriNama = "Aisyah Humaira Putri", nis = "RM-2026-002", kelas = "Ula B", kelompokKajian = "Halaqoh Al-Ghazali", tanggal = today, sesi = "Subuh", status = "Hadir", pencatat = "Ustadzah Hj. Mariyam"))
    edu.upsertAbsensi(Absensi(santriId = s3, santriNama = "Ahmad Firdaus Ma'ruf", nis = "RM-2026-003", kelas = "Ulya A", kelompokKajian = "Halaqoh Imam Nawawi", tanggal = today, sesi = "Subuh", status = "Hadir", pencatat = "Ust. M. Taufiqurrahman"))
    edu.upsertAbsensi(Absensi(santriId = s4, santriNama = "Fatimah Az-Zahra", nis = "RM-2026-004", kelas = "Wustha B", kelompokKajian = "Halaqoh Al-Ghazali", tanggal = today, sesi = "Subuh", status = "Sakit", keterangan = "Demam ringan di UKP", pencatat = "Ustadzah Hj. Mariyam"))
    edu.upsertAbsensi(Absensi(santriId = s5, santriNama = "Zidane Al-Farisi", nis = "RM-2026-005", kelas = "Ula A", kelompokKajian = "Halaqoh Imam Syafi'i", tanggal = today, sesi = "Subuh", status = "Izin", keterangan = "Menjenguk keluarga", pencatat = "Ust. Abdul Halim, Lc."))
    edu.upsertAbsensi(Absensi(santriId = s6, santriNama = "Ridwan Kamiluddin", nis = "RM-2025-018", kelas = "Ulya B", kelompokKajian = "Halaqoh Imam Nawawi", tanggal = today, sesi = "Subuh", status = "Tanpa Keterangan", pencatat = "Ust. M. Taufiqurrahman"))

    // 5. Seed Perizinan & Pembinaan
    edu.insertPerizinan(
        Perizinan(
            santriId = s1, santriNama = "Muhammad Farhan Al-Aziz", nis = "RM-2026-001",
            tanggalPengajuan = today, tanggalKeluar = today, jamKeluar = "08:00",
            tanggalKembali = today, jamKembali = "16:00", alasan = "Menghadiri walimah paman",
            penanggungJawab = "H. Suryana (Ayah)", petugasPemberi = "Ust. Rahmat Hidayat", status = "Disetujui"
        )
    )
    edu.insertPerizinan(
        Perizinan(
            santriId = s5, santriNama = "Zidane Al-Farisi", nis = "RM-2026-005",
            tanggalPengajuan = today, tanggalKeluar = today, jamKeluar = "09:00",
            tanggalKembali = today, jamKembali = "17:00", alasan = "Kontrol kesehatan gigi",
            penanggungJawab = "Budi Santoso", status = "Menunggu"
        )
    )
    edu.insertPembinaan(
        Pembinaan(
            santriId = s5, santriNama = "Zidane Al-Farisi", jenisPelanggaran = "Terlambat Jamaah",
            tingkat = "Ringan", tanggal = today, kronologi = "Terlambat 10 menit saat jamaah Ashar.",
            tindakan = "Nasihat dan membaca 20 bait Nadzom Aqidatul Awam.", petugas = "Ust. Abdul Halim, Lc.",
            tindakLanjut = "Sudah memahami dan berjanji disiplin.", statusPenyelesaian = "Selesai"
        )
    )

    // 6. Seed Kajian Kitab Kuning
    edu.insertKitab(Kitab(namaKitab = "Fathul Qorib Al-Mujib", pengarang = "Syekh Muhammad bin Qasim Al-Ghazi", bidang = "Fiqih", tingkatan = "Wustha", ustazPengampu = "Ust. Abdul Halim, Lc.", kelompokKajian = "Halaqoh Imam Syafi'i", jadwal = "Senin & Rabu, 06:00", jenisPembelajaran = "Dikaji"))
    edu.insertKitab(Kitab(namaKitab = "Matan Al-Ajurrumiyah", pengarang = "Syekh Muhammad Ash-Shanhaji", bidang = "Nahwu", tingkatan = "Ula", ustazPengampu = "Ust. Abdul Halim, Lc.", kelompokKajian = "Halaqoh Imam Syafi'i", jadwal = "Selasa & Kamis, 16:00", jenisPembelajaran = "Dikaji & Dihafal"))
    edu.insertKitab(Kitab(namaKitab = "Ta'limul Muta'allim", pengarang = "Syekh Az-Zarnuji", bidang = "Akhlak", tingkatan = "Ula", ustazPengampu = "Ustadzah Hj. Mariyam", kelompokKajian = "Halaqoh Al-Ghazali", jadwal = "Jum'at, 06:00", jenisPembelajaran = "Dikaji"))
    edu.insertKitab(Kitab(namaKitab = "Riyadhus Shalihin", pengarang = "Imam Yahya bin Syaraf An-Nawawi", bidang = "Hadis", tingkatan = "Wustha", ustazPengampu = "Ustadzah Hj. Mariyam", kelompokKajian = "Halaqoh Imam Nawawi", jadwal = "Ba'da Maghrib", jenisPembelajaran = "Dikaji"))
    edu.insertKitab(Kitab(namaKitab = "Alfiyah Ibnu Malik", pengarang = "Syekh Jamaluddin bin Malik", bidang = "Nahwu", tingkatan = "Ulya", ustazPengampu = "Ust. M. Taufiqurrahman", kelompokKajian = "Halaqoh Imam Nawawi", jadwal = "Setiap Hari, 05:30", jenisPembelajaran = "Dihafal"))
    edu.insertKitab(Kitab(namaKitab = "Bidayatul Hidayah", pengarang = "Imam Abu Hamid Al-Ghazali", bidang = "Tasawuf", tingkatan = "Wustha", ustazPengampu = "Ustadzah Hj. Mariyam", kelompokKajian = "Halaqoh Al-Ghazali", jadwal = "Sabtu, 20:00", jenisPembelajaran = "Dikaji"))

    edu.insertMateriKajian(
        MateriKajian(
            kitabId = 1, kitabNama = "Fathul Qorib Al-Mujib", bab = "Kitab Thaharah",
            judulMateri = "Macam-macam Air & Najis", halaman = "Hal. 4–7", baitBagian = "Fashlun fi Anwa'il Miyah",
            tanggal = today, ustazNama = "Ust. Abdul Halim, Lc.",
            ringkasan = "Pembahasan tujuh jenis air yang sah digunakan untuk bersuci serta pembagian najis mukhaffafah, mutawassithah, dan mughalladhah.",
            progresPersen = 65
        )
    )
    edu.insertMateriKajian(
        MateriKajian(
            kitabId = 3, kitabNama = "Ta'limul Muta'allim", bab = "Fashl 4",
            judulMateri = "Memuliakan Ilmu dan Guru", halaman = "Hal. 16–20", baitBagian = "Ta'dzimul Ilmi wa Ahlihi",
            tanggal = today, ustazNama = "Ustadzah Hj. Mariyam",
            ringkasan = "Adab seorang santri kepada guru, kitab, dan majelis ilmu sebagai kunci keberkahan ilmu yang bermanfaat.",
            progresPersen = 80
        )
    )

    edu.insertHafalanKitab(
        HafalanKitab(
            santriId = s1, santriNama = "Muhammad Farhan Al-Aziz", nis = "RM-2026-001",
            kitabId = 2, kitabNama = "Matan Al-Ajurrumiyah", babBagian = "Bab Kalam & I'rab",
            targetHafalan = "15 baris matan", hasilHafalan = "Lancar tanpa melihat teks",
            tanggalSetoran = today, ustazPemeriksa = "Ust. Abdul Halim, Lc.", nilai = 92,
            kesalahan = "Sedikit panjang harakat di akhir", koreksi = "Perhatikan waqaf matan",
            catatan = "Sangat baik, lanjut bab Marfu'atul Asma", status = "Lancar",
            kelancaran = 94, ketepatanBacaan = 92, ketepatanMatan = 90, pemahaman = 92, kemampuanMenjelaskan = 92,
            predikat = "Mumtaz"
        )
    )
    edu.insertHafalanKitab(
        HafalanKitab(
            santriId = s2, santriNama = "Aisyah Humaira Putri", nis = "RM-2026-002",
            kitabId = 3, kitabNama = "Ta'limul Muta'allim", babBagian = "Syair Adab kepada Guru",
            targetHafalan = "6 bait syair", hasilHafalan = "Hafal 6 bait dengan irama baik",
            tanggalSetoran = today, ustazPemeriksa = "Ustadzah Hj. Mariyam", nilai = 86,
            catatan = "Pertahankan semangat belajar", status = "Sudah disetorkan",
            kelancaran = 88, ketepatanBacaan = 85, ketepatanMatan = 86, pemahaman = 85, kemampuanMenjelaskan = 86,
            predikat = "Jayyid Jiddan"
        )
    )
    edu.insertHafalanKitab(
        HafalanKitab(
            santriId = s3, santriNama = "Ahmad Firdaus Ma'ruf", nis = "RM-2026-003",
            kitabId = 5, kitabNama = "Alfiyah Ibnu Malik", babBagian = "Bait 1–100 (Muqaddimah & Kalam)",
            targetHafalan = "100 bait", hasilHafalan = "Tersetor 95 bait",
            tanggalSetoran = today, ustazPemeriksa = "Ust. M. Taufiqurrahman", nilai = 89,
            status = "Lancar", kelancaran = 90, ketepatanBacaan = 88, ketepatanMatan = 90, pemahaman = 88, kemampuanMenjelaskan = 89,
            predikat = "Jayyid Jiddan"
        )
    )

    // 7. Seed Separated Operational Finance
    fin.insertTransaction(FinanceTransaction(nomorTransaksi = "OPS-2601-001", fundType = FundType.OPERASIONAL.code, tipe = "MASUK", kategori = "SPP", keterangan = "Pembayaran SPP Santri Periode Berjalan", nominal = 18_500_000, tanggal = today, metodePembayaran = "Transfer", petugas = "Hj. Siti Nurhayati"))
    fin.insertTransaction(FinanceTransaction(nomorTransaksi = "OPS-2601-002", fundType = FundType.OPERASIONAL.code, tipe = "MASUK", kategori = "Usaha Pesantren", keterangan = "Hasil Koperasi & Kantin Santri", nominal = 4_200_000, tanggal = today, metodePembayaran = "Tunai", petugas = "Hj. Siti Nurhayati"))
    fin.insertTransaction(FinanceTransaction(nomorTransaksi = "OPS-2601-003", fundType = FundType.OPERASIONAL.code, tipe = "KELUAR", kategori = "Dapur", keterangan = "Belanja bahan pangan dapur asrama", nominal = 7_800_000, tanggal = today, metodePembayaran = "Transfer", petugas = "Hj. Siti Nurhayati"))
    fin.insertTransaction(FinanceTransaction(nomorTransaksi = "OPS-2601-004", fundType = FundType.OPERASIONAL.code, tipe = "KELUAR", kategori = "Listrik", keterangan = "Tagihan listrik & air pesantren", nominal = 2_650_000, tanggal = today, metodePembayaran = "Transfer", petugas = "Hj. Siti Nurhayati"))
    fin.insertTransaction(FinanceTransaction(nomorTransaksi = "OPS-2601-005", fundType = FundType.OPERASIONAL.code, tipe = "KELUAR", kategori = "Honorarium", keterangan = "Bisyarah Ustaz & Pengurus", nominal = 6_400_000, tanggal = today, metodePembayaran = "Transfer", petugas = "Hj. Siti Nurhayati"))

    fin.insertJournalEntry(JournalEntry(nomorJurnal = "JRN-2601-001", tanggal = today, keterangan = "Penerimaan SPP Santri", akunDebit = "101 - Kas Operasional", akunKredit = "401 - Pendapatan SPP", nominal = 18_500_000, fundType = FundType.OPERASIONAL.code, refTransaksi = "OPS-2601-001"))
    fin.insertJournalEntry(JournalEntry(nomorJurnal = "JRN-2601-002", tanggal = today, keterangan = "Belanja Dapur Asrama", akunDebit = "501 - Beban Dapur & Konsumsi", akunKredit = "101 - Kas Operasional", nominal = 7_800_000, fundType = FundType.OPERASIONAL.code, refTransaksi = "OPS-2601-003"))
    fin.insertJournalEntry(JournalEntry(nomorJurnal = "JRN-2601-003", tanggal = today, keterangan = "Pembayaran Listrik & Air", akunDebit = "502 - Beban Utilitas", akunKredit = "101 - Kas Operasional", nominal = 2_650_000, fundType = FundType.OPERASIONAL.code, refTransaksi = "OPS-2601-004"))

    // 8. Seed Itemized Monthly Student Bills (Bulanan + Uang Makan + Uang Jajan)
    val period = Formatters.currentMonthPeriod()
    fin.insertBill(
        StudentBill(
            santriId = s1, santriNama = "Muhammad Farhan Al-Aziz", nis = "RM-2026-001",
            judulTagihan = "Tagihan Bulanan $period", jenis = "Bulanan", bulanPeriode = period,
            nominal = 850_000, komponenBulanan = 250_000, komponenUangMakan = 400_000, komponenUangJajan = 200_000,
            terbayar = 850_000, status = "Lunas", statusVerifikasi = "DITERIMA",
            verifikasiOleh = "Ust. Rahmat Hidayat", jatuhTempo = today
        )
    )
    fin.insertBill(
        StudentBill(
            santriId = s2, santriNama = "Aisyah Humaira Putri", nis = "RM-2026-002",
            judulTagihan = "Tagihan Bulanan $period", jenis = "Bulanan", bulanPeriode = period,
            nominal = 850_000, komponenBulanan = 250_000, komponenUangMakan = 400_000, komponenUangJajan = 200_000,
            terbayar = 300_000, status = "Sebagian", statusVerifikasi = "BELUM_BAYAR", jatuhTempo = today
        )
    )
    fin.insertBill(
        StudentBill(
            santriId = s3, santriNama = "Ahmad Firdaus Ma'ruf", nis = "RM-2026-003",
            judulTagihan = "Tagihan Bulanan $period", jenis = "Bulanan", bulanPeriode = period,
            nominal = 850_000, komponenBulanan = 250_000, komponenUangMakan = 400_000, komponenUangJajan = 200_000,
            terbayar = 0, status = "Belum Lunas", statusVerifikasi = "BELUM_BAYAR", jatuhTempo = today
        )
    )
    fin.insertBill(
        StudentBill(
            santriId = s4, santriNama = "Fatimah Az-Zahra", nis = "RM-2026-004",
            judulTagihan = "Iuran Kitab Semester", jenis = "Pendidikan", bulanPeriode = period,
            nominal = 250_000, komponenBulanan = 250_000, komponenUangMakan = 0, komponenUangJajan = 0,
            terbayar = 250_000, status = "Lunas", statusVerifikasi = "DITERIMA", jatuhTempo = today
        )
    )

    // 9. Seed Isolated Zakat Fund
    fin.insertZakatReceipt(ZakatReceipt(nomorTransaksi = "ZKT-2601-001", namaMuzaki = "H. Ridwan Setiawan", noHp = "081290001122", alamat = "Sumedang", kategoriUtama = "Zakat Maal", jenisZakat = "Zakat Penghasilan/Profesi", nominal = 4_500_000, tahunPeriode = "2026", tanggal = today, metode = "Transfer", petugas = "Ust. Deden Mulyana"))
    fin.insertZakatReceipt(ZakatReceipt(nomorTransaksi = "ZKT-2601-002", namaMuzaki = "Keluarga Hj. Mariah", noHp = "081290001133", alamat = "Bandung", kategoriUtama = "Zakat Maal", jenisZakat = "Zakat Emas", nominal = 6_250_000, tahunPeriode = "2026", tanggal = today, metode = "Transfer", petugas = "Ust. Deden Mulyana"))
    fin.insertZakatReceipt(ZakatReceipt(nomorTransaksi = "ZKT-2601-003", namaMuzaki = "Bapak Hendra Kusuma", noHp = "081290001144", alamat = "Garut", kategoriUtama = "Fidyah", jenisZakat = "Fidyah", nominal = 900_000, tahunPeriode = "2026", tanggal = today, metode = "Tunai", petugas = "Ust. Deden Mulyana"))
    fin.insertMustahik(Mustahik(nama = "Ibu Euis Hasanah", alamat = "Dusun Cimalaka, Sumedang", noHp = "085200011122", asnaf = "Fakir", kondisi = "Lansia tanpa penghasilan tetap", tanggalPendataan = today, petugas = "Ust. Deden Mulyana"))
    fin.insertMustahik(Mustahik(nama = "Pak Udin Saepudin", alamat = "Kec. Tanjungsari", noHp = "085200011133", asnaf = "Miskin", kondisi = "Buruh harian dengan 3 tanggungan", tanggalPendataan = today, petugas = "Ust. Deden Mulyana"))
    fin.insertMustahik(Mustahik(nama = "Santri Yatim Asrama B", alamat = "Komplek Pesantren", asnaf = "Fisabilillah", kondisi = "Penuntut ilmu kurang mampu", tanggalPendataan = today, petugas = "Ust. Deden Mulyana"))
    fin.insertZakatDistribution(ZakatDistribution(nomorPenyaluran = "SZK-2601-001", tanggal = today, penerimaNama = "Ibu Euis Hasanah", asnaf = "Fakir", jenisZakat = "Zakat Maal", nominal = 1_500_000, tujuan = "Bantuan kebutuhan pokok bulanan", petugas = "Ust. Deden Mulyana"))
    fin.insertZakatDistribution(ZakatDistribution(nomorPenyaluran = "SZK-2601-002", tanggal = today, penerimaNama = "Santri Yatim Asrama B", asnaf = "Fisabilillah", jenisZakat = "Zakat Maal", nominal = 2_000_000, tujuan = "Beasiswa pendidikan kitab kuning", petugas = "Ust. Deden Mulyana"))

    // 10. Seed Isolated Shodaqoh Fund
    fin.insertShodaqohReceipt(ShodaqohReceipt(nomorTransaksi = "SDQ-2601-001", namaDonatur = "Hamba Allah", isAnonim = true, kategori = "Shodaqoh Jumat", nominal = 2_150_000, tanggal = today, metode = "Tunai", petugas = "Hj. Siti Nurhayati", peruntukan = "Konsumsi santri & kegiatan Jumat"))
    fin.insertShodaqohReceipt(ShodaqohReceipt(nomorTransaksi = "SDQ-2601-002", namaDonatur = "PT Berkah Nusantara", isAnonim = false, noHp = "081122334455", kategori = "Shodaqoh Pendidikan Santri", nominal = 5_000_000, tanggal = today, metode = "Transfer", petugas = "Hj. Siti Nurhayati", peruntukan = "Pengadaan kitab kuning"))

    // 11. Seed Dana Pembangunan (Strictly Restricted Per Project)
    fin.insertDevelopmentProject(
        DevelopmentProject(
            namaProgram = "Masjid Jami' Riyadlul Muttaqien", kategori = "Masjid/Mushola",
            deskripsi = "Pembangunan perluasan lantai 2 masjid utama untuk menampung 600 jamaah santri dan warga sekitar.",
            targetAnggaran = 450_000_000, tanggalMulai = "2026-01-10", targetSelesai = "2027-06-30",
            status = "Berjalan", progresFisikPersen = 42
        )
    )
    fin.insertDevelopmentProject(
        DevelopmentProject(
            namaProgram = "Asrama Santri Putri Lantai 2", kategori = "Asrama Santri",
            deskripsi = "Penambahan 6 kamar asrama putri lengkap dengan ventilasi sehat dan lemari santri.",
            targetAnggaran = 280_000_000, tanggalMulai = "2026-03-01", targetSelesai = "2027-02-28",
            status = "Berjalan", progresFisikPersen = 28
        )
    )
    fin.insertDevelopmentDonation(DevelopmentDonation(nomorTransaksi = "PMB-2601-001", projectId = 1, projectNama = "Masjid Jami' Riyadlul Muttaqien", namaDonatur = "Alumni Angkatan 2018", jenisDonatur = "Alumni", noHp = "081233445566", tanggal = today, nominal = 75_000_000, metode = "Transfer", petugas = "Ir. H. Agus Salim", peruntukan = "Pengecoran dak lantai 2"))
    fin.insertDevelopmentDonation(DevelopmentDonation(nomorTransaksi = "PMB-2601-002", projectId = 1, projectNama = "Masjid Jami' Riyadlul Muttaqien", namaDonatur = "Hamba Allah (Jakarta)", jenisDonatur = "Anonim", tanggal = today, nominal = 120_000_000, metode = "Transfer", petugas = "Ir. H. Agus Salim", peruntukan = "Struktur kubah dan menara"))
    fin.insertDevelopmentDonation(DevelopmentDonation(nomorTransaksi = "PMB-2601-003", projectId = 2, projectNama = "Asrama Santri Putri Lantai 2", namaDonatur = "Keluarga Besar H. Ahmad", jenisDonatur = "Keluarga", noHp = "081277889900", tanggal = today, nominal = 85_000_000, metode = "Transfer", petugas = "Ir. H. Agus Salim", peruntukan = "Material bata ringan dan baja ringan"))
    fin.insertDevelopmentExpense(DevelopmentExpense(nomorTransaksi = "KMB-2601-001", projectId = 1, projectNama = "Masjid Jami' Riyadlul Muttaqien", kategori = "Material bangunan", uraian = "Semen 250 sak & besi ulir 13mm", vendor = "TB Maju Jaya Sumedang", nominal = 46_500_000, tanggal = today, metode = "Transfer", petugas = "Ir. H. Agus Salim", disetujuiPimpinan = true))
    fin.insertDevelopmentExpense(DevelopmentExpense(nomorTransaksi = "KMB-2601-002", projectId = 2, projectNama = "Asrama Santri Putri Lantai 2", kategori = "Upah pekerja", uraian = "Upah tukang tahap pondasi & kolom", vendor = "Tim Tukang Pak Asep", nominal = 21_000_000, tanggal = today, metode = "Tunai", petugas = "Ir. H. Agus Salim", disetujuiPimpinan = false))

    // 12. Seed Authentic Verified Daily Quotes
    sys.insertQuote(
        DailyQuote(
            judul = "Kemuliaan Menuntut Ilmu",
            kutipan = "Barangsiapa menempuh suatu jalan untuk mencari ilmu, maka Allah akan memudahkan baginya jalan menuju surga.",
            sumber = "HR. Muslim",
            referensi = "Shahih Muslim No. 2699",
            penjelasan = "Menuntut ilmu agama dengan niat ikhlas adalah ibadah agung yang mengangkat derajat santri di dunia dan akhirat.",
            tanggal = today
        )
    )
    sys.insertQuote(
        DailyQuote(
            judul = "Ilmu Sebelum Amal dan Adab",
            kutipan = "Pelajarilah adab sebelum engkau mempelajari ilmu.",
            sumber = "Imam Malik bin Anas rahimahullah",
            referensi = "Hilyatul Auliya' — Riwayat Ulama Salaf",
            penjelasan = "Dalam tradisi pesantren, keberkahan ilmu kitab kuning lahir dari ketawadhu'an dan adab kepada guru serta orang tua.",
            tanggal = "2026-12-20"
        )
    )
    sys.insertQuote(
        DailyQuote(
            judul = "Keutamaan Sedekah",
            kutipan = "Sedekah itu tidak akan mengurangi harta sedikit pun.",
            sumber = "HR. Muslim",
            referensi = "Shahih Muslim No. 2588",
            penjelasan = "Harta yang disalurkan untuk zakat, shodaqoh, dan pembangunan pesantren justru mendatangkan keberkahan dan penjagaan Allah SWT.",
            tanggal = "2026-12-19"
        )
    )

    // 13. Seed Islamic Articles (300+ word educational mini articles)
    sys.insertArticle(
        IslamicArticle(
            judul = "Menumbuhkan Adab Santri kepada Guru dalam Tradisi Kitab Kuning",
            kategori = "Pendidikan Karakter Santri",
            penulis = "Ust. Abdul Halim, Lc.",
            referensi = "Ta'limul Muta'allim — Syekh Az-Zarnuji",
            tanggalPublikasi = today,
            estimasiMenit = 4,
            isWeekly = true,
            isi = """
Di lingkungan Pondok Pesantren Riyadlul Muttaqien, pendidikan tidak berhenti pada kecerdasan menghafal matan kitab kuning atau memahami struktur nahwu dan sharaf. Inti dari perjalanan seorang santri adalah bagaimana ilmu tersebut menjelma menjadi akhlak mulia, kerendahan hati, dan manfaat nyata bagi masyarakat.

Syekh Az-Zarnuji dalam kitab Ta'limul Muta'allim mengingatkan bahwa seorang penuntut ilmu tidak akan memperoleh ilmu dan manfaatnya melainkan dengan memuliakan ilmu, ahlinya (para guru), dan kitab yang dipelajarinya. Bentuk penghormatan kepada guru bukanlah sikap berlebihan, melainkan wujud kesadaran bahwa guru adalah perantara datangnya cahaya ilmu dari para ulama hingga Rasulullah shallallahu 'alaihi wa sallam.

Bagi orang tua dan wali santri, sinergi di rumah sangatlah penting. Saat ananda pulang berlibur, biasakan menanyakan kabar akhlak dan ibadahnya sebelum menanyakan nilai. Doa tulus dari kedua orang tua setiap selesai sholat fardhu menjadi penopang batin yang tak ternilai bagi kekuatan hafalan dan ketenangan hati santri di asrama.

Semoga Allah Ta'ala menjadikan putra-putri kita generasi Ahlussunnah wal Jamaah yang alim, shalih, beradab luhur, serta menjadi penyejuk mata bagi keluarga dan umat. Aamiin ya Rabbal 'Alamin.
            """.trimIndent()
        )
    )
    sys.insertArticle(
        IslamicArticle(
            judul = "Peran Orang Tua dalam Menjaga Keberkahan Nafkah dan Doa untuk Anak",
            kategori = "Adab Orang Tua kepada Anak",
            penulis = "Ustadzah Hj. Mariyam",
            referensi = "Ihya' Ulumuddin — Imam Al-Ghazali",
            tanggalPublikasi = today,
            estimasiMenit = 3,
            isWeekly = false,
            isi = """
Setiap wali santri tentu menginginkan anaknya tumbuh menjadi pribadi yang beriman kokoh, cerdas, dan berbakti. Dalam pendidikan Islam, keberhasilan anak di pondok pesantren tidak hanya ditentukan oleh kurikulum dan asrama, tetapi juga oleh tiga kunci utama dari rumah: kehalalan nafkah, keteladanan akhlak, dan doa yang tidak pernah putus.

Imam Al-Ghazali dalam kitab Ihya' Ulumuddin menjelaskan bahwa hati seorang anak laksana permata yang bersih dan murni. Apa yang pertama kali ditanamkan berupa kejujuran, kelembutan tutur kata, dan kebiasaan sholat tepat waktu akan membekas kuat sepanjang hidupnya.

Ketika orang tua menyisihkan harta untuk biaya pendidikan, infak, dan sedekah dengan hati yang lapang serta sumber yang halal, maka keberkahan itu akan mengalir pada kemudahan anak memahami pelajaran kitab kuning dan menjaga pergaulan yang baik. Mari terus saling mendoakan agar setiap ikhtiar pendidikan di Riyadlul Muttaqien diridhai Allah SWT.
            """.trimIndent()
        )
    )

    // 14. Seed Islamic Media (Ceramah Audio & Video)
    sys.insertMedia(
        IslamicMedia(
            judul = "Keikhlasan dalam Menuntut Ilmu dan Mendidik Anak",
            penceramah = "KH. M. Zainuddin", tema = "Nasihat Wali Santri",
            jenis = "AUDIO", kategori = "Nasihat Ulama", durasi = "18:45",
            mediaUrl = "https://riyadlulmuttaqien.id/media/keikhlasan-ilmu.mp3",
            deskripsi = "Tausiyah bulanan pengasuh Pondok Pesantren Riyadlul Muttaqien mengenai pentingnya meluruskan niat.",
            tanggalPublikasi = today
        )
    )
    sys.insertMedia(
        IslamicMedia(
            judul = "Hikmah Fiqih Thaharah dari Kitab Fathul Qorib",
            penceramah = "Ust. Abdul Halim, Lc.", tema = "Kajian Kitab Kuning",
            jenis = "VIDEO", kategori = "Fiqih", durasi = "24:10",
            mediaUrl = "https://riyadlulmuttaqien.id/media/fiqih-thaharah.mp4",
            deskripsi = "Rekaman kajian kitab kuning interaktif bersama santri kelas Wustha.",
            tanggalPublikasi = today
        )
    )

    // 15. Seed Kegiatan & Pengumuman
    sys.insertKegiatan(Kegiatan(namaKegiatan = "Pengajian Rutin Wali Santri & Istighotsah", tanggal = today, waktu = "08:30 - 11:00 WIB", lokasi = "Masjid Jami' Riyadlul Muttaqien", penanggungJawab = "Ust. Rahmat Hidayat", deskripsi = "Silaturahmi wali santri, laporan perkembangan kitab kuning, dan doa bersama.", peserta = "Seluruh Wali Santri & Asatidz", status = "Terjadwal"))
    sys.insertKegiatan(Kegiatan(namaKegiatan = "Bahthul Masail Santri Ulya", tanggal = "2026-12-26", waktu = "20:00 - 22:00 WIB", lokasi = "Aula Pesantren", penanggungJawab = "Ust. M. Taufiqurrahman", deskripsi = "Musyawarah fiqih kontemporer berdasarkan referensi kitab mu'tabarah.", peserta = "Santri Wustha & Ulya", status = "Terjadwal"))
    sys.insertPengumuman(Pengumuman(judul = "Jadwal Penjengukan Santri Bulan Ini", isi = "Assalamu'alaikum Wr. Wb. Penjengukan santri dibuka setiap Ahad pekan ke-2 dan ke-4 pukul 08.00–16.00 WIB dengan tetap menjaga adab dan kebersihan lingkungan pesantren.", tanggal = today, pembuat = "Admin Pesantren", targetPenerima = "Wali Santri"))
    sys.insertPengumuman(Pengumuman(judul = "Laporan Transparansi Tahap 2 Masjid Jami'", isi = "Alhamdulillah dana pembangunan Masjid Jami' telah mencapai progres fisik 42%. Rincian lengkap dapat dilihat pada menu Dana Pembangunan.", tanggal = today, pembuat = "Pimpinan Pesantren", targetPenerima = "Semua Pengguna"))

    // 16. Initial Audit Log
    sys.insertAuditLog(AuditLog(timestamp = Formatters.nowTimestampLabel(), userName = "Sistem MY RIMUT", userRole = "SISTEM", modul = "Inisialisasi", aksi = "SEED", detail = "Data awal contoh Pondok Pesantren Riyadlul Muttaqien dimuat ke database lokal."))

    ensureV2SupplementSeed(db)
}

private suspend fun ensureV2SupplementSeed(db: MyRimutDatabase) = seedMutex.withLock {
    val edu = db.educationDao()
    val fin = db.financeDao()
    val sys = db.dakwahSystemDao()
    val defaultPass = Formatters.hashPassword("myrimut123")
    val today = Formatters.todayIso()

    // Ensure Alumni demo user exists
    var alumniUser = sys.findUserByIdentifier("alumni")
    if (alumniUser == null) {
        val newId = sys.insertUser(
            UserAccount(
                fullName = "Ust. Irfan Hakim (Alumni)", username = "alumni",
                email = "alumni@riyadlulmuttaqien.id", passwordHash = defaultPass,
                roleCode = UserRole.ALUMNI.code, phone = "081355667788"
            )
        ).toInt()
        alumniUser = sys.findUserById(newId)
    }

    // Ensure Admin role label/permissions align (merge legacy BENDAHARA note safely)
    val existingAlumniCount = edu.countAlumni()
    if (existingAlumniCount == 0) {
        edu.insertAlumni(
            Alumni(
                userId = alumniUser?.id ?: 0,
                nis = "RM-2016-014", namaLengkap = "Ust. Irfan Hakim", jenisKelamin = "L",
                tahunMasuk = "2016", tahunLulus = "2022", angkatan = "Angkatan 2022",
                kelasTerakhir = "Ulya A", pekerjaan = "Dosen & Da'i", instansi = "UIN Sunan Gunung Djati Bandung",
                kotaDomisili = "Kota Bandung", noHp = "081355667788", email = "irfan.hakim@gmail.com",
                pesanTestimoni = "Ilmu kitab kuning di Riyadlul Muttaqien menjadi bekal terbaik dalam pengabdian di kampus dan masyarakat."
            )
        )
        edu.insertAlumni(
            Alumni(
                nis = "RM-2015-008", namaLengkap = "Hj. Naila Rahmawati", jenisKelamin = "P",
                tahunMasuk = "2015", tahunLulus = "2021", angkatan = "Angkatan 2021",
                kelasTerakhir = "Ulya B", pekerjaan = "Dokter Umum", instansi = "RSUD Sumedang",
                kotaDomisili = "Kab. Sumedang", noHp = "081244556677", email = "naila.rahma@gmail.com",
                pesanTestimoni = "Adab kepada guru yang diajarkan para kyai selalu menenangkan setiap langkah pengabdian."
            )
        )
        edu.insertAlumni(
            Alumni(
                nis = "RM-2014-021", namaLengkap = "H. Muhammad Rizki", jenisKelamin = "L",
                tahunMasuk = "2014", tahunLulus = "2020", angkatan = "Angkatan 2020",
                kelasTerakhir = "Ulya A", pekerjaan = "Pengusaha Kuliner", instansi = "CV Berkah Amanah",
                kotaDomisili = "Kota Tasikmalaya", noHp = "085233445566", email = "rizki.amanah@gmail.com",
                pesanTestimoni = "Semoga seluruh alumni terus menjaga silaturahmi dan mendukung pembangunan pesantren."
            )
        )
    }

    if (fin.countKirimanUang() == 0) {
        val wali = sys.findUserByIdentifier("wali")
        if (wali != null) {
            val linkedFirst = wali.linkedSantriIds.split(",").mapNotNull { it.trim().toIntOrNull() }
            if (linkedFirst.isNotEmpty()) {
                fin.insertKirimanUang(
                    KirimanUang(
                        nomorKiriman = "KRM-2601-001", santriId = linkedFirst[0],
                        santriNama = "Muhammad Farhan Al-Aziz", nis = "RM-2026-001",
                        waliUserId = wali.id, waliNama = wali.fullName,
                        keperluan = "Kirim Uang Anak",
                        jenisKiriman = "Uang Jajan Anak", nominal = 200_000, tanggal = today,
                        metode = "Transfer BSI", catatan = "Uang jajan pekan ke-3, jaga kesehatan ya nak.",
                        status = "Diterima", verifikasiOleh = "Ust. Rahmat Hidayat",
                        catatanAdmin = "Sudah diterima dan diserahkan ke santri."
                    )
                )
            }
            if (linkedFirst.size >= 2) {
                fin.insertKirimanUang(
                    KirimanUang(
                        nomorKiriman = "KRM-2601-002", santriId = linkedFirst[1],
                        santriNama = "Aisyah Humaira Putri", nis = "RM-2026-002",
                        waliUserId = wali.id, waliNama = wali.fullName,
                        keperluan = "Kirim Uang Anak",
                        jenisKiriman = "SPP Bulanan (Makan + Bulanan)", nominal = 700_000,
                        nominalBulanan = 350_000, nominalUangMakan = 350_000,
                        tanggal = today,
                        metode = "Transfer BRI", catatan = "SPP bulan ini (Uang Bulanan + Uang Makan).",
                        status = "Menunggu"
                    )
                )
            }
        }
        if (alumniUser != null) {
            fin.insertKirimanUang(
                KirimanUang(
                    nomorKiriman = "KRM-2601-003", santriId = 0,
                    santriNama = "Pondok Pesantren Riyadlul Muttaqien", nis = "ALUMNI",
                    waliUserId = alumniUser.id, waliNama = alumniUser.fullName,
                    keperluan = "Shodaqoh",
                    jenisKiriman = "Shodaqoh Pembangunan", nominal = 500_000,
                    tanggal = today, metode = "Transfer BSI",
                    catatan = "Titipan shodaqoh dari Alumni Angkatan 2022.",
                    status = "Diterima", verifikasiOleh = "Ust. Rahmat Hidayat",
                    catatanAdmin = "Tercatat ke Dana Shodaqoh."
                )
            )
        }
    }

    if (edu.countPenilaianSantri() == 0) {
        val active = edu.getActiveSantriList()
        val s1 = active.firstOrNull { it.nis == "RM-2026-001" }
        val s2 = active.firstOrNull { it.nis == "RM-2026-002" }
        if (s1 != null) {
            edu.insertPenilaianSantri(
                PenilaianSantri(
                    santriId = s1.id, santriNama = s1.namaLengkap, nis = s1.nis,
                    kelas = s1.kelas, kelompokKajian = s1.kelompokKajian,
                    ustazId = s1.ustazPengampuId, ustazNama = s1.ustazPengampuNama.ifBlank { "Ust. Abdul Halim, Lc." },
                    periode = "Desember 2026", tanggal = today,
                    nilaiAdab = 92, nilaiIbadah = 88, nilaiAkademik = 86,
                    nilaiHafalan = 90, nilaiKebersihan = 84, rataRata = 88,
                    predikat = "Jayyid Jiddan",
                    kitabDikaji = "Fathul Qorib Al-Mujib",
                    kitabDihafal = "Matan Al-Ajurrumiyah",
                    capaianHafalanKitab = "Bab Kalam & I'rab — 15 baris matan (Lancar)",
                    catatanUstaz = "Sangat santun kepada guru dan rajin murojaah ba'da Subuh. Pertahankan semangat belajar kitab Nahwu.",
                    tindakLanjut = "Targetkan setoran bab Marfu'atul Asma pekan depan."
                )
            )
        }
        if (s2 != null) {
            edu.insertPenilaianSantri(
                PenilaianSantri(
                    santriId = s2.id, santriNama = s2.namaLengkap, nis = s2.nis,
                    kelas = s2.kelas, kelompokKajian = s2.kelompokKajian,
                    ustazId = s2.ustazPengampuId, ustazNama = s2.ustazPengampuNama.ifBlank { "Ustadzah Hj. Mariyam" },
                    periode = "Desember 2026", tanggal = today,
                    nilaiAdab = 95, nilaiIbadah = 92, nilaiAkademik = 88,
                    nilaiHafalan = 91, nilaiKebersihan = 90, rataRata = 91,
                    predikat = "Mumtaz",
                    kitabDikaji = "Ta'limul Muta'allim",
                    kitabDihafal = "Bidayatul Hidayah",
                    capaianHafalanKitab = "Adab Tholibul Ilmi & Doa Harian (Sangat Baik)",
                    catatanUstaz = "Aktif di kegiatan pidato & sholat berjamaah selalu di shaf awal. Akhlak terpuji menjadi teladan teman.",
                    tindakLanjut = "Lanjutkan bimbingan hafalan matan & persiapan ujian lisan."
                )
            )
        }
    }

    if (fin.countRekening() == 0) {
        fin.insertRekening(
            RekeningPesantren(
                namaBank = "BSI",
                nomorRekening = "7123456789",
                atasNama = "Yayasan Riyadlul Muttaqien",
                peruntukan = "Kirim Uang Anak",
                saldoTercatat = 5_250_000,
                catatan = "Rekening resmi SPP Bulanan, Uang Makan & Uang Jajan santri."
            )
        )
        fin.insertRekening(
            RekeningPesantren(
                namaBank = "BRI",
                nomorRekening = "012301004567501",
                atasNama = "UPZ Riyadlul Muttaqien",
                peruntukan = "Zakat",
                saldoTercatat = 3_400_000,
                catatan = "Rekening khusus penerimaan Zakat Maal, Fitrah & Fidyah."
            )
        )
        fin.insertRekening(
            RekeningPesantren(
                namaBank = "Mandiri",
                nomorRekening = "1310018899002",
                atasNama = "Panitia Shodaqoh & Pembangunan RM",
                peruntukan = "Shodaqoh",
                saldoTercatat = 4_850_000,
                catatan = "Rekening khusus Shodaqoh, Wakaf & Pembangunan pesantren."
            )
        )
    }
}

