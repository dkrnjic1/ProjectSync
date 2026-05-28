import { useEffect, useMemo, useState } from 'react';
import { apiRequest, normalizeList } from '../api/http.js';
import { useAuth } from '../auth/AuthContext.jsx';
import { FeedbackToast } from '../components/FeedbackToast.jsx';
import { Status } from '../components/Status.jsx';

const invoiceStatuses = [
    'SENT',
    'VIEWED',
    'PARTIALLY_PAID',
    'PAID',
    'OVERDUE',
    'CANCELLED'
];

const emptyEditForm = {
    hourlyRate: '',
    extraCosts: ''
};

const emptyStatusForm = {
    status: 'SENT',
    clientComment: ''
};

const emptyTimeEntryForm = {
    projectId: '',
    userId: '',
    hours: '',
    description: '',
    workDate: ''
};

function todayInputValue() {
    return new Date().toISOString().slice(0, 10);
}

function createEmptyInvoiceForm() {
    return {
        projectId: '',
        issueDate: todayInputValue(),
        hourlyRate: '',
        extraCosts: '0'
    };
}

function formatDate(value) {
    if (!value) return 'N/A';

    const date = new Date(value);
    if (Number.isNaN(date.getTime())) return value;

    return date.toLocaleDateString();
}

function formatMoney(value) {
    const number = Number(value ?? 0);
    return number.toFixed(2);
}

function normalizePage(data) {
    const content = normalizeList(data);

    return {
        content,
        page: data?.number ?? data?.page ?? 0,
        totalPages: data?.totalPages ?? 1,
        totalElements: data?.totalElements ?? content.length
    };
}

