package ua.realestate.config;

import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Objects;
import java.util.Properties;

public class AppConfig {

    private final Properties properties;

    public AppConfig(Properties properties) {
        this.properties = Objects.requireNonNull(properties, "properties must not be null");
    }

    public static AppConfig fromResource(String resourceName) throws IOException {
        Objects.requireNonNull(resourceName, "resourceName must not be null");
        try (InputStream in = AppConfig.class.getClassLoader().getResourceAsStream(resourceName)) {
            if (in == null) {
                throw new IOException("Configuration resource not found: " + resourceName);
            }
            Properties props = new Properties();
            props.load(new InputStreamReader(in, StandardCharsets.UTF_8));
            return new AppConfig(props);
        }
    }

    public static AppConfig fromPath(Path path) throws IOException {
        Objects.requireNonNull(path, "path must not be null");
        try (InputStream in = Files.newInputStream(path)) {
            Properties props = new Properties();
            props.load(new InputStreamReader(in, StandardCharsets.UTF_8));
            return new AppConfig(props);
        }
    }

    public String getRequired(String key) {
        Objects.requireNonNull(key, "key must not be null");
        String value = properties.getProperty(key);
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException("Missing required configuration key: " + key);
        }
        return value.trim();
    }

    public Path getRequiredPath(String key) {
        return Path.of(getRequired(key));
    }

    public int getRequiredInt(String key) {
        String raw = getRequired(key);
        try {
            return Integer.parseInt(raw);
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException("Invalid integer value for key '" + key + "': " + raw, e);
        }
    }
}
