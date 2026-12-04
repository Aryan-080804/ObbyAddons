package me.obbyaddons.lootshare

import com.google.gson.annotations.SerializedName
import me.obbyaddons.items.SkyblockItemResolver
import java.util.Collections

class LootshareCorrelation(window: Int, private val mode: Mode?, private val scope: Scope?) {
    enum class Confidence { VERIFIED, INFERRED, AMBIGUOUS, UNATTRIBUTED }
    enum class Scope { INVENTORY_ONLY, HISTORICAL_REPLAY }
    enum class Mode { CONSERVATIVE, BALANCED }
    enum class Kind { LOOTSHARE, RARE_DROP, INVENTORY, SACK, ANNOUNCED, BLOCK, RESET, TICK }

    @JvmRecord
    data class Event(
        val kind: Kind?, val tick: Long, val sequence: Long, val nanos: Long,
        @field:SerializedName(value = "pingSequence", alternate = ["ping"]) val pingSequence: Long,
        val timestamp: Long, val itemId: String?, val name: String?, val quantity: Int,
        val color: Int?, val detail: String?, val assistedPlayer: String?, val variant: String?,
    ) {
        constructor(kind: Kind?, tick: Long, sequence: Long, nanos: Long, pingSequence: Long, timestamp: Long,
                    itemId: String?, name: String?, quantity: Int, color: Int?, detail: String?, assistedPlayer: String?) :
            this(kind, tick, sequence, nanos, pingSequence, timestamp, itemId, name, quantity, color, detail, assistedPlayer, null)

        constructor(kind: Kind?, tick: Long, sequence: Long, nanos: Long, pingSequence: Long, timestamp: Long,
                    itemId: String?, name: String?, quantity: Int, color: Int?, detail: String?) :
            this(kind, tick, sequence, nanos, pingSequence, timestamp, itemId, name, quantity, color, detail, null)

        override fun toString(): String =
            "Event[kind=$kind, tick=$tick, sequence=$sequence, nanos=$nanos, pingSequence=$pingSequence, " +
                "timestamp=$timestamp, itemId=$itemId, name=$name, quantity=$quantity, color=$color, " +
                "detail=$detail, assistedPlayer=$assistedPlayer]"
    }

    @JvmRecord
    data class Decision(
        val reward: Event?, val confidence: Confidence?, val reason: String?,
        val evidence: List<Long>?, val tickOffsets: List<Long>?,
    ) {
        override fun toString(): String =
            "Decision[reward=$reward, confidence=$confidence, reason=$reason, evidence=$evidence, tickOffsets=$tickOffsets]"
    }

    constructor(window: Int) : this(window, Mode.CONSERVATIVE)
    constructor(window: Int, mode: Mode?) : this(window, mode, Scope.HISTORICAL_REPLAY)

    private val correlationWindow = window.coerceIn(1, 10)
    private val sackHistory = ArrayList<Event>()
    private val events = ArrayList<Event>()
    private var lastSequence = -1L
    private var processedTick = Long.MIN_VALUE
    private var suppressedUntil = Long.MIN_VALUE
    private var sackSuppressedUntil = Long.MIN_VALUE

    fun add(event: Event) {
        if (scope == Scope.INVENTORY_ONLY && (event.kind == Kind.SACK ||
                event.kind == Kind.BLOCK && (event.detail == "sack withdrawal" || event.detail == "incomplete sack summary"))
        ) return
        if (event.kind == Kind.RESET) {
            events.clear()
            sackHistory.clear()
            sackSuppressedUntil = Long.MIN_VALUE
            lastSequence = -1
            processedTick = Long.MIN_VALUE
            suppressedUntil = Long.MIN_VALUE
            return
        }
        if (event.sequence <= lastSequence || event.tick <= processedTick) return
        lastSequence = event.sequence
        // Legacy captures can repeat a sack item in duplicate hover components.
        if (event.kind == Kind.SACK && event.detail!! == "mixed" && events.any {
                it.kind == Kind.SACK && it.detail!! == "mixed" && it.tick == event.tick && matches(it, event)
            }
        ) return
        if (events.size == MAX_EVENTS) {
            events.clear()
            suppressedUntil = event.tick + 2L * correlationWindow
        }
        if (event.tick > suppressedUntil) {
            events.add(event)
            if (scope == Scope.HISTORICAL_REPLAY && event.kind != Kind.TICK) {
                sackHistory.removeIf { event.nanos - it.nanos > SACK_LOOKBACK_NANOS + 2_000_000_000L }
                if (sackHistory.size == SACK_HISTORY_LIMIT) {
                    sackHistory.clear()
                    sackSuppressedUntil = event.nanos + SACK_LOOKBACK_NANOS
                }
                sackHistory.add(event)
            }
        }
    }

