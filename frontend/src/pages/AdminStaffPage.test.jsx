import React from 'react';
import { beforeEach, describe, expect, it, vi } from 'vitest';
import { render, screen, waitFor, within } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { MemoryRouter } from 'react-router-dom';
import AdminStaffPage from './AdminStaffPage.jsx';

const mockListUsers = vi.fn();
const mockCreateUser = vi.fn();
const mockUpdateUser = vi.fn();
const mockUpdateRoles = vi.fn();
const mockUpdateStatus = vi.fn();

vi.mock('../api/client.js', async () => {
  const actual = await vi.importActual('../api/client.js');
  return {
    ...actual,
    adminUsersApi: {
      list: (...args) => mockListUsers(...args),
      create: (...args) => mockCreateUser(...args),
      update: (...args) => mockUpdateUser(...args),
      updateRoles: (...args) => mockUpdateRoles(...args),
      updateStatus: (...args) => mockUpdateStatus(...args),
    },
  };
});

vi.mock('../auth/AuthContext.jsx', () => ({
  useAuth: () => ({
    user: { id: 'admin-1', name: 'Clinic Admin', email: 'admin@clinic.local', roles: ['ADMIN'] },
  }),
}));

const SAMPLE_PAGE = {
  content: [
    {
      id: 'admin-1',
      name: 'Clinic Admin',
      email: 'admin@clinic.local',
      phone: '+919876543210',
      status: 'ACTIVE',
      roles: ['ADMIN'],
    },
    {
      id: 'doc-1',
      name: 'Dr. Meera Rao',
      email: 'meera@clinic.local',
      phone: '+919876543211',
      status: 'ACTIVE',
      roles: ['DOCTOR'],
    },
  ],
  totalElements: 2,
  totalPages: 1,
  number: 0,
  size: 20,
};

describe('AdminStaffPage', () => {
  beforeEach(() => {
    vi.clearAllMocks();
    mockListUsers.mockResolvedValue(SAMPLE_PAGE);
  });

  it('filters users by role, status, and search query', async () => {
    const user = userEvent.setup();
    render(
      <MemoryRouter>
        <AdminStaffPage />
      </MemoryRouter>
    );

    await screen.findByText('Dr. Meera Rao');

    await user.selectOptions(screen.getByLabelText('Role'), 'DOCTOR');
    await waitFor(() => {
      expect(mockListUsers).toHaveBeenLastCalledWith(
        expect.objectContaining({ role: 'DOCTOR', page: 0 })
      );
    });

    await user.selectOptions(screen.getByLabelText('Status'), 'ACTIVE');
    await user.type(screen.getByLabelText('Search name or email'), 'meera');
    await user.click(screen.getByRole('button', { name: 'Search' }));

    await waitFor(() => {
      expect(mockListUsers).toHaveBeenLastCalledWith(
        expect.objectContaining({
          role: 'DOCTOR',
          accountStatus: 'ACTIVE',
          search: 'meera',
        })
      );
    });
  });

  it('shows inline validation in Create Staff modal', async () => {
    const user = userEvent.setup();
    render(
      <MemoryRouter>
        <AdminStaffPage />
      </MemoryRouter>
    );

    await screen.findByText('Dr. Meera Rao');
    await user.click(screen.getByRole('button', { name: 'Create staff account' }));

    const dialog = screen.getByRole('dialog');
    await user.click(within(dialog).getByRole('button', { name: 'Create staff' }));

    expect(within(dialog).getByText('Full name is required.')).toBeInTheDocument();
    expect(within(dialog).getByText('Email is required.')).toBeInTheDocument();
    expect(within(dialog).getByText('Password must be at least 8 characters.')).toBeInTheDocument();
    expect(mockCreateUser).not.toHaveBeenCalled();
  });

  it('surfaces last-admin guard error in Manage Roles modal', async () => {
    const user = userEvent.setup();
    mockUpdateRoles.mockRejectedValueOnce({
      response: {
        status: 409,
        data: {
          success: false,
          error: {
            code: 'CONFLICT',
            message: 'Cannot remove ADMIN role from the last active administrator',
            details: { roles: 'At least one active ADMIN must remain' },
          },
        },
      },
    });

    render(
      <MemoryRouter>
        <AdminStaffPage />
      </MemoryRouter>
    );

    await screen.findByText('Clinic Admin');
    const adminRow = screen.getByText('admin@clinic.local').closest('tr');
    await user.click(within(adminRow).getByRole('button', { name: 'Roles' }));

    const dialog = screen.getByRole('dialog');
    await user.click(within(dialog).getByLabelText('ADMIN'));
    await user.click(within(dialog).getByLabelText('DOCTOR'));
    await user.click(within(dialog).getByRole('button', { name: 'Save roles' }));

    expect(
      await within(dialog).findByText('Cannot remove ADMIN role from the last active administrator')
    ).toBeInTheDocument();
    expect(within(dialog).getByText('At least one active ADMIN must remain')).toBeInTheDocument();
  });

  it('shows suspend confirmation stating active sessions are revoked immediately', async () => {
    const user = userEvent.setup();
    mockUpdateStatus.mockResolvedValueOnce({
      ...SAMPLE_PAGE.content[1],
      status: 'SUSPENDED',
    });

    render(
      <MemoryRouter>
        <AdminStaffPage />
      </MemoryRouter>
    );

    await screen.findByText('Dr. Meera Rao');
    const docRow = screen.getByText('meera@clinic.local').closest('tr');
    await user.click(within(docRow).getByRole('button', { name: 'Suspend' }));

    const dialog = screen.getByRole('dialog');
    expect(within(dialog).getByText(/immediately revokes all active sessions/i)).toBeInTheDocument();
    await user.click(within(dialog).getByRole('button', { name: 'Suspend user' }));

    await waitFor(() => {
      expect(mockUpdateStatus).toHaveBeenCalledWith('doc-1', 'SUSPENDED');
    });
  });
});
