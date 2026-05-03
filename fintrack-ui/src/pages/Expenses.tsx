import { useEffect, useState } from 'react';
import type { FormEvent } from 'react';
import { FileText, CheckCircle, ArrowRight, User } from 'lucide-react';
import api from '../services/api';
import './Expenses.css';
import { format } from 'date-fns';
import { Modal } from '../components/Modal';
import { FormFeedback } from '../components/FormFeedback';
import { Bar, BarChart, Cell, Pie, PieChart, ResponsiveContainer, Tooltip, XAxis, YAxis } from 'recharts';

interface Expense {
    id: string;
    amount: number;
    currency: string;
    description: string;
    expenseDate: string;
    merchant: string;
    category: string;
    status: string;
    tags: string[];
}

interface ApprovalRequest {
    id: string;
    submitterId: string;
    status: string;
    policyName?: string;
    amount?: number;
    description?: string;
}

interface SpendingByCategory {
    category: string;
    amount: number;
    percentage: number;
}

interface MonthlySpendPoint {
    label: string;
    amount: number;
}

interface RecurringSpendItem {
    merchant: string;
    amount: number;
    occurrences: number;
}

interface TopSpendItem {
    title: string;
    subtitle: string;
    date: string;
    amount: number;
}

interface SpendingAnalytics {
    totalSpent: number;
    recurringSpendTotal: number;
    highestCategory: string;
    highestCategoryAmount: number;
    highestMerchant: string;
    highestMerchantAmount: number;
    categoryBreakdown: SpendingByCategory[];
    monthlyTrend: MonthlySpendPoint[];
    topExpenses: TopSpendItem[];
    recurringSpend: RecurringSpendItem[];
}

const analyticsFallback: SpendingAnalytics = {
    totalSpent: 0,
    recurringSpendTotal: 0,
    highestCategory: 'None',
    highestCategoryAmount: 0,
    highestMerchant: 'None',
    highestMerchantAmount: 0,
    categoryBreakdown: [],
    monthlyTrend: [],
    topExpenses: [],
    recurringSpend: []
};

const chartPalette = ['#6366F1', '#14B8A6', '#F59E0B', '#EF4444', '#8B5CF6'];
const formatTooltipCurrency = (value: number | string | readonly (number | string)[] | undefined) =>
    new Intl.NumberFormat('en-US', { style: 'currency', currency: 'USD' }).format(Number(Array.isArray(value) ? value[0] : value || 0));

