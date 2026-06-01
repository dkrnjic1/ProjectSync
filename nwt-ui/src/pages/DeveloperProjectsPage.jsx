import { useCallback, useEffect, useMemo, useRef, useState } from 'react';
import { apiRequest, normalizeList } from '../api/http.js';
import { useAuth } from '../auth/AuthContext.jsx';
import { FeedbackToast } from '../components/FeedbackToast.jsx';
import { Status } from '../components/Status.jsx';

// ─── Constants ────────────────────────────────────────────────────────────────

const PRIORITY_ORDER = { OVERDUE: 0, BLOCKED: 1, HIGH: 2, MEDIUM: 3, LOW: 4 };

const PRIORITY_COLORS = {
    HIGH:   { border: '#f97316', bg: '#fff7ed', badge: '#fed7aa', text: '#c2410c' },
    MEDIUM: { border: '#3b82f6', bg: '#eff6ff', badge: '#bfdbfe', text: '#1d4ed8' },
    LOW:    { border: '#94a3b8', bg: '#f8fafc', badge: '#e2e8f0', text: '#475569' },
};

// ─── Helpers ──────────────────────────────────────────────────────────────────

function todayInputValue() {
    return new Date().toISOString().slice(0, 10);
}

function formatDate(value) {
    if (!value) return 'N/A';
    const d = new Date(value);
    return Number.isNaN(d.getTime()) ? value : d.toLocaleDateString();
}

function formatMoney(value) {
    return Number(value ?? 0).toLocaleString(undefined, { minimumFractionDigits: 2, maximumFractionDigits: 2 });
}

function daysUntil(dateStr) {
    if (!dateStr) return null;
    return Math.ceil((new Date(dateStr).setHours(0,0,0,0) - new Date().setHours(0,0,0,0)) / 86400000);
}

function isOverdue(dateStr) {
    return dateStr && daysUntil(dateStr) < 0;
}

function getMonthBounds() {
    const now = new Date();
    return {
        start: new Date(now.getFullYear(), now.getMonth(), 1),
        end:   new Date(now.getFullYear(), now.getMonth() + 1, 0, 23, 59, 59, 999),
    };
}

function taskUrgencyScore(task) {
    if (isOverdue(task.dueDate)) return 0;
    if (task.status === 'BLOCKED')  return 1;
    if (task.priority === 'HIGH')   return 2;
    const d = daysUntil(task.dueDate);
    return d !== null ? 3 + d / 1000 : 10;
}

// Card accent: driven by the dev's own task urgency on this project
function projectCardAccent(myTasks) {
    if (myTasks.some(t => t.status === 'BLOCKED'))           return { color: '#dc2626', border: '#fecaca', bg: '#fff5f5' };
    if (myTasks.some(t => isOverdue(t.dueDate)))             return { color: '#dc2626', border: '#fecaca', bg: '#fff5f5' };
    if (myTasks.some(t => t.priority === 'HIGH' && t.status !== 'DONE')) return { color: '#ea580c', border: '#fed7aa', bg: '#fff7ed' };
    if (myTasks.some(t => t.status === 'IN_PROGRESS'))       return { color: '#2563eb', border: '#bfdbfe', bg: '#eff6ff' };
    if (myTasks.every(t => t.status === 'DONE') && myTasks.length > 0)  return { color: '#16a34a', border: '#bbf7d0', bg: '#f0fdf4' };
    return { color: '#64748b', border: '#e2e8f0', bg: 'white' };
}

// ─── Avatar ───────────────────────────────────────────────────────────────────

const AVATAR_COLORS = [
    ['#dbeafe', '#1d4ed8'], ['#e0e7ff', '#4338ca'], ['#fce7f3', '#be185d'],
    ['#d1fae5', '#065f46'], ['#fef3c7', '#92400e'], ['#ede9fe', '#5b21b6'],
];
function avatarColors(name) {
    let h = 0;
    for (let i = 0; i < (name || '').length; i++) h = name.charCodeAt(i) + ((h << 5) - h);
    return AVATAR_COLORS[Math.abs(h) % AVATAR_COLORS.length];
}
function Avatar({ name, size = 26 }) {
    const [bg, fg] = avatarColors(name || '?');
    return (
        <div style={{ width: size, height: size, borderRadius: '50%', background: bg, color: fg, display: 'flex', alignItems: 'center', justifyContent: 'center', fontWeight: 800, fontSize: size * 0.42, flexShrink: 0 }}>
            {(name || '?').charAt(0).toUpperCase()}
        </div>
    );
}

// ─── Deadline chip ────────────────────────────────────────────────────────────

