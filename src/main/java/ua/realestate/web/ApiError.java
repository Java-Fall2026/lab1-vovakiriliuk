package ua.realestate.web;

import java.time.Instant;
import java.util.List;

public record ApiError(
        int status,
        String error,
        String message,
        List<String> details,
        String path,
        Instant timestamp
) {
    public ApiError {
        details = details != null ? List.copyOf(details) : List.of();
    }
}
