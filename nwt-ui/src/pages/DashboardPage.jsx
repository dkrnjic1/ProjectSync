import { useEffect, useState } from 'react';
import { Link } from 'react-router-dom';
import { apiRequest, normalizeList } from '../api/http.js';
import { useAuth } from '../auth/AuthContext.jsx';
import { Status } from '../components/Status.jsx';
import { FeedbackToast } from '../components/FeedbackToast.jsx';

function formatDate(value) {
    if (!value) return 'N/A';

    const date = new Date(value);
    if (Number.isNaN(date.getTime())) return value;

    return date.toLocaleDateString();
}

export function DashboardPage() {
    const { auth } = useAuth();

    const [data, setData] = useState({
        projects: [],
        tasks: [],
        invoices: [],
        unreadCount: 0
    });

    const [loading, setLoading] = useState(true);
    const [error, setError] = useState('');

    useEffect(() => {
        let mounted = true;

        async function loadDashboard() {
            setLoading(true);
            setError('');

            const requests = [
                apiRequest('/api/projects'),
                apiRequest('/api/tasks'),
                apiRequest('/api/invoices'),
                auth?.userId
                    ? apiRequest(`/api/notifications/user/${auth.userId}/unread/count`)
                    : Promise.resolve(0)
            ];

            const results = await Promise.allSettled(requests);

            if (!mounted) return;

            const projects = results[0].status === 'fulfilled' ? normalizeList(results[0].value) : [];
            const tasks = results[1].status === 'fulfilled' ? normalizeList(results[1].value) : [];
            const invoices = results[2].status === 'fulfilled' ? normalizeList(results[2].value) : [];
            const unreadCount = results[3].status === 'fulfilled' ? results[3].value : 0;

            setData({
                projects,
                tasks,
                invoices,
                unreadCount
            });

            const failed = results.filter((result) => result.status === 'rejected');

            if (failed.length > 0) {
                setError('Neki podaci nisu dohvaćeni zbog role/permission pravila, ali aplikacija i dalje radi.');
            }

            setLoading(false);
        }

        loadDashboard();

        return () => {
            mounted = false;
        };
    }, [auth?.userId]);

    const doneTasks = data.tasks.filter((task) => task.status === 'DONE').length;

    return (
        <div>
            <FeedbackToast error={error} info={loading ? 'Loading dashboard data...' : ''} />
            <div className="page-header">
                <div>
                    <h2>Dashboard</h2>
                    <p>Core SPA ekran koji prikazuje podatke iz više mikroservisa preko API Gatewaya.</p>
                </div>
            </div>

            {error && <div className="info-box">{error}</div>}
            {loading && <div className="info-box">Loading dashboard data...</div>}

            <div className="grid grid-3">
                <div className="stat-card">
                    <div className="stat-label">Projects</div>
                    <div className="stat-value">{data.projects.length}</div>
                </div>

                <div className="stat-card">
                    <div className="stat-label">Tasks</div>
                    <div className="stat-value">{data.tasks.length}</div>
                </div>

                <div className="stat-card">
                    <div className="stat-label">Unread notifications</div>
                    <div className="stat-value">{data.unreadCount}</div>
                </div>
            </div>

            <div className="grid grid-2" style={{ marginTop: 18 }}>
                <div className="card">
                    <h3>Current user</h3>
                    <p>
                        <strong>Email:</strong> {auth?.email}
                    </p>
                    <p>
                        <strong>Role:</strong> {auth?.role}
                    </p>
                    <p>
                        <strong>User ID:</strong> {auth?.userId}
                    </p>
                </div>

                <div className="card">
                    <h3>Task progress</h3>
                    <p>
                        Done tasks: <strong>{doneTasks}</strong> / {data.tasks.length}
                    </p>
                    <p>
                        This proves that React renders presentation logic, while backend returns only JSON data.
                    </p>
                </div>
            </div>

            <div className="card" style={{ marginTop: 18 }}>
                <div className="page-header">
                    <div>
                        <h3>Recent tasks</h3>
                        <p>Tasks loaded from `/api/tasks`.</p>
                    </div>

                    <Link className="secondary-button" to="/tasks">
                        Open Tasks
                    </Link>
                </div>

                <div className="table-wrap">
                    <table className="data-table">
                        <thead>
                        <tr>
                            <th>ID</th>
                            <th>Title</th>
                            <th>Assigned user</th>
                            <th>Deadline</th>
                            <th>Status</th>
                        </tr>
                        </thead>

                        <tbody>
                        {data.tasks.slice(0, 5).map((task) => (
                            <tr key={task.taskId}>
                                <td>{task.taskId}</td>
                                <td>{task.title}</td>
                                <td>{task.assignedUserFullName || task.assignedUserId}</td>
                                <td>{formatDate(task.deadline)}</td>
                                <td>
                                    <Status value={task.status} />
                                </td>
                            </tr>
                        ))}

                        {data.tasks.length === 0 && (
                            <tr>
                                <td colSpan="5" className="empty-state">
                                    No visible tasks for this user.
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