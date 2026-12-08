package ua.realestate.web.servlet;

import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import ua.realestate.model.Property;
import ua.realestate.model.PropertyType;
import ua.realestate.repository.PropertyRepository;
import ua.realestate.repository.SortOrder;
import ua.realestate.web.JsonSupport;
import ua.realestate.web.QueryParams;
import ua.realestate.web.exception.BadRequestException;
import ua.realestate.web.exception.EntityNotFoundException;
import ua.realestate.web.exception.MethodNotAllowedException;

import java.io.IOException;
import java.util.Comparator;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

public class PropertyServlet extends HttpServlet {

    private static final Set<String> ALLOWED_PARAMS = Set.of(
            "sort", "order", "type", "minRent", "maxRent", "address", "limit", "offset"
    );

    private static final Map<String, Comparator<Property>> SORT_COMPARATORS = Map.of(
            "cadastralNumber", Comparator.comparing(Property::getCadastralNumber),
            "monthlyRent", Comparator.comparingDouble(Property::getMonthlyRent)
                    .thenComparing(Property::getCadastralNumber),
            "type", Comparator.comparing(Property::getType)
                    .thenComparing(Property::getCadastralNumber),
            "address", Comparator.comparing(Property::getAddress, String.CASE_INSENSITIVE_ORDER)
                    .thenComparing(Property::getCadastralNumber)
    );

    private final PropertyRepository repository;
    private final JsonSupport jsonSupport;

    public PropertyServlet(PropertyRepository repository, JsonSupport jsonSupport) {
        this.repository = Objects.requireNonNull(repository, "repository must not be null");
        this.jsonSupport = Objects.requireNonNull(jsonSupport, "jsonSupport must not be null");
    }

