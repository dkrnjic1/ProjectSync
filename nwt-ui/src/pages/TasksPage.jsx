import { useEffect, useState } from 'react';
import { apiRequest, normalizeList } from '../api/http.js';
import { useAuth } from '../auth/AuthContext.jsx';
import { Status } from '../components/Status.jsx';

const taskStatuses = ['TODO', 'IN_PROGRESS', 'DONE', 'BLOCKED'];

const emptyForm = {
    title: '',
    projectId: '',
    assignedUserId: '',
    deadline: '',
    status: 'TODO',
    priority: 'MEDIUM',
    description: ''
};

function formatDate(value) {
    if (!value) return 'N/A';

    const date = new Date(value);
    if (Number.isNaN(date.getTime())) return value;

    return date.toLocaleDateString();
}

export function TasksPage() {
    const { auth } = useAuth();

    const [tasks, setTasks] = useState([]);
    const [projects, setProjects] = useState([]);
    const [users, setUsers] = useState([]);

    const [form, setForm] = useState(emptyForm);

    const [loading, setLoading] = useState(false);
    const [saving, setSaving] = useState(false);

    const [error, setError] = useState('');
    const [success, setSuccess] = useState('');

    const canCreateTask = auth?.role === 'ADMIN' || auth?.role === 'LEAD';
    const canChangeStatus =
        auth?.role === 'ADMIN' || auth?.role === 'LEAD' || auth?.role === 'DEVELOPER';

    const developerUsers = users.filter((user) => user.roleName === 'DEVELOPER');

    async function loadData() {
        setLoading(true);
        setError('');

        const results = await Promise.allSettled([
            apiRequest('/api/tasks'),
            apiRequest('/api/projects'),
            apiRequest('/api/users')
        ]);

        if (results[0].status === 'fulfilled') {
            setTasks(normalizeList(results[0].value));
        } else {
            setError(results[0].reason?.message || 'Failed to load tasks.');
        }

        if (results[1].status === 'fulfilled') {
            setProjects(normalizeList(results[1].value));
        }

        if (results[2].status === 'fulfilled') {
            setUsers(normalizeList(results[2].value));
        }

        setLoading(false);
    }

    useEffect(() => {
        loadData();
    }, []);

    function updateField(event) {
        const { name, value } = event.target;

        setForm((current) => ({
            ...current,
            [name]: value
        }));
    }

    async function handleCreateTask(event) {
        event.preventDefault();

        setSaving(true);
        setError('');
        setSuccess('');

        try {
            await apiRequest('/api/tasks', {
                method: 'POST',
                body: JSON.stringify({
                    title: form.title,
                    projectId: Number(form.projectId),
                    assignedUserId: Number(form.assignedUserId),
                    deadline: form.deadline || null,
                    status: form.status,
                    description: form.description || null,
                    priority: form.priority || null
                })
            });

            setForm(emptyForm);
            setSuccess('Task created successfully. If RabbitMQ and communication-service are running, notification is created too.');
            await loadData();
        } catch (err) {
            setError(err.message || 'Failed to create task.');
        } finally {
            setSaving(false);
        }
    }

    async function handleStatusChange(taskId, status) {
        setError('');
        setSuccess('');

        try {
            await apiRequest(`/api/tasks/${taskId}/status`, {
                method: 'PATCH',
                body: JSON.stringify({
                    status
                })
            });

            setSuccess(`Task ${taskId} status changed to ${status}.`);
            await loadData();
        } catch (err) {
            setError(err.message || 'Failed to change task status.');
        }
    }

    return (
        <div>
            <div className="page-header">
                <div>
                    <h2>Tasks</h2>
                    <p>Tasks are loaded, created and updated through project-service.</p>
                </div>

                <button className="secondary-button" onClick={loadData}>
                    Refresh
                </button>
            </div>

            {error && <div className="error-box">{error}</div>}
            {success && <div className="success-box">{success}</div>}
            {loading && <div className="info-box">Loading tasks...</div>}

            <div className="grid grid-2">
                {canCreateTask && (
                    <div className="card">
                        <h3>Create task</h3>

                        <form className="form-grid" onSubmit={handleCreateTask}>
                            <div className="form-row">
                                <label>Title</label>
                                <input
                                    name="title"
                                    value={form.title}
                                    onChange={updateField}
                                    placeholder="Implement frontend page"
                                    required
                                />
                            </div>

                            <div className="form-row">
                                <label>Project</label>
                                <select
                                    name="projectId"
                                    value={form.projectId}
                                    onChange={updateField}
                                    required
                                >
                                    <option value="">Select project</option>
                                    {projects.map((project) => (
                                        <option key={project.projectId} value={project.projectId}>
                                            #{project.projectId} - {project.name}
                                        </option>
                                    ))}
                                </select>
                            </div>

                            <div className="form-row">
                                <label>Assigned developer</label>

                                {developerUsers.length > 0 ? (
                                    <select
                                        name="assignedUserId"
                                        value={form.assignedUserId}
                                        onChange={updateField}
                                        required
                                    >
                                        <option value="">Select developer</option>
                                        {developerUsers.map((user) => (
                                            <option key={user.userId} value={user.userId}>
                                                #{user.userId} - {user.fullName} ({user.email})
                                            </option>
                                        ))}
                                    </select>
                                ) : (
                                    <input
                                        name="assignedUserId"
                                        type="number"
                                        value={form.assignedUserId}
                                        onChange={updateField}
                                        placeholder="2"
                                        required
                                    />
                                )}
                            </div>

                            <div className="form-row">
                                <label>Deadline</label>
                                <input
                                    name="deadline"
                                    type="date"
                                    value={form.deadline}
                                    onChange={updateField}
                                />
                            </div>

                            <div className="form-row">
                                <label>Status</label>
                                <select name="status" value={form.status} onChange={updateField}>
                                    {taskStatuses.map((status) => (
                                        <option key={status} value={status}>
                                            {status}
                                        </option>
                                    ))}
                                </select>
                            </div>

                            <div className="form-row">
                                <label>Priority</label>
                                <select name="priority" value={form.priority} onChange={updateField}>
                                    <option value="LOW">LOW</option>
                                    <option value="MEDIUM">MEDIUM</option>
                                    <option value="HIGH">HIGH</option>
                                </select>
                            </div>

                            <div className="form-row">
                                <label>Description</label>
                                <textarea
                                    name="description"
                                    value={form.description}
                                    onChange={updateField}
                                    placeholder="Task description..."
                                />
                            </div>

                            <button className="primary-button" disabled={saving}>
                                {saving ? 'Saving...' : 'Create task'}
                            </button>
                        </form>
                    </div>
                )}

                <div className="card">
                    <h3>Demo flow</h3>
                    <p>
                        Login as LEAD or ADMIN, create task and assign it to a DEVELOPER user.
                        Backend publishes task-assignment event through RabbitMQ.
                    </p>
                    <p>
                        Then login as that DEVELOPER and open Notifications + Tasks.
                    </p>
                    <p className="small-text">
                        Demo developer user: Haris Developer, user ID 2.
                    </p>
                </div>
            </div>

            <div className="card" style={{ marginTop: 18 }}>
                <h3>Task list</h3>

                <div className="table-wrap">
                    <table className="data-table">
                        <thead>
                        <tr>
                            <th>ID</th>
                            <th>Title</th>
                            <th>Project</th>
                            <th>Assigned</th>
                            <th>Deadline</th>
                            <th>Priority</th>
                            <th>Status</th>
                            <th>Change status</th>
                        </tr>
                        </thead>

                        <tbody>
                        {tasks.map((task) => (
                            <tr key={task.taskId}>
                                <td>{task.taskId}</td>
                                <td>
                                    <strong>{task.title}</strong>
                                    <br />
                                    <span className="small-text">{task.description}</span>
                                </td>
                                <td>{task.projectId}</td>
                                <td>{task.assignedUserFullName || task.assignedUserId}</td>
                                <td>{formatDate(task.deadline)}</td>
                                <td>{task.priority || 'N/A'}</td>
                                <td>
                                    <Status value={task.status} />
                                </td>
                                <td>
                                    {canChangeStatus ? (
                                        <select
                                            value={task.status || 'TODO'}
                                            onChange={(event) => handleStatusChange(task.taskId, event.target.value)}
                                        >
                                            {taskStatuses.map((status) => (
                                                <option key={status} value={status}>
                                                    {status}
                                                </option>
                                            ))}
                                        </select>
                                    ) : (
                                        <span className="small-text">No permission</span>
                                    )}
                                </td>
                            </tr>
                        ))}

                        {tasks.length === 0 && (
                            <tr>
                                <td colSpan="8" className="empty-state">
                                    No tasks visible for this user.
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