import { useCallback, useEffect, useState } from 'react';
import { apiRequest, normalizeList } from '../api/http.js';
import { useAuth } from '../auth/AuthContext.jsx';
import { FeedbackToast } from '../components/FeedbackToast.jsx';
import { Status } from '../components/Status.jsx';

// ─── Shared Helpers ────────────────────────────────────────────────────────────

function formatDate(value) {
    if (!value) return 'N/A';
    const date = new Date(value);
    if (Number.isNaN(date.getTime())) return value;
    return date.toLocaleDateString();
}

function todayInputValue() {
    return new Date().toISOString().slice(0, 10);
}

function isOverdue(deadline) {
    if (!deadline) return false;
    return new Date(deadline) < new Date();
}

function daysUntil(deadline) {
    if (!deadline) return null;
    const diff = new Date(deadline) - new Date();
    return Math.ceil(diff / (1000 * 60 * 60 * 24));
}

function getStartOfWeek() {
    const now = new Date();
    const day = now.getDay();
    const diff = now.getDate() - day + (day === 0 ? -6 : 1);
    const monday = new Date(now);
    monday.setDate(diff);
    monday.setHours(0, 0, 0, 0);
    return monday;
}

function getStartOfMonth() {
    const now = new Date();
    return new Date(now.getFullYear(), now.getMonth(), 1);
}

const PRIORITY_ORDER = { HIGH: 0, MEDIUM: 1, LOW: 2 };

function sortTasksByUrgency(tasks) {
    return [...tasks].sort((a, b) => {
        const aOverdue = isOverdue(a.deadline) ? 0 : 1;
        const bOverdue = isOverdue(b.deadline) ? 0 : 1;
        if (aOverdue !== bOverdue) return aOverdue - bOverdue;
        const aPriority = PRIORITY_ORDER[a.priority] ?? 99;
        const bPriority = PRIORITY_ORDER[b.priority] ?? 99;
        if (aPriority !== bPriority) return aPriority - bPriority;
        const aD = a.deadline ? new Date(a.deadline).getTime() : Infinity;
        const bD = b.deadline ? new Date(b.deadline).getTime() : Infinity;
        return aD - bD;
    });
}

function getPriorityStyle(priority) {
    switch (priority) {
        case 'HIGH':   return { background: '#fee2e2', color: '#991b1b', border: '1px solid #fecaca' };
        case 'MEDIUM': return { background: '#fef9c3', color: '#854d0e', border: '1px solid #fde68a' };
        case 'LOW':    return { background: '#dcfce7', color: '#166534', border: '1px solid #bbf7d0' };
        default:       return { background: '#f1f5f9', color: '#475569', border: '1px solid #e2e8f0' };
    }
}

// ─── Shared Sub-components ────────────────────────────────────────────────────

function StatCard({ label, value, accent, sublabel }) {
    return (
        <div className="stat-card" style={{ borderTop: `3px solid ${accent || '#e2e8f0'}` }}>
            <div className="stat-label">{label}</div>
            <div className="stat-value" style={accent ? { color: accent } : undefined}>
                {value}
            </div>
            {sublabel && (
                <div className="small-text" style={{ marginTop: 4 }}>{sublabel}</div>
            )}
        </div>
    );
}

function PriorityBadge({ priority }) {
    const style = getPriorityStyle(priority);
    return (
        <span style={{
            ...style,
            fontSize: 11, fontWeight: 700, padding: '2px 8px',
            borderRadius: 999, letterSpacing: '0.04em',
            textTransform: 'uppercase', whiteSpace: 'nowrap',
        }}>
            {priority || 'NONE'}
        </span>
    );
}

function ProgressBar({ percent }) {
    const pct = Math.min(100, Math.max(0, percent ?? 0));
    const color = pct >= 80 ? '#22c55e' : pct >= 40 ? '#3b82f6' : '#f59e0b';
    return (
        <div>
            <div style={{ display: 'flex', justifyContent: 'space-between', marginBottom: 5, fontSize: 12, color: '#64748b' }}>
                <span>Progress</span>
                <span style={{ fontWeight: 700, color: '#0f172a' }}>{Math.round(pct)}%</span>
            </div>
            <div style={{ height: 7, background: '#e2e8f0', borderRadius: 999, overflow: 'hidden' }}>
                <div style={{ height: '100%', width: `${pct}%`, background: color, borderRadius: 999, transition: 'width 0.4s ease' }} />
            </div>
        </div>
    );
}

// ══════════════════════════════════════════════════════════════════════════════
// DEVELOPER DASHBOARD
// ══════════════════════════════════════════════════════════════════════════════

function PriorityTaskQueue({ tasks, projectMap, onMarkDone, markingDone }) {
    const sorted = sortTasksByUrgency(tasks);

    if (sorted.length === 0) {
        return (
            <p className="small-text" style={{ padding: '16px 0', color: '#64748b' }}>
                🎉 No TODO tasks assigned to you right now.
            </p>
        );
    }

    return (
        <div style={{ display: 'flex', flexDirection: 'column', gap: 10 }}>
            {sorted.map(task => {
                const overdue = isOverdue(task.deadline);
                const days = daysUntil(task.deadline);
                const projectName = projectMap.get(String(task.projectId)) || `Project ${task.projectId}`;
                const isDoing = markingDone.has(task.taskId);

                return (
                    <div key={task.taskId} style={{
                        display: 'flex', alignItems: 'center', gap: 12,
                        padding: '12px 16px', borderRadius: 12, flexWrap: 'wrap',
                        border: overdue ? '1px solid #fecaca' : '1px solid #e2e8f0',
                        background: overdue ? '#fff5f5' : '#fafafa',
                    }}>
                        {overdue && (
                            <span style={{ width: 8, height: 8, borderRadius: '50%', background: '#ef4444', flexShrink: 0, boxShadow: '0 0 0 3px #fee2e2' }} />
                        )}
                        <div style={{ flex: 1, minWidth: 160 }}>
                            <div style={{ fontWeight: 600, fontSize: 14, color: '#0f172a', marginBottom: 2 }}>{task.title}</div>
                            <div className="small-text" style={{ color: '#64748b' }}>{projectName}</div>
                        </div>
                        <div style={{ textAlign: 'right', minWidth: 90 }}>
                            <div style={{ fontSize: 13, fontWeight: 600, color: overdue ? '#dc2626' : days !== null && days <= 3 ? '#d97706' : '#475569' }}>
                                {formatDate(task.deadline)}
                            </div>
                            {days !== null && (
                                <div className="small-text" style={{ color: overdue ? '#dc2626' : days <= 3 ? '#d97706' : '#94a3b8' }}>
                                    {overdue ? `${Math.abs(days)}d overdue` : days === 0 ? 'Due today' : `${days}d left`}
                                </div>
                            )}
                        </div>
                        <PriorityBadge priority={task.priority} />
                        <button
                            className="primary-button"
                            style={{ fontSize: 12, padding: '6px 14px', flexShrink: 0 }}
                            disabled={isDoing}
                            onClick={() => onMarkDone(task.taskId)}
                        >
                            {isDoing ? 'Saving...' : '✓ Mark DONE'}
                        </button>
                    </div>
                );
            })}
        </div>
    );
}

