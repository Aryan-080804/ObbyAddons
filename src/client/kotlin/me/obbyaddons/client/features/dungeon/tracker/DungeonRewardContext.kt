package me.obbyaddons.client.features.dungeon.tracker

object DungeonRewardContext {
    private var currentRewardRun: DungeonRunRecord? = null

    @JvmStatic fun getCurrentRewardRun(): DungeonRunRecord? = currentRewardRun
    @JvmStatic fun hasCurrentRewardRun(): Boolean = currentRewardRun != null

    @JvmStatic
    fun setCurrentRewardRun(run: DungeonRunRecord?) {
        val previous = currentRewardRun
        val changed = previous == null || run == null || !previous.id!!.equals(run.id)
        currentRewardRun = run
        if (changed) {
            DungeonKismetTracker.beginRewardWindow()
            DungeonChestCommitter.resetForNewRewardContext()
        }
        if (run != null) println("[ObbyAddons] Reward context set: ${run.id} / ${run.floor}")
    }

    @JvmStatic
    fun clear() {
        currentRewardRun?.let { println("[ObbyAddons] Reward context cleared: ${it.id}") }
        currentRewardRun = null
        DungeonKismetTracker.endRewardWindow()
        DungeonChestCommitter.resetForNewRewardContext()
    }

    @JvmStatic fun setLatestRun() = setCurrentRewardRun(DungeonRunHistory.getLatestRun())
    @JvmStatic fun matchesRunId(runId: String?): Boolean = runId != null && runId == currentRewardRun?.id
}
