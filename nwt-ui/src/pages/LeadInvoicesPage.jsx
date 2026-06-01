import { useCallback, useEffect, useMemo, useRef, useState } from 'react';
import { apiRequest, normalizeList } from '../api/http.js';
import { useAuth } from '../auth/AuthContext.jsx';
import { FeedbackToast } from '../components/FeedbackToast.jsx';
import { Status } from '../components/Status.jsx';

// ─── Constants ────────────────────────────────────────────────────────────────

const INVOICE_STATUSES = ['SENT', 'VIEWED', 'PARTIALLY_PAID', 'PAID', 'OVERDUE', 'CANCELLED'];

const LEAD_STATUS_TRANSITIONS = ['SENT', 'VIEWED', 'PARTIALLY_PAID', 'OVERDUE', 'CANCELLED'];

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

function daysSince(dateStr) {
    if (!dateStr) return null;
    return Math.floor((Date.now() - new Date(dateStr)) / 86400000);
}

function isSlowPay(invoice) {
    return invoice.status === 'SENT' && daysSince(invoice.issueDate) > 14;
}

function hasNoHours(invoice) {
    return (invoice.totalHours ?? 0) === 0;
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

// ─── Hours-per-developer mini bar chart ──────────────────────────────────────

function HoursPerDevChart({ hoursPerUser, userById }) {
    if (!hoursPerUser || hoursPerUser.length === 0) {
        return <p className="small-text" style={{ color: '#94a3b8' }}>No hours breakdown available.</p>;
    }
    const totalHours = hoursPerUser.reduce((s, e) => s + (Number(e.hours) || 0), 0);
    const maxH = Math.max(...hoursPerUser.map(e => Number(e.hours) || 0), 1);

    return (
        <div style={{ display: 'flex', flexDirection: 'column', gap: 8 }}>
            {hoursPerUser.map((entry, idx) => {
                const user = userById.get(String(entry.userId));
                const name = user?.fullName || user?.email || `User ${entry.userId}`;
                const hrs  = Number(entry.hours) || 0;
                const pct  = Math.round((hrs / totalHours) * 100);
                return (
                    <div key={entry.userId ?? idx} style={{ display: 'flex', alignItems: 'center', gap: 10 }}>
                        <Avatar name={name} size={24} />
                        <div style={{ flex: 1 }}>
                            <div style={{ display: 'flex', justifyContent: 'space-between', marginBottom: 4, fontSize: 12 }}>
                                <span style={{ fontWeight: 600, color: '#0f172a' }}>{name}</span>
                                <span style={{ color: '#64748b' }}>{hrs}h · {pct}%</span>
                            </div>
                            <div style={{ height: 6, background: '#e2e8f0', borderRadius: 999, overflow: 'hidden' }}>
                                <div style={{ height: '100%', width: `${(hrs / maxH) * 100}%`, background: '#3b82f6', borderRadius: 999 }} />
                            </div>
                        </div>
                    </div>
                );
            })}
        </div>
    );
}

// ─── Invoice detail slide panel ───────────────────────────────────────────────

function InvoiceDetailPanel({ invoiceId, projectMap, userById, role, onClose, onUpdated, onDeleted, onError }) {
    const [invoice,      setInvoice]      = useState(null);
    const [hoursPerUser, setHoursPerUser] = useState([]);
    const [loading,      setLoading]      = useState(true);
    const [editMode,     setEditMode]     = useState(false);
    const [editForm,     setEditForm]     = useState({ hourlyRate: '', extraCosts: '' });
    const [statusVal,    setStatusVal]    = useState('');
    const [saving,       setSaving]       = useState(false);
    const [delConfirm,   setDelConfirm]   = useState(false);

    const canEdit   = role === 'ADMIN' || role === 'LEAD';
    const canDelete = role === 'ADMIN' || role === 'LEAD';

    const loadDetail = useCallback(async () => {
        setLoading(true);
        try {
            const [detailRes, hoursRes] = await Promise.allSettled([
                apiRequest(`/api/invoices/${invoiceId}/with-entries`),
                apiRequest(`/api/invoices/${invoiceId}/hours-per-user`),
            ]);
            if (detailRes.status === 'fulfilled') {
                const d = detailRes.value;
                setInvoice(d);
                setEditForm({ hourlyRate: String(d.hourlyRate ?? ''), extraCosts: String(d.extraCosts ?? '0') });
                setStatusVal(d.status || 'SENT');
            }
            if (hoursRes.status === 'fulfilled') {
                setHoursPerUser(normalizeList(hoursRes.value));
            }
        } finally {
            setLoading(false);
        }
    }, [invoiceId]);

    useEffect(() => { loadDetail(); }, [loadDetail]);

    async function handleSaveEdit(e) {
        e.preventDefault();
        setSaving(true);
        try {
            await apiRequest(`/api/invoices/${invoiceId}`, {
                method: 'PUT',
                body: JSON.stringify({ hourlyRate: Number(editForm.hourlyRate), extraCosts: Number(editForm.extraCosts || 0) }),
            });
            setEditMode(false);
            await loadDetail();
            onUpdated?.();
        } catch (err) {
            onError(err.message || 'Failed to update invoice.');
        } finally {
            setSaving(false);
        }
    }

    async function handleStatusChange() {
        setSaving(true);
        try {
            await apiRequest(`/api/invoices/${invoiceId}/status`, {
                method: 'PATCH',
                body: JSON.stringify({ status: statusVal }),
            });
            await loadDetail();
            onUpdated?.();
        } catch (err) {
            onError(err.message || 'Failed to update status.');
        } finally {
            setSaving(false);
        }
    }

    async function handleDelete(withEntries) {
        setSaving(true);
        try {
            await apiRequest(`/api/invoices/${invoiceId}${withEntries ? '/with-entries' : ''}`, { method: 'DELETE' });
            onDeleted?.();
            onClose();
        } catch (err) {
            onError(err.message || 'Failed to delete invoice.');
            setSaving(false);
        }
    }

    const entries    = invoice?.timeEntries || [];
    const projectName = invoice ? (projectMap.get(String(invoice.projectId)) || `Project ${invoice.projectId}`) : '';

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
                        {/* ── Summary strip ── */}
                        <div style={{ display: 'grid', gridTemplateColumns: 'repeat(3, 1fr)', gap: 10 }}>
                            {[
                                { label: 'Total amount', value: `$${formatMoney(invoice.totalAmount)}`, large: true },
                                { label: 'Total hours',  value: `${invoice.totalHours ?? 0}h` },
                                { label: 'Hourly rate',  value: `$${formatMoney(invoice.hourlyRate)}/hr` },
                                { label: 'Extra costs',  value: `$${formatMoney(invoice.extraCosts)}` },
                                { label: 'Issue date',   value: formatDate(invoice.issueDate) },
                                { label: 'Status',       value: <Status value={invoice.status} /> },
                            ].map(({ label, value, large }) => (
                                <div key={label} style={{ padding: '10px 12px', borderRadius: 10, border: '1px solid #e2e8f0', background: '#fafafa' }}>
                                    <div style={{ fontSize: 11, fontWeight: 700, color: '#94a3b8', textTransform: 'uppercase', letterSpacing: '0.06em', marginBottom: 5 }}>{label}</div>
                                    <div style={{ fontWeight: large ? 800 : 600, fontSize: large ? 18 : 14, color: '#0f172a' }}>{value}</div>
                                </div>
                            ))}
                        </div>

                        {/* ── Edit rates ── */}
                        {canEdit && (
                            <div>
                                <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center', marginBottom: 10 }}>
                                    <span style={{ fontWeight: 700, fontSize: 13, color: '#334155' }}>Edit rates</span>
                                    <button
                                        onClick={() => setEditMode(v => !v)}
                                        style={{ fontSize: 12, padding: '4px 12px', borderRadius: 8, border: '1px solid #e2e8f0', background: editMode ? '#eff6ff' : 'white', color: editMode ? '#2563eb' : '#475569', cursor: 'pointer', fontWeight: 600 }}
                                    >
                                        {editMode ? 'Cancel' : 'Edit'}
                                    </button>
                                </div>
                                {editMode && (
                                    <form onSubmit={handleSaveEdit} style={{ display: 'grid', gridTemplateColumns: '1fr 1fr', gap: 10 }}>
                                        <div className="form-row">
                                            <label>Hourly rate</label>
                                            <input type="number" step="0.01" value={editForm.hourlyRate} onChange={e => setEditForm(p => ({ ...p, hourlyRate: e.target.value }))} required />
                                        </div>
                                        <div className="form-row">
                                            <label>Extra costs</label>
                                            <input type="number" step="0.01" value={editForm.extraCosts} onChange={e => setEditForm(p => ({ ...p, extraCosts: e.target.value }))} />
                                        </div>
                                        <div style={{ gridColumn: 'span 2' }}>
                                            <button className="primary-button" style={{ fontSize: 13, padding: '8px 16px' }} disabled={saving}>{saving ? 'Saving…' : 'Save rates'}</button>
                                        </div>
                                    </form>
                                )}
                            </div>
                        )}

                        {/* ── Status update ── */}
                        <div>
                            <div style={{ fontWeight: 700, fontSize: 13, color: '#334155', marginBottom: 10 }}>Status</div>
                            <div style={{ display: 'flex', gap: 8, alignItems: 'center', flexWrap: 'wrap' }}>
                                <select
                                    value={statusVal}
                                    onChange={e => setStatusVal(e.target.value)}
                                    disabled={role !== 'ADMIN' && role !== 'LEAD'}
                                    style={{ border: '1px solid #cbd5e1', borderRadius: 9, padding: '7px 10px', fontSize: 13, background: 'white' }}
                                >
                                    {(role === 'ADMIN' ? INVOICE_STATUSES : LEAD_STATUS_TRANSITIONS).map(s => (
                                        <option key={s} value={s}>{s}</option>
                                    ))}
                                </select>
                                <button
                                    className="primary-button"
                                    style={{ fontSize: 13, padding: '7px 16px' }}
                                    onClick={handleStatusChange}
                                    disabled={saving || statusVal === invoice.status}
                                >
                                    {saving ? 'Updating…' : 'Update status'}
                                </button>
                            </div>
                            <p className="small-text" style={{ marginTop: 6, color: '#94a3b8' }}>
                                PAID / APPROVED status can only be set by the client.
                            </p>
                        </div>

                        {/* ── Time entries table ── */}
                        <div>
                            <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center', marginBottom: 10 }}>
                                <span style={{ fontWeight: 700, fontSize: 13, color: '#334155' }}>Time entries</span>
                                <span style={{ fontSize: 12, padding: '2px 8px', borderRadius: 999, background: '#f1f5f9', color: '#475569', border: '1px solid #e2e8f0', fontWeight: 600 }}>{entries.length} entries</span>
                            </div>

                            {entries.length === 0 ? (
                                <div style={{ padding: '14px', borderRadius: 10, border: '1px solid #fecaca', background: '#fff5f5', fontSize: 13, color: '#dc2626', fontWeight: 600 }}>
                                    ⚠ No time entries — invoice total is based on extra costs only.
                                </div>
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
                                            const user = userById.get(String(entry.userId));
                                            const name = user?.fullName || user?.email || `User ${entry.userId}`;
                                            return (
                                                <tr key={entry.timeEntryId}>
                                                    <td>
                                                        <div style={{ display: 'flex', alignItems: 'center', gap: 7 }}>
                                                            <Avatar name={name} size={22} />
                                                            {name}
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

                        {/* ── Hours per developer chart ── */}
                        {hoursPerUser.length > 0 && (
                            <div>
                                <div style={{ fontWeight: 700, fontSize: 13, color: '#334155', marginBottom: 10 }}>Hours per developer</div>
                                <HoursPerDevChart hoursPerUser={hoursPerUser} userById={userById} />
                            </div>
                        )}

                        {/* ── Delete ── */}
                        {canDelete && (
                            <div style={{ paddingTop: 4, borderTop: '1px solid #f1f5f9' }}>
                                <div style={{ fontWeight: 700, fontSize: 13, color: '#334155', marginBottom: 10 }}>Danger zone</div>
                                {!delConfirm ? (
                                    <button
                                        onClick={() => setDelConfirm(true)}
                                        style={{ fontSize: 13, padding: '7px 16px', borderRadius: 9, border: '1px solid #fecaca', background: '#fff5f5', color: '#dc2626', cursor: 'pointer', fontWeight: 700 }}
                                    >
                                        🗑 Delete invoice
                                    </button>
                                ) : (
                                    <div style={{ display: 'flex', flexDirection: 'column', gap: 8 }}>
                                        <p style={{ margin: 0, fontSize: 13, color: '#dc2626', fontWeight: 600 }}>
                                            Delete invoice #{invoiceId}? This cannot be undone.
                                        </p>
                                        <div style={{ display: 'flex', gap: 8 }}>
                                            <button onClick={() => handleDelete(false)} disabled={saving} style={{ fontSize: 13, padding: '6px 14px', borderRadius: 9, border: 'none', background: '#dc2626', color: 'white', cursor: 'pointer', fontWeight: 700 }}>
                                                Delete invoice only
                                            </button>
                                            <button onClick={() => handleDelete(true)} disabled={saving} style={{ fontSize: 13, padding: '6px 14px', borderRadius: 9, border: 'none', background: '#7f1d1d', color: 'white', cursor: 'pointer', fontWeight: 700 }}>
                                                Delete with entries
                                            </button>
                                            <button onClick={() => setDelConfirm(false)} style={{ fontSize: 13, padding: '6px 14px', borderRadius: 9, border: '1px solid #e2e8f0', background: 'white', cursor: 'pointer' }}>
                                                Cancel
                                            </button>
                                        </div>
                                    </div>
                                )}
                            </div>
                        )}
                    </>
                )}
            </div>
        </div>
    );
}

// ─── Invoice card ─────────────────────────────────────────────────────────────

function InvoiceCard({ invoice, onViewEntries, onEditRate, role }) {
    const slowPay  = isSlowPay(invoice);
    const noHours  = hasNoHours(invoice);
    const daysSent = daysSince(invoice.issueDate);
    const isAdmin  = role === 'ADMIN';

    const borderColor = invoice.status === 'OVERDUE'
        ? '#fecaca'
        : invoice.status === 'PAID'
            ? '#bbf7d0'
            : slowPay
                ? '#fde68a'
                : '#e2e8f0';

    const bgColor = invoice.status === 'OVERDUE'
        ? '#fff5f5'
        : invoice.status === 'PAID'
            ? '#f0fdf4'
            : slowPay
                ? '#fffbeb'
                : 'white';

    const canEdit   = (isAdmin || role === 'LEAD') && invoice.status !== 'PAID' && invoice.status !== 'CANCELLED';
    const canDelete = isAdmin || role === 'LEAD';

    return (
        <div style={{ padding: '16px 18px', borderRadius: 14, border: `1.5px solid ${borderColor}`, background: bgColor, display: 'flex', flexDirection: 'column', gap: 12 }}>
            {/* Top row: ID + date + status */}
            <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'flex-start', gap: 10 }}>
                <div>
                    <div style={{ fontWeight: 700, fontSize: 14, color: '#0f172a' }}>Invoice #{invoice.invoiceId}</div>
                    <div className="small-text" style={{ color: '#64748b', marginTop: 2 }}>Issued {formatDate(invoice.issueDate)}</div>
                </div>
                <Status value={invoice.status} />
            </div>

            {/* Amount — prominent */}
            <div style={{ fontSize: 26, fontWeight: 800, color: '#0f172a', lineHeight: 1 }}>
                ${formatMoney(invoice.totalAmount)}
            </div>

            {/* Rate + hours row */}
            <div style={{ display: 'flex', gap: 16, fontSize: 13, color: '#64748b' }}>
                <span>${formatMoney(invoice.hourlyRate)}/hr</span>
                <span>{invoice.totalHours ?? 0}h logged</span>
                {invoice.extraCosts > 0 && <span>+${formatMoney(invoice.extraCosts)} extras</span>}
            </div>

            {/* Health badges */}
            <div style={{ display: 'flex', gap: 6, flexWrap: 'wrap' }}>
                {/* Time entries count */}
                <span style={{ fontSize: 11, fontWeight: 700, padding: '2px 8px', borderRadius: 999, background: '#f1f5f9', color: '#475569', border: '1px solid #e2e8f0' }}>
                    {(invoice.timeEntries?.length ?? invoice.entriesCount ?? '?')} entries
                </span>

                {/* Slow pay warning */}
                {slowPay && (
                    <span style={{ fontSize: 11, fontWeight: 700, padding: '2px 8px', borderRadius: 999, background: '#fef9c3', color: '#854d0e', border: '1px solid #fde68a' }}>
                        ⏳ Awaiting response ({daysSent}d)
                    </span>
                )}

                {/* No hours warning */}
                {noHours && (
                    <span style={{ fontSize: 11, fontWeight: 700, padding: '2px 8px', borderRadius: 999, background: '#fee2e2', color: '#991b1b', border: '1px solid #fecaca' }}>
                        ⚠ No time logged
                    </span>
                )}
            </div>

            {/* Action buttons */}
            <div style={{ display: 'flex', gap: 7, flexWrap: 'wrap', paddingTop: 4, borderTop: '1px solid #f1f5f9' }}>
                <button
                    onClick={() => onViewEntries(invoice.invoiceId)}
                    style={{ fontSize: 12, padding: '5px 12px', borderRadius: 8, border: '1px solid #e2e8f0', background: 'white', cursor: 'pointer', fontWeight: 600, color: '#0f172a' }}
                >
                    View entries
                </button>
                {canEdit && (
                    <button
                        onClick={() => onEditRate(invoice.invoiceId)}
                        style={{ fontSize: 12, padding: '5px 12px', borderRadius: 8, border: '1px solid #dbeafe', background: '#eff6ff', cursor: 'pointer', fontWeight: 600, color: '#1d4ed8' }}
                    >
                        Edit rate
                    </button>
                )}
            </div>
        </div>
    );
}

