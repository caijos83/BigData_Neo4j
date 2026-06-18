package com.movierecommend.service;

import com.movierecommend.repository.MovieRepository;

import java.util.List;
import java.util.Map;

public class RecommendationService {

    private final MovieRepository repo;

    public RecommendationService(MovieRepository repo) {
        this.repo = repo;
    }

    public List<Map<String, Object>> recommend(long movieId, int limit) {
        return repo.findRecommendations(movieId, limit);
    }
}
