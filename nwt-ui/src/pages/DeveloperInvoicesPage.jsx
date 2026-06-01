import { useCallback, useEffect, useMemo, useRef, useState } from 'react';
import { apiRequest, normalizeList } from '../api/http.js';
import { useAuth } from '../auth/AuthContext.jsx';
import { FeedbackToast } from '../components/FeedbackToast.jsx';
import { Status } from '../components/Status.jsx';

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

function getISOWeekBounds() {
    const now = new Date();
    const day = now.getDay(); // 0 = Sun
    const diff = (day === 0 ? -6 : 1) - day; // offset to Monday
    const mon = new Date(now);
    mon.setDate(now.getDate() + diff);
    mon.setHours(0, 0, 0, 0);
    const sun = new Date(mon);
    sun.setDate(mon.getDate() + 6);
    sun.setHours(23, 59, 59, 999);
    return { start: mon, end: sun };
}

function getMonthBounds() {
    const now = new Date();
    const start = new Date(now.getFullYear(), now.getMonth(), 1);
    const end   = new Date(now.getFullYear(), now.getMonth() + 1, 0, 23, 59, 59, 999);
    return { start, end };
}

function inRange(dateStr, { start, end }) {
    const d = new Date(dateStr);
    return d >= start && d <= end;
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

// ─── Stat card ────────────────────────────────────────────────────────────────

function StatCard({ label, value, accent, sublabel, isMoney }) {
    return (
        <div className="stat-card" style={{ borderTop: `3px solid ${accent || '#e2e8f0'}` }}>
            <div className="stat-label">{label}</div>
            <div className="stat-value" style={{ color: accent || '#0f172a', fontSize: 26, marginTop: 8 }}>
                {isMoney ? `$${formatMoney(value)}` : value}
            </div>
            {sublabel && <div className="small-text" style={{ marginTop: 4 }}>{sublabel}</div>}
        </div>
    );
}

// ─── Hours-per-developer mini bar chart ──────────────────────────────────────

function HoursPerDevChart({ hoursPerUser, userById, myUserId }) {
    if (!hoursPerUser || hoursPerUser.length === 0) {
        return <p className="small-text" style={{ color: '#94a3b8' }}>No hours breakdown available.</p>;
    }
    const totalHours = hoursPerUser.reduce((s, e) => s + (Number(e.hours) || 0), 0);
    const maxH = Math.max(...hoursPerUser.map(e => Number(e.hours) || 0), 1);

    return (
        <div style={{ display: 'flex', flexDirection: 'column', gap: 8 }}>
            {hoursPerUser.map((entry, idx) => {
                const user   = userById.get(String(entry.userId));
                const name   = user?.fullName || user?.email || `User ${entry.userId}`;
                const hrs    = Number(entry.hours) || 0;
                const pct    = Math.round((hrs / totalHours) * 100);
                const isMe   = String(entry.userId) === String(myUserId);
                return (
                    <div key={entry.userId ?? idx} style={{ display: 'flex', alignItems: 'center', gap: 10 }}>
                        <Avatar name={name} size={24} />
                        <div style={{ flex: 1 }}>
                            <div style={{ display: 'flex', justifyContent: 'space-between', marginBottom: 4, fontSize: 12 }}>
                                <span style={{ fontWeight: isMe ? 800 : 600, color: isMe ? '#2563eb' : '#0f172a' }}>
                                    {name}{isMe ? ' (you)' : ''}
                                </span>
                                <span style={{ color: '#64748b' }}>{hrs}h · {pct}%</span>
                            </div>
                            <div style={{ height: 6, background: '#e2e8f0', borderRadius: 999, overflow: 'hidden' }}>
                                <div style={{ height: '100%', width: `${(hrs / maxH) * 100}%`, background: isMe ? '#2563eb' : '#94a3b8', borderRadius: 999 }} />
                            </div>
                        </div>
                    </div>
                );
            })}
        </div>
    );
}

// ─── Invoice context slide panel (read-only for devs) ────────────────────────

function InvoiceContextPanel({ invoiceId, projectMap, userById, myUserId, onClose, onEntryAdded, onError }) {
    const [invoice,      setInvoice]      = useState(null);
    const [hoursPerUser, setHoursPerUser] = useState([]);
    const [loading,      setLoading]      = useState(true);

    // Add time entry inline form
    const [addForm,   setAddForm]   = useState({ hours: '', description: '', workDate: todayInputValue() });
    const [addSaving, setAddSaving] = useState(false);

    const loadDetail = useCallback(async () => {
        setLoading(true);
        try {
            const [detailRes, hoursRes] = await Promise.allSettled([
                apiRequest(`/api/invoices/${invoiceId}/with-entries`),
                apiRequest(`/api/invoices/${invoiceId}/hours-per-user`),
            ]);
            if (detailRes.status === 'fulfilled') setInvoice(detailRes.value);
            if (hoursRes.status === 'fulfilled')  setHoursPerUser(normalizeList(hoursRes.value));
        } finally {
            setLoading(false);
        }
    }, [invoiceId]);

    useEffect(() => { loadDetail(); }, [loadDetail]);

    async function handleAddEntry(e) {
        e.preventDefault();
        if (!addForm.hours || Number(addForm.hours) <= 0) return;
        setAddSaving(true);
        try {
            await apiRequest('/api/time-entries', {
                method: 'POST',
                body: JSON.stringify({
                    invoiceId,
                    hours: Number(addForm.hours),
                    description: addForm.description,
                    workDate: addForm.workDate || todayInputValue(),
                }),
            });
            setAddForm({ hours: '', description: '', workDate: todayInputValue() });
            await loadDetail();
            onEntryAdded?.();
        } catch (err) {
            onError(err.message || 'Failed to log time.');
        } finally {
            setAddSaving(false);
        }
    }

    const entries     = invoice?.timeEntries || [];
    const projectName = invoice ? (projectMap.get(String(invoice.projectId)) || `Project ${invoice.projectId}`) : '';
    const myHours     = entries.filter(e => String(e.userId) === String(myUserId)).reduce((s, e) => s + (Number(e.hours) || 0), 0);
    const isPaid      = invoice?.status === 'PAID';
    const isCancelled = invoice?.status === 'CANCELLED';
    const canAddTime  = !isPaid && !isCancelled;

    return (
        <div style={{ display: 'flex', flexDirection: 'column', height: '100%' }}>
            {/* Header */}
            <div style={{ padding: '18px 22px', borderBottom: '1px solid #e2e8f0', display: 'flex', justifyContent: 'space-between', alignItems: 'flex-start', gap: 12, flexShrink: 0 }}>
                <div>
                    <div style={{ fontSize: 11, fontWeight: 700, textTransform: 'uppercase', letterSpacing: '0.06em', color: '#94a3b8', marginBottom: 4 }}>Invoice #{invoiceId}</div>
                    <div style={{ fontSize: 17, fontWeight: 700, color: '#0f172a' }}>{projectName}</div>
                </div>
                <button onClick={onClose} style={{ background: 'none', border: '1px solid #e2e8f0', borderRadius: 8, padding: '4px 10px', cursor: 'pointer', color: '#64748b', fontSize: 16, flexShrink: 0 }}>✕</button>
            </div>

            {/* Scrollable body */}
            <div style={{ flex: 1, overflowY: 'auto', padding: '20px 22px', display: 'flex', flexDirection: 'column', gap: 22 }}>
                {loading && <p className="small-text" style={{ color: '#64748b' }}>Loading…</p>}

                {invoice && (
                    <>
                        {/* ── Status badge ── */}
                        <div style={{ display: 'flex', alignItems: 'center', gap: 12 }}>
                            <Status value={invoice.status} />
                            {isPaid && (
                                <span style={{ fontSize: 12, fontWeight: 700, padding: '3px 10px', borderRadius: 999, background: '#dcfce7', color: '#15803d', border: '1px solid #bbf7d0' }}>
                                    ✓ Your work was billed & paid
                                </span>
                            )}
                        </div>

                        {/* ── Summary strip ── */}
                        <div style={{ display: 'grid', gridTemplateColumns: 'repeat(2, 1fr)', gap: 10 }}>
                            {[
                                { label: 'Total hours (all devs)', value: `${invoice.totalHours ?? 0}h` },
                                { label: 'Your hours on this invoice', value: `${myHours}h`, highlight: true },
                                { label: 'Hourly rate', value: `$${formatMoney(invoice.hourlyRate)}/hr` },
                                { label: 'Est. your contribution', value: `$${formatMoney(myHours * (invoice.hourlyRate ?? 0))}`, highlight: true },
                                { label: 'Issue date', value: formatDate(invoice.issueDate) },
                                { label: 'Extra costs (total)', value: `$${formatMoney(invoice.extraCosts)}` },
                            ].map(({ label, value, highlight }) => (
                                <div key={label} style={{ padding: '10px 12px', borderRadius: 10, border: `1px solid ${highlight ? '#dbeafe' : '#e2e8f0'}`, background: highlight ? '#eff6ff' : '#fafafa' }}>
                                    <div style={{ fontSize: 11, fontWeight: 700, color: highlight ? '#3b82f6' : '#94a3b8', textTransform: 'uppercase', letterSpacing: '0.06em', marginBottom: 5 }}>{label}</div>
                                    <div style={{ fontWeight: 700, fontSize: 14, color: highlight ? '#1d4ed8' : '#0f172a' }}>{value}</div>
                                </div>
                            ))}
                        </div>

                        {/* ── Hours per developer chart ── */}
                        {hoursPerUser.length > 0 && (
                            <div>
                                <div style={{ fontWeight: 700, fontSize: 13, color: '#334155', marginBottom: 10 }}>Hours per developer</div>
                                <HoursPerDevChart hoursPerUser={hoursPerUser} userById={userById} myUserId={myUserId} />
                            </div>
                        )}

                        {/* ── All time entries table ── */}
                        <div>
                            <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center', marginBottom: 10 }}>
                                <span style={{ fontWeight: 700, fontSize: 13, color: '#334155' }}>All time entries</span>
                                <span style={{ fontSize: 12, padding: '2px 8px', borderRadius: 999, background: '#f1f5f9', color: '#475569', border: '1px solid #e2e8f0', fontWeight: 600 }}>{entries.length} entries</span>
                            </div>
                            {entries.length === 0 ? (
                                <p className="small-text" style={{ color: '#94a3b8' }}>No time entries on this invoice yet.</p>
                            ) : (
                                <div style={{ overflowX: 'auto' }}>
                                    <table className="data-table" style={{ fontSize: 13 }}>
                                        <thead>
                                        <tr>
                                            <th>Developer</th>
                                            <th>Date</th>
                                            <th>Hours</th>
                                            <th>Description</th>
                                        </tr>
                                        </thead>
                                        <tbody>
                                        {entries.map(entry => {
                                            const user  = userById.get(String(entry.userId));
                                            const name  = user?.fullName || user?.email || `User ${entry.userId}`;
                                            const isMe  = String(entry.userId) === String(myUserId);
                                            return (
                                                <tr key={entry.timeEntryId} style={{ background: isMe ? '#eff6ff' : undefined }}>
                                                    <td>
                                                        <div style={{ display: 'flex', alignItems: 'center', gap: 7 }}>
                                                            <Avatar name={name} size={22} />
                                                            <span style={{ fontWeight: isMe ? 700 : 400 }}>{name}{isMe ? ' ★' : ''}</span>
                                                        </div>
                                                    </td>
                                                    <td>{formatDate(entry.workDate)}</td>
                                                    <td><strong>{entry.hours}</strong></td>
                                                    <td style={{ color: entry.description ? '#334155' : '#94a3b8' }}>{entry.description || 'No description'}</td>
                                                </tr>
                                            );
                                        })}
                                        </tbody>
                                    </table>
                                </div>
                            )}
                        </div>

                        {/* ── Add time entry ── */}
                        {canAddTime && (
                            <div style={{ borderTop: '1px solid #f1f5f9', paddingTop: 16 }}>
                                <div style={{ fontWeight: 700, fontSize: 13, color: '#334155', marginBottom: 10 }}>Log time to this invoice</div>
                                <form onSubmit={handleAddEntry} style={{ display: 'flex', flexDirection: 'column', gap: 10 }}>
                                    <div style={{ display: 'flex', gap: 10, flexWrap: 'wrap' }}>
                                        <div className="form-row" style={{ flex: '0 0 90px' }}>
                                            <label>Hours *</label>
                                            <input
                                                type="number" min="0.25" step="0.25"
                                                value={addForm.hours}
                                                onChange={e => setAddForm(p => ({ ...p, hours: e.target.value }))}
                                                placeholder="2"
                                                required
                                            />
                                        </div>
                                        <div className="form-row" style={{ flex: '0 0 140px' }}>
                                            <label>Date</label>
                                            <input
                                                type="date"
                                                value={addForm.workDate}
                                                onChange={e => setAddForm(p => ({ ...p, workDate: e.target.value }))}
                                                required
                                            />
                                        </div>
                                        <div className="form-row" style={{ flex: '1 1 160px' }}>
                                            <label>Description</label>
                                            <input
                                                type="text"
                                                value={addForm.description}
                                                onChange={e => setAddForm(p => ({ ...p, description: e.target.value }))}
                                                placeholder="What did you work on?"
                                            />
                                        </div>
                                    </div>
                                    <div>
                                        <button className="primary-button" type="submit" disabled={addSaving} style={{ fontSize: 13, padding: '7px 16px' }}>
                                            {addSaving ? 'Logging…' : '+ Log time'}
                                        </button>
                                    </div>
                                </form>
                            </div>
                        )}
                    </>
                )}
            </div>
        </div>
    );
}

// ─── Log time widget ──────────────────────────────────────────────────────────

function LogTimeWidget({ projects, invoicesByProject, onLogged, onError }) {
    const [form,        setForm]        = useState({ projectId: '', hours: '', description: '', workDate: todayInputValue() });
    const [saving,      setSaving]      = useState(false);
    const [activeInv,   setActiveInv]   = useState(null);
    const [checkingInv, setCheckingInv] = useState(false);

    // When project changes, resolve the active invoice
    useEffect(() => {
        if (!form.projectId) { setActiveInv(null); return; }
        let cancelled = false;
        setCheckingInv(true);
        setActiveInv(null);
        apiRequest(`/api/invoices/project/${form.projectId}`)
            .then(data => {
                if (cancelled) return;
                const list = Array.isArray(data) ? data : data ? [data] : [];
                setActiveInv(list.find(inv => !['PAID', 'CANCELLED'].includes(inv.status)) || null);
            })
            .catch(() => { if (!cancelled) setActiveInv(null); })
            .finally(() => { if (!cancelled) setCheckingInv(false); });
        return () => { cancelled = true; };
    }, [form.projectId]);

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

    const noActiveInvoice = form.projectId && !checkingInv && !activeInv;

    return (
        <div className="card" style={{ marginBottom: 20 }}>
            <div style={{ fontWeight: 700, fontSize: 14, color: '#0f172a', marginBottom: 12 }}>Log time</div>
            <form onSubmit={handleSubmit}>
                <div style={{ display: 'flex', gap: 10, flexWrap: 'wrap', alignItems: 'flex-end' }}>
                    <div className="form-row" style={{ flex: '2 1 180px' }}>
                        <label>Project *</label>
                        <select value={form.projectId} onChange={e => setForm(p => ({ ...p, projectId: e.target.value }))} required>
                            <option value="">Select project…</option>
                            {projects.map(p => <option key={p.projectId} value={p.projectId}>{p.name}</option>)}
                        </select>
                    </div>
                    <div className="form-row" style={{ flex: '0 0 90px' }}>
                        <label>Hours *</label>
                        <input type="number" min="0.25" step="0.25" value={form.hours} onChange={e => setForm(p => ({ ...p, hours: e.target.value }))} placeholder="2" required />
                    </div>
                    <div className="form-row" style={{ flex: '1 1 160px' }}>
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
                        style={{ flexShrink: 0, alignSelf: 'flex-end', marginBottom: 0 }}
                    >
                        {saving ? 'Logging…' : 'Log time'}
                    </button>
                </div>

                {/* Invoice auto-resolve label */}
                {form.projectId && (
                    <div style={{ marginTop: 10, fontSize: 12 }}>
                        {checkingInv ? (
                            <span style={{ color: '#64748b' }}>Resolving invoice…</span>
                        ) : activeInv ? (
                            <span style={{ color: '#16a34a', fontWeight: 600 }}>
                                ✓ Will log to Invoice #{activeInv.invoiceId} · {activeInv.status}
                            </span>
                        ) : (
                            <span style={{ color: '#dc2626', fontWeight: 600 }}>
                                ⚠ No active invoice for this project — ask your lead to create one.
                            </span>
                        )}
                    </div>
                )}
            </form>
        </div>
    );
}

// ─── Single time entry card ───────────────────────────────────────────────────

function TimeEntryCard({ entry, invoiceMap, onInvoiceClick, onEdit, onDelete }) {
    const [editMode,  setEditMode]  = useState(false);
    const [editForm,  setEditForm]  = useState({ hours: entry.hours, description: entry.description || '' });
    const [saving,    setSaving]    = useState(false);
    const [delConfirm, setDelConfirm] = useState(false);

    const invoice    = invoiceMap.get(String(entry.invoiceId));
    const isPaid     = invoice?.status === 'PAID';
    const canEdit    = !isPaid;
    const canDelete  = !isPaid;

    async function handleSaveEdit(e) {
        e.preventDefault();
        setSaving(true);
        try {
            await onEdit(entry.timeEntryId, { hours: Number(editForm.hours), description: editForm.description });
            setEditMode(false);
        } finally {
            setSaving(false);
        }
    }

    async function handleDelete() {
        setSaving(true);
        try {
            await onDelete(entry.timeEntryId);
        } finally {
            setSaving(false);
            setDelConfirm(false);
        }
    }

    return (
        <div style={{ padding: '12px 14px', borderRadius: 10, border: '1px solid #e2e8f0', background: 'white', display: 'flex', flexDirection: 'column', gap: 8 }}>
            {/* Top row */}
            <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'flex-start', gap: 8 }}>
                <div style={{ display: 'flex', gap: 10, alignItems: 'center' }}>
                    {/* Hours — prominent */}
                    <div style={{ fontSize: 22, fontWeight: 800, color: '#0f172a', lineHeight: 1 }}>{entry.hours}h</div>
                    <div>
                        <div style={{ fontSize: 13, color: '#334155' }}>{entry.description || <span style={{ color: '#94a3b8', fontStyle: 'italic' }}>No description</span>}</div>
                        <div className="small-text" style={{ color: '#64748b', marginTop: 2 }}>{formatDate(entry.workDate)}</div>
                    </div>
                </div>

                {/* Invoice chip */}
                {invoice && (
                    <button
                        onClick={() => onInvoiceClick(entry.invoiceId)}
                        style={{
                            fontSize: 11, fontWeight: 700, padding: '3px 10px', borderRadius: 999, cursor: 'pointer',
                            border: '1px solid #dbeafe', background: '#eff6ff', color: '#1d4ed8',
                            flexShrink: 0, whiteSpace: 'nowrap',
                        }}
                    >
                        #{entry.invoiceId} · {invoice.status}
                    </button>
                )}
            </div>

            {/* Edit form */}
            {editMode && (
                <form onSubmit={handleSaveEdit} style={{ display: 'flex', gap: 8, flexWrap: 'wrap', alignItems: 'flex-end', paddingTop: 6, borderTop: '1px solid #f1f5f9' }}>
                    <div className="form-row" style={{ flex: '0 0 80px' }}>
                        <label>Hours</label>
                        <input type="number" min="0.25" step="0.25" value={editForm.hours} onChange={e => setEditForm(p => ({ ...p, hours: e.target.value }))} required />
                    </div>
                    <div className="form-row" style={{ flex: '1 1 160px' }}>
                        <label>Description</label>
                        <input type="text" value={editForm.description} onChange={e => setEditForm(p => ({ ...p, description: e.target.value }))} />
                    </div>
                    <button className="primary-button" type="submit" disabled={saving} style={{ fontSize: 12, padding: '6px 12px', alignSelf: 'flex-end' }}>
                        {saving ? 'Saving…' : 'Save'}
                    </button>
                    <button type="button" onClick={() => setEditMode(false)} style={{ fontSize: 12, padding: '6px 12px', borderRadius: 8, border: '1px solid #e2e8f0', background: 'white', cursor: 'pointer', alignSelf: 'flex-end' }}>
                        Cancel
                    </button>
                </form>
            )}

            {/* Delete confirm */}
            {delConfirm && (
                <div style={{ display: 'flex', gap: 8, alignItems: 'center', paddingTop: 6, borderTop: '1px solid #fee2e2' }}>
                    <span style={{ fontSize: 12, color: '#dc2626', fontWeight: 600 }}>Delete this entry?</span>
                    <button onClick={handleDelete} disabled={saving} style={{ fontSize: 12, padding: '4px 12px', borderRadius: 8, border: 'none', background: '#dc2626', color: 'white', cursor: 'pointer', fontWeight: 700 }}>
                        {saving ? 'Deleting…' : 'Yes, delete'}
                    </button>
                    <button onClick={() => setDelConfirm(false)} style={{ fontSize: 12, padding: '4px 10px', borderRadius: 8, border: '1px solid #e2e8f0', background: 'white', cursor: 'pointer' }}>
                        Cancel
                    </button>
                </div>
            )}

            {/* Action row */}
            {!editMode && !delConfirm && (
                <div style={{ display: 'flex', gap: 6, paddingTop: 4, borderTop: '1px solid #f8fafc' }}>
                    {canEdit && (
                        <button
                            onClick={() => setEditMode(true)}
                            style={{ fontSize: 11, padding: '3px 10px', borderRadius: 7, border: '1px solid #e2e8f0', background: 'white', cursor: 'pointer', fontWeight: 600, color: '#475569' }}
                        >
                            ✏ Edit
                        </button>
                    )}
                    {canDelete && (
                        <button
                            onClick={() => setDelConfirm(true)}
                            style={{ fontSize: 11, padding: '3px 10px', borderRadius: 7, border: '1px solid #fecaca', background: '#fff5f5', cursor: 'pointer', fontWeight: 600, color: '#dc2626' }}
                        >
                            🗑 Delete
                        </button>
                    )}
                    {isPaid && (
                        <span style={{ fontSize: 11, padding: '3px 10px', borderRadius: 7, background: '#dcfce7', color: '#15803d', fontWeight: 700 }}>
                            ✓ Billed & paid
                        </span>
                    )}
                </div>
            )}
        </div>
    );
}