function DevProjectCards({ projects, myTasksPerProject }) {
    if (projects.length === 0) {
        return <p className="small-text" style={{ padding: '12px 0', color: '#64748b' }}>No projects assigned to you.</p>;
    }
    return (
        <div style={{ display: 'grid', gridTemplateColumns: 'repeat(auto-fill, minmax(260px, 1fr))', gap: 16 }}>
            {projects.map(project => {
                const myCount = myTasksPerProject.get(String(project.projectId)) ?? 0;
                const overdue = isOverdue(project.deadline);
                return (
                    <div key={project.projectId} className="card" style={{ padding: '18px 20px', display: 'flex', flexDirection: 'column', gap: 12 }}>
                        <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'flex-start', gap: 8 }}>
                            <div style={{ fontWeight: 700, fontSize: 15, color: '#0f172a', lineHeight: 1.3 }}>{project.name}</div>
                            <Status value={project.status} />
                        </div>
                        <ProgressBar percent={project.progressPercent} />
                        <div style={{ display: 'flex', gap: 16, fontSize: 13 }}>
                            <div><span style={{ color: '#64748b' }}>My tasks: </span><strong>{myCount}</strong></div>
                            <div>
                                <span style={{ color: overdue ? '#dc2626' : '#64748b' }}>Deadline: </span>
                                <strong style={{ color: overdue ? '#dc2626' : '#0f172a' }}>{formatDate(project.deadline)}</strong>
                            </div>
                        </div>
                    </div>
                );
            })}
        </div>
    );
}

