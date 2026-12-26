import React, { useState } from 'react';
import { Link, NavLink, useNavigate } from 'react-router-dom';
import { useAuth } from '../auth/AuthContext.jsx';
import { useClinic } from '../context/ClinicContext.jsx';

export default function TopBar() {
  const { user, roles, isAuthenticated, logout, hasRole } = useAuth();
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
          <span className="brand-mark" aria-hidden="true">CQ</span>
          <span>{clinicName}</span>
        </Link>
        <nav className="nav" aria-label="Primary navigation">
          <NavLink to="/" end>
            Clinic Info
          </NavLink>
          {isAuthenticated && user ? (
            <>
              <NavLink to="/sessions">Sessions</NavLink>
              {hasRole('ADMIN') && (
                <>
                  <NavLink to="/admin/staff">Staff &amp; Users</NavLink>
                  <NavLink to="/admin/clinic">Clinic Settings</NavLink>
                </>
              )}
              <span className="user-pill" title={user.email}>
                {user.name || user.email}
                {roles[0] ? ` · ${roles[0]}` : ''}
              </span>
              <button
                type="button"
                className="btn btn-secondary btn-sm"
                onClick={handleLogout}
                disabled={signingOut}
              >
                {signingOut ? 'Signing out...' : 'Sign out'}
              </button>
            </>
          ) : (
            <>
              <NavLink to="/login">Sign in</NavLink>
              <Link to="/register" className="btn btn-primary btn-sm">
                Create account
              </Link>
            </>
          )}
        </nav>
      </div>
    </header>
  );
}
