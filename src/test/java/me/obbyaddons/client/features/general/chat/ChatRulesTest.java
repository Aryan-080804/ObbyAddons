package me.obbyaddons.client.features.general.chat;

import me.obbyaddons.client.config.ObbyConfig;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class ChatRulesTest {
    @Test
    void independentlyLoadsDungeonAndM7SettingsWithBundledRules() {
        var config = ObbyConfig.get();
        boolean oldDungeon = config.dungeonSpamEnabled;
        boolean oldM7 = config.m7BossSpamEnabled;
        try {
            config.dungeonSpamEnabled = true;
            config.m7BossSpamEnabled = false;
            ChatRules.loadConfig();
            assertTrue(ChatRules.shouldHide("prefix DUNGEON_SPAM_TEST suffix"));
            assertTrue(ChatRules.shouldHide("[MVP+] Player has obtained an item!"));
            assertFalse(ChatRules.shouldHide("M7_BOSS_SPAM_TEST"));
            assertFalse(ChatRules.shouldHide("dungeon_spam_test"));

            config.dungeonSpamEnabled = false;
            config.m7BossSpamEnabled = true;
            ChatRules.loadConfig();
            assertTrue(ChatRules.shouldHide("M7_BOSS_SPAM_TEST"));
            assertFalse(ChatRules.shouldHide("DUNGEON_SPAM_TEST"));
            assertFalse(ChatRules.shouldHide("ordinary player chat"));
            assertFalse(ChatRules.shouldHide(null));
        } finally {
            config.dungeonSpamEnabled = oldDungeon;
            config.m7BossSpamEnabled = oldM7;
            ChatRules.loadConfig();
        }
    }
}
