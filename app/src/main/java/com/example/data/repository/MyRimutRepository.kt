package com.example.data.repository

import com.example.data.cloud.AccountStatus
import com.example.data.cloud.CloudAlumniProfile
import com.example.data.cloud.CloudUserProfile
import com.example.data.cloud.CloudUstazProfile
import com.example.data.cloud.SantriLookup
import com.example.data.cloud.normalizePhone
import com.example.data.local.MyRimutDatabase
import com.example.data.model.*
import com.example.util.Formatters
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first

class MyRimutRepository(private val db: MyRimutDatabase) {
    private val edu = db.educationDao()
    private val fin = db.financeDao()
    private val sys = db.dakwahSystemDao()

    // Reactive Flows
    val users: Flow<List<UserAccount>> = sys.getAllUsers()
    val santri: Flow<List<Santri>> = edu.getAllSantri()
    val ustaz: Flow<List<Ustaz>> = edu.getAllUstaz()
    val absensi: Flow<List<Absensi>> = edu.getAllAbsensi()
    val perizinan: Flow<List<Perizinan>> = edu.getAllPerizinan()
    val pembinaan: Flow<List<Pembinaan>> = edu.getAllPembinaan()
    val kitab: Flow<List<Kitab>> = edu.getAllKitab()
    val materiKajian: Flow<List<MateriKajian>> = edu.getAllMateriKajian()
    val hafalanKitab: Flow<List<HafalanKitab>> = edu.getAllHafalanKitab()
    val transactions: Flow<List<FinanceTransaction>> = fin.getAllTransactions()
    val bills: Flow<List<StudentBill>> = fin.getAllBills()
    val journals: Flow<List<JournalEntry>> = fin.getAllJournalEntries()
    val zakatReceipts: Flow<List<ZakatReceipt>> = fin.getAllZakatReceipts()
    val mustahik: Flow<List<Mustahik>> = fin.getAllMustahik()
    val zakatDistributions: Flow<List<ZakatDistribution>> = fin.getAllZakatDistributions()
    val shodaqohReceipts: Flow<List<ShodaqohReceipt>> = fin.getAllShodaqohReceipts()
    val devProjects: Flow<List<DevelopmentProject>> = fin.getAllDevelopmentProjects()
    val devDonations: Flow<List<DevelopmentDonation>> = fin.getAllDevelopmentDonations()
    val devExpenses: Flow<List<DevelopmentExpense>> = fin.getAllDevelopmentExpenses()
    val quotes: Flow<List<DailyQuote>> = sys.getAllQuotes()
    val articles: Flow<List<IslamicArticle>> = sys.getAllArticles()
    val media: Flow<List<IslamicMedia>> = sys.getAllMedia()
    val kegiatan: Flow<List<Kegiatan>> = sys.getAllKegiatan()
    val pengumuman: Flow<List<Pengumuman>> = sys.getAllPengumuman()
    val auditLogs: Flow<List<AuditLog>> = sys.getRecentAuditLogs()
    val kirimanUang: Flow<List<KirimanUang>> = fin.getAllKirimanUang()
    val rekeningPesantren: Flow<List<RekeningPesantren>> = fin.getAllRekening()
    val mutasiRekening: Flow<List<MutasiRekening>> = fin.getAllMutasi()
    val alumni: Flow<List<Alumni>> = edu.getAllAlumni()
    val penilaianSantri: Flow<List<PenilaianSantri>> = edu.getAllPenilaianSantri()

    private suspend fun log(user: UserAccount?, modul: String, aksi: String, detail: String) {
        sys.insertAuditLog(
            AuditLog(
                timestamp = Formatters.nowTimestampLabel(),
                userName = user?.fullName ?: "Pengguna",
                userRole = user?.roleCode ?: "-",
                modul = modul,
                aksi = aksi,
                detail = detail
            )
        )
    }

    // Auth
    suspend fun authenticate(identifier: String, plainPassword: String): Result<UserAccount> {
        val clean = identifier.trim().lowercase()
        val user = sys.findUserByIdentifier(clean)
            ?: return Result.failure(IllegalArgumentException("Akun tidak ditemukan."))
        if (!user.isActive) return Result.failure(IllegalStateException("Akun ini dinonaktifkan oleh Super Admin."))
        val hashed = Formatters.hashPassword(plainPassword)
        if (user.passwordHash != hashed) {
            return Result.failure(IllegalArgumentException("Password tidak sesuai."))
        }
        val stamp = Formatters.nowTimestampLabel()
        sys.updateLastLogin(user.id, stamp)
        log(user, "Autentikasi", "LOGIN", "Masuk sebagai ${UserRole.fromCode(user.roleCode).label}")
        return Result.success(user.copy(lastLoginAt = stamp))
    }

    suspend fun findUserById(id: Int): UserAccount? = sys.findUserById(id)

    suspend fun addUser(actor: UserAccount, user: UserAccount): Result<Unit> = runCatching {
        sys.insertUser(user)
        log(actor, "Pengguna", "TAMBAH", "Menambahkan akun ${user.fullName} (${user.roleCode})")
    }

    suspend fun updateUser(actor: UserAccount, user: UserAccount): Result<Unit> = runCatching {
        sys.updateUser(user)
        log(actor, "Pengguna", "UBAH", "Memperbarui akun ${user.fullName} (${user.roleCode}, aktif=${user.isActive})")
    }

