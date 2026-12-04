package me.obbyaddons.client.features.dungeon.shared

import net.hypixel.modapi.HypixelModAPI
import net.hypixel.modapi.packet.impl.clientbound.event.ClientboundLocationPacket

object DungeonLocationTracker {
    private var inSkyblock = false
    private var inDungeon = false

    @JvmStatic
    fun init() {
        val api = HypixelModAPI.getInstance()
        api.createHandler(ClientboundLocationPacket::class.java, ::onLocation)
        api.subscribeToEventPacket(ClientboundLocationPacket::class.java)
    }

    private fun onLocation(packet: ClientboundLocationPacket) {
        val map = packet.map.orElse(null) ?: return
        val serverType = packet.serverType.orElse(null)
        if (serverType != null) inSkyblock = serverType.getName().equals("SkyBlock")
        inDungeon = inSkyblock && map.equals("Dungeon", ignoreCase = true)
    }

    @JvmStatic
    fun inDungeon(): Boolean = inSkyblock && inDungeon

    @JvmStatic
    fun inSkyblock(): Boolean = inSkyblock
}