function DeadlineChip({ dateStr, label }) {
    if (!dateStr) return null;
    const days = daysUntil(dateStr);
    const overdue = days < 0;
    const urgent  = days >= 0 && days <= 3;
    const bg    = overdue ? '#fee2e2' : urgent ? '#fef9c3' : '#f1f5f9';
    const color = overdue ? '#991b1b' : urgent ? '#854d0e' : '#475569';
    const border = overdue ? '#fecaca' : urgent ? '#fde68a' : '#e2e8f0';
    const text = overdue
        ? `${Math.abs(days)}d overdue`
        : days === 0 ? 'Due today'
            : `${days}d left`;
    return (
        <span style={{ fontSize: 11, fontWeight: 700, padding: '3px 9px', borderRadius: 999, background: bg, color, border: `1px solid ${border}` }}>
            {label ? `${label}: ` : ''}{text}
        </span>
    );
}

// ─── Progress bar ─────────────────────────────────────────────────────────────

function ProgressBar({ pct, color = '#3b82f6', showLabel = true, height = 6 }) {
    const clamped = Math.max(0, Math.min(100, Math.round(pct || 0)));
    return (
        <div style={{ display: 'flex', alignItems: 'center', gap: 8 }}>
            <div style={{ flex: 1, height, background: '#e2e8f0', borderRadius: 999, overflow: 'hidden' }}>
                <div style={{ height: '100%', width: `${clamped}%`, background: color, borderRadius: 999, transition: 'width 0.4s ease' }} />
            </div>
            {showLabel && <span style={{ fontSize: 11, fontWeight: 700, color: '#64748b', minWidth: 30 }}>{clamped}%</span>}
        </div>
    );
}

// ─── Task status quick-action button ──────────────────────────────────────────

function TaskQuickAction({ task, onStatusChange }) {
    const [loading, setLoading] = useState(false);
    const status = task.status;

    async function change(newStatus) {
        setLoading(true);
        try { await onStatusChange(task.taskId, newStatus); }
        finally { setLoading(false); }
    }

    if (loading) return <span style={{ fontSize: 11, color: '#94a3b8' }}>…</span>;

    if (status === 'TODO' || status === 'OPEN')
        return <button onClick={() => change('IN_PROGRESS')} style={qBtn('#2563eb', '#eff6ff', '#bfdbfe')}>▶ Start</button>;
    if (status === 'IN_PROGRESS')
        return <button onClick={() => change('DONE')} style={qBtn('#16a34a', '#f0fdf4', '#bbf7d0')}>✓ Done</button>;
    if (status === 'BLOCKED')
        return <button onClick={() => change('IN_PROGRESS')} style={qBtn('#d97706', '#fffbeb', '#fde68a')}>↩ Unblock</button>;
    if (status === 'DONE')
        return <span style={{ fontSize: 11, fontWeight: 700, color: '#16a34a' }}>✓ Complete</span>;
    return null;
}

function qBtn(color, bg, border) {
    return { fontSize: 11, fontWeight: 700, padding: '3px 10px', borderRadius: 7, border: `1px solid ${border}`, background: bg, color, cursor: 'pointer' };
}

// ─── Task row ─────────────────────────────────────────────────────────────────

function TaskRow({ task, onStatusChange }) {
    const colors  = PRIORITY_COLORS[task.priority] || PRIORITY_COLORS.LOW;
    const overdue = isOverdue(task.dueDate) && task.status !== 'DONE';
    const blocked = task.status === 'BLOCKED';

    const borderColor = blocked ? '#dc2626' : overdue ? '#dc2626' : colors.border;
    const bgColor     = blocked ? '#fff5f5'  : overdue ? '#fff5f5'  : colors.bg;

    return (
        <div style={{
            padding: '10px 13px', borderRadius: 10, borderLeft: `3px solid ${borderColor}`,
            background: bgColor, border: `1px solid ${blocked || overdue ? '#fecaca' : colors.badge}`,
            borderLeftColor: borderColor,
            display: 'flex', alignItems: 'flex-start', justifyContent: 'space-between', gap: 10,
        }}>
            <div style={{ flex: 1, minWidth: 0 }}>
                <div style={{ fontWeight: 600, fontSize: 13, color: '#0f172a', marginBottom: 3, overflow: 'hidden', textOverflow: 'ellipsis', whiteSpace: 'nowrap' }}>
                    {task.title}
                </div>
                <div style={{ display: 'flex', gap: 6, flexWrap: 'wrap', alignItems: 'center' }}>
                    <span style={{ fontSize: 11, fontWeight: 700, padding: '2px 7px', borderRadius: 999, background: colors.badge, color: colors.text }}>
                        {task.priority}
                    </span>
                    <span style={{ fontSize: 11, color: '#64748b' }}>{task.status.replace('_', ' ')}</span>
                    {task.dueDate && task.status !== 'DONE' && (
                        <DeadlineChip dateStr={task.dueDate} />
                    )}
                    {blocked && <span style={{ fontSize: 11, fontWeight: 700, color: '#dc2626' }}>🚫 Blocked</span>}
                </div>
            </div>
            <div style={{ flexShrink: 0 }}>
                <TaskQuickAction task={task} onStatusChange={onStatusChange} />
            </div>
        </div>
    );
}

// ─── Inline log time form ─────────────────────────────────────────────────────

