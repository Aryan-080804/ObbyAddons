package me.obbyaddons.client.features.dungeon.explosivearrow;

import kotlin.Unit;
import net.minecraft.network.chat.Component;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class ExplosiveArrowDamageTrackerTest {
    private final boolean enabled = ExplosiveArrowSettings.enabled;
    private final boolean hudEnabled = ExplosiveArrowSettings.damageTrackerHudEnabled;
    private int announcements;

    @AfterEach
    void restoreSettingsAndDamage() {
        ExplosiveArrowSettings.enabled = true;
        shot("Your Explosive Shot hit 1 enemy for 0 damage.");
        ExplosiveArrowSettings.enabled = enabled;
        ExplosiveArrowSettings.damageTrackerHudEnabled = hudEnabled;
    }

    @Test
    void dividesAndRoundsGroupedDamageFromSingularAndPluralShotMessages() {
        ExplosiveArrowSettings.enabled = true;
        shot("[Combat] Your Explosive Shot hit 3 enemies for 1,000.5 damage. Extra text");
        assertEquals(334, ExplosiveArrowDamageTracker.getDamagePerEnemy());
        shot("Your Explosive Shot hit 1 enemy for 12,345.5 damage.");
        assertEquals(12_346, ExplosiveArrowDamageTracker.getDamagePerEnemy());
        assertEquals("Explosive Arrow: 12,346", ExplosiveArrowDamageTracker.INSTANCE.hudLabel().getString());
        assertEquals(2, announcements);
    }

    @Test
    void unrelatedIncompleteAndZeroEnemyLinesLeaveThePreviousHitIntact() {
        ExplosiveArrowSettings.enabled = true;
        shot("Your Explosive Shot hit 1 enemy for 120 damage.");
        shot("Your Arrow hit 2 enemies for 999 damage.");
        shot("Your Explosive Shot hit 0 enemies for 999 damage.");
        shot("Your Explosive Shot hit 2 enemies for 999");
        shot("Your Explosive Shot hits 2 enemies for 999 damage.");
        assertEquals(120, ExplosiveArrowDamageTracker.getDamagePerEnemy());
        assertEquals(1, announcements);
    }

    @Test
    void onlyTheMainToggleStopsTrackingAndRepeatedHitsStillAnnounce() {
        ExplosiveArrowSettings.enabled = true;
        shot("Your Explosive Shot hit 1 enemy for 120 damage.");
        var label = ExplosiveArrowDamageTracker.INSTANCE.hudLabel();
        ExplosiveArrowSettings.enabled = false;
        shot("Your Explosive Shot hit 1 enemy for 900 damage.");
        assertEquals(120, ExplosiveArrowDamageTracker.getDamagePerEnemy());
        assertEquals(1, announcements);

        ExplosiveArrowSettings.enabled = true;
        ExplosiveArrowSettings.damageTrackerHudEnabled = false;
        shot("Your Explosive Shot hit 1 enemy for 120 damage.");
        assertEquals(2, announcements);
        assertSame(label, ExplosiveArrowDamageTracker.INSTANCE.hudLabel());

        shot("Your Explosive Shot hit 1 enemy for 900 damage.");
        assertEquals(900, ExplosiveArrowDamageTracker.getDamagePerEnemy());
        assertEquals(3, announcements);
        assertNotSame(label, ExplosiveArrowDamageTracker.INSTANCE.hudLabel());
    }

    private void shot(String text) {
        ExplosiveArrowDamageTracker.INSTANCE.onGameMessage(Component.literal(text), () -> {
            announcements++;
            return Unit.INSTANCE;
        });
    }
}
