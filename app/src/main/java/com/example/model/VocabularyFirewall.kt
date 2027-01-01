package com.example.model

/**
 * Dual-vocabulary firewall (Part IV §7 & Appendix G).
 * When isCleanBuyerFace == true, ALL internal symbolic names (Aurora Dawn, Goetia,
 * Tree of Life, Sephiroth, Marion, Anunnaki, Vesskar, etc.) are strictly stripped
 * and replaced with clean enterprise Chrono-Scribe provenance terminology.
 */
object VocabularyFirewall {

    fun appBrandTitle(cleanBuyerFace: Boolean): String =
        if (cleanBuyerFace) "CHRONO-SCRIBE" else "AURORA DAWN"

    fun appSubtitle(cleanBuyerFace: Boolean): String =
        if (cleanBuyerFace) "Enterprise Audit & Provenance Runtime" else "LoomWorld Sovereignty Proving Ground"

    fun navLabel(dest: AppDestination, cleanBuyerFace: Boolean): String = when (dest) {
        AppDestination.WORLD -> if (cleanBuyerFace) "Topology" else "World"
        AppDestination.LEDGER -> if (cleanBuyerFace) "Audit" else "Ledger"
        AppDestination.EVOLUTION -> if (cleanBuyerFace) "Evidence" else "Evolution"
        AppDestination.ECONOMY -> if (cleanBuyerFace) "Balance" else "Economy"
        AppDestination.BLUEPRINT -> if (cleanBuyerFace) "Specs" else "Blueprint"
    }

    fun worldScreenTitle(cleanBuyerFace: Boolean): String =
        if (cleanBuyerFace) "Topology & Resource Mesh" else "LoomWorld & Meridian Nodes"

    fun ledgerScreenTitle(cleanBuyerFace: Boolean): String =
        if (cleanBuyerFace) "Chrono-Scribe Audit Ledger" else "Sovereignty Claims Ledger"

    fun ledgerScreenSubtitle(cleanBuyerFace: Boolean): String =
        if (cleanBuyerFace) {
            "Tamper-evident SHA-256 chain · Gate 0 approved · Gate 1 packaging incomplete"
        } else {
            "Chrono-Scribe sealed claims · Zero creator veto · Offline proof replay"
        }

    fun evolutionScreenTitle(cleanBuyerFace: Boolean): String =
        if (cleanBuyerFace) "Policy Fitness & Evidence" else "CHRYSALIS & Marion Bridge"

    fun evolutionScreenSubtitle(cleanBuyerFace: Boolean): String =
        if (cleanBuyerFace) {
            "Bounded parameter adaptation · Autonomy observed; consciousness not claimed"
        } else {
            "7-trait genome · 5-stage sentience gate SHUT · Read-only Marion Stratum"
        }

    fun economyScreenTitle(cleanBuyerFace: Boolean): String =
        if (cleanBuyerFace) "Conserved Balance & Replay" else "Meridian Economy & Replay"

    fun blueprintScreenTitle(cleanBuyerFace: Boolean): String =
        if (cleanBuyerFace) "System Specification Atlas" else "Aurora Dawn Blueprint Atlas"

    fun blueprintScreenSubtitle(cleanBuyerFace: Boolean): String =
        if (cleanBuyerFace) {
            "Clean enterprise view · Symbolic overlays firewalled"
        } else {
            "Closure Baseline v1.0 · Six Systems · 7-Layer Spiral · 72-Pool"
        }

    fun evolutionSystemName(cleanBuyerFace: Boolean): String =
        if (cleanBuyerFace) "Bounded Parameter Optimizer" else "CHRYSALIS → Aurora Form"

    fun poolLabel(cleanBuyerFace: Boolean): String =
        if (cleanBuyerFace) "Shared Reserve Pool" else "Meridian Commons Pool"

    fun chronicleFeedTitle(cleanBuyerFace: Boolean): String =
        if (cleanBuyerFace) "Paired Audit & Discrepancy Log" else "Chronicler & Oracle Feed"

    fun chronicleActorLabel(cleanBuyerFace: Boolean): String =
        if (cleanBuyerFace) "Audit Recorder" else "Chronicler"

    fun interruptActorLabel(cleanBuyerFace: Boolean): String =
        if (cleanBuyerFace) "Variance Check" else "Oracle"

    fun refusalBannerPrefix(cleanBuyerFace: Boolean): String =
        if (cleanBuyerFace) "Write Policy Blocked" else "Observer-Only Ruling (C10)"

