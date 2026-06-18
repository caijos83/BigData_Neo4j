import { getMovies, getGenres, triggerLoad } from './api.js';
import { renderMovieCard } from './utils.js';

const $ = id => document.getElementById(id);

const searchInput    = $('searchInput');
const searchBtn      = $('searchBtn');
const genreTrigger   = $('genreTrigger');
const genreDropdown  = $('genreDropdown');
const genreOptions   = $('genreOptions');
const genreClear     = $('genreClear');
const ratingFilter   = $('ratingFilter');
const loadDataBtn    = $('loadDataBtn');
const movieGrid      = $('movieGrid');
const pagination     = $('pagination');
const prevPage       = $('prevPage');
const nextPage       = $('nextPage');
const pageInfo       = $('pageInfo');
const statusEl       = $('status');

const PAGE_SIZE    = 20;
let currentPage    = 0;
const selectedGenres = new Set();      // ensemble des genre_id sélectionnés

// ---- Status ----
function showStatus(msg, type = 'info') {
    statusEl.textContent = msg;
    statusEl.className   = `status-message ${type}`;
    statusEl.classList.remove('hidden');
}
function hideStatus() { statusEl.classList.add('hidden'); }

// ---- Genre dropdown ----
function updateTriggerLabel() {
    const n = selectedGenres.size;
    genreTrigger.textContent = n === 0 ? 'Genres ▾' : `Genres (${n}) ▾`;
    genreTrigger.classList.toggle('active', n > 0);
}

genreTrigger.addEventListener('click', e => {
    e.stopPropagation();
    genreDropdown.classList.toggle('hidden');
});

document.addEventListener('click', e => {
    if (!$('genreMultiSelect').contains(e.target)) {
        genreDropdown.classList.add('hidden');
    }
});

genreClear.addEventListener('click', () => {
    selectedGenres.clear();
    genreOptions.querySelectorAll('input[type="checkbox"]').forEach(cb => { cb.checked = false; });
    genreOptions.querySelectorAll('.genre-option').forEach(el => el.classList.remove('selected'));
    updateTriggerLabel();
    resetAndLoad();
});

function buildGenreOptions(genres) {
    genreOptions.innerHTML = '';
    genres.forEach(g => {
        const label = document.createElement('label');
        label.className = 'genre-option';
        label.innerHTML = `<input type="checkbox" value="${g.genre_id}"> ${g.name}`;
        const cb = label.querySelector('input');
        cb.addEventListener('change', () => {
            if (cb.checked) selectedGenres.add(String(g.genre_id));
            else            selectedGenres.delete(String(g.genre_id));
            label.classList.toggle('selected', cb.checked);
            updateTriggerLabel();
            resetAndLoad();
        });
        genreOptions.appendChild(label);
    });
}

// ---- Load movies ----
async function loadMovies() {
    movieGrid.innerHTML = '<div class="loading">Chargement des films…</div>';
    hideStatus();
    try {
        const data = await getMovies({
            search:    searchInput.value.trim(),
            genres:    [...selectedGenres].join(','),
            minRating: Number(ratingFilter.value),
            page:      currentPage,
            size:      PAGE_SIZE,
        });

        movieGrid.innerHTML = '';
        if (!data.movies.length) {
            movieGrid.innerHTML = '<div class="loading">Aucun film trouvé.</div>';
            pagination.classList.add('hidden');
            return;
        }

        data.movies.forEach(m => movieGrid.appendChild(renderMovieCard(m)));

        const totalPages = Math.ceil(data.total / PAGE_SIZE);
        pageInfo.textContent = `Page ${currentPage + 1} / ${totalPages}  (${data.total} films)`;
        prevPage.disabled = currentPage === 0;
        nextPage.disabled = currentPage >= totalPages - 1;
        pagination.classList.remove('hidden');
    } catch (err) {
        showStatus('Erreur : ' + err.message, 'error');
        movieGrid.innerHTML = '';
    }
}

async function loadGenres() {
    try {
        const { genres } = await getGenres();
        buildGenreOptions(genres);
    } catch { /* indisponible avant import */ }
}

function resetAndLoad() { currentPage = 0; loadMovies(); }

// ---- Événements ----
searchBtn.addEventListener('click', resetAndLoad);
searchInput.addEventListener('keydown', e => { if (e.key === 'Enter') resetAndLoad(); });
ratingFilter.addEventListener('change', resetAndLoad);
prevPage.addEventListener('click', () => { currentPage--; loadMovies(); });
nextPage.addEventListener('click', () => { currentPage++; loadMovies(); });

loadDataBtn.addEventListener('click', async () => {
    loadDataBtn.disabled    = true;
    loadDataBtn.textContent = 'Import en cours…';
    showStatus('Import des données Neo4j — patientez (~30 s)…', 'info');
    try {
        await triggerLoad();
        showStatus('Données importées avec succès !', 'success');
        selectedGenres.clear();
        await loadGenres();
        await loadMovies();
    } catch (err) {
        showStatus("Erreur lors de l'import : " + err.message, 'error');
    } finally {
        loadDataBtn.disabled    = false;
        loadDataBtn.textContent = 'Charger les données Neo4j';
    }
});

loadGenres();
loadMovies();
