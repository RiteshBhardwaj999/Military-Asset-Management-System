import { useState } from 'react';
import { useAuth } from '../auth';
import { useReferenceData } from '../hooks';
import { groupByCategory } from './Filters';
import { fmtNum } from '../format';

/** Labelled form control with inline error message. */
export function Field({ label, error, hint, children, wide }) {
  return (
    <label className={`field ${wide ? 'field-wide' : ''} ${error ? 'has-error' : ''}`}>
      <span>{label}</span>
      {children}
      {error ? <small className="error-text">{error}</small> : hint ? <small className="hint">{hint}</small> : null}
    </label>
  );
}

export function BaseSelect({ value, onChange, exclude, allowAll = false, placeholder = 'Select base', lockToOwn = true }) {
  const { bases } = useReferenceData();
  const { isAdmin, user } = useAuth();
  const locked = lockToOwn && !isAdmin;
  const list = bases.filter((b) => String(b.id) !== String(exclude ?? ''));
  return (
    <select value={locked ? user.baseId : value || ''} disabled={locked} onChange={(e) => onChange(e.target.value)}>
      {!locked && <option value="">{allowAll ? 'All bases' : placeholder}</option>}
      {list.map((b) => <option key={b.id} value={b.id}>{b.name} ({b.code})</option>)}
    </select>
  );
}

export function EquipmentSelect({ value, onChange }) {
  const { equipmentTypes } = useReferenceData();
  return (
    <select value={value || ''} onChange={(e) => onChange(e.target.value)}>
      <option value="">Select equipment</option>
      {groupByCategory(equipmentTypes).map(([cat, items]) => (
        <optgroup key={cat} label={cat}>
          {items.map((t) => <option key={t.id} value={t.id}>{t.name}</option>)}
        </optgroup>
      ))}
    </select>
  );
}

export function StockHint({ available, unit }) {
  if (available === null || available === undefined) return null;
  return (
    <span className={`stock-hint ${available === 0 ? 'zero' : ''}`}>
      Available: <strong>{fmtNum(available)}</strong> {unit || ''}
    </span>
  );
}

/** Small form-state helper: values, per-field errors from the API, and a submitting flag. */
export function useForm(initial) {
  const [values, setValues] = useState(initial);
  const [errors, setErrors] = useState({});
  const [submitting, setSubmitting] = useState(false);

  const set = (key) => (v) => {
    const value = v && v.target ? v.target.value : v;
    setValues((s) => ({ ...s, [key]: value }));
    setErrors((e) => ({ ...e, [key]: undefined }));
  };

  async function submit(action, { onSuccess, onError } = {}) {
    setSubmitting(true);
    setErrors({});
    try {
      const res = await action(values);
      onSuccess?.(res);
    } catch (err) {
      setErrors(err.fieldErrors || {});
      onError?.(err);
    } finally {
      setSubmitting(false);
    }
  }

  return { values, setValues, errors, submitting, set, submit, reset: () => setValues(initial) };
}
