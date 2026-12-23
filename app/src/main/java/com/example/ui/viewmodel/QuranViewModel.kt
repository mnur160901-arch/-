package com.example.ui.viewmodel

import android.app.Application
import android.media.AudioAttributes
import android.media.MediaPlayer
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.MyRimutApp
import com.example.data.local.QuranReaderPrefs
import com.example.data.quran.*
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch

data class AudioPlaybackState(
    val isPlaying: Boolean = false,
    val isBuffering: Boolean = false,
    val label: String = "",
    val currentUrl: String = ""
)

class QuranViewModel(application: Application) : AndroidViewModel(application) {
    private val app = application as MyRimutApp
    private val prefs = app.prefsManager
    private val api = QuranApiClient.service

    val readerPrefs: StateFlow<QuranReaderPrefs> = prefs.quranPrefs
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), QuranReaderPrefs())

    private val _surahList = MutableStateFlow<List<SurahSummary>>(emptyList())
    val surahList: StateFlow<List<SurahSummary>> = _surahList.asStateFlow()

    private val _isLoadingList = MutableStateFlow(false)
    val isLoadingList: StateFlow<Boolean> = _isLoadingList.asStateFlow()

    private val _isOfflineFallback = MutableStateFlow(false)
    val isOfflineFallback: StateFlow<Boolean> = _isOfflineFallback.asStateFlow()

    private val _selectedSurah = MutableStateFlow<SurahDetail?>(null)
    val selectedSurah: StateFlow<SurahDetail?> = _selectedSurah.asStateFlow()

    private val _isLoadingDetail = MutableStateFlow(false)
    val isLoadingDetail: StateFlow<Boolean> = _isLoadingDetail.asStateFlow()

    private val _tafsirItems = MutableStateFlow<List<TafsirItem>>(emptyList())
    val tafsirItems: StateFlow<List<TafsirItem>> = _tafsirItems.asStateFlow()

    private val _isLoadingTafsir = MutableStateFlow(false)
    val isLoadingTafsir: StateFlow<Boolean> = _isLoadingTafsir.asStateFlow()

    private val _audioState = MutableStateFlow(AudioPlaybackState())
    val audioState: StateFlow<AudioPlaybackState> = _audioState.asStateFlow()

    private val _errorNotice = MutableSharedFlow<String>(extraBufferCapacity = 4)
    val errorNotice: SharedFlow<String> = _errorNotice.asSharedFlow()

    private var mediaPlayer: MediaPlayer? = null

    init {
        loadSurahList()
    }

    fun loadSurahList() {
        viewModelScope.launch {
            _isLoadingList.value = true
            try {
                val res = api.getAllSurah()
                if (res.data.isNotEmpty()) {
                    _surahList.value = res.data
                    _isOfflineFallback.value = false
                } else {
                    _surahList.value = QuranApiClient.offlineSurahList
                    _isOfflineFallback.value = true
                }
            } catch (_: Exception) {
                _surahList.value = QuranApiClient.offlineSurahList
                _isOfflineFallback.value = true
            } finally {
                _isLoadingList.value = false
            }
        }
    }

    fun openSurah(nomor: Int) {
        viewModelScope.launch {
            _isLoadingDetail.value = true
            _tafsirItems.value = emptyList()
            try {
                val res = api.getSurahDetail(nomor)
                val detail = res.data
                if (detail != null) {
                    _selectedSurah.value = detail
                    _isOfflineFallback.value = false
                } else {
                    _selectedSurah.value = QuranApiClient.offlineDetail(nomor)
                    _isOfflineFallback.value = true
                }
            } catch (_: Exception) {
                val fallback = QuranApiClient.offlineDetail(nomor)
                if (fallback != null) {
                    _selectedSurah.value = fallback
                    _isOfflineFallback.value = true
                    _errorNotice.tryEmit("Mode offline: menampilkan surat tersimpan lokal.")
                } else {
                    _errorNotice.tryEmit("Koneksi internet diperlukan untuk memuat surat ini.")
                }
            } finally {
                _isLoadingDetail.value = false
            }
        }
    }

    fun closeSurah() {
        _selectedSurah.value = null
        _tafsirItems.value = emptyList()
    }

    fun loadTafsir(nomor: Int) {
        viewModelScope.launch {
            _isLoadingTafsir.value = true
            try {
                val res = api.getSurahTafsir(nomor)
                _tafsirItems.value = res.data?.tafsir.orEmpty()
                if (_tafsirItems.value.isEmpty()) {
                    _errorNotice.tryEmit("Tafsir belum tersedia untuk surat ini.")
                }
            } catch (_: Exception) {
                _errorNotice.tryEmit("Hubungkan internet untuk membaca Tafsir Kemenag RI.")
            } finally {
                _isLoadingTafsir.value = false
            }
        }
    }

    fun clearTafsir() {
        _tafsirItems.value = emptyList()
    }

    fun markLastRead(surahNomor: Int, surahName: String, ayatNomor: Int) {
        viewModelScope.launch {
            prefs.saveQuranLastRead(surahNomor, surahName, ayatNomor)
            _errorNotice.tryEmit("Terakhir dibaca disimpan: QS. $surahName ayat $ayatNomor")
        }
    }

    fun toggleBookmark(surahNomor: Int, surahName: String, ayatNomor: Int) {
        viewModelScope.launch {
            val current = readerPrefs.value.bookmarkList().toMutableList()
            val existing = current.indexOfFirst { it.surahNomor == surahNomor && it.ayatNomor == ayatNomor }
            val added = if (existing >= 0) {
                current.removeAt(existing)
                false
            } else {
                current.add(0, QuranBookmarkItem(surahNomor, ayatNomor, surahName))
                true
            }
            prefs.saveQuranBookmarksRaw(current.joinToString("|") { it.encode() })
            _errorNotice.tryEmit(if (added) "Ayat ditambahkan ke penanda." else "Penanda ayat dihapus.")
        }
    }

    fun updateDisplaySettings(qariId: String, fontSp: Int, showLatin: Boolean, showTranslation: Boolean) {
        viewModelScope.launch {
            prefs.saveQuranDisplay(qariId, fontSp, showLatin, showTranslation)
        }
    }

    fun playAudio(url: String?, label: String) {
        if (url.isNullOrBlank()) {
            _errorNotice.tryEmit("Audio murottal memerlukan koneksi internet.")
            return
        }
        val current = _audioState.value
        if (current.currentUrl == url && mediaPlayer != null) {
            togglePause()
            return
        }
        stopAudio()
        _audioState.value = AudioPlaybackState(isPlaying = false, isBuffering = true, label = label, currentUrl = url)
        try {
            val mp = MediaPlayer().apply {
                setAudioAttributes(
                    AudioAttributes.Builder()
                        .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                        .setUsage(AudioAttributes.USAGE_MEDIA)
                        .build()
                )
                setDataSource(url)
                setOnPreparedListener {
                    it.start()
                    _audioState.value = AudioPlaybackState(isPlaying = true, isBuffering = false, label = label, currentUrl = url)
                }
                setOnCompletionListener {
                    _audioState.value = AudioPlaybackState()
                }
                setOnErrorListener { _, _, _ ->
                    _audioState.value = AudioPlaybackState()
                    _errorNotice.tryEmit("Gagal memutar audio murottal.")
                    true
                }
                prepareAsync()
            }
            mediaPlayer = mp
        } catch (_: Exception) {
            _audioState.value = AudioPlaybackState()
            _errorNotice.tryEmit("Audio tidak dapat diputar.")
        }
    }

    fun togglePause() {
        val mp = mediaPlayer ?: return
        if (mp.isPlaying) {
            mp.pause()
            _audioState.value = _audioState.value.copy(isPlaying = false)
        } else {
            mp.start()
            _audioState.value = _audioState.value.copy(isPlaying = true)
        }
    }

    fun stopAudio() {
        try {
            mediaPlayer?.stop()
        } catch (_: Exception) {}
        try {
            mediaPlayer?.release()
        } catch (_: Exception) {}
        mediaPlayer = null
        _audioState.value = AudioPlaybackState()
    }

    override fun onCleared() {
        super.onCleared()
        stopAudio()
    }
}
