// useNotifications.js
//
// Central hook for real-time notifications via STOMP over SockJS.
//
// Responsibilities:
//   1. Fetch initial notification list from REST on mount
//   2. Open a STOMP/SockJS connection to communication-service
//   3. Subscribe to /user/queue/notifications for push updates
//   4. Prepend incoming notifications to the list without a page reload
//   5. Expose markAsRead / markAllAsRead that update both server and local state
//   6. Expose a toast queue that NotificationToast consumes
//   7. Clean up the STOMP connection on unmount / logout
//
// Dependencies:
//   npm install @stomp/stompjs sockjs-client
//
// Usage:
//   const {
//     notifications, unreadCount, toasts, dismissToast,
//     markAsRead, markAllAsRead, loading, error
//   } = useNotifications();

import { useCallback, useEffect, useRef, useState } from 'react';
import { Client as StompClient }                    from '@stomp/stompjs';
import SockJS                                       from 'sockjs-client';
import { useAuth }                                  from '../auth/AuthContext.jsx';
import { apiRequest, normalizeList }                from '../api/http.js';

// Change this to match your communication-service port.
// The frontend connects directly (bypasses the gateway) because WebSocket
// routing through the gateway requires extra configuration with no benefit here.
const WS_BASE_URL = 'http://localhost:8084';   // <-- adjust to your actual port

export function useNotifications() {
    const { auth } = useAuth();

    const [notifications, setNotifications] = useState([]);
    const [unreadCount,   setUnreadCount]   = useState(0);
    const [loading,       setLoading]       = useState(false);
    const [error,         setError]         = useState('');
    const [toasts,        setToasts]        = useState([]);

    const stompClientRef = useRef(null);
    const mountedRef     = useRef(true);

    // ── Compute unread count whenever notifications change ───────────────────
    useEffect(() => {
        setUnreadCount(notifications.filter(n => !n.isRead).length);
    }, [notifications]);

    // ── REST: load initial list ──────────────────────────────────────────────
    const loadNotifications = useCallback(async () => {
        if (!auth?.userId) return;

        setLoading(true);
        setError('');

        try {
            const [list, count] = await Promise.all([
                apiRequest(`/api/notifications/user/${auth.userId}`),
                apiRequest(`/api/notifications/user/${auth.userId}/unread/count`)
            ]);

            if (mountedRef.current) {
                setNotifications(normalizeList(list));
                setUnreadCount(count ?? 0);
            }
        } catch (err) {
            if (mountedRef.current) {
                setError(err.message || 'Failed to load notifications.');
            }
        } finally {
            if (mountedRef.current) setLoading(false);
        }
    }, [auth?.userId]);

    // ── Handle incoming push notification ───────────────────────────────────
    const handleIncomingNotification = useCallback((notification) => {
        if (!mountedRef.current) return;

        // Backend sends notificationId; frontend expects id
        const normalised = {
            ...notification,
            id: notification.id ?? notification.notificationId,
        };

        // Prepend to list (newest first), deduplicate
        setNotifications(prev => {
            const exists = prev.some(n => n.id === normalised.id);
            return exists ? prev : [normalised, ...prev];
        });

        // Queue a popup toast
        const toastId = `toast-${Date.now()}-${Math.random()}`;
        setToasts(prev => [
            ...prev,
            {
                id:      toastId,
                type:    normalised.type,
                message: normalised.message,
            }
        ]);
    }, []);

    // ── STOMP: connect and subscribe ─────────────────────────────────────────
    useEffect(() => {
        if (!auth?.token || !auth?.userId) return;

        mountedRef.current = true;

        const wsUrl = `${WS_BASE_URL}/ws?token=${encodeURIComponent(auth.token)}`;

        const client = new StompClient({
            webSocketFactory: () => new SockJS(wsUrl),
            reconnectDelay: 5000,

            onConnect: () => {
                console.info('[WS] Connected to notification broker');

                client.subscribe('/user/queue/notifications', (frame) => {
                    try {
                        const notification = JSON.parse(frame.body);
                        handleIncomingNotification(notification);
                        console.info('[WS] Notification has been handled')
                    } catch (e) {
                        console.warn('[WS] Failed to parse notification frame:', e);
                    }
                });
            },

            onDisconnect: () => {
                console.info('[WS] Disconnected from notification broker');
            },

            onStompError: (frame) => {
                console.error('[WS] STOMP error:', frame.headers?.message);
            },

            onWebSocketError: (event) => {
                console.error('[WS] WebSocket error:', event);
            },
        });

        client.activate();
        stompClientRef.current = client;

        return () => {
            mountedRef.current = false;
            client.deactivate();
        };
    }, [auth?.token, auth?.userId, handleIncomingNotification]);

    // ── Dismiss a toast ──────────────────────────────────────────────────────
    const dismissToast = useCallback((id) => {
        setToasts(prev => prev.filter(t => t.id !== id));
    }, []);

    // ── REST: mark single as read ────────────────────────────────────────────
    const markAsRead = useCallback(async (id) => {
        try {
            await apiRequest(`/api/notifications/mark-read/${id}`, { method: 'POST' });
            setNotifications(prev =>
                prev.map(n => n.id === id ? { ...n, isRead: true } : n)
            );
        } catch (err) {
            setError(err.message || 'Failed to mark notification as read.');
        }
    }, []);

    // ── REST: mark all as read ───────────────────────────────────────────────
    const markAllAsRead = useCallback(async () => {
        if (!auth?.userId) return;
        try {
            await apiRequest(
                `/api/notifications/user/${auth.userId}/mark-all-read`,
                { method: 'POST' }
            );
            setNotifications(prev => prev.map(n => ({ ...n, isRead: true })));
            setUnreadCount(0);
        } catch (err) {
            setError(err.message || 'Failed to mark all notifications as read.');
        }
    }, [auth?.userId]);

    // Load initial data
    useEffect(() => {
        loadNotifications();
        return () => { mountedRef.current = false; };
    }, [loadNotifications]);

    return {
        notifications,
        unreadCount,
        toasts,
        dismissToast,
        markAsRead,
        markAllAsRead,
        loadNotifications,
        loading,
        error,
    };
}