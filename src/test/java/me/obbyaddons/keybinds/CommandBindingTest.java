package me.obbyaddons.keybinds;

import com.google.gson.Gson;
import com.google.gson.annotations.JsonAdapter;
import org.junit.jupiter.api.Test;
import me.obbyaddons.client.features.general.keybinds.CommandKeybindsFeature;

import static org.lwjgl.sdl.SDLMouse.SDL_BUTTON_LEFT;
import static org.lwjgl.sdl.SDLMouse.SDL_BUTTON_X1;
import static org.lwjgl.sdl.SDLMouse.SDL_BUTTON_X2;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class CommandBindingTest {

    private static final class Config {
        @JsonAdapter(CommandBinding.ListReader.class)
        List<CommandBinding> bindings = new ArrayList<>();
    }

    @Test
    void normalizesOneSlashAndPreservesArgumentSpacing() {
        assertEquals("/wardrobe", CommandBinding.normalize("/wardrobe"));
        assertEquals("/warp dungeon_hub", CommandBinding.normalize("warp dungeon_hub"));
        assertEquals("/gfs enchanted_pearl  16", CommandBinding.normalize(" /gfs enchanted_pearl  16 "));
        assertEquals("//wand", CommandBinding.normalize("//wand"));
    }

    @Test
    void rejectsBlankAndUnsupportedCommands() {
        for (String value : List.of("", " ", "/", "/ wardrobe", "/warp\nhub", "a\tb", "a\u2028b", "§bcommand",
                "a".repeat(CommandBinding.MAX_COMMAND_LENGTH + 1))) {
            assertNull(CommandBinding.normalize(value), value);
        }
    }

    @Test
    void pressRunsOnceAndReleaseAndRepeatProduceNoCommand() {
        List<CommandBinding> bindings = List.of(new CommandBinding("id", "", "/warp hub", 12, true));
        assertEquals("warp hub", CommandBinding.commandForPress(bindings, 1, 12));
        assertNull(CommandBinding.commandForPress(bindings, -1, 12));
        assertNull(CommandBinding.commandForPress(bindings, -1, 12));
        assertNull(CommandBinding.commandForPress(bindings, 0, 12));
        assertEquals("warp hub", CommandBinding.commandForPress(bindings, 1, 12));
    }

    @Test
    void conflictsPreventAmbiguousExecutionAndAllowEditingTheSameBinding() {
        var first = new CommandBinding("one", "", "/wardrobe", 12, true);
        var second = new CommandBinding("two", "", "/pets", 12, true);
        assertTrue(CommandBinding.conflicts(List.of(first), "two", 12));
        assertFalse(CommandBinding.conflicts(List.of(first), "one", 12));
        assertNull(CommandBinding.commandForPress(List.of(first, second), 1, 12));
        assertEquals("pets", CommandBinding.commandForPress(List.of(second), 1, 12));
        assertNull(CommandBinding.commandForPress(List.of(new CommandBinding("id", "", "/pets", 12, false)), 1, 12));
    }

    @Test
    void keepsLegacyMouseSideButtonCodesAcrossGsonRoundTrips() {
        Gson gson = new Gson();
        Config config = gson.fromJson("""
                {"bindings":[
                  {"id":"back","name":"Back","command":"/wardrobe","key":-4,"enabled":true},
                  {"id":"forward","name":"Forward","command":"/pets","key":-5,"enabled":true}
                ]}
                """, Config.class);
        config.bindings = CommandBinding.sanitize(config.bindings, CommandKeybindsFeature::validKey);
        var reloaded = gson.fromJson(gson.toJson(config), Config.class).bindings;
        assertEquals(config.bindings, reloaded);
        int back = CommandKeybindsFeature.mouseCode(SDL_BUTTON_X1);
        int forward = CommandKeybindsFeature.mouseCode(SDL_BUTTON_X2);
        assertEquals("wardrobe", CommandBinding.commandForPress(reloaded, CommandBinding.KEY_PRESS, back));
        assertEquals("pets", CommandBinding.commandForPress(reloaded, CommandBinding.KEY_PRESS, forward));
        assertNull(CommandBinding.commandForPress(reloaded, CommandBinding.KEY_REPEAT, back));
        assertEquals("Mouse Back", CommandKeybindsFeature.keyName(back));
        assertEquals("Mouse Forward", CommandKeybindsFeature.keyName(forward));
        assertEquals(CommandBinding.UNBOUND, CommandKeybindsFeature.mouseCode(SDL_BUTTON_LEFT));
    }

    @Test
    void olderConfigsAndMalformedRowsLoadSafely() {
        Gson gson = new Gson();
        assertTrue(gson.fromJson("{}", Config.class).bindings.isEmpty());
        assertTrue(CommandBinding.sanitize(null, code -> true).isEmpty());
        assertTrue(gson.fromJson("{\"bindings\":{}}", Config.class).bindings.isEmpty());

        Config config = gson.fromJson("""
                {"bindings":[null, [], {"command":{}},
                  {"id":"same","key":12,"command":"/warp hub","enabled":true},
                  {"id":"same","key":12,"command":"/pets","enabled":true},
                  {"id":"invalid","key":99.5,"command":"/ec","enabled":true},
                  {"id":"unknown","key":999,"command":"/storage","enabled":true}]}
                """, Config.class);
        config.bindings = CommandBinding.sanitize(config.bindings, code -> code == 12);
        assertEquals(4, config.bindings.size());
        assertEquals("same", config.bindings.get(0).id());
        assertNotEquals("same", config.bindings.get(1).id());
        assertFalse(config.bindings.get(1).enabled());
        assertEquals(0, config.bindings.get(2).key());
        assertEquals(0, config.bindings.get(3).key());
        assertEquals(config.bindings, gson.fromJson(gson.toJson(config), Config.class).bindings);
    }
}
