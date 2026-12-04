package me.obbyaddons.client.config;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonParser;
import com.google.gson.JsonSyntaxException;
import net.fabricmc.loader.api.FabricLoader;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.lang.reflect.InvocationTargetException;
import java.net.URL;
import java.net.URLClassLoader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.*;

class ObbyConfigCompatibilityTest {
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static final String LEGACY = "obbyaddons-legacy.json";
    private static final String JAVA_DEFAULTS = "obbyaddons-java-defaults.json";

    @Test
    void matchesEveryDefaultAndSerializedFieldFromTheJavaBaseline() throws IOException {
        var defaults = fixture(JAVA_DEFAULTS).stripTrailing();
        assertEquals(defaults, GSON.toJson(GSON.fromJson("{}", ObbyConfig.class)));
        assertEquals(defaults, GSON.toJson(GSON.fromJson(defaults, ObbyConfig.class)));
    }

    @Test
    void readsTheOriginalLegacyFileWithItsHudLayoutAndMissingFieldDefaults() throws IOException {
        var config = GSON.fromJson(fixture(LEGACY), ObbyConfig.class);
        assertEquals(849, config.stormTimerX);
        assertEquals(336, config.stormTimerY);
        assertEquals(1.5000001f, config.stormTimerScale);
        assertEquals(0xFF7C3AED, config.stormTimerColor);
        assertTrue(config.chatCleanerEnabled);
        assertFalse(config.lootshareEnabled);
        assertTrue(config.commandKeybinds.isEmpty());
    }

    @Test
    void keepsGsonNullAndUnknownFieldHandling() {
        var config = GSON.fromJson("""
                {"chatCleanerEnabled":false,"stormTimerX":null,"stormTimerScale":null,
                 "stormLbEnabled":null,"commandKeybinds":null,"unknownSetting":123,
                 "stormTimerColor":-201,"fishingHotspotTextSize":500}
                """, ObbyConfig.class);

        assertFalse(config.chatCleanerEnabled);
        assertEquals(100, config.stormTimerX);
        assertEquals(1.0f, config.stormTimerScale);
        assertTrue(config.stormLbEnabled);
        assertEquals(-201, config.stormTimerColor);
        assertNull(config.commandKeybinds);
        assertEquals(250, config.getFishingHotspotTextSize());
        assertEquals(500, config.fishingHotspotTextSize);
        var written = JsonParser.parseString(GSON.toJson(config)).getAsJsonObject();
        assertFalse(written.has("unknownSetting"));
        assertFalse(written.has("commandKeybinds"));
    }

    @Test
    void preservesKeybindAdapterAndJavaFieldWrites() {
        var config = GSON.fromJson("""
                {"commandKeybindsEnabled":true,"commandKeybinds":[false,
                  {"id":"mouse-side","name":"Lobby","command":"/lobby","key":7,"enabled":true},
                  {"id":"invalid","key":2.5,"enabled":"true"}]}
                """, ObbyConfig.class);
        assertTrue(config.commandKeybindsEnabled);
        assertEquals(2, config.commandKeybinds.size());
        assertEquals(7, config.commandKeybinds.getFirst().key());
        assertEquals(0, config.commandKeybinds.getLast().key());
        assertFalse(config.commandKeybinds.getLast().enabled());
        config.stormTimerColor = 0xFF112233;
        config.fishingHotspotTextSize = 10;
        var restored = GSON.fromJson(GSON.toJson(config), ObbyConfig.class);
        assertEquals(config.commandKeybinds, restored.commandKeybinds);
        assertEquals(0xFF112233, restored.stormTimerColor);
        assertEquals(50, restored.getFishingHotspotTextSize());
    }

    @Test
    void loadsAndSavesAtTheExistingConfigPath(@TempDir Path temp) throws Exception {
        // Isolate the singleton and its lazily resolved path from Minecraft's real config.
        String name = ObbyConfig.class.getName();
        URL source = ObbyConfig.class.getProtectionDomain().getCodeSource().getLocation();
        try (var isolated = new URLClassLoader(new URL[]{source}, ObbyConfig.class.getClassLoader()) {
            @Override
            protected Class<?> loadClass(String candidate, boolean resolve) throws ClassNotFoundException {
                if (!candidate.equals(name) && !candidate.startsWith(name + "$")) {
                    return super.loadClass(candidate, resolve);
                }
                Class<?> type = findLoadedClass(candidate);
                if (type == null) type = findClass(candidate);
                if (resolve) resolveClass(type);
                return type;
            }
        }) {
            var loader = FabricLoader.getInstance();
            var configDir = loader.getClass().getDeclaredField("configDir");
            configDir.setAccessible(true);
            var previousDir = configDir.get(loader);
            var dir = temp.resolve("config");
            var file = dir.resolve("obbyaddons.json");
            Files.createDirectory(dir);
            configDir.set(loader, dir);
            try {
                var type = isolated.loadClass(name);
                var load = type.getMethod("load");
                var save = type.getMethod("save");
                var get = type.getMethod("get");
                var original = get.invoke(null);

                load.invoke(null);
                assertEquals(fixture(JAVA_DEFAULTS).stripTrailing(), Files.readString(file));
                assertSame(original, get.invoke(null));

                Files.writeString(file, fixture(LEGACY));
                load.invoke(null);
                var loaded = get.invoke(null);
                assertNotSame(original, loaded);
                assertEquals(fixture(LEGACY), Files.readString(file));
                assertEquals(849, type.getField("stormTimerX").getInt(loaded));
                type.getField("stormTimerX").setInt(loaded, 321);
                save.invoke(null);
                assertEquals(321, GSON.fromJson(Files.readString(file), ObbyConfig.class).stormTimerX);

                Files.writeString(file, "null");
                load.invoke(null);
                assertSame(loaded, get.invoke(null));
                Files.writeString(file, "{");
                assertInstanceOf(JsonSyntaxException.class,
                        assertThrows(InvocationTargetException.class, () -> load.invoke(null)).getCause());
                assertSame(loaded, get.invoke(null));
            } finally {
                configDir.set(loader, previousDir);
            }
        }
    }

    private static String fixture(String name) throws IOException {
        try (var stream = ObbyConfigCompatibilityTest.class.getResourceAsStream("/config/" + name)) {
            return new String(stream.readAllBytes(), StandardCharsets.UTF_8);
        }
    }
}
