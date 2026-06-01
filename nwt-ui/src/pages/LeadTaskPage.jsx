import { useEffect, useMemo, useRef, useState, useCallback } from 'react';
import { apiRequest, normalizeList } from '../api/http.js';
import { useAuth } from '../auth/AuthContext.jsx';
import { FeedbackToast } from '../components/FeedbackToast.jsx';
import { Status } from '../components/Status.jsx';

// ─── Constants ────────────────────────────────────────────────────────────────

const TASK_STATUSES = ['TODO', 'IN_PROGRESS', 'DONE', 'BLOCKED'];
const LEGACY_TODO   = new Set(['TODO', 'ASSIGNED', 'ASSIGNMENT_PENDING', 'OPEN']);

const PRIORITY_ORDER = { HIGH: 0, MEDIUM: 1, LOW: 2 };

const PRIORITY_BORDER = {
    HIGH:   '#ef4444',
    MEDIUM: '#f59e0b',
    LOW:    '#e2e8f0',
};

const PRIORITY_BADGE = {
    HIGH:   { background: '#fee2e2', color: '#991b1b', border: '1px solid #fecaca' },
    MEDIUM: { background: '#fef9c3', color: '#854d0e', border: '1px solid #fde68a' },
    LOW:    { background: '#dcfce7', color: '#166534', border: '1px solid #bbf7d0' },
};

const AVATAR_COLORS = [
    ['#dbeafe', '#1d4ed8'],
    ['#e0e7ff', '#4338ca'],
    ['#fce7f3', '#be185d'],
    ['#d1fae5', '#065f46'],
    ['#fef3c7', '#92400e'],
    ['#ede9fe', '#5b21b6'],
];

// ─── Pure helpers ─────────────────────────────────────────────────────────────

function normalizeStatus(value) {
    const s = String(value || 'TODO').toUpperCase();
    return LEGACY_TODO.has(s) ? 'TODO' : s;
}

function formatDate(value) {
    if (!value) return null;
    const d = new Date(value);
    return Number.isNaN(d.getTime()) ? null : d.toLocaleDateString();
}

function todayInputValue() {
    return new Date().toISOString().slice(0, 10);
}

function isOverdue(deadline, status) {
    if (!deadline || normalizeStatus(status) === 'DONE') return false;
    return new Date(deadline) < new Date();
}

function daysUntil(deadline) {
    if (!deadline) return null;
    return Math.ceil((new Date(deadline) - new Date()) / 86400000);
}

function avatarColors(name) {
    let hash = 0;
    for (let i = 0; i < (name || '').length; i++) hash = name.charCodeAt(i) + ((hash << 5) - hash);
    return AVATAR_COLORS[Math.abs(hash) % AVATAR_COLORS.length];
}

function sortTasksByUrgency(tasks) {
    return [...tasks].sort((a, b) => {
        const ao = isOverdue(a.deadline, a.status) ? 0 : 1;
        const bo = isOverdue(b.deadline, b.status) ? 0 : 1;
        if (ao !== bo) return ao - bo;
        const ap = PRIORITY_ORDER[a.priority] ?? 99;
        const bp = PRIORITY_ORDER[b.priority] ?? 99;
        if (ap !== bp) return ap - bp;
        return (a.deadline ? new Date(a.deadline) : Infinity) - (b.deadline ? new Date(b.deadline) : Infinity);
    });
}

function emptyCreateForm() {
    return { title: '', projectId: '', assignedUserId: '', deadline: todayInputValue(), status: 'TODO', priority: 'MEDIUM', description: '' };
}

// ─── Small atoms ──────────────────────────────────────────────────────────────

function Avatar({ name, size = 28 }) {
    const [bg, fg] = avatarColors(name || '?');
    return (
        <div style={{ width: size, height: size, borderRadius: '50%', background: bg, color: fg, display: 'flex', alignItems: 'center', justifyContent: 'center', fontWeight: 800, fontSize: size * 0.42, flexShrink: 0 }}>
            {(name || '?').charAt(0).toUpperCase()}
        </div>
    );
}

function PriorityBadge({ priority }) {
    const s = PRIORITY_BADGE[priority] || { background: '#f1f5f9', color: '#475569', border: '1px solid #e2e8f0' };
    return (
        <span style={{ ...s, fontSize: 11, fontWeight: 700, padding: '2px 7px', borderRadius: 999, textTransform: 'uppercase', letterSpacing: '0.04em', whiteSpace: 'nowrap' }}>
            {priority || 'NONE'}
        </span>
    );
}

function DeadlineChip({ deadline, status }) {
    const overdue = isOverdue(deadline, status);
    const days    = daysUntil(deadline);
    const done    = normalizeStatus(status) === 'DONE';

    if (!deadline) return <span style={{ fontSize: 12, color: '#94a3b8' }}>No deadline</span>;

    const color = done ? '#94a3b8' : overdue ? '#dc2626' : days <= 3 ? '#d97706' : '#64748b';
    const label = done
        ? formatDate(deadline)
        : overdue
        ? `${Math.abs(days)}d overdue`
        : days === 0 ? 'Due today'
        : days <= 3 ? `${days}d left`
        : formatDate(deadline);

    return (
        <span style={{ fontSize: 12, fontWeight: overdue && !done ? 700 : 400, color, whiteSpace: 'nowrap' }}>
            {label}
        </span>
    );
}

// ─── Filter chip bar ──────────────────────────────────────────────────────────

