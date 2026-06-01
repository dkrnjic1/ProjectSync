import { useCallback, useEffect, useMemo, useRef, useState } from 'react';
import { apiRequest, normalizeList } from '../api/http.js';
import { useAuth } from '../auth/AuthContext.jsx';
import { FeedbackToast } from '../components/FeedbackToast.jsx';
import { Status } from '../components/Status.jsx';

// ─── Constants ────────────────────────────────────────────────────────────────

const TASK_STATUSES   = ['TODO', 'IN_PROGRESS', 'DONE', 'BLOCKED'];
const LEGACY_TODO_SET = new Set(['TODO', 'ASSIGNED', 'ASSIGNMENT_PENDING', 'OPEN']);

const PRIORITY_BORDER = { HIGH: '#ef4444', MEDIUM: '#f59e0b', LOW: 'transparent' };
const PRIORITY_BADGE  = {
    HIGH:   { background: '#fee2e2', color: '#991b1b', border: '1px solid #fecaca' },
    MEDIUM: { background: '#fef9c3', color: '#854d0e', border: '1px solid #fde68a' },
    LOW:    { background: '#dcfce7', color: '#166534', border: '1px solid #bbf7d0' },
};

const STATUS_CHIP = {
    TODO:        { bg: '#f1f5f9', color: '#475569', activeBg: '#e2e8f0',  activeColor: '#0f172a'  },
    IN_PROGRESS: { bg: '#eff6ff', color: '#2563eb', activeBg: '#2563eb',  activeColor: '#ffffff'  },
    DONE:        { bg: '#f0fdf4', color: '#16a34a', activeBg: '#16a34a',  activeColor: '#ffffff'  },
    BLOCKED:     { bg: '#fff5f5', color: '#dc2626', activeBg: '#dc2626',  activeColor: '#ffffff'  },
};

const AVATAR_PALETTE = [
    ['#dbeafe','#1d4ed8'],['#e0e7ff','#4338ca'],['#fce7f3','#be185d'],
    ['#d1fae5','#065f46'],['#fef3c7','#92400e'],['#ede9fe','#5b21b6'],
];

// ─── Pure helpers ─────────────────────────────────────────────────────────────

const normSt = v => {
    const s = String(v || 'TODO').toUpperCase();
    return LEGACY_TODO_SET.has(s) ? 'TODO' : s;
};

const isOverdue = (deadline, status) =>
    deadline && normSt(status) !== 'DONE' && new Date(deadline) < new Date();

const daysUntil = deadline =>
    deadline ? Math.ceil((new Date(deadline) - new Date()) / 86_400_000) : null;

const fmtDate = v => {
    if (!v) return null;
    const d = new Date(v);
    return Number.isNaN(d.getTime()) ? null : d.toLocaleDateString();
};

const todayStr = () => new Date().toISOString().slice(0, 10);

const sortByUrgency = tasks => [...tasks].sort((a, b) => {
    const ao = isOverdue(a.deadline, a.status) ? 0 : 1;
    const bo = isOverdue(b.deadline, b.status) ? 0 : 1;
    if (ao !== bo) return ao - bo;
    const PORD = { HIGH: 0, MEDIUM: 1, LOW: 2 };
    const ap = PORD[a.priority] ?? 9, bp = PORD[b.priority] ?? 9;
    if (ap !== bp) return ap - bp;
    const ad = a.deadline ? +new Date(a.deadline) : Infinity;
    const bd = b.deadline ? +new Date(b.deadline) : Infinity;
    return ad - bd;
});

const avatarColors = name => {
    let h = 0;
    for (let i = 0; i < (name || '').length; i++) h = name.charCodeAt(i) + ((h << 5) - h);
    return AVATAR_PALETTE[Math.abs(h) % AVATAR_PALETTE.length];
};

const getWeekStart = () => {
    const d = new Date(); d.setHours(0,0,0,0);
    d.setDate(d.getDate() - (d.getDay() === 0 ? 6 : d.getDay() - 1));
    return d;
};
const getMonthStart = () => { const d = new Date(); return new Date(d.getFullYear(), d.getMonth(), 1); };

// ─── Shared atoms ─────────────────────────────────────────────────────────────

function Avatar({ name = '?', size = 28 }) {
    const [bg, fg] = avatarColors(name);
    return (
        <div style={{ width: size, height: size, borderRadius: '50%', background: bg, color: fg,
            display: 'flex', alignItems: 'center', justifyContent: 'center',
            fontWeight: 800, fontSize: size * 0.42, flexShrink: 0 }}>
            {name.charAt(0).toUpperCase()}
        </div>
    );
}

function PriorityBadge({ priority }) {
    const s = PRIORITY_BADGE[priority] || { background: '#f1f5f9', color: '#475569', border: '1px solid #e2e8f0' };
    return (
        <span style={{ ...s, fontSize: 11, fontWeight: 700, padding: '2px 7px',
            borderRadius: 999, textTransform: 'uppercase', letterSpacing: '0.04em', whiteSpace: 'nowrap' }}>
            {priority || 'NONE'}
        </span>
    );
}

function DeadlineChip({ deadline, status }) {
    const over  = isOverdue(deadline, status);
    const days  = daysUntil(deadline);
    const done  = normSt(status) === 'DONE';
    if (!deadline) return <span style={{ fontSize: 12, color: '#94a3b8' }}>No deadline</span>;
    const color = done ? '#94a3b8' : over ? '#dc2626' : days <= 3 ? '#d97706' : '#64748b';
    const label = done ? fmtDate(deadline)
        : over    ? `${Math.abs(days)}d overdue`
            : days === 0 ? 'Due today'
                : days <= 3  ? `${days}d left`
                    : fmtDate(deadline);
    return <span style={{ fontSize: 12, fontWeight: (over && !done) ? 700 : 400, color, whiteSpace: 'nowrap' }}>{label}</span>;
}

