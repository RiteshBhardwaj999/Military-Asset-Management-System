import { Navigate, Route, Routes } from 'react-router-dom';
import { homeFor, useAuth } from './auth';
import Layout from './components/Layout';
import Login from './pages/Login';
import Dashboard from './pages/Dashboard';
import Purchases from './pages/Purchases';
import Transfers from './pages/Transfers';
import Assignments from './pages/Assignments';
import Users from './pages/Users';
import ReferenceData from './pages/ReferenceData';
import AuditLogs from './pages/AuditLogs';

function Guard({ module, children }) {
  const { user, loading, can } = useAuth();
  if (loading) return <div className="splash"><span className="spinner" /></div>;
  if (!user) return <Navigate to="/login" replace />;
  if (module && !can(module)) return <Navigate to={homeFor(user)} replace />;
  return children;
}

export default function App() {
  const { user, loading } = useAuth();

  return (
    <Routes>
      <Route
        path="/login"
        element={!loading && user ? <Navigate to={homeFor(user)} replace /> : <Login />}
      />
      <Route element={<Guard><Layout /></Guard>}>
        <Route path="/dashboard" element={<Guard module="dashboard"><Dashboard /></Guard>} />
        <Route path="/purchases" element={<Guard module="purchases"><Purchases /></Guard>} />
        <Route path="/transfers" element={<Guard module="transfers"><Transfers /></Guard>} />
        <Route path="/assignments" element={<Guard module="assignments"><Assignments /></Guard>} />
        <Route path="/admin/users" element={<Guard module="admin"><Users /></Guard>} />
        <Route path="/admin/reference" element={<Guard module="admin"><ReferenceData /></Guard>} />
        <Route path="/admin/audit" element={<Guard module="admin"><AuditLogs /></Guard>} />
      </Route>
      <Route path="*" element={<Navigate to={user ? homeFor(user) : '/login'} replace />} />
    </Routes>
  );
}
