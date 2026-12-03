package me.obbyaddons.items

import java.text.Normalizer
import java.util.Locale

/** Offline item identity. Market price availability is independent of this catalog. */
object SkyblockItemResolver {
    enum class Source { CANONICAL_ID, CATALOG, ALIAS, INVENTORY, AMBIGUOUS, UNKNOWN }

    @JvmRecord
    data class Resolution(
        val original: String,
        val normalized: String,
        val id: String,
        val source: Source,
        val candidates: List<String>,
    )

    private val formatting = Regex("(?i)§[0-9a-fk-orx]")
    private val whitespace = Regex("(?U)\\s+")
    // Explicit legacy spellings from Lootshare's mob reward table.
    private val legacyIds = mapOf(
        "ENCHANTED_LILY_PAD" to "ENCHANTED_WATER_LILY",
        "CONDENSED_LILY_PAD" to "CONDENSED_WATER_LILY",
        "ENCHANTED_RAW_COD" to "ENCHANTED_RAW_FISH",
    )
    private val aliases = mapOf(
        "clay balls" to "CLAY_BALL",
        "ink sacs" to "INK_SACK",
        "lily pads" to "WATER_LILY",
        "enchanted lily pads" to "ENCHANTED_WATER_LILY",
        "bronze bowls" to "BRONZE_BOWL",
        "alligator skins" to "ALLIGATOR_SKIN",
    )
    private val catalog by lazy {
        val names = HashMap<String, MutableSet<String>>()
        val displays = HashMap<String, String>()
        checkNotNull(SkyblockItemResolver::class.java.getResourceAsStream("/items/skyblock.tsv"))
            .bufferedReader().useLines { lines ->
                for (line in lines) {
                    if (line.startsWith("#") || line.isEmpty()) continue
                    val separator = line.indexOf('\t')
                    val id = line.substring(0, separator)
                    val name = line.substring(separator + 1)
                    displays[id] = name
                    names.getOrPut(normalizeName(name)) { HashSet() }.add(id)
                }
            }
        Catalog(displays, names)
    }

    private data class Catalog(val displays: Map<String, String>, val names: Map<String, Set<String>>)

    @JvmStatic
    fun normalizeName(name: String): String =
        whitespace.replace(Normalizer.normalize(formatting.replace(name, ""), Normalizer.Form.NFKC), " ")
            .trim().lowercase(Locale.ROOT)

    @JvmStatic
    fun itemKey(name: String): String = singularShard(normalizeName(name))

    private fun singularShard(normalized: String): String =
        if (normalized.endsWith(" shards")) normalized.dropLast(1) else normalized

    /** Normalize known legacy IDs while retaining dynamic inventory and market IDs. */
    @JvmStatic
    fun canonicalizeId(id: String): String {
        val key = id.trim().uppercase(Locale.ROOT)
        return legacyIds[key] ?: key
    }

    @JvmStatic
    fun displayName(id: String): String? = catalog.displays[canonicalizeId(id)]

    @JvmStatic
    @JvmOverloads
    fun resolve(name: String, observed: Map<String, String> = emptyMap()): Resolution {
        val normalized = normalizeName(name)
        val key = singularShard(normalized)
        val candidates = catalog.names[normalized] ?: catalog.names[key].orEmpty()
        val inventoryId = observed[key]?.let(::canonicalizeId)
        val alias = aliases[normalized]
        val nameMatches = if (candidates.isEmpty() && alias != null) setOf(alias) else candidates
        if (inventoryId == "" || nameMatches.size > 1 ||
            inventoryId != null && nameMatches.isNotEmpty() && inventoryId !in nameMatches
        ) {
            val conflicts = if (inventoryId.isNullOrEmpty()) nameMatches else nameMatches + inventoryId
            return Resolution(name, normalized, "", Source.AMBIGUOUS, conflicts.sorted())
        }
        if (inventoryId != null) return Resolution(name, normalized, inventoryId, Source.INVENTORY, emptyList())
        candidates.singleOrNull()?.let { return Resolution(name, normalized, it, Source.CATALOG, emptyList()) }
        if (alias != null) return Resolution(name, normalized, alias, Source.ALIAS, emptyList())
        val id = canonicalizeId(normalized)
        if (id in catalog.displays) {
            val source = if (normalized.uppercase(Locale.ROOT) in legacyIds) Source.ALIAS else Source.CANONICAL_ID
            return Resolution(name, normalized, id, source, emptyList())
        }
        return Resolution(name, normalized, "", Source.UNKNOWN, emptyList())
    }
}