function StatusChipRow({ current, onChange, saving }) {
    return (
        <div style={{ display: 'flex', gap: 6, flexWrap: 'wrap' }}>
            {TASK_STATUSES.map(s => {
                const active = normSt(current) === s;
                const sc = STATUS_CHIP[s] || STATUS_CHIP.TODO;
                return (
                    <button
                        key={s}
                        disabled={saving || active}
                        onClick={() => onChange(s)}
                        style={{
                            padding: '6px 14px', borderRadius: 999, fontSize: 13, fontWeight: 700,
                            border: `1.5px solid ${active ? sc.activeBg : '#e2e8f0'}`,
                            background: active ? sc.activeBg : sc.bg,
                            color: active ? sc.activeColor : sc.color,
                            cursor: active ? 'default' : 'pointer',
                            transition: 'all 0.15s',
                        }}
                    >
                        {s.replace('_', ' ')}
                    </button>
                );
            })}
        </div>
    );
}

// ─── Today section ────────────────────────────────────────────────────────────

function TodaySection({ myTasks, onFilterOverdue, onFilterInProgress, onFilterBlocked }) {
    const overdue    = myTasks.filter(t => isOverdue(t.deadline, t.status));
    const inProgress = myTasks.filter(t => normSt(t.status) === 'IN_PROGRESS');
    const blocked    = myTasks.filter(t => normSt(t.status) === 'BLOCKED');
    const allClear   = overdue.length === 0 && blocked.length === 0;

    if (allClear && inProgress.length === 0) {
        return (
            <div style={{ display: 'flex', alignItems: 'center', gap: 10, padding: '12px 16px',
                borderRadius: 12, background: '#f0fdf4', border: '1px solid #bbf7d0', marginBottom: 16 }}>
                <span style={{ fontSize: 18 }}>✅</span>
                <span style={{ fontSize: 14, fontWeight: 600, color: '#15803d' }}>
                    You're all caught up — no overdue or blocked tasks.
                </span>
            </div>
        );
    }

    const chips = [
        {
            count: overdue.length,
            label: 'Overdue',
            bg: overdue.length > 0 ? '#fff5f5' : '#f8fafc',
            border: overdue.length > 0 ? '#fecaca' : '#e2e8f0',
            color: overdue.length > 0 ? '#dc2626' : '#94a3b8',
            onClick: onFilterOverdue,
            show: overdue.length > 0,
        },
        {
            count: inProgress.length,
            label: 'In progress',
            bg: '#eff6ff', border: '#bfdbfe', color: '#1d4ed8',
            onClick: onFilterInProgress,
            show: inProgress.length > 0,
        },
        {
            count: blocked.length,
            label: 'Blocked',
            bg: blocked.length > 0 ? '#fffbeb' : '#f8fafc',
            border: blocked.length > 0 ? '#fde68a' : '#e2e8f0',
            color: blocked.length > 0 ? '#d97706' : '#94a3b8',
            onClick: onFilterBlocked,
            show: blocked.length > 0,
        },
    ].filter(c => c.show);

    if (chips.length === 0) return null;

    return (
        <div style={{ display: 'flex', gap: 10, marginBottom: 16, flexWrap: 'wrap', alignItems: 'center' }}>
            <span style={{ fontSize: 13, fontWeight: 700, color: '#64748b', flexShrink: 0 }}>Needs attention:</span>
            {chips.map(chip => (
                <button
                    key={chip.label}
                    onClick={chip.onClick}
                    style={{ display: 'flex', alignItems: 'center', gap: 8, padding: '7px 14px',
                        borderRadius: 999, border: `1.5px solid ${chip.border}`, background: chip.bg,
                        cursor: 'pointer', transition: 'opacity 0.15s' }}
                >
                    <span style={{ fontWeight: 800, fontSize: 18, color: chip.color, lineHeight: 1 }}>{chip.count}</span>
                    <span style={{ fontSize: 13, fontWeight: 600, color: chip.color }}>{chip.label}</span>
                </button>
            ))}
            {blocked.length > 0 && (
                <span style={{ fontSize: 12, color: '#64748b', fontStyle: 'italic' }}>
                    Leave a comment on blocked tasks to keep your lead informed.
                </span>
            )}
        </div>
    );
}

// ─── Time tracking ribbon ─────────────────────────────────────────────────────

function TimeRibbon({ entries, myTasks }) {
    const weekStart  = getWeekStart();
    const monthStart = getMonthStart();

    const hoursWeek  = entries.filter(e => new Date(e.workDate || e.date || e.createdAt) >= weekStart)
        .reduce((s, e) => s + (Number(e.hours) || 0), 0);
    const hoursMonth = entries.filter(e => new Date(e.workDate || e.date || e.createdAt) >= monthStart)
        .reduce((s, e) => s + (Number(e.hours) || 0), 0);

    const activeWork = myTasks.filter(t => normSt(t.status) === 'IN_PROGRESS').length;
    const nudge = hoursWeek === 0 && activeWork > 0;

    return (
        <div style={{ display: 'flex', gap: 0, marginBottom: 16, borderRadius: 12,
            border: '1px solid #e2e8f0', background: 'white', overflow: 'hidden' }}>
            {[
                { label: 'Hours this week',  value: hoursWeek.toFixed(1),  accent: nudge ? '#f59e0b' : '#2563eb' },
                { label: 'Hours this month', value: hoursMonth.toFixed(1), accent: '#8b5cf6' },
                { label: 'Entries total',    value: entries.length,         accent: '#64748b' },
            ].map((item, i) => (
                <div key={item.label} style={{ flex: 1, padding: '12px 18px',
                    borderRight: i < 2 ? '1px solid #f1f5f9' : 'none' }}>
                    <div style={{ fontSize: 11, fontWeight: 700, textTransform: 'uppercase',
                        letterSpacing: '0.06em', color: '#94a3b8', marginBottom: 4 }}>{item.label}</div>
                    <div style={{ fontSize: 22, fontWeight: 800, color: item.accent }}>{item.value}</div>
                </div>
            ))}
            {nudge && (
                <div style={{ display: 'flex', alignItems: 'center', padding: '0 18px',
                    fontSize: 12, color: '#d97706', fontWeight: 600, gap: 6, flexShrink: 0 }}>
                    <span>⏰</span> Haven't logged time yet this week
                </div>
            )}
        </div>
    );
}

// ─── Task row (list view) ─────────────────────────────────────────────────────

