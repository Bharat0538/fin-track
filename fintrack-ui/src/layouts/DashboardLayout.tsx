import { Outlet, Navigate, Link, useLocation } from 'react-router-dom';
import { useAuth } from '../context/AuthContext';
import {
    LayoutDashboard,
    CreditCard,
    FileText,
    PieChart,
    User,
    LogOut,
    RefreshCw,
    TrendingUp,
    BarChart2,
    Bell,
} from 'lucide-react';
import './Layout.css';

const individualNavItems = [
    { path: '/', label: 'Overview', icon: LayoutDashboard },
    { path: '/personal', label: 'Personal Finance', icon: CreditCard },
    { path: '/budget', label: 'Budgets', icon: PieChart },
    { path: '/subscriptions', label: 'Subscriptions', icon: RefreshCw },
    { path: '/analytics', label: 'Analytics', icon: BarChart2 },
    { path: '/notifications', label: 'Notifications', icon: Bell },
];

const organizationNavItems = [
    { path: '/', label: 'Overview', icon: LayoutDashboard },
    { path: '/budget', label: 'Budgets', icon: PieChart },
    { path: '/expenses', label: 'Expenses', icon: FileText },
    { path: '/invoices', label: 'Invoices', icon: TrendingUp },
    { path: '/subscriptions', label: 'Subscriptions', icon: RefreshCw },
    { path: '/analytics', label: 'Analytics', icon: BarChart2 },
    { path: '/notifications', label: 'Notifications', icon: Bell },
];

export const DashboardLayout = () => {
    const { user, isAuthenticated, logout } = useAuth();
    const location = useLocation();

    if (!isAuthenticated || !user) {
        return <Navigate to="/login" state={{ from: location }} replace />;
    }

    const navItems = user.accountType === 'ORGANIZATION' ? organizationNavItems : individualNavItems;
    const isAllowedPath = navItems.some((item) => item.path === location.pathname || (item.path !== '/' && location.pathname.startsWith(item.path)));

    if (!isAllowedPath && location.pathname !== '/') {
        return <Navigate to="/" replace />;
    }

    return (
        <div className="app-container">
            <aside className="sidebar glass-panel">
                <div className="sidebar-header">
                    <div className="logo-container">
                        <div className="logo-icon"></div>
                        <h2 className="logo-text gradient-text">FinTrack</h2>
                    </div>
                </div>

                <nav className="sidebar-nav">
                    <ul>
                        {navItems.map((item) => {
                            const Icon = item.icon;
                            const isActive = location.pathname === item.path ||
                                (item.path !== '/' && location.pathname.startsWith(item.path));

                            return (
                                <li key={item.path}>
                                    <Link
                                        to={item.path}
                                        className={`nav-link ${isActive ? 'active' : ''}`}
                                    >
                                        <Icon size={20} className="nav-icon" />
                                        <span>{item.label}</span>
                                    </Link>
                                </li>
                            );
                        })}
                    </ul>
                </nav>

                <div className="sidebar-footer">
                    <button onClick={logout} className="nav-link logout-btn">
                        <LogOut size={20} className="nav-icon" />
                        <span>Logout</span>
                    </button>
                </div>
            </aside>

            <main className="main-content">
                <header className="top-header glass-panel">
                    <div className="header-left">
                        <h2>{navItems.find((item) => item.path === location.pathname)?.label || 'Overview'}</h2>
                    </div>
                    <div className="header-right">
                        <div className="user-profile">
                            <div className="avatar">
                                <User size={18} />
                            </div>
                            <div className="user-info">
                                <span className="user-name">{user.firstName} {user.lastName}</span>
                                <span className="user-org">{user.accountType === 'ORGANIZATION' ? 'Organization Workspace' : 'Personal Workspace'}</span>
                            </div>
                        </div>
                    </div>
                </header>

                <div className="page-container">
                    <Outlet />
                </div>
            </main>
        </div>
    );
};
