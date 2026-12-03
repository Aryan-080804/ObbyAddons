package me.obbyaddons.lootshare

import me.obbyaddons.lootshare.LootshareNotices.Item
import java.util.Locale
import java.util.regex.Pattern

@JvmRecord
data class LootshareSackSummary(val additions: List<Item>, val withdrawals: List<Item>, val issues: List<String>) {
    fun complete(): Boolean = issues.isEmpty()

    fun isolatedAddition(): Boolean = complete() && additions.size == 1 && withdrawals.isEmpty()

    companion object {
        private val total = Pattern.compile("([+-])([0-9][0-9,]*)")
        private val divider = Regex("[-─━–— ]+")
        private const val MAX_ROWS = 32
        private const val SETTINGS_FOOTER = "This message can be disabled in the settings."

        @JvmStatic
        @Suppress("PLATFORM_CLASS_MAPPED_TO_KOTLIN")
        fun parse(headline: String, tooltips: Collection<String>): LootshareSackSummary {
            val additions = ArrayList<Item>()
            val withdrawals = ArrayList<Item>()
            val issues = ArrayList<String>()
            for (tooltip in tooltips) {
                val rows = (tooltip as java.lang.String).lines().skip(1).limit(MAX_ROWS + 1L).toList()
                if (rows.size > MAX_ROWS) issues.add("hover row limit")
                for (raw in rows) {
                    val line = LootshareNotices.plainText(raw)
                    if (line.isEmpty() || divider.matches(line) || line == SETTINGS_FOOTER) continue

                    val item = LootshareNotices.sack(line)
                    if (item == null) {
                        val reason = if ("other items" in line.lowercase(Locale.ROOT)) {
                            "tooltip omitted items: "
                        } else {
                            "unparsed hover row: "
                        }
                        issues.add(reason + line.take(120))
                        continue
                    }
                    if (additions.size + withdrawals.size >= MAX_ROWS) {
                        issues.add("hover row limit")
                        break
                    }
                    if (item.quantity < 0) withdrawals.add(item) else additions.add(item)
                }
            }

            var added = 0L
            var removed = 0L
            val totals = total.matcher(headline)
            while (totals.find()) {
                try {
                    val amount = totals.group(2).replace(",", "").toLong()
                    if (totals.group(1) == "+") added = Math.addExact(added, amount)
                    else removed = Math.addExact(removed, amount)
                } catch (_: NumberFormatException) {
                    issues.add("invalid headline total")
                } catch (_: ArithmeticException) {
                    issues.add("invalid headline total")
                }
            }
            val parsedAdded = additions.sumOf { it.quantity.toLong() }
            val parsedRemoved = -withdrawals.sumOf { it.quantity.toLong() }
            if (parsedAdded != added || parsedRemoved != removed) {
                issues.add("headline +$added/-$removed differs from parsed +$parsedAdded/-$parsedRemoved")
            }
            if (added == 0L && removed == 0L) issues.add("missing headline totals")
            return LootshareSackSummary(java.util.List.copyOf(additions), java.util.List.copyOf(withdrawals),
                java.util.List.copyOf(issues))
        }
    }
}