function TaskRow({ task, projectName, isSelected, onSelect, onMarkDone, markingId }) {
    const over   = isOverdue(task.deadline, task.status);
    const status = normSt(task.status);
    const isDone = status === 'DONE';
    const desc   = task.description ? task.description.slice(0, 65) + (task.description.length > 65 ? '…' : '') : null;

    return (
        <div
            onClick={() => onSelect(task)}
            style={{
                display: 'flex', alignItems: 'center', gap: 12, padding: '11px 14px',
                borderRadius: 11, cursor: 'pointer', transition: 'background 0.12s',
                borderLeft: `3px solid ${PRIORITY_BORDER[task.priority] || 'transparent'}`,
                border: isSelected
                    ? '1.5px solid #2563eb'
                    : over ? '1px solid #fecaca' : '1px solid #e2e8f0',
                borderLeftWidth: isSelected ? undefined : 3,
                background: isSelected ? '#eff6ff' : over ? '#fff5f5' : '#fafafa',
                opacity: isDone ? 0.65 : 1,
            }}
        >
            {/* Left: title block */}
            <div style={{ flex: 1, minWidth: 0 }}>
                <div style={{ fontWeight: 700, fontSize: 14, color: '#0f172a', marginBottom: 2,
                    textDecoration: isDone ? 'line-through' : 'none',
                    overflow: 'hidden', textOverflow: 'ellipsis', whiteSpace: 'nowrap' }}>
                    {task.title}
                </div>
                <div style={{ fontSize: 12, color: '#64748b', marginBottom: desc ? 3 : 0 }}>
                    {projectName}
                </div>
                {desc && (
                    <div style={{ fontSize: 12, color: '#94a3b8', overflow: 'hidden',
                        textOverflow: 'ellipsis', whiteSpace: 'nowrap' }}>
                        {desc}
                    </div>
                )}
            </div>

            {/* Right: badges + CTA */}
            <div style={{ display: 'flex', alignItems: 'center', gap: 8, flexShrink: 0, flexWrap: 'wrap', justifyContent: 'flex-end' }}>
                <DeadlineChip deadline={task.deadline} status={task.status} />
                <PriorityBadge priority={task.priority} />
                <Status value={status} />
                {!isDone && (
                    <button
                        onClick={e => { e.stopPropagation(); onMarkDone(task.taskId); }}
                        disabled={markingId === task.taskId}
                        className="primary-button"
                        style={{ fontSize: 12, padding: '5px 12px', borderRadius: 8, flexShrink: 0 }}
                    >
                        {markingId === task.taskId ? '…' : '✓ Done'}
                    </button>
                )}
            </div>
        </div>
    );
}

// ─── Project group (list view) ────────────────────────────────────────────────

function ProjectGroup({ project, tasks, selectedTask, onSelectTask, onMarkDone, markingId }) {
    const [collapsed, setCollapsed] = useState(false);
    const projectId = project?.projectId;

    const done     = tasks.filter(t => normSt(t.status) === 'DONE').length;
    const progress = project?.progressPercent ?? (tasks.length ? Math.round((done / tasks.length) * 100) : 0);
    const nearest  = tasks.reduce((best, t) => {
        if (!t.deadline || normSt(t.status) === 'DONE') return best;
        return !best || new Date(t.deadline) < new Date(best) ? t.deadline : best;
    }, null);
    const sorted   = sortByUrgency(tasks);

    return (
        <div style={{ marginBottom: 14 }}>
            {/* Group header */}
            <div
                onClick={() => setCollapsed(v => !v)}
                style={{ display: 'flex', alignItems: 'center', gap: 10, padding: '9px 14px',
                    borderRadius: 11, background: 'white', border: '1px solid #e2e8f0',
                    marginBottom: collapsed ? 0 : 8, cursor: 'pointer', userSelect: 'none' }}
            >
                <span style={{ fontSize: 12, color: '#94a3b8' }}>{collapsed ? '▶' : '▼'}</span>
                <span style={{ fontWeight: 700, fontSize: 14, color: '#0f172a', flex: 1 }}>
                    {project?.name || `Project ${tasks[0]?.projectId}`}
                </span>

                {/* Mini progress bar */}
                <div style={{ width: 72, height: 6, background: '#e2e8f0', borderRadius: 999, overflow: 'hidden', flexShrink: 0 }}>
                    <div style={{ height: '100%', width: `${progress}%`,
                        background: progress >= 80 ? '#22c55e' : progress >= 40 ? '#3b82f6' : '#f59e0b',
                        borderRadius: 999 }} />
                </div>
                <span style={{ fontSize: 12, color: '#64748b', flexShrink: 0 }}>{progress}%</span>

                <span style={{ fontSize: 12, color: '#64748b', flexShrink: 0 }}>
                    {done}/{tasks.length} done
                </span>

                {nearest && (
                    <span style={{ fontSize: 12, color: isOverdue(nearest, 'TODO') ? '#dc2626' : '#64748b', flexShrink: 0 }}>
                        · next: {fmtDate(nearest)}
                    </span>
                )}
            </div>

            {!collapsed && (
                <div style={{ display: 'flex', flexDirection: 'column', gap: 5, paddingLeft: 10 }}>
                    {sorted.map(task => (
                        <TaskRow
                            key={task.taskId}
                            task={task}
                            projectName={project?.name || `Project ${task.projectId}`}
                            isSelected={selectedTask?.taskId === task.taskId}
                            onSelect={t => onSelectTask(prev => prev?.taskId === t.taskId ? null : t)}
                            onMarkDone={onMarkDone}
                            markingId={markingId}
                        />
                    ))}
                </div>
            )}
        </div>
    );
}

// ─── Board view ───────────────────────────────────────────────────────────────

