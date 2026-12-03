package me.obbyaddons.lootshare;

import com.google.gson.annotations.SerializedName;

import java.util.ArrayList;
import java.util.List;
import me.obbyaddons.items.SkyblockItemResolver;

public final class LootshareCorrelation {

    public enum Confidence { VERIFIED, INFERRED, AMBIGUOUS, UNATTRIBUTED }
    public enum Scope { INVENTORY_ONLY, HISTORICAL_REPLAY }
    public enum Mode { CONSERVATIVE, BALANCED }
    public enum Kind { LOOTSHARE, RARE_DROP, INVENTORY, SACK, ANNOUNCED, BLOCK, RESET, TICK }

    public record Event(Kind kind, long tick, long sequence, long nanos,
                        @SerializedName(value = "pingSequence", alternate = {"ping"}) long pingSequence, long timestamp,
                        String itemId, String name, int quantity, Integer color, String detail, String assistedPlayer) {
        public Event(Kind kind, long tick, long sequence, long nanos, long pingSequence, long timestamp,
                     String itemId, String name, int quantity, Integer color, String detail) {
            this(kind, tick, sequence, nanos, pingSequence, timestamp, itemId, name, quantity, color, detail, null);
        }
    }

    public record Decision(Event reward, Confidence confidence, String reason,
                           List<Long> evidence, List<Long> tickOffsets) {
    }

    private static final int MAX_EVENTS = 256;
    private static final int SACK_HISTORY_LIMIT = 2048;
    private static final long SACK_LOOKBACK_NANOS = 75_000_000_000L;
    private final int window;
    private final Mode mode;
    private final Scope scope;
    private final List<Event> sackHistory = new ArrayList<>();
    private final List<Event> events = new ArrayList<>();
    private long lastSequence = -1;
    private long processedTick = Long.MIN_VALUE;
    private long suppressedUntil = Long.MIN_VALUE;
    private long sackSuppressedUntil = Long.MIN_VALUE;

    public LootshareCorrelation(int window) {
        this(window, Mode.CONSERVATIVE);
    }

    public LootshareCorrelation(int window, Mode mode) {
        this(window, mode, Scope.HISTORICAL_REPLAY);
    }

    public LootshareCorrelation(int window, Mode mode, Scope scope) {
        this.window = Math.clamp(window, 1, 10);
        this.mode = mode;
        this.scope = scope;
    }

    public void add(Event event) {
        if (scope == Scope.INVENTORY_ONLY && (event.kind() == Kind.SACK
                || event.kind() == Kind.BLOCK && ("sack withdrawal".equals(event.detail())
                    || "incomplete sack summary".equals(event.detail())))) {
            return;
        }
        if (event.kind() == Kind.RESET) {
            events.clear();
            sackHistory.clear();
            sackSuppressedUntil = Long.MIN_VALUE;
            lastSequence = -1;
            processedTick = Long.MIN_VALUE;
            suppressedUntil = Long.MIN_VALUE;
            return;
        }
        if (event.sequence() <= lastSequence || event.tick() <= processedTick) {
            return;
        }
        lastSequence = event.sequence();
        // Legacy captures can contain the same item twice from duplicate hover components.
        if (event.kind() == Kind.SACK && event.detail().equals("mixed")
                && events.stream().anyMatch(other -> other.kind() == Kind.SACK && other.detail().equals("mixed")
                && other.tick() == event.tick() && matches(other, event))) {
            return;
        }
        if (events.size() == MAX_EVENTS) {
            events.clear();
            suppressedUntil = event.tick() + 2L * window;
        }
        if (event.tick() > suppressedUntil) {
            events.add(event);
            if (scope == Scope.HISTORICAL_REPLAY && event.kind() != Kind.TICK) {
                sackHistory.removeIf(old -> event.nanos() - old.nanos() > SACK_LOOKBACK_NANOS + 2_000_000_000L);
                if (sackHistory.size() == SACK_HISTORY_LIMIT) {
                    sackHistory.clear();
                    sackSuppressedUntil = event.nanos() + SACK_LOOKBACK_NANOS;
                }
                sackHistory.add(event);
            }
        }
    }

    public List<Decision> advance(long tick) {
        // A competing gain may be on the other side of the same notice.
        long ready = tick - 2L * window;
        List<Decision> decisions = new ArrayList<>();
        for (Event event : events) {
            if (isReward(event) && event.tick() > processedTick && event.tick() <= ready && !legacyMenuSubstitution(event)) {
                decisions.add(event.kind() == Kind.SACK ? decideSack(event) : decide(event));
            }
        }
        processedTick = Math.max(ready, processedTick);
        events.removeIf(event -> event.tick() < tick - 4L * window);
        return decisions;
    }