function FilterBar({ filters, projects, onRemove, onAdd, searchQuery, onSearch }) {
    const [showProjectPicker, setShowProjectPicker] = useState(false);
    const [showStatusPicker,  setShowStatusPicker]  = useState(false);

    const projectRef = useRef(null);
    const statusRef  = useRef(null);

    // Close dropdowns when clicking outside
    useEffect(() => {
        function handler(e) {
            if (projectRef.current && !projectRef.current.contains(e.target)) setShowProjectPicker(false);
            if (statusRef.current  && !statusRef.current.contains(e.target))  setShowStatusPicker(false);
        }
        document.addEventListener('mousedown', handler);
        return () => document.removeEventListener('mousedown', handler);
    }, []);

    return (
        <div style={{ display: 'flex', gap: 8, alignItems: 'center', flexWrap: 'wrap', marginBottom: 16 }}>
            {/* Search */}
            <input
                type="text"
                placeholder="Search tasks…"
                value={searchQuery}
                onChange={e => onSearch(e.target.value)}
                style={{ border: '1px solid #cbd5e1', borderRadius: 10, padding: '7px 12px', fontSize: 13, width: 200, background: 'white' }}
            />

            {/* Active filter chips */}
            {filters.project && (
                <span style={{ display: 'inline-flex', alignItems: 'center', gap: 5, padding: '4px 10px', borderRadius: 999, background: '#eff6ff', border: '1px solid #bfdbfe', fontSize: 13, fontWeight: 600, color: '#1d4ed8' }}>
                    Project: {filters.projectLabel}
                    <button onClick={() => onRemove('project')} style={{ background: 'none', border: 'none', cursor: 'pointer', color: '#1d4ed8', fontWeight: 800, padding: '0 2px', lineHeight: 1 }}>×</button>
                </span>
            )}
            {filters.status && (
                <span style={{ display: 'inline-flex', alignItems: 'center', gap: 5, padding: '4px 10px', borderRadius: 999, background: '#f5f3ff', border: '1px solid #ddd6fe', fontSize: 13, fontWeight: 600, color: '#5b21b6' }}>
                    Status: {filters.status}
                    <button onClick={() => onRemove('status')} style={{ background: 'none', border: 'none', cursor: 'pointer', color: '#5b21b6', fontWeight: 800, padding: '0 2px', lineHeight: 1 }}>×</button>
                </span>
            )}

            {/* Add filter: project */}
            {!filters.project && (
                <div ref={projectRef} style={{ position: 'relative' }}>
                    <button
                        onClick={() => { setShowProjectPicker(v => !v); setShowStatusPicker(false); }}
                        style={{ border: '1px dashed #cbd5e1', borderRadius: 999, padding: '4px 12px', background: 'white', fontSize: 13, color: '#475569', cursor: 'pointer' }}
                    >
                        + Project
                    </button>
                    {showProjectPicker && (
                        <div style={{ position: 'absolute', top: '110%', left: 0, zIndex: 100, background: 'white', border: '1px solid #e2e8f0', borderRadius: 12, boxShadow: '0 8px 24px rgba(15,23,42,0.12)', minWidth: 220, maxHeight: 240, overflowY: 'auto', padding: 6 }}>
                            {projects.map(p => (
                                <button
                                    key={p.projectId}
                                    onClick={() => { onAdd('project', String(p.projectId), p.name); setShowProjectPicker(false); }}
                                    style={{ display: 'block', width: '100%', textAlign: 'left', background: 'none', border: 'none', padding: '8px 12px', cursor: 'pointer', borderRadius: 8, fontSize: 13, color: '#0f172a' }}
                                    onMouseEnter={e => e.target.style.background = '#f1f5f9'}
                                    onMouseLeave={e => e.target.style.background = 'none'}
                                >
                                    {p.name}
                                </button>
                            ))}
                        </div>
                    )}
                </div>
            )}

            {/* Add filter: status */}
            {!filters.status && (
                <div ref={statusRef} style={{ position: 'relative' }}>
                    <button
                        onClick={() => { setShowStatusPicker(v => !v); setShowProjectPicker(false); }}
                        style={{ border: '1px dashed #cbd5e1', borderRadius: 999, padding: '4px 12px', background: 'white', fontSize: 13, color: '#475569', cursor: 'pointer' }}
                    >
                        + Status
                    </button>
                    {showStatusPicker && (
                        <div style={{ position: 'absolute', top: '110%', left: 0, zIndex: 100, background: 'white', border: '1px solid #e2e8f0', borderRadius: 12, boxShadow: '0 8px 24px rgba(15,23,42,0.12)', minWidth: 160, padding: 6 }}>
                            {TASK_STATUSES.map(s => (
                                <button
                                    key={s}
                                    onClick={() => { onAdd('status', s, s); setShowStatusPicker(false); }}
                                    style={{ display: 'block', width: '100%', textAlign: 'left', background: 'none', border: 'none', padding: '8px 12px', cursor: 'pointer', borderRadius: 8, fontSize: 13, color: '#0f172a' }}
                                    onMouseEnter={e => e.target.style.background = '#f1f5f9'}
                                    onMouseLeave={e => e.target.style.background = 'none'}
                                >
                                    {s}
                                </button>
                            ))}
                        </div>
                    )}
                </div>
            )}

            {/* Clear all */}
            {(filters.project || filters.status || searchQuery) && (
                <button
                    onClick={() => { onRemove('all'); onSearch(''); }}
                    style={{ background: 'none', border: 'none', fontSize: 13, color: '#94a3b8', cursor: 'pointer', padding: '4px 6px', textDecoration: 'underline' }}
                >
                    Clear all
                </button>
            )}
        </div>
    );
}

// ─── Stat summary pill bar ─────────────────────────────────────────────────────

function StatPillBar({ tasks, onQuickFilter, activeQuickFilter }) {
    const total      = tasks.length;
    const inProgress = tasks.filter(t => normalizeStatus(t.status) === 'IN_PROGRESS').length;
    const blocked    = tasks.filter(t => normalizeStatus(t.status) === 'BLOCKED').length;
    const overdue    = tasks.filter(t => isOverdue(t.deadline, t.status)).length;

    const pills = [
        { key: '',            label: 'Total',       value: total,      color: '#475569',  activeColor: '#0f172a'  },
        { key: 'IN_PROGRESS', label: 'In progress', value: inProgress, color: '#2563eb',  activeColor: '#1d4ed8'  },
        { key: 'BLOCKED',     label: 'Blocked',     value: blocked,    color: blocked > 0 ? '#dc2626' : '#94a3b8', activeColor: '#b91c1c' },
        { key: 'OVERDUE',     label: 'Overdue',     value: overdue,    color: overdue > 0 ? '#dc2626' : '#94a3b8', activeColor: '#b91c1c' },
    ];

    return (
        <div style={{ display: 'flex', gap: 8, marginBottom: 16, flexWrap: 'wrap' }}>
            {pills.map(pill => {
                const isActive = activeQuickFilter === pill.key;
                return (
                    <button
                        key={pill.key}
                        onClick={() => onQuickFilter(pill.key === activeQuickFilter ? null : pill.key)}
                        style={{
                            display: 'flex', alignItems: 'center', gap: 6,
                            padding: '5px 14px', borderRadius: 999, cursor: 'pointer', transition: 'all 0.15s',
                            border: isActive ? `1.5px solid ${pill.color}` : '1.5px solid #e2e8f0',
                            background: isActive ? (pill.color + '12') : 'white',
                            fontWeight: 700, fontSize: 13, color: isActive ? pill.activeColor : pill.color,
                        }}
                    >
                        <span style={{ fontSize: 17, fontWeight: 800 }}>{pill.value}</span>
                        <span style={{ fontSize: 12, fontWeight: 500, color: isActive ? pill.activeColor : '#64748b' }}>{pill.label}</span>
                    </button>
                );
            })}
        </div>
    );
}

