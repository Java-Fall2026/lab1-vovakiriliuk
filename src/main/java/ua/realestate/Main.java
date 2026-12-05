package ua.realestate;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import ua.realestate.loader.LandlordLoader;
import ua.realestate.model.ContractStatus;
import ua.realestate.model.Landlord;
import ua.realestate.model.LeaseContract;
import ua.realestate.model.Property;
import ua.realestate.model.PropertyType;
import ua.realestate.repository.GenericRepository;
import ua.realestate.repository.LeaseContractRepository;
import ua.realestate.repository.PropertyRepository;
import ua.realestate.repository.SortOrder;

import java.nio.file.Path;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.stream.Stream;

public class Main {

    private static final Logger log = LoggerFactory.getLogger(Main.class);

    public static void main(String[] args) {
        System.out.println("=== 1. Наповнення доменних репозиторіїв ===");
        GenericRepository<Landlord> landlordRepo = new GenericRepository<>("landlords", Landlord::taxCode);
        List<Landlord> loaded = new LandlordLoader().loadLandlords(Path.of("data", "landlords.csv"));
        loaded.forEach(landlordRepo::addIfAbsent);

        List<Landlord> landlords = landlordRepo.findAll();
        Landlord l1 = landlords.get(0);
        Landlord l2 = landlords.size() > 1 ? landlords.get(1) : l1;

        PropertyRepository propertyRepo = new PropertyRepository();
        Property p1 = new Property("8000:01:001:0003", "вул. Хрещатик, 22, Київ", l1, PropertyType.COMMERCIAL, 45000.75);
        Property p2 = new Property("8000:01:001:0001", "вул. Хрещатик, 10, Київ", l1, PropertyType.APARTMENT, 18500.50);
        Property p3 = new Property("8000:01:001:0004", "вул. Саксаганського, 45, Київ", l2, PropertyType.APARTMENT, 18500.25);
        Property p4 = new Property("8000:01:001:0002", "пр-т Перемоги, 15, Київ", l2, PropertyType.HOUSE, 32000.00);
        Property p5 = new Property("8000:01:001:0005", "вул. Велика Васильківська, 5, Київ", l1, PropertyType.COMMERCIAL, 52000.00);
        propertyRepo.addAll(List.of(p1, p2, p3, p4, p5));

        LeaseContractRepository contractRepo = new LeaseContractRepository();
        LeaseContract c1 = LeaseContract.of("CNT-2026-003", p1, "ТОВ Альфа",
                LocalDate.of(2026, 1, 10), LocalDate.of(2026, 12, 10), 46000.0, ContractStatus.ACTIVE);
        LeaseContract c2 = LeaseContract.of("CNT-2026-001", p2, "ФОП Коваленко",
                LocalDate.of(2026, 3, 1), LocalDate.of(2027, 3, 1), 20000.0, ContractStatus.ACTIVE);
        LeaseContract c3 = LeaseContract.of("CNT-2025-002", p3, "ТОВ Альфа",
                LocalDate.of(2025, 4, 1), LocalDate.of(2026, 4, 1), 19000.0, ContractStatus.EXPIRED);
        LeaseContract c4 = LeaseContract.of("CNT-2026-004", p4, "ТОВ Бета Груп",
                LocalDate.of(2026, 2, 15), LocalDate.of(2026, 8, 15), 35000.0, ContractStatus.TERMINATED);
        contractRepo.addAll(List.of(c1, c2, c3, c4));

        System.out.println("Додано об'єктів нерухомості: " + propertyRepo.size());
        System.out.println("Додано договорів оренди: " + contractRepo.size());

        System.out.println("\n=== 2. Сортування за природним порядком (Comparable) ===");
        List<Property> naturalProps = new ArrayList<>(propertyRepo.findAll());
        Collections.sort(naturalProps);
        naturalProps.forEach(p -> System.out.println("  " + p.getCadastralNumber() + " -> " + p.getAddress()));

        System.out.println("\n=== 3. Доменне сортування (зокрема багаторівневе) ===");
        System.out.println("Нерухомість за орендною платою (ASC, дробові значення):");
        propertyRepo.findAllSortedByMonthlyRentAsc()
                .forEach(p -> System.out.println("  " + p.getCadastralNumber() + " | " + p.getMonthlyRent() + " грн"));

        System.out.println("Нерухомість за типом (ASC), потім за орендою (DESC):");
        propertyRepo.findAllSortedByTypeAndRentDesc()
                .forEach(p -> System.out.println("  " + p.getType() + " | " + p.getMonthlyRent() + " грн | " + p.getCadastralNumber()));

        System.out.println("Договори за статусом (ASC) та датою початку (DESC):");
        contractRepo.findAllSortedByStatusAndStartDateDesc()
                .forEach(c -> System.out.println("  " + c.getStatus() + " | " + c.getStartDate() + " | " + c.getContractNumber()));

        System.out.println("\n=== 4. Сортування за ідентифікатором (ASC та DESC) ===");
        System.out.println("ASC:");
        propertyRepo.findAllSortedByIdentity(SortOrder.ASC)
                .forEach(p -> System.out.println("  " + p.getCadastralNumber()));
        System.out.println("DESC:");
        propertyRepo.findAllSortedByIdentity(SortOrder.DESC)
                .forEach(p -> System.out.println("  " + p.getCadastralNumber()));

        System.out.println("\n=== 5. TreeSet із власним компаратором (не узгодженим із equals) ===");
        Property rentDup1 = new Property("8000:99:001:0001", "вул. Тестова, 1", l1, PropertyType.GARAGE, 15000.0);
        Property rentDup2 = new Property("8000:99:001:0002", "вул. Тестова, 2", l2, PropertyType.APARTMENT, 15000.0);
        Set<Property> byRentSet = new TreeSet<>(Comparator.comparingDouble(Property::getMonthlyRent));
        byRentSet.add(rentDup1);
        byRentSet.add(rentDup2);
        System.out.println("Покладено 2 різні об'єкти з однаковою ціною 15000.0 (equals=" + rentDup1.equals(rentDup2) + ").");
        System.out.println("Фактичний розмір TreeSet: " + byRentSet.size());

        System.out.println("\n=== 6. Пошук через Stream API ===");
        System.out.println("Пошук нерухомості за текстом адреси 'Хрещатик':");
        propertyRepo.findByAddressContaining("Хрещатик")
                .forEach(p -> System.out.println("  " + p.getCadastralNumber() + " — " + p.getAddress()));

        System.out.println("Пошук нерухомості в діапазоні оренди [18500.0, 35000.0]:");
        propertyRepo.findByMonthlyRentBetween(18500.0, 35000.0)
                .forEach(p -> System.out.println("  " + p.getCadastralNumber() + " — " + p.getMonthlyRent() + " грн"));

        System.out.println("Пошук за двома умовами (COMMERCIAL та оренда <= 46000):");
        propertyRepo.findByTypeAndMaxRent(PropertyType.COMMERCIAL, 46000.0)
                .forEach(p -> System.out.println("  " + p.getCadastralNumber() + " — " + p.getMonthlyRent() + " грн"));

        System.out.println("Топ-2 найдорожчі об'єкти (limit): " + propertyRepo.findTopExpensiveProperties(2).size());
        System.out.println("Унікальні орендарі (map + distinct): " + contractRepo.findDistinctTenantNames());

        System.out.println("\n=== 7. Пошук одного об'єкта (Optional без isPresent + get) ===");
        propertyRepo.findFirstByLandlordTaxCode(l1.taxCode())
                .map(Property::getAddress)
                .ifPresent(addr -> System.out.println("Знайдено перший об'єкт орендодавця " + l1.taxCode() + ": " + addr));

        String missingSearchMsg = contractRepo.findFirstActiveByPropertyCadastral("9999:99:999:9999")
                .map(LeaseContract::getContractNumber)
                .orElse("активний договір відсутній");
        System.out.println("Результат пошуку неіснуючого договору: " + missingSearchMsg);

        System.out.println("\n=== 8. Групування та агрегація ===");
        Map<PropertyType, List<Property>> groupedByType = propertyRepo.groupByType();
        groupedByType.forEach((type, items) ->
                System.out.println("  Тип " + type + ": " + items.size() + " об'єкт(ів)"));

        Map<ContractStatus, Long> statusCounts = contractRepo.countByStatus();
        System.out.println("Кількість договорів за статусами: " + statusCounts);

        Map<PropertyType, Double> avgRent = propertyRepo.averageRentByType();
        System.out.println("Середня оренда за типом: " + avgRent);

        System.out.println("Загальна сума місячної оренди: " + propertyRepo.calculateTotalMonthlyRent() + " грн");
        System.out.println("Загальна сума депозитів (reduce): " + contractRepo.calculateTotalDeposits() + " грн");

        System.out.println("\n=== 9. Демонстрація одноразовості Stream ===");
        Stream<Property> reusableAttempt = propertyRepo.stream();
        long firstCount = reusableAttempt.count();
        System.out.println("Перше використання стріму (count): " + firstCount);
        try {
            reusableAttempt.forEach(p -> System.out.println(p.getCadastralNumber()));
        } catch (IllegalStateException e) {
            log.error("Attempted to reuse an already consumed stream", e);
            System.out.println("Перехоплено очікуване виключення при повторному використанні стріму: " + e.getMessage());
        }

        System.out.println("\n=== Демонстрацію ЛР5 завершено ===");
    }
}
