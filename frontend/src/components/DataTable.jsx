/**
 * Responsive table: a normal table on wide screens, stacked "cards" on phones
 * (each cell carries its column label via data-label).
 * columns: [{ key, label, render?, align?, className? }]
 */
export default function DataTable({ columns, rows, loading, error, empty = 'No records found', rowKey = 'id' }) {
  if (error) return <div className="state state-error">{error.message || 'Failed to load data'}</div>;
  if (loading && !rows) return <div className="state"><span className="spinner" /> Loading…</div>;
  if (!rows || rows.length === 0) return <div className="state">{empty}</div>;

  return (
    <div className={`table-wrap ${loading ? 'is-loading' : ''}`}>
      <table className="table">
        <thead>
          <tr>
            {columns.map((c) => (
              <th key={c.key} className={c.align === 'right' ? 'num' : ''}>{c.label}</th>
            ))}
          </tr>
        </thead>
        <tbody>
          {rows.map((r) => (
            <tr key={r[rowKey]}>
              {columns.map((c) => (
                <td key={c.key} data-label={c.label} className={`${c.align === 'right' ? 'num' : ''} ${c.className || ''}`}>
                  {c.render ? c.render(r) : r[c.key] ?? '—'}
                </td>
              ))}
            </tr>
          ))}
        </tbody>
      </table>
    </div>
  );
}
