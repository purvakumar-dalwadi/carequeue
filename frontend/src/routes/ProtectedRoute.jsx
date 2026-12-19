import React from 'react';
import { Navigate, useLocation } from 'react-router-dom';
import { useAuth } from '../auth/AuthContext.jsx';

export default function ProtectedRoute({ children, requiredRole }) {
  const { user, loading, hasRole } = useAuth();
  const location = useLocation();

  if (loading) {
    return (
      <main className="container">
        <p className="muted">Restoring your session...</p>
      </main>
    );
  }

  if (!user) {
    return <Navigate to="/login" state={{ from: location }} replace />;
  }

  if (requiredRole && !hasRole(requiredRole)) {
    return (
      <main className="container">
        <section className="card">
          <h1>Access Denied</h1>
          <p className="muted">
            You need the <strong>{requiredRole}</strong> role to view this page.
          </p>
        </section>
      </main>
    );
  }

  return children;
}
