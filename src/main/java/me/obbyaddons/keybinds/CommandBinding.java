package me.obbyaddons.keybinds;

import com.google.gson.JsonDeserializationContext;
import com.google.gson.JsonDeserializer;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;

import java.lang.reflect.Type;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.UUID;
import java.util.function.IntPredicate;

public record CommandBinding(String id, String name, String command, int key, boolean enabled) {

    public static final int MAX_COMMAND_LENGTH = 256;
    public static final int UNBOUND = 0;
    // KeyboardHandler uses 1 for press, 0 for release and -1 for repeat.
    public static final int KEY_PRESS = 1;
    public static final int KEY_REPEAT = -1;

    public String label() {
        return name.isBlank() ? command : name;
    }

    public static String normalize(String text) {
        if (text == null || hasUnsupportedCharacters(text)) {
            return null;
        }
        String command = text.strip();
        if (command.startsWith("/")) {
            command = command.substring(1);
        }
        if (command.isBlank() || Character.isWhitespace(command.codePointAt(0))
                || command.length() > MAX_COMMAND_LENGTH) {
            return null;
        }
        return "/" + command;
    }

    public static boolean hasUnsupportedCharacters(String text) {
        return text.codePoints().anyMatch(c -> Character.isISOControl(c) || c == 0x2028 || c == 0x2029 || c == '§');
    }

    public static boolean conflicts(List<CommandBinding> bindings, String id, int key) {
        if (key == UNBOUND) {
            return false;
        }
        for (CommandBinding binding : bindings) {
            if (binding.enabled() && binding.key() == key && !binding.id().equals(id)) {
                return true;
            }
        }
        return false;
    }

    public static String commandForPress(List<CommandBinding> bindings, int action, int key) {
        if (action != KEY_PRESS || key == UNBOUND) {
            return null;
        }
        String command = null;
        for (CommandBinding binding : bindings) {
            if (binding.enabled() && binding.key() == key) {
                if (command != null) {
                    return null;
                }
                command = binding.command().substring(1);
            }
        }
        return command;
    }

    public static List<CommandBinding> sanitize(List<CommandBinding> bindings, IntPredicate validKey) {
        List<CommandBinding> result = new ArrayList<>();
        if (bindings == null) {
            return result;
        }
        var ids = new HashSet<String>();
        var activeKeys = new HashSet<Integer>();
        for (CommandBinding row : bindings) {
            String command = row == null ? null : normalize(row.command());
            if (command == null) {
                continue;
            }
            String id = row.id();
            if (id == null || id.isBlank() || !ids.add(id)) {
                id = UUID.randomUUID().toString();
                ids.add(id);
            }
            int key = validKey.test(row.key()) ? row.key() : UNBOUND;
            boolean enabled = row.enabled() && (key == UNBOUND || activeKeys.add(key));
            result.add(new CommandBinding(id, row.name() == null ? "" : row.name().strip(), command, key, enabled));
        }
        return result;
    }

    public static final class ListReader implements JsonDeserializer<List<CommandBinding>> {
        @Override
        public List<CommandBinding> deserialize(JsonElement json, Type type, JsonDeserializationContext context) {
            List<CommandBinding> result = new ArrayList<>();
            if (!json.isJsonArray()) {
                return result;
            }
            for (JsonElement element : json.getAsJsonArray()) {
                if (!element.isJsonObject()) {
                    continue;
                }
                JsonObject row = element.getAsJsonObject();
                JsonElement enabled = row.get("enabled");
                result.add(new CommandBinding(string(row, "id"), string(row, "name"), string(row, "command"),
                        key(row.get("key")), enabled != null && enabled.isJsonPrimitive()
                        && enabled.getAsJsonPrimitive().isBoolean() && enabled.getAsBoolean()));
            }
            return result;
        }

        private static String string(JsonObject row, String field) {
            JsonElement value = row.get(field);
            return value != null && value.isJsonPrimitive() && value.getAsJsonPrimitive().isString()
                    ? value.getAsString() : null;
        }

        private static int key(JsonElement value) {
            if (value != null && value.isJsonPrimitive() && value.getAsJsonPrimitive().isNumber()) {
                try {
                    return value.getAsBigDecimal().intValueExact();
                } catch (ArithmeticException | NumberFormatException ignored) {
                    return UNBOUND;
                }
            }
            return UNBOUND;
        }
    }
}
