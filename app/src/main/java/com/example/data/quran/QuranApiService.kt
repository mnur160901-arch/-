package com.example.data.quran

import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import okhttp3.OkHttpClient
import retrofit2.Retrofit
import retrofit2.converter.moshi.MoshiConverterFactory
import retrofit2.http.GET
import retrofit2.http.Path
import java.util.concurrent.TimeUnit

interface EquranApiService {
    @GET("surat")
    suspend fun getAllSurah(): SurahListResponse

    @GET("surat/{nomor}")
    suspend fun getSurahDetail(@Path("nomor") nomor: Int): SurahDetailResponse

    @GET("tafsir/{nomor}")
    suspend fun getSurahTafsir(@Path("nomor") nomor: Int): TafsirResponse
}

object QuranApiClient {
    private const val BASE_URL = "https://equran.id/api/v2/"

    private val moshi: Moshi = Moshi.Builder()
        .add(KotlinJsonAdapterFactory())
        .build()

    private val okHttp: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(20, TimeUnit.SECONDS)
        .build()

    val service: EquranApiService by lazy {
        Retrofit.Builder()
            .baseUrl(BASE_URL)
            .client(okHttp)
            .addConverterFactory(MoshiConverterFactory.create(moshi))
            .build()
            .create(EquranApiService::class.java)
    }

    // Minimal bundled offline fallback so user can read essential surahs without internet
    val offlineSurahList: List<SurahSummary> = listOf(
        SurahSummary(1, "الفاتحة", "Al-Fatihah", 7, "Mekah", "Pembukaan", "Surat pembuka Al-Qur'an dan Ummul Kitab."),
        SurahSummary(112, "الإخلاص", "Al-Ikhlas", 4, "Mekah", "Kemurnian Keesaan Allah", "Penegasan tauhid murni kepada Allah SWT."),
        SurahSummary(113, "الفلق", "Al-Falaq", 5, "Mekah", "Waktu Subuh", "Doa perlindungan dari segala kejahatan."),
        SurahSummary(114, "الناس", "An-Nas", 6, "Mekah", "Manusia", "Doa perlindungan kepada Tuhan manusia.")
    )

