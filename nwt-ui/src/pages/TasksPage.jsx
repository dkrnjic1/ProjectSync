import { useEffect, useMemo, useState } from 'react';
import { apiRequest, normalizeList } from '../api/http.js';
import { useAuth } from '../auth/AuthContext.jsx';
import { FeedbackToast } from '../components/FeedbackToast.jsx';
import { Status } from '../components/Status.jsx';

const taskStatuses = ['TODO', 'IN_PROGRESS', 'DONE', 'BLOCKED'];
const PAGE_SIZE = 10;

const legacyTodoStatuses = ['TODO', 'ASSIGNED', 'ASSIGNMENT_PENDING', 'OPEN'];

function todayInputValue() {
    return new Date().toISOString().slice(0, 10);
}

function createEmptyForm() {
    return {
        title: '',
        projectId: '',
        assignedUserId: '',
        deadline: todayInputValue(),
        status: 'TODO',
        priority: 'MEDIUM',
        description: ''
    };
}

function normalizeTaskStatus(value) {
    const rawStatus = String(value || 'TODO').toUpperCase();

    if (legacyTodoStatuses.includes(rawStatus)) {
        return 'TODO';
    }

    return rawStatus;
}

function formatDate(value) {
    if (!value) return 'N/A';

    const date = new Date(value);
    if (Number.isNaN(date.getTime())) return value;

    return date.toLocaleDateString();
}

function normalizePage(data) {
    const content = normalizeList(data);

    return {
        content,
        page: data?.number ?? data?.page ?? 0,
        totalPages: data?.totalPages ?? 1,
        totalElements: data?.totalElements ?? content.length,
        size: data?.size ?? content.length
    };
}

function paginateList(list, page, size) {
    const start = page * size;
    return list.slice(start, start + size);
}

