// === Music Platform JavaScript ===

const API_BASE = '';

// Token management
function getToken() {
    return localStorage.getItem('token');
}

function setToken(token) {
    localStorage.setItem('token', token);
}

function removeToken() {
    localStorage.removeItem('token');
    localStorage.removeItem('username');
    localStorage.removeItem('email');
}

function isAuthenticated() {
    return !!getToken();
}

function getAuthHeaders() {
    const headers = { 'Content-Type': 'application/json' };
    const token = getToken();
    if (token) {
        headers['Authorization'] = 'Bearer ' + token;
    }
    return headers;
}

function getUsername() {
    return localStorage.getItem('username') || 'User';
}

function getEmail() {
    return localStorage.getItem('email') || '';
}

// API helper
async function apiFetch(url, options = {}) {
    const config = {
        headers: getAuthHeaders(),
        ...options,
    };

    if (options.body && typeof options.body === 'object' && !(options.body instanceof FormData)) {
        config.body = JSON.stringify(options.body);
    }

    if (options.body instanceof FormData) {
        delete config.headers['Content-Type'];
    }

    try {
        const response = await fetch(API_BASE + url, config);
        const data = await response.json();

        if (!response.ok) {
            throw new Error(data.message || 'Request failed');
        }

        return data;
    } catch (error) {
        if (error.message === 'Failed to fetch') {
            throw new Error('Network error. Please check your connection.');
        }
        throw error;
    }
}

// Toast notification
function showToast(message, type = 'success') {
    const container = document.getElementById('toast-container');
    if (!container) {
        const div = document.createElement('div');
        div.id = 'toast-container';
        div.className = 'toast-container';
        document.body.appendChild(div);
    }

    const toast = document.createElement('div');
    toast.className = 'toast-custom';
    toast.innerHTML = `
        <div style="display:flex;align-items:center;gap:12px">
            <span style="color:${type === 'success' ? '#1DB954' : type === 'error' ? '#E91429' : '#FFA42B'}">
                ${type === 'success' ? '✓' : type === 'error' ? '✕' : '!'}
            </span>
            <span>${message}</span>
        </div>
    `;

    document.getElementById('toast-container').appendChild(toast);

    setTimeout(() => {
        toast.style.opacity = '0';
        toast.style.transition = 'opacity 0.3s';
        setTimeout(() => toast.remove(), 300);
    }, 3000);
}

// Navigation guard
function requireAuth() {
    if (!isAuthenticated()) {
        window.location.href = '/login';
        return false;
    }
    return true;
}

// Format duration
function formatDuration(seconds) {
    const m = Math.floor(seconds / 60);
    const s = seconds % 60;
    return `${m}:${s.toString().padStart(2, '0')}`;
}

// Render song card HTML (with feedback and favorite buttons)
function renderSongCard(song) {
    return `
        <div class="song-card" data-id="${song.id}" onclick="playSong(${song.id})">
            <img src="${song.coverUrl || '/images/default-cover.svg'}" alt="${escapeHtml(song.title)}" class="song-cover">
            <div class="song-info" style="cursor:pointer">
                <div class="song-title">${escapeHtml(song.title)}</div>
                <div class="song-artist">${escapeHtml(song.artist)}</div>
            </div>
            <div class="song-meta">${song.album || ''}</div>
            <div class="song-meta" style="margin-left:16px">${song.duration || '3:30'}</div>
            <div class="song-meta" style="margin-left:16px">
                <i class="bi bi-heart"></i> ${song.likeCount || 0}
            </div>
            <div class="song-actions" onclick="event.stopPropagation()">
                <button class="fav-btn" onclick="toggleFavorite(${song.id}, this)" title="Add to favorites">
                    <i class="bi bi-heart"></i>
                </button>
                <button class="feedback-btn" data-action="like" onclick="sendFeedback(${song.id}, 'like')" title="Like">
                    <span class="fb-icon">👍</span>
                </button>
                <button class="feedback-btn" data-action="dislike" onclick="sendFeedback(${song.id}, 'dislike')" title="Dislike">
                    <span class="fb-icon">👎</span>
                </button>
            </div>
        </div>
    `;
}

// Render playlist card HTML
function renderPlaylistCard(playlist) {
    return `
        <div class="card playlist-card" onclick="viewPlaylist(${playlist.id})">
            <div class="card-body">
                <div class="playlist-cover" style="background:linear-gradient(135deg,#1DB954,#169C46);display:flex;align-items:center;justify-content:center;font-size:3rem">
                    ♪
                </div>
                <h6 class="mt-2 mb-1" style="font-weight:600">${escapeHtml(playlist.name)}</h6>
                <small class="text-secondary">${playlist.songCount || 0} tracks</small>
            </div>
        </div>
    `;
}

// HTML escape
function escapeHtml(text) {
    if (!text) return '';
    const div = document.createElement('div');
    div.textContent = text;
    return div.innerHTML;
}

