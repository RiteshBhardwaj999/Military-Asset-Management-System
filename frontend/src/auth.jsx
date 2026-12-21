import { createContext, useCallback, useContext, useEffect, useMemo, useState } from 'react';
import { api, setUnauthorizedHandler, tokenStore } from './api';

const AuthContext = createContext(null);

export const ROLE_LABELS = {
  ADMIN: 'Administrator',
  BASE_COMMANDER: 'Base Commander',
  LOGISTICS_OFFICER: 'Logistics Officer',
};

/** Which modules each role may open. Mirrors the backend RBAC rules (the backend is the real gate). */
export const PERMISSIONS = {
  dashboard: ['ADMIN', 'BASE_COMMANDER'],
  purchases: ['ADMIN', 'BASE_COMMANDER', 'LOGISTICS_OFFICER'],
  transfers: ['ADMIN', 'BASE_COMMANDER', 'LOGISTICS_OFFICER'],
  assignments: ['ADMIN', 'BASE_COMMANDER'],
  admin: ['ADMIN'],
};

export function AuthProvider({ children }) {
  const [user, setUser] = useState(null);
  const [loading, setLoading] = useState(Boolean(tokenStore.get()));

  const logout = useCallback(() => {
    tokenStore.clear();
    setUser(null);
  }, []);

  useEffect(() => {
    setUnauthorizedHandler(logout);
    if (!tokenStore.get()) return;
    api
      .get('/api/auth/me')
      .then(setUser)
      .catch(logout)
      .finally(() => setLoading(false));
  }, [logout]);

  const login = useCallback(async (username, password) => {
    const res = await api.post('/api/auth/login', { username, password });
    tokenStore.set(res.token);
    setUser(res.user);
    return res.user;
  }, []);

  const value = useMemo(
    () => ({
      user,
      loading,
      login,
      logout,
      can: (module) => Boolean(user && PERMISSIONS[module]?.includes(user.role)),
      isAdmin: user?.role === 'ADMIN',
    }),
    [user, loading, login, logout],
  );

  return <AuthContext.Provider value={value}>{children}</AuthContext.Provider>;
}

export const useAuth = () => useContext(AuthContext);

/** First page a role is allowed to see. */
export function homeFor(user) {
  if (!user) return '/login';
  return PERMISSIONS.dashboard.includes(user.role) ? '/dashboard' : '/purchases';
}