    fun offlineDetail(nomor: Int): SurahDetail? = when (nomor) {
        1 -> SurahDetail(
            nomor = 1, nama = "الفاتحة", namaLatin = "Al-Fatihah", jumlahAyat = 7,
            tempatTurun = "Mekah", arti = "Pembukaan",
            deskripsi = "Tersedia offline. Hubungkan internet untuk 114 surat lengkap, tafsir Kemenag, dan audio murottal.",
            ayat = listOf(
                QuranAyah(1, "بِسْمِ اللّٰهِ الرَّحْمٰنِ الرَّحِيْمِ", "Bismillāhir-raḥmānir-raḥīm(i).", "Dengan nama Allah Yang Maha Pengasih lagi Maha Penyayang."),
                QuranAyah(2, "اَلْحَمْدُ لِلّٰهِ رَبِّ الْعٰلَمِيْنَۙ", "Al-ḥamdu lillāhi rabbil-'ālamīn(a).", "Segala puji bagi Allah, Tuhan semesta alam."),
                QuranAyah(3, "الرَّحْمٰنِ الرَّحِيْمِۙ", "Ar-raḥmānir-raḥīm(i).", "Yang Maha Pengasih lagi Maha Penyayang,"),
                QuranAyah(4, "مٰلِكِ يَوْمِ الدِّيْنِۗ", "Māliki yaumid-dīn(i).", "Pemilik hari Pembalasan."),
                QuranAyah(5, "اِيَّاكَ نَعْبُدُ وَاِيَّاكَ نَسْتَعِيْنُۗ", "Iyyāka na'budu wa iyyāka nasta'īn(u).", "Hanya kepada Engkaulah kami menyembah dan hanya kepada Engkaulah kami mohon pertolongan."),
                QuranAyah(6, "اِهْدِنَا الصِّرَاطَ الْمُسْتَقِيْمَۙ", "Ihdinaṣ-ṣirāṭal-mustaqīm(a).", "Bimbinglah kami ke jalan yang lurus,"),
                QuranAyah(7, "صِرَاطَ الَّذِيْنَ اَنْعَمْتَ عَلَيْهِمْ ەۙ غَيْرِ الْمَغْضُوْبِ عَلَيْهِمْ وَلَا الضَّاۤلِّيْنَ ࣖ", "Ṣirāṭal-lażīna an'amta 'alaihim, gairil-magḍūbi 'alaihim wa laḍ-ḍāllīn(a).", "(yaitu) jalan orang-orang yang telah Engkau beri nikmat, bukan (jalan) mereka yang dimurkai dan bukan (pula jalan) orang-orang yang sesat.")
            )
        )
        112 -> SurahDetail(
            nomor = 112, nama = "الإخلاص", namaLatin = "Al-Ikhlas", jumlahAyat = 4,
            tempatTurun = "Mekah", arti = "Kemurnian Keesaan Allah",
            deskripsi = "Tersedia offline. Hubungkan internet untuk 114 surat lengkap, tafsir, dan audio murottal.",
            ayat = listOf(
                QuranAyah(1, "قُلْ هُوَ اللّٰهُ اَحَدٌۚ", "Qul huwallāhu aḥad(un).", "Katakanlah (Nabi Muhammad), 'Dialah Allah Yang Maha Esa.'"),
                QuranAyah(2, "اَللّٰهُ الصَّمَدُۚ", "Allāhuṣ-ṣamad(u).", "Allah tempat meminta segala sesuatu."),
                QuranAyah(3, "لَمْ يَلِدْ وَلَمْ يُوْلَدْۙ", "Lam yalid wa lam yūlad.", "Dia tidak beranak dan tidak pula diperanakkan,"),
                QuranAyah(4, "وَلَمْ يَكُنْ لَّهٗ كُفُوًا اَحَدٌ ࣖ", "Wa lam yakul lahū kufuwan aḥad(un).", "dan tidak ada sesuatu pun yang setara dengan-Nya.")
            )
        )
        113 -> SurahDetail(
            nomor = 113, nama = "الفلق", namaLatin = "Al-Falaq", jumlahAyat = 5,
            tempatTurun = "Mekah", arti = "Waktu Subuh",
            deskripsi = "Tersedia offline. Hubungkan internet untuk 114 surat lengkap, tafsir, dan audio murottal.",
            ayat = listOf(
                QuranAyah(1, "قُلْ اَعُوْذُ بِرَبِّ الْفَلَقِۙ", "Qul a'ūżu birabbil-falaq(i).", "Katakanlah (Nabi Muhammad), 'Aku berlindung kepada Tuhan yang (menjaga) fajar (subuh),'"),
                QuranAyah(2, "مِنْ شَرِّ مَا خَلَقَۙ", "Min syarri mā khalaq(a).", "dari kejahatan (makhluk yang) Dia ciptakan,"),
                QuranAyah(3, "وَمِنْ شَرِّ غَاسِقٍ اِذَا وَقَبَۙ", "Wa min syarri gāsiqin iżā waqab(a).", "dari kejahatan malam apabila telah gelap gulita,"),
                QuranAyah(4, "وَمِنْ شَرِّ النَّفّٰثٰتِ فِى الْعُقَدِۙ", "Wa min syarrin-naffāṡāti fil-'uqad(i).", "dari kejahatan perempuan-perempuan (penyihir) yang meniup pada buhul-buhul (talinya),"),
                QuranAyah(5, "وَمِنْ شَرِّ حَاسِدٍ اِذَا حَسَدَ ࣖ", "Wa min syarri ḥāsidin iżā ḥasad(a).", "dan dari kejahatan orang yang dengki apabila dia dengki.")
            )
        )
        114 -> SurahDetail(
            nomor = 114, nama = "الناس", namaLatin = "An-Nas", jumlahAyat = 6,
            tempatTurun = "Mekah", arti = "Manusia",
            deskripsi = "Tersedia offline. Hubungkan internet untuk 114 surat lengkap, tafsir, dan audio murottal.",
            ayat = listOf(
                QuranAyah(1, "قُلْ اَعُوْذُ بِرَبِّ النَّاسِۙ", "Qul a'ūżu birabbin-nās(i).", "Katakanlah (Nabi Muhammad), 'Aku berlindung kepada Tuhan manusia,'"),
                QuranAyah(2, "مَلِكِ النَّاسِۙ", "Malikin-nās(i).", "Raja manusia,"),
                QuranAyah(3, "اِلٰهِ النَّاسِۙ", "Ilāhin-nās(i).", "sembahan manusia,"),
                QuranAyah(4, "مِنْ شَرِّ الْوَسْوَاسِ ەۙ الْخَنَّاسِۖ", "Min syarril-waswāsil-khannās(i).", "dari kejahatan (setan) pembisik yang bersembunyi,"),
                QuranAyah(5, "الَّذِيْ يُوَسْوِسُ فِيْ صُدُوْرِ النَّاسِۙ", "Allażī yuwaswisu fī ṣudūrin-nās(i).", "yang membisikkan (kejahatan) ke dalam dada manusia,"),
                QuranAyah(6, "مِنَ الْجِنَّةِ وَالنَّاسِ ࣖ", "Minal-jinnati wan-nās(i).", "dari (golongan) jin dan manusia.")
            )
        )
        else -> null
    }
}