    fun advance(tick: Long): List<Decision> {
        // A competing gain may be on the other side of the same notice.
        val ready = tick - 2L * correlationWindow
        if (events.isEmpty()) {
            processedTick = maxOf(ready, processedTick)
            return java.util.List.of()
        }
        val decisions = ArrayList<Decision>()
        for (event in events) {
            if (event.isReward && event.tick > processedTick && event.tick <= ready && !legacyMenuSubstitution(event)) {
                decisions.add(if (event.kind == Kind.SACK) decideSack(event) else decide(event))
            }
        }
        processedTick = maxOf(ready, processedTick)
        events.removeIf { it.tick < tick - 4L * correlationWindow }
        return decisions
    }

    private fun decide(gain: Event): Decision {
        var notices = events.filter {
            it.kind == Kind.LOOTSHARE && near(it, gain) && (it.name!!.isEmpty() || matches(it, gain))
        }
        val mobNotices = events.filter {
            it.kind == Kind.LOOTSHARE && near(it, gain) && it.detail!! != "critter capture" &&
                gain.tick >= it.tick && inventoryPacketSequence(gain) > it.sequence &&
                LootshareMobRewards.matches(it.name, gain.itemId)
        }
        val namedNotices = notices.filter { it.name!!.isNotEmpty() }
        val mobMatch = namedNotices.isEmpty() && mobNotices.isNotEmpty()
        if (namedNotices.isNotEmpty()) {
            notices = namedNotices
        } else if (mobMatch) {
            if (notices.size > 1) {
                return decision(gain, Confidence.AMBIGUOUS, "mob reward overlaps multiple generic notices", notices)
            }
            notices = mobNotices
        }
        if (notices.isEmpty()) return decision(gain, Confidence.UNATTRIBUTED, "no matching Lootshare notice", notices)
        if (notices.size > 1) return decision(gain, Confidence.AMBIGUOUS, "overlapping Lootshare notices", notices)

        val notice = notices.first()
        val blockers = events.filter {
            it.kind == Kind.BLOCK && (near(it, gain) || near(it, notice)) &&
                (it.name!!.isEmpty() || sameName(it, gain) ||
                    it.detail == "inventory loss or rearrangement" &&
                    it.itemId == "ENCHANTED_BOOK" && gain.itemId == it.itemId)
        }
        if (blockers.isNotEmpty()) {
            return decision(gain, Confidence.AMBIGUOUS, "competing activity: ${blockers.first().detail}", blockers)
        }

        val rare = events.filter { it.kind == Kind.RARE_DROP && near(it, notice) && near(it, gain) }
        if (mobMatch && rare.any { !matches(it, gain) && !corroboratedMobCompanion(notice, it) }) {
            return decision(gain, Confidence.AMBIGUOUS, "competing rare drop during named mob reward", rare)
        }
        val named = notice.name!!.isNotEmpty()
        var corroboration: Event? = null
        var isolated = false
        var balanced = false
        if (!named) {
            val matchingRare = rare.filter { matches(it, gain) }
            if (matchingRare.size > 1) {
                return decision(gain, Confidence.AMBIGUOUS, "multiple matching rare-drop messages", matchingRare)
            }
            corroboration = matchingRare.firstOrNull()
            if (corroboration == null) {
                isolated = rare.isEmpty() && isolatedGain(gain, notice)
                balanced = rare.isEmpty() && !isolated && mode == Mode.BALANCED && sameTickSingleton(gain, notice)
                if (!isolated && !balanced) {
                    return decision(gain, Confidence.UNATTRIBUTED, "no rare drop or isolated inventory gain corroborates notice",
                        rare.ifEmpty { notices })
                }
            }
        }

        val competing = events.filter {
            it.sequence != gain.sequence && it.isReward && !legacyMenuSubstitution(it) && sameRewardItem(it, gain) &&
                (near(it, notice) || corroboration != null && near(it, corroboration))
        }
        if (competing.isNotEmpty()) {
            return decision(gain, Confidence.AMBIGUOUS, "competing inventory or sack rewards for item", competing)
        }
        val reason = when {
            mobMatch -> "post-notice inventory gain matches named mob drop table"
            balanced -> "balanced: single identified same-tick inventory gain with post-notice packet"
            isolated -> "single isolated post-notice inventory gain"
            named -> "exact named reward and quantity"
            else -> "rare drop corroborates generic notice"
        }
        return decision(gain, Confidence.INFERRED, reason, if (corroboration == null) notices else listOf(notice, corroboration))
    }