// ─── Inline reassign dropdown ─────────────────────────────────────────────────

function InlineReassign({ task, developers, onReassign }) {
    const [open, setOpen] = useState(false);
    const ref = useRef(null);

    useEffect(() => {
        function handler(e) { if (ref.current && !ref.current.contains(e.target)) setOpen(false); }
        document.addEventListener('mousedown', handler);
        return () => document.removeEventListener('mousedown', handler);
    }, []);

    return (
        <div ref={ref} style={{ position: 'relative', display: 'inline-block' }}>
            <button
                onClick={e => { e.stopPropagation(); setOpen(v => !v); }}
                style={{ fontSize: 11, padding: '3px 9px', borderRadius: 7, border: '1px solid #e2e8f0', background: 'white', cursor: 'pointer', color: '#475569', fontWeight: 600, whiteSpace: 'nowrap' }}
            >
                Reassign
            </button>
            {open && (
                <div style={{ position: 'absolute', right: 0, top: '110%', zIndex: 200, background: 'white', border: '1px solid #e2e8f0', borderRadius: 12, boxShadow: '0 8px 24px rgba(15,23,42,0.14)', minWidth: 180, maxHeight: 200, overflowY: 'auto', padding: 6 }}>
                    {developers.map(dev => (
                        <button
                            key={dev.userId}
                            onClick={e => { e.stopPropagation(); onReassign(task.taskId, dev.userId, dev.fullName || dev.email); setOpen(false); }}
                            style={{ display: 'flex', alignItems: 'center', gap: 8, width: '100%', textAlign: 'left', background: String(dev.userId) === String(task.assignedUserId) ? '#f1f5f9' : 'none', border: 'none', padding: '7px 10px', cursor: 'pointer', borderRadius: 8, fontSize: 13, color: '#0f172a' }}
                            onMouseEnter={e => e.currentTarget.style.background = '#f1f5f9'}
                            onMouseLeave={e => e.currentTarget.style.background = String(dev.userId) === String(task.assignedUserId) ? '#f1f5f9' : 'none'}
                        >
                            <Avatar name={dev.fullName || dev.email} size={22} />
                            <span>{dev.fullName || dev.email}</span>
                            {String(dev.userId) === String(task.assignedUserId) && <span style={{ marginLeft: 'auto', fontSize: 11, color: '#2563eb' }}>✓</span>}
                        </button>
                    ))}
                </div>
            )}
        </div>
    );
}

// ─── Single task row ──────────────────────────────────────────────────────────

function TaskRow({ task, isSelected, isChecked, onSelect, onCheck, developers, onReassign, onDelete, deletingId }) {
    const overdue    = isOverdue(task.deadline, task.status);
    const status     = normalizeStatus(task.status);
    const assignee   = task.assignedUserFullName || task.assignedUserEmail || (task.assignedUserId ? `User ${task.assignedUserId}` : 'Unassigned');
    const borderLeft = `3px solid ${PRIORITY_BORDER[task.priority] || '#e2e8f0'}`;

    return (
        <div
            onClick={() => onSelect(task)}
            style={{
                display: 'flex', alignItems: 'center', gap: 10,
                padding: '10px 14px', borderRadius: 11, cursor: 'pointer',
                borderLeft,
                border: isSelected
                    ? '1.5px solid #2563eb'
                    : overdue
                    ? '1px solid #fecaca'
                    : '1px solid #e2e8f0',
                borderLeftWidth: isSelected ? undefined : 3,
                background: isSelected ? '#eff6ff' : overdue ? '#fff5f5' : '#fafafa',
                transition: 'background 0.12s',
            }}
        >
            {/* Checkbox */}
            <input
                type="checkbox"
                checked={isChecked}
                onChange={e => { e.stopPropagation(); onCheck(task.taskId, e.target.checked); }}
                onClick={e => e.stopPropagation()}
                style={{ width: 15, height: 15, flexShrink: 0, cursor: 'pointer', accentColor: '#2563eb' }}
            />

            {/* Left: title + assignee */}
            <div style={{ flex: 1, minWidth: 0 }}>
                <div style={{ fontWeight: 600, fontSize: 13, color: '#0f172a', marginBottom: 3, overflow: 'hidden', textOverflow: 'ellipsis', whiteSpace: 'nowrap' }}>
                    {task.title}
                </div>
                <div style={{ display: 'flex', alignItems: 'center', gap: 5 }}>
                    <Avatar name={assignee} size={18} />
                    <span className="small-text" style={{ overflow: 'hidden', textOverflow: 'ellipsis', whiteSpace: 'nowrap', maxWidth: 140 }}>{assignee}</span>
                </div>
            </div>

            {/* Right: badges + actions */}
            <div style={{ display: 'flex', alignItems: 'center', gap: 7, flexShrink: 0, flexWrap: 'wrap', justifyContent: 'flex-end' }}>
                <PriorityBadge priority={task.priority} />
                <DeadlineChip deadline={task.deadline} status={task.status} />
                <Status value={status} />
                <InlineReassign task={task} developers={developers} onReassign={onReassign} />
                <button
                    onClick={e => { e.stopPropagation(); onDelete(task.taskId); }}
                    disabled={deletingId === task.taskId}
                    title="Delete task"
                    style={{ fontSize: 13, padding: '3px 7px', borderRadius: 7, border: '1px solid #fecaca', background: '#fff5f5', color: '#dc2626', cursor: 'pointer', fontWeight: 700, lineHeight: 1 }}
                >
                    {deletingId === task.taskId ? '…' : '×'}
                </button>
            </div>
        </div>
    );
}

// ─── Project group section ─────────────────────────────────────────────────────