function BoardCard({ task, projectName, onSelect }) {
    const over = isOverdue(task.deadline, task.status);
    return (
        <div
            onClick={() => onSelect(task)}
            style={{ padding: '11px 13px', borderRadius: 11, cursor: 'pointer',
                border: `1.5px solid ${over ? '#fecaca' : '#e2e8f0'}`,
                background: over ? '#fff5f5' : 'white',
                borderLeft: `3px solid ${PRIORITY_BORDER[task.priority] || '#e2e8f0'}`,
                transition: 'box-shadow 0.12s' }}
            onMouseEnter={e => e.currentTarget.style.boxShadow = '0 4px 12px rgba(15,23,42,0.1)'}
            onMouseLeave={e => e.currentTarget.style.boxShadow = 'none'}
        >
            <div style={{ fontWeight: 700, fontSize: 13, color: '#0f172a', marginBottom: 5, lineHeight: 1.35 }}>
                {task.title}
            </div>
            <div style={{ fontSize: 11, color: '#64748b', marginBottom: 6 }}>{projectName}</div>
            <div style={{ display: 'flex', alignItems: 'center', justifyContent: 'space-between', gap: 6 }}>
                <PriorityBadge priority={task.priority} />
                <DeadlineChip deadline={task.deadline} status={task.status} />
            </div>
        </div>
    );
}

function BoardView({ tasks, projectById, onSelectTask }) {
    const columns = TASK_STATUSES.map(status => ({
        status,
        tasks: sortByUrgency(tasks.filter(t => normSt(t.status) === status)),
    }));

    const COL_STYLE = {
        TODO:        { header: '#475569', bg: '#f8fafc', border: '#e2e8f0' },
        IN_PROGRESS: { header: '#1d4ed8', bg: '#eff6ff', border: '#bfdbfe' },
        BLOCKED:     { header: '#dc2626', bg: '#fff5f5', border: '#fecaca' },
        DONE:        { header: '#16a34a', bg: '#f0fdf4', border: '#bbf7d0' },
    };

    return (
        <div style={{ display: 'grid', gridTemplateColumns: 'repeat(4, minmax(0, 1fr))', gap: 12, alignItems: 'start' }}>
            {columns.map(({ status, tasks: colTasks }) => {
                const cs = COL_STYLE[status];
                return (
                    <div key={status} style={{ borderRadius: 14, border: `1px solid ${cs.border}`,
                        background: cs.bg, padding: 10, minHeight: 120 }}>
                        <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center',
                            marginBottom: 10, padding: '0 2px' }}>
                            <span style={{ fontWeight: 700, fontSize: 12, textTransform: 'uppercase',
                                letterSpacing: '0.06em', color: cs.header }}>
                                {status.replace('_', ' ')}
                            </span>
                            <span style={{ fontSize: 12, fontWeight: 700, padding: '1px 7px',
                                borderRadius: 999, background: 'white', color: cs.header,
                                border: `1px solid ${cs.border}` }}>
                                {colTasks.length}
                            </span>
                        </div>
                        <div style={{ display: 'flex', flexDirection: 'column', gap: 8 }}>
                            {colTasks.map(task => (
                                <BoardCard
                                    key={task.taskId}
                                    task={task}
                                    projectName={projectById.get(String(task.projectId))?.name || `Project ${task.projectId}`}
                                    onSelect={onSelectTask}
                                />
                            ))}
                            {colTasks.length === 0 && (
                                <div style={{ padding: '16px 0', textAlign: 'center',
                                    fontSize: 12, color: '#94a3b8', fontStyle: 'italic' }}>
                                    Nothing here
                                </div>
                            )}
                        </div>
                    </div>
                );
            })}
        </div>
    );
}

// ─── Inline time log in detail panel ─────────────────────────────────────────

function InlineTimeLog({ task, userId, onSuccess, onError }) {
    const [form,    setForm]    = useState({ hours: '', description: '', workDate: todayStr() });
    const [invoice, setInvoice] = useState(null);
    const [loading, setLoading] = useState(false);
    const [saving,  setSaving]  = useState(false);

    // Resolve invoice for this task's project
    useEffect(() => {
        if (!task?.projectId) return;
        let cancelled = false;
        setLoading(true);
        apiRequest(`/api/invoices/project/${task.projectId}`)
            .then(data => {
                if (cancelled) return;
                const list = Array.isArray(data) ? data : data ? [data] : [];
                setInvoice(list.find(i => ['SENT','VIEWED','PARTIALLY_PAID'].includes(i.status)) || list[0] || null);
            })
            .catch(() => { if (!cancelled) setInvoice(null); })
            .finally(() => { if (!cancelled) setLoading(false); });
        return () => { cancelled = true; };
    }, [task?.projectId]);

    async function handleSubmit(e) {
        e.preventDefault();
        if (!invoice) { onError('No active invoice found for this project.'); return; }
        setSaving(true);
        try {
            await apiRequest('/api/time-entries', {
                method: 'POST',
                body: JSON.stringify({
                    projectId: Number(task.projectId),
                    userId: Number(userId),
                    invoiceId: Number(invoice.invoiceId),
                    hours: Number(form.hours),
                    description: form.description || null,
                    workDate: form.workDate || todayStr(),
                }),
            });
            setForm({ hours: '', description: '', workDate: todayStr() });
            onSuccess(`Logged ${form.hours}h to invoice #${invoice.invoiceId}`);
        } catch (err) {
            onError(err.message || 'Failed to log time.');
        } finally {
            setSaving(false);
        }
    }

    return (
        <div>
            <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center', marginBottom: 10 }}>
                <span style={{ fontWeight: 700, fontSize: 13, color: '#334155' }}>Log time</span>
                {loading
                    ? <span style={{ fontSize: 12, color: '#64748b' }}>Resolving invoice…</span>
                    : invoice
                        ? <span style={{ fontSize: 12, color: '#16a34a', fontWeight: 600 }}>Invoice #{invoice.invoiceId} · {invoice.status}</span>
                        : <span style={{ fontSize: 12, color: '#dc2626', fontWeight: 600 }}>No active invoice</span>
                }
            </div>
            <form onSubmit={handleSubmit} style={{ display: 'grid', gridTemplateColumns: '80px 1fr 100px auto', gap: 8, alignItems: 'end' }}>
                <div className="form-row">
                    <label>Hours</label>
                    <input type="number" min="0.25" step="0.25" max="24" value={form.hours}
                           onChange={e => setForm(p => ({ ...p, hours: e.target.value }))} placeholder="2.5" required />
                </div>
                <div className="form-row">
                    <label>Description</label>
                    <input type="text" value={form.description}
                           onChange={e => setForm(p => ({ ...p, description: e.target.value }))} placeholder="What did you work on?" />
                </div>
                <div className="form-row">
                    <label>Date</label>
                    <input type="date" value={form.workDate}
                           onChange={e => setForm(p => ({ ...p, workDate: e.target.value }))} required />
                </div>
                <button className="primary-button"
                        style={{ fontSize: 12, padding: '8px 12px', alignSelf: 'end', marginBottom: 0 }}
                        disabled={saving || !invoice || loading}>
                    {saving ? '…' : 'Log'}
                </button>
            </form>
        </div>
    );
}

