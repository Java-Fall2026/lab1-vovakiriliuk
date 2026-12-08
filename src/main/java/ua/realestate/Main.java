package ua.realestate;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import ua.realestate.config.AppConfig;
import ua.realestate.loader.DataLoader;
import ua.realestate.loader.LoadResult;
import ua.realestate.model.LeaseContract;
import ua.realestate.model.Property;
import ua.realestate.repository.LeaseContractRepository;
import ua.realestate.repository.PropertyRepository;
import ua.realestate.storage.FileStorage;
import ua.realestate.web.ApiServer;

import java.io.IOException;
import java.nio.file.Path;

public class Main {

    private static final Logger log = LoggerFactory.getLogger(Main.class);

    public static void main(String[] args) throws Exception {
        AppConfig config = AppConfig.fromResource("app.properties");

        int port = config.getRequiredInt("server.port");
        Path propertiesPath = config.getRequiredPath("data.properties.path");
        Path contractsPath = config.getRequiredPath("data.contracts.path");
        Path propertiesExportPath = config.getRequiredPath("data.properties.export.path");
        Path contractsExportPath = config.getRequiredPath("data.contracts.export.path");

        FileStorage<Property> propertyStorage = new FileStorage<>(Property.class);
        FileStorage<LeaseContract> contractStorage = new FileStorage<>(LeaseContract.class);
        DataLoader dataLoader = new DataLoader();

        PropertyRepository propertyRepository = new PropertyRepository();
        LeaseContractRepository contractRepository = new LeaseContractRepository();

        LoadResult propertiesResult = dataLoader.load(propertiesPath, propertyStorage, propertyRepository);
        log.info("Properties loaded: read={}, added={}, rejected={}",
                propertiesResult.readCount(), propertiesResult.addedCount(), propertiesResult.rejected().size());

        LoadResult contractsResult = dataLoader.load(contractsPath, contractStorage, contractRepository);
        log.info("Contracts loaded: read={}, added={}, rejected={}",
                contractsResult.readCount(), contractsResult.addedCount(), contractsResult.rejected().size());

        ApiServer apiServer = new ApiServer(port, propertyRepository, contractRepository);

        Runtime.getRuntime().addShutdownHook(new Thread(() -> {
            log.info("Shutting down server and saving repositories...");
            try {
                apiServer.stop();
            } catch (Exception e) {
                log.error("Error stopping server: {}", e.getMessage(), e);
            }
            saveRepository(propertyStorage, propertiesExportPath, propertyRepository.findAll());
            saveRepository(contractStorage, contractsExportPath, contractRepository.findAll());
        }));

        apiServer.start();
        log.info("API server started at http://localhost:{}", apiServer.port());
    }

    private static <T> void saveRepository(FileStorage<T> storage, Path path, java.util.List<T> items) {
        try {
            storage.save(path, items);
            log.info("Saved {} items to '{}'", items.size(), path);
        } catch (IOException e) {
            log.error("Failed to save items to '{}': {}", path, e.getMessage(), e);
        }
    }
}