function QuickTimeLog({ projects, userId, onSuccess, onError }) {
    const [form, setForm] = useState({ projectId: '', hours: '', description: '', workDate: todayInputValue() });
    const [invoice, setInvoice] = useState(null);
    const [loadingInvoice, setLoadingInvoice] = useState(false);
    const [saving, setSaving] = useState(false);

    useEffect(() => {
        if (!form.projectId) { setInvoice(null); return; }
        let cancelled = false;
        setLoadingInvoice(true);
        setInvoice(null);
        apiRequest(`/api/invoices/project/${form.projectId}`)
            .then(data => {
                if (cancelled) return;
                const list = Array.isArray(data) ? data : data ? [data] : [];
                const active = list.find(inv => ['SENT', 'VIEWED', 'PARTIALLY_PAID'].includes(inv.status)) || list[0] || null;
                setInvoice(active);
            })
            .catch(() => { if (!cancelled) setInvoice(null); })
            .finally(() => { if (!cancelled) setLoadingInvoice(false); });
        return () => { cancelled = true; };
    }, [form.projectId]);

    function handleChange(e) {
        const { name, value } = e.target;
        setForm(prev => ({ ...prev, [name]: value }));
    }

    async function handleSubmit(e) {
        e.preventDefault();
        if (!invoice) { onError('No active invoice found for this project.'); return; }
        setSaving(true);
        try {
            await apiRequest('/api/time-entries', {
                method: 'POST',
                body: JSON.stringify({
                    projectId: Number(form.projectId),
                    userId: Number(userId),
                    invoiceId: Number(invoice.invoiceId),
                    hours: Number(form.hours),
                    description: form.description || null,
                    workDate: form.workDate || todayInputValue(),
                }),
            });
            onSuccess(`✅ Logged ${form.hours}h to invoice #${invoice.invoiceId}`);
            setForm(prev => ({ ...prev, hours: '', description: '' }));
        } catch (err) {
            onError(err.message || 'Failed to create time entry.');
        } finally {
            setSaving(false);
        }
    }

    return (
        <form onSubmit={handleSubmit} className="form-grid">
            <div style={{ display: 'grid', gridTemplateColumns: 'repeat(auto-fill, minmax(200px, 1fr))', gap: 12, alignItems: 'end' }}>
                <div className="form-row">
                    <label>Project</label>
                    <select name="projectId" value={form.projectId} onChange={handleChange} required>
                        <option value="">Select project…</option>
                        {projects.map(p => <option key={p.projectId} value={p.projectId}>{p.name}</option>)}
                    </select>
                </div>
                <div className="form-row">
                    <label>Invoice</label>
                    <div style={{ padding: '8px 12px', borderRadius: 8, border: '1px solid #e2e8f0', background: '#f8fafc', fontSize: 13, minHeight: 38, display: 'flex', alignItems: 'center', color: loadingInvoice ? '#64748b' : invoice ? '#0f172a' : form.projectId ? '#dc2626' : '#94a3b8' }}>
                        {loadingInvoice ? 'Loading…' : invoice ? `#${invoice.invoiceId} · ${invoice.status}` : form.projectId ? 'No active invoice' : '← Pick a project'}
                    </div>
                </div>
                <div className="form-row">
                    <label>Hours</label>
                    <input name="hours" type="number" min="0.25" step="0.25" max="24" value={form.hours} onChange={handleChange} placeholder="e.g. 2.5" required />
                </div>
                <div className="form-row">
                    <label>Work date</label>
                    <input name="workDate" type="date" value={form.workDate} onChange={handleChange} required />
                </div>
                <div className="form-row" style={{ gridColumn: 'span 2' }}>
                    <label>Description (optional)</label>
                    <input name="description" type="text" value={form.description} onChange={handleChange} placeholder="What did you work on?" />
                </div>
            </div>
            <div className="button-row" style={{ marginTop: 4 }}>
                <button className="primary-button" type="submit" disabled={saving || !form.projectId || !invoice || loadingInvoice}>
                    {saving ? 'Logging…' : 'Log time'}
                </button>
                {invoice && <span className="small-text" style={{ alignSelf: 'center' }}>Logs to invoice #{invoice.invoiceId} · rate {invoice.hourlyRate ?? '?'}/hr</span>}
            </div>
        </form>
    );
}

function DeveloperDashboard({ auth }) {
    const userId = auth?.userId;

    const [projects, setProjects] = useState([]);
    const [myTasks, setMyTasks] = useState([]);
    const [timeEntries, setTimeEntries] = useState([]);
    const [loading, setLoading] = useState(true);
    const [error, setError] = useState('');
    const [success, setSuccess] = useState('');
    const [markingDone, setMarkingDone] = useState(new Set());

    const loadDashboard = useCallback(async () => {
        if (!userId) return;
        setLoading(true);
        setError('');
        const [projectsRes, tasksRes, entriesRes] = await Promise.allSettled([
            apiRequest('/api/projects?page=0&size=200&sort=projectId,asc'),
            apiRequest('/api/tasks'),
            apiRequest(`/api/time-entries/user/${userId}`),
        ]);

        const allProjects = projectsRes.status === 'fulfilled' ? normalizeList(projectsRes.value) : [];
        const allTasks    = tasksRes.status === 'fulfilled'    ? normalizeList(tasksRes.value)    : [];
        const allEntries  = entriesRes.status === 'fulfilled'  ? normalizeList(entriesRes.value)  : [];

        const assigned = allTasks.filter(t =>
            String(t.assignedUserId) === String(userId) ||
            String(t.assignedUserEmail) === auth?.email
        );

        setProjects(allProjects);
        setMyTasks(assigned);
        setTimeEntries(allEntries);

        if ([projectsRes, tasksRes, entriesRes].some(r => r.status === 'rejected')) {
            setError('Some data could not be loaded due to permissions.');
        }
        setLoading(false);
    }, [userId, auth?.email]);

    useEffect(() => { loadDashboard(); }, [loadDashboard]);

    async function handleMarkDone(taskId) {
        setMarkingDone(prev => new Set(prev).add(taskId));
        setError(''); setSuccess('');
        try {
            await apiRequest(`/api/tasks/${taskId}/status`, { method: 'PATCH', body: JSON.stringify({ status: 'DONE' }) });
            setMyTasks(prev => prev.map(t => t.taskId === taskId ? { ...t, status: 'DONE' } : t));
            setSuccess('Task marked as DONE!');
            await loadDashboard();
        } catch (err) {
            setError(err.message || 'Failed to update task.');
        } finally {
            setMarkingDone(prev => { const n = new Set(prev); n.delete(taskId); return n; });
        }
    }

    const openTasks       = myTasks.filter(t => t.status !== 'DONE');
    const overdueTasks    = openTasks.filter(t => isOverdue(t.deadline));
    const startOfMonth    = getStartOfMonth();
    const hoursThisMonth  = timeEntries
        .filter(e => new Date(e.workDate || e.date || e.createdAt) >= startOfMonth)
        .reduce((sum, e) => sum + (Number(e.hours) || 0), 0);
    const startOfWeek     = getStartOfWeek();
    const tasksDoneWeek   = myTasks.filter(t => t.status === 'DONE' && new Date(t.updatedAt || t.completedAt || 0) >= startOfWeek).length;

    const projectMap = new Map(projects.map(p => [String(p.projectId), p.name]));
    const myTasksPerProject = new Map();
    openTasks.forEach(t => {
        const k = String(t.projectId);
        myTasksPerProject.set(k, (myTasksPerProject.get(k) || 0) + 1);
    });
    const myProjects = projects.filter(p =>
        myTasksPerProject.has(String(p.projectId)) ||
        myTasks.some(t => String(t.projectId) === String(p.projectId))
    );

    return (
        <div>
            <FeedbackToast error={error} success={success} info={loading ? 'Loading…' : ''} />

            <div className="page-header">
                <div>
                    <h2>Dashboard</h2>
                    <p style={{ color: '#64748b' }}>Welcome back, <strong>{auth?.email}</strong> · Developer</p>
                </div>
                <button className="secondary-button" onClick={loadDashboard} disabled={loading}>
                    {loading ? 'Refreshing…' : '↻ Refresh'}
                </button>
            </div>

            {/* Workload strip */}
            <div style={{ display: 'grid', gridTemplateColumns: 'repeat(4, 1fr)', gap: 14, marginBottom: 20 }}>
                <StatCard label="My TODO tasks"          value={openTasks.length}             accent="#3b82f6" />
                <StatCard label="Overdue tasks"          value={overdueTasks.length}           accent={overdueTasks.length > 0 ? '#ef4444' : '#22c55e'} sublabel={overdueTasks.length > 0 ? 'Needs attention' : 'All on track'} />
                <StatCard label="Hours logged this month" value={hoursThisMonth.toFixed(1)}   accent="#8b5cf6" sublabel={`${timeEntries.length} entries total`} />
                <StatCard label="Tasks done this week"   value={tasksDoneWeek}                 accent="#22c55e" />
            </div>

            {/* Priority task queue */}
            <div className="card" style={{ marginBottom: 20 }}>
                <div className="page-header" style={{ marginBottom: 14 }}>
                    <div>
                        <h3>Priority task queue</h3>
                        <p className="small-text">Your TODO tasks — overdue first, then by priority and deadline.</p>
                    </div>
                    <span className="small-text" style={{ alignSelf: 'center' }}>{openTasks.length} todo · {overdueTasks.length} overdue</span>
                </div>
                {loading
                    ? <p className="small-text">Loading tasks…</p>
                    : <PriorityTaskQueue tasks={openTasks} projectMap={projectMap} onMarkDone={handleMarkDone} markingDone={markingDone} />
                }
            </div>

            {/* Project cards + quick time log */}
            <div style={{ display: 'grid', gridTemplateColumns: 'minmax(0, 2fr) minmax(280px, 1fr)', gap: 20, alignItems: 'start' }}>
                <div className="card">
                    <div style={{ marginBottom: 16 }}>
                        <h3>My projects</h3>
                        <p className="small-text">Progress calculated by backend: DONE tasks / total tasks.</p>
                    </div>
                    {loading ? <p className="small-text">Loading…</p> : <DevProjectCards projects={myProjects} myTasksPerProject={myTasksPerProject} />}
                </div>

                <div className="card">
                    <div style={{ marginBottom: 16 }}>
                        <h3>Quick time log</h3>
                        <p className="small-text">Select a project — the active invoice is auto-detected.</p>
                    </div>
                    <QuickTimeLog
                        projects={myProjects}
                        userId={userId}
                        onSuccess={msg => { setSuccess(msg); loadDashboard(); }}
                        onError={msg => setError(msg)}
                    />
                </div>
            </div>
        </div>
    );
}

// ══════════════════════════════════════════════════════════════════════════════
// LEAD DASHBOARD
// ══════════════════════════════════════════════════════════════════════════════

// ── Project health card ────────────────────────────────────────────────────────

function projectHealthColor(project, tasks) {
    const projectTasks = tasks.filter(t => String(t.projectId) === String(project.projectId));
    const hasOverdueTask = projectTasks.some(t => t.status !== 'DONE' && isOverdue(t.deadline));
    const days = daysUntil(project.deadline);

    if (isOverdue(project.deadline) || hasOverdueTask) return { color: '#dc2626', bg: '#fff5f5', border: '#fecaca', label: 'At risk' };
    if (days !== null && days <= 7)                     return { color: '#d97706', bg: '#fffbeb', border: '#fde68a', label: 'Due soon' };
    return                                                     { color: '#16a34a', bg: '#f0fdf4', border: '#bbf7d0', label: 'On track' };
}

function ProjectHealthCard({ project, tasks, invoiceStatus }) {
    const projectTasks = tasks.filter(t => String(t.projectId) === String(project.projectId));
    const todoCount   = projectTasks.filter(t => t.status === 'TODO').length;
    const inProgCount = projectTasks.filter(t => t.status === 'IN_PROGRESS').length;
    const doneCount   = projectTasks.filter(t => t.status === 'DONE').length;
    const overdueTasks = projectTasks.filter(t => t.status !== 'DONE' && isOverdue(t.deadline)).length;
    const health      = projectHealthColor(project, tasks);
    const days        = daysUntil(project.deadline);

    return (
        <div className="card" style={{ padding: '18px 20px', display: 'flex', flexDirection: 'column', gap: 14, border: `1px solid ${health.border}`, background: health.bg }}>
            {/* Header row */}
            <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'flex-start', gap: 8 }}>
                <div>
                    <div style={{ fontWeight: 700, fontSize: 15, color: '#0f172a', lineHeight: 1.3 }}>{project.name}</div>
                    {project.clientName && <div className="small-text" style={{ color: '#64748b', marginTop: 2 }}>{project.clientName}</div>}
                </div>
                <div style={{ dfisplay: 'flex', flexDirection: 'column', alignItems: 'flex-end', gap: 4 }}>
                    <span style={{ fontSize: 11, fontWeight: 700, padding: '2px 8px', borderRadius: 999, background: health.color + '18', color: health.color, border: `1px solid ${health.border}`, whiteSpace: 'nowrap' }}>
                        {health.label}
                    </span>
                    <Status value={project.status} />
                </div>
            </div>

            {/* Progress */}
            <ProgressBar percent={project.progressPercent} />

            {/* Task breakdown */}
            <div style={{ display: 'flex', gap: 12, fontSize: 12 }}>
                <span style={{ color: '#64748b' }}>Overdue: <strong style={{ color: overdueTasks > 0 ? '#dc2626' : '#0f172a' }}>{overdueTasks}</strong></span>
                <span style={{ color: '#64748b' }}>TODO: <strong style={{ color: '#0f172a' }}>{todoCount}</strong></span>
                <span style={{ color: '#64748b' }}>In progress: <strong style={{ color: '#0f172a' }}>{inProgCount}</strong></span>
                <span style={{ color: '#64748b' }}>Done: <strong style={{ color: '#0f172a' }}>{doneCount}</strong> \ <strong style={{ color: '#0f172a' }}>{projectTasks.length}</strong></span>
            </div>

            {/* Footer: deadline + invoice */}
            <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center', fontSize: 12, paddingTop: 6, borderTop: '1px solid ' + health.border }}>
                <div style={{ color: isOverdue(project.deadline) ? '#dc2626' : '#64748b', fontWeight: isOverdue(project.deadline) ? 700 : 400 }}>
                    {isOverdue(project.deadline)
                        ? `⚠ ${Math.abs(days)}d overdue`
                        : days !== null
                            ? days === 0 ? '⏰ Due today' : `${days}d to deadline`
                            : 'No deadline'}
                </div>
                {invoiceStatus && (
                    <span style={{ fontSize: 11, padding: '2px 8px', borderRadius: 999, background: '#f1f5f9', color: '#475569', border: '1px solid #e2e8f0' }}>
                        Invoice: {invoiceStatus}
                    </span>
                )}
            </div>
        </div>
    );
}

