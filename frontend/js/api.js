const API = '/api';

async function fetchJson(url) {
    const res = await fetch(url);
    if (!res.ok) {
        const text = await res.text();
        throw new Error(`HTTP ${res.status} — ${text}`);
    }
    return res.json();
}

export function getMovies({ search = '', genres = '', minRating = 0, page = 0, size = 20 } = {}) {
    const p = new URLSearchParams({ page, size });
    if (search)        p.set('search',    search);
    if (genres)        p.set('genres',    genres);
    if (minRating > 0) p.set('minRating', minRating);
    return fetchJson(`${API}/movies?${p}`);
}

export function getMovie(id) {
    return fetchJson(`${API}/movies/${id}`);
}

export function getRecommendations(id) {
    return fetchJson(`${API}/movies/${id}/recommendations`);
}

export function getGenres() {
    return fetchJson(`${API}/genres`);
}

export async function triggerLoad() {
    const res = await fetch(`${API}/load`, { method: 'POST' });
    if (!res.ok) {
        const data = await res.json().catch(() => null);
        throw new Error(data?.error ?? `HTTP ${res.status}`);
    }
    return res.json();
}
