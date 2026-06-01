import { useAuth } from '../auth/AuthContext.jsx';
import {DeveloperInvoicesPage} from "./DeveloperInvoicesPage.jsx";
import {LeadInvoicesPage} from "./LeadInvoicesPage.jsx";

export function InvoicesPage() {
    const { auth } = useAuth();

    if (auth?.role === 'DEVELOPER')
        return <DeveloperInvoicesPage />;

    if (auth?.role === 'LEAD')
        return <LeadInvoicesPage />;
}