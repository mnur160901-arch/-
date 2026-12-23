package com.example.ui.components

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ChildCare
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Payments
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.cloud.AccountStatus
import com.example.data.cloud.CloudUserProfile
import com.example.data.cloud.normalizePhone
import com.example.data.model.KirimanUang
import com.example.data.model.Santri
import com.example.data.model.SantriFinanceHelper
import com.example.data.model.UserAccount
import com.example.data.model.UserRole
import com.example.ui.theme.*
import com.example.util.Formatters

data class WaliSyncSummary(
    val syncedWaliCount: Int,
    val totalWaliAccounts: Int,
    val syncedSantriCount: Int,
    val unsyncedSantriCount: Int,
    val santriWaliPairs: List<Pair<Santri, List<CloudUserProfile>>>,
    val unmatchedCloudWali: List<CloudUserProfile>
)

fun computeWaliSyncSummary(
    santriList: List<Santri>,
    cloudUsers: List<CloudUserProfile>,
    localUsers: List<UserAccount>
): WaliSyncSummary {
    val approvedCloudWali = cloudUsers.filter {
        it.roleCode == UserRole.WALI_SANTRI.code && it.status == AccountStatus.APPROVED
    }
    val pairs = santriList.map { s ->
        val sNis = s.nis.trim().lowercase()
        val sPhoneNorm = normalizePhone(s.noHpWali)
        val matched = approvedCloudWali.filter { w ->
            val nisSet = w.linkedSantriNis.split(",").map { it.trim().lowercase() }.filter { it.isNotBlank() }.toSet()
            (sNis.isNotBlank() && sNis in nisSet) ||
                (sPhoneNorm.length >= 6 && w.phoneNormalized == sPhoneNorm)
        }
        s to matched
    }
    val matchedCloudUids = pairs.flatMap { it.second }.map { it.uid }.toSet()
    val unmatchedCloud = approvedCloudWali.filter { it.uid !in matchedCloudUids }

    return if (approvedCloudWali.isNotEmpty()) {
        val syncedSantri = pairs.count { it.second.isNotEmpty() }
        WaliSyncSummary(
            syncedWaliCount = matchedCloudUids.size,
            totalWaliAccounts = approvedCloudWali.size,
            syncedSantriCount = syncedSantri,
            unsyncedSantriCount = (santriList.size - syncedSantri).coerceAtLeast(0),
            santriWaliPairs = pairs,
            unmatchedCloudWali = unmatchedCloud
        )
    } else {
        // Fallback to local Room links when cloud user directory is not yet populated
        val localWali = localUsers.filter { it.roleCode == UserRole.WALI_SANTRI.code && it.isActive }
        val localSantriIds = santriList.map { it.id }.toSet()
        val matchedLocalSantriIds = mutableSetOf<Int>()
        val syncedLocalWali = localWali.count { w ->
            val linked = w.linkedSantriIds.split(",").mapNotNull { it.trim().toIntOrNull() }.filter { it in localSantriIds }
            matchedLocalSantriIds.addAll(linked)
            linked.isNotEmpty()
        }
        WaliSyncSummary(
            syncedWaliCount = syncedLocalWali,
            totalWaliAccounts = localWali.size,
            syncedSantriCount = matchedLocalSantriIds.size,
            unsyncedSantriCount = (santriList.size - matchedLocalSantriIds.size).coerceAtLeast(0),
            santriWaliPairs = pairs,
            unmatchedCloudWali = emptyList()
        )
    }
}

/**
 * Displays a single santri's money transfers strictly separated by category (Uang Bulanan vs Uang Jajan)
 * without merging across different santri.
 */