// ─── Project invoice group ────────────────────────────────────────────────────

function ProjectInvoiceGroup({ projectId, projectName, invoices, userById, role, onViewEntries, onEditRate, onBulkStatus }) {
    const [collapsed, setCollapsed] = useState(false);
    const isAdmin = role === 'ADMIN';

    const totalBilled    = invoices.reduce((s, inv) => s + (Number(inv.totalAmount) || 0), 0);
    const totalCollected = invoices.filter(inv => inv.status === 'PAID').reduce((s, inv) => s + (Number(inv.totalAmount) || 0), 0);
    const hasOverdue     = invoices.some(inv => inv.status === 'OVERDUE');

    return (
        <div style={{ marginBottom: 20 }}>
            {/* Group header */}
            <div
                onClick={() => setCollapsed(v => !v)}
                style={{ display: 'flex', alignItems: 'center', gap: 12, padding: '10px 16px', borderRadius: 12, background: 'white', border: `1px solid ${hasOverdue ? '#fecaca' : '#e2e8f0'}`, marginBottom: collapsed ? 0 : 10, cursor: 'pointer', userSelect: 'none' }}
            >
                <span style={{ fontSize: 13, color: '#94a3b8' }}>{collapsed ? '▶' : '▼'}</span>
                <span style={{ fontWeight: 700, fontSize: 15, color: '#0f172a', flex: 1 }}>{projectName}</span>
                <span style={{ fontSize: 13, color: '#64748b' }}>
                    Billed: <strong>${formatMoney(totalBilled)}</strong>
                    <span style={{ margin: '0 8px', color: '#e2e8f0' }}>|</span>
                    Collected: <strong style={{ color: '#16a34a' }}>${formatMoney(totalCollected)}</strong>
                </span>
                <span style={{ fontSize: 12, padding: '2px 8px', borderRadius: 999, background: '#f1f5f9', color: '#475569', fontWeight: 600 }}>
                    {invoices.length} invoice{invoices.length !== 1 ? 's' : ''}
                </span>

                {/* Admin-only bulk update */}
                {isAdmin && !collapsed && (
                    <div onClick={e => e.stopPropagation()} style={{ marginLeft: 8 }}>
                        <select
                            onChange={e => { if (e.target.value) { onBulkStatus(projectId, e.target.value); e.target.value = ''; } }}
                            defaultValue=""
                            style={{ fontSize: 12, padding: '4px 8px', borderRadius: 8, border: '1px solid #e2e8f0', background: 'white', cursor: 'pointer' }}
                        >
                            <option value="" disabled>Bulk update…</option>
                            <option value="SENT">Mark all → SENT</option>
                            <option value="VIEWED">Mark all → VIEWED</option>
                            <option value="PAID">Mark all → PAID</option>
                            <option value="OVERDUE">Mark all → OVERDUE</option>
                        </select>
                    </div>
                )}
            </div>

            {/* Invoice cards grid */}
            {!collapsed && (
                <div style={{ display: 'grid', gridTemplateColumns: 'repeat(auto-fill, minmax(280px, 1fr))', gap: 12 }}>
                    {invoices.map(inv => (
                        <InvoiceCard
                            key={inv.invoiceId}
                            invoice={inv}
                            role={role}
                            onViewEntries={onViewEntries}
                            onEditRate={onEditRate}
                        />
                    ))}
                </div>
            )}
        </div>
    );
}

