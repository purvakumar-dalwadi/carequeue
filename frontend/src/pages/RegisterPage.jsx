import React, { useState } from 'react';
import { Link, useNavigate } from 'react-router-dom';
import { useAuth } from '../auth/AuthContext.jsx';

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
    setSubmitting(true);

    const normalizedPhone = phone.replace(/[\s\-()]/g, '').trim();
    if (normalizedPhone && !/^\+?[1-9][0-9]{6,14}$/.test(normalizedPhone)) {
      setFieldErrors({ phone: 'Enter a valid phone number (7–15 digits, optional +).' });
      setSubmitting(false);
      return;
    }

    try {
      await register({
        fullName: fullName.trim(),
        email: email.trim(),
        phone: normalizedPhone || null,
        password,
      });
      navigate('/', { replace: true });
    } catch (err) {
      if (err?.status === 409) {
        setError('An account with this email already exists.');
      } else if (err?.status === 429) {
        setError('Too many registration attempts. Please wait a moment and try again.');
      } else {
        setError(err?.message || 'Registration failed.');
      }
      setFieldErrors(err?.fieldErrors || {});
    } finally {
      setSubmitting(false);
    }
  };

  return (
    <main className="container narrow">
      <section className="card">
        <h1>Create Patient Account</h1>
        <p className="muted">Self-registration creates a patient account only.</p>

        {error && (
          <div className="alert alert-error" role="alert" aria-live="polite">
            {error}
          </div>
        )}

        <form onSubmit={handleSubmit} className="form">
          <label>
            Full name
            <input
              type="text"
              value={fullName}
              onChange={(e) => setFullName(e.target.value)}
              required
              autoComplete="name"
            />
            {fieldErrors.fullName && <span className="field-error">{fieldErrors.fullName}</span>}
          </label>
          <label>
            Email
            <input
              type="email"
              value={email}
              onChange={(e) => setEmail(e.target.value)}
              required
              autoComplete="email"
            />
            {fieldErrors.email && <span className="field-error">{fieldErrors.email}</span>}
          </label>
          <label>
            Phone (optional)
            <input
              type="tel"
              value={phone}
              onChange={(e) => setPhone(e.target.value)}
              autoComplete="tel"
            />
            {fieldErrors.phone && <span className="field-error">{fieldErrors.phone}</span>}
          </label>
          <label>
            Password (min 8 characters)
            <input
              type="password"
              value={password}
              onChange={(e) => setPassword(e.target.value)}
              minLength={8}
              required
              autoComplete="new-password"
            />
            {fieldErrors.password && <span className="field-error">{fieldErrors.password}</span>}
          </label>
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
