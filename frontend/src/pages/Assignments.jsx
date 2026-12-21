import { useState } from 'react';
import { api } from '../api';
import { useAuth } from '../auth';
import { useAsync, useAvailableStock, useReferenceData } from '../hooks';
import { CATEGORY_LABELS, daysAgo, fmtDate, fmtNum, isoDate } from '../format';
import Filters from '../components/Filters';
import DataTable from '../components/DataTable';
import Modal from '../components/Modal';
import Icon from '../components/Icons';
import { BaseSelect, EquipmentSelect, Field, StockHint, useForm } from '../components/Form';
import { useToast } from '../components/Toast';

export default function Assignments() {
  const [tab, setTab] = useState('assignments');
  const [filters, setFilters] = useState({
    startDate: daysAgo(90), endDate: isoDate(), baseId: '', equipmentTypeId: '', status: '',
  });

  return (
    <div className="page">
      <div className="tabs tabs-lg">
        <button className={`tab ${tab === 'assignments' ? 'active' : ''}`} onClick={() => setTab('assignments')}>
          Assignments
        </button>
        <button className={`tab ${tab === 'expenditures' ? 'active' : ''}`} onClick={() => setTab('expenditures')}>
          Expenditures
        </button>
      </div>
      {tab === 'assignments'
        ? <AssignmentsTab filters={filters} setFilters={setFilters} />
        : <ExpendituresTab filters={filters} setFilters={setFilters} />}
    </div>
  );
}

const equipmentCell = (r) => (
  <div><div className="strong">{r.equipmentName}</div><span className={`tag tag-${r.category.toLowerCase()}`}>{CATEGORY_LABELS[r.category]}</span></div>
);

// ------------------------------------------------------------------ assignments

function AssignmentsTab({ filters, setFilters }) {
  const [creating, setCreating] = useState(false);
  const [returning, setReturning] = useState(null);
  const { data, loading, error, reload } = useAsync(() => api.get('/api/assignments', filters), [filters]);
  const active = data?.filter((a) => a.status === 'ACTIVE').reduce((s, a) => s + a.quantity, 0);

  return (
    <>
      <div className="page-actions">
        <p className="muted">Issue assets to personnel and record their return.</p>
        <button className="btn btn-primary" onClick={() => setCreating(true)}>
          <Icon name="plus" /> Assign assets
        </button>
      </div>
      <Filters value={filters} onChange={setFilters}>
        <label className="field">
          <span>Status</span>
          <select value={filters.status} onChange={(e) => setFilters({ ...filters, status: e.target.value })}>
            <option value="">Any</option>
            <option value="ACTIVE">Active</option>
            <option value="RETURNED">Returned</option>
          </select>
        </label>
      </Filters>
      <section className="card">
        <div className="card-head">
          <h2>Assignment register</h2>
          {data && <span className="muted">{data.length} records · {fmtNum(active)} items currently issued</span>}
        </div>
        <DataTable
          loading={loading}
          error={error}
          rows={data}
          empty="No assignments match these filters"
          columns={[
            { key: 'assignedDate', label: 'Assigned', render: (r) => fmtDate(r.assignedDate) },
            { key: 'personnel', label: 'Personnel', render: (r) => (
              <div><div className="strong">{r.personnelName}</div><small className="muted">{r.personnelId}{r.unitName ? ` · ${r.unitName}` : ''}</small></div>
            ) },
            { key: 'baseName', label: 'Base' },
            { key: 'equipmentName', label: 'Equipment', render: equipmentCell },
            { key: 'quantity', label: 'Qty', align: 'right', render: (r) => `${fmtNum(r.quantity)} ${r.unit}` },
            { key: 'status', label: 'Status', render: (r) => r.status === 'ACTIVE'
              ? <span className="pill pill-active">Active</span>
              : <span className="pill pill-done">Returned {fmtDate(r.returnedDate)}</span> },
            { key: 'actions', label: '', render: (r) => r.status === 'ACTIVE' && (
              <button className="btn btn-sm btn-ghost" onClick={() => setReturning(r)}>Mark returned</button>
            ) },
          ]}
        />
      </section>
      {creating && <AssignForm onClose={() => setCreating(false)} onSaved={() => { setCreating(false); reload(); }} />}
      {returning && <ReturnForm assignment={returning} onClose={() => setReturning(null)} onSaved={() => { setReturning(null); reload(); }} />}
    </>
  );
}

