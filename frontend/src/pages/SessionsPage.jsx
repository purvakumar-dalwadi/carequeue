import React, { useEffect, useState } from 'react';
import { useNavigate } from 'react-router-dom';
import { authApi } from '../api/client.js';
import { useAuth } from '../auth/AuthContext.jsx';

export default function SessionsPage() {
  const { logoutAll } = useAuth();
  const navigate = useNavigate();
  const [sessions, setSessions] = useState([]);
  const [error, setError] = useState('');
  const [message, setMessage] = useState('');
  const [loading, setLoading] = useState(true);
  const [revokingId, setRevokingId] = useState(null);
  const [signingOutAll, setSigningOutAll] = useState(false);

  const load = async () => {
    setLoading(true);
    setError('');
    try {
      const data = await authApi.listSessions();
      setSessions(Array.isArray(data) ? data : []);
    } catch (err) {
      setError(err?.message || 'Unable to load active sessions.');
    } finally {
      setLoading(false);
    }
  };

  useEffect(() => {
    load();
  }, []);

  const handleRevoke = async (session) => {
    if (session.current || revokingId || signingOutAll) return;
    if (!window.confirm('Revoke this device session?')) return;

    setError('');
    setMessage('');
    setRevokingId(session.id);
    try {
      await authApi.revokeSession(session.id);
      await load();
      setMessage('Session revoked.');
    } catch (err) {
      setError(err?.message || 'Unable to revoke session.');
    } finally {
      setRevokingId(null);
    }
  };

  const handleLogoutAll = async () => {
    if (signingOutAll || revokingId) return;
    if (!window.confirm('Sign out of all active devices, including this one?')) return;
    setError('');
    setMessage('');
    setSigningOutAll(true);
    try {
      await logoutAll();
      navigate('/login', { replace: true });
    } catch (err) {
      setError(err?.message || 'Unable to sign out of all devices.');
      setSigningOutAll(false);
    }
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
          <div className="actions">
            <button
              type="button"
              className="btn btn-secondary"
              onClick={async () => {
                if (signingOutAll || revokingId) return;
                setError('');
                setMessage('');
                try {
                  await authApi.revokeOtherSessions();
                  await load();
                  setMessage('Other device sessions revoked.');
                } catch (err) {
                  setError(err?.message || 'Unable to revoke other sessions.');
                }
              }}
              disabled={signingOutAll || loading || sessions.length <= 1}
            >
              Revoke other devices
            </button>
            <button
              type="button"
              className="btn btn-danger"
              onClick={handleLogoutAll}
              disabled={signingOutAll || loading}
            >
              {signingOutAll ? 'Signing out...' : 'Sign out all devices'}
            </button>
          </div>
        </div>

        {error && (
          <div className="alert alert-error" role="alert" aria-live="polite">
            {error}
          </div>
        )}
        {message && (
          <div className="alert alert-success" role="status" aria-live="polite">
            {message}
          </div>
        )}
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
                {sessions.map((s) => {
                  const isRevoking = revokingId === s.id;
                  return (
                    <tr key={s.id}>
                      <td>{s.current ? 'Current' : 'Active'}</td>
                      <td>{s.createdIp || '-'}</td>
                      <td className="ua-cell">{s.userAgent || '-'}</td>
                      <td>{s.createdAt ? new Date(s.createdAt).toLocaleString() : '-'}</td>
                      <td>{s.expiresAt ? new Date(s.expiresAt).toLocaleString() : '-'}</td>
                      <td>
                        {s.current ? (
                          <span className="muted">This device</span>
                        ) : (
                          <button
                            type="button"
                            className="btn btn-secondary"
                            disabled={isRevoking || signingOutAll}
                            onClick={() => handleRevoke(s)}
                          >
                            {isRevoking ? 'Revoking...' : 'Revoke'}
                          </button>
                        )}
                      </td>
                    </tr>
                  );
                })}
              </tbody>
            </table>
          </div>
        )}
      </section>
    </main>
  );
}
