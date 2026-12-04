package me.obbyaddons.client.features.dungeon.tracker;

import java.util.List;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class DungeonChestCommitterTest {
    @AfterEach
    void clearContext() {
        DungeonRewardContext.clear();
    }

    @Test
    void previewsStayPendingAndChangingRunsClearsThem() {
        var preview = new DungeonChestTracker.ChestSnapshot("Bedrock", 100,
                List.of(new DungeonLootItem("TEST", "Test reward", 1, 250)));
        assertFalse(DungeonChestCommitter.commit(preview));
        assertFalse(DungeonKismetTracker.recordKismetUsed());

        var first = new DungeonRunRecord("M7", 1000, 1);
        DungeonRewardContext.setCurrentRewardRun(first);
        assertTrue(DungeonChestCommitter.commit(preview));
        assertTrue(DungeonChestCommitter.hasPendingSnapshot());
        assertTrue(first.hasPendingLoot());
        assertEquals(0, first.getLootValueCoins());

        DungeonRewardContext.setCurrentRewardRun(first);
        assertEquals(first.getId(), DungeonChestCommitter.getPendingRunId());
        DungeonRewardContext.setCurrentRewardRun(new DungeonRunRecord("M7", 1000, 2));
        assertFalse(DungeonChestCommitter.hasPendingSnapshot());
        assertFalse(DungeonChestCommitter.confirmOpened());
    }
}