    private Decision decide(Event gain) {
        List<Event> notices = events.stream().filter(event -> event.kind() == Kind.LOOTSHARE
                && near(event, gain) && (event.name().isEmpty() || matches(event, gain))).toList();
        List<Event> mobNotices = events.stream().filter(event -> event.kind() == Kind.LOOTSHARE
                && near(event, gain) && !event.detail().equals("critter capture")
                && gain.tick() >= event.tick() && inventoryPacketSequence(gain) > event.sequence()
                && LootshareMobRewards.matches(event.name(), gain.itemId())).toList();
        List<Event> namedNotices = notices.stream().filter(event -> !event.name().isEmpty()).toList();
        boolean mobMatch = namedNotices.isEmpty() && !mobNotices.isEmpty();
        if (!namedNotices.isEmpty()) {
            notices = namedNotices;
        } else if (mobMatch) {
            if (notices.size() > 1) {
                return decision(gain, Confidence.AMBIGUOUS, "mob reward overlaps multiple generic notices", notices);
            }
            notices = mobNotices;
        }
        if (notices.isEmpty()) {
            return decision(gain, Confidence.UNATTRIBUTED, "no matching Lootshare notice", notices);
        }
        if (notices.size() > 1) {
            return decision(gain, Confidence.AMBIGUOUS, "overlapping Lootshare notices", notices);
        }

        Event notice = notices.getFirst();
        List<Event> blockers = events.stream().filter(event -> event.kind() == Kind.BLOCK
                && (near(event, gain) || near(event, notice))
                && (event.name().isEmpty() || sameName(event, gain))).toList();
        if (!blockers.isEmpty()) {
            return decision(gain, Confidence.AMBIGUOUS, "competing activity: " + blockers.getFirst().detail(), blockers);
        }

        List<Event> rare = events.stream().filter(event -> event.kind() == Kind.RARE_DROP
                && near(event, notice) && near(event, gain)).toList();
        if (mobMatch && rare.stream().anyMatch(event -> !matches(event, gain)
                && !corroboratedMobCompanion(notice, event))) {
            return decision(gain, Confidence.AMBIGUOUS, "competing rare drop during named mob reward", rare);
        }
        boolean named = !notice.name().isEmpty();
        Event rareEvidence = null;
        boolean isolated = false;
        boolean balanced = false;
        if (!named) {
            List<Event> matchingRare = rare.stream().filter(event -> matches(event, gain)).toList();
            if (matchingRare.size() > 1) {
                return decision(gain, Confidence.AMBIGUOUS, "multiple matching rare-drop messages", matchingRare);
            }
            if (matchingRare.isEmpty()) {
                isolated = rare.isEmpty() && isolatedGain(gain, notice);
                balanced = rare.isEmpty() && !isolated && mode == Mode.BALANCED && sameTickSingleton(gain, notice);
                if (!isolated && !balanced) {
                    return decision(gain, Confidence.UNATTRIBUTED, "no rare drop or isolated inventory gain corroborates notice",
                            rare.isEmpty() ? notices : rare);
                }
            } else {
                rareEvidence = matchingRare.getFirst();
            }
        }

        Event corroboration = rareEvidence;
        List<Event> competing = events.stream().filter(event -> event.sequence() != gain.sequence()
                && isReward(event) && !legacyMenuSubstitution(event) && sameRewardItem(event, gain)
                && (near(event, notice) || corroboration != null && near(event, corroboration))).toList();
        if (!competing.isEmpty()) {
            return decision(gain, Confidence.AMBIGUOUS, "competing inventory or sack rewards for item", competing);
        }
        if (mobMatch) {
            return decision(gain, Confidence.INFERRED, "post-notice inventory gain matches named mob drop table", notices);
        }
        if (balanced) {
            return decision(gain, Confidence.INFERRED,
                    "balanced: single identified same-tick inventory gain with post-notice packet", notices);
        }
        if (isolated) {
            return decision(gain, Confidence.INFERRED, "single isolated post-notice inventory gain", notices);
        }
        return decision(gain, Confidence.INFERRED, named ? "exact named reward and quantity" : "rare drop corroborates generic notice",
                named ? notices : List.of(notice, rareEvidence));
    }

