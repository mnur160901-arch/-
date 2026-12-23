package com.example.data.model

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(tableName = "users", indices = [Index(value = ["username"], unique = true)])
data class UserAccount(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val fullName: String,
    val username: String,
    val email: String,
    val passwordHash: String,
    val roleCode: String,
    val phone: String = "",
    val linkedSantriIds: String = "", // comma-separated santri IDs for Wali Santri
    val linkedUstazName: String = "",
    val isActive: Boolean = true,
    val lastLoginAt: String = ""
)

@Entity(tableName = "santri", indices = [Index(value = ["nis"], unique = true)])
data class Santri(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val nis: String,
    val namaLengkap: String,
    val jenisKelamin: String, // L / P
    val tempatLahir: String,
    val tanggalLahir: String,
    val alamat: String,
    val noHp: String,
    val namaAyah: String,
    val namaIbu: String,
    val noHpWali: String,
    val alamatWali: String,
    val kelas: String,
    val kelompokKajian: String,
    val ustazPengampuId: Int = 0,
    val ustazPengampuNama: String = "",
    val tanggalMasuk: String,
    val status: String = "Aktif", // Aktif / Tidak Aktif / Alumni
    val photoUri: String = "",
    val catatan: String = ""
)

@Entity(tableName = "ustaz", indices = [Index(value = ["kodeUstaz"], unique = true)])
data class Ustaz(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val kodeUstaz: String,
    val namaLengkap: String,
    val jenisKelamin: String,
    val noHp: String,
    val alamat: String,
    val keahlian: String,
    val kelompokKajian: String,
    val isActive: Boolean = true,
    val photoUri: String = "",
    val catatan: String = ""
)

@Entity(
    tableName = "absensi",
    indices = [Index(value = ["santriId", "tanggal", "sesi"], unique = true)]
)
data class Absensi(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val santriId: Int,
    val santriNama: String,
    val nis: String,
    val kelas: String,
    val kelompokKajian: String,
    val tanggal: String,
    val sesi: String, // Subuh / Dhuha / Ashar / Maghrib / Isya
    val status: String, // Hadir / Izin / Sakit / Tanpa Keterangan
    val keterangan: String = "",
    val pencatat: String = ""
)

@Entity(tableName = "perizinan")
data class Perizinan(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val santriId: Int,
    val santriNama: String,
    val nis: String,
    val tanggalPengajuan: String,
    val tanggalKeluar: String,
    val jamKeluar: String,
    val tanggalKembali: String,
    val jamKembali: String,
    val alasan: String,
    val penanggungJawab: String,
    val petugasPemberi: String = "",
    val status: String = "Menunggu" // Menunggu / Disetujui / Ditolak / Sudah Kembali / Terlambat Kembali
)

@Entity(tableName = "pembinaan")
data class Pembinaan(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val santriId: Int,
    val santriNama: String,
    val jenisPelanggaran: String,
    val tingkat: String, // Ringan / Sedang / Berat
    val tanggal: String,
    val kronologi: String,
    val tindakan: String,
    val petugas: String,
    val tindakLanjut: String = "",
    val statusPenyelesaian: String = "Proses" // Proses / Selesai
)

@Entity(tableName = "kitab")
data class Kitab(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val namaKitab: String,
    val pengarang: String,
    val bidang: String, // Fiqih, Nahwu, Sharaf, Akhlak, Tauhid, Tafsir, Hadis, Tasawuf, Ushul Fiqih, Balaghah
    val tingkatan: String, // Ula / Wustha / Ulya
    val ustazPengampu: String,
    val kelompokKajian: String,
    val jadwal: String,
    val jenisPembelajaran: String = "Dikaji & Dihafal", // Dikaji / Dihafal / Dikaji & Dihafal
    val isActive: Boolean = true
)

@Entity(tableName = "materi_kajian")
data class MateriKajian(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val kitabId: Int,
    val kitabNama: String,
    val bab: String,
    val judulMateri: String,
    val halaman: String,
    val baitBagian: String,
    val tanggal: String,
    val ustazNama: String,
    val ringkasan: String,
    val progresPersen: Int = 0
)

@Entity(tableName = "hafalan_kitab")
data class HafalanKitab(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val santriId: Int,
    val santriNama: String,
    val nis: String,
    val kitabId: Int,
    val kitabNama: String,
    val babBagian: String,
    val targetHafalan: String,
    val hasilHafalan: String,
    val tanggalSetoran: String,
    val ustazPemeriksa: String,
    val nilai: Int,
    val kesalahan: String = "",
    val koreksi: String = "",
    val catatan: String = "",
    val status: String, // Belum disetorkan / Sedang menghafal / Sudah disetorkan / Lancar / Perlu pengulangan
    val kelancaran: Int = 80,
    val ketepatanBacaan: Int = 80,
    val ketepatanMatan: Int = 80,
    val pemahaman: Int = 80,
    val kemampuanMenjelaskan: Int = 80,
    val predikat: String = "Jayyid Jiddan"
)