    private fun corroboratedMobCompanion(notice: Event, rare: Event): Boolean {
        val companions = events.filter {
            it.kind == Kind.INVENTORY && near(it, rare) && near(it, notice) && matches(rare, it) &&
                !legacyMenuSubstitution(it) && inventoryPacketSequence(it) > notice.sequence &&
                LootshareMobRewards.matches(notice.name, it.itemId)
        }
        if (companions.size != 1) return false
        val companion = companions.first()
        return events.none {
            it.kind == Kind.LOOTSHARE && it.sequence != notice.sequence && near(it, companion) &&
                (matches(it, companion) || LootshareMobRewards.matches(it.name, companion.itemId))
        }
    }

    private fun isolatedGain(gain: Event, notice: Event): Boolean =
        gain.kind == Kind.INVENTORY && gain.quantity == 1 && !gain.detail!!.contains("CONTAINER_CONTENT") &&
            gain.tick > notice.tick && inventoryPacketSequence(gain) > notice.sequence &&
            hasNoNearbyRewardEvidence(gain, notice)

    private fun sameTickSingleton(gain: Event, notice: Event): Boolean {
        // A diff alone cannot order the gain against chat, so require packet provenance.
        val packet = inventoryPacketSequence(gain)
        return gain.kind == Kind.INVENTORY && gain.quantity == 1 && gain.itemId!!.isNotEmpty() &&
            gain.tick == notice.tick && packet > notice.sequence && packet < gain.sequence &&
            hasNoNearbyRewardEvidence(gain, notice) &&
            events.none { it.kind == Kind.LOOTSHARE && it.sequence != notice.sequence && near(it, notice) }
    }

    private fun hasNoNearbyRewardEvidence(gain: Event, notice: Event): Boolean =
        events.none {
            it.sequence != gain.sequence && (it.isReward || it.kind == Kind.RARE_DROP) &&
                !legacyMenuSubstitution(it) && near(it, notice)
        }

    private fun legacyMenuSubstitution(gain: Event): Boolean =
        gain.kind == Kind.INVENTORY && gain.detail!!.startsWith("[CONTAINER_SLOT]") &&
            events.any { it.kind == Kind.BLOCK && it.tick == gain.tick && it.itemId == LootshareInventorySlots.MENU_ITEM_ID } &&
            events.count { it.kind == Kind.INVENTORY && it.tick == gain.tick } == 1

    private fun previousSackBatch(gain: Event): Long {
        var previous = Long.MIN_VALUE
        for (event in sackHistory) {
            if (event.tick < gain.tick && (event.kind == Kind.SACK ||
                    event.kind == Kind.BLOCK && event.detail!! == "incomplete sack summary")
            ) previous = maxOf(previous, event.nanos)
        }
        return previous
    }

    private fun sackBatchNotices(gain: Event): List<Event> {
        val previous = previousSackBatch(gain)
        return sackHistory.filter {
            it.kind == Kind.LOOTSHARE && it.nanos >= previous && it.nanos <= gain.nanos &&
                gain.nanos - it.nanos <= SACK_LOOKBACK_NANOS
        }
    }

    private fun sackNotices(gain: Event): List<Event> = sackBatchNotices(gain).filter { matches(it, gain) }

    fun sackMobContext(gain: Event): List<Long> = Collections.unmodifiableList(
        sackBatchNotices(gain).filter { matchesMobReward(it, gain) }.map { it.sequence },
    )

    fun sackCandidateSequences(gain: Event): List<Long> {
        val exact = sackNotices(gain)
        val candidates = if (exact.isEmpty() && gain.detail!! == "isolated") corroboratedSackNotices(gain) else exact
        return Collections.unmodifiableList(candidates.map { it.sequence })
    }

    fun mobContext(gain: Event): List<String> = Collections.unmodifiableList(events.mapNotNull { event ->
        if (event.kind != Kind.LOOTSHARE || !near(event, gain) || event.detail!! == "critter capture") return@mapNotNull null
        val eligible = LootshareMobRewards.eligible(event.name)
        if (eligible.isEmpty()) return@mapNotNull null
        "seq=${event.sequence} shard=${event.name} eligible=${eligible.sorted()} " +
            "itemMatch=${LootshareMobRewards.matches(event.name, gain.itemId)} " +
            "afterNotice=${inventoryPacketSequence(gain) > event.sequence}"
    })

