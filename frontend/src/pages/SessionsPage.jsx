import React, { useCallback, useEffect, useState } from 'react';
import { useNavigate } from 'react-router-dom';
import { authApi, parseApiError } from '../api/client.js';
import { useAuth } from '../auth/AuthContext.jsx';
import Alert from '../components/Alert.jsx';
import ConfirmModal from '../components/ConfirmModal.jsx';
import Spinner from '../components/Spinner.jsx';
import StatusBadge from '../components/StatusBadge.jsx';

function formatTimestamp(value) {
  if (!value) return '—';
  const d = new Date(value);
  return Number.isNaN(d.getTime()) ? String(value) : d.toLocaleString();
}

export default function SessionsPage() {
  const { logoutAll } = useAuth();
  const navigate = useNavigate();

  const [sessions, setSessions] = useState([]);
  const [error, setError] = useState('');
  const [message, setMessage] = useState('');
  const [loading, setLoading] = useState(true);
  const [busy, setBusy] = useState(false);

  // Confirm modal state: { type: 'revoke' | 'revokeOthers' | 'logoutAll', session? }
  const [confirmState, setConfirmState] = useState(null);
  const [confirmError, setConfirmError] = useState('');

  const load = useCallback(async () => {
    setLoading(true);
    setError('');
    try {
      const data = await authApi.listSessions();
      setSessions(Array.isArray(data) ? data : []);
    } catch (err) {
      setError(parseApiError(err).message || 'Unable to load active sessions.');
    } finally {
      setLoading(false);
    }
  }, []);

  useEffect(() => {
    load();
  }, [load]);

  const closeConfirm = () => {
    if (busy) return;
    setConfirmState(null);
    setConfirmError('');
  };

  const handleConfirmAction = async () => {
    if (!confirmState || busy) return;
    setBusy(true);
    setConfirmError('');
    setError('');
    setMessage('');

    try {
      if (confirmState.type === 'revoke') {
        await authApi.revokeSession(confirmState.session.id);
        setConfirmState(null);
        await load();
        setMessage('Device session revoked.');
      } else if (confirmState.type === 'revokeOthers') {
        await authApi.revokeOtherSessions();
        setConfirmState(null);
        await load();
        setMessage('All other device sessions revoked.');
      } else if (confirmState.type === 'logoutAll') {
        await logoutAll();
        setConfirmState(null);
        navigate('/login', { replace: true });
      }
    } catch (err) {
      setConfirmError(parseApiError(err).message || 'Action failed. Please try again.');
    } finally {
      setBusy(false);
    }
  };

  const otherSessionCount = sessions.filter((s) => !s.current).length;

  return (
    <main className="container">
      <section className="card">
        <div className="row-between">
          <div>
            <h1>Active Sessions</h1>
            <p className="muted" style={{ marginBottom: 0 }}>
              Devices currently signed in to your CareQueue account using rotating refresh tokens.
            </p>
          </div>
          <div className="actions">
            <button
              type="button"
              className="btn btn-secondary"
              onClick={() => {
                setConfirmError('');
                setConfirmState({ type: 'revokeOthers' });
              }}
              disabled={busy || loading || otherSessionCount === 0}
            >
              Revoke other devices
            </button>
            <button
              type="button"
              className="btn btn-danger"
              onClick={() => {
                setConfirmError('');
                setConfirmState({ type: 'logoutAll' });
              }}
              disabled={busy || loading}
            >
              Log out all devices
            </button>
          </div>
        </div>

        {error && (
          <Alert variant="error" onRetry={load} className="section-gap">
            {error}
          </Alert>
        )}
        {message && (
          <Alert
            variant="success"
            onDismiss={() => setMessage('')}
            className="section-gap"
          >
            {message}
          </Alert>
        )}

        <div className="section-gap">
          {loading && <Spinner label="Loading active sessions..." />}

          {!loading && !error && sessions.length === 0 && (
            <div className="empty-state">
              <p>No active sessions found.</p>
              <button type="button" className="btn btn-secondary" onClick={load}>
                Refresh list
              </button>
            </div>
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
                    <th>Last Used</th>
                    <th>Expires</th>
                    <th className="text-right">Action</th>
                  </tr>
                </thead>
                <tbody>
                  {sessions.map((s) => (
                    <tr key={s.id}>
                      <td>
                        {s.current ? (
                          <StatusBadge value="CURRENT" label="Current" />
                        ) : (
                          <StatusBadge value="ACTIVE" label="Active" />
                        )}
                      </td>
                      <td className="mono">{s.createdIp || '—'}</td>
                      <td className="ua-cell" title={s.userAgent || ''}>
                        {s.userAgent || 'Unknown device'}
                      </td>
                      <td>{formatTimestamp(s.createdAt)}</td>
                      <td>{formatTimestamp(s.lastUsedAt)}</td>
                      <td>{formatTimestamp(s.expiresAt)}</td>
                      <td className="text-right">
                        {s.current ? (
                          <span className="muted-inline">This device</span>
                        ) : (
                          <button
                            type="button"
                            className="btn btn-secondary btn-sm"
                            disabled={busy}
                            onClick={() => {
                              setConfirmError('');
                              setConfirmState({ type: 'revoke', session: s });
                            }}
                          >
                            Revoke
                          </button>
                        )}
                      </td>
                    </tr>
                  ))}
                </tbody>
              </table>
            </div>
          )}
        </div>
      </section>

      <ConfirmModal
        open={Boolean(confirmState)}
        title={
          confirmState?.type === 'logoutAll'
            ? 'Log out of all devices?'
            : confirmState?.type === 'revokeOthers'
              ? 'Revoke other devices?'
              : 'Revoke this session?'
        }
        message={
          confirmState?.type === 'logoutAll'
            ? 'This will immediately invalidate every active session, including this device, and redirect you to the sign-in screen.'
            : confirmState?.type === 'revokeOthers'
              ? `This will immediately sign out ${otherSessionCount} other active device session${otherSessionCount === 1 ? '' : 's'}. Your current device will stay signed in.`
              : `This device (${confirmState?.session?.createdIp || 'unknown IP'}) will be signed out immediately and must authenticate again.`
        }
        confirmLabel={
          confirmState?.type === 'logoutAll'
            ? 'Log out all devices'
            : confirmState?.type === 'revokeOthers'
              ? 'Revoke others'
              : 'Revoke session'
        }
        busy={busy}
        error={confirmError}
        onConfirm={handleConfirmAction}
        onCancel={closeConfirm}
      />
    </main>
  );
}