function ProjectGroup({ project, tasks, selectedTask, checkedIds, developers, onSelectTask, onCheckTask, onReassign, onDelete, deletingId }) {
    const [collapsed, setCollapsed] = useState(false);

    const done    = tasks.filter(t => normalizeStatus(t.status) === 'DONE').length;
    const blocked = tasks.filter(t => normalizeStatus(t.status) === 'BLOCKED').length;
    const overdueCount = tasks.filter(t => isOverdue(t.deadline, t.status)).length;
    const progress = project?.progressPercent ?? (tasks.length ? Math.round((done / tasks.length) * 100) : 0);
    const sorted  = sortTasksByUrgency(tasks);

    const groupChecked = tasks.length > 0 && tasks.every(t => checkedIds.has(t.taskId));
    const groupIndet  = !groupChecked && tasks.some(t => checkedIds.has(t.taskId));

    function handleGroupCheck(e) {
        tasks.forEach(t => onCheckTask(t.taskId, e.target.checked));
    }

    return (
        <div style={{ marginBottom: 14 }}>
            {/* Group header */}
            <div
                style={{ display: 'flex', alignItems: 'center', gap: 10, padding: '8px 12px', borderRadius: 10, background: 'white', border: '1px solid #e2e8f0', marginBottom: collapsed ? 0 : 8, cursor: 'pointer', userSelect: 'none' }}
                onClick={() => setCollapsed(v => !v)}
            >
                {/* Group checkbox */}
                <input
                    type="checkbox"
                    checked={groupChecked}
                    ref={el => { if (el) el.indeterminate = groupIndet; }}
                    onChange={handleGroupCheck}
                    onClick={e => e.stopPropagation()}
                    style={{ width: 15, height: 15, flexShrink: 0, cursor: 'pointer', accentColor: '#2563eb' }}
                />

                {/* Collapse toggle */}
                <span style={{ fontSize: 12, color: '#94a3b8', flexShrink: 0 }}>{collapsed ? '▶' : '▼'}</span>

                {/* Project name */}
                <span style={{ fontWeight: 700, fontSize: 14, color: '#0f172a', flex: 1 }}>
                    {project?.name || `Project ${tasks[0]?.projectId}`}
                </span>

                {/* Mini progress bar */}
                <div style={{ width: 80, height: 6, background: '#e2e8f0', borderRadius: 999, overflow: 'hidden', flexShrink: 0 }}>
                    <div style={{ height: '100%', width: `${progress}%`, background: progress >= 80 ? '#22c55e' : progress >= 40 ? '#3b82f6' : '#f59e0b', borderRadius: 999 }} />
                </div>
                <span style={{ fontSize: 12, color: '#64748b', flexShrink: 0 }}>{progress}%</span>

                {/* Summary badges */}
                <span style={{ fontSize: 12, color: '#64748b', whiteSpace: 'nowrap', flexShrink: 0 }}>
                    {done}/{tasks.length} done
                    {blocked > 0 && <span style={{ marginLeft: 6, color: '#dc2626', fontWeight: 700 }}>· {blocked} blocked</span>}
                    {overdueCount > 0 && <span style={{ marginLeft: 6, color: '#dc2626', fontWeight: 700 }}>· {overdueCount} overdue</span>}
                </span>
            </div>

            {/* Task rows */}
            {!collapsed && (
                <div style={{ display: 'flex', flexDirection: 'column', gap: 5, paddingLeft: 12 }}>
                    {sorted.map(task => (
                        <TaskRow
                            key={task.taskId}
                            task={task}
                            isSelected={selectedTask?.taskId === task.taskId}
                            isChecked={checkedIds.has(task.taskId)}
                            onSelect={onSelectTask}
                            onCheck={onCheckTask}
                            developers={developers}
                            onReassign={onReassign}
                            onDelete={onDelete}
                            deletingId={deletingId}
                        />
                    ))}
                </div>
            )}
        </div>
    );
}

// ─── Task detail / right panel ────────────────────────────────────────────────

function TaskDetailPanel({ task, developers, onStatusChange, onReassign, onDelete, onClose, deletingId }) {
    const status   = normalizeStatus(task.status);
    const assignee = task.assignedUserFullName || task.assignedUserEmail || (task.assignedUserId ? `User ${task.assignedUserId}` : 'Unassigned');

    return (
        <div style={{ display: 'flex', flexDirection: 'column', height: '100%' }}>
            {/* Header */}
            <div style={{ padding: '18px 20px', borderBottom: '1px solid #e2e8f0', display: 'flex', justifyContent: 'space-between', alignItems: 'flex-start', gap: 10 }}>
                <div style={{ flex: 1 }}>
                    <div style={{ fontSize: 11, fontWeight: 700, textTransform: 'uppercase', letterSpacing: '0.06em', color: '#94a3b8', marginBottom: 6 }}>Task #{task.taskId}</div>
                    <h3 style={{ margin: 0, fontSize: 17, color: '#0f172a', lineHeight: 1.35 }}>{task.title}</h3>
                </div>
                <button onClick={onClose} style={{ background: 'none', border: '1px solid #e2e8f0', borderRadius: 8, padding: '4px 10px', cursor: 'pointer', color: '#64748b', fontSize: 16 }}>✕</button>
            </div>

            {/* Body */}
            <div style={{ padding: '18px 20px', flex: 1, overflowY: 'auto', display: 'flex', flexDirection: 'column', gap: 18 }}>

                {/* Meta grid */}
                <div style={{ display: 'grid', gridTemplateColumns: '1fr 1fr', gap: 14 }}>
                    <div>
                        <div style={{ fontSize: 11, fontWeight: 700, color: '#94a3b8', textTransform: 'uppercase', letterSpacing: '0.06em', marginBottom: 5 }}>Status</div>
                        <select
                            value={status}
                            onChange={e => onStatusChange(task.taskId, e.target.value)}
                            style={{ width: '100%', border: '1px solid #cbd5e1', borderRadius: 9, padding: '7px 10px', fontSize: 13, background: 'white', cursor: 'pointer' }}
                        >
                            {TASK_STATUSES.map(s => <option key={s} value={s}>{s}</option>)}
                        </select>
                    </div>

                    <div>
                        <div style={{ fontSize: 11, fontWeight: 700, color: '#94a3b8', textTransform: 'uppercase', letterSpacing: '0.06em', marginBottom: 5 }}>Priority</div>
                        <PriorityBadge priority={task.priority} />
                    </div>

                    <div>
                        <div style={{ fontSize: 11, fontWeight: 700, color: '#94a3b8', textTransform: 'uppercase', letterSpacing: '0.06em', marginBottom: 5 }}>Assignee</div>
                        <div style={{ display: 'flex', alignItems: 'center', gap: 7 }}>
                            <Avatar name={assignee} size={24} />
                            <span style={{ fontSize: 13, color: '#0f172a' }}>{assignee}</span>
                        </div>
                    </div>

                    <div>
                        <div style={{ fontSize: 11, fontWeight: 700, color: '#94a3b8', textTransform: 'uppercase', letterSpacing: '0.06em', marginBottom: 5 }}>Deadline</div>
                        <DeadlineChip deadline={task.deadline} status={task.status} />
                    </div>
                </div>

                {/* Description */}
                {task.description && (
                    <div>
                        <div style={{ fontSize: 11, fontWeight: 700, color: '#94a3b8', textTransform: 'uppercase', letterSpacing: '0.06em', marginBottom: 8 }}>Description</div>
                        <p style={{ margin: 0, fontSize: 14, color: '#334155', lineHeight: 1.6, whiteSpace: 'pre-wrap' }}>{task.description}</p>
                    </div>
                )}

                {/* Reassign section */}
                <div>
                    <div style={{ fontSize: 11, fontWeight: 700, color: '#94a3b8', textTransform: 'uppercase', letterSpacing: '0.06em', marginBottom: 8 }}>Reassign to</div>
                    <div style={{ display: 'flex', flexDirection: 'column', gap: 5, maxHeight: 180, overflowY: 'auto' }}>
                        {developers.map(dev => {
                            const isCurrent = String(dev.userId) === String(task.assignedUserId);
                            const devName   = dev.fullName || dev.email;
                            return (
                                <button
                                    key={dev.userId}
                                    onClick={() => onReassign(task.taskId, dev.userId, devName)}
                                    style={{ display: 'flex', alignItems: 'center', gap: 9, padding: '7px 10px', borderRadius: 9, border: isCurrent ? '1.5px solid #2563eb' : '1px solid #e2e8f0', background: isCurrent ? '#eff6ff' : 'white', cursor: 'pointer', textAlign: 'left', width: '100%', transition: 'background 0.12s' }}
                                >
                                    <Avatar name={devName} size={24} />
                                    <span style={{ fontSize: 13, color: '#0f172a', flex: 1 }}>{devName}</span>
                                    {isCurrent && <span style={{ fontSize: 11, color: '#2563eb', fontWeight: 700 }}>Current</span>}
                                </button>
                            );
                        })}
                    </div>
                </div>
            </div>

            {/* Footer */}
            <div style={{ padding: '14px 20px', borderTop: '1px solid #e2e8f0', display: 'flex', justifyContent: 'flex-end' }}>
                <button
                    onClick={() => onDelete(task.taskId)}
                    disabled={deletingId === task.taskId}
                    style={{ fontSize: 13, padding: '7px 16px', borderRadius: 9, border: '1px solid #fecaca', background: '#fff5f5', color: '#dc2626', cursor: 'pointer', fontWeight: 700 }}
                >
                    {deletingId === task.taskId ? 'Deleting…' : '🗑 Delete task'}
                </button>
            </div>
        </div>
    );
}

