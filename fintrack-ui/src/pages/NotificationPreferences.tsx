import { useEffect, useState } from 'react';
import { Bell, CheckCircle2, Save } from 'lucide-react';
import api from '../services/api';
import './NotificationPreferences.css';

interface Prefs {
    id?: string;
    budgetAlertEmail: boolean;
    budgetAlertPush: boolean;
    expenseApprovalEmail: boolean;
    expenseApprovalPush: boolean;
    invoiceDueEmail: boolean;
    subscriptionAlertPush: boolean;
    recurringDetectedPush: boolean;
    digestFrequency: string;
}

const defaultPrefs: Prefs = {
    budgetAlertEmail: true,
    budgetAlertPush: true,
    expenseApprovalEmail: true,
    expenseApprovalPush: true,
    invoiceDueEmail: true,
    subscriptionAlertPush: true,
    recurringDetectedPush: true,
    digestFrequency: 'WEEKLY',
};

interface Toggle {
    key: keyof Prefs;
    label: string;
    description: string;
    group: string;
}

const TOGGLES: Toggle[] = [
    { key: 'budgetAlertEmail', label: 'Budget Alerts — Email', description: 'Get notified by email when a budget approaches its limit.', group: 'Budgets' },
    { key: 'budgetAlertPush', label: 'Budget Alerts — Push', description: 'Receive in-app push notifications for budget threshold warnings.', group: 'Budgets' },
    { key: 'expenseApprovalEmail', label: 'Expense Approvals — Email', description: 'Email notification when an expense is approved or rejected.', group: 'Expenses' },
    { key: 'expenseApprovalPush', label: 'Expense Approvals — Push', description: 'Push notification for expense approval status changes.', group: 'Expenses' },
    { key: 'invoiceDueEmail', label: 'Invoice Due Reminders — Email', description: 'Get reminder emails before invoices are due.', group: 'Invoices' },
    { key: 'subscriptionAlertPush', label: 'Subscription Alerts — Push', description: 'Push notifications for upcoming subscription renewals.', group: 'Subscriptions' },
    { key: 'recurringDetectedPush', label: 'Recurring Spend Detected — Push', description: 'Notification when a new recurring spend pattern is detected.', group: 'Analytics' },
];

const groups = [...new Set(TOGGLES.map((t) => t.group))];

export const NotificationPreferences = () => {
    const [prefs, setPrefs] = useState<Prefs>(defaultPrefs);
    const [isLoading, setIsLoading] = useState(true);
    const [isSaving, setIsSaving] = useState(false);
    const [saved, setSaved] = useState(false);
    const [error, setError] = useState<string | null>(null);

    useEffect(() => {
        const load = async () => {
            try {
                const res = await api.get('/notifications/preferences');
                if (res.data?.data) setPrefs(res.data.data);
            } catch (err) {
                console.error('Failed to load preferences', err);
            } finally {
                setIsLoading(false);
            }
        };
        load();
    }, []);

    const toggle = (key: keyof Prefs) => {
        setSaved(false);
        setPrefs((prev) => ({ ...prev, [key]: !prev[key] }));
    };

    const handleSave = async () => {
        setIsSaving(true);
        setError(null);
        setSaved(false);
        try {
            const res = await api.put('/notifications/preferences', prefs);
            if (res.data?.data) setPrefs(res.data.data);
            setSaved(true);
            setTimeout(() => setSaved(false), 3000);
        } catch (err) {
            console.error('Failed to save preferences', err);
            setError('Could not save preferences. Please try again.');
        } finally {
            setIsSaving(false);
        }
    };

    if (isLoading) {
        return <div className="p-4 text-muted">Loading notification preferences...</div>;
    }

    return (
        <div className="prefs-page">
            <div className="prefs-page-header">
                <div>
                    <h1 className="page-title">Notification Preferences</h1>
                    <p className="text-muted">Control which events trigger email and push notifications.</p>
                </div>
                <div className="prefs-header-actions">
                    {saved && (
                        <span className="prefs-saved-badge">
                            <CheckCircle2 size={16} /> Saved
                        </span>
                    )}
                    <button className="btn btn-primary" onClick={handleSave} disabled={isSaving}>
                        <Save size={17} /> {isSaving ? 'Saving…' : 'Save Preferences'}
                    </button>
                </div>
            </div>

            {error && <div className="alert alert-danger mb-4">{error}</div>}

            <div className="prefs-grid">
                {/* ── Notification Toggles ── */}
                <div className="prefs-toggles">
                    {groups.map((group) => (
                        <div key={group} className="prefs-group glass-panel">
                            <h3 className="prefs-group-title">
                                <Bell size={16} className="prefs-group-icon" />
                                {group}
                            </h3>
                            <div className="prefs-toggle-list">
                                {TOGGLES.filter((t) => t.group === group).map((toggle_item) => {
                                    const value = prefs[toggle_item.key] as boolean;
                                    return (
                                        <label key={toggle_item.key} className="prefs-toggle-row">
                                            <div className="prefs-toggle-info">
                                                <span className="prefs-toggle-label">{toggle_item.label}</span>
                                                <span className="prefs-toggle-desc text-muted text-sm">
                                                    {toggle_item.description}
                                                </span>
                                            </div>
                                            <div
                                                className={`toggle-switch ${value ? 'on' : 'off'}`}
                                                onClick={() => toggle(toggle_item.key)}
                                                role="switch"
                                                aria-checked={value}
                                                tabIndex={0}
                                                onKeyDown={(e) => e.key === ' ' && toggle(toggle_item.key)}
                                            >
                                                <div className="toggle-thumb" />
                                            </div>
                                        </label>
                                    );
                                })}
                            </div>
                        </div>
                    ))}
                </div>

                {/* ── Digest Frequency ── */}
                <div className="prefs-sidebar">
                    <div className="glass-panel prefs-digest-card">
                        <h3 className="prefs-group-title">Weekly Digest</h3>
                        <p className="text-muted text-sm mb-4">
                            Receive a summary of your financial activity at your chosen frequency.
                        </p>
                        <div className="form-group">
                            <label className="form-label">Digest Frequency</label>
                            <select
                                className="form-input"
                                value={prefs.digestFrequency}
                                onChange={(e) => setPrefs({ ...prefs, digestFrequency: e.target.value })}
                            >
                                <option value="DAILY">Daily</option>
                                <option value="WEEKLY">Weekly</option>
                                <option value="MONTHLY">Monthly</option>
                                <option value="NEVER">Never</option>
                            </select>
                        </div>
                    </div>

                    <div className="glass-panel prefs-summary-card">
                        <h3 className="prefs-group-title">Summary</h3>
                        <div className="prefs-summary-list">
                            {TOGGLES.map((t) => {
                                const on = prefs[t.key] as boolean;
                                return (
                                    <div key={t.key} className={`prefs-summary-row ${on ? 'enabled' : 'disabled'}`}>
                                        <span>{t.label}</span>
                                        <span className={`badge ${on ? 'badge-success-sm' : 'badge-muted-sm'}`}>
                                            {on ? 'On' : 'Off'}
                                        </span>
                                    </div>
                                );
                            })}
                        </div>
                    </div>
                </div>
            </div>
        </div>
    );
};
