import { useEffect, useState } from 'react';
import { BarChart2, RefreshCw, TrendingDown, TrendingUp, Zap } from 'lucide-react';
import {
    LineChart, Line, XAxis, YAxis, CartesianGrid, Tooltip,
    ResponsiveContainer, Legend
} from 'recharts';
import api from '../services/api';
import './Analytics.css';

// ─── Types ───────────────────────────────────────────────────────────────────

interface Budget {
    id: string;
    name: string;
    startDate: string;
    endDate: string;
}

interface DriftDataPoint {
    date: string;
    cumulativePlanned: number;
    cumulativeActual: number;
    variance: number;
}

interface BudgetDriftResponse {
    budgetId: string;
    budgetName: string;
    startDate: string;
    endDate: string;
    dataPoints: DriftDataPoint[];
}

interface RecurringPattern {
    id: string;
    merchant: string;
    normalizedName: string;
    averageAmount: number;
    frequency: string;
    confidence: number;
    lastSeenDate: string;
    nextExpectedDate: string;
    occurrenceCount: number;
}

// ─── Helpers ──────────────────────────────────────────────────────────────────

const formatCurrency = (v: number) =>
    new Intl.NumberFormat('en-US', { style: 'currency', currency: 'USD' }).format(v ?? 0);

const formatTooltipValue = (v: number | string | readonly (number | string)[] | null | undefined) =>
    formatCurrency(Number(Array.isArray(v) ? v[0] : v ?? 0));

const frequencyLabel: Record<string, string> = {
    WEEKLY: 'Weekly',
    BIWEEKLY: 'Bi-Weekly',
    MONTHLY: 'Monthly',
    QUARTERLY: 'Quarterly',
    ANNUAL: 'Annual',
};

const confidenceColor = (conf: number) => {
    if (conf >= 80) return 'badge-conf-high';
    if (conf >= 60) return 'badge-conf-mid';
    return 'badge-conf-low';
};

// ─── Component ───────────────────────────────────────────────────────────────

