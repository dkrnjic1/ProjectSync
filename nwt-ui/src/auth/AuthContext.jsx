// Ovdje se radi:
// login
// logout
// čuvanje tokena
// čuvanje role korisnika
// provjera da li je korisnik ulogovan

import { createContext, useContext, useMemo, useState } from 'react';
import {
    apiRequest,
    clearStoredAuth,
    getStoredAuth,
    setStoredAuth
} from '../api/http.js';

const AuthContext = createContext(null);

function getTokenFromLoginResponse(data) {
    return data?.token || data?.accessToken || data?.jwt || null;
}

function getRoleFromLoginResponse(data) {
    return data?.role || data?.userRole || data?.roles?.[0] || null;
}

function getUserIdFromLoginResponse(data) {
    return data?.userId || data?.id || data?.user?.id || null;
}

function getEmailFromLoginResponse(data, fallbackEmail) {
    return data?.email || data?.user?.email || fallbackEmail;
}

export function AuthProvider({ children }) {
    const [auth, setAuth] = useState(() => getStoredAuth());

    async function login(email, password) {
        const data = await apiRequest('/api/auth/login', {
            method: 'POST',
            body: JSON.stringify({
                email,
                password
            })
        });

        const token = getTokenFromLoginResponse(data);

        if (!token) {
            throw new Error('Login response does not contain JWT token.');
        }

        const nextAuth = {
            token,
            userId: getUserIdFromLoginResponse(data),
            email: getEmailFromLoginResponse(data, email),
            role: getRoleFromLoginResponse(data)
        };

        setStoredAuth(nextAuth);
        setAuth(nextAuth);

        return nextAuth;
    }

    async function logout() {
        try {
            if (auth?.token) {
                await apiRequest('/api/auth/logout', {
                    method: 'POST'
                });
            }
        } catch {
            // Even if backend logout fails, remove local token.
        } finally {
            clearStoredAuth();
            setAuth(null);
        }
    }

    const value = useMemo(
        () => ({
            auth,
            login,
            logout,
            isAuthenticated: Boolean(auth?.token)
        }),
        [auth]
    );

    return <AuthContext.Provider value={value}>{children}</AuthContext.Provider>;
}

export function useAuth() {
    const context = useContext(AuthContext);

    if (!context) {
        throw new Error('useAuth must be used inside AuthProvider.');
    }

    return context;
}