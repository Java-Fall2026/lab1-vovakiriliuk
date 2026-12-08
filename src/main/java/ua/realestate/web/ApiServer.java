package ua.realestate.web;

import jakarta.servlet.DispatcherType;
import jakarta.validation.Validation;
import jakarta.validation.ValidatorFactory;
import org.eclipse.jetty.ee10.servlet.FilterHolder;
import org.eclipse.jetty.ee10.servlet.ServletContextHandler;
import org.eclipse.jetty.ee10.servlet.ServletHolder;
import org.eclipse.jetty.server.Server;
import org.eclipse.jetty.server.ServerConnector;
import ua.realestate.repository.LeaseContractRepository;
import ua.realestate.repository.PropertyRepository;
import ua.realestate.storage.JacksonConfig;
import ua.realestate.web.filter.ErrorHandlingFilter;
import ua.realestate.web.filter.RequestLoggingFilter;
import ua.realestate.web.servlet.LeaseContractServlet;
import ua.realestate.web.servlet.NotFoundServlet;
import ua.realestate.web.servlet.PropertyServlet;

import java.util.EnumSet;
import java.util.Objects;

public class ApiServer {

    private final int configuredPort;
    private final PropertyRepository propertyRepository;
    private final LeaseContractRepository contractRepository;
    private ValidatorFactory validatorFactory;
    private Server server;

    public ApiServer(int port, PropertyRepository propertyRepository, LeaseContractRepository contractRepository) {
        if (port < 0 || port > 65535) {
            throw new IllegalArgumentException("Invalid port: " + port);
        }
        this.configuredPort = port;
        this.propertyRepository = Objects.requireNonNull(propertyRepository, "propertyRepository must not be null");
        this.contractRepository = Objects.requireNonNull(contractRepository, "contractRepository must not be null");
    }

    public void start() throws Exception {
        validatorFactory = Validation.buildDefaultValidatorFactory();
        JsonSupport jsonSupport = new JsonSupport(JacksonConfig.createJsonMapper(), validatorFactory.getValidator());

        server = new Server(configuredPort);

        ServletContextHandler context = new ServletContextHandler(ServletContextHandler.NO_SESSIONS);
        context.setContextPath("/");

        EnumSet<DispatcherType> dispatchers = EnumSet.of(DispatcherType.REQUEST);
        context.addFilter(new FilterHolder(new RequestLoggingFilter()), "/*", dispatchers);
        context.addFilter(new FilterHolder(new ErrorHandlingFilter(jsonSupport)), "/*", dispatchers);

        context.addServlet(new ServletHolder(new PropertyServlet(propertyRepository, jsonSupport)), "/api/properties/*");
        context.addServlet(new ServletHolder(new LeaseContractServlet(contractRepository, jsonSupport)), "/api/contracts/*");
        context.addServlet(new ServletHolder(new NotFoundServlet()), "/");

        server.setHandler(context);
        server.start();
    }

    public void stop() throws Exception {
        try {
            if (server != null) {
                server.stop();
            }
        } finally {
            if (validatorFactory != null) {
                validatorFactory.close();
                validatorFactory = null;
            }
        }
    }

    public int port() {
        if (server == null || !server.isStarted()) {
            throw new IllegalStateException("Server is not started");
        }
        return ((ServerConnector) server.getConnectors()[0]).getLocalPort();
    }
}