// ── Team workload panel ────────────────────────────────────────────────────────

function TeamWorkloadPanel({ tasks, users }) {
    // Group open tasks by assignee
    const openTasks = tasks.filter(t => t.status !== 'DONE');

    // Build per-developer summary
    const byDev = new Map();
    openTasks.forEach(t => {
        const uid = String(t.assignedUserId);
        if (!uid || uid === 'null' || uid === 'undefined') return;
        if (!byDev.has(uid)) {
            byDev.set(uid, { userId: uid, name: t.assignedUserFullName || t.assignedUserEmail || `User ${uid}`, open: 0, overdue: 0 });
        }
        const entry = byDev.get(uid);
        entry.open += 1;
        if (isOverdue(t.deadline)) entry.overdue += 1;
    });

    // Merge in user names from users list if available
    users.forEach(u => {
        const uid = String(u.userId);
        if (byDev.has(uid)) {
            byDev.get(uid).name = u.fullName || u.email || byDev.get(uid).name;
        }
    });

    const devRows = [...byDev.values()].sort((a, b) => b.overdue - a.overdue || b.open - a.open);

    if (devRows.length === 0) {
        return <p className="small-text" style={{ color: '#64748b', padding: '8px 0' }}>No assigned tasks yet.</p>;
    }

    const maxOpen = Math.max(...devRows.map(d => d.open), 1);

    function loadLabel(open) {
        if (open >= 8) return { label: 'Heavy', color: '#dc2626' };
        if (open >= 4) return { label: 'Medium', color: '#d97706' };
        return             { label: 'Light',  color: '#16a34a' };
    }

    return (
        <div style={{ display: 'flex', flexDirection: 'column', gap: 10 }}>
            {devRows.map(dev => {
                const load = loadLabel(dev.open);
                return (
                    <div key={dev.userId} style={{ display: 'flex', alignItems: 'center', gap: 12, padding: '10px 14px', borderRadius: 10, border: '1px solid #e2e8f0', background: '#fafafa' }}>
                        {/* Avatar placeholder */}
                        <div style={{ width: 34, height: 34, borderRadius: '50%', background: '#e2e8f0', display: 'flex', alignItems: 'center', justifyContent: 'center', fontWeight: 700, fontSize: 13, color: '#475569', flexShrink: 0 }}>
                            {dev.name.charAt(0).toUpperCase()}
                        </div>
                        {/* Name */}
                        <div style={{ flex: 1, minWidth: 100 }}>
                            <div style={{ fontWeight: 600, fontSize: 13, color: '#0f172a' }}>{dev.name}</div>
                            <div className="small-text" style={{ color: dev.overdue > 0 ? '#dc2626' : '#94a3b8' }}>
                                {dev.overdue > 0 ? `${dev.overdue} overdue` : 'No overdue'}
                            </div>
                        </div>
                        {/* Load bar */}
                        <div style={{ flex: 1, minWidth: 80 }}>
                            <div style={{ height: 6, background: '#e2e8f0', borderRadius: 999, overflow: 'hidden' }}>
                                <div style={{ height: '100%', width: `${(dev.open / maxOpen) * 100}%`, background: load.color, borderRadius: 999 }} />
                            </div>
                        </div>
                        {/* Open count */}
                        <div style={{ minWidth: 28, textAlign: 'right', fontWeight: 700, fontSize: 14, color: '#0f172a' }}>{dev.open}</div>
                        {/* Load badge */}
                        <span style={{ fontSize: 11, fontWeight: 700, padding: '2px 8px', borderRadius: 999, background: load.color + '18', color: load.color, border: `1px solid ${load.color}30`, whiteSpace: 'nowrap' }}>
                            {load.label}
                        </span>
                    </div>
                );
            })}
        </div>
    );
}