    private fun decideSack(gain: Event): Decision {
        var notices = sackNotices(gain)
        val exact = notices.isNotEmpty()
        val isolated = gain.detail!! == "isolated"
        val completeMixed = gain.detail == "complete mixed"
        if (!exact && isolated && gain.itemId!!.isNotEmpty()) notices = corroboratedSackNotices(gain)
        if (notices.isEmpty()) {
            return decision(gain, Confidence.UNATTRIBUTED, "no exact or independently corroborated sack reward", notices)
        }
        if (notices.size != 1 || gain.itemId!!.isEmpty() || !(isolated || exact && completeMixed) ||
            gain.nanos <= sackSuppressedUntil
        ) {
            return decision(gain, Confidence.AMBIGUOUS,
                "incomplete or ambiguous sack batch, unknown item ID, or competing notices", notices)
        }
        val notice = notices.first()
        val rare = if (exact) null else matchingSackRare(gain, notice).first()
        val competing = sackHistory.filter {
            (it.kind == Kind.INVENTORY && sameRewardItem(it, gain) &&
                it.tick >= notice.tick - correlationWindow && it.tick <= gain.tick + correlationWindow) ||
                (it.kind == Kind.SACK && it.sequence != gain.sequence && it.tick == gain.tick && sameRewardItem(it, gain)) ||
                (it.kind == Kind.BLOCK && ((it.name!!.isEmpty() &&
                    (near(it, notice) || near(it, gain) || rare != null && near(it, rare))) ||
                    (sameName(it, gain) && it.tick >= notice.tick - correlationWindow && it.tick <= gain.tick + correlationWindow)))
        }
        if (competing.isNotEmpty()) {
            return decision(gain, Confidence.AMBIGUOUS, "competing inventory gain or activity in sack reconciliation", competing)
        }
        if (exact) {
            return decision(gain, Confidence.INFERRED, "complete sack row matches exact earlier named reward", notices)
        }
        return decision(gain, Confidence.INFERRED, "isolated sack row corroborated by earlier rare drop and Lootshare notice",
            listOf(notice, rare!!))
    }

    private fun corroboratedSackNotices(gain: Event): List<Event> = sackBatchNotices(gain).filter {
        (it.name!!.isEmpty() || matchesMobReward(it, gain)) && matchingSackRare(gain, it).size == 1
    }

    private fun matchingSackRare(gain: Event, notice: Event): List<Event> {
        val previous = previousSackBatch(gain)
        return sackHistory.filter {
            it.kind == Kind.RARE_DROP && near(it, notice) && it.nanos >= previous && it.nanos <= gain.nanos && matches(it, gain)
        }
    }

    private fun near(first: Event, second: Event): Boolean = Math.abs(first.tick - second.tick) <= correlationWindow

    private val Event.isReward: Boolean get() = kind == Kind.INVENTORY || kind == Kind.SACK

    private fun matchesMobReward(notice: Event, gain: Event): Boolean =
        notice.detail!! != "critter capture" && LootshareMobRewards.matches(notice.name, gain.itemId)

    // Notices use the base ID. Different variants remain competing rewards for a generic notice.
    private fun sameRewardItem(first: Event, second: Event): Boolean {
        if (first.itemId!!.isNotEmpty() && second.itemId!!.isNotEmpty()) {
            return SkyblockItemResolver.canonicalizeId(first.itemId) == SkyblockItemResolver.canonicalizeId(second.itemId)
        }
        return sameName(first, second)
    }

    private fun inventoryPacketSequence(event: Event): Long {
        val detail = event.detail!!
        val start = detail.lastIndexOf(PACKET_SEQUENCE_MARKER)
        if (start < 0) return -1
        return try {
            java.lang.Long.parseLong(detail, start + PACKET_SEQUENCE_MARKER.length, detail.length, 10)
        } catch (_: NumberFormatException) {
            -1
        }
    }

    private fun decision(gain: Event, confidence: Confidence, reason: String, evidence: List<Event>): Decision {
        if (evidence.isEmpty()) return Decision(gain, confidence, reason, noEvidence, noEvidence)
        val sequences = ArrayList<Long>(evidence.size)
        val offsets = ArrayList<Long>(evidence.size)
        for (event in evidence) {
            sequences.add(event.sequence)
            offsets.add(event.tick - gain.tick)
        }
        return Decision(gain, confidence, reason, Collections.unmodifiableList(sequences), Collections.unmodifiableList(offsets))
    }

    private fun matches(notice: Event, gain: Event): Boolean =
        notice.quantity == gain.quantity && sameRewardItem(notice, gain)

    private fun sameName(left: Event, right: Event): Boolean = itemName(left.name) == itemName(right.name)

    companion object {
        private const val MAX_EVENTS = 256
        private const val SACK_HISTORY_LIMIT = 2048
        private const val SACK_LOOKBACK_NANOS = 75_000_000_000L
        private const val PACKET_SEQUENCE_MARKER = "last packet sequence="
        private val noEvidence = Collections.unmodifiableList(emptyList<Long>())

        @JvmStatic
        fun itemName(name: String?): String = SkyblockItemResolver.itemKey(name!!)
    }
}
