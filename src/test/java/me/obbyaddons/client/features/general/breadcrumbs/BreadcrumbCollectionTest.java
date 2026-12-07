package me.obbyaddons.client.features.general.breadcrumbs;

import com.google.gson.JsonArray;
import com.google.gson.JsonParser;
import me.obbyaddons.client.gui.BreadcrumbMembershipDraft;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class BreadcrumbCollectionTest {
    private static final Instant CAPTURED = Instant.parse("2026-12-05T10:00:00Z");
    private static final byte[] JPEG = BreadcrumbJpeg.INSTANCE.encode(32, 16, (x, y) -> 0x8060A0);
    @TempDir Path root;

    @Test
    void createsRenamesAndDeletesOnlyCollectionMetadata() throws IOException {
        var store = new BreadcrumbStorage(root);
        var breadcrumb = store.save("legacy", CAPTURED, JPEG);
        var metadata = store.screenshot(breadcrumb.getId()).resolveSibling("breadcrumb.json");
        var original = Files.readAllBytes(metadata);
        var manager = new BreadcrumbCollectionManager(store);
        var a = manager.create("  Fishing spots  ");
        var b = manager.create("Favorites");
        assertNotEquals(a.getId(), b.getId());
        assertEquals("Fishing spots", a.getName());
        assertThrows(IllegalArgumentException.class, () -> manager.create("  "));
        assertThrows(IllegalArgumentException.class, () -> manager.rename(a.getId(), "bad\nname"));
        assertThrows(IOException.class, () -> manager.rename(UUID.randomUUID(), "missing"));

        manager.setMember(a.getId(), breadcrumb.getId(), true);
        manager.setMember(b.getId(), breadcrumb.getId(), true);
        manager.rename(a.getId(), "Fishing");
        var renamed = manager.browse().getCollections().getFirst();
        assertEquals(a.getId(), renamed.getId());
        assertEquals(a.getCreatedAt(), renamed.getCreatedAt());
        assertEquals("Fishing", renamed.getName());
        assertEquals(List.of(breadcrumb.getId()), renamed.getMembers());
        manager.delete(a.getId());
        assertEquals(List.of(breadcrumb.getId()), manager.browse().getCollections().getFirst().getMembers());
        assertEquals(List.of(breadcrumb), store.list());
        assertArrayEquals(original, Files.readAllBytes(metadata));
        assertArrayEquals(JPEG, Files.readAllBytes(store.screenshot(breadcrumb.getId())));
    }

    @Test
    void multipleMembershipsAreUniqueOrderedAndPersistent() {
        var store = new BreadcrumbStorage(root);
        var manager = new BreadcrumbCollectionManager(store);
        var a = manager.create("A").getId();
        var b = manager.create("B").getId();
        var first = store.save("first", CAPTURED, JPEG).getId();
        var second = store.save("second", CAPTURED.plusSeconds(10), JPEG).getId();
        manager.setMemberships(second, Set.of(a, b));
        manager.setMember(a, first, true);
        manager.setMember(a, second, true);
        var restarted = new BreadcrumbCollectionManager(new BreadcrumbStorage(root));
        assertEquals(List.of(a, b), restarted.browse().getCollections().stream().map(BreadcrumbCollection::getId).toList());
        assertEquals(List.of(second, first), restarted.browse().getCollections().getFirst().getMembers());
        restarted.setMemberships(second, Set.of(b));
        assertEquals(List.of(first), restarted.browse().getCollections().getFirst().getMembers());
        assertEquals(List.of(second), restarted.browse().getCollections().getLast().getMembers());
        assertEquals(2, store.list().size());
    }

    @Test
    void coverReferencesCanChangeClearAndSurviveRestartWithoutImageCopies() throws IOException {
        var store = new BreadcrumbStorage(root);
        var manager = new BreadcrumbCollectionManager(store);
        var collection = manager.create("Places").getId();
        var a = store.save("a", CAPTURED, JPEG).getId();
        var b = store.save("b", CAPTURED, JPEG).getId();
        assertThrows(IOException.class, () -> manager.setCover(collection, UUID.randomUUID()));
        manager.setCover(collection, a);
        assertEquals(a, manager.browse().getCollections().getFirst().getCoverId());
        manager.setCover(collection, b);
        assertEquals(b, new BreadcrumbCollectionManager(new BreadcrumbStorage(root)).browse().getCollections().getFirst().getCoverId());
        assertTrue(manager.browse().getCollections().getFirst().getMembers().isEmpty());
        assertEquals(2, screenshots());
        Files.delete(store.screenshot(b));
        var view = manager.browse();
        assertEquals(b, view.getCollections().getFirst().getCoverId());
        assertTrue(view.getBreadcrumbs().containsKey(b));
        assertThrows(IOException.class, () -> manager.setCover(collection, b));
        manager.setCover(collection, null);
        assertNull(manager.browse().getCollections().getFirst().getCoverId());
    }

    @Test
    void deletingABreadcrumbClearsEveryMembershipAndCoverButKeepsOtherEntries() throws IOException {
        var store = new BreadcrumbStorage(root);
        var manager = new BreadcrumbCollectionManager(store);
        var a = manager.create("A").getId();
        var b = manager.create("B").getId();
        var deleted = store.save("delete", CAPTURED, JPEG, Set.of(a, b)).getId();
        var kept = store.save("keep", CAPTURED, JPEG, Set.of(a, b)).getId();
        manager.setCover(a, deleted);
        manager.setCover(b, kept);
        store.delete(deleted);
        var collections = manager.browse().getCollections();
        assertEquals(List.of(kept), collections.getFirst().getMembers());
        assertEquals(List.of(kept), collections.getLast().getMembers());
        assertNull(collections.getFirst().getCoverId());
        assertEquals(kept, collections.getLast().getCoverId());
        assertEquals(1, screenshots());
        assertFalse(Files.readString(root.resolve("collections.json")).contains(deleted.toString()));
    }

    @Test
    void interruptedSaveAndInterruptedCollectionWriteRecoverTheCommittedIndex() throws IOException {
        var store = new BreadcrumbStorage(root);
        var manager = new BreadcrumbCollectionManager(store);
        var a = manager.create("A").getId();
        var kept = store.save("keep", CAPTURED, JPEG, Set.of(a));
        var interrupted = UUID.randomUUID();
        var pending = Files.createDirectory(root.resolve(".pending-" + interrupted));
        Files.write(pending.resolve("screenshot.jpg"), JPEG);
        var records = readIndex();
        var members = records.get(0).getAsJsonObject().getAsJsonArray("members");
        members.add(interrupted.toString());
        Files.writeString(root.resolve("collections.json"), records.toString());
        Files.writeString(root.resolve(".collections.tmp"), "[partial");

        var restarted = new BreadcrumbCollectionManager(new BreadcrumbStorage(root));
        assertEquals(List.of(kept.getId()), restarted.browse().getCollections().getFirst().getMembers());
        assertFalse(Files.exists(pending));
        assertFalse(Files.exists(root.resolve(".collections.tmp")));
        assertFalse(Files.readString(root.resolve("collections.json")).contains(interrupted.toString()));
        assertEquals(1, screenshots());
    }

    @Test
    void missingMetadataAndDuplicateMembershipReferencesDoNotDistortCounts() throws IOException {
        var store = new BreadcrumbStorage(root);
        var manager = new BreadcrumbCollectionManager(store);
        var collection = manager.create("A").getId();
        var kept = store.save("keep", CAPTURED, JPEG, Set.of(collection)).getId();
        var missing = store.save("missing", CAPTURED, JPEG, Set.of(collection)).getId();
        manager.setCover(collection, missing);
        var index = readIndex();
        index.get(0).getAsJsonObject().getAsJsonArray("members").add(kept.toString());
        Files.writeString(root.resolve("collections.json"), index.toString());
        Files.delete(store.screenshot(missing).resolveSibling("breadcrumb.json"));

        var view = manager.browse();
        assertEquals(List.of(kept), view.getCollections().getFirst().getMembers());
        assertEquals(missing, view.getCollections().getFirst().getCoverId());
        assertFalse(view.getBreadcrumbs().containsKey(missing));
        assertEquals(2, screenshots());
    }

    @Test
    void rejectsInvalidAndDuplicateCollectionIdsAndIsolatesMalformedData() throws IOException {
        var store = new BreadcrumbStorage(root);
        var manager = new BreadcrumbCollectionManager(store);
        manager.create("A");
        var records = readIndex();
        var index = root.resolve("collections.json");
        var duplicate = records.deepCopy();
        duplicate.add(records.get(0));
        for (String invalid : List.of(duplicate.toString(),
                records.toString().replace(records.get(0).getAsJsonObject().get("id").getAsString(), "not-a-uuid"),
                "[broken", "[{}]")) {
            Files.writeString(index, invalid);
            assertThrows(IOException.class, manager::browse);
            assertThrows(IOException.class, () -> manager.create("B"));
            assertEquals(invalid, Files.readString(index));
        }
        var unassigned = store.save("", CAPTURED, JPEG);
        assertEquals(List.of(unassigned), store.list());
        store.delete(unassigned.getId());
        assertTrue(store.list().isEmpty());
        assertEquals("[{}]", Files.readString(index));
    }

    @Test
    void optionalSaveCommitsExactlyOneRecordAndDoesNotApplyCancelledChoices() throws IOException {
        var store = new BreadcrumbStorage(root);
        var manager = new BreadcrumbCollectionManager(store);
        var a = manager.create("A");
        var b = manager.create("Created during save");
        var initial = Set.of(a.getId());
        var cancelled = new BreadcrumbMembershipDraft(initial);
        cancelled.toggle(a.getId());
        cancelled.select(b.getId());
        var one = store.save("original selection", CAPTURED, JPEG, initial);
        var neither = store.save("quick save", CAPTURED, JPEG);
        var picker = new BreadcrumbMembershipDraft(initial);
        picker.select(b.getId());
        var both = store.save("both", CAPTURED, JPEG, picker.snapshot(manager.choices()));

        assertEquals(List.of(one.getId(), both.getId()), manager.browse().getCollections().getFirst().getMembers());
        assertEquals(List.of(both.getId()), manager.browse().getCollections().getLast().getMembers());
        assertTrue(manager.browse().getCollections().stream().noneMatch(c -> c.getMembers().contains(neither.getId())));
        assertEquals(3, store.list().size());
        assertEquals(3, screenshots());
    }

    @Test
    void failedAssignmentSaveNeverPublishesARecordAndLeavesQuotaUnchanged() throws IOException {
        var store = new BreadcrumbStorage(root, JPEG.length);
        var manager = new BreadcrumbCollectionManager(store);
        var collection = manager.create("A").getId();
        assertThrows(IOException.class, () -> store.save("", CAPTURED, JPEG, Set.of(UUID.randomUUID())));
        Files.createDirectory(root.resolve(".collections.tmp"));
        Files.writeString(root.resolve(".collections.tmp").resolve("block"), "blocked");
        assertThrows(IOException.class, () -> store.save("", CAPTURED, JPEG, Set.of(collection)));
        assertTrue(store.list().isEmpty());
        assertEquals(0, screenshots());
        Files.delete(root.resolve(".collections.tmp").resolve("block"));
        var saved = store.save("", CAPTURED, JPEG, Set.of(collection));
        assertThrows(BreadcrumbStorage.LimitReached.class, () -> store.save("", CAPTURED, JPEG, Set.of(collection)));
        assertEquals(List.of(saved.getId()), manager.browse().getCollections().getFirst().getMembers());
        assertEquals(JPEG.length, Files.size(store.screenshot(saved.getId())));
    }

    private JsonArray readIndex() throws IOException {
        return JsonParser.parseString(Files.readString(root.resolve("collections.json"))).getAsJsonArray();
    }

    private long screenshots() throws IOException {
        try (var files = Files.walk(root)) {
            return files.filter(path -> path.getFileName().toString().endsWith(".jpg")).count();
        }
    }
}