// ── Invoice pipeline ───────────────────────────────────────────────────────────

const PIPELINE_STAGES = ['SENT', 'VIEWED', 'PARTIALLY_PAID', 'PAID'];
const STAGE_STYLE = {
    SENT:           { color: '#2563eb', bg: '#eff6ff', border: '#bfdbfe' },
    VIEWED:         { color: '#7c3aed', bg: '#f5f3ff', border: '#ddd6fe' },
    PARTIALLY_PAID: { color: '#d97706', bg: '#fffbeb', border: '#fde68a' },
    PAID:           { color: '#16a34a', bg: '#f0fdf4', border: '#bbf7d0' },
    OVERDUE:        { color: '#dc2626', bg: '#fff5f5', border: '#fecaca' },
    CANCELLED:      { color: '#64748b', bg: '#f8fafc', border: '#e2e8f0' },
};

function InvoicePipeline({ invoices, projectMap }) {
    if (invoices.length === 0) {
        return <p className="small-text" style={{ color: '#64748b', padding: '8px 0' }}>No invoices found.</p>;
    }

    const overdueInvoices   = invoices.filter(inv => inv.status === 'OVERDUE');
    const cancelledInvoices = invoices.filter(inv => inv.status === 'CANCELLED');

    return (
        <div style={{ display: 'flex', flexDirection: 'column', gap: 16 }}>
            {/* Overdue alert row */}
            {overdueInvoices.length > 0 && (
                <div style={{ padding: '10px 14px', borderRadius: 10, border: '1px solid #fecaca', background: '#fff5f5', display: 'flex', alignItems: 'center', gap: 10 }}>
                    <span style={{ fontSize: 16 }}>⚠</span>
                    <span style={{ fontSize: 13, fontWeight: 600, color: '#dc2626' }}>
                        {overdueInvoices.length} overdue invoice{overdueInvoices.length > 1 ? 's' : ''} — {overdueInvoices.map(inv => `#${inv.invoiceId} (${projectMap.get(String(inv.projectId)) || 'Project ' + inv.projectId})`).join(', ')}
                    </span>
                </div>
            )}

            {/* Pipeline columns */}
            <div style={{ display: 'grid', gridTemplateColumns: 'repeat(4, 1fr)', gap: 12 }}>
                {PIPELINE_STAGES.map(stage => {
                    const stageInvoices = invoices.filter(inv => inv.status === stage);
                    const s = STAGE_STYLE[stage];
                    return (
                        <div key={stage} style={{ display: 'flex', flexDirection: 'column', gap: 8 }}>
                            {/* Column header */}
                            <div style={{ display: 'flex', alignItems: 'center', justifyContent: 'space-between', marginBottom: 2 }}>
                                <span style={{ fontSize: 11, fontWeight: 700, letterSpacing: '0.06em', textTransform: 'uppercase', color: s.color }}>{stage.replace('_', ' ')}</span>
                                <span style={{ fontSize: 12, fontWeight: 700, padding: '1px 7px', borderRadius: 999, background: s.bg, color: s.color, border: `1px solid ${s.border}` }}>{stageInvoices.length}</span>
                            </div>
                            {/* Invoice chips */}
                            {stageInvoices.length === 0 && (
                                <div style={{ padding: '10px 12px', borderRadius: 8, border: `1px dashed ${s.border}`, background: s.bg, fontSize: 12, color: '#94a3b8', textAlign: 'center' }}>
                                    None
                                </div>
                            )}
                            {stageInvoices.map(inv => {
                                const daysSinceIssue = inv.issueDate ? Math.floor((Date.now() - new Date(inv.issueDate)) / 86400000) : null;
                                const projectName = projectMap.get(String(inv.projectId)) || `Project ${inv.projectId}`;
                                const slowPay = stage === 'SENT' && daysSinceIssue !== null && daysSinceIssue > 30;
                                return (
                                    <div key={inv.invoiceId} style={{ padding: '10px 12px', borderRadius: 8, border: `1px solid ${slowPay ? '#fde68a' : s.border}`, background: slowPay ? '#fffbeb' : s.bg, display: 'flex', flexDirection: 'column', gap: 4 }}>
                                        <div style={{ fontWeight: 600, fontSize: 13, color: '#0f172a' }}>#{inv.invoiceId}</div>
                                        <div className="small-text" style={{ color: '#64748b' }}>{projectName}</div>
                                        <div style={{ fontWeight: 700, fontSize: 13, color: '#0f172a' }}>{Number(inv.totalAmount ?? 0).toFixed(2)}</div>
                                        {daysSinceIssue !== null && (
                                            <div className="small-text" style={{ color: slowPay ? '#d97706' : '#94a3b8' }}>
                                                {slowPay ? `⚠ ${daysSinceIssue}d since issue` : `${daysSinceIssue}d ago`}
                                            </div>
                                        )}
                                    </div>
                                );
                            })}
                        </div>
                    );
                })}
            </div>

            {/* Cancelled note */}
            {cancelledInvoices.length > 0 && (
                <p className="small-text" style={{ color: '#94a3b8' }}>
                    {cancelledInvoices.length} cancelled invoice{cancelledInvoices.length > 1 ? 's' : ''} not shown above.
                </p>
            )}
        </div>
    );
}

