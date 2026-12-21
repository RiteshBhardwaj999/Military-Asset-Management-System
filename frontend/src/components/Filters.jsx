import { useAuth } from '../auth';
import { useReferenceData } from '../hooks';
import { daysAgo, isoDate, monthStart } from '../format';

const PRESETS = [
  { label: 'MTD', range: () => [monthStart(), isoDate()] },
  { label: '30d', range: () => [daysAgo(30), isoDate()] },
  { label: '90d', range: () => [daysAgo(90), isoDate()] },
];

/**
 * Shared filter bar: date range, base (admins only — others are pinned to their base) and equipment type.
 * `value` = { startDate, endDate, baseId, equipmentTypeId }; extra controls can be passed as children.
 */
export default function Filters({ value, onChange, children, showPresets = true }) {
  const { isAdmin, user } = useAuth();
  const { bases, equipmentTypes } = useReferenceData();
  const set = (patch) => onChange({ ...value, ...patch });

  return (
    <div className="filters card">
      <label className="field">
        <span>From</span>
        <input type="date" value={value.startDate || ''} max={value.endDate || undefined}
          onChange={(e) => set({ startDate: e.target.value })} />
      </label>
      <label className="field">
        <span>To</span>
        <input type="date" value={value.endDate || ''} min={value.startDate || undefined}
          onChange={(e) => set({ endDate: e.target.value })} />
      </label>
      {showPresets && (
        <div className="field">
          <span>Quick range</span>
          <div className="segmented">
            {PRESETS.map((p) => {
              const [s, e] = p.range();
              const active = value.startDate === s && value.endDate === e;
              return (
                <button key={p.label} type="button" className={active ? 'active' : ''}
                  onClick={() => set({ startDate: s, endDate: e })}>
                  {p.label}
                </button>
              );
            })}
          </div>
        </div>
      )}
      <label className="field">
        <span>Base</span>
        {isAdmin ? (
          <select value={value.baseId || ''} onChange={(e) => set({ baseId: e.target.value })}>
            <option value="">All bases</option>
            {bases.map((b) => <option key={b.id} value={b.id}>{b.name}</option>)}
          </select>
        ) : (
          <input value={user.baseName || ''} disabled />
        )}
      </label>
      <label className="field">
        <span>Equipment type</span>
        <select value={value.equipmentTypeId || ''} onChange={(e) => set({ equipmentTypeId: e.target.value })}>
          <option value="">All equipment</option>
          {groupByCategory(equipmentTypes).map(([cat, items]) => (
            <optgroup key={cat} label={cat}>
              {items.map((t) => <option key={t.id} value={t.id}>{t.name}</option>)}
            </optgroup>
          ))}
        </select>
      </label>
      {children}
    </div>
  );
}

export function groupByCategory(types) {
  const groups = {};
  types.forEach((t) => {
    const k = t.category.charAt(0) + t.category.slice(1).toLowerCase();
    (groups[k] ||= []).push(t);
  });
  return Object.entries(groups);
}