    @Override
    protected void service(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
        String method = req.getMethod();
        if (!Set.of("GET", "POST", "PUT", "DELETE").contains(method)) {
            throw new MethodNotAllowedException("Метод " + method + " не підтримується");
        }
        if ("/stats".equals(req.getPathInfo()) && !"GET".equals(method)) {
            throw new MethodNotAllowedException("Метод " + method + " не підтримується для /stats");
        }
        super.service(req, resp);
    }

    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse resp) throws IOException {
        String pathInfo = req.getPathInfo();
        if ("/stats".equals(pathInfo)) {
            Map<String, Object> stats = new LinkedHashMap<>();
            stats.put("count", repository.size());
            stats.put("totalMonthlyRent", repository.calculateTotalMonthlyRent());
            stats.put("averageRentByType", repository.averageRentByType());
            jsonSupport.write(resp, HttpServletResponse.SC_OK, stats);
            return;
        }

        String identity = QueryParams.extractIdentity(req);
        if (identity != null) {
            Property property = repository.findByIdentity(identity)
                    .orElseThrow(() -> new EntityNotFoundException("Об'єкт нерухомості не знайдено: " + identity));
            jsonSupport.write(resp, HttpServletResponse.SC_OK, property);
            return;
        }

        QueryParams.validateAllowed(req, ALLOWED_PARAMS);
        List<Property> result = queryCollection(req);
        jsonSupport.write(resp, HttpServletResponse.SC_OK, result);
    }

    @Override
    protected void doPost(HttpServletRequest req, HttpServletResponse resp) throws IOException {
        if (QueryParams.extractIdentity(req) != null) {
            throw new MethodNotAllowedException("POST дозволено лише для колекції /api/properties");
        }
        Property property = jsonSupport.readValid(req, Property.class);
        repository.add(property);
        resp.setHeader("Location", QueryParams.buildLocation(req, repository.identityOf(property)));
        jsonSupport.write(resp, HttpServletResponse.SC_CREATED, property);
    }

    @Override
    protected void doPut(HttpServletRequest req, HttpServletResponse resp) throws IOException {
        String identity = QueryParams.extractIdentity(req);
        if (identity == null) {
            throw new MethodNotAllowedException("PUT потребує ідентифікатора в шляху");
        }
        Property property = jsonSupport.readValid(req, Property.class);
        if (!identity.equals(repository.identityOf(property))) {
            throw new BadRequestException("Ідентифікатор у тілі запиту не збігається з ідентифікатором у шляху");
        }
        if (!repository.replace(property)) {
            throw new EntityNotFoundException("Об'єкт нерухомості не знайдено: " + identity);
        }
        jsonSupport.write(resp, HttpServletResponse.SC_OK, property);
    }

    @Override
    protected void doDelete(HttpServletRequest req, HttpServletResponse resp) {
        String identity = QueryParams.extractIdentity(req);
        if (identity == null) {
            throw new MethodNotAllowedException("DELETE потребує ідентифікатора в шляху");
        }
        if (!repository.removeByIdentity(identity)) {
            throw new EntityNotFoundException("Об'єкт нерухомості не знайдено: " + identity);
        }
        resp.setStatus(HttpServletResponse.SC_NO_CONTENT);
    }

    private List<Property> queryCollection(HttpServletRequest req) {
        PropertyType typeFilter = parsePropertyType(req.getParameter("type"));
        Double minRent = req.getParameter("minRent") != null && !req.getParameter("minRent").isBlank()
                ? QueryParams.parseDouble(req.getParameter("minRent"), "minRent")
                : null;
        Double maxRent = req.getParameter("maxRent") != null && !req.getParameter("maxRent").isBlank()
                ? QueryParams.parseDouble(req.getParameter("maxRent"), "maxRent")
                : null;
        if (minRent != null && maxRent != null && minRent > maxRent) {
            throw new BadRequestException("minRent не може перевищувати maxRent");
        }

        String addressParam = req.getParameter("address");
        String addressQuery = addressParam != null && !addressParam.isBlank() ? addressParam.trim() : null;

        Comparator<Property> comparator = buildComparator(req.getParameter("sort"), QueryParams.parseSortOrder(req.getParameter("order")));
        int offset = QueryParams.parseNonNegativeInt(req.getParameter("offset"), "offset", 0);
        int limit = QueryParams.parsePositiveInt(req.getParameter("limit"), "limit", 100);

        Set<Property> allowed = null;
        if (typeFilter != null) {
            double upperRent = maxRent != null ? maxRent : Double.MAX_VALUE;
            allowed = intersect(allowed, repository.findByTypeAndMaxRent(typeFilter, upperRent));
        }
        if (minRent != null || maxRent != null) {
            double lower = minRent != null ? minRent : 0.0;
            double upper = maxRent != null ? maxRent : Double.MAX_VALUE;
            allowed = intersect(allowed, repository.findByMonthlyRentBetween(lower, upper));
        }
        if (addressQuery != null) {
            allowed = intersect(allowed, repository.findByAddressContaining(addressQuery));
        }

        List<Property> sorted = repository.findAllSorted(comparator);
        List<Property> filtered = allowed == null
                ? sorted
                : sorted.stream().filter(allowed::contains).toList();

        return QueryParams.paginate(filtered, offset, limit);
    }

    private Set<Property> intersect(Set<Property> current, List<Property> matches) {
        Set<Property> matchSet = new HashSet<>(matches);
        if (current == null) {
            return matchSet;
        }
        current.retainAll(matchSet);
        return current;
    }

    private PropertyType parsePropertyType(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        try {
            return PropertyType.valueOf(value.trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException e) {
            throw new BadRequestException("Невалідне значення параметра type: " + value);
        }
    }

    private Comparator<Property> buildComparator(String sortParam, SortOrder order) {
        String sortKey = sortParam == null || sortParam.isBlank() ? "cadastralNumber" : sortParam.trim();
        Comparator<Property> comparator = SORT_COMPARATORS.get(sortKey);
        if (comparator == null) {
            throw new BadRequestException("Невалідне поле сортування sort: " + sortParam);
        }
        return order == SortOrder.DESC ? comparator.reversed() : comparator;
    }
}
