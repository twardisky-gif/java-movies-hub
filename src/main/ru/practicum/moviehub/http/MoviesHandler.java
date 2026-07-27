package ru.practicum.moviehub.http;

import com.google.gson.JsonSyntaxException;
import com.sun.net.httpserver.HttpExchange;
import ru.practicum.moviehub.api.MovieValidator;
import ru.practicum.moviehub.model.Movie;
import ru.practicum.moviehub.store.MoviesStore;

import java.io.IOException;
import java.net.URI;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;

public class MoviesHandler extends BaseHttpHandler {
    public static final String MOVIES_PATH = "/movies";

    private static final String YEAR_PARAMETER = "year";
    private static final String JSON_MEDIA_TYPE = "application/json";

    private static final String MOVIE_NOT_FOUND = "Фильм не найден";
    private static final String INVALID_ID = "Некорректный ID";
    private static final String INVALID_YEAR_PARAMETER = "Некорректный параметр запроса: 'year'";
    private static final String INVALID_JSON = "Некорректный JSON";
    private static final String WRONG_CONTENT_TYPE = "Ожидается Content-Type: " + JSON_MEDIA_TYPE;
    private static final String RESOURCE_NOT_FOUND = "Ресурс не найден";
    private static final String INTERNAL_ERROR = "Внутренняя ошибка сервера";

    private static final String COLLECTION_METHODS = "GET, POST";
    private static final String SINGLE_MOVIE_METHODS = "GET, DELETE";

    private final MoviesStore store;

    public MoviesHandler(MoviesStore store) {
        this.store = store;
    }

    @Override
    public void handle(HttpExchange exchange) throws IOException {
        try {
            route(exchange);
        } catch (RuntimeException e) {
            sendError(exchange, HttpStatus.INTERNAL_SERVER_ERROR, INTERNAL_ERROR);
        } finally {
            exchange.close();
        }
    }

    private void route(HttpExchange exchange) throws IOException {
        String path = withoutTrailingSlash(exchange.getRequestURI().getPath());
        if (MOVIES_PATH.equals(path)) {
            handleCollection(exchange);
            return;
        }
        String rawId = extractId(path);
        if (rawId != null) {
            handleSingleMovie(exchange, rawId);
            return;
        }
        sendError(exchange, HttpStatus.NOT_FOUND, RESOURCE_NOT_FOUND);
    }

    private void handleCollection(HttpExchange exchange) throws IOException {
        switch (exchange.getRequestMethod()) {
            case "GET" -> getMovies(exchange);
            case "POST" -> createMovie(exchange);
            default -> sendMethodNotAllowed(exchange, COLLECTION_METHODS);
        }
    }

    private void handleSingleMovie(HttpExchange exchange, String rawId) throws IOException {
        switch (exchange.getRequestMethod()) {
            case "GET" -> getMovie(exchange, rawId);
            case "DELETE" -> deleteMovie(exchange, rawId);
            default -> sendMethodNotAllowed(exchange, SINGLE_MOVIE_METHODS);
        }
    }

    private void getMovies(HttpExchange exchange) throws IOException {
        String rawYear = queryParameter(exchange.getRequestURI(), YEAR_PARAMETER);
        if (rawYear == null) {
            sendJson(exchange, HttpStatus.OK, store.findAll());
            return;
        }
        Optional<Integer> year = parseNumber(rawYear);
        if (year.isEmpty()) {
            sendError(exchange, HttpStatus.BAD_REQUEST, INVALID_YEAR_PARAMETER);
            return;
        }
        sendJson(exchange, HttpStatus.OK, store.findByYear(year.get()));
    }

    private void createMovie(HttpExchange exchange) throws IOException {
        if (!hasJsonContentType(exchange)) {
            sendError(exchange, HttpStatus.UNSUPPORTED_MEDIA_TYPE, WRONG_CONTENT_TYPE);
            return;
        }
        Optional<Movie> parsed = readMovie(exchange);
        if (parsed.isEmpty()) {
            sendError(exchange, HttpStatus.BAD_REQUEST, INVALID_JSON);
            return;
        }
        Movie movie = parsed.get();
        List<String> details = MovieValidator.validate(movie);
        if (!details.isEmpty()) {
            sendValidationError(exchange, details);
            return;
        }
        sendJson(exchange, HttpStatus.CREATED, store.add(new Movie(movie.getTitle(), movie.getYear())));
    }

    private void getMovie(HttpExchange exchange, String rawId) throws IOException {
        Optional<Integer> id = parseNumber(rawId);
        if (id.isEmpty()) {
            sendError(exchange, HttpStatus.BAD_REQUEST, INVALID_ID);
            return;
        }
        Optional<Movie> movie = store.findById(id.get());
        if (movie.isEmpty()) {
            sendError(exchange, HttpStatus.NOT_FOUND, MOVIE_NOT_FOUND);
            return;
        }
        sendJson(exchange, HttpStatus.OK, movie.get());
    }

    private void deleteMovie(HttpExchange exchange, String rawId) throws IOException {
        Optional<Integer> id = parseNumber(rawId);
        if (id.isEmpty()) {
            sendError(exchange, HttpStatus.BAD_REQUEST, INVALID_ID);
            return;
        }
        if (!store.remove(id.get())) {
            sendError(exchange, HttpStatus.NOT_FOUND, MOVIE_NOT_FOUND);
            return;
        }
        sendNoContent(exchange);
    }

    private Optional<Movie> readMovie(HttpExchange exchange) throws IOException {
        String body = new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8);
        try {
            return Optional.ofNullable(gson.fromJson(body, Movie.class));
        } catch (JsonSyntaxException e) {
            return Optional.empty();
        }
    }

    private boolean hasJsonContentType(HttpExchange exchange) {
        String contentType = exchange.getRequestHeaders().getFirst(CONTENT_TYPE_HEADER);
        if (contentType == null) {
            return false;
        }
        return contentType.split(";")[0].trim().equalsIgnoreCase(JSON_MEDIA_TYPE);
    }

    private String queryParameter(URI uri, String name) {
        String query = uri.getRawQuery();
        if (query == null) {
            return null;
        }
        String prefix = name + "=";
        return Arrays.stream(query.split("&"))
                .filter(parameter -> parameter.equals(name) || parameter.startsWith(prefix))
                .map(parameter -> parameter.startsWith(prefix) ? parameter.substring(prefix.length()) : "")
                .map(value -> URLDecoder.decode(value, StandardCharsets.UTF_8))
                .findFirst()
                .orElse(null);
    }

    private Optional<Integer> parseNumber(String value) {
        try {
            return Optional.of(Integer.parseInt(value));
        } catch (NumberFormatException e) {
            return Optional.empty();
        }
    }

    private String extractId(String path) {
        String prefix = MOVIES_PATH + "/";
        if (!path.startsWith(prefix)) {
            return null;
        }
        String id = path.substring(prefix.length());
        if (id.isEmpty() || id.contains("/")) {
            return null;
        }
        return id;
    }

    private String withoutTrailingSlash(String path) {
        if (path.length() > 1 && path.endsWith("/")) {
            return path.substring(0, path.length() - 1);
        }
        return path;
    }
}