function InlineTimeLog({ projectId, myEntries, onLogged, onError }) {
    const [form,        setForm]        = useState({ hours: '', description: '', workDate: todayInputValue() });
    const [activeInv,   setActiveInv]   = useState(null);
    const [checkingInv, setCheckingInv] = useState(false);
    const [saving,      setSaving]      = useState(false);

    useEffect(() => {
        if (!projectId) return;
        let cancelled = false;
        setCheckingInv(true);
        apiRequest(`/api/invoices/project/${projectId}`)
            .then(data => {
                if (cancelled) return;
                const list = Array.isArray(data) ? data : data ? [data] : [];
                setActiveInv(list.find(inv => !['PAID', 'CANCELLED'].includes(inv.status)) || null);
            })
            .catch(() => { if (!cancelled) setActiveInv(null); })
            .finally(() => { if (!cancelled) setCheckingInv(false); });
        return () => { cancelled = true; };
    }, [projectId]);

    async function handleSubmit(e) {
        e.preventDefault();
        if (!activeInv) return;
        setSaving(true);
        try {
            await apiRequest('/api/time-entries', {
                method: 'POST',
                body: JSON.stringify({
                    invoiceId:   activeInv.invoiceId,
                    hours:       Number(form.hours),
                    description: form.description,
                    workDate:    form.workDate || todayInputValue(),
                }),
            });
            setForm(p => ({ ...p, hours: '', description: '' }));
            onLogged?.();
        } catch (err) {
            onError(err.message || 'Failed to log time.');
        } finally {
            setSaving(false);
        }
    }

    // Last 3 entries this dev logged on this project
    const recentEntries = myEntries.slice(0, 3);

    return (
        <div>
            {/* Invoice resolution label */}
            <div style={{ marginBottom: 12, fontSize: 12 }}>
                {checkingInv ? (
                    <span style={{ color: '#64748b' }}>Resolving invoice…</span>
                ) : activeInv ? (
                    <span style={{ fontWeight: 700, padding: '4px 12px', borderRadius: 999, background: '#f0fdf4', color: '#15803d', border: '1px solid #bbf7d0', fontSize: 12 }}>
                        Logging to Invoice #{activeInv.invoiceId} · {activeInv.status} · ${formatMoney(activeInv.hourlyRate)}/hr
                    </span>
                ) : (
                    <span style={{ fontWeight: 700, color: '#dc2626', fontSize: 12 }}>
                        ⚠ No active invoice — ask your lead to create one for this project.
                    </span>
                )}
            </div>

            <form onSubmit={handleSubmit} style={{ display: 'flex', gap: 8, flexWrap: 'wrap', alignItems: 'flex-end' }}>
                <div className="form-row" style={{ flex: '0 0 80px' }}>
                    <label>Hours *</label>
                    <input type="number" min="0.25" step="0.25" value={form.hours} onChange={e => setForm(p => ({ ...p, hours: e.target.value }))} placeholder="2" required />
                </div>
                <div className="form-row" style={{ flex: '1 1 180px' }}>
                    <label>Description</label>
                    <input type="text" value={form.description} onChange={e => setForm(p => ({ ...p, description: e.target.value }))} placeholder="What did you work on?" />
                </div>
                <div className="form-row" style={{ flex: '0 0 140px' }}>
                    <label>Date</label>
                    <input type="date" value={form.workDate} onChange={e => setForm(p => ({ ...p, workDate: e.target.value }))} required />
                </div>
                <button
                    className="primary-button"
                    type="submit"
                    disabled={saving || !activeInv}
                    style={{ alignSelf: 'flex-end', fontSize: 13, padding: '7px 16px' }}
                >
                    {saving ? 'Logging…' : '+ Log time'}
                </button>
            </form>

            {/* Recent entries */}
            {recentEntries.length > 0 && (
                <div style={{ marginTop: 14 }}>
                    <div style={{ fontSize: 11, fontWeight: 700, textTransform: 'uppercase', letterSpacing: '0.06em', color: '#94a3b8', marginBottom: 8 }}>
                        Your recent entries on this project
                    </div>
                    <div style={{ display: 'flex', flexDirection: 'column', gap: 6 }}>
                        {recentEntries.map(e => (
                            <div key={e.timeEntryId} style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center', fontSize: 12, padding: '7px 10px', borderRadius: 8, background: '#f8fafc', border: '1px solid #e2e8f0' }}>
                                <span style={{ color: '#334155' }}>{e.description || <span style={{ color: '#94a3b8', fontStyle: 'italic' }}>No description</span>}</span>
                                <div style={{ display: 'flex', gap: 12, flexShrink: 0 }}>
                                    <strong style={{ color: '#0f172a' }}>{e.hours}h</strong>
                                    <span style={{ color: '#94a3b8' }}>{formatDate(e.workDate)}</span>
                                </div>
                            </div>
                        ))}
                    </div>
                </div>
            )}
        </div>
    );
}

