package com.movierecommend.loader;

import com.movierecommend.config.Neo4jConfig;
import org.neo4j.driver.Session;
import org.neo4j.driver.Values;

import java.io.BufferedReader;
import java.io.FileReader;
import java.io.IOException;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.*;

public class DataLoader {

    private final Neo4jConfig neo4j;
    private final Path dataDir;

    public DataLoader(Neo4jConfig neo4j) {
        this.neo4j = neo4j;
        this.dataDir = Paths.get(System.getenv().getOrDefault("DATA_DIR", "Data"));
    }

    public void load() {
        try (Session session = neo4j.session()) {
            createConstraints(session);
            loadGenres(session);
            loadMovies(session);
            loadMovieGenres(session);
            loadPersons(session);
            loadActedIn(session);
            loadDirected(session);
            loadKeywords(session);
            loadMovieKeywords(session);
            System.out.println("Import terminé.");
        } catch (Exception e) {
            throw new RuntimeException("Echec de l'import : " + e.getMessage(), e);
        }
    }

    private void createConstraints(Session session) {
        tryRun(session, "CREATE CONSTRAINT movie_id IF NOT EXISTS FOR (m:Movie) REQUIRE m.movie_id IS UNIQUE");
        tryRun(session, "CREATE CONSTRAINT genre_id IF NOT EXISTS FOR (g:Genre) REQUIRE g.genre_id IS UNIQUE");
        tryRun(session, "CREATE CONSTRAINT person_id IF NOT EXISTS FOR (p:Person) REQUIRE p.person_id IS UNIQUE");
        tryRun(session, "CREATE CONSTRAINT keyword_id IF NOT EXISTS FOR (k:Keyword) REQUIRE k.keyword_id IS UNIQUE");
    }

    private void tryRun(Session session, String cypher) {
        try { session.run(cypher); }
        catch (Exception e) { System.err.println("[WARN] Contrainte ignorée : " + e.getMessage()); }
    }

    private void loadGenres(Session session) throws IOException {
        List<Map<String, Object>> rows = new ArrayList<>();
        for (String[] r : readCsv("genres_clean.csv")) {
            rows.add(Map.of("genre_id", Long.parseLong(r[0]), "name", r[1]));
        }
        session.run(
            "UNWIND $rows AS r MERGE (g:Genre {genre_id: r.genre_id}) SET g.name = r.name",
            Values.parameters("rows", rows));
        System.out.println("Genres : " + rows.size());
    }

    private void loadMovies(Session session) throws IOException {
        List<Map<String, Object>> rows = new ArrayList<>();
        for (String[] r : readCsv("movies_clean.csv")) {
            if (r.length < 12) continue;
            Map<String, Object> m = new HashMap<>();
            m.put("movie_id",           Long.parseLong(r[0]));
            m.put("title",              r[1]);
            m.put("original_title",     r[2]);
            m.put("overview",           r[3]);
            m.put("release_year",       parseInt(r[4]));
            m.put("budget",             parseDouble(r[5]));
            m.put("revenue",            parseDouble(r[6]));
            m.put("runtime",            parseInt(r[7]));
            m.put("vote_average",       parseDouble(r[8]));
            m.put("vote_count",         parseInt(r[9]));
            m.put("popularity",         parseDouble(r[10]));
            m.put("original_language",  r[11]);
            rows.add(m);
        }
        batchRun(session, rows, 500,
            "UNWIND $rows AS r MERGE (m:Movie {movie_id: r.movie_id}) " +
            "SET m.title = r.title, m.original_title = r.original_title, m.overview = r.overview, " +
            "m.release_year = r.release_year, m.budget = r.budget, m.revenue = r.revenue, " +
            "m.runtime = r.runtime, m.vote_average = r.vote_average, m.vote_count = r.vote_count, " +
            "m.popularity = r.popularity, m.original_language = r.original_language");
        System.out.println("Films : " + rows.size());
    }

    private void loadMovieGenres(Session session) throws IOException {
        List<Map<String, Object>> rows = new ArrayList<>();
        for (String[] r : readCsv("movie_genres.csv")) {
            rows.add(Map.of("movie_id", Long.parseLong(r[0]), "genre_id", Long.parseLong(r[1])));
        }
        batchRun(session, rows, 500,
            "UNWIND $rows AS r " +
            "MATCH (m:Movie {movie_id: r.movie_id}), (g:Genre {genre_id: r.genre_id}) " +
            "MERGE (m)-[:HAS_GENRE]->(g)");
        System.out.println("Film-Genre : " + rows.size());
    }

