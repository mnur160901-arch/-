package com.example.ui.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.MyRimutApp
import com.example.data.cloud.*
import com.example.data.local.AppConfigPrefs
import com.example.data.local.PersonalPrayerSettings
import com.example.data.model.*
import com.example.data.prayer.OnlineTimeAndPrayerService
import com.example.receiver.AdzanAlarmReceiver
import com.example.util.Formatters
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch

data class ReceiptPreviewData(
    val title: String,
    val nomorKuitansi: String,
    val namaPihak: String,
    val tanggal: String,
    val nominal: Long,
    val tujuan: String,
    val metode: String,
    val petugas: String,
    val note: String = ""
)

@OptIn(ExperimentalCoroutinesApi::class)
class MainViewModel(application: Application) : AndroidViewModel(application) {
    private val app = application as MyRimutApp
    private val repo = app.repository
    private val cloudRepo = app.cloudRepository
    private val prefs = app.prefsManager

    private val _cloudProfile = MutableStateFlow<CloudUserProfile?>(null)
    val cloudProfile: StateFlow<CloudUserProfile?> = _cloudProfile.asStateFlow()

    private val _cloudUsers = MutableStateFlow<List<CloudUserProfile>>(emptyList())
    val cloudUsers: StateFlow<List<CloudUserProfile>> = _cloudUsers.asStateFlow()

    private val _cloudAlumni = MutableStateFlow<List<CloudAlumniProfile>>(emptyList())
    val cloudAlumni: StateFlow<List<CloudAlumniProfile>> = _cloudAlumni.asStateFlow()

    private val _cloudUstaz = MutableStateFlow<List<CloudUstazProfile>>(emptyList())
    val cloudUstaz: StateFlow<List<CloudUstazProfile>> = _cloudUstaz.asStateFlow()

    private val _cloudSantriLookups = MutableStateFlow<List<SantriLookup>>(emptyList())
    val cloudSantriLookups: StateFlow<List<SantriLookup>> = _cloudSantriLookups.asStateFlow()

    private val _cloudAuditLogs = MutableStateFlow<List<CloudAuditLog>>(emptyList())
    val cloudAuditLogs: StateFlow<List<CloudAuditLog>> = _cloudAuditLogs.asStateFlow()

    private val _cloudAppMeta = MutableStateFlow<AppMetaConfig?>(null)
    val cloudAppMeta: StateFlow<AppMetaConfig?> = _cloudAppMeta.asStateFlow()

    private val _isSyncingCloud = MutableStateFlow(false)
    val isSyncingCloud: StateFlow<Boolean> = _isSyncingCloud.asStateFlow()

    private val _isSyncingTimePrayer = MutableStateFlow(false)
    val isSyncingTimePrayer: StateFlow<Boolean> = _isSyncingTimePrayer.asStateFlow()

    private var cloudListenersJob: Job? = null
    private var attachedCloudUid: String = ""

    private val _currentUser = MutableStateFlow<UserAccount?>(null)
    val currentUser: StateFlow<UserAccount?> = _currentUser.asStateFlow()

