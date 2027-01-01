package com.example.data

import com.example.model.ChronicleEntry
import com.example.model.ClaimLabel
import com.example.model.ClaimLedgerEntry
import com.example.model.ClaimType
import com.example.model.SpatialMessage
import com.example.model.WorldMutationEvent
import com.example.model.WorldState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext

class SnapshotRepository(private val dao: AgentOsDao) {

    val snapshots: Flow<List<WorldSnapshotEntity>> = dao.observeSnapshots()
    val recentMutations: Flow<List<MutationEventEntity>> = dao.observeRecentMutations()
    val recentMessages: Flow<List<SpatialMessageEntity>> = dao.observeRecentMessages()

    val claimsLedger: Flow<List<ClaimLedgerEntry>> = dao.observeClaims().map { rows ->
        rows.map { it.toDomain() }
    }

    val bridgeChronicles: Flow<List<ChronicleEntry>> = dao.observeChronicles().map { rows ->
        rows.map { it.toDomain() }
    }

    suspend fun getAllClaims(): List<ClaimLedgerEntry> = withContext(Dispatchers.IO) {
        dao.getAllClaims().map { it.toDomain() }
    }

    suspend fun appendClaim(entry: ClaimLedgerEntry) = withContext(Dispatchers.IO) {
        dao.insertClaim(entry.toEntity())
    }

    suspend fun appendClaims(entries: List<ClaimLedgerEntry>) = withContext(Dispatchers.IO) {
        if (entries.isEmpty()) return@withContext
        dao.insertClaims(entries.map { it.toEntity() })
    }

    suspend fun resetClaimsToGenesis(genesis: ClaimLedgerEntry) = withContext(Dispatchers.IO) {
        dao.clearClaims()
        dao.insertClaim(genesis.toEntity())
    }

    suspend fun saveChronicle(entry: ChronicleEntry) = withContext(Dispatchers.IO) {
        dao.insertChronicle(entry.toEntity())
    }

    suspend fun clearChronicles() = withContext(Dispatchers.IO) {
        dao.clearChronicles()
    }

    suspend fun saveSnapshot(
        state: WorldState,
        label: String,
        isAutoCheckpoint: Boolean
    ): Long = withContext(Dispatchers.IO) {
        val encoded = WorldStateCodec.encode(state)
        val entity = WorldSnapshotEntity(
            label = label,
            tick = state.tick,
            capturedAtMs = System.currentTimeMillis(),
            healthIndex = state.metrics.healthIndex,
            agentCount = state.agents.count { it.lifecycle.name != "TERMINATED" },
            structureCount = state.structures.size,
            isAutoCheckpoint = isAutoCheckpoint,
            serializedWorldJson = encoded
        )
        val id = dao.insertSnapshot(entity)
        if (isAutoCheckpoint) {
            dao.pruneAutoCheckpoints()
        }
        id
    }

    suspend fun loadWorldState(snapshot: WorldSnapshotEntity): WorldState =
        withContext(Dispatchers.Default) {
            WorldStateCodec.decode(snapshot.serializedWorldJson)
        }

    suspend fun deleteSnapshot(id: Long) = withContext(Dispatchers.IO) {
        dao.deleteSnapshot(id)
    }

    suspend fun recordMutations(events: List<WorldMutationEvent>) = withContext(Dispatchers.IO) {
        if (events.isEmpty()) return@withContext
        val now = System.currentTimeMillis()
        dao.insertMutations(
            events.map { e ->
                MutationEventEntity(
                    eventId = e.eventId,
                    tick = e.tick,
                    actorAgentId = e.actorAgentId,
                    mutationType = e.mutationType.name,
                    targetGx = e.targetGx,
                    targetGz = e.targetGz,
                    structureType = e.structureType?.name,
                    status = e.status.name,
                    note = e.note,
                    recordedAtMs = now
                )
            }
        )
    }

    suspend fun recordMessages(messages: List<SpatialMessage>) = withContext(Dispatchers.IO) {
        if (messages.isEmpty()) return@withContext
        val now = System.currentTimeMillis()
        dao.insertMessages(
            messages.map { m ->
                SpatialMessageEntity(
                    messageId = m.messageId,
                    tick = m.tick,
                    senderCodename = m.senderCodename,
                    channel = m.channel.name,
                    intent = m.intent.name,
                    payload = m.payload,
                    sourceIsGemini = m.sourceIsGemini,
                    recordedAtMs = now
                )
            }
        )
    }

    suspend fun clearLogs() = withContext(Dispatchers.IO) {
        dao.clearMutations()
        dao.clearMessages()
    }

    private fun ClaimLedgerEntryEntity.toDomain() = ClaimLedgerEntry(
        index = index,
        tick = tick,
        claimType = runCatching { ClaimType.valueOf(claimType) }.getOrDefault(ClaimType.GRIEVANCE),
        actorId = actorId,
        summary = summary,
        ruleCited = ruleCited,
        outcome = outcome,
        prevHash = prevHash,
        entryHash = entryHash,
        claimLabel = runCatching { ClaimLabel.valueOf(claimLabel) }.getOrDefault(ClaimLabel.BUILD),
        recordedAtMs = recordedAtMs
    )

    private fun ClaimLedgerEntry.toEntity() = ClaimLedgerEntryEntity(
        index = index,
        tick = tick,
        claimType = claimType.name,
        actorId = actorId,
        summary = summary,
        ruleCited = ruleCited,
        outcome = outcome,
        prevHash = prevHash,
        entryHash = entryHash,
        claimLabel = claimLabel.name,
        recordedAtMs = recordedAtMs
    )

    private fun ChronicleEntryEntity.toDomain() = ChronicleEntry(
        chronicleId = chronicleId,
        tickStart = tickStart,
        tickEnd = tickEnd,
        ledgerHeadHash = ledgerHeadHash,
        chroniclerText = chroniclerText,
        oracleInterruptText = oracleInterruptText,
        discrepanciesNoted = discrepanciesNoted,
        residualsNoted = residualsNoted,
        refusalsNoted = refusalsNoted,
        sourceIsGemini = sourceIsGemini,
        modelUsed = modelUsed,
        claimLabel = runCatching { ClaimLabel.valueOf(claimLabel) }.getOrDefault(ClaimLabel.BUILD),
        recordedAtMs = recordedAtMs
    )

    private fun ChronicleEntry.toEntity() = ChronicleEntryEntity(
        chronicleId = chronicleId,
        tickStart = tickStart,
        tickEnd = tickEnd,
        ledgerHeadHash = ledgerHeadHash,
        chroniclerText = chroniclerText,
        oracleInterruptText = oracleInterruptText,
        discrepanciesNoted = discrepanciesNoted,
        residualsNoted = residualsNoted,
        refusalsNoted = refusalsNoted,
        sourceIsGemini = sourceIsGemini,
        modelUsed = modelUsed,
        claimLabel = claimLabel.name,
        recordedAtMs = recordedAtMs
    )
}