    private boolean corroboratedMobCompanion(Event notice, Event rare) {
        List<Event> companions = events.stream().filter(candidate -> candidate.kind() == Kind.INVENTORY
                && near(candidate, rare) && near(candidate, notice) && matches(rare, candidate)
                && !legacyMenuSubstitution(candidate)
                && inventoryPacketSequence(candidate) > notice.sequence()
                && LootshareMobRewards.matches(notice.name(), candidate.itemId())).toList();
        if (companions.size() != 1) {
            return false;
        }
        Event companion = companions.getFirst();
        return events.stream().noneMatch(other -> other.kind() == Kind.LOOTSHARE && other.sequence() != notice.sequence()
                && near(other, companion) && (matches(other, companion)
                || LootshareMobRewards.matches(other.name(), companion.itemId())));
    }

    private boolean isolatedGain(Event gain, Event notice) {
        if (gain.kind() != Kind.INVENTORY || gain.quantity() != 1 || gain.detail().contains("CONTAINER_CONTENT")
                || gain.tick() <= notice.tick()
                || inventoryPacketSequence(gain) <= notice.sequence()) {
            return false;
        }
        return hasNoNearbyRewardEvidence(gain, notice);
    }

    private boolean sameTickSingleton(Event gain, Event notice) {
        // An end-of-tick diff alone cannot order the gain against the chat notice.
        // Require collector packet provenance, including for complete inventory updates.
        long packet = inventoryPacketSequence(gain);
        return gain.kind() == Kind.INVENTORY && gain.quantity() == 1 && !gain.itemId().isEmpty()
                && gain.tick() == notice.tick() && packet > notice.sequence() && packet < gain.sequence()
                && hasNoNearbyRewardEvidence(gain, notice)
                && events.stream().noneMatch(event -> event.kind() == Kind.LOOTSHARE
                    && event.sequence() != notice.sequence() && near(event, notice));
    }

    private boolean hasNoNearbyRewardEvidence(Event gain, Event notice) {
        return events.stream().noneMatch(event -> event.sequence() != gain.sequence()
                && (isReward(event) || event.kind() == Kind.RARE_DROP)
                && !legacyMenuSubstitution(event) && near(event, notice));
    }

    private boolean legacyMenuSubstitution(Event gain) {
        // Older captures have no slot indices. This pattern is a conservative replay-only
        // approximation of the live collector's reserved hotbar position check.
        return gain.kind() == Kind.INVENTORY && gain.detail().startsWith("[CONTAINER_SLOT]")
                && events.stream().anyMatch(event -> event.kind() == Kind.BLOCK && event.tick() == gain.tick()
                    && LootshareInventorySlots.MENU_ITEM_ID.equals(event.itemId()))
                && events.stream().filter(event -> event.kind() == Kind.INVENTORY && event.tick() == gain.tick()).count() == 1;
    }

    private long previousSackBatch(Event gain) {
        return sackHistory.stream()
                .filter(event -> event.tick() < gain.tick() && (event.kind() == Kind.SACK
                        || event.kind() == Kind.BLOCK && event.detail().equals("incomplete sack summary")))
                .mapToLong(Event::nanos).max().orElse(Long.MIN_VALUE);
    }

    private List<Event> sackBatchNotices(Event gain) {
        long previousBatch = previousSackBatch(gain);
        return sackHistory.stream().filter(event -> event.kind() == Kind.LOOTSHARE
                && event.nanos() >= previousBatch && event.nanos() <= gain.nanos()
                && gain.nanos() - event.nanos() <= SACK_LOOKBACK_NANOS).toList();
    }

    private List<Event> sackNotices(Event gain) {
        return sackBatchNotices(gain).stream().filter(event -> matches(event, gain)).toList();
    }

    public List<Long> sackMobContext(Event gain) {
        // Table membership is diagnostic only for delayed sack batches.
        return sackBatchNotices(gain).stream()
                .filter(event -> matchesMobReward(event, gain))
                .map(Event::sequence).toList();
    }

    public List<Long> sackCandidateSequences(Event gain) {
        List<Event> exact = sackNotices(gain);
        return (exact.isEmpty() && gain.detail().equals("isolated") ? corroboratedSackNotices(gain) : exact)
                .stream().map(Event::sequence).toList();
    }

    public List<String> mobContext(Event gain) {
        return events.stream().filter(event -> event.kind() == Kind.LOOTSHARE
                        && near(event, gain) && !event.detail().equals("critter capture"))
                .filter(event -> !LootshareMobRewards.eligible(event.name()).isEmpty())
                .map(event -> "seq=" + event.sequence() + " shard=" + event.name()
                        + " eligible=" + LootshareMobRewards.eligible(event.name()).stream().sorted().toList()
                        + " itemMatch=" + LootshareMobRewards.matches(event.name(), gain.itemId())
                        + " afterNotice=" + (inventoryPacketSequence(gain) > event.sequence()))
                .toList();
    }

