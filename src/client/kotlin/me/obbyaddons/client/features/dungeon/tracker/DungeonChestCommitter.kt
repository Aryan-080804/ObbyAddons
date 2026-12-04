package me.obbyaddons.client.features.dungeon.tracker

import me.obbyaddons.client.features.dungeon.tracker.DungeonChestTracker.ChestSnapshot

object DungeonChestCommitter {
    private var pendingSnapshot: ChestSnapshot? = null
    private var pendingRunId = ""
    private var lastCommittedRunId = ""
    private var lastCommittedChestTitle = ""

    // A reward preview is staged until Hypixel confirms that a chest was opened.
    @JvmStatic
    fun commit(snapshot: ChestSnapshot?): Boolean {
        if (snapshot == null) return false
        val items = snapshot.lootItems
        if (items.isNullOrEmpty()) return false

        val run = DungeonRewardContext.getCurrentRewardRun()
        if (run == null) {
            println("[ObbyAddons] Chest preview skipped: no reward run context.")
            return false
        }
        if (run.isChestOpened()) return false
        val runId = run.id
        if (runId == null || runId.all(Character::isWhitespace)) {
            println("[ObbyAddons] Chest preview skipped: run has no ID.")
            return false
        }

        val title = snapshot.chestTitle.orEmpty()
        val previous = pendingSnapshot
        var cost = snapshot.chestCostCoins
        if (previous != null && pendingRunId == runId && title.equals(previous.chestTitle, ignoreCase = true)) {
            cost = maxOf(cost, previous.chestCostCoins)
        }
        pendingSnapshot = ChestSnapshot(title, cost, java.util.List.copyOf(items))
        pendingRunId = runId
        println("[ObbyAddons] Chest preview staged: ${run.floor} / $title / loot ${items.size} items / cost $cost")
        return true
    }

    @JvmStatic
    fun confirmOpened(): Boolean {
        val snapshot = pendingSnapshot
        if (snapshot == null || pendingRunId.isBlank()) {
            println("[ObbyAddons] Chest open confirmation received, but no staged preview exists.")
            return false
        }
        val run = DungeonRunHistory.getById(pendingRunId)
        if (run == null) {
            println("[ObbyAddons] Chest commit failed: staged run no longer exists: $pendingRunId")
            clearPending()
            return false
        }
        val title = snapshot.chestTitle.orEmpty()
        if ((run.id == lastCommittedRunId && title.equals(lastCommittedChestTitle, ignoreCase = true)) ||
            run.isChestOpened()
        ) {
            clearPending()
            return false
        }

        run.clearLootItems()
        val items = checkNotNull(snapshot.lootItems)
        for (item in items) run.addLootItem(item)
        val value = run.lootValueCoins
        val cost = snapshot.chestCostCoins
        run.setOpenedChest(title, cost, value)
        DungeonRunHistory.save()

        lastCommittedRunId = run.id.orEmpty()
        lastCommittedChestTitle = title
        println("[ObbyAddons] Chest committed: ${run.floor} / $title / loot ${items.size} items / cost $cost / value $value")
        clearPending()
        return true
    }

    @JvmStatic
    fun resetForNewRewardContext() {
        clearPending()
        lastCommittedRunId = ""
        lastCommittedChestTitle = ""
    }

    private fun clearPending() {
        pendingSnapshot = null
        pendingRunId = ""
    }

    @JvmStatic fun hasPendingSnapshot(): Boolean = pendingSnapshot != null && pendingRunId.isNotBlank()
    @JvmStatic fun getPendingRunId(): String = pendingRunId
}
