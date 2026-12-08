package ua.realestate.web.exception;

import java.util.List;

public class ValidationException extends RuntimeException {

    private final List<String> details;

    public ValidationException(String message, List<String> details) {
        super(message);
        this.details = details != null ? List.copyOf(details) : List.of();
    }

    public List<String> getDetails() {
        return details;
    }
}
