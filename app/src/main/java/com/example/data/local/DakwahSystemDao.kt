package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.example.data.model.AuditLog
import com.example.data.model.DailyQuote
import com.example.data.model.IslamicArticle
import com.example.data.model.IslamicMedia
import com.example.data.model.Kegiatan
import com.example.data.model.Pengumuman
import com.example.data.model.UserAccount
import kotlinx.coroutines.flow.Flow

@Dao
interface DakwahSystemDao {
    // Users
    @Query("SELECT * FROM users ORDER BY id ASC")
    fun getAllUsers(): Flow<List<UserAccount>>

    @Query("SELECT * FROM users WHERE (username = :identifier OR email = :identifier) LIMIT 1")
    suspend fun findUserByIdentifier(identifier: String): UserAccount?

    @Query("SELECT * FROM users WHERE id = :id LIMIT 1")
    suspend fun findUserById(id: Int): UserAccount?

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertUser(user: UserAccount): Long

    @Update
    suspend fun updateUser(user: UserAccount)

    @Query("UPDATE users SET lastLoginAt = :timestamp WHERE id = :id")
    suspend fun updateLastLogin(id: Int, timestamp: String)

    @Query("DELETE FROM users WHERE id = :id")
    suspend fun deleteUser(id: Int)

    // Daily Quotes
    @Query("SELECT * FROM daily_quotes ORDER BY tanggal DESC, id DESC")
    fun getAllQuotes(): Flow<List<DailyQuote>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertQuote(quote: DailyQuote)

    @Query("UPDATE daily_quotes SET isFavorite = :fav WHERE id = :id")
    suspend fun toggleQuoteFavorite(id: Int, fav: Boolean)

    @Query("DELETE FROM daily_quotes WHERE id = :id")
    suspend fun deleteQuote(id: Int)

    // Islamic Articles
    @Query("SELECT * FROM islamic_articles ORDER BY tanggalPublikasi DESC, id DESC")
    fun getAllArticles(): Flow<List<IslamicArticle>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertArticle(article: IslamicArticle)

    @Query("UPDATE islamic_articles SET isFavorite = :fav WHERE id = :id")
    suspend fun toggleArticleFavorite(id: Int, fav: Boolean)

    @Query("DELETE FROM islamic_articles WHERE id = :id")
    suspend fun deleteArticle(id: Int)

    // Islamic Audio/Video Media
    @Query("SELECT * FROM islamic_media ORDER BY tanggalPublikasi DESC, id DESC")
    fun getAllMedia(): Flow<List<IslamicMedia>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertMedia(media: IslamicMedia)

    @Query("UPDATE islamic_media SET isFavorite = :fav WHERE id = :id")
    suspend fun toggleMediaFavorite(id: Int, fav: Boolean)

    @Query("DELETE FROM islamic_media WHERE id = :id")
    suspend fun deleteMedia(id: Int)

    // Kegiatan
    @Query("SELECT * FROM kegiatan ORDER BY tanggal DESC, id DESC")
    fun getAllKegiatan(): Flow<List<Kegiatan>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertKegiatan(kegiatan: Kegiatan)

    @Query("UPDATE kegiatan SET status = :status WHERE id = :id")
    suspend fun updateKegiatanStatus(id: Int, status: String)

    @Query("DELETE FROM kegiatan WHERE id = :id")
    suspend fun deleteKegiatan(id: Int)

    // Pengumuman
    @Query("SELECT * FROM pengumuman ORDER BY tanggal DESC, id DESC")
    fun getAllPengumuman(): Flow<List<Pengumuman>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertPengumuman(pengumuman: Pengumuman)

    @Query("DELETE FROM pengumuman WHERE id = :id")
    suspend fun deletePengumuman(id: Int)

    // Audit Logs
    @Query("SELECT * FROM audit_logs ORDER BY id DESC LIMIT 120")
    fun getRecentAuditLogs(): Flow<List<AuditLog>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAuditLog(log: AuditLog)
}