// ─── Create task slide panel ──────────────────────────────────────────────────

function CreateTaskPanel({ open, onClose, projects, allUsers, allTasks, onCreated, onError }) {
    const { auth } = useAuth();
    const [form, setForm] = useState(emptyCreateForm);
    const [saving, setSaving] = useState(false);

    // Reset when opened
    useEffect(() => { if (open) setForm(emptyCreateForm()); }, [open]);

    function handleChange(e) {
        const { name, value } = e.target;
        setForm(prev => ({ ...prev, [name]: value }));
    }

    // Auto-filter developers: those who have tasks on the selected project
    const suggestedDevelopers = useMemo(() => {
        const allDevs = allUsers.filter(u => u.roleName === 'DEVELOPER' || u.role === 'DEVELOPER');
        if (!form.projectId) return allDevs;

        const devIdsOnProject = new Set(
            allTasks
                .filter(t => String(t.projectId) === String(form.projectId) && t.assignedUserId)
                .map(t => String(t.assignedUserId))
        );

        if (devIdsOnProject.size === 0) return allDevs;

        // Put project devs first, then the rest separated by a visual divider concept (handled by optgroup)
        const onProject = allDevs.filter(d => devIdsOnProject.has(String(d.userId)));
        const others    = allDevs.filter(d => !devIdsOnProject.has(String(d.userId)));
        return { onProject, others };
    }, [form.projectId, allUsers, allTasks]);

    const devGroups = Array.isArray(suggestedDevelopers)
        ? { onProject: [], others: suggestedDevelopers }
        : suggestedDevelopers;

    async function handleSubmit(e) {
        e.preventDefault();
        setSaving(true);
        try {
            const created = await apiRequest('/api/tasks', {
                method: 'POST',
                body: JSON.stringify({
                    title: form.title,
                    projectId: Number(form.projectId),
                    assignedUserId: form.assignedUserId ? Number(form.assignedUserId) : null,
                    deadline: form.deadline || todayInputValue(),
                    status: form.status || 'TODO',
                    description: form.description || null,
                    priority: form.priority || 'MEDIUM',
                }),
            });
            onCreated(created);
            onClose();
        } catch (err) {
            onError(err.message || 'Failed to create task.');
        } finally {
            setSaving(false);
        }
    }

    return (
        <>
            {/* Backdrop */}
            <div
                onClick={onClose}
                style={{ position: 'fixed', inset: 0, background: 'rgba(15,23,42,0.3)', zIndex: 300, opacity: open ? 1 : 0, pointerEvents: open ? 'all' : 'none', transition: 'opacity 0.2s' }}
            />
            {/* Slide panel */}
            <div style={{
                position: 'fixed', top: 0, right: 0, bottom: 0, width: 420, maxWidth: '95vw',
                background: 'white', boxShadow: '-8px 0 40px rgba(15,23,42,0.14)', zIndex: 301,
                transform: open ? 'translateX(0)' : 'translateX(100%)',
                transition: 'transform 0.25s cubic-bezier(0.4, 0, 0.2, 1)',
                display: 'flex', flexDirection: 'column',
            }}>
                <div style={{ padding: '20px 24px', borderBottom: '1px solid #e2e8f0', display: 'flex', justifyContent: 'space-between', alignItems: 'center' }}>
                    <h3 style={{ margin: 0, fontSize: 18, color: '#0f172a' }}>Create task</h3>
                    <button onClick={onClose} style={{ background: 'none', border: '1px solid #e2e8f0', borderRadius: 8, padding: '4px 10px', cursor: 'pointer', color: '#64748b', fontSize: 16 }}>✕</button>
                </div>

                <form className="form-grid" onSubmit={handleSubmit} style={{ flex: 1, overflowY: 'auto', padding: '20px 24px' }}>
                    <div className="form-row">
                        <label>Title *</label>
                        <input name="title" value={form.title} onChange={handleChange} placeholder="Implement login page" required />
                    </div>

                    <div className="form-row">
                        <label>Project *</label>
                        <select name="projectId" value={form.projectId} onChange={handleChange} required>
                            <option value="">Select project…</option>
                            {projects.map(p => <option key={p.projectId} value={p.projectId}>{p.name}</option>)}
                        </select>
                    </div>

                    <div className="form-row">
                        <label>Assign to {form.projectId && devGroups.onProject.length > 0 ? `(${devGroups.onProject.length} on this project)` : ''}</label>
                        <select name="assignedUserId" value={form.assignedUserId} onChange={handleChange}>
                            <option value="">Unassigned</option>
                            {devGroups.onProject.length > 0 && (
                                <optgroup label="On this project">
                                    {devGroups.onProject.map(d => <option key={d.userId} value={d.userId}>{d.fullName || d.email}</option>)}
                                </optgroup>
                            )}
                            {devGroups.others.length > 0 && (
                                <optgroup label={devGroups.onProject.length > 0 ? 'Other developers' : 'Developers'}>
                                    {devGroups.others.map(d => <option key={d.userId} value={d.userId}>{d.fullName || d.email}</option>)}
                                </optgroup>
                            )}
                        </select>
                    </div>

                    <div style={{ display: 'grid', gridTemplateColumns: '1fr 1fr', gap: 12 }}>
                        <div className="form-row">
                            <label>Priority</label>
                            <select name="priority" value={form.priority} onChange={handleChange}>
                                <option value="LOW">LOW</option>
                                <option value="MEDIUM">MEDIUM</option>
                                <option value="HIGH">HIGH</option>
                            </select>
                        </div>
                        <div className="form-row">
                            <label>Status</label>
                            <select name="status" value={form.status} onChange={handleChange}>
                                {TASK_STATUSES.map(s => <option key={s} value={s}>{s}</option>)}
                            </select>
                        </div>
                    </div>

                    <div className="form-row">
                        <label>Deadline</label>
                        <input name="deadline" type="date" value={form.deadline} onChange={handleChange} />
                    </div>

                    <div className="form-row">
                        <label>Description</label>
                        <textarea name="description" value={form.description} onChange={handleChange} placeholder="Task description…" rows={4} />
                    </div>

                    <div style={{ display: 'flex', gap: 10, paddingTop: 4 }}>
                        <button className="primary-button" style={{ flex: 1 }} disabled={saving}>{saving ? 'Creating…' : 'Create task'}</button>
                        <button className="secondary-button" type="button" onClick={onClose}>Cancel</button>
                    </div>
                </form>
            </div>
        </>
    );
}

