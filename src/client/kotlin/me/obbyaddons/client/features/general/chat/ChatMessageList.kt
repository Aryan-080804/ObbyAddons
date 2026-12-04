package me.obbyaddons.client.features.general.chat

import java.io.IOException
import java.util.Collections

class ChatMessageList private constructor(private val patterns: List<String>) {
    fun matches(message: String): Boolean {
        val pattern = patterns.firstOrNull { it in message } ?: return false
        println("[ObbyAddons] Chat rule matched: $pattern")
        return true
    }

    fun getPatterns(): List<String> = Collections.unmodifiableList(patterns)

    companion object {
        @JvmStatic
        fun load(resourcePath: String): ChatMessageList {
            val stream = ChatMessageList::class.java.getResourceAsStream(resourcePath)
            if (stream == null) {
                System.err.println("[ObbyAddons] COULD NOT FIND: $resourcePath")
                return ChatMessageList(emptyList())
            }
            val patterns = ArrayList<String>()
            try {
                stream.bufferedReader().useLines { lines ->
                    lines.map { it.trim { char -> char <= ' ' } }
                        .filter { it.isNotEmpty() && !it.startsWith("#") }
                        .toCollection(patterns)
                }
            } catch (exception: IOException) {
                exception.printStackTrace()
            }
            println("[ObbyAddons] Loaded ${patterns.size} chat patterns from $resourcePath")
            return ChatMessageList(patterns)
        }
    }
}
