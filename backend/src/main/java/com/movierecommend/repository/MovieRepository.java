package com.movierecommend.repository;

import com.movierecommend.config.Neo4jConfig;
import org.neo4j.driver.Record;
import org.neo4j.driver.Session;
import org.neo4j.driver.Value;
import org.neo4j.driver.Values;

import java.util.*;
import java.util.stream.Collectors;

public class MovieRepository {

    private final Neo4jConfig neo4j;

    public MovieRepository(Neo4jConfig neo4j) {
        this.neo4j = neo4j;
    }

    public Map<String, Object> findMovies(String search, List<Long> genreIds, double minRating, int page, int size) {
        try (Session session = neo4j.session()) {
            String baseClause = genreIds.isEmpty()
                ? "MATCH (m:Movie)"
                : "MATCH (m:Movie)-[:HAS_GENRE]->(gf:Genre) WHERE gf.genre_id IN $genreIds WITH DISTINCT m";

            List<String> conditions = new ArrayList<>();
            if (search != null && !search.isBlank()) conditions.add("toLower(m.title) CONTAINS $search");
            if (minRating > 0)                       conditions.add("m.vote_average >= $minRating");
            String where = conditions.isEmpty() ? "" : " WHERE " + String.join(" AND ", conditions);

            Map<String, Object> params = new HashMap<>();
            if (!genreIds.isEmpty())                  params.put("genreIds",   genreIds);
            if (search != null && !search.isBlank())  params.put("search",     search.toLowerCase());
            if (minRating > 0)                        params.put("minRating",  minRating);
            params.put("skip", (long) page * size);
            params.put("size", (long) size);

            String dataQuery = baseClause + where +
                " ORDER BY m.popularity DESC SKIP $skip LIMIT $size" +
                " OPTIONAL MATCH (m)-[:HAS_GENRE]->(g:Genre)" +
                " WITH m, collect({genre_id: g.genre_id, name: g.name}) AS genres" +
                " RETURN m, genres";

            logQuery(dataQuery, search, genreIds, minRating);

            long total = session.run(baseClause + where + " RETURN count(m) AS total", params)
                                .single().get("total").asLong();

            List<Map<String, Object>> movies = session.run(dataQuery, params)
                .list(r -> movieWithGenres(r.get("m"), r.get("genres")));

            Map<String, Object> result = new HashMap<>();
            result.put("movies", movies);
            result.put("total", total);
            result.put("page", page);
            result.put("size", size);
            return result;
        }
    }

    public Optional<Map<String, Object>> findMovieById(long movieId) {
        try (Session session = neo4j.session()) {
            String query =
                "MATCH (m:Movie {movie_id: $movieId})" +
                " OPTIONAL MATCH (m)-[:HAS_GENRE]->(g:Genre)" +
                " OPTIONAL MATCH (p:Person)-[a:ACTED_IN]->(m)" +
                " OPTIONAL MATCH (d:Person)-[:DIRECTED]->(m)" +
                " WITH m," +
                "   collect(DISTINCT {genre_id: g.genre_id, name: g.name}) AS genres," +
                "   collect(DISTINCT {person_id: p.person_id, name: p.name, character: a.character, cast_order: a.cast_order}) AS cast," +
                "   head(collect(DISTINCT {person_id: d.person_id, name: d.name})) AS director" +
                " RETURN m, genres, cast, director";

            List<Record> records = session.run(query, Values.parameters("movieId", movieId)).list();
            if (records.isEmpty()) return Optional.empty();

            Record r = records.get(0);
            Map<String, Object> movie = movieNodeToMap(r.get("m"));
            movie.put("genres",   parseGenres(r.get("genres")));
            movie.put("cast",     parseCast(r.get("cast")));
            movie.put("director", parsePerson(r.get("director")));
            return Optional.of(movie);
        }
    }

