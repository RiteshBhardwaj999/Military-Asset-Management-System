import { useState } from 'react';
import { api } from '../api';
import { useAsync } from '../hooks';
import { daysAgo, fmtDateTime, isoDate } from '../format';
import DataTable from '../components/DataTable';

const ACTIONS = [
  'PURCHASE_CREATED', 'TRANSFER_CREATED', 'ASSET_ASSIGNED', 'ASSET_RETURNED', 'ASSET_EXPENDED',
  'USER_CREATED', 'USER_ACTIVATED', 'USER_DEACTIVATED', 'BASE_CREATED', 'EQUIPMENT_TYPE_CREATED',
  'LOGIN_SUCCESS', 'LOGIN_FAILED', 'API_REQUEST', 'API_FORBIDDEN', 'API_UNAUTHORIZED',
];

export default function AuditLogs() {
  const [filters, setFilters] = useState({ startDate: daysAgo(7), endDate: isoDate(), username: '', action: '' });
  const { data, loading, error } = useAsync(() => api.get('/api/audit-logs', filters), [filters]);
  const set = (k) => (e) => setFilters({ ...filters, [k]: e.target.value });

  return (
    <div className="page">
      <p className="muted">Append-only record of every transaction and API call that changed data or was denied.</p>
      <div className="filters card">
        <label className="field"><span>From</span><input type="date" value={filters.startDate} onChange={set('startDate')} /></label>
        <label className="field"><span>To</span><input type="date" value={filters.endDate} onChange={set('endDate')} /></label>
        <label className="field"><span>Username</span><input value={filters.username} onChange={set('username')} placeholder="any" /></label>
        <label className="field">
          <span>Action</span>
          <select value={filters.action} onChange={set('action')}>
            <option value="">All actions</option>
            {ACTIONS.map((a) => <option key={a} value={a}>{a}</option>)}
          </select>
        </label>
      </div>
      <section className="card">
        <DataTable
          loading={loading}
          error={error}
          rows={data}
          empty="No audit entries for these filters"
          columns={[
            { key: 'occurredAt', label: 'Time', render: (r) => fmtDateTime(r.occurredAt) },
            { key: 'username', label: 'User', render: (r) => (
              <div><div className="strong">{r.username || 'anonymous'}</div><small className="muted">{r.role}</small></div>
            ) },
            { key: 'action', label: 'Action', render: (r) => <span className={`pill pill-${actionTone(r.action)}`}>{r.action}</span> },
            { key: 'target', label: 'Target', render: (r) => r.entityType
              ? `${r.entityType}${r.entityId ? ` #${r.entityId}` : ''}`
              : <code>{r.httpMethod} {r.path}</code> },
            { key: 'statusCode', label: 'Status', render: (r) => r.statusCode ?? '—' },
            { key: 'details', label: 'Details', className: 'details-cell', render: (r) => r.details
              ? <code className="details">{r.details}</code> : <span className="muted">{r.durationMs != null ? `${r.durationMs} ms · ${r.ipAddress}` : '—'}</span> },
          ]}
        />
      </section>
    </div>
  );
}

function actionTone(a) {
  if (a.includes('FAILED') || a.includes('FORBIDDEN') || a.includes('UNAUTHORIZED')) return 'off';
  if (a.startsWith('API_') || a.startsWith('LOGIN')) return 'done';
  return 'active';
}
