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

const STATUS_LABELS = {
  REQUESTED: 'Requested',
  APPROVED: 'Approved',
  RECEIVED: 'Received',
  REJECTED: 'Rejected',
  CANCELLED: 'Cancelled',
};

export default function Transfers() {
  const { user, isAdmin } = useAuth();
  const toast = useToast();
  const [filters, setFilters] = useState({
    startDate: daysAgo(90), endDate: isoDate(), baseId: '', equipmentTypeId: '', direction: 'ALL', status: '',
  });
  const [creating, setCreating] = useState(false);
  const [reasonAction, setReasonAction] = useState(null); // { transfer, type: 'reject' | 'cancel' }
  const { data, loading, error, reload } = useAsync(() => api.get('/api/transfers', filters), [filters]);
  const myBase = isAdmin ? Number(filters.baseId) || null : user.baseId;

  const canApprove = (r) =>
    r.status === 'REQUESTED' && (isAdmin || (user.role === 'BASE_COMMANDER' && r.fromBaseId === user.baseId));
  const canReceive = (r) =>
    r.status === 'APPROVED' && (isAdmin || r.toBaseId === user.baseId);
  const canCancel = (r) => {
    if (r.status === 'REQUESTED') {
      return isAdmin || r.createdBy === user.username || (user.role === 'BASE_COMMANDER' && r.fromBaseId === user.baseId);
    }
    if (r.status === 'APPROVED') {
      return isAdmin || (user.role === 'BASE_COMMANDER' && r.fromBaseId === user.baseId);
    }
    return false;
  };

  async function runAction(r, action, body, successMsg) {
    try {
      await api.post(`/api/transfers/${r.id}/${action}`, body);
      toast(successMsg);
      reload();
    } catch (err) {
      toast(err.message, 'error');
    }
  }

  return (
    <div className="page">
      <div className="page-actions">
        <p className="muted">Request, approve, and receive asset transfers between bases.</p>
        <button className="btn btn-primary" onClick={() => setCreating(true)}>
          <Icon name="plus" /> Request transfer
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
        <label className="field">
          <span>Status</span>
          <select value={filters.status} onChange={(e) => setFilters({ ...filters, status: e.target.value })}>
            <option value="">All statuses</option>
            {Object.entries(STATUS_LABELS).map(([k, v]) => <option key={k} value={k}>{v}</option>)}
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
            { key: 'status', label: 'Status', render: (r) => (
              <div>
                <span className={`pill pill-${r.status.toLowerCase()}`}>{STATUS_LABELS[r.status]}</span>
                {r.rejectionReason && <div className="muted" style={{ fontSize: 11.5, marginTop: 2 }}>{r.rejectionReason}</div>}
              </div>
            ) },
            { key: 'referenceNo', label: 'Ref', className: 'nowrap' },
            { key: 'createdAt', label: 'Logged', render: (r) => (
              <div><div>{fmtDateTime(r.createdAt)}</div><small className="muted">by {r.createdBy}</small></div>
            ) },
            { key: 'actions', label: '', render: (r) => (
              <div className="row-actions">
                {canApprove(r) && (
                  <>
                    <button
                      className="btn btn-sm btn-primary"
                      onClick={() => runAction(r, 'approve', { date: isoDate() }, `Approved transfer #${r.id}`)}
                    >
                      Approve
                    </button>
                    <button
                      className="btn btn-sm btn-ghost"
                      onClick={() => setReasonAction({ transfer: r, type: 'reject' })}
                    >
                      Reject
                    </button>
                  </>
                )}
                {canReceive(r) && (
                  <button
                    className="btn btn-sm btn-primary"
                    onClick={() => runAction(r, 'receive', { date: isoDate() }, `Marked transfer #${r.id} received`)}
                  >
                    Receive
                  </button>
                )}
                {canCancel(r) && (
                  <button
                    className="btn btn-sm btn-ghost"
                    onClick={() => setReasonAction({ transfer: r, type: 'cancel' })}
                  >
                    Cancel
                  </button>
                )}
              </div>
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

      {reasonAction && (
        <ReasonModal
          title={reasonAction.type === 'reject' ? 'Reject transfer' : 'Cancel transfer'}
          subtitle={`Transfer #${reasonAction.transfer.id}: ${reasonAction.transfer.quantity} × ${reasonAction.transfer.equipmentName}`}
          confirmLabel={reasonAction.type === 'reject' ? 'Reject transfer' : 'Cancel transfer'}
          onClose={() => setReasonAction(null)}
          onConfirm={async (reason) => {
            await runAction(
              reasonAction.transfer,
              reasonAction.type,
              { reason },
              reasonAction.type === 'reject'
                ? `Rejected transfer #${reasonAction.transfer.id}`
                : `Cancelled transfer #${reasonAction.transfer.id}`,
            );
            setReasonAction(null);
          }}
        />
      )}
    </div>
  );
}

function ReasonModal({ title, subtitle, confirmLabel, onClose, onConfirm }) {
  const [reason, setReason] = useState('');
  const [submitting, setSubmitting] = useState(false);

  return (
    <Modal title={title} subtitle={subtitle} onClose={onClose}>
      <form className="form-grid" onSubmit={async (e) => {
        e.preventDefault();
        setSubmitting(true);
        try {
          await onConfirm(reason);
        } finally {
          setSubmitting(false);
        }
      }}>
        <Field label="Reason (optional)" wide>
          <textarea rows={3} value={reason} onChange={(e) => setReason(e.target.value)} maxLength={300} autoFocus />
        </Field>
        <div className="form-actions field-wide">
          <button type="button" className="btn btn-ghost" onClick={onClose}>Back</button>
          <button className="btn btn-primary" disabled={submitting}>
            {submitting ? <span className="spinner sm" /> : confirmLabel}
          </button>
        </div>
      </form>
    </Modal>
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
          toast(`Requested transfer of ${t.quantity} × ${t.equipmentName}: ${t.fromBaseName} → ${t.toBaseName}`);
          onSaved();
        },
        onError: (err) => setFormError(err.message),
      },
    );
  };

  return (
    <Modal title="Request transfer" subtitle="Stock is deducted on approval and credited when received" onClose={onClose}>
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
        <Field label="Request date" error={errors.transferDate}>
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
            {submitting ? <span className="spinner sm" /> : 'Submit request'}
          </button>
        </div>
      </form>
    </Modal>
  );
}
