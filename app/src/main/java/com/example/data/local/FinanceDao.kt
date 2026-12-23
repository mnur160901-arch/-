package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.example.data.model.DevelopmentDonation
import com.example.data.model.DevelopmentExpense
import com.example.data.model.DevelopmentProject
import com.example.data.model.FinanceTransaction
import com.example.data.model.JournalEntry
import com.example.data.model.KirimanUang
import com.example.data.model.Mustahik
import com.example.data.model.MutasiRekening
import com.example.data.model.RekeningPesantren
import com.example.data.model.ShodaqohReceipt
import com.example.data.model.StudentBill
import com.example.data.model.ZakatDistribution
import com.example.data.model.ZakatReceipt
import kotlinx.coroutines.flow.Flow

@Dao
interface FinanceDao {
    // General Finance (Separated by fundType)
    @Query("SELECT * FROM finance_transactions ORDER BY tanggal DESC, id DESC")
    fun getAllTransactions(): Flow<List<FinanceTransaction>>

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertTransaction(tx: FinanceTransaction)

    @Query("UPDATE finance_transactions SET isVoided = 1, auditNote = :reason WHERE id = :id")
    suspend fun voidTransaction(id: Int, reason: String)

    @Query("DELETE FROM finance_transactions WHERE id = :id")
    suspend fun deleteTransaction(id: Int)

    // Student Bills
    @Query("SELECT * FROM student_bills ORDER BY id DESC")
    fun getAllBills(): Flow<List<StudentBill>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertBill(bill: StudentBill)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertBills(bills: List<StudentBill>)

    @Query("UPDATE student_bills SET terbayar = :terbayar, status = :status WHERE id = :id")
    suspend fun updateBillPayment(id: Int, terbayar: Long, status: String)

    @Query(
        "UPDATE student_bills SET buktiBayarUri = :buktiUri, statusVerifikasi = 'MENUNGGU', " +
            "tanggalKirimBukti = :tanggal, catatanPembayaran = :catatan WHERE id = :id"
    )
    suspend fun submitBillPaymentProof(id: Int, buktiUri: String, tanggal: String, catatan: String)

    @Query(
        "UPDATE student_bills SET statusVerifikasi = :statusVerifikasi, verifikasiOleh = :verifikator, " +
            "catatanPembayaran = :catatan WHERE id = :id"
    )
    suspend fun updateBillVerification(id: Int, statusVerifikasi: String, verifikator: String, catatan: String)

    @Query("DELETE FROM student_bills WHERE id = :id")
    suspend fun deleteBill(id: Int)

    @Query("SELECT COUNT(*) FROM kiriman_uang")
    suspend fun countKirimanUang(): Int

    // Kiriman Uang untuk Anak
    @Query("SELECT * FROM kiriman_uang ORDER BY tanggal DESC, id DESC")
    fun getAllKirimanUang(): Flow<List<KirimanUang>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertKirimanUang(item: KirimanUang): Long

    @Query("SELECT * FROM kiriman_uang WHERE status = 'Menunggu' ORDER BY id ASC")
    suspend fun getPendingKirimanUang(): List<KirimanUang>

    @Query(
        "UPDATE kiriman_uang SET status = :status, verifikasiOleh = :verifikator, " +
            "catatanAdmin = :catatanAdmin WHERE id = :id"
    )
    suspend fun updateKirimanStatus(id: Int, status: String, verifikator: String, catatanAdmin: String)

    @Query(
        "UPDATE kiriman_uang SET status = 'Diterima', sudahMasukRekening = 1, " +
            "tanggalKonfirmasi = :tanggal, verifikasiOleh = :verifikator, catatanAdmin = :catatanAdmin WHERE id = :id"
    )
    suspend fun confirmKirimanMasukRekening(id: Int, tanggal: String, verifikator: String, catatanAdmin: String)

    @Query("DELETE FROM kiriman_uang WHERE id = :id")
    suspend fun deleteKirimanUang(id: Int)

    // Rekening Pesantren
    @Query("SELECT * FROM rekening_pesantren ORDER BY isActive DESC, namaBank ASC")
    fun getAllRekening(): Flow<List<RekeningPesantren>>

    @Query("SELECT * FROM rekening_pesantren WHERE id = :id LIMIT 1")
    suspend fun findRekeningById(id: Int): RekeningPesantren?

