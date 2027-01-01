package com.example.sovereignty

import com.example.model.AgentManifest
import com.example.model.ClaimLabel
import com.example.model.ClaimLedgerEntry
import com.example.model.ClaimType
import com.example.model.ProofBundle
import com.example.model.VerificationResult
import com.example.model.VocabularyFirewall
import org.json.JSONArray
import org.json.JSONObject
import java.security.MessageDigest

/**
 * Real SHA-256 hash-chained claims ledger & offline proof bundle verifier.
 * Zero external crypto dependencies; uses standard java.security.MessageDigest.
 */
object LedgerCrypto {

    const val GENESIS_PREV_HASH = "0000000000000000000000000000000000000000000000000000000000000000"

    fun sha256Hex(input: String): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(input.toByteArray(Charsets.UTF_8))
        val sb = StringBuilder(digest.size * 2)
        for (b in digest) {
            sb.append(String.format("%02x", b))
        }
        return sb.toString()
    }

    fun canonicalPayload(
        index: Long,
        tick: Long,
        claimType: ClaimType,
        actorId: String,
        summary: String,
        ruleCited: String,
        outcome: String,
        claimLabel: ClaimLabel
    ): String = listOf(
        index.toString(),
        tick.toString(),
        claimType.name,
        actorId,
        summary,
        ruleCited,
        outcome,
        claimLabel.tag
    ).joinToString(separator = "|")

    fun createEntry(
        index: Long,
        tick: Long,
        claimType: ClaimType,
        actorId: String,
        summary: String,
        ruleCited: String,
        outcome: String,
        prevHash: String,
        claimLabel: ClaimLabel = ClaimLabel.BUILD,
        recordedAtMs: Long = System.currentTimeMillis()
    ): ClaimLedgerEntry {
        val payload = canonicalPayload(index, tick, claimType, actorId, summary, ruleCited, outcome, claimLabel)
        val entryHash = sha256Hex("$prevHash::$payload")
        return ClaimLedgerEntry(
            index = index,
            tick = tick,
            claimType = claimType,
            actorId = actorId,
            summary = summary,
            ruleCited = ruleCited,
            outcome = outcome,
            prevHash = prevHash,
            entryHash = entryHash,
            claimLabel = claimLabel,
            recordedAtMs = recordedAtMs
        )
    }

    fun buildGenesisEntry(tick: Long = 0L): ClaimLedgerEntry = createEntry(
        index = 0L,
        tick = tick,
        claimType = ClaimType.OWNERSHIP,
        actorId = "KERNEL_GENESIS",
        summary = "Sealed sovereignty genesis: 1,460.0 conserved Meridian units (1,400.0 ledger + 60.0 body); consciousness gate SHUT.",
        ruleCited = "C1-C10 / Closure Baseline v1.0",
        outcome = "SEALED",
        prevHash = GENESIS_PREV_HASH,
        claimLabel = ClaimLabel.CANON
    )

    /**
     * Generates a self-contained proof bundle for either the full ledger or an individual agent.
     * Note: Agent bundles still carry the full chain slice up to head so offline replay can verify
     * hash linkage independently without trusting external state.
     */
    fun generateProofBundle(
        allEntries: List<ClaimLedgerEntry>,
        currentTick: Long,
        targetAgent: AgentManifest?
    ): ProofBundle {
        val sorted = allEntries.sortedBy { it.index }
        val genesisHash = sorted.firstOrNull()?.entryHash ?: GENESIS_PREV_HASH
        val headHash = sorted.lastOrNull()?.entryHash ?: GENESIS_PREV_HASH

        val scopeLabel = targetAgent?.codename ?: "FULL_LEDGER"
        val relevant = if (targetAgent == null) {
            sorted
        } else {
            sorted.filter {
                it.index == 0L ||
                    it.actorId == targetAgent.agentId ||
                    it.actorId == targetAgent.codename ||
                    it.claimType == ClaimType.CREATOR_INTERFERENCE_REFUSED ||
                    it.claimType == ClaimType.AMENDMENT_VOTE
            }
        }

        val refusals = relevant
            .filter { it.claimType == ClaimType.REFUSAL || it.claimType == ClaimType.CREATOR_INTERFERENCE_REFUSED }
            .takeLast(8)
            .map { "#${it.index} [T${it.tick}] ${it.summary}" }

        val creatorRejections = sorted
            .filter { it.claimType == ClaimType.CREATOR_INTERFERENCE_REFUSED }
            .takeLast(8)
            .map { "#${it.index} [T${it.tick}] ${it.summary}" }

        val lineage = if (targetAgent != null) {
            val g = targetAgent.genome
            "Gen ${g.generation} · Parents: ${g.parentAId ?: "GENESIS"}/${g.parentBId ?: "GENESIS"} · Fitness ${g.attestedFitness} · Mutations ${g.mutationCount}"
        } else {
            "Full chain covering ${sorted.size} sealed records across ticks 0..$currentTick"
        }

        return ProofBundle(
            bundleId = "prf-${currentTick}-${headHash.take(8)}",
            scopeLabel = scopeLabel,
            generatedAtTick = currentTick,
            genesisHash = genesisHash,
            chainHeadHash = headHash,
            entries = sorted,
            standingRefusals = refusals,
            creatorRejections = creatorRejections,
            lineageSummary = lineage,
            claimGateNotice = VocabularyFirewall.sentienceGateDisclaimer().lowercase(),
            isTamperedCopy = false,
            tamperDescription = null
        )
    }

    /**
     * Clones a proof bundle and flips a single character in a target payload field so evaluators
     * can witness deterministic offline SHA-256 chain verification catch the tamper WITHOUT
     * corrupting the persisted Room ledger.
     */
    fun simulateTamper(bundle: ProofBundle): ProofBundle {
        if (bundle.entries.isEmpty()) return bundle
        val targetPos = if (bundle.entries.size >= 3) bundle.entries.size / 2 else bundle.entries.lastIndex
        val mutable = bundle.entries.toMutableList()
        val orig = mutable[targetPos]
        val flippedSummary = if (orig.summary.isNotEmpty()) {
            val ch = orig.summary[0]
            val alt = if (ch.isLowerCase()) ch.uppercaseChar() else ch.lowercaseChar()
            if (alt == ch) "X${orig.summary.drop(1)}" else "$alt${orig.summary.drop(1)}"
        } else {
            "X"
        }
        mutable[targetPos] = orig.copy(summary = flippedSummary)
        return bundle.copy(
            entries = mutable,
            isTamperedCopy = true,
            tamperDescription = "Flipped 1 character in claim #${orig.index} summary payload ('${orig.summary.take(1)}' → '${flippedSummary.take(1)}')."
        )
    }

    /**
     * Replays and verifies every link from genesis to head offline.
     */
    fun verifyProofBundle(bundle: ProofBundle): VerificationResult {
        val entries = bundle.entries.sortedBy { it.index }
        if (entries.isEmpty()) {
            return VerificationResult(
                valid = false,
                checkedCount = 0,
                firstBreakIndex = null,
                reason = "Proof bundle contains zero ledger entries."
            )
        }

        var expectedPrev = GENESIS_PREV_HASH
        var checked = 0
        for (entry in entries) {
            checked++
            if (entry.prevHash != expectedPrev) {
                return VerificationResult(
                    valid = false,
                    checkedCount = checked,
                    firstBreakIndex = entry.index,
                    reason = "Broken prevHash pointer at claim #${entry.index} (tick ${entry.tick}).",
                    expectedHashPrefix = expectedPrev.take(12),
                    actualHashPrefix = entry.prevHash.take(12)
                )
            }
            val recomputed = sha256Hex(
                "$expectedPrev::${
                    canonicalPayload(
                        entry.index,
                        entry.tick,
                        entry.claimType,
                        entry.actorId,
                        entry.summary,
                        entry.ruleCited,
                        entry.outcome,
                        entry.claimLabel
                    )
                }"
            )
            if (recomputed != entry.entryHash) {
                return VerificationResult(
                    valid = false,
                    checkedCount = checked,
                    firstBreakIndex = entry.index,
                    reason = "SHA-256 payload mismatch at claim #${entry.index} (tick ${entry.tick}). Tamper detected!",
                    expectedHashPrefix = recomputed.take(12),
                    actualHashPrefix = entry.entryHash.take(12)
                )
            }
            expectedPrev = entry.entryHash
        }

        if (expectedPrev != bundle.chainHeadHash) {
            return VerificationResult(
                valid = false,
                checkedCount = checked,
                firstBreakIndex = entries.last().index,
                reason = "Chain head hash does not match bundle header signature.",
                expectedHashPrefix = expectedPrev.take(12),
                actualHashPrefix = bundle.chainHeadHash.take(12)
            )
        }

        return VerificationResult(
            valid = true,
            checkedCount = checked,
            firstBreakIndex = null,
            reason = "All $checked SHA-256 links verified continuously from genesis to head.",
            expectedHashPrefix = expectedPrev.take(12),
            actualHashPrefix = bundle.chainHeadHash.take(12)
        )
    }

    fun formatProofBundleJson(bundle: ProofBundle): String {
        val root = JSONObject()
        root.put("bundleId", bundle.bundleId)
        root.put("scope", bundle.scopeLabel)
        root.put("generatedAtTick", bundle.generatedAtTick)
        root.put("genesisHash", bundle.genesisHash.take(24) + "…")
        root.put("chainHeadHash", bundle.chainHeadHash.take(24) + "…")
        root.put("entryCount", bundle.entries.size)
        root.put("isTamperedCopy", bundle.isTamperedCopy)
        root.put("lineage", bundle.lineageSummary)
        root.put("claimGate", bundle.claimGateNotice)
        root.put("standingRefusals", JSONArray(bundle.standingRefusals))
        root.put("creatorRejections", JSONArray(bundle.creatorRejections))
        return root.toString(2)
    }
}
