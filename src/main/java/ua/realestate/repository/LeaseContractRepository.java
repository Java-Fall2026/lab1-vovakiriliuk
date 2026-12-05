package ua.realestate.repository;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import ua.realestate.model.ContractStatus;
import ua.realestate.model.LeaseContract;

import java.time.LocalDate;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Collectors;

/**
 * Domain repository for {@link LeaseContract} entities with Stream API sorting, searching, and aggregation.
 */
public class LeaseContractRepository extends GenericRepository<LeaseContract> {

    private static final Logger log = LoggerFactory.getLogger(LeaseContractRepository.class);

    public LeaseContractRepository() {
        super("lease_contracts", LeaseContract::getContractNumber);
    }

    /**
     * Returns all lease contracts sorted by deposit amount descending, then by contract number.
     */
    public List<LeaseContract> findAllSortedByDepositDesc() {
        List<LeaseContract> result = findAllSorted(
                Comparator.comparingDouble(LeaseContract::getDepositAmount).reversed()
                        .thenComparing(LeaseContract::getContractNumber)
        );
        log.info("Sorted '{}' by depositAmount (DESC), returned {} items", getName(), result.size());
        return result;
    }

    /**
     * Returns all lease contracts sorted by status ascending, then by start date descending.
     */
    public List<LeaseContract> findAllSortedByStatusAndStartDateDesc() {
        List<LeaseContract> result = findAllSorted(
                Comparator.comparing(LeaseContract::getStatus)
                        .thenComparing(Comparator.comparing(LeaseContract::getStartDate).reversed())
                        .thenComparing(LeaseContract::getContractNumber)
        );
        log.info("Sorted '{}' by status (ASC) and startDate (DESC), returned {} items", getName(), result.size());
        return result;
    }

    /**
     * Finds lease contracts whose tenant name contains the given substring (case-insensitive).
     */
    public List<LeaseContract> findByTenantNameContaining(String tenantPart) {
        if (tenantPart == null || tenantPart.isBlank()) {
            log.error("Tenant search query cannot be null or blank in '{}'", getName());
            throw new IllegalArgumentException("Tenant search query cannot be null or blank");
        }
        String needle = tenantPart.trim().toLowerCase(Locale.ROOT);
        List<LeaseContract> result = stream()
                .filter(c -> c.getTenantName().toLowerCase(Locale.ROOT).contains(needle))
                .sorted()
                .toList();
        logSearchResult("tenantName contains '" + tenantPart.trim() + "'", result.size());
        return result;
    }

    /**
     * Finds lease contracts whose start date falls within [from, to] inclusive.
     */
    public List<LeaseContract> findByStartDateBetween(LocalDate from, LocalDate to) {
        if (from == null || to == null || from.isAfter(to)) {
            log.error("Invalid date range [{}, {}] in '{}'", from, to, getName());
            throw new IllegalArgumentException("Date range must be non-null and 'from' must not be after 'to'");
        }
        List<LeaseContract> result = stream()
                .filter(c -> !c.getStartDate().isBefore(from) && !c.getStartDate().isAfter(to))
                .sorted(Comparator.comparing(LeaseContract::getStartDate)
                        .thenComparing(LeaseContract::getContractNumber))
                .toList();
        logSearchResult("startDate in [" + from + ", " + to + "]", result.size());
        return result;
    }

    /**
     * Finds lease contracts matching both the given status and minimum deposit amount.
     */
    public List<LeaseContract> findByStatusAndMinDeposit(ContractStatus status, double minDeposit) {
        if (status == null) {
            log.error("ContractStatus cannot be null in '{}'", getName());
            throw new IllegalArgumentException("ContractStatus cannot be null");
        }
        List<LeaseContract> result = stream()
                .filter(c -> c.getStatus() == status && c.getDepositAmount() >= minDeposit)
                .sorted(Comparator.comparingDouble(LeaseContract::getDepositAmount).reversed()
                        .thenComparing(LeaseContract::getContractNumber))
                .toList();
        logSearchResult("status=" + status + " and depositAmount >= " + minDeposit, result.size());
        return result;
    }

    /**
     * Returns sorted distinct tenant names across all contracts in the repository.
     */
    public List<String> findDistinctTenantNames() {
        List<String> result = stream()
                .map(LeaseContract::getTenantName)
                .distinct()
                .sorted()
                .toList();
        logSearchResult("distinct tenant names", result.size());
        return result;
    }

    /**
     * Returns up to {@code limit} contracts with the highest deposit amount.
     */
    public List<LeaseContract> findTopHighestDepositContracts(int limit) {
        if (limit <= 0) {
            log.error("Limit must be positive, got {} in '{}'", limit, getName());
            throw new IllegalArgumentException("Limit must be positive, got: " + limit);
        }
        List<LeaseContract> result = stream()
                .sorted(Comparator.comparingDouble(LeaseContract::getDepositAmount).reversed()
                        .thenComparing(LeaseContract::getContractNumber))
                .limit(limit)
                .toList();
        logSearchResult("top " + limit + " highest deposit contracts", result.size());
        return result;
    }

    /**
     * Finds the first active lease contract for a property with the given cadastral number.
     */
    public Optional<LeaseContract> findFirstActiveByPropertyCadastral(String cadastralNumber) {
        if (cadastralNumber == null || cadastralNumber.isBlank()) {
            log.error("Cadastral number cannot be null or blank in '{}'", getName());
            throw new IllegalArgumentException("Cadastral number cannot be null or blank");
        }
        String trimmed = cadastralNumber.trim();
        Optional<LeaseContract> result = stream()
                .filter(c -> c.getStatus() == ContractStatus.ACTIVE
                        && c.getProperty().getCadastralNumber().equals(trimmed))
                .findFirst();
        if (result.isPresent()) {
            log.info("Search in '{}' for active contract of '{}' found '{}'",
                    getName(), trimmed, result.get().getContractNumber());
        } else {
            log.warn("Search in '{}' for active contract of '{}' returned no matches", getName(), trimmed);
        }
        return result;
    }

    /**
     * Groups lease contracts by their {@link ContractStatus}.
     */
    public Map<ContractStatus, List<LeaseContract>> groupByStatus() {
        return stream().collect(Collectors.groupingBy(LeaseContract::getStatus));
    }

    /**
     * Counts lease contracts per {@link ContractStatus}.
     */
    public Map<ContractStatus, Long> countByStatus() {
        return stream().collect(Collectors.groupingBy(
                LeaseContract::getStatus,
                Collectors.counting()
        ));
    }

    /**
     * Calculates total deposit amount across all contracts using stream reduction.
     */
    public double calculateTotalDeposits() {
        return stream()
                .map(LeaseContract::getDepositAmount)
                .reduce(0.0, Double::sum);
    }

    private void logSearchResult(String criterion, int count) {
        if (count == 0) {
            log.warn("Search in '{}' by [{}] returned 0 items", getName(), criterion);
        } else {
            log.info("Search in '{}' by [{}] found {} items", getName(), criterion, count);
        }
    }
}