export function InvoicesPage() {
    const { auth } = useAuth();

    const [invoices, setInvoices] = useState([]);
    const [projects, setProjects] = useState([]);
    const [users, setUsers] = useState([]);

    const [invoiceForm, setInvoiceForm] = useState(() => createEmptyInvoiceForm());
    const [editForm, setEditForm] = useState(emptyEditForm);
    const [statusForm, setStatusForm] = useState(emptyStatusForm);
    const [timeEntryForm, setTimeEntryForm] = useState(emptyTimeEntryForm);

    const [selectedInvoice, setSelectedInvoice] = useState(null);

    const [statusFilter, setStatusFilter] = useState('');
    const [page, setPage] = useState(0);
    const [pageInfo, setPageInfo] = useState({
        totalPages: 1,
        totalElements: 0
    });

    const [loading, setLoading] = useState(false);
    const [detailLoading, setDetailLoading] = useState(false);
    const [saving, setSaving] = useState(false);

    const [error, setError] = useState('');
    const [success, setSuccess] = useState('');

    const role = auth?.role;

    const canCreateInvoice = role === 'ADMIN' || role === 'LEAD';
    const canMutateInvoice = role === 'ADMIN' || role === 'LEAD';
    const canChangeInvoiceStatus = role === 'ADMIN' || role === 'CLIENT';
    const canCreateTimeEntry = role === 'ADMIN' || role === 'DEVELOPER';

    const projectOptions = useMemo(() => normalizeList(projects), [projects]);
    const userOptions = useMemo(() => normalizeList(users), [users]);

    const projectById = useMemo(() => {
        const map = new Map();

        projectOptions.forEach((project) => {
            map.set(String(project.projectId), project);
        });

        return map;
    }, [projectOptions]);

    const userById = useMemo(() => {
        const map = new Map();

        userOptions.forEach((user) => {
            map.set(String(user.userId), user);
        });

        return map;
    }, [userOptions]);

    function projectLabel(projectId) {
        if (!projectId && projectId !== 0) return 'N/A';

        const project = projectById.get(String(projectId));

        return project?.name || `Project ${projectId}`;
    }

    function userLabel(userId) {
        if (!userId && userId !== 0) return 'N/A';

        const user = userById.get(String(userId));

        if (String(userId) === String(auth?.userId) && auth?.email) {
            return user?.fullName || user?.email || auth.email;
        }

        return user?.fullName || user?.email || `User ${userId}`;
    }

    async function loadInvoices(nextPage = page, nextStatusFilter = statusFilter) {
        setLoading(true);
        setError('');

        try {
            const query = new URLSearchParams({
                page: String(nextPage),
                size: '10',
                sortBy: 'issueDate',
                direction: 'DESC'
            });

            const path = nextStatusFilter
                ? `/api/invoices/status/${nextStatusFilter}/paginated?${query.toString()}`
                : `/api/invoices/paginated?${query.toString()}`;

            const data = await apiRequest(path);
            const normalized = normalizePage(data);

            setInvoices(normalized.content);
            setPage(normalized.page);
            setPageInfo({
                totalPages: normalized.totalPages,
                totalElements: normalized.totalElements
            });
        } catch (err) {
            setError(err.message || 'Failed to load invoices.');
        } finally {
            setLoading(false);
        }
    }

    async function loadProjectsAndUsers() {
        const requests = [];

        if (role === 'ADMIN' || role === 'LEAD' || role === 'DEVELOPER') {
            requests.push(apiRequest('/api/projects?page=0&size=1000&sort=projectId,asc'));
        } else if (role === 'CLIENT') {
            requests.push(apiRequest(`/api/projects/client/${auth.userId}`));
        } else {
            requests.push(Promise.resolve([]));
        }

        requests.push(apiRequest('/api/users'));

        const results = await Promise.allSettled(requests);

        if (results[0]?.status === 'fulfilled') {
            setProjects(normalizeList(results[0].value));
        }

        if (results[1]?.status === 'fulfilled') {
            setUsers(normalizeList(results[1].value));
        }
    }

    async function loadInvoiceDetails(invoiceId) {
        if (!invoiceId) return;

        setDetailLoading(true);
        setError('');

        try {
            const data = await apiRequest(`/api/invoices/${invoiceId}/with-entries`);

            setSelectedInvoice(data);

            setEditForm({
                hourlyRate: String(data.hourlyRate ?? ''),
                extraCosts: String(data.extraCosts ?? '')
            });

            setStatusForm({
                status: data.status || 'SENT',
                clientComment: data.clientComment || ''
            });

            setTimeEntryForm({
                projectId: String(data.projectId ?? ''),
                userId: role === 'DEVELOPER' ? String(auth?.userId ?? '') : '',
                hours: '',
                description: '',
                workDate: todayInputValue()
            });
        } catch (err) {
            setError(err.message || 'Failed to load invoice details.');
        } finally {
            setDetailLoading(false);
        }
    }

    useEffect(() => {
        loadInvoices(0, statusFilter);
        loadProjectsAndUsers();
    }, [role]);

    function updateInvoiceForm(event) {
        const { name, value } = event.target;
        setInvoiceForm((current) => ({ ...current, [name]: value }));
    }

    function updateEditForm(event) {
        const { name, value } = event.target;
        setEditForm((current) => ({ ...current, [name]: value }));
    }

    function updateStatusForm(event) {
        const { name, value } = event.target;
        setStatusForm((current) => ({ ...current, [name]: value }));
    }

    function updateTimeEntryForm(event) {
        const { name, value } = event.target;
        setTimeEntryForm((current) => ({ ...current, [name]: value }));
    }

    async function handleFilterChange(event) {
        const nextStatus = event.target.value;
        setStatusFilter(nextStatus);
        await loadInvoices(0, nextStatus);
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
                    projectId: Number(invoiceForm.projectId),
                    issueDate: invoiceForm.issueDate || todayInputValue(),
                    hourlyRate: Number(invoiceForm.hourlyRate),
                    extraCosts: Number(invoiceForm.extraCosts || 0)
                })
            });

            setInvoiceForm(createEmptyInvoiceForm());
            setSuccess('Invoice created successfully.');
            await loadInvoices(0, statusFilter);
        } catch (err) {
            setError(err.message || 'Failed to create invoice.');
        } finally {
            setSaving(false);
        }
    }

    async function handleUpdateInvoice(event) {
        event.preventDefault();

        if (!selectedInvoice) return;

        setSaving(true);
        setError('');
        setSuccess('');

        try {
            await apiRequest(`/api/invoices/${selectedInvoice.invoiceId}`, {
                method: 'PUT',
                body: JSON.stringify({
                    hourlyRate: Number(editForm.hourlyRate),
                    extraCosts: Number(editForm.extraCosts || 0)
                })
            });

            setSuccess(`Invoice ${selectedInvoice.invoiceId} updated.`);
            await loadInvoiceDetails(selectedInvoice.invoiceId);
            await loadInvoices(page, statusFilter);
        } catch (err) {
            setError(err.message || 'Failed to update invoice.');
        } finally {
            setSaving(false);
        }
    }

    async function handleChangeInvoiceStatus(event) {
        event.preventDefault();

        if (!selectedInvoice) return;

        setSaving(true);
        setError('');
        setSuccess('');

        try {
            await apiRequest(`/api/invoices/${selectedInvoice.invoiceId}/status`, {
                method: 'PATCH',
                body: JSON.stringify({
                    status: statusForm.status,
                    clientComment: statusForm.clientComment || null
                })
            });

            setSuccess(`Invoice ${selectedInvoice.invoiceId} status changed to ${statusForm.status}.`);
            await loadInvoiceDetails(selectedInvoice.invoiceId);
            await loadInvoices(page, statusFilter);
        } catch (err) {
            setError(err.message || 'Failed to change invoice status.');
        } finally {
            setSaving(false);
        }
    }

    async function handleDeleteInvoice(withEntries = false) {
        if (!selectedInvoice) return;

        setSaving(true);
        setError('');
        setSuccess('');

        try {
            const suffix = withEntries ? '/with-entries' : '';

            await apiRequest(`/api/invoices/${selectedInvoice.invoiceId}${suffix}`, {
                method: 'DELETE'
            });

            setSuccess(`Invoice ${selectedInvoice.invoiceId} deleted.`);
            setSelectedInvoice(null);
            await loadInvoices(0, statusFilter);
        } catch (err) {
            setError(err.message || 'Failed to delete invoice.');
        } finally {
            setSaving(false);
        }
    }

    async function handleCreateTimeEntry(event) {
        event.preventDefault();

        if (!selectedInvoice) return;

        setSaving(true);
        setError('');
        setSuccess('');

        try {
            const entryUserId =
                role === 'DEVELOPER'
                    ? Number(auth?.userId)
                    : Number(timeEntryForm.userId);

            await apiRequest('/api/time-entries', {
                method: 'POST',
                body: JSON.stringify({
                    projectId: Number(timeEntryForm.projectId || selectedInvoice.projectId),
                    userId: entryUserId,
                    invoiceId: Number(selectedInvoice.invoiceId),
                    hours: Number(timeEntryForm.hours),
                    description: timeEntryForm.description || null,
                    workDate: timeEntryForm.workDate || todayInputValue()
                })
            });

            setSuccess('Time entry created. Invoice total was recalculated by billing-service.');
            await loadInvoiceDetails(selectedInvoice.invoiceId);
            await loadInvoices(page, statusFilter);
        } catch (err) {
            setError(err.message || 'Failed to create time entry.');
        } finally {
            setSaving(false);
        }
    }

    return (
        <div>
            <FeedbackToast error={error} success={success} info={saving ? 'Saving changes...' : ''} />

            <div className="page-header">
                <div>
                    <h2>Invoices</h2>
                    <p>
                        Billing-service integration: scoped invoices, invoice mutation,
                        client status updates and time entries.
                    </p>
                </div>

                <button className="secondary-button" onClick={() => loadInvoices(page, statusFilter)}>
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
                                <label>Project</label>

                                {projectOptions.length > 0 ? (
                                    <select
                                        name="projectId"
                                        value={invoiceForm.projectId}
                                        onChange={updateInvoiceForm}
                                        required
                                    >
                                        <option value="">Select project</option>
                                        {projectOptions.map((project) => (
                                            <option key={project.projectId} value={project.projectId}>
                                                {project.name}
                                            </option>
                                        ))}
                                    </select>
                                ) : (
                                    <input
                                        name="projectId"
                                        type="number"
                                        value={invoiceForm.projectId}
                                        onChange={updateInvoiceForm}
                                        placeholder="Project ID"
                                        required
                                    />
                                )}
                            </div>

                            <div className="form-row">
                                <label>Issue date</label>
                                <input
                                    name="issueDate"
                                    type="date"
                                    value={invoiceForm.issueDate}
                                    onChange={updateInvoiceForm}
                                    required
                                />
                            </div>

                            <div className="form-row">
                                <label>Hourly rate</label>
                                <input
                                    name="hourlyRate"
                                    type="number"
                                    min="0.01"
                                    step="0.01"
                                    value={invoiceForm.hourlyRate}
                                    onChange={updateInvoiceForm}
                                    placeholder="80"
                                    required
                                />
                            </div>

                            <div className="form-row">
                                <label>Extra costs</label>
                                <input
                                    name="extraCosts"
                                    type="number"
                                    min="0"
                                    step="0.01"
                                    value={invoiceForm.extraCosts}
                                    onChange={updateInvoiceForm}
                                    placeholder="0"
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
                    <h3>Role rules</h3>

                    <p>
                        Current role: <strong>{role}</strong>
                    </p>

                    <p className="small-text">
                        ADMIN sees all invoices. LEAD sees invoices for owned projects.
                        DEVELOPER sees invoices for projects where they have assigned tasks.
                        CLIENT sees invoices for their projects.
                    </p>

                    <p className="small-text">
                        Invoice total is calculated in backend as:
                        totalHours × hourlyRate + extraCosts.
                    </p>
                </div>
            </div>

            <div className="card" style={{ marginTop: 18 }}>
                <div className="page-header" style={{ marginBottom: 14 }}>
                    <div>
                        <h3>Invoice list</h3>
                        <p className="small-text">
                            Showing {invoices.length} of {pageInfo.totalElements} visible invoices.
                        </p>
                    </div>

                    <div className="form-row" style={{ minWidth: 240 }}>
                        <label>Status filter</label>
                        <select value={statusFilter} onChange={handleFilterChange}>
                            <option value="">All statuses</option>
                            {invoiceStatuses.map((status) => (
                                <option key={status} value={status}>
                                    {status}
                                </option>
                            ))}
                        </select>
                    </div>
                </div>

                <div className="table-wrap">
                    <table className="data-table">
                        <thead>
                        <tr>
                            <th>ID</th>
                            <th>Project</th>
                            <th>Issue date</th>
                            <th>Hours</th>
                            <th>Rate</th>
                            <th>Extra</th>
                            <th>Total</th>
                            <th>Status</th>
                            <th>Client comment</th>
                            <th>Details</th>
                        </tr>
                        </thead>

                        <tbody>
                        {invoices.map((invoice) => (
                            <tr key={invoice.invoiceId}>
                                <td>{invoice.invoiceId}</td>
                                <td>{projectLabel(invoice.projectId)}</td>
                                <td>{formatDate(invoice.issueDate)}</td>
                                <td>{invoice.totalHours ?? 0}</td>
                                <td>{formatMoney(invoice.hourlyRate)}</td>
                                <td>{formatMoney(invoice.extraCosts)}</td>
                                <td>{formatMoney(invoice.totalAmount)}</td>
                                <td>
                                    <Status value={invoice.status} />
                                </td>
                                <td>
                                    {invoice.clientComment || (
                                        <span className="small-text">No comment</span>
                                    )}
                                </td>
                                <td>
                                    <button
                                        className="secondary-button"
                                        type="button"
                                        onClick={() => loadInvoiceDetails(invoice.invoiceId)}
                                    >
                                        Open
                                    </button>
                                </td>
                            </tr>
                        ))}

                        {invoices.length === 0 && (
                            <tr>
                                <td colSpan="10" className="empty-state">
                                    No invoices visible for this user.
                                </td>
                            </tr>
                        )}
                        </tbody>
                    </table>
                </div>

                <div className="button-row" style={{ marginTop: 14 }}>
                    <button
                        className="secondary-button"
                        type="button"
                        disabled={page <= 0 || loading}
                        onClick={() => loadInvoices(page - 1, statusFilter)}
                    >
                        Previous
                    </button>

                    <button
                        className="secondary-button"
                        type="button"
                        disabled={page + 1 >= pageInfo.totalPages || loading}
                        onClick={() => loadInvoices(page + 1, statusFilter)}
                    >
                        Next
                    </button>

                    <span className="small-text" style={{ alignSelf: 'center' }}>
                        Page {page + 1} / {pageInfo.totalPages || 1}
                    </span>
                </div>
            </div>

            {selectedInvoice && (
                <div className="card" style={{ marginTop: 18 }}>
                    <div className="page-header" style={{ marginBottom: 14 }}>
                        <div>
                            <h3>Invoice #{selectedInvoice.invoiceId}</h3>
                            <p className="small-text">
                                {projectLabel(selectedInvoice.projectId)} · Issued {formatDate(selectedInvoice.issueDate)} · Status {selectedInvoice.status}
                            </p>
                        </div>

                        {detailLoading && <span className="small-text">Loading details...</span>}
                    </div>

                    <div className="grid grid-3">
                        <div className="stat-card">
                            <div className="stat-label">Total hours</div>
                            <div className="stat-value">{selectedInvoice.totalHours ?? 0}</div>
                        </div>

                        <div className="stat-card">
                            <div className="stat-label">Hourly rate</div>
                            <div className="stat-value">{formatMoney(selectedInvoice.hourlyRate)}</div>
                        </div>

                        <div className="stat-card">
                            <div className="stat-label">Total amount</div>
                            <div className="stat-value">{formatMoney(selectedInvoice.totalAmount)}</div>
                        </div>
                    </div>

                    <div className="grid grid-2" style={{ marginTop: 18 }}>
                        {canMutateInvoice && (
                            <div className="card">
                                <h3>Edit invoice</h3>

                                <form className="form-grid" onSubmit={handleUpdateInvoice}>
                                    <div className="form-row">
                                        <label>Hourly rate</label>
                                        <input
                                            name="hourlyRate"
                                            type="number"
                                            min="0.01"
                                            step="0.01"
                                            value={editForm.hourlyRate}
                                            onChange={updateEditForm}
                                            required
                                        />
                                    </div>

                                    <div className="form-row">
                                        <label>Extra costs</label>
                                        <input
                                            name="extraCosts"
                                            type="number"
                                            min="0"
                                            step="0.01"
                                            value={editForm.extraCosts}
                                            onChange={updateEditForm}
                                            required
                                        />
                                    </div>

                                    <div className="button-row">
                                        <button className="primary-button" disabled={saving}>
                                            Update invoice
                                        </button>

                                        <button
                                            className="danger-button"
                                            type="button"
                                            disabled={saving}
                                            onClick={() => handleDeleteInvoice(false)}
                                        >
                                            Delete
                                        </button>

                                        <button
                                            className="danger-button"
                                            type="button"
                                            disabled={saving}
                                            onClick={() => handleDeleteInvoice(true)}
                                        >
                                            Delete with entries
                                        </button>
                                    </div>
                                </form>
                            </div>
                        )}

                        {canChangeInvoiceStatus && (
                            <div className="card">
                                <h3>Change status</h3>

                                <form className="form-grid" onSubmit={handleChangeInvoiceStatus}>
                                    <div className="form-row">
                                        <label>Status</label>
                                        <select
                                            name="status"
                                            value={statusForm.status}
                                            onChange={updateStatusForm}
                                        >
                                            {invoiceStatuses.map((status) => (
                                                <option key={status} value={status}>
                                                    {status}
                                                </option>
                                            ))}
                                        </select>
                                    </div>

                                    <div className="form-row">
                                        <label>Client comment</label>
                                        <textarea
                                            name="clientComment"
                                            value={statusForm.clientComment}
                                            onChange={updateStatusForm}
                                            placeholder="Optional client comment..."
                                        />
                                    </div>

                                    <button className="primary-button" disabled={saving}>
                                        Update status
                                    </button>
                                </form>
                            </div>
                        )}
                    </div>

                    <div className="card" style={{ marginTop: 18 }}>
                        <h3>Time entries</h3>

                        <p className="small-text">
                            Backend recalculates invoice total after every created, updated or deleted time entry.
                        </p>

                        {canCreateTimeEntry && (
                            <form className="form-grid" style={{ marginBottom: 18 }} onSubmit={handleCreateTimeEntry}>
                                <div className="grid grid-3">
                                    <div className="form-row">
                                        <label>Project</label>
                                        <input
                                            value={projectLabel(timeEntryForm.projectId || selectedInvoice.projectId)}
                                            disabled
                                        />
                                    </div>

                                    <div className="form-row">
                                        <label>User</label>

                                        {role === 'DEVELOPER' ? (
                                            <input value={userLabel(auth?.userId)} disabled />
                                        ) : userOptions.length > 0 ? (
                                            <select
                                                name="userId"
                                                value={timeEntryForm.userId}
                                                onChange={updateTimeEntryForm}
                                                required
                                            >
                                                <option value="">Select user</option>
                                                {userOptions.map((user) => (
                                                    <option key={user.userId} value={user.userId}>
                                                        {user.fullName || user.email}
                                                    </option>
                                                ))}
                                            </select>
                                        ) : (
                                            <input
                                                name="userId"
                                                type="number"
                                                value={timeEntryForm.userId}
                                                onChange={updateTimeEntryForm}
                                                placeholder="User ID"
                                                required
                                            />
                                        )}
                                    </div>

                                    <div className="form-row">
                                        <label>Hours</label>
                                        <input
                                            name="hours"
                                            type="number"
                                            min="0.01"
                                            step="0.01"
                                            value={timeEntryForm.hours}
                                            onChange={updateTimeEntryForm}
                                            required
                                        />
                                    </div>
                                </div>

                                <div className="grid grid-2">
                                    <div className="form-row">
                                        <label>Work date</label>
                                        <input
                                            name="workDate"
                                            type="date"
                                            value={timeEntryForm.workDate}
                                            onChange={updateTimeEntryForm}
                                            required
                                        />
                                    </div>

                                    <div className="form-row">
                                        <label>Description</label>
                                        <input
                                            name="description"
                                            value={timeEntryForm.description}
                                            onChange={updateTimeEntryForm}
                                            placeholder="Work description..."
                                        />
                                    </div>
                                </div>

                                <button className="primary-button" disabled={saving}>
                                    Add time entry
                                </button>
                            </form>
                        )}

                        <div className="table-wrap">
                            <table className="data-table">
                                <thead>
                                <tr>
                                    <th>ID</th>
                                    <th>User</th>
                                    <th>Project</th>
                                    <th>Hours</th>
                                    <th>Work date</th>
                                    <th>Description</th>
                                </tr>
                                </thead>

                                <tbody>
                                {(selectedInvoice.timeEntries || []).map((entry) => (
                                    <tr key={entry.timeEntryId}>
                                        <td>{entry.timeEntryId}</td>
                                        <td>{userLabel(entry.userId)}</td>
                                        <td>{projectLabel(entry.projectId)}</td>
                                        <td>{entry.hours}</td>
                                        <td>{formatDate(entry.workDate)}</td>
                                        <td>
                                            {entry.description || (
                                                <span className="small-text">No description</span>
                                            )}
                                        </td>
                                    </tr>
                                ))}

                                {(selectedInvoice.timeEntries || []).length === 0 && (
                                    <tr>
                                        <td colSpan="6" className="empty-state">
                                            No time entries for this invoice.
                                        </td>
                                    </tr>
                                )}
                                </tbody>
                            </table>
                        </div>
                    </div>
                </div>
            )}
        </div>
    );
}