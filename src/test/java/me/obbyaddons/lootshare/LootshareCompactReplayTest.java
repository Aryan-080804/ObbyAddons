package me.obbyaddons.lootshare;

import com.google.gson.Gson;
import me.obbyaddons.lootshare.LootshareCorrelation.Event;
import me.obbyaddons.lootshare.LootshareCorrelation.Kind;
import org.junit.jupiter.api.Test;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class LootshareCompactReplayTest {

    @Test
    void idleWatermarksCanBeOmittedWithoutChangingCapturedDecisions() throws Exception {
        for (String resource : new String[]{"hypixel-bayou.events", "hypixel-third-capture.events"}) {
            try (var reader = new BufferedReader(new InputStreamReader(
                    getClass().getResourceAsStream("/lootshare/" + resource), StandardCharsets.UTF_8))) {
                var original = reader.lines().toList();
                var compact = new ArrayList<String>();
                var engine = new LootshareCorrelation(3);
                var gson = new Gson();
                String idleAdvance = null;
                for (String line : original) {
                    int start = line.indexOf(LootshareReplay.MARKER) + LootshareReplay.MARKER.length();
                    Event event = gson.fromJson(line.substring(start), Event.class);
                    if (event.kind() == Kind.TICK) {
                        if (engine.advance(event.tick()).isEmpty()) {
                            idleAdvance = line;
                        } else {
                            compact.add(line);
                            idleAdvance = null;
                        }
                    } else {
                        if (idleAdvance != null) {
                            compact.add(idleAdvance);
                            idleAdvance = null;
                        }
                        engine.add(event);
                        compact.add(line);
                    }
                }
                assertTrue(compact.size() < original.size(), resource);
                assertEquals(LootshareReplay.replay(original, 3), LootshareReplay.replay(compact, 3), resource);
            }
        }
    }
}