// ─── Comments section ─────────────────────────────────────────────────────────

function CommentsSection({ projectId, myUserId, onError }) {
    const [comments, setComments] = useState([]);
    const [loading,  setLoading]  = useState(true);
    const [text,     setText]     = useState('');
    const [posting,  setPosting]  = useState(false);
    const [page,     setPage]     = useState(0);
    const [hasMore,  setHasMore]  = useState(false);

    const load = useCallback(async (p = 0) => {
        setLoading(true);
        try {
            const data = await apiRequest(`/api/comments/project/${projectId}/enriched?page=${p}&size=10`);
            const list = normalizeList(data);
            setComments(prev => p === 0 ? list : [...prev, ...list]);
            setHasMore(list.length === 10);
        } catch { /* silent */ }
        finally { setLoading(false); }
    }, [projectId]);

    useEffect(() => { setComments([]); setPage(0); load(0); }, [load]);

    async function handlePost(e) {
        e.preventDefault();
        if (!text.trim()) return;
        setPosting(true);
        try {
            await apiRequest(`/api/comments/project/${projectId}`, {
                method: 'POST',
                body: JSON.stringify({ content: text.trim() }),
            });
            setText('');
            await load(0);
            setPage(0);
        } catch (err) {
            onError(err.message || 'Failed to post comment.');
        } finally {
            setPosting(false);
        }
    }

    return (
        <div style={{ display: 'flex', flexDirection: 'column', gap: 12 }}>
            {/* Post form */}
            <form onSubmit={handlePost} style={{ display: 'flex', flexDirection: 'column', gap: 8 }}>
                <textarea
                    value={text}
                    onChange={e => setText(e.target.value)}
                    placeholder="Share a progress update or flag a blocker…"
                    rows={2}
                    style={{ width: '100%', padding: '9px 12px', borderRadius: 10, border: '1px solid #e2e8f0', fontSize: 13, resize: 'vertical', fontFamily: 'inherit', boxSizing: 'border-box' }}
                />
                <div>
                    <button className="primary-button" type="submit" disabled={posting || !text.trim()} style={{ fontSize: 13, padding: '7px 16px' }}>
                        {posting ? 'Posting…' : 'Post update'}
                    </button>
                </div>
            </form>

            {/* Comment list */}
            {loading && comments.length === 0 ? (
                <p className="small-text" style={{ color: '#94a3b8' }}>Loading updates…</p>
            ) : comments.length === 0 ? (
                <p className="small-text" style={{ color: '#94a3b8' }}>No updates yet. Be the first to post.</p>
            ) : (
                <div style={{ display: 'flex', flexDirection: 'column', gap: 10 }}>
                    {comments.map(c => {
                        const isMe = String(c.userId) === String(myUserId);
                        return (
                            <div key={c.commentId} style={{
                                padding: '10px 13px', borderRadius: 10,
                                background: isMe ? '#eff6ff' : '#f8fafc',
                                border: `1px solid ${isMe ? '#bfdbfe' : '#e2e8f0'}`,
                            }}>
                                <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center', marginBottom: 6 }}>
                                    <div style={{ display: 'flex', gap: 7, alignItems: 'center' }}>
                                        <Avatar name={c.fullName || c.authorName} size={20} />
                                        <span style={{ fontWeight: 700, fontSize: 12, color: '#334155' }}>
                                            {c.fullName || c.authorName}{isMe ? ' (you)' : ''}
                                        </span>
                                    </div>
                                    <span style={{ fontSize: 11, color: '#94a3b8' }}>{formatDate(c.createdAt)}</span>
                                </div>
                                <p style={{ margin: 0, fontSize: 13, color: '#334155', lineHeight: 1.5 }}>{c.content}</p>
                            </div>
                        );
                    })}
                    {hasMore && (
                        <button
                            onClick={() => { const next = page + 1; setPage(next); load(next); }}
                            style={{ fontSize: 12, padding: '5px 14px', borderRadius: 8, border: '1px solid #e2e8f0', background: 'white', cursor: 'pointer', color: '#475569', alignSelf: 'flex-start' }}
                        >
                            Load more…
                        </button>
                    )}
                </div>
            )}
        </div>
    );
}

// ─── Detail panel ─────────────────────────────────────────────────────────────