// Play song (uses global Player engine)
async function playSong(songId) {
    if (!isAuthenticated()) {
        showToast('Please login to play songs', 'warning');
        return;
    }
    try {
        // Fetch full song info
        const res = await apiFetch(`/api/songs/${songId}`);
        const song = res.data;
        if (song) {
            if (typeof Player !== 'undefined' && Player.playSong) {
                Player.playSong(song);
            } else {
                showToast('Player not loaded');
            }
        }
    } catch (e) {
        console.error('Failed to play song:', e);
        showToast('Failed to load song', 'error');
    }
}

// View playlist
function viewPlaylist(id) {
    window.location.href = `/playlist/${id}`;
}

// Load songs into container
async function loadSongs(containerId, url = '/api/songs', limit = 0) {
    const container = document.getElementById(containerId);
    if (!container) return;

    try {
        const res = await apiFetch(url);
        let songs = res.data || [];

        if (limit > 0) songs = songs.slice(0, limit);

        if (songs.length === 0) {
            container.innerHTML = '<div class="text-secondary py-4 text-center">No songs found</div>';
            return;
        }

        container.innerHTML = songs.map(s => renderSongCard(s)).join('');
    } catch (e) {
        container.innerHTML = `<div class="text-danger py-4 text-center">Failed to load songs: ${e.message}</div>`;
    }
}

// === Feedback & Preference Functions ===

// Send feedback (like/dislike) for a song
async function sendFeedback(songId, action) {
    if (!isAuthenticated()) {
        showToast('Please login to give feedback', 'warning');
        return;
    }
    try {
        const res = await apiFetch(`/api/feedback/${songId}/${action}`, { method: 'POST' });
        showToast(res.data?.action === 'like' ? '❤️ Liked!' : action === 'dislike' ? 'Noted' : 'Feedback recorded');

        // Update visual feedback button state
        const container = document.querySelector(`.song-card[data-id="${songId}"]`);
        if (container) {
            const likeBtn = container.querySelector('.feedback-btn[data-action="like"]');
            const dislikeBtn = container.querySelector('.feedback-btn[data-action="dislike"]');
            if (likeBtn && dislikeBtn) {
                likeBtn.classList.toggle('liked', action === 'like');
                dislikeBtn.classList.toggle('disliked', action === 'dislike');
                if (action === 'like') dislikeBtn.classList.remove('disliked');
                if (action === 'dislike') likeBtn.classList.remove('liked');
            }
        }
        return res;
    } catch (e) {
        showToast('Failed to record feedback', 'error');
    }
}

// Toggle favorite for a song
async function toggleFavorite(songId, btn) {
    if (!isAuthenticated()) {
        showToast('Please login to add favorites', 'warning');
        return;
    }
    try {
        const icon = btn.querySelector('i');
        const isFav = icon.classList.contains('bi-heart-fill');

        if (isFav) {
            await apiFetch(`/api/favorites/${songId}`, { method: 'DELETE' });
            icon.className = 'bi bi-heart';
            btn.classList.remove('favorited');
            showToast('Removed from favorites');
        } else {
            await apiFetch(`/api/favorites/${songId}`, { method: 'POST' });
            icon.className = 'bi bi-heart-fill';
            btn.classList.add('favorited');
            showToast('Added to favorites');
        }
    } catch (e) {
        showToast('Failed: ' + e.message, 'error');
    }
}

// Render recommendation category
function renderCategorySection(category, songs) {
    // Normalize genre name for i18n key lookup (e.g. "R&B" -> "rnb")
    const i18nKey = 'genre.' + category.toLowerCase()
        .replace(/&/g, 'and')
        .replace(/[\s-]+/g, '')
        .replace(/[^a-z0-9]/g, '');
    return `
        <div class="rec-category">
            <div class="rec-category-title" data-i18n="${i18nKey}">${escapeHtml(category)}</div>
            <div class="card">
                <div class="card-body p-0">
                    ${songs.map(s => renderSongCard(s)).join('')}
                </div>
            </div>
        </div>
    `;
}

// Initialize on page load
document.addEventListener('DOMContentLoaded', function() {
    // Update UI for auth state
    const authLinks = document.getElementById('auth-links');
    const userMenu = document.getElementById('user-menu');

    if (authLinks && userMenu) {
        if (isAuthenticated()) {
            authLinks.style.display = 'none';
            userMenu.style.display = 'flex';
            const usernameEl = document.getElementById('username-display');
            if (usernameEl) usernameEl.textContent = getUsername();
        } else {
            authLinks.style.display = 'flex';
            userMenu.style.display = 'none';
        }
    }

    // Logout
    const logoutBtn = document.getElementById('logout-btn');
    if (logoutBtn) {
        logoutBtn.addEventListener('click', function(e) {
            e.preventDefault();
            removeToken();
            showToast('Logged out successfully');
            setTimeout(() => window.location.href = '/', 500);
        });
    }

    // Active nav link
    const currentPath = window.location.pathname;
    document.querySelectorAll('.nav-link').forEach(link => {
        if (link.getAttribute('href') === currentPath) {
            link.classList.add('active');
        }
    });
});