    suspend fun syncCloudUserToLocal(
        profile: CloudUserProfile,
        cloudLookups: List<SantriLookup> = emptyList()
    ): UserAccount {
        val cleanEmail = profile.email.trim().lowercase()
        val safeUsername = cleanEmail.substringBefore("@").ifBlank { "user_${profile.uid.take(8)}" }.lowercase()
        val existing = sys.findUserByIdentifier(cleanEmail)
            ?: sys.findUserByIdentifier(safeUsername)
        val normPhone = normalizePhone(profile.phone)
        val requestedNis = profile.linkedSantriNis
            .split(",")
            .map { it.trim().lowercase() }
            .filter { it.isNotBlank() }
            .toSet()

        if (profile.roleCode == UserRole.WALI_SANTRI.code && cloudLookups.isNotEmpty()) {
            syncCloudSantriLookupsToLocal(cloudLookups, fallbackWaliName = profile.fullName, fallbackWaliPhone = profile.phone)
        }

        val allSantri = edu.getAllSantri().first()
        val matchedIds = if (profile.roleCode == UserRole.WALI_SANTRI.code) {
            allSantri.filter { s ->
                (normPhone.length >= 6 && normalizePhone(s.noHpWali) == normPhone) ||
                    s.nis.trim().lowercase() in requestedNis
            }.map { it.id }.distinct().joinToString(",")
        } else {
            existing?.linkedSantriIds.orEmpty()
        }

        val finalLinkedIds = matchedIds.ifBlank { existing?.linkedSantriIds.orEmpty() }
        val stamp = Formatters.nowTimestampLabel()
        val synced = if (existing == null) {
            val newUser = UserAccount(
                fullName = profile.fullName.ifBlank { safeUsername },
                username = safeUsername,
                email = cleanEmail,
                passwordHash = "",
                roleCode = profile.roleCode,
                phone = profile.phone,
                linkedSantriIds = finalLinkedIds,
                linkedUstazName = if (profile.roleCode == UserRole.USTAZ.code) profile.fullName else "",
                isActive = true,
                lastLoginAt = stamp
            )
            val newId = sys.insertUser(newUser).toInt()
            newUser.copy(id = newId)
        } else {
            val updated = existing.copy(
                fullName = profile.fullName.ifBlank { existing.fullName },
                email = cleanEmail,
                roleCode = profile.roleCode,
                phone = profile.phone.ifBlank { existing.phone },
                linkedSantriIds = finalLinkedIds,
                linkedUstazName = if (profile.roleCode == UserRole.USTAZ.code && existing.linkedUstazName.isBlank()) {
                    profile.fullName
                } else existing.linkedUstazName,
                isActive = true,
                lastLoginAt = stamp
            )
            sys.updateUser(updated)
            updated
        }

        if (profile.roleCode == UserRole.USTAZ.code && profile.status == AccountStatus.APPROVED) {
            val genKode = "UST-${profile.uid.take(6).uppercase()}"
            val localUstaz = edu.getAllUstaz().first()
            val matchedUstaz = localUstaz.firstOrNull {
                it.kodeUstaz.equals(genKode, ignoreCase = true) ||
                    it.namaLengkap.equals(profile.fullName.trim(), ignoreCase = true)
            }
            if (matchedUstaz == null) {
                val firstName = profile.fullName.trim().split(" ").firstOrNull().orEmpty().ifBlank { "Baru" }
                edu.insertUstaz(
                    Ustaz(
                        kodeUstaz = genKode,
                        namaLengkap = profile.fullName.trim(),
                        jenisKelamin = "L",
                        noHp = profile.phone,
                        alamat = "-",
                        keahlian = "Pengampu Santri",
                        kelompokKajian = "Halaqoh $firstName",
                        isActive = true
                    )
                )
            }
        }

        if (profile.roleCode == UserRole.ALUMNI.code) {
            val existingAlumni = edu.getAllAlumni().first()
            val almNis = "RM-ALM-${profile.uid.take(6).uppercase()}"
            val matched = existingAlumni.firstOrNull {
                it.nis.equals(almNis, ignoreCase = true) ||
                    (it.userId == synced.id && it.userId > 0) ||
                    (cleanEmail.isNotBlank() && it.email.equals(cleanEmail, ignoreCase = true))
            }
            if (matched == null) {
                edu.insertAlumni(
                    Alumni(
                        userId = synced.id,
                        nis = almNis,
                        namaLengkap = synced.fullName,
                        tahunMasuk = "2018",
                        tahunLulus = "2024",
                        angkatan = "Angkatan 2024",
                        kelasTerakhir = "Ulya",
                        noHp = profile.phone,
                        email = cleanEmail,
                        isVerified = true
                    )
                )
            }
        }
        return synced
    }

    suspend fun syncCloudUstazListToLocal(cloudItems: List<CloudUstazProfile>) {
        if (cloudItems.isEmpty()) return
        val localList = edu.getAllUstaz().first()
        cloudItems.forEach { cloud ->
            val kode = cloud.kodeUstaz.trim()
            if (kode.isBlank() || cloud.namaLengkap.isBlank()) return@forEach
            val existing = localList.firstOrNull {
                it.kodeUstaz.equals(kode, ignoreCase = true) ||
                    it.namaLengkap.equals(cloud.namaLengkap.trim(), ignoreCase = true)
            }
            if (existing == null) {
                edu.insertUstaz(
                    Ustaz(
                        kodeUstaz = kode,
                        namaLengkap = cloud.namaLengkap.trim(),
                        jenisKelamin = if (cloud.jenisKelamin == "P") "P" else "L",
                        noHp = cloud.noHp,
                        alamat = cloud.alamat.ifBlank { "-" },
                        keahlian = cloud.keahlian.ifBlank { "Pengampu Santri" },
                        kelompokKajian = cloud.kelompokKajian.ifBlank { "Halaqoh Umum" },
                        isActive = cloud.isActive
                    )
                )
            } else {
                edu.updateUstaz(
                    existing.copy(
                        namaLengkap = cloud.namaLengkap.trim(),
                        noHp = cloud.noHp.ifBlank { existing.noHp },
                        keahlian = cloud.keahlian.ifBlank { existing.keahlian },
                        kelompokKajian = cloud.kelompokKajian.ifBlank { existing.kelompokKajian },
                        isActive = cloud.isActive
                    )
                )
            }
        }
    }

    suspend fun syncCloudSantriLookupsToLocal(
        lookups: List<SantriLookup>,
        fallbackWaliName: String = "",
        fallbackWaliPhone: String = ""
    ) {
        if (lookups.isEmpty()) return
        val localList = edu.getAllSantri().first()
        val localUstaz = edu.getAllUstaz().first()
        lookups.forEach { item ->
            val nis = item.nis.trim()
            if (nis.isBlank() || item.namaLengkap.isBlank()) return@forEach
            val matchedUstaz = localUstaz.firstOrNull {
                item.ustazPengampuNama.isNotBlank() &&
                    it.namaLengkap.equals(item.ustazPengampuNama.trim(), ignoreCase = true)
            }
            val existing = localList.firstOrNull { it.nis.equals(nis, ignoreCase = true) }
            val waliHp = fallbackWaliPhone.ifBlank { item.waliPhoneNormalized }
            if (existing == null) {
                edu.insertSantri(
                    Santri(
                        nis = nis,
                        namaLengkap = item.namaLengkap.trim(),
                        jenisKelamin = "L",
                        tempatLahir = "-",
                        tanggalLahir = "2012-01-01",
                        alamat = "-",
                        noHp = waliHp,
                        namaAyah = fallbackWaliName.ifBlank { "-" },
                        namaIbu = "-",
                        noHpWali = waliHp,
                        alamatWali = "-",
                        kelas = item.kelas.ifBlank { "Umum" },
                        kelompokKajian = item.kelompokKajian.ifBlank { "Umum" },
                        ustazPengampuId = matchedUstaz?.id ?: 0,
                        ustazPengampuNama = item.ustazPengampuNama.ifBlank { matchedUstaz?.namaLengkap.orEmpty() },
                        tanggalMasuk = Formatters.todayIso(),
                        status = item.status.ifBlank { "Aktif" }
                    )
                )
            } else {
                edu.updateSantri(
                    existing.copy(
                        namaLengkap = item.namaLengkap.trim(),
                        kelas = item.kelas.ifBlank { existing.kelas },
                        kelompokKajian = item.kelompokKajian.ifBlank { existing.kelompokKajian },
                        ustazPengampuId = matchedUstaz?.id ?: existing.ustazPengampuId,
                        ustazPengampuNama = item.ustazPengampuNama.ifBlank { existing.ustazPengampuNama },
                        namaAyah = if (existing.namaAyah.isBlank() || existing.namaAyah == "-") fallbackWaliName.ifBlank { existing.namaAyah } else existing.namaAyah,
                        noHpWali = existing.noHpWali.ifBlank { waliHp },
                        status = item.status.ifBlank { existing.status }
                    )
                )
            }
        }
    }

