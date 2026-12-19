import React, { createContext, useContext, useEffect, useMemo, useState } from 'react';
import { authApi, setAccessToken } from '../api/client.js';

const AuthContext = createContext(null);

export function AuthProvider({ children }) {
  const [user, setUser] = useState(null);
  const [loading, setLoading] = useState(true);

  useEffect(() => {
    let active = true;
    (async () => {
      const refreshed = await authApi.refresh();
      if (!active) return;
      if (refreshed?.user) {
        setUser(refreshed.user);
      } else {
        setUser(null);
      }
      setLoading(false);
    })();
    return () => {
      active = false;
    };
  }, []);

  const login = async (credentials) => {
    const data = await authApi.login(credentials);
    setAccessToken(data.accessToken);
    setUser(data.user);
    return data.user;
  };

  const register = async (payload) => {
    const data = await authApi.register(payload);
    setAccessToken(data.accessToken);
    setUser(data.user);
    return data.user;
  };

  const logout = async () => {
    try {
      await authApi.logout();
    } finally {
      setAccessToken(null);
      setUser(null);
    }
  };

  const logoutAll = async () => {
    try {
      await authApi.logoutAll();
    } finally {
      setAccessToken(null);
      setUser(null);
    }
  };

  const hasRole = (role) => Boolean(user?.roles?.includes(role));

  const value = useMemo(
    () => ({ user, loading, login, register, logout, logoutAll, hasRole }),
    [user, loading]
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
