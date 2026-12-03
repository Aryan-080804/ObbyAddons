package me.obbyaddons.lootshare

import java.util.regex.Pattern

object LootshareNotices {
    @JvmRecord
    data class Item(val name: String, val quantity: Int)

    @JvmRecord
    data class Notice(val reward: Item, val assistedPlayer: String, val critterCapture: Boolean)

    private val formatting = Regex("(?i)§[0-9a-fk-orx]")
    private val horizontalSpace = Regex("""\h+""")
    private val assist = Pattern.compile("LOOT SHARE!? You received loot for assisting (?<assisted>[A-Za-z0-9_]{1,16})!")
    private val named = Pattern.compile(
        "LOOT SHARE!? You received (a|an|[0-9,]+x?) (.{1,100} Shards?) " +
            "(?:for assisting (?<assisted>[A-Za-z0-9_]{1,16})|from (?<catcher>[A-Za-z0-9_]{1,16}) catching (?:a|an) .{1,80})!",
    )
    private val rareDrop = Pattern.compile("""(?:(?:CRAZY|VERY|INSANE) )?RARE DROP!\s+(.{1,160})""")
    private val amount = Pattern.compile("([0-9,]+)x? (.+)")
    private val sackRow = Pattern.compile("""([+-])([0-9,]+) ([^:]{1,120}) \([^:]{1,100}\)""")

    @JvmStatic
    fun plainText(message: String): String =
        strip(horizontalSpace.replace(formatting.replace(message, ""), " "))

    @JvmStatic
    fun lootshare(message: String): Item? = lootshareNotice(message)?.reward

    @JvmStatic
    fun lootshareNotice(message: String): Notice? {
        val plain = plainText(message)
        val generic = assist.matcher(plain)
        if (generic.matches()) return Notice(Item("", 0), generic.group("assisted"), false)
        val match = named.matcher(plain)
        if (!match.matches()) return null
        val quantity = match.group(1)
        val reward = item(match.group(2), if (quantity.startsWith("a")) "1" else quantity) ?: return null
        val assisted = match.group("assisted")
        return Notice(reward, assisted ?: match.group("catcher"), assisted == null)
    }

    @JvmStatic
    fun rare(message: String): Item? {
        val match = rareDrop.matcher(message)
        if (!match.matches() || match.group(1).startsWith("You ")) return null
        var content = match.group(1).substringBefore(" (+")
        if (content.startsWith("(")) {
            val closing = content.indexOf(')')
            if (closing < 0) return null
            content = content.substring(1, closing)
        }
        val quantity = amount.matcher(strip(content))
        return if (quantity.matches()) item(quantity.group(2), quantity.group(1)) else item(content, "1")
    }

    @JvmStatic
    fun sack(line: String): Item? {
        val match = sackRow.matcher(strip(line))
        if (!match.matches()) return null
        val entry = item(match.group(3), match.group(2)) ?: return null
        return if (match.group(1) == "+") entry else entry.copy(quantity = -entry.quantity)
    }

    private fun item(name: String, quantity: String): Item? {
        val parsed = quantity.replace(",", "").replace("x", "").toIntOrNull() ?: return null
        val trimmed = strip(name)
        return if (parsed > 0 && trimmed.isNotEmpty()) Item(trimmed, parsed) else null
    }

    // Match Java String.strip's whitespace rules for existing captures.
    private fun strip(value: String): String = value.trim { Character.isWhitespace(it) }
}
