package ru.practicum.moviehub.http;

import com.google.gson.Gson;
import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import ru.practicum.moviehub.model.Movie;
import ru.practicum.moviehub.store.MoviesStore;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.Charset;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Year;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

public class MoviesApiTest {
    private static final Charset CHARSET = StandardCharsets.UTF_8;
    private static final int PORT = 8080;
    private static final String MOVIES_URL = "http://localhost:" + PORT + "/movies";
    private static final String JSON_CONTENT_TYPE = "application/json; charset=UTF-8";
    private static final int MIN_YEAR = 1888;
    private static final int MAX_YEAR = Year.now().getValue() + 1;
    private static final int MAX_TITLE_LENGTH = 100;
    private static final int UNKNOWN_ID = 9999;
    private static final int CONNECT_TIMEOUT_SECONDS = 2;

    private static final MoviesStore STORE = new MoviesStore();
    private static final Gson GSON = new Gson();

    private static MoviesServer server;
    private static HttpClient client;

    @BeforeAll
    static void beforeAll() {
        server = new MoviesServer(STORE, PORT);
        server.start();
        client = HttpClient.newBuilder()
                .connectTimeout(Duration.ofSeconds(CONNECT_TIMEOUT_SECONDS))
                .build();
    }

    @BeforeEach
    void beforeEach() {
        STORE.clear();
    }

    @AfterAll
    static void afterAll() {
        server.stop();
    }

    @Test
    void getMovies_whenEmpty_returnsEmptyArray() throws Exception {
        HttpResponse<String> response = get(MOVIES_URL);

        assertEquals(200, response.statusCode(), "GET /movies должен вернуть 200");
        assertJsonContentType(response);

        String body = response.body().trim();
        assertTrue(body.startsWith("[") && body.endsWith("]"), "Ожидается JSON-массив");
        assertTrue(parseMovies(response).isEmpty(), "При пустом хранилище список должен быть пустым");
    }

    @Test
    void getMovies_whenStoreIsNotEmpty_returnsAllMovies() throws Exception {
        STORE.add(new Movie("Матрица", 1999));
        STORE.add(new Movie("Интерстеллар", 2014));

        HttpResponse<String> response = get(MOVIES_URL);

        assertEquals(200, response.statusCode(), "GET /movies должен вернуть 200");
        assertJsonContentType(response);

        List<Movie> movies = parseMovies(response);
        assertEquals(2, movies.size(), "Должны вернуться оба добавленных фильма");
        assertEquals("Матрица", movies.get(0).getTitle(), "Первый фильм не совпадает");
        assertEquals(2014, movies.get(1).getYear(), "Второй фильм не совпадает");
    }

    @Test
    void postMovies_whenDataIsValid_createsMovie() throws Exception {
        HttpResponse<String> response = postJson(MOVIES_URL, movieJson("Матрица", 1999));

        assertEquals(201, response.statusCode(), "POST /movies должен вернуть 201");
        assertJsonContentType(response);

        Movie created = GSON.fromJson(response.body(), Movie.class);
        assertTrue(created.getId() > 0, "Созданному фильму должен быть присвоен id");
        assertEquals("Матрица", created.getTitle(), "Название не совпадает");
        assertEquals(1999, created.getYear(), "Год не совпадает");
        assertEquals(List.of(created), STORE.findAll(), "Фильм должен сохраниться в хранилище");
    }

    @Test
    void postMovies_whenTitleIsEmpty_returnsValidationError() throws Exception {
        HttpResponse<String> response = postJson(MOVIES_URL, movieJson("", 1999));

        assertEquals(422, response.statusCode(), "Пустое название должно давать 422");
        JsonObject body = assertErrorBody(response);
        assertEquals("Ошибка валидации", body.get("error").getAsString(), "Неверное описание ошибки");

        JsonArray details = body.getAsJsonArray("details");
        assertNotNull(details, "Ошибка валидации должна содержать details");
        assertFalse(details.isEmpty(), "details не должен быть пустым");
        assertTrue(STORE.findAll().isEmpty(), "Невалидный фильм не должен сохраняться");
    }

    @Test
    void postMovies_whenTitleIsTooLong_returnsValidationError() throws Exception {
        HttpResponse<String> response = postJson(MOVIES_URL, movieJson("A".repeat(MAX_TITLE_LENGTH + 1), 1999));

        assertEquals(422, response.statusCode(), "Название длиннее 100 символов должно давать 422");
        assertErrorBody(response);
        assertTrue(STORE.findAll().isEmpty(), "Невалидный фильм не должен сохраняться");
    }

    @Test
    void postMovies_whenTitleLengthIsAtLimit_createsMovie() throws Exception {
        HttpResponse<String> response = postJson(MOVIES_URL, movieJson("A".repeat(MAX_TITLE_LENGTH), 1999));

        assertEquals(201, response.statusCode(), "Название ровно в 100 символов должно приниматься");
    }

