import { useEffect, useState } from 'react';
import type { FormEvent } from 'react';
import { Plus, Target, AlertCircle, Calendar, Pencil, Trash2, BarChart2, TrendingDown, TrendingUp } from 'lucide-react';
import api from '../services/api';
import './Budget.css';
import { Modal } from '../components/Modal';
import { FormFeedback } from '../components/FormFeedback';
import { LineChart, Line, XAxis, YAxis, CartesianGrid, Tooltip, ResponsiveContainer, Legend } from 'recharts';

interface BudgetLineItem {
    id: string;
    category: string;
    categoryName?: string;
    plannedAmount: number;
    actualAmount: number;
    variance?: number;
}

interface Budget {
    id: string;
    name: string;
    periodType: string;
    startDate: string;
    endDate: string;
    totalAmount: number;
    totalActualAmount: number;
    lineItems: BudgetLineItem[];
}

interface EditableLineItem {
    id: string;
    category: string;
    plannedAmount: string;
}

const createEditableLineItem = (): EditableLineItem => ({
    id: crypto.randomUUID(),
    category: '',
    plannedAmount: ''
});

interface DriftPoint { date: string; cumulativePlanned: number; cumulativeActual: number; }
interface BudgetDriftData { budgetName: string; startDate: string; endDate: string; dataPoints: DriftPoint[]; }