// ─── Project time entry group ─────────────────────────────────────────────────

function ProjectEntryGroup({ projectId, projectName, entries, invoiceMap, onInvoiceClick, onEditEntry, onDeleteEntry }) {
    const [collapsed, setCollapsed] = useState(false);

    const totalHours    = entries.reduce((s, e) => s + (Number(e.hours) || 0), 0);
    // Derive the representative invoice status for this project's entries
    // Use the most recent invoice's status
    const invoiceIds    = [...new Set(entries.map(e => String(e.invoiceId)))];
    const invoices      = invoiceIds.map(id => invoiceMap.get(id)).filter(Boolean);
    const latestInvoice = invoices.sort((a, b) => b.invoiceId - a.invoiceId)[0];
    const isPaid        = latestInvoice?.status === 'PAID';

    const sortedEntries = [...entries].sort((a, b) => new Date(b.workDate) - new Date(a.workDate));

    return (
        <div style={{ marginBottom: 20 }}>
            {/* Group header */}
            <div
                onClick={() => setCollapsed(v => !v)}
                style={{
                    display: 'flex', alignItems: 'center', gap: 12,
                    padding: '10px 16px', borderRadius: 12, background: 'white',
                    border: `1px solid ${isPaid ? '#bbf7d0' : '#e2e8f0'}`,
                    marginBottom: collapsed ? 0 : 10, cursor: 'pointer', userSelect: 'none',
                }}
            >
                <span style={{ fontSize: 13, color: '#94a3b8' }}>{collapsed ? '▶' : '▼'}</span>
                <span style={{ fontWeight: 700, fontSize: 15, color: '#0f172a', flex: 1 }}>{projectName}</span>
                <span style={{ fontSize: 13, color: '#64748b' }}>
                    <strong>{totalHours}h</strong> logged
                </span>

                {/* Invoice status chip(s) */}
                {latestInvoice && (
                    <span
                        onClick={e => { e.stopPropagation(); onInvoiceClick(latestInvoice.invoiceId); }}
                        style={{
                            fontSize: 11, fontWeight: 700, padding: '3px 10px', borderRadius: 999,
                            background: isPaid ? '#dcfce7' : '#f1f5f9',
                            color: isPaid ? '#15803d' : '#475569',
                            border: `1px solid ${isPaid ? '#bbf7d0' : '#e2e8f0'}`,
                            cursor: 'pointer',
                        }}
                    >
                        {isPaid ? '✓ Billed & paid' : latestInvoice.status}
                    </span>
                )}

                <span style={{ fontSize: 12, padding: '2px 8px', borderRadius: 999, background: '#f1f5f9', color: '#475569', fontWeight: 600 }}>
                    {entries.length} entr{entries.length !== 1 ? 'ies' : 'y'}
                </span>
            </div>

            {/* Entry cards */}
            {!collapsed && (
                <div style={{ display: 'grid', gridTemplateColumns: 'repeat(auto-fill, minmax(300px, 1fr))', gap: 10 }}>
                    {sortedEntries.map(entry => (
                        <TimeEntryCard
                            key={entry.timeEntryId}
                            entry={entry}
                            invoiceMap={invoiceMap}
                            onInvoiceClick={onInvoiceClick}
                            onEdit={onEditEntry}
                            onDelete={onDeleteEntry}
                        />
                    ))}
                </div>
            )}
        </div>
    );
}

