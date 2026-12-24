import { useState } from 'react';
import { api } from '../api';
import { clearReferenceCache, useAsync } from '../hooks';
import { CATEGORY_LABELS } from '../format';
import DataTable from '../components/DataTable';
import Modal from '../components/Modal';
import Icon from '../components/Icons';
import { Field, useForm } from '../components/Form';
import { useToast } from '../components/Toast';

export default function ReferenceData() {
  const [tab, setTab] = useState('bases');
  const [creating, setCreating] = useState(false);

  const bases = useAsync(() => api.get('/api/bases'), []);
  const equipment = useAsync(() => api.get('/api/equipment-types'), []);

  const handleSaved = () => {
    clearReferenceCache();
    setCreating(false);
    if (tab === 'bases') bases.reload();
    else equipment.reload();
  };

  return (
    <div className="page">
      <div className="page-actions">
        <p className="muted">Manage military bases and catalog of trackable equipment types.</p>
        <button className="btn btn-primary" onClick={() => setCreating(true)}>
          <Icon name="plus" /> {tab === 'bases' ? 'New base' : 'New equipment type'}
        </button>
      </div>

      <div className="tabs tabs-lg">
        <button className={`tab ${tab === 'bases' ? 'active' : ''}`} onClick={() => setTab('bases')}>
          Bases {bases.data && <span className="count">{bases.data.length}</span>}
        </button>
        <button className={`tab ${tab === 'equipment' ? 'active' : ''}`} onClick={() => setTab('equipment')}>
          Equipment Types {equipment.data && <span className="count">{equipment.data.length}</span>}
        </button>
      </div>

      {tab === 'bases' ? (
        <section className="card">
          <DataTable
            loading={bases.loading}
            error={bases.error}
            rows={bases.data}
            empty="No bases yet — click New base to add one"
            columns={[
              { key: 'code', label: 'Code', render: (r) => <span className="strong">{r.code}</span> },
              { key: 'name', label: 'Name' },
              { key: 'location', label: 'Location', render: (r) => r.location || <span className="muted">—</span> },
            ]}
          />
        </section>
      ) : (
        <section className="card">
          <DataTable
            loading={equipment.loading}
            error={equipment.error}
            rows={equipment.data}
            empty="No equipment types yet — click New equipment type to add one"
            columns={[
              { key: 'name', label: 'Name', render: (r) => <span className="strong">{r.name}</span> },
              {
                key: 'category',
                label: 'Category',
                render: (r) => <span className={`tag tag-${r.category.toLowerCase()}`}>{CATEGORY_LABELS[r.category]}</span>,
              },
              { key: 'unit', label: 'Unit' },
              { key: 'description', label: 'Description', render: (r) => r.description || <span className="muted">—</span> },
            ]}
          />
        </section>
      )}

      {creating && tab === 'bases' && (
        <BaseForm onClose={() => setCreating(false)} onSaved={handleSaved} />
      )}
      {creating && tab === 'equipment' && (
        <EquipmentTypeForm onClose={() => setCreating(false)} onSaved={handleSaved} />
      )}
    </div>
  );
}

function BaseForm({ onClose, onSaved }) {
  const toast = useToast();
  const { values, errors, submitting, set, submit } = useForm({
    code: '',
    name: '',
    location: '',
  });
  const [formError, setFormError] = useState('');

  return (
    <Modal title="New base" subtitle="Add a new military base or station." onClose={onClose}>
      <form
        className="form-grid"
        onSubmit={(e) => {
          e.preventDefault();
          setFormError('');
          submit(
            (v) =>
              api.post('/api/bases', {
                code: v.code.trim().toUpperCase(),
                name: v.name.trim(),
                location: v.location.trim() || null,
              }),
            {
              onSuccess: (b) => {
                toast(`Base ${b.name} (${b.code}) created`);
                onSaved();
              },
              onError: (err) => setFormError(err.message),
            },
          );
        }}
      >
        <Field label="Code" error={errors.code} hint="Short unique code, e.g. ALPHA">
          <input value={values.code} onChange={set('code')} required maxLength={20} autoFocus />
        </Field>
        <Field label="Base name" error={errors.name}>
          <input value={values.name} onChange={set('name')} required maxLength={120} />
        </Field>
        <Field label="Location" error={errors.location} wide>
          <input value={values.location} onChange={set('location')} maxLength={200} placeholder="e.g. Northern Sector" />
        </Field>
        {formError && <div className="alert alert-error field-wide">{formError}</div>}
        <div className="form-actions field-wide">
          <button type="button" className="btn btn-ghost" onClick={onClose}>Cancel</button>
          <button className="btn btn-primary" disabled={submitting}>
            {submitting ? <span className="spinner sm" /> : 'Create base'}
          </button>
        </div>
      </form>
    </Modal>
  );
}

function EquipmentTypeForm({ onClose, onSaved }) {
  const toast = useToast();
  const { values, errors, submitting, set, submit } = useForm({
    name: '',
    category: 'EQUIPMENT',
    unit: 'pcs',
    description: '',
  });
  const [formError, setFormError] = useState('');

  return (
    <Modal title="New equipment type" subtitle="Add a trackable item to the catalog." onClose={onClose}>
      <form
        className="form-grid"
        onSubmit={(e) => {
          e.preventDefault();
          setFormError('');
          submit(
            (v) =>
              api.post('/api/equipment-types', {
                name: v.name.trim(),
                category: v.category,
                unit: v.unit.trim() || 'unit',
                description: v.description.trim() || null,
              }),
            {
              onSuccess: (eq) => {
                toast(`Equipment type "${eq.name}" created`);
                onSaved();
              },
              onError: (err) => setFormError(err.message),
            },
          );
        }}
      >
        <Field label="Name" error={errors.name}>
          <input value={values.name} onChange={set('name')} required maxLength={120} autoFocus />
        </Field>
        <Field label="Category" error={errors.category}>
          <select value={values.category} onChange={set('category')}>
            {Object.entries(CATEGORY_LABELS).map(([k, v]) => <option key={k} value={k}>{v}</option>)}
          </select>
        </Field>
        <Field label="Unit" error={errors.unit} hint="e.g. pcs, rounds, vehicles" wide>
          <input value={values.unit} onChange={set('unit')} maxLength={30} />
        </Field>
        <Field label="Description" error={errors.description} wide>
          <textarea rows={2} value={values.description} onChange={set('description')} maxLength={500} />
        </Field>
        {formError && <div className="alert alert-error field-wide">{formError}</div>}
        <div className="form-actions field-wide">
          <button type="button" className="btn btn-ghost" onClick={onClose}>Cancel</button>
          <button className="btn btn-primary" disabled={submitting}>
            {submitting ? <span className="spinner sm" /> : 'Create equipment type'}
          </button>
        </div>
      </form>
    </Modal>
  );
}
