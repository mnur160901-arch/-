package com.example.data.cloud

import android.content.Context
import com.example.R
import com.example.data.model.Santri
import com.example.data.model.Ustaz
import com.example.data.model.UserRole
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.SetOptions
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import java.util.UUID

class CloudRepository(
    private val db: FirebaseFirestore,
    private val databaseId: String
) {
    constructor(context: Context) : this(
        db = FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        ),
        databaseId = context.applicationContext.getString(R.string.firestore_database_id)
    )

    private val auth = Firebase.auth

    private fun requireUserId(): String {
        return auth.currentUser?.uid
            ?: throw IllegalStateException("Silakan masuk dengan akun Google terlebih dahulu.")
    }

    fun isBootstrapSuperAdmin(user: FirebaseUser? = auth.currentUser): Boolean {
        val email = user?.email?.trim().orEmpty()
        return user != null && user.isEmailVerified && email.equals(BOOTSTRAP_SUPER_ADMIN_EMAIL, ignoreCase = true)
    }

    fun isAdminRole(roleCode: String): Boolean {
        return roleCode == UserRole.SUPER_ADMIN.code || roleCode == UserRole.ADMIN.code
    }

    // --- Real-time Observation ---

    fun observeUserProfile(uid: String): Flow<CloudUserProfile?> = flow {
        if (uid.isBlank()) {
            emit(null)
            return@flow
        }
        val path = "users/$uid"
        emitAll(
            db.collection("users").document(uid)
                .snapshots()
                .map { snap ->
                    if (!snap.exists()) null
                    else snap.toObject(CloudUserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    if (auth.currentUser?.uid == uid) {
                        handleFirestoreError(firestoreError ?: error, OperationType.GET, path)
                    }
                    throw error
                }
        )
    }

    fun observeAllUsersForSuperAdmin(uid: String): Flow<List<CloudUserProfile>> = flow {
        if (uid.isBlank()) {
            emit(emptyList())
            return@flow
        }
        val path = "users"
        emitAll(
            db.collection("users")
                .snapshots()
                .map { snap ->
                    snap.toObjects(CloudUserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedWith(compareBy<CloudUserProfile> {
                            when (it.status) {
                                AccountStatus.PENDING -> 0
                                AccountStatus.APPROVED -> 1
                                else -> 2
                            }
                        }.thenBy { it.fullName.lowercase() })
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    if (auth.currentUser?.uid == uid) {
                        handleFirestoreError(firestoreError ?: error, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    fun observeAlumniDirectory(uid: String): Flow<List<CloudAlumniProfile>> = flow {
        if (uid.isBlank()) {
            emit(emptyList())
            return@flow
        }
        val path = "alumni_cloud"
        emitAll(
            db.collection("alumni_cloud")
                .whereEqualTo("visibility", "ALUMNI_NETWORK")
                .snapshots()
                .map { snap ->
                    snap.toObjects(CloudAlumniProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.tahunLulus }
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    if (auth.currentUser?.uid == uid) {
                        handleFirestoreError(firestoreError ?: error, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    fun observeUstazDirectory(uid: String): Flow<List<CloudUstazProfile>> = flow {
        if (uid.isBlank()) {
            emit(emptyList())
            return@flow
        }
        val path = "ustaz_cloud"
        emitAll(
            db.collection("ustaz_cloud")
                .whereEqualTo("visibility", "PESANTREN_STAFF")
                .snapshots()
                .map { snap ->
                    snap.toObjects(CloudUstazProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedBy { it.namaLengkap.lowercase() }
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    if (auth.currentUser?.uid == uid) {
                        handleFirestoreError(firestoreError ?: error, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    fun observeAllSantriLookups(uid: String): Flow<List<SantriLookup>> = flow {
        if (uid.isBlank()) {
            emit(emptyList())
            return@flow
        }
        val path = "santri_lookup"
        emitAll(
            db.collection("santri_lookup")
                .snapshots()
                .map { snap ->
                    snap.toObjects(SantriLookup::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedBy { it.namaLengkap.lowercase() }
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    if (auth.currentUser?.uid == uid) {
                        handleFirestoreError(firestoreError ?: error, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    fun observeCloudAuditLogs(uid: String): Flow<List<CloudAuditLog>> = flow {
        if (uid.isBlank()) {
            emit(emptyList())
            return@flow
        }
        val path = "cloud_audit_logs"
        emitAll(
            db.collection("cloud_audit_logs")
                .snapshots()
                .map { snap ->
                    snap.toObjects(CloudAuditLog::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt?.seconds ?: 0L }
                        .take(80)
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    if (auth.currentUser?.uid == uid) {
                        handleFirestoreError(firestoreError ?: error, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    fun observeAppMeta(uid: String): Flow<AppMetaConfig?> = flow {
        if (uid.isBlank()) {
            emit(null)
            return@flow
        }
        val path = "app_meta/config"
        emitAll(
            db.collection("app_meta").document("config")
                .snapshots()
                .map { snap ->
                    if (!snap.exists()) null
                    else snap.toObject(AppMetaConfig::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    if (auth.currentUser?.uid == uid) {
                        handleFirestoreError(firestoreError ?: error, OperationType.GET, path)
                    }
                    throw error
                }
        )
    }

    // --- Bootstrap Super Admin (Pengembang) synced to AI Studio Gmail ---

    suspend fun bootstrapSuperAdminIfEligible(user: FirebaseUser): Result<CloudUserProfile?> {
        if (!isBootstrapSuperAdmin(user)) return Result.success(null)
        val uid = user.uid
        val email = user.email?.trim().orEmpty()
        var currentPath = "admins/$uid"
        return try {
            val adminRef = db.collection("admins").document(uid)
            val adminSnap = adminRef.get().await()
            if (!adminSnap.exists()) {
                val adminPayload = mapOf(
                    "uid" to uid,
                    "email" to email.take(120),
                    "createdAt" to FieldValue.serverTimestamp()
                )
                adminRef.set(adminPayload).await()
            }

            currentPath = "users/$uid"
            val userRef = db.collection("users").document(uid)
            val userSnap = userRef.get().await()
            val profile = if (!userSnap.exists()) {
                val payload = mapOf(
                    "uid" to uid,
                    "fullName" to (user.displayName?.takeIf { it.isNotBlank() } ?: "Super Admin (Pengembang)").take(100),
                    "googleName" to user.displayName.orEmpty().take(100),
                    "email" to email.take(120),
                    "phone" to "",
                    "phoneNormalized" to "",
                    "roleCode" to UserRole.SUPER_ADMIN.code,
                    "status" to AccountStatus.APPROVED,
                    "linkedSantriNis" to "",
                    "linkedSantriNames" to "",
                    "approvalNote" to "Akun Pengembang tersinkron dengan Google AI Studio",
                    "approvedBy" to email.take(120),
                    "authProvider" to "google.com",
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                userRef.set(payload).await()
                writeAuditLog(
                    actorName = payload["fullName"].toString(),
                    actorRole = UserRole.SUPER_ADMIN.code,
                    modul = "Sinkronisasi Cloud",
                    aksi = "BOOTSTRAP_ADMIN",
                    detail = "Super Admin (Pengembang) tersinkron otomatis dengan akun Google $email."
                )
                CloudUserProfile(
                    id = uid,
                    uid = uid,
                    fullName = payload["fullName"].toString(),
                    googleName = user.displayName.orEmpty(),
                    email = email,
                    roleCode = UserRole.SUPER_ADMIN.code,
                    status = AccountStatus.APPROVED,
                    approvalNote = payload["approvalNote"].toString(),
                    approvedBy = email
                )
            } else {
                userSnap.toObject(CloudUserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            }

            currentPath = "app_meta/config"
            db.collection("app_meta").document("config").set(
                mapOf(
                    "developerEmail" to BOOTSTRAP_SUPER_ADMIN_EMAIL,
                    "projectId" to FIREBASE_PROJECT_ID,
                    "databaseId" to databaseId,
                    "appName" to "MY RIMUT",
                    "syncNote" to "Tersinkron dengan akun Google AI Studio pengembang.",
                    "updatedAt" to FieldValue.serverTimestamp()
                ),
                SetOptions.merge()
            ).await()

            Result.success(profile)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, currentPath)
            Result.failure(e)
        }
    }

    // --- Registration (Wali Santri & Alumni auto-approved; Admin/Pimpinan/Ustaz PENDING) ---

    suspend fun registerOnlineAccount(
        user: FirebaseUser,
        fullName: String,
        phone: String,
        role: UserRole,
        santriNisInput: String = "",
        alumniTahunMasuk: String = "2018",
        alumniTahunLulus: String = "2024",
        alumniKelasTerakhir: String = "Ulya A",
        alumniJenisKelamin: String = "L",
        alumniPekerjaan: String = "",
        alumniInstansi: String = "",
        alumniKota: String = "",
        alumniPesan: String = ""
    ): Result<CloudUserProfile> {
        val uid = user.uid
        var currentPath = "users/$uid"
        return try {
            val cleanName = fullName.trim()
            val googleName = user.displayName?.trim().orEmpty()
            require(cleanName.length >= 2) { "Nama akun minimal 2 karakter." }
            if (googleName.isNotBlank()) {
                require(!cleanName.equals(googleName, ignoreCase = true)) {
                    "Nama akun tidak boleh sama dengan nama akun Google ($googleName)."
                }
            }
            val cleanRole = when {
                isBootstrapSuperAdmin(user) && role == UserRole.SUPER_ADMIN -> UserRole.SUPER_ADMIN
                role == UserRole.SUPER_ADMIN -> UserRole.WALI_SANTRI
                role in UserRole.activeRoles -> role
                else -> UserRole.WALI_SANTRI
            }
            val cleanPhone = phone.trim().take(30)
            val normPhone = normalizePhone(cleanPhone)
            val autoApproved = cleanRole in setOf(UserRole.WALI_SANTRI, UserRole.ALUMNI, UserRole.SUPER_ADMIN)
            val status = if (autoApproved) AccountStatus.APPROVED else AccountStatus.PENDING

            var linkedNis = ""
            var linkedNames = ""
            if (cleanRole == UserRole.WALI_SANTRI) {
                val (nisList, namesList) = lookupSantriForWaliInternal(normPhone, santriNisInput)
                // Keep entered NIS so future auto-sync works even if admin adds santri later
                val typedNis = santriNisInput.split(",").map { it.trim() }.filter { it.length >= 2 }
                linkedNis = (nisList + typedNis).distinct().joinToString(",").take(300)
                linkedNames = namesList.joinToString(", ").take(500)
            }

            val email = user.email?.trim().orEmpty().ifBlank { "$uid@gmail.com" }.take(120)
            val approvalNote = when {
                cleanRole == UserRole.WALI_SANTRI && linkedNames.isNotBlank() ->
                    "Aktif otomatis & tersinkron dengan santri: $linkedNames ($linkedNis)."
                cleanRole == UserRole.WALI_SANTRI && linkedNis.isNotBlank() ->
                    "Aktif otomatis. Menunggu data santri NIS $linkedNis tersedia di cloud untuk sinkron otomatis."
                cleanRole == UserRole.WALI_SANTRI ->
                    "Aktif otomatis. Tambahkan NIS anak atau sesuaikan No. HP Wali agar tersinkron."
                cleanRole == UserRole.ALUMNI ->
                    "Aktif otomatis & langsung tercatat di direktori alumni."
                cleanRole == UserRole.USTAZ ->
                    "Menunggu konfirmasi Super Admin atau Admin Terpadu (otomatis masuk Data Ustaz setelah disetujui)."
                else ->
                    "Menunggu konfirmasi Super Admin / Admin Terpadu."
            }

            val userPayload = mapOf(
                "uid" to uid,
                "fullName" to cleanName.take(100),
                "googleName" to googleName.take(100),
                "email" to email,
                "phone" to cleanPhone,
                "phoneNormalized" to normPhone,
                "roleCode" to cleanRole.code,
                "status" to status,
                "linkedSantriNis" to linkedNis,
                "linkedSantriNames" to linkedNames,
                "approvalNote" to approvalNote.take(300),
                "approvedBy" to if (autoApproved) "SISTEM_OTOMATIS" else "",
                "authProvider" to "google.com",
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            db.collection("users").document(uid).set(userPayload).await()

            if (cleanRole == UserRole.ALUMNI) {
                currentPath = "alumni_cloud/$uid"
                val gradYear = alumniTahunLulus.filter { it.isDigit() }.take(4).ifBlank { "2024" }
                val startYear = alumniTahunMasuk.filter { it.isDigit() }.take(4).ifBlank { "2018" }
                val genNis = "RM-ALM-${uid.take(6).uppercase()}"
                val alumniPayload = mapOf(
                    "userId" to uid,
                    "nis" to genNis,
                    "namaLengkap" to fullName.trim().take(100),
                    "jenisKelamin" to if (alumniJenisKelamin == "P") "P" else "L",
                    "tahunMasuk" to startYear,
                    "tahunLulus" to gradYear,
                    "angkatan" to "Angkatan $gradYear",
                    "kelasTerakhir" to alumniKelasTerakhir.trim().take(50).ifBlank { "Ulya" },
                    "pekerjaan" to alumniPekerjaan.trim().take(80),
                    "instansi" to alumniInstansi.trim().take(100),
                    "kotaDomisili" to alumniKota.trim().take(60),
                    "pesanTestimoni" to alumniPesan.trim().take(400),
                    "visibility" to "ALUMNI_NETWORK",
                    "verified" to true,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                db.collection("alumni_cloud").document(uid).set(alumniPayload).await()
            }

            writeAuditLog(
                actorName = fullName.trim(),
                actorRole = cleanRole.code,
                modul = "Registrasi Online",
                aksi = if (autoApproved) "REGISTER_AUTO_APPROVED" else "REGISTER_PENDING",
                detail = "Akun baru $email mendaftar sebagai ${cleanRole.label} (Status: $status)."
            )

            Result.success(
                CloudUserProfile(
                    id = uid,
                    uid = uid,
                    fullName = cleanName,
                    googleName = googleName,
                    email = email,
                    phone = cleanPhone,
                    phoneNormalized = normPhone,
                    roleCode = cleanRole.code,
                    status = status,
                    linkedSantriNis = linkedNis,
                    linkedSantriNames = linkedNames,
                    approvalNote = approvalNote,
                    approvedBy = if (autoApproved) "SISTEM_OTOMATIS" else ""
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, currentPath)
            Result.failure(e)
        }
    }

    suspend fun resubmitAfterRejection(
        user: FirebaseUser,
        fullName: String,
        phone: String,
        role: UserRole,
        santriNisInput: String = ""
    ): Result<Unit> {
        val uid = user.uid
        val path = "users/$uid"
        return try {
            require(fullName.trim().length >= 2) { "Nama lengkap minimal 2 karakter." }
            val cleanRole = if (role == UserRole.SUPER_ADMIN) UserRole.WALI_SANTRI else role
            val normPhone = normalizePhone(phone)
            val autoApproved = cleanRole in setOf(UserRole.WALI_SANTRI, UserRole.ALUMNI)
            val status = if (autoApproved) AccountStatus.APPROVED else AccountStatus.PENDING
            var linkedNis = ""
            var linkedNames = ""
            if (cleanRole == UserRole.WALI_SANTRI) {
                val (nisList, namesList) = lookupSantriForWaliInternal(normPhone, santriNisInput)
                linkedNis = nisList.joinToString(",").take(300)
                linkedNames = namesList.joinToString(", ").take(500)
            }
            val updates = mapOf(
                "fullName" to fullName.trim().take(100),
                "phone" to phone.trim().take(30),
                "phoneNormalized" to normPhone,
                "roleCode" to cleanRole.code,
                "status" to status,
                "linkedSantriNis" to linkedNis,
                "linkedSantriNames" to linkedNames,
                "approvalNote" to if (autoApproved) "Diaktifkan otomatis." else "Pengajuan ulang menunggu konfirmasi Super Admin.",
                "updatedAt" to FieldValue.serverTimestamp()
            )
            db.collection("users").document(uid).update(updates).await()
            if (cleanRole == UserRole.ALUMNI) {
                val alumniRef = db.collection("alumni_cloud").document(uid)
                if (!alumniRef.get().await().exists()) {
                    alumniRef.set(
                        mapOf(
                            "userId" to uid,
                            "nis" to "RM-ALM-${uid.take(6).uppercase()}",
                            "namaLengkap" to fullName.trim().take(100),
                            "jenisKelamin" to "L",
                            "tahunMasuk" to "2018",
                            "tahunLulus" to "2024",
                            "angkatan" to "Angkatan 2024",
                            "kelasTerakhir" to "Ulya",
                            "pekerjaan" to "",
                            "instansi" to "",
                            "kotaDomisili" to "",
                            "pesanTestimoni" to "",
                            "visibility" to "ALUMNI_NETWORK",
                            "verified" to true,
                            "createdAt" to FieldValue.serverTimestamp(),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    ).await()
                }
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    // --- Super Admin & Admin Terpadu Approval Actions ---

    suspend fun approveOrRejectAccount(
        target: CloudUserProfile,
        approve: Boolean,
        actorRole: UserRole = UserRole.SUPER_ADMIN,
        actorName: String = "",
        roleOverride: UserRole? = null,
        note: String = ""
    ): Result<Unit> {
        val actorUid = requireUserId()
        var currentPath = "users/${target.uid}"
        return try {
            val newStatus = if (approve) AccountStatus.APPROVED else AccountStatus.REJECTED
            val finalRole = roleOverride?.code ?: target.roleCode
            val actorEmail = auth.currentUser?.email ?: actorUid
            val roleLabel = if (actorRole == UserRole.SUPER_ADMIN) "Super Admin (Pengembang)" else "Admin Terpadu"

            db.collection("users").document(target.uid).update(
                mapOf(
                    "status" to newStatus,
                    "roleCode" to finalRole,
                    "approvalNote" to note.trim().take(300).ifBlank {
                        when {
                            approve && finalRole == UserRole.USTAZ.code ->
                                "Disetujui oleh $roleLabel & otomatis masuk ke Data Ustaz."
                            approve -> "Disetujui oleh $roleLabel."
                            else -> "Pengajuan peran ditolak oleh $roleLabel."
                        }
                    },
                    "approvedBy" to actorEmail.take(120),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()

            // Manage staff_admins marker when Super Admin approves/rejects an ADMIN account
            if (actorRole == UserRole.SUPER_ADMIN) {
                currentPath = "staff_admins/${target.uid}"
                val staffRef = db.collection("staff_admins").document(target.uid)
                if (approve && finalRole == UserRole.ADMIN.code) {
                    staffRef.set(
                        mapOf(
                            "uid" to target.uid,
                            "email" to target.email.take(120),
                            "approvedBy" to actorEmail.take(120),
                            "createdAt" to FieldValue.serverTimestamp()
                        )
                    ).await()
                } else if (target.roleCode == UserRole.ADMIN.code || finalRole != UserRole.ADMIN.code) {
                    if (staffRef.get().await().exists()) {
                        staffRef.delete().await()
                    }
                }
            }

            // Auto-sync approved Ustaz directly to ustaz_cloud directory so classes & santri binaan can be assigned
            if (approve && finalRole == UserRole.USTAZ.code) {
                currentPath = "ustaz_cloud/${target.uid}"
                val kode = "UST-${target.uid.take(6).uppercase()}"
                val firstName = target.fullName.trim().split(" ").firstOrNull().orEmpty().ifBlank { "Baru" }
                db.collection("ustaz_cloud").document(target.uid).set(
                    mapOf(
                        "userId" to target.uid,
                        "kodeUstaz" to kode,
                        "namaLengkap" to target.fullName.trim().take(100),
                        "jenisKelamin" to "L",
                        "noHp" to target.phone.trim().take(30),
                        "email" to target.email.trim().take(120),
                        "alamat" to "",
                        "keahlian" to "Pengampu Santri",
                        "kelompokKajian" to "Halaqoh $firstName".take(100),
                        "isActive" to true,
                        "visibility" to "PESANTREN_STAFF",
                        "updatedAt" to FieldValue.serverTimestamp()
                    ),
                    SetOptions.merge()
                ).await()
            }

            writeAuditLog(
                actorName = actorName.ifBlank { auth.currentUser?.displayName ?: roleLabel },
                actorRole = actorRole.code,
                modul = "Persetujuan Akun",
                aksi = if (approve) "APPROVE_USER" else "REJECT_USER",
                detail = "${if (approve) "Menyetujui" else "Menolak"} akun ${target.fullName} (${target.email}) sebagai $finalRole."
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, currentPath)
            Result.failure(e)
        }
    }

    suspend fun deleteCloudUser(
        target: CloudUserProfile,
        actorRole: UserRole,
        actorName: String
    ): Result<Unit> {
        val actorUid = requireUserId()
        var currentPath = "users/${target.uid}"
        return try {
            require(actorRole == UserRole.SUPER_ADMIN) {
                "Hanya Super Admin yang dapat menghapus akun online secara permanen."
            }
            require(target.uid != actorUid) {
                "Tidak dapat menghapus akun Google yang sedang aktif digunakan."
            }
            val staffRef = db.collection("staff_admins").document(target.uid)
            if (staffRef.get().await().exists()) {
                currentPath = "staff_admins/${target.uid}"
                staffRef.delete().await()
            }
            currentPath = "users/${target.uid}"
            db.collection("users").document(target.uid).delete().await()
            writeAuditLog(
                actorName = actorName.ifBlank { auth.currentUser?.displayName ?: "Super Admin" },
                actorRole = actorRole.code,
                modul = "Manajemen Akun",
                aksi = "DELETE_USER",
                detail = "Menghapus akun ${target.fullName} (${target.email}, ${target.roleCode})."
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, currentPath)
            Result.failure(e)
        }
    }

    suspend fun upsertUstazToCloud(ustaz: Ustaz, userId: String = "", email: String = ""): Result<Unit> {
        requireUserId()
        val docId = if (userId.isNotBlank()) sanitizeFirestoreId(userId) else sanitizeFirestoreId(ustaz.kodeUstaz)
        val path = "ustaz_cloud/$docId"
        return try {
            db.collection("ustaz_cloud").document(docId).set(
                mapOf(
                    "userId" to userId.take(128),
                    "kodeUstaz" to ustaz.kodeUstaz.trim().take(40),
                    "namaLengkap" to ustaz.namaLengkap.trim().take(100),
                    "jenisKelamin" to if (ustaz.jenisKelamin == "P") "P" else "L",
                    "noHp" to ustaz.noHp.trim().take(30),
                    "email" to email.trim().take(120),
                    "alamat" to ustaz.alamat.trim().take(200),
                    "keahlian" to ustaz.keahlian.trim().take(120),
                    "kelompokKajian" to ustaz.kelompokKajian.trim().take(100).ifBlank { "Umum" },
                    "isActive" to ustaz.isActive,
                    "visibility" to "PESANTREN_STAFF",
                    "updatedAt" to FieldValue.serverTimestamp()
                ),
                SetOptions.merge()
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteUstazFromCloud(kodeUstaz: String): Result<Unit> {
        requireUserId()
        val docId = sanitizeFirestoreId(kodeUstaz)
        return try {
            val snap = db.collection("ustaz_cloud").document(docId).get().await()
            if (snap.exists()) {
                snap.reference.delete().await()
            } else {
                val querySnap = db.collection("ustaz_cloud")
                    .whereEqualTo("visibility", "PESANTREN_STAFF")
                    .get().await()
                querySnap.documents.firstOrNull {
                    it.getString("kodeUstaz").equals(kodeUstaz.trim(), ignoreCase = true)
                }?.reference?.delete()?.await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, "ustaz_cloud/$docId")
            Result.failure(e)
        }
    }

    // --- Wali Santri Auto-Sync via Phone / NIS Lookup ---

    suspend fun lookupSantriForWali(phoneRaw: String, nisRaw: String): Result<Pair<List<String>, List<String>>> {
        return try {
            requireUserId()
            Result.success(lookupSantriForWaliInternal(normalizePhone(phoneRaw), nisRaw))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.GET, "wali_phone_index")
            Result.failure(e)
        }
    }

    suspend fun previewSantriByNis(nisRaw: String): Result<List<String>> {
        return try {
            requireUserId()
            val results = mutableListOf<String>()
            nisRaw.split(",").map { it.trim() }.filter { it.length >= 2 }.forEach { nis ->
                val snap = db.collection("santri_lookup").document(sanitizeFirestoreId(nis)).get().await()
                if (snap.exists()) {
                    val nama = snap.getString("namaLengkap").orEmpty()
                    val sNis = snap.getString("nis").orEmpty()
                    val kelas = snap.getString("kelas").orEmpty()
                    if (nama.isNotBlank()) results.add("$nama ($sNis - $kelas)")
                }
            }
            Result.success(results)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.GET, "santri_lookup")
            Result.failure(e)
        }
    }

    suspend fun fetchSantriLookupsByNis(nisRaw: String): Result<List<SantriLookup>> {
        return try {
            requireUserId()
            val list = mutableListOf<SantriLookup>()
            nisRaw.split(",").map { it.trim() }.filter { it.length >= 2 }.distinct().forEach { nis ->
                val snap = db.collection("santri_lookup").document(sanitizeFirestoreId(nis)).get().await()
                if (snap.exists()) {
                    snap.toObject(SantriLookup::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        ?.let { list.add(it) }
                }
            }
            Result.success(list)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.GET, "santri_lookup")
            Result.failure(e)
        }
    }

    private suspend fun lookupSantriForWaliInternal(
        normPhone: String,
        nisRaw: String
    ): Pair<List<String>, List<String>> {
        val matchedNis = linkedSetOf<String>()
        val matchedNames = linkedSetOf<String>()

        if (normPhone.length >= 6) {
            val idxId = sanitizeFirestoreId(normPhone)
            val snap = db.collection("wali_phone_index").document(idxId).get().await()
            if (snap.exists()) {
                val nisList = (snap.get("santriNisList") as? List<*>)?.mapNotNull { it?.toString() }.orEmpty()
                val namesList = (snap.get("santriNamesList") as? List<*>)?.mapNotNull { it?.toString() }.orEmpty()
                matchedNis.addAll(nisList)
                matchedNames.addAll(namesList)
            }
        }

        nisRaw.split(",").map { it.trim() }.filter { it.length >= 2 }.forEach { nis ->
            val docId = sanitizeFirestoreId(nis)
            val snap = db.collection("santri_lookup").document(docId).get().await()
            if (snap.exists()) {
                val sNis = snap.getString("nis").orEmpty()
                val sName = snap.getString("namaLengkap").orEmpty()
                if (sNis.isNotBlank()) matchedNis.add(sNis)
                if (sName.isNotBlank()) matchedNames.add(sName)
            }
        }
        return matchedNis.toList() to matchedNames.toList()
    }

    suspend fun updateOwnWaliLink(fullName: String, phone: String, linkedNis: String, linkedNames: String): Result<Unit> {
        val uid = requireUserId()
        val path = "users/$uid"
        return try {
            db.collection("users").document(uid).update(
                mapOf(
                    "fullName" to fullName.trim().take(100),
                    "phone" to phone.trim().take(30),
                    "phoneNormalized" to normalizePhone(phone),
                    "linkedSantriNis" to linkedNis.take(300),
                    "linkedSantriNames" to linkedNames.take(500),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateOwnAlumniProfile(profile: CloudAlumniProfile): Result<Unit> {
        val uid = requireUserId()
        val path = "alumni_cloud/${profile.userId.ifBlank { uid }}"
        return try {
            val targetId = profile.userId.ifBlank { uid }
            db.collection("alumni_cloud").document(targetId).update(
                mapOf(
                    "namaLengkap" to profile.namaLengkap.trim().take(100),
                    "jenisKelamin" to if (profile.jenisKelamin == "P") "P" else "L",
                    "tahunMasuk" to profile.tahunMasuk.trim().take(10),
                    "tahunLulus" to profile.tahunLulus.trim().take(10).ifBlank { "2024" },
                    "angkatan" to "Angkatan ${profile.tahunLulus.trim().take(10).ifBlank { "2024" }}",
                    "kelasTerakhir" to profile.kelasTerakhir.trim().take(50),
                    "pekerjaan" to profile.pekerjaan.trim().take(80),
                    "instansi" to profile.instansi.trim().take(100),
                    "kotaDomisili" to profile.kotaDomisili.trim().take(60),
                    "pesanTestimoni" to profile.pesanTestimoni.trim().take(400),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    // --- Super Admin pushes Santri directory lookup index to Cloud for instant Wali Santri sync ---

    suspend fun upsertSingleSantriLookup(s: Santri): Result<Unit> {
        val uid = requireUserId()
        val nisId = sanitizeFirestoreId(s.nis)
        val normPhone = normalizePhone(s.noHpWali)
        val path = "santri_lookup/$nisId"
        return try {
            db.collection("santri_lookup").document(nisId).set(
                mapOf(
                    "ownerId" to uid,
                    "nis" to s.nis.trim().take(40),
                    "namaLengkap" to s.namaLengkap.trim().take(100),
                    "kelas" to s.kelas.trim().take(60).ifBlank { "Umum" },
                    "kelompokKajian" to s.kelompokKajian.trim().take(80),
                    "ustazPengampuNama" to s.ustazPengampuNama.trim().take(100),
                    "waliPhoneNormalized" to normPhone,
                    "status" to s.status.trim().take(30).ifBlank { "Aktif" },
                    "updatedAt" to FieldValue.serverTimestamp()
                ),
                SetOptions.merge()
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteSingleSantriLookup(nis: String): Result<Unit> {
        requireUserId()
        val nisId = sanitizeFirestoreId(nis)
        return try {
            db.collection("santri_lookup").document(nisId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, "santri_lookup/$nisId")
            Result.failure(e)
        }
    }

    suspend fun syncSantriLookupsToCloud(santriList: List<Santri>): Result<Int> {
        val uid = requireUserId()
        var currentPath = "santri_lookup"
        return try {
            val batch = db.batch()
            val phoneBuckets = mutableMapOf<String, Pair<MutableList<String>, MutableList<String>>>()
            var count = 0

            santriList.take(150).forEach { s ->
                val nisId = sanitizeFirestoreId(s.nis)
                val normPhone = normalizePhone(s.noHpWali)
                val ref = db.collection("santri_lookup").document(nisId)
                batch.set(
                    ref,
                    mapOf(
                        "ownerId" to uid,
                        "nis" to s.nis.trim().take(40),
                        "namaLengkap" to s.namaLengkap.trim().take(100),
                        "kelas" to s.kelas.trim().take(60).ifBlank { "Umum" },
                        "kelompokKajian" to s.kelompokKajian.trim().take(80),
                        "ustazPengampuNama" to s.ustazPengampuNama.trim().take(100),
                        "waliPhoneNormalized" to normPhone,
                        "status" to s.status.trim().take(30).ifBlank { "Aktif" },
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                count++
                if (normPhone.length >= 6) {
                    val bucket = phoneBuckets.getOrPut(normPhone) { mutableListOf<String>() to mutableListOf<String>() }
                    if (bucket.first.size < 20) {
                        bucket.first.add(s.nis.trim().take(40))
                        bucket.second.add(s.namaLengkap.trim().take(100))
                    }
                }
            }

            currentPath = "wali_phone_index"
            phoneBuckets.forEach { (normPhone, pair) ->
                val phoneId = sanitizeFirestoreId(normPhone)
                val ref = db.collection("wali_phone_index").document(phoneId)
                batch.set(
                    ref,
                    mapOf(
                        "ownerId" to uid,
                        "phoneNormalized" to normPhone,
                        "santriNisList" to pair.first,
                        "santriNamesList" to pair.second,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }

            batch.commit().await()
            writeAuditLog(
                actorName = auth.currentUser?.displayName ?: "Admin",
                actorRole = if (isBootstrapSuperAdmin()) UserRole.SUPER_ADMIN.code else UserRole.ADMIN.code,
                modul = "Sinkronisasi Santri",
                aksi = "SYNC_SANTRI_LOOKUP",
                detail = "Menyinkronkan $count data santri & ${phoneBuckets.size} indeks no. HP wali ke cloud."
            )
            Result.success(count)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, currentPath)
            Result.failure(e)
        }
    }

    suspend fun writeAuditLog(
        actorName: String,
        actorRole: String,
        modul: String,
        aksi: String,
        detail: String
    ): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Belum login."))
        val docId = "log_${UUID.randomUUID().toString().replace("-", "").take(20)}"
        val path = "cloud_audit_logs/$docId"
        return try {
            db.collection("cloud_audit_logs").document(docId).set(
                mapOf(
                    "actorUid" to uid,
                    "actorName" to actorName.trim().take(100).ifBlank { "Pengguna" },
                    "actorRole" to actorRole.trim().take(50).ifBlank { "USER" },
                    "modul" to modul.trim().take(60),
                    "aksi" to aksi.trim().take(60),
                    "detail" to detail.trim().take(500),
                    "createdAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }
}
