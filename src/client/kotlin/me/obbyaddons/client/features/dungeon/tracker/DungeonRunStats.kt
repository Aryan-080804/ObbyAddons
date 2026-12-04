package me.obbyaddons.client.features.dungeon.tracker

object DungeonRunStats {
    private class Timing(val runCount: Int, val bestMs: Long, val averageMs: Long)

    // Completed session runs are append-only and their durations never change.
    private var timing = Timing(0, 0, 0)

    @JvmStatic
    fun getTotalRuns(): Int = DungeonRunTracker.getSessionRuns()

    @JvmStatic
    fun getLastTimeMs(): Long = DungeonRunTracker.latestSessionRun()?.durationMs ?: 0

    @JvmStatic
    fun getBestTimeMs(): Long = getTiming().bestMs

    @JvmStatic
    fun getAverageTimeMs(): Long = getTiming().averageMs

    private fun getTiming(): Timing {
        val count = DungeonRunTracker.getSessionRuns()
        val cached = timing
        if (cached.runCount == count) return cached

        var best = Long.MAX_VALUE
        var total = 0L
        var timedRuns = 0
        for (run in DungeonRunTracker.getSessionRunRecords()) {
            val time = run.durationMs
            if (time <= 0) continue
            if (time < best) best = time
            total += time
            timedRuns++
        }
        return Timing(
            count,
            if (best == Long.MAX_VALUE) 0 else best,
            if (timedRuns == 0) 0 else total / timedRuns,
        ).also { timing = it }
    }

    @JvmStatic
    fun getLatestFloor(): String {
        if (DungeonRunTracker.isActive()) {
            val floor = DungeonRunTracker.getCurrentFloor()
            if (!floor.all(Character::isWhitespace)) return floor
        }
        val floor = DungeonRunTracker.latestSessionRun()?.floor
        return if (floor == null || floor.all(Character::isWhitespace) || floor == "UNKNOWN") "Dungeon" else floor
    }

    @JvmStatic
    fun formatTime(durationMs: Long): String {
        if (durationMs <= 0) return "--:--"
        val seconds = durationMs / 1000
        return String.format("%d:%02d", seconds / 60, seconds % 60)
    }
}
