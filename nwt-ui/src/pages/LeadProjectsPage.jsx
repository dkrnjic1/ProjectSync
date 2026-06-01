import { useCallback, useEffect, useMemo, useState } from 'react';
import { Link } from 'react-router-dom';
import { apiRequest, normalizeList } from '../api/http.js';
import { useAuth } from '../auth/AuthContext.jsx';
import { FeedbackToast } from '../components/FeedbackToast.jsx';
import { Status } from '../components/Status.jsx';

// ─── Task status helpers ─────────────────────────────────────────────────────

const LEGACY_TODO = ['TODO', 'ASSIGNED', 'ASSIGNMENT_PENDING'];

function todayInputValue() {
    return new Date().toISOString().slice(0, 10);
}

function formatDate(value) {
    if (!value) return 'N/A';
    const d = new Date(value);
    if (Number.isNaN(d.getTime())) return value;
    return d.toLocaleDateString();
}

function formatDateTime(value) {
    if (!value) return '';
    const d = new Date(value);
    if (Number.isNaN(d.getTime())) return String(value);
    return d.toLocaleString();
}

function daysUntil(deadline) {
    if (!deadline) return null;
    const diff =
        new Date(deadline).setHours(0, 0, 0, 0) - new Date().setHours(0, 0, 0, 0);
    return Math.ceil(diff / 86400000);
}

/** Exact status — OPEN and TODO are never merged */
function canonicalStatus(status) {
    const raw = String(status || '').toUpperCase();
    if (raw === 'OPEN') return 'OPEN';
    if (raw === 'IN_PROGRESS') return 'IN_PROGRESS';
    if (raw === 'DONE') return 'DONE';
    if (raw === 'BLOCKED') return 'BLOCKED';
    if (LEGACY_TODO.includes(raw)) return 'TODO';
    return 'TODO';
}

function isPanelStatus(status) {
    const c = canonicalStatus(status);
    return c === 'OPEN' || c === 'TODO' || c === 'IN_PROGRESS';
}

function isOverdue(deadline) {
    if (!deadline) return false;
    return new Date(deadline) < new Date();
}

const URGENT_DEADLINE_DAYS = 3;
const MAX_URGENT_PER_COLUMN = 5;

function isOverdueTask(task) {
    if (canonicalStatus(task.status) === 'DONE') return false;
    const days = daysUntil(task.deadline);
    return days !== null && days < 0;
}

function sortByUrgency(a, b) {
    const po = { HIGH: 0, MEDIUM: 1, LOW: 2 };
    const aOver = isOverdueTask(a) ? 0 : 1;
    const bOver = isOverdueTask(b) ? 0 : 1;
    if (aOver !== bOver) return aOver - bOver;
    const ap = po[a.priority] ?? 1;
    const bp = po[b.priority] ?? 1;
    if (ap !== bp) return ap - bp;
    return (new Date(a.deadline) - new Date(b.deadline)) || 0;
}

function filterTasksForPanel(allTasks) {
    const open = allTasks.filter((t) => canonicalStatus(t.status) === 'OPEN');

    const urgentTodoInProgress = allTasks
        .filter((t) => {
            const c = canonicalStatus(t.status);
            if (c !== 'TODO' && c !== 'IN_PROGRESS') return false;
            const days = daysUntil(t.deadline);
            if (isOverdueTask(t)) return true;
            if (days !== null && days <= URGENT_DEADLINE_DAYS) return true;
            if (c === 'TODO' && t.priority === 'HIGH') return true;
            return false;
        })
        .sort(sortByUrgency);

    const todo = urgentTodoInProgress
        .filter((t) => canonicalStatus(t.status) === 'TODO')
        .slice(0, MAX_URGENT_PER_COLUMN);

    const inProgress = urgentTodoInProgress
        .filter((t) => canonicalStatus(t.status) === 'IN_PROGRESS')
        .slice(0, MAX_URGENT_PER_COLUMN);

    return {
        open: open.sort(sortByUrgency),
        todo,
        inProgress,
        totalActive: allTasks.filter((t) => isPanelStatus(t.status)).length,
        openAllCount: open.length,
        todoAllCount: allTasks.filter((t) => canonicalStatus(t.status) === 'TODO').length,
        inProgressAllCount: allTasks.filter(
            (t) => canonicalStatus(t.status) === 'IN_PROGRESS'
        ).length,
    };
}

function deadlineAlert(deadline) {
    const days = daysUntil(deadline);
    if (days === null) return null;
    if (days < 0) {
        return {
            type: 'overdue',
            message: `Project deadline passed — ${Math.abs(days)} day${Math.abs(days) === 1 ? '' : 's'} overdue`,
        };
    }
    if (days <= 14) {
        return {
            type: 'warning',
            message:
                days === 0
                    ? 'Project deadline is today'
                    : `Project deadline in ${days} day${days === 1 ? '' : 's'}`,
        };
    }
    return null;
}

function getPriorityStyle(priority) {
    switch (priority) {
        case 'HIGH':
            return { background: '#fee2e2', color: '#991b1b', border: '1px solid #fecaca' };
        case 'MEDIUM':
            return { background: '#fef9c3', color: '#854d0e', border: '1px solid #fde68a' };
        default:
            return { background: '#f1f5f9', color: '#475569', border: '1px solid #e2e8f0' };
    }
}

// ─── Small UI ────────────────────────────────────────────────────────────────

function PriorityBadge({ priority }) {
    const style = getPriorityStyle(priority);
    return (
        <span
            style={{
                ...style,
                fontSize: 10,
                fontWeight: 700,
                padding: '2px 7px',
                borderRadius: 999,
                textTransform: 'uppercase',
            }}
        >
            {priority || 'MED'}
        </span>
    );
}

function ProgressBar({ percent }) {
    const pct = Math.min(100, Math.max(0, percent ?? 0));
    const color = pct >= 80 ? '#22c55e' : pct >= 40 ? '#3b82f6' : '#f59e0b';
    return (
        <div className="progress-track">
            <div className="progress-fill" style={{ width: `${pct}%`, background: color }} />
        </div>
    );
}

