package me.obbyaddons.lootshare

import me.obbyaddons.items.SkyblockItemResolver
import me.obbyaddons.lootshare.LootshareCorrelation.Confidence
import me.obbyaddons.lootshare.LootshareCorrelation.Decision
import me.obbyaddons.lootshare.LootshareCorrelation.Kind
import me.obbyaddons.lootshare.LootshareStats.Drop
import me.obbyaddons.lootshare.LootshareStats.Item

internal class LootshareStatsState(saved: List<Drop?>) {
    private val lifetime = ArrayList<Drop>()
    private val lifetimeItems = HashMap<String, Item>()
    private val sessionItems = HashMap<String, Item>()
    private val lifetimeVerified = HashMap<String, Item>()
    private val sessionVerified = HashMap<String, Item>()
    private val lifetimeAnnounced = HashMap<String, Long>()
    private val sessionAnnounced = HashMap<String, Long>()
    private var sessionStart = 0L
    private var verifiedSessionStart = 0L

    init {
        for (drop in saved) {
            if (drop == null || !drop.valid()) continue
            lifetime.add(drop)
            if (drop.destination() == Kind.ANNOUNCED) {
                addAnnouncement(lifetimeAnnounced, drop)
            } else {
                val id = itemKey(drop)
                add(lifetimeItems, id, drop)
                if (drop.confidence() == Confidence.VERIFIED) add(lifetimeVerified, id, drop)
            }
        }
    }

    fun record(drop: Drop) {
        require(drop.valid()) { "Invalid Lootshare drop" }
        lifetime.add(drop)
        if (drop.destination() == Kind.ANNOUNCED) {
            addAnnouncement(lifetimeAnnounced, drop)
            addAnnouncement(sessionAnnounced, drop)
            return
        }
        val timestamp = drop.timestamp()
        sessionStart = if (sessionStart == 0L) timestamp else minOf(sessionStart, timestamp)
        val id = itemKey(drop)
        add(lifetimeItems, id, drop)
        add(sessionItems, id, drop)
        if (drop.confidence() == Confidence.VERIFIED) {
            verifiedSessionStart = if (verifiedSessionStart == 0L) timestamp else minOf(verifiedSessionStart, timestamp)
            add(lifetimeVerified, id, drop)
            add(sessionVerified, id, drop)
        }
    }

    fun resetSession() {
        sessionItems.clear()
        sessionVerified.clear()
        sessionAnnounced.clear()
        sessionStart = 0
        verifiedSessionStart = 0
    }

    fun announced(showLifetime: Boolean): Map<String, Long> =
        java.util.Map.copyOf(if (showLifetime) lifetimeAnnounced else sessionAnnounced)

    fun history(): List<Drop> = java.util.List.copyOf(lifetime)

    fun items(showLifetime: Boolean, verifiedOnly: Boolean): List<Item> {
        val totals = if (verifiedOnly) {
            if (showLifetime) lifetimeVerified else sessionVerified
        } else {
            if (showLifetime) lifetimeItems else sessionItems
        }
        return java.util.List.copyOf(totals.values)
    }

    fun sessionStart(verifiedOnly: Boolean): Long = if (verifiedOnly) verifiedSessionStart else sessionStart

    private fun addAnnouncement(totals: MutableMap<String, Long>, drop: Drop) {
        val id = drop.itemId() ?: SkyblockItemResolver.resolve(drop.name()).id
        val display = if (id.isEmpty()) null else SkyblockItemResolver.displayName(id)
        val name = display ?: drop.name()
        val key = if (name.endsWith(" Shards")) name.dropLast(1) else name
        totals.merge(key, drop.quantity().toLong()) { total, quantity -> total + quantity }
    }

    private fun itemKey(drop: Drop): String {
        val id = SkyblockItemResolver.canonicalizeId(drop.itemId())
        val variant = drop.variant()
        return if (id == "ENCHANTED_BOOK" && !variant.isNullOrEmpty()) "$id|$variant" else id
    }

    private fun displayName(drop: Drop): String {
        val variant = drop.variant()
        if (drop.itemId() != "ENCHANTED_BOOK" || variant.isNullOrEmpty()) return drop.name()
        return variant.split(',').joinToString(", ") { enchantment ->
            val id = enchantment.substringBefore('=').removePrefix("minecraft:")
            val name = id.split('_').joinToString(" ") { it.replaceFirstChar(Char::titlecase) }
            "$name ${enchantment.substringAfter('=')}"
        } + " · ${drop.name()}"
    }

    private fun add(items: MutableMap<String, Item>, id: String, drop: Drop) {
        val priced = if (drop.unitValue() == null) 0 else drop.quantity().toLong()
        val value = if (priced == 0L) 0.0 else priced * drop.unitValue()
        val inferred = drop.confidence() == Confidence.INFERRED
        val quantity = drop.quantity().toLong()
        val sack = if (drop.destination() == Kind.SACK) quantity else 0L
        val inferredQuantity = if (inferred) quantity else 0L
        val inferredValue = if (inferred) value else 0.0
        val old = items[id]
        val updated = if (old == null) {
            Item(displayName(drop), quantity, priced, value, drop.color(), inferredQuantity, sack, inferredValue)
        } else {
            Item(if (drop.variant() == null) drop.name() else old.name(), old.quantity() + quantity, old.pricedQuantity() + priced,
                old.value() + value, drop.color() ?: old.color(),
                old.inferredQuantity() + inferredQuantity, old.sackQuantity() + sack,
                old.inferredValue() + inferredValue)
        }
        // Keep the original HashMap.merge behavior for collision and resize ordering.
        items.merge(id, updated) { _, replacement -> replacement }
    }

    companion object {
        @JvmStatic
        fun tracksInventoryDecision(decision: Decision, experimental: Boolean): Boolean =
            decision.reward!!.kind == Kind.INVENTORY &&
                (decision.confidence == Confidence.VERIFIED || experimental && decision.confidence == Confidence.INFERRED)

        @JvmStatic
        fun announcedDrop(notice: LootshareNotices.Item, timestamp: Long): Drop {
            val id = SkyblockItemResolver.resolve(notice.name).id
            return Drop(id.ifEmpty { null }, notice.name, notice.quantity, timestamp, null, null,
                Confidence.VERIFIED, Kind.ANNOUNCED)
        }

        @JvmStatic
        fun validDrop(drop: Drop): Boolean {
            val name = drop.name()
            if (name == null || name.all(Character::isWhitespace) || drop.quantity() <= 0 || drop.timestamp() <= 0) return false
            if (drop.destination() == Kind.ANNOUNCED) {
                return drop.unitValue() == null && drop.confidence() == Confidence.VERIFIED
            }
            val id = drop.itemId()
            val value = drop.unitValue()
            return id != null && !id.all(Character::isWhitespace) && (value == null || value.isFinite() && value > 0) &&
                (drop.confidence() == Confidence.VERIFIED || drop.confidence() == Confidence.INFERRED) &&
                (drop.destination() == Kind.INVENTORY || drop.destination() == Kind.SACK)
        }
    }
}
