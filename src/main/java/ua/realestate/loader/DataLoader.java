package ua.realestate.loader;

import jakarta.validation.ConstraintViolation;
import jakarta.validation.Validation;
import jakarta.validation.Validator;
import jakarta.validation.ValidatorFactory;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import ua.realestate.repository.GenericRepository;
import ua.realestate.storage.FileStorage;

import java.io.IOException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;

public class DataLoader {

    private static final Logger log = LoggerFactory.getLogger(DataLoader.class);

    private final Validator validator;

    public DataLoader() {
        try (ValidatorFactory factory = Validation.buildDefaultValidatorFactory()) {
            this.validator = factory.getValidator();
        }
    }

    public DataLoader(Validator validator) {
        this.validator = Objects.requireNonNull(validator, "validator must not be null");
    }

    public <T> LoadResult load(Path file, FileStorage<T> storage, GenericRepository<T> repository) {
        Objects.requireNonNull(storage, "storage must not be null");
        Objects.requireNonNull(repository, "repository must not be null");

        List<T> items;
        try {
            items = storage.load(file);
        } catch (IOException | IllegalArgumentException e) {
            log.error("Failed to read file '{}': {}", file, e.getMessage());
            RejectedRecord fileError = new RejectedRecord(
                    0,
                    "file",
                    "Не вдалося прочитати файл: " + e.getMessage()
            );
            log.info("File '{}' summary: read={}, added={}, rejected={}", file, 0, 0, 1);
            log.warn("Rejected record #{} from '{}' [field={}]: {}",
                    fileError.recordNumber(), file, fileError.field(), fileError.message());
            return new LoadResult(0, 0, List.of(fileError));
        }

        int readCount = items.size();
        int addedCount = 0;
        List<RejectedRecord> rejected = new ArrayList<>();

        for (int i = 0; i < items.size(); i++) {
            int recordNumber = i + 1;
            T item = items.get(i);
            if (item == null) {
                rejected.add(new RejectedRecord(recordNumber, "record", "Запис не може бути null"));
                continue;
            }

            Set<ConstraintViolation<T>> violations = validator.validate(item);
            if (!violations.isEmpty()) {
                List<ConstraintViolation<T>> sorted = violations.stream()
                        .sorted(Comparator.comparing((ConstraintViolation<T> v) -> v.getPropertyPath().toString())
                                .thenComparing(ConstraintViolation::getMessage))
                        .toList();
                String fields = sorted.stream()
                        .map(v -> v.getPropertyPath().toString())
                        .collect(Collectors.joining(", "));
                String messages = sorted.stream()
                        .map(ConstraintViolation::getMessage)
                        .collect(Collectors.joining("; "));
                rejected.add(new RejectedRecord(recordNumber, fields, messages));
                continue;
            }

            if (repository.addIfAbsent(item)) {
                addedCount++;
            } else {
                String identity = repository.identityOf(item);
                rejected.add(new RejectedRecord(
                        recordNumber,
                        "identity",
                        "Дублікат ідентичності: " + identity
                ));
            }
        }

        log.info("File '{}' summary: read={}, added={}, rejected={}", file, readCount, addedCount, rejected.size());
        for (RejectedRecord r : rejected) {
            log.warn("Rejected record #{} from '{}' [field={}]: {}", r.recordNumber(), file, r.field(), r.message());
        }

        return new LoadResult(readCount, addedCount, rejected);
    }
}