function ProjectDetailPanel({ project, myTasks, myEntriesForProject, myUserId, onStatusChange, onTimeLogged, onError }) {
    const timeLogRef = useRef(null);

    if (!project) return (
        <div style={{ display: 'flex', alignItems: 'center', justifyContent: 'center', height: '100%', color: '#94a3b8', fontSize: 14, padding: 40, textAlign: 'center' }}>
            Select a project to see your tasks and details.
        </div>
    );

    const sortedTasks    = [...myTasks].sort((a, b) => taskUrgencyScore(a) - taskUrgencyScore(b));
    const doneTasks      = myTasks.filter(t => t.status === 'DONE');
    const allDone        = myTasks.length > 0 && doneTasks.length === myTasks.length;
    const myProgressPct  = myTasks.length > 0 ? Math.round((doneTasks.length / myTasks.length) * 100) : 0;

    // Earliest non-done task deadline
    const myDeadlines    = myTasks.filter(t => t.status !== 'DONE' && t.dueDate).map(t => t.dueDate).sort();
    const myNextDeadline = myDeadlines[0] || null;

    return (
        <div style={{ display: 'flex', flexDirection: 'column', height: '100%', overflowY: 'auto' }}>

            {/* ── Section 1: Project header ── */}
            <div style={{ padding: '22px 24px', borderBottom: '1px solid #e2e8f0' }}>
                <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'flex-start', gap: 12, marginBottom: 10 }}>
                    <div>
                        <h3 style={{ margin: 0, fontSize: 18, fontWeight: 800, color: '#0f172a' }}>{project.name}</h3>
                        {project.description && (
                            <p style={{ margin: '4px 0 0', fontSize: 13, color: '#64748b', lineHeight: 1.5 }}>{project.description}</p>
                        )}
                    </div>
                    <Status value={project.status} />
                </div>

                {/* Key facts */}
                <div style={{ display: 'flex', gap: 12, flexWrap: 'wrap', marginBottom: 14 }}>
                    {project.deadline && <DeadlineChip dateStr={project.deadline} label="Project" />}
                    {project.ownerFullName && (
                        <span style={{ fontSize: 11, fontWeight: 700, padding: '3px 9px', borderRadius: 999, background: '#f1f5f9', color: '#334155', border: '1px solid #e2e8f0' }}>
                            Lead: {project.ownerFullName}
                        </span>
                    )}
                </div>

                {/* Team progress */}
                <div>
                    <div style={{ fontSize: 11, fontWeight: 700, textTransform: 'uppercase', letterSpacing: '0.06em', color: '#94a3b8', marginBottom: 6 }}>
                        Team progress
                    </div>
                    <ProgressBar pct={project.progressPercent} color="#3b82f6" />
                    <div style={{ fontSize: 11, color: '#64748b', marginTop: 4 }}>
                        {Math.round(project.progressPercent || 0)}% complete across the whole team
                    </div>
                </div>
            </div>

            {/* ── Section 2: My tasks ── */}
            <div style={{ padding: '20px 24px', borderBottom: '1px solid #e2e8f0' }}>
                <div style={{ fontWeight: 800, fontSize: 14, color: '#0f172a', marginBottom: 14 }}>My tasks on this project</div>

                {myTasks.length === 0 ? (
                    <div style={{ padding: '20px', borderRadius: 12, background: '#f8fafc', border: '1px solid #e2e8f0', textAlign: 'center', color: '#94a3b8', fontSize: 13 }}>
                        No tasks assigned to you on this project. Your lead may not have assigned work here yet.
                    </div>
                ) : allDone ? (
                    <div style={{ padding: '16px 20px', borderRadius: 12, background: '#f0fdf4', border: '1px solid #bbf7d0', fontSize: 13, fontWeight: 700, color: '#15803d', textAlign: 'center' }}>
                        🎉 All your tasks on this project are complete. Great work!
                    </div>
                ) : (
                    <div style={{ display: 'flex', flexDirection: 'column', gap: 8 }}>
                        {sortedTasks.map(task => (
                            <TaskRow key={task.taskId} task={task} onStatusChange={onStatusChange} />
                        ))}
                    </div>
                )}

                {/* My progress line */}
                {myTasks.length > 0 && !allDone && (
                    <div style={{ marginTop: 14 }}>
                        <div style={{ fontSize: 12, color: '#64748b', marginBottom: 6 }}>
                            You've completed <strong style={{ color: '#0f172a' }}>{doneTasks.length} of {myTasks.length}</strong> tasks on this project ({myProgressPct}%)
                        </div>
                        <ProgressBar pct={myProgressPct} color="#16a34a" height={4} showLabel={false} />
                    </div>
                )}

                {/* Log time link */}
                <div style={{ marginTop: 14 }}>
                    <button
                        onClick={() => timeLogRef.current?.scrollIntoView({ behavior: 'smooth' })}
                        style={{ fontSize: 12, fontWeight: 700, color: '#2563eb', background: 'none', border: 'none', cursor: 'pointer', padding: 0, textDecoration: 'underline' }}
                    >
                        ↓ Log time on this project
                    </button>
                </div>
            </div>

            {/* ── Section 3: Project updates ── */}
            <div style={{ padding: '20px 24px', borderBottom: '1px solid #e2e8f0' }}>
                <div style={{ fontWeight: 800, fontSize: 14, color: '#0f172a', marginBottom: 14 }}>Project updates</div>
                <CommentsSection projectId={project.projectId} myUserId={myUserId} onError={onError} />
            </div>

            {/* ── Section 4: Log time ── */}
            <div ref={timeLogRef} style={{ padding: '20px 24px' }}>
                <div style={{ fontWeight: 800, fontSize: 14, color: '#0f172a', marginBottom: 14 }}>Log time</div>
                <InlineTimeLog
                    projectId={project.projectId}
                    myEntries={myEntriesForProject}
                    onLogged={onTimeLogged}
                    onError={onError}
                />
            </div>
        </div>
    );
}

