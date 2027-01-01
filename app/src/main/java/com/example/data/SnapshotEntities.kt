package com.example.data

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "world_snapshots")
data class WorldSnapshotEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val label: String,
    val tick: Long,
    val capturedAtMs: Long,
    val healthIndex: Float,
    val agentCount: Int,
    val structureCount: Int,
    val isAutoCheckpoint: Boolean,
    val serializedWorldJson: String
)

@Entity(tableName = "mutation_events")
data class MutationEventEntity(
    @PrimaryKey val eventId: String,
    val tick: Long,
    val actorAgentId: String,
    val mutationType: String,
    val targetGx: Int,
    val targetGz: Int,
    val structureType: String?,
    val status: String,
    val note: String,
    val recordedAtMs: Long
)

@Entity(tableName = "spatial_messages")
data class SpatialMessageEntity(
    @PrimaryKey val messageId: String,
    val tick: Long,
    val senderCodename: String,
    val channel: String,
    val intent: String,
    val payload: String,
    val sourceIsGemini: Boolean,
    val recordedAtMs: Long
)

@Entity(tableName = "claims_ledger")
data class ClaimLedgerEntryEntity(
    @PrimaryKey val index: Long,
    val tick: Long,
    val claimType: String,
    val actorId: String,
    val summary: String,
    val ruleCited: String,
    val outcome: String,
    val prevHash: String,
    val entryHash: String,
    val claimLabel: String,
    val recordedAtMs: Long
)

@Entity(tableName = "bridge_chronicles")
data class ChronicleEntryEntity(
    @PrimaryKey val chronicleId: String,
    val tickStart: Long,
    val tickEnd: Long,
    val ledgerHeadHash: String,
    val chroniclerText: String,
    val oracleInterruptText: String,
    val discrepanciesNoted: Int,
    val residualsNoted: Int,
    val refusalsNoted: Int,
    val sourceIsGemini: Boolean,
    val modelUsed: String?,
    val claimLabel: String,
    val recordedAtMs: Long
)
