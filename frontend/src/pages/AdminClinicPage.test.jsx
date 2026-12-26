import React from 'react';
import { beforeEach, describe, expect, it, vi } from 'vitest';
import { render, screen, waitFor, within } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { MemoryRouter } from 'react-router-dom';
import AdminClinicPage from './AdminClinicPage.jsx';

const mockPatchClinic = vi.fn();
const mockRefreshClinic = vi.fn();

const BASE_CLINIC = {
  id: 1,
  name: 'CareQueue Outpatient Clinic',
  address: '100 Main St',
  contactNumber: '+919876543210',
  email: 'desk@carequeue.local',
  timezone: 'Asia/Kolkata',
  workingHoursJson:
    '{"mon":"09:00-20:00","tue":"09:00-20:00","wed":"09:00-20:00","thu":"09:00-20:00","fri":"09:00-20:00","sat":"09:00-20:00","sun":"closed"}',
  slotHoldDurationMinutes: 10,
  earlyCheckInMinutes: 30,
  lateCheckInGraceMinutes: 15,
  defaultMaxWalkInsPerDay: 20,
  onlinePaymentEnabled: true,
  payAtClinicEnabled: true,
  cancellationCutoffHours: 2,
  walkInAgingThresholdMinutes: 30,
};

vi.mock('../context/ClinicContext.jsx', () => ({
  useClinic: () => ({
    clinic: BASE_CLINIC,
    loading: false,
    error: '',
    refreshClinic: mockRefreshClinic,
    patchClinic: mockPatchClinic,
  }),
}));

describe('AdminClinicPage', () => {
  beforeEach(() => {
    vi.clearAllMocks();
  });

  it('rejects walkInAgingThresholdMinutes outside 5..240', async () => {
    const user = userEvent.setup();
    render(
      <MemoryRouter>
        <AdminClinicPage />
      </MemoryRouter>
    );

    const input = await screen.findByLabelText('Walk-in aging threshold (minutes)');
    await user.clear(input);
    await user.type(input, '4');
    await user.click(screen.getByRole('button', { name: 'Save changes' }));

    expect(
      await screen.findByText('Walk-in aging threshold must be an integer between 5 and 240.')
    ).toBeInTheDocument();
    expect(mockPatchClinic).not.toHaveBeenCalled();

    await user.clear(input);
    await user.type(input, '241');
    await user.click(screen.getByRole('button', { name: 'Save changes' }));

    expect(
      await screen.findByText('Walk-in aging threshold must be an integer between 5 and 240.')
    ).toBeInTheDocument();
    expect(mockPatchClinic).not.toHaveBeenCalled();
  });

  it('sends only modified fields in partial PATCH payload', async () => {
    const user = userEvent.setup();
    mockPatchClinic.mockResolvedValueOnce({
      ...BASE_CLINIC,
      walkInAgingThresholdMinutes: 45,
      onlinePaymentEnabled: false,
    });

    render(
      <MemoryRouter>
        <AdminClinicPage />
      </MemoryRouter>
    );

    const agingInput = await screen.findByLabelText('Walk-in aging threshold (minutes)');
    await user.clear(agingInput);
    await user.type(agingInput, '45');
    await user.click(screen.getByLabelText('Online payment enabled'));
    await user.click(screen.getByRole('button', { name: 'Save changes' }));

    await waitFor(() => {
      expect(mockPatchClinic).toHaveBeenCalledWith({
        walkInAgingThresholdMinutes: 45,
        onlinePaymentEnabled: false,
      });
      expect(screen.getByText('Saved 2 updated settings.')).toBeInTheDocument();
    });
  });

  it('renders backend §10.4 fieldErrors and supports discard confirmation', async () => {
    const user = userEvent.setup();
    mockPatchClinic.mockRejectedValueOnce({
      response: {
        status: 400,
        data: {
          success: false,
          error: {
            code: 'VALIDATION_FAILED',
            message: 'Invalid IANA timezone',
            details: { timezone: 'Must be a valid IANA timezone (e.g., Asia/Kolkata)' },
          },
        },
      },
    });

    render(
      <MemoryRouter>
        <AdminClinicPage />
      </MemoryRouter>
    );

    const tzInput = await screen.findByLabelText('Timezone (IANA)');
    await user.clear(tzInput);
    await user.type(tzInput, 'UTC');
    await user.click(screen.getByRole('button', { name: 'Save changes' }));

    expect(
      await screen.findByText('Must be a valid IANA timezone (e.g., Asia/Kolkata)')
    ).toBeInTheDocument();

    await user.click(screen.getByRole('button', { name: 'Discard changes' }));
    const dialog = screen.getByRole('dialog');
    await user.click(within(dialog).getByRole('button', { name: 'Discard changes' }));

    expect(screen.getByLabelText('Timezone (IANA)')).toHaveValue('Asia/Kolkata');
  });
});
