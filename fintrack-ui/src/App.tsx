import { BrowserRouter, Routes, Route, Navigate } from 'react-router-dom';
import { DashboardLayout } from './layouts/DashboardLayout';
import { Login } from './pages/Login';
import { Register } from './pages/Register';
import { Dashboard } from './pages/Dashboard';
import { Budgets } from './pages/Budgets';
import { PersonalFinance } from './pages/PersonalFinance';
import { Expenses } from './pages/Expenses';
import { Invoices } from './pages/Invoices';
import { Subscriptions } from './pages/Subscriptions';
import { Analytics } from './pages/Analytics';
import { NotificationPreferences } from './pages/NotificationPreferences';
import { useAuth } from './context/AuthContext';

function App() {
  const { loading } = useAuth();

  if (loading) {
    return (
      <div className="flex-center" style={{ minHeight: '100vh', width: '100vw' }}>
        <div className="gradient-text" style={{ fontSize: '1.5rem', fontWeight: 600 }}>
          Loading FinTrack...
        </div>
      </div>
    );
  }

  return (
    <BrowserRouter>
      <Routes>
        <Route path="/login" element={<Login />} />
        <Route path="/register" element={<Register />} />

        <Route path="/" element={<DashboardLayout />}>
          <Route index element={<Dashboard />} />
          <Route path="personal" element={<PersonalFinance />} />
          <Route path="budget" element={<Budgets />} />
          <Route path="expenses" element={<Expenses />} />
          <Route path="invoices" element={<Invoices />} />
          <Route path="subscriptions" element={<Subscriptions />} />
          <Route path="analytics" element={<Analytics />} />
          <Route path="notifications" element={<NotificationPreferences />} />
        </Route>

        <Route path="*" element={<Navigate to="/" replace />} />
      </Routes>
    </BrowserRouter>
  );
}

export default App;
