package ua.realestate.web.servlet;

import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import ua.realestate.model.ContractStatus;
import ua.realestate.model.LeaseContract;
import ua.realestate.repository.LeaseContractRepository;
import ua.realestate.repository.SortOrder;
import ua.realestate.web.JsonSupport;
import ua.realestate.web.QueryParams;
import ua.realestate.web.exception.BadRequestException;
import ua.realestate.web.exception.EntityNotFoundException;
import ua.realestate.web.exception.MethodNotAllowedException;

import java.io.IOException;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

public class LeaseContractServlet extends HttpServlet {

    private static final Set<String> ALLOWED_PARAMS = Set.of(
            "sort", "order", "status", "minDeposit", "tenant", "limit", "offset"
    );

    private static final Map<String, Comparator<LeaseContract>> SORT_COMPARATORS = Map.of(
            "contractNumber", Comparator.comparing(LeaseContract::getContractNumber),
            "depositAmount", Comparator.comparingDouble(LeaseContract::getDepositAmount)
                    .thenComparing(LeaseContract::getContractNumber),
            "startDate", Comparator.comparing(LeaseContract::getStartDate)
                    .thenComparing(LeaseContract::getContractNumber),
            "endDate", Comparator.comparing(LeaseContract::getEndDate)
                    .thenComparing(LeaseContract::getContractNumber)
    );

    private final LeaseContractRepository repository;
    private final JsonSupport jsonSupport;

    public LeaseContractServlet(LeaseContractRepository repository, JsonSupport jsonSupport) {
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
            stats.put("totalDeposits", repository.calculateTotalDeposits());
            stats.put("countByStatus", repository.countByStatus());
            jsonSupport.write(resp, HttpServletResponse.SC_OK, stats);
            return;
        }

        String identity = QueryParams.extractIdentity(req);
        if (identity != null) {
            LeaseContract contract = repository.findByIdentity(identity)
                    .orElseThrow(() -> new EntityNotFoundException("Договір оренди не знайдено: " + identity));
            jsonSupport.write(resp, HttpServletResponse.SC_OK, contract);
            return;
        }

        QueryParams.validateAllowed(req, ALLOWED_PARAMS);
        List<LeaseContract> result = queryCollection(req);
        jsonSupport.write(resp, HttpServletResponse.SC_OK, result);
    }

    @Override
    protected void doPost(HttpServletRequest req, HttpServletResponse resp) throws IOException {
        if (QueryParams.extractIdentity(req) != null) {
            throw new MethodNotAllowedException("POST дозволено лише для колекції /api/contracts");
        }
        LeaseContract contract = jsonSupport.readValid(req, LeaseContract.class);
        repository.add(contract);
        resp.setHeader("Location", QueryParams.buildLocation(req, repository.identityOf(contract)));
        jsonSupport.write(resp, HttpServletResponse.SC_CREATED, contract);
    }

    @Override
    protected void doPut(HttpServletRequest req, HttpServletResponse resp) throws IOException {
        String identity = QueryParams.extractIdentity(req);
        if (identity == null) {
            throw new MethodNotAllowedException("PUT потребує ідентифікатора в шляху");
        }
        LeaseContract contract = jsonSupport.readValid(req, LeaseContract.class);
        if (!identity.equals(repository.identityOf(contract))) {
            throw new BadRequestException("Ідентифікатор у тілі запиту не збігається з ідентифікатором у шляху");
        }
        if (!repository.replace(contract)) {
            throw new EntityNotFoundException("Договір оренди не знайдено: " + identity);
        }
        jsonSupport.write(resp, HttpServletResponse.SC_OK, contract);
    }

    @Override
    protected void doDelete(HttpServletRequest req, HttpServletResponse resp) {
        String identity = QueryParams.extractIdentity(req);
        if (identity == null) {
            throw new MethodNotAllowedException("DELETE потребує ідентифікатора в шляху");
        }
        if (!repository.removeByIdentity(identity)) {
            throw new EntityNotFoundException("Договір оренди не знайдено: " + identity);
        }
        resp.setStatus(HttpServletResponse.SC_NO_CONTENT);
    }

    private List<LeaseContract> queryCollection(HttpServletRequest req) {
        ContractStatus statusFilter = parseStatus(req.getParameter("status"));
        Double minDeposit = req.getParameter("minDeposit") != null && !req.getParameter("minDeposit").isBlank()
                ? QueryParams.parseDouble(req.getParameter("minDeposit"), "minDeposit")
                : null;

        String tenantParam = req.getParameter("tenant");
        String tenantQuery = tenantParam != null && !tenantParam.isBlank() ? tenantParam.trim() : null;

        Comparator<LeaseContract> comparator = buildComparator(req.getParameter("sort"), QueryParams.parseSortOrder(req.getParameter("order")));
        int offset = QueryParams.parseNonNegativeInt(req.getParameter("offset"), "offset", 0);
        int limit = QueryParams.parsePositiveInt(req.getParameter("limit"), "limit", 100);

        Set<LeaseContract> allowed = null;
        if (statusFilter != null) {
            double minDep = minDeposit != null ? minDeposit : 0.0;
            allowed = intersect(allowed, repository.findByStatusAndMinDeposit(statusFilter, minDep));
        } else if (minDeposit != null) {
            List<LeaseContract> byDeposit = new ArrayList<>();
            for (ContractStatus status : ContractStatus.values()) {
                byDeposit.addAll(repository.findByStatusAndMinDeposit(status, minDeposit));
            }
            allowed = intersect(allowed, byDeposit);
        }
        if (tenantQuery != null) {
            allowed = intersect(allowed, repository.findByTenantNameContaining(tenantQuery));
        }

        List<LeaseContract> sorted = repository.findAllSorted(comparator);
        List<LeaseContract> filtered = allowed == null
                ? sorted
                : sorted.stream().filter(allowed::contains).toList();

        return QueryParams.paginate(filtered, offset, limit);
    }

    private Set<LeaseContract> intersect(Set<LeaseContract> current, List<LeaseContract> matches) {
        Set<LeaseContract> matchSet = new HashSet<>(matches);
        if (current == null) {
            return matchSet;
        }
        current.retainAll(matchSet);
        return current;
    }

    private ContractStatus parseStatus(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        try {
            return ContractStatus.valueOf(value.trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException e) {
            throw new BadRequestException("Невалідне значення параметра status: " + value);
        }
    }

    private Comparator<LeaseContract> buildComparator(String sortParam, SortOrder order) {
        String sortKey = sortParam == null || sortParam.isBlank() ? "contractNumber" : sortParam.trim();
        Comparator<LeaseContract> comparator = SORT_COMPARATORS.get(sortKey);
        if (comparator == null) {
            throw new BadRequestException("Невалідне поле сортування sort: " + sortParam);
        }
        return order == SortOrder.DESC ? comparator.reversed() : comparator;
    }
}
