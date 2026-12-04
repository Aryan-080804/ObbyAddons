package me.obbyaddons.client.features.general.chat

import me.obbyaddons.client.config.ObbyConfig

object ChatRules {
    private var dungeonSpamEnabled = false
    private var m7BossSpamEnabled = false
    private val dungeonSpam = ChatMessageList.load("/obbyaddons/chat/dungeon_spam.txt")
    private val m7BossSpam = ChatMessageList.load("/obbyaddons/chat/m7_boss_spam.txt")
    private val obtainedItem = Regex("""^(?:\[[^\]]+\]\s+)?\S+\s+has obtained .+!$""")

    @JvmStatic
    fun loadConfig() {
        val config = ObbyConfig.get()
        dungeonSpamEnabled = config.dungeonSpamEnabled
        m7BossSpamEnabled = config.m7BossSpamEnabled
    }

    @JvmStatic
    fun isDungeonSpamEnabled() = dungeonSpamEnabled

    @JvmStatic
    fun setDungeonSpamEnabled(enabled: Boolean) {
        dungeonSpamEnabled = enabled
        ObbyConfig.get().dungeonSpamEnabled = enabled
        ObbyConfig.save()
    }

    @JvmStatic
    fun isM7BossSpamEnabled() = m7BossSpamEnabled

    @JvmStatic
    fun setM7BossSpamEnabled(enabled: Boolean) {
        m7BossSpamEnabled = enabled
        ObbyConfig.get().m7BossSpamEnabled = enabled
        ObbyConfig.save()
    }

    @JvmStatic
    fun shouldHide(message: String?): Boolean {
        if (message.isNullOrBlank()) return false
        return dungeonSpamEnabled && (dungeonSpam.matches(message) || obtainedItem.matches(message)) ||
            m7BossSpamEnabled && m7BossSpam.matches(message)
    }
}
