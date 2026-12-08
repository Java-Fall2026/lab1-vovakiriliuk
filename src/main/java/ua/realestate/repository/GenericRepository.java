package ua.realestate.repository;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import ua.realestate.exception.DuplicateIdentityException;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import java.util.stream.Stream;

public class GenericRepository<T> {

    private static final Logger log = LoggerFactory.getLogger(GenericRepository.class);

    private final String name;
    private final IdentityExtractor<T> extractor;
    private final Map<String, T> storage;

    public GenericRepository(String name, IdentityExtractor<T> extractor) {
        if (name == null || name.isBlank()) {
            throw new IllegalArgumentException("Repository name cannot be null or blank");
        }
        if (extractor == null) {
            throw new IllegalArgumentException("IdentityExtractor cannot be null");
        }
        this.name = name.trim();
        this.extractor = extractor;
        this.storage = new ConcurrentHashMap<>();
    }

    public String getName() {
        return name;
    }

    public String identityOf(T item) {
        if (item == null) {
            throw new IllegalArgumentException("Item cannot be null in repository '" + name + "'");
        }
        return extractor.identityOf(item);
    }

    public void add(T item) {
        String identity = validateItemAndIdentity(item);
        T existing = storage.putIfAbsent(identity, item);
        if (existing != null) {
            log.error("Duplicate identity '{}' in repository '{}'", identity, name);
            throw new DuplicateIdentityException("Duplicate identity '" + identity + "' in repository '" + name + "'");
        }
        log.info("Added item with identity '{}' to repository '{}'", identity, name);
    }

    public boolean addIfAbsent(T item) {
        String identity = validateItemAndIdentity(item);
        if (storage.putIfAbsent(identity, item) != null) {
            return false;
        }
        log.info("Added item with identity '{}' to repository '{}'", identity, name);
        return true;
    }

    public boolean replace(T item) {
        String identity = validateItemAndIdentity(item);
        T previous = storage.replace(identity, item);
        if (previous == null) {
            log.warn("Cannot replace: item with identity '{}' not found in repository '{}'", identity, name);
            return false;
        }
        log.info("Replaced item with identity '{}' in repository '{}'", identity, name);
        return true;
    }

    public void addAll(Collection<? extends T> items) {
        if (items == null) {
            log.error("Items collection cannot be null in repository '{}'", name);
            throw new IllegalArgumentException("Items collection cannot be null in repository '" + name + "'");
        }
        for (T item : items) {
            add(item);
        }
    }

    public boolean removeByIdentity(String identity) {
        if (identity == null || identity.isBlank()) {
            log.warn("Cannot remove: item with blank identity in repository '{}'", name);
            return false;
        }
        if (storage.remove(identity) == null) {
            log.warn("Cannot remove: item with identity '{}' not found in repository '{}'", identity, name);
            return false;
        }
        log.info("Removed item with identity '{}' from repository '{}'", identity, name);
        return true;
    }

    public Optional<T> findByIdentity(String identity) {
        if (identity == null || identity.isBlank()) {
            log.warn("Cannot find item with null or blank identity in repository '{}'", name);
            return Optional.empty();
        }
        T item = storage.get(identity);
        if (item == null) {
            log.warn("Item with identity '{}' not found in repository '{}'", identity, name);
            return Optional.empty();
        }
        log.info("Found item with identity '{}' in repository '{}'", identity, name);
        return Optional.of(item);
    }

    public List<T> findAll() {
        return new ArrayList<>(storage.values());
    }

    public List<T> findAllSorted(Comparator<T> comparator) {
        if (comparator == null) {
            log.error("Comparator cannot be null in repository '{}'", name);
            throw new IllegalArgumentException("Comparator cannot be null in repository '" + name + "'");
        }
        List<T> result = storage.values().stream()
                .sorted(comparator)
                .toList();
        log.info("Sorted repository '{}' by custom comparator, returned {} items", name, result.size());
        return result;
    }

    public List<T> findAllSortedByIdentity(SortOrder order) {
        if (order == null) {
            log.error("SortOrder cannot be null in repository '{}'", name);
            throw new IllegalArgumentException("SortOrder cannot be null in repository '" + name + "'");
        }
        Comparator<T> comparator = Comparator.comparing(extractor::identityOf);
        if (order == SortOrder.DESC) {
            comparator = comparator.reversed();
        }
        List<T> result = storage.values().stream()
                .sorted(comparator)
                .toList();
        log.info("Sorted repository '{}' by identity ({}), returned {} items", name, order, result.size());
        return result;
    }

    public Stream<T> stream() {
        return storage.values().stream();
    }

    public int size() {
        return storage.size();
    }

    private String validateItemAndIdentity(T item) {
        if (item == null) {
            log.error("Cannot process null item in repository '{}'", name);
            throw new IllegalArgumentException("Item cannot be null in repository '" + name + "'");
        }
        String identity = extractor.identityOf(item);
        if (identity == null || identity.isBlank()) {
            log.error("Item identity cannot be null or blank in repository '{}'", name);
            throw new IllegalArgumentException("Item identity cannot be null or blank in repository '" + name + "'");
        }
        return identity;
    }
}
