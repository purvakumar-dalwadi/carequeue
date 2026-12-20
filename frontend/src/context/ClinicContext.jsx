import React, { createContext, useCallback, useContext, useEffect, useState } from 'react';
import { clinicApi } from '../api/client.js';

const ClinicContext = createContext(null);

export function ClinicProvider({ children }) {
  const [clinic, setClinic] = useState(null);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');

  const refreshClinic = useCallback(async () => {
    setError('');
    setLoading(true);
    try {
      const data = await clinicApi.get();
      setClinic(data);
      return data;
    } catch (err) {
      setError(err?.message || 'Unable to load clinic configuration.');
      return null;
    } finally {
      setLoading(false);
    }
  }, []);

  useEffect(() => {
    refreshClinic();
  }, [refreshClinic]);

  const updateClinic = useCallback(async (payload) => {
    const updated = await clinicApi.update(payload);
    setClinic(updated ?? payload);
    return updated;
  }, []);

  return (
    <ClinicContext.Provider value={{ clinic, loading, error, refreshClinic, updateClinic }}>
      {children}
    </ClinicContext.Provider>
  );
}

export function useClinic() {
  const ctx = useContext(ClinicContext);
  if (!ctx) {
    throw new Error('useClinic must be used within a ClinicProvider');
  }
  return ctx;
}
