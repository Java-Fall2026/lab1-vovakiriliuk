package ua.realestate.storage;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import ua.realestate.model.ContractStatus;
import ua.realestate.model.Landlord;
import ua.realestate.model.LeaseContract;
import ua.realestate.model.Property;
import ua.realestate.model.PropertyType;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class FileStorageTest {

    @TempDir
    Path tempDir;

    private Property sampleProperty() {
        Landlord landlord = new Landlord("1234567890", "Іван Петренко", "+380501112233");
        return new Property("8000000000:01:001:0001", "вул. Хрещатик, 10, Київ", landlord, PropertyType.APARTMENT, 18000.0);
    }

    private LeaseContract sampleContract() {
        return LeaseContract.of(
                "CNT-001",
                sampleProperty(),
                "ТОВ Альфа",
                LocalDate.of(2025, 1, 10),
                LocalDate.of(2026, 11, 2),
                18000.0,
                ContractStatus.ACTIVE
        );
    }

    @Test
    @DisplayName("Should save and load entities in JSON format")
    void shouldSaveAndLoadJson() throws IOException {
        FileStorage<Property> storage = new FileStorage<>(Property.class);
        Path file = tempDir.resolve("properties.json");
        List<Property> input = List.of(sampleProperty());

        storage.save(file, input);
        List<Property> loaded = storage.load(file);

        assertEquals(1, loaded.size());
        assertEquals(input.get(0), loaded.get(0));
        assertEquals(18000.0, loaded.get(0).getMonthlyRent());
    }

    @Test
    @DisplayName("Should save and load entities in YAML format")
    void shouldSaveAndLoadYaml() throws IOException {
        FileStorage<LeaseContract> storage = new FileStorage<>(LeaseContract.class);
        Path file = tempDir.resolve("contracts.yaml");
        List<LeaseContract> input = List.of(sampleContract());

        storage.save(file, input);
        List<LeaseContract> loaded = storage.load(file);

        assertEquals(1, loaded.size());
        assertEquals("CNT-001", loaded.get(0).getContractNumber());
        assertEquals(LocalDate.of(2026, 11, 2), loaded.get(0).getEndDate());
    }

    @Test
    @DisplayName("Should serialize LocalDate as ISO string in JSON and YAML")
    void shouldSerializeDatesAsIsoStrings() throws IOException {
        FileStorage<LeaseContract> storage = new FileStorage<>(LeaseContract.class);
        List<LeaseContract> input = List.of(sampleContract());

        Path jsonFile = tempDir.resolve("contracts.json");
        Path yamlFile = tempDir.resolve("contracts.yml");

        storage.save(jsonFile, input);
        storage.save(yamlFile, input);

        String jsonContent = Files.readString(jsonFile, StandardCharsets.UTF_8);
        String yamlContent = Files.readString(yamlFile, StandardCharsets.UTF_8);

        assertTrue(jsonContent.contains("\"2026-11-02\""));
        assertTrue(yamlContent.contains("2026-11-02"));
    }

    @Test
    @DisplayName("Should throw IllegalArgumentException for unknown file extension")
    void shouldThrowForUnknownExtension() {
        FileStorage<Property> storage = new FileStorage<>(Property.class);
        Path txtFile = tempDir.resolve("data.txt");
        Path noExtFile = tempDir.resolve("datafile");

        assertThrows(IllegalArgumentException.class, () -> storage.load(txtFile));
        assertThrows(IllegalArgumentException.class, () -> storage.save(txtFile, List.of(sampleProperty())));
        assertThrows(IllegalArgumentException.class, () -> DataFormat.fromPath(noExtFile));
    }
}
