package ua.realestate.storage;

import com.fasterxml.jackson.databind.JavaType;
import com.fasterxml.jackson.databind.ObjectMapper;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Collections;
import java.util.List;
import java.util.Objects;

public class FileStorage<T> {

    private final Class<T> itemType;
    private final ObjectMapper jsonMapper;
    private final ObjectMapper yamlMapper;

    public FileStorage(Class<T> itemType) {
        this.itemType = Objects.requireNonNull(itemType, "itemType must not be null");
        this.jsonMapper = JacksonConfig.createJsonMapper();
        this.yamlMapper = JacksonConfig.createYamlMapper();
    }

    private ObjectMapper mapperFor(DataFormat format) {
        return switch (format) {
            case JSON -> jsonMapper;
            case YAML -> yamlMapper;
        };
    }

    public List<T> load(Path file) throws IOException {
        DataFormat format = DataFormat.fromPath(file);
        ObjectMapper mapper = mapperFor(format);
        JavaType listType = mapper.getTypeFactory().constructCollectionType(List.class, itemType);
        List<T> items = mapper.readValue(file.toFile(), listType);
        return items != null ? items : Collections.emptyList();
    }

    public void save(Path file, List<T> items) throws IOException {
        Objects.requireNonNull(items, "items must not be null");
        DataFormat format = DataFormat.fromPath(file);
        ObjectMapper mapper = mapperFor(format);
        Path parent = file.getParent();
        if (parent != null) {
            Files.createDirectories(parent);
        }
        mapper.writeValue(file.toFile(), items);
    }
}
