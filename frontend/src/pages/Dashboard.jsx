import { useState } from 'react';
import { api } from '../api';
import { useAsync } from '../hooks';
import { CATEGORY_LABELS, fmtDate, fmtNum, isoDate, monthStart } from '../format';
import Filters from '../components/Filters';
import Modal from '../components/Modal';
import DataTable from '../components/DataTable';
import Icon from '../components/Icons';

export default function Dashboard() {
  const [filters, setFilters] = useState({ startDate: monthStart(), endDate: isoDate(), baseId: '', equipmentTypeId: '' });
  const [showNet, setShowNet] = useState(false);
  const { data, loading, error, reload } = useAsync(() => api.get('/api/dashboard/summary', filters), [filters]);
  const t = data?.totals;

  return (
    <div className="page">
      <Filters value={filters} onChange={setFilters}>
        <button className="btn btn-ghost align-end" onClick={reload} title="Refresh">
          <Icon name="refresh" /> Refresh
        </button>
      </Filters>

      {error && <div className="alert alert-error">{error.message}</div>}

      <div className={`kpis ${loading ? 'is-loading' : ''}`}>
        <Kpi label="Opening Balance" value={t?.openingBalance} hint={data && `as of ${fmtDate(data.startDate)}`} />
        <Kpi
          label="Net Movement"
          value={t?.netMovement}
          signed
          tone="accent"
          hint="Purchases + Transfer In − Transfer Out"
          onClick={() => setShowNet(true)}
          action="View breakdown"
        />
        <Kpi label="Assigned" value={t?.assigned} hint={t ? `${fmtNum(t.returned)} returned in period` : ''} />
        <Kpi label="Expended" value={t?.expended} tone="warn" hint="Consumed or written off" />
        <Kpi label="Closing Balance" value={t?.closingBalance} tone="strong" hint={data && `as of ${fmtDate(data.endDate)}`} />
      </div>

      {t && (
        <div className="card flow">
          <FlowItem label="Opening" value={t.openingBalance} />
          <FlowItem op="+" label="Purchases" value={t.purchases} />
          <FlowItem op="+" label="Transfer in" value={t.transferIn} />
          <FlowItem op="−" label="Transfer out" value={t.transferOut} />
          <FlowItem op="−" label="Assigned" value={t.assigned} />
          <FlowItem op="+" label="Returned" value={t.returned} />
          <FlowItem op="−" label="Expended" value={t.expended} />
          <FlowItem op="=" label="Closing" value={t.closingBalance} strong />
        </div>
      )}

      <section className="card">
        <div className="card-head">
          <h2>Balance by equipment type</h2>
          <span className="muted">{data ? `${fmtDate(data.startDate)} – ${fmtDate(data.endDate)}` : ''}</span>
        </div>
        <DataTable
          loading={loading}
          rows={data?.breakdown}
          rowKey="equipmentTypeId"
          empty="No stock or movements for the selected filters"
          columns={[
            { key: 'equipmentName', label: 'Equipment', render: (r) => (
              <div><div className="strong">{r.equipmentName}</div><span className={`tag tag-${r.category.toLowerCase()}`}>{CATEGORY_LABELS[r.category]}</span></div>
            ) },
            { key: 'opening', label: 'Opening', align: 'right', render: (r) => fmtNum(r.figures.openingBalance) },
            { key: 'purchases', label: 'Purchased', align: 'right', render: (r) => fmtNum(r.figures.purchases) },
            { key: 'in', label: 'Transfer in', align: 'right', render: (r) => fmtNum(r.figures.transferIn) },
            { key: 'out', label: 'Transfer out', align: 'right', render: (r) => fmtNum(r.figures.transferOut) },
            { key: 'net', label: 'Net movement', align: 'right', render: (r) => <Signed n={r.figures.netMovement} /> },
            { key: 'assigned', label: 'Assigned', align: 'right', render: (r) => fmtNum(r.figures.assigned) },
            { key: 'expended', label: 'Expended', align: 'right', render: (r) => fmtNum(r.figures.expended) },
            { key: 'closing', label: 'Closing', align: 'right', render: (r) => <strong>{fmtNum(r.figures.closingBalance)}</strong> },
            { key: 'unit', label: 'Unit', render: (r) => <span className="muted">{r.unit}</span> },
          ]}
        />
      </section>

      {showNet && <NetMovementModal filters={filters} onClose={() => setShowNet(false)} />}
    </div>
  );
}