    @Test
    void postMovies_whenYearIsTooSmall_returnsValidationError() throws Exception {
        HttpResponse<String> response = postJson(MOVIES_URL, movieJson("Слишком старый фильм", MIN_YEAR - 1));

        assertEquals(422, response.statusCode(), "Год меньше 1888 должен давать 422");
        assertErrorBody(response);
        assertTrue(STORE.findAll().isEmpty(), "Невалидный фильм не должен сохраняться");
    }

    @Test
    void postMovies_whenYearIsTooBig_returnsValidationError() throws Exception {
        HttpResponse<String> response = postJson(MOVIES_URL, movieJson("Фильм из будущего", MAX_YEAR + 1));

        assertEquals(422, response.statusCode(), "Год больше текущего плюс один должен давать 422");
        assertErrorBody(response);
        assertTrue(STORE.findAll().isEmpty(), "Невалидный фильм не должен сохраняться");
    }

    @Test
    void postMovies_whenAllFieldsAreInvalid_returnsAllDetails() throws Exception {
        HttpResponse<String> response = postJson(MOVIES_URL, movieJson("", MIN_YEAR - 1));

        assertEquals(422, response.statusCode(), "Невалидные название и год должны давать 422");
        JsonArray details = assertErrorBody(response).getAsJsonArray("details");
        assertEquals(2, details.size(), "В details должны быть обе проблемы");
    }

    @Test
    void postMovies_whenContentTypeIsWrong_returnsUnsupportedMediaType() throws Exception {
        HttpResponse<String> response = post(MOVIES_URL, movieJson("Матрица", 1999), "text/plain");

        assertEquals(415, response.statusCode(), "Чужой Content-Type должен давать 415");
        assertErrorBody(response);
        assertTrue(STORE.findAll().isEmpty(), "Фильм не должен сохраняться");
    }

    @Test
    void postMovies_whenJsonIsMalformed_returnsBadRequest() throws Exception {
        HttpResponse<String> response = postJson(MOVIES_URL, "{\"title\": \"Матрица\", ");

        assertEquals(400, response.statusCode(), "Некорректный JSON должен давать 400");
        assertErrorBody(response);
        assertTrue(STORE.findAll().isEmpty(), "Фильм не должен сохраняться");
    }

    @Test
    void getMovieById_whenMovieExists_returnsMovie() throws Exception {
        Movie saved = STORE.add(new Movie("Матрица", 1999));

        HttpResponse<String> response = get(MOVIES_URL + "/" + saved.getId());

        assertEquals(200, response.statusCode(), "Существующий фильм должен возвращаться с 200");
        assertJsonContentType(response);
        assertEquals(saved, GSON.fromJson(response.body(), Movie.class), "Вернулся не тот фильм");
    }

    @Test
    void getMovieById_whenMovieIsNotFound_returnsNotFound() throws Exception {
        HttpResponse<String> response = get(MOVIES_URL + "/" + UNKNOWN_ID);

        assertEquals(404, response.statusCode(), "Несуществующий фильм должен давать 404");
        assertErrorBody(response);
    }

    @Test
    void getMovieById_whenIdIsNotANumber_returnsBadRequest() throws Exception {
        HttpResponse<String> response = get(MOVIES_URL + "/matrix");

        assertEquals(400, response.statusCode(), "Нечисловой id должен давать 400");
        assertErrorBody(response);
    }

    @Test
    void deleteMovie_whenMovieExists_returnsNoContent() throws Exception {
        Movie saved = STORE.add(new Movie("Матрица", 1999));

        HttpResponse<String> response = delete(MOVIES_URL + "/" + saved.getId());

        assertEquals(204, response.statusCode(), "Удаление должно возвращать 204");
        assertTrue(response.body().isEmpty(), "Ответ 204 не должен содержать тело");
        assertTrue(STORE.findAll().isEmpty(), "Фильм должен быть удалён из хранилища");
    }

    @Test
    void deleteMovie_whenMovieIsNotFound_returnsNotFound() throws Exception {
        HttpResponse<String> response = delete(MOVIES_URL + "/" + UNKNOWN_ID);

        assertEquals(404, response.statusCode(), "Удаление несуществующего фильма должно давать 404");
        assertErrorBody(response);
    }

    @Test
    void deleteMovie_whenIdIsNotANumber_returnsBadRequest() throws Exception {
        HttpResponse<String> response = delete(MOVIES_URL + "/matrix");

        assertEquals(400, response.statusCode(), "Нечисловой id должен давать 400");
        assertErrorBody(response);
    }