    private void loadPersons(Session session) throws IOException {
        List<Map<String, Object>> rows = new ArrayList<>();
        for (String[] r : readCsv("persons_clean.csv")) {
            rows.add(Map.of("person_id", Long.parseLong(r[0]), "name", r[1]));
        }
        batchRun(session, rows, 500,
            "UNWIND $rows AS r MERGE (p:Person {person_id: r.person_id}) SET p.name = r.name");
        System.out.println("Personnes : " + rows.size());
    }

    private void loadActedIn(Session session) throws IOException {
        List<Map<String, Object>> rows = new ArrayList<>();
        for (String[] r : readCsv("acted_in.csv")) {
            if (r.length < 4) continue;
            Map<String, Object> row = new HashMap<>();
            row.put("person_id",  Long.parseLong(r[0]));
            row.put("movie_id",   Long.parseLong(r[1]));
            row.put("character",  r[2]);
            row.put("cast_order", parseInt(r[3]));
            rows.add(row);
        }
        batchRun(session, rows, 500,
            "UNWIND $rows AS r " +
            "MATCH (p:Person {person_id: r.person_id}), (m:Movie {movie_id: r.movie_id}) " +
            "MERGE (p)-[a:ACTED_IN]->(m) SET a.character = r.character, a.cast_order = r.cast_order");
        System.out.println("ACTED_IN : " + rows.size());
    }

    private void loadDirected(Session session) throws IOException {
        List<Map<String, Object>> rows = new ArrayList<>();
        for (String[] r : readCsv("directed.csv")) {
            rows.add(Map.of("person_id", Long.parseLong(r[0]), "movie_id", Long.parseLong(r[1])));
        }
        batchRun(session, rows, 500,
            "UNWIND $rows AS r " +
            "MATCH (p:Person {person_id: r.person_id}), (m:Movie {movie_id: r.movie_id}) " +
            "MERGE (p)-[:DIRECTED]->(m)");
        System.out.println("DIRECTED : " + rows.size());
    }

    private void loadKeywords(Session session) throws IOException {
        List<Map<String, Object>> rows = new ArrayList<>();
        for (String[] r : readCsv("keywords_clean.csv")) {
            rows.add(Map.of("keyword_id", Long.parseLong(r[0]), "name", r[1]));
        }
        batchRun(session, rows, 500,
            "UNWIND $rows AS r MERGE (k:Keyword {keyword_id: r.keyword_id}) SET k.name = r.name");
        System.out.println("Mots-clés : " + rows.size());
    }

    private void loadMovieKeywords(Session session) throws IOException {
        List<Map<String, Object>> rows = new ArrayList<>();
        for (String[] r : readCsv("movie_keywords.csv")) {
            rows.add(Map.of("movie_id", Long.parseLong(r[0]), "keyword_id", Long.parseLong(r[1])));
        }
        batchRun(session, rows, 500,
            "UNWIND $rows AS r " +
            "MATCH (m:Movie {movie_id: r.movie_id}), (k:Keyword {keyword_id: r.keyword_id}) " +
            "MERGE (m)-[:HAS_KEYWORD]->(k)");
        System.out.println("Film-Keyword : " + rows.size());
    }

    private void batchRun(Session session, List<Map<String, Object>> rows, int batchSize, String query) {
        for (int i = 0; i < rows.size(); i += batchSize) {
            List<Map<String, Object>> batch = rows.subList(i, Math.min(i + batchSize, rows.size()));
            session.run(query, Values.parameters("rows", batch));
        }
    }

    private List<String[]> readCsv(String filename) throws IOException {
        List<String[]> result = new ArrayList<>();
        try (BufferedReader br = new BufferedReader(new FileReader(dataDir.resolve(filename).toFile()))) {
            br.readLine(); // skip header
            String line;
            while ((line = br.readLine()) != null) {
                result.add(parseLine(line));
            }
        }
        return result;
    }

    private String[] parseLine(String line) {
        List<String> fields = new ArrayList<>();
        StringBuilder sb = new StringBuilder();
        boolean inQuotes = false;
        for (int i = 0; i < line.length(); i++) {
            char c = line.charAt(i);
            if (c == '"') {
                if (inQuotes && i + 1 < line.length() && line.charAt(i + 1) == '"') {
                    sb.append('"');
                    i++;
                } else {
                    inQuotes = !inQuotes;
                }
            } else if (c == ',' && !inQuotes) {
                fields.add(sb.toString());
                sb.setLength(0);
            } else {
                sb.append(c);
            }
        }
        fields.add(sb.toString());
        return fields.toArray(new String[0]);
    }

    private int parseInt(String s) {
        try { return (int) Double.parseDouble(s.trim()); } catch (Exception e) { return 0; }
    }

    private double parseDouble(String s) {
        try { return Double.parseDouble(s.trim()); } catch (Exception e) { return 0.0; }
    }
}
