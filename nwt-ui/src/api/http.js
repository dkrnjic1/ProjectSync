// Ovaj fajl je centralni API helper. On automatski dodaje JWT token u svaki request
// 1. čuva i čita token iz localStorage
// 2. dodaje Authorization: Bearer <token> na svaki request
// 3. ako backend vrati 401, automatski izloguje korisnika

const AUTH_KEY = 'nwt_auth';

export function getStoredAuth() {
    try {
        const rawAuth = localStorage.getItem(AUTH_KEY);
        return rawAuth ? JSON.parse(rawAuth) : null;
    } catch {
        return null;
    }
}

export function setStoredAuth(auth) {
    localStorage.setItem(AUTH_KEY, JSON.stringify(auth));
}

export function clearStoredAuth() {
    localStorage.removeItem(AUTH_KEY);
}

export async function apiRequest(path, options = {}) {
    const auth = getStoredAuth();

    const headers = {
        ...(options.body ? { 'Content-Type': 'application/json' } : {}),
        ...(options.headers || {})
    };

    if (auth?.token) {
        headers.Authorization = `Bearer ${auth.token}`;
    }

    const response = await fetch(path, {
        ...options,
        headers
    });

    if (response.status === 401) {
        clearStoredAuth();
        window.location.href = '/login';
        throw new Error('Session expired or token is invalid. Please log in again.');
    }

    if (response.status === 204) {
        return null;
    }

    const text = await response.text();
    let data = null;

    if (text) {
        try {
            data = JSON.parse(text);
        } catch {
            data = text;
        }
    }

    if (!response.ok) {
        const message =
            data?.message ||
            data?.error ||
            data?.detail ||
            response.statusText ||
            'Request failed';

        throw new Error(`${response.status} ${message}`);
    }

    return data;
}

export function normalizeList(data) {
    if (!data) return [];
    if (Array.isArray(data)) return data;
    if (Array.isArray(data.content)) return data.content;
    if (Array.isArray(data.data)) return data.data;
    return [];
}

export function normalizePage(data) {
    const content = normalizeList(data);

    return {
        content,
        page: data?.number ?? data?.page ?? 0,
        totalPages: data?.totalPages ?? 1,
        totalElements: data?.totalElements ?? content.length,
        size: data?.size ?? content.length
    };
}