function AssignForm({ onClose, onSaved }) {
  const { user, isAdmin } = useAuth();
  const toast = useToast();
  const { equipmentTypes } = useReferenceData();
  const { values, errors, submitting, set, submit } = useForm({
    baseId: isAdmin ? '' : user.baseId, equipmentTypeId: '', quantity: '', personnelName: '',
    personnelId: '', unitName: '', assignedDate: isoDate(), remarks: '',
  });
  const [formError, setFormError] = useState('');
  const available = useAvailableStock(values.baseId, values.equipmentTypeId);
  const unit = equipmentTypes.find((e) => String(e.id) === String(values.equipmentTypeId))?.unit;

  const onSubmit = (e) => {
    e.preventDefault();
    setFormError('');
    submit(
      (v) => api.post('/api/assignments', {
        ...v,
        baseId: Number(v.baseId) || null,
        equipmentTypeId: Number(v.equipmentTypeId) || null,
        quantity: v.quantity === '' ? null : Number(v.quantity),
      }),
      {
        onSuccess: (a) => { toast(`Assigned ${a.quantity} × ${a.equipmentName} to ${a.personnelName}`); onSaved(); },
        onError: (err) => setFormError(err.message),
      },
    );
  };

  return (
    <Modal title="Assign assets" subtitle="Issued items leave the base's available stock until returned" onClose={onClose}>
      <form className="form-grid" onSubmit={onSubmit}>
        <Field label="Base" error={errors.baseId}><BaseSelect value={values.baseId} onChange={set('baseId')} /></Field>
        <Field label="Equipment" error={errors.equipmentTypeId} hint={<StockHint available={available} unit={unit} />}>
          <EquipmentSelect value={values.equipmentTypeId} onChange={set('equipmentTypeId')} />
        </Field>
        <Field label="Personnel name" error={errors.personnelName}>
          <input value={values.personnelName} onChange={set('personnelName')} maxLength={120} required />
        </Field>
        <Field label="Service number" error={errors.personnelId}>
          <input value={values.personnelId} onChange={set('personnelId')} maxLength={40} required />
        </Field>
        <Field label="Unit (optional)" error={errors.unitName}>
          <input value={values.unitName} onChange={set('unitName')} maxLength={120} />
        </Field>
        <Field label={`Quantity${unit ? ` (${unit})` : ''}`} error={errors.quantity}>
          <input type="number" min="1" max={available ?? undefined} value={values.quantity} onChange={set('quantity')} required />
        </Field>
        <Field label="Assigned date" error={errors.assignedDate}>
          <input type="date" max={isoDate()} value={values.assignedDate} onChange={set('assignedDate')} required />
        </Field>
        <Field label="Remarks" error={errors.remarks} wide>
          <textarea rows={2} value={values.remarks} onChange={set('remarks')} maxLength={500} />
        </Field>
        {formError && <div className="alert alert-error field-wide">{formError}</div>}
        <div className="form-actions field-wide">
          <button type="button" className="btn btn-ghost" onClick={onClose}>Cancel</button>
          <button className="btn btn-primary" disabled={submitting || available === 0}>
            {submitting ? <span className="spinner sm" /> : 'Assign'}
          </button>
        </div>
      </form>
    </Modal>
  );
}

function ReturnForm({ assignment, onClose, onSaved }) {
  const toast = useToast();
  const { values, errors, submitting, set, submit } = useForm({ returnedDate: isoDate() });
  const [formError, setFormError] = useState('');
  return (
    <Modal title="Mark as returned"
      subtitle={`${assignment.quantity} × ${assignment.equipmentName} from ${assignment.personnelName}`} onClose={onClose}>
      <form className="form-grid" onSubmit={(e) => {
        e.preventDefault();
        submit((v) => api.post(`/api/assignments/${assignment.id}/return`, v), {
          onSuccess: () => { toast('Assignment marked as returned'); onSaved(); },
          onError: (err) => setFormError(err.message),
        });
      }}>
        <Field label="Returned date" error={errors.returnedDate} wide>
          <input type="date" min={assignment.assignedDate} max={isoDate()} value={values.returnedDate}
            onChange={set('returnedDate')} required />
        </Field>
        {formError && <div className="alert alert-error field-wide">{formError}</div>}
        <div className="form-actions field-wide">
          <button type="button" className="btn btn-ghost" onClick={onClose}>Cancel</button>
          <button className="btn btn-primary" disabled={submitting}>Confirm return</button>
        </div>
      </form>
    </Modal>
  );
}

// ------------------------------------------------------------------ expenditures

