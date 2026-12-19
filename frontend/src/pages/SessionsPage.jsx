import React, { useEffect, useState } from 'react';
import { useNavigate } from 'react-router-dom';
import { authApi } from '../api/client.js';
import { useAuth } from '../auth/AuthContext.jsx';

export default function SessionsPage() {
  const { logoutAll } = useAuth();
  const navigate = useNavigate();
  const [sessions, setSessions] = useState([]);
  const [error, setError] = useState('');
  const [loading, setLoading] = useState(true);

  const load = async () => {
    setLoading(true);
    setError('');
    try {
      const data = await authApi.listSessions();
      setSessions(data || []);
    } catch (err) {
      setError(err.message || 'Unable to load active sessions.');
    } finally {
      setLoading(false);
    }
  };

  useEffect(() => {
    load();
  }, []);

  const handleRevoke = async (id) => {
    if (!window.confirm('Revoke this device session?')) return;
    setError('');
    try {
      await authApi.revokeSession(id);
      await load();
    } catch (err) {
      setError(err.message || 'Unable to revoke session.');
    }
  };

  const handleLogoutAll = async () => {
    if (!window.confirm('Sign out of all active devices, including this one?')) return;
    await logoutAll();
    navigate('/login');
  };

  return (
    <main className="container">
      <section className="card">
        <div className="row-between">
          <div>
            <h1>Active Sessions</h1>
            <p className="muted">
              Devices currently signed in to your CareQueue account using rotating refresh tokens.
            </p>
          </div>
          <button type="button" className="btn btn-danger" onClick={handleLogoutAll}>
            Sign out all devices
          </button>
        </div>

        {error && <div className="alert alert-error">{error}</div>}
        {loading && <p className="muted">Loading sessions...</p>}

        {!loading && sessions.length === 0 && (
          <p className="muted">No active sessions found.</p>
        )}

        {!loading && sessions.length > 0 && (
          <div className="table-wrap">
            <table>
              <thead>
                <tr>
                  <th>Status</th>
                  <th>IP Address</th>
                  <th>Browser / Device</th>
                  <th>Created</th>
                  <th>Expires</th>
                  <th />
                </tr>
              </thead>
              <tbody>
                {sessions.map((s) => (
                  <tr key={s.id}>
                    <td>{s.current ? 'Current' : 'Active'}</td>
                    <td>{s.createdIp || '-'}</td>
                    <td className="ua-cell">{s.userAgent || '-'}</td>
                    <td>{new Date(s.createdAt).toLocaleString()}</td>
                    <td>{new Date(s.expiresAt).toLocaleString()}</td>
                    <td>
                      <button
                        type="button"
                        className="btn btn-secondary"
                        onClick={() => handleRevoke(s.id)}
                      >
                        Revoke
                      </button>
                    </td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
        )}
      </section>
    </main>
  );
}