function ModalShell({ title, subtitle, onClose, children, wide }) {
    return (
        <div
            className="modal-overlay"
            onClick={(e) => e.target === e.currentTarget && onClose()}
            role="presentation"
        >
            <div className={`card modal-panel ${wide ? 'modal-panel-wide' : ''}`}>
                <div className="page-header" style={{ marginBottom: 16 }}>
                    <div>
                        <h3 style={{ margin: 0 }}>{title}</h3>
                        {subtitle && (
                            <p className="small-text" style={{ margin: '4px 0 0' }}>
                                {subtitle}
                            </p>
                        )}
                    </div>
                    <button type="button" className="secondary-button" onClick={onClose}>
                        Close
                    </button>
                </div>
                {children}
            </div>
        </div>
    );
}

// ─── Project updates (communication-service) ─────────────────────────────────

function ProjectUpdatesPanel({ projectId, auth }) {
    const [comments, setComments] = useState([]);
    const [loading, setLoading] = useState(false);
    const [saving, setSaving] = useState(false);
    const [text, setText] = useState('');
    const [error, setError] = useState('');

    const UPDATES_PER_PAGE = 5;


    const loadComments = useCallback(async () => {
        if (!projectId) return;
        setLoading(true);
        setError('');
        try {
            const data = await apiRequest(
                `/api/comments/project/${projectId}/enriched`
            );
            const list = normalizeList(data);
            list.sort(
                (a, b) =>
                    new Date(b.createdAt || 0).getTime() -
                    new Date(a.createdAt || 0).getTime()
            );
            setComments(list);
        } catch (err) {
            setError(err.message || 'Failed to load project updates.');
            setComments([]);
        } finally {
            setLoading(false);
        }
    }, [projectId]);

    useEffect(() => {
        loadComments();
        console.log(comments);
    }, [loadComments]);

    async function handlePost(e) {
        e.preventDefault();
        if (!text.trim()) return;
        setSaving(true);
        setError('');
        try {
            await apiRequest('/api/comments', {
                method: 'POST',
                body: JSON.stringify({
                    projectId: Number(projectId),
                    content: text.trim(),
                    userCache: {
                        userId: Number(auth.userId),
                    },
                    createdAt: new Date().toISOString()
                }),
            });
            setText('');
            await loadComments();
        } catch (err) {
            setError(err.message || 'Failed to post update.');
        } finally {
            setSaving(false);
        }
    }

    const [page, setPage] = useState(0);

    // Sort newest first
    const sorted = useMemo(() =>
            [...comments].sort((a, b) => new Date(b.createdAt || b.timestamp || 0) - new Date(a.createdAt || a.timestamp || 0)),
        [comments]);

    const totalPages = Math.max(1, Math.ceil(sorted.length / UPDATES_PER_PAGE));
    const safePage   = Math.min(page, totalPages - 1);
    const visible    = sorted.slice(safePage * UPDATES_PER_PAGE, safePage * UPDATES_PER_PAGE + UPDATES_PER_PAGE);

    // Reset to page 0 when updates change (new comment added)
    useEffect(() => { setPage(0); }, [comments.length]);

    return (
        <div style={{ display: 'flex', flexDirection: 'column', gap: 0 }}>

            {/* Updates list */}
            {sorted.length === 0 ? (
                <p className="small-text" style={{ color: '#94a3b8', padding: '8px 0 16px' }}>
                    No updates yet. Be the first to leave a comment.
                </p>
            ) : (
                <div style={{ display: 'flex', flexDirection: 'column', gap: 10, marginBottom: 4 }}>
                    {visible.map((update, idx) => {
                        const authorName = auth.email === update.email ? 'Me' : update.userFullName || update.email || `User ${update.userId || '?'}`;
                        const timeLabel  = formatDateTime(update.createdAt || update.timestamp);

                        return (
                            <div key={update.updateId || update.id || idx} style={{ display: 'flex', gap: 10, padding: '12px 14px', borderRadius: 12, border: '1px solid #e2e8f0', background: '#fafafa' }}>
                                {/* Avatar */}
                                <div style={{ width: 34, height: 34, borderRadius: '50%', background: '#e0e7ff', display: 'flex', alignItems: 'center', justifyContent: 'center', fontWeight: 800, fontSize: 13, color: '#4338ca', flexShrink: 0, marginTop: 1 }}>
                                    {authorName.charAt(0).toUpperCase()}
                                </div>
                                {/* Body */}
                                <div style={{ flex: 1, minWidth: 0 }}>
                                    <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'baseline', gap: 8, marginBottom: 5 }}>
                                        <span style={{ fontWeight: 700, fontSize: 13, color: '#0f172a' }}>{authorName}</span>
                                        <span className="small-text" style={{ whiteSpace: 'nowrap', flexShrink: 0 }}>{timeLabel}</span>
                                    </div>
                                    <p style={{ margin: 0, fontSize: 14, color: '#334155', lineHeight: 1.55, whiteSpace: 'pre-wrap', wordBreak: 'break-word' }}>
                                        {update.content || update.text || update.comment || update.message || ''}
                                    </p>
                                </div>
                            </div>
                        );
                    })}
                </div>
            )}

            {/* Pagination — right-aligned, below the list */}
            {totalPages > 1 && (
                <div style={{ display: 'flex', justifyContent: 'flex-end', alignItems: 'center', gap: 6, paddingTop: 8, paddingBottom: 16 }}>
                    <button
                        className="secondary-button"
                        style={{ padding: '5px 12px', fontSize: 12 }}
                        disabled={safePage === 0}
                        onClick={() => setPage(p => Math.max(0, p - 1))}
                    >
                        ‹ Prev
                    </button>
                    <span className="small-text">
                        {safePage + 1} / {totalPages}
                    </span>
                    <button
                        className="secondary-button"
                        style={{ padding: '5px 12px', fontSize: 12 }}
                        disabled={safePage >= totalPages - 1}
                        onClick={() => setPage(p => Math.min(totalPages - 1, p + 1))}
                    >
                        Next ›
                    </button>
                </div>
            )}

            {/* Divider */}
            <div style={{ height: 1, background: '#e2e8f0', marginBottom: 16 }} />

            {/* Leave a comment */}
            <div>
                <div style={{ fontWeight: 700, fontSize: 13, color: '#334155', marginBottom: 8 }}>Leave a comment</div>
                <form onSubmit={handlePost} style={{ display: 'flex', flexDirection: 'column', gap: 8 }}>
                    <textarea
                        value={text}
                        onChange={e => setText(e.target.value)}
                        placeholder="Add an update, note, or decision for this project…"
                        rows={3}
                        style={{ width: '100%', border: '1px solid #cbd5e1', borderRadius: 12, padding: '10px 12px', fontSize: 14, color: '#0f172a', background: 'white', resize: 'vertical', fontFamily: 'inherit', boxSizing: 'border-box' }}
                        disabled={saving}
                    />
                    <div style={{ display: 'flex', justifyContent: 'flex-end' }}>
                        <button
                            className="primary-button"
                            type="submit"
                            style={{ fontSize: 13, padding: '8px 18px' }}
                            disabled={saving || !text.trim()}
                        >
                            {saving ? 'Posting…' : 'Post comment'}
                        </button>
                    </div>
                </form>
            </div>
        </div>
    );
}