export function TasksPage() {
    const { auth } = useAuth();

    const [allTasks, setAllTasks] = useState([]);
    const [projects, setProjects] = useState([]);
    const [users, setUsers] = useState([]);

    const [form, setForm] = useState(() => createEmptyForm());
    const [projectFilter, setProjectFilter] = useState('');
    const [statusFilter, setStatusFilter] = useState('');
    const [page, setPage] = useState(0);

    const [loading, setLoading] = useState(false);
    const [saving, setSaving] = useState(false);

    const [error, setError] = useState('');
    const [success, setSuccess] = useState('');

    const canCreateTask = auth?.role === 'ADMIN' || auth?.role === 'LEAD';
    const canChangeStatus =
        auth?.role === 'ADMIN' || auth?.role === 'LEAD' || auth?.role === 'DEVELOPER';

    const developerUsers = users.filter((user) => user.roleName === 'DEVELOPER');

    const projectById = useMemo(() => {
        const map = new Map();

        projects.forEach((project) => {
            map.set(String(project.projectId), project);
        });

        return map;
    }, [projects]);

    const userById = useMemo(() => {
        const map = new Map();

        users.forEach((user) => {
            map.set(String(user.userId), user);
        });

        return map;
    }, [users]);

    const filteredTasks = useMemo(() => {
        return allTasks.filter((task) => {
            const projectMatches = projectFilter
                ? String(task.projectId) === String(projectFilter)
                : true;

            const statusMatches = statusFilter
                ? normalizeTaskStatus(task.status) === statusFilter
                : true;

            return projectMatches && statusMatches;
        });
    }, [allTasks, projectFilter, statusFilter]);

    const totalPages = Math.max(1, Math.ceil(filteredTasks.length / PAGE_SIZE));
    const safePage = Math.min(page, totalPages - 1);
    const visibleTasks = paginateList(filteredTasks, safePage, PAGE_SIZE);

    function projectLabel(projectId) {
        const project = projectById.get(String(projectId));
        return project?.name || `Project ${projectId}`;
    }

    function userLabel(userId, fallback) {
        if (fallback) return fallback;
        if (!userId && userId !== 0) return 'N/A';

        const user = userById.get(String(userId));
        return user?.fullName || user?.email || `User ${userId}`;
    }

    async function loadReferenceData() {
        const results = await Promise.allSettled([
            apiRequest('/api/projects?page=0&size=1000&sort=projectId,asc'),
            apiRequest('/api/users')
        ]);

        if (results[0].status === 'fulfilled') {
            setProjects(normalizeList(results[0].value));
        }

        if (results[1].status === 'fulfilled') {
            setUsers(normalizeList(results[1].value));
        }
    }

    async function loadTasks() {
        const data = await apiRequest('/api/tasks?page=0&size=1000&sort=taskId,asc');
        const normalized = normalizePage(data);
        setAllTasks(normalized.content);
    }

    async function loadData() {
        setLoading(true);
        setError('');

        const results = await Promise.allSettled([
            loadTasks(),
            loadReferenceData()
        ]);

        if (results[0].status === 'rejected') {
            setError(results[0].reason?.message || 'Failed to load tasks.');
        }

        setLoading(false);
    }

    useEffect(() => {
        loadData();
    }, []);

    useEffect(() => {
        if (page > totalPages - 1) {
            setPage(Math.max(0, totalPages - 1));
        }
    }, [page, totalPages]);

    function updateField(event) {
        const { name, value } = event.target;

        setForm((current) => ({
            ...current,
            [name]: value
        }));
    }

    function handleProjectFilterChange(event) {
        setProjectFilter(event.target.value);
        setPage(0);
    }

    function handleStatusFilterChange(event) {
        setStatusFilter(event.target.value);
        setPage(0);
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
                    deadline: form.deadline || todayInputValue(),
                    status: form.status || 'TODO',
                    description: form.description || null,
                    priority: form.priority || null
                })
            });

            setForm(createEmptyForm());
            setSuccess('Task created successfully. Notification will be created if RabbitMQ and communication-service are running.');
            await loadData();
            setPage(0);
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
                body: JSON.stringify({ status })
            });

            setSuccess(`Task ${taskId} status changed to ${status}.`);
            await loadData();
        } catch (err) {
            setError(err.message || 'Failed to change task status.');
        }
    }

    return (
        <div>
            <FeedbackToast error={error} success={success} info={saving ? 'Saving changes...' : ''} />

            <div className="page-header">
                <div>
                    <h2>Tasks</h2>
                    <p>Tasks are loaded, created and updated through project-service.</p>
                </div>

                <button className="secondary-button" onClick={loadData}>
                    Refresh
                </button>
            </div>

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
                                            {project.name}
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
                                                {user.fullName || user.email}
                                            </option>
                                        ))}
                                    </select>
                                ) : (
                                    <input
                                        name="assignedUserId"
                                        type="number"
                                        value={form.assignedUserId}
                                        onChange={updateField}
                                        placeholder="Developer user ID"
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
                        Status filtering now treats old ASSIGNED / ASSIGNMENT_PENDING / OPEN values as TODO.
                    </p>
                </div>
            </div>

            <div className="card" style={{ marginTop: 18 }}>
                <div className="page-header" style={{ marginBottom: 14 }}>
                    <div>
                        <h3>Task list</h3>
                        <p className="small-text">
                            Showing {visibleTasks.length} of {filteredTasks.length} visible tasks.
                        </p>
                    </div>

                    <div className="filter-row">
                        <div className="form-row filter-control">
                            <label>Project filter</label>
                            <select value={projectFilter} onChange={handleProjectFilterChange}>
                                <option value="">All projects</option>
                                {projects.map((project) => (
                                    <option key={project.projectId} value={project.projectId}>
                                        {project.name}
                                    </option>
                                ))}
                            </select>
                        </div>

                        <div className="form-row filter-control">
                            <label>Status filter</label>
                            <select value={statusFilter} onChange={handleStatusFilterChange}>
                                <option value="">All statuses</option>
                                {taskStatuses.map((status) => (
                                    <option key={status} value={status}>
                                        {status}
                                    </option>
                                ))}
                            </select>
                        </div>
                    </div>
                </div>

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
                        {visibleTasks.map((task) => {
                            const normalizedStatus = normalizeTaskStatus(task.status);

                            return (
                                <tr key={task.taskId}>
                                    <td>{task.taskId}</td>
                                    <td>
                                        <strong>{task.title}</strong>
                                        <br />
                                        <span className="small-text">{task.description}</span>
                                    </td>
                                    <td>{task.projectName || projectLabel(task.projectId)}</td>
                                    <td>{userLabel(task.assignedUserId, task.assignedUserFullName)}</td>
                                    <td>{formatDate(task.deadline)}</td>
                                    <td>{task.priority || 'N/A'}</td>
                                    <td>
                                        <Status value={normalizedStatus} />
                                    </td>
                                    <td>
                                        {canChangeStatus ? (
                                            <select
                                                value={normalizedStatus}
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
                            );
                        })}

                        {visibleTasks.length === 0 && (
                            <tr>
                                <td colSpan="8" className="empty-state">
                                    No tasks visible for this filter.
                                </td>
                            </tr>
                        )}
                        </tbody>
                    </table>
                </div>

                <div className="pagination-row">
                    <button
                        className="secondary-button"
                        type="button"
                        disabled={safePage <= 0 || loading}
                        onClick={() => setPage((current) => Math.max(0, current - 1))}
                    >
                        Previous
                    </button>

                    <span className="small-text">
                        Page {safePage + 1} / {totalPages}
                    </span>

                    <button
                        className="secondary-button"
                        type="button"
                        disabled={safePage + 1 >= totalPages || loading}
                        onClick={() => setPage((current) => Math.min(totalPages - 1, current + 1))}
                    >
                        Next
                    </button>
                </div>
            </div>
        </div>
    );
}