    suspend fun syncCloudAlumniListToLocal(cloudItems: List<CloudAlumniProfile>) {
        if (cloudItems.isEmpty()) return
        val localList = edu.getAllAlumni().first()
        cloudItems.forEach { cloud ->
            val existing = localList.firstOrNull { it.nis.equals(cloud.nis, ignoreCase = true) }
            if (existing == null) {
                edu.insertAlumni(
                    Alumni(
                        userId = 0,
                        nis = cloud.nis,
                        namaLengkap = cloud.namaLengkap,
                        jenisKelamin = cloud.jenisKelamin.ifBlank { "L" },
                        tahunMasuk = cloud.tahunMasuk.ifBlank { "2018" },
                        tahunLulus = cloud.tahunLulus.ifBlank { "2024" },
                        angkatan = cloud.angkatan.ifBlank { "Angkatan ${cloud.tahunLulus.ifBlank { "2024" }}" },
                        kelasTerakhir = cloud.kelasTerakhir.ifBlank { "Ulya" },
                        pekerjaan = cloud.pekerjaan,
                        instansi = cloud.instansi,
                        kotaDomisili = cloud.kotaDomisili,
                        pesanTestimoni = cloud.pesanTestimoni,
                        isVerified = cloud.verified
                    )
                )
            } else {
                edu.updateAlumni(
                    existing.copy(
                        namaLengkap = cloud.namaLengkap,
                        jenisKelamin = cloud.jenisKelamin.ifBlank { existing.jenisKelamin },
                        tahunMasuk = cloud.tahunMasuk.ifBlank { existing.tahunMasuk },
                        tahunLulus = cloud.tahunLulus.ifBlank { existing.tahunLulus },
                        angkatan = cloud.angkatan.ifBlank { existing.angkatan },
                        kelasTerakhir = cloud.kelasTerakhir.ifBlank { existing.kelasTerakhir },
                        pekerjaan = cloud.pekerjaan.ifBlank { existing.pekerjaan },
                        instansi = cloud.instansi.ifBlank { existing.instansi },
                        kotaDomisili = cloud.kotaDomisili.ifBlank { existing.kotaDomisili },
                        pesanTestimoni = cloud.pesanTestimoni.ifBlank { existing.pesanTestimoni },
                        isVerified = cloud.verified
                    )
                )
            }
        }
    }

    // Santri
    suspend fun addSantri(actor: UserAccount, item: Santri): Result<Unit> = runCatching {
        edu.insertSantri(item)
        log(actor, "Data Santri", "TAMBAH", "Menambahkan ${item.namaLengkap} (${item.nis})")
    }

    suspend fun updateSantri(actor: UserAccount, item: Santri): Result<Unit> = runCatching {
        edu.updateSantri(item)
        log(actor, "Data Santri", "UBAH", "Memperbarui ${item.namaLengkap} (${item.nis})")
    }

    suspend fun deactivateSantri(actor: UserAccount, item: Santri): Result<Unit> = runCatching {
        edu.deactivateSantri(item.id)
        log(actor, "Data Santri", "NONAKTIFKAN", "Menonaktifkan ${item.namaLengkap} (${item.nis})")
    }

    // Ustaz
    suspend fun addUstaz(actor: UserAccount, item: Ustaz): Result<Unit> = runCatching {
        edu.insertUstaz(item)
        log(actor, "Data Ustaz", "TAMBAH", "Menambahkan ${item.namaLengkap}")
    }

    suspend fun toggleUstazActive(actor: UserAccount, item: Ustaz): Result<Unit> = runCatching {
        edu.setUstazActive(item.id, !item.isActive)
        log(actor, "Data Ustaz", "STATUS", "Status ${item.namaLengkap} menjadi ${if (!item.isActive) "Aktif" else "Nonaktif"}")
    }

    // Absensi (prevents duplicate entry for same student, date, session)
    suspend fun recordAbsensi(actor: UserAccount, item: Absensi): Result<Unit> = runCatching {
        val dup = edu.countAbsensiDuplicate(item.santriId, item.tanggal, item.sesi)
        if (dup > 0) {
            throw IllegalStateException("Absensi ganda dicegah: ${item.santriNama} sudah diabsen pada ${item.tanggal} sesi ${item.sesi}.")
        }
        edu.upsertAbsensi(item)
        log(actor, "Absensi", "CATAT", "${item.santriNama} • ${item.sesi} • ${item.status}")
    }

    // Perizinan
    suspend fun addPerizinan(actor: UserAccount, item: Perizinan): Result<Unit> = runCatching {
        edu.insertPerizinan(item)
        log(actor, "Perizinan", "PENGAJUAN", "${item.santriNama}: ${item.alasan}")
    }

    suspend fun updatePerizinanStatus(actor: UserAccount, item: Perizinan, newStatus: String): Result<Unit> = runCatching {
        edu.updatePerizinanStatus(item.id, newStatus, actor.fullName)
        log(actor, "Perizinan", "STATUS", "${item.santriNama} -> $newStatus")
    }

    // Pembinaan
    suspend fun addPembinaan(actor: UserAccount, item: Pembinaan): Result<Unit> = runCatching {
        edu.insertPembinaan(item)
        log(actor, "Pembinaan", "CATAT", "${item.santriNama} • ${item.jenisPelanggaran} (${item.tingkat})")
    }

    suspend fun completePembinaan(actor: UserAccount, item: Pembinaan, tindakLanjut: String): Result<Unit> = runCatching {
        edu.updatePembinaanStatus(item.id, "Selesai", tindakLanjut)
        log(actor, "Pembinaan", "SELESAI", "${item.santriNama} • ${item.jenisPelanggaran}")
    }

    // Kajian Kitab Kuning
    suspend fun addKitab(actor: UserAccount, item: Kitab): Result<Unit> = runCatching {
        edu.insertKitab(item)
        log(actor, "Kitab Kuning", "TAMBAH", "Kitab ${item.namaKitab} (${item.bidang})")
    }

    suspend fun addMateri(actor: UserAccount, item: MateriKajian): Result<Unit> = runCatching {
        edu.insertMateriKajian(item)
        log(actor, "Kitab Kuning", "MATERI", "${item.kitabNama} — ${item.judulMateri}")
    }

    suspend fun addHafalan(actor: UserAccount, item: HafalanKitab): Result<Unit> = runCatching {
        edu.insertHafalanKitab(item)
        log(actor, "Kitab Kuning", "SETORAN", "${item.santriNama} • ${item.kitabNama} • Nilai ${item.nilai} (${item.predikat})")
    }

    // Keuangan Operasional (separated from Zakat/Shodaqoh/Pembangunan + double entry!)
    suspend fun addOperationalTx(
        actor: UserAccount,
        tipe: String,
        kategori: String,
        keterangan: String,
        nominal: Long,
        metode: String
    ): Result<String> = runCatching {
        val trxNo = Formatters.generateTrxNumber(if (tipe == "MASUK") "OPS-M" else "OPS-K")
        val today = Formatters.todayIso()
        fin.insertTransaction(
            FinanceTransaction(
                nomorTransaksi = trxNo,
                fundType = FundType.OPERASIONAL.code,
                tipe = tipe,
                kategori = kategori,
                keterangan = keterangan,
                nominal = nominal,
                tanggal = today,
                metodePembayaran = metode,
                petugas = actor.fullName
            )
        )
        val (debit, credit) = if (tipe == "MASUK") {
            "101 - Kas Operasional" to "400 - Pendapatan $kategori"
        } else {
            "500 - Beban $kategori" to "101 - Kas Operasional"
        }
        fin.insertJournalEntry(
            JournalEntry(
                nomorJurnal = Formatters.generateTrxNumber("JRN"),
                tanggal = today,
                keterangan = keterangan,
                akunDebit = debit,
                akunKredit = credit,
                nominal = nominal,
                fundType = FundType.OPERASIONAL.code,
                refTransaksi = trxNo
            )
        )
        log(actor, "Keuangan", tipe, "$trxNo • $kategori • ${Formatters.formatRupiah(nominal)}")
        trxNo
    }

