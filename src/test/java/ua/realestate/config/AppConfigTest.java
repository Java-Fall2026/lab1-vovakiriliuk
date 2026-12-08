package ua.realestate.config;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Properties;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class AppConfigTest {

    @TempDir
    Path tempDir;

    @Test
    @DisplayName("Should throw exception containing key name when key is missing in Properties")
    void shouldThrowExceptionWithKeyNameWhenKeyMissing() {
        Properties props = new Properties();
        props.setProperty("existing.key", "data/file.json");
        AppConfig config = new AppConfig(props);

        IllegalArgumentException exception = assertThrows(
                IllegalArgumentException.class,
                () -> config.getRequiredPath("data.missing.path")
        );

        assertTrue(exception.getMessage().contains("data.missing.path"));
    }

    @Test
    @DisplayName("Should read path from properties file")
    void shouldReadPathFromPropertiesFile() throws IOException {
        Path propsFile = tempDir.resolve("app.properties");
        Files.writeString(propsFile, "data.properties.path=data/properties.json\n", StandardCharsets.UTF_8);

        AppConfig config = AppConfig.fromPath(propsFile);

        assertEquals(Path.of("data/properties.json"), config.getRequiredPath("data.properties.path"));
    }
}
