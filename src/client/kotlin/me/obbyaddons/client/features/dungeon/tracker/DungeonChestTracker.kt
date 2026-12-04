package me.obbyaddons.client.features.dungeon.tracker

import net.minecraft.client.Minecraft
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen
import net.minecraft.core.component.DataComponents
import net.minecraft.util.ProblemReporter
import net.minecraft.world.item.ItemStack
import net.minecraft.world.level.Level
import net.minecraft.world.level.storage.TagValueOutput
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap
import java.util.regex.Pattern

object DungeonChestTracker {
    private val lootIconCache = ConcurrentHashMap<String, ItemStack>()
    private val coinPattern = Pattern.compile(
        """([\d,]+(?:\.\d+)?)\s*([KMB])?\s*COINS?""", Pattern.CASE_INSENSITIVE,
    )
    private val essencePattern = Pattern.compile(
        """(?i)(WITHER|UNDEAD|SPIDER|DRAGON|ICE|DIAMOND|GOLD|CRIMSON|FOREST)\s+ESSENCE(?:\s*[xX×]\s*(\d+))?""",
    )
    private val enchantLinePattern = Pattern.compile("""^(.+?)\s+([IVX]+)$""", Pattern.CASE_INSENSITIVE)
    private val quantitySuffix = Regex("""(?i)\s+[x×]\d+$""")
    private val nonIdCharacters = Regex("[^A-Z0-9]+")
    private val ultimateEnchants = setOf(
        "BANK", "BOBBIN_TIME", "CHIMERA", "COMBO", "DUPLEX", "FATAL_TEMPO", "FIRST_IMPRESSION",
        "FLASH", "FLOWSTATE", "HABANERO_TACTICS", "INFERNO", "JERRY", "ULTIMATE_JERRY", "LAST_STAND",
        "LEGION", "MISSILE", "NO_PAIN_NO_GAIN", "ONE_FOR_ALL", "REFRIGERATE", "REND", "SOUL_EATER",
        "SWARM", "THE_ONE", "ULTIMATE_WISE", "WISDOM",
    )

    @JvmStatic
    fun scan(screen: AbstractContainerScreen<*>?): ChestSnapshot? {
        if (screen == null || DungeonRewardContext.getCurrentRewardRun() == null) return null
        val menu = screen.menu ?: return null
        return scan(screen, readRewardMenu(menu))
    }

    internal fun scan(screen: AbstractContainerScreen<*>, slots: List<DungeonRewardSlot>): ChestSnapshot? {
        if (DungeonRewardContext.getCurrentRewardRun() == null) return null
        val firstControl = slots.indexOfFirst(::containsRewardControlText)
        if (firstControl < 0) return null

        val title = detectChestTitle(screen, slots)
        val items = ArrayList<DungeonLootItem>()
        var cost = 0L
        val level = Minecraft.getInstance().level

        for (index in slots.indices) {
            val slot = slots[index]
            if (slot.playerInventory) continue
            val stack = slot.stack
            cost = maxOf(cost, parseChestCost(slot.lore()))
            if (index == firstControl || index > firstControl && containsRewardControlText(slot)) continue

            val skyblockId = stack.get(DataComponents.CUSTOM_DATA)?.copyTag()?.getStringOr("id", "").orEmpty()
            val essence = getEssenceInfo(slot)
            val book = if ("ENCHANTED_BOOK".equals(skyblockId, ignoreCase = true)) {
                parseEnchantedBook(slot.lore(), needsPriceId = essence == null)
            } else null
            val displayName = book?.displayName ?: slot.name()
            var itemId = when {
                essence != null -> "ESSENCE_${essence.type}"
                book?.priceId != null -> {
                    println("[ObbyAddons] Enchanted book resolved: ${book.priceId}")
                    book.priceId
                }
                else -> normalizeShardId(skyblockId.uppercase(Locale.ROOT), skyblockId)
            }
            if (itemId.all(Character::isWhitespace)) {
                itemId = getFallbackItemId(displayName)
                if (itemId.all(Character::isWhitespace)) continue
                println("[ObbyAddons] Reward item using fallback ID: $displayName -> $itemId")
            }
            if (isIgnoredMenuItem(itemId)) continue

            val quantity = essence?.quantity ?: stack.count.coerceAtLeast(1)
            val price = PriceProvider.getPriceCoins(itemId)
            val icon = stack.copy().apply { count = 1 }
            lootIconCache[itemId] = icon
            val iconData = if (level == null) "" else serializeLootIcon(icon, level)
            items.add(DungeonLootItem(itemId, displayName, quantity, price, iconData))
        }

        if (items.isEmpty()) return null
        println("[ObbyAddons] Reward chest scan: $title / loot=${items.size} / cost=$cost")
        return ChestSnapshot(title, cost, items)
    }