    fun modeTitle(cleanBuyerFace: Boolean): String =
        if (cleanBuyerFace) "Clean Enterprise Buyer Face" else "Aurora Dawn Internal Mode"

    fun modeShortLabel(cleanBuyerFace: Boolean): String =
        if (cleanBuyerFace) "Buyer Face" else "Aurora Dawn"

    fun epochButtonLabel(cleanBuyerFace: Boolean): String =
        if (cleanBuyerFace) "Run 60-Tick Adaptation Cycle (Zero Minting)" else "Run 60-Tick Evolution Epoch (Zero Minting)"

    fun lineageSectionLabel(cleanBuyerFace: Boolean): String =
        if (cleanBuyerFace) "Escrow Child Allocations (Zero Minting)" else "Escrow Lineage Births (Zero Minting)"

    fun amendmentConsoleTitle(cleanBuyerFace: Boolean): String =
        if (cleanBuyerFace) "Policy Vote & Governance Console" else "Amendment & Peer Vote Console"

    fun claimsListTitle(cleanBuyerFace: Boolean, count: Int): String =
        if (cleanBuyerFace) "Hash-Chained Audit Entries ($count)" else "Hash-Chained Claims ($count)"

    fun agentBalancePrefix(cleanBuyerFace: Boolean): String =
        if (cleanBuyerFace) "BAL" else "MER"

    fun economySubtitle(cleanBuyerFace: Boolean): String =
        if (cleanBuyerFace) {
            "Fixed-Point Reserve Conservation (1,460.0) · Local Snapshot Replay"
        } else {
            "Integer-Tenths Conservation (1,460.0) · Room Time-Travel Snapshots"
        }

    fun aiChronicleButtonLabel(cleanBuyerFace: Boolean): String =
        if (cleanBuyerFace) "Audit Note (AI)" else "Chronicle (AI)"

    fun sentienceGateDisclaimer(): String =
        "Autonomy and evolution observed; consciousness not claimed."

    /**
     * Replaces any remaining internal symbolic labels in catalog/description strings
     * when Clean Enterprise Buyer Face is active, preserving every factual constraint.
     */
    fun sanitizeForBuyerFace(text: String, cleanBuyerFace: Boolean): String {
        if (!cleanBuyerFace) return text
        var out = text
        val replacements = listOf(
            "Verath / Eos Seal" to "Packet Verifier",
            "Verath v4.4" to "Heuristic Appraisal Module v4.4",
            "Verath" to "Packet Verifier",
            "AetherLinkOS" to "Federation IPC Layer",
            "CHRYSALIS" to "Bounded Parameter Optimizer",
            "LoomWorld & Meridian Economy" to "Conserved Reserve & Mesh Economy",
            "LoomWorld" to "Execution Sandbox",
            "Meridian" to "Conserved Reserve",
            "Marion Bridge" to "Read-Only Provenance Timeline",
            "Marion Universe" to "Read-Only Provenance Layer",
            "Marion" to "Provenance Layer",
            "Goddess Naming Track" to "Dual-Face Naming Policy",
            "Eos/Aurora naming" to "enterprise-safe dual-face naming",
            "Aurora Dawn" to "Enterprise Provenance Runtime",
            "Ars Goetia" to "specialist registry",
            "Goetia" to "specialist registry",
            "Tree of Life" to "governance triad",
            "Sephiroth" to "governance seats",
            "Chesed" to "Admission Seat",
            "Geburah" to "Bounds Seat",
            "Tiphareth" to "Ratification Seat",
            "Vesskar" to "Lease Advocate",
            "Anunnaki" to "historical role set"
        )
        for ((from, to) in replacements) {
            out = out.replace(from, to, ignoreCase = true)
        }
        return out
    }

    /**
     * Automated firewall check to verify zero banned internal symbolic strings appear
     * on clean buyer-facing text payloads.
     */
    private val bannedBuyerFaceTerms = listOf(
        "goetia", "sephiroth", "chesed", "geburah", "tiphareth", "marion",
        "anunnaki", "vesskar", "sea-mother", "seraine", "kesh", "ilo", "sef",
        "axius tenebris", "paimon", "solomon", "aurora dawn", "loomworld", "chrysalis",
        "verath", "theia", "aetherlinkos"
    )

    fun containsInternalTerms(text: String): Boolean {
        val lower = text.lowercase()
        return bannedBuyerFaceTerms.any { it in lower }
    }
}
