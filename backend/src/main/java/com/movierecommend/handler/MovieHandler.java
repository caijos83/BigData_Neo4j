package com.movierecommend.handler;

import com.movierecommend.repository.MovieRepository;
import com.movierecommend.service.RecommendationService;
import com.sun.net.httpserver.HttpExchange;

import java.io.IOException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Optional;

public class MovieHandler extends BaseHandler {

    private final MovieRepository repo;
    private final RecommendationService recService;

    public MovieHandler(MovieRepository repo, RecommendationService recService) {
        this.repo       = repo;
        this.recService = recService;
    }

    @Override
    public void handle(HttpExchange exchange) throws IOException {
        String path  = exchange.getRequestURI().getPath();
        String query = exchange.getRequestURI().getQuery();

        if (path.matches("/api/movies/\\d+/recommendations")) {
            handleRecommendations(exchange, path);
        } else if (path.matches("/api/movies/\\d+")) {
            handleMovieById(exchange, path);
        } else {
            handleMovieList(exchange, parseQueryParams(query));
        }
    }

    private void handleMovieList(HttpExchange exchange, Map<String, String> params) throws IOException {
        String     search    = params.get("search");
        List<Long> genreIds  = parseGenreIds(params.get("genres"));
        double     minRating = parseDoubleParam(params, "minRating", 0.0);
        int        page      = parseIntParam(params, "page", 0);
        int        size      = parseIntParam(params, "size", 20);
        sendJson(exchange, 200, repo.findMovies(search, genreIds, minRating, page, size));
    }

    private List<Long> parseGenreIds(String param) {
        if (param == null || param.isBlank()) return Collections.emptyList();
        List<Long> ids = new ArrayList<>();
        for (String s : param.split(",")) {
            try { ids.add(Long.parseLong(s.trim())); } catch (NumberFormatException ignored) {}
        }
        return ids;
    }

    private double parseDoubleParam(Map<String, String> params, String key, double def) {
        try { return Double.parseDouble(params.getOrDefault(key, String.valueOf(def))); }
        catch (NumberFormatException e) { return def; }
    }

    private void handleMovieById(HttpExchange exchange, String path) throws IOException {
        long id = extractId(path, "/api/movies/");
        Optional<Map<String, Object>> movie = repo.findMovieById(id);
        if (movie.isEmpty()) {
            sendError(exchange, 404, "Film introuvable");
        } else {
            sendJson(exchange, 200, movie.get());
        }
    }

    private void handleRecommendations(HttpExchange exchange, String path) throws IOException {
        long id = extractId(path, "/api/movies/");
        sendJson(exchange, 200, Map.of("recommendations", recService.recommend(id, 10)));
    }

    private long extractId(String path, String prefix) {
        String rest = path.substring(prefix.length());
        return Long.parseLong(rest.split("/")[0]);
    }

    private int parseIntParam(Map<String, String> params, String key, int defaultVal) {
        try { return Integer.parseInt(params.getOrDefault(key, String.valueOf(defaultVal))); }
        catch (NumberFormatException e) { return defaultVal; }
    }
}