// ─── Comments section in detail panel ────────────────────────────────────────

function CommentsSection({ taskId, userId, onError }) {
    const [comments,  setComments]  = useState([]);
    const [text,      setText]      = useState('');
    const [loading,   setLoading]   = useState(false);
    const [posting,   setPosting]   = useState(false);
    const bottomRef = useRef(null);

    const loadComments = useCallback(async () => {
        setLoading(true);
        try {
            const data = await apiRequest(`/api/tasks/${taskId}/comments`);
            setComments(normalizeList(data));
        } catch {
            setComments([]); // degrade gracefully if endpoint not yet wired
        } finally {
            setLoading(false);
        }
    }, [taskId]);

    useEffect(() => { loadComments(); }, [loadComments]);

    useEffect(() => {
        bottomRef.current?.scrollIntoView({ behavior: 'smooth' });
    }, [comments.length]);

    async function handlePost(e) {
        e.preventDefault();
        if (!text.trim()) return;
        setPosting(true);
        try {
            await apiRequest(`/api/tasks/${taskId}/comments`, {
                method: 'POST',
                body: JSON.stringify({ content: text.trim(), userId: Number(userId) }),
            });
            setText('');
            await loadComments();
        } catch (err) {
            onError(err.message || 'Failed to post comment.');
        } finally {
            setPosting(false);
        }
    }

    return (
        <div style={{ display: 'flex', flexDirection: 'column', gap: 0 }}>
            {/* Comments list */}
            {loading && <p style={{ fontSize: 12, color: '#94a3b8', margin: 0 }}>Loading…</p>}
            {!loading && comments.length === 0 && (
                <p style={{ fontSize: 13, color: '#94a3b8', margin: '0 0 12px', fontStyle: 'italic' }}>
                    No comments yet. Blocked? Leave a note here.
                </p>
            )}
            {comments.length > 0 && (
                <div style={{ display: 'flex', flexDirection: 'column', gap: 8, marginBottom: 12, maxHeight: 200, overflowY: 'auto' }}>
                    {comments.map((c, i) => {
                        const name = c.authorName || c.authorEmail || `User ${c.userId || c.authorId || '?'}`;
                        return (
                            <div key={c.commentId || c.id || i} style={{ display: 'flex', gap: 9,
                                padding: '9px 11px', borderRadius: 10, border: '1px solid #e2e8f0', background: '#fafafa' }}>
                                <Avatar name={name} size={26} />
                                <div style={{ flex: 1 }}>
                                    <div style={{ display: 'flex', justifyContent: 'space-between', marginBottom: 4 }}>
                                        <span style={{ fontWeight: 700, fontSize: 12, color: '#0f172a' }}>{name}</span>
                                        <span style={{ fontSize: 11, color: '#94a3b8' }}>
                                            {c.createdAt ? new Date(c.createdAt).toLocaleString(undefined, { dateStyle: 'short', timeStyle: 'short' }) : ''}
                                        </span>
                                    </div>
                                    <p style={{ margin: 0, fontSize: 13, color: '#334155', lineHeight: 1.5, whiteSpace: 'pre-wrap', wordBreak: 'break-word' }}>
                                        {c.content || c.text || c.message || ''}
                                    </p>
                                </div>
                            </div>
                        );
                    })}
                    <div ref={bottomRef} />
                </div>
            )}

            {/* Post form */}
            <form onSubmit={handlePost} style={{ display: 'flex', flexDirection: 'column', gap: 7 }}>
                <textarea
                    value={text}
                    onChange={e => setText(e.target.value)}
                    placeholder="Add a comment — blocked? Note it here."
                    rows={2}
                    disabled={posting}
                    style={{ border: '1px solid #cbd5e1', borderRadius: 10, padding: '8px 10px',
                        fontSize: 13, resize: 'vertical', fontFamily: 'inherit',
                        color: '#0f172a', background: 'white', width: '100%', boxSizing: 'border-box' }}
                />
                <div style={{ display: 'flex', justifyContent: 'flex-end' }}>
                    <button className="primary-button" style={{ fontSize: 12, padding: '6px 14px' }}
                            disabled={posting || !text.trim()}>
                        {posting ? 'Posting…' : 'Post'}
                    </button>
                </div>
            </form>
        </div>
    );
}

// ─── Task detail slide panel ──────────────────────────────────────────────────

