import { useEffect, useMemo, useState } from 'react';
import { apiRequest, normalizeList } from '../api/http.js';
import { useAuth } from '../auth/AuthContext.jsx';
import { FeedbackToast } from '../components/FeedbackToast.jsx';
import { Status } from '../components/Status.jsx';

function todayInputValue() {
    return new Date().toISOString().slice(0, 10);
}

function currentMonthValue() {
    const now = new Date();
    const m = String(now.getMonth() + 1).padStart(2, '0');
    return `${now.getFullYear()}-${m}`;
}

function monthBounds(monthValue) {
    const [year, month] = monthValue.split('-').map(Number);
    const from = new Date(year, month - 1, 1);
    const to = new Date(year, month, 0);
    return {
        from: from.toISOString().slice(0, 10),
        to: to.toISOString().slice(0, 10),
    };
}

function formatDate(value) {
    if (!value) return 'N/A';
    const d = new Date(value);
    if (Number.isNaN(d.getTime())) return value;
    return d.toLocaleDateString();
}

function normalizeWorkDate(value) {
    if (!value) return '';
    if (typeof value === 'string' && value.length >= 10) {
        return value.slice(0, 10);
    }
    const d = new Date(value);
    return Number.isNaN(d.getTime()) ? '' : d.toISOString().slice(0, 10);
}

function pickActiveInvoice(invoices) {
    const active = invoices.find(
        (inv) => inv.status !== 'PAID' && inv.status !== 'CANCELLED'
    );
    return active || invoices[0] || null;
}

/** Monday-based ISO week key + label */
function weekMeta(dateStr) {
    const d = new Date(dateStr);
    d.setHours(0, 0, 0, 0);
    const day = d.getDay();
    const monday = new Date(d);
    monday.setDate(d.getDate() - ((day + 6) % 7));
    const sunday = new Date(monday);
    sunday.setDate(monday.getDate() + 6);
    const key = monday.toISOString().slice(0, 10);
    const label = `${formatDate(key)} – ${formatDate(sunday.toISOString().slice(0, 10))}`;
    return { key, label, monday };
}

function groupEntriesByWeek(entries) {
    const groups = new Map();
    entries.forEach((entry) => {
        const workDate = normalizeWorkDate(entry.workDate);
        const { key, label, monday } = weekMeta(workDate);
        if (!groups.has(key)) {
            groups.set(key, { key, label, monday, entries: [], totalHours: 0 });
        }
        const g = groups.get(key);
        g.entries.push({ ...entry, workDate });
        g.totalHours += Number(entry.hours) || 0;
    });
    return [...groups.values()]
        .sort((a, b) => b.monday - a.monday)
        .map((g) => ({
            ...g,
            entries: g.entries.sort((a, b) => b.workDate.localeCompare(a.workDate)),
        }));
}

