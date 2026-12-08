package ua.realestate.web;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.ConstraintViolation;
import jakarta.validation.Validator;
import ua.realestate.web.exception.BadRequestException;
import ua.realestate.web.exception.UnsupportedMediaTypeException;
import ua.realestate.web.exception.ValidationException;

import java.io.IOException;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.Set;

public class JsonSupport {

    private final ObjectMapper objectMapper;
    private final Validator validator;

    public JsonSupport(ObjectMapper objectMapper, Validator validator) {
        this.objectMapper = Objects.requireNonNull(objectMapper, "objectMapper must not be null");
        this.validator = Objects.requireNonNull(validator, "validator must not be null");
    }

    public <T> T readValid(HttpServletRequest req, Class<T> type) throws IOException {
        Objects.requireNonNull(req, "req must not be null");
        Objects.requireNonNull(type, "type must not be null");

        String contentType = req.getContentType();
        if (contentType == null || !isJsonMediaType(contentType)) {
            throw new UnsupportedMediaTypeException("Очікується Content-Type: application/json");
        }

        T value;
        try {
            value = objectMapper.readValue(req.getInputStream(), type);
        } catch (JsonProcessingException e) {
            throw new BadRequestException("Некоректний формат JSON у тілі запиту");
        }

        if (value == null) {
            throw new BadRequestException("Тіло запиту не може бути порожнім");
        }

        Set<ConstraintViolation<T>> violations = validator.validate(value);
        if (!violations.isEmpty()) {
            List<FieldViolation> fieldViolations = violations.stream()
                    .sorted(Comparator.comparing((ConstraintViolation<T> v) -> v.getPropertyPath().toString())
                            .thenComparing(ConstraintViolation::getMessage))
                    .map(v -> new FieldViolation(v.getPropertyPath().toString(), v.getMessage()))
                    .toList();
            throw new ValidationException("Помилка валідації запиту", fieldViolations);
        }

        return value;
    }

    public void write(HttpServletResponse resp, int status, Object body) throws IOException {
        Objects.requireNonNull(resp, "resp must not be null");
        resp.setStatus(status);
        resp.setContentType("application/json; charset=UTF-8");
        resp.setCharacterEncoding("UTF-8");
        if (body != null) {
            objectMapper.writeValue(resp.getOutputStream(), body);
        }
    }

    private boolean isJsonMediaType(String contentType) {
        String mediaType = contentType.split(";")[0].trim().toLowerCase(Locale.ROOT);
        return "application/json".equals(mediaType);
    }
}
