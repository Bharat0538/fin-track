import React, { useState } from 'react';
import { useNavigate } from 'react-router-dom';
import { useAuth } from '../context/AuthContext';
import { Lock, Mail, User as UserIcon, Building, ArrowRight } from 'lucide-react';
import './Auth.css';

type AccountType = 'INDIVIDUAL' | 'ORGANIZATION';

export const Register = () => {
    const [formData, setFormData] = useState({
        accountType: 'INDIVIDUAL' as AccountType,
        email: '',
        password: '',
        firstName: '',
        lastName: '',
        orgName: ''
    });

    const [error, setError] = useState('');
    const [isLoading, setIsLoading] = useState(false);
    const { register } = useAuth();
    const navigate = useNavigate();

    const handleInputChange = (e: React.ChangeEvent<HTMLInputElement>) => {
        setFormData({
            ...formData,
            [e.target.name]: e.target.value
        });
    };

    const handleAccountTypeChange = (accountType: AccountType) => {
        setFormData((current) => ({
            ...current,
            accountType,
            orgName: accountType === 'INDIVIDUAL' ? '' : current.orgName
        }));
    };

    const handleSubmit = async (e: React.FormEvent) => {
        e.preventDefault();
        setError('');
        setIsLoading(true);

        try {
            await register(formData);
            navigate('/');
        } catch (err: any) {
            setError(err.response?.data?.error?.message || 'Registration failed. Please try again.');
        } finally {
            setIsLoading(false);
        }
    };

    const isOrganization = formData.accountType === 'ORGANIZATION';

    return (
        <div className="auth-container">
            <div className="auth-card glass-panel" style={{ maxWidth: '560px' }}>
                <div className="auth-header" style={{ marginBottom: '1.5rem' }}>
                    <div className="logo-icon mb-4 mx-auto"></div>
                    <h1 className="gradient-text">Create Account</h1>
                    <p className="auth-subtitle">Choose the workspace type you want FinTrack to optimize for</p>
                </div>

                {error && <div className="auth-error">{error}</div>}

                <div className="account-type-switch">
                    <button
                        type="button"
                        className={`account-type-option ${formData.accountType === 'INDIVIDUAL' ? 'active' : ''}`}
                        onClick={() => handleAccountTypeChange('INDIVIDUAL')}
                    >
                        <span className="account-type-title">Individual</span>
                        <span className="account-type-copy">Personal finance, budgets, subscriptions</span>
                    </button>
                    <button
                        type="button"
                        className={`account-type-option ${formData.accountType === 'ORGANIZATION' ? 'active' : ''}`}
                        onClick={() => handleAccountTypeChange('ORGANIZATION')}
                    >
                        <span className="account-type-title">Organization</span>
                        <span className="account-type-copy">Expenses, invoices, approvals, team spend</span>
                    </button>
                </div>

                <form onSubmit={handleSubmit} className="auth-form">
                    <div className="form-row">
                        <div className="form-group" style={{ flex: 1 }}>
                            <label className="form-label">First Name</label>
                            <div className="input-group">
                                <UserIcon className="input-icon" size={18} />
                                <input
                                    type="text"
                                    name="firstName"
                                    className="form-input with-icon"
                                    value={formData.firstName}
                                    onChange={handleInputChange}
                                    placeholder="John"
                                    required
                                />
                            </div>
                        </div>

                        <div className="form-group" style={{ flex: 1, marginLeft: '1rem' }}>
                            <label className="form-label">Last Name</label>
                            <div className="input-group">
                                <UserIcon className="input-icon" size={18} />
                                <input
                                    type="text"
                                    name="lastName"
                                    className="form-input with-icon"
                                    value={formData.lastName}
                                    onChange={handleInputChange}
                                    placeholder="Doe"
                                    required
                                />
                            </div>
                        </div>
                    </div>

                    {isOrganization && (
                        <div className="form-group">
                            <label className="form-label">Organization Name</label>
                            <div className="input-group">
                                <Building className="input-icon" size={18} />
                                <input
                                    type="text"
                                    name="orgName"
                                    className="form-input with-icon"
                                    value={formData.orgName}
                                    onChange={handleInputChange}
                                    placeholder="Acme Corp"
                                    required
                                />
                            </div>
                        </div>
                    )}

                    <div className="form-group">
                        <label className="form-label">{isOrganization ? 'Work Email Address' : 'Email Address'}</label>
                        <div className="input-group">
                            <Mail className="input-icon" size={18} />
                            <input
                                type="email"
                                name="email"
                                className="form-input with-icon"
                                value={formData.email}
                                onChange={handleInputChange}
                                placeholder={isOrganization ? 'you@company.com' : 'you@example.com'}
                                required
                            />
                        </div>
                    </div>

                    <div className="form-group">
                        <label className="form-label">Password</label>
                        <div className="input-group">
                            <Lock className="input-icon" size={18} />
                            <input
                                type="password"
                                name="password"
                                className="form-input with-icon"
                                value={formData.password}
                                onChange={handleInputChange}
                                placeholder="••••••••"
                                required
                                minLength={6}
                            />
                        </div>
                    </div>

                    <button type="submit" className="btn btn-primary full-width mt-4" disabled={isLoading}>
                        {isLoading ? 'Creating Account...' : (
                            <>
                                Create {isOrganization ? 'Organization' : 'Personal'} Account <ArrowRight size={18} />
                            </>
                        )}
                    </button>
                </form>

                <div className="auth-footer">
                    <p>Already have an account? <a href="/login">Sign in</a></p>
                </div>
            </div>
        </div>
    );
};
