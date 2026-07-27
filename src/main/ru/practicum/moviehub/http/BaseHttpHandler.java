package ru.practicum.moviehub.http;

import com.google.gson.Gson;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpHandler;
import ru.practicum.moviehub.api.ErrorResponse;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.List;

public abstract class BaseHttpHandler implements HttpHandler {
    protected static final int OK = 200;
    protected static final int CREATED = 201;
    protected static final int NO_CONTENT = 204;
    protected static final int BAD_REQUEST = 400;
    protected static final int NOT_FOUND = 404;
    protected static final int METHOD_NOT_ALLOWED = 405;
    protected static final int UNSUPPORTED_MEDIA_TYPE = 415;
    protected static final int UNPROCESSABLE_ENTITY = 422;
    protected static final int INTERNAL_SERVER_ERROR = 500;

    protected static final String CONTENT_TYPE_HEADER = "Content-Type";
    protected static final String JSON_CONTENT_TYPE = "application/json; charset=UTF-8";

    private static final int NO_BODY = -1;

    protected final Gson gson = new Gson();

    protected void sendJson(HttpExchange exchange, int statusCode, Object body) throws IOException {
        byte[] payload = gson.toJson(body).getBytes(StandardCharsets.UTF_8);
        exchange.getResponseHeaders().add(CONTENT_TYPE_HEADER, JSON_CONTENT_TYPE);
        exchange.sendResponseHeaders(statusCode, payload.length);
        exchange.getResponseBody().write(payload);
    }

    protected void sendNoContent(HttpExchange exchange) throws IOException {
        exchange.sendResponseHeaders(NO_CONTENT, NO_BODY);
    }

    protected void sendError(HttpExchange exchange, int statusCode, String message) throws IOException {
        sendJson(exchange, statusCode, new ErrorResponse(message));
    }

    protected void sendValidationError(HttpExchange exchange, List<String> details) throws IOException {
        sendJson(exchange, UNPROCESSABLE_ENTITY, new ErrorResponse("Ошибка валидации", details));
    }

    protected void sendMethodNotAllowed(HttpExchange exchange, String allowedMethods) throws IOException {
        exchange.getResponseHeaders().add("Allow", allowedMethods);
        sendError(exchange, METHOD_NOT_ALLOWED, "Метод " + exchange.getRequestMethod() + " не поддерживается");
    }
}
