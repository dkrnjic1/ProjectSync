import { useEffect, useState } from 'react';
import { apiRequest, normalizeList } from '../api/http.js';
import { useAuth } from '../auth/AuthContext.jsx';
import { Status } from '../components/Status.jsx';
import { FeedbackToast } from '../components/FeedbackToast.jsx';

export function NotificationsPage() {
    const { auth } = useAuth();

    const [notifications, setNotifications] = useState([]);
    const [unreadCount, setUnreadCount] = useState(0);

    const [loading, setLoading] = useState(false);
    const [error, setError] = useState('');
    const [success, setSuccess] = useState('');

    async function loadNotifications() {
        if (!auth?.userId) return;

        setLoading(true);
        setError('');

        try {
            const [list, count] = await Promise.all([
                apiRequest(`/api/notifications/user/${auth.userId}`),
                apiRequest(`/api/notifications/user/${auth.userId}/unread/count`)
            ]);

            setNotifications(normalizeList(list));
            setUnreadCount(count);
        } catch (err) {
            setError(err.message || 'Failed to load notifications.');
        } finally {
            setLoading(false);
        }
    }

    useEffect(() => {
        loadNotifications();
    }, [auth?.userId]);

    async function markAsRead(id) {
        setError('');
        setSuccess('');

        try {
            await apiRequest(`/api/notifications/mark-read/${id}`, {
                method: 'POST'
            });

            setSuccess('Notification marked as read.');
            await loadNotifications();
        } catch (err) {
            setError(err.message || 'Failed to mark notification as read.');
        }
    }

    async function markAllAsRead() {
        setError('');
        setSuccess('');

        try {
            const result = await apiRequest(`/api/notifications/user/${auth.userId}/mark-all-read`, {
                method: 'POST'
            });

            setSuccess(`Marked as read: ${result?.updated ?? 0}`);
            await loadNotifications();
        } catch (err) {
            setError(err.message || 'Failed to mark all notifications as read.');
        }
    }

    return (
        <div>
            <FeedbackToast error={error} success={success} info={loading ? 'Loading notifications...' : ''} />
            <div className="page-header">
                <div>
                    <h2>Notifications</h2>
                    <p>Notifications prove communication-service integration and RabbitMQ task-assignment flow.</p>
                </div>

                <div className="button-row">
                    <button className="secondary-button" onClick={loadNotifications}>
                        Refresh
                    </button>

                    <button className="primary-button" onClick={markAllAsRead}>
                        Mark all as read
                    </button>
                </div>
            </div>

            {error && <div className="error-box">{error}</div>}
            {success && <div className="success-box">{success}</div>}
            {loading && <div className="info-box">Loading notifications...</div>}

            <div className="grid grid-2">
                <div className="stat-card">
                    <div className="stat-label">Unread notifications</div>
                    <div className="stat-value">{unreadCount}</div>
                </div>

                <div className="card">
                    <h3>Current recipient</h3>
                    <p>
                        <strong>User ID:</strong> {auth?.userId}
                    </p>
                    <p>
                        <strong>Email:</strong> {auth?.email}
                    </p>
                </div>
            </div>

            <div className="card" style={{ marginTop: 18 }}>
                <h3>Notification list</h3>

                <div className="table-wrap">
                    <table className="data-table">
                        <thead>
                        <tr>
                            <th>ID</th>
                            <th>Type</th>
                            <th>Project</th>
                            <th>Message</th>
                            <th>Read</th>
                            <th>Action</th>
                        </tr>
                        </thead>

                        <tbody>
                        {notifications.map((notification) => (
                            <tr key={notification.id}>
                                <td>{notification.id}</td>
                                <td>{notification.type}</td>
                                <td>
                                    {notification.projectName || notification.projectId || 'N/A'}
                                </td>
                                <td>
                                    <strong>{notification.title || 'Notification'}</strong>
                                    <br />
                                    <span>{notification.message}</span>
                                </td>
                                <td>
                                    <Status value={notification.isRead ? 'READ' : 'UNREAD'} />
                                </td>
                                <td>
                                    {!notification.isRead ? (
                                        <button
                                            className="secondary-button"
                                            onClick={() => markAsRead(notification.id)}
                                        >
                                            Mark read
                                        </button>
                                    ) : (
                                        <span className="small-text">Already read</span>
                                    )}
                                </td>
                            </tr>
                        ))}

                        {notifications.length === 0 && (
                            <tr>
                                <td colSpan="6" className="empty-state">
                                    No notifications for this user.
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