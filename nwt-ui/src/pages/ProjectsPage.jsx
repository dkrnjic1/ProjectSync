import { useEffect, useMemo, useState } from 'react';
import { apiRequest, normalizeList } from '../api/http.js';
import { useAuth } from '../auth/AuthContext.jsx';
import { FeedbackToast } from '../components/FeedbackToast.jsx';
import { Status } from '../components/Status.jsx';

function todayInputValue() {
    return new Date().toISOString().slice(0, 10);
}

function createEmptyForm() {
    return {
        name: '',
        clientId: '',
        budget: '',
        description: '',
        deadline: todayInputValue()
    };
}

function formatDate(value) {
    if (!value) return 'N/A';

    const date = new Date(value);
    if (Number.isNaN(date.getTime())) return value;

    return date.toLocaleDateString();
}

export function ProjectsPage() {
    const { auth } = useAuth();

    const [projects, setProjects] = useState([]);
    const [users, setUsers] = useState([]);
    const [form, setForm] = useState(() => createEmptyForm());

    const [loading, setLoading] = useState(false);
    const [saving, setSaving] = useState(false);

    const [error, setError] = useState('');
    const [success, setSuccess] = useState('');

    const canCreateProject = auth?.role === 'ADMIN' || auth?.role === 'LEAD';

    const userById = useMemo(() => {
        const map = new Map();

        users.forEach((user) => {
            map.set(String(user.userId), user);
        });

        return map;
    }, [users]);

    const clientUsers = useMemo(
        () => users.filter((user) => user.roleName === 'CLIENT'),
        [users]
    );

    function userLabel(userId, fallback) {
        if (fallback) return fallback;
        if (!userId && userId !== 0) return 'N/A';

        const user = userById.get(String(userId));
        return user?.fullName || user?.email || `User ${userId}`;
    }

    async function loadProjects() {
        setLoading(true);
        setError('');

        try {
            const path =
                auth?.role === 'CLIENT'
                    ? `/api/projects/client/${auth.userId}`
                    : '/api/projects?page=0&size=1000&sort=projectId,asc';

            const data = await apiRequest(path);
            setProjects(normalizeList(data));
        } catch (err) {
            setError(err.message || 'Failed to load projects.');
        } finally {
            setLoading(false);
        }
    }

    async function loadUsers() {
        try {
            const data = await apiRequest('/api/users');
            setUsers(normalizeList(data));
        } catch {
            setUsers([]);
        }
    }

    async function loadData() {
        await Promise.allSettled([loadProjects(), loadUsers()]);
    }

    useEffect(() => {
        loadData();
    }, [auth?.role, auth?.userId]);

    function updateField(event) {
        const { name, value } = event.target;

        setForm((current) => ({
            ...current,
            [name]: value
        }));
    }

    async function handleCreateProject(event) {
        event.preventDefault();

        setSaving(true);
        setError('');
        setSuccess('');

        try {
            await apiRequest('/api/projects', {
                method: 'POST',
                body: JSON.stringify({
                    name: form.name,
                    clientId: Number(form.clientId),
                    ownerUserId: Number(auth.userId),
                    budget: Number(form.budget),
                    description: form.description || null,
                    deadline: form.deadline || todayInputValue()
                })
            });

            setForm(createEmptyForm());
            setSuccess('Project created successfully.');
            await loadProjects();
        } catch (err) {
            setError(err.message || 'Failed to create project.');
        } finally {
            setSaving(false);
        }
    }

    return (
        <div>
            <FeedbackToast error={error} success={success} info={saving ? 'Saving changes...' : ''} />

            <div className="page-header">
                <div>
                    <h2>Projects</h2>
                    <p>Projects are loaded from project-service through the API Gateway.</p>
                </div>

                <button className="secondary-button" onClick={loadData}>
                    Refresh
                </button>
            </div>

            {loading && <div className="info-box">Loading projects...</div>}

            <div className="grid grid-2">
                {canCreateProject && (
                    <div className="card">
                        <h3>Create project</h3>

                        <form className="form-grid" onSubmit={handleCreateProject}>
                            <div className="form-row">
                                <label>Name</label>
                                <input
                                    name="name"
                                    value={form.name}
                                    onChange={updateField}
                                    placeholder="New frontend demo project"
                                    required
                                />
                            </div>

                            <div className="form-row">
                                <label>Client</label>

                                {clientUsers.length > 0 ? (
                                    <select
                                        name="clientId"
                                        value={form.clientId}
                                        onChange={updateField}
                                        required
                                    >
                                        <option value="">Select client</option>
                                        {clientUsers.map((client) => (
                                            <option key={client.userId} value={client.userId}>
                                                {client.fullName || client.email}
                                            </option>
                                        ))}
                                    </select>
                                ) : (
                                    <input
                                        name="clientId"
                                        type="number"
                                        value={form.clientId}
                                        onChange={updateField}
                                        placeholder="Client ID"
                                        required
                                    />
                                )}
                            </div>

                            <div className="form-row">
                                <label>Budget</label>
                                <input
                                    name="budget"
                                    type="number"
                                    step="0.01"
                                    value={form.budget}
                                    onChange={updateField}
                                    placeholder="5000"
                                    required
                                />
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
                                <label>Description</label>
                                <textarea
                                    name="description"
                                    value={form.description}
                                    onChange={updateField}
                                    placeholder="Project description..."
                                />
                            </div>

                            <button className="primary-button" disabled={saving}>
                                {saving ? 'Saving...' : 'Create project'}
                            </button>
                        </form>
                    </div>
                )}

                <div className="card">
                    <h3>Role explanation</h3>
                    <p>
                        Current role: <strong>{auth?.role}</strong>
                    </p>
                    <p>
                        ADMIN and LEAD can create projects. DEVELOPER can see projects where they have assigned tasks.
                        CLIENT can see their own projects.
                    </p>
                    <p className="small-text">
                        The create form now lists clients by name instead of requiring manual client IDs.
                    </p>
                </div>
            </div>

            <div className="card" style={{ marginTop: 18 }}>
                <h3>Project list</h3>

                <div className="table-wrap">
                    <table className="data-table">
                        <thead>
                        <tr>
                            <th>ID</th>
                            <th>Name</th>
                            <th>Client</th>
                            <th>Owner</th>
                            <th>Budget</th>
                            <th>Deadline</th>
                            <th>Progress</th>
                            <th>Status</th>
                        </tr>
                        </thead>

                        <tbody>
                        {projects.map((project) => (
                            <tr key={project.projectId}>
                                <td>{project.projectId}</td>
                                <td>{project.name}</td>
                                <td>{userLabel(project.clientId, project.clientFullName)}</td>
                                <td>{userLabel(project.ownerUserId, project.ownerFullName)}</td>
                                <td>{project.budget}</td>
                                <td>{formatDate(project.deadline)}</td>
                                <td>{project.progressPercent ?? 0}%</td>
                                <td>
                                    <Status value={project.status} />
                                </td>
                            </tr>
                        ))}

                        {projects.length === 0 && (
                            <tr>
                                <td colSpan="8" className="empty-state">
                                    No projects visible for this user.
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