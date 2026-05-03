import { useEffect, useState } from 'react';
import { DollarSign, TrendingDown, TrendingUp, CreditCard, Receipt, Wallet, ShieldAlert, PieChart, FileStack, ArrowUpRight } from 'lucide-react';
import api from '../services/api';
import { useAuth } from '../context/AuthContext';
import './Dashboard.css';

interface FinancialSummary {
    totalBalance: number;
    monthlyIncome: number;
    monthlyExpenses: number;
    savingsProgress: number;
    topSpendingCategories: Array<{
        category: string;
        amount: number;
        percentage: number;
    }>;
}

interface ExpenseRecord {
    id: string;
    amount: number;
    currency: string;
    description: string;
    expenseDate: string;
    category: string;
    status: string;
}

interface InvoiceRecord {
    id: string;
    invoiceNumber: string;
    vendorName: string;
    totalAmount: number;
    currency: string;
    status: string;
    dueDate: string;
}

interface BudgetRecord {
    id: string;
    name: string;
    totalAmount: number;
    totalActualAmount: number;
}

interface SubscriptionRecord {
    id: string;
    name: string;
    amount: number;
    currency: string;
    status: string;
    nextBillingDate: string;
}

interface TransactionRecord {
    id: string;
    description: string;
    amount: number;
    currency: string;
    type: string;
    transactionDate: string;
    categoryName: string;
}

const zeroSummary: FinancialSummary = {
    totalBalance: 0,
    monthlyIncome: 0,
    monthlyExpenses: 0,
    savingsProgress: 0,
    topSpendingCategories: []
};

