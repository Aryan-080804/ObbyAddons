package me.obbyaddons.client.features.general.breadcrumbs;

import com.google.gson.JsonParser;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import javax.imageio.ImageIO;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class BreadcrumbStorageTest {
    private static final Instant CAPTURED = Instant.parse("2026-12-05T08:09:10.123456Z");
    private static byte[] jpeg;
    @TempDir Path root;

    @BeforeAll
    static void encodeFixture() {
        jpeg = BreadcrumbJpeg.INSTANCE.encode(640, 360, (x, y) -> x < 320 ? 0xB04020 : 0x2060BF);
    }

    @Test
    void keepsOnlyRequestedMetadataAndAssociatesEachScreenshotAfterRestart() throws IOException {
        var store = new BreadcrumbStorage(root);
        var first = store.save("", CAPTURED, jpeg);
        var alternate = BreadcrumbJpeg.INSTANCE.encode(32, 16, (x, y) -> 0x229977);
        var second = store.save("Note\n雪", CAPTURED.plusNanos(1), alternate);
        assertNotEquals(first.getId(), second.getId());

        var restarted = new BreadcrumbStorage(root);
        assertEquals(List.of(second, first), restarted.list());
        assertEquals("", first.getNote());
        assertEquals(CAPTURED, first.getTimestamp());
        assertArrayEquals(jpeg, Files.readAllBytes(restarted.screenshot(first.getId())));
        assertArrayEquals(alternate, Files.readAllBytes(restarted.screenshot(second.getId())));

        var metadataPath = restarted.screenshot(first.getId()).resolveSibling("breadcrumb.json");
        var metadata = JsonParser.parseString(Files.readString(metadataPath)).getAsJsonObject();
        assertEquals(Set.of("id", "note", "timestamp", "screenshot"), metadata.keySet());
        assertEquals(first.getId().toString(), metadata.get("id").getAsString());
        assertEquals(CAPTURED.toString(), metadata.get("timestamp").getAsString());
        assertEquals("screenshot.jpg", metadata.get("screenshot").getAsString());
    }

    @Test
    void jpegPreservesResolutionAspectAndOrientationAndSupportsThumbnails() throws IOException {
        var image = ImageIO.read(new ByteArrayInputStream(jpeg));
        assertEquals(0xFF, jpeg[0] & 0xFF);
        assertEquals(0xD8, jpeg[1] & 0xFF);
        assertEquals(640, image.getWidth());
        assertEquals(360, image.getHeight());
        assertTrue((image.getRGB(10, 40) >> 16 & 0xFF) > 150);
        assertTrue((image.getRGB(500, 40) & 0xFF) > 150);
        var full = BreadcrumbJpeg.INSTANCE.decode(new ByteArrayInputStream(jpeg), false);
        assertEquals(image.getWidth(), full.getWidth());
        assertEquals(image.getHeight(), full.getHeight());
        assertEquals(image.getRGB(10, 40), full.getRGB(10, 40));
        assertEquals(image.getRGB(500, 40), full.getRGB(500, 40));
        var thumbnail = BreadcrumbJpeg.INSTANCE.thumbnail(new ByteArrayInputStream(jpeg));
        assertEquals(320, thumbnail.getWidth());
        assertEquals(180, thumbnail.getHeight());
    }

    @Test
    void refusesOneByteOverAndReclaimsCapacityOnlyAfterDeletion() throws IOException {
        var store = new BreadcrumbStorage(root, jpeg.length);
        assertThrows(BreadcrumbStorage.LimitReached.class,
                () -> store.save("", CAPTURED, new byte[jpeg.length + 1]));
        var original = store.save("keep", CAPTURED, jpeg);
        assertThrows(BreadcrumbStorage.LimitReached.class, () -> store.save("over", CAPTURED, jpeg));
        assertEquals(List.of(original), store.list());
        var screenshot = store.screenshot(original.getId());
        assertEquals(jpeg.length, Files.size(screenshot));
        store.delete(original.getId());
        assertFalse(Files.exists(screenshot));
        assertTrue(store.list().isEmpty());
        var replacement = store.save("", CAPTURED, jpeg);
        assertEquals(List.of(replacement), new BreadcrumbStorage(root, jpeg.length).list());
    }

    @Test
    void editsOnlyTheNoteAndRetainsAnEntryWithAMissingScreenshot() throws IOException {
        var store = new BreadcrumbStorage(root);
        var saved = store.save("before", CAPTURED, jpeg);
        var screenshot = store.screenshot(saved.getId());
        assertEquals("after", store.edit(saved.getId(), "after").getNote());
        assertArrayEquals(jpeg, Files.readAllBytes(screenshot));
        Files.delete(screenshot);
        var restarted = new BreadcrumbStorage(root);
        var loaded = restarted.list().getFirst();
        assertEquals(saved.getId(), loaded.getId());
        assertEquals(CAPTURED, loaded.getTimestamp());
        assertEquals("after", loaded.getNote());
        restarted.delete(loaded.getId());
        assertTrue(restarted.list().isEmpty());
    }

    @Test
    void recoversInterruptedCreateDeleteAndNoteEdit() throws IOException {
        var store = new BreadcrumbStorage(root, jpeg.length);
        var saved = store.save("original", CAPTURED, jpeg);
        var pending = Files.createDirectory(root.resolve(".pending-" + UUID.randomUUID()));
        Files.write(pending.resolve("screenshot.jpg"), jpeg);
        var deleted = Files.createDirectory(root.resolve(".deleted-" + UUID.randomUUID()));
        Files.write(deleted.resolve("screenshot.jpg"), jpeg);
        var note = store.screenshot(saved.getId()).resolveSibling(".note.tmp");
        Files.writeString(note, "{partial");

        var restarted = new BreadcrumbStorage(root, jpeg.length);
        assertEquals(List.of(saved), restarted.list());
        assertFalse(Files.exists(pending));
        assertFalse(Files.exists(deleted));
        assertEquals("replacement", restarted.edit(saved.getId(), "replacement").getNote());
        assertFalse(Files.exists(note));
    }

    @Test
    void captureOrEncodingFailureCannotCommitWithoutAnImage() {
        assertThrows(IllegalStateException.class, () -> BreadcrumbJpeg.INSTANCE.encode(2, 2, (x, y) -> {
            throw new IllegalStateException("capture unavailable");
        }));
        var store = new BreadcrumbStorage(root);
        assertThrows(IllegalArgumentException.class, () -> store.save("", CAPTURED, new byte[0]));
        assertTrue(store.list().isEmpty());
    }

    @Test
    void partialDiskWriteDoesNotPublishAnEntryOrConsumeCapacity() throws IOException {
        var store = new BreadcrumbStorage(root, jpeg.length, (path, bytes) -> {
            try {
                Files.write(path, new byte[]{bytes[0]});
            } catch (IOException exception) {
                throw new UncheckedIOException(exception);
            }
            throw new UncheckedIOException(new IOException("simulated disk write failure"));
        });
        assertThrows(UncheckedIOException.class, () -> store.save("partial", CAPTURED, jpeg));
        try (var paths = Files.list(root)) {
            assertEquals(List.of(".lock"), paths.map(Path::getFileName).map(Path::toString).toList());
        }
        var restarted = new BreadcrumbStorage(root, jpeg.length);
        assertTrue(restarted.list().isEmpty());
        restarted.save("retry", CAPTURED, jpeg);
        assertEquals(1, restarted.list().size());
    }

    @Test
    void readsLargeHistoryInTimestampOrderWithoutDecodingImages() throws IOException {
        var store = new BreadcrumbStorage(root);
        for (int index = 0; index < 1000; index++) {
            store.save("Note " + index, CAPTURED.plusSeconds(index), jpeg);
        }
        var entries = new BreadcrumbStorage(root).list();
        assertEquals(1000, entries.size());
        assertEquals("Note 999", entries.getFirst().getNote());
        assertEquals("Note 0", entries.getLast().getNote());
        assertEquals(1000, entries.stream().map(Breadcrumb::getId).distinct().count());
    }
}
