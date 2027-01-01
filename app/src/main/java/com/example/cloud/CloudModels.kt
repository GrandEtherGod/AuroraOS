package com.example.cloud

import androidx.annotation.Keep
import com.example.model.ChronicleEntry
import com.example.model.ClaimLabel
import com.example.model.ClaimLedgerEntry
import com.example.model.ClaimType
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

@Keep
@IgnoreExtraProperties
data class CloudUserProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val displayName: String = "",
    val cleanBuyerFace: Boolean = false,
    val observerOnlyMode: Boolean = true,
    val lastSyncedTick: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class CloudWorldSnapshot(
    @DocumentId val id: String = "",
    val userId: String = "",
    val label: String = "",
    val tick: Long = 0L,
    val healthIndex: Double = 0.0,
    val agentCount: Long = 0L,
    val structureCount: Long = 0L,
    val autoCheckpoint: Boolean = false,
    val serializedWorldJson: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class CloudClaimEntry(
    @DocumentId val id: String = "",
    val userId: String = "",
    val entryIndex: Long = 0L,
    val tick: Long = 0L,
    val claimType: String = "",
    val actorId: String = "",
    val summary: String = "",
    val ruleCited: String = "",
    val outcome: String = "",
    val prevHash: String = "",
    val entryHash: String = "",
    val claimLabel: String = "",
    val recordedAtMs: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null
) {
    fun toDomain(): ClaimLedgerEntry = ClaimLedgerEntry(
        index = entryIndex,
        tick = tick,
        claimType = enumValues<ClaimType>().firstOrNull { it.name == claimType } ?: ClaimType.GRIEVANCE,
        actorId = actorId,
        summary = summary,
        ruleCited = ruleCited,
        outcome = outcome,
        prevHash = prevHash,
        entryHash = entryHash,
        claimLabel = enumValues<ClaimLabel>().firstOrNull { it.name == claimLabel } ?: ClaimLabel.BUILD,
        recordedAtMs = recordedAtMs
    )
}

@Keep
@IgnoreExtraProperties
data class CloudChronicleEntry(
    @DocumentId val id: String = "",
    val userId: String = "",
    val tickStart: Long = 0L,
    val tickEnd: Long = 0L,
    val ledgerHeadHash: String = "",
    val chroniclerText: String = "",
    val oracleInterruptText: String = "",
    val discrepanciesNoted: Long = 0L,
    val residualsNoted: Long = 0L,
    val refusalsNoted: Long = 0L,
    val sourceIsGemini: Boolean = false,
    val modelUsed: String? = null,
    val claimLabel: String = "",
    val recordedAtMs: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null
) {
    fun toDomain(): ChronicleEntry = ChronicleEntry(
        chronicleId = id,
        tickStart = tickStart,
        tickEnd = tickEnd,
        ledgerHeadHash = ledgerHeadHash,
        chroniclerText = chroniclerText,
        oracleInterruptText = oracleInterruptText,
        discrepanciesNoted = discrepanciesNoted.toInt(),
        residualsNoted = residualsNoted.toInt(),
        refusalsNoted = refusalsNoted.toInt(),
        sourceIsGemini = sourceIsGemini,
        modelUsed = modelUsed,
        claimLabel = enumValues<ClaimLabel>().firstOrNull { it.name == claimLabel } ?: ClaimLabel.BUILD,
        recordedAtMs = recordedAtMs
    )
}

enum class CloudSyncStatus(val label: String) {
    CONNECTING("Connecting"),
    SYNCED("Synced"),
    SYNCING("Syncing"),
    ERROR("Sync Error")
}

data class CloudSyncState(
    val userId: String = "",
    val userEmail: String? = null,
    val userDisplayName: String? = null,
    val status: CloudSyncStatus = CloudSyncStatus.CONNECTING,
    val cloudSnapshotCount: Int = 0,
    val cloudClaimCount: Int = 0,
    val cloudChronicleCount: Int = 0,
    val lastSyncedAtMs: Long? = null,
    val lastError: String? = null
)
