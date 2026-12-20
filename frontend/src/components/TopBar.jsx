import React, { useState } from 'react';
import { Link, useNavigate } from 'react-router-dom';
import { useAuth } from '../auth/AuthContext.jsx';
import { useClinic } from '../context/ClinicContext.jsx';

export default function TopBar() {
  const { user, logout, hasRole } = useAuth();
  const { clinic } = useClinic();
  const navigate = useNavigate();
  const [signingOut, setSigningOut] = useState(false);

  const clinicName = clinic?.name || 'CareQueue';

  const handleLogout = async () => {
    if (signingOut) return;
    setSigningOut(true);
    try {
      await logout();
      navigate('/login', { replace: true });
    } finally {
      setSigningOut(false);
    }
  };

  return (
    <header className="topbar">
      <div className="topbar-inner">
        <Link to="/" className="brand">
          {clinicName}
        </Link>
        <nav className="nav">
          <Link to="/">Clinic Hours &amp; Policies</Link>
          {user ? (
            <>
              <Link to="/sessions">Active Sessions</Link>
              {hasRole('ADMIN') && <Link to="/admin/clinic">Clinic Settings</Link>}
              <span className="user-pill">
                {user.name || user.email}
                {user.roles?.[0] ? ` · ${user.roles[0]}` : ''}
              </span>
              <button
                type="button"
                className="btn btn-secondary"
                onClick={handleLogout}
                disabled={signingOut}
              >
                {signingOut ? 'Signing out...' : 'Sign out'}
              </button>
            </>
          ) : (
            <>
              <Link to="/login">Sign in</Link>
              <Link to="/register" className="btn btn-primary">
                Create account
              </Link>
            </>
          )}
        </nav>
      </div>
    </header>
  );
}