// ─── Compact inline create form ───────────────────────────────────────────────

function InlineCreateForm({ projects, onCreated, onError }) {
    const [form,       setForm]       = useState({ projectId: '', issueDate: todayInputValue(), hourlyRate: '', extraCosts: '0' });
    const [saving,     setSaving]     = useState(false);
    const [activeInv,  setActiveInv]  = useState(null);   // existing invoice for selected project
    const [checkingInv, setCheckingInv] = useState(false);

    function handleChange(e) {
        const { name, value } = e.target;
        setForm(prev => ({ ...prev, [name]: value }));
    }

    // When project changes, check for existing invoice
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
        setSaving(true);
        try {
            const created = await apiRequest('/api/invoices', {
                method: 'POST',
                body: JSON.stringify({
                    projectId: Number(form.projectId),
                    issueDate: form.issueDate || todayInputValue(),
                    hourlyRate: Number(form.hourlyRate),
                    extraCosts: Number(form.extraCosts || 0),
                }),
            });
            setForm({ projectId: '', issueDate: todayInputValue(), hourlyRate: '', extraCosts: '0' });
            setActiveInv(null);
            onCreated(created);
        } catch (err) {
            onError(err.message || 'Failed to create invoice.');
        } finally {
            setSaving(false);
        }
    }

    return (
        <div className="card" style={{ marginBottom: 20 }}>
            <div style={{ fontWeight: 700, fontSize: 14, color: '#0f172a', marginBottom: 12 }}>Create invoice</div>
            <form onSubmit={handleSubmit}>
                {/* Horizontal form row */}
                <div style={{ display: 'flex', gap: 10, flexWrap: 'wrap', alignItems: 'flex-end' }}>
                    <div className="form-row" style={{ flex: '2 1 180px' }}>
                        <label>Project *</label>
                        <select name="projectId" value={form.projectId} onChange={handleChange} required>
                            <option value="">Select project…</option>
                            {projects.map(p => <option key={p.projectId} value={p.projectId}>{p.name}</option>)}
                        </select>
                    </div>
                    <div className="form-row" style={{ flex: '1 1 140px' }}>
                        <label>Issue date</label>
                        <input name="issueDate" type="date" value={form.issueDate} onChange={handleChange} required />
                    </div>
                    <div className="form-row" style={{ flex: '1 1 110px' }}>
                        <label>Hourly rate *</label>
                        <input name="hourlyRate" type="number" min="0.01" step="0.01" value={form.hourlyRate} onChange={handleChange} placeholder="80" required />
                    </div>
                    <div className="form-row" style={{ flex: '1 1 100px' }}>
                        <label>Extra costs</label>
                        <input name="extraCosts" type="number" min="0" step="0.01" value={form.extraCosts} onChange={handleChange} placeholder="0" />
                    </div>
                    <button className="primary-button" type="submit" disabled={saving} style={{ flexShrink: 0, alignSelf: 'flex-end', marginBottom: 0 }}>
                        {saving ? 'Creating…' : 'Create'}
                    </button>
                </div>

                {/* Project invoice status note */}
                {form.projectId && (
                    <div style={{ marginTop: 10, fontSize: 12 }}>
                        {checkingInv ? (
                            <span style={{ color: '#64748b' }}>Checking existing invoices…</span>
                        ) : activeInv ? (
                            <span style={{ color: '#d97706', fontWeight: 600 }}>
                                ⚠ Active invoice exists: #{activeInv.invoiceId} · {activeInv.status} · ${formatMoney(activeInv.totalAmount)} — are you sure you want to create another?
                            </span>
                        ) : (
                            <span style={{ color: '#16a34a', fontWeight: 600 }}>
                                ✓ No active invoice for this project.
                            </span>
                        )}
                    </div>
                )}
            </form>
        </div>
    );
}

