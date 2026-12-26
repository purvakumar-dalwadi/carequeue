import React from 'react';
import { beforeEach, describe, expect, it, vi } from 'vitest';
import { render, screen, waitFor } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { MemoryRouter, Route, Routes } from 'react-router-dom';
import SessionsPage from './SessionsPage.jsx';

const mockListSessions = vi.fn();
const mockRevokeSession = vi.fn();
const mockRevokeOtherSessions = vi.fn();
const mockLogoutAll = vi.fn();

vi.mock('../api/client.js', async () => {
  const actual = await vi.importActual('../api/client.js');
  return {
    ...actual,
    authApi: {
      listSessions: (...args) => mockListSessions(...args),
      revokeSession: (...args) => mockRevokeSession(...args),
      revokeOtherSessions: (...args) => mockRevokeOtherSessions(...args),
      logoutAll: (...args) => mockLogoutAll(...args),
    },
  };
});

vi.mock('../auth/AuthContext.jsx', () => ({
  useAuth: () => ({
    logoutAll: mockLogoutAll,
  }),
}));

const SAMPLE_SESSIONS = [
  {
    id: 'sess-current',
    createdIp: '127.0.0.1',
    userAgent: 'Chrome/131 Desktop',
    createdAt: '2026-12-25T10:00:00Z',
    lastUsedAt: '2026-12-25T11:00:00Z',
    expiresAt: '2027-01-01T10:00:00Z',
    current: true,
  },
  {
    id: 'sess-other',
    createdIp: '10.0.0.5',
    userAgent: 'Safari/18 Mobile',
    createdAt: '2026-12-24T08:00:00Z',
    lastUsedAt: '2026-12-24T09:30:00Z',
    expiresAt: '2026-12-31T08:00:00Z',
    current: false,
  },
];

describe('SessionsPage', () => {
  beforeEach(() => {
    vi.clearAllMocks();
    mockListSessions.mockResolvedValue(SAMPLE_SESSIONS);
  });

  it('renders active sessions with Current badge and confirms single-session revoke', async () => {
    const user = userEvent.setup();
    mockRevokeSession.mockResolvedValueOnce(null);

    render(
      <MemoryRouter initialEntries={['/sessions']}>
        <SessionsPage />
      </MemoryRouter>
    );

    expect(await screen.findByText('Chrome/131 Desktop')).toBeInTheDocument();
    expect(screen.getByText('Safari/18 Mobile')).toBeInTheDocument();
    expect(screen.getByText('Current')).toBeInTheDocument();

    await user.click(screen.getByRole('button', { name: 'Revoke' }));
    expect(screen.getByRole('dialog')).toBeInTheDocument();
    expect(screen.getByText('Revoke this session?')).toBeInTheDocument();

    await user.click(screen.getByRole('button', { name: 'Revoke session' }));

    await waitFor(() => {
      expect(mockRevokeSession).toHaveBeenCalledWith('sess-other');
      expect(screen.getByText('Device session revoked.')).toBeInTheDocument();
    });
  });

  it('confirms logout-all and redirects to /login', async () => {
    const user = userEvent.setup();
    mockLogoutAll.mockResolvedValueOnce(null);

    render(
      <MemoryRouter initialEntries={['/sessions']}>
        <Routes>
          <Route path="/sessions" element={<SessionsPage />} />
          <Route path="/login" element={<h1>Sign In Redirect</h1>} />
        </Routes>
      </MemoryRouter>
    );

    await screen.findByText('Chrome/131 Desktop');
    await user.click(screen.getByRole('button', { name: 'Log out all devices' }));
    expect(screen.getByText('Log out of all devices?')).toBeInTheDocument();

    const dialog = screen.getByRole('dialog');
    const confirmBtn = dialog.querySelector('button.btn-danger');
    await user.click(confirmBtn);

    await waitFor(() => {
      expect(mockLogoutAll).toHaveBeenCalledTimes(1);
      expect(screen.getByText('Sign In Redirect')).toBeInTheDocument();
    });
  });
});