// ── Quick create task modal ────────────────────────────────────────────────────

function QuickCreateTask({ projects, users, onSuccess, onError, onClose }) {
    const [form, setForm] = useState({ title: '', projectId: '', assignedUserId: '', priority: 'MEDIUM', deadline: '' });
    const [saving, setSaving] = useState(false);

    function handleChange(e) {
        const { name, value } = e.target;
        setForm(prev => ({ ...prev, [name]: value }));
    }

    async function handleSubmit(e) {
        e.preventDefault();
        setSaving(true);
        try {
            await apiRequest('/api/tasks', {
                method: 'POST',
                body: JSON.stringify({
                    title: form.title,
                    projectId: Number(form.projectId),
                    assignedUserId: form.assignedUserId ? Number(form.assignedUserId) : null,
                    priority: form.priority,
                    deadline: form.deadline || null,
                    status: 'OPEN',
                }),
            });
            onSuccess('Task created successfully.');
            onClose();
        } catch (err) {
            onError(err.message || 'Failed to create task.');
        } finally {
            setSaving(false);
        }
    }

    return (
        <div style={{ position: 'fixed', inset: 0, background: 'rgba(15,23,42,0.4)', zIndex: 1000, display: 'flex', alignItems: 'center', justifyContent: 'center' }}
             onClick={e => { if (e.target === e.currentTarget) onClose(); }}>
            <div className="card" style={{ width: 480, maxWidth: '95vw', padding: 28, maxHeight: '90vh', overflowY: 'auto' }}>
                <div className="page-header" style={{ marginBottom: 20 }}>
                    <h3 style={{ margin: 0 }}>Create task</h3>
                    <button className="secondary-button" style={{ padding: '4px 12px' }} onClick={onClose}>✕</button>
                </div>
                <form className="form-grid" onSubmit={handleSubmit}>
                    <div className="form-row">
                        <label>Title *</label>
                        <input name="title" value={form.title} onChange={handleChange} placeholder="Task title" required />
                    </div>
                    <div className="form-row">
                        <label>Project *</label>
                        <select name="projectId" value={form.projectId} onChange={handleChange} required>
                            <option value="">Select project…</option>
                            {projects.map(p => <option key={p.projectId} value={p.projectId}>{p.name}</option>)}
                        </select>
                    </div>
                    <div className="form-row">
                        <label>Assign to</label>
                        <select name="assignedUserId" value={form.assignedUserId} onChange={handleChange}>
                            <option value="">Unassigned</option>
                            {users.map(u => <option key={u.userId} value={u.userId}>{u.fullName || u.email}</option>)}
                        </select>
                    </div>
                    <div className="form-row">
                        <label>Priority</label>
                        <select name="priority" value={form.priority} onChange={handleChange}>
                            <option value="HIGH">HIGH</option>
                            <option value="MEDIUM">MEDIUM</option>
                            <option value="LOW">LOW</option>
                        </select>
                    </div>
                    <div className="form-row">
                        <label>Deadline</label>
                        <input name="deadline" type="date" value={form.deadline} onChange={handleChange} />
                    </div>
                    <div className="button-row" style={{ marginTop: 8 }}>
                        <button className="primary-button" disabled={saving}>{saving ? 'Creating…' : 'Create task'}</button>
                        <button className="secondary-button" type="button" onClick={onClose}>Cancel</button>
                    </div>
                </form>
            </div>
        </div>
    );
}

// ── Quick create invoice modal ─────────────────────────────────────────────────

