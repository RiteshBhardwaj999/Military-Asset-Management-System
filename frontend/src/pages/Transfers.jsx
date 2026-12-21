import { useState } from 'react';
import { api } from '../api';
import { useAuth } from '../auth';
import { useAsync, useAvailableStock, useReferenceData } from '../hooks';
import { CATEGORY_LABELS, daysAgo, fmtDate, fmtDateTime, fmtNum, isoDate } from '../format';
import Filters from '../components/Filters';
import DataTable from '../components/DataTable';
import Modal from '../components/Modal';
import Icon from '../components/Icons';
import { BaseSelect, EquipmentSelect, Field, StockHint, useForm } from '../components/Form';
import { useToast } from '../components/Toast';

export default function Transfers() {
  const { user, isAdmin } = useAuth();
  const [filters, setFilters] = useState({
    startDate: daysAgo(90), endDate: isoDate(), baseId: '', equipmentTypeId: '', direction: 'ALL',
  });
  const [creating, setCreating] = useState(false);
  const { data, loading, error, reload } = useAsync(() => api.get('/api/transfers', filters), [filters]);
  const myBase = isAdmin ? Number(filters.baseId) || null : user.baseId;

  return (
    <div className="page">
      <div className="page-actions">
        <p className="muted">Move assets between bases. Every transfer is time-stamped and kept in the history.</p>
        <button className="btn btn-primary" onClick={() => setCreating(true)}>
          <Icon name="plus" /> New transfer
        </button>
      </div>

      <Filters value={filters} onChange={setFilters}>
        <label className="field">
          <span>Direction</span>
          <select value={filters.direction} disabled={!myBase}
            onChange={(e) => setFilters({ ...filters, direction: e.target.value })}>
            <option value="ALL">In &amp; out</option>
            <option value="IN">Incoming</option>
            <option value="OUT">Outgoing</option>
          </select>
        </label>
      </Filters>

      <section className="card">
        <div className="card-head">
          <h2>Transfer history</h2>
          {data && <span className="muted">{data.length} transfers · {fmtNum(data.reduce((s, t) => s + t.quantity, 0))} items</span>}
        </div>
        <DataTable
          loading={loading}
          error={error}
          rows={data}
          empty="No transfers match these filters"
          columns={[
            { key: 'transferDate', label: 'Date', render: (r) => fmtDate(r.transferDate) },
            { key: 'direction', label: '', render: (r) => myBase && (
              r.toBaseId === myBase
                ? <span className="dir dir-in"><Icon name="arrowIn" size={14} /> In</span>
                : <span className="dir dir-out"><Icon name="arrowOut" size={14} /> Out</span>
            ) },
            { key: 'route', label: 'From → To', render: (r) => (
              <span className="route"><span>{r.fromBaseName}</span><Icon name="arrowOut" size={14} /><span>{r.toBaseName}</span></span>
            ) },
            { key: 'equipmentName', label: 'Equipment', render: (r) => (
              <div><div className="strong">{r.equipmentName}</div><span className={`tag tag-${r.category.toLowerCase()}`}>{CATEGORY_LABELS[r.category]}</span></div>
            ) },
            { key: 'quantity', label: 'Qty', align: 'right', render: (r) => `${fmtNum(r.quantity)} ${r.unit}` },
            { key: 'referenceNo', label: 'Ref', className: 'nowrap' },
            { key: 'createdAt', label: 'Logged', render: (r) => (
              <div><div>{fmtDateTime(r.createdAt)}</div><small className="muted">by {r.createdBy}</small></div>
            ) },
          ]}
        />
      </section>

      {creating && (
        <TransferForm
          onClose={() => setCreating(false)}
          onSaved={() => {
            setCreating(false);
            reload();
          }}
        />
      )}
    </div>
  );
}

function TransferForm({ onClose, onSaved }) {
  const { user, isAdmin } = useAuth();
  const toast = useToast();
  const { equipmentTypes } = useReferenceData();
  const { values, errors, submitting, set, submit } = useForm({
    fromBaseId: isAdmin ? '' : user.baseId,
    toBaseId: '',
    equipmentTypeId: '',
    quantity: '',
    transferDate: isoDate(),
    referenceNo: '',
    remarks: '',
  });
  const [formError, setFormError] = useState('');
  const available = useAvailableStock(values.fromBaseId, values.equipmentTypeId);
  const unit = equipmentTypes.find((e) => String(e.id) === String(values.equipmentTypeId))?.unit;

  const onSubmit = (e) => {
    e.preventDefault();
    setFormError('');
    submit(
      (v) => api.post('/api/transfers', {
        ...v,
        fromBaseId: Number(v.fromBaseId) || null,
        toBaseId: Number(v.toBaseId) || null,
        equipmentTypeId: Number(v.equipmentTypeId) || null,
        quantity: v.quantity === '' ? null : Number(v.quantity),
      }),
      {
        onSuccess: (t) => {
          toast(`Transferred ${t.quantity} × ${t.equipmentName}: ${t.fromBaseName} → ${t.toBaseName}`);
          onSaved();
        },
        onError: (err) => setFormError(err.message),
      },
    );
  };

  return (
    <Modal title="New transfer" subtitle="Stock leaves the source base and arrives at the destination" onClose={onClose}>
      <form className="form-grid" onSubmit={onSubmit}>
        <Field label="From base" error={errors.fromBaseId}>
          <BaseSelect value={values.fromBaseId} onChange={set('fromBaseId')} />
        </Field>
        <Field label="To base" error={errors.toBaseId}>
          <BaseSelect value={values.toBaseId} onChange={set('toBaseId')} exclude={values.fromBaseId} lockToOwn={false} />
        </Field>
        <Field label="Equipment" error={errors.equipmentTypeId} hint={<StockHint available={available} unit={unit} />}>
          <EquipmentSelect value={values.equipmentTypeId} onChange={set('equipmentTypeId')} />
        </Field>
        <Field label={`Quantity${unit ? ` (${unit})` : ''}`} error={errors.quantity}>
          <input type="number" min="1" max={available ?? undefined} value={values.quantity} onChange={set('quantity')} required />
        </Field>
        <Field label="Transfer date" error={errors.transferDate}>
          <input type="date" max={isoDate()} value={values.transferDate} onChange={set('transferDate')} required />
        </Field>
        <Field label="Reference no." error={errors.referenceNo}>
          <input value={values.referenceNo} onChange={set('referenceNo')} maxLength={60} />
        </Field>
        <Field label="Remarks" error={errors.remarks} wide>
          <textarea rows={2} value={values.remarks} onChange={set('remarks')} maxLength={500} />
        </Field>
        {formError && <div className="alert alert-error field-wide">{formError}</div>}
        <div className="form-actions field-wide">
          <button type="button" className="btn btn-ghost" onClick={onClose}>Cancel</button>
          <button className="btn btn-primary" disabled={submitting || available === 0}>
            {submitting ? <span className="spinner sm" /> : 'Confirm transfer'}
          </button>
        </div>
      </form>
    </Modal>
  );
}
