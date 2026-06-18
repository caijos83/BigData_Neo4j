package com.movierecommend.handler;

import com.movierecommend.repository.MovieRepository;
import com.sun.net.httpserver.HttpExchange;

import java.io.IOException;
import java.util.Map;

public class GenreHandler extends BaseHandler {

    private final MovieRepository repo;

    public GenreHandler(MovieRepository repo) {
        this.repo = repo;
    }

    @Override
    public void handle(HttpExchange exchange) throws IOException {
        sendJson(exchange, 200, Map.of("genres", repo.findAllGenres()));
    }
}
