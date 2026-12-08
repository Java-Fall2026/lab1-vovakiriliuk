package ua.realestate.web;

import java.util.List;

public record ApiError(
        int status,
        String error,
        String message,
        String path,
        List<FieldViolation> violations
) {
    public ApiError {
        violations = violations != null ? List.copyOf(violations) : List.of();
    }
}