function ExpendituresTab({ filters, setFilters }) {
  const [creating, setCreating] = useState(false);
  const { data, loading, error, reload } = useAsync(() => api.get('/api/expenditures', filters), [filters]);

  return (
    <>
      <div className="page-actions">
        <p className="muted">Record assets consumed (e.g. ammunition fired) or written off.</p>
        <button className="btn btn-primary" onClick={() => setCreating(true)}>
          <Icon name="plus" /> Record expenditure
        </button>
      </div>
      <Filters value={filters} onChange={setFilters} />
      <section className="card">
        <div className="card-head">
          <h2>Expenditure log</h2>
          {data && <span className="muted">{data.length} records · {fmtNum(data.reduce((s, x) => s + x.quantity, 0))} items</span>}
        </div>
        <DataTable
          loading={loading}
          error={error}
          rows={data}
          empty="No expenditures match these filters"
          columns={[
            { key: 'expendedDate', label: 'Date', render: (r) => fmtDate(r.expendedDate) },
            { key: 'baseName', label: 'Base' },
            { key: 'equipmentName', label: 'Equipment', render: equipmentCell },
            { key: 'quantity', label: 'Qty', align: 'right', render: (r) => `${fmtNum(r.quantity)} ${r.unit}` },
            { key: 'reason', label: 'Reason' },
            { key: 'createdBy', label: 'Recorded by' },
          ]}
        />
      </section>
      {creating && <ExpendForm onClose={() => setCreating(false)} onSaved={() => { setCreating(false); reload(); }} />}
    </>
  );
}

function ExpendForm({ onClose, onSaved }) {
  const { user, isAdmin } = useAuth();
  const toast = useToast();
  const { equipmentTypes } = useReferenceData();
  const { values, errors, submitting, set, submit } = useForm({
    baseId: isAdmin ? '' : user.baseId, equipmentTypeId: '', quantity: '', expendedDate: isoDate(), reason: '', remarks: '',
  });
  const [formError, setFormError] = useState('');
  const available = useAvailableStock(values.baseId, values.equipmentTypeId);
  const unit = equipmentTypes.find((e) => String(e.id) === String(values.equipmentTypeId))?.unit;

  const onSubmit = (e) => {
    e.preventDefault();
    setFormError('');
    submit(
      (v) => api.post('/api/expenditures', {
        ...v,
        baseId: Number(v.baseId) || null,
        equipmentTypeId: Number(v.equipmentTypeId) || null,
        quantity: v.quantity === '' ? null : Number(v.quantity),
      }),
      {
        onSuccess: (x) => { toast(`Recorded expenditure of ${x.quantity} × ${x.equipmentName}`); onSaved(); },
        onError: (err) => setFormError(err.message),
      },
    );
  };

  return (
    <Modal title="Record expenditure" subtitle="Permanently removes stock from the base" onClose={onClose}>
      <form className="form-grid" onSubmit={onSubmit}>
        <Field label="Base" error={errors.baseId}><BaseSelect value={values.baseId} onChange={set('baseId')} /></Field>
        <Field label="Equipment" error={errors.equipmentTypeId} hint={<StockHint available={available} unit={unit} />}>
          <EquipmentSelect value={values.equipmentTypeId} onChange={set('equipmentTypeId')} />
        </Field>
        <Field label={`Quantity${unit ? ` (${unit})` : ''}`} error={errors.quantity}>
          <input type="number" min="1" max={available ?? undefined} value={values.quantity} onChange={set('quantity')} required />
        </Field>
        <Field label="Date" error={errors.expendedDate}>
          <input type="date" max={isoDate()} value={values.expendedDate} onChange={set('expendedDate')} required />
        </Field>
        <Field label="Reason" error={errors.reason} wide>
          <input value={values.reason} onChange={set('reason')} maxLength={200} required
            placeholder="e.g. Live-fire training exercise" />
        </Field>
        <Field label="Remarks" error={errors.remarks} wide>
          <textarea rows={2} value={values.remarks} onChange={set('remarks')} maxLength={500} />
        </Field>
        {formError && <div className="alert alert-error field-wide">{formError}</div>}
        <div className="form-actions field-wide">
          <button type="button" className="btn btn-ghost" onClick={onClose}>Cancel</button>
          <button className="btn btn-primary" disabled={submitting || available === 0}>
            {submitting ? <span className="spinner sm" /> : 'Record'}
          </button>
        </div>
      </form>
    </Modal>
  );
}
