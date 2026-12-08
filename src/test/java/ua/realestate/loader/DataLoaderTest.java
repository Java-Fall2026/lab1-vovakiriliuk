package ua.realestate.loader;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import ua.realestate.model.Landlord;
import ua.realestate.model.Property;
import ua.realestate.model.PropertyType;
import ua.realestate.repository.PropertyRepository;
import ua.realestate.storage.FileStorage;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class DataLoaderTest {

    @TempDir
    Path tempDir;

    private DataLoader dataLoader;
    private FileStorage<Property> storage;
    private PropertyRepository repository;

    @BeforeEach
    void setUp() {
        dataLoader = new DataLoader();
        storage = new FileStorage<>(Property.class);
        repository = new PropertyRepository();
    }

    private Landlord validLandlord() {
        return new Landlord("1234567890", "Іван Петренко", "+380501112233");
    }

    @Test
    @DisplayName("Should load valid records and reject invalid records with details")
    void shouldLoadValidAndRejectInvalidRecords() throws IOException {
        Path file = tempDir.resolve("mixed.json");
        List<Property> items = List.of(
                new Property("8000000000:01:001:0001", "вул. Хрещатик, 10, Київ", validLandlord(), PropertyType.APARTMENT, 18000.0),
                new Property("INVALID", "вул. Липська, 5, Київ", validLandlord(), PropertyType.APARTMENT, 15000.0),
                new Property("8000000000:01:001:0002", "пр. Перемоги, 45, Київ", validLandlord(), PropertyType.HOUSE, -500.0)
        );
        storage.save(file, items);

        LoadResult result = dataLoader.load(file, storage, repository);

        assertEquals(3, result.readCount());
        assertEquals(1, result.addedCount());
        assertEquals(2, result.rejected().size());
        assertEquals(1, repository.size());

        assertEquals(2, result.rejected().get(0).recordNumber());
        assertEquals("cadastralNumber", result.rejected().get(0).field());

        assertEquals(3, result.rejected().get(1).recordNumber());
        assertEquals("monthlyRent", result.rejected().get(1).field());
    }

    @Test
    @DisplayName("Should reject duplicate identity records")
    void shouldRejectDuplicateIdentity() throws IOException {
        Path file = tempDir.resolve("duplicates.yaml");
        List<Property> items = List.of(
                new Property("8000000000:01:001:0001", "вул. Хрещатик, 10, Київ", validLandlord(), PropertyType.APARTMENT, 18000.0),
                new Property("8000000000:01:001:0001", "вул. Хрещатик, 10 (дубль), Київ", validLandlord(), PropertyType.APARTMENT, 20000.0)
        );
        storage.save(file, items);

        LoadResult result = dataLoader.load(file, storage, repository);

        assertEquals(2, result.readCount());
        assertEquals(1, result.addedCount());
        assertEquals(1, result.rejected().size());
        assertEquals(2, result.rejected().get(0).recordNumber());
        assertEquals("identity", result.rejected().get(0).field());
        assertTrue(result.rejected().get(0).message().contains("8000000000:01:001:0001"));
    }

    @Test
    @DisplayName("Should handle broken file without throwing exception")
    void shouldHandleBrokenFileSafely() throws IOException {
        Path brokenFile = tempDir.resolve("broken.json");
        Files.writeString(brokenFile, "{ invalid json [", StandardCharsets.UTF_8);

        LoadResult result = dataLoader.load(brokenFile, storage, repository);

        assertEquals(0, result.readCount());
        assertEquals(0, result.addedCount());
        assertEquals(1, result.rejected().size());
        assertEquals("file", result.rejected().get(0).field());
    }

    @Test
    @DisplayName("Should handle non-existent file without throwing exception")
    void shouldHandleNonExistentFileSafely() {
        Path missingFile = tempDir.resolve("missing.json");

        LoadResult result = dataLoader.load(missingFile, storage, repository);

        assertEquals(0, result.readCount());
        assertEquals(0, result.addedCount());
        assertEquals(1, result.rejected().size());
        assertEquals("file", result.rejected().get(0).field());
    }
}