// ─── Project card (left column) ───────────────────────────────────────────────

function ProjectCard({ project, myTasks, isSelected, onClick }) {
    const accent = projectCardAccent(myTasks);
    const hasBlocked = myTasks.some(t => t.status === 'BLOCKED');

    const open       = myTasks.filter(t => t.status === 'TODO' || t.status === 'OPEN').length;
    const inProgress = myTasks.filter(t => t.status === 'IN_PROGRESS').length;
    const blocked    = myTasks.filter(t => t.status === 'BLOCKED').length;
    const done       = myTasks.filter(t => t.status === 'DONE').length;

    // Earliest non-done task deadline vs project deadline
    const myDeadlines    = myTasks.filter(t => t.status !== 'DONE' && t.dueDate).map(t => t.dueDate).sort();
    const myNextDeadline = myDeadlines[0] || null;
    const showMyDeadline = myNextDeadline && myNextDeadline !== project.deadline;

    return (
        <div
            onClick={onClick}
            style={{
                padding: '14px 16px', borderRadius: 14, cursor: 'pointer', userSelect: 'none',
                border: `1.5px solid ${isSelected ? accent.color : accent.border}`,
                background: isSelected ? accent.bg : 'white',
                borderLeft: `4px solid ${hasBlocked ? '#dc2626' : accent.color}`,
                boxShadow: isSelected ? `0 0 0 3px ${accent.border}` : 'none',
                transition: 'box-shadow 0.15s, border-color 0.15s',
                display: 'flex', flexDirection: 'column', gap: 10,
            }}
        >
            {/* Header */}
            <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'flex-start', gap: 8 }}>
                <div style={{ fontWeight: 700, fontSize: 14, color: '#0f172a', lineHeight: 1.3 }}>{project.name}</div>
                <Status value={project.status} />
            </div>

            {/* My tasks strip */}
            <div style={{ display: 'flex', gap: 10, fontSize: 12 }}>
                <span style={{ fontWeight: 700, color: '#475569' }}>{open} open</span>
                <span style={{ fontWeight: 700, color: '#2563eb' }}>{inProgress} in progress</span>
                <span style={{ fontWeight: 700, color: blocked > 0 ? '#dc2626' : '#94a3b8' }}>{blocked} blocked</span>
                <span style={{ fontWeight: 700, color: '#16a34a' }}>{done} done</span>
            </div>

            {/* Progress bar */}
            <ProgressBar pct={project.progressPercent} color="#3b82f6" height={5} />

            {/* Deadline chip */}
            <div style={{ display: 'flex', gap: 6, flexWrap: 'wrap' }}>
                {showMyDeadline
                    ? <DeadlineChip dateStr={myNextDeadline} label="Your next deadline" />
                    : project.deadline
                        ? <DeadlineChip dateStr={project.deadline} label="Project" />
                        : null
                }
            </div>
        </div>
    );
}

// ─── Stat strip ───────────────────────────────────────────────────────────────

function StatStrip({ projectCount, openTaskCount, blockedCount, hoursThisMonth, onBlockedClick, blockedFilterActive }) {
    const stats = [
        { label: 'Projects I\'m on',  value: projectCount,    accent: '#3b82f6', clickable: false },
        { label: 'My open tasks',     value: openTaskCount,   accent: '#0f172a', clickable: false },
        { label: 'Blocked',           value: blockedCount,    accent: blockedCount > 0 ? '#dc2626' : '#94a3b8', clickable: true  },
        { label: 'Hours this month',  value: `${hoursThisMonth}h`, accent: '#16a34a', clickable: false },
    ];
    return (
        <div style={{ display: 'flex', gap: 14, marginBottom: 20, flexWrap: 'wrap' }}>
            {stats.map(s => (
                <div
                    key={s.label}
                    onClick={s.clickable ? onBlockedClick : undefined}
                    style={{
                        flex: '1 1 160px', padding: '12px 16px', borderRadius: 12, background: 'white',
                        border: `1.5px solid ${s.clickable && blockedFilterActive ? s.accent : '#e2e8f0'}`,
                        borderTop: `3px solid ${s.accent}`,
                        cursor: s.clickable ? 'pointer' : 'default',
                        boxShadow: s.clickable && blockedFilterActive ? `0 0 0 3px ${s.accent}22` : 'none',
                        transition: 'box-shadow 0.15s',
                    }}
                >
                    <div style={{ fontSize: 11, fontWeight: 700, textTransform: 'uppercase', letterSpacing: '0.06em', color: '#94a3b8' }}>{s.label}</div>
                    <div style={{ fontSize: 24, fontWeight: 800, color: s.accent, marginTop: 6, lineHeight: 1 }}>{s.value}</div>
                    {s.clickable && <div style={{ fontSize: 11, color: '#94a3b8', marginTop: 4 }}>{blockedFilterActive ? 'Click to clear filter' : 'Click to filter'}</div>}
                </div>
            ))}
        </div>
    );
}

