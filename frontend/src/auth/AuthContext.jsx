import React, { createContext, useCallback, useContext, useEffect, useMemo, useRef, useState } from 'react';
import { useLocation, useNavigate } from 'react-router-dom';
import { authApi, setAccessToken, setAuthFailureHandler } from '../api/client.js';

const AuthContext = createContext(null);

const PUBLIC_AUTH_PATHS = new Set(['/login', '/register']);

export function AuthProvider({ children }) {
  const [user, setUser] = useState(null);
  const [loading, setLoading] = useState(true);
  const navigate = useNavigate();
  const location = useLocation();
  const locationRef = useRef(location);
  const navigateRef = useRef(navigate);

  locationRef.current = location;
  navigateRef.current = navigate;

  const clearAuth = useCallback(() => {
    setAccessToken(null);
    setUser(null);
  }, []);

  useEffect(() => {
    setAuthFailureHandler(() => {
      clearAuth();
      const currentLoc = locationRef.current;
      if (!PUBLIC_AUTH_PATHS.has(currentLoc.pathname)) {
        navigateRef.current('/login', { replace: true, state: { from: currentLoc } });
      }
    });
    return () => setAuthFailureHandler(null);
  }, [clearAuth]);

  const hydrateUser = useCallback(async () => {
    const refreshed = await authApi.refresh();
    if (!refreshed?.accessToken) {
      clearAuth();
      return null;
    }
    try {
      const me = await authApi.me();
      setUser(me);
      return me;
    } catch {
      clearAuth();
      return null;
    }
  }, [clearAuth]);

  useEffect(() => {
    let active = true;
    (async () => {
      try {
        const refreshed = await authApi.refresh();
        if (!active) return;
        if (!refreshed?.accessToken) {
          setAccessToken(null);
          setUser(null);
          return;
        }
        try {
          const me = await authApi.me();
          if (!active) return;
          setUser(me);
        } catch {
          if (!active) return;
          setAccessToken(null);
          setUser(null);
        }
      } finally {
        if (active) setLoading(false);
      }
    })();
    return () => {
      active = false;
    };
  }, []);

  const login = useCallback(async (credentials) => {
    const data = await authApi.login(credentials);
    setAccessToken(data.accessToken);
    setUser(data.user);
    return data.user;
  }, []);

  const register = useCallback(async (payload) => {
    const data = await authApi.register(payload);
    setAccessToken(data.accessToken);
    setUser(data.user);
    return data.user;
  }, []);

  const logout = useCallback(async () => {
    try {
      await authApi.logout();
    } finally {
      clearAuth();
    }
  }, [clearAuth]);

  const logoutAll = useCallback(async () => {
    try {
      await authApi.logoutAll();
    } finally {
      clearAuth();
    }
  }, [clearAuth]);

  const roles = useMemo(() => (Array.isArray(user?.roles) ? user.roles : []), [user]);
  const isAuthenticated = Boolean(user);
  const hasRole = useCallback((role) => roles.includes(role), [roles]);

  const value = useMemo(
    () => ({
      user,
      roles,
      isAuthenticated,
      loading,
      login,
      register,
      logout,
      logoutAll,
      hasRole,
      refreshUser: hydrateUser,
    }),
    [user, roles, isAuthenticated, loading, login, register, logout, logoutAll, hasRole, hydrateUser]
  );

  return <AuthContext.Provider value={value}>{children}</AuthContext.Provider>;
}

export function useAuth() {
  const ctx = useContext(AuthContext);
  if (!ctx) {
    throw new Error('useAuth must be used inside AuthProvider');
  }
  return ctx;
}