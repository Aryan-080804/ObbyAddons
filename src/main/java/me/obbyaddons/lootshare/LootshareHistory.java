package me.obbyaddons.lootshare;

import com.google.gson.Gson;
import com.google.gson.JsonParser;
import me.obbyaddons.lootshare.LootshareStats.Drop;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.List;

public final class LootshareHistory {

    public record Loaded(List<Drop> drops, boolean complete) {
    }

    private static final Gson GSON = new Gson();

    private LootshareHistory() {
    }

    public static Loaded load(Path path) throws IOException {
        if (Files.notExists(path)) {
            return new Loaded(List.of(), true);
        }

        List<Drop> drops = new ArrayList<>();
        boolean complete = true;
        try (var reader = Files.newBufferedReader(path)) {
            var root = JsonParser.parseReader(reader);
            if (root.isJsonNull()) {
                return new Loaded(List.of(), true);
            }
            for (var element : root.getAsJsonArray()) {
                try {
                    Drop drop = GSON.fromJson(element, Drop.class);
                    if (drop != null && drop.valid()) {
                        drops.add(drop);
                    } else {
                        complete = false;
                    }
                } catch (RuntimeException ignored) {
                    complete = false;
                }
            }
        }
        return new Loaded(List.copyOf(drops), complete);
    }

    public static void save(Path path, List<Drop> drops) throws IOException {
        Files.createDirectories(path.getParent());
        Path temporary = Files.createTempFile(path.getParent(), "lootshare-", ".tmp");
        try {
            try (var writer = Files.newBufferedWriter(temporary)) {
                GSON.toJson(drops, writer);
            }
            Files.move(temporary, path, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
        } finally {
            Files.deleteIfExists(temporary);
        }
    }
}
