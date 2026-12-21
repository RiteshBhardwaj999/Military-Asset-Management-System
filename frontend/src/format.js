const nf = new Intl.NumberFormat();
const money = new Intl.NumberFormat(undefined, { style: 'currency', currency: 'USD', maximumFractionDigits: 2 });

export const fmtNum = (n) => (n === null || n === undefined ? '—' : nf.format(n));
export const fmtMoney = (n) => (n === null || n === undefined ? '—' : money.format(n));

export function fmtDate(iso) {
  if (!iso) return '—';
  const [y, m, d] = iso.split('-').map(Number);
  return new Date(y, m - 1, d).toLocaleDateString(undefined, { day: '2-digit', month: 'short', year: 'numeric' });
}

export function fmtDateTime(iso) {
  if (!iso) return '—';
  return new Date(iso).toLocaleString(undefined, {
    day: '2-digit',
    month: 'short',
    year: 'numeric',
    hour: '2-digit',
    minute: '2-digit',
  });
}

/** Local date as YYYY-MM-DD (not UTC, so "today" matches the user's calendar). */
export function isoDate(d = new Date()) {
  const off = d.getTimezoneOffset();
  return new Date(d.getTime() - off * 60000).toISOString().slice(0, 10);
}

export function monthStart() {
  const d = new Date();
  return isoDate(new Date(d.getFullYear(), d.getMonth(), 1));
}

export function daysAgo(n) {
  const d = new Date();
  d.setDate(d.getDate() - n);
  return isoDate(d);
}

export const CATEGORY_LABELS = {
  WEAPON: 'Weapon',
  VEHICLE: 'Vehicle',
  AMMUNITION: 'Ammunition',
  EQUIPMENT: 'Equipment',
};
