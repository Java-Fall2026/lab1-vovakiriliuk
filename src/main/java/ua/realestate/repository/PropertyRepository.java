package ua.realestate.repository;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import ua.realestate.model.Property;
import ua.realestate.model.PropertyType;

import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Collectors;

/**
 * Domain repository for {@link Property} entities with Stream API sorting, searching, and aggregation.
 */
public class PropertyRepository extends GenericRepository<Property> {

    private static final Logger log = LoggerFactory.getLogger(PropertyRepository.class);

    public PropertyRepository() {
        super("properties", Property::getCadastralNumber);
    }

    /**
     * Returns all properties sorted by monthly rent ascending, then by cadastral number.
     */
    public List<Property> findAllSortedByMonthlyRentAsc() {
        List<Property> result = findAllSorted(
                Comparator.comparingDouble(Property::getMonthlyRent)
                        .thenComparing(Property::getCadastralNumber)
        );
        log.info("Sorted '{}' by monthlyRent (ASC), returned {} items", getName(), result.size());
        return result;
    }

    /**
     * Returns all properties sorted by property type ascending, then by monthly rent descending.
     */
    public List<Property> findAllSortedByTypeAndRentDesc() {
        List<Property> result = findAllSorted(
                Comparator.comparing(Property::getType)
                        .thenComparing(Comparator.comparingDouble(Property::getMonthlyRent).reversed())
                        .thenComparing(Property::getCadastralNumber)
        );
        log.info("Sorted '{}' by type (ASC) and monthlyRent (DESC), returned {} items", getName(), result.size());
        return result;
    }

    /**
     * Returns all properties sorted by address case-insensitively with nulls placed last.
     */
    public List<Property> findAllSortedByAddressNullsLast() {
        List<Property> result = findAllSorted(
                Comparator.comparing(Property::getAddress, Comparator.nullsLast(String::compareToIgnoreCase))
                        .thenComparing(Property::getCadastralNumber)
        );
        log.info("Sorted '{}' by address (ASC, nullsLast), returned {} items", getName(), result.size());
        return result;
    }

    /**
     * Finds properties whose address contains the given substring (case-insensitive).
     */
    public List<Property> findByAddressContaining(String addressPart) {
        if (addressPart == null || addressPart.isBlank()) {
            log.error("Address search query cannot be null or blank in '{}'", getName());
            throw new IllegalArgumentException("Address search query cannot be null or blank");
        }
        String needle = addressPart.trim().toLowerCase(Locale.ROOT);
        List<Property> result = stream()
                .filter(p -> p.getAddress().toLowerCase(Locale.ROOT).contains(needle))
                .sorted()
                .toList();
        logSearchResult("address contains '" + addressPart.trim() + "'", result.size());
        return result;
    }

    /**
     * Finds properties whose monthly rent falls within [minRent, maxRent] inclusive.
     */
    public List<Property> findByMonthlyRentBetween(double minRent, double maxRent) {
        if (minRent > maxRent) {
            log.error("Invalid rent range [{}, {}] in '{}'", minRent, maxRent, getName());
            throw new IllegalArgumentException("minRent must not exceed maxRent");
        }
        List<Property> result = stream()
                .filter(p -> p.getMonthlyRent() >= minRent && p.getMonthlyRent() <= maxRent)
                .sorted(Comparator.comparingDouble(Property::getMonthlyRent)
                        .thenComparing(Property::getCadastralNumber))
                .toList();
        logSearchResult("monthlyRent in [" + minRent + ", " + maxRent + "]", result.size());
        return result;
    }

    /**
     * Finds properties matching both the given type and maximum monthly rent.
     */
    public List<Property> findByTypeAndMaxRent(PropertyType type, double maxRent) {
        if (type == null) {
            log.error("PropertyType cannot be null in '{}'", getName());
            throw new IllegalArgumentException("PropertyType cannot be null");
        }
        List<Property> result = stream()
                .filter(p -> p.getType() == type && p.getMonthlyRent() <= maxRent)
                .sorted(Comparator.comparingDouble(Property::getMonthlyRent)
                        .thenComparing(Property::getCadastralNumber))
                .toList();
        logSearchResult("type=" + type + " and monthlyRent <= " + maxRent, result.size());
        return result;
    }

    /**
     * Returns sorted distinct addresses of all properties in the repository.
     */
    public List<String> findDistinctAddresses() {
        List<String> result = stream()
                .map(Property::getAddress)
                .distinct()
                .sorted()
                .toList();
        logSearchResult("distinct addresses", result.size());
        return result;
    }

    /**
     * Returns up to {@code limit} most expensive properties sorted by monthly rent descending.
     */
    public List<Property> findTopExpensiveProperties(int limit) {
        if (limit <= 0) {
            log.error("Limit must be positive, got {} in '{}'", limit, getName());
            throw new IllegalArgumentException("Limit must be positive, got: " + limit);
        }
        List<Property> result = stream()
                .sorted(Comparator.comparingDouble(Property::getMonthlyRent).reversed()
                        .thenComparing(Property::getCadastralNumber))
                .limit(limit)
                .toList();
        logSearchResult("top " + limit + " expensive properties", result.size());
        return result;
    }

    /**
     * Finds the first property owned by the landlord with the given tax code.
     */
    public Optional<Property> findFirstByLandlordTaxCode(String taxCode) {
        if (taxCode == null || taxCode.isBlank()) {
            log.error("Landlord taxCode cannot be null or blank in '{}'", getName());
            throw new IllegalArgumentException("Landlord taxCode cannot be null or blank");
        }
        String trimmed = taxCode.trim();
        Optional<Property> result = stream()
                .filter(p -> p.getLandlord().taxCode().equals(trimmed))
                .findFirst();
        if (result.isPresent()) {
            log.info("Search in '{}' by landlord taxCode '{}' found item '{}'",
                    getName(), trimmed, result.get().getCadastralNumber());
        } else {
            log.warn("Search in '{}' by landlord taxCode '{}' returned no matches", getName(), trimmed);
        }
        return result;
    }

    /**
     * Groups properties by their {@link PropertyType}.
     */
    public Map<PropertyType, List<Property>> groupByType() {
        return stream().collect(Collectors.groupingBy(Property::getType));
    }

    /**
     * Computes average monthly rent per {@link PropertyType}.
     */
    public Map<PropertyType, Double> averageRentByType() {
        return stream().collect(Collectors.groupingBy(
                Property::getType,
                Collectors.averagingDouble(Property::getMonthlyRent)
        ));
    }

    /**
     * Calculates total monthly rent across all properties in the repository.
     */
    public double calculateTotalMonthlyRent() {
        return stream()
                .mapToDouble(Property::getMonthlyRent)
                .sum();
    }

    private void logSearchResult(String criterion, int count) {
        if (count == 0) {
            log.warn("Search in '{}' by [{}] returned 0 items", getName(), criterion);
        } else {
            log.info("Search in '{}' by [{}] found {} items", getName(), criterion, count);
        }
    }
}
