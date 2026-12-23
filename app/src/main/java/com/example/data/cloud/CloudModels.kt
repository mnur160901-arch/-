package com.example.data.cloud

import android.util.Log
import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp
import kotlinx.coroutines.CancellationException
import org.json.JSONArray
import org.json.JSONObject

const val BOOTSTRAP_SUPER_ADMIN_EMAIL = "khobarmubtada0901@gmail.com"
const val FIREBASE_PROJECT_ID = "gen-lang-client-0370059362"

object AccountStatus {
    const val PENDING = "PENDING"
    const val APPROVED = "APPROVED"
    const val REJECTED = "REJECTED"
}

fun normalizePhone(raw: String): String {
    val digits = raw.filter { it.isDigit() }
    return when {
        digits.startsWith("62") -> "0" + digits.removePrefix("62")
        digits.startsWith("8") && digits.length >= 9 -> "0$digits"
        else -> digits
    }.take(24)
}

fun sanitizeFirestoreId(raw: String): String {
    return raw.trim()
        .replace(Regex("[^a-zA-Z0-9_\\-]"), "_")
        .take(120)
        .ifBlank { "item" }
}

sealed interface CloudUiState<out T> {
    data object Loading : CloudUiState<Nothing>
    data class Success<T>(val data: T) : CloudUiState<T>
    data class Error(val message: String) : CloudUiState<Nothing>
}

@Keep
@IgnoreExtraProperties
data class CloudUserProfile(
    @DocumentId val id: String = "",
    val uid: String = "",
    val fullName: String = "",
    val googleName: String = "",
    val email: String = "",
    val phone: String = "",
    val phoneNormalized: String = "",
    val roleCode: String = "WALI_SANTRI",
    val status: String = AccountStatus.PENDING,
    val linkedSantriNis: String = "",
    val linkedSantriNames: String = "",
    val approvalNote: String = "",
    val approvedBy: String = "",
    val authProvider: String = "google.com",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class CloudAlumniProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val nis: String = "",
    val namaLengkap: String = "",
    val jenisKelamin: String = "L",
    val tahunMasuk: String = "",
    val tahunLulus: String = "",
    val angkatan: String = "",
    val kelasTerakhir: String = "",
    val pekerjaan: String = "",
    val instansi: String = "",
    val kotaDomisili: String = "",
    val pesanTestimoni: String = "",
    val visibility: String = "ALUMNI_NETWORK",
    val verified: Boolean = true,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class SantriLookup(
    @DocumentId val id: String = "",
    val ownerId: String = "",
    val nis: String = "",
    val namaLengkap: String = "",
    val kelas: String = "",
    val kelompokKajian: String = "",
    val ustazPengampuNama: String = "",
    val waliPhoneNormalized: String = "",
    val status: String = "Aktif",
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class CloudUstazProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val kodeUstaz: String = "",
    val namaLengkap: String = "",
    val jenisKelamin: String = "L",
    val noHp: String = "",
    val email: String = "",
    val alamat: String = "",
    val keahlian: String = "",
    val kelompokKajian: String = "",
    @get:com.google.firebase.firestore.PropertyName("isActive")
    @com.google.firebase.firestore.PropertyName("isActive")
    val isActive: Boolean = true,
    val visibility: String = "PESANTREN_STAFF",
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class WaliPhoneIndex(
    @DocumentId val id: String = "",
    val ownerId: String = "",
    val phoneNormalized: String = "",
    val santriNisList: List<String> = emptyList(),
    val santriNamesList: List<String> = emptyList(),
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class CloudAuditLog(
    @DocumentId val id: String = "",
    val actorUid: String = "",
    val actorName: String = "",
    val actorRole: String = "",
    val modul: String = "",
    val aksi: String = "",
    val detail: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class AppMetaConfig(
    @DocumentId val id: String = "",
    val developerEmail: String = BOOTSTRAP_SUPER_ADMIN_EMAIL,
    val projectId: String = FIREBASE_PROJECT_ID,
    val databaseId: String = "",
    val appName: String = "MY RIMUT",
    val syncNote: String = "",
    @ServerTimestamp val updatedAt: Timestamp? = null
)

enum class OperationType(val value: String) {
    CREATE("create"),
    UPDATE("update"),
    DELETE("delete"),
    LIST("list"),
    GET("get"),
    WRITE("write"),
}

fun handleFirestoreError(exception: Throwable, operationType: OperationType, path: String?): String {
    val causes = generateSequence(exception) { it.cause }
    val rootError = causes.firstOrNull { it is FirebaseFirestoreException }
        ?: causes.firstOrNull { it !is CancellationException }
        ?: exception

    val auth = FirebaseAuth.getInstance()
    val currentUser = auth.currentUser

    val providerInfoList = currentUser?.providerData?.map { provider ->
        JSONObject().apply {
            put("providerId", provider.providerId)
            put("email", provider.email)
        }
    } ?: emptyList()

    val authInfoJson = JSONObject().apply {
        put("userId", currentUser?.uid)
        put("email", currentUser?.email)
        put("emailVerified", currentUser?.isEmailVerified)
        put("tenantId", currentUser?.tenantId)
        put("providerInfo", JSONArray(providerInfoList))
    }

    val errorInfoJson = JSONObject().apply {
        put("error", rootError.message ?: rootError.toString())
        put("operationType", operationType.value)
        put("path", path)
        put("authInfo", authInfoJson)
    }

    val jsonString = errorInfoJson.toString()
    Log.e("FirestoreError", "Firestore Error: $jsonString")
    return jsonString
}
