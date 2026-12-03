package me.obbyaddons.lootshare

import com.google.gson.Gson
import me.obbyaddons.items.SkyblockItemResolver
import me.obbyaddons.lootshare.LootshareCorrelation.Decision
import me.obbyaddons.lootshare.LootshareCorrelation.Event
import me.obbyaddons.lootshare.LootshareCorrelation.Kind
import me.obbyaddons.lootshare.LootshareCorrelation.Mode
import me.obbyaddons.lootshare.LootshareCorrelation.Scope

object LootshareReplay {
    const val MARKER = "[Lootshare event] "
    private val gson = Gson()

    @JvmStatic
    fun encode(event: Event): String = MARKER + gson.toJson(event)

    @JvmStatic
    @JvmOverloads
    fun replay(
        lines: Iterable<String>,
        window: Int,
        mode: Mode = Mode.CONSERVATIVE,
        resolveLegacyNames: Boolean = false,
        scope: Scope = Scope.HISTORICAL_REPLAY,
    ): List<Decision> {
        val engine = LootshareCorrelation(window, mode, scope)
        val decisions = ArrayList<Decision>()
        for (line in lines) {
            val marker = line.indexOf(MARKER)
            if (marker < 0) continue
            val event = gson.fromJson(line.substring(marker + MARKER.length), Event::class.java)
            if (event.kind() == Kind.TICK) {
                decisions.addAll(engine.advance(event.tick()))
            } else {
                engine.add(if (resolveLegacyNames) withCanonicalId(event) else event)
            }
        }
        return decisions
    }

    // Old captures do not preserve the observed-name catalog, so use the offline metadata.
    private fun withCanonicalId(event: Event): Event {
        val id = when {
            event.itemId().isNotEmpty() -> SkyblockItemResolver.canonicalizeId(event.itemId())
            event.name().isNotEmpty() && event.kind() in nameOnlyRewards ->
                SkyblockItemResolver.resolve(event.name()).id
            else -> return event
        }
        if (id == event.itemId()) return event
        return Event(event.kind(), event.tick(), event.sequence(), event.nanos(), event.pingSequence(),
            event.timestamp(), id, event.name(), event.quantity(), event.color(), event.detail(), event.assistedPlayer())
    }

    private val nameOnlyRewards = setOf(Kind.SACK, Kind.LOOTSHARE, Kind.RARE_DROP)
}
