function getToken() {
    return localStorage.getItem('token');
}

function getUser() {
    return {
        username: localStorage.getItem('username'),
        fullName: localStorage.getItem('fullName'),
        role: localStorage.getItem('role')
    };
}

function requireLogin() {
    if (!getToken()) {
        window.location.href = 'index.html';
    }
}

function logout() {
    localStorage.clear();
    window.location.href = 'index.html';
}

async function api(path, options = {}) {
    const headers = { 'Content-Type': 'application/json' };
    const token = getToken();
    if (token) {
        headers['Authorization'] = 'Bearer ' + token;
    }

    const response = await fetch(path, { ...options, headers });

    if (response.status === 401 && path !== '/api/auth/login') {
        logout();
        throw new Error('Session expired, please log in again');
    }

    const text = await response.text();
    let data = null;
    if (text) {
        try {
            data = JSON.parse(text);
        } catch (e) {
            data = null;
        }
    }

    if (!response.ok) {
        throw new Error((data && data.message) || 'Request failed (' + response.status + ')');
    }
    return data;
}

function esc(value) {
    if (value === null || value === undefined) {
        return '';
    }
    return String(value)
        .replace(/&/g, '&amp;')
        .replace(/</g, '&lt;')
        .replace(/>/g, '&gt;')
        .replace(/"/g, '&quot;')
        .replace(/'/g, '&#39;');
}

function formatDate(value) {
    return value ? new Date(value).toLocaleString() : '';
}

function badge(status) {
    return '<span class="badge ' + esc(status) + '">' + esc(status.replace('_', ' ')) + '</span>';
}

function showMessage(id, text, isError) {
    const element = document.getElementById(id);
    element.textContent = text;
    element.className = isError ? 'error' : 'success';
}

function renderNavbar() {
    const user = getUser();
    document.getElementById('navbar').innerHTML =
        '<a href="files.html">eFileFlow</a>' +
        '<div>' + esc(user.fullName) + ' (' + esc(user.role) + ') ' +
        '<button class="secondary" id="logoutBtn">Logout</button></div>';
    document.getElementById('logoutBtn').addEventListener('click', logout);
}