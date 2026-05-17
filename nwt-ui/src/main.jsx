// Ovdje su frontend rute. Ovo je SPA dio: klik između stranica
// ne učitava novu HTML stranicu sa servera.

import React from 'react';
import ReactDOM from 'react-dom/client';
import { Navigate, RouterProvider, createBrowserRouter } from 'react-router-dom';
import { AuthProvider } from './auth/AuthContext.jsx';
import { ProtectedRoute } from './auth/ProtectedRoute.jsx';
import { AppLayout } from './layout/AppLayout.jsx';
import { DashboardPage } from './pages/DashboardPage.jsx';
import { LoginPage } from './pages/LoginPage.jsx';
import { ProjectsPage } from './pages/ProjectsPage.jsx';
import { TasksPage } from './pages/TasksPage.jsx';
import { NotificationsPage } from './pages/NotificationsPage.jsx';
import { InvoicesPage } from './pages/InvoicesPage.jsx';
import './styles.css';

const router = createBrowserRouter([
    { path: '/login', element: <LoginPage /> },
    {
        path: '/',
        element: (
            <ProtectedRoute>
                <AppLayout />
            </ProtectedRoute>
        ),
        children: [
            { index: true, element: <DashboardPage /> },
            { path: 'projects', element: <ProjectsPage /> },
            { path: 'tasks', element: <TasksPage /> },
            { path: 'notifications', element: <NotificationsPage /> },
            { path: 'invoices', element: <InvoicesPage /> }
        ]
    },
    { path: '*', element: <Navigate to="/" replace /> }
]);

ReactDOM.createRoot(document.getElementById('root')).render(
    <React.StrictMode>
        <AuthProvider>
            <RouterProvider router={router} />
        </AuthProvider>
    </React.StrictMode>
);