@Entity(
    tableName = "finance_transactions",
    indices = [Index(value = ["nomorTransaksi"], unique = true)]
)
data class FinanceTransaction(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val nomorTransaksi: String,
    val fundType: String, // OPERASIONAL / ZAKAT / SHODAQOH / PEMBANGUNAN / WAKAF
    val tipe: String, // MASUK / KELUAR
    val kategori: String,
    val keterangan: String,
    val nominal: Long,
    val tanggal: String,
    val metodePembayaran: String = "Tunai",
    val petugas: String,
    val refId: String = "",
    val isVoided: Boolean = false,
    val auditNote: String = ""
)

@Entity(tableName = "student_bills")
data class StudentBill(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val santriId: Int,
    val santriNama: String,
    val nis: String,
    val judulTagihan: String,
    val jenis: String, // SPP / Pendaftaran / Pendidikan / Lainnya
    val bulanPeriode: String,
    val nominal: Long,
    val komponenBulanan: Long = 0,
    val komponenUangMakan: Long = 0,
    val komponenUangJajan: Long = 0,
    val terbayar: Long = 0,
    val status: String = "Belum Lunas", // Belum Lunas / Sebagian / Lunas
    val jatuhTempo: String,
    val buktiBayarUri: String = "",
    val statusVerifikasi: String = "BELUM_BAYAR", // BELUM_BAYAR / MENUNGGU / DITERIMA / DITOLAK
    val tanggalKirimBukti: String = "",
    val catatanPembayaran: String = "",
    val verifikasiOleh: String = ""
)

@Entity(tableName = "journal_entries")
data class JournalEntry(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val nomorJurnal: String,
    val tanggal: String,
    val keterangan: String,
    val akunDebit: String,
    val akunKredit: String,
    val nominal: Long,
    val fundType: String,
    val refTransaksi: String = ""
)

@Entity(tableName = "zakat_receipts")
data class ZakatReceipt(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val nomorTransaksi: String,
    val namaMuzaki: String,
    val noHp: String,
    val alamat: String = "",
    val kategoriUtama: String, // Zakat Maal / Zakat Fitrah / Fidyah
    val jenisZakat: String, // Zakat Emas, Zakat Penghasilan, dll.
    val bentuk: String = "Uang", // Uang / Barang
    val nominal: Long,
    val satuan: String = "Rupiah",
    val jumlahBarang: String = "",
    val tahunPeriode: String,
    val tanggal: String,
    val metode: String = "Transfer",
    val petugas: String,
    val catatan: String = ""
)

@Entity(tableName = "mustahik")
data class Mustahik(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val nama: String,
    val alamat: String,
    val noHp: String = "",
    val asnaf: String, // Fakir, Miskin, Amil, Mualaf, Riqab, Gharimin, Fisabilillah, Ibnu Sabil
    val kondisi: String,
    val tanggalPendataan: String,
    val petugas: String,
    val isLayak: Boolean = true
)

@Entity(tableName = "zakat_distributions")
data class ZakatDistribution(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val nomorPenyaluran: String,
    val tanggal: String,
    val penerimaNama: String,
    val asnaf: String,
    val jenisZakat: String,
    val nominal: Long,
    val bentuk: String = "Uang",
    val tujuan: String,
    val petugas: String,
    val status: String = "Tersalurkan"
)

@Entity(tableName = "shodaqoh_receipts")
data class ShodaqohReceipt(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val nomorTransaksi: String,
    val namaDonatur: String,
    val isAnonim: Boolean = false,
    val noHp: String = "",
    val alamat: String = "",
    val kategori: String, // Shodaqoh umum, Shodaqoh Jumat, dll.
    val nominal: Long,
    val tanggal: String,
    val metode: String = "Transfer",
    val petugas: String,
    val peruntukan: String,
    val keterangan: String = ""
)

@Entity(tableName = "development_projects")
data class DevelopmentProject(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val namaProgram: String,
    val kategori: String,
    val deskripsi: String,
    val targetAnggaran: Long,
    val tanggalMulai: String,
    val targetSelesai: String,
    val status: String = "Berjalan", // Perencanaan / Berjalan / Selesai
    val progresFisikPersen: Int = 0
)

@Entity(tableName = "development_donations")
data class DevelopmentDonation(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val nomorTransaksi: String,
    val projectId: Int,
    val projectNama: String,
    val namaDonatur: String,
    val jenisDonatur: String, // Individu / Keluarga / Alumni / Lembaga / Organisasi / Perusahaan / Anonim
    val noHp: String = "",
    val tanggal: String,
    val nominal: Long,
    val metode: String = "Transfer",
    val petugas: String,
    val peruntukan: String,
    val keterangan: String = ""
)

@Entity(tableName = "development_expenses")
data class DevelopmentExpense(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val nomorTransaksi: String,
    val projectId: Int,
    val projectNama: String,
    val kategori: String, // Material bangunan, Upah pekerja, dll.
    val uraian: String,
    val vendor: String,
    val nominal: Long,
    val tanggal: String,
    val metode: String = "Transfer",
    val petugas: String,
    val disetujuiPimpinan: Boolean = false,
    val catatan: String = ""
)