function TaskDetailPanel({ task, projectName, userId, onStatusChange, onMarkDone, markingId, onClose, onTimeLogSuccess, onError, saving }) {
    const [section, setSection] = useState('details'); // 'details' | 'comments' | 'timelog'

    const status = normSt(task.status);
    const over   = isOverdue(task.deadline, task.status);

    const TABS = [
        { id: 'details',  label: 'Details'    },
        { id: 'comments', label: 'Comments'   },
        { id: 'timelog',  label: 'Log time'   },
    ];

    return (
        <div style={{ display: 'flex', flexDirection: 'column', height: '100%' }}>
            {/* Panel header */}
            <div style={{ padding: '18px 20px', borderBottom: '1px solid #e2e8f0', flexShrink: 0,
                background: over ? '#fff5f5' : 'white' }}>
                <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'flex-start', gap: 10, marginBottom: 10 }}>
                    <div style={{ flex: 1 }}>
                        <div style={{ fontSize: 11, fontWeight: 700, textTransform: 'uppercase',
                            letterSpacing: '0.06em', color: '#94a3b8', marginBottom: 4 }}>
                            Task #{task.taskId} · {projectName}
                        </div>
                        <h3 style={{ margin: 0, fontSize: 16, color: '#0f172a', lineHeight: 1.35 }}>{task.title}</h3>
                    </div>
                    <button onClick={onClose} style={{ background: 'none', border: '1px solid #e2e8f0',
                        borderRadius: 8, padding: '4px 10px', cursor: 'pointer', color: '#64748b', fontSize: 15 }}>✕</button>
                </div>
                {/* Deadline */}
                <div style={{ marginBottom: 12 }}>
                    <DeadlineChip deadline={task.deadline} status={task.status} />
                </div>
                {/* Status chips */}
                <StatusChipRow current={status} onChange={s => onStatusChange(task.taskId, s)} saving={saving} />
            </div>

            {/* Tab bar */}
            <div style={{ display: 'flex', gap: 0, borderBottom: '1px solid #e2e8f0', background: 'white', flexShrink: 0 }}>
                {TABS.map(tab => (
                    <button
                        key={tab.id}
                        onClick={() => setSection(tab.id)}
                        style={{ flex: 1, padding: '10px 4px', border: 'none', background: 'none',
                            fontWeight: 700, fontSize: 13, cursor: 'pointer',
                            color: section === tab.id ? '#2563eb' : '#64748b',
                            borderBottom: section === tab.id ? '2px solid #2563eb' : '2px solid transparent',
                            transition: 'color 0.15s, border-color 0.15s' }}
                    >
                        {tab.label}
                    </button>
                ))}
            </div>

            {/* Scrollable body */}
            <div style={{ flex: 1, overflowY: 'auto', padding: '18px 20px' }}>

                {/* ── Details tab ── */}
                {section === 'details' && (
                    <div style={{ display: 'flex', flexDirection: 'column', gap: 18 }}>
                        {/* Meta grid */}
                        <div style={{ display: 'grid', gridTemplateColumns: '1fr 1fr', gap: 12 }}>
                            {[
                                { label: 'Priority', value: <PriorityBadge priority={task.priority} /> },
                                { label: 'Status',   value: <Status value={status} /> },
                                { label: 'Deadline', value: <DeadlineChip deadline={task.deadline} status={task.status} /> },
                                { label: 'Project',  value: <span style={{ fontSize: 13, color: '#0f172a', fontWeight: 600 }}>{projectName}</span> },
                            ].map(({ label, value }) => (
                                <div key={label} style={{ padding: '10px 12px', borderRadius: 10,
                                    border: '1px solid #e2e8f0', background: '#fafafa' }}>
                                    <div style={{ fontSize: 11, fontWeight: 700, color: '#94a3b8',
                                        textTransform: 'uppercase', letterSpacing: '0.06em', marginBottom: 6 }}>{label}</div>
                                    {value}
                                </div>
                            ))}
                        </div>

                        {/* Description */}
                        {task.description ? (
                            <div>
                                <div style={{ fontSize: 11, fontWeight: 700, color: '#94a3b8',
                                    textTransform: 'uppercase', letterSpacing: '0.06em', marginBottom: 8 }}>Description</div>
                                <p style={{ margin: 0, fontSize: 14, color: '#334155', lineHeight: 1.65,
                                    whiteSpace: 'pre-wrap', wordBreak: 'break-word' }}>{task.description}</p>
                            </div>
                        ) : (
                            <p style={{ margin: 0, fontSize: 13, color: '#94a3b8', fontStyle: 'italic' }}>No description provided.</p>
                        )}
                    </div>
                )}

                {/* ── Comments tab ── */}
                {section === 'comments' && (
                    <CommentsSection
                        taskId={task.taskId}
                        userId={userId}
                        onError={onError}
                    />
                )}

                {/* ── Time log tab ── */}
                {section === 'timelog' && (
                    <InlineTimeLog
                        task={task}
                        userId={userId}
                        onSuccess={msg => { onTimeLogSuccess(msg); }}
                        onError={onError}
                    />
                )}
            </div>

            {/* Panel footer: Mark done CTA */}
            {normSt(task.status) !== 'DONE' && (
                <div style={{ padding: '14px 20px', borderTop: '1px solid #e2e8f0', flexShrink: 0, background: 'white' }}>
                    <button
                        className="primary-button"
                        style={{ width: '100%', fontSize: 14, padding: '10px' }}
                        onClick={() => onMarkDone(task.taskId)}
                        disabled={markingId === task.taskId}
                    >
                        {markingId === task.taskId ? 'Marking done…' : '✓ Mark as DONE'}
                    </button>
                </div>
            )}
        </div>
    );
}

// ─── Empty state ──────────────────────────────────────────────────────────────

function EmptyState({ hasFilters, onClear, myView }) {
    if (hasFilters) {
        return (
            <div style={{ textAlign: 'center', padding: '48px 20px' }}>
                <div style={{ fontSize: 32, marginBottom: 10 }}>🔍</div>
                <p style={{ fontWeight: 700, color: '#0f172a', margin: '0 0 6px' }}>No tasks match this filter</p>
                <button onClick={onClear} style={{ background: 'none', border: 'none',
                    color: '#2563eb', fontSize: 14, cursor: 'pointer', fontWeight: 600, textDecoration: 'underline' }}>
                    Clear filter
                </button>
            </div>
        );
    }
    if (myView) {
        return (
            <div style={{ textAlign: 'center', padding: '48px 20px' }}>
                <div style={{ fontSize: 32, marginBottom: 10 }}>📭</div>
                <p style={{ fontWeight: 700, color: '#0f172a', margin: '0 0 6px' }}>No tasks assigned to you yet</p>
                <p style={{ color: '#64748b', margin: 0, fontSize: 14 }}>Your lead will assign tasks here.</p>
            </div>
        );
    }
    return (
        <div style={{ textAlign: 'center', padding: '48px 20px' }}>
            <div style={{ fontSize: 32, marginBottom: 10 }}>📋</div>
            <p style={{ fontWeight: 700, color: '#0f172a', margin: 0 }}>No tasks found.</p>
        </div>
    );
}