// ─── Main page ────────────────────────────────────────────────────────────────

export function DeveloperProjectsPage() {
    const { auth } = useAuth();
    const myUserId = auth?.userId;

    const [projects,   setProjects]   = useState([]);
    const [allTasks,   setAllTasks]   = useState([]); // developer's own tasks only
    const [myEntries,  setMyEntries]  = useState([]);
    const [users,      setUsers]      = useState([]);

    const [loading,    setLoading]    = useState(false);
    const [error,      setError]      = useState('');
    const [success,    setSuccess]    = useState('');

    // Selected project
    const [selectedId, setSelectedId] = useState(null);

    // Filters
    const [search,          setSearch]          = useState('');
    const [activeOnly,      setActiveOnly]      = useState(true);
    const [blockedFilter,   setBlockedFilter]   = useState(false);

    // ── Derived data ──

    const userById = useMemo(() => {
        const m = new Map();
        users.forEach(u => m.set(String(u.userId), u));
        return m;
    }, [users]);

    // Group tasks by projectId
    const tasksByProject = useMemo(() => {
        const m = new Map();
        allTasks.forEach(t => {
            const key = String(t.projectId);
            if (!m.has(key)) m.set(key, []);
            m.get(key).push(t);
        });
        return m;
    }, [allTasks]);

    // Group time entries by projectId
    const entriesByProject = useMemo(() => {
        const m = new Map();
        myEntries.forEach(e => {
            const key = String(e.projectId);
            if (!m.has(key)) m.set(key, []);
            m.get(key).push(e);
        });
        return m;
    }, [myEntries]);

    // Projects the dev is on (has at least one task)
    const myProjects = useMemo(() =>
            projects.filter(p => tasksByProject.has(String(p.projectId))),
        [projects, tasksByProject]);

    // Stat strip numbers
    const stats = useMemo(() => {
        const { start, end } = getMonthBounds();
        const openTasks    = allTasks.filter(t => t.status !== 'DONE' && t.status !== 'CANCELLED');
        const blockedTasks = allTasks.filter(t => t.status === 'BLOCKED');
        const hoursMonth   = myEntries
            .filter(e => { const d = new Date(e.workDate); return d >= start && d <= end; })
            .reduce((s, e) => s + (Number(e.hours) || 0), 0);
        return { projectCount: myProjects.length, openTaskCount: openTasks.length, blockedCount: blockedTasks.length, hoursThisMonth: hoursMonth };
    }, [myProjects, allTasks, myEntries]);

    // Filtered + searched project list
    const visibleProjects = useMemo(() => {
        let list = myProjects;
        if (activeOnly)    list = list.filter(p => p.status === 'ACTIVE');
        if (blockedFilter) list = list.filter(p => (tasksByProject.get(String(p.projectId)) || []).some(t => t.status === 'BLOCKED'));
        if (search.trim()) list = list.filter(p => p.name.toLowerCase().includes(search.toLowerCase()));
        return list;
    }, [myProjects, activeOnly, blockedFilter, search, tasksByProject]);

    const selectedProject = useMemo(() =>
            projects.find(p => String(p.projectId) === String(selectedId)) || null,
        [projects, selectedId]);

    const selectedTasks = useMemo(() =>
            tasksByProject.get(String(selectedId)) || [],
        [tasksByProject, selectedId]);

    const selectedEntries = useMemo(() => {
        const list = entriesByProject.get(String(selectedId)) || [];
        return [...list].sort((a, b) => new Date(b.workDate) - new Date(a.workDate));
    }, [entriesByProject, selectedId]);

    // ── Data loading ──

    const loadData = useCallback(async () => {
        setLoading(true);
        setError('');
        const [projectsRes, tasksRes, entriesRes, usersRes] = await Promise.allSettled([
            apiRequest('/api/projects?page=0&size=1000&sort=projectId,asc'),
            apiRequest(`/api/tasks?assigneeId=${myUserId}&page=0&size=500`),
            apiRequest(`/api/time-entries/user/${myUserId}?page=0&size=500`),
            apiRequest('/api/users'),
        ]);
        if (projectsRes.status === 'fulfilled') setProjects(normalizeList(projectsRes.value));
        if (tasksRes.status    === 'fulfilled') setAllTasks(normalizeList(tasksRes.value));
        if (entriesRes.status  === 'fulfilled') setMyEntries(normalizeList(entriesRes.value));
        if (usersRes.status    === 'fulfilled') setUsers(normalizeList(usersRes.value));
        if (projectsRes.status === 'rejected')  setError(projectsRes.reason?.message || 'Failed to load projects.');
        setLoading(false);
    }, [myUserId]);

    useEffect(() => { loadData(); }, [loadData]);

    // ── Task status change (optimistic) ──

    async function handleStatusChange(taskId, newStatus) {
        // Optimistic update
        setAllTasks(prev => prev.map(t => t.taskId === taskId ? { ...t, status: newStatus } : t));
        try {
            await apiRequest(`/api/tasks/${taskId}/status`, {
                method: 'PATCH',
                body: JSON.stringify({ status: newStatus }),
            });
            setSuccess('Task updated.');
        } catch (err) {
            // Revert
            setError(err.message || 'Failed to update task.');
            await loadData();
        }
    }

    // ── Render ──

    return (
        <div style={{ paddingBottom: 40 }}>
            <FeedbackToast error={error} success={success} info={loading ? 'Loading projects…' : ''} />

            {/* Page header */}
            <div className="page-header">
                <div>
                    <h2>My Projects</h2>
                    <p style={{ color: '#64748b' }}>
                        {myProjects.length} project{myProjects.length !== 1 ? 's' : ''} · {allTasks.length} task{allTasks.length !== 1 ? 's' : ''} assigned to you
                    </p>
                </div>
                <div className="button-row">
                    <button className="secondary-button" onClick={loadData} disabled={loading}>{loading ? 'Refreshing…' : '↻ Refresh'}</button>
                </div>
            </div>

            {/* ① Stat strip */}
            <StatStrip
                projectCount={stats.projectCount}
                openTaskCount={stats.openTaskCount}
                blockedCount={stats.blockedCount}
                hoursThisMonth={stats.hoursThisMonth}
                onBlockedClick={() => setBlockedFilter(v => !v)}
                blockedFilterActive={blockedFilter}
            />

            {/* ② Search + filter bar */}
            <div style={{ display: 'flex', gap: 10, marginBottom: 16, flexWrap: 'wrap', alignItems: 'center' }}>
                <input
                    type="text"
                    value={search}
                    onChange={e => setSearch(e.target.value)}
                    placeholder="Search projects…"
                    style={{ flex: '1 1 200px', padding: '8px 12px', borderRadius: 9, border: '1px solid #e2e8f0', fontSize: 13, background: 'white' }}
                />
                {[
                    { label: 'Active only',        active: activeOnly,    toggle: () => setActiveOnly(v => !v) },
                    { label: 'Has blocked tasks',  active: blockedFilter, toggle: () => setBlockedFilter(v => !v) },
                ].map(f => (
                    <button
                        key={f.label}
                        onClick={f.toggle}
                        style={{
                            padding: '7px 14px', borderRadius: 999, fontSize: 12, fontWeight: 700, cursor: 'pointer',
                            border: f.active ? '1.5px solid #2563eb' : '1.5px solid #e2e8f0',
                            background: f.active ? '#eff6ff' : 'white',
                            color: f.active ? '#1d4ed8' : '#475569',
                        }}
                    >
                        {f.label}
                    </button>
                ))}
            </div>

            {/* ③ Master-detail layout */}
            <div style={{ display: 'grid', gridTemplateColumns: '320px 1fr', gap: 16, alignItems: 'start' }}>

                {/* Left: project card list */}
                <div style={{ display: 'flex', flexDirection: 'column', gap: 10 }}>
                    {loading ? (
                        <p className="small-text" style={{ color: '#64748b' }}>Loading projects…</p>
                    ) : myProjects.length === 0 ? (
                        <div className="card" style={{ textAlign: 'center', padding: '32px 20px', color: '#94a3b8', fontSize: 13 }}>
                            You haven't been assigned to any projects yet. Your lead will add you to a project by assigning you a task.
                        </div>
                    ) : visibleProjects.length === 0 ? (
                        <div className="card" style={{ textAlign: 'center', padding: '24px 20px', color: '#94a3b8', fontSize: 13 }}>
                            No projects match the current filters.
                        </div>
                    ) : (
                        visibleProjects.map(p => (
                            <ProjectCard
                                key={p.projectId}
                                project={p}
                                myTasks={tasksByProject.get(String(p.projectId)) || []}
                                isSelected={String(p.projectId) === String(selectedId)}
                                onClick={() => setSelectedId(String(p.projectId))}
                            />
                        ))
                    )}
                </div>

                {/* Right: detail panel */}
                <div style={{
                    borderRadius: 16, border: '1px solid #e2e8f0', background: 'white',
                    minHeight: 400, position: 'sticky', top: 20, maxHeight: 'calc(100vh - 120px)', overflowY: 'auto',
                }}>
                    <ProjectDetailPanel
                        project={selectedProject}
                        myTasks={selectedTasks}
                        myEntriesForProject={selectedEntries}
                        myUserId={myUserId}
                        onStatusChange={handleStatusChange}
                        onTimeLogged={() => { setSuccess('Time logged.'); loadData(); }}
                        onError={msg => setError(msg)}
                    />
                </div>
            </div>
        </div>
    );
}