// ─── Bulk action floating bar ─────────────────────────────────────────────────

function BulkActionBar({ checkedIds, allTasks, developers, onBulkReassign, onBulkDelete, onBulkDone, onClear }) {
    const count = checkedIds.size;
    const [showReassignPicker, setShowReassignPicker] = useState(false);
    const [confirmDelete,      setConfirmDelete]      = useState(false);
    const ref = useRef(null);

    useEffect(() => {
        function handler(e) { if (ref.current && !ref.current.contains(e.target)) { setShowReassignPicker(false); setConfirmDelete(false); } }
        document.addEventListener('mousedown', handler);
        return () => document.removeEventListener('mousedown', handler);
    }, []);

    if (count === 0) return null;

    return (
        <div ref={ref} style={{ position: 'fixed', bottom: 28, left: '50%', transform: 'translateX(-50%)', zIndex: 400, background: '#0f172a', color: 'white', borderRadius: 16, padding: '12px 20px', display: 'flex', alignItems: 'center', gap: 14, boxShadow: '0 8px 32px rgba(15,23,42,0.35)', userSelect: 'none' }}>
            <span style={{ fontSize: 13, fontWeight: 700 }}>{count} task{count > 1 ? 's' : ''} selected</span>

            <div style={{ width: 1, height: 20, background: '#334155' }} />

            {/* Reassign */}
            <div style={{ position: 'relative' }}>
                <button
                    onClick={() => { setShowReassignPicker(v => !v); setConfirmDelete(false); }}
                    style={{ background: '#1e293b', border: '1px solid #334155', color: 'white', borderRadius: 9, padding: '6px 14px', cursor: 'pointer', fontSize: 13, fontWeight: 600 }}
                >
                    Reassign
                </button>
                {showReassignPicker && (
                    <div style={{ position: 'absolute', bottom: '120%', left: 0, background: 'white', border: '1px solid #e2e8f0', borderRadius: 12, boxShadow: '0 8px 24px rgba(15,23,42,0.18)', minWidth: 180, maxHeight: 200, overflowY: 'auto', padding: 6 }}>
                        {developers.map(dev => (
                            <button
                                key={dev.userId}
                                onClick={() => { onBulkReassign(dev.userId, dev.fullName || dev.email); setShowReassignPicker(false); }}
                                style={{ display: 'flex', alignItems: 'center', gap: 8, width: '100%', textAlign: 'left', background: 'none', border: 'none', padding: '7px 10px', cursor: 'pointer', borderRadius: 8, fontSize: 13, color: '#0f172a' }}
                                onMouseEnter={e => e.currentTarget.style.background = '#f1f5f9'}
                                onMouseLeave={e => e.currentTarget.style.background = 'none'}
                            >
                                <Avatar name={dev.fullName || dev.email} size={22} />
                                {dev.fullName || dev.email}
                            </button>
                        ))}
                    </div>
                )}
            </div>

            {/* Mark all done */}
            <button
                onClick={onBulkDone}
                style={{ background: '#166534', border: 'none', color: 'white', borderRadius: 9, padding: '6px 14px', cursor: 'pointer', fontSize: 13, fontWeight: 600 }}
            >
                Mark done
            </button>

            {/* Delete */}
            {!confirmDelete ? (
                <button
                    onClick={() => setConfirmDelete(true)}
                    style={{ background: '#7f1d1d', border: 'none', color: 'white', borderRadius: 9, padding: '6px 14px', cursor: 'pointer', fontSize: 13, fontWeight: 600 }}
                >
                    Delete
                </button>
            ) : (
                <div style={{ display: 'flex', gap: 6, alignItems: 'center' }}>
                    <span style={{ fontSize: 12, color: '#fca5a5' }}>Delete {count}?</span>
                    <button onClick={() => { onBulkDelete(); setConfirmDelete(false); }} style={{ background: '#dc2626', border: 'none', color: 'white', borderRadius: 9, padding: '5px 12px', cursor: 'pointer', fontSize: 13, fontWeight: 700 }}>Yes</button>
                    <button onClick={() => setConfirmDelete(false)} style={{ background: '#334155', border: 'none', color: 'white', borderRadius: 9, padding: '5px 10px', cursor: 'pointer', fontSize: 13 }}>No</button>
                </div>
            )}

            <div style={{ width: 1, height: 20, background: '#334155' }} />

            {/* Deselect */}
            <button onClick={onClear} style={{ background: 'none', border: 'none', color: '#94a3b8', cursor: 'pointer', fontSize: 18, lineHeight: 1, padding: '0 2px' }}>×</button>
        </div>
    );
}