// ─── Modals ──────────────────────────────────────────────────────────────────

function CreateProjectModal({ auth, clientUsers, onSuccess, onError, onClose }) {
    const [form, setForm] = useState({
        name: '',
        clientId: '',
        budget: '',
        description: '',
        deadline: todayInputValue(),
    });
    const [saving, setSaving] = useState(false);

    async function handleSubmit(e) {
        e.preventDefault();
        setSaving(true);
        try {
            await apiRequest('/api/projects', {
                method: 'POST',
                body: JSON.stringify({
                    name: form.name,
                    clientId: Number(form.clientId),
                    ownerUserId: Number(auth.userId),
                    budget: Number(form.budget),
                    description: form.description || null,
                    deadline: form.deadline || todayInputValue(),
                }),
            });
            onSuccess('Project created.');
            onClose();
        } catch (err) {
            onError(err.message || 'Failed to create project.');
        } finally {
            setSaving(false);
        }
    }

    return (
        <ModalShell title="Create project" onClose={onClose}>
            <form className="form-grid" onSubmit={handleSubmit}>
                <div className="form-row">
                    <label>Name</label>
                    <input
                        value={form.name}
                        onChange={(e) => setForm((f) => ({ ...f, name: e.target.value }))}
                        required
                    />
                </div>
                <div className="form-row">
                    <label>Client</label>
                    {clientUsers.length > 0 ? (
                        <select
                            value={form.clientId}
                            onChange={(e) =>
                                setForm((f) => ({ ...f, clientId: e.target.value }))
                            }
                            required
                        >
                            <option value="">Select client</option>
                            {clientUsers.map((c) => (
                                <option key={c.userId} value={c.userId}>
                                    {c.fullName || c.email}
                                </option>
                            ))}
                        </select>
                    ) : (
                        <input
                            type="number"
                            value={form.clientId}
                            onChange={(e) =>
                                setForm((f) => ({ ...f, clientId: e.target.value }))
                            }
                            placeholder="Client user ID"
                            required
                        />
                    )}
                </div>
                <div className="grid grid-2">
                    <div className="form-row">
                        <label>Budget</label>
                        <input
                            type="number"
                            step="0.01"
                            value={form.budget}
                            onChange={(e) =>
                                setForm((f) => ({ ...f, budget: e.target.value }))
                            }
                            required
                        />
                    </div>
                    <div className="form-row">
                        <label>Deadline</label>
                        <input
                            type="date"
                            value={form.deadline}
                            onChange={(e) =>
                                setForm((f) => ({ ...f, deadline: e.target.value }))
                            }
                        />
                    </div>
                </div>
                <div className="form-row">
                    <label>Description</label>
                    <textarea
                        value={form.description}
                        onChange={(e) =>
                            setForm((f) => ({ ...f, description: e.target.value }))
                        }
                        rows={2}
                    />
                </div>
                <button type="submit" className="primary-button" disabled={saving}>
                    {saving ? 'Creating…' : 'Create project'}
                </button>
            </form>
        </ModalShell>
    );
}

function AssignTaskModal({
                             projects,
                             users,
                             initialProjectId,
                             initialAssigneeId,
                             onSuccess,
                             onError,
                             onClose,
                         }) {
    const [form, setForm] = useState({
        title: '',
        projectId: String(initialProjectId || ''),
        assignedUserId: String(initialAssigneeId || ''),
        priority: 'MEDIUM',
        deadline: todayInputValue(),
        description: '',
    });
    const [saving, setSaving] = useState(false);

    const developers = useMemo(
        () => users.filter((u) => u.roleName === 'DEVELOPER'),
        [users]
    );

    function handleChange(e) {
        const { name, value } = e.target;
        setForm((prev) => ({ ...prev, [name]: value }));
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
                    assignedUserId: form.assignedUserId
                        ? Number(form.assignedUserId)
                        : null,
                    priority: form.priority,
                    deadline: form.deadline || todayInputValue(),
                    description: form.description || null,
                    status: 'TODO',
                }),
            });
            onSuccess('Task created and assigned.');
            onClose();
        } catch (err) {
            onError(err.message || 'Failed to create task.');
        } finally {
            setSaving(false);
        }
    }

    return (
        <ModalShell title="New task" subtitle="Assign a task to a developer" onClose={onClose}>
            <form className="form-grid" onSubmit={handleSubmit}>
                <div className="form-row">
                    <label>Title</label>
                    <input
                        name="title"
                        value={form.title}
                        onChange={handleChange}
                        placeholder="Task title"
                        required
                    />
                </div>
                <div className="form-row">
                    <label>Project</label>
                    <select
                        name="projectId"
                        value={form.projectId}
                        onChange={handleChange}
                        required
                    >
                        <option value="">Select project</option>
                        {projects.map((p) => (
                            <option key={p.projectId} value={p.projectId}>
                                {p.name}
                            </option>
                        ))}
                    </select>
                </div>
                <div className="form-row">
                    <label>Developer</label>
                    <select
                        name="assignedUserId"
                        value={form.assignedUserId}
                        onChange={handleChange}
                    >
                        <option value="">Unassigned</option>
                        {developers.map((u) => (
                            <option key={u.userId} value={u.userId}>
                                {u.fullName || u.email}
                            </option>
                        ))}
                    </select>
                </div>
                <div className="grid grid-2">
                    <div className="form-row">
                        <label>Priority</label>
                        <select
                            name="priority"
                            value={form.priority}
                            onChange={handleChange}
                        >
                            <option value="HIGH">HIGH</option>
                            <option value="MEDIUM">MEDIUM</option>
                            <option value="LOW">LOW</option>
                        </select>
                    </div>
                    <div className="form-row">
                        <label>Deadline</label>
                        <input
                            name="deadline"
                            type="date"
                            value={form.deadline}
                            onChange={handleChange}
                        />
                    </div>
                </div>
                <div className="form-row">
                    <label>Description</label>
                    <textarea
                        name="description"
                        value={form.description}
                        onChange={handleChange}
                        rows={2}
                    />
                </div>
                <button type="submit" className="primary-button" disabled={saving}>
                    {saving ? 'Creating…' : 'Create task'}
                </button>
            </form>
        </ModalShell>
    );
}