export const Budgets = () => {
    const [budgets, setBudgets] = useState<Budget[]>([]);
    const [isLoading, setIsLoading] = useState(true);
    const [isBudgetModalOpen, setIsBudgetModalOpen] = useState(false);
    const [isSubmitting, setIsSubmitting] = useState(false);
    const [formError, setFormError] = useState<string | null>(null);
    const [editingBudgetId, setEditingBudgetId] = useState<string | null>(null);
    const [driftBudget, setDriftBudget] = useState<BudgetDriftData | null>(null);
    const [isDriftModalOpen, setIsDriftModalOpen] = useState(false);
    const [driftLoading, setDriftLoading] = useState(false);
    const [budgetForm, setBudgetForm] = useState({
        name: '',
        periodType: 'MONTHLY',
        startDate: new Date().toISOString().slice(0, 10),
        endDate: new Date().toISOString().slice(0, 10),
        totalAmount: '',
        currency: 'USD',
        lineItems: [createEditableLineItem()]
    });

    const fetchBudgets = async () => {
        try {
            const response = await api.get('/budgets');
            if (response.data?.data) {
                setBudgets(response.data.data.content || []);
            }
        } catch (error) {
            console.error('Failed to fetch budgets', error);
        } finally {
            setIsLoading(false);
        }
    };

    useEffect(() => {
        fetchBudgets();
    }, []);

    const formatCurrency = (amount: number) => {
        return new Intl.NumberFormat('en-US', { style: 'currency', currency: 'USD' }).format(amount || 0);
    };

    const calculateProgress = (actual: number, planned: number) => {
        if (!planned) return 0;
        return Math.min((actual / planned) * 100, 100);
    };

    const getProgressColor = (percent: number) => {
        if (percent >= 100) return 'var(--danger)';
        if (percent >= 80) return 'var(--warning)';
        return 'var(--success)';
    };

    const getBudgetHealth = (actual: number, planned: number) => {
        if (!planned || actual <= planned * 0.8) {
            return { label: 'On Track', className: 'status-healthy' };
        }
        if (actual <= planned) {
            return { label: 'Near Limit', className: 'status-warning' };
        }
        return { label: 'Over Budget', className: 'status-danger' };
    };

    const resetBudgetForm = () => {
        setBudgetForm({
            name: '',
            periodType: 'MONTHLY',
            startDate: new Date().toISOString().slice(0, 10),
            endDate: new Date().toISOString().slice(0, 10),
            totalAmount: '',
            currency: 'USD',
            lineItems: [createEditableLineItem()]
        });
        setEditingBudgetId(null);
        setFormError(null);
    };

    const openCreateModal = () => {
        resetBudgetForm();
        setIsBudgetModalOpen(true);
    };

    const openEditModal = (budget: Budget) => {
        setBudgetForm({
            name: budget.name,
            periodType: budget.periodType,
            startDate: budget.startDate,
            endDate: budget.endDate,
            totalAmount: String(budget.totalAmount),
            currency: 'USD',
            lineItems: budget.lineItems.map((item) => ({
                id: item.id || crypto.randomUUID(),
                category: item.categoryName || item.category,
                plannedAmount: String(item.plannedAmount)
            }))
        });
        setEditingBudgetId(budget.id);
        setFormError(null);
        setIsBudgetModalOpen(true);
    };

    const buildPayload = () => ({
        ...budgetForm,
        totalAmount: Number(budgetForm.totalAmount),
        lineItems: budgetForm.lineItems
            .filter((item) => item.category && item.plannedAmount)
            .map((item) => ({
                category: item.category,
                plannedAmount: Number(item.plannedAmount)
            }))
    });

    const handleSubmitBudget = async (event: FormEvent<HTMLFormElement>) => {
        event.preventDefault();
        setFormError(null);
        setIsSubmitting(true);

        try {
            const payload = buildPayload();
            if (editingBudgetId) {
                await api.put(`/budgets/${editingBudgetId}`, payload);
            } else {
                await api.post('/budgets', payload);
            }
            await fetchBudgets();
            setIsBudgetModalOpen(false);
            resetBudgetForm();
        } catch (error) {
            console.error(error);
            setFormError('Unable to save budget. Check the total amount and category lines.');
        } finally {
            setIsSubmitting(false);
        }
    };

    const handleDeleteBudget = async (budgetId: string) => {
        try {
            await api.delete(`/budgets/${budgetId}`);
            await fetchBudgets();
        } catch (error) {
            console.error(error);
        }
    };

    const openDriftModal = async (budget: Budget) => {
        setDriftBudget(null);
        setIsDriftModalOpen(true);
        setDriftLoading(true);
        try {
            const res = await api.get(`/analytics/budgets/${budget.id}/drift`);
            setDriftBudget(res.data?.data || null);
        } catch (error) {
            console.error('Failed to load drift data', error);
        } finally {
            setDriftLoading(false);
        }
    };

    const formatTooltipValue = (v: number | string | readonly (number | string)[] | null | undefined) =>
        new Intl.NumberFormat('en-US', { style: 'currency', currency: 'USD' }).format(
            Number(Array.isArray(v) ? v[0] : v ?? 0)
        );

    const updateLineItem = (index: number, field: 'category' | 'plannedAmount', value: string) => {
        setBudgetForm((current) => ({
            ...current,
            lineItems: current.lineItems.map((item, itemIndex) => (
                itemIndex === index ? { ...item, [field]: value } : item
            ))
        }));
    };

    if (isLoading) {
        return <div className="p-4">Loading budgets...</div>;
    }

    return (
        <div className="budget-container">
            <div className="budget-header-wrapper">
                <div>
                    <h1 className="page-title">Budget Management</h1>
                    <p className="text-muted">Track your spending limits across different categories and watch your actual spend update from real activity.</p>
                </div>
                <button className="btn btn-primary" onClick={openCreateModal}>
                    <Plus size={18} />
                    Create Budget
                </button>
            </div>

            {budgets.length === 0 ? (
                <div className="empty-state glass-panel">
                    <Target size={48} className="text-muted mb-4 mx-auto" />
                    <h3>No Budgets Found</h3>
                    <p className="text-muted">You haven't set up any budgets yet. Create one to start tracking your spending.</p>
                    <button className="btn btn-primary mt-4" onClick={openCreateModal}>Create Your First Budget</button>
                </div>
            ) : (
                <div className="budget-list">
                    {budgets.map((budget) => {
                        const progressPercent = calculateProgress(budget.totalActualAmount, budget.totalAmount);
                        const remainingAmount = budget.totalAmount - budget.totalActualAmount;
                        const health = getBudgetHealth(budget.totalActualAmount, budget.totalAmount);

                        return (
                            <div key={budget.id} className="budget-card glass-panel">
                                <div className="b-card-header">
                                    <div>
                                        <h3>{budget.name}</h3>
                                        <div className="budget-badges">
                                            <span className="badge badge-primary">{budget.periodType}</span>
                                            <span className={`badge badge-status ${health.className}`}>{health.label}</span>
                                        </div>
                                    </div>
                                    <div className="budget-card-tools">
                                        <div className="b-period text-muted">
                                            <Calendar size={14} />
                                            {budget.startDate} - {budget.endDate}
                                        </div>
                                        <div className="budget-actions-inline">
                                            <button className="btn btn-secondary btn-sm" onClick={() => openDriftModal(budget)}>
                                                <BarChart2 size={14} /> View Drift
                                            </button>
                                            <button className="btn btn-secondary btn-sm" onClick={() => openEditModal(budget)}>
                                                <Pencil size={14} /> Edit
                                            </button>
                                            <button className="btn btn-secondary btn-sm danger-outline" onClick={() => handleDeleteBudget(budget.id)}>
                                                <Trash2 size={14} /> Delete
                                            </button>
                                        </div>
                                    </div>
                                </div>

                                <div className="b-card-summary">
                                    <div className="b-summary-item">
                                        <span className="label">Planned</span>
                                        <span className="value">{formatCurrency(budget.totalAmount)}</span>
                                    </div>
                                    <div className="b-summary-item text-right">
                                        <span className="label">Actual Spend</span>
                                        <span className="value">{formatCurrency(budget.totalActualAmount)}</span>
                                    </div>
                                </div>

                                <div className="b-progress-wrapper mb-4">
                                    <div className="progress-bar-bg">
                                        <div
                                            className="progress-bar-fill"
                                            style={{
                                                width: `${progressPercent}%`,
                                                backgroundColor: getProgressColor(progressPercent)
                                            }}
                                        />
                                    </div>
                                    <div className="progress-stats">
                                        <span className="text-muted">{progressPercent.toFixed(1)}% Used</span>
                                        <span className={`font-medium ${remainingAmount >= 0 ? 'text-primary' : 'text-danger'}`}>
                                            {remainingAmount >= 0 ? `${formatCurrency(remainingAmount)} remaining` : `${formatCurrency(Math.abs(remainingAmount))} over`}
                                        </span>
                                    </div>
                                </div>

                                {progressPercent >= 80 && (
                                    <div className={`alert ${progressPercent >= 100 ? 'alert-danger' : 'alert-warning'} mb-4`}>
                                        <AlertCircle size={16} />
                                        <span>
                                            {progressPercent >= 100
                                                ? 'This budget is over the planned limit.'
                                                : 'This budget is approaching the planned limit.'}
                                        </span>
                                    </div>
                                )}

                                <div className="b-line-items">
                                    <h4 className="section-subtitle">Category Breakdown</h4>
                                    <div className="b-item-list">
                                        {budget.lineItems?.map((item) => {
                                            const linePercent = calculateProgress(item.actualAmount, item.plannedAmount);
                                            const lineHealth = getBudgetHealth(item.actualAmount, item.plannedAmount);
                                            const lineRemaining = item.plannedAmount - item.actualAmount;

                                            return (
                                                <div key={item.id} className="b-item-row">
                                                    <div className="b-item-info">
                                                        <div>
                                                            <span className="b-item-name">{item.categoryName || item.category}</span>
                                                            <span className={`badge badge-status ${lineHealth.className}`}>{lineHealth.label}</span>
                                                        </div>
                                                        <span className="b-item-stats text-muted">
                                                            {formatCurrency(item.actualAmount)} / {formatCurrency(item.plannedAmount)}
                                                        </span>
                                                    </div>
                                                    <div className="progress-bar-bg small">
                                                        <div
                                                            className="progress-bar-fill"
                                                            style={{
                                                                width: `${linePercent}%`,
                                                                backgroundColor: getProgressColor(linePercent)
                                                            }}
                                                        />
                                                    </div>
                                                    <div className="line-variance">
                                                        <span className="text-muted">{linePercent.toFixed(1)}% used</span>
                                                        <span className={lineRemaining >= 0 ? 'text-primary' : 'text-danger'}>
                                                            {lineRemaining >= 0 ? `${formatCurrency(lineRemaining)} left` : `${formatCurrency(Math.abs(lineRemaining))} over`}
                                                        </span>
                                                    </div>
                                                </div>
                                            );
                                        })}
                                    </div>
                                </div>
                            </div>
                        );
                    })}
                </div>
            )}

            <Modal isOpen={isBudgetModalOpen} title={editingBudgetId ? 'Edit Budget' : 'Create Budget'} onClose={() => setIsBudgetModalOpen(false)}>
                <FormFeedback error={formError} />
                <form onSubmit={handleSubmitBudget}>
                    <div className="form-grid">
                        <div className="form-group">
                            <label className="form-label">Budget Name</label>
                            <input className="form-input" value={budgetForm.name} onChange={(event) => setBudgetForm({ ...budgetForm, name: event.target.value })} required />
                        </div>
                        <div className="form-group">
                            <label className="form-label">Period</label>
                            <select className="form-input" value={budgetForm.periodType} onChange={(event) => setBudgetForm({ ...budgetForm, periodType: event.target.value })}>
                                <option value="MONTHLY">Monthly</option>
                                <option value="QUARTERLY">Quarterly</option>
                                <option value="ANNUAL">Annual</option>
                            </select>
                        </div>
                        <div className="form-group">
                            <label className="form-label">Start Date</label>
                            <input className="form-input" type="date" value={budgetForm.startDate} onChange={(event) => setBudgetForm({ ...budgetForm, startDate: event.target.value })} required />
                        </div>
                        <div className="form-group">
                            <label className="form-label">End Date</label>
                            <input className="form-input" type="date" value={budgetForm.endDate} onChange={(event) => setBudgetForm({ ...budgetForm, endDate: event.target.value })} required />
                        </div>
                        <div className="form-group">
                            <label className="form-label">Total Amount</label>
                            <input className="form-input" type="number" step="0.01" value={budgetForm.totalAmount} onChange={(event) => setBudgetForm({ ...budgetForm, totalAmount: event.target.value })} required />
                        </div>
                        <div className="form-group">
                            <label className="form-label">Currency</label>
                            <input className="form-input" value={budgetForm.currency} onChange={(event) => setBudgetForm({ ...budgetForm, currency: event.target.value.toUpperCase() })} maxLength={3} />
                        </div>
                    </div>

                    <div className="form-group">
                        <label className="form-label">Budget Lines</label>
                        <div className="budget-line-editor">
                            {budgetForm.lineItems.map((lineItem, index) => (
                                <div key={lineItem.id} className="budget-line-row">
                                    <input className="form-input" placeholder="Category" value={lineItem.category} onChange={(event) => updateLineItem(index, 'category', event.target.value)} required />
                                    <input className="form-input" type="number" step="0.01" placeholder="Planned amount" value={lineItem.plannedAmount} onChange={(event) => updateLineItem(index, 'plannedAmount', event.target.value)} required />
                                </div>
                            ))}
                        </div>
                        <div className="btn-row budget-line-actions">
                            <button type="button" className="btn btn-secondary" onClick={() => setBudgetForm((current) => ({ ...current, lineItems: [...current.lineItems, createEditableLineItem()] }))}>Add Category</button>
                            <button type="button" className="btn btn-secondary" onClick={() => setBudgetForm((current) => ({ ...current, lineItems: current.lineItems.length > 1 ? current.lineItems.slice(0, -1) : current.lineItems }))} disabled={budgetForm.lineItems.length === 1}>Remove Last</button>
                        </div>
                    </div>

                    <div className="btn-row">
                        <button type="button" className="btn btn-secondary" onClick={() => setIsBudgetModalOpen(false)}>Cancel</button>
                        <button type="submit" className="btn btn-primary" disabled={isSubmitting}>{editingBudgetId ? 'Save Changes' : 'Create Budget'}</button>
                    </div>
                </form>
            </Modal>

            {/* ── Budget Drift Modal ── */}
            <Modal
                isOpen={isDriftModalOpen}
                title={driftBudget ? `Budget Drift — ${driftBudget.budgetName}` : 'Budget Drift'}
                onClose={() => setIsDriftModalOpen(false)}
            >
                {driftLoading ? (
                    <div className="text-muted p-4">Loading drift data...</div>
                ) : !driftBudget || driftBudget.dataPoints.length === 0 ? (
                    <div className="text-muted p-4">
                        No drift data yet. Add transactions to start seeing actual vs planned spend.
                    </div>
                ) : (() => {
                    const chartData = driftBudget.dataPoints.map((pt) => ({
                        date: pt.date,
                        Planned: pt.cumulativePlanned,
                        Actual: pt.cumulativeActual,
                    }));
                    const last = chartData[chartData.length - 1];
                    const variance = (last?.Planned ?? 0) - (last?.Actual ?? 0);
                    return (
                        <>
                            <div style={{ display: 'flex', gap: '1rem', marginBottom: '1.5rem', flexWrap: 'wrap' }}>
                                <div style={{ flex: 1, padding: '0.75rem 1rem', borderRadius: '0.75rem', background: 'rgba(255,255,255,0.04)', border: '1px solid var(--glass-border)' }}>
                                    <div className="text-muted text-sm">Period</div>
                                    <strong>{driftBudget.startDate} → {driftBudget.endDate}</strong>
                                </div>
                                <div style={{ flex: 1, padding: '0.75rem 1rem', borderRadius: '0.75rem', background: 'rgba(255,255,255,0.04)', border: '1px solid var(--glass-border)' }}>
                                    <div className="text-muted text-sm">Variance</div>
                                    <strong className={variance >= 0 ? 'text-success' : 'text-danger'} style={{ display: 'flex', alignItems: 'center', gap: '4px' }}>
                                        {variance >= 0
                                            ? <><TrendingDown size={14} /> Under by {formatCurrency(Math.abs(variance))}</>
                                            : <><TrendingUp size={14} /> Over by {formatCurrency(Math.abs(variance))}</>}
                                    </strong>
                                </div>
                            </div>
                            <ResponsiveContainer width="100%" height={260}>
                                <LineChart data={chartData} margin={{ top: 8, right: 16, bottom: 0, left: 0 }}>
                                    <CartesianGrid strokeDasharray="3 3" stroke="rgba(255,255,255,0.06)" />
                                    <XAxis dataKey="date" tickLine={false} axisLine={false} tick={{ fontSize: 11, fill: 'var(--text-muted)' }} interval="preserveStartEnd" />
                                    <YAxis tickLine={false} axisLine={false} tick={{ fontSize: 11, fill: 'var(--text-muted)' }} tickFormatter={(v) => `$${Number(v).toLocaleString()}`} />
                                    <Tooltip formatter={formatTooltipValue} />
                                    <Legend />
                                    <Line type="monotone" dataKey="Planned" stroke="#6366f1" strokeWidth={2} strokeDasharray="6 3" dot={false} />
                                    <Line type="monotone" dataKey="Actual" stroke="#14b8a6" strokeWidth={2.5} dot={false} />
                                </LineChart>
                            </ResponsiveContainer>
                        </>
                    );
                })()}
            </Modal>
        </div>
    );
};
