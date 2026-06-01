import { useAuth } from '../auth/AuthContext.jsx';
import { DeveloperTasksPage } from "./DeveloperTasksPage.jsx";
import { LeadTasksPage } from "./LeadTaskPage.jsx";

export function TasksPage() {
    const { auth } = useAuth();

    if (auth?.role === 'DEVELOPER')
        return <DeveloperTasksPage />;

    if (auth?.role === 'LEAD')
        return <LeadTasksPage />;
}