// ─── Main page ────────────────────────────────────────────────────────────────

export function DeveloperTasksPage() {
    const { auth } = useAuth();
    const userId   = auth?.userId;

    // ── Data ──
    const [allTasks,     setAllTasks]     = useState([]);
    const [projects,     setProjects]     = useState([]);
    const [timeEntries,  setTimeEntries]  = useState([]);
    const [loading,      setLoading]      = useState(false);
    const [error,        setError]        = useState('');
    const [success,      setSuccess]      = useState('');

    // ── UI state ──
    const [myView,       setMyView]       = useState(true);          // My tasks vs All tasks
    const [viewMode,     setViewMode]     = useState('list');         // 'list' | 'board'
    const [selectedTask, setSelectedTask] = useState(null);
    const [statusFilter, setStatusFilter] = useState('');
    const [markingId,    setMarkingId]    = useState(null);
    const [savingStatus, setSavingStatus] = useState(false);

    // ── Derived ──
    const projectById = useMemo(() => {
        const m = new Map();
        projects.forEach(p => m.set(String(p.projectId), p));
        return m;
    }, [projects]);

    const myTasks = useMemo(() =>
            allTasks.filter(t => String(t.assignedUserId) === String(userId)),
        [allTasks, userId]);

    const baseTasks = myView ? myTasks : allTasks;

    const visibleTasks = useMemo(() => {
        let tasks = baseTasks;
        if (statusFilter === 'OVERDUE') {
            tasks = tasks.filter(t => isOverdue(t.deadline, t.status));
        } else if (statusFilter) {
            tasks = tasks.filter(t => normSt(t.status) === statusFilter);
        }
        return tasks;
    }, [baseTasks, statusFilter]);

    // Group by project for list view
    const tasksByProject = useMemo(() => {
        const m = new Map();
        visibleTasks.forEach(t => {
            const k = String(t.projectId);
            if (!m.has(k)) m.set(k, []);
            m.get(k).push(t);
        });
        return m;
    }, [visibleTasks]);

    // ── Load data ──
    const loadData = useCallback(async () => {
        setLoading(true);
        setError('');
        const [tasksRes, projectsRes, entriesRes] = await Promise.allSettled([
            apiRequest('/api/tasks?page=0&size=1000&sort=taskId,asc'),
            apiRequest('/api/projects?page=0&size=1000&sort=projectId,asc'),
            userId ? apiRequest(`/api/time-entries/user/${userId}`) : Promise.resolve([]),
        ]);
        if (tasksRes.status === 'fulfilled')    setAllTasks(normalizeList(tasksRes.value));
        if (projectsRes.status === 'fulfilled') setProjects(normalizeList(projectsRes.value));
        if (entriesRes.status === 'fulfilled')  setTimeEntries(normalizeList(entriesRes.value));
        if (tasksRes.status === 'rejected')     setError(tasksRes.reason?.message || 'Failed to load tasks.');
        setLoading(false);
    }, [userId]);

    useEffect(() => { loadData(); }, [loadData]);

    // Keep selected task in sync with updates
    useEffect(() => {
        if (!selectedTask) return;
        const updated = allTasks.find(t => t.taskId === selectedTask.taskId);
        if (updated) setSelectedTask(updated);
    }, [allTasks]);

    // ── Task actions ──
    async function handleStatusChange(taskId, status) {
        setSavingStatus(true);
        setError('');
        try {
            await apiRequest(`/api/tasks/${taskId}/status`, {
                method: 'PATCH',
                body: JSON.stringify({ status }),
            });
            setAllTasks(prev => prev.map(t => t.taskId === taskId ? { ...t, status } : t));
            setSuccess(`Status updated to ${status}.`);
        } catch (err) {
            setError(err.message || 'Failed to update status.');
        } finally {
            setSavingStatus(false);
        }
    }

    async function handleMarkDone(taskId) {
        setMarkingId(taskId);
        setError('');
        try {
            await apiRequest(`/api/tasks/${taskId}/status`, {
                method: 'PATCH',
                body: JSON.stringify({ status: 'DONE' }),
            });
            setAllTasks(prev => prev.map(t => t.taskId === taskId ? { ...t, status: 'DONE' } : t));
            setSuccess('Task marked as DONE! 🎉');
            // Close detail if it was the selected task
            if (selectedTask?.taskId === taskId) setSelectedTask(null);
        } catch (err) {
            setError(err.message || 'Failed to mark task as done.');
        } finally {
            setMarkingId(null);
        }
    }

    function handleSelectTask(task) {
        setSelectedTask(prev => prev?.taskId === task.taskId ? null : task);
    }

    // ── Quick filter handlers ──
    const clearFilter    = ()  => setStatusFilter('');
    const filterOverdue  = ()  => setStatusFilter(statusFilter === 'OVERDUE'      ? '' : 'OVERDUE');
    const filterProgress = ()  => setStatusFilter(statusFilter === 'IN_PROGRESS'  ? '' : 'IN_PROGRESS');
    const filterBlocked  = ()  => setStatusFilter(statusFilter === 'BLOCKED'      ? '' : 'BLOCKED');

    const hasFilter = !!statusFilter;
    const groups    = [...tasksByProject.entries()];

    return (
        <div style={{ paddingBottom: 40 }}>
            <FeedbackToast error={error} success={success} info={loading ? 'Loading tasks…' : ''} />

            {/* Slide panel backdrop */}
            {selectedTask && (
                <div
                    onClick={() => setSelectedTask(null)}
                    style={{ position: 'fixed', inset: 0, background: 'rgba(15,23,42,0.25)', zIndex: 300,
                        transition: 'opacity 0.2s' }}
                />
            )}

            {/* Task detail slide panel */}
            <div style={{
                position: 'fixed', top: 0, right: 0, bottom: 0, width: 420, maxWidth: '96vw',
                background: 'white', boxShadow: '-8px 0 40px rgba(15,23,42,0.14)', zIndex: 301,
                transform: selectedTask ? 'translateX(0)' : 'translateX(100%)',
                transition: 'transform 0.25s cubic-bezier(0.4,0,0.2,1)',
                display: 'flex', flexDirection: 'column',
            }}>
                {selectedTask && (
                    <TaskDetailPanel
                        task={selectedTask}
                        projectName={projectById.get(String(selectedTask.projectId))?.name || `Project ${selectedTask.projectId}`}
                        userId={userId}
                        onStatusChange={handleStatusChange}
                        onMarkDone={handleMarkDone}
                        markingId={markingId}
                        onClose={() => setSelectedTask(null)}
                        onTimeLogSuccess={msg => { setSuccess(msg); loadData(); }}
                        onError={msg => setError(msg)}
                        saving={savingStatus}
                    />
                )}
            </div>

            {/* ── Page header ── */}
            <div className="page-header">
                <div>
                    <h2>Tasks</h2>
                    <p style={{ color: '#64748b' }}>
                        {visibleTasks.length} task{visibleTasks.length !== 1 ? 's' : ''}
                        {myView ? ' assigned to you' : ' across all projects'}
                        {hasFilter ? ' (filtered)' : ''}
                    </p>
                </div>
                <div className="button-row" style={{ alignItems: 'center' }}>
                    {/* My tasks / All tasks toggle */}
                    <div style={{ display: 'flex', borderRadius: 10, border: '1px solid #e2e8f0',
                        overflow: 'hidden', background: 'white' }}>
                        {[{ val: true, label: 'My tasks' }, { val: false, label: 'All tasks' }].map(({ val, label }) => (
                            <button
                                key={String(val)}
                                onClick={() => { setMyView(val); clearFilter(); }}
                                style={{ padding: '7px 14px', border: 'none', fontSize: 13, fontWeight: 700,
                                    cursor: 'pointer', transition: 'all 0.15s',
                                    background: myView === val ? '#0f172a' : 'white',
                                    color: myView === val ? 'white' : '#475569' }}
                            >
                                {label}
                            </button>
                        ))}
                    </div>

                    {/* List / Board toggle */}
                    <div style={{ display: 'flex', borderRadius: 10, border: '1px solid #e2e8f0',
                        overflow: 'hidden', background: 'white' }}>
                        {[{ val: 'list', icon: '☰' }, { val: 'board', icon: '⊞' }].map(({ val, icon }) => (
                            <button
                                key={val}
                                onClick={() => setViewMode(val)}
                                title={val === 'list' ? 'List view' : 'Board view'}
                                style={{ padding: '7px 13px', border: 'none', fontSize: 16, cursor: 'pointer',
                                    transition: 'all 0.15s',
                                    background: viewMode === val ? '#0f172a' : 'white',
                                    color: viewMode === val ? 'white' : '#475569' }}
                            >
                                {icon}
                            </button>
                        ))}
                    </div>

                    <button className="secondary-button" onClick={loadData} disabled={loading}
                            style={{ fontSize: 13, padding: '7px 14px' }}>
                        {loading ? 'Refreshing…' : '↻ Refresh'}
                    </button>
                </div>
            </div>

            {/* ── Today section (My Tasks only) ── */}
            {myView && (
                <TodaySection
                    myTasks={myTasks}
                    onFilterOverdue={filterOverdue}
                    onFilterInProgress={filterProgress}
                    onFilterBlocked={filterBlocked}
                />
            )}

            {/* ── Time tracking ribbon (My Tasks only) ── */}
            {myView && !loading && (
                <TimeRibbon entries={timeEntries} myTasks={myTasks} />
            )}

            {/* ── Status filter pills ── */}
            <div style={{ display: 'flex', gap: 7, marginBottom: 14, flexWrap: 'wrap', alignItems: 'center' }}>
                {[
                    { val: '',            label: `All (${baseTasks.length})` },
                    { val: 'TODO',        label: `TODO (${baseTasks.filter(t => normSt(t.status) === 'TODO').length})` },
                    { val: 'IN_PROGRESS', label: `In Progress (${baseTasks.filter(t => normSt(t.status) === 'IN_PROGRESS').length})` },
                    { val: 'BLOCKED',     label: `Blocked (${baseTasks.filter(t => normSt(t.status) === 'BLOCKED').length})` },
                    { val: 'DONE',        label: `Done (${baseTasks.filter(t => normSt(t.status) === 'DONE').length})` },
                    { val: 'OVERDUE',     label: `Overdue (${baseTasks.filter(t => isOverdue(t.deadline, t.status)).length})` },
                ].map(({ val, label }) => {
                    const active = statusFilter === val;
                    const isRed  = val === 'OVERDUE' || val === 'BLOCKED';
                    return (
                        <button key={val} onClick={() => setStatusFilter(active ? '' : val)} style={{
                            padding: '4px 12px', borderRadius: 999, fontSize: 12, fontWeight: 700,
                            cursor: 'pointer', transition: 'all 0.15s',
                            border: active ? `1.5px solid ${isRed ? '#dc2626' : '#2563eb'}` : '1.5px solid #e2e8f0',
                            background: active ? (isRed ? '#fff5f5' : '#eff6ff') : 'white',
                            color: active ? (isRed ? '#dc2626' : '#1d4ed8') : '#475569',
                        }}>
                            {label}
                        </button>
                    );
                })}
            </div>

            {/* ── Main content area ── */}
            {loading && <p className="small-text" style={{ color: '#64748b', padding: '8px 0' }}>Loading tasks…</p>}

            {!loading && visibleTasks.length === 0 && (
                <EmptyState hasFilters={hasFilter} onClear={clearFilter} myView={myView} />
            )}

            {!loading && visibleTasks.length > 0 && viewMode === 'list' && (
                <div>
                    {groups.map(([projectId, tasks]) => (
                        <ProjectGroup
                            key={projectId}
                            project={projectById.get(projectId)}
                            tasks={tasks}
                            selectedTask={selectedTask}
                            onSelectTask={setSelectedTask}
                            onMarkDone={handleMarkDone}
                            markingId={markingId}
                        />
                    ))}
                </div>
            )}

            {!loading && visibleTasks.length > 0 && viewMode === 'board' && (
                <BoardView
                    tasks={visibleTasks}
                    projectById={projectById}
                    onSelectTask={handleSelectTask}
                />
            )}
        </div>
    );
}