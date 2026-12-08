package ua.realestate.web.exception;

import ua.realestate.web.FieldViolation;

import java.util.List;

public class ValidationException extends RuntimeException {

    private final List<FieldViolation> violations;

    public ValidationException(String message, List<FieldViolation> violations) {
        super(message);
        this.violations = violations != null ? List.copyOf(violations) : List.of();
    }

    public List<FieldViolation> getViolations() {
        return violations;
    }
}
