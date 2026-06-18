export function escapeHtml(str) {
    const d = document.createElement('div');
    d.textContent = str ?? '';
    return d.innerHTML;
}

export function renderMovieCard(movie) {
    const genreHtml = (movie.genres ?? [])
        .slice(0, 3)
        .map(g => `<span class="genre-tag">${escapeHtml(g.name)}</span>`)
        .join('');

    const card = document.createElement('a');
    card.className = 'movie-card';
    card.href = `/movie.html?id=${movie.movie_id}`;
    card.innerHTML = `
        <div class="movie-card-header">
            <span class="movie-card-title">${escapeHtml(movie.title)}</span>
            <span class="movie-card-year">${movie.release_year || '?'}</span>
        </div>
        <div class="movie-card-footer">
            <span class="rating">★ ${Number(movie.vote_average).toFixed(1)}</span>
            <div class="genre-tags">${genreHtml}</div>
        </div>`;
    return card;
}