export const Analytics = () => {
    const [budgets, setBudgets] = useState<Budget[]>([]);
    const [selectedBudgetId, setSelectedBudgetId] = useState<string>('');
    const [driftData, setDriftData] = useState<BudgetDriftResponse | null>(null);
    const [driftLoading, setDriftLoading] = useState(false);

    const [patterns, setPatterns] = useState<RecurringPattern[]>([]);
    const [patternsLoading, setPatternsLoading] = useState(true);

    const [minConfidence, setMinConfidence] = useState(40);

    useEffect(() => {
        const loadAll = async () => {
            try {
                const [budgetsRes, patternsRes] = await Promise.all([
                    api.get('/budgets'),
                    api.get(`/analytics/recurring/detected?minConfidence=${minConfidence}`)
                ]);
                const budgetList: Budget[] = budgetsRes.data?.data?.content || [];
                setBudgets(budgetList);
                if (budgetList.length > 0 && !selectedBudgetId) {
                    setSelectedBudgetId(budgetList[0].id);
                }
                setPatterns(patternsRes.data?.data || []);
            } catch (error) {
                console.error('Failed to load analytics data', error);
            } finally {
                setPatternsLoading(false);
            }
        };
        loadAll();
    }, [minConfidence]); // eslint-disable-line react-hooks/exhaustive-deps

    useEffect(() => {
        if (!selectedBudgetId) return;
        const loadDrift = async () => {
            setDriftLoading(true);
            setDriftData(null);
            try {
                const res = await api.get(`/analytics/budgets/${selectedBudgetId}/drift`);
                setDriftData(res.data?.data || null);
            } catch (error) {
                console.error('Failed to load drift data', error);
            } finally {
                setDriftLoading(false);
            }
        };
        loadDrift();
    }, [selectedBudgetId]);

    const chartData = driftData?.dataPoints.map((point) => ({
        date: point.date,
        Planned: point.cumulativePlanned,
        Actual: point.cumulativeActual,
    })) ?? [];

    const lastPoint = chartData[chartData.length - 1];
    const variance = lastPoint ? lastPoint.Planned - lastPoint.Actual : 0;

    return (
        <div className="analytics-page">
            {/* ── Header ── */}
            <div className="analytics-page-header">
                <div>
                    <h1 className="page-title">Analytics & Insights</h1>
                    <p className="text-muted">Visualize budget drift and detect recurring spending patterns.</p>
                </div>
            </div>

            {/* ══════════════════════════════════════════
                Section 1 – Budget Drift
            ══════════════════════════════════════════ */}
            <section className="analytics-section glass-panel">
                <div className="analytics-section-header">
                    <div className="analytics-section-title">
                        <BarChart2 size={20} className="section-icon" />
                        <h2>Budget Drift</h2>
                    </div>
                    <div className="drift-controls">
                        <label className="form-label">Select Budget</label>
                        <select
                            className="form-input compact"
                            value={selectedBudgetId}
                            onChange={(e) => setSelectedBudgetId(e.target.value)}
                        >
                            {budgets.length === 0
                                ? <option>No budgets found</option>
                                : budgets.map((budget) => (
                                    <option key={budget.id} value={budget.id}>{budget.name}</option>
                                ))}
                        </select>
                    </div>
                </div>

                {budgets.length === 0 ? (
                    <div className="analytics-empty text-muted">Create a budget first to see drift data here.</div>
                ) : driftLoading ? (
                    <div className="analytics-empty text-muted">Loading drift data...</div>
                ) : !driftData || driftData.dataPoints.length === 0 ? (
                    <div className="analytics-empty text-muted">
                        No drift data yet for this budget. Add transactions to see actual vs planned.
                    </div>
                ) : (
                    <>
                        <div className="drift-summary-row">
                            <div className="drift-summary-item glass-panel-inner">
                                <span className="text-muted text-sm">Budget Period</span>
                                <strong>{driftData.startDate} → {driftData.endDate}</strong>
                            </div>
                            <div className="drift-summary-item glass-panel-inner">
                                <span className="text-muted text-sm">Cumulative Planned</span>
                                <strong>{formatCurrency(lastPoint?.Planned ?? 0)}</strong>
                            </div>
                            <div className="drift-summary-item glass-panel-inner">
                                <span className="text-muted text-sm">Cumulative Actual</span>
                                <strong className={lastPoint?.Actual > lastPoint?.Planned ? 'text-danger' : 'text-success'}>
                                    {formatCurrency(lastPoint?.Actual ?? 0)}
                                </strong>
                            </div>
                            <div className="drift-summary-item glass-panel-inner">
                                <span className="text-muted text-sm">Current Variance</span>
                                <strong className={variance >= 0 ? 'text-success' : 'text-danger'}>
                                    {variance >= 0 
                                        ? <><TrendingDown size={14} /> Under by {formatCurrency(variance)}</>
                                        : <><TrendingUp size={14} /> Over by {formatCurrency(Math.abs(variance))}</>
                                    }
                                </strong>
                            </div>
                        </div>

                        <div className="drift-chart-shell">
                            <ResponsiveContainer width="100%" height={320}>
                                <LineChart data={chartData} margin={{ top: 8, right: 24, bottom: 0, left: 0 }}>
                                    <CartesianGrid strokeDasharray="3 3" stroke="rgba(255,255,255,0.06)" />
                                    <XAxis
                                        dataKey="date"
                                        tickLine={false}
                                        axisLine={false}
                                        tick={{ fill: 'var(--text-muted)', fontSize: 11 }}
                                        interval="preserveStartEnd"
                                    />
                                    <YAxis
                                        tickLine={false}
                                        axisLine={false}
                                        tick={{ fill: 'var(--text-muted)', fontSize: 11 }}
                                        tickFormatter={(v) => `$${Number(v).toLocaleString()}`}
                                    />
                                    <Tooltip formatter={formatTooltipValue} />
                                    <Legend />
                                    <Line
                                        type="monotone"
                                        dataKey="Planned"
                                        stroke="#6366f1"
                                        strokeWidth={2}
                                        dot={false}
                                        strokeDasharray="6 3"
                                    />
                                    <Line
                                        type="monotone"
                                        dataKey="Actual"
                                        stroke="#14b8a6"
                                        strokeWidth={2.5}
                                        dot={false}
                                    />
                                </LineChart>
                            </ResponsiveContainer>
                        </div>
                    </>
                )}
            </section>

            {/* ══════════════════════════════════════════
                Section 2 – Recurring Spend Detection
            ══════════════════════════════════════════ */}
            <section className="analytics-section glass-panel">
                <div className="analytics-section-header">
                    <div className="analytics-section-title">
                        <RefreshCw size={20} className="section-icon" />
                        <h2>Recurring Spend Detection</h2>
                    </div>
                    <div className="drift-controls">
                        <label className="form-label">Min Confidence</label>
                        <select
                            className="form-input compact"
                            value={minConfidence}
                            onChange={(e) => setMinConfidence(Number(e.target.value))}
                        >
                            <option value={40}>40%+</option>
                            <option value={60}>60%+</option>
                            <option value={70}>70%+</option>
                            <option value={80}>80%+</option>
                        </select>
                    </div>
                </div>

                {patternsLoading ? (
                    <div className="analytics-empty text-muted">Analyzing transactions...</div>
                ) : patterns.length === 0 ? (
                    <div className="analytics-empty text-muted">
                        <Zap size={32} className="mb-2" />
                        <p>No recurring patterns detected yet. Add more transactions over time to detect recurring spend.</p>
                    </div>
                ) : (
                    <div className="patterns-grid">
                        {patterns.map((pattern) => (
                            <div key={pattern.id} className="pattern-card glass-panel-inner">
                                <div className="pattern-card-header">
                                    <div>
                                        <h4 className="pattern-merchant">{pattern.merchant}</h4>
                                        <span className="text-muted text-sm">{pattern.normalizedName}</span>
                                    </div>
                                    <div className="pattern-badges">
                                        <span className="badge badge-primary">
                                            {frequencyLabel[pattern.frequency] ?? pattern.frequency}
                                        </span>
                                        <span className={`badge ${confidenceColor(pattern.confidence)}`}>
                                            {pattern.confidence.toFixed(0)}% conf
                                        </span>
                                    </div>
                                </div>
                                <div className="pattern-stats">
                                    <div>
                                        <span className="text-muted text-sm">Avg Amount</span>
                                        <strong>{formatCurrency(pattern.averageAmount)}</strong>
                                    </div>
                                    <div>
                                        <span className="text-muted text-sm">Occurrences</span>
                                        <strong>{pattern.occurrenceCount}×</strong>
                                    </div>
                                    <div>
                                        <span className="text-muted text-sm">Last Seen</span>
                                        <strong>{pattern.lastSeenDate}</strong>
                                    </div>
                                    <div>
                                        <span className="text-muted text-sm">Next Expected</span>
                                        <strong>{pattern.nextExpectedDate ?? '—'}</strong>
                                    </div>
                                </div>
                            </div>
                        ))}
                    </div>
                )}
            </section>
        </div>
    );
};