function createEmptyTaskDraft(assigneeId = '') {
    return {
        title: '',
        assignedUserId: assigneeId,
        priority: 'MEDIUM',
        deadline: todayInputValue(),
        description: '',
    };
}

function BatchTaskModal({ projectId, projectName, users, onSuccess, onError, onClose }) {
    const developers = useMemo(
        () => users.filter((u) => u.roleName === 'DEVELOPER'),
        [users]
    );

    const [defaultAssignee, setDefaultAssignee] = useState('');
    const [drafts, setDrafts] = useState([createEmptyTaskDraft()]);
    const [step, setStep] = useState(0);
    const [mode, setMode] = useState('edit');
    const [saving, setSaving] = useState(false);

    const current = drafts[step] ?? createEmptyTaskDraft();

    function patchCurrent(patch) {
        setDrafts((prev) =>
            prev.map((d, i) => (i === step ? { ...d, ...patch } : d))
        );
    }

    function goNext() {
        if (step < drafts.length - 1) {
            setStep((s) => s + 1);
            return;
        }
        setDrafts((prev) => [
            ...prev,
            createEmptyTaskDraft(current.assignedUserId || defaultAssignee),
        ]);
        setStep((s) => s + 1);
    }

    function goPrev() {
        if (step > 0) setStep((s) => s - 1);
    }

    function removeDraft(index) {
        setDrafts((prev) => {
            const next = prev.filter((_, i) => i !== index);
            return next.length ? next : [createEmptyTaskDraft(defaultAssignee)];
        });
        setStep((s) => Math.max(0, Math.min(s, drafts.length - 2)));
    }

    async function submitBatch() {
        const valid = drafts.filter((d) => d.title.trim());
        if (valid.length === 0) {
            onError('Add at least one task with a title.');
            return;
        }
        setSaving(true);
        try {
            const payload = valid.map((d) => ({
                title: d.title.trim(),
                projectId: Number(projectId),
                assignedUserId: (d.assignedUserId || defaultAssignee)
                    ? Number(d.assignedUserId || defaultAssignee)
                    : null,
                priority: d.priority || 'MEDIUM',
                deadline: d.deadline || todayInputValue(),
                description: d.description || null,
                status: 'TODO',
            }));

            await apiRequest('/api/tasks/batch', {
                method: 'POST',
                body: JSON.stringify(payload),
            });

            onSuccess(
                `Created ${payload.length} task${payload.length === 1 ? '' : 's'} on ${projectName}.`
            );
            onClose();
        } catch (err) {
            onError(err.message || 'Failed to create task batch.');
        } finally {
            setSaving(false);
        }
    }

    return (
        <ModalShell
            title="Create task batch"
            subtitle={`Project: ${projectName}`}
            onClose={onClose}
            wide
        >
            <div className="batch-toolbar">
                <div className="form-row" style={{ flex: 1, minWidth: 200 }}>
                    <label>Default assignee (all tasks)</label>
                    <select
                        value={defaultAssignee}
                        onChange={(e) => setDefaultAssignee(e.target.value)}
                    >
                        <option value="">None</option>
                        {developers.map((u) => (
                            <option key={u.userId} value={u.userId}>
                                {u.fullName || u.email}
                            </option>
                        ))}
                    </select>
                </div>
                <div className="button-row">
                    <button
                        type="button"
                        className={mode === 'edit' ? 'primary-button' : 'secondary-button'}
                        onClick={() => setMode('edit')}
                    >
                        Edit
                    </button>
                    <button
                        type="button"
                        className={mode === 'preview' ? 'primary-button' : 'secondary-button'}
                        onClick={() => setMode('preview')}
                    >
                        Preview ({drafts.filter((d) => d.title.trim()).length})
                    </button>
                </div>
            </div>

            {mode === 'edit' ? (
                <>
                    <div className="batch-step-indicator">
                        <button
                            type="button"
                            className="secondary-button"
                            disabled={step === 0}
                            onClick={goPrev}
                        >
                            ← Previous
                        </button>
                        <span className="small-text">
                            Task {step + 1} of {drafts.length}
                        </span>
                        <button type="button" className="secondary-button" onClick={goNext}>
                            Next →
                        </button>
                    </div>

                    <form
                        className="form-grid"
                        onSubmit={(e) => {
                            e.preventDefault();
                            goNext();
                        }}
                    >
                        <div className="form-row">
                            <label>Title</label>
                            <input
                                value={current.title}
                                onChange={(e) => patchCurrent({ title: e.target.value })}
                                placeholder={`Task ${step + 1} title`}
                            />
                        </div>
                        <div className="form-row">
                            <label>Assign to</label>
                            <select
                                value={current.assignedUserId || defaultAssignee}
                                onChange={(e) =>
                                    patchCurrent({ assignedUserId: e.target.value })
                                }
                            >
                                <option value="">Use default</option>
                                {developers.map((u) => (
                                    <option key={u.userId} value={u.userId}>
                                        {u.fullName || u.email}
                                    </option>
                                ))}
                            </select>
                        </div>
                        <div className="grid grid-2">
                            <div className="form-row">
                                <label>Priority</label>
                                <select
                                    value={current.priority}
                                    onChange={(e) =>
                                        patchCurrent({ priority: e.target.value })
                                    }
                                >
                                    <option value="HIGH">HIGH</option>
                                    <option value="MEDIUM">MEDIUM</option>
                                    <option value="LOW">LOW</option>
                                </select>
                            </div>
                            <div className="form-row">
                                <label>Deadline</label>
                                <input
                                    type="date"
                                    value={current.deadline}
                                    onChange={(e) =>
                                        patchCurrent({ deadline: e.target.value })
                                    }
                                />
                            </div>
                        </div>
                        <div className="form-row">
                            <label>Description</label>
                            <textarea
                                value={current.description}
                                onChange={(e) =>
                                    patchCurrent({ description: e.target.value })
                                }
                                rows={2}
                            />
                        </div>
                        <div className="button-row">
                            <button type="submit" className="secondary-button">
                                Save & next task
                            </button>
                            <button
                                type="button"
                                className="primary-button"
                                onClick={() => setMode('preview')}
                            >
                                Preview batch
                            </button>
                        </div>
                    </form>
                </>
            ) : (
                <>
                    <div className="table-wrap" style={{ marginBottom: 14 }}>
                        <table className="data-table">
                            <thead>
                            <tr>
                                <th>#</th>
                                <th>Title</th>
                                <th>Assignee</th>
                                <th>Priority</th>
                                <th>Deadline</th>
                                <th />
                            </tr>
                            </thead>
                            <tbody>
                            {drafts.map((d, i) => (
                                <tr key={i}>
                                    <td>{i + 1}</td>
                                    <td>{d.title || '—'}</td>
                                    <td>
                                        {d.assignedUserId || defaultAssignee || '—'}
                                    </td>
                                    <td>{d.priority}</td>
                                    <td>{d.deadline || '—'}</td>
                                    <td>
                                        <button
                                            type="button"
                                            className="danger-button task-action-btn"
                                            onClick={() => removeDraft(i)}
                                        >
                                            Remove
                                        </button>
                                    </td>
                                </tr>
                            ))}
                            </tbody>
                        </table>
                    </div>
                    <div className="button-row">
                        <button
                            type="button"
                            className="secondary-button"
                            onClick={() => setMode('edit')}
                        >
                            ← Back to edit
                        </button>
                        <button
                            type="button"
                            className="primary-button"
                            disabled={saving}
                            onClick={submitBatch}
                        >
                            {saving
                                ? 'Creating…'
                                : `Create ${drafts.filter((d) => d.title.trim()).length} tasks`}
                        </button>
                    </div>
                </>
            )}
        </ModalShell>
    );
}
// ─── Project card ────────────────────────────────────────────────────────────

