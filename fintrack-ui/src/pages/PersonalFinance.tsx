import { useEffect, useState } from 'react';
import type { FormEvent } from 'react';
import { CreditCard, Plus, ArrowUpRight, ArrowDownRight, Activity } from 'lucide-react';
import api from '../services/api';
import './Personal.css';
import { format } from 'date-fns';
import { Modal } from '../components/Modal';
import { FormFeedback } from '../components/FormFeedback';
import { Bar, BarChart, Cell, Pie, PieChart, ResponsiveContainer, Tooltip, XAxis, YAxis } from 'recharts';

interface BankAccount {
    id: string;
    institution: string;
    accountName: string;
    accountType: string;
    accountNumberMasked: string;
    currentBalance: number;
    currency: string;
}

interface Transaction {
    id: string;
    accountId: string;
    amount: number;
    type: 'INCOME' | 'EXPENSE';
    categoryName: string;
    transactionDate: string;
    description: string;
}

interface Category {
    id: string;
    name: string;
    type: 'INCOME' | 'EXPENSE';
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

export const PersonalFinance = () => {
    const [accounts, setAccounts] = useState<BankAccount[]>([]);
    const [transactions, setTransactions] = useState<Transaction[]>([]);
    const [categories, setCategories] = useState<Category[]>([]);
    const [analytics, setAnalytics] = useState<SpendingAnalytics>(analyticsFallback);
    const [isLoading, setIsLoading] = useState(true);
    const [isAccountModalOpen, setIsAccountModalOpen] = useState(false);
    const [isTransactionModalOpen, setIsTransactionModalOpen] = useState(false);
    const [formError, setFormError] = useState<string | null>(null);
    const [formSuccess, setFormSuccess] = useState<string | null>(null);
    const [isSubmitting, setIsSubmitting] = useState(false);
    const [accountForm, setAccountForm] = useState({
        accountName: '',
        institution: '',
        accountType: 'CHECKING',
        accountNumberMasked: '',
        currency: 'USD',
        currentBalance: '',
        color: '#6366F1'
    });
    const [transactionForm, setTransactionForm] = useState({
        accountId: '',
        categoryId: '',
        amount: '',
        currency: 'USD',
        type: 'EXPENSE',
        merchant: '',
        description: '',
        transactionDate: new Date().toISOString().slice(0, 10)
    });

    const fetchData = async () => {
        try {
            const [accRes, txRes, categoriesRes, analyticsRes] = await Promise.all([
                api.get('/bank-accounts'),
                api.get('/transactions'),
                api.get('/categories'),
                api.get('/reports/personal-analytics')
            ]);

            if (accRes.data?.data) {
                setAccounts(accRes.data.data.content || []);
            }
            if (txRes.data?.data) {
                setTransactions(txRes.data.data.content || []);
            }
            if (categoriesRes.data?.data) {
                setCategories(categoriesRes.data.data || []);
            }
            if (analyticsRes.data?.data) {
                setAnalytics(analyticsRes.data.data);
            }
        } catch (error) {
            console.error('Failed to fetch personal finance data', error);
        } finally {
            setIsLoading(false);
        }
    };

    useEffect(() => {
        fetchData();
    }, []);

    const formatCurrency = (amount: number, currency = 'USD') => {
        return new Intl.NumberFormat('en-US', { style: 'currency', currency }).format(amount);
    };

    const totalBalance = accounts.reduce((sum, acc) => sum + acc.currentBalance, 0);

    const resetFeedback = () => {
        setFormError(null);
        setFormSuccess(null);
    };

    const closeModals = () => {
        setIsAccountModalOpen(false);
        setIsTransactionModalOpen(false);
        resetFeedback();
    };

    const handleCreateAccount = async (event: FormEvent<HTMLFormElement>) => {
        event.preventDefault();
        resetFeedback();
        setIsSubmitting(true);

        try {
            await api.post('/bank-accounts', {
                ...accountForm,
                currentBalance: Number(accountForm.currentBalance || 0),
                balanceAsOf: new Date().toISOString()
            });
            setFormSuccess('Bank account created successfully.');
            setAccountForm({
                accountName: '',
                institution: '',
                accountType: 'CHECKING',
                accountNumberMasked: '',
                currency: 'USD',
                currentBalance: '',
                color: '#6366F1'
            });
            await fetchData();
            setIsAccountModalOpen(false);
        } catch (error) {
            console.error(error);
            setFormError('Unable to create bank account. Check the details and try again.');
        } finally {
            setIsSubmitting(false);
        }
    };

    const handleCreateTransaction = async (event: FormEvent<HTMLFormElement>) => {
        event.preventDefault();
        resetFeedback();
        setIsSubmitting(true);

        try {
            await api.post('/transactions', {
                ...transactionForm,
                amount: Number(transactionForm.amount),
                categoryId: transactionForm.categoryId || undefined
            });
            setFormSuccess('Transaction recorded successfully.');
            setTransactionForm({
                accountId: accounts[0]?.id || '',
                categoryId: '',
                amount: '',
                currency: 'USD',
                type: 'EXPENSE',
                merchant: '',
                description: '',
                transactionDate: new Date().toISOString().slice(0, 10)
            });
            await fetchData();
            setIsTransactionModalOpen(false);
        } catch (error) {
            console.error(error);
            setFormError('Unable to record transaction. Check the details and try again.');
        } finally {
            setIsSubmitting(false);
        }
    };

    const openAccountModal = () => {
        resetFeedback();
        setIsAccountModalOpen(true);
    };

    const openTransactionModal = () => {
        resetFeedback();
        const defaultCategory = categories.find((category) => category.type === transactionForm.type)?.id || '';
        setTransactionForm((current) => ({
            ...current,
            accountId: current.accountId || accounts[0]?.id || '',
            categoryId: current.categoryId || defaultCategory
        }));
        setIsTransactionModalOpen(true);
    };

    const availableCategories = categories.filter((category) => category.type === transactionForm.type);

    if (isLoading) {
        return <div className="p-4">Loading accounts...</div>;
    }

    return (
        <div className="personal-container">
            <div className="pf-header-wrapper">
                <div>
                    <h1 className="page-title">Personal Finance</h1>
                    <p className="text-muted">Manage your bank accounts and personal transactions</p>
                </div>
                <div className="pf-actions">
                    <button className="btn btn-secondary mr-2" onClick={openAccountModal}>
                        <Plus size={18} /> Add Account
                    </button>
                    <button className="btn btn-primary" onClick={openTransactionModal}>
                        <Plus size={18} /> Record Transaction
                    </button>
                </div>
            </div>

            <div className="pf-overview-card glass-panel">
                <div className="pf-overview-content">
                    <div className="pf-total-balance">
                        <span className="text-muted">Net Worth (Liquid)</span>
                        <h2>{formatCurrency(totalBalance)}</h2>
                    </div>
                    <div className="pf-quick-stats">
                        <div className="pf-stat text-success">
                            <ArrowUpRight size={20} />
                            <div>
                                <span className="d-block text-muted text-sm">Income (30d)</span>
                                <span className="font-medium">+ $4,250.00</span>
                            </div>
                        </div>
                        <div className="pf-stat text-danger">
                            <ArrowDownRight size={20} />
                            <div>
                                <span className="d-block text-muted text-sm">Expenses (30d)</span>
                                <span className="font-medium">- $1,840.50</span>
                            </div>
                        </div>
                    </div>
                </div>
            </div>

            <div className="analytics-card-grid">
                <div className="glass-panel analytics-card">
                    <span className="text-muted text-sm">Highest Spend Category</span>
                    <h3>{analytics.highestCategory}</h3>
                    <strong>{formatCurrency(analytics.highestCategoryAmount)}</strong>
                </div>
                <div className="glass-panel analytics-card">
                    <span className="text-muted text-sm">Recurring Spend Total</span>
                    <h3>{formatCurrency(analytics.recurringSpendTotal)}</h3>
                    <strong>{analytics.recurringSpend.length} recurring pattern(s)</strong>
                </div>
                <div className="glass-panel analytics-card">
                    <span className="text-muted text-sm">Top Merchant</span>
                    <h3>{analytics.highestMerchant}</h3>
                    <strong>{formatCurrency(analytics.highestMerchantAmount)}</strong>
                </div>
            </div>

            <div className="charts-grid">
                <div className="glass-panel analytics-panel">
                    <div className="card-header">
                        <h3 className="card-title">Spend by Category</h3>
                    </div>
                    <div className="chart-shell">
                        {analytics.categoryBreakdown.length === 0 ? (
                            <div className="chart-empty text-muted">No categorized spending yet.</div>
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
                            <div className="chart-empty text-muted">No trend data available yet.</div>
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

            <div className="pf-grid">
                {/* Accounts Column */}
                <div className="pf-accounts-col">
                    <h3 className="section-subtitle mb-4">Bank Accounts</h3>
                    {accounts.length === 0 ? (
                        <div className="empty-state-small glass-panel">
                            <CreditCard size={32} className="text-muted mb-2 mx-auto" />
                            <p>No accounts linked</p>
                        </div>
                    ) : (
                        <div className="account-list">
                            {accounts.map(account => (
                                <div key={account.id} className="account-card glass-panel">
                                    <div className="account-header">
                                        <div className="account-icon">
                                            <CreditCard size={20} />
                                        </div>
                                        <div className="account-info">
                                            <h4>{account.institution || 'Connected account'}</h4>
                                            <span className="text-muted text-sm">
                                                {account.accountName}
                                                {account.accountNumberMasked ? ` (${account.accountNumberMasked})` : ''}
                                            </span>
                                        </div>
                                    </div>
                                    <div className="account-balance">
                                        {formatCurrency(account.currentBalance, account.currency)}
                                    </div>
                                    <div className="account-footer text-muted text-xs">
                                        {account.accountType} Account
                                    </div>
                                </div>
                            ))}
                        </div>
                    )}
                </div>

                {/* Transactions Column */}
                <div className="pf-transactions-col">
                    <h3 className="section-subtitle mb-4">Recent Transactions</h3>
                    <div className="transaction-history glass-panel">
                        {transactions.length === 0 ? (
                            <div className="empty-state-small">
                                <Activity size={32} className="text-muted mb-2 mx-auto" />
                                <p>No recent activity</p>
                            </div>
                        ) : (
                            <div className="tx-list">
                                {transactions.map(tx => (
                                    <div key={tx.id} className="tx-row">
                                        <div className={`tx-icon-sm ${tx.type === 'INCOME' ? 'bg-success-light text-success' : 'bg-danger-light text-danger'}`}>
                                            {tx.type === 'INCOME' ? <ArrowUpRight size={16} /> : <ArrowDownRight size={16} />}
                                        </div>
                                        <div className="tx-row-details">
                                            <h4>{tx.description}</h4>
                                            <div className="tx-row-meta text-muted text-xs">
                                                <span>{tx.categoryName}</span>
                                                <span>•</span>
                                                <span>{format(new Date(tx.transactionDate), 'MMM dd, yyyy')}</span>
                                            </div>
                                        </div>
                                        <div className={`tx-row-amount ${tx.type === 'INCOME' ? 'text-success' : ''}`}>
                                            {tx.type === 'INCOME' ? '+' : '-'}{formatCurrency(tx.amount)}
                                        </div>
                                    </div>
                                ))}
                            </div>
                        )}
                        {transactions.length > 0 && (
                            <button className="btn btn-secondary full-width mt-4" style={{ border: 'none', borderTop: '1px solid var(--glass-border)', borderRadius: '0 0 var(--radius-lg) var(--radius-lg)' }}>
                                View All Activity
                            </button>
                        )}
                    </div>
                </div>
            </div>

            <div className="pf-grid">
                <div className="glass-panel analytics-panel">
                    <div className="card-header">
                        <h3 className="card-title">Recurring Spend Flags</h3>
                    </div>
                    <div className="insight-list">
                        {analytics.recurringSpend.length === 0 ? (
                            <div className="chart-empty text-muted">No recurring spend pattern detected yet.</div>
                        ) : (
                            analytics.recurringSpend.slice(0, 5).map((item) => (
                                <div key={`${item.merchant}-${item.amount}`} className="insight-row">
                                    <div>
                                        <h4>{item.merchant}</h4>
                                        <span>{item.occurrences} similar transactions detected</span>
                                    </div>
                                    <strong>{formatCurrency(item.amount)}</strong>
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
                            <div className="chart-empty text-muted">No expenses to rank yet.</div>
                        ) : (
                            analytics.topExpenses.map((item) => (
                                <div key={`${item.title}-${item.date}`} className="insight-row">
                                    <div>
                                        <h4>{item.title}</h4>
                                        <span>{item.subtitle} • {item.date}</span>
                                    </div>
                                    <strong>{formatCurrency(item.amount)}</strong>
                                </div>
                            ))
                        )}
                    </div>
                </div>
            </div>

            <Modal isOpen={isAccountModalOpen} title="Add Bank Account" onClose={closeModals}>
                <FormFeedback error={formError} success={formSuccess} />
                <form onSubmit={handleCreateAccount}>
                    <div className="form-grid">
                        <div className="form-group">
                            <label className="form-label">Account Name</label>
                            <input className="form-input" value={accountForm.accountName} onChange={(event) => setAccountForm({ ...accountForm, accountName: event.target.value })} required />
                        </div>
                        <div className="form-group">
                            <label className="form-label">Institution</label>
                            <input className="form-input" value={accountForm.institution} onChange={(event) => setAccountForm({ ...accountForm, institution: event.target.value })} />
                        </div>
                        <div className="form-group">
                            <label className="form-label">Account Type</label>
                            <select className="form-input" value={accountForm.accountType} onChange={(event) => setAccountForm({ ...accountForm, accountType: event.target.value })}>
                                <option value="CHECKING">Checking</option>
                                <option value="SAVINGS">Savings</option>
                                <option value="CREDIT">Credit</option>
                            </select>
                        </div>
                        <div className="form-group">
                            <label className="form-label">Currency</label>
                            <input className="form-input" value={accountForm.currency} onChange={(event) => setAccountForm({ ...accountForm, currency: event.target.value.toUpperCase() })} maxLength={3} />
                        </div>
                        <div className="form-group">
                            <label className="form-label">Masked Account Number</label>
                            <input className="form-input" placeholder="....1234" value={accountForm.accountNumberMasked} onChange={(event) => setAccountForm({ ...accountForm, accountNumberMasked: event.target.value })} />
                        </div>
                        <div className="form-group">
                            <label className="form-label">Current Balance</label>
                            <input className="form-input" type="number" step="0.01" value={accountForm.currentBalance} onChange={(event) => setAccountForm({ ...accountForm, currentBalance: event.target.value })} />
                        </div>
                    </div>
                    <div className="btn-row">
                        <button type="button" className="btn btn-secondary" onClick={closeModals}>Cancel</button>
                        <button type="submit" className="btn btn-primary" disabled={isSubmitting}>Create Account</button>
                    </div>
                </form>
            </Modal>

            <Modal isOpen={isTransactionModalOpen} title="Record Transaction" onClose={closeModals}>
                <FormFeedback error={formError} success={formSuccess} />
                <form onSubmit={handleCreateTransaction}>
                    <div className="form-grid">
                        <div className="form-group">
                            <label className="form-label">Account</label>
                            <select className="form-input" value={transactionForm.accountId} onChange={(event) => setTransactionForm({ ...transactionForm, accountId: event.target.value })} required>
                                <option value="" disabled>Select account</option>
                                {accounts.map((account) => (
                                    <option key={account.id} value={account.id}>{account.accountName}</option>
                                ))}
                            </select>
                        </div>
                        <div className="form-group">
                            <label className="form-label">Transaction Type</label>
                            <select
                                className="form-input"
                                value={transactionForm.type}
                                onChange={(event) => {
                                    const nextType = event.target.value as 'INCOME' | 'EXPENSE' | 'TRANSFER';
                                    const nextCategory = categories.find((category) => category.type === nextType)?.id || '';
                                    setTransactionForm({ ...transactionForm, type: nextType, categoryId: nextCategory });
                                }}
                            >
                                <option value="EXPENSE">Expense</option>
                                <option value="INCOME">Income</option>
                                <option value="TRANSFER">Transfer</option>
                            </select>
                        </div>
                        <div className="form-group">
                            <label className="form-label">Amount</label>
                            <input className="form-input" type="number" step="0.01" value={transactionForm.amount} onChange={(event) => setTransactionForm({ ...transactionForm, amount: event.target.value })} required />
                        </div>
                        <div className="form-group">
                            <label className="form-label">Category</label>
                            <select className="form-input" value={transactionForm.categoryId} onChange={(event) => setTransactionForm({ ...transactionForm, categoryId: event.target.value })}>
                                <option value="">Uncategorized</option>
                                {availableCategories.map((category) => (
                                    <option key={category.id} value={category.id}>{category.name}</option>
                                ))}
                            </select>
                        </div>
                        <div className="form-group">
                            <label className="form-label">Currency</label>
                            <input className="form-input" value={transactionForm.currency} onChange={(event) => setTransactionForm({ ...transactionForm, currency: event.target.value.toUpperCase() })} maxLength={3} />
                        </div>
                        <div className="form-group">
                            <label className="form-label">Merchant</label>
                            <input className="form-input" value={transactionForm.merchant} onChange={(event) => setTransactionForm({ ...transactionForm, merchant: event.target.value })} />
                        </div>
                        <div className="form-group">
                            <label className="form-label">Date</label>
                            <input className="form-input" type="date" value={transactionForm.transactionDate} onChange={(event) => setTransactionForm({ ...transactionForm, transactionDate: event.target.value })} required />
                        </div>
                        <div className="form-group form-grid-full">
                            <label className="form-label">Description</label>
                            <input className="form-input" value={transactionForm.description} onChange={(event) => setTransactionForm({ ...transactionForm, description: event.target.value })} />
                        </div>
                    </div>
                    <p className="helper-text">Transactions post directly to `/api/v1/transactions` and refresh the activity list after success.</p>
                    <div className="btn-row">
                        <button type="button" className="btn btn-secondary" onClick={closeModals}>Cancel</button>
                        <button type="submit" className="btn btn-primary" disabled={isSubmitting || accounts.length === 0}>Record Transaction</button>
                    </div>
                </form>
            </Modal>
        </div>
    );
};
