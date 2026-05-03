import { useEffect, useState } from 'react';
import type { FormEvent } from 'react';
import { CreditCard, Plus, AlertTriangle, Calendar, RefreshCw } from 'lucide-react';
import api from '../services/api';
import './Subscriptions.css';
import { format } from 'date-fns';
import { Modal } from '../components/Modal';
import { FormFeedback } from '../components/FormFeedback';

interface Subscription {
    id: string;
    name: string;
    provider: string;
    amount: number;
    currency: string;
    billingCycle: string;
    nextBillingDate: string;
    status: string;
    category: string;
    autoDetected: boolean;
}

export const Subscriptions = () => {
    const [subscriptions, setSubscriptions] = useState<Subscription[]>([]);
    const [isLoading, setIsLoading] = useState(true);
    const [isSubmitting, setIsSubmitting] = useState(false);
    const [isScanSubmitting, setIsScanSubmitting] = useState(false);
    const [isCreateModalOpen, setIsCreateModalOpen] = useState(false);
    const [formError, setFormError] = useState<string | null>(null);
    const [formSuccess, setFormSuccess] = useState<string | null>(null);
    const [subscriptionForm, setSubscriptionForm] = useState({
        name: '',
        provider: '',
        amount: '',
        currency: 'USD',
        billingCycle: 'MONTHLY',
        nextBillingDate: new Date().toISOString().slice(0, 10),
        category: '',
        notes: ''
    });

    const fetchSubscriptions = async () => {
        try {
            const response = await api.get('/subscriptions');
            if (response.data?.data) {
                setSubscriptions(response.data.data || []);
            }
        } catch (error) {
            console.error('Failed to fetch subscriptions', error);
        } finally {
            setIsLoading(false);
        }
    };

    useEffect(() => {
        fetchSubscriptions();
    }, []);

    const totalMonthlyCost = subscriptions
        .filter((sub) => sub.status === 'ACTIVE')
        .reduce((sum, sub) => {
            let multiplier = 1;
            if (sub.billingCycle === 'YEARLY') multiplier = 1 / 12;
            return sum + (sub.amount * multiplier);
        }, 0);

    const getCycleBadge = (cycle: string) => {
        switch (cycle) {
            case 'MONTHLY': return <span className="sub-badge bg-primary-light">Monthly</span>;
            case 'YEARLY': return <span className="sub-badge bg-info-light">Yearly</span>;
            default: return <span className="sub-badge bg-secondary-light">{cycle}</span>;
        }
    };

    const getUrgencyClass = (dateString: string) => {
        if (!dateString) return '';
        const daysUntil = Math.ceil((new Date(dateString).getTime() - new Date().getTime()) / (1000 * 3600 * 24));
        if (daysUntil <= 3) return 'urgent-warning';
        return '';
    };

    const handleCreateSubscription = async (event: FormEvent<HTMLFormElement>) => {
        event.preventDefault();
        setFormError(null);
        setFormSuccess(null);
        setIsSubmitting(true);

        try {
            await api.post('/subscriptions', {
                ...subscriptionForm,
                amount: Number(subscriptionForm.amount)
            });
            await fetchSubscriptions();
            setIsCreateModalOpen(false);
            setFormSuccess('Subscription created successfully.');
        } catch (error) {
            console.error(error);
            setFormError('Unable to add subscription. Check the merchant, amount, and billing date.');
        } finally {
            setIsSubmitting(false);
        }
    };

    const handleScanSubscriptions = async () => {
        setFormError(null);
        setFormSuccess(null);
        setIsScanSubmitting(true);

        try {
            await api.post('/subscriptions/detect');
            await fetchSubscriptions();
            setFormSuccess('Subscription scan completed.');
        } catch (error) {
            console.error(error);
            setFormError('Subscription scan failed. The backend endpoint may not be available.');
        } finally {
            setIsScanSubmitting(false);
        }
    };

    const handleCancelSubscription = async (id: string) => {
        try {
            await api.patch(`/subscriptions/${id}/status`, null, { params: { status: 'CANCELLED' } });
            await fetchSubscriptions();
        } catch (error) {
            console.error(error);
        }
    };

    if (isLoading) {
        return <div className="p-4">Loading subscriptions...</div>;
    }

    return (
        <div className="subscriptions-container">
            <div className="sub-header-wrapper">
                <div>
                    <h1 className="page-title">Subscriptions & Recurring</h1>
                    <p className="text-muted">Manage software subscriptions and recurring hardware leases</p>
                </div>
                <div className="sub-actions">
                    <button className="btn btn-secondary mr-2" onClick={handleScanSubscriptions} disabled={isScanSubmitting}>
                        <RefreshCw size={18} /> Scan for Subscriptions
                    </button>
                    <button className="btn btn-primary" onClick={() => { setFormError(null); setFormSuccess(null); setIsCreateModalOpen(true); }}>
                        <Plus size={18} /> Add Custom
                    </button>
                </div>
            </div>

            <FormFeedback error={formError} success={formSuccess} />

            <div className="sub-overview-bar glass-panel">
                <div className="sub-stat">
                    <span className="text-muted text-sm text-uppercase">Active Subscriptions</span>
                    <h2>{subscriptions.filter((s) => s.status === 'ACTIVE').length}</h2>
                </div>
                <div className="sub-stat">
                    <span className="text-muted text-sm text-uppercase">Est. Monthly Cost</span>
                    <h2 className="text-danger">${totalMonthlyCost.toFixed(2)}</h2>
                </div>
                <div className="sub-stat">
                    <span className="text-muted text-sm text-uppercase">Upcoming Renewals (7d)</span>
                    <div className="d-flex align-items-center gap-2">
                        <AlertTriangle size={20} className="text-warning" />
                        <h2>{subscriptions.filter((s) => {
                            const days = Math.ceil((new Date(s.nextBillingDate).getTime() - new Date().getTime()) / (1000 * 3600 * 24));
                            return days >= 0 && days <= 7;
                        }).length}</h2>
                    </div>
                </div>
            </div>

            <div className="sub-grid">
                {subscriptions.length === 0 ? (
                    <div className="empty-state glass-panel grid-span-full">
                        <CreditCard size={48} className="text-muted mb-4 mx-auto" />
                        <h3>No Subscriptions Found</h3>
                        <p className="text-muted">We didn't detect any active subscriptions or recurring payments.</p>
                        <button className="btn btn-primary mt-4" onClick={handleScanSubscriptions} disabled={isScanSubmitting}>Scan Recent Transactions</button>
                    </div>
                ) : (
                    subscriptions.map((sub) => (
                        <div key={sub.id} className={`sub-card glass-panel ${getUrgencyClass(sub.nextBillingDate)}`}>
                            <div className="sub-card-header">
                                <div className="sub-logo flex-center">
                                    {sub.name.charAt(0)}
                                </div>
                                <div className="sub-card-actions">
                                    {getCycleBadge(sub.billingCycle)}
                                </div>
                            </div>

                            <div className="sub-details">
                                <h3>{sub.name}</h3>
                                <span className="sub-category text-muted text-xs">{sub.category || 'Software / SaaS'} {sub.autoDetected ? '(Auto-Detected)' : '(Manual)'}</span>
                            </div>

                            <div className="sub-price-row mt-4 mb-4">
                                <h2 className="sub-amount">{new Intl.NumberFormat('en-US', { style: 'currency', currency: sub.currency || 'USD' }).format(sub.amount)}</h2>
                                <span className="text-muted">/ {sub.billingCycle.toLowerCase().replace('ly', '')}</span>
                            </div>

                            <div className="sub-footer">
                                <div className="sub-next-date">
                                    <Calendar size={14} className="text-muted mr-1" />
                                    <span className="text-sm">Renews {sub.nextBillingDate ? format(new Date(sub.nextBillingDate), 'MMM dd, yyyy') : 'Unknown'}</span>
                                </div>
                                <button className="btn btn-text text-danger text-sm" onClick={() => handleCancelSubscription(sub.id)}>Cancel</button>
                            </div>
                        </div>
                    ))
                )}
            </div>

            <Modal isOpen={isCreateModalOpen} title="Add Subscription" onClose={() => setIsCreateModalOpen(false)}>
                <FormFeedback error={formError} success={formSuccess} />
                <form onSubmit={handleCreateSubscription}>
                    <div className="form-grid">
                        <div className="form-group">
                            <label className="form-label">Name</label>
                            <input className="form-input" value={subscriptionForm.name} onChange={(event) => setSubscriptionForm({ ...subscriptionForm, name: event.target.value })} required />
                        </div>
                        <div className="form-group">
                            <label className="form-label">Provider</label>
                            <input className="form-input" value={subscriptionForm.provider} onChange={(event) => setSubscriptionForm({ ...subscriptionForm, provider: event.target.value })} />
                        </div>
                        <div className="form-group">
                            <label className="form-label">Amount</label>
                            <input className="form-input" type="number" step="0.01" value={subscriptionForm.amount} onChange={(event) => setSubscriptionForm({ ...subscriptionForm, amount: event.target.value })} required />
                        </div>
                        <div className="form-group">
                            <label className="form-label">Currency</label>
                            <input className="form-input" value={subscriptionForm.currency} onChange={(event) => setSubscriptionForm({ ...subscriptionForm, currency: event.target.value.toUpperCase() })} maxLength={3} />
                        </div>
                        <div className="form-group">
                            <label className="form-label">Billing Cycle</label>
                            <select className="form-input" value={subscriptionForm.billingCycle} onChange={(event) => setSubscriptionForm({ ...subscriptionForm, billingCycle: event.target.value })}>
                                <option value="MONTHLY">Monthly</option>
                                <option value="YEARLY">Yearly</option>
                                <option value="QUARTERLY">Quarterly</option>
                            </select>
                        </div>
                        <div className="form-group">
                            <label className="form-label">Next Billing Date</label>
                            <input className="form-input" type="date" value={subscriptionForm.nextBillingDate} onChange={(event) => setSubscriptionForm({ ...subscriptionForm, nextBillingDate: event.target.value })} />
                        </div>
                        <div className="form-group">
                            <label className="form-label">Category</label>
                            <input className="form-input" value={subscriptionForm.category} onChange={(event) => setSubscriptionForm({ ...subscriptionForm, category: event.target.value })} />
                        </div>
                        <div className="form-group form-grid-full">
                            <label className="form-label">Notes</label>
                            <textarea className="form-input" rows={4} value={subscriptionForm.notes} onChange={(event) => setSubscriptionForm({ ...subscriptionForm, notes: event.target.value })} />
                        </div>
                    </div>
                    <div className="btn-row">
                        <button type="button" className="btn btn-secondary" onClick={() => setIsCreateModalOpen(false)}>Cancel</button>
                        <button type="submit" className="btn btn-primary" disabled={isSubmitting}>Add Subscription</button>
                    </div>
                </form>
            </Modal>
        </div>
    );
};
