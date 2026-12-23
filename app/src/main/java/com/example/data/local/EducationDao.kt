package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.example.data.model.Absensi
import com.example.data.model.Alumni
import com.example.data.model.HafalanKitab
import com.example.data.model.Kitab
import com.example.data.model.MateriKajian
import com.example.data.model.Pembinaan
import com.example.data.model.PenilaianSantri
import com.example.data.model.Perizinan
import com.example.data.model.Santri
import com.example.data.model.Ustaz
import kotlinx.coroutines.flow.Flow

@Dao
interface EducationDao {
    // Santri
    @Query("SELECT * FROM santri ORDER BY namaLengkap ASC")
    fun getAllSantri(): Flow<List<Santri>>

    @Query("SELECT * FROM santri WHERE status = 'Aktif' ORDER BY namaLengkap ASC")
    suspend fun getActiveSantriList(): List<Santri>

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertSantri(santri: Santri): Long

    @Update
    suspend fun updateSantri(santri: Santri)

    @Query("UPDATE santri SET status = 'Tidak Aktif' WHERE id = :id")
    suspend fun deactivateSantri(id: Int)

    @Query("DELETE FROM santri WHERE id = :id")
    suspend fun deleteSantri(id: Int)

    // Ustaz
    @Query("SELECT * FROM ustaz ORDER BY namaLengkap ASC")
    fun getAllUstaz(): Flow<List<Ustaz>>

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertUstaz(ustaz: Ustaz): Long

    @Update
    suspend fun updateUstaz(ustaz: Ustaz)

    @Query("UPDATE ustaz SET isActive = :active WHERE id = :id")
    suspend fun setUstazActive(id: Int, active: Boolean)

    @Query("DELETE FROM ustaz WHERE id = :id")
    suspend fun deleteUstaz(id: Int)

    // Absensi (unique index on santriId, tanggal, sesi prevents duplicate!)
    @Query("SELECT * FROM absensi ORDER BY tanggal DESC, id DESC")
    fun getAllAbsensi(): Flow<List<Absensi>>

    @Query("SELECT COUNT(*) FROM absensi WHERE santriId = :santriId AND tanggal = :tanggal AND sesi = :sesi")
    suspend fun countAbsensiDuplicate(santriId: Int, tanggal: String, sesi: String): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAbsensi(absensi: Absensi)

    @Query("DELETE FROM absensi WHERE id = :id")
    suspend fun deleteAbsensi(id: Int)

    // Perizinan
    @Query("SELECT * FROM perizinan ORDER BY id DESC")
    fun getAllPerizinan(): Flow<List<Perizinan>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertPerizinan(perizinan: Perizinan)

    @Query("UPDATE perizinan SET status = :status, petugasPemberi = :petugas WHERE id = :id")
    suspend fun updatePerizinanStatus(id: Int, status: String, petugas: String)

    @Query("DELETE FROM perizinan WHERE id = :id")
    suspend fun deletePerizinan(id: Int)

    // Pembinaan
    @Query("SELECT * FROM pembinaan ORDER BY tanggal DESC, id DESC")
    fun getAllPembinaan(): Flow<List<Pembinaan>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertPembinaan(pembinaan: Pembinaan)

    @Query("UPDATE pembinaan SET statusPenyelesaian = :status, tindakLanjut = :tindakLanjut WHERE id = :id")
    suspend fun updatePembinaanStatus(id: Int, status: String, tindakLanjut: String)

    @Query("DELETE FROM pembinaan WHERE id = :id")
    suspend fun deletePembinaan(id: Int)

    // Kajian Kitab Kuning
    @Query("SELECT * FROM kitab ORDER BY bidang ASC, namaKitab ASC")
    fun getAllKitab(): Flow<List<Kitab>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertKitab(kitab: Kitab)

    @Update
    suspend fun updateKitab(kitab: Kitab)

    @Query("DELETE FROM kitab WHERE id = :id")
    suspend fun deleteKitab(id: Int)

    @Query("SELECT * FROM materi_kajian ORDER BY tanggal DESC, id DESC")
    fun getAllMateriKajian(): Flow<List<MateriKajian>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertMateriKajian(materi: MateriKajian)

    @Query("DELETE FROM materi_kajian WHERE id = :id")
    suspend fun deleteMateriKajian(id: Int)

    @Query("SELECT * FROM hafalan_kitab ORDER BY tanggalSetoran DESC, id DESC")
    fun getAllHafalanKitab(): Flow<List<HafalanKitab>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertHafalanKitab(hafalan: HafalanKitab)

    @Update
    suspend fun updateHafalanKitab(hafalan: HafalanKitab)

    @Query("DELETE FROM hafalan_kitab WHERE id = :id")
    suspend fun deleteHafalanKitab(id: Int)

    @Query("UPDATE santri SET status = 'Alumni' WHERE id = :id")
    suspend fun markSantriAsAlumni(id: Int)

    // Alumni
    @Query("SELECT * FROM alumni ORDER BY tahunLulus DESC, namaLengkap ASC")
    fun getAllAlumni(): Flow<List<Alumni>>

    @Query("SELECT COUNT(*) FROM alumni")
    suspend fun countAlumni(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAlumni(alumni: Alumni): Long

    @Update
    suspend fun updateAlumni(alumni: Alumni)

    @Query("DELETE FROM alumni WHERE id = :id")
    suspend fun deleteAlumni(id: Int)

    // Penilaian Santri Binaan
    @Query("SELECT * FROM penilaian_santri ORDER BY tanggal DESC, id DESC")
    fun getAllPenilaianSantri(): Flow<List<PenilaianSantri>>

    @Query("SELECT COUNT(*) FROM penilaian_santri")
    suspend fun countPenilaianSantri(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertPenilaianSantri(item: PenilaianSantri)

    @Update
    suspend fun updatePenilaianSantri(item: PenilaianSantri)

    @Query("DELETE FROM penilaian_santri WHERE id = :id")
    suspend fun deletePenilaianSantri(id: Int)
}
