package ua.realestate.repository;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import ua.realestate.model.ContractStatus;
import ua.realestate.model.Landlord;
import ua.realestate.model.LeaseContract;
import ua.realestate.model.Property;
import ua.realestate.model.PropertyType;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.TreeSet;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class DomainRepositoriesTest {

    private Landlord landlordA;
    private Landlord landlordB;

    private Property prop1;
    private Property prop2;
    private Property prop3;
    private Property prop4;

    private LeaseContract contract1;
    private LeaseContract contract2;
    private LeaseContract contract3;

    private PropertyRepository propertyRepo;
    private LeaseContractRepository contractRepo;

    @BeforeEach
    void setUp() {
        landlordA = new Landlord("1111111111", "Olena Koval", "+380501112233");
        landlordB = new Landlord("2222222222", "Taras Melnyk", "+380504445566");

        prop1 = new Property("8000:01:001:0003", "Khreshchatyk 10", landlordA, PropertyType.APARTMENT, 15000.75);
        prop2 = new Property("8000:01:001:0001", "Khreshchatyk 10", landlordA, PropertyType.APARTMENT, 15000.25);
        prop3 = new Property("8000:01:001:0004", "Saksahanskoho 45", landlordB, PropertyType.COMMERCIAL, 42000.00);
        prop4 = new Property("8000:01:001:0002", "Velyka Vasylkivska 12", landlordB, PropertyType.COMMERCIAL, 30000.00);

        contract1 = LeaseContract.of("CNT-003", prop1, "Alpha LLC",
                LocalDate.of(2026, 1, 10), LocalDate.of(2026, 12, 10), 20000.0, ContractStatus.ACTIVE);
        contract2 = LeaseContract.of("CNT-001", prop3, "Beta Corp",
                LocalDate.of(2026, 3, 1), LocalDate.of(2027, 3, 1), 50000.0, ContractStatus.ACTIVE);
        contract3 = LeaseContract.of("CNT-002", prop4, "Alpha LLC",
                LocalDate.of(2025, 5, 1), LocalDate.of(2026, 5, 1), 35000.0, ContractStatus.EXPIRED);

        propertyRepo = new PropertyRepository();
        propertyRepo.addAll(List.of(prop1, prop2, prop3, prop4));

        contractRepo = new LeaseContractRepository();
        contractRepo.addAll(List.of(contract1, contract2, contract3));
    }

    @Test
    @DisplayName("Collections.sort should order Property and LeaseContract by natural Comparable order")
    void shouldSortByNaturalOrderUsingCollectionsSort() {
        List<Property> properties = new ArrayList<>(List.of(prop1, prop2, prop3, prop4));
        Collections.sort(properties);

        assertEquals(List.of(prop2, prop4, prop1, prop3), properties);
        assertEquals(0, prop1.compareTo(new Property(
                prop1.getCadastralNumber(), "Other", landlordB, PropertyType.GARAGE, 100.0)));

        List<LeaseContract> contracts = new ArrayList<>(List.of(contract1, contract2, contract3));
        Collections.sort(contracts);

        assertEquals(List.of(contract2, contract3, contract1), contracts);
    }

    @Test
    @DisplayName("Multi-level comparator should order items with same primary key by secondary key")
    void shouldSortByMultiLevelComparator() {
        List<Property> sortedProps = propertyRepo.findAllSortedByTypeAndRentDesc();
        // APARTMENT comes before COMMERCIAL; within each type, higher rent comes first
        assertEquals(List.of(prop1, prop2, prop3, prop4), sortedProps);

        List<LeaseContract> sortedContracts = contractRepo.findAllSortedByStatusAndStartDateDesc();
        // ACTIVE comes before EXPIRED; within ACTIVE, 2026-03-01 (contract2) comes before 2026-01-10 (contract1)
        assertEquals(List.of(contract2, contract1, contract3), sortedContracts);
    }

    @Test
    @DisplayName("findAllSortedByIdentity ASC and DESC should produce mutually reversed lists")
    void shouldReturnMutuallyReversedListsForAscAndDescIdentitySort() {
        List<Property> asc = propertyRepo.findAllSortedByIdentity(SortOrder.ASC);
        List<Property> desc = propertyRepo.findAllSortedByIdentity(SortOrder.DESC);

        assertEquals(List.of(prop2, prop4, prop1, prop3), asc);
        assertEquals(asc.reversed(), desc);
    }

    @Test
    @DisplayName("Properties with fractional rent difference less than 1.0 should sort accurately")
    void shouldSortFractionalRentDifferencesAccurately() {
        List<Property> sorted = propertyRepo.findAllSortedByMonthlyRentAsc();

        // prop2 (15000.25) must come before prop1 (15000.75)
        assertEquals(prop2, sorted.get(0));
        assertEquals(prop1, sorted.get(1));
    }

    @Test
    @DisplayName("TreeSet with comparator inconsistent with equals should treat equal-key items as duplicates")
    void shouldTreatDistinctObjectsWithEqualComparatorKeyAsDuplicatesInTreeSet() {
        Property sameRentA = new Property("8000:99:001:0001", "Addr A", landlordA, PropertyType.GARAGE, 15000.0);
        Property sameRentB = new Property("8000:99:001:0002", "Addr B", landlordB, PropertyType.HOUSE, 15000.0);

        assertNotEquals(sameRentA, sameRentB);

        Set<Property> treeSet = new TreeSet<>(Comparator.comparingDouble(Property::getMonthlyRent));
        treeSet.add(sameRentA);
        treeSet.add(sameRentB);

        assertEquals(1, treeSet.size());
    }

    @Test
    @DisplayName("Domain search methods should filter accurately by text, range, and combined criteria")
    void shouldFilterAccuratelyInDomainSearchMethods() {
        // Text search
        List<Property> byAddress = propertyRepo.findByAddressContaining("khreshchatyk");
        assertEquals(List.of(prop2, prop1), byAddress);

        // Numeric range search: excludes values outside [15000.50, 35000.00]
        List<Property> byRentRange = propertyRepo.findByMonthlyRentBetween(15000.50, 35000.00);
        assertEquals(List.of(prop1, prop4), byRentRange);

        // Two-condition search: COMMERCIAL and rent <= 35000 (excludes prop3 at 42000 and APARTMENTs)
        List<Property> byTypeAndMaxRent = propertyRepo.findByTypeAndMaxRent(PropertyType.COMMERCIAL, 35000.0);
        assertEquals(List.of(prop4), byTypeAndMaxRent);

        // Date range search on LeaseContract
        List<LeaseContract> byDateRange = contractRepo.findByStartDateBetween(
                LocalDate.of(2026, 1, 1), LocalDate.of(2026, 2, 1));
        assertEquals(List.of(contract1), byDateRange);

        // Two-condition search on LeaseContract
        List<LeaseContract> activeHighDeposit = contractRepo.findByStatusAndMinDeposit(ContractStatus.ACTIVE, 40000.0);
        assertEquals(List.of(contract2), activeHighDeposit);

        // Distinct and limit
        assertEquals(3, propertyRepo.findDistinctAddresses().size());
        assertEquals(List.of(prop3, prop4), propertyRepo.findTopExpensiveProperties(2));
    }

    @Test
    @DisplayName("Single-object search should return Optional.empty() when no match exists")
    void shouldReturnEmptyOptionalWhenSingleObjectSearchFindsNothing() {
        Optional<Property> missingProp = propertyRepo.findFirstByLandlordTaxCode("9999999999");
        assertTrue(missingProp.isEmpty());

        Optional<LeaseContract> missingContract = contractRepo.findFirstActiveByPropertyCadastral(prop4.getCadastralNumber());
        assertTrue(missingContract.isEmpty()); // prop4 only has an EXPIRED contract
    }

    @Test
    @DisplayName("groupingBy should produce expected group count and group sizes")
    void shouldGroupAndCountCorrectly() {
        Map<PropertyType, List<Property>> byType = propertyRepo.groupByType();
        assertEquals(2, byType.size());
        assertEquals(2, byType.get(PropertyType.APARTMENT).size());
        assertEquals(2, byType.get(PropertyType.COMMERCIAL).size());

        Map<ContractStatus, Long> counts = contractRepo.countByStatus();
        assertEquals(2L, counts.get(ContractStatus.ACTIVE));
        assertEquals(1L, counts.get(ContractStatus.EXPIRED));
    }

    @Test
    @DisplayName("Aggregation on empty repository should not throw and should return 0.0")
    void shouldReturnZeroWhenAggregatingEmptyRepository() {
        PropertyRepository emptyProps = new PropertyRepository();
        LeaseContractRepository emptyContracts = new LeaseContractRepository();

        assertEquals(0.0, emptyProps.calculateTotalMonthlyRent());
        assertEquals(0.0, emptyContracts.calculateTotalDeposits());
        assertTrue(emptyProps.groupByType().isEmpty());
    }

    @Test
    @DisplayName("Reusing a consumed stream from repository.stream() should throw IllegalStateException")
    void shouldThrowIllegalStateExceptionWhenReusingConsumedStream() {
        Stream<Property> stream = propertyRepo.stream();
        long count = stream.count();
        assertEquals(4, count);

        assertThrows(IllegalStateException.class, () -> stream.toList());
    }
}
