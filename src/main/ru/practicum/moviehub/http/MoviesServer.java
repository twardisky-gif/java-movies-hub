package ru.practicum.moviehub.http;

import com.sun.net.httpserver.HttpServer;
import ru.practicum.moviehub.store.MoviesStore;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.net.InetSocketAddress;

public class MoviesServer {
    private static final int BACKLOG = 0;
    private static final int STOP_DELAY_SECONDS = 0;

    private final MoviesStore store;
    private final HttpServer httpServer;

    public MoviesServer(MoviesStore store, int port) {
        this.store = store;
        try {
            this.httpServer = HttpServer.create(new InetSocketAddress(port), BACKLOG);
        } catch (IOException e) {
            throw new UncheckedIOException("Не удалось создать сервер MovieHub на порту " + port, e);
        }
        httpServer.createContext(MoviesHandler.MOVIES_PATH, new MoviesHandler(store));
    }

    public void start() {
        httpServer.start();
    }

    public void stop() {
        httpServer.stop(STOP_DELAY_SECONDS);
    }

    public MoviesStore getStore() {
        return store;
    }
}
