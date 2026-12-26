import React from 'react';
import { describe, expect, it, vi } from 'vitest';
import { render, screen } from '@testing-library/react';
import { MemoryRouter, Route, Routes, useLocation } from 'react-router-dom';
import ProtectedRoute from './ProtectedRoute.jsx';

const mockUseAuth = vi.fn();
vi.mock('../auth/AuthContext.jsx', () => ({
  useAuth: () => mockUseAuth(),
}));

function LoginProbe() {
  const location = useLocation();
  return (
    <div>
      <h1>Login Screen</h1>
      <span data-testid="from-path">{location.state?.from?.pathname}</span>
    </div>
  );
}

describe('ProtectedRoute', () => {
  it('redirects unauthenticated users to /login and preserves intended path', () => {
    mockUseAuth.mockReturnValue({
      user: null,
      isAuthenticated: false,
      loading: false,
      hasRole: () => false,
    });

    render(
      <MemoryRouter initialEntries={['/admin/staff']}>
        <Routes>
          <Route path="/login" element={<LoginProbe />} />
          <Route
            path="/admin/staff"
            element={
              <ProtectedRoute requiredRole="ADMIN">
                <div>Secret Admin</div>
              </ProtectedRoute>
            }
          />
        </Routes>
      </MemoryRouter>
    );

    expect(screen.getByText('Login Screen')).toBeInTheDocument();
    expect(screen.getByTestId('from-path')).toHaveTextContent('/admin/staff');
  });

  it('renders an explicit 403 Forbidden screen on role mismatch', () => {
    mockUseAuth.mockReturnValue({
      user: { id: 'u1', name: 'Patient User', roles: ['PATIENT'] },
      isAuthenticated: true,
      loading: false,
      hasRole: (role) => role === 'PATIENT',
    });

    render(
      <MemoryRouter initialEntries={['/admin/clinic']}>
        <Routes>
          <Route
            path="/admin/clinic"
            element={
              <ProtectedRoute requiredRole="ADMIN">
                <div>Clinic Admin</div>
              </ProtectedRoute>
            }
          />
        </Routes>
      </MemoryRouter>
    );

    expect(screen.getByText('403 Forbidden')).toBeInTheDocument();
    expect(screen.getByText('Access Denied')).toBeInTheDocument();
    expect(screen.getByText('ADMIN')).toBeInTheDocument();
    expect(screen.queryByText('Clinic Admin')).not.toBeInTheDocument();
  });

  it('renders protected content when authenticated and role matches', () => {
    mockUseAuth.mockReturnValue({
      user: { id: 'u1', name: 'Admin User', roles: ['ADMIN'] },
      isAuthenticated: true,
      loading: false,
      hasRole: (role) => role === 'ADMIN',
    });

    render(
      <MemoryRouter initialEntries={['/admin/clinic']}>
        <Routes>
          <Route
            path="/admin/clinic"
            element={
              <ProtectedRoute requiredRole="ADMIN">
                <div>Clinic Admin</div>
              </ProtectedRoute>
            }
          />
        </Routes>
      </MemoryRouter>
    );

    expect(screen.getByText('Clinic Admin')).toBeInTheDocument();
  });
});