    @JvmStatic
    fun getLootIcon(itemId: String?): ItemStack {
        if (itemId == null || itemId.all(Character::isWhitespace)) return ItemStack.EMPTY
        return lootIconCache[itemId]?.copy() ?: ItemStack.EMPTY
    }

    private fun serializeLootIcon(icon: ItemStack, level: Level): String {
        try {
            val output = TagValueOutput.createWithContext(ProblemReporter.DISCARDING, level.registryAccess())
            output.store(ItemStack.MAP_CODEC, icon)
            return output.buildResult().toString()
        } catch (exception: Exception) {
            System.err.println("[ObbyAddons] Failed to serialize dungeon loot icon.")
            exception.printStackTrace()
            return ""
        }
    }

    private fun getFallbackItemId(displayName: String?): String {
        if (displayName == null || displayName.all(Character::isWhitespace)) return ""
        val name = quantitySuffix.replaceFirst(displayName.trim { it <= ' ' }, "")
            .uppercase(Locale.ROOT).replace("’S", "").replace("'S", "").replace("’", "").replace("'", "")
        val normalized = nonIdCharacters.replace(name, "_").trim('_')
        return normalizeShardId(normalized, normalized)
    }

    private fun normalizeShardId(upper: String, original: String): String = when (upper) {
        "APEX_DRAGON_SHARD" -> "SHARD_APEX_DRAGON"
        "POWER_DRAGON_SHARD" -> "SHARD_POWER_DRAGON"
        "BONZO_SHARD" -> "SHARD_BONZO"
        "SCARF_SHARD" -> "SHARD_SCARF"
        "THORN_SHARD" -> "SHARD_THORN"
        else -> original
    }

    private fun parseEnchantedBook(lines: List<String>?, needsPriceId: Boolean): EnchantedBook? {
        if (lines == null) return null
        var displayName: String? = null
        for (line in lines) {
            val match = enchantLinePattern.matcher(line.trim { it <= ' ' })
            if (!match.matches()) continue
            if (displayName == null) displayName = "Enchanted Book (${match.group(1)} ${match.group(2)})"
            if (!needsPriceId) break
            val name = normalizeEnchantName(match.group(1))
            val level = romanToInt(match.group(2))
            if (name.isEmpty() || level <= 0) continue
            val bazaar = if (name == "DUPLEX") "REITERATE" else name
            val prefix = if ((name in ultimateEnchants || bazaar in ultimateEnchants) && !bazaar.startsWith("ULTIMATE_")) {
                "ENCHANTMENT_ULTIMATE_"
            } else "ENCHANTMENT_"
            return EnchantedBook(displayName, "$prefix${bazaar}_$level")
        }
        return displayName?.let { EnchantedBook(it, null) }
    }

    private fun normalizeEnchantName(name: String?): String {
        if (name == null) return ""
        val upper = name.trim { it <= ' ' }.uppercase(Locale.ROOT).replace("'", "")
        return nonIdCharacters.replace(upper, "_").trim('_')
    }

    private fun getEssenceInfo(slot: DungeonRewardSlot): EssenceInfo? {
        parseEssence(slot.name())?.let { return it }
        val lines = slot.lore() ?: return null
        for (line in lines) parseEssence(line)?.let { return it }
        return null
    }

    private fun parseEssence(text: String?): EssenceInfo? {
        if (text == null || text.all(Character::isWhitespace)) return null
        val match = essencePattern.matcher(text)
        if (!match.find()) return null
        val quantity = match.group(2)?.toIntOrNull() ?: 1
        return EssenceInfo(match.group(1).uppercase(Locale.ROOT), quantity.coerceAtLeast(1))
    }

