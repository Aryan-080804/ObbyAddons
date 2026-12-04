package me.obbyaddons.client.features.dungeon.tracker

object DungeonKismetTracker {
    private const val KISMET_ITEM_ID = "KISMET_FEATHER"
    private var rerollRecordedThisRewardWindow = false

    @JvmStatic
    fun recordKismetUsed(): Boolean {
        val run = DungeonRewardContext.getCurrentRewardRun()
        if (run == null) {
            println("[ObbyAddons] Kismet detected, but no reward run context exists.")
            return false
        }
        if (rerollRecordedThisRewardWindow) return false

        val price = PriceProvider.getPriceCoins(KISMET_ITEM_ID)
        run.addKismet(price)
        DungeonRunHistory.save()
        rerollRecordedThisRewardWindow = true
        println("[ObbyAddons] Kismet recorded: ${run.floor} / run ${run.id} / ${formatCoins(price)}")
        return true
    }

    @JvmStatic fun beginRewardWindow() { rerollRecordedThisRewardWindow = false }
    @JvmStatic fun endRewardWindow() { rerollRecordedThisRewardWindow = false }
    @JvmStatic fun wasRerollRecordedThisRewardWindow(): Boolean = rerollRecordedThisRewardWindow

    private fun formatCoins(coins: Long): String = when {
        coins >= 1_000_000_000 -> String.format("%.2fb", coins / 1_000_000_000.0)
        coins >= 1_000_000 -> String.format("%.2fm", coins / 1_000_000.0)
        coins >= 1_000 -> String.format("%.1fk", coins / 1_000.0)
        else -> coins.toString()
    }
}