export const Expenses = () => {
    const [expenses, setExpenses] = useState<Expense[]>([]);
    const [approvals, setApprovals] = useState<ApprovalRequest[]>([]);
    const [analytics, setAnalytics] = useState<SpendingAnalytics>(analyticsFallback);
    const [activeTab, setActiveTab] = useState<'my-expenses' | 'approvals'>('my-expenses');
    const [isLoading, setIsLoading] = useState(true);
    const [isCreateModalOpen, setIsCreateModalOpen] = useState(false);
    const [isSubmitting, setIsSubmitting] = useState(false);
    const [formError, setFormError] = useState<string | null>(null);
    const [expenseForm, setExpenseForm] = useState({
        amount: '',
        currency: 'USD',
        category: '',
        merchant: '',
        description: '',
        expenseDate: new Date().toISOString().slice(0, 10)
    });

    const fetchExpenses = async () => {
        try {
            const [expRes, analyticsRes] = await Promise.all([
                api.get('/expenses'),
                api.get('/reports/expense-analytics')
            ]);

            if (expRes.data?.data) {
                setExpenses(expRes.data.data.content || []);
            }
            if (analyticsRes.data?.data) {
                setAnalytics(analyticsRes.data.data);
            }
            setApprovals([]);
        } catch (error) {
            console.error('Failed to fetch expenses', error);
        } finally {
            setIsLoading(false);
        }
    };

    useEffect(() => {
        fetchExpenses();
    }, [activeTab]);

    const StatusBadge = ({ status }: { status: string }) => {
        switch (status) {
            case 'APPROVED': return <span className="exp-badge bg-success-light text-success">Approved</span>;
            case 'PENDING_APPROVAL': return <span className="exp-badge bg-warning-light text-warning">Pending</span>;
            case 'REJECTED': return <span className="exp-badge bg-danger-light text-danger">Rejected</span>;
            default: return <span className="exp-badge">{status}</span>;
        }
    };

    const handleApprove = async (id: string) => {
        try {
            await api.patch(`/expenses/${id}/approve`, {
                action: 'APPROVE',
                comments: 'Approved from UI'
            });
            await fetchExpenses();
        } catch (err) {
            console.error(err);
        }
    };

    const handleCreateExpense = async (event: FormEvent<HTMLFormElement>) => {
        event.preventDefault();
        setFormError(null);
        setIsSubmitting(true);

        try {
            await api.post('/expenses', {
                ...expenseForm,
                amount: Number(expenseForm.amount)
            });
            await fetchExpenses();
            setIsCreateModalOpen(false);
            setExpenseForm({
                amount: '',
                currency: 'USD',
                category: '',
                merchant: '',
                description: '',
                expenseDate: new Date().toISOString().slice(0, 10)
            });
        } catch (error) {
            console.error(error);
            setFormError('Unable to submit expense. Verify the amount, category, and date.');
        } finally {
            setIsSubmitting(false);
        }
    };

    return (
        <div className="expenses-container">
            <div className="exp-header-wrapper">
                <div>
                    <h1 className="page-title">Expense Management</h1>
                    <p className="text-muted">Submit and manage corporate expense workflows</p>
                </div>
                <button className="btn btn-primary" onClick={() => { setFormError(null); setIsCreateModalOpen(true); }}>
                    <FileText size={18} /> New Expense
                </button>
            </div>

            <div className="exp-tabs">
                <button
                    className={`exp-tab ${activeTab === 'my-expenses' ? 'active' : ''}`}
                    onClick={() => setActiveTab('my-expenses')}
                >
                    My Expenses
                </button>
                <button
                    className={`exp-tab ${activeTab === 'approvals' ? 'active' : ''}`}
                    onClick={() => setActiveTab('approvals')}
                >
                    Requires My Approval
                    {approvals.length > 0 && <span className="exp-counter">{approvals.length}</span>}
                </button>
            </div>

            {isLoading ? (
                <div className="p-4">Loading expenses...</div>
            ) : activeTab === 'my-expenses' ? (
                <>
                    <div className="analytics-card-grid">
                        <div className="glass-panel analytics-card">
                            <span className="text-muted text-sm">Highest Spend Category</span>
                            <h3>{analytics.highestCategory}</h3>
                            <strong>{new Intl.NumberFormat('en-US', { style: 'currency', currency: 'USD' }).format(analytics.highestCategoryAmount)}</strong>
                        </div>
                        <div className="glass-panel analytics-card">
                            <span className="text-muted text-sm">Recurring Spend Total</span>
                            <h3>{new Intl.NumberFormat('en-US', { style: 'currency', currency: 'USD' }).format(analytics.recurringSpendTotal)}</h3>
                            <strong>{analytics.recurringSpend.length} recurring merchant pattern(s)</strong>
                        </div>
                        <div className="glass-panel analytics-card">
                            <span className="text-muted text-sm">Top Merchant</span>
                            <h3>{analytics.highestMerchant}</h3>
                            <strong>{new Intl.NumberFormat('en-US', { style: 'currency', currency: 'USD' }).format(analytics.highestMerchantAmount)}</strong>
                        </div>
                    </div>

                    <div className="exp-charts-grid">
                        <div className="glass-panel analytics-panel">
                            <div className="card-header">
                                <h3 className="card-title">Spend by Category</h3>
                            </div>
                            <div className="chart-shell">
                                {analytics.categoryBreakdown.length === 0 ? (
                                    <div className="chart-empty text-muted">No approved expense data yet.</div>
                                ) : (
                                    <ResponsiveContainer width="100%" height={260}>
                                        <PieChart>
                                            <Pie data={analytics.categoryBreakdown} dataKey="amount" nameKey="category" outerRadius={92}>
                                                {analytics.categoryBreakdown.map((entry, index) => (
                                                    <Cell key={entry.category} fill={chartPalette[index % chartPalette.length]} />
                                                ))}
                                            </Pie>
                                            <Tooltip formatter={formatTooltipCurrency} />
                                        </PieChart>
                                    </ResponsiveContainer>
                                )}
                            </div>
                        </div>
                        <div className="glass-panel analytics-panel">
                            <div className="card-header">
                                <h3 className="card-title">Monthly Spend Trend</h3>
                            </div>
                            <div className="chart-shell">
                                {analytics.monthlyTrend.length === 0 ? (
                                    <div className="chart-empty text-muted">No monthly trend data yet.</div>
                                ) : (
                                    <ResponsiveContainer width="100%" height={260}>
                                        <BarChart data={analytics.monthlyTrend}>
                                            <XAxis dataKey="label" tickLine={false} axisLine={false} />
                                            <YAxis tickLine={false} axisLine={false} />
                                            <Tooltip formatter={formatTooltipCurrency} />
                                            <Bar dataKey="amount" fill="#6366F1" radius={[8, 8, 0, 0]} />
                                        </BarChart>
                                    </ResponsiveContainer>
                                )}
                            </div>
                        </div>
                    </div>

                    <div className="exp-grid glass-panel">
                        <div className="exp-table-header text-muted">
                            <div className="col-desc">Description</div>
                            <div className="col-date">Date</div>
                            <div className="col-amount">Amount</div>
                            <div className="col-status">Status</div>
                        </div>
                        <div className="exp-list">
                            {expenses.length === 0 ? (
                                <div className="empty-state-list">No expenses submitted yet.</div>
                            ) : (
                                expenses.map((exp) => (
                                    <div key={exp.id} className="exp-row">
                                        <div className="col-desc">
                                            <strong>{exp.description || exp.category}</strong>
                                            <span className="exp-merchant">{exp.merchant || 'Unknown merchant'} • {exp.category}</span>
                                        </div>
                                        <div className="col-date">
                                            {format(new Date(exp.expenseDate), 'MMM dd, yyyy')}
                                        </div>
                                        <div className="col-amount font-medium">
                                            {new Intl.NumberFormat('en-US', { style: 'currency', currency: exp.currency || 'USD' }).format(exp.amount)}
                                        </div>
                                        <div className="col-status">
                                            <StatusBadge status={exp.status} />
                                        </div>
                                    </div>
                                ))
                            )}
                        </div>
                    </div>

                    <div className="exp-charts-grid">
                        <div className="glass-panel analytics-panel">
                            <div className="card-header">
                                <h3 className="card-title">Recurring Spend Flags</h3>
                            </div>
                            <div className="insight-list">
                                {analytics.recurringSpend.length === 0 ? (
                                    <div className="chart-empty text-muted">No recurring approved-expense pattern detected yet.</div>
                                ) : (
                                    analytics.recurringSpend.slice(0, 5).map((item) => (
                                        <div key={`${item.merchant}-${item.amount}`} className="insight-row">
                                            <div>
                                                <h4>{item.merchant}</h4>
                                                <span>{item.occurrences} similar approved expenses</span>
                                            </div>
                                            <strong>{new Intl.NumberFormat('en-US', { style: 'currency', currency: 'USD' }).format(item.amount)}</strong>
                                        </div>
                                    ))
                                )}
                            </div>
                        </div>
                        <div className="glass-panel analytics-panel">
                            <div className="card-header">
                                <h3 className="card-title">Highest Expenses</h3>
                            </div>
                            <div className="insight-list">
                                {analytics.topExpenses.length === 0 ? (
                                    <div className="chart-empty text-muted">No approved expenses to rank yet.</div>
                                ) : (
                                    analytics.topExpenses.map((item) => (
                                        <div key={`${item.title}-${item.date}`} className="insight-row">
                                            <div>
                                                <h4>{item.title}</h4>
                                                <span>{item.subtitle} • {item.date}</span>
                                            </div>
                                            <strong>{new Intl.NumberFormat('en-US', { style: 'currency', currency: 'USD' }).format(item.amount)}</strong>
                                        </div>
                                    ))
                                )}
                            </div>
                        </div>
                    </div>
                </>
            ) : (
                <div className="approvals-grid">
                    {approvals.length === 0 ? (
                        <div className="empty-state-list glass-panel text-center p-8">
                            <CheckCircle size={48} className="text-success mb-4 mx-auto" style={{ opacity: 0.5 }} />
                            <h3>All caught up!</h3>
                            <p className="text-muted">There are no expense requests waiting for your approval right now.</p>
                        </div>
                    ) : (
                        approvals.map((app) => (
                            <div key={app.id} className="approval-card glass-panel">
                                <div className="approval-header">
                                    <div className="user-avatar-sm flex-center">
                                        <User size={16} />
                                    </div>
                                    <div className="approval-meta">
                                        <strong>Submitter {app.submitterId.slice(0, 5)}...</strong>
                                        <span className="text-muted text-xs">Policy: {app.policyName || 'Standard Limits'}</span>
                                    </div>
                                </div>
                                <div className="approval-amount">
                                    <h2>${(app.amount || 0).toFixed(2)}</h2>
                                    <span className="text-muted">{app.description || 'Expense request'}</span>
                                </div>
                                <div className="approval-actions mt-4">
                                    <button className="btn btn-secondary full-width" style={{ color: 'var(--danger)', borderColor: 'rgba(239, 68, 68, 0.2)' }}>
                                        Reject
                                    </button>
                                    <button className="btn btn-primary full-width" onClick={() => handleApprove(app.id)}>
                                        Approve <ArrowRight size={16} />
                                    </button>
                                </div>
                            </div>
                        ))
                    )}
                </div>
            )}

            <Modal isOpen={isCreateModalOpen} title="Submit Expense" onClose={() => setIsCreateModalOpen(false)}>
                <FormFeedback error={formError} />
                <form onSubmit={handleCreateExpense}>
                    <div className="form-grid">
                        <div className="form-group">
                            <label className="form-label">Amount</label>
                            <input className="form-input" type="number" step="0.01" value={expenseForm.amount} onChange={(event) => setExpenseForm({ ...expenseForm, amount: event.target.value })} required />
                        </div>
                        <div className="form-group">
                            <label className="form-label">Currency</label>
                            <input className="form-input" value={expenseForm.currency} onChange={(event) => setExpenseForm({ ...expenseForm, currency: event.target.value.toUpperCase() })} maxLength={3} />
                        </div>
                        <div className="form-group">
                            <label className="form-label">Category</label>
                            <input className="form-input" value={expenseForm.category} onChange={(event) => setExpenseForm({ ...expenseForm, category: event.target.value })} required />
                        </div>
                        <div className="form-group">
                            <label className="form-label">Merchant</label>
                            <input className="form-input" value={expenseForm.merchant} onChange={(event) => setExpenseForm({ ...expenseForm, merchant: event.target.value })} />
                        </div>
                        <div className="form-group form-grid-full">
                            <label className="form-label">Description</label>
                            <input className="form-input" value={expenseForm.description} onChange={(event) => setExpenseForm({ ...expenseForm, description: event.target.value })} />
                        </div>
                        <div className="form-group">
                            <label className="form-label">Expense Date</label>
                            <input className="form-input" type="date" value={expenseForm.expenseDate} onChange={(event) => setExpenseForm({ ...expenseForm, expenseDate: event.target.value })} required />
                        </div>
                    </div>
                    <div className="btn-row">
                        <button type="button" className="btn btn-secondary" onClick={() => setIsCreateModalOpen(false)}>Cancel</button>
                        <button type="submit" className="btn btn-primary" disabled={isSubmitting}>Submit Expense</button>
                    </div>
                </form>
            </Modal>
        </div>
    );
};
