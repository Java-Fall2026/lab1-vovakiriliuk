package ua.realestate;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import ua.realestate.config.AppConfig;
import ua.realestate.loader.DataLoader;
import ua.realestate.loader.LoadResult;
import ua.realestate.loader.RejectedRecord;
import ua.realestate.model.Landlord;
import ua.realestate.model.LeaseContract;
import ua.realestate.model.Property;
import ua.realestate.model.PropertyType;
import ua.realestate.repository.LeaseContractRepository;
import ua.realestate.repository.PropertyRepository;
import ua.realestate.storage.FileStorage;

import java.io.IOException;
import java.nio.file.Path;

public class Main {

    private static final Logger log = LoggerFactory.getLogger(Main.class);

    public static void main(String[] args) {
        AppConfig config;
        try {
            config = AppConfig.fromResource("app.properties");
        } catch (IOException e) {
            log.error("Cannot load configuration: {}", e.getMessage(), e);
            return;
        }

        Path propertiesPath = config.getRequiredPath("data.properties.path");
        Path contractsPath = config.getRequiredPath("data.contracts.path");
        Path brokenPath = config.getRequiredPath("data.broken.path");
        Path exportPath = config.getRequiredPath("data.properties.export.path");

        FileStorage<Property> propertyStorage = new FileStorage<>(Property.class);
        FileStorage<LeaseContract> contractStorage = new FileStorage<>(LeaseContract.class);
        DataLoader dataLoader = new DataLoader();

        PropertyRepository propertyRepository = new PropertyRepository();
        LeaseContractRepository contractRepository = new LeaseContractRepository();

        log.info("=== 1. Завантаження об'єктів нерухомості з JSON ===");
        LoadResult propertiesResult = dataLoader.load(propertiesPath, propertyStorage, propertyRepository);
        printLoadResult("Properties (JSON)", propertiesResult);

        log.info("=== 2. Завантаження договорів оренди з YAML ===");
        LoadResult contractsResult = dataLoader.load(contractsPath, contractStorage, contractRepository);
        printLoadResult("LeaseContracts (YAML)", contractsResult);

        log.info("=== 3. Спроба завантаження пошкодженого файлу ===");
        LoadResult brokenResult = dataLoader.load(brokenPath, propertyStorage, propertyRepository);
        printLoadResult("Broken JSON", brokenResult);

        log.info("=== 4. Зміна вмісту репозиторію та збереження у новий файл ===");
        propertyRepository.removeByIdentity("8000000000:01:001:0005");
        propertyRepository.add(new Property(
                "8000000000:01:001:0099",
                "вул. Інститутська, 18, Київ",
                new Landlord("9988776655", "Ганна Ковальчук", "+380509988776"),
                PropertyType.APARTMENT,
                31000.0
        ));

        try {
            propertyStorage.save(exportPath, propertyRepository.findAll());
            log.info("Saved {} properties to '{}'", propertyRepository.size(), exportPath);
        } catch (IOException e) {
            log.error("Failed to save properties to '{}': {}", exportPath, e.getMessage(), e);
            return;
        }

        log.info("=== 5. Повторне завантаження збереженого файлу ===");
        PropertyRepository reloadedRepository = new PropertyRepository();
        LoadResult reloadResult = dataLoader.load(exportPath, propertyStorage, reloadedRepository);
        printLoadResult("Reloaded Properties (JSON)", reloadResult);
        log.info("Reloaded repository size: {}", reloadedRepository.size());
    }

    private static void printLoadResult(String label, LoadResult result) {
        log.info("[{}] Прочитано: {}, Додано: {}, Відкинуто: {}",
                label, result.readCount(), result.addedCount(), result.rejected().size());
        for (RejectedRecord r : result.rejected()) {
            log.warn("[{}] Відкинуто запис #{}: поле='{}', причина='{}'",
                    label, r.recordNumber(), r.field(), r.message());
        }
    }
}