    suspend fun voidTransaction(actor: UserAccount, tx: FinanceTransaction, reason: String): Result<Unit> = runCatching {
        fin.voidTransaction(tx.id, "Dibatalkan oleh ${actor.fullName}: $reason")
        log(actor, "Keuangan", "BATAL/KOREKSI", "${tx.nomorTransaksi} • Alasan: $reason")
    }

    // Student Bills (bulk generation + single atomic payment without double counting!)
    suspend fun generateBulkBills(
        actor: UserAccount,
        judul: String,
        jenis: String,
        bulanPeriode: String,
        nominal: Long,
        komponenBulanan: Long = 0,
        komponenUangMakan: Long = 0,
        komponenUangJajan: Long = 0
    ): Result<Int> = runCatching {
        val actives = edu.getActiveSantriList()
        if (actives.isEmpty()) throw IllegalStateException("Tidak ada santri aktif.")
        val today = Formatters.todayIso()
        val list = actives.map { s ->
            StudentBill(
                santriId = s.id, santriNama = s.namaLengkap, nis = s.nis,
                judulTagihan = judul, jenis = jenis, bulanPeriode = bulanPeriode,
                nominal = nominal,
                komponenBulanan = komponenBulanan,
                komponenUangMakan = komponenUangMakan,
                komponenUangJajan = komponenUangJajan,
                terbayar = 0, status = "Belum Lunas", jatuhTempo = today,
                statusVerifikasi = "BELUM_BAYAR"
            )
        }
        fin.insertBills(list)
        log(actor, "Tagihan Santri", "MASSAL", "Membuat ${list.size} tagihan $judul (${Formatters.formatRupiah(nominal)})")
        list.size
    }

    suspend fun createSingleBill(
        actor: UserAccount,
        santri: Santri,
        judul: String,
        bulanPeriode: String,
        komponenBulanan: Long,
        komponenUangMakan: Long,
        komponenUangJajan: Long
    ): Result<Unit> = runCatching {
        val total = komponenBulanan + komponenUangMakan + komponenUangJajan
        if (total <= 0L) throw IllegalArgumentException("Total tagihan harus lebih dari Rp 0.")
        fin.insertBill(
            StudentBill(
                santriId = santri.id, santriNama = santri.namaLengkap, nis = santri.nis,
                judulTagihan = judul, jenis = "Bulanan", bulanPeriode = bulanPeriode,
                nominal = total,
                komponenBulanan = komponenBulanan,
                komponenUangMakan = komponenUangMakan,
                komponenUangJajan = komponenUangJajan,
                terbayar = 0, status = "Belum Lunas", jatuhTempo = Formatters.todayIso(),
                statusVerifikasi = "BELUM_BAYAR"
            )
        )
        log(actor, "Tagihan Santri", "TAMBAH", "${santri.namaLengkap} • $judul (${Formatters.formatRupiah(total)})")
    }

    suspend fun submitBillProof(
        actor: UserAccount,
        bill: StudentBill,
        buktiUri: String,
        catatan: String
    ): Result<Unit> = runCatching {
        if (buktiUri.isBlank()) throw IllegalArgumentException("Silakan lampirkan foto bukti pembayaran.")
        fin.submitBillPaymentProof(bill.id, buktiUri, Formatters.todayIso(), catatan)
        log(actor, "Tagihan Santri", "BUKTI_BAYAR", "${bill.santriNama} mengunggah bukti untuk ${bill.judulTagihan}")
    }

    suspend fun rejectBillProof(
        actor: UserAccount,
        bill: StudentBill,
        alasan: String
    ): Result<Unit> = runCatching {
        fin.updateBillVerification(bill.id, "DITOLAK", actor.fullName, alasan)
        log(actor, "Tagihan Santri", "TOLAK_BUKTI", "${bill.santriNama} • ${bill.judulTagihan} • $alasan")
    }

    suspend fun payStudentBill(
        actor: UserAccount,
        bill: StudentBill,
        payAmount: Long,
        metode: String
    ): Result<String> = runCatching {
        val remaining = (bill.nominal - bill.terbayar).coerceAtLeast(0L)
        if (payAmount <= 0L || payAmount > remaining) {
            throw IllegalArgumentException("Nominal pembayaran harus antara Rp 1 dan ${Formatters.formatRupiah(remaining)}.")
        }
        val newPaid = bill.terbayar + payAmount
        val newStatus = if (newPaid >= bill.nominal) "Lunas" else "Sebagian"
        fin.updateBillPayment(bill.id, newPaid, newStatus)
        fin.updateBillVerification(bill.id, "DITERIMA", actor.fullName, "Pembayaran terverifikasi")

        val trxNo = Formatters.generateTrxNumber("SPP")
        val today = Formatters.todayIso()
        // Record cash receipt ONCE with refId linked to bill to avoid double counting
        fin.insertTransaction(
            FinanceTransaction(
                nomorTransaksi = trxNo,
                fundType = FundType.OPERASIONAL.code,
                tipe = "MASUK",
                kategori = bill.jenis,
                keterangan = "Pembayaran ${bill.judulTagihan} - ${bill.santriNama} (${bill.nis})",
                nominal = payAmount,
                tanggal = today,
                metodePembayaran = metode,
                petugas = actor.fullName,
                refId = "BILL-${bill.id}"
            )
        )
        fin.insertJournalEntry(
            JournalEntry(
                nomorJurnal = Formatters.generateTrxNumber("JRN"),
                tanggal = today,
                keterangan = "Pelunasan tagihan ${bill.santriNama}",
                akunDebit = "101 - Kas Operasional",
                akunKredit = "401 - Pendapatan ${bill.jenis}",
                nominal = payAmount,
                fundType = FundType.OPERASIONAL.code,
                refTransaksi = trxNo
            )
        )
        log(actor, "Tagihan Santri", "BAYAR", "$trxNo • ${bill.santriNama} • ${Formatters.formatRupiah(payAmount)}")
        trxNo
    }

    // Zakat (Strictly isolated fund)
    suspend fun addZakatReceipt(actor: UserAccount, receipt: ZakatReceipt): Result<String> = runCatching {
        fin.insertZakatReceipt(receipt)
        fin.insertTransaction(
            FinanceTransaction(
                nomorTransaksi = receipt.nomorTransaksi,
                fundType = FundType.ZAKAT.code, tipe = "MASUK", kategori = receipt.kategoriUtama,
                keterangan = "${receipt.jenisZakat} - ${receipt.namaMuzaki}",
                nominal = receipt.nominal, tanggal = receipt.tanggal,
                metodePembayaran = receipt.metode, petugas = actor.fullName
            )
        )
        log(actor, "Zakat", "TERIMA", "${receipt.nomorTransaksi} • ${receipt.namaMuzaki} • ${Formatters.formatRupiah(receipt.nominal)}")
        receipt.nomorTransaksi
    }

    suspend fun addMustahik(actor: UserAccount, item: Mustahik): Result<Unit> = runCatching {
        fin.insertMustahik(item)
        log(actor, "Zakat", "MUSTAHIK", "Mendata ${item.nama} (${item.asnaf})")
    }

    suspend fun addZakatDistribution(actor: UserAccount, dist: ZakatDistribution): Result<Unit> = runCatching {
        fin.insertZakatDistribution(dist)
        fin.insertTransaction(
            FinanceTransaction(
                nomorTransaksi = dist.nomorPenyaluran,
                fundType = FundType.ZAKAT.code, tipe = "KELUAR", kategori = dist.asnaf,
                keterangan = "Penyaluran ${dist.jenisZakat} ke ${dist.penerimaNama}",
                nominal = dist.nominal, tanggal = dist.tanggal,
                metodePembayaran = "Penyaluran", petugas = actor.fullName
            )
        )
        log(actor, "Zakat", "SALUR", "${dist.nomorPenyaluran} • ${dist.penerimaNama} • ${Formatters.formatRupiah(dist.nominal)}")
    }

