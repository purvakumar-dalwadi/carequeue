import React, { useState } from 'react';
import { Link, useNavigate } from 'react-router-dom';
import { useAuth } from '../auth/AuthContext.jsx';
import { parseApiError } from '../api/client.js';
import Alert from '../components/Alert.jsx';

const PHONE_REGEX = /^\+?[1-9][0-9]{6,14}$/;
const EMAIL_REGEX = /^[^\s@]+@[^\s@]+\.[^\s@]+$/;

export default function RegisterPage() {
  const { register } = useAuth();
  const navigate = useNavigate();

  const [fullName, setFullName] = useState('');
  const [email, setEmail] = useState('');
  const [phone, setPhone] = useState('');
  const [password, setPassword] = useState('');
  const [error, setError] = useState('');
  const [fieldErrors, setFieldErrors] = useState({});
  const [submitting, setSubmitting] = useState(false);

  const handleSubmit = async (e) => {
    e.preventDefault();
    if (submitting) return;
    setError('');
    setFieldErrors({});

    const trimmedName = fullName.trim();
    const trimmedEmail = email.trim();
    const normalizedPhone = phone.replace(/[\s\-()]/g, '').trim();

    const nextErrors = {};
    if (!trimmedName) {
      nextErrors.fullName = 'Full name is required.';
    } else if (trimmedName.length > 150) {
      nextErrors.fullName = 'Full name must be at most 150 characters.';
    }
    if (!trimmedEmail) {
      nextErrors.email = 'Email is required.';
    } else if (!EMAIL_REGEX.test(trimmedEmail)) {
      nextErrors.email = 'Enter a valid email address.';
    }
    if (normalizedPhone && !PHONE_REGEX.test(normalizedPhone)) {
      nextErrors.phone = 'Enter a valid phone number (7–15 digits, optional +).';
    }
    if (!password) {
      nextErrors.password = 'Password is required.';
    } else if (password.length < 8) {
      nextErrors.password = 'Password must be at least 8 characters.';
    }

    if (Object.keys(nextErrors).length > 0) {
      setFieldErrors(nextErrors);
      return;
    }

    setSubmitting(true);
    try {
      await register({
        fullName: trimmedName,
        email: trimmedEmail,
        phone: normalizedPhone || null,
        password,
      });
      navigate('/', { replace: true });
    } catch (err) {
      const parsed = parseApiError(err);
      if (parsed.status === 409) {
        setError(parsed.message || 'An account with this email already exists.');
      } else if (parsed.status === 429) {
        setError('Too many registration attempts. Please wait a moment and try again.');
      } else {
        setError(parsed.message || 'Registration failed.');
      }
      setFieldErrors(parsed.fieldErrors || {});
    } finally {
      setSubmitting(false);
    }
  };

  return (
    <main className="container narrow">
      <section className="card">
        <h1>Create Patient Account</h1>
        <p className="muted">Self-registration creates a patient account only.</p>

        {error && <Alert variant="error">{error}</Alert>}

        <form onSubmit={handleSubmit} className="form" noValidate>
          <div className="form-field">
            <label htmlFor="register-full-name">Full name</label>
            <input
              id="register-full-name"
              type="text"
              value={fullName}
              onChange={(e) => setFullName(e.target.value)}
              autoComplete="name"
              aria-invalid={Boolean(fieldErrors.fullName)}
              aria-describedby={fieldErrors.fullName ? 'register-full-name-error' : undefined}
              required
            />
            {fieldErrors.fullName && (
              <span id="register-full-name-error" className="field-error" role="alert">
                {fieldErrors.fullName}
              </span>
            )}
          </div>

          <div className="form-field">
            <label htmlFor="register-email">Email</label>
            <input
              id="register-email"
              type="email"
              value={email}
              onChange={(e) => setEmail(e.target.value)}
              autoComplete="email"
              aria-invalid={Boolean(fieldErrors.email)}
              aria-describedby={fieldErrors.email ? 'register-email-error' : undefined}
              required
            />
            {fieldErrors.email && (
              <span id="register-email-error" className="field-error" role="alert">
                {fieldErrors.email}
              </span>
            )}
          </div>

          <div className="form-field">
            <label htmlFor="register-phone">Phone (optional)</label>
            <input
              id="register-phone"
              type="tel"
              value={phone}
              onChange={(e) => setPhone(e.target.value)}
              autoComplete="tel"
              placeholder="+919876543210"
              aria-invalid={Boolean(fieldErrors.phone)}
              aria-describedby={fieldErrors.phone ? 'register-phone-error' : undefined}
            />
            {fieldErrors.phone && (
              <span id="register-phone-error" className="field-error" role="alert">
                {fieldErrors.phone}
              </span>
            )}
          </div>

          <div className="form-field">
            <label htmlFor="register-password">Password (min 8 characters)</label>
            <input
              id="register-password"
              type="password"
              value={password}
              onChange={(e) => setPassword(e.target.value)}
              autoComplete="new-password"
              aria-invalid={Boolean(fieldErrors.password)}
              aria-describedby={fieldErrors.password ? 'register-password-error' : undefined}
              required
            />
            {fieldErrors.password && (
              <span id="register-password-error" className="field-error" role="alert">
                {fieldErrors.password}
              </span>
            )}
          </div>

          <button type="submit" className="btn btn-primary" disabled={submitting}>
            {submitting ? 'Creating account...' : 'Create account'}
          </button>
        </form>

        <p className="muted small">
          Already have an account? <Link to="/login">Sign in</Link>
        </p>
      </section>
    </main>
  );
}
