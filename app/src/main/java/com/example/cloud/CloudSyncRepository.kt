package com.example.cloud

import android.content.Context
import com.example.R
import com.example.data.WorldStateCodec
import com.example.model.ChronicleEntry
import com.example.model.ClaimLedgerEntry
import com.example.model.WorldState
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext

/**
 * User-scoped Cloud Firestore repository using the provisioned named database ID exclusively.
 * Auth is managed solely in the UI layer; writes fail fast via requireUserId().
 */
class CloudSyncRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private fun requireUserId(): String {
        val uid = auth.currentUser?.uid
        if (uid.isNullOrBlank()) {
            throw IllegalStateException("User must be signed in with Google before accessing Firestore.")
        }
        return uid
    }

    private fun sanitizeDocId(raw: String, fallbackPrefix: String): String {
        val cleaned = raw.replace(Regex("[^a-zA-Z0-9_\\-]"), "_")
            .trim('_')
            .take(120)
        return cleaned.ifBlank { "${fallbackPrefix}_${System.currentTimeMillis()}" }
    }

    fun observeUserProfile(userId: String): Flow<CloudUserProfile?> = flow {
        val path = "users/$userId"
        emitAll(
            db.collection("users").document(userId)
                .snapshots()
                .map { snapshot ->
                    if (snapshot.exists()) {
                        snapshot.toObject(
                            CloudUserProfile::class.java,
                            DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                        )
                    } else null
                }
                .catch { error ->
                    logStreamErrorIfActive(error, userId, OperationType.GET, path)
                    throw error
                }
        )
    }

    fun observeSnapshots(userId: String): Flow<List<CloudWorldSnapshot>> = flow {
        val path = "users/$userId/snapshots"
        emitAll(
            db.collection("users").document(userId).collection("snapshots")
                .orderBy("tick", Query.Direction.DESCENDING)
                .limit(25)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        CloudWorldSnapshot::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .catch { error ->
                    logStreamErrorIfActive(error, userId, OperationType.LIST, path)
                    throw error
                }
        )
    }

    fun observeClaims(userId: String): Flow<List<CloudClaimEntry>> = flow {
        val path = "users/$userId/claims"
        emitAll(
            db.collection("users").document(userId).collection("claims")
                .orderBy("entryIndex", Query.Direction.ASCENDING)
                .limit(200)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        CloudClaimEntry::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .catch { error ->
                    logStreamErrorIfActive(error, userId, OperationType.LIST, path)
                    throw error
                }
        )
    }

    fun observeChronicles(userId: String): Flow<List<CloudChronicleEntry>> = flow {
        val path = "users/$userId/chronicles"
        emitAll(
            db.collection("users").document(userId).collection("chronicles")
                .orderBy("recordedAtMs", Query.Direction.DESCENDING)
                .limit(40)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        CloudChronicleEntry::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .catch { error ->
                    logStreamErrorIfActive(error, userId, OperationType.LIST, path)
                    throw error
                }
        )
    }

    private fun logStreamErrorIfActive(
        error: Throwable,
        expectedUid: String,
        op: OperationType,
        path: String
    ) {
        val firestoreError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (firestoreError == null && error is CancellationException) throw error
        val exceptionToLog = firestoreError ?: error
        if (auth.currentUser?.uid == expectedUid) {
            handleFirestoreError(exceptionToLog, op, path)
        }
    }

    suspend fun upsertUserProfile(
        displayName: String,
        cleanBuyerFace: Boolean,
        observerOnlyMode: Boolean,
        lastSyncedTick: Long
    ): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}"
        return try {
            val uid = requireUserId()
            val safeName = displayName.take(100)
            val safeTick = lastSyncedTick.coerceAtLeast(0L)
            val docRef = db.collection("users").document(uid)
            docPath = docRef.path

            val existingSnap = docRef.get().await()
            if (existingSnap.exists()) {
                docRef.update(
                    mapOf(
                        "displayName" to safeName,
                        "cleanBuyerFace" to cleanBuyerFace,
                        "observerOnlyMode" to observerOnlyMode,
                        "lastSyncedTick" to safeTick,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                docRef.set(
                    mapOf(
                        "userId" to uid,
                        "displayName" to safeName,
                        "cleanBuyerFace" to cleanBuyerFace,
                        "observerOnlyMode" to observerOnlyMode,
                        "lastSyncedTick" to safeTick,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    suspend fun saveWorldSnapshot(
        state: WorldState,
        label: String,
        autoCheckpoint: Boolean
    ): Result<String> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/snapshots"
        return try {
            val uid = requireUserId()
            val encoded = withContext(Dispatchers.Default) { WorldStateCodec.encode(state) }
            require(encoded.length <= 900_000) { "World snapshot exceeds Firestore size limit." }
            val docId = sanitizeDocId("snap_${state.tick}_${System.currentTimeMillis()}", "snap")
            val docRef = db.collection("users").document(uid).collection("snapshots").document(docId)
            docPath = docRef.path

            val payload = mapOf(
                "userId" to uid,
                "label" to label.ifBlank { "Checkpoint · Tick ${state.tick}" }.take(120),
                "tick" to state.tick.coerceAtLeast(0L),
                "healthIndex" to state.metrics.healthIndex.toDouble().coerceIn(0.0, 1.0),
                "agentCount" to state.agents.count { it.lifecycle.name != "TERMINATED" }.toLong().coerceIn(0L, 500L),
                "structureCount" to state.structures.size.toLong().coerceIn(0L, 500L),
                "autoCheckpoint" to autoCheckpoint,
                "serializedWorldJson" to encoded,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            docRef.set(payload).await()
            Result.success(docId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteSnapshot(snapshotId: String): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/snapshots/$snapshotId"
        return try {
            val uid = requireUserId()
            val safeId = sanitizeDocId(snapshotId, "snap")
            val docRef = db.collection("users").document(uid).collection("snapshots").document(safeId)
            docPath = docRef.path
            docRef.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    suspend fun appendClaims(entries: List<ClaimLedgerEntry>): Result<Unit> {
        if (entries.isEmpty()) return Result.success(Unit)
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/claims"
        return try {
            val uid = requireUserId()
            val claimsRef = db.collection("users").document(uid).collection("claims")
            // Commit in safe batches under Firestore 500-op limit
            entries.chunked(200).forEach { chunk ->
                val batch = db.batch()
                chunk.forEach { entry ->
                    val docId = sanitizeDocId("claim_${entry.index}", "claim")
                    val docRef = claimsRef.document(docId)
                    docPath = docRef.path
                    val payload = mapOf(
                        "userId" to uid,
                        "entryIndex" to entry.index.coerceAtLeast(0L),
                        "tick" to entry.tick.coerceAtLeast(0L),
                        "claimType" to entry.claimType.name.take(64),
                        "actorId" to entry.actorId.ifBlank { "KERNEL" }.take(80),
                        "summary" to entry.summary.ifBlank { "Claim sealed" }.take(600),
                        "ruleCited" to entry.ruleCited.ifBlank { "C1" }.take(120),
                        "outcome" to entry.outcome.ifBlank { "SEALED" }.take(64),
                        "prevHash" to entry.prevHash.ifBlank { "0" }.take(128),
                        "entryHash" to entry.entryHash.ifBlank { "0" }.take(128),
                        "claimLabel" to entry.claimLabel.name.take(32),
                        "recordedAtMs" to entry.recordedAtMs.coerceAtLeast(0L),
                        "createdAt" to FieldValue.serverTimestamp()
                    )
                    batch.set(docRef, payload)
                }
                batch.commit().await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    suspend fun clearClaims(): Result<Unit> {
        val path = "users/${auth.currentUser?.uid ?: "unauthenticated"}/claims"
        return try {
            val uid = requireUserId()
            val colRef = db.collection("users").document(uid).collection("claims")
            val docs = colRef.limit(200).get().await().documents
            if (docs.isNotEmpty()) {
                val batch = db.batch()
                docs.forEach { batch.delete(it.reference) }
                batch.commit().await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun saveChronicle(entry: ChronicleEntry): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/chronicles"
        return try {
            val uid = requireUserId()
            val docId = sanitizeDocId(entry.chronicleId, "chr")
            val docRef = db.collection("users").document(uid).collection("chronicles").document(docId)
            docPath = docRef.path
            val safeStart = entry.tickStart.coerceAtLeast(0L)
            val safeEnd = entry.tickEnd.coerceAtLeast(safeStart)
            @Suppress("UNCHECKED_CAST")
            val payload = mapOf(
                "userId" to uid,
                "tickStart" to safeStart,
                "tickEnd" to safeEnd,
                "ledgerHeadHash" to entry.ledgerHeadHash.ifBlank { "0" }.take(128),
                "chroniclerText" to entry.chroniclerText.ifBlank { "Chronicle entry sealed." }.take(4000),
                "oracleInterruptText" to entry.oracleInterruptText.ifBlank { "No discrepancies noted." }.take(2000),
                "discrepanciesNoted" to entry.discrepanciesNoted.toLong().coerceIn(0L, 100_000L),
                "residualsNoted" to entry.residualsNoted.toLong().coerceIn(0L, 100_000L),
                "refusalsNoted" to entry.refusalsNoted.toLong().coerceIn(0L, 100_000L),
                "sourceIsGemini" to entry.sourceIsGemini,
                "modelUsed" to entry.modelUsed?.take(100),
                "claimLabel" to entry.claimLabel.name.take(32),
                "recordedAtMs" to entry.recordedAtMs.coerceAtLeast(0L),
                "createdAt" to FieldValue.serverTimestamp()
            ).filterValues { it != null } as Map<String, Any>

            docRef.set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun clearChronicles(): Result<Unit> {
        val path = "users/${auth.currentUser?.uid ?: "unauthenticated"}/chronicles"
        return try {
            val uid = requireUserId()
            val colRef = db.collection("users").document(uid).collection("chronicles")
            val docs = colRef.limit(100).get().await().documents
            if (docs.isNotEmpty()) {
                val batch = db.batch()
                docs.forEach { batch.delete(it.reference) }
                batch.commit().await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun decodeSnapshot(snapshot: CloudWorldSnapshot): WorldState =
        withContext(Dispatchers.Default) {
            WorldStateCodec.decode(snapshot.serializedWorldJson)
        }
}