@Composable
fun SantriKeuanganDetailCard(
    santriNama: String,
    nis: String,
    entries: List<KirimanUang>,
    canDelete: Boolean = false,
    onDeleteEntry: ((KirimanUang) -> Unit)? = null
) {
    val accepted = entries.filter { it.status == "Diterima" }
    val bulananEntries = entries.filter { SantriFinanceHelper.classifyJenis(it.jenisKiriman) == SantriFinanceHelper.KATEGORI_BULANAN }
    val jajanEntries = entries.filter { SantriFinanceHelper.classifyJenis(it.jenisKiriman) == SantriFinanceHelper.KATEGORI_JAJAN }

    val totalBulananDiterima = accepted
        .filter { SantriFinanceHelper.classifyJenis(it.jenisKiriman) == SantriFinanceHelper.KATEGORI_BULANAN }
        .sumOf { it.nominal }
    val totalJajanDiterima = accepted
        .filter { SantriFinanceHelper.classifyJenis(it.jenisKiriman) == SantriFinanceHelper.KATEGORI_JAJAN }
        .sumOf { it.nominal }

    ElevatedCard(
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        Icons.Outlined.Person,
                        contentDescription = null,
                        tint = FundSantri,
                        modifier = Modifier.size(20.dp)
                    )
                    Column {
                        Text(santriNama, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                        Text("NIS: ${nis.ifBlank { "-" }} • ${entries.size} kiriman tercatat", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
                StatusPill("Per Santri", FundSantri.copy(alpha = 0.12f), FundSantri)
            }

            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = Emerald50,
                    modifier = Modifier.weight(1f)
                ) {
                    Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            Icon(Icons.Outlined.Payments, contentDescription = null, tint = Emerald800, modifier = Modifier.size(14.dp))
                            Text("Uang Bulanan", style = MaterialTheme.typography.labelSmall, color = Emerald900)
                        }
                        Text(
                            Formatters.formatRupiah(totalBulananDiterima),
                            style = MaterialTheme.typography.titleSmall,
                            color = Emerald800,
                            fontWeight = FontWeight.Bold
                        )
                        Text("${bulananEntries.size} transaksi", style = MaterialTheme.typography.labelSmall, color = Emerald700)
                    }
                }
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = Gold50,
                    modifier = Modifier.weight(1f)
                ) {
                    Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            Icon(Icons.Outlined.ChildCare, contentDescription = null, tint = Gold700, modifier = Modifier.size(14.dp))
                            Text("Uang Jajan", style = MaterialTheme.typography.labelSmall, color = Gold700)
                        }
                        Text(
                            Formatters.formatRupiah(totalJajanDiterima),
                            style = MaterialTheme.typography.titleSmall,
                            color = Gold700,
                            fontWeight = FontWeight.Bold
                        )
                        Text("${jajanEntries.size} transaksi", style = MaterialTheme.typography.labelSmall, color = Gold600)
                    }
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            Text("Rincian Setiap Kiriman:", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onSurfaceVariant)

            entries.sortedWith(compareByDescending<KirimanUang> { it.tanggal }.thenByDescending { it.id }).forEach { tx ->
                val kategori = SantriFinanceHelper.classifyJenis(tx.jenisKiriman)
                val isJajan = kategori == SantriFinanceHelper.KATEGORI_JAJAN
                val (stBg, stFg) = semanticStatusColors(tx.status)
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                                StatusPill(
                                    kategori,
                                    if (isJajan) Gold50 else Emerald50,
                                    if (isJajan) Gold700 else Emerald800
                                )
                                StatusPill(tx.status, stBg, stFg)
                            }
                            Text(
                                Formatters.formatRupiah(tx.nominal),
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = if (isJajan) Gold700 else Emerald800
                            )
                        }
                        Text(
                            "${Formatters.formatShortDateId(tx.tanggal)} • Wali: ${tx.waliNama} • ${tx.metode}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        if (tx.nominalBulanan > 0L || tx.nominalUangMakan > 0L) {
                            Text(
                                "Rincian lama — Bulanan: ${Formatters.formatRupiah(tx.nominalBulanan)} • Makan: ${Formatters.formatRupiah(tx.nominalUangMakan)}",
                                style = MaterialTheme.typography.labelSmall,
                                color = Emerald700
                            )
                        }
                        if (tx.catatan.isNotBlank()) {
                            Text("Catatan: ${tx.catatan}", style = MaterialTheme.typography.labelSmall)
                        }
                        if (canDelete && onDeleteEntry != null) {
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                                TextButton(
                                    onClick = { onDeleteEntry(tx) },
                                    modifier = Modifier.testTag("delete_rekap_santri_tx_${tx.id}")
                                ) {
                                    Icon(Icons.Outlined.DeleteOutline, contentDescription = "Hapus kiriman", tint = StatusDanger, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("Hapus", color = StatusDanger, style = MaterialTheme.typography.labelSmall)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