    val currentRole: StateFlow<UserRole> = _currentUser.map {
        UserRole.fromCode(it?.roleCode ?: UserRole.WALI_SANTRI.code)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), UserRole.WALI_SANTRI)

    private val _authError = MutableStateFlow<String?>(null)
    val authError: StateFlow<String?> = _authError.asStateFlow()

    private val _isLoggingIn = MutableStateFlow(false)
    val isLoggingIn: StateFlow<Boolean> = _isLoggingIn.asStateFlow()

    private val _messageEvent = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val messageEvent: SharedFlow<String> = _messageEvent.asSharedFlow()

    private val _receiptDialog = MutableStateFlow<ReceiptPreviewData?>(null)
    val receiptDialog: StateFlow<ReceiptPreviewData?> = _receiptDialog.asStateFlow()

    val appConfig: StateFlow<AppConfigPrefs> = prefs.appConfig
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), AppConfigPrefs())

    val prayerSettings: StateFlow<PersonalPrayerSettings> = _currentUser
        .flatMapLatest { user -> prefs.observePrayerSettings(user?.id ?: 0) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), PersonalPrayerSettings())

    // Database StateFlows
    val users: StateFlow<List<UserAccount>> = repo.users.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val santriList: StateFlow<List<Santri>> = repo.santri.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val ustazList: StateFlow<List<Ustaz>> = repo.ustaz.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val absensiList: StateFlow<List<Absensi>> = repo.absensi.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val perizinanList: StateFlow<List<Perizinan>> = repo.perizinan.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val pembinaanList: StateFlow<List<Pembinaan>> = repo.pembinaan.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val kitabList: StateFlow<List<Kitab>> = repo.kitab.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val materiList: StateFlow<List<MateriKajian>> = repo.materiKajian.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val hafalanList: StateFlow<List<HafalanKitab>> = repo.hafalanKitab.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val transactions: StateFlow<List<FinanceTransaction>> = repo.transactions.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val bills: StateFlow<List<StudentBill>> = repo.bills.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val journals: StateFlow<List<JournalEntry>> = repo.journals.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val zakatReceipts: StateFlow<List<ZakatReceipt>> = repo.zakatReceipts.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val mustahikList: StateFlow<List<Mustahik>> = repo.mustahik.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val zakatDistributions: StateFlow<List<ZakatDistribution>> = repo.zakatDistributions.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val shodaqohReceipts: StateFlow<List<ShodaqohReceipt>> = repo.shodaqohReceipts.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val devProjects: StateFlow<List<DevelopmentProject>> = repo.devProjects.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val devDonations: StateFlow<List<DevelopmentDonation>> = repo.devDonations.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val devExpenses: StateFlow<List<DevelopmentExpense>> = repo.devExpenses.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val quotes: StateFlow<List<DailyQuote>> = repo.quotes.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val articles: StateFlow<List<IslamicArticle>> = repo.articles.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val mediaList: StateFlow<List<IslamicMedia>> = repo.media.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val kegiatanList: StateFlow<List<Kegiatan>> = repo.kegiatan.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val pengumumanList: StateFlow<List<Pengumuman>> = repo.pengumuman.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val auditLogs: StateFlow<List<AuditLog>> = repo.auditLogs.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val kirimanUangList: StateFlow<List<KirimanUang>> = repo.kirimanUang.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val rekeningList: StateFlow<List<RekeningPesantren>> = repo.rekeningPesantren.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val mutasiList: StateFlow<List<MutasiRekening>> = repo.mutasiRekening.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val alumniList: StateFlow<List<Alumni>> = repo.alumni.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val penilaianList: StateFlow<List<PenilaianSantri>> = repo.penilaianSantri.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    // Offline demo init disabled when cloud auth gate is active; session attached via attachCloudSession.
    init {
        viewModelScope.launch {
            val savedOffset = prefs.googleTimeOffsetMs.first()
            Formatters.setServerTimeOffsetMs(savedOffset)
            // Automatically synchronize Google time, Hijri date, and online prayer times on launch
            val currentSettings = prefs.observePrayerSettings(_currentUser.value?.id ?: 0).first()
            syncOnlineTimeAndPrayer(silent = true, overrideSettings = currentSettings)
        }
    }

    fun showMessage(msg: String) {
        _messageEvent.tryEmit(msg)
    }

    fun showReceipt(data: ReceiptPreviewData) {
        _receiptDialog.value = data
    }

    fun dismissReceipt() {
        _receiptDialog.value = null
    }

    fun clearAuthError() {
        _authError.value = null
    }

    fun login(identifier: String, password: String) {
        if (identifier.isBlank() || password.isBlank()) {
            _authError.value = "Masukkan email/username dan password."
            return
        }
        viewModelScope.launch {
            _isLoggingIn.value = true
            _authError.value = null
            repo.authenticate(identifier, password)
                .onSuccess { user ->
                    _currentUser.value = user
                    prefs.setActiveUserId(user.id)
                    showMessage("Selamat datang, ${user.fullName}")
                }
                .onFailure { err ->
                    _authError.value = err.message ?: "Gagal masuk."
                }
            _isLoggingIn.value = false
        }
    }

    fun attachCloudSession(firebaseUser: FirebaseUser, profile: CloudUserProfile) {
        val uid = firebaseUser.uid
        if (uid.isBlank()) return
        val prevProfile = _cloudProfile.value
        _cloudProfile.value = profile

        if (attachedCloudUid != uid || prevProfile != profile || _currentUser.value == null) {
            viewModelScope.launch {
                val lookups = if (profile.roleCode == UserRole.WALI_SANTRI.code && profile.linkedSantriNis.isNotBlank()) {
                    cloudRepo.fetchSantriLookupsByNis(profile.linkedSantriNis).getOrDefault(emptyList())
                } else emptyList()
                val syncedLocal = repo.syncCloudUserToLocal(profile, lookups)
                _currentUser.value = syncedLocal
                prefs.setActiveUserId(syncedLocal.id)
            }
        }

        if (attachedCloudUid == uid && prevProfile?.roleCode == profile.roleCode && cloudListenersJob?.isActive == true) return
        attachedCloudUid = uid
        cloudListenersJob?.cancel()
        cloudListenersJob = viewModelScope.launch {
            // Observe alumni directory (safe non-PII query matching visibility == ALUMNI_NETWORK)
            launch {
                cloudRepo.observeAlumniDirectory(uid)
                    .catch { error ->
                        val fsErr = generateSequence(error) { it.cause }
                            .filterIsInstance<FirebaseFirestoreException>().firstOrNull()
                        if (fsErr == null && error is CancellationException) throw error
                    }
                    .collect { items ->
                        _cloudAlumni.value = items
                        repo.syncCloudAlumniListToLocal(items)
                    }
            }
            // Observe Ustaz directory synced across all shared devices
            launch {
                cloudRepo.observeUstazDirectory(uid)
                    .catch { error ->
                        val fsErr = generateSequence(error) { it.cause }
                            .filterIsInstance<FirebaseFirestoreException>().firstOrNull()
                        if (fsErr == null && error is CancellationException) throw error
                    }
                    .collect { items ->
                        _cloudUstaz.value = items
                        repo.syncCloudUstazListToLocal(items)
                    }
            }
            // Observe developer / AI Studio sync metadata
            launch {
                cloudRepo.observeAppMeta(uid)
                    .catch { error ->
                        val fsErr = generateSequence(error) { it.cause }
                            .filterIsInstance<FirebaseFirestoreException>().firstOrNull()
                        if (fsErr == null && error is CancellationException) throw error
                    }
                    .collect { _cloudAppMeta.value = it }
            }
            // Super Admin, approved Admin Terpadu, and approved Pimpinan (read-only) live stats, Santri sync & cloud audit logs
            val isStaffAdmin = cloudRepo.isBootstrapSuperAdmin(firebaseUser) ||
                profile.roleCode == UserRole.ADMIN.code ||
                profile.roleCode == UserRole.SUPER_ADMIN.code
            val isPimpinanApproved = profile.roleCode == UserRole.PIMPINAN.code &&
                profile.status == AccountStatus.APPROVED
            if (isStaffAdmin || isPimpinanApproved) {
                launch {
                    cloudRepo.observeAllUsersForSuperAdmin(uid)
                        .catch { error ->
                            val fsErr = generateSequence(error) { it.cause }
                                .filterIsInstance<FirebaseFirestoreException>().firstOrNull()
                            if (fsErr == null && error is CancellationException) throw error
                            showMessage("Gagal memuat daftar akun online: ${(fsErr ?: error).message}")
                        }
                        .collect { _cloudUsers.value = it }
                }
                launch {
                    cloudRepo.observeCloudAuditLogs(uid)
                        .catch { error ->
                            val fsErr = generateSequence(error) { it.cause }
                                .filterIsInstance<FirebaseFirestoreException>().firstOrNull()
                            if (fsErr == null && error is CancellationException) throw error
                        }
                        .collect { _cloudAuditLogs.value = it }
                }
                launch {
                    cloudRepo.observeAllSantriLookups(uid)
                        .catch { error ->
                            val fsErr = generateSequence(error) { it.cause }
                                .filterIsInstance<FirebaseFirestoreException>().firstOrNull()
                            if (fsErr == null && error is CancellationException) throw error
                        }
                        .collect { items ->
                            _cloudSantriLookups.value = items
                            repo.syncCloudSantriLookupsToLocal(items)
                        }
                }
            }
        }
    }

    fun approveCloudAccount(target: CloudUserProfile, roleOverride: UserRole? = null, note: String = "") {
        val actorRole = currentRole.value
        val actorName = _currentUser.value?.fullName.orEmpty()
        val finalRole = roleOverride ?: UserRole.fromCode(target.roleCode)
        if (!RoleAccess.canManageUsers(actorRole)) {
            showMessage("Hanya Super Admin dan Admin Terpadu yang dapat menyetujui akun.")
            return
        }
        if (!RoleAccess.canPromoteAdmin(actorRole) && (target.roleCode in setOf(UserRole.ADMIN.code, UserRole.SUPER_ADMIN.code) || finalRole in setOf(UserRole.ADMIN, UserRole.SUPER_ADMIN))) {
            showMessage("Hanya Super Admin yang dapat menyetujui peran Admin.")
            return
        }
        viewModelScope.launch {
            cloudRepo.approveOrRejectAccount(
                target = target,
                approve = true,
                actorRole = actorRole,
                actorName = actorName,
                roleOverride = roleOverride,
                note = note
            ).onSuccess {
                val msg = if (finalRole == UserRole.USTAZ) {
                    "Ustaz ${target.fullName} disetujui & otomatis masuk ke Data Ustaz."
                } else {
                    "Akun ${target.fullName} disetujui sebagai ${finalRole.label}."
                }
                showMessage(msg)
            }.onFailure { showMessage("Gagal menyetujui akun: ${it.message}") }
        }
    }

    fun rejectCloudAccount(target: CloudUserProfile, reason: String) {
        val actorRole = currentRole.value
        val actorName = _currentUser.value?.fullName.orEmpty()
        if (!RoleAccess.canManageUsers(actorRole)) {
            showMessage("Hanya Super Admin dan Admin Terpadu yang dapat menolak akun.")
            return
        }
        if (!RoleAccess.canPromoteAdmin(actorRole) && target.roleCode in setOf(UserRole.ADMIN.code, UserRole.SUPER_ADMIN.code)) {
            showMessage("Hanya Super Admin yang dapat mengelola akun Admin.")
            return
        }
        viewModelScope.launch {
            cloudRepo.approveOrRejectAccount(
                target = target,
                approve = false,
                actorRole = actorRole,
                actorName = actorName,
                note = reason
            )
                .onSuccess { showMessage("Akun ${target.fullName} ditolak.") }
                .onFailure { showMessage("Gagal menolak akun: ${it.message}") }
        }
    }

    fun syncSantriLookupsToCloud() {
        viewModelScope.launch {
            _isSyncingCloud.value = true
            val list = santriList.value.ifEmpty { repo.santri.first() }
            cloudRepo.syncSantriLookupsToCloud(list)
                .onSuccess { count -> showMessage("$count data santri tersinkron ke cloud untuk pencocokan Wali Santri.") }
                .onFailure { showMessage("Gagal sinkron santri ke cloud: ${it.message}") }
            _isSyncingCloud.value = false
        }
    }

    fun refreshWaliSantriLink(phoneInput: String, nisInput: String) {
        val profile = _cloudProfile.value ?: return
        viewModelScope.launch {
            _isSyncingCloud.value = true
            cloudRepo.lookupSantriForWali(phoneInput, nisInput)
                .onSuccess { (nisList, namesList) ->
                    val typedNis = nisInput.split(",").map { it.trim() }.filter { it.length >= 2 }
                    val mergedNis = (profile.linkedSantriNis.split(",").map { it.trim() }.filter { it.isNotBlank() } + nisList + typedNis)
                        .distinct().joinToString(",")
                    val mergedNames = (profile.linkedSantriNames.split(",").map { it.trim() }.filter { it.isNotBlank() } + namesList)
                        .distinct().joinToString(", ")
                    cloudRepo.updateOwnWaliLink(profile.fullName, phoneInput.ifBlank { profile.phone }, mergedNis, mergedNames)
                        .onSuccess {
                            val updatedProfile = profile.copy(
                                phone = phoneInput.ifBlank { profile.phone },
                                linkedSantriNis = mergedNis,
                                linkedSantriNames = mergedNames
                            )
                            val lookups = if (mergedNis.isNotBlank()) {
                                cloudRepo.fetchSantriLookupsByNis(mergedNis).getOrDefault(emptyList())
                            } else emptyList()
                            _cloudProfile.value = updatedProfile
                            _currentUser.value = repo.syncCloudUserToLocal(updatedProfile, lookups)
                            showMessage(
                                if (nisList.isNotEmpty()) "Tersinkron dengan ${namesList.joinToString(", ")}."
                                else "NIS tersimpan. Data anak akan otomatis tersinkron saat tersedia di cloud."
                            )
                        }
                        .onFailure { showMessage("Gagal menyimpan sinkronisasi: ${it.message}") }
                }
                .onFailure { showMessage("Gagal mencari data santri: ${it.message}") }
            _isSyncingCloud.value = false
        }
    }

    fun detachListenersBeforeSignOut() {
        cloudListenersJob?.cancel()
        cloudListenersJob = null
        attachedCloudUid = ""
        _cloudProfile.value = null
        _cloudUsers.value = emptyList()
        _cloudAlumni.value = emptyList()
        _cloudUstaz.value = emptyList()
        _cloudSantriLookups.value = emptyList()
        _cloudAuditLogs.value = emptyList()
        _cloudAppMeta.value = null
        _currentUser.value = null
        _authError.value = null
    }

    fun logout() {
        viewModelScope.launch {
            detachListenersBeforeSignOut()
            prefs.setActiveUserId(-1)
        }
    }

    // Filtered children for Wali Santri
    fun linkedSantriIdsForCurrent(): Set<Int> {
        val raw = _currentUser.value?.linkedSantriIds.orEmpty()
        return raw.split(",").mapNotNull { it.trim().toIntOrNull() }.toSet()
    }

    // Resolve current Ustaz record (matches linkedUstazName or fullName)
    fun currentUstazProfile(ustazAll: List<Ustaz>): Ustaz? {
        val u = _currentUser.value ?: return null
        val target = u.linkedUstazName.ifBlank { u.fullName }
        return ustazAll.firstOrNull {
            it.namaLengkap.equals(target, ignoreCase = true) ||
                it.namaLengkap.contains(target, ignoreCase = true) ||
                target.contains(it.namaLengkap, ignoreCase = true)
        }
    }

    // Returns Santri visible & manageable by current user role
    fun santriForCurrentRole(allSantri: List<Santri>, allUstaz: List<Ustaz>): List<Santri> {
        val role = currentRole.value
        return when (role) {
            UserRole.WALI_SANTRI -> {
                val ids = linkedSantriIdsForCurrent()
                allSantri.filter { it.id in ids }
            }
            UserRole.USTAZ -> {
                val uProfile = currentUstazProfile(allUstaz)
                val uName = _currentUser.value?.linkedUstazName?.ifBlank { _currentUser.value?.fullName.orEmpty() }.orEmpty()
                allSantri.filter { s ->
                    (uProfile != null && (s.ustazPengampuId == uProfile.id || s.kelompokKajian.equals(uProfile.kelompokKajian, ignoreCase = true))) ||
                        (uName.isNotBlank() && s.ustazPengampuNama.equals(uName, ignoreCase = true))
                }
            }
            UserRole.ALUMNI -> emptyList()
            else -> allSantri
        }
    }

    // Actions — Education
    fun addSantri(item: Santri) = runAction { actor ->
        repo.addSantri(actor, item).onSuccess {
            if (RoleAccess.canManageUsers(UserRole.fromCode(actor.roleCode))) {
                viewModelScope.launch { cloudRepo.upsertSingleSantriLookup(item) }
            }
        }.map { "Santri ${item.namaLengkap} ditambahkan & disinkronkan." }
    }
    fun updateSantri(item: Santri) = runAction { actor ->
        repo.updateSantri(actor, item).onSuccess {
            if (RoleAccess.canManageUsers(UserRole.fromCode(actor.roleCode))) {
                viewModelScope.launch { cloudRepo.upsertSingleSantriLookup(item) }
            }
        }.map { "Data santri diperbarui & disinkronkan." }
    }
    fun deactivateSantri(item: Santri) = runAction { actor ->
        repo.deactivateSantri(actor, item).onSuccess {
            if (RoleAccess.canManageUsers(UserRole.fromCode(actor.roleCode))) {
                viewModelScope.launch { cloudRepo.upsertSingleSantriLookup(item.copy(status = "Tidak Aktif")) }
            }
        }.map { "Status santri dinonaktifkan." }
    }
    fun graduateSantriToAlumni(santri: Santri, tahunLulus: String, pekerjaan: String, kota: String) = runAction { actor ->
        repo.graduateSantriToAlumni(actor, santri, tahunLulus, pekerjaan, kota)
            .map { "${santri.namaLengkap} berhasil diluluskan ke data Alumni." }
    }

    fun addUstaz(item: Ustaz) = runAction { actor ->
        repo.addUstaz(actor, item).onSuccess {
            if (RoleAccess.canManageUsers(UserRole.fromCode(actor.roleCode))) {
                viewModelScope.launch { cloudRepo.upsertUstazToCloud(item) }
            }
        }.map { "Data ustaz ditambahkan & disinkronkan." }
    }
    fun toggleUstazActive(item: Ustaz) = runAction { actor ->
        repo.toggleUstazActive(actor, item).onSuccess {
            if (RoleAccess.canManageUsers(UserRole.fromCode(actor.roleCode))) {
                viewModelScope.launch { cloudRepo.upsertUstazToCloud(item.copy(isActive = !item.isActive)) }
            }
        }.map { "Status ustaz diperbarui." }
    }

    fun recordAbsensi(santri: Santri, tanggal: String, sesi: String, status: String, catatan: String) = runAction { actor ->
        repo.recordAbsensi(
            actor,
            Absensi(
                santriId = santri.id, santriNama = santri.namaLengkap, nis = santri.nis,
                kelas = santri.kelas, kelompokKajian = santri.kelompokKajian,
                tanggal = tanggal, sesi = sesi, status = status, keterangan = catatan, pencatat = actor.fullName
            )
        ).map { "Absensi ${santri.namaLengkap} tercatat ($status)." }
    }

    fun addPerizinan(santri: Santri, tglKeluar: String, jamKeluar: String, tglKembali: String, jamKembali: String, alasan: String, pj: String) = runAction { actor ->
        repo.addPerizinan(
            actor,
            Perizinan(
                santriId = santri.id, santriNama = santri.namaLengkap, nis = santri.nis,
                tanggalPengajuan = Formatters.todayIso(), tanggalKeluar = tglKeluar, jamKeluar = jamKeluar,
                tanggalKembali = tglKembali, jamKembali = jamKembali, alasan = alasan, penanggungJawab = pj
            )
        ).map { "Pengajuan izin tersimpan." }
    }

    fun updatePerizinanStatus(item: Perizinan, newStatus: String) = runAction { actor ->
        repo.updatePerizinanStatus(actor, item, newStatus).map { "Status izin diperbarui: $newStatus." }
    }

    fun addPembinaan(santri: Santri, jenis: String, tingkat: String, kronologi: String, tindakan: String) = runAction { actor ->
        repo.addPembinaan(
            actor,
            Pembinaan(
                santriId = santri.id, santriNama = santri.namaLengkap,
                jenisPelanggaran = jenis, tingkat = tingkat, tanggal = Formatters.todayIso(),
                kronologi = kronologi, tindakan = tindakan, petugas = actor.fullName
            )
        ).map { "Catatan pembinaan disimpan." }
    }

    fun completePembinaan(item: Pembinaan, tindakLanjut: String) = runAction { actor ->
        repo.completePembinaan(actor, item, tindakLanjut).map { "Pembinaan ditandai selesai." }
    }

    // Kajian Kitab Kuning
    fun addKitab(
        nama: String,
        pengarang: String,
        bidang: String,
        tingkatan: String,
        ustaz: String,
        kelompok: String,
        jadwal: String,
        jenisPembelajaran: String = "Dikaji & Dihafal"
    ) = runAction { actor ->
        repo.addKitab(
            actor,
            Kitab(
                namaKitab = nama,
                pengarang = pengarang,
                bidang = bidang,
                tingkatan = tingkatan,
                ustazPengampu = ustaz,
                kelompokKajian = kelompok,
                jadwal = jadwal,
                jenisPembelajaran = jenisPembelajaran
            )
        ).map { "Kitab $nama ($jenisPembelajaran) ditambahkan." }
    }

    fun addMateri(kitab: Kitab, bab: String, judul: String, halaman: String, bait: String, ringkasan: String, progres: Int) = runAction { actor ->
        repo.addMateri(actor, MateriKajian(kitabId = kitab.id, kitabNama = kitab.namaKitab, bab = bab, judulMateri = judul, halaman = halaman, baitBagian = bait, tanggal = Formatters.todayIso(), ustazNama = actor.fullName, ringkasan = ringkasan, progresPersen = progres.coerceIn(0, 100)))
            .map { "Materi kajian disimpan." }
    }

    fun addHafalan(
        santri: Santri,
        kitab: Kitab,
        bab: String,
        target: String,
        hasil: String,
        kelancaran: Int,
        bacaan: Int,
        matan: Int,
        pemahaman: Int,
        menjelaskan: Int,
        status: String,
        catatan: String
    ) = runAction { actor ->
        val avg = (kelancaran + bacaan + matan + pemahaman + menjelaskan) / 5
        val predikat = Formatters.predikatNilai(avg)
        repo.addHafalan(
            actor,
            HafalanKitab(
                santriId = santri.id, santriNama = santri.namaLengkap, nis = santri.nis,
                kitabId = kitab.id, kitabNama = kitab.namaKitab, babBagian = bab,
                targetHafalan = target, hasilHafalan = hasil, tanggalSetoran = Formatters.todayIso(),
                ustazPemeriksa = actor.fullName, nilai = avg, catatan = catatan, status = status,
                kelancaran = kelancaran, ketepatanBacaan = bacaan, ketepatanMatan = matan,
                pemahaman = pemahaman, kemampuanMenjelaskan = menjelaskan, predikat = predikat
            )
        ).map { "Setoran hafalan tercatat • Nilai $avg ($predikat)." }
    }

    // Finance
    fun addOperationalTx(tipe: String, kategori: String, keterangan: String, nominal: Long, metode: String) = runAction { actor ->
        repo.addOperationalTx(actor, tipe, kategori, keterangan, nominal, metode).map { trxNo ->
            "Transaksi $trxNo tercatat di Kas Operasional."
        }
    }

    fun voidTransaction(tx: FinanceTransaction, reason: String) = runAction { actor ->
        repo.voidTransaction(actor, tx, reason).map { "Transaksi ${tx.nomorTransaksi} dibatalkan (audit tercatat)." }
    }

    fun generateBulkBills(
        judul: String,
        jenis: String,
        periode: String,
        nominal: Long,
        komponenBulanan: Long = 0,
        komponenUangMakan: Long = 0,
        komponenUangJajan: Long = 0
    ) = runAction { actor ->
        repo.generateBulkBills(actor, judul, jenis, periode, nominal, komponenBulanan, komponenUangMakan, komponenUangJajan).map { count ->
            "Berhasil membuat $count tagihan untuk santri aktif."
        }
    }

    fun createSingleBill(
        santri: Santri,
        judul: String,
        periode: String,
        komponenBulanan: Long,
        komponenUangMakan: Long,
        komponenUangJajan: Long
    ) = runAction { actor ->
        repo.createSingleBill(actor, santri, judul, periode, komponenBulanan, komponenUangMakan, komponenUangJajan)
            .map { "Tagihan bulanan ${santri.namaLengkap} dibuat." }
    }

    fun submitBillProof(bill: StudentBill, buktiUri: String, catatan: String) = runAction { actor ->
        repo.submitBillProof(actor, bill, buktiUri, catatan)
            .map { "Bukti pembayaran terkirim. Menunggu verifikasi Admin Terpadu." }
    }

    fun rejectBillProof(bill: StudentBill, alasan: String) = runAction { actor ->
        repo.rejectBillProof(actor, bill, alasan).map { "Bukti pembayaran ditolak." }
    }

    fun payBill(bill: StudentBill, amount: Long, metode: String) = runAction { actor ->
        repo.payStudentBill(actor, bill, amount, metode).map { trxNo ->
            showReceipt(
                ReceiptPreviewData(
                    title = "Kuitansi Pembayaran Santri",
                    nomorKuitansi = trxNo,
                    namaPihak = "${bill.santriNama} (${bill.nis})",
                    tanggal = Formatters.formatDateId(Formatters.todayIso()),
                    nominal = amount,
                    tujuan = bill.judulTagihan,
                    metode = metode,
                    petugas = actor.fullName
                )
            )
            "Pembayaran berhasil • Kuitansi $trxNo."
        }
    }

    // Zakat
    fun addZakatReceipt(nama: String, hp: String, kategoriUtama: String, jenis: String, bentuk: String, nominal: Long, metode: String, catatan: String) = runAction { actor ->
        val trxNo = Formatters.generateTrxNumber("ZKT")
        val today = Formatters.todayIso()
        val receipt = ZakatReceipt(
            nomorTransaksi = trxNo, namaMuzaki = nama, noHp = hp, kategoriUtama = kategoriUtama,
            jenisZakat = jenis, bentuk = bentuk, nominal = nominal, tahunPeriode = today.take(4),
            tanggal = today, metode = metode, petugas = actor.fullName, catatan = catatan
        )
        repo.addZakatReceipt(actor, receipt).map {
            showReceipt(
                ReceiptPreviewData(
                    title = "Kuitansi Penerimaan $kategoriUtama",
                    nomorKuitansi = trxNo,
                    namaPihak = nama,
                    tanggal = Formatters.formatDateId(today),
                    nominal = nominal,
                    tujuan = "$jenis (Dana Terpisah Zakat)",
                    metode = metode,
                    petugas = actor.fullName,
                    note = catatan
                )
            )
            "Zakat diterima dari $nama."
        }
    }

    fun addMustahik(nama: String, alamat: String, hp: String, asnaf: String, kondisi: String) = runAction { actor ->
        repo.addMustahik(actor, Mustahik(nama = nama, alamat = alamat, noHp = hp, asnaf = asnaf, kondisi = kondisi, tanggalPendataan = Formatters.todayIso(), petugas = actor.fullName))
            .map { "Mustahik $nama ($asnaf) ditambahkan." }
    }

    fun addZakatDistribution(penerima: String, asnaf: String, jenis: String, nominal: Long, tujuan: String) = runAction { actor ->
        repo.addZakatDistribution(
            actor,
            ZakatDistribution(
                nomorPenyaluran = Formatters.generateTrxNumber("SZK"), tanggal = Formatters.todayIso(),
                penerimaNama = penerima, asnaf = asnaf, jenisZakat = jenis, nominal = nominal,
                tujuan = tujuan, petugas = actor.fullName
            )
        ).map { "Penyaluran zakat kepada $penerima tercatat." }
    }

    // Shodaqoh
    fun addShodaqohReceipt(nama: String, isAnonim: Boolean, hp: String, kategori: String, nominal: Long, metode: String, peruntukan: String) = runAction { actor ->
        val trxNo = Formatters.generateTrxNumber("SDQ")
        val today = Formatters.todayIso()
        val displayName = if (isAnonim) "Hamba Allah" else nama.ifBlank { "Hamba Allah" }
        val receipt = ShodaqohReceipt(
            nomorTransaksi = trxNo, namaDonatur = displayName, isAnonim = isAnonim,
            noHp = if (isAnonim) "" else hp, kategori = kategori, nominal = nominal,
            tanggal = today, metode = metode, petugas = actor.fullName, peruntukan = peruntukan
        )
        repo.addShodaqohReceipt(actor, receipt).map {
            showReceipt(
                ReceiptPreviewData(
                    title = "Kuitansi Penerimaan Shodaqoh",
                    nomorKuitansi = trxNo,
                    namaPihak = displayName,
                    tanggal = Formatters.formatDateId(today),
                    nominal = nominal,
                    tujuan = "$kategori — $peruntukan",
                    metode = metode,
                    petugas = actor.fullName
                )
            )
            "Shodaqoh tercatat (Dana Terpisah)."
        }
    }

    // Dana Pembangunan
    fun addDevProject(nama: String, kategori: String, deskripsi: String, target: Long, targetSelesai: String) = runAction { actor ->
        repo.addDevProject(
            actor,
            DevelopmentProject(
                namaProgram = nama, kategori = kategori, deskripsi = deskripsi,
                targetAnggaran = target, tanggalMulai = Formatters.todayIso(), targetSelesai = targetSelesai
            )
        ).map { "Program pembangunan $nama ditambahkan." }
    }

    fun updateProjectProgress(project: DevelopmentProject, progress: Int, status: String) = runAction { actor ->
        repo.updateProjectProgress(actor, project, progress, status).map { "Progres pembangunan diperbarui." }
    }

    fun addDevDonation(project: DevelopmentProject, nama: String, jenisDonatur: String, hp: String, nominal: Long, metode: String, peruntukan: String) = runAction { actor ->
        val trxNo = Formatters.generateTrxNumber("PMB")
        val today = Formatters.todayIso()
        val displayDonor = if (jenisDonatur == "Anonim") "Hamba Allah" else nama.ifBlank { "Hamba Allah" }
        repo.addDevDonation(
            actor,
            DevelopmentDonation(
                nomorTransaksi = trxNo, projectId = project.id, projectNama = project.namaProgram,
                namaDonatur = displayDonor, jenisDonatur = jenisDonatur,
                noHp = if (jenisDonatur == "Anonim") "" else hp, tanggal = today,
                nominal = nominal, metode = metode, petugas = actor.fullName, peruntukan = peruntukan
            )
        ).map {
            showReceipt(
                ReceiptPreviewData(
                    title = "Kuitansi Donasi Pembangunan",
                    nomorKuitansi = trxNo,
                    namaPihak = displayDonor,
                    tanggal = Formatters.formatDateId(today),
                    nominal = nominal,
                    tujuan = "${project.namaProgram} — $peruntukan",
                    metode = metode,
                    petugas = actor.fullName,
                    note = "Dana terikat khusus program ${project.namaProgram}"
                )
            )
            "Donasi pembangunan tercatat."
        }
    }

    fun addDevExpense(project: DevelopmentProject, kategori: String, uraian: String, vendor: String, nominal: Long, metode: String) = runAction { actor ->
        val trxNo = Formatters.generateTrxNumber("KMB")
        repo.addDevExpense(
            actor,
            DevelopmentExpense(
                nomorTransaksi = trxNo, projectId = project.id, projectNama = project.namaProgram,
                kategori = kategori, uraian = uraian, vendor = vendor, nominal = nominal,
                tanggal = Formatters.todayIso(), metode = metode, petugas = actor.fullName,
                disetujuiPimpinan = actor.roleCode == UserRole.PIMPINAN.code || actor.roleCode == UserRole.SUPER_ADMIN.code
            )
        ).map { "Pengeluaran pembangunan dicatat." }
    }

    fun approveDevExpense(expense: DevelopmentExpense) = runAction { actor ->
        repo.approveDevExpense(actor, expense).map { "Pengeluaran disetujui Pimpinan." }
    }

    // Prayer Personal Settings (strictly per userId!)
    fun updatePrayerSettings(newSettings: PersonalPrayerSettings, autoSyncOnline: Boolean = false) {
        viewModelScope.launch {
            val uid = _currentUser.value?.id ?: 0
            val stamped = newSettings.copy(lastUpdatedLabel = Formatters.nowTimestampLabel())
            prefs.savePrayerSettings(uid, stamped)
            AdzanAlarmReceiver.scheduleForUser(app, stamped)
            if (autoSyncOnline) {
                syncOnlineTimeAndPrayer(silent = false, overrideSettings = stamped)
            } else {
                showMessage("Jadwal sholat & alarm diperbarui untuk ${stamped.city}.")
            }
        }
    }

    fun syncOnlineTimeAndPrayer(
        silent: Boolean = false,
        overrideSettings: PersonalPrayerSettings? = null
    ) {
        if (_isSyncingTimePrayer.value) return
        viewModelScope.launch {
            _isSyncingTimePrayer.value = true
            try {
                val uid = _currentUser.value?.id ?: 0
                val base = overrideSettings ?: prefs.observePrayerSettings(uid).first()
                val prevOffset = Formatters.getServerTimeOffsetMs()
                val result = OnlineTimeAndPrayerService.syncAll(base, prevOffset)

                Formatters.setServerTimeOffsetMs(result.timeOffsetMs)
                prefs.saveGoogleTimeSync(result.timeOffsetMs, result.googleTimeSynced)

                val timings = result.prayerTimings
                val hijri = result.hijri
                val updated = base.copy(
                    googleTimeSynced = result.googleTimeSynced,
                    syncedHijriDate = hijri?.formatted ?: base.syncedHijriDate,
                    syncedHijriBaseIso = if (hijri != null) result.hijriBaseIso else base.syncedHijriBaseIso,
                    hijriSource = hijri?.source ?: base.hijriSource,
                    syncedPrayerDateIso = timings?.dateIso ?: base.syncedPrayerDateIso,
                    syncedImsak = timings?.imsak ?: base.syncedImsak,
                    syncedSubuh = timings?.subuh ?: base.syncedSubuh,
                    syncedTerbit = timings?.terbit ?: base.syncedTerbit,
                    syncedDzuhur = timings?.dzuhur ?: base.syncedDzuhur,
                    syncedAshar = timings?.ashar ?: base.syncedAshar,
                    syncedMaghrib = timings?.maghrib ?: base.syncedMaghrib,
                    syncedIsya = timings?.isya ?: base.syncedIsya,
                    prayerSource = if (timings != null) result.prayerSource else base.prayerSource,
                    lastUpdatedLabel = result.syncedAtLabel
                )
                prefs.savePrayerSettings(uid, updated)
                AdzanAlarmReceiver.scheduleForUser(app, updated)

                if (!silent) {
                    if (result.errorSummary == null) {
                        val hijriLabel = hijri?.formatted?.let { " • $it" }.orEmpty()
                        showMessage("Sinkron berhasil: ${Formatters.formatDateId(result.todayIso)}$hijriLabel (${updated.city}).")
                    } else {
                        showMessage(result.errorSummary)
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                if (!silent) showMessage("Gagal sinkron online. Menggunakan waktu & jadwal lokal.")
            } finally {
                _isSyncingTimePrayer.value = false
            }
        }
    }

    // Dakwah
    fun addQuote(judul: String, kutipan: String, sumber: String, ref: String, penjelasan: String, imageUri: String = "") = runAction { actor ->
        repo.addQuote(
            actor,
            DailyQuote(
                judul = judul,
                kutipan = kutipan,
                sumber = sumber,
                referensi = ref,
                penjelasan = penjelasan,
                tanggal = Formatters.todayIso(),
                imageUri = imageUri
            )
        ).map { "Quote Islami beserta gambar diterbitkan." }
    }
    fun toggleQuoteFav(q: DailyQuote) = viewModelScope.launch { repo.toggleQuoteFav(q) }

    fun addArticle(judul: String, kategori: String, isi: String, referensi: String, isWeekly: Boolean) = runAction { actor ->
        val est = (isi.split(Regex("\\s+")).size / 180).coerceAtLeast(2)
        repo.addArticle(actor, IslamicArticle(judul = judul, kategori = kategori, isi = isi, penulis = actor.fullName, referensi = referensi, tanggalPublikasi = Formatters.todayIso(), estimasiMenit = est, isWeekly = isWeekly))
            .map { "Artikel Islami diterbitkan." }
    }
    fun toggleArticleFav(a: IslamicArticle) = viewModelScope.launch { repo.toggleArticleFav(a) }

    fun addMedia(judul: String, penceramah: String, jenis: String, kategori: String, durasi: String, url: String, deskripsi: String) = runAction { actor ->
        repo.addMedia(actor, IslamicMedia(judul = judul, penceramah = penceramah, tema = kategori, jenis = jenis, kategori = kategori, durasi = durasi, mediaUrl = url, deskripsi = deskripsi, tanggalPublikasi = Formatters.todayIso()))
            .map { "Konten $jenis ditambahkan." }
    }
    fun toggleMediaFav(m: IslamicMedia) = viewModelScope.launch { repo.toggleMediaFav(m) }

    // Events, Announcements, Users, Settings
    fun addKegiatan(nama: String, tanggal: String, waktu: String, lokasi: String, pj: String, deskripsi: String, peserta: String) = runAction { actor ->
        repo.addKegiatan(actor, Kegiatan(namaKegiatan = nama, tanggal = tanggal, waktu = waktu, lokasi = lokasi, penanggungJawab = pj, deskripsi = deskripsi, peserta = peserta))
            .map { "Kegiatan ditambahkan." }
    }

    fun addPengumuman(judul: String, isi: String, target: String) = runAction { actor ->
        repo.addPengumuman(actor, Pengumuman(judul = judul, isi = isi, tanggal = Formatters.todayIso(), pembuat = actor.fullName, targetPenerima = target))
            .map { "Pengumuman diterbitkan." }
    }

    private val _kirimanPresetKeperluan = MutableStateFlow<String?>(null)
    val kirimanPresetKeperluan: StateFlow<String?> = _kirimanPresetKeperluan.asStateFlow()

    fun requestKirimanPreset(keperluan: String?) {
        _kirimanPresetKeperluan.value = keperluan
    }

    // Rekening Pesantren & Mutasi Auto-Sync
    fun addRekening(namaBank: String, nomorRekening: String, atasNama: String, peruntukan: String, catatan: String) = runAction { actor ->
        repo.addRekening(
            actor,
            RekeningPesantren(
                namaBank = namaBank.trim(),
                nomorRekening = nomorRekening.trim(),
                atasNama = atasNama.trim(),
                peruntukan = peruntukan,
                catatan = catatan.trim()
            )
        ).map { "Rekening $namaBank ($nomorRekening) ditambahkan & disinkronkan." }
    }

    fun updateRekening(
        existing: RekeningPesantren,
        namaBank: String,
        nomorRekening: String,
        atasNama: String,
        peruntukan: String,
        catatan: String
    ) = runAction { actor ->
        repo.updateRekening(actor, existing, namaBank, nomorRekening, atasNama, peruntukan, catatan)
            .map { "Rekening ${namaBank.trim()} (${nomorRekening.trim()}) berhasil diperbarui." }
    }

    fun toggleRekeningActive(item: RekeningPesantren) = runAction { actor ->
        repo.toggleRekeningActive(actor, item).map { "Status rekening ${item.namaBank} diperbarui." }
    }

    fun deleteRekening(item: RekeningPesantren) = runAction { actor ->
        repo.deleteRekening(actor, item).map { "Rekening ${item.namaBank} dihapus." }
    }

    fun recordMutasiDanSinkron(rekening: RekeningPesantren, nominal: Long, pengirim: String, kodeReferensi: String) = runAction { actor ->
        repo.recordMutasiDanSinkron(actor, rekening, nominal, pengirim, kodeReferensi)
    }

    // Kiriman Uang (Kirim Uang Anak / Zakat / Shodaqoh)
    fun addKirimanUang(
        keperluan: String,
        santri: Santri?,
        jenis: String,
        nominal: Long,
        nominalBulanan: Long = 0L,
        nominalUangMakan: Long = 0L,
        metode: String,
        rekening: RekeningPesantren? = null,
        catatan: String,
        buktiUri: String
    ) = runAction { actor ->
        val rekLabel = rekening?.let { "${it.namaBank} • ${it.nomorRekening} (${it.atasNama})" }.orEmpty()
        repo.addKirimanUang(
            actor,
            KirimanUang(
                nomorKiriman = "",
                santriId = santri?.id ?: 0,
                santriNama = santri?.namaLengkap ?: "Pondok Pesantren Riyadlul Muttaqien",
                nis = santri?.nis ?: when (UserRole.fromCode(actor.roleCode)) {
                    UserRole.ALUMNI -> "ALUMNI"
                    UserRole.USTAZ -> "USTAZ"
                    UserRole.PIMPINAN -> "PIMPINAN"
                    else -> "UMUM"
                },
                waliUserId = actor.id,
                waliNama = actor.fullName,
                keperluan = keperluan,
                jenisKiriman = jenis,
                nominal = nominal,
                nominalBulanan = nominalBulanan,
                nominalUangMakan = nominalUangMakan,
                tanggal = Formatters.todayIso(),
                metode = rekening?.let { "Transfer ${it.namaBank}" } ?: metode,
                rekeningId = rekening?.id ?: 0,
                rekeningTujuan = rekLabel,
                catatan = catatan,
                buktiUri = buktiUri,
                status = "Menunggu"
            )
        ).map { (nomor, autoConfirmed) ->
            if (autoConfirmed) {
                "$keperluan ($nomor) langsung TERKONFIRMASI karena dana sudah masuk rekening!"
            } else {
                "$keperluan ($nomor) terkirim beserta bukti. Menunggu konfirmasi masuk rekening."
            }
        }
    }

    fun verifyKirimanUang(item: KirimanUang, newStatus: String, catatanAdmin: String) = runAction { actor ->
        repo.verifyKirimanUang(actor, item, newStatus, catatanAdmin)
            .map {
                val extra = when {
                    newStatus == "Diterima" && item.keperluan in listOf("Zakat", "Shodaqoh") ->
                        " & otomatis masuk Dana ${item.keperluan}"
                    newStatus == "Diterima" && item.keperluan == "Kirim Uang Anak" ->
                        " & masuk Keuangan Santri (${SantriFinanceHelper.classifyJenis(item.jenisKiriman)} - ${item.santriNama})"
                    else -> ""
                }
                "Kiriman ${item.nomorKiriman} ditandai $newStatus$extra."
            }
    }

    // Alumni
    fun addAlumni(item: Alumni) = runAction { actor ->
        repo.addAlumni(actor, item).map { "Data alumni ${item.namaLengkap} ditambahkan." }
    }

    fun updateAlumni(item: Alumni) = runAction { actor ->
        val localRes = repo.updateAlumni(actor, item)
        val cp = _cloudProfile.value
        if (cp != null && (cp.roleCode == UserRole.ALUMNI.code || cp.roleCode == UserRole.SUPER_ADMIN.code)) {
            val matchingCloud = _cloudAlumni.value.firstOrNull { it.nis.equals(item.nis, ignoreCase = true) }
            if (matchingCloud != null && (matchingCloud.userId == cp.uid || cp.roleCode == UserRole.SUPER_ADMIN.code)) {
                cloudRepo.updateOwnAlumniProfile(
                    matchingCloud.copy(
                        namaLengkap = item.namaLengkap,
                        jenisKelamin = item.jenisKelamin,
                        tahunMasuk = item.tahunMasuk,
                        tahunLulus = item.tahunLulus,
                        angkatan = item.angkatan,
                        kelasTerakhir = item.kelasTerakhir,
                        pekerjaan = item.pekerjaan,
                        instansi = item.instansi,
                        kotaDomisili = item.kotaDomisili,
                        pesanTestimoni = item.pesanTestimoni
                    )
                )
            }
        }
        localRes.map { "Profil alumni diperbarui." }
    }

    // Penilaian Santri Binaan
    fun addPenilaianSantri(item: PenilaianSantri) = runAction { actor ->
        repo.addPenilaianSantri(actor, item).map { "Penilaian ${item.santriNama} (${item.predikat}) tersimpan." }
    }

    fun updatePenilaianSantri(item: PenilaianSantri) = runAction { actor ->
        repo.updatePenilaianSantri(actor, item).map { "Penilaian ${item.santriNama} diperbarui." }
    }

    fun deletePenilaianSantri(item: PenilaianSantri) = runAction { actor ->
        repo.deletePenilaianSantri(actor, item).map { "Penilaian ${item.santriNama} dihapus." }
    }

    // --- Admin & Super Admin Delete Actions ---
    fun deleteSantri(item: Santri) = runAction { actor ->
        repo.deleteSantri(actor, item).onSuccess {
            viewModelScope.launch { cloudRepo.deleteSingleSantriLookup(item.nis) }
        }.map { "Data santri ${item.namaLengkap} dihapus." }
    }

    fun deleteUstaz(item: Ustaz) = runAction { actor ->
        repo.deleteUstaz(actor, item).onSuccess {
            viewModelScope.launch { cloudRepo.deleteUstazFromCloud(item.kodeUstaz) }
        }.map { "Data ustaz ${item.namaLengkap} dihapus." }
    }

    fun deleteAbsensi(item: Absensi) = runAction { actor ->
        repo.deleteAbsensi(actor, item).map { "Catatan absensi ${item.santriNama} dihapus." }
    }

    fun deletePerizinan(item: Perizinan) = runAction { actor ->
        repo.deletePerizinan(actor, item).map { "Data perizinan ${item.santriNama} dihapus." }
    }

    fun deletePembinaan(item: Pembinaan) = runAction { actor ->
        repo.deletePembinaan(actor, item).map { "Catatan pembinaan ${item.santriNama} dihapus." }
    }

    fun deleteKitab(item: Kitab) = runAction { actor ->
        repo.deleteKitab(actor, item).map { "Kitab ${item.namaKitab} dihapus." }
    }

    fun deleteMateriKajian(item: MateriKajian) = runAction { actor ->
        repo.deleteMateriKajian(actor, item).map { "Materi ${item.judulMateri} dihapus." }
    }

    fun deleteHafalanKitab(item: HafalanKitab) = runAction { actor ->
        repo.deleteHafalanKitab(actor, item).map { "Setoran hafalan ${item.santriNama} dihapus." }
    }

    fun deleteAlumni(item: Alumni) = runAction { actor ->
        repo.deleteAlumni(actor, item).map { "Data alumni ${item.namaLengkap} dihapus." }
    }

    fun deleteQuote(item: DailyQuote) = runAction { actor ->
        repo.deleteQuote(actor, item).map { "Quote \"${item.judul}\" dihapus." }
    }

    fun deleteArticle(item: IslamicArticle) = runAction { actor ->
        repo.deleteArticle(actor, item).map { "Artikel \"${item.judul}\" dihapus." }
    }

    fun deleteMedia(item: IslamicMedia) = runAction { actor ->
        repo.deleteMedia(actor, item).map { "Media ceramah \"${item.judul}\" dihapus." }
    }

    fun deleteKegiatan(item: Kegiatan) = runAction { actor ->
        repo.deleteKegiatan(actor, item).map { "Kegiatan \"${item.namaKegiatan}\" dihapus." }
    }

    fun deletePengumuman(item: Pengumuman) = runAction { actor ->
        repo.deletePengumuman(actor, item).map { "Pengumuman \"${item.judul}\" dihapus." }
    }

    fun deleteBill(item: StudentBill) = runAction { actor ->
        repo.deleteBill(actor, item).map { "Tagihan ${item.santriNama} dihapus." }
    }

    fun deleteKirimanUang(item: KirimanUang) = runAction { actor ->
        repo.deleteKirimanUang(actor, item).map { "Kiriman ${item.nomorKiriman} dihapus." }
    }

    fun deleteMutasi(item: MutasiRekening) = runAction { actor ->
        repo.deleteMutasi(actor, item).map { "Mutasi ${item.namaBank} dihapus." }
    }

    fun deleteZakatReceipt(item: ZakatReceipt) = runAction { actor ->
        repo.deleteZakatReceipt(actor, item).map { "Penerimaan zakat ${item.nomorTransaksi} dihapus." }
    }

    fun deleteMustahik(item: Mustahik) = runAction { actor ->
        repo.deleteMustahik(actor, item).map { "Data mustahik ${item.nama} dihapus." }
    }

    fun deleteZakatDistribution(item: ZakatDistribution) = runAction { actor ->
        repo.deleteZakatDistribution(actor, item).map { "Penyaluran zakat ${item.penerimaNama} dihapus." }
    }

    fun deleteShodaqohReceipt(item: ShodaqohReceipt) = runAction { actor ->
        repo.deleteShodaqohReceipt(actor, item).map { "Penerimaan shodaqoh ${item.nomorTransaksi} dihapus." }
    }

    fun deleteDevelopmentProject(item: DevelopmentProject) = runAction { actor ->
        repo.deleteDevelopmentProject(actor, item).map { "Program ${item.namaProgram} dihapus." }
    }

    fun deleteDevelopmentDonation(item: DevelopmentDonation) = runAction { actor ->
        repo.deleteDevelopmentDonation(actor, item).map { "Donasi ${item.nomorTransaksi} dihapus." }
    }

    fun deleteDevelopmentExpense(item: DevelopmentExpense) = runAction { actor ->
        repo.deleteDevelopmentExpense(actor, item).map { "Pengeluaran ${item.kategori} dihapus." }
    }

    fun deleteTransaction(item: FinanceTransaction) = runAction { actor ->
        repo.deleteTransaction(actor, item).map { "Transaksi ${item.nomorTransaksi} dihapus." }
    }

    fun deleteJournalEntry(item: JournalEntry) = runAction { actor ->
        repo.deleteJournalEntry(actor, item).map { "Jurnal ${item.nomorJurnal} dihapus." }
    }

    fun deleteLocalUser(target: UserAccount) = runAction { actor ->
        repo.deleteUser(actor, target).map { "Akun lokal ${target.fullName} dihapus." }
    }

    fun deleteCloudUser(target: CloudUserProfile) {
        val actorRole = currentRole.value
        val actorName = _currentUser.value?.fullName.orEmpty()
        if (!RoleAccess.canDeleteData(actorRole)) {
            showMessage("Hanya Super Admin dan Admin Terpadu yang dapat menghapus akun.")
            return
        }
        viewModelScope.launch {
            cloudRepo.deleteCloudUser(target, actorRole, actorName)
                .onSuccess { showMessage("Akun online ${target.fullName} dihapus.") }
                .onFailure { showMessage("Gagal menghapus akun online: ${it.message}") }
        }
    }

    fun addUser(fullName: String, username: String, email: String, passwordPlain: String, role: UserRole, phone: String, linkedSantriIds: String) = runAction { actor ->
        val hashed = Formatters.hashPassword(passwordPlain.ifBlank { "myrimut123" })
        repo.addUser(
            actor,
            UserAccount(
                fullName = fullName, username = username.trim().lowercase(), email = email.trim().lowercase(),
                passwordHash = hashed, roleCode = role.code, phone = phone, linkedSantriIds = linkedSantriIds
            )
        ).map { "Akun $fullName berhasil dibuat." }
    }

    fun toggleUserActive(user: UserAccount) = runAction { actor ->
        repo.updateUser(actor, user.copy(isActive = !user.isActive)).map { "Status akun diperbarui." }
    }

    fun setCustomLogoUri(uri: String) = viewModelScope.launch {
        prefs.setCustomLogoUri(uri)
        showMessage("Logo pesantren diperbarui.")
    }

    fun setWaliCanRequestIzin(allowed: Boolean) = viewModelScope.launch {
        prefs.setWaliCanRequestIzin(allowed)
        showMessage(if (allowed) "Wali Santri diizinkan mengajukan izin." else "Pengajuan izin mandiri Wali Santri dinonaktifkan.")
    }

    fun setDarkMode(enabled: Boolean) = viewModelScope.launch { prefs.setDarkMode(enabled) }

    fun setNotifPref(key: String, enabled: Boolean) = viewModelScope.launch { prefs.setNotifPref(key, enabled) }

    private fun runAction(block: suspend (UserAccount) -> Result<String>) {
        val actor = _currentUser.value ?: run {
            showMessage("Silakan masuk terlebih dahulu.")
            return
        }
        viewModelScope.launch {
            block(actor)
                .onSuccess { showMessage(it) }
                .onFailure { err -> showMessage(err.message ?: "Terjadi kesalahan.") }
        }
    }
}
