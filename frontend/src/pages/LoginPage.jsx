import React, { useState } from 'react';
import { Link, useLocation, useNavigate } from 'react-router-dom';
import { useAuth } from '../auth/AuthContext.jsx';
import { parseApiError } from '../api/client.js';
import Alert from '../components/Alert.jsx';

function resolveSafeRedirect(from) {
  if (!from) return '/';
  const candidate =
    typeof from === 'string'
      ? from
      : `${from.pathname || '/'}${from.search || ''}${from.hash || ''}`;
  if (!candidate.startsWith('/') || candidate.startsWith('//')) {
    return '/';
  }
  return candidate === '/login' || candidate === '/register' ? '/' : candidate;
}

export default function LoginPage() {
  const { login } = useAuth();
  const navigate = useNavigate();
  const location = useLocation();
  const from = resolveSafeRedirect(location.state?.from);

  const [email, setEmail] = useState('');
  const [password, setPassword] = useState('');
  const [error, setError] = useState('');
  const [fieldErrors, setFieldErrors] = useState({});
  const [submitting, setSubmitting] = useState(false);

  const handleSubmit = async (e) => {
    e.preventDefault();
    if (submitting) return;
    setError('');
    setFieldErrors({});

    const nextFieldErrors = {};
    if (!email.trim()) nextFieldErrors.email = 'Email is required.';
    if (!password) nextFieldErrors.password = 'Password is required.';
    if (Object.keys(nextFieldErrors).length > 0) {
      setFieldErrors(nextFieldErrors);
      return;
    }

    setSubmitting(true);
    try {
      await login({ email: email.trim(), password });
      navigate(from, { replace: true });
    } catch (err) {
      const parsed = parseApiError(err);
      const isSuspended =
        parsed.status === 403 ||
        /suspend|inactive/i.test(parsed.message || '') ||
        parsed.code === 'ACCOUNT_SUSPENDED';

      if (isSuspended) {
        setError('Your account is suspended or inactive. Contact the clinic desk.');
      } else if (parsed.status === 401) {
        setError(parsed.message || 'Invalid email or password.');
      } else if (parsed.status === 429) {
        setError('Too many sign-in attempts. Please wait a moment and try again.');
      } else {
        setError(parsed.message || 'Sign in failed.');
      }
      setFieldErrors(parsed.fieldErrors || {});
    } finally {
      setSubmitting(false);
    }
  };

  return (
    <main className="container narrow">
      <section className="card">
        <h1>Sign In to CareQueue</h1>
        <p className="muted">Access your patient or staff account.</p>

        {error && <Alert variant="error">{error}</Alert>}

        <form onSubmit={handleSubmit} className="form" noValidate>
          <div className="form-field">
            <label htmlFor="login-email">Email</label>
            <input
              id="login-email"
              type="email"
              value={email}
              onChange={(e) => setEmail(e.target.value)}
              autoComplete="email"
              aria-invalid={Boolean(fieldErrors.email)}
              aria-describedby={fieldErrors.email ? 'login-email-error' : undefined}
              required
            />
            {fieldErrors.email && (
              <span id="login-email-error" className="field-error" role="alert">
                {fieldErrors.email}
              </span>
            )}
          </div>

          <div className="form-field">
            <label htmlFor="login-password">Password</label>
            <input
              id="login-password"
              type="password"
              value={password}
              onChange={(e) => setPassword(e.target.value)}
              autoComplete="current-password"
              aria-invalid={Boolean(fieldErrors.password)}
              aria-describedby={fieldErrors.password ? 'login-password-error' : undefined}
              required
            />
            {fieldErrors.password && (
              <span id="login-password-error" className="field-error" role="alert">
                {fieldErrors.password}
              </span>
            )}
          </div>

          <button type="submit" className="btn btn-primary" disabled={submitting}>
            {submitting ? 'Signing in...' : 'Sign in'}
          </button>
        </form>

        <p className="muted small">
          New patient? <Link to="/register">Create a patient account</Link>
        </p>
      </section>
    </main>
  );
}
