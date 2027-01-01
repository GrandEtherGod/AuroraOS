package com.example.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface AgentOsDao {
    @Query("SELECT * FROM world_snapshots ORDER BY tick DESC, capturedAtMs DESC")
    fun observeSnapshots(): Flow<List<WorldSnapshotEntity>>

    @Query("SELECT * FROM world_snapshots WHERE id = :id LIMIT 1")
    suspend fun getSnapshotById(id: Long): WorldSnapshotEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSnapshot(snapshot: WorldSnapshotEntity): Long

    @Query("DELETE FROM world_snapshots WHERE id = :id")
    suspend fun deleteSnapshot(id: Long)

    @Query("DELETE FROM world_snapshots WHERE isAutoCheckpoint = 1 AND id NOT IN (SELECT id FROM world_snapshots WHERE isAutoCheckpoint = 1 ORDER BY tick DESC LIMIT 18)")
    suspend fun pruneAutoCheckpoints()

    @Query("SELECT * FROM mutation_events ORDER BY tick DESC, recordedAtMs DESC LIMIT 60")
    fun observeRecentMutations(): Flow<List<MutationEventEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertMutations(events: List<MutationEventEntity>)

    @Query("SELECT * FROM spatial_messages ORDER BY tick DESC, recordedAtMs DESC LIMIT 60")
    fun observeRecentMessages(): Flow<List<SpatialMessageEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertMessages(messages: List<SpatialMessageEntity>)

    @Query("DELETE FROM mutation_events")
    suspend fun clearMutations()

    @Query("DELETE FROM spatial_messages")
    suspend fun clearMessages()

    @Query("SELECT * FROM claims_ledger ORDER BY `index` ASC")
    fun observeClaims(): Flow<List<ClaimLedgerEntryEntity>>

    @Query("SELECT * FROM claims_ledger ORDER BY `index` ASC")
    suspend fun getAllClaims(): List<ClaimLedgerEntryEntity>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertClaim(entry: ClaimLedgerEntryEntity)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertClaims(entries: List<ClaimLedgerEntryEntity>)

    @Query("DELETE FROM claims_ledger")
    suspend fun clearClaims()

    @Query("SELECT * FROM bridge_chronicles ORDER BY tickEnd DESC, recordedAtMs DESC LIMIT 40")
    fun observeChronicles(): Flow<List<ChronicleEntryEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertChronicle(entry: ChronicleEntryEntity)

    @Query("DELETE FROM bridge_chronicles")
    suspend fun clearChronicles()
}
