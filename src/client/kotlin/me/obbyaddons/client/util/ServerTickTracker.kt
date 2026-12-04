package me.obbyaddons.client.util

object ServerTickTracker {
    private val LISTENERS = ArrayList<Runnable?>()

    @JvmStatic
    fun init() {
        println("[ObbyAddons] ServerTickTracker initialized.")
    }

    @JvmStatic
    fun register(listener: Runnable?) {
        LISTENERS.add(listener)
    }

    @JvmStatic
    fun fireServerTick() {
        for (listener in LISTENERS) listener!!.run()
    }
}