    public List<Map<String, Object>> findRecommendations(long movieId, int limit) {
        try (Session session = neo4j.session()) {
            String query =
                "MATCH (base:Movie {movie_id: $movieId})-[:HAS_GENRE]->(g:Genre)<-[:HAS_GENRE]-(other:Movie)" +
                " WHERE other.movie_id <> $movieId" +
                " WITH base, other, count(DISTINCT g) AS genreScore" +
                " OPTIONAL MATCH (base)<-[:ACTED_IN]-(p:Person)-[:ACTED_IN]->(other)" +
                " WITH base, other, genreScore, count(DISTINCT p) AS actorScore" +
                " OPTIONAL MATCH (base)-[:HAS_KEYWORD]->(kw:Keyword)<-[:HAS_KEYWORD]-(other)" +
                " WITH other, genreScore, actorScore, count(DISTINCT kw) AS keywordScore" +
                " WITH other, (genreScore + actorScore * 3 + keywordScore) AS score" +
                " ORDER BY score DESC LIMIT $limit" +
                " OPTIONAL MATCH (other)-[:HAS_GENRE]->(g2:Genre)" +
                " WITH other, score, collect({genre_id: g2.genre_id, name: g2.name}) AS genres" +
                " RETURN other AS m, genres, score";

            return session.run(query, Values.parameters("movieId", movieId, "limit", limit))
                .list(r -> {
                    Map<String, Object> rec = new HashMap<>();
                    rec.put("movie", movieWithGenres(r.get("m"), r.get("genres")));
                    rec.put("score", r.get("score").asLong());
                    return rec;
                });
        }
    }

    public List<Map<String, Object>> findAllGenres() {
        try (Session session = neo4j.session()) {
            return session.run("MATCH (g:Genre) RETURN g ORDER BY g.name")
                .list(r -> {
                    Map<String, Object> g = new HashMap<>();
                    g.put("genre_id", r.get("g").get("genre_id").asLong());
                    g.put("name",     r.get("g").get("name").asString());
                    return g;
                });
        }
    }

    public long countMovies() {
        try (Session session = neo4j.session()) {
            return session.run("MATCH (m:Movie) RETURN count(m) AS c").single().get("c").asLong();
        }
    }

    // ---- helpers ----

    private void logQuery(String query, String search, List<Long> genreIds, double minRating) {
        StringBuilder params = new StringBuilder();
        if (search != null && !search.isBlank())
            params.append("search=\"").append(search.toLowerCase()).append("\"  ");
        if (!genreIds.isEmpty())
            params.append("genreIds=").append(genreIds).append("  ");
        if (minRating > 0)
            params.append("minRating=").append(minRating);

        System.out.println("\n[CYPHER] " + query);
        System.out.println("[PARAMS] " + (params.length() > 0 ? params.toString().trim() : "(aucun)"));
    }

    private Map<String, Object> movieNodeToMap(Value m) {
        Map<String, Object> map = new HashMap<>();
        map.put("movie_id",          m.get("movie_id").asLong());
        map.put("title",             m.get("title").asString(""));
        map.put("overview",          m.get("overview").asString(""));
        map.put("release_year",      m.get("release_year").asInt(0));
        map.put("budget",            m.get("budget").asDouble(0));
        map.put("revenue",           m.get("revenue").asDouble(0));
        map.put("runtime",           m.get("runtime").asInt(0));
        map.put("vote_average",      m.get("vote_average").asDouble(0));
        map.put("vote_count",        m.get("vote_count").asInt(0));
        map.put("popularity",        m.get("popularity").asDouble(0));
        map.put("original_language", m.get("original_language").asString(""));
        return map;
    }

    private Map<String, Object> movieWithGenres(Value m, Value genres) {
        Map<String, Object> movie = movieNodeToMap(m);
        movie.put("genres", parseGenres(genres));
        return movie;
    }

    private List<Map<String, Object>> parseGenres(Value genres) {
        if (genres == null || genres.isNull()) return Collections.emptyList();
        return genres.asList(v -> {
            Map<String, Object> g = new HashMap<>();
            g.put("genre_id", v.get("genre_id").asObject());
            g.put("name",     v.get("name").asString(""));
            return g;
        });
    }

    private List<Map<String, Object>> parseCast(Value cast) {
        if (cast == null || cast.isNull()) return Collections.emptyList();
        return cast.asList(v -> {
            if (v.get("person_id").isNull()) return null;
            Map<String, Object> c = new HashMap<>();
            c.put("person_id",  v.get("person_id").asObject());
            c.put("name",       v.get("name").asString(""));
            c.put("character",  v.get("character").asString(""));
            c.put("cast_order", v.get("cast_order").asObject());
            return c;
        }).stream().filter(Objects::nonNull).toList();
    }

    private Map<String, Object> parsePerson(Value v) {
        if (v == null || v.isNull()) return null;
        Value personId = v.get("person_id");
        if (personId.isNull()) return null;
        Map<String, Object> p = new HashMap<>();
        p.put("person_id", personId.asObject());
        p.put("name",      v.get("name").asString(""));
        return p;
    }
}