    // Shodaqoh (Strictly isolated fund)
    suspend fun addShodaqohReceipt(actor: UserAccount, receipt: ShodaqohReceipt): Result<String> = runCatching {
        fin.insertShodaqohReceipt(receipt)
        fin.insertTransaction(
            FinanceTransaction(
                nomorTransaksi = receipt.nomorTransaksi,
                fundType = FundType.SHODAQOH.code, tipe = "MASUK", kategori = receipt.kategori,
                keterangan = "${if (receipt.isAnonim) "Hamba Allah" else receipt.namaDonatur} • ${receipt.peruntukan}",
                nominal = receipt.nominal, tanggal = receipt.tanggal,
                metodePembayaran = receipt.metode, petugas = actor.fullName
            )
        )
        log(actor, "Shodaqoh", "TERIMA", "${receipt.nomorTransaksi} • ${Formatters.formatRupiah(receipt.nominal)}")
        receipt.nomorTransaksi
    }

    // Dana Pembangunan (Restricted per project)
    suspend fun addDevProject(actor: UserAccount, project: DevelopmentProject): Result<Unit> = runCatching {
        fin.insertDevelopmentProject(project)
        log(actor, "Pembangunan", "PROGRAM", "Menambahkan program ${project.namaProgram}")
    }

    suspend fun updateProjectProgress(actor: UserAccount, project: DevelopmentProject, progress: Int, status: String): Result<Unit> = runCatching {
        fin.updateProjectProgress(project.id, progress.coerceIn(0, 100), status)
        log(actor, "Pembangunan", "PROGRES", "${project.namaProgram} -> $progress% ($status)")
    }

    suspend fun addDevDonation(actor: UserAccount, donation: DevelopmentDonation): Result<String> = runCatching {
        fin.insertDevelopmentDonation(donation)
        fin.insertTransaction(
            FinanceTransaction(
                nomorTransaksi = donation.nomorTransaksi,
                fundType = FundType.PEMBANGUNAN.code, tipe = "MASUK", kategori = donation.projectNama,
                keterangan = "Donasi ${donation.namaDonatur} (${donation.jenisDonatur}) - ${donation.peruntukan}",
                nominal = donation.nominal, tanggal = donation.tanggal,
                metodePembayaran = donation.metode, petugas = actor.fullName,
                refId = "PRJ-${donation.projectId}"
            )
        )
        log(actor, "Pembangunan", "DONASI", "${donation.nomorTransaksi} • ${donation.projectNama} • ${Formatters.formatRupiah(donation.nominal)}")
        donation.nomorTransaksi
    }

    suspend fun addDevExpense(actor: UserAccount, expense: DevelopmentExpense): Result<Unit> = runCatching {
        fin.insertDevelopmentExpense(expense)
        fin.insertTransaction(
            FinanceTransaction(
                nomorTransaksi = expense.nomorTransaksi,
                fundType = FundType.PEMBANGUNAN.code, tipe = "KELUAR", kategori = expense.kategori,
                keterangan = "[${expense.projectNama}] ${expense.uraian} (${expense.vendor})",
                nominal = expense.nominal, tanggal = expense.tanggal,
                metodePembayaran = expense.metode, petugas = actor.fullName,
                refId = "PRJ-${expense.projectId}"
            )
        )
        log(actor, "Pembangunan", "BELANJA", "${expense.nomorTransaksi} • ${expense.projectNama} • ${Formatters.formatRupiah(expense.nominal)}")
    }

    suspend fun approveDevExpense(actor: UserAccount, expense: DevelopmentExpense): Result<Unit> = runCatching {
        fin.approveDevelopmentExpense(expense.id, true)
        log(actor, "Pembangunan", "SETUJU", "Pimpinan menyetujui ${expense.nomorTransaksi}")
    }

    // Dakwah, Quotes, Articles, Media
    suspend fun addQuote(actor: UserAccount, q: DailyQuote): Result<Unit> = runCatching {
        sys.insertQuote(q)
        log(actor, "Quotes Islami", "TAMBAH", q.judul)
    }

    suspend fun toggleQuoteFav(q: DailyQuote) = sys.toggleQuoteFavorite(q.id, !q.isFavorite)

    suspend fun addArticle(actor: UserAccount, a: IslamicArticle): Result<Unit> = runCatching {
        sys.insertArticle(a)
        log(actor, "Kajian Islami", "ARTIKEL", a.judul)
    }

    suspend fun toggleArticleFav(a: IslamicArticle) = sys.toggleArticleFavorite(a.id, !a.isFavorite)

    suspend fun addMedia(actor: UserAccount, m: IslamicMedia): Result<Unit> = runCatching {
        sys.insertMedia(m)
        log(actor, "Kajian Islami", "MEDIA", "${m.jenis}: ${m.judul}")
    }

    suspend fun toggleMediaFav(m: IslamicMedia) = sys.toggleMediaFavorite(m.id, !m.isFavorite)

    // Kegiatan & Pengumuman
    suspend fun addKegiatan(actor: UserAccount, k: Kegiatan): Result<Unit> = runCatching {
        sys.insertKegiatan(k)
        log(actor, "Kegiatan", "TAMBAH", k.namaKegiatan)
    }

    suspend fun addPengumuman(actor: UserAccount, p: Pengumuman): Result<Unit> = runCatching {
        sys.insertPengumuman(p)
        log(actor, "Pengumuman", "TAMBAH", "${p.judul} -> ${p.targetPenerima}")
    }

    // Rekening Pesantren & Mutasi Auto-Sync
    suspend fun addRekening(actor: UserAccount, item: RekeningPesantren): Result<Unit> = runCatching {
        require(RoleAccess.canVerifyKirimanUang(UserRole.fromCode(actor.roleCode))) {
            "Hanya Super Admin dan Admin yang dapat menambah rekening."
        }
        require(item.namaBank.isNotBlank() && item.nomorRekening.isNotBlank() && item.atasNama.isNotBlank()) {
            "Nama bank, nomor rekening, dan atas nama wajib diisi."
        }
        fin.insertRekening(item)
        log(actor, "Rekening", "TAMBAH", "${item.namaBank} • ${item.nomorRekening} (${item.peruntukan})")
    }

    suspend fun updateRekening(
        actor: UserAccount,
        existing: RekeningPesantren,
        namaBank: String,
        nomorRekening: String,
        atasNama: String,
        peruntukan: String,
        catatan: String
    ): Result<Unit> = runCatching {
        require(RoleAccess.canVerifyKirimanUang(UserRole.fromCode(actor.roleCode))) {
            "Hanya Super Admin dan Admin yang dapat mengubah rekening."
        }
        val bank = namaBank.trim()
        val nomor = nomorRekening.trim()
        val owner = atasNama.trim()
        require(bank.isNotBlank() && nomor.isNotBlank() && owner.isNotBlank()) {
            "Nama bank, nomor rekening, dan atas nama wajib diisi."
        }
        fin.updateRekening(
            id = existing.id,
            namaBank = bank,
            nomorRekening = nomor,
            atasNama = owner,
            peruntukan = peruntukan,
            catatan = catatan.trim()
        )
        log(
            actor,
            "Rekening",
            "UBAH",
            "${existing.namaBank} ${existing.nomorRekening} -> $bank • $nomor ($peruntukan)"
        )
    }

