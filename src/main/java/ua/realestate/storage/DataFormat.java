package ua.realestate.storage;

import java.nio.file.Path;
import java.util.Locale;

public enum DataFormat {
    JSON,
    YAML;

    public static DataFormat fromPath(Path file) {
        if (file == null || file.getFileName() == null) {
            throw new IllegalArgumentException("File path must not be null");
        }
        String fileName = file.getFileName().toString();
        int dotIndex = fileName.lastIndexOf('.');
        if (dotIndex < 0 || dotIndex == fileName.length() - 1) {
            throw new IllegalArgumentException("Unknown or missing file extension: " + fileName);
        }
        String extension = fileName.substring(dotIndex + 1).toLowerCase(Locale.ROOT);
        return switch (extension) {
            case "json" -> JSON;
            case "yaml", "yml" -> YAML;
            default -> throw new IllegalArgumentException("Unsupported file extension '." + extension + "' in " + fileName);
        };
    }
}