function QuickCreateInvoice({ projects, onSuccess, onError, onClose }) {
    const [form, setForm] = useState({ projectId: '', issueDate: todayInputValue(), hourlyRate: '', extraCosts: '0' });
    const [saving, setSaving] = useState(false);

    function handleChange(e) {
        const { name, value } = e.target;
        setForm(prev => ({ ...prev, [name]: value }));
    }

    async function handleSubmit(e) {
        e.preventDefault();
        setSaving(true);
        try {
            await apiRequest('/api/invoices', {
                method: 'POST',
                body: JSON.stringify({
                    projectId: Number(form.projectId),
                    issueDate: form.issueDate || todayInputValue(),
                    hourlyRate: Number(form.hourlyRate),
                    extraCosts: Number(form.extraCosts || 0),
                }),
            });
            onSuccess('Invoice created successfully.');
            onClose();
        } catch (err) {
            onError(err.message || 'Failed to create invoice.');
        } finally {
            setSaving(false);
        }
    }

    return (
        <div style={{ position: 'fixed', inset: 0, background: 'rgba(15,23,42,0.4)', zIndex: 1000, display: 'flex', alignItems: 'center', justifyContent: 'center' }}
             onClick={e => { if (e.target === e.currentTarget) onClose(); }}>
            <div className="card" style={{ width: 420, maxWidth: '95vw', padding: 28 }}>
                <div className="page-header" style={{ marginBottom: 20 }}>
                    <h3 style={{ margin: 0 }}>Create invoice</h3>
                    <button className="secondary-button" style={{ padding: '4px 12px' }} onClick={onClose}>✕</button>
                </div>
                <form className="form-grid" onSubmit={handleSubmit}>
                    <div className="form-row">
                        <label>Project *</label>
                        <select name="projectId" value={form.projectId} onChange={handleChange} required>
                            <option value="">Select project…</option>
                            {projects.map(p => <option key={p.projectId} value={p.projectId}>{p.name}</option>)}
                        </select>
                    </div>
                    <div className="form-row">
                        <label>Issue date</label>
                        <input name="issueDate" type="date" value={form.issueDate} onChange={handleChange} required />
                    </div>
                    <div className="form-row">
                        <label>Hourly rate *</label>
                        <input name="hourlyRate" type="number" min="0.01" step="0.01" value={form.hourlyRate} onChange={handleChange} placeholder="80" required />
                    </div>
                    <div className="form-row">
                        <label>Extra costs</label>
                        <input name="extraCosts" type="number" min="0" step="0.01" value={form.extraCosts} onChange={handleChange} placeholder="0" />
                    </div>
                    <div className="button-row" style={{ marginTop: 8 }}>
                        <button className="primary-button" disabled={saving}>{saving ? 'Creating…' : 'Create invoice'}</button>
                        <button className="secondary-button" type="button" onClick={onClose}>Cancel</button>
                    </div>
                </form>
            </div>
        </div>
    );
}

// ── Lead dashboard root ────────────────────────────────────────────────────────

function LeadDashboard({ auth }) {
    const userId = auth?.userId;

    const [projects,  setProjects]  = useState([]);
    const [tasks,     setTasks]     = useState([]);
    const [invoices,  setInvoices]  = useState([]);
    const [users,     setUsers]     = useState([]);
    const [loading,   setLoading]   = useState(true);
    const [error,     setError]     = useState('');
    const [success,   setSuccess]   = useState('');

    const [modal, setModal] = useState(null); // 'task' | 'invoice' | null

    const loadDashboard = useCallback(async () => {
        setLoading(true);
        setError('');

        const [projectsRes, tasksRes, invoicesRes, usersRes] = await Promise.allSettled([
            apiRequest('/api/projects?page=0&size=200&sort=projectId,asc'),
            apiRequest('/api/tasks'),
            apiRequest('/api/invoices?page=0&size=200'),
            apiRequest('/api/users'),
        ]);

        if (projectsRes.status === 'fulfilled') setProjects(normalizeList(projectsRes.value));
        if (tasksRes.status === 'fulfilled')    setTasks(normalizeList(tasksRes.value));
        if (invoicesRes.status === 'fulfilled') setInvoices(normalizeList(invoicesRes.value));
        if (usersRes.status === 'fulfilled')    setUsers(normalizeList(usersRes.value));

        if ([projectsRes, tasksRes, invoicesRes].some(r => r.status === 'rejected')) {
            setError('Some data could not be loaded due to permissions.');
        }
        setLoading(false);
    }, []);

    useEffect(() => { loadDashboard(); }, [loadDashboard]);

    // ── Derived stats ──
    const openTasks      = tasks.filter(t => t.status !== 'DONE');
    const overdueTasks   = openTasks.filter(t => isOverdue(t.deadline));
    const pendingInvoices = invoices.filter(inv => ['SENT', 'VIEWED'].includes(inv.status));

    // Map projectId → invoice status (most recent / first found)
    const invoiceStatusByProject = new Map();
    invoices.forEach(inv => {
        const key = String(inv.projectId);
        if (!invoiceStatusByProject.has(key)) invoiceStatusByProject.set(key, inv.status);
    });

    const projectMap = new Map(projects.map(p => [String(p.projectId), p.name]));

    return (
        <div>
            <FeedbackToast error={error} success={success} info={loading ? 'Loading…' : ''} />

            {/* Modals */}
            {modal === 'task' && (
                <QuickCreateTask
                    projects={projects}
                    users={users}
                    onSuccess={msg => { setSuccess(msg); setModal(null); loadDashboard(); }}
                    onError={msg => setError(msg)}
                    onClose={() => setModal(null)}
                />
            )}
            {modal === 'invoice' && (
                <QuickCreateInvoice
                    projects={projects}
                    onSuccess={msg => { setSuccess(msg); setModal(null); loadDashboard(); }}
                    onError={msg => setError(msg)}
                    onClose={() => setModal(null)}
                />
            )}

            {/* Page header */}
            <div className="page-header">
                <div>
                    <h2>Dashboard</h2>
                    <p style={{ color: '#64748b' }}>Welcome back, <strong>{auth?.email}</strong> · Lead</p>
                </div>
                <div className="button-row">
                    <button className="primary-button" onClick={() => setModal('task')}>+ New task</button>
                    <button className="primary-button" onClick={() => setModal('invoice')}>+ New invoice</button>
                </div>
            </div>

            {/* ① Command centre strip */}
            <div style={{ display: 'grid', gridTemplateColumns: 'repeat(4, 1fr)', gap: 14, marginBottom: 20 }}>
                <StatCard label="Projects owned"      value={projects.length}          />
                <StatCard label="Open tasks"          value={openTasks.length}          />
                <StatCard
                    label="Overdue tasks"
                    value={overdueTasks.length}
                    accent={overdueTasks.length > 0 ? '#ef4444' : '#22c55e'}
                    sublabel={overdueTasks.length > 0 ? 'Needs attention' : 'All on track'}
                />
                <StatCard
                    label="Pending invoices"
                    value={pendingInvoices.length}
                    accent={pendingInvoices.length > 0 ? '#d97706' : '#22c55e'}
                    sublabel={pendingInvoices.length > 0 ? 'Awaiting client' : 'Nothing pending'}
                />
            </div>

            {/* ② Project health grid */}
            <div className="card" style={{ marginBottom: 20 }}>
                <div className="page-header" style={{ marginBottom: 16 }}>
                    <div>
                        <h3>Project health</h3>
                        <p className="small-text">Health is determined by overdue tasks and deadline proximity.</p>
                    </div>
                    <span className="small-text" style={{ alignSelf: 'center' }}>
                        {projects.filter(p => projectHealthColor(p, tasks).label === 'At risk').length} at risk ·{' '}
                        {projects.filter(p => projectHealthColor(p, tasks).label === 'Due soon').length} due soon
                    </span>
                </div>
                {loading ? (
                    <p className="small-text">Loading projects…</p>
                ) : projects.length === 0 ? (
                    <p className="small-text" style={{ color: '#64748b' }}>No projects found.</p>
                ) : (
                    <div style={{ display: 'grid', gridTemplateColumns: 'repeat(auto-fill, minmax(280px, 1fr))', gap: 16 }}>
                        {projects.map(p => (
                            <ProjectHealthCard
                                key={p.projectId}
                                project={p}
                                tasks={tasks}
                                invoiceStatus={invoiceStatusByProject.get(String(p.projectId))}
                            />
                        ))}
                    </div>
                )}
            </div>

            {/* ③ Team workload + ④ Invoice pipeline — side by side */}
            <div style={{ display: 'grid', gridTemplateColumns: 'minmax(280px, 1fr) minmax(0, 2fr)', gap: 20, alignItems: 'start', marginBottom: 20 }}>

                {/* ③ Team workload */}
                <div className="card">
                    <div style={{ marginBottom: 16 }}>
                        <h3>Team workload</h3>
                        <p className="small-text">TODO tasks per developer across all your projects.</p>
                    </div>
                    {loading
                        ? <p className="small-text">Loading…</p>
                        : <TeamWorkloadPanel tasks={tasks} users={users} />
                    }
                </div>

                {/* ④ Invoice pipeline */}
                <div className="card">
                    <div style={{ marginBottom: 16 }}>
                        <h3>Invoice pipeline</h3>
                        <p className="small-text">Status of all invoices across your projects. Chips flagged amber if SENT for &gt;30 days with no movement.</p>
                    </div>
                    {loading
                        ? <p className="small-text">Loading…</p>
                        : <InvoicePipeline invoices={invoices} projectMap={projectMap} />
                    }
                </div>
            </div>
        </div>
    );
}

