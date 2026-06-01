// NotificationsPage.jsx
//
// Updated version of the notifications page.
// Uses useNotifications() for:
//   - Initial REST load
//   - Live WebSocket push (list updates automatically when a notification arrives)
//   - markAsRead / markAllAsRead with optimistic local state update

import { useNotifications }   from '../hooks/useNotifications.js';
import { Status }             from '../components/Status.jsx';
import { FeedbackToast } from '../components/FeedbackToast.jsx';
import { useState, useEffect } from 'react';


export function NotificationsPage() {

    const [success, setSuccess] = useState('');

    const {
        notifications,
        unreadCount,
        markAsRead,
        markAllAsRead,
        loadNotifications,
        loading,
        error,
    } = useNotifications();

    useEffect(() => {
        if (!success) return;

        const timer = setTimeout(() => {
            setSuccess('');
        }, 3000);

        return () => clearTimeout(timer);
    }, [success]);

    // ── Render ──────────────────────────────────────────────────────────────
    return (
        <div>
            <FeedbackToast error={error} success={success} info={loading ? 'Loading notifications...' : ''} />
            <div className="page-header">
                <div>
                    <h2>Notifications</h2>
                    <p className="small-text" >
                        Everything that happened while you were away.
                    </p>
                </div>

                <div className="button-row">
                    <button className="primary-button" onClick={async () => {
                        await markAllAsRead();
                        setSuccess('All notifications marked as read.');
                    }}>
                        Mark all as read
                    </button>
                </div>
            </div>

            {error   && <div className="error-box">{error}</div>}
            {loading && <div className="info-box">Loading notifications…</div>}

            {/* Stats row */}
            <div className="grid grid-2">
                <div className="stat-card">
                    <div className="stat-label">Unread notifications</div>
                    <div className="stat-value">{unreadCount}</div>
                </div>

                <div className="stat-card">
                    <div className="stat-label">Total notifications</div>
                    <div className="stat-value">{notifications.length}</div>
                </div>
            </div>

            {/* Notification list */}
            <div className="card" style={{ marginTop: 18 }}>
                <h3>Notification list</h3>

                <div className="table-wrap">
                    <table className="data-table">
                        <thead>
                        <tr>
                            <th>Type</th>
                            <th>Project</th>
                            <th>Message</th>
                            <th>Status</th>
                            <th>Action</th>
                        </tr>
                        </thead>

                        <tbody>
                        {notifications.map((notification) => (
                            <tr
                                key={notification.id}
                                style={{
                                    background: notification.isRead
                                        ? 'transparent'
                                        : '#f0f7ff',
                                }}
                            >

                                <td>
                                    <NotificationTypeBadge type={notification.type} />
                                </td>

                                <td>
                                    {notification.projectName ||
                                        notification.projectId   ||
                                        'N/A'}
                                </td>

                                <td>
                                    <span>{notification.message}</span>
                                </td>

                                <td>
                                    <Status
                                        value={notification.isRead ? 'READ' : 'UNREAD'}
                                    />
                                </td>

                                <td>
                                    {!notification.isRead ? (
                                        <button
                                            className="secondary-button"
                                            onClick={async () => {
                                                await markAsRead(notification.id);
                                                setSuccess('Notification marked as read.');
                                            }}
                                        >
                                            Mark read
                                        </button>
                                    ) : (
                                        <span className="small-text">Read</span>
                                    )}
                                </td>
                            </tr>
                        ))}

                        {notifications.length === 0 && !loading && (
                            <tr>
                                <td colSpan="6" className="empty-state">
                                    No notifications yet. They will appear here
                                    automatically when received.
                                </td>
                            </tr>
                        )}
                        </tbody>
                    </table>
                </div>
            </div>
        </div>
    );
}

// ── Small helper component ────────────────────────────────────────────────────
function NotificationTypeBadge({ type }) {
    const styles = {
        TASK_ASSIGNMENT:  { background: '#dbeafe', color: '#1d4ed8' },
        COMMENT:          { background: '#cffafe', color: '#0e7490' },
        PROJECT_ACTIVITY: { background: '#ede9fe', color: '#6d28d9' },
    };

    const s = styles[type] ?? { background: '#f1f5f9', color: '#475569' };

    return (
        <span
            style={{
                display:      'inline-block',
                padding:      '4px 9px',
                borderRadius: '999px',
                fontSize:     '12px',
                fontWeight:   700,
                whiteSpace:   'nowrap',
                ...s,
            }}
        >
            {type ?? 'UNKNOWN'}
        </span>
    );
}