    @Query("SELECT COUNT(*) FROM rekening_pesantren")
    suspend fun countRekening(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertRekening(item: RekeningPesantren)

    @Query(
        "UPDATE rekening_pesantren SET namaBank = :namaBank, nomorRekening = :nomorRekening, " +
            "atasNama = :atasNama, peruntukan = :peruntukan, catatan = :catatan WHERE id = :id"
    )
    suspend fun updateRekening(
        id: Int,
        namaBank: String,
        nomorRekening: String,
        atasNama: String,
        peruntukan: String,
        catatan: String
    )

    @Query("UPDATE rekening_pesantren SET isActive = :active WHERE id = :id")
    suspend fun setRekeningActive(id: Int, active: Boolean)

    @Query("UPDATE rekening_pesantren SET saldoTercatat = saldoTercatat + :delta WHERE id = :id")
    suspend fun addSaldoRekening(id: Int, delta: Long)

    @Query("DELETE FROM rekening_pesantren WHERE id = :id")
    suspend fun deleteRekening(id: Int)

    // Mutasi Rekening
    @Query("SELECT * FROM mutasi_rekening ORDER BY id DESC")
    fun getAllMutasi(): Flow<List<MutasiRekening>>

    @Query("SELECT * FROM mutasi_rekening WHERE statusCocok = 'Belum Cocok' ORDER BY id ASC")
    suspend fun getUnmatchedMutasi(): List<MutasiRekening>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertMutasi(item: MutasiRekening)

    @Query("UPDATE mutasi_rekening SET statusCocok = 'Otomatis Cocok', matchedKirimanNomor = :nomor WHERE id = :id")
    suspend fun markMutasiMatched(id: Int, nomor: String)

    @Query("DELETE FROM mutasi_rekening WHERE id = :id")
    suspend fun deleteMutasi(id: Int)

    // Double-entry Journal
    @Query("SELECT * FROM journal_entries ORDER BY tanggal DESC, id DESC")
    fun getAllJournalEntries(): Flow<List<JournalEntry>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertJournalEntry(entry: JournalEntry)

    @Query("DELETE FROM journal_entries WHERE id = :id")
    suspend fun deleteJournalEntry(id: Int)

    // Zakat
    @Query("SELECT * FROM zakat_receipts ORDER BY tanggal DESC, id DESC")
    fun getAllZakatReceipts(): Flow<List<ZakatReceipt>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertZakatReceipt(receipt: ZakatReceipt)

    @Query("DELETE FROM zakat_receipts WHERE id = :id")
    suspend fun deleteZakatReceipt(id: Int)

    @Query("SELECT * FROM mustahik ORDER BY nama ASC")
    fun getAllMustahik(): Flow<List<Mustahik>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertMustahik(mustahik: Mustahik)

    @Query("UPDATE mustahik SET isLayak = :layak WHERE id = :id")
    suspend fun updateMustahikEligibility(id: Int, layak: Boolean)

    @Query("DELETE FROM mustahik WHERE id = :id")
    suspend fun deleteMustahik(id: Int)

    @Query("SELECT * FROM zakat_distributions ORDER BY tanggal DESC, id DESC")
    fun getAllZakatDistributions(): Flow<List<ZakatDistribution>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertZakatDistribution(dist: ZakatDistribution)

    @Query("DELETE FROM zakat_distributions WHERE id = :id")
    suspend fun deleteZakatDistribution(id: Int)

    // Shodaqoh
    @Query("SELECT * FROM shodaqoh_receipts ORDER BY tanggal DESC, id DESC")
    fun getAllShodaqohReceipts(): Flow<List<ShodaqohReceipt>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertShodaqohReceipt(receipt: ShodaqohReceipt)

    @Query("DELETE FROM shodaqoh_receipts WHERE id = :id")
    suspend fun deleteShodaqohReceipt(id: Int)

    // Dana Pembangunan
    @Query("SELECT * FROM development_projects ORDER BY id ASC")
    fun getAllDevelopmentProjects(): Flow<List<DevelopmentProject>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertDevelopmentProject(project: DevelopmentProject)

    @Query("UPDATE development_projects SET progresFisikPersen = :progress, status = :status WHERE id = :id")
    suspend fun updateProjectProgress(id: Int, progress: Int, status: String)

    @Query("SELECT * FROM development_donations ORDER BY tanggal DESC, id DESC")
    fun getAllDevelopmentDonations(): Flow<List<DevelopmentDonation>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertDevelopmentDonation(donation: DevelopmentDonation)

    @Query("SELECT * FROM development_expenses ORDER BY tanggal DESC, id DESC")
    fun getAllDevelopmentExpenses(): Flow<List<DevelopmentExpense>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertDevelopmentExpense(expense: DevelopmentExpense)

    @Query("UPDATE development_expenses SET disetujuiPimpinan = :approved WHERE id = :id")
    suspend fun approveDevelopmentExpense(id: Int, approved: Boolean)

    @Query("DELETE FROM development_projects WHERE id = :id")
    suspend fun deleteDevelopmentProject(id: Int)

    @Query("DELETE FROM development_donations WHERE id = :id")
    suspend fun deleteDevelopmentDonation(id: Int)

    @Query("DELETE FROM development_expenses WHERE id = :id")
    suspend fun deleteDevelopmentExpense(id: Int)
}