// ─── Main page ────────────────────────────────────────────────────────────────

export function LeadTasksPage() {
    const { auth } = useAuth();

    const [allTasks,  setAllTasks]  = useState([]);
    const [projects,  setProjects]  = useState([]);
    const [users,     setUsers]     = useState([]);

    const [loading,    setLoading]    = useState(false);
    const [error,      setError]      = useState('');
    const [success,    setSuccess]    = useState('');

    const [selectedTask,  setSelectedTask]  = useState(null);
    const [checkedIds,    setCheckedIds]    = useState(new Set());
    const [deletingId,    setDeletingId]    = useState(null);

    const [showCreatePanel, setShowCreatePanel] = useState(false);

    // Filters
    const [filters,         setFilters]         = useState({ project: '', projectLabel: '', status: '' });
    const [quickFilter,     setQuickFilter]      = useState(null); // 'IN_PROGRESS' | 'BLOCKED' | 'OVERDUE' | null
    const [searchQuery,     setSearchQuery]      = useState('');

    // ── Derived ──

    const projectById = useMemo(() => {
        const m = new Map();
        projects.forEach(p => m.set(String(p.projectId), p));
        return m;
    }, [projects]);

    const developers = useMemo(() =>
        users.filter(u => u.roleName === 'DEVELOPER' || u.role === 'DEVELOPER'),
    [users]);

    const filteredTasks = useMemo(() => {
        let tasks = allTasks;

        if (filters.project)  tasks = tasks.filter(t => String(t.projectId) === filters.project);
        if (filters.status)   tasks = tasks.filter(t => normalizeStatus(t.status) === filters.status);

        if (quickFilter === 'IN_PROGRESS') tasks = tasks.filter(t => normalizeStatus(t.status) === 'IN_PROGRESS');
        else if (quickFilter === 'BLOCKED') tasks = tasks.filter(t => normalizeStatus(t.status) === 'BLOCKED');
        else if (quickFilter === 'OVERDUE') tasks = tasks.filter(t => isOverdue(t.deadline, t.status));

        if (searchQuery.trim()) {
            const q = searchQuery.toLowerCase();
            tasks = tasks.filter(t =>
                t.title.toLowerCase().includes(q) ||
                (t.description || '').toLowerCase().includes(q)
            );
        }

        return tasks;
    }, [allTasks, filters, quickFilter, searchQuery]);

    // Group by project
    const tasksByProject = useMemo(() => {
        const groups = new Map();
        filteredTasks.forEach(t => {
            const key = String(t.projectId);
            if (!groups.has(key)) groups.set(key, []);
            groups.get(key).push(t);
        });
        return groups;
    }, [filteredTasks]);

    // ── Data loading ──

    const loadData = useCallback(async () => {
        setLoading(true);
        setError('');
        const [tasksRes, projectsRes, usersRes] = await Promise.allSettled([
            apiRequest('/api/tasks?page=0&size=1000&sort=taskId,asc'),
            apiRequest('/api/projects?page=0&size=1000&sort=projectId,asc'),
            apiRequest('/api/users'),
        ]);

        if (tasksRes.status === 'fulfilled')    setAllTasks(normalizeList(tasksRes.value));
        if (projectsRes.status === 'fulfilled') setProjects(normalizeList(projectsRes.value));
        if (usersRes.status === 'fulfilled')    setUsers(normalizeList(usersRes.value));

        if (tasksRes.status === 'rejected')     setError(tasksRes.reason?.message || 'Failed to load tasks.');
        setLoading(false);
    }, []);

    useEffect(() => { loadData(); }, [loadData]);

    // ── Filter handlers ──

    function handleFilterAdd(type, value, label) {
        setFilters(prev => ({
            ...prev,
            [type]: value,
            ...(type === 'project' ? { projectLabel: label } : {}),
        }));
        setQuickFilter(null);
    }

    function handleFilterRemove(type) {
        if (type === 'all') {
            setFilters({ project: '', projectLabel: '', status: '' });
            setQuickFilter(null);
        } else {
            setFilters(prev => ({ ...prev, [type]: '', ...(type === 'project' ? { projectLabel: '' } : {}) }));
        }
    }

    function handleQuickFilter(key) {
        setQuickFilter(key);
        // Clear status filter when using quick filter to avoid conflicts
        if (key) setFilters(prev => ({ ...prev, status: '' }));
    }

    // ── Checkbox handlers ──

    function handleCheckTask(taskId, checked) {
        setCheckedIds(prev => {
            const next = new Set(prev);
            checked ? next.add(taskId) : next.delete(taskId);
            return next;
        });
    }

    // ── Task actions ──

    async function handleStatusChange(taskId, status) {
        setError(''); setSuccess('');
        try {
            await apiRequest(`/api/tasks/${taskId}/status`, { method: 'PATCH', body: JSON.stringify({ status }) });
            setAllTasks(prev => prev.map(t => t.taskId === taskId ? { ...t, status } : t));
            if (selectedTask?.taskId === taskId) setSelectedTask(prev => ({ ...prev, status }));
            setSuccess(`Status updated to ${status}.`);
        } catch (err) {
            setError(err.message || 'Failed to update status.');
        }
    }

    async function handleReassign(taskId, userId, userName) {
        setError(''); setSuccess('');
        try {
            await apiRequest(`/api/tasks/${taskId}`, {
                method: 'PATCH',
                body: JSON.stringify({ assignedUserId: Number(userId) }),
            });
            setAllTasks(prev => prev.map(t => t.taskId === taskId ? { ...t, assignedUserId: userId, assignedUserFullName: userName } : t));
            if (selectedTask?.taskId === taskId) setSelectedTask(prev => ({ ...prev, assignedUserId: userId, assignedUserFullName: userName }));
            setSuccess(`Reassigned to ${userName}.`);
        } catch (err) {
            setError(err.message || 'Failed to reassign task.');
        }
    }

    async function handleDelete(taskId) {
        setDeletingId(taskId);
        setError(''); setSuccess('');
        try {
            await apiRequest(`/api/tasks/${taskId}`, { method: 'DELETE' });
            setAllTasks(prev => prev.filter(t => t.taskId !== taskId));
            if (selectedTask?.taskId === taskId) setSelectedTask(null);
            setCheckedIds(prev => { const n = new Set(prev); n.delete(taskId); return n; });
            setSuccess('Task deleted.');
        } catch (err) {
            setError(err.message || 'Failed to delete task.');
        } finally {
            setDeletingId(null);
        }
    }

    function handleTaskCreated(newTask) {
        // Optimistic insert — normalise minimal fields
        setAllTasks(prev => [newTask, ...prev]);
        setSuccess('Task created successfully.');
    }

    // ── Bulk actions ──

    async function handleBulkReassign(userId, userName) {
        const ids = [...checkedIds];
        setError(''); setSuccess('');
        try {
            await Promise.all(ids.map(id =>
                apiRequest(`/api/tasks/${id}`, { method: 'PATCH', body: JSON.stringify({ assignedUserId: Number(userId) }) })
            ));
            setAllTasks(prev => prev.map(t => checkedIds.has(t.taskId) ? { ...t, assignedUserId: userId, assignedUserFullName: userName } : t));
            setCheckedIds(new Set());
            setSuccess(`${ids.length} task${ids.length > 1 ? 's' : ''} reassigned to ${userName}.`);
        } catch (err) {
            setError(err.message || 'Bulk reassign partially failed.');
        }
    }

    async function handleBulkDone() {
        const ids = [...checkedIds];
        setError(''); setSuccess('');
        try {
            await Promise.all(ids.map(id =>
                apiRequest(`/api/tasks/${id}/status`, { method: 'PATCH', body: JSON.stringify({ status: 'DONE' }) })
            ));
            setAllTasks(prev => prev.map(t => checkedIds.has(t.taskId) ? { ...t, status: 'DONE' } : t));
            setCheckedIds(new Set());
            setSuccess(`${ids.length} task${ids.length > 1 ? 's' : ''} marked as DONE.`);
        } catch (err) {
            setError(err.message || 'Bulk status update partially failed.');
        }
    }

    async function handleBulkDelete() {
        const ids = [...checkedIds];
        setError(''); setSuccess('');
        try {
            await Promise.all(ids.map(id => apiRequest(`/api/tasks/${id}`, { method: 'DELETE' })));
            setAllTasks(prev => prev.filter(t => !checkedIds.has(t.taskId)));
            if (selectedTask && checkedIds.has(selectedTask.taskId)) setSelectedTask(null);
            setCheckedIds(new Set());
            setSuccess(`${ids.length} task${ids.length > 1 ? 's' : ''} deleted.`);
        } catch (err) {
            setError(err.message || 'Bulk delete partially failed.');
        }
    }

    // ── Render ──

    const projectGroups = [...tasksByProject.entries()];

    return (
        <div style={{ paddingBottom: checkedIds.size > 0 ? 80 : 0 }}>
            <FeedbackToast error={error} success={success} info={loading ? 'Loading tasks…' : ''} />

            {/* Create task slide panel */}
            <CreateTaskPanel
                open={showCreatePanel}
                onClose={() => setShowCreatePanel(false)}
                projects={projects}
                allUsers={users}
                allTasks={allTasks}
                onCreated={handleTaskCreated}
                onError={msg => setError(msg)}
            />

            {/* Page header */}
            <div className="page-header">
                <div>
                    <h2>Tasks</h2>
                    <p style={{ color: '#64748b' }}>
                        {filteredTasks.length} task{filteredTasks.length !== 1 ? 's' : ''}
                        {(filters.project || filters.status || quickFilter || searchQuery) ? ' (filtered)' : ' across all projects'}
                    </p>
                </div>
                <div className="button-row">
                    <button className="primary-button" onClick={() => setShowCreatePanel(true)}>+ Create task</button>
                    <button className="secondary-button" onClick={loadData} disabled={loading}>{loading ? 'Refreshing…' : '↻ Refresh'}</button>
                </div>
            </div>

            {/* Stat pill bar */}
            <StatPillBar tasks={allTasks} onQuickFilter={handleQuickFilter} activeQuickFilter={quickFilter} />

            {/* Filter chip bar */}
            <FilterBar
                filters={filters}
                projects={projects}
                onRemove={handleFilterRemove}
                onAdd={handleFilterAdd}
                searchQuery={searchQuery}
                onSearch={q => { setSearchQuery(q); }}
            />

            {/* Main two-panel layout */}
            <div style={{ display: 'grid', gridTemplateColumns: selectedTask ? 'minmax(0, 1fr) 360px' : '1fr', gap: 18, alignItems: 'start' }}>

                {/* Left: grouped task list */}
                <div>
                    {loading && <p className="small-text" style={{ color: '#64748b', padding: '12px 0' }}>Loading…</p>}

                    {!loading && projectGroups.length === 0 && (
                        <div className="card" style={{ textAlign: 'center', padding: '40px 20px', color: '#94a3b8' }}>
                            {allTasks.length === 0 ? 'No tasks yet. Create your first task with the button above.' : 'No tasks match the current filters.'}
                        </div>
                    )}

                    {projectGroups.map(([projectId, tasks]) => (
                        <ProjectGroup
                            key={projectId}
                            project={projectById.get(projectId)}
                            tasks={tasks}
                            selectedTask={selectedTask}
                            checkedIds={checkedIds}
                            developers={developers}
                            onSelectTask={task => setSelectedTask(prev => prev?.taskId === task.taskId ? null : task)}
                            onCheckTask={handleCheckTask}
                            onReassign={handleReassign}
                            onDelete={handleDelete}
                            deletingId={deletingId}
                        />
                    ))}
                </div>

                {/* Right: task detail panel */}
                {selectedTask && (
                    <div className="card" style={{ padding: 0, position: 'sticky', top: 24, maxHeight: 'calc(100vh - 120px)', overflow: 'hidden', display: 'flex', flexDirection: 'column' }}>
                        <TaskDetailPanel
                            task={selectedTask}
                            developers={developers}
                            onStatusChange={handleStatusChange}
                            onReassign={handleReassign}
                            onDelete={handleDelete}
                            onClose={() => setSelectedTask(null)}
                            deletingId={deletingId}
                        />
                    </div>
                )}
            </div>

            {/* Bulk action floating bar */}
            <BulkActionBar
                checkedIds={checkedIds}
                allTasks={allTasks}
                developers={developers}
                onBulkReassign={handleBulkReassign}
                onBulkDelete={handleBulkDelete}
                onBulkDone={handleBulkDone}
                onClear={() => setCheckedIds(new Set())}
            />
        </div>
    );
}