    suspend fun toggleRekeningActive(actor: UserAccount, item: RekeningPesantren): Result<Unit> = runCatching {
        require(RoleAccess.canVerifyKirimanUang(UserRole.fromCode(actor.roleCode))) {
            "Hanya Super Admin dan Admin yang dapat mengubah status rekening."
        }
        fin.setRekeningActive(item.id, !item.isActive)
        log(actor, "Rekening", "STATUS", "${item.namaBank} • ${item.nomorRekening} aktif=${!item.isActive}")
    }

    suspend fun deleteRekening(actor: UserAccount, item: RekeningPesantren): Result<Unit> = runCatching {
        require(RoleAccess.canVerifyKirimanUang(UserRole.fromCode(actor.roleCode))) {
            "Hanya Super Admin dan Admin yang dapat menghapus rekening."
        }
        fin.deleteRekening(item.id)
        log(actor, "Rekening", "HAPUS", "${item.namaBank} • ${item.nomorRekening}")
    }

    private suspend fun postKirimanToFundLedger(actorName: String, item: KirimanUang, today: String) {
        when (item.keperluan) {
            "Zakat" -> {
                val txNo = Formatters.generateTrxNumber("ZKT")
                fin.insertZakatReceipt(
                    ZakatReceipt(
                        nomorTransaksi = txNo,
                        namaMuzaki = item.waliNama,
                        noHp = "",
                        kategoriUtama = item.jenisKiriman.ifBlank { "Zakat Maal" },
                        jenisZakat = item.jenisKiriman.ifBlank { "Zakat Maal" },
                        nominal = item.nominal,
                        tahunPeriode = today.take(4),
                        tanggal = today,
                        metode = item.metode,
                        petugas = actorName,
                        catatan = "Terkonfirmasi rekening (${item.nomorKiriman})${if (item.catatan.isNotBlank()) " • ${item.catatan}" else ""}"
                    )
                )
                fin.insertTransaction(
                    FinanceTransaction(
                        nomorTransaksi = txNo,
                        fundType = FundType.ZAKAT.code,
                        tipe = "MASUK",
                        kategori = item.jenisKiriman.ifBlank { "Zakat" },
                        keterangan = "Penerimaan Zakat via ${item.rekeningTujuan.ifBlank { item.metode }} (${item.nomorKiriman}) dari ${item.waliNama}",
                        nominal = item.nominal,
                        tanggal = today,
                        metodePembayaran = item.metode,
                        petugas = actorName,
                        refId = item.nomorKiriman
                    )
                )
            }
            "Shodaqoh" -> {
                val txNo = Formatters.generateTrxNumber("SHD")
                fin.insertShodaqohReceipt(
                    ShodaqohReceipt(
                        nomorTransaksi = txNo,
                        namaDonatur = item.waliNama,
                        kategori = item.jenisKiriman.ifBlank { "Shodaqoh Umum" },
                        nominal = item.nominal,
                        tanggal = today,
                        metode = item.metode,
                        petugas = actorName,
                        peruntukan = item.jenisKiriman.ifBlank { "Pesantren Riyadlul Muttaqien" },
                        keterangan = "Terkonfirmasi rekening (${item.nomorKiriman})${if (item.catatan.isNotBlank()) " • ${item.catatan}" else ""}"
                    )
                )
                fin.insertTransaction(
                    FinanceTransaction(
                        nomorTransaksi = txNo,
                        fundType = FundType.SHODAQOH.code,
                        tipe = "MASUK",
                        kategori = item.jenisKiriman.ifBlank { "Shodaqoh" },
                        keterangan = "Penerimaan Shodaqoh via ${item.rekeningTujuan.ifBlank { item.metode }} (${item.nomorKiriman}) dari ${item.waliNama}",
                        nominal = item.nominal,
                        tanggal = today,
                        metodePembayaran = item.metode,
                        petugas = actorName,
                        refId = item.nomorKiriman
                    )
                )
            }
            "Kirim Uang Anak" -> {
                val kategori = SantriFinanceHelper.classifyJenis(item.jenisKiriman)
                val txNo = Formatters.generateTrxNumber(if (kategori == SantriFinanceHelper.KATEGORI_JAJAN) "KJJ" else "KBL")
                fin.insertTransaction(
                    FinanceTransaction(
                        nomorTransaksi = txNo,
                        fundType = FundType.KEUANGAN_SANTRI.code,
                        tipe = "MASUK",
                        kategori = kategori,
                        keterangan = "${item.santriNama} (${item.nis}) • $kategori dari ${item.waliNama}",
                        nominal = item.nominal,
                        tanggal = today,
                        metodePembayaran = item.metode,
                        petugas = actorName,
                        refId = item.nomorKiriman
                    )
                )
            }
        }
    }

    suspend fun recordMutasiDanSinkron(
        actor: UserAccount,
        rekening: RekeningPesantren,
        nominal: Long,
        pengirim: String,
        kodeReferensi: String
    ): Result<String> = runCatching {
        val today = Formatters.todayIso()
        val pending = fin.getPendingKirimanUang()
        val refClean = kodeReferensi.trim()
        val matched = pending.firstOrNull { k ->
            (refClean.isNotBlank() && k.nomorKiriman.equals(refClean, ignoreCase = true)) ||
                ((k.rekeningId == rekening.id || k.rekeningId == 0) && k.nominal == nominal)
        }

        fin.addSaldoRekening(rekening.id, nominal)
        if (matched != null) {
            fin.insertMutasi(
                MutasiRekening(
                    rekeningId = rekening.id,
                    namaBank = rekening.namaBank,
                    nomorRekening = rekening.nomorRekening,
                    nominal = nominal,
                    tanggal = today,
                    pengirim = pengirim.ifBlank { matched.waliNama },
                    kodeReferensi = refClean.ifBlank { matched.nomorKiriman },
                    statusCocok = "Otomatis Cocok",
                    matchedKirimanNomor = matched.nomorKiriman
                )
            )
            fin.confirmKirimanMasukRekening(
                id = matched.id,
                tanggal = today,
                verifikator = "Sinkron ${rekening.namaBank} • ${actor.fullName}",
                catatanAdmin = "Dana otomatis terkonfirmasi masuk rekening ${rekening.namaBank} ${rekening.nomorRekening}."
            )
            postKirimanToFundLedger(actor.fullName, matched, today)
            log(actor, "Mutasi Rekening", "AUTO-KONFIRMASI", "${matched.nomorKiriman} cocok dengan mutasi ${rekening.namaBank} ${Formatters.formatRupiah(nominal)}")
            "Mutasi tercatat & kiriman ${matched.nomorKiriman} (${matched.waliNama}) otomatis TERKONFIRMASI masuk rekening ${rekening.namaBank}!"
        } else {
            fin.insertMutasi(
                MutasiRekening(
                    rekeningId = rekening.id,
                    namaBank = rekening.namaBank,
                    nomorRekening = rekening.nomorRekening,
                    nominal = nominal,
                    tanggal = today,
                    pengirim = pengirim,
                    kodeReferensi = refClean,
                    statusCocok = "Belum Cocok"
                )
            )
            log(actor, "Mutasi Rekening", "CATAT", "${rekening.namaBank} +${Formatters.formatRupiah(nominal)} (menunggu kiriman yang cocok)")
            "Mutasi masuk ${Formatters.formatRupiah(nominal)} tercatat di ${rekening.namaBank}. Menunggu pencocokan kiriman."
        }
    }