function ProjectCard({ project, isSelected, clientName, onClick }) {
    const overdue = isOverdue(project.deadline);
    const days    = daysUntil(project.deadline);

    const borderColor = isSelected
        ? '#2563eb'
        : overdue
            ? '#fecaca'
            : '#e2e8f0';

    const bg = isSelected ? '#eff6ff' : overdue ? '#fff5f5' : 'white';

    return (
        <div
            onClick={onClick}
            style={{
                padding: '14px 16px',
                borderRadius: 14,
                border: `1.5px solid ${borderColor}`,
                background: bg,
                cursor: 'pointer',
                display: 'flex',
                flexDirection: 'column',
                gap: 8,
                transition: 'border-color 0.15s, background 0.15s',
            }}
        >
            <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'flex-start', gap: 8 }}>
                <span style={{ fontWeight: 700, fontSize: 14, color: '#0f172a', lineHeight: 1.3 }}>{project.name}</span>
                <Status value={project.status} />
            </div>

            <ProgressBar percent={project.progressPercent} />

            <div style={{ display: 'flex', justifyContent: 'space-between', fontSize: 12 }}>
                <span style={{ color: '#64748b' }}>{clientName || `Client ${project.clientId}`}</span>
                <span style={{ color: overdue ? '#dc2626' : days !== null && days <= 7 ? '#d97706' : '#64748b', fontWeight: overdue || (days !== null && days <= 7) ? 700 : 400 }}>
                    {overdue
                        ? `⚠ ${Math.abs(days)}d overdue`
                        : days === 0 ? '⏰ Due today'
                            : days !== null && days <= 7 ? `${days}d left`
                                : formatDate(project.deadline)}
                </span>
            </div>
        </div>
    );
}

// ─── Team panel (left column of detail) ──────────────────────────────────────

function TeamPanel({ tasks, users }) {
    const userById = useMemo(() => {
        const m = new Map();
        users.forEach(u => m.set(String(u.userId), u));
        return m;
    }, [users]);

    // Unique assignees on this project
    const assignees = useMemo(() => {
        const seen = new Map();
        tasks.forEach(t => {
            if (!t.assignedUserId) return;
            const uid = String(t.assignedUserId);
            if (!seen.has(uid)) {
                const user = userById.get(uid);
                seen.set(uid, {
                    userId: uid,
                    name: user?.fullName || user?.email || t.assignedUserFullName || `User ${uid}`,
                    open: 0,
                    done: 0,
                });
            }
            const entry = seen.get(uid);
            if (t.status === 'DONE') entry.done += 1;
            else entry.open += 1;
        });
        return [...seen.values()].sort((a, b) => b.open - a.open);
    }, [tasks, userById]);

    if (assignees.length === 0) {
        return <p className="small-text" style={{ color: '#94a3b8' }}>No developers assigned yet.</p>;
    }

    return (
        <div style={{ display: 'flex', flexDirection: 'column', gap: 8 }}>
            {assignees.map(dev => (
                <div key={dev.userId} style={{ display: 'flex', alignItems: 'center', gap: 10, padding: '8px 12px', borderRadius: 10, border: '1px solid #e2e8f0', background: '#fafafa' }}>
                    <div style={{ width: 32, height: 32, borderRadius: '50%', background: '#dbeafe', display: 'flex', alignItems: 'center', justifyContent: 'center', fontWeight: 800, fontSize: 13, color: '#1d4ed8', flexShrink: 0 }}>
                        {dev.name.charAt(0).toUpperCase()}
                    </div>
                    <div style={{ flex: 1, minWidth: 0 }}>
                        <div style={{ fontWeight: 600, fontSize: 13, color: '#0f172a', overflow: 'hidden', textOverflow: 'ellipsis', whiteSpace: 'nowrap' }}>{dev.name}</div>
                        <div className="small-text">{dev.open} open · {dev.done} done</div>
                    </div>
                </div>
            ))}
        </div>
    );
}

// ─── Task panel (right column of detail) ─────────────────────────────────────
const TASK_STATUS_ORDER = ['OPEN', 'TODO', 'IN_PROGRESS', 'BLOCKED'];