// ══════════════════════════════════════════════════════════════════════════════
// ROOT — route by role
// ══════════════════════════════════════════════════════════════════════════════

export function DashboardPage() {
    const { auth } = useAuth();
    const role = auth?.role;

    if (role === 'DEVELOPER') return <DeveloperDashboard auth={auth} />;
    if (role === 'LEAD')      return <LeadDashboard auth={auth} />;

    // ADMIN / CLIENT / fallback — generic read-only overview
    return <GenericDashboard auth={auth} />;
}

// ── Generic fallback for ADMIN / CLIENT ───────────────────────────────────────

function GenericDashboard({ auth }) {
    const [data, setData]     = useState({ projects: [], tasks: [], unreadCount: 0 });
    const [loading, setLoading] = useState(true);
    const [error, setError]   = useState('');

    useEffect(() => {
        let mounted = true;
        async function load() {
            setLoading(true);
            const [pR, tR, nR] = await Promise.allSettled([
                apiRequest('/api/projects'),
                apiRequest('/api/tasks'),
                auth?.userId ? apiRequest(`/api/notifications/user/${auth.userId}/unread/count`) : Promise.resolve(0),
            ]);
            if (!mounted) return;
            setData({
                projects:    pR.status === 'fulfilled' ? normalizeList(pR.value) : [],
                tasks:       tR.status === 'fulfilled' ? normalizeList(tR.value) : [],
                unreadCount: nR.status === 'fulfilled' ? nR.value : 0,
            });
            if ([pR, tR, nR].some(r => r.status === 'rejected')) setError('Some data could not be loaded.');
            setLoading(false);
        }
        load();
        return () => { mounted = false; };
    }, [auth?.userId]);

    const doneTasks = data.tasks.filter(t => t.status === 'DONE').length;

    return (
        <div>
            <FeedbackToast error={error} info={loading ? 'Loading dashboard data…' : ''} />
            <div className="page-header">
                <div>
                    <h2>Dashboard</h2>
                    <p>Welcome, <strong>{auth?.email}</strong> · {auth?.role}</p>
                </div>
            </div>
            <div className="grid grid-3">
                <div className="stat-card"><div className="stat-label">Projects</div><div className="stat-value">{data.projects.length}</div></div>
                <div className="stat-card"><div className="stat-label">Tasks</div><div className="stat-value">{data.tasks.length}</div></div>
                <div className="stat-card"><div className="stat-label">Unread notifications</div><div className="stat-value">{data.unreadCount}</div></div>
            </div>
            <div className="grid grid-2" style={{ marginTop: 18 }}>
                <div className="card">
                    <h3>Current user</h3>
                    <p><strong>Email:</strong> {auth?.email}</p>
                    <p><strong>Role:</strong> {auth?.role}</p>
                    <p><strong>User ID:</strong> {auth?.userId}</p>
                </div>
                <div className="card">
                    <h3>Task progress</h3>
                    <p>Done tasks: <strong>{doneTasks}</strong> / {data.tasks.length}</p>
                </div>
            </div>
            <div className="card" style={{ marginTop: 18 }}>
                <div className="page-header" style={{ marginBottom: 14 }}><h3>Recent tasks</h3></div>
                <div className="table-wrap">
                    <table className="data-table">
                        <thead><tr><th>ID</th><th>Title</th><th>Assigned</th><th>Deadline</th><th>Status</th></tr></thead>
                        <tbody>
                        {data.tasks.slice(0, 5).map(task => (
                            <tr key={task.taskId}>
                                <td>{task.taskId}</td>
                                <td>{task.title}</td>
                                <td>{task.assignedUserFullName || task.assignedUserId}</td>
                                <td>{task.deadline ? new Date(task.deadline).toLocaleDateString() : 'N/A'}</td>
                                <td><Status value={task.status} /></td>
                            </tr>
                        ))}
                        {data.tasks.length === 0 && <tr><td colSpan="5" className="empty-state">No visible tasks.</td></tr>}
                        </tbody>
                    </table>
                </div>
            </div>
        </div>
    );
}