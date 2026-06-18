package com.movierecommend.config;

import org.neo4j.driver.*;

public class Neo4jConfig implements AutoCloseable {

    private final Driver driver;

    public Neo4jConfig() {
        this(
            System.getenv().getOrDefault("NEO4J_URI", "bolt://localhost:7687"),
            System.getenv().getOrDefault("NEO4J_USER", "neo4j"),
            System.getenv().getOrDefault("NEO4J_PASSWORD", "password")
        );
    }

    public Neo4jConfig(String uri, String user, String password) {
        driver = GraphDatabase.driver(uri, AuthTokens.basic(user, password));
    }

    public Session session() {
        return driver.session();
    }

    @Override
    public void close() {
        driver.close();
    }
}
