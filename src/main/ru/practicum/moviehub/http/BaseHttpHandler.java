package ru.practicum.moviehub.http;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpHandler;
import ru.practicum.moviehub.api.ErrorResponse;

import java.io.IOException;
import java.nio.charset.Charset;
import java.nio.charset.StandardCharsets;
import java.util.List;

public abstract class BaseHttpHandler implements HttpHandler {
    protected static final Charset CHARSET = StandardCharsets.UTF_8;
    protected static final String CONTENT_TYPE_HEADER = "Content-Type";

    private static final String ALLOW_HEADER = "Allow";
    private static final String JSON_CONTENT_TYPE = "application/json; charset=" + CHARSET.name();
    private static final String VALIDATION_ERROR = "Ошибка валидации";
    private static final int NO_BODY = -1;

    protected final Gson gson = new GsonBuilder()
            .disableHtmlEscaping()
            .create();

    protected void sendJson(HttpExchange exchange, int statusCode, Object body) throws IOException {
        byte[] payload = gson.toJson(body).getBytes(CHARSET);
        exchange.getResponseHeaders().add(CONTENT_TYPE_HEADER, JSON_CONTENT_TYPE);
        exchange.sendResponseHeaders(statusCode, payload.length);
        exchange.getResponseBody().write(payload);
    }

    protected void sendNoContent(HttpExchange exchange) throws IOException {
        exchange.sendResponseHeaders(HttpStatus.NO_CONTENT, NO_BODY);
    }

    protected void sendError(HttpExchange exchange, int statusCode, String message) throws IOException {
        sendJson(exchange, statusCode, new ErrorResponse(message));
    }

    protected void sendValidationError(HttpExchange exchange, List<String> details) throws IOException {
        sendJson(exchange, HttpStatus.UNPROCESSABLE_ENTITY, new ErrorResponse(VALIDATION_ERROR, details));
    }

    protected void sendMethodNotAllowed(HttpExchange exchange, String allowedMethods) throws IOException {
        exchange.getResponseHeaders().add(ALLOW_HEADER, allowedMethods);
        String message = "Метод " + exchange.getRequestMethod() + " не поддерживается";
        sendError(exchange, HttpStatus.METHOD_NOT_ALLOWED, message);
    }
}
