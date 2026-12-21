import { useState } from 'react';
import { api } from '../api';
import { ROLE_LABELS, useAuth } from '../auth';
import { useAsync } from '../hooks';
import { fmtDateTime } from '../format';
import DataTable from '../components/DataTable';
import Modal from '../components/Modal';
import Icon from '../components/Icons';
import { BaseSelect, Field, useForm } from '../components/Form';
import { useToast } from '../components/Toast';

export default function Users() {
  const { user: me } = useAuth();
  const toast = useToast();
  const [creating, setCreating] = useState(false);
  const { data, loading, error, reload } = useAsync(() => api.get('/api/users'), []);

  async function toggle(u) {
    try {
      await api.patch(`/api/users/${u.id}/status`, { active: !u.active });
      toast(`${u.username} ${u.active ? 'deactivated' : 'activated'}`);
      reload();
    } catch (err) {
      toast(err.message, 'error');
    }
  }

  return (
    <div className="page">
      <div className="page-actions">
        <p className="muted">Accounts and their role / base assignment.</p>
        <button className="btn btn-primary" onClick={() => setCreating(true)}><Icon name="plus" /> New user</button>
      </div>
      <section className="card">
        <DataTable
          loading={loading}
          error={error}
          rows={data}
          columns={[
            { key: 'username', label: 'Username', render: (r) => <span className="strong">{r.username}</span> },
            { key: 'fullName', label: 'Name' },
            { key: 'role', label: 'Role', render: (r) => <span className={`role-badge role-${r.role.toLowerCase()}`}>{ROLE_LABELS[r.role]}</span> },
            { key: 'baseName', label: 'Base', render: (r) => r.baseName || <span className="muted">All bases</span> },
            { key: 'active', label: 'Status', render: (r) => r.active
              ? <span className="pill pill-active">Active</span> : <span className="pill pill-off">Disabled</span> },
            { key: 'createdAt', label: 'Created', render: (r) => fmtDateTime(r.createdAt) },
            { key: 'actions', label: '', render: (r) => r.id !== me.id && (
              <button className="btn btn-sm btn-ghost" onClick={() => toggle(r)}>{r.active ? 'Deactivate' : 'Activate'}</button>
            ) },
          ]}
        />
      </section>
      {creating && <UserForm onClose={() => setCreating(false)} onSaved={() => { setCreating(false); reload(); }} />}
    </div>
  );
}

function UserForm({ onClose, onSaved }) {
  const toast = useToast();
  const { values, errors, submitting, set, submit } = useForm({
    username: '', fullName: '', password: '', role: 'BASE_COMMANDER', baseId: '',
  });
  const [formError, setFormError] = useState('');

  return (
    <Modal title="New user" onClose={onClose}>
      <form className="form-grid" onSubmit={(e) => {
        e.preventDefault();
        setFormError('');
        submit((v) => api.post('/api/users', { ...v, baseId: v.role === 'ADMIN' ? null : Number(v.baseId) || null }), {
          onSuccess: (u) => { toast(`User ${u.username} created`); onSaved(); },
          onError: (err) => setFormError(err.message),
        });
      }}>
        <Field label="Username" error={errors.username}>
          <input value={values.username} onChange={set('username')} required minLength={3} maxLength={60} />
        </Field>
        <Field label="Full name" error={errors.fullName}>
          <input value={values.fullName} onChange={set('fullName')} required maxLength={120} />
        </Field>
        <Field label="Password" error={errors.password} hint="At least 8 characters">
          <input type="password" value={values.password} onChange={set('password')} required minLength={8} autoComplete="new-password" />
        </Field>
        <Field label="Role" error={errors.role}>
          <select value={values.role} onChange={set('role')}>
            {Object.entries(ROLE_LABELS).map(([k, v]) => <option key={k} value={k}>{v}</option>)}
          </select>
        </Field>
        {values.role !== 'ADMIN' && (
          <Field label="Base" error={errors.baseId} wide>
            <BaseSelect value={values.baseId} onChange={set('baseId')} />
          </Field>
        )}
        {formError && <div className="alert alert-error field-wide">{formError}</div>}
        <div className="form-actions field-wide">
          <button type="button" className="btn btn-ghost" onClick={onClose}>Cancel</button>
          <button className="btn btn-primary" disabled={submitting}>Create user</button>
        </div>
      </form>
    </Modal>
  );
}
