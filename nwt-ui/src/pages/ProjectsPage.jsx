import { useAuth } from '../auth/AuthContext.jsx';
import { DeveloperProjectsPage } from './DeveloperProjectsPage.jsx';
import { LeadProjectsPage } from './LeadProjectsPage.jsx';

export function ProjectsPage() {
    const { auth } = useAuth();

    if (auth?.role === 'DEVELOPER')
        return <DeveloperProjectsPage />;

    if (auth?.role === 'LEAD')
        return <LeadProjectsPage />;
}