    private fun containsRewardControlText(slot: DungeonRewardSlot): Boolean {
        if (isRewardControlText(slot.name().uppercase(Locale.ROOT))) return true
        val lines = slot.lore() ?: return false
        return lines.any { isRewardControlText(it.trim { char -> char <= ' ' }.uppercase(Locale.ROOT)) }
    }

    private fun isRewardControlText(text: String): Boolean =
        text.contains("OPEN REWARD CHEST") || text.contains("CLICK TO OPEN") || text.contains("OPEN CHEST") ||
            text.contains("ALREADY OPENED") || text.contains("REROLL CHEST") || text.contains("REROLL REWARDS")

    private fun detectChestTitle(screen: AbstractContainerScreen<*>, slots: List<DungeonRewardSlot>): String {
        val screenTitle = screen.title.string
        detectChestTitleFromText(screenTitle).takeIf { it.isNotEmpty() }?.let { return it }
        for (slot in slots) {
            detectChestTitleFromText(slot.name()).takeIf { it.isNotEmpty() }?.let { return it }
            val lines = slot.lore() ?: continue
            for (line in lines) detectChestTitleFromText(line).takeIf { it.isNotEmpty() }?.let { return it }
        }
        return screenTitle.trim { it <= ' ' }
    }

    private fun detectChestTitleFromText(text: String?): String {
        val title = text?.uppercase(Locale.ROOT) ?: return ""
        return when {
            title.contains("BEDROCK CHEST") -> "Bedrock Chest"
            title.contains("OBSIDIAN CHEST") -> "Obsidian Chest"
            title.contains("EMERALD CHEST") -> "Emerald Chest"
            title.contains("DIAMOND CHEST") -> "Diamond Chest"
            title.contains("GOLD CHEST") -> "Gold Chest"
            title.contains("WOOD CHEST") -> "Wood Chest"
            title.contains("FREE CHEST") -> "Free Chest"
            title.contains("PAID CHEST") -> "Paid Chest"
            else -> ""
        }
    }

    private fun parseChestCost(lines: List<String>?): Long {
        if (lines == null) return 0
        for (line in lines) {
            val value = parseCoinsFromLine(line)
            if (value > 0) return value
        }
        return 0
    }

    private fun parseCoinsFromLine(line: String?): Long {
        if (line == null || line.all(Character::isWhitespace)) return 0
        val match = coinPattern.matcher(line.uppercase(Locale.ROOT))
        if (!match.find()) return 0
        val value = match.group(1).replace(",", "").toDoubleOrNull() ?: return 0
        val multiplier = when (match.group(2)?.uppercase(Locale.ROOT)) {
            "K" -> 1_000.0
            "M" -> 1_000_000.0
            "B" -> 1_000_000_000.0
            else -> 1.0
        }
        return Math.round(value * multiplier).coerceAtLeast(0)
    }

    private fun isIgnoredMenuItem(itemId: String): Boolean = when (itemId.uppercase(Locale.ROOT)) {
        "KISMET_FEATHER", "DUNGEON_CHEST_KEY", "ARROW", "BARRIER", "CLOSE", "GO_BACK", "BACK" -> true
        else -> false
    }

    private fun romanToInt(roman: String?): Int = when (roman?.uppercase(Locale.ROOT)) {
        "I" -> 1
        "II" -> 2
        "III" -> 3
        "IV" -> 4
        "V" -> 5
        "VI" -> 6
        "VII" -> 7
        "VIII" -> 8
        "IX" -> 9
        "X" -> 10
        else -> 0
    }

    private class EnchantedBook(val displayName: String, val priceId: String?)

    private class EssenceInfo(val type: String, val quantity: Int)

    @JvmRecord
    data class ChestSnapshot(val chestTitle: String?, val chestCostCoins: Long, val lootItems: List<DungeonLootItem>?) {
        override fun toString(): String =
            "ChestSnapshot[chestTitle=$chestTitle, chestCostCoins=$chestCostCoins, lootItems=$lootItems]"
    }
}