@Entity(tableName = "daily_quotes")
data class DailyQuote(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val judul: String,
    val kutipan: String,
    val sumber: String,
    val referensi: String,
    val penjelasan: String,
    val tanggal: String,
    val imageUri: String = "",
    val isFavorite: Boolean = false
)

@Entity(tableName = "islamic_articles")
data class IslamicArticle(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val judul: String,
    val kategori: String,
    val isi: String,
    val penulis: String,
    val referensi: String,
    val tanggalPublikasi: String,
    val estimasiMenit: Int = 4,
    val isWeekly: Boolean = false,
    val isFavorite: Boolean = false,
    val status: String = "Diterbitkan"
)

@Entity(tableName = "islamic_media")
data class IslamicMedia(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val judul: String,
    val penceramah: String,
    val tema: String,
    val jenis: String, // AUDIO / VIDEO
    val kategori: String,
    val durasi: String,
    val mediaUrl: String,
    val deskripsi: String,
    val tanggalPublikasi: String,
    val isFavorite: Boolean = false
)

@Entity(tableName = "kegiatan")
data class Kegiatan(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val namaKegiatan: String,
    val tanggal: String,
    val waktu: String,
    val lokasi: String,
    val penanggungJawab: String,
    val deskripsi: String,
    val peserta: String,
    val status: String = "Terjadwal" // Terjadwal / Berlangsung / Selesai
)

@Entity(tableName = "pengumuman")
data class Pengumuman(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val judul: String,
    val isi: String,
    val tanggal: String,
    val pembuat: String,
    val targetPenerima: String = "Semua Pengguna",
    val status: String = "Diterbitkan"
)

@Entity(tableName = "audit_logs")
data class AuditLog(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val timestamp: String,
    val userName: String,
    val userRole: String,
    val modul: String,
    val aksi: String,
    val detail: String
)

@Entity(tableName = "kiriman_uang")
data class KirimanUang(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val nomorKiriman: String,
    val santriId: Int,
    val santriNama: String,
    val nis: String,
    val waliUserId: Int,
    val waliNama: String,
    val keperluan: String = "Kirim Uang Anak", // Kirim Uang Anak / Zakat / Shodaqoh
    val jenisKiriman: String, // SPP Bulanan (Makan + Bulanan) / Uang Jajan Anak / Zakat Maal / Zakat Fitrah / Shodaqoh Umum / dll.
    val nominal: Long,
    val nominalBulanan: Long = 0,
    val nominalUangMakan: Long = 0,
    val tanggal: String,
    val metode: String = "Transfer",
    val rekeningId: Int = 0,
    val rekeningTujuan: String = "",
    val sudahMasukRekening: Boolean = false,
    val tanggalKonfirmasi: String = "",
    val catatan: String = "",
    val buktiUri: String = "",
    val status: String = "Menunggu", // Menunggu / Diterima / Ditolak
    val verifikasiOleh: String = "",
    val catatanAdmin: String = ""
)

@Entity(tableName = "rekening_pesantren")
data class RekeningPesantren(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val namaBank: String,
    val nomorRekening: String,
    val atasNama: String,
    val peruntukan: String = "Semua", // Semua / Kirim Uang Anak / Zakat / Shodaqoh
    val saldoTercatat: Long = 0,
    val catatan: String = "",
    val isActive: Boolean = true
)

@Entity(tableName = "mutasi_rekening")
data class MutasiRekening(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val rekeningId: Int,
    val namaBank: String,
    val nomorRekening: String,
    val nominal: Long,
    val tanggal: String,
    val pengirim: String = "",
    val kodeReferensi: String = "",
    val statusCocok: String = "Belum Cocok", // Otomatis Cocok / Belum Cocok
    val matchedKirimanNomor: String = ""
)

@Entity(tableName = "alumni")
data class Alumni(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val userId: Int = 0,
    val nis: String,
    val namaLengkap: String,
    val jenisKelamin: String = "L",
    val tahunMasuk: String,
    val tahunLulus: String,
    val angkatan: String,
    val kelasTerakhir: String,
    val pekerjaan: String = "",
    val instansi: String = "",
    val kotaDomisili: String = "",
    val noHp: String = "",
    val email: String = "",
    val pesanTestimoni: String = "",
    val statusKabar: String = "Aktif",
    val isVerified: Boolean = true
)

@Entity(tableName = "penilaian_santri")
data class PenilaianSantri(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val santriId: Int,
    val santriNama: String,
    val nis: String,
    val kelas: String,
    val kelompokKajian: String,
    val ustazId: Int = 0,
    val ustazNama: String,
    val periode: String, // e.g. "Desember 2026"
    val tanggal: String,
    val nilaiAdab: Int,
    val nilaiIbadah: Int,
    val nilaiAkademik: Int,
    val nilaiHafalan: Int,
    val nilaiKebersihan: Int,
    val rataRata: Int,
    val predikat: String,
    val kitabDikaji: String = "",
    val kitabDihafal: String = "",
    val capaianHafalanKitab: String = "",
    val catatanUstaz: String = "",
    val tindakLanjut: String = ""
)
