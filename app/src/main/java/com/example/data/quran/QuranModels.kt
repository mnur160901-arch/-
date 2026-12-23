package com.example.data.quran

data class SurahListResponse(
    val code: Int = 200,
    val message: String = "",
    val data: List<SurahSummary> = emptyList()
)

data class SurahSummary(
    val nomor: Int,
    val nama: String,
    val namaLatin: String,
    val jumlahAyat: Int,
    val tempatTurun: String,
    val arti: String,
    val deskripsi: String = "",
    val audioFull: Map<String, String> = emptyMap()
)

data class SurahDetailResponse(
    val code: Int = 200,
    val message: String = "",
    val data: SurahDetail? = null
)

data class SurahDetail(
    val nomor: Int,
    val nama: String,
    val namaLatin: String,
    val jumlahAyat: Int,
    val tempatTurun: String,
    val arti: String,
    val deskripsi: String = "",
    val audioFull: Map<String, String> = emptyMap(),
    val ayat: List<QuranAyah> = emptyList()
)

data class QuranAyah(
    val nomorAyat: Int,
    val teksArab: String,
    val teksLatin: String,
    val teksIndonesia: String,
    val audio: Map<String, String> = emptyMap()
)

data class TafsirResponse(
    val code: Int = 200,
    val message: String = "",
    val data: TafsirData? = null
)

data class TafsirData(
    val nomor: Int,
    val namaLatin: String,
    val tafsir: List<TafsirItem> = emptyList()
)

data class TafsirItem(
    val ayat: Int,
    val teks: String
)

data class QariOption(val id: String, val name: String)

object QuranQariCatalog {
    val list: List<QariOption> = listOf(
        QariOption("05", "Misyari Rasyid Al-Afasi"),
        QariOption("03", "Abdurrahman As-Sudais"),
        QariOption("01", "Abdullah Al-Juhany"),
        QariOption("02", "Abdul Muhsin Al-Qasim"),
        QariOption("04", "Ibrahim Al-Dossari"),
        QariOption("06", "Yasser Al-Dosari")
    )
}

data class QuranBookmarkItem(
    val surahNomor: Int,
    val ayatNomor: Int,
    val surahName: String
) {
    fun encode(): String = "$surahNomor:$ayatNomor:$surahName"

    companion object {
        fun decode(raw: String): QuranBookmarkItem? {
            val parts = raw.split(":", limit = 3)
            if (parts.size < 3) return null
            val s = parts[0].toIntOrNull() ?: return null
            val a = parts[1].toIntOrNull() ?: return null
            return QuranBookmarkItem(s, a, parts[2])
        }
    }
}
