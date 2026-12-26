import React from 'react';
import { Link, Navigate, useLocation } from 'react-router-dom';
import { useAuth } from '../auth/AuthContext.jsx';
import Spinner from '../components/Spinner.jsx';

export default function ProtectedRoute({ children, requiredRole }) {
  const { user, isAuthenticated, loading, hasRole } = useAuth();
  const location = useLocation();

  if (loading) {
    return (
      <main className="container">
        <section className="card">
          <Spinner label="Restoring your session..." />
        </section>
      </main>
    );
  }

  if (!isAuthenticated || !user) {
    return <Navigate to="/login" state={{ from: location }} replace />;
  }

  if (requiredRole && !hasRole(requiredRole)) {
    return (
      <main className="container narrow">
        <section className="card" role="alert" aria-labelledby="forbidden-heading">
          <p className="status-code-eyebrow">403 Forbidden</p>
          <h1 id="forbidden-heading">Access Denied</h1>
          <p className="muted">
            You do not have permission to view this page. The{' '}
            <strong>{requiredRole}</strong> role is required.
          </p>
          <div className="actions">
            <Link to="/" className="btn btn-primary">
              Back to home
            </Link>
            <Link to="/sessions" className="btn btn-secondary">
              Manage sessions
            </Link>
          </div>
        </section>
      </main>
    );
  }

  return children;
}
