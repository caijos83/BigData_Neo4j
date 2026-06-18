# Projet CinéGraph — Recommandation de films Neo4j + Java

## Architecture globale

```
BigData_Neo4j/
├── backend/          Java 17 + Maven, serveur HTTP embarqué
│   ├── pom.xml
│   └── src/main/java/com/movierecommend/
│       ├── Main.java               Point d'entrée, monte le serveur sur :8080
│       ├── config/Neo4jConfig.java Driver Neo4j (bolt://localhost:7687)
│       ├── loader/DataLoader.java  Import CSV → Neo4j (MERGE batch 500)
│       ├── repository/MovieRepository.java  Toutes les requêtes Cypher
│       ├── service/RecommendationService.java  Logique métier recommandations
│       └── handler/
│           ├── BaseHandler.java    JSON, CORS, parsing query params
│           ├── MovieHandler.java   GET /api/movies, /api/movies/:id, /api/movies/:id/recommendations
│           ├── GenreHandler.java   GET /api/genres
│           ├── LoadHandler.java    POST /api/load  (déclenche DataLoader)
│           └── StaticHandler.java  Sert frontend/ comme fichiers statiques
├── frontend/
│   ├── index.html    Page principale (liste + recherche + filtres)
│   ├── movie.html    Détail film + recommandations
│   ├── css/styles.css  Tout le CSS (thème sombre)
│   └── js/
│       ├── api.js    Appels fetch vers /api (aucun DOM)
│       ├── utils.js  escapeHtml, renderMovieCard partagés
│       ├── app.js    Logique page index.html
│       └── movie.js  Logique page movie.html
└── Data/             CSVs source (ne pas modifier)
```

## Graphe Neo4j — Nœuds et relations

```
(:Movie)-[:HAS_GENRE]->(:Genre)
(:Movie)-[:HAS_KEYWORD]->(:Keyword)
(:Person)-[:ACTED_IN {character, cast_order}]->(:Movie)
(:Person)-[:DIRECTED]->(:Movie)
```

Contraintes d'unicité : `movie_id`, `genre_id`, `person_id`, `keyword_id`

## API REST

| Méthode | Route | Description |
|---------|-------|-------------|
| GET | `/api/movies?page=0&size=20&search=X&genre=ID` | Liste paginée |
| GET | `/api/movies/:id` | Détail (cast, genres, director) |
| GET | `/api/movies/:id/recommendations` | Top 10 similaires |
| GET | `/api/genres` | Tous les genres |
| POST | `/api/load` | Import des CSV → Neo4j |

## Score de recommandation

`score = genres_communs × 1 + acteurs_communs × 3 + mots_clés_communs × 1`

## Lancer le projet

**Prérequis** : Neo4j Community local (bolt://localhost:7687), Java 17, Maven 3.8+

```bash
# Variables d'env optionnelles
NEO4J_URI=bolt://localhost:7687
NEO4J_USER=neo4j
NEO4J_PASSWORD=password
PORT=8080

# Compiler et lancer
cd backend
mvn package -q
java -jar target/movie-recommend-1.0-SNAPSHOT-jar-with-dependencies.jar

# Ouvrir http://localhost:8080
# Cliquer "Charger les données" (POST /api/load) — import unique ~30s
```

## Variables d'environnement

| Variable | Défaut | Rôle |
|----------|--------|------|
| `NEO4J_URI` | `bolt://localhost:7687` | URI Neo4j |
| `NEO4J_USER` | `neo4j` | Utilisateur |
| `NEO4J_PASSWORD` | `password` | Mot de passe |
| `PORT` | `8080` | Port HTTP |
| `DATA_DIR` | `Data` | Dossier CSV (relatif à CWD) |

## Conventions code

- Handlers étendent `BaseHandler` (JSON, error, params)
- `MovieRepository` : seul endroit avec du Cypher
- `utils.js` : fonctions partagées entre app.js et movie.js
- `api.js` : aucune manipulation du DOM, que des `fetch`
- Tout le CSS dans `css/styles.css` (variables CSS custom properties)

## Tâches courantes

- **Ajouter un filtre** : modifier `buildMatchClause()` dans `MovieRepository`
- **Changer le score de recommandation** : modifier la query `findRecommendations()`
- **Ajouter une page** : créer `frontend/xxx.html` + `frontend/js/xxx.js`, le `StaticHandler` le servira automatiquement
