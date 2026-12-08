package ua.realestate.web.filter;

import jakarta.servlet.Filter;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.ServletRequest;
import jakarta.servlet.ServletResponse;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import ua.realestate.exception.DuplicateIdentityException;
import ua.realestate.web.ApiError;
import ua.realestate.web.FieldViolation;
import ua.realestate.web.JsonSupport;
import ua.realestate.web.exception.BadRequestException;
import ua.realestate.web.exception.EntityNotFoundException;
import ua.realestate.web.exception.MethodNotAllowedException;
import ua.realestate.web.exception.UnsupportedMediaTypeException;
import ua.realestate.web.exception.ValidationException;

import java.io.IOException;
import java.util.List;
import java.util.Objects;

public class ErrorHandlingFilter implements Filter {

    private static final Logger log = LoggerFactory.getLogger(ErrorHandlingFilter.class);

    private final JsonSupport jsonSupport;

    public ErrorHandlingFilter(JsonSupport jsonSupport) {
        this.jsonSupport = Objects.requireNonNull(jsonSupport, "jsonSupport must not be null");
    }

    @Override
    public void doFilter(ServletRequest request, ServletResponse response, FilterChain chain)
            throws IOException, ServletException {
        HttpServletRequest req = (HttpServletRequest) request;
        HttpServletResponse resp = (HttpServletResponse) response;

        try {
            chain.doFilter(request, response);
        } catch (ValidationException e) {
            writeError(resp, req, 400, "Bad Request", e.getMessage(), e.getViolations());
        } catch (BadRequestException e) {
            writeError(resp, req, 400, "Bad Request", e.getMessage(), List.of());
        } catch (EntityNotFoundException e) {
            writeError(resp, req, 404, "Not Found", e.getMessage(), List.of());
        } catch (MethodNotAllowedException e) {
            writeError(resp, req, 405, "Method Not Allowed", e.getMessage(), List.of());
        } catch (DuplicateIdentityException e) {
            writeError(resp, req, 409, "Conflict", "Запис із такою ідентичністю вже існує", List.of());
        } catch (UnsupportedMediaTypeException e) {
            writeError(resp, req, 415, "Unsupported Media Type", e.getMessage(), List.of());
        } catch (Throwable t) {
            log.error("Unhandled error on {} {}: {}", req.getMethod(), req.getRequestURI(), t.getMessage(), t);
            writeError(resp, req, 500, "Internal Server Error", "Внутрішня помилка сервера", List.of());
        }
    }

    private void writeError(HttpServletResponse resp, HttpServletRequest req,
                            int status, String error, String message, List<FieldViolation> violations) throws IOException {
        ApiError apiError = new ApiError(status, error, message, req.getRequestURI(), violations);
        jsonSupport.write(resp, status, apiError);
    }
}
