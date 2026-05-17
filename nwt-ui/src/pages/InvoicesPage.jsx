import { useEffect, useState } from 'react';
import { apiRequest, normalizeList } from '../api/http.js';
import { useAuth } from '../auth/AuthContext.jsx';
import { Status } from '../components/Status.jsx';

const invoiceStatuses = [
    'SENT',
    'VIEWED',
    'PARTIALLY_PAID',
    'PAID',
    'OVERDUE',
    'CANCELLED'
];

const emptyForm = {
    projectId: '',
    issueDate: '',
    hourlyRate: '',
    extraCosts: ''
};

function formatDate(value) {
    if (!value) return 'N/A';

    const date = new Date(value);
    if (Number.isNaN(date.getTime())) return value;

    return date.toLocaleDateString();
}

export function InvoicesPage() {
    const { auth } = useAuth();

    const [invoices, setInvoices] = useState([]);
    const [form, setForm] = useState(emptyForm);

    const [loading, setLoading] = useState(false);
    const [saving, setSaving] = useState(false);

    const [error, setError] = useState('');
    const [success, setSuccess] = useState('');

    const canCreateInvoice = auth?.role === 'ADMIN' || auth?.role === 'LEAD';
    const canChangeInvoiceStatus = auth?.role === 'ADMIN' || auth?.role === 'CLIENT';

    async function loadInvoices() {
        setLoading(true);
        setError('');

        try {
            const data = await apiRequest('/api/invoices');
            setInvoices(normalizeList(data));
        } catch (err) {
            setError(err.message || 'Failed to load invoices.');
        } finally {
            setLoading(false);
        }
    }

    useEffect(() => {
        loadInvoices();
    }, []);

    function updateField(event) {
        const { name, value } = event.target;

        setForm((current) => ({
            ...current,
            [name]: value
        }));
    }

    async function handleCreateInvoice(event) {
        event.preventDefault();

        setSaving(true);
        setError('');
        setSuccess('');

        try {
            await apiRequest('/api/invoices', {
                method: 'POST',
                body: JSON.stringify({
                    projectId: Number(form.projectId),
                    issueDate: form.issueDate || null,
                    hourlyRate: Number(form.hourlyRate),
                    extraCosts: Number(form.extraCosts)
                })
            });

            setForm(emptyForm);
            setSuccess('Invoice created successfully.');
            await loadInvoices();
        } catch (err) {
            setError(err.message || 'Failed to create invoice.');
        } finally {
            setSaving(false);
        }
    }

    async function changeInvoiceStatus(invoiceId, status) {
        setError('');
        setSuccess('');

        try {
            await apiRequest(`/api/invoices/${invoiceId}/status`, {
                method: 'PATCH',
                body: JSON.stringify({
                    status,
                    clientComment: `Status changed from frontend to ${status}`
                })
            });

            setSuccess(`Invoice ${invoiceId} status changed to ${status}.`);
            await loadInvoices();
        } catch (err) {
            setError(err.message || 'Failed to change invoice status.');
        }
    }

    return (
        <div>
            <div className="page-header">
                <div>
                    <h2>Invoices</h2>
                    <p>Invoices demonstrate billing-service integration through the gateway.</p>
                </div>

                <button className="secondary-button" onClick={loadInvoices}>
                    Refresh
                </button>
            </div>

            {error && <div className="error-box">{error}</div>}
            {success && <div className="success-box">{success}</div>}
            {loading && <div className="info-box">Loading invoices...</div>}

            <div className="grid grid-2">
                {canCreateInvoice && (
                    <div className="card">
                        <h3>Create invoice</h3>

                        <form className="form-grid" onSubmit={handleCreateInvoice}>
                            <div className="form-row">
                                <label>Project ID</label>
                                <input
                                    name="projectId"
                                    type="number"
                                    value={form.projectId}
                                    onChange={updateField}
                                    placeholder="1"
                                    required
                                />
                            </div>

                            <div className="form-row">
                                <label>Issue date</label>
                                <input
                                    name="issueDate"
                                    type="date"
                                    value={form.issueDate}
                                    onChange={updateField}
                                />
                            </div>

                            <div className="form-row">
                                <label>Hourly rate</label>
                                <input
                                    name="hourlyRate"
                                    type="number"
                                    step="0.01"
                                    value={form.hourlyRate}
                                    onChange={updateField}
                                    placeholder="80"
                                    required
                                />
                            </div>

                            <div className="form-row">
                                <label>Extra costs</label>
                                <input
                                    name="extraCosts"
                                    type="number"
                                    step="0.01"
                                    value={form.extraCosts}
                                    onChange={updateField}
                                    placeholder="40"
                                    required
                                />
                            </div>

                            <button className="primary-button" disabled={saving}>
                                {saving ? 'Saving...' : 'Create invoice'}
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
                        ADMIN and LEAD can create invoices. CLIENT or ADMIN can change invoice status.
                    </p>
                </div>
            </div>

            <div className="card" style={{ marginTop: 18 }}>
                <h3>Invoice list</h3>

                <div className="table-wrap">
                    <table className="data-table">
                        <thead>
                        <tr>
                            <th>ID</th>
                            <th>Project</th>
                            <th>Issue date</th>
                            <th>Hours</th>
                            <th>Rate</th>
                            <th>Extra costs</th>
                            <th>Total</th>
                            <th>Status</th>
                            <th>Change status</th>
                        </tr>
                        </thead>

                        <tbody>
                        {invoices.map((invoice) => (
                            <tr key={invoice.invoiceId}>
                                <td>{invoice.invoiceId}</td>
                                <td>{invoice.projectId}</td>
                                <td>{formatDate(invoice.issueDate)}</td>
                                <td>{invoice.totalHours ?? 0}</td>
                                <td>{invoice.hourlyRate}</td>
                                <td>{invoice.extraCosts}</td>
                                <td>{invoice.totalAmount}</td>
                                <td>
                                    <Status value={invoice.status} />
                                </td>
                                <td>
                                    {canChangeInvoiceStatus ? (
                                        <select
                                            value={invoice.status || 'SENT'}
                                            onChange={(event) =>
                                                changeInvoiceStatus(invoice.invoiceId, event.target.value)
                                            }
                                        >
                                            {invoiceStatuses.map((status) => (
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
                        ))}

                        {invoices.length === 0 && (
                            <tr>
                                <td colSpan="9" className="empty-state">
                                    No invoices visible for this user.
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