    // Kiriman Uang (Kirim Uang Anak / Zakat / Shodaqoh)
    suspend fun addKirimanUang(actor: UserAccount, item: KirimanUang): Result<Pair<String, Boolean>> = runCatching {
        val nomor = Formatters.generateTrxNumber("KRM")
        val today = Formatters.todayIso()
        val withNo = item.copy(nomorKiriman = nomor)
        val newId = fin.insertKirimanUang(withNo).toInt()

        // Reverse auto-sync: check if matching bank mutation already arrived earlier
        val unmatched = fin.getUnmatchedMutasi()
        val matchedMutasi = unmatched.firstOrNull { m ->
            (withNo.rekeningId == 0 || m.rekeningId == withNo.rekeningId) && m.nominal == withNo.nominal
        }
        val autoConfirmed = if (matchedMutasi != null) {
            fin.markMutasiMatched(matchedMutasi.id, nomor)
            fin.confirmKirimanMasukRekening(
                id = newId,
                tanggal = today,
                verifikator = "Sinkron Otomatis • ${matchedMutasi.namaBank}",
                catatanAdmin = "Dana sudah lebih dulu masuk rekening ${matchedMutasi.namaBank} ${matchedMutasi.nomorRekening}."
            )
            postKirimanToFundLedger("Sinkron ${matchedMutasi.namaBank}", withNo.copy(id = newId), today)
            true
        } else false

        val targetLabel = if (withNo.santriId > 0) withNo.santriNama else withNo.keperluan
        log(actor, "Kiriman Uang", if (autoConfirmed) "KIRIM+AUTO" else "KIRIM", "$nomor • ${withNo.keperluan} ($targetLabel) • ${Formatters.formatRupiah(withNo.nominal)}")
        nomor to autoConfirmed
    }

    suspend fun verifyKirimanUang(
        actor: UserAccount,
        item: KirimanUang,
        newStatus: String,
        catatanAdmin: String
    ): Result<Unit> = runCatching {
        val today = Formatters.todayIso()
        if (newStatus == "Diterima") {
            fin.confirmKirimanMasukRekening(item.id, today, actor.fullName, catatanAdmin)
            if (item.rekeningId > 0) {
                val rek = fin.findRekeningById(item.rekeningId)
                if (rek != null) {
                    fin.addSaldoRekening(rek.id, item.nominal)
                    fin.insertMutasi(
                        MutasiRekening(
                            rekeningId = rek.id,
                            namaBank = rek.namaBank,
                            nomorRekening = rek.nomorRekening,
                            nominal = item.nominal,
                            tanggal = today,
                            pengirim = item.waliNama,
                            kodeReferensi = item.nomorKiriman,
                            statusCocok = "Otomatis Cocok",
                            matchedKirimanNomor = item.nomorKiriman
                        )
                    )
                }
            }
            postKirimanToFundLedger(actor.fullName, item, today)
        } else {
            fin.updateKirimanStatus(item.id, newStatus, actor.fullName, catatanAdmin)
        }
        log(actor, "Kiriman Uang", "VERIFIKASI", "${item.nomorKiriman} (${item.keperluan}) -> $newStatus")
    }

    // Alumni & Graduation
    suspend fun addAlumni(actor: UserAccount, item: Alumni): Result<Unit> = runCatching {
        edu.insertAlumni(item)
        log(actor, "Alumni", "TAMBAH", "${item.namaLengkap} (${item.angkatan})")
    }

    suspend fun updateAlumni(actor: UserAccount, item: Alumni): Result<Unit> = runCatching {
        edu.updateAlumni(item)
        log(actor, "Alumni", "UBAH", "Memperbarui profil alumni ${item.namaLengkap}")
    }

    suspend fun graduateSantriToAlumni(
        actor: UserAccount,
        santri: Santri,
        tahunLulus: String,
        pekerjaan: String,
        kota: String
    ): Result<Unit> = runCatching {
        edu.markSantriAsAlumni(santri.id)
        edu.insertAlumni(
            Alumni(
                nis = santri.nis,
                namaLengkap = santri.namaLengkap,
                jenisKelamin = santri.jenisKelamin,
                tahunMasuk = santri.tanggalMasuk.take(4).ifBlank { "2020" },
                tahunLulus = tahunLulus,
                angkatan = "Angkatan $tahunLulus",
                kelasTerakhir = santri.kelas,
                pekerjaan = pekerjaan,
                kotaDomisili = kota,
                noHp = santri.noHp
            )
        )
        log(actor, "Alumni", "LULUSKAN", "${santri.namaLengkap} lulus angkatan $tahunLulus")
    }

    // Penilaian Santri Binaan
    suspend fun addPenilaianSantri(actor: UserAccount, item: PenilaianSantri): Result<Unit> = runCatching {
        edu.insertPenilaianSantri(item)
        log(actor, "Penilaian", "TAMBAH", "${item.santriNama} (${item.periode}) • Rata-rata ${item.rataRata} (${item.predikat})")
    }

    suspend fun updatePenilaianSantri(actor: UserAccount, item: PenilaianSantri): Result<Unit> = runCatching {
        edu.updatePenilaianSantri(item)
        log(actor, "Penilaian", "UBAH", "${item.santriNama} (${item.periode}) • Rata-rata ${item.rataRata} (${item.predikat})")
    }

    suspend fun deletePenilaianSantri(actor: UserAccount, item: PenilaianSantri): Result<Unit> = runCatching {
        edu.deletePenilaianSantri(item.id)
        log(actor, "Penilaian", "HAPUS", "${item.santriNama} (${item.periode})")
    }

    // --- Admin & Super Admin Centralized Delete Operations ---

    private fun requireAdminDelete(actor: UserAccount) {
        require(RoleAccess.canDeleteData(UserRole.fromCode(actor.roleCode))) {
            "Hanya Super Admin dan Admin yang dapat menghapus data."
        }
    }

    suspend fun deleteSantri(actor: UserAccount, item: Santri): Result<Unit> = runCatching {
        requireAdminDelete(actor)
        edu.deleteSantri(item.id)
        log(actor, "Santri", "HAPUS", "${item.namaLengkap} (${item.nis})")
    }

    suspend fun deleteUstaz(actor: UserAccount, item: Ustaz): Result<Unit> = runCatching {
        requireAdminDelete(actor)
        edu.deleteUstaz(item.id)
        log(actor, "Ustaz", "HAPUS", "${item.namaLengkap} (${item.kodeUstaz})")
    }

    suspend fun deleteAbsensi(actor: UserAccount, item: Absensi): Result<Unit> = runCatching {
        requireAdminDelete(actor)
        edu.deleteAbsensi(item.id)
        log(actor, "Absensi", "HAPUS", "${item.santriNama} • ${item.tanggal} (${item.sesi})")
    }

    suspend fun deletePerizinan(actor: UserAccount, item: Perizinan): Result<Unit> = runCatching {
        requireAdminDelete(actor)
        edu.deletePerizinan(item.id)
        log(actor, "Perizinan", "HAPUS", "${item.santriNama} (${item.tanggalKeluar})")
    }

    suspend fun deletePembinaan(actor: UserAccount, item: Pembinaan): Result<Unit> = runCatching {
        requireAdminDelete(actor)
        edu.deletePembinaan(item.id)
        log(actor, "Pembinaan", "HAPUS", "${item.santriNama} • ${item.jenisPelanggaran}")
    }