function TaskPanel({ tasks, projectId }) {
    const [statusFilter, setStatusFilter] = useState('');

    const filtered = statusFilter
        ? tasks.filter(t => (t.status || '').toUpperCase() === statusFilter)
        : tasks;

    const sorted = [...filtered].sort((a, b) => {
        const ai = TASK_STATUS_ORDER.indexOf(String(a.status || '').toUpperCase());
        const bi = TASK_STATUS_ORDER.indexOf(String(b.status || '').toUpperCase());
        return (ai === -1 ? 99 : ai) - (bi === -1 ? 99 : bi);
    });

    const statusCounts = useMemo(() => {
        const counts = {};
        tasks.forEach(t => {
            const s = (t.status || 'UNKNOWN').toUpperCase();
            counts[s] = (counts[s] || 0) + 1;
        });
        return counts;
    }, [tasks]);

    if (tasks.length === 0) {
        return (
            <div>
                <p className="small-text" style={{ color: '#94a3b8', marginBottom: 10 }}>No tasks on this project yet.</p>
                <Link to={`/tasks`} className="small-text" style={{ color: '#2563eb', textDecoration: 'none', fontWeight: 600 }}>
                    → Go to Tasks to create one
                </Link>
            </div>
        );
    }

    return (
        <div style={{ display: 'flex', flexDirection: 'column', gap: 10 }}>
            {/* Status filter pills */}
            <div style={{ display: 'flex', gap: 6, flexWrap: 'wrap', marginBottom: 2 }}>
                <button
                    onClick={() => setStatusFilter('')}
                    style={{ fontSize: 12, padding: '3px 10px', borderRadius: 999, border: '1px solid ' + (statusFilter === '' ? '#2563eb' : '#e2e8f0'), background: statusFilter === '' ? '#eff6ff' : 'white', color: statusFilter === '' ? '#1d4ed8' : '#475569', fontWeight: 600, cursor: 'pointer' }}
                >
                    All ({tasks.length})
                </button>
                {Object.entries(statusCounts).map(([s, count]) => (
                    <button
                        key={s}
                        onClick={() => setStatusFilter(s === statusFilter ? '' : s)}
                        style={{ fontSize: 12, padding: '3px 10px', borderRadius: 999, border: '1px solid ' + (statusFilter === s ? '#2563eb' : '#e2e8f0'), background: statusFilter === s ? '#eff6ff' : 'white', color: statusFilter === s ? '#1d4ed8' : '#475569', fontWeight: 600, cursor: 'pointer' }}
                    >
                        {s} ({count})
                    </button>
                ))}
            </div>

            {/* Task rows */}
            <div style={{ display: 'flex', flexDirection: 'column', gap: 7, maxHeight: 340, overflowY: 'auto' }}>
                {sorted.map(task => {
                    const overdue = isOverdue(task.deadline) && task.status !== 'DONE';
                    const days = daysUntil(task.deadline);
                    return (
                        <div key={task.taskId} style={{ display: 'flex', alignItems: 'flex-start', gap: 10, padding: '10px 12px', borderRadius: 10, border: overdue ? '1px solid #fecaca' : '1px solid #e2e8f0', background: overdue ? '#fff5f5' : '#fafafa' }}>
                            <div style={{ flex: 1, minWidth: 0 }}>
                                <div style={{ fontWeight: 600, fontSize: 13, color: '#0f172a', marginBottom: 2, lineHeight: 1.3 }}>{task.title}</div>
                                <div className="small-text" style={{ color: '#64748b' }}>
                                    {task.assignedUserFullName || (task.assignedUserId ? `User ${task.assignedUserId}` : 'Unassigned')}
                                </div>
                            </div>
                            <div style={{ display: 'flex', flexDirection: 'column', alignItems: 'flex-end', gap: 4, flexShrink: 0 }}>
                                <PriorityBadge priority={task.priority} />
                                <span style={{ fontSize: 11, color: overdue ? '#dc2626' : days !== null && days <= 3 ? '#d97706' : '#94a3b8', fontWeight: overdue ? 700 : 400 }}>
                                    {task.deadline
                                        ? overdue ? `${Math.abs(days)}d overdue` : days === 0 ? 'Due today' : formatDate(task.deadline)
                                        : 'No deadline'}
                                </span>
                                <Status value={task.status} />
                            </div>
                        </div>
                    );
                })}
            </div>

            {/* Link to full task list for this project */}
            <div style={{ paddingTop: 6, borderTop: '1px solid #f1f5f9' }}>
                <Link
                    to={`/tasks?projectId=${projectId}`}
                    style={{ fontSize: 13, color: '#2563eb', textDecoration: 'none', fontWeight: 600 }}
                >
                    → View all tasks for this project
                </Link>
            </div>
        </div>
    );
}



// ─── Project detail panel (the full right-side view) ─────────────────────────

