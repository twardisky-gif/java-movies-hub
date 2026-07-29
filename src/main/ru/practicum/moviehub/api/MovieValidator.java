package ru.practicum.moviehub.api;

import ru.practicum.moviehub.model.Movie;

import java.time.Year;
import java.util.ArrayList;
import java.util.List;

public final class MovieValidator {
    private static final int MIN_YEAR = 1888;
    private static final int MAX_YEARS_AHEAD = 1;
    private static final int MAX_TITLE_LENGTH = 100;

    private MovieValidator() {
    }

    public static List<String> validate(Movie movie) {
        List<String> details = new ArrayList<>();
        String title = movie.getTitle();
        if (title == null || title.isBlank()) {
            details.add("название не должно быть пустым");
        } else if (title.length() > MAX_TITLE_LENGTH) {
            details.add("название не должно быть длиннее " + MAX_TITLE_LENGTH + " символов");
        }
        int maxYear = maxYear();
        if (movie.getYear() < MIN_YEAR || movie.getYear() > maxYear) {
            details.add("год должен быть между " + MIN_YEAR + " и " + maxYear);
        }
        return details;
    }

    private static int maxYear() {
        return Year.now().getValue() + MAX_YEARS_AHEAD;
    }
}
