import { useEffect, useState } from 'react';
import type { FormEvent } from 'react';
import { FileDown, FileText, CheckCircle, Clock, Navigation } from 'lucide-react';
import api from '../services/api';
import './Invoices.css';
import { format } from 'date-fns';
import { Modal } from '../components/Modal';
import { FormFeedback } from '../components/FormFeedback';

interface InvoiceLineItem {
    id: string;
    description: string;
    quantity: number;
    unitPrice: number;
    totalPrice: number;
}

interface Invoice {
    id: string;
    invoiceNumber: string;
    poNumber: string;
    vendorName: string;
    totalAmount: number;
    currency: string;
    status: string;
    dueDate: string;
    lineItems: InvoiceLineItem[];
}

interface PurchaseOrder {
    id: string;
    vendorId: string;
    vendorName: string;
    poNumber: string;
    totalAmount: number;
    currency: string;
    status: string;
    issueDate: string;
    expiryDate: string;
    description: string;
}

export const Invoices = () => {
    const [invoices, setInvoices] = useState<Invoice[]>([]);
    const [purchaseOrders, setPurchaseOrders] = useState<PurchaseOrder[]>([]);
    const [activeTab, setActiveTab] = useState<'invoices' | 'purchase-orders' | 'vendors'>('invoices');
    const [isLoading, setIsLoading] = useState(true);
    const [isInvoiceModalOpen, setIsInvoiceModalOpen] = useState(false);
    const [isPoModalOpen, setIsPoModalOpen] = useState(false);
    const [isSubmitting, setIsSubmitting] = useState(false);
    const [formError, setFormError] = useState<string | null>(null);
    const [invoiceForm, setInvoiceForm] = useState({
        vendorId: '',
        poId: '',
        invoiceNumber: '',
        amount: '',
        taxAmount: '',
        totalAmount: '',
        currency: 'USD',
        invoiceDate: new Date().toISOString().slice(0, 10),
        dueDate: new Date().toISOString().slice(0, 10)
    });
    const [poForm, setPoForm] = useState({
        vendorId: '',
        poNumber: '',
        totalAmount: '',
        currency: 'USD',
        issueDate: new Date().toISOString().slice(0, 10),
        expiryDate: new Date().toISOString().slice(0, 10),
        description: '',
        lineItems: '[{"description":"Item 1","quantity":1,"unitPrice":0}]'
    });

    const fetchInvoices = async () => {
        const response = await api.get('/invoices');
        if (response.data?.data) {
            setInvoices(response.data.data.content || []);
        }
    };

    const fetchPurchaseOrders = async () => {
        const response = await api.get('/purchase-orders');
        if (response.data?.data) {
            setPurchaseOrders(response.data.data.content || []);
        }
    };

    useEffect(() => {
        const load = async () => {
            setIsLoading(true);
            try {
                if (activeTab === 'invoices') {
                    await fetchInvoices();
                } else if (activeTab === 'purchase-orders') {
                    await fetchPurchaseOrders();
                }
            } catch (error) {
                console.error('Failed to fetch invoices data', error);
            } finally {
                setIsLoading(false);
            }
        };

        load();
    }, [activeTab]);

    const StatusBadge = ({ status }: { status: string }) => {
        switch (status) {
            case 'PAID': return <span className="inv-badge bg-success-light text-success"><CheckCircle size={12} /> Paid</span>;
            case 'APPROVED': return <span className="inv-badge bg-info-light text-info"><CheckCircle size={12} /> Approved</span>;
            case 'RECEIVED': return <span className="inv-badge bg-warning-light text-warning"><Clock size={12} /> Received</span>;
            default: return <span className="inv-badge">{status}</span>;
        }
    };

    const handlePay = async (id: string) => {
        try {
            await api.patch(`/invoices/${id}/status`, { status: 'PAID' });
            await fetchInvoices();
        } catch (err) {
            console.error(err);
        }
    };

    const handleCreateInvoice = async (event: FormEvent<HTMLFormElement>) => {
        event.preventDefault();
        setFormError(null);
        setIsSubmitting(true);

        try {
            await api.post('/invoices', {
                ...invoiceForm,
                poId: invoiceForm.poId || undefined,
                amount: Number(invoiceForm.amount),
                taxAmount: invoiceForm.taxAmount ? Number(invoiceForm.taxAmount) : 0,
                totalAmount: Number(invoiceForm.totalAmount)
            });
            await fetchInvoices();
            setIsInvoiceModalOpen(false);
        } catch (error) {
            console.error(error);
            setFormError('Unable to upload invoice. Verify vendor id, totals, and dates.');
        } finally {
            setIsSubmitting(false);
        }
    };

    const handleCreatePurchaseOrder = async (event: FormEvent<HTMLFormElement>) => {
        event.preventDefault();
        setFormError(null);
        setIsSubmitting(true);

        try {
            await api.post('/purchase-orders', {
                ...poForm,
                totalAmount: Number(poForm.totalAmount)
            });
            await fetchPurchaseOrders();
            setActiveTab('purchase-orders');
            setIsPoModalOpen(false);
        } catch (error) {
            console.error(error);
            setFormError('Unable to create purchase order. Make sure the line items field is valid JSON.');
        } finally {
            setIsSubmitting(false);
        }
    };

    return (
        <div className="invoices-container">
            <div className="inv-header-wrapper">
                <div>
                    <h1 className="page-title">Accounts Payable</h1>
                    <p className="text-muted">Process vendor invoices against issued purchase orders</p>
                </div>
                <div className="inv-actions">
                    <button className="btn btn-secondary mr-2" onClick={() => { setFormError(null); setIsPoModalOpen(true); }}>
                        <Navigation size={18} /> New PO
                    </button>
                    <button className="btn btn-primary" onClick={() => { setFormError(null); setIsInvoiceModalOpen(true); }}>
                        <FileDown size={18} /> Upload Invoice
                    </button>
                </div>
            </div>

            <div className="inv-tabs">
                <button
                    className={`inv-tab ${activeTab === 'invoices' ? 'active' : ''}`}
                    onClick={() => setActiveTab('invoices')}
                >
                    Invoices
                </button>
                <button
                    className={`inv-tab ${activeTab === 'purchase-orders' ? 'active' : ''}`}
                    onClick={() => setActiveTab('purchase-orders')}
                >
                    Purchase Orders
                </button>
                <button
                    className={`inv-tab ${activeTab === 'vendors' ? 'active' : ''}`}
                    onClick={() => setActiveTab('vendors')}
                >
                    Vendors
                </button>
            </div>

            {isLoading ? (
                <div className="p-4">Loading invoices...</div>
            ) : activeTab === 'invoices' ? (
                <div className="inv-grid glass-panel">
                    <div className="inv-table-header text-muted">
                        <div className="col-id">Invoice #</div>
                        <div className="col-vendor">Vendor</div>
                        <div className="col-amount">Amount</div>
                        <div className="col-due">Due Date</div>
                        <div className="col-status">Status</div>
                        <div className="col-actions"></div>
                    </div>
                    <div className="inv-list">
                        {invoices.length === 0 ? (
                            <div className="empty-state-list">No invoices processed yet.</div>
                        ) : (
                            invoices.map((inv) => (
                                <div key={inv.id} className="inv-row">
                                    <div className="col-id">
                                        <strong>{inv.invoiceNumber}</strong>
                                        <span className="inv-subtext">PO: {inv.poNumber || 'N/A'}</span>
                                    </div>
                                    <div className="col-vendor font-medium">
                                        {inv.vendorName || 'Unknown vendor'}
                                    </div>
                                    <div className="col-amount font-medium">
                                        {new Intl.NumberFormat('en-US', { style: 'currency', currency: inv.currency || 'USD' }).format(inv.totalAmount)}
                                    </div>
                                    <div className="col-due">
                                        {inv.dueDate ? format(new Date(inv.dueDate), 'MMM dd, yyyy') : 'N/A'}
                                    </div>
                                    <div className="col-status">
                                        <StatusBadge status={inv.status} />
                                    </div>
                                    <div className="col-actions text-right">
                                        {inv.status === 'APPROVED' && (
                                            <button className="btn btn-primary btn-sm" onClick={() => handlePay(inv.id)}>Process Payment</button>
                                        )}
                                        {inv.status === 'RECEIVED' && (
                                            <button className="btn btn-secondary btn-sm" onClick={() => setActiveTab('purchase-orders')}>Review Match</button>
                                        )}
                                    </div>
                                </div>
                            ))
                        )}
                    </div>
                </div>
            ) : activeTab === 'purchase-orders' ? (
                <div className="inv-grid glass-panel">
                    <div className="inv-table-header text-muted">
                        <div className="col-id">PO #</div>
                        <div className="col-vendor">Vendor</div>
                        <div className="col-amount">Amount</div>
                        <div className="col-due">Issue Date</div>
                        <div className="col-status">Status</div>
                        <div className="col-actions"></div>
                    </div>
                    <div className="inv-list">
                        {purchaseOrders.length === 0 ? (
                            <div className="empty-state-list">No purchase orders created yet.</div>
                        ) : (
                            purchaseOrders.map((po) => (
                                <div key={po.id} className="inv-row">
                                    <div className="col-id">
                                        <strong>{po.poNumber}</strong>
                                        <span className="inv-subtext">{po.description || 'Purchase order'}</span>
                                    </div>
                                    <div className="col-vendor font-medium">
                                        {po.vendorName || po.vendorId}
                                    </div>
                                    <div className="col-amount font-medium">
                                        {new Intl.NumberFormat('en-US', { style: 'currency', currency: po.currency || 'USD' }).format(po.totalAmount)}
                                    </div>
                                    <div className="col-due">
                                        {po.issueDate ? format(new Date(po.issueDate), 'MMM dd, yyyy') : 'N/A'}
                                    </div>
                                    <div className="col-status">
                                        <StatusBadge status={po.status} />
                                    </div>
                                    <div className="col-actions"></div>
                                </div>
                            ))
                        )}
                    </div>
                </div>
            ) : (
                <div className="empty-state glass-panel text-center p-8 mt-4">
                    <FileText size={48} className="text-muted mb-4 mx-auto" />
                    <h3>Vendor Management</h3>
                    <p className="text-muted">The vendor list endpoint is not exposed in this project yet, but invoice and PO creation now work.</p>
                </div>
            )}

            <Modal isOpen={isPoModalOpen} title="Create Purchase Order" onClose={() => setIsPoModalOpen(false)}>
                <FormFeedback error={formError} />
                <form onSubmit={handleCreatePurchaseOrder}>
                    <div className="form-grid">
                        <div className="form-group">
                            <label className="form-label">Vendor ID</label>
                            <input className="form-input" value={poForm.vendorId} onChange={(event) => setPoForm({ ...poForm, vendorId: event.target.value })} required />
                        </div>
                        <div className="form-group">
                            <label className="form-label">PO Number</label>
                            <input className="form-input" value={poForm.poNumber} onChange={(event) => setPoForm({ ...poForm, poNumber: event.target.value })} required />
                        </div>
                        <div className="form-group">
                            <label className="form-label">Total Amount</label>
                            <input className="form-input" type="number" step="0.01" value={poForm.totalAmount} onChange={(event) => setPoForm({ ...poForm, totalAmount: event.target.value })} required />
                        </div>
                        <div className="form-group">
                            <label className="form-label">Currency</label>
                            <input className="form-input" value={poForm.currency} onChange={(event) => setPoForm({ ...poForm, currency: event.target.value.toUpperCase() })} maxLength={3} />
                        </div>
                        <div className="form-group">
                            <label className="form-label">Issue Date</label>
                            <input className="form-input" type="date" value={poForm.issueDate} onChange={(event) => setPoForm({ ...poForm, issueDate: event.target.value })} required />
                        </div>
                        <div className="form-group">
                            <label className="form-label">Expiry Date</label>
                            <input className="form-input" type="date" value={poForm.expiryDate} onChange={(event) => setPoForm({ ...poForm, expiryDate: event.target.value })} />
                        </div>
                        <div className="form-group form-grid-full">
                            <label className="form-label">Description</label>
                            <input className="form-input" value={poForm.description} onChange={(event) => setPoForm({ ...poForm, description: event.target.value })} />
                        </div>
                        <div className="form-group form-grid-full">
                            <label className="form-label">Line Items JSON</label>
                            <textarea className="form-input" rows={4} value={poForm.lineItems} onChange={(event) => setPoForm({ ...poForm, lineItems: event.target.value })} required />
                        </div>
                    </div>
                    <div className="btn-row">
                        <button type="button" className="btn btn-secondary" onClick={() => setIsPoModalOpen(false)}>Cancel</button>
                        <button type="submit" className="btn btn-primary" disabled={isSubmitting}>Create PO</button>
                    </div>
                </form>
            </Modal>

            <Modal isOpen={isInvoiceModalOpen} title="Upload Invoice" onClose={() => setIsInvoiceModalOpen(false)}>
                <FormFeedback error={formError} />
                <form onSubmit={handleCreateInvoice}>
                    <div className="form-grid">
                        <div className="form-group">
                            <label className="form-label">Vendor ID</label>
                            <input className="form-input" value={invoiceForm.vendorId} onChange={(event) => setInvoiceForm({ ...invoiceForm, vendorId: event.target.value })} required />
                        </div>
                        <div className="form-group">
                            <label className="form-label">PO ID</label>
                            <input className="form-input" value={invoiceForm.poId} onChange={(event) => setInvoiceForm({ ...invoiceForm, poId: event.target.value })} />
                        </div>
                        <div className="form-group">
                            <label className="form-label">Invoice Number</label>
                            <input className="form-input" value={invoiceForm.invoiceNumber} onChange={(event) => setInvoiceForm({ ...invoiceForm, invoiceNumber: event.target.value })} required />
                        </div>
                        <div className="form-group">
                            <label className="form-label">Amount</label>
                            <input className="form-input" type="number" step="0.01" value={invoiceForm.amount} onChange={(event) => setInvoiceForm({ ...invoiceForm, amount: event.target.value })} required />
                        </div>
                        <div className="form-group">
                            <label className="form-label">Tax Amount</label>
                            <input className="form-input" type="number" step="0.01" value={invoiceForm.taxAmount} onChange={(event) => setInvoiceForm({ ...invoiceForm, taxAmount: event.target.value })} />
                        </div>
                        <div className="form-group">
                            <label className="form-label">Total Amount</label>
                            <input className="form-input" type="number" step="0.01" value={invoiceForm.totalAmount} onChange={(event) => setInvoiceForm({ ...invoiceForm, totalAmount: event.target.value })} required />
                        </div>
                        <div className="form-group">
                            <label className="form-label">Currency</label>
                            <input className="form-input" value={invoiceForm.currency} onChange={(event) => setInvoiceForm({ ...invoiceForm, currency: event.target.value.toUpperCase() })} maxLength={3} />
                        </div>
                        <div className="form-group">
                            <label className="form-label">Invoice Date</label>
                            <input className="form-input" type="date" value={invoiceForm.invoiceDate} onChange={(event) => setInvoiceForm({ ...invoiceForm, invoiceDate: event.target.value })} required />
                        </div>
                        <div className="form-group">
                            <label className="form-label">Due Date</label>
                            <input className="form-input" type="date" value={invoiceForm.dueDate} onChange={(event) => setInvoiceForm({ ...invoiceForm, dueDate: event.target.value })} />
                        </div>
                    </div>
                    <div className="btn-row">
                        <button type="button" className="btn btn-secondary" onClick={() => setIsInvoiceModalOpen(false)}>Cancel</button>
                        <button type="submit" className="btn btn-primary" disabled={isSubmitting}>Create Invoice</button>
                    </div>
                </form>
            </Modal>
        </div>
    );
};