function ProjectDetailPanel({ project, tasks, users, updates, auth, clientLabel, onAssignTask, onBatchTasks, onClose }) {
    const totalTasks = tasks.length;
    const doneTasks  = tasks.filter(t => t.status === 'DONE').length;
    const overdue    = isOverdue(project.deadline);
    const days       = daysUntil(project.deadline);

    return (
        <div className="card" style={{ padding: 0, overflow: 'hidden', display: 'flex', flexDirection: 'column' }}>

            {/* ── Header ── */}
            <div style={{ padding: '20px 24px', borderBottom: '1px solid #e2e8f0', background: overdue ? '#fff5f5' : 'white' }}>
                <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'flex-start', gap: 12 }}>
                    <div>
                        <h3 style={{ margin: 0, fontSize: 20, color: '#0f172a' }}>{project.name}</h3>
                        {project.description && (
                            <p style={{ margin: '6px 0 0', fontSize: 13, color: '#64748b', lineHeight: 1.5 }}>{project.description}</p>
                        )}
                    </div>
                    <div style={{ display: 'flex', alignItems: 'center', gap: 8, flexShrink: 0 }}>
                        <Status value={project.status} />
                        <button
                            onClick={onClose}
                            style={{ background: 'none', border: '1px solid #e2e8f0', borderRadius: 8, padding: '4px 10px', cursor: 'pointer', fontSize: 16, color: '#64748b', lineHeight: 1 }}
                        >
                            ✕
                        </button>
                    </div>
                </div>

                {/* Meta row */}
                <div style={{ display: 'flex', gap: 20, marginTop: 14, flexWrap: 'wrap', fontSize: 13 }}>
                    <div>
                        <span style={{ color: '#64748b' }}>Client: </span>
                        <strong>{clientLabel || `Client ${project.clientId}`}</strong>
                    </div>
                    <div>
                        <span style={{ color: '#64748b' }}>Owner: </span>
                        <strong>{project.ownerFullName || `User ${project.ownerUserId}`}</strong>
                    </div>
                    <div>
                        <span style={{ color: '#64748b' }}>Budget: </span>
                        <strong>${Number(project.budget ?? 0).toLocaleString()}</strong>
                    </div>
                    <div>
                        <span style={{ color: overdue ? '#dc2626' : '#64748b' }}>Deadline: </span>
                        <strong style={{ color: overdue ? '#dc2626' : '#0f172a' }}>
                            {formatDate(project.deadline)}
                            {days !== null && (
                                <span style={{ fontWeight: 400, marginLeft: 6, color: overdue ? '#dc2626' : days <= 7 ? '#d97706' : '#94a3b8' }}>
                                    ({overdue ? `${Math.abs(days)}d overdue` : days === 0 ? 'today' : `${days}d left`})
                                </span>
                            )}
                        </strong>
                    </div>
                    <div>
                        <span style={{ color: '#64748b' }}>Tasks: </span>
                        <strong>{doneTasks}/{totalTasks} done</strong>
                    </div>
                </div>

                {/* Progress bar */}
                <div style={{ marginTop: 14 }}>
                    <ProgressBar percent={project.progressPercent} />
                </div>
            </div>

            {/* ── Two-column body: Team (left) + Tasks (right) ── */}
            <div style={{ display: 'grid', gridTemplateColumns: '1fr 1.6fr', gap: 0, borderBottom: '1px solid #e2e8f0' }}>

                {/* Team column */}
                <div style={{ padding: '20px 20px', borderRight: '1px solid #f1f5f9' }}>
                    <div style={{ fontWeight: 700, fontSize: 14, color: '#0f172a', marginBottom: 12, display: 'flex', alignItems: 'center', gap: 6 }}>
                        <span>👥</span> Team
                    </div>
                    <TeamPanel tasks={tasks} users={users} />
                </div>

                {/* Tasks column */}
                <div style={{ padding: '20px 20px' }}>
                    <div style={{ fontWeight: 700, fontSize: 14, color: '#0f172a', marginBottom: 12, display: 'flex', alignItems: 'center', gap: 6 }}>
                        <span>✅</span> Tasks
                    </div>
                    <TaskPanel tasks={tasks} projectId={project.projectId} />
                </div>
            </div>

            {/* ── Project Updates ── */}
            <div style={{ padding: '20px 24px' }}>
                <div style={{ fontWeight: 700, fontSize: 14, color: '#0f172a', marginBottom: 14, display: 'flex', alignItems: 'center', gap: 6 }}>
                    <span>💬</span> Project updates
                    {updates.length > 0 && (
                        <span style={{ fontSize: 12, fontWeight: 600, padding: '1px 8px', borderRadius: 999, background: '#f1f5f9', color: '#475569', marginLeft: 4 }}>
                            {updates.length}
                        </span>
                    )}
                </div>
                <ProjectUpdatesPanel
                    projectId={project.projectId}
                    auth={auth}
                />
            </div>
        </div>
    );
}

// ─── Page ────────────────────────────────────────────────────────────────────