// ─── Main page ────────────────────────────────────────────────────────────────

export function LeadInvoicesPage() {
    const { auth } = useAuth();
    const role = auth?.role;

    const [invoices,  setInvoices]  = useState([]);
    const [projects,  setProjects]  = useState([]);
    const [users,     setUsers]     = useState([]);

    const [loading,   setLoading]   = useState(false);
    const [error,     setError]     = useState('');
    const [success,   setSuccess]   = useState('');

    // Detail slide panel
    const [panelInvoiceId, setPanelInvoiceId] = useState(null);
    const [panelOpen,      setPanelOpen]      = useState(false);

    // Status filter
    const [statusFilter, setStatusFilter] = useState('');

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

    // ── Financial summary ──

    const financials = useMemo(() => {
        const totalBilled    = invoices.reduce((s, inv) => s + (Number(inv.totalAmount) || 0), 0);
        const awaitingPayment = invoices
            .filter(inv => ['SENT', 'VIEWED', 'PARTIALLY_PAID'].includes(inv.status))
            .reduce((s, inv) => s + (Number(inv.totalAmount) || 0), 0);
        const collected = invoices
            .filter(inv => inv.status === 'PAID')
            .reduce((s, inv) => s + (Number(inv.totalAmount) || 0), 0);
        const overdueCount = invoices.filter(inv => inv.status === 'OVERDUE').length;
        return { totalBilled, awaitingPayment, collected, overdueCount };
    }, [invoices]);

    // ── Filtered + grouped ──

    const filteredInvoices = useMemo(() =>
            statusFilter ? invoices.filter(inv => inv.status === statusFilter) : invoices,
        [invoices, statusFilter]);

    const invoicesByProject = useMemo(() => {
        const groups = new Map();
        filteredInvoices.forEach(inv => {
            const key = String(inv.projectId);
            if (!groups.has(key)) groups.set(key, []);
            groups.get(key).push(inv);
        });
        return groups;
    }, [filteredInvoices]);

    // ── Data loading ──

    const loadData = useCallback(async () => {
        setLoading(true);
        setError('');

        const [invoicesRes, projectsRes, usersRes] = await Promise.allSettled([
            apiRequest('/api/invoices?page=0&size=200&sortBy=issueDate&direction=DESC'),
            apiRequest('/api/projects?page=0&size=1000&sort=projectId,asc'),
            apiRequest('/api/users'),
        ]);

        if (invoicesRes.status === 'fulfilled')  setInvoices(normalizeList(invoicesRes.value));
        if (projectsRes.status === 'fulfilled')  setProjects(normalizeList(projectsRes.value));
        if (usersRes.status === 'fulfilled')     setUsers(normalizeList(usersRes.value));

        if (invoicesRes.status === 'rejected')   setError(invoicesRes.reason?.message || 'Failed to load invoices.');
        setLoading(false);
    }, []);

    useEffect(() => { loadData(); }, [loadData]);

    // ── Panel helpers ──

    function openPanel(invoiceId) {
        setPanelInvoiceId(invoiceId);
        setPanelOpen(true);
    }

    function closePanel() {
        setPanelOpen(false);
        setTimeout(() => setPanelInvoiceId(null), 250); // wait for slide-out animation
    }

    // ── Invoice actions ──

    function handleInvoiceCreated(created) {
        setSuccess(`Invoice #${created?.invoiceId ?? '?'} created.`);
        loadData();
    }

    async function handleBulkStatus(projectId, newStatus) {
        setError(''); setSuccess('');
        try {
            await apiRequest(`/api/invoices/project/${projectId}/bulk-status`, {
                method: 'POST',
                body: JSON.stringify({ status: newStatus }),
            });
            setSuccess(`All invoices for project updated to ${newStatus}.`);
            await loadData();
        } catch (err) {
            setError(err.message || 'Bulk update failed.');
        }
    }

    // ── Render ──

    const groups = [...invoicesByProject.entries()];

    return (
        <div style={{ paddingBottom: 40 }}>
            <FeedbackToast error={error} success={success} info={loading ? 'Loading invoices…' : ''} />

            {/* Slide panel backdrop */}
            {panelOpen && (
                <div
                    onClick={closePanel}
                    style={{ position: 'fixed', inset: 0, background: 'rgba(15,23,42,0.3)', zIndex: 300, transition: 'opacity 0.2s' }}
                />
            )}

            {/* Slide panel */}
            <div style={{
                position: 'fixed', top: 0, right: 0, bottom: 0, width: 480, maxWidth: '95vw',
                background: 'white', boxShadow: '-8px 0 40px rgba(15,23,42,0.14)', zIndex: 301,
                transform: panelOpen ? 'translateX(0)' : 'translateX(100%)',
                transition: 'transform 0.25s cubic-bezier(0.4, 0, 0.2, 1)',
                display: 'flex', flexDirection: 'column',
            }}>
                {panelInvoiceId && (
                    <InvoiceDetailPanel
                        invoiceId={panelInvoiceId}
                        projectMap={projectMap}
                        userById={userById}
                        role={role}
                        onClose={closePanel}
                        onUpdated={() => { setSuccess('Invoice updated.'); loadData(); }}
                        onDeleted={() => { setSuccess('Invoice deleted.'); loadData(); }}
                        onError={msg => setError(msg)}
                    />
                )}
            </div>

            {/* Page header */}
            <div className="page-header">
                <div>
                    <h2>Invoices</h2>
                    <p style={{ color: '#64748b' }}>
                        {invoices.length} invoice{invoices.length !== 1 ? 's' : ''} across {invoicesByProject.size} project{invoicesByProject.size !== 1 ? 's' : ''}
                    </p>
                </div>
                <div className="button-row">
                    <button className="secondary-button" onClick={loadData} disabled={loading}>{loading ? 'Refreshing…' : '↻ Refresh'}</button>
                </div>
            </div>

            {/* ① Financial summary strip */}
            <div style={{ display: 'grid', gridTemplateColumns: 'repeat(4, 1fr)', gap: 14, marginBottom: 20 }}>
                <StatCard label="Total billed"       value={financials.totalBilled}     accent="#3b82f6" isMoney sublabel={`${invoices.length} invoices`} />
                <StatCard label="Awaiting payment"   value={financials.awaitingPayment}  accent="#d97706" isMoney sublabel="SENT + VIEWED + PARTIALLY PAID" />
                <StatCard label="Collected"          value={financials.collected}        accent="#16a34a" isMoney sublabel="PAID invoices" />
                <StatCard
                    label="Overdue invoices"
                    value={financials.overdueCount}
                    accent={financials.overdueCount > 0 ? '#dc2626' : '#94a3b8'}
                    sublabel={financials.overdueCount > 0 ? 'Needs attention' : 'None overdue'}
                />
            </div>

            {/* ② Compact create form */}
            {(role === 'ADMIN' || role === 'LEAD') && (
                <InlineCreateForm
                    projects={projects}
                    onCreated={handleInvoiceCreated}
                    onError={msg => setError(msg)}
                />
            )}

            {/* ③ Status filter chips */}
            <div style={{ display: 'flex', gap: 8, marginBottom: 16, flexWrap: 'wrap', alignItems: 'center' }}>
                <span style={{ fontSize: 13, color: '#64748b', fontWeight: 600 }}>Filter:</span>
                {['', ...INVOICE_STATUSES].map(s => {
                    const count = s ? invoices.filter(inv => inv.status === s).length : invoices.length;
                    const active = statusFilter === s;
                    return (
                        <button
                            key={s || 'all'}
                            onClick={() => setStatusFilter(s)}
                            style={{
                                padding: '4px 12px', borderRadius: 999, fontSize: 12, fontWeight: 700, cursor: 'pointer',
                                border: active ? '1.5px solid #2563eb' : '1.5px solid #e2e8f0',
                                background: active ? '#eff6ff' : 'white',
                                color: active ? '#1d4ed8' : '#475569',
                            }}
                        >
                            {s || 'All'} ({count})
                        </button>
                    );
                })}
            </div>

            {/* ④ Invoice groups */}
            {loading ? (
                <p className="small-text" style={{ color: '#64748b', padding: '12px 0' }}>Loading invoices…</p>
            ) : groups.length === 0 ? (
                <div className="card" style={{ textAlign: 'center', padding: '40px 20px', color: '#94a3b8' }}>
                    {invoices.length === 0 ? 'No invoices yet. Create one above.' : 'No invoices match the current filter.'}
                </div>
            ) : (
                groups.map(([projectId, projectInvoices]) => (
                    <ProjectInvoiceGroup
                        key={projectId}
                        projectId={projectId}
                        projectName={projectMap.get(projectId) || `Project ${projectId}`}
                        invoices={projectInvoices}
                        userById={userById}
                        role={role}
                        onViewEntries={invoiceId => openPanel(invoiceId)}
                        onEditRate={invoiceId => openPanel(invoiceId)}
                        onBulkStatus={handleBulkStatus}
                    />
                ))
            )}
        </div>
    );
}