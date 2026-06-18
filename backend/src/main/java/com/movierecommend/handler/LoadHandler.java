package com.movierecommend.handler;

import com.movierecommend.loader.DataLoader;
import com.sun.net.httpserver.HttpExchange;

import java.io.IOException;
import java.util.Map;

public class LoadHandler extends BaseHandler {

    private final DataLoader loader;

    public LoadHandler(DataLoader loader) {
        this.loader = loader;
    }

    @Override
    public void handle(HttpExchange exchange) throws IOException {
        if (!"POST".equals(exchange.getRequestMethod())) {
            sendError(exchange, 405, "Méthode POST requise");
            return;
        }
        try {
            loader.load();
            sendJson(exchange, 200, Map.of("status", "ok", "message", "Données importées avec succès"));
        } catch (Exception e) {
            sendError(exchange, 500, e.getMessage());
        }
    }
}