function Kpi({ label, value, hint, tone = '', onClick, action, signed }) {
  const Tag = onClick ? 'button' : 'div';
  return (
    <Tag className={`kpi card kpi-${tone} ${onClick ? 'clickable' : ''}`} onClick={onClick}>
      <div className="kpi-label">{label}</div>
      <div className="kpi-value">{value === undefined ? '—' : signed ? <Signed n={value} /> : fmtNum(value)}</div>
      <div className="kpi-hint">{hint}</div>
      {action && <div className="kpi-action">{action} <Icon name="chevron" size={14} /></div>}
    </Tag>
  );
}

function FlowItem({ op, label, value, strong }) {
  return (
    <div className={`flow-item ${strong ? 'strong' : ''}`}>
      {op && <span className="flow-op">{op}</span>}
      <div>
        <div className="flow-value">{fmtNum(value)}</div>
        <div className="flow-label">{label}</div>
      </div>
    </div>
  );
}

export function Signed({ n }) {
  if (n === null || n === undefined) return '—';
  const cls = n > 0 ? 'pos' : n < 0 ? 'neg' : '';
  return <span className={`signed ${cls}`}>{n > 0 ? '+' : ''}{fmtNum(n)}</span>;
}

function NetMovementModal({ filters, onClose }) {
  const [tab, setTab] = useState('purchases');
  const { data, loading, error } = useAsync(() => api.get('/api/dashboard/net-movement', filters), [filters]);

  const tabs = [
    { id: 'purchases', label: 'Purchases', total: data?.purchasesTotal, rows: data?.purchases },
    { id: 'in', label: 'Transfer In', total: data?.transferInTotal, rows: data?.transfersIn },
    { id: 'out', label: 'Transfer Out', total: data?.transferOutTotal, rows: data?.transfersOut },
  ];
  const active = tabs.find((x) => x.id === tab);

  const purchaseCols = [
    { key: 'purchaseDate', label: 'Date', render: (r) => fmtDate(r.purchaseDate) },
    { key: 'baseName', label: 'Base' },
    { key: 'equipmentName', label: 'Equipment' },
    { key: 'quantity', label: 'Qty', align: 'right', render: (r) => fmtNum(r.quantity) },
    { key: 'supplier', label: 'Supplier' },
    { key: 'referenceNo', label: 'Ref', className: 'nowrap' },
  ];
  const transferCols = [
    { key: 'transferDate', label: 'Date', render: (r) => fmtDate(r.transferDate) },
    { key: 'route', label: 'Route', render: (r) => `${r.fromBaseName} → ${r.toBaseName}` },
    { key: 'equipmentName', label: 'Equipment' },
    { key: 'quantity', label: 'Qty', align: 'right', render: (r) => fmtNum(r.quantity) },
    { key: 'referenceNo', label: 'Ref', className: 'nowrap' },
  ];

  return (
    <Modal
      wide
      title="Net Movement breakdown"
      subtitle={data ? `${fmtDate(data.startDate)} – ${fmtDate(data.endDate)}` : 'Loading…'}
      onClose={onClose}
    >
      {error && <div className="alert alert-error">{error.message}</div>}
      <div className="net-summary">
        <div><span>Purchases</span><strong className="pos">+{fmtNum(data?.purchasesTotal ?? 0)}</strong></div>
        <div><span>Transfer In</span><strong className="pos">+{fmtNum(data?.transferInTotal ?? 0)}</strong></div>
        <div><span>Transfer Out</span><strong className="neg">−{fmtNum(data?.transferOutTotal ?? 0)}</strong></div>
        <div className="eq"><span>Net Movement</span><strong><Signed n={data?.netMovement ?? 0} /></strong></div>
      </div>
      <div className="tabs">
        {tabs.map((x) => (
          <button key={x.id} className={`tab ${tab === x.id ? 'active' : ''}`} onClick={() => setTab(x.id)}>
            {x.label} <span className="count">{x.rows?.length ?? 0}</span>
          </button>
        ))}
      </div>
      <DataTable
        loading={loading}
        rows={active.rows}
        columns={tab === 'purchases' ? purchaseCols : transferCols}
        empty={`No ${active.label.toLowerCase()} in this period`}
      />
    </Modal>
  );
}
