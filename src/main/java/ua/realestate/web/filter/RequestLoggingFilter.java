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

import java.io.IOException;

public class RequestLoggingFilter implements Filter {

    private static final Logger log = LoggerFactory.getLogger(RequestLoggingFilter.class);

    @Override
    public void doFilter(ServletRequest request, ServletResponse response, FilterChain chain)
            throws IOException, ServletException {
        HttpServletRequest req = (HttpServletRequest) request;
        HttpServletResponse resp = (HttpServletResponse) response;

        long startNs = System.nanoTime();
        try {
            chain.doFilter(request, response);
        } finally {
            long durationMs = (System.nanoTime() - startNs) / 1_000_000;
            int status = resp.getStatus();
            String query = req.getQueryString();
            String fullPath = query != null ? req.getRequestURI() + "?" + query : req.getRequestURI();

            if (status >= 500) {
                log.error("{} {} -> {} ({} ms)", req.getMethod(), fullPath, status, durationMs);
            } else if (status >= 400) {
                log.warn("{} {} -> {} ({} ms)", req.getMethod(), fullPath, status, durationMs);
            } else {
                log.info("{} {} -> {} ({} ms)", req.getMethod(), fullPath, status, durationMs);
            }
        }
    }
}
