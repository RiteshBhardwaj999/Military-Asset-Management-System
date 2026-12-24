import { useEffect, useState } from 'react';
import { NavLink, Outlet, useLocation } from 'react-router-dom';
import { ROLE_LABELS, useAuth } from '../auth';
import Icon from './Icons';
import ChangePasswordModal from './ChangePasswordModal';

const NAV = [
  { to: '/dashboard', label: 'Dashboard', icon: 'dashboard', module: 'dashboard' },
  { to: '/purchases', label: 'Purchases', icon: 'purchase', module: 'purchases' },
  { to: '/transfers', label: 'Transfers', icon: 'transfer', module: 'transfers' },
  { to: '/assignments', label: 'Assignments & Expenditures', icon: 'assign', module: 'assignments' },
  { to: '/admin/users', label: 'Users', icon: 'users', module: 'admin', section: 'Administration' },
  { to: '/admin/reference', label: 'Bases & Equipment', icon: 'layers', module: 'admin' },
  { to: '/admin/audit', label: 'Audit Log', icon: 'audit', module: 'admin' },
];

export default function Layout() {
  const { user, logout, can } = useAuth();
  const [open, setOpen] = useState(false);
  const [changingPassword, setChangingPassword] = useState(false);
  const location = useLocation();

  useEffect(() => setOpen(false), [location.pathname]);

  const items = NAV.filter((n) => can(n.module));
  const current = NAV.find((n) => location.pathname.startsWith(n.to));

  return (
    <div className={`shell ${open ? 'nav-open' : ''}`}>
      <aside className="sidebar">
        <div className="brand">
          <span className="brand-mark"><Icon name="shield" size={20} /></span>
          <div>
            <div className="brand-name">MAMS</div>
            <div className="brand-sub">Asset Management</div>
          </div>
          <button className="icon-btn only-mobile" onClick={() => setOpen(false)} aria-label="Close menu">
            <Icon name="close" />
          </button>
        </div>

        <nav className="nav">
          {items.map((n) => (
            <div key={n.to}>
              {n.section && <div className="nav-section">{n.section}</div>}
              <NavLink to={n.to} className={({ isActive }) => `nav-link ${isActive ? 'active' : ''}`}>
                <Icon name={n.icon} />
                <span>{n.label}</span>
              </NavLink>
            </div>
          ))}
        </nav>

        <div className="user-card">
          <div className="avatar">{initials(user.fullName)}</div>
          <div className="user-meta">
            <div className="user-name">{user.fullName}</div>
            <div className="user-role">
              {ROLE_LABELS[user.role]}
              {user.baseName ? ` · ${user.baseName}` : ' · All bases'}
            </div>
          </div>
          <button
            className="icon-btn"
            onClick={() => setChangingPassword(true)}
            title="Change password"
            aria-label="Change password"
          >
            <Icon name="key" />
          </button>
          <button className="icon-btn" onClick={logout} title="Sign out" aria-label="Sign out">
            <Icon name="logout" />
          </button>
        </div>
      </aside>

      <div className="backdrop" onClick={() => setOpen(false)} />

      <div className="main">
        <header className="topbar">
          <button className="icon-btn only-mobile" onClick={() => setOpen(true)} aria-label="Open menu">
            <Icon name="menu" />
          </button>
          <h1 className="page-title">{current?.label ?? ''}</h1>
          <span className={`role-badge role-${user.role.toLowerCase()}`}>{ROLE_LABELS[user.role]}</span>
        </header>
        <main className="content" key={location.pathname}>
          <Outlet />
        </main>
      </div>

      {changingPassword && <ChangePasswordModal onClose={() => setChangingPassword(false)} />}
    </div>
  );
}

function initials(name = '') {
  return name
    .replace(/^(Col|Maj|Capt|Lt|Sgt|Cpl|Pvt)\.\s*/i, '')
    .split(/\s+/)
    .filter(Boolean)
    .slice(0, 2)
    .map((p) => p[0].toUpperCase())
    .join('');
}
