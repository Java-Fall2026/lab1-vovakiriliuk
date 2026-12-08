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

public class LeaseContractRepository extends GenericRepository<LeaseContract> {

    private static final Logger log = LoggerFactory.getLogger(LeaseContractRepository.class);

    public LeaseContractRepository() {
        super("lease_contracts", LeaseContract::getContractNumber);
    }

    public List<LeaseContract> findAllSortedByDepositDesc() {
        List<LeaseContract> result = findAllSorted(
                Comparator.comparingDouble(LeaseContract::getDepositAmount).reversed()
                        .thenComparing(LeaseContract::getContractNumber)
        );
        log.info("Sorted '{}' by depositAmount (DESC), returned {} items", getName(), result.size());
        return result;
    }

    public List<LeaseContract> findAllSortedByStartDateAsc() {
        List<LeaseContract> result = findAllSorted(
                Comparator.comparing(LeaseContract::getStartDate)
                        .thenComparing(LeaseContract::getContractNumber)
        );
        log.info("Sorted '{}' by startDate (ASC), returned {} items", getName(), result.size());
        return result;
    }

    public List<LeaseContract> findByTenantNameContaining(String namePart) {
        if (namePart == null || namePart.isBlank()) {
            log.error("Tenant search query cannot be null or blank in '{}'", getName());
            throw new IllegalArgumentException("Tenant search query cannot be null or blank");
        }
        String needle = namePart.trim().toLowerCase(Locale.ROOT);
        List<LeaseContract> result = stream()
                .filter(c -> c.getTenantName().toLowerCase(Locale.ROOT).contains(needle))
                .sorted()
                .toList();
        logSearchResult("tenantName contains '" + namePart.trim() + "'", result.size());
        return result;
    }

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

    public List<String> findDistinctTenantNames() {
        List<String> result = stream()
                .map(LeaseContract::getTenantName)
                .distinct()
                .sorted()
                .toList();
        logSearchResult("distinct tenant names", result.size());
        return result;
    }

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

    public Map<ContractStatus, List<LeaseContract>> groupByStatus() {
        return stream().collect(Collectors.groupingBy(LeaseContract::getStatus));
    }

    public Map<ContractStatus, Long> countByStatus() {
        return stream().collect(Collectors.groupingBy(
                LeaseContract::getStatus,
                Collectors.counting()
        ));
    }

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
