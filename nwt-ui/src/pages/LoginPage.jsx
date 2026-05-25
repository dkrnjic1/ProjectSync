import { useState } from 'react';
import { useLocation, useNavigate } from 'react-router-dom';
import { useAuth } from '../auth/AuthContext.jsx';
import { FeedbackToast } from '../components/FeedbackToast.jsx';

const demoUsers = [
    {
        label: 'ADMIN',
        email: 'amina@projectsync.ba',
        password: 'admin123'
    },
    {
        label: 'DEVELOPER',
        email: 'haris@projectsync.ba',
        password: 'haris123'
    },
    {
        label: 'LEAD',
        email: 'lejla@projectsync.ba',
        password: 'lejla123'
    },
    {
        label: 'CLIENT',
        email: 'alfa@client.ba',
        password: 'alfa123'
    }
];

export function LoginPage() {
    const { login } = useAuth();
    const navigate = useNavigate();
    const location = useLocation();

    const [form, setForm] = useState({
        email: '',
        password: ''
    });

    const [loading, setLoading] = useState(false);
    const [error, setError] = useState('');

    function updateField(event) {
        const { name, value } = event.target;
        setForm((current) => ({
            ...current,
            [name]: value
        }));
    }

    function fillDemoUser(user) {
        setForm({
            email: user.email,
            password: user.password
        });
        setError('');
    }

    async function handleSubmit(event) {
        event.preventDefault();
        setLoading(true);
        setError('');

        try {
            await login(form.email, form.password);

            const redirectTo = location.state?.from?.pathname || '/';
            navigate(redirectTo, { replace: true });
        } catch (err) {
            setError(err.message || 'Login failed.');
        } finally {
            setLoading(false);
        }
    }

    return (
        <div className="login-page">
            <FeedbackToast error={error} info={loading ? 'Logging in...' : ''} />
            <div className="login-card">
                <h1 className="login-title">NWT Task Manager</h1>
                <p className="login-subtitle">
                    Login preko API Gatewaya. Token se čuva na frontendu i šalje u svakom zaštićenom requestu.
                </p>

                {error && <div className="error-box">{error}</div>}

                <form className="form-grid" onSubmit={handleSubmit}>
                    <div className="form-row">
                        <label>Email</label>
                        <input
                            name="email"
                            type="email"
                            value={form.email}
                            onChange={updateField}
                            placeholder="amina@projectsync.ba"
                            required
                        />
                    </div>

                    <div className="form-row">
                        <label>Password</label>
                        <input
                            name="password"
                            type="password"
                            value={form.password}
                            onChange={updateField}
                            placeholder="admin123"
                            required
                        />
                    </div>

                    <button className="primary-button full-width" disabled={loading}>
                        {loading ? 'Logging in...' : 'Login'}
                    </button>
                </form>

                <div className="demo-users">
                    <div className="small-text">Demo korisnici iz DataInitializer fajla:</div>

                    {demoUsers.map((user) => (
                        <button key={user.email} type="button" onClick={() => fillDemoUser(user)}>
                            <strong>{user.label}</strong>
                            <br />
                            {user.email} / {user.password}
                        </button>
                    ))}
                </div>
            </div>
        </div>
    );
}