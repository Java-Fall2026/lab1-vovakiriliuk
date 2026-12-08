package ua.realestate.web.servlet;

import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import ua.realestate.web.exception.EntityNotFoundException;

public class NotFoundServlet extends HttpServlet {

    @Override
    protected void service(HttpServletRequest req, HttpServletResponse resp) {
        throw new EntityNotFoundException("Маршрут не знайдено: " + req.getRequestURI());
    }
}
