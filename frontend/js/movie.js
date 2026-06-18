import { getMovie, getRecommendations } from './api.js';
import { escapeHtml, renderMovieCard } from './utils.js';

const movieId             = new URLSearchParams(location.search).get('id');
const movieDetail         = document.getElementById('movieDetail');
const recommendationsSection = document.getElementById('recommendationsSection');
const recommendationsGrid = document.getElementById('recommendationsGrid');

function fmtMoney(n) {
    if (!n) return 'N/A';
    return '$' + (n / 1_000_000).toFixed(1) + 'M';
}

function fmtRuntime(min) {
    if (!min) return 'N/A';
    return `${Math.floor(min / 60)}h ${min % 60}min`;
}

function renderDetail(movie) {
    const genres = (movie.genres ?? [])
        .map(g => `<span class="genre-tag">${escapeHtml(g.name)}</span>`)
        .join('');

    const cast = (movie.cast ?? [])
        .filter(Boolean)
        .sort((a, b) => (a.cast_order ?? 99) - (b.cast_order ?? 99))
        .slice(0, 10)
        .map(c => `
            <div class="cast-item">
                <span class="cast-name">${escapeHtml(c.name)}</span>
                <span class="cast-character">${escapeHtml(c.character)}</span>
            </div>`)
        .join('');

    const director = movie.director ? escapeHtml(movie.director.name) : 'N/A';

    movieDetail.innerHTML = `
        <div class="movie-detail-header">
            <div class="movie-detail-poster">🎬</div>
            <div class="movie-detail-info">
                <h1 class="movie-detail-title">
                    ${escapeHtml(movie.title)}
                    <span class="movie-detail-year">(${movie.release_year || '?'})</span>
                </h1>
                <div class="genre-tags">${genres}</div>
                <div class="movie-stats">
                    <div class="stat-item">
                        <span class="stat-label">Note</span>
                        <span class="stat-value rating">★ ${Number(movie.vote_average).toFixed(1)}</span>
                    </div>
                    <div class="stat-item">
                        <span class="stat-label">Votes</span>
                        <span class="stat-value">${Number(movie.vote_count).toLocaleString('fr-FR')}</span>
                    </div>
                    <div class="stat-item">
                        <span class="stat-label">Durée</span>
                        <span class="stat-value">${fmtRuntime(movie.runtime)}</span>
                    </div>
                    <div class="stat-item">
                        <span class="stat-label">Langue</span>
                        <span class="stat-value">${(movie.original_language ?? '').toUpperCase()}</span>
                    </div>
                </div>
                <p class="movie-overview">${escapeHtml(movie.overview)}</p>
            </div>
        </div>

        <div class="movie-detail-body">
            <div class="cast-section">
                <h3>Distribution principale</h3>
                <div class="cast-list">${cast || '<p style="color:var(--text-muted)">Non disponible</p>'}</div>
            </div>
            <div class="info-section">
                <h3>Informations</h3>
                <div class="info-row">
                    <span class="info-label">Réalisateur</span>
                    <span class="info-value">${director}</span>
                </div>
                <div class="info-row">
                    <span class="info-label">Budget</span>
                    <span class="info-value">${fmtMoney(movie.budget)}</span>
                </div>
                <div class="info-row">
                    <span class="info-label">Recettes</span>
                    <span class="info-value">${fmtMoney(movie.revenue)}</span>
                </div>
                <div class="info-row">
                    <span class="info-label">Popularité</span>
                    <span class="info-value">${Number(movie.popularity).toFixed(2)}</span>
                </div>
            </div>
        </div>`;

    document.title = `${movie.title} — CinéGraph`;
}

async function init() {
    if (!movieId) {
        movieDetail.innerHTML = '<div class="loading">Aucun film sélectionné.</div>';
        return;
    }

    try {
        const movie = await getMovie(movieId);
        renderDetail(movie);
    } catch (err) {
        movieDetail.innerHTML = `<div class="loading">Erreur : ${escapeHtml(err.message)}</div>`;
        return;
    }

    try {
        const { recommendations } = await getRecommendations(movieId);
        if (recommendations.length) {
            recommendations.forEach(r => recommendationsGrid.appendChild(renderMovieCard(r.movie)));
            recommendationsSection.classList.remove('hidden');
        }
    } catch (err) {
        console.error('Recommandations indisponibles :', err.message);
    }
}

init();