    suspend fun deleteKitab(actor: UserAccount, item: Kitab): Result<Unit> = runCatching {
        requireAdminDelete(actor)
        edu.deleteKitab(item.id)
        log(actor, "Kitab", "HAPUS", "${item.namaKitab} (${item.kelompokKajian})")
    }

    suspend fun deleteMateriKajian(actor: UserAccount, item: MateriKajian): Result<Unit> = runCatching {
        requireAdminDelete(actor)
        edu.deleteMateriKajian(item.id)
        log(actor, "Materi Kajian", "HAPUS", "${item.kitabNama} — ${item.judulMateri}")
    }

    suspend fun deleteHafalanKitab(actor: UserAccount, item: HafalanKitab): Result<Unit> = runCatching {
        requireAdminDelete(actor)
        edu.deleteHafalanKitab(item.id)
        log(actor, "Hafalan Kitab", "HAPUS", "${item.santriNama} • ${item.kitabNama}")
    }

    suspend fun deleteAlumni(actor: UserAccount, item: Alumni): Result<Unit> = runCatching {
        requireAdminDelete(actor)
        edu.deleteAlumni(item.id)
        log(actor, "Alumni", "HAPUS", "${item.namaLengkap} (${item.angkatan})")
    }

    suspend fun deleteQuote(actor: UserAccount, item: DailyQuote): Result<Unit> = runCatching {
        requireAdminDelete(actor)
        sys.deleteQuote(item.id)
        log(actor, "Quotes", "HAPUS", item.judul)
    }

    suspend fun deleteArticle(actor: UserAccount, item: IslamicArticle): Result<Unit> = runCatching {
        requireAdminDelete(actor)
        sys.deleteArticle(item.id)
        log(actor, "Artikel", "HAPUS", item.judul)
    }

    suspend fun deleteMedia(actor: UserAccount, item: IslamicMedia): Result<Unit> = runCatching {
        requireAdminDelete(actor)
        sys.deleteMedia(item.id)
        log(actor, "Media Dakwah", "HAPUS", item.judul)
    }

    suspend fun deleteKegiatan(actor: UserAccount, item: Kegiatan): Result<Unit> = runCatching {
        requireAdminDelete(actor)
        sys.deleteKegiatan(item.id)
        log(actor, "Kegiatan", "HAPUS", "${item.namaKegiatan} (${item.tanggal})")
    }

    suspend fun deletePengumuman(actor: UserAccount, item: Pengumuman): Result<Unit> = runCatching {
        requireAdminDelete(actor)
        sys.deletePengumuman(item.id)
        log(actor, "Pengumuman", "HAPUS", item.judul)
    }

    suspend fun deleteBill(actor: UserAccount, item: StudentBill): Result<Unit> = runCatching {
        requireAdminDelete(actor)
        fin.deleteBill(item.id)
        log(actor, "Tagihan", "HAPUS", "${item.santriNama} • ${item.judulTagihan}")
    }

    suspend fun deleteKirimanUang(actor: UserAccount, item: KirimanUang): Result<Unit> = runCatching {
        requireAdminDelete(actor)
        fin.deleteKirimanUang(item.id)
        log(actor, "Kiriman Uang", "HAPUS", "${item.nomorKiriman} (${item.keperluan})")
    }

    suspend fun deleteMutasi(actor: UserAccount, item: MutasiRekening): Result<Unit> = runCatching {
        requireAdminDelete(actor)
        fin.deleteMutasi(item.id)
        log(actor, "Mutasi Rekening", "HAPUS", "${item.namaBank} • ${Formatters.formatRupiah(item.nominal)}")
    }

    suspend fun deleteZakatReceipt(actor: UserAccount, item: ZakatReceipt): Result<Unit> = runCatching {
        requireAdminDelete(actor)
        fin.deleteZakatReceipt(item.id)
        log(actor, "Zakat", "HAPUS", "${item.nomorTransaksi} • ${item.namaMuzaki}")
    }

    suspend fun deleteMustahik(actor: UserAccount, item: Mustahik): Result<Unit> = runCatching {
        requireAdminDelete(actor)
        fin.deleteMustahik(item.id)
        log(actor, "Mustahik", "HAPUS", "${item.nama} (${item.asnaf})")
    }

    suspend fun deleteZakatDistribution(actor: UserAccount, item: ZakatDistribution): Result<Unit> = runCatching {
        requireAdminDelete(actor)
        fin.deleteZakatDistribution(item.id)
        log(actor, "Penyaluran Zakat", "HAPUS", "${item.penerimaNama} • ${Formatters.formatRupiah(item.nominal)}")
    }

    suspend fun deleteShodaqohReceipt(actor: UserAccount, item: ShodaqohReceipt): Result<Unit> = runCatching {
        requireAdminDelete(actor)
        fin.deleteShodaqohReceipt(item.id)
        log(actor, "Shodaqoh", "HAPUS", "${item.nomorTransaksi} • ${Formatters.formatRupiah(item.nominal)}")
    }

    suspend fun deleteDevelopmentProject(actor: UserAccount, item: DevelopmentProject): Result<Unit> = runCatching {
        requireAdminDelete(actor)
        fin.deleteDevelopmentProject(item.id)
        log(actor, "Pembangunan", "HAPUS", "Program ${item.namaProgram}")
    }

    suspend fun deleteDevelopmentDonation(actor: UserAccount, item: DevelopmentDonation): Result<Unit> = runCatching {
        requireAdminDelete(actor)
        fin.deleteDevelopmentDonation(item.id)
        log(actor, "Donasi Pembangunan", "HAPUS", "${item.nomorTransaksi} • ${item.namaDonatur}")
    }

    suspend fun deleteDevelopmentExpense(actor: UserAccount, item: DevelopmentExpense): Result<Unit> = runCatching {
        requireAdminDelete(actor)
        fin.deleteDevelopmentExpense(item.id)
        log(actor, "Belanja Pembangunan", "HAPUS", "${item.kategori} • ${Formatters.formatRupiah(item.nominal)}")
    }

    suspend fun deleteTransaction(actor: UserAccount, item: FinanceTransaction): Result<Unit> = runCatching {
        requireAdminDelete(actor)
        fin.deleteTransaction(item.id)
        log(actor, "Keuangan", "HAPUS", "${item.nomorTransaksi} (${item.fundType}) • ${Formatters.formatRupiah(item.nominal)}")
    }

    suspend fun deleteJournalEntry(actor: UserAccount, item: JournalEntry): Result<Unit> = runCatching {
        requireAdminDelete(actor)
        fin.deleteJournalEntry(item.id)
        log(actor, "Akuntansi", "HAPUS", "${item.nomorJurnal} • ${item.keterangan}")
    }

    suspend fun deleteUser(actor: UserAccount, target: UserAccount): Result<Unit> = runCatching {
        requireAdminDelete(actor)
        require(actor.id != target.id) { "Tidak dapat menghapus akun yang sedang digunakan." }
        val actorRole = UserRole.fromCode(actor.roleCode)
        val targetRole = UserRole.fromCode(target.roleCode)
        if (!RoleAccess.canPromoteAdmin(actorRole) && targetRole in setOf(UserRole.SUPER_ADMIN, UserRole.ADMIN)) {
            throw IllegalStateException("Hanya Super Admin yang dapat menghapus akun Admin.")
        }
        sys.deleteUser(target.id)
        log(actor, "Pengguna", "HAPUS", "${target.fullName} (${target.roleCode})")
    }
}

