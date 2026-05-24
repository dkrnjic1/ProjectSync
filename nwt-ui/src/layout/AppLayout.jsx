// Ovo je glavni layout nakon logina.
// Sadrži:
// sidebar/menu
// podatke o trenutnom korisniku
// logout button
// Outlet za prikaz trenutne stranice

import { NavLink, Outlet, useNavigate } from 'react-router-dom';
import { useAuth } from '../auth/AuthContext.jsx';

export function AppLayout() {
    const { auth, logout } = useAuth();
    const navigate = useNavigate();

    async function handleLogout() {
        await logout();
        navigate('/login', { replace: true });
    }

    return (
        <div className="app-shell">
            <aside className="sidebar">
                <div className="brand-block">
                    <div className="brand-mark">NWT</div>
                    <div>
                        <h1>Task Manager</h1>
                        <p>Microservices UI</p>
                    </div>
                </div>

                <nav className="nav-list">
                    <NavLink to="/" end>
                        Dashboard
                    </NavLink>
                    <NavLink to="/projects">
                        Projects
                    </NavLink>
                    <NavLink to="/tasks">
                        Tasks
                    </NavLink>
                    <NavLink to="/notifications">
                        Notifications
                    </NavLink>
                    <NavLink to="/invoices">
                        Invoices
                    </NavLink>
                </nav>

                <div className="user-card">
                    <div className="user-label">Logged in as</div>
                    <div className="user-email">{auth?.email || 'Unknown user'}</div>
                    <div className="user-role">{auth?.role || 'No role'}</div>
                    <button className="secondary-button full-width" onClick={handleLogout}>
                        Logout
                    </button>
                </div>
            </aside>

            <main className="main-content">
                <Outlet />
            </main>
        </div>
    );
}