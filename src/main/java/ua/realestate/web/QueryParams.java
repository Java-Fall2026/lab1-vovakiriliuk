package ua.realestate.web;

import jakarta.servlet.http.HttpServletRequest;
import ua.realestate.repository.SortOrder;
import ua.realestate.web.exception.BadRequestException;
import ua.realestate.web.exception.EntityNotFoundException;

import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Locale;
import java.util.Set;

public final class QueryParams {

    private QueryParams() {
    }

    public static void validateAllowed(HttpServletRequest req, Set<String> allowed) {
        for (String name : req.getParameterMap().keySet()) {
            if (!allowed.contains(name)) {
                throw new BadRequestException("Невідомий параметр запиту: " + name);
            }
        }
    }

    public static SortOrder parseSortOrder(String value) {
        if (value == null || value.isBlank()) {
            return SortOrder.ASC;
        }
        try {
            return SortOrder.valueOf(value.trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException e) {
            throw new BadRequestException("Невалідне значення параметра order: " + value);
        }
    }

    public static int parseNonNegativeInt(String value, String name, int defaultValue) {
        if (value == null || value.isBlank()) {
            return defaultValue;
        }
        try {
            int parsed = Integer.parseInt(value.trim());
            if (parsed < 0) {
                throw new BadRequestException("Параметр " + name + " не може бути від'ємним: " + parsed);
            }
            return parsed;
        } catch (NumberFormatException e) {
            throw new BadRequestException("Невалідне ціле число для параметра " + name + ": " + value);
        }
    }

    public static int parsePositiveInt(String value, String name, int defaultValue) {
        if (value == null || value.isBlank()) {
            return defaultValue;
        }
        try {
            int parsed = Integer.parseInt(value.trim());
            if (parsed <= 0) {
                throw new BadRequestException("Параметр " + name + " має бути додатним: " + parsed);
            }
            return parsed;
        } catch (NumberFormatException e) {
            throw new BadRequestException("Невалідне ціле число для параметра " + name + ": " + value);
        }
    }

    public static double parseDouble(String value, String name) {
        try {
            double parsed = Double.parseDouble(value.trim());
            if (Double.isNaN(parsed) || Double.isInfinite(parsed)) {
                throw new BadRequestException("Невалідне число для параметра " + name + ": " + value);
            }
            return parsed;
        } catch (NumberFormatException e) {
            throw new BadRequestException("Невалідне число для параметра " + name + ": " + value);
        }
    }

    public static <T> List<T> paginate(List<T> items, int offset, int limit) {
        if (offset >= items.size()) {
            return List.of();
        }
        int toIndex = Math.min(items.size(), offset + limit);
        return items.subList(offset, toIndex);
    }

    public static String extractIdentity(HttpServletRequest req) {
        String pathInfo = req.getPathInfo();
        if (pathInfo == null || pathInfo.equals("/")) {
            return null;
        }
        String segment = pathInfo.substring(1);
        if (segment.contains("/")) {
            throw new EntityNotFoundException("Ресурс не знайдено: " + req.getRequestURI());
        }
        return segment;
    }

    public static String buildLocation(HttpServletRequest req, String identity) {
        String encoded = URLEncoder.encode(identity, StandardCharsets.UTF_8).replace("+", "%20");
        return req.getRequestURI() + "/" + encoded;
    }
}