    @Test
    void getMovies_whenYearIsGiven_returnsMoviesOfThatYear() throws Exception {
        STORE.add(new Movie("Матрица", 1999));
        STORE.add(new Movie("Бойцовский клуб", 1999));
        STORE.add(new Movie("Интерстеллар", 2014));

        HttpResponse<String> response = get(MOVIES_URL + "?year=1999");

        assertEquals(200, response.statusCode(), "Фильтрация по году должна возвращать 200");
        assertJsonContentType(response);

        List<Movie> movies = parseMovies(response);
        assertEquals(2, movies.size(), "Должны вернуться только фильмы 1999 года");
        assertTrue(movies.stream().allMatch(movie -> movie.getYear() == 1999), "Год не совпадает");
    }

    @Test
    void getMovies_whenNoMoviesOfGivenYear_returnsEmptyArray() throws Exception {
        STORE.add(new Movie("Матрица", 1999));

        HttpResponse<String> response = get(MOVIES_URL + "?year=2014");

        assertEquals(200, response.statusCode(), "Фильтрация без совпадений должна возвращать 200");
        assertJsonContentType(response);
        assertTrue(parseMovies(response).isEmpty(), "Список должен быть пустым");
    }

    @Test
    void getMovies_whenYearIsNotANumber_returnsBadRequest() throws Exception {
        HttpResponse<String> response = get(MOVIES_URL + "?year=nineteen");

        assertEquals(400, response.statusCode(), "Нечисловой year должен давать 400");
        assertErrorBody(response);
    }

    @Test
    void getMovies_whenYearIsEmpty_returnsBadRequest() throws Exception {
        HttpResponse<String> response = get(MOVIES_URL + "?year=");

        assertEquals(400, response.statusCode(), "Пустой year должен давать 400");
        assertErrorBody(response);
    }

    @Test
    void moviesEndpoint_whenMethodIsNotSupported_returnsMethodNotAllowed() throws Exception {
        HttpResponse<String> response = send(HttpRequest.newBuilder()
                .uri(URI.create(MOVIES_URL))
                .method("PUT", HttpRequest.BodyPublishers.noBody())
                .build());

        assertEquals(405, response.statusCode(), "Неподдерживаемый метод должен давать 405");
        assertErrorBody(response);
    }

    @Test
    void movieEndpoint_whenMethodIsNotSupported_returnsMethodNotAllowed() throws Exception {
        Movie saved = STORE.add(new Movie("Матрица", 1999));

        HttpResponse<String> response = send(HttpRequest.newBuilder()
                .uri(URI.create(MOVIES_URL + "/" + saved.getId()))
                .method("PATCH", HttpRequest.BodyPublishers.noBody())
                .build());

        assertEquals(405, response.statusCode(), "Неподдерживаемый метод должен давать 405");
        assertErrorBody(response);
    }

    private static String movieJson(String title, int year) {
        return "{\"title\": \"" + title + "\", \"year\": " + year + "}";
    }

    private static HttpResponse<String> send(HttpRequest request) throws Exception {
        HttpResponse.BodyHandler<String> responseBodyHandler =
                HttpResponse.BodyHandlers.ofString(CHARSET);
        return client.send(request, responseBodyHandler);
    }

    private static HttpResponse<String> get(String url) throws Exception {
        return send(HttpRequest.newBuilder()
                .uri(URI.create(url))
                .GET()
                .build());
    }

    private static HttpResponse<String> post(String url, String body, String contentType) throws Exception {
        return send(HttpRequest.newBuilder()
                .uri(URI.create(url))
                .header("Content-Type", contentType)
                .POST(HttpRequest.BodyPublishers.ofString(body, CHARSET))
                .build());
    }

    private static HttpResponse<String> postJson(String url, String body) throws Exception {
        return post(url, body, "application/json");
    }

    private static HttpResponse<String> delete(String url) throws Exception {
        return send(HttpRequest.newBuilder()
                .uri(URI.create(url))
                .DELETE()
                .build());
    }

    private static List<Movie> parseMovies(HttpResponse<String> response) {
        return GSON.fromJson(response.body(), new ListOfMoviesTypeToken().getType());
    }

    private static void assertJsonContentType(HttpResponse<String> response) {
        String contentTypeHeaderValue = response.headers().firstValue("Content-Type").orElse("");
        assertEquals(JSON_CONTENT_TYPE, contentTypeHeaderValue,
                "Content-Type должен содержать формат данных и кодировку");
    }

    private static JsonObject assertErrorBody(HttpResponse<String> response) {
        assertJsonContentType(response);
        JsonObject body = JsonParser.parseString(response.body()).getAsJsonObject();
        assertTrue(body.has("error"), "Ответ об ошибке должен содержать поле error");
        assertFalse(body.get("error").getAsString().isBlank(), "Поле error не должно быть пустым");
        return body;
    }
}
