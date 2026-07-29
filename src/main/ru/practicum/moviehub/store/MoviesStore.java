package ru.practicum.moviehub.store;

import ru.practicum.moviehub.model.Movie;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

public class MoviesStore {
    private static final int FIRST_ID = 1;

    private final Map<Integer, Movie> movies = new HashMap<>();
    private int nextId = FIRST_ID;

    public synchronized Movie add(Movie movie) {
        movie.setId(nextId++);
        movies.put(movie.getId(), movie);
        return movie;
    }

    public synchronized List<Movie> findAll() {
        List<Movie> result = new ArrayList<>(movies.values());
        result.sort(Comparator.comparingInt(Movie::getId));
        return result;
    }

    public synchronized List<Movie> findByYear(int year) {
        return findAll().stream()
                .filter(movie -> movie.getYear() == year)
                .toList();
    }

    public synchronized Optional<Movie> findById(int id) {
        return Optional.ofNullable(movies.get(id));
    }

    public synchronized boolean remove(int id) {
        return movies.remove(id) != null;
    }

    public synchronized void clear() {
        movies.clear();
        nextId = FIRST_ID;
    }
}
