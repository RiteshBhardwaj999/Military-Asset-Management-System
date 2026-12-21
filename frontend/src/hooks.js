import { useCallback, useEffect, useRef, useState } from 'react';
import { api } from './api';

let referenceCache = null;

/** Bases and equipment types, loaded once per session. */
export function useReferenceData() {
  const [data, setData] = useState(referenceCache || { bases: [], equipmentTypes: [], loaded: false });

  useEffect(() => {
    if (referenceCache) return;
    let alive = true;
    Promise.all([api.get('/api/bases'), api.get('/api/equipment-types')])
      .then(([bases, equipmentTypes]) => {
        referenceCache = { bases, equipmentTypes, loaded: true };
        if (alive) setData(referenceCache);
      })
      .catch(() => alive && setData((d) => ({ ...d, loaded: true })));
    return () => {
      alive = false;
    };
  }, []);

  return data;
}

export const clearReferenceCache = () => {
  referenceCache = null;
};

/** Runs an async loader whenever its dependencies change; exposes data, loading, error and reload(). */
export function useAsync(loader, deps) {
  const [state, setState] = useState({ data: null, loading: true, error: null });
  const seq = useRef(0);

  // eslint-disable-next-line react-hooks/exhaustive-deps
  const run = useCallback(loader, deps);

  const reload = useCallback(() => {
    const id = ++seq.current;
    setState((s) => ({ ...s, loading: true, error: null }));
    run()
      .then((data) => id === seq.current && setState({ data, loading: false, error: null }))
      .catch((error) => id === seq.current && setState((s) => ({ ...s, loading: false, error })));
  }, [run]);

  useEffect(() => {
    reload();
  }, [reload]);

  return { ...state, reload };
}

/** Live "available stock" lookup for forms. */
export function useAvailableStock(baseId, equipmentTypeId, refreshKey) {
  const [available, setAvailable] = useState(null);
  useEffect(() => {
    if (!baseId || !equipmentTypeId) {
      setAvailable(null);
      return;
    }
    let alive = true;
    api
      .get('/api/stock', { baseId, equipmentTypeId })
      .then((r) => alive && setAvailable(r.available))
      .catch(() => alive && setAvailable(null));
    return () => {
      alive = false;
    };
  }, [baseId, equipmentTypeId, refreshKey]);
  return available;
}
