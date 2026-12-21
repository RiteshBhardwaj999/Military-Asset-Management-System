import { useState } from 'react';
import { api } from '../api';
import { useAuth } from '../auth';
import { useAsync, useReferenceData } from '../hooks';
import { CATEGORY_LABELS, daysAgo, fmtDate, fmtDateTime, fmtMoney, fmtNum, isoDate } from '../format';
import Filters from '../components/Filters';
import DataTable from '../components/DataTable';
import Modal from '../components/Modal';
import Icon from '../components/Icons';
import { BaseSelect, EquipmentSelect, Field, useForm } from '../components/Form';
import { useToast } from '../components/Toast';

export default function Purchases() {
  const [filters, setFilters] = useState({ startDate: daysAgo(90), endDate: isoDate(), baseId: '', equipmentTypeId: '' });
  const [creating, setCreating] = useState(false);
  const { data, loading, error, reload } = useAsync(() => api.get('/api/purchases', filters), [filters]);
  const total = data?.reduce((s, p) => s + (p.totalCost || 0), 0);

  return (
    <div className="page">
      <div className="page-actions">
        <p className="muted">Record new acquisitions and review purchase history.</p>
        <button className="btn btn-primary" onClick={() => setCreating(true)}>
          <Icon name="plus" /> Record purchase
        </button>
      </div>

      <Filters value={filters} onChange={setFilters} />

      <section className="card">
        <div className="card-head">
          <h2>Purchase history</h2>
          {data && (
            <span className="muted">
              {data.length} records · {fmtNum(data.reduce((s, p) => s + p.quantity, 0))} items · {fmtMoney(total)}
            </span>
          )}
        </div>
        <DataTable
          loading={loading}
          error={error}
          rows={data}
          empty="No purchases match these filters"
          columns={[
            { key: 'purchaseDate', label: 'Date', render: (r) => fmtDate(r.purchaseDate) },
            { key: 'baseName', label: 'Base' },
            { key: 'equipmentName', label: 'Equipment', render: (r) => (
              <div><div className="strong">{r.equipmentName}</div><span className={`tag tag-${r.category.toLowerCase()}`}>{CATEGORY_LABELS[r.category]}</span></div>
            ) },
            { key: 'quantity', label: 'Qty', align: 'right', render: (r) => `${fmtNum(r.quantity)} ${r.unit}` },
            { key: 'unitCost', label: 'Unit cost', align: 'right', render: (r) => fmtMoney(r.unitCost) },
            { key: 'totalCost', label: 'Total', align: 'right', render: (r) => fmtMoney(r.totalCost) },
            { key: 'supplier', label: 'Supplier' },
            { key: 'referenceNo', label: 'Ref', className: 'nowrap' },
            { key: 'createdBy', label: 'Recorded by', render: (r) => (
              <div><div>{r.createdBy}</div><small className="muted">{fmtDateTime(r.createdAt)}</small></div>
            ) },
          ]}
        />
      </section>

      {creating && (
        <PurchaseForm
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

function PurchaseForm({ onClose, onSaved }) {
  const { user, isAdmin } = useAuth();
  const toast = useToast();
  const { equipmentTypes } = useReferenceData();
  const { values, errors, submitting, set, submit } = useForm({
    baseId: isAdmin ? '' : user.baseId,
    equipmentTypeId: '',
    quantity: '',
    unitCost: '',
    supplier: '',
    referenceNo: '',
    purchaseDate: isoDate(),
    remarks: '',
  });
  const [formError, setFormError] = useState('');
  const unit = equipmentTypes.find((e) => String(e.id) === String(values.equipmentTypeId))?.unit;

  const onSubmit = (e) => {
    e.preventDefault();
    setFormError('');
    submit(
      (v) => api.post('/api/purchases', {
        ...v,
        baseId: Number(v.baseId) || null,
        equipmentTypeId: Number(v.equipmentTypeId) || null,
        quantity: v.quantity === '' ? null : Number(v.quantity),
        unitCost: v.unitCost === '' ? null : Number(v.unitCost),
      }),
      {
        onSuccess: (p) => {
          toast(`Purchase recorded: ${p.quantity} × ${p.equipmentName} for ${p.baseName}`);
          onSaved();
        },
        onError: (err) => setFormError(err.message),
      },
    );
  };

  return (
    <Modal title="Record purchase" subtitle="Adds stock to the selected base" onClose={onClose}>
      <form className="form-grid" onSubmit={onSubmit}>
        <Field label="Base" error={errors.baseId}>
          <BaseSelect value={values.baseId} onChange={set('baseId')} />
        </Field>
        <Field label="Equipment" error={errors.equipmentTypeId}>
          <EquipmentSelect value={values.equipmentTypeId} onChange={set('equipmentTypeId')} />
        </Field>
        <Field label={`Quantity${unit ? ` (${unit})` : ''}`} error={errors.quantity}>
          <input type="number" min="1" value={values.quantity} onChange={set('quantity')} required />
        </Field>
        <Field label="Unit cost (optional)" error={errors.unitCost}>
          <input type="number" min="0" step="0.01" value={values.unitCost} onChange={set('unitCost')} />
        </Field>
        <Field label="Purchase date" error={errors.purchaseDate}>
          <input type="date" max={isoDate()} value={values.purchaseDate} onChange={set('purchaseDate')} required />
        </Field>
        <Field label="Reference / PO no." error={errors.referenceNo}>
          <input value={values.referenceNo} onChange={set('referenceNo')} maxLength={60} />
        </Field>
        <Field label="Supplier" error={errors.supplier} wide>
          <input value={values.supplier} onChange={set('supplier')} maxLength={150} />
        </Field>
        <Field label="Remarks" error={errors.remarks} wide>
          <textarea rows={2} value={values.remarks} onChange={set('remarks')} maxLength={500} />
        </Field>
        {formError && <div className="alert alert-error field-wide">{formError}</div>}
        <div className="form-actions field-wide">
          <button type="button" className="btn btn-ghost" onClick={onClose}>Cancel</button>
          <button className="btn btn-primary" disabled={submitting}>
            {submitting ? <span className="spinner sm" /> : 'Save purchase'}
          </button>
        </div>
      </form>
    </Modal>
  );
}