export function LeadProjectsPage() {
    const { auth } = useAuth();

    const [projects, setProjects] = useState([]);
    const [tasks, setTasks] = useState([]);
    const [users, setUsers] = useState([]);
    const [search, setSearch] = useState('');
    const [selectedProject, setSelectedProject] = useState(null);

    const [updates,   setUpdates]   = useState([]);

    const [taskModal, setTaskModal] = useState(null);
    const [projectModalOpen, setProjectModalOpen] = useState(false);
    const [batchModal, setBatchModal] = useState(null);

    const [loading, setLoading] = useState(true);
    const [saving, setSaving] = useState(false);
    const [error, setError] = useState('');
    const [success, setSuccess] = useState('');

    const clientUsers = useMemo(
        () => users.filter((u) => u.roleName === 'CLIENT'),
        [users]
    );

    const userById = useMemo(() => {
        const m = new Map();
        users.forEach((u) => m.set(String(u.userId), u));
        return m;
    }, [users]);

    const tasksByProject = useMemo(() => {
        const m = new Map();
        tasks.forEach((t) => {
            const key = String(t.projectId);
            if (!m.has(key)) m.set(key, []);
            m.get(key).push(t);
        });
        return m;
    }, [tasks]);

    const filteredProjects = useMemo(() => {
        const q = search.trim().toLowerCase();
        if (!q) return projects;
        return projects.filter((p) => p.name?.toLowerCase().includes(q));
    }, [projects, search]);

    const stats = useMemo(() => {
        const atRisk = projects.filter(
            (p) => deadlineAlert(p.deadline)?.type === 'overdue'
        ).length;
        const dueSoon = projects.filter(
            (p) => deadlineAlert(p.deadline)?.type === 'warning'
        ).length;
        const needsAssignment = tasks.filter(
            (t) => canonicalStatus(t.status) === 'OPEN'
        ).length;
        const todoCount = tasks.filter((t) => canonicalStatus(t.status) === 'TODO').length;
        return { atRisk, dueSoon, needsAssignment, todoCount };
    }, [projects, tasks]);

    function clientLabel(project) {
        const u = userById.get(String(project.clientId));
        return u?.fullName || u?.email || `Client #${project.clientId}`;
    }

    async function loadData() {
        setLoading(true);
        setError('');
        const results = await Promise.allSettled([
            apiRequest('/api/projects?page=0&size=1000&sort=projectId,asc'),
            apiRequest('/api/tasks?page=0&size=1000'),
            apiRequest('/api/users'),
        ]);
        if (results[0].status === 'fulfilled') {
            setProjects(normalizeList(results[0].value));
        } else {
            setError(results[0].reason?.message || 'Failed to load projects.');
        }
        if (results[1].status === 'fulfilled') {
            setTasks(normalizeList(results[1].value));
        } else if (!error) {
            setError('Failed to load tasks.');
        }
        if (results[2].status === 'fulfilled') {
            setUsers(normalizeList(results[2].value));
        }
        setLoading(false);
    }

    useEffect(() => {
        loadData();
    }, []);

    function openAssignModal(projectId, assigneeId = '') {
        setTaskModal({
            projectId: String(projectId),
            assigneeId: assigneeId ? String(assigneeId) : '',
        });
    }

    function openBatchModal(projectId) {
        const p = projects.find((x) => String(x.projectId) === String(projectId));
        setBatchModal({
            projectId: String(projectId),
            projectName: p?.name ?? `Project ${projectId}`,
        });
    }

    async function selectProject(project) {
        setSelectedProject(project);
        setUpdates([]);

        try {
            const data = await apiRequest(
                `/api/comments/project/${project.projectId}/enriched`
            );
            const list = normalizeList(data);
            list.sort(
                (a, b) =>
                    new Date(b.createdAt || 0).getTime() -
                    new Date(a.createdAt || 0).getTime()
            );
            setUpdates(list);
        } catch {
            // If the endpoint doesn't exist yet, silently show empty state
            setUpdates([]);
        }
    }

    return (
        <div>
            <FeedbackToast
                error={error}
                success={success}
                info={loading ? 'Loading…' : saving ? 'Saving…' : ''}
            />

            {taskModal && (
                <AssignTaskModal
                    projects={projects}
                    users={users}
                    initialProjectId={taskModal.projectId}
                    initialAssigneeId={taskModal.assigneeId}
                    onSuccess={(msg) => {
                        setSuccess(msg);
                        setTaskModal(null);
                        loadData();
                    }}
                    onError={setError}
                    onClose={() => setTaskModal(null)}
                />
            )}

            {projectModalOpen && (
                <CreateProjectModal
                    auth={auth}
                    clientUsers={clientUsers}
                    onSuccess={(msg) => {
                        setSuccess(msg);
                        setProjectModalOpen(false);
                        loadData();
                    }}
                    onError={setError}
                    onClose={() => setProjectModalOpen(false)}
                />
            )}

            {batchModal && (
                <BatchTaskModal
                    projectId={batchModal.projectId}
                    projectName={batchModal.projectName}
                    users={users}
                    onSuccess={(msg) => {
                        setSuccess(msg);
                        setBatchModal(null);
                        loadData();
                    }}
                    onError={setError}
                    onClose={() => setBatchModal(null)}
                />
            )}

            <div className="page-header">
                <div>
                    <h2>Projects</h2>
                    <p className="small-text">
                        Manage projects, team workload, urgent tasks, and updates
                    </p>
                </div>
                <div className="button-row">
                    <button
                        type="button"
                        className="primary-button"
                        onClick={() => openAssignModal('')}
                    >
                        + New task
                    </button>
                    <button
                        type="button"
                        className="primary-button"
                        onClick={() => setProjectModalOpen(true)}
                    >
                        + New project
                    </button>
                </div>
            </div>

            <div
                style={{
                    display: 'grid',
                    gridTemplateColumns: 'repeat(4, 1fr)',
                    gap: 14,
                    marginBottom: 18,
                }}
            >
                <div className="stat-card">
                    <div className="stat-label">My projects</div>
                    <div className="stat-value">{projects.length}</div>
                </div>
                <div className="stat-card" style={{ borderTop: '3px solid #ef4444' }}>
                    <div className="stat-label">OPEN (needs assignment)</div>
                    <div className="stat-value" style={{ color: '#ef4444' }}>
                        {stats.needsAssignment}
                    </div>
                </div>
                <div className="stat-card">
                    <div className="stat-label">TODO (assigned)</div>
                    <div className="stat-value">{stats.todoCount}</div>
                </div>
                <div className="stat-card" style={{ borderTop: '3px solid #f59e0b' }}>
                    <div className="stat-label">Projects due ≤14d</div>
                    <div className="stat-value" style={{ color: '#d97706' }}>
                        {stats.dueSoon}
                    </div>
                </div>
            </div>

            {loading && <div className="info-box">Loading projects…</div>}

            {!loading && filteredProjects.length === 0 && (
                <div className="card">
                    <p className="empty-state">No projects match your filters.</p>
                </div>
            )}

            {/* Two-column layout: project list (left) + detail (right) */}
            <div style={{ display: 'grid', gridTemplateColumns: selectedProject ? '320px 1fr' : '1fr', gap: 18, alignItems: 'start' }}>

                {/* ── Left: project list ── */}
                <div style={{ display: 'flex', flexDirection: 'column', gap: 10 }}>

                    {/* Search */}
                    <div className="card" style={{ marginBottom: 18 }}>
                        <div className="form-row" style={{ maxWidth: 360 }}>
                            <label>Search projects</label>
                            <input
                                value={search}
                                onChange={(e) => setSearch(e.target.value)}
                                placeholder="Filter by name…"
                            />
                        </div>
                    </div>

                    {/* Project cards */}
                    {loading ? (
                        <p className="small-text" style={{ padding: 8, color: '#64748b' }}>Loading…</p>
                    ) : filteredProjects.length === 0 ? (
                        <p className="small-text" style={{ padding: 8, color: '#94a3b8' }}>No projects found.</p>
                    ) : (
                        filteredProjects.map(p => (
                            <ProjectCard
                                key={p.projectId}
                                project={p}
                                isSelected={selectedProject?.projectId === p.projectId}
                                clientName = {clientLabel(p)}
                                onClick={() => {
                                    if (selectedProject?.projectId === p.projectId) {
                                        setSelectedProject(null);
                                    } else {
                                        selectProject(p);
                                    }
                                }}
                            />
                        ))
                    )}
                </div>

                {/* ── Right: detail panel ── */}
                {selectedProject && (
                    <div style={{ position: 'sticky', top: 24 }}>
                        {loading ? (
                            <div className="card">
                                <p className="small-text" style={{ color: '#64748b' }}>Loading project details…</p>
                            </div>
                        ) : (
                            <ProjectDetailPanel
                                project={selectedProject}
                                tasks={tasksByProject.get(String(selectedProject.projectId)) ?? []}
                                users={users}
                                updates={updates}
                                auth={auth}
                                clientLabel={clientLabel(selectedProject)}
                                onAssignTask={openAssignModal}
                                onBatchTasks={openBatchModal}
                                onClose={() => setSelectedProject(null)}
                            />
                        )}
                    </div>
                )}
            </div>

        </div>
    );
}