    private Decision decideSack(Event gain) {
        List<Event> notices = sackNotices(gain);
        boolean exact = !notices.isEmpty();
        boolean isolated = gain.detail().equals("isolated");
        boolean completeMixed = gain.detail().equals("complete mixed");
        if (!exact && isolated && !gain.itemId().isEmpty()) {
            notices = corroboratedSackNotices(gain);
        }
        if (notices.isEmpty()) {
            return decision(gain, Confidence.UNATTRIBUTED, "no exact or independently corroborated sack reward", notices);
        }
        if (notices.size() != 1 || gain.itemId().isEmpty() || !(isolated || exact && completeMixed)
                || gain.nanos() <= sackSuppressedUntil) {
            return decision(gain, Confidence.AMBIGUOUS, "incomplete or ambiguous sack batch, unknown item ID, or competing notices", notices);
        }
        Event notice = notices.getFirst();
        Event rare = exact ? null : matchingSackRare(gain, notice).getFirst();
        List<Event> competing = sackHistory.stream().filter(event ->
                (event.kind() == Kind.INVENTORY && sameRewardItem(event, gain)
                    && event.tick() >= notice.tick() - window && event.tick() <= gain.tick() + window)
                || (event.kind() == Kind.SACK && event.sequence() != gain.sequence()
                    && event.tick() == gain.tick() && sameRewardItem(event, gain))
                || (event.kind() == Kind.BLOCK && ((event.name().isEmpty()
                        && (near(event, notice) || near(event, gain) || rare != null && near(event, rare)))
                    || (sameName(event, gain) && event.tick() >= notice.tick() - window
                        && event.tick() <= gain.tick() + window)))).toList();
        if (!competing.isEmpty()) {
            return decision(gain, Confidence.AMBIGUOUS, "competing inventory gain or activity in sack reconciliation", competing);
        }
        if (exact) {
            return decision(gain, Confidence.INFERRED, "complete sack row matches exact earlier named reward", notices);
        }
        return decision(gain, Confidence.INFERRED, "isolated sack row corroborated by earlier rare drop and Lootshare notice",
                List.of(notice, rare));
    }

    private List<Event> corroboratedSackNotices(Event gain) {
        return sackBatchNotices(gain).stream()
                .filter(notice -> notice.name().isEmpty() || matchesMobReward(notice, gain))
                .filter(notice -> matchingSackRare(gain, notice).size() == 1)
                .toList();
    }

    private List<Event> matchingSackRare(Event gain, Event notice) {
        long previousBatch = previousSackBatch(gain);
        return sackHistory.stream().filter(event -> event.kind() == Kind.RARE_DROP && near(event, notice)
                && event.nanos() >= previousBatch && event.nanos() <= gain.nanos() && matches(event, gain)).toList();
    }

    private static boolean matchesMobReward(Event notice, Event gain) {
        return !notice.detail().equals("critter capture") && LootshareMobRewards.matches(notice.name(), gain.itemId());
    }

    private static boolean sameRewardItem(Event first, Event second) {
        if (!first.itemId().isEmpty() && !second.itemId().isEmpty()) {
            return SkyblockItemResolver.canonicalizeId(first.itemId()).equals(SkyblockItemResolver.canonicalizeId(second.itemId()));
        }
        return sameName(first, second);
    }

    private static long inventoryPacketSequence(Event event) {
        String marker = "last packet sequence=";
        int start = event.detail().lastIndexOf(marker);
        if (start < 0) {
            return -1;
        }
        try {
            return Long.parseLong(event.detail().substring(start + marker.length()));
        } catch (NumberFormatException ignored) {
            return -1;
        }
    }

    private static Decision decision(Event gain, Confidence confidence, String reason, List<Event> evidence) {
        return new Decision(gain, confidence, reason, evidence.stream().map(Event::sequence).toList(),
                evidence.stream().map(event -> event.tick() - gain.tick()).toList());
    }

    private boolean near(Event first, Event second) {
        return Math.abs(first.tick() - second.tick()) <= window;
    }

    private static boolean matches(Event notice, Event gain) {
        return notice.quantity() == gain.quantity() && sameRewardItem(notice, gain);
    }

    private static boolean sameName(Event left, Event right) {
        return itemName(left.name()).equals(itemName(right.name()));
    }

    public static String itemName(String name) {
        return SkyblockItemResolver.itemKey(name);
    }

    private static boolean isReward(Event event) {
        return event.kind() == Kind.INVENTORY || event.kind() == Kind.SACK;
    }
}