// ─── Main page ────────────────────────────────────────────────────────────────

export function DeveloperInvoicesPage() {
    const { auth } = useAuth();
    const myUserId = auth?.userId;

    const [myEntries,  setMyEntries]  = useState([]);
    const [allInvoices, setAllInvoices] = useState([]);
    const [projects,   setProjects]   = useState([]);
    const [users,      setUsers]      = useState([]);
    const [tasks,      setTasks]      = useState([]); // for unlogged-day nudge

    const [loading,  setLoading]  = useState(false);
    const [error,    setError]    = useState('');
    const [success,  setSuccess]  = useState('');

    // Slide panel
    const [panelInvoiceId, setPanelInvoiceId] = useState(null);
    const [panelOpen,      setPanelOpen]      = useState(false);

    // ── Derived lookups ──

    const projectMap = useMemo(() => {
        const m = new Map();
        projects.forEach(p => m.set(String(p.projectId), p.name));
        return m;
    }, [projects]);

    const userById = useMemo(() => {
        const m = new Map();
        users.forEach(u => m.set(String(u.userId), u));
        return m;
    }, [users]);

    // Map invoiceId → invoice object (for entry cards to look up status)
    const invoiceMap = useMemo(() => {
        const m = new Map();
        allInvoices.forEach(inv => m.set(String(inv.invoiceId), inv));
        return m;
    }, [allInvoices]);

    // ── Personal stat calculations ──

    const stats = useMemo(() => {
        const { start: weekStart, end: weekEnd }   = getISOWeekBounds();
        const { start: monthStart, end: monthEnd } = getMonthBounds();

        const thisMonth = myEntries.filter(e => inRange(e.workDate, { start: monthStart, end: monthEnd }));
        const thisWeek  = myEntries.filter(e => inRange(e.workDate, { start: weekStart,  end: weekEnd  }));

        const hoursThisMonth = thisMonth.reduce((s, e) => s + (Number(e.hours) || 0), 0);
        const hoursThisWeek  = thisWeek.reduce((s, e) => s + (Number(e.hours) || 0), 0);

        // Active invoices I'm on: invoices with my entries that are not PAID or CANCELLED
        const myInvoiceIds    = new Set(myEntries.map(e => String(e.invoiceId)));
        const activeOnMe      = allInvoices.filter(inv =>
            myInvoiceIds.has(String(inv.invoiceId)) &&
            !['PAID', 'CANCELLED'].includes(inv.status)
        );

        // Est value this month: for each entry this month, find invoice rate
        const estValueMonth = thisMonth.reduce((s, e) => {
            const inv = invoiceMap.get(String(e.invoiceId));
            return s + (Number(e.hours) || 0) * (Number(inv?.hourlyRate) || 0);
        }, 0);

        return { hoursThisMonth, hoursThisWeek, activeInvoicesCount: activeOnMe.length, estValueMonth };
    }, [myEntries, allInvoices, invoiceMap]);

    // ── Health: unlogged day nudge ──

    const showUnloggedNudge = useMemo(() => {
        const todayStr = todayInputValue();
        const hasActiveTask = tasks.some(t => t.status === 'IN_PROGRESS');
        const loggedToday   = myEntries.some(e => e.workDate === todayStr);
        return hasActiveTask && !loggedToday;
    }, [tasks, myEntries]);

    // ── Group entries by project ──

    const entriesByProject = useMemo(() => {
        const groups = new Map();
        myEntries.forEach(entry => {
            const key = String(entry.projectId ?? entry.invoiceId); // fallback to invoiceId if no projectId on entry
            // Resolve projectId from invoice if not on entry
            const inv = invoiceMap.get(String(entry.invoiceId));
            const projectKey = inv ? String(inv.projectId) : key;
            if (!groups.has(projectKey)) groups.set(projectKey, []);
            groups.get(projectKey).push(entry);
        });
        return groups;
    }, [myEntries, invoiceMap]);

    // ── Data loading ──

    const loadData = useCallback(async () => {
        setLoading(true);
        setError('');

        const [entriesRes, invoicesRes, projectsRes, usersRes, tasksRes] = await Promise.allSettled([
            apiRequest(`/api/time-entries/user/${myUserId}?page=0&size=500`),
            apiRequest('/api/invoices?page=0&size=200&sortBy=issueDate&direction=DESC'),
            apiRequest('/api/projects?page=0&size=1000&sort=projectId,asc'),
            apiRequest('/api/users'),
            apiRequest(`/api/tasks?assigneeId=${myUserId}&status=IN_PROGRESS&page=0&size=50`),
        ]);

        if (entriesRes.status  === 'fulfilled') setMyEntries(normalizeList(entriesRes.value));
        if (invoicesRes.status === 'fulfilled') setAllInvoices(normalizeList(invoicesRes.value));
        if (projectsRes.status === 'fulfilled') setProjects(normalizeList(projectsRes.value));
        if (usersRes.status    === 'fulfilled') setUsers(normalizeList(usersRes.value));
        if (tasksRes.status    === 'fulfilled') setTasks(normalizeList(tasksRes.value));

        if (entriesRes.status  === 'rejected')  setError(entriesRes.reason?.message || 'Failed to load your time entries.');
        setLoading(false);
    }, [myUserId]);

    useEffect(() => { loadData(); }, [loadData]);

    // ── Entry actions ──

    async function handleEditEntry(timeEntryId, updates) {
        try {
            await apiRequest(`/api/time-entries/${timeEntryId}`, {
                method: 'PUT',
                body: JSON.stringify(updates),
            });
            setSuccess('Entry updated.');
            await loadData();
        } catch (err) {
            setError(err.message || 'Failed to update entry.');
            throw err; // re-throw so the card can reset state
        }
    }

    async function handleDeleteEntry(timeEntryId) {
        try {
            await apiRequest(`/api/time-entries/${timeEntryId}`, { method: 'DELETE' });
            setSuccess('Entry deleted.');
            await loadData();
        } catch (err) {
            setError(err.message || 'Failed to delete entry.');
            throw err;
        }
    }

    // ── Panel helpers ──

    function openPanel(invoiceId) {
        setPanelInvoiceId(invoiceId);
        setPanelOpen(true);
    }

    function closePanel() {
        setPanelOpen(false);
        setTimeout(() => setPanelInvoiceId(null), 250);
    }

    // ── Render ──

    const groups = [...entriesByProject.entries()];

    return (
        <div style={{ paddingBottom: 40 }}>
            <FeedbackToast error={error} success={success} info={loading ? 'Loading your time entries…' : ''} />

            {/* Slide panel backdrop */}
            {panelOpen && (
                <div
                    onClick={closePanel}
                    style={{ position: 'fixed', inset: 0, background: 'rgba(15,23,42,0.3)', zIndex: 300, transition: 'opacity 0.2s' }}
                />
            )}

            {/* Slide panel */}
            <div style={{
                position: 'fixed', top: 0, right: 0, bottom: 0, width: 520, maxWidth: '95vw',
                background: 'white', boxShadow: '-8px 0 40px rgba(15,23,42,0.14)', zIndex: 301,
                transform: panelOpen ? 'translateX(0)' : 'translateX(100%)',
                transition: 'transform 0.25s cubic-bezier(0.4, 0, 0.2, 1)',
                display: 'flex', flexDirection: 'column',
            }}>
                {panelInvoiceId && (
                    <InvoiceContextPanel
                        invoiceId={panelInvoiceId}
                        projectMap={projectMap}
                        userById={userById}
                        myUserId={myUserId}
                        onClose={closePanel}
                        onEntryAdded={() => { setSuccess('Time logged.'); loadData(); }}
                        onError={msg => setError(msg)}
                    />
                )}
            </div>

            {/* Page header */}
            <div className="page-header">
                <div>
                    <h2>My Time &amp; Invoices</h2>
                    <p style={{ color: '#64748b' }}>
                        {myEntries.length} time entr{myEntries.length !== 1 ? 'ies' : 'y'} across {entriesByProject.size} project{entriesByProject.size !== 1 ? 's' : ''}
                    </p>
                </div>
                <div className="button-row">
                    <button className="secondary-button" onClick={loadData} disabled={loading}>{loading ? 'Refreshing…' : '↻ Refresh'}</button>
                </div>
            </div>

            {/* ① Unlogged day nudge */}
            {showUnloggedNudge && (
                <div style={{
                    marginBottom: 16, padding: '10px 16px', borderRadius: 10,
                    background: '#fffbeb', border: '1px solid #fde68a',
                    fontSize: 13, fontWeight: 600, color: '#92400e',
                    display: 'flex', alignItems: 'center', gap: 10,
                }}>
                    <span>⏰</span>
                    <span>You have active tasks but haven't logged time today. Don't forget to log your hours!</span>
                </div>
            )}

            {/* ② Personal earnings stat strip */}
            <div style={{ display: 'grid', gridTemplateColumns: 'repeat(4, 1fr)', gap: 14, marginBottom: 20 }}>
                <StatCard
                    label="Hours this month"
                    value={`${stats.hoursThisMonth}h`}
                    accent="#3b82f6"
                    sublabel={new Date().toLocaleString('default', { month: 'long', year: 'numeric' })}
                />
                <StatCard
                    label="Hours this week"
                    value={`${stats.hoursThisWeek}h`}
                    accent="#8b5cf6"
                    sublabel="Current ISO week"
                />
                <StatCard
                    label="Active invoices I'm on"
                    value={stats.activeInvoicesCount}
                    accent="#d97706"
                    sublabel="Open billing cycles"
                />
                <StatCard
                    label="Est. value this month"
                    value={stats.estValueMonth}
                    accent="#16a34a"
                    isMoney
                    sublabel="Hours × rate (approx.)"
                />
            </div>

            {/* ③ Log time widget */}
            <LogTimeWidget
                projects={projects}
                invoicesByProject={invoiceMap}
                onLogged={() => { setSuccess('Time logged successfully.'); loadData(); }}
                onError={msg => setError(msg)}
            />

            {/* ④ My time entries grouped by project */}
            {loading ? (
                <p className="small-text" style={{ color: '#64748b', padding: '12px 0' }}>Loading your entries…</p>
            ) : groups.length === 0 ? (
                <div className="card" style={{ textAlign: 'center', padding: '40px 20px', color: '#94a3b8' }}>
                    No time entries yet. Use the log time form above to get started.
                </div>
            ) : (
                groups.map(([projectId, entries]) => (
                    <ProjectEntryGroup
                        key={projectId}
                        projectId={projectId}
                        projectName={projectMap.get(projectId) || `Project ${projectId}`}
                        entries={entries}
                        invoiceMap={invoiceMap}
                        onInvoiceClick={openPanel}
                        onEditEntry={handleEditEntry}
                        onDeleteEntry={handleDeleteEntry}
                    />
                ))
            )}
        </div>
    );
}