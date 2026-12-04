package me.obbyaddons.keybinds

import com.google.gson.JsonDeserializationContext
import com.google.gson.JsonDeserializer
import com.google.gson.JsonElement
import com.google.gson.JsonObject
import java.lang.reflect.Type
import java.util.UUID
import java.util.function.IntPredicate

@JvmRecord
data class CommandBinding(val id: String?, val name: String?, val command: String?, val key: Int, val enabled: Boolean) {
    fun label(): String? = if (name!!.all(Character::isWhitespace)) command else name

    companion object {
        const val MAX_COMMAND_LENGTH = 256
        const val UNBOUND = 0
        const val KEY_PRESS = 1
        const val KEY_REPEAT = -1

        @JvmStatic
        fun normalize(text: String?): String? {
            if (text == null || hasUnsupportedCharacters(text)) return null
            val command = text.trim(Character::isWhitespace).removePrefix("/")
            if (command.isEmpty() || Character.isWhitespace(command.codePointAt(0)) ||
                command.length > MAX_COMMAND_LENGTH
            ) return null
            return "/$command"
        }

        @JvmStatic
        fun hasUnsupportedCharacters(text: String): Boolean =
            text.any { Character.isISOControl(it) || it == '\u2028' || it == '\u2029' || it == '§' }

        @JvmStatic
        fun conflicts(bindings: List<CommandBinding>, id: String?, key: Int): Boolean =
            key != UNBOUND && bindings.any { it.enabled && it.key == key && it.id != id }

        @JvmStatic
        fun commandForPress(bindings: List<CommandBinding>, action: Int, key: Int): String? {
            if (action != KEY_PRESS || key == UNBOUND) return null
            var command: String? = null
            for (binding in bindings) {
                if (!binding.enabled || binding.key != key) continue
                if (command != null) return null
                command = binding.command!!.substring(1)
            }
            return command
        }

        @JvmStatic
        fun sanitize(bindings: List<CommandBinding?>?, validKey: IntPredicate): MutableList<CommandBinding> {
            val ids = HashSet<String>()
            val activeKeys = HashSet<Int>()
            val result = ArrayList<CommandBinding>()
            for (entry in bindings.orEmpty()) {
                val row = entry ?: continue
                val command = normalize(row.command) ?: continue
                val storedId = row.id
                val id = if (storedId != null && !storedId.all(Character::isWhitespace) && ids.add(storedId)) {
                    storedId
                } else {
                    UUID.randomUUID().toString().also { ids.add(it) }
                }
                val key = if (validKey.test(row.key)) row.key else UNBOUND
                val enabled = row.enabled && (key == UNBOUND || activeKeys.add(key))
                result.add(CommandBinding(id, row.name.orEmpty().trim(Character::isWhitespace), command, key, enabled))
            }
            return result
        }
    }

    class ListReader : JsonDeserializer<List<CommandBinding>> {
        override fun deserialize(json: JsonElement, type: Type, context: JsonDeserializationContext): List<CommandBinding> {
            if (!json.isJsonArray) return ArrayList()
            val result = ArrayList<CommandBinding>()
            for (element in json.asJsonArray) {
                if (!element.isJsonObject) continue
                val row = element.asJsonObject
                val enabled = row.get("enabled")
                result.add(CommandBinding(
                    string(row, "id"), string(row, "name"), string(row, "command"), key(row.get("key")),
                    enabled != null && enabled.isJsonPrimitive && enabled.asJsonPrimitive.isBoolean && enabled.asBoolean,
                ))
            }
            return result
        }

        private fun string(row: JsonObject, field: String): String? =
            row.get(field)?.takeIf { it.isJsonPrimitive && it.asJsonPrimitive.isString }?.asString

        private fun key(value: JsonElement?): Int {
            if (value == null || !value.isJsonPrimitive || !value.asJsonPrimitive.isNumber) return UNBOUND
            return try {
                value.asBigDecimal.intValueExact()
            } catch (_: ArithmeticException) {
                UNBOUND
            } catch (_: NumberFormatException) {
                UNBOUND
            }
        }
    }
}