export function MyTimeLogPage() {
    const { auth } = useAuth();

    const [entries, setEntries] = useState([]);
    const [projects, setProjects] = useState([]);
    const [tasks, setTasks] = useState([]);
    const [month, setMonth] = useState(currentMonthValue);

    const [logForm, setLogForm] = useState({
        projectId: '',
        hours: '',
        description: '',
        workDate: todayInputValue(),
    });
    const [logInvoice, setLogInvoice] = useState(null);

    const [editingId, setEditingId] = useState(null);
    const [editForm, setEditForm] = useState({ hours: '', description: '' });

    const [loading, setLoading] = useState(true);
    const [saving, setSaving] = useState(false);
    const [error, setError] = useState('');
    const [success, setSuccess] = useState('');

    const projectById = useMemo(() => {
        const m = new Map();
        projects.forEach((p) => m.set(String(p.projectId), p));
        return m;
    }, [projects]);

    const myProjects = useMemo(() => {
        const ids = new Set(tasks.map((t) => String(t.projectId)));
        return projects.filter((p) => ids.has(String(p.projectId)));
    }, [projects, tasks]);

    const monthEntries = useMemo(() => {
        const { from, to } = monthBounds(month);
        return entries
            .map((e) => ({ ...e, workDate: normalizeWorkDate(e.workDate) }))
            .filter((e) => e.workDate >= from && e.workDate <= to)
            .sort((a, b) => b.workDate.localeCompare(a.workDate));
    }, [entries, month]);

    const weekGroups = useMemo(
        () => groupEntriesByWeek(monthEntries),
        [monthEntries]
    );

    const monthTotalHours = useMemo(
        () => monthEntries.reduce((sum, e) => sum + (Number(e.hours) || 0), 0),
        [monthEntries]
    );

    async function loadEntries() {
        const data = await apiRequest(
            `/api/time-entries/user/${auth.userId}/paginated?page=0&size=1000&sortBy=workDate&direction=DESC`
        );
        setEntries(normalizeList(data));
    }

    async function loadData() {
        setLoading(true);
        setError('');
        const results = await Promise.allSettled([
            loadEntries(),
            apiRequest('/api/projects?page=0&size=1000'),
            apiRequest('/api/tasks?page=0&size=1000'),
        ]);
        if (results[0].status === 'rejected') {
            setError(results[0].reason?.message || 'Failed to load time entries.');
        }
        if (results[1].status === 'fulfilled') {
            setProjects(normalizeList(results[1].value));
        }
        if (results[2].status === 'fulfilled') {
            setTasks(normalizeList(results[2].value));
        }
        setLoading(false);
    }

    useEffect(() => {
        if (auth?.userId) loadData();
    }, [auth?.userId]);

    async function handleLogProjectChange(e) {
        const pid = e.target.value;
        setLogForm((f) => ({ ...f, projectId: pid }));
        setLogInvoice(null);
        if (!pid) return;
        try {
            const list = normalizeList(
                await apiRequest(`/api/invoices/project/${pid}`)
            );
            setLogInvoice(pickActiveInvoice(list));
        } catch {
            setLogInvoice(null);
        }
    }

    async function handleCreateEntry(e) {
        e.preventDefault();
        if (!logInvoice) {
            setError('No invoice found for this project.');
            return;
        }
        setSaving(true);
        setError('');
        setSuccess('');
        try {
            await apiRequest('/api/time-entries', {
                method: 'POST',
                body: JSON.stringify({
                    projectId: Number(logForm.projectId),
                    userId: Number(auth.userId),
                    invoiceId: logInvoice.invoiceId,
                    hours: Number(logForm.hours),
                    description: logForm.description || null,
                    workDate: logForm.workDate || todayInputValue(),
                }),
            });
            setSuccess(`Logged ${logForm.hours}h successfully.`);
            setLogForm((f) => ({ ...f, hours: '', description: '' }));
            await loadEntries();
        } catch (err) {
            setError(err.message || 'Failed to log time.');
        } finally {
            setSaving(false);
        }
    }

    function startEdit(entry) {
        setEditingId(entry.timeEntryId);
        setEditForm({
            hours: String(entry.hours ?? ''),
            description: entry.description || '',
        });
        setError('');
        setSuccess('');
    }

    function cancelEdit() {
        setEditingId(null);
        setEditForm({ hours: '', description: '' });
    }

    async function saveEdit(entryId) {
        setSaving(true);
        setError('');
        setSuccess('');
        try {
            await apiRequest(`/api/time-entries/${entryId}`, {
                method: 'PUT',
                body: JSON.stringify({
                    hours: Number(editForm.hours),
                    description: editForm.description || null,
                }),
            });
            setSuccess('Entry updated.');
            setEditingId(null);
            await loadEntries();
        } catch (err) {
            setError(err.message || 'Failed to update entry.');
        } finally {
            setSaving(false);
        }
    }

    async function deleteEntry(entryId) {
        if (!window.confirm('Delete this time entry?')) return;
        setSaving(true);
        setError('');
        setSuccess('');
        try {
            await apiRequest(`/api/time-entries/${entryId}`, { method: 'DELETE' });
            setSuccess('Entry deleted.');
            if (editingId === entryId) cancelEdit();
            await loadEntries();
        } catch (err) {
            setError(err.message || 'Failed to delete entry.');
        } finally {
            setSaving(false);
        }
    }

    return (
        <div>
            <FeedbackToast
                error={error}
                success={success}
                info={loading ? 'Loading…' : saving ? 'Saving…' : ''}
            />

            <div className="page-header">
                <div>
                    <h2>My time log</h2>
                    <p className="small-text">
                        Log, review, and manage your hours by week
                    </p>
                </div>
                <button
                    type="button"
                    className="secondary-button"
                    onClick={loadData}
                    disabled={loading}
                >
                    Refresh
                </button>
            </div>

            {/* Log form */}
            <div className="card" style={{ marginBottom: 18 }}>
                <h3 style={{ margin: '0 0 14px' }}>Log time</h3>
                <form className="form-grid" onSubmit={handleCreateEntry}>
                    <div className="form-row">
                        <label>Project</label>
                        <select
                            value={logForm.projectId}
                            onChange={handleLogProjectChange}
                            required
                        >
                            <option value="">Select project</option>
                            {myProjects.map((p) => (
                                <option key={p.projectId} value={p.projectId}>
                                    {p.name}
                                </option>
                            ))}
                        </select>
                    </div>

                    {logInvoice ? (
                        <div className="invoice-hint">
                            Invoice <strong>#{logInvoice.invoiceId}</strong> · Rate{' '}
                            <strong>${logInvoice.hourlyRate}/h</strong> ·{' '}
                            <Status value={logInvoice.status} />
                        </div>
                    ) : logForm.projectId ? (
                        <div className="invoice-hint invoice-hint-warn">
                            No active invoice found for this project.
                        </div>
                    ) : null}

                    <div className="grid grid-2">
                        <div className="form-row">
                            <label>Hours</label>
                            <input
                                type="number"
                                min="0.01"
                                step="0.01"
                                value={logForm.hours}
                                onChange={(e) =>
                                    setLogForm((f) => ({ ...f, hours: e.target.value }))
                                }
                                required
                            />
                        </div>
                        <div className="form-row">
                            <label>Date</label>
                            <input
                                type="date"
                                value={logForm.workDate}
                                onChange={(e) =>
                                    setLogForm((f) => ({
                                        ...f,
                                        workDate: e.target.value,
                                    }))
                                }
                            />
                        </div>
                    </div>

                    <div className="form-row">
                        <label>Description</label>
                        <input
                            value={logForm.description}
                            placeholder="What did you work on?"
                            onChange={(e) =>
                                setLogForm((f) => ({
                                    ...f,
                                    description: e.target.value,
                                }))
                            }
                        />
                    </div>

                    <button
                        type="submit"
                        className="primary-button"
                        disabled={saving || !logInvoice}
                    >
                        {saving ? 'Logging…' : 'Log time'}
                    </button>
                </form>
            </div>

            {/* Month filter + summary */}
            <div className="card">
                <div className="page-header" style={{ marginBottom: 14 }}>
                    <div>
                        <h3 style={{ margin: 0 }}>Weekly breakdown</h3>
                        <p className="small-text">
                            {monthEntries.length} entries ·{' '}
                            <strong>{monthTotalHours.toFixed(1)}h</strong> this month
                        </p>
                    </div>
                    <div className="form-row filter-control" style={{ minWidth: 180 }}>
                        <label>Month</label>
                        <input
                            type="month"
                            value={month}
                            onChange={(e) => setMonth(e.target.value)}
                        />
                    </div>
                </div>

                {loading && <div className="info-box">Loading entries…</div>}

                {!loading && weekGroups.length === 0 && (
                    <p className="empty-state">No time entries for this month.</p>
                )}

                {weekGroups.map((week) => (
                    <div key={week.key} className="week-block">
                        <div className="week-block-header">
                            <span>Week of {week.label}</span>
                            <span className="week-block-total">
                                {week.totalHours.toFixed(1)}h total
                            </span>
                        </div>

                        <div className="table-wrap">
                            <table className="data-table">
                                <thead>
                                <tr>
                                    <th>Date</th>
                                    <th>Project</th>
                                    <th>Hours</th>
                                    <th>Description</th>
                                    <th>Invoice</th>
                                    <th>Actions</th>
                                </tr>
                                </thead>
                                <tbody>
                                {week.entries.map((entry) => {
                                    const isEditing =
                                        editingId === entry.timeEntryId;
                                    return (
                                        <tr key={entry.timeEntryId}>
                                            <td>{formatDate(entry.workDate)}</td>
                                            <td>
                                                {projectById.get(
                                                        String(entry.projectId)
                                                    )?.name ??
                                                    `Project ${entry.projectId}`}
                                            </td>
                                            <td>
                                                {isEditing ? (
                                                    <input
                                                        type="number"
                                                        min="0.01"
                                                        step="0.01"
                                                        value={editForm.hours}
                                                        onChange={(e) =>
                                                            setEditForm((f) => ({
                                                                ...f,
                                                                hours: e.target.value,
                                                            }))
                                                        }
                                                        style={{ width: 80 }}
                                                    />
                                                ) : (
                                                    <strong>{entry.hours}h</strong>
                                                )}
                                            </td>
                                            <td>
                                                {isEditing ? (
                                                    <input
                                                        value={editForm.description}
                                                        onChange={(e) =>
                                                            setEditForm((f) => ({
                                                                ...f,
                                                                description:
                                                                e.target.value,
                                                            }))
                                                        }
                                                    />
                                                ) : (
                                                    entry.description || '—'
                                                )}
                                            </td>
                                            <td>#{entry.invoiceId}</td>
                                            <td>
                                                <div className="button-row">
                                                    {isEditing ? (
                                                        <>
                                                            <button
                                                                type="button"
                                                                className="primary-button task-action-btn"
                                                                disabled={saving}
                                                                onClick={() =>
                                                                    saveEdit(
                                                                        entry.timeEntryId
                                                                    )
                                                                }
                                                            >
                                                                Save
                                                            </button>
                                                            <button
                                                                type="button"
                                                                className="secondary-button task-action-btn"
                                                                onClick={cancelEdit}
                                                            >
                                                                Cancel
                                                            </button>
                                                        </>
                                                    ) : (
                                                        <>
                                                            <button
                                                                type="button"
                                                                className="secondary-button task-action-btn"
                                                                onClick={() =>
                                                                    startEdit(entry)
                                                                }
                                                            >
                                                                Edit
                                                            </button>
                                                            <button
                                                                type="button"
                                                                className="danger-button task-action-btn"
                                                                onClick={() =>
                                                                    deleteEntry(
                                                                        entry.timeEntryId
                                                                    )
                                                                }
                                                            >
                                                                Delete
                                                            </button>
                                                        </>
                                                    )}
                                                </div>
                                            </td>
                                        </tr>
                                    );
                                })}
                                <tr className="week-footer-row">
                                    <td colSpan={2}>
                                        <strong>Week total</strong>
                                    </td>
                                    <td colSpan={4}>
                                        <strong>{week.totalHours.toFixed(1)}h</strong>
                                    </td>
                                </tr>
                                </tbody>
                            </table>
                        </div>
                    </div>
                ))}
            </div>
        </div>
    );
}