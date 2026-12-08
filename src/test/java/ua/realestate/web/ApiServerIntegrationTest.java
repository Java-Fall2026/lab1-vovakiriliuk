package ua.realestate.web;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import ua.realestate.model.ContractStatus;
import ua.realestate.model.Landlord;
import ua.realestate.model.LeaseContract;
import ua.realestate.model.Property;
import ua.realestate.model.PropertyType;
import ua.realestate.repository.LeaseContractRepository;
import ua.realestate.repository.PropertyRepository;
import ua.realestate.storage.JacksonConfig;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ApiServerIntegrationTest {

    private ApiServer server;
    private PropertyRepository propertyRepository;
    private LeaseContractRepository contractRepository;
    private HttpClient httpClient;
    private ObjectMapper objectMapper;
    private String baseUrl;

    @BeforeEach
    void setUp() throws Exception {
        propertyRepository = new PropertyRepository();
        contractRepository = new LeaseContractRepository();
        seedData();

        server = new ApiServer(0, propertyRepository, contractRepository);
        server.start();
        baseUrl = "http://localhost:" + server.port();
        httpClient = HttpClient.newHttpClient();
        objectMapper = JacksonConfig.createJsonMapper();
    }

    @AfterEach
    void tearDown() throws Exception {
        if (server != null) {
            server.stop();
        }
    }

    private void seedData() {
        Landlord l1 = new Landlord("1234567890", "Іван Петренко", "+380501112233");
        Landlord l2 = new Landlord("2345678901", "Олена Коваленко", "+380672223344");
        Property p1 = new Property("8000000000:01:001:0001", "вул. Хрещатик, 10, Київ", l1, PropertyType.APARTMENT, 18000.0);
        Property p2 = new Property("8000000000:01:001:0002", "пр. Перемоги, 45, Київ", l2, PropertyType.COMMERCIAL, 45000.0);
        Property p3 = new Property("8000000000:01:001:0003", "вул. Липська, 5, Київ", l1, PropertyType.APARTMENT, 25000.0);

        propertyRepository.add(p1);
        propertyRepository.add(p2);
        propertyRepository.add(p3);

        contractRepository.add(LeaseContract.of(
                "CNT-001", p1, "ТОВ Альфа",
                LocalDate.of(2025, 1, 10), LocalDate.of(2026, 11, 2),
                18000.0, ContractStatus.ACTIVE
        ));
        contractRepository.add(LeaseContract.of(
                "CNT-002", p2, "ПП Бета",
                LocalDate.of(2025, 2, 1), LocalDate.of(2026, 2, 1),
                45000.0, ContractStatus.EXPIRED
        ));
    }

    private HttpResponse<String> send(String method, String path, String body, String contentType)
            throws IOException, InterruptedException {
        HttpRequest.Builder builder = HttpRequest.newBuilder()
                .uri(URI.create(baseUrl + path));
        if (contentType != null) {
            builder.header("Content-Type", contentType);
        }
        if (body != null) {
            builder.method(method, HttpRequest.BodyPublishers.ofString(body, StandardCharsets.UTF_8));
        } else {
            builder.method(method, HttpRequest.BodyPublishers.noBody());
        }
        return httpClient.send(builder.build(), HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
    }

    private String validPropertyJson(String cadastralNumber, String address, double rent) {
        return """
                {
                  "cadastralNumber": "%s",
                  "address": "%s",
                  "landlord": {
                    "taxCode": "9988776655",
                    "fullName": "Ганна Ковальчук",
                    "phone": "+380509988776"
                  },
                  "type": "APARTMENT",
                  "monthlyRent": %s
                }
                """.formatted(cadastralNumber, address, rent);
    }

    @Test
    @DisplayName("GET /api/properties returns 200 and JSON list with UTF-8 Content-Type")
    void shouldGetAllProperties() throws Exception {
        HttpResponse<String> response = send("GET", "/api/properties", null, null);

        assertEquals(200, response.statusCode());
        assertTrue(response.headers().firstValue("Content-Type").orElse("").contains("application/json"));
        JsonNode array = objectMapper.readTree(response.body());
        assertEquals(3, array.size());
    }

    @Test
    @DisplayName("GET /api/properties/{id} returns 200 for existing and 404 ApiError for missing")
    void shouldGetPropertyByIdAndReturn404WhenMissing() throws Exception {
        HttpResponse<String> ok = send("GET", "/api/properties/8000000000:01:001:0001", null, null);
        assertEquals(200, ok.statusCode());
        assertEquals("8000000000:01:001:0001", objectMapper.readTree(ok.body()).get("cadastralNumber").asText());

        HttpResponse<String> missing = send("GET", "/api/properties/9999999999:99:999:9999", null, null);
        assertEquals(404, missing.statusCode());
        JsonNode error = objectMapper.readTree(missing.body());
        assertEquals(404, error.get("status").asInt());
        assertEquals("/api/properties/9999999999:99:999:9999", error.get("path").asText());
        assertTrue(error.has("violations"));
        assertFalse(error.has("timestamp"));
        assertFalse(error.has("details"));
    }

    @Test
    @DisplayName("GET /api/unknown returns 404 in ApiError JSON format via fallback servlet")
    void shouldReturnApiError404ForUnknownRoute() throws Exception {
        HttpResponse<String> response = send("GET", "/api/unknown", null, null);

        assertEquals(404, response.statusCode());
        assertTrue(response.headers().firstValue("Content-Type").orElse("").contains("application/json"));
        JsonNode error = objectMapper.readTree(response.body());
        assertEquals(404, error.get("status").asInt());
        assertEquals("/api/unknown", error.get("path").asText());
        assertTrue(error.get("violations").isArray());
    }

    @Test
    @DisplayName("POST /api/properties returns 201 and Location header")
    void shouldCreatePropertyWithLocationHeader() throws Exception {
        String json = validPropertyJson("8000000000:01:001:0099", "вул. Інститутська, 18, Київ", 31000.0);

        HttpResponse<String> created = send("POST", "/api/properties", json, "application/json; charset=UTF-8");

        assertEquals(201, created.statusCode());
        String location = created.headers().firstValue("Location").orElse(null);
        assertNotNull(location);
        assertTrue(location.endsWith("/api/properties/8000000000%3A01%3A001%3A0099"));

        HttpResponse<String> fetched = send("GET", "/api/properties/8000000000:01:001:0099", null, null);
        assertEquals(200, fetched.statusCode());
        assertEquals(31000.0, objectMapper.readTree(fetched.body()).get("monthlyRent").asDouble());
    }

    @Test
    @DisplayName("PUT /api/properties/{id} updates entity and returns 400 on identity mismatch or 404 when missing")
    void shouldUpdatePropertyAndHandleMismatchOrMissing() throws Exception {
        String updated = validPropertyJson("8000000000:01:001:0001", "вул. Хрещатик, 10А, Київ", 21000.0);
        HttpResponse<String> ok = send("PUT", "/api/properties/8000000000:01:001:0001", updated, "application/json");
        assertEquals(200, ok.statusCode());
        assertEquals(21000.0, objectMapper.readTree(ok.body()).get("monthlyRent").asDouble());

        HttpResponse<String> mismatch = send("PUT", "/api/properties/8000000000:01:001:0002", updated, "application/json");
        assertEquals(400, mismatch.statusCode());

        String missingBody = validPropertyJson("8000000000:01:001:0777", "вул. Нова, 1, Київ", 12000.0);
        HttpResponse<String> notFound = send("PUT", "/api/properties/8000000000:01:001:0777", missingBody, "application/json");
        assertEquals(404, notFound.statusCode());
    }

    @Test
    @DisplayName("DELETE /api/properties/{id} returns 204 and subsequent GET returns 404")
    void shouldDeleteProperty() throws Exception {
        HttpResponse<String> deleted = send("DELETE", "/api/properties/8000000000:01:001:0003", null, null);
        assertEquals(204, deleted.statusCode());

        HttpResponse<String> afterDelete = send("GET", "/api/properties/8000000000:01:001:0003", null, null);
        assertEquals(404, afterDelete.statusCode());
    }

    @Test
    @DisplayName("POST with invalid fields returns 400 ApiError containing structured violations")
    void shouldReturn400WithAllValidationViolations() throws Exception {
        String invalidJson = """
                {
                  "cadastralNumber": "BAD",
                  "address": "Київ",
                  "landlord": {
                    "taxCode": "123",
                    "fullName": "А",
                    "phone": "050"
                  },
                  "type": "APARTMENT",
                  "monthlyRent": -100.0
                }
                """;

        HttpResponse<String> response = send("POST", "/api/properties", invalidJson, "application/json");

        assertEquals(400, response.statusCode());
        JsonNode error = objectMapper.readTree(response.body());
        assertEquals(400, error.get("status").asInt());
        JsonNode violations = error.get("violations");
        assertTrue(violations.size() >= 6);
        assertTrue(violations.get(0).has("field"));
        assertTrue(violations.get(0).has("message"));
    }

    @Test
    @DisplayName("POST /api/contracts with invalid lease period triggers custom @ValidLeasePeriod and returns 400")
    void shouldValidateCustomLeasePeriodOnContractPost() throws Exception {
        String invalidContract = """
                {
                  "contractNumber": "CNT-050",
                  "property": {
                    "cadastralNumber": "8000000000:01:001:0001",
                    "address": "вул. Хрещатик, 10, Київ",
                    "landlord": {
                      "taxCode": "1234567890",
                      "fullName": "Іван Петренко",
                      "phone": "+380501112233"
                    },
                    "type": "APARTMENT",
                    "monthlyRent": 18000.0
                  },
                  "tenantName": "ТОВ Тест",
                  "startDate": "2025-06-01",
                  "endDate": "2025-05-01",
                  "depositAmount": 18000.0,
                  "status": "ACTIVE"
                }
                """;

        HttpResponse<String> response = send("POST", "/api/contracts", invalidContract, "application/json");

        assertEquals(400, response.statusCode());
        JsonNode violations = objectMapper.readTree(response.body()).get("violations");
        assertEquals(1, violations.size());
        assertEquals("endDate", violations.get(0).get("field").asText());
    }

    @Test
    @DisplayName("POST with duplicate identity returns 409 Conflict")
    void shouldReturn409OnDuplicateIdentity() throws Exception {
        String duplicate = validPropertyJson("8000000000:01:001:0001", "вул. Хрещатик, 10, Київ", 18000.0);

        HttpResponse<String> response = send("POST", "/api/properties", duplicate, "application/json");

        assertEquals(409, response.statusCode());
        assertEquals(409, objectMapper.readTree(response.body()).get("status").asInt());
    }

    @Test
    @DisplayName("POST with broken JSON returns 400 Bad Request with Ukrainian message")
    void shouldReturn400OnBrokenJson() throws Exception {
        HttpResponse<String> response = send("POST", "/api/properties", "{ \"cadastralNumber\": \"broken", "application/json");

        assertEquals(400, response.statusCode());
        JsonNode error = objectMapper.readTree(response.body());
        assertEquals(400, error.get("status").asInt());
        assertEquals("Некоректний формат JSON у тілі запиту", error.get("message").asText());
    }

    @Test
    @DisplayName("POST with non-JSON Content-Type returns 415 Unsupported Media Type")
    void shouldReturn415OnWrongContentType() throws Exception {
        String body = validPropertyJson("8000000000:01:001:0055", "вул. Богдана Хмельницького, 5, Київ", 19000.0);

        HttpResponse<String> response = send("POST", "/api/properties", body, "text/plain");

        assertEquals(415, response.statusCode());
        assertEquals(415, objectMapper.readTree(response.body()).get("status").asInt());
    }

    @Test
    @DisplayName("Unsupported HTTP method and PUT/DELETE on /stats return 405 Method Not Allowed")
    void shouldReturn405OnUnsupportedMethodAndStats() throws Exception {
        HttpResponse<String> patch = send("PATCH", "/api/properties/8000000000:01:001:0001", "{}", "application/json");
        assertEquals(405, patch.statusCode());
        assertEquals(405, objectMapper.readTree(patch.body()).get("status").asInt());

        HttpResponse<String> deletePropStats = send("DELETE", "/api/properties/stats", null, null);
        assertEquals(405, deletePropStats.statusCode());

        HttpResponse<String> putContractStats = send("PUT", "/api/contracts/stats", "{}", "application/json");
        assertEquals(405, putContractStats.statusCode());
    }

    @Test
    @DisplayName("GET collection supports sorting, repository filters, pagination, stats, and rejects invalid params with 400")
    void shouldSupportSortingFilteringPaginationAndStats() throws Exception {
        HttpResponse<String> filtered = send(
                "GET",
                "/api/properties?type=APARTMENT&minRent=18000&address=Київ&sort=monthlyRent&order=DESC&limit=1&offset=0",
                null,
                null
        );
        assertEquals(200, filtered.statusCode());
        JsonNode list = objectMapper.readTree(filtered.body());
        assertEquals(1, list.size());
        assertEquals(25000.0, list.get(0).get("monthlyRent").asDouble());

        HttpResponse<String> badParam = send("GET", "/api/properties?order=INVALID", null, null);
        assertEquals(400, badParam.statusCode());

        HttpResponse<String> propStats = send("GET", "/api/properties/stats", null, null);
        assertEquals(200, propStats.statusCode());
        assertEquals(3, objectMapper.readTree(propStats.body()).get("count").asInt());

        HttpResponse<String> contractStats = send("GET", "/api/contracts/stats", null, null);
        assertEquals(200, contractStats.statusCode());
        assertEquals(63000.0, objectMapper.readTree(contractStats.body()).get("totalDeposits").asDouble());
    }

    @Test
    @DisplayName("Should preserve Cyrillic UTF-8 characters across POST and GET")
    void shouldPreserveCyrillicUtf8() throws Exception {
        String ukrAddress = "вул. Велика Житомирська, 20Б, Київ";
        String json = validPropertyJson("8000000000:01:001:0088", ukrAddress, 29500.0);

        HttpResponse<String> created = send("POST", "/api/properties", json, "application/json; charset=UTF-8");
        assertEquals(201, created.statusCode());

        HttpResponse<String> fetched = send("GET", "/api/properties/8000000000:01:001:0088", null, null);
        assertEquals(200, fetched.statusCode());
        assertEquals(ukrAddress, objectMapper.readTree(fetched.body()).get("address").asText());
    }

    @Test
    @DisplayName("Concurrent POST requests with same identity produce exactly one 201 and one 409")
    void shouldHandleConcurrentPostWithSameIdentity() throws Exception {
        String body = validPropertyJson("8000000000:01:001:0555", "вул. Прорізна, 10, Київ", 27000.0);
        CountDownLatch ready = new CountDownLatch(2);
        CountDownLatch start = new CountDownLatch(1);

        try (ExecutorService executor = Executors.newFixedThreadPool(2)) {
            Future<Integer> f1 = executor.submit(() -> {
                ready.countDown();
                start.await();
                return send("POST", "/api/properties", body, "application/json").statusCode();
            });
            Future<Integer> f2 = executor.submit(() -> {
                ready.countDown();
                start.await();
                return send("POST", "/api/properties", body, "application/json").statusCode();
            });

            ready.await();
            start.countDown();

            List<Integer> statuses = List.of(f1.get(), f2.get()).stream().sorted().toList();
            assertEquals(List.of(201, 409), statuses);
        }
    }
}