export const Dashboard = () => {
    const { user } = useAuth();
    const [summary, setSummary] = useState<FinancialSummary>(zeroSummary);
    const [expenses, setExpenses] = useState<ExpenseRecord[]>([]);
    const [invoices, setInvoices] = useState<InvoiceRecord[]>([]);
    const [budgets, setBudgets] = useState<BudgetRecord[]>([]);
    const [subscriptions, setSubscriptions] = useState<SubscriptionRecord[]>([]);
    const [transactions, setTransactions] = useState<TransactionRecord[]>([]);
    const [isLoading, setIsLoading] = useState(true);

    useEffect(() => {
        const loadOverview = async () => {
            if (!user) {
                return;
            }

            setIsLoading(true);

            try {
                const requests = [
                    api.get('/reports/summary'),
                    api.get('/budgets'),
                    api.get('/subscriptions')
                ];

                if (user.accountType === 'INDIVIDUAL') {
                    requests.push(api.get('/transactions'));
                } else {
                    requests.push(api.get('/expenses'));
                    requests.push(api.get('/invoices'));
                }

                const responses = await Promise.all(requests);
                const summaryRes = responses[0];
                const budgetsRes = responses[1];
                const subscriptionsRes = responses[2];

                setSummary(summaryRes.data?.data || zeroSummary);
                setBudgets(budgetsRes.data?.data?.content || []);
                setSubscriptions(subscriptionsRes.data?.data || []);

                if (user.accountType === 'INDIVIDUAL') {
                    setTransactions(responses[3].data?.data?.content || []);
                    setExpenses([]);
                    setInvoices([]);
                } else {
                    setExpenses(responses[3].data?.data?.content || []);
                    setInvoices(responses[4].data?.data?.content || []);
                    setTransactions([]);
                }
            } catch (error) {
                console.error('Failed to load dashboard overview', error);
            } finally {
                setIsLoading(false);
            }
        };

        loadOverview();
    }, [user]);

    const formatCurrency = (amount: number, currency = 'USD') => {
        return new Intl.NumberFormat('en-US', { style: 'currency', currency }).format(amount || 0);
    };

    if (!user) {
        return null;
    }

    if (isLoading) {
        return <div className="p-4">Loading overview...</div>;
    }

    const activeSubscriptions = subscriptions.filter((subscription) => subscription.status === 'ACTIVE');
    const pendingExpenses = expenses.filter((expense) => expense.status === 'PENDING_APPROVAL').length;
    const outstandingInvoices = invoices.filter((invoice) => invoice.status !== 'PAID').length;
    const budgetsNearLimit = budgets.filter((budget) => budget.totalAmount > 0 && (budget.totalActualAmount / budget.totalAmount) >= 0.8).length;

    return (
        <div className="dashboard-content">
            <div className="overview-hero glass-panel">
                <div>
                    <span className="overview-eyebrow">{user.accountType === 'ORGANIZATION' ? 'Organization Overview' : 'Personal Overview'}</span>
                    <h1 className="overview-title">
                        {user.accountType === 'ORGANIZATION'
                            ? 'Track spend, approvals, and payables from one workspace.'
                            : 'See your cash flow, budgets, and recurring spend in one place.'}
                    </h1>
                    <p className="overview-copy">
                        {user.accountType === 'ORGANIZATION'
                            ? 'This dashboard prioritizes operational finance signals: submitted expenses, invoice backlog, budget pressure, and recurring vendor cost.'
                            : 'This dashboard prioritizes personal finance signals: net balance, income, spending, subscriptions, and your strongest budget pressures.'}
                    </p>
                </div>
            </div>

            {user.accountType === 'INDIVIDUAL' ? (
                <>
                    <div className="stats-grid">
                        <div className="stat-card glass-panel">
                            <div className="stat-header">
                                <h3>Total Balance</h3>
                                <div className="stat-icon bg-primary"><Wallet size={20} /></div>
                            </div>
                            <div className="stat-value">{formatCurrency(summary.totalBalance)}</div>
                            <div className="stat-trend neutral">Across your connected accounts</div>
                        </div>
                        <div className="stat-card glass-panel">
                            <div className="stat-header">
                                <h3>Income (30d)</h3>
                                <div className="stat-icon bg-success"><TrendingUp size={20} /></div>
                            </div>
                            <div className="stat-value">{formatCurrency(summary.monthlyIncome)}</div>
                            <div className="stat-trend positive">Money coming in this month</div>
                        </div>
                        <div className="stat-card glass-panel">
                            <div className="stat-header">
                                <h3>Expenses (30d)</h3>
                                <div className="stat-icon bg-danger"><TrendingDown size={20} /></div>
                            </div>
                            <div className="stat-value">{formatCurrency(summary.monthlyExpenses)}</div>
                            <div className="stat-trend negative">Personal and tracked expense outflow</div>
                        </div>
                        <div className="stat-card glass-panel">
                            <div className="stat-header">
                                <h3>Active Subscriptions</h3>
                                <div className="stat-icon bg-warning"><CreditCard size={20} /></div>
                            </div>
                            <div className="stat-value">{activeSubscriptions.length}</div>
                            <div className="stat-trend neutral">Recurring charges under watch</div>
                        </div>
                    </div>

                    <div className="charts-grid mt-6">
                        <div className="card glass-panel chart-card full-height">
                            <div className="card-header">
                                <h3 className="card-title">Top Spending Categories</h3>
                            </div>
                            <div className="insight-list">
                                {summary.topSpendingCategories.length === 0 ? (
                                    <div className="chart-placeholder flex-center text-muted">No spending data available yet.</div>
                                ) : (
                                    summary.topSpendingCategories.map((item) => (
                                        <div key={item.category} className="insight-row">
                                            <div>
                                                <h4>{item.category}</h4>
                                                <span>{item.percentage}% of tracked spend</span>
                                            </div>
                                            <strong>{formatCurrency(item.amount)}</strong>
                                        </div>
                                    ))
                                )}
                            </div>
                        </div>
                        <div className="card glass-panel">
                            <div className="card-header">
                                <h3 className="card-title">Recent Transactions</h3>
                            </div>
                            <div className="transaction-list">
                                {transactions.length === 0 ? (
                                    <div className="text-muted">No recent transactions yet.</div>
                                ) : (
                                    transactions.slice(0, 5).map((transaction) => (
                                        <div key={transaction.id} className="transaction-item">
                                            <div className="tx-icon"></div>
                                            <div className="tx-details">
                                                <h4>{transaction.description || transaction.categoryName || 'Transaction'}</h4>
                                                <span>{transaction.transactionDate}</span>
                                            </div>
                                            <div className={`tx-amount ${transaction.type === 'INCOME' ? 'positive' : 'negative'}`}>
                                                {transaction.type === 'INCOME' ? '+' : '-'}{formatCurrency(transaction.amount, transaction.currency || 'USD')}
                                            </div>
                                        </div>
                                    ))
                                )}
                            </div>
                        </div>
                    </div>
                </>
            ) : (
                <>
                    <div className="stats-grid">
                        <div className="stat-card glass-panel">
                            <div className="stat-header">
                                <h3>Cash Position</h3>
                                <div className="stat-icon bg-primary"><DollarSign size={20} /></div>
                            </div>
                            <div className="stat-value">{formatCurrency(summary.totalBalance)}</div>
                            <div className="stat-trend neutral">Liquid balance tracked across accounts</div>
                        </div>
                        <div className="stat-card glass-panel">
                            <div className="stat-header">
                                <h3>Pending Approvals</h3>
                                <div className="stat-icon bg-warning"><ShieldAlert size={20} /></div>
                            </div>
                            <div className="stat-value">{pendingExpenses}</div>
                            <div className="stat-trend neutral">Expense items still awaiting action</div>
                        </div>
                        <div className="stat-card glass-panel">
                            <div className="stat-header">
                                <h3>Outstanding Invoices</h3>
                                <div className="stat-icon bg-danger"><Receipt size={20} /></div>
                            </div>
                            <div className="stat-value">{outstandingInvoices}</div>
                            <div className="stat-trend negative">Invoices not yet marked paid</div>
                        </div>
                        <div className="stat-card glass-panel">
                            <div className="stat-header">
                                <h3>Budgets Near Limit</h3>
                                <div className="stat-icon bg-success"><PieChart size={20} /></div>
                            </div>
                            <div className="stat-value">{budgetsNearLimit}</div>
                            <div className="stat-trend neutral">Budgets above 80% utilization</div>
                        </div>
                    </div>

                    <div className="charts-grid mt-6">
                        <div className="card glass-panel chart-card full-height">
                            <div className="card-header">
                                <h3 className="card-title">Recent Expenses</h3>
                            </div>
                            <div className="insight-list">
                                {expenses.length === 0 ? (
                                    <div className="chart-placeholder flex-center text-muted">No submitted expenses yet.</div>
                                ) : (
                                    expenses.slice(0, 5).map((expense) => (
                                        <div key={expense.id} className="insight-row">
                                            <div>
                                                <h4>{expense.description || expense.category}</h4>
                                                <span>{expense.category} • {expense.status}</span>
                                            </div>
                                            <strong>{formatCurrency(expense.amount, expense.currency || 'USD')}</strong>
                                        </div>
                                    ))
                                )}
                            </div>
                        </div>
                        <div className="card glass-panel">
                            <div className="card-header">
                                <h3 className="card-title">Payables Snapshot</h3>
                            </div>
                            <div className="insight-stack">
                                <div className="mini-metric">
                                    <FileStack size={18} />
                                    <div>
                                        <strong>{invoices.length}</strong>
                                        <span>Total invoices tracked</span>
                                    </div>
                                </div>
                                <div className="mini-metric">
                                    <ArrowUpRight size={18} />
                                    <div>
                                        <strong>{formatCurrency(invoices.reduce((sum, invoice) => sum + invoice.totalAmount, 0))}</strong>
                                        <span>Total invoice value</span>
                                    </div>
                                </div>
                                <div className="mini-metric">
                                    <CreditCard size={18} />
                                    <div>
                                        <strong>{activeSubscriptions.length}</strong>
                                        <span>Active recurring vendors</span>
                                    </div>
                                </div>
                            </div>
                        </div>
                    </div>
                </>
            )}
        </div>
    );
};
