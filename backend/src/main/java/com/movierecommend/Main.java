package com.movierecommend;

import com.movierecommend.config.Neo4jConfig;
import com.movierecommend.handler.*;
import com.movierecommend.loader.DataLoader;
import com.movierecommend.repository.MovieRepository;
import com.movierecommend.service.RecommendationService;
import com.sun.net.httpserver.HttpServer;

import java.io.IOException;
import java.net.InetSocketAddress;

public class Main {

    public static void main(String[] args) throws IOException {
        int port = Integer.parseInt(System.getenv().getOrDefault("PORT", "8080"));

        Neo4jConfig neo4j          = new Neo4jConfig();
        MovieRepository repo       = new MovieRepository(neo4j);
        RecommendationService recs = new RecommendationService(repo);
        DataLoader loader          = new DataLoader(neo4j);

        HttpServer server = HttpServer.create(new InetSocketAddress(port), 0);
        server.createContext("/api/movies", new MovieHandler(repo, recs));
        server.createContext("/api/genres", new GenreHandler(repo));
        server.createContext("/api/load",   new LoadHandler(loader));
        server.createContext("/",           new StaticHandler());
        server.start();

        System.out.println("CinéGraph démarré → http://localhost:" + port);
        System.out.println("Neo4j : " + System.getenv().getOrDefault("NEO4J_URI", "bolt://localhost:7687"));
    }
}
