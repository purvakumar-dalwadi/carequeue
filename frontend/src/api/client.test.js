import { beforeEach, describe, expect, it, vi } from 'vitest';
import {
  apiClient,
  getAccessToken,
  parseApiError,
  refreshClient,
  setAccessToken,
  setAuthFailureHandler,
} from './client.js';

describe('parseApiError', () => {
  it('normalizes an SRS §10.4 error envelope inside an Axios error', () => {
    const axiosErr = {
      isAxiosError: true,
      response: {
        status: 400,
        data: {
          success: false,
          data: null,
          error: {
            code: 'VALIDATION_FAILED',
            message: 'Validation failed',
            details: {
              email: 'Email must be valid',
              walkInAgingThresholdMinutes: 'Must be between 5 and 240 minutes',
            },
          },
          timestamp: '2026-12-26T00:00:00Z',
        },
      },
    };

    expect(parseApiError(axiosErr)).toEqual({
      code: 'VALIDATION_FAILED',
      message: 'Validation failed',
      fieldErrors: {
        email: 'Email must be valid',
        walkInAgingThresholdMinutes: 'Must be between 5 and 240 minutes',
      },
      status: 400,
    });
  });

  it('normalizes a raw §10.4 envelope object', () => {
    const raw = {
      success: false,
      data: null,
      error: {
        code: 'CONFLICT',
        message: 'Cannot remove ADMIN role from the last active administrator',
        details: { roles: 'At least one active ADMIN must remain' },
      },
    };

    expect(parseApiError(raw)).toEqual({
      code: 'CONFLICT',
      message: 'Cannot remove ADMIN role from the last active administrator',
      fieldErrors: { roles: 'At least one active ADMIN must remain' },
      status: 0,
    });
  });

  it('handles network errors without a response', () => {
    const netErr = { isAxiosError: true, message: 'Network Error' };
    expect(parseApiError(netErr)).toEqual({
      code: 'NETWORK_ERROR',
      message: 'Unable to reach the server. Please check your connection and try again.',
      fieldErrors: {},
      status: 0,
    });
  });
});

describe('Axios single-flight 401 refresh and CSRF interceptor', () => {
  beforeEach(() => {
    setAccessToken(null);
    setAuthFailureHandler(null);
    document.cookie = 'XSRF-TOKEN=; Max-Age=0; path=/';
    vi.restoreAllMocks();
  });

  it('attaches X-XSRF-TOKEN header on mutating requests', async () => {
    document.cookie = 'XSRF-TOKEN=test-csrf-123; path=/';
    let seenHeaders = null;
    const origAdapter = apiClient.defaults.adapter;

    apiClient.defaults.adapter = async (config) => {
      seenHeaders = config.headers;
      return {
        data: { ok: true },
        status: 200,
        statusText: 'OK',
        headers: {},
        config,
      };
    };

    try {
      await apiClient.patch('/clinic', { timezone: 'UTC' });
      expect(seenHeaders['X-XSRF-TOKEN']).toBe('test-csrf-123');
    } finally {
      apiClient.defaults.adapter = origAdapter;
    }
  });

  it('performs a single-flight refresh on concurrent 401s and retries each request once', async () => {
    setAccessToken('expired-token');
    let refreshCalls = 0;
    const requestAttempts = {};

    const origAdapter = apiClient.defaults.adapter;
    const origRefreshAdapter = refreshClient.defaults.adapter;

    refreshClient.defaults.adapter = async (config) => {
      refreshCalls += 1;
      await new Promise((r) => setTimeout(r, 15));
      return {
        status: 200,
        statusText: 'OK',
        headers: {},
        data: { accessToken: 'fresh-token', user: { id: 'u1' } },
        config,
      };
    };

    apiClient.defaults.adapter = async (config) => {
      const key = config.url;
      requestAttempts[key] = (requestAttempts[key] || 0) + 1;
      const auth = config.headers?.get ? config.headers.get('Authorization') : config.headers?.Authorization;

      if (auth !== 'Bearer fresh-token') {
        const err = new Error('Unauthorized');
        err.isAxiosError = true;
        err.config = config;
        err.response = {
          status: 401,
          data: {
            success: false,
            error: { code: 'UNAUTHENTICATED', message: 'Token expired', details: {} },
          },
        };
        throw err;
      }

      return {
        data: { url: key, ok: true },
        status: 200,
        statusText: 'OK',
        headers: {},
        config,
      };
    };

    try {
      const [r1, r2] = await Promise.all([
        apiClient.get('/auth/sessions'),
        apiClient.get('/auth/me'),
      ]);

      expect(refreshCalls).toBe(1);
      expect(r1.data.ok).toBe(true);
      expect(r2.data.ok).toBe(true);
      expect(requestAttempts['/auth/sessions']).toBe(2);
      expect(requestAttempts['/auth/me']).toBe(2);
      expect(getAccessToken()).toBe('fresh-token');
    } finally {
      refreshClient.defaults.adapter = origRefreshAdapter;
      apiClient.defaults.adapter = origAdapter;
    }
  });

  it('clears token and triggers authFailureHandler when refresh fails', async () => {
    const onAuthFailure = vi.fn();
    setAccessToken('expired-token');
    setAuthFailureHandler(onAuthFailure);

    const origAdapter = apiClient.defaults.adapter;
    const origRefreshAdapter = refreshClient.defaults.adapter;

    refreshClient.defaults.adapter = async (config) => {
      const err = new Error('Unauthorized');
      err.isAxiosError = true;
      err.config = config;
      err.response = { status: 401, data: { success: false, error: { code: 'UNAUTHENTICATED', message: 'Expired', details: {} } } };
      throw err;
    };

    apiClient.defaults.adapter = async (config) => {
      const err = new Error('Unauthorized');
      err.isAxiosError = true;
      err.config = config;
      err.response = {
        status: 401,
        data: {
          success: false,
          error: { code: 'UNAUTHENTICATED', message: 'Invalid token', details: {} },
        },
      };
      throw err;
    };

    try {
      await expect(apiClient.get('/auth/sessions')).rejects.toMatchObject({
        code: 'UNAUTHENTICATED',
        status: 401,
      });
      expect(getAccessToken()).toBeNull();
      expect(onAuthFailure).toHaveBeenCalledTimes(1);
    } finally {
      refreshClient.defaults.adapter = origRefreshAdapter;
      apiClient.defaults.adapter = origAdapter;
    }
  });

  it('never attempts refresh on /auth/login 401', async () => {
    const onAuthFailure = vi.fn();
    setAuthFailureHandler(onAuthFailure);
    let refreshCalls = 0;

    const origAdapter = apiClient.defaults.adapter;
    const origRefreshAdapter = refreshClient.defaults.adapter;

    refreshClient.defaults.adapter = async (config) => {
      refreshCalls += 1;
      return { status: 200, statusText: 'OK', headers: {}, data: {}, config };
    };

    apiClient.defaults.adapter = async (config) => {
      const err = new Error('Unauthorized');
      err.isAxiosError = true;
      err.config = config;
      err.response = {
        status: 401,
        data: {
          success: false,
          error: { code: 'UNAUTHENTICATED', message: 'Invalid credentials', details: {} },
        },
      };
      throw err;
    };

    try {
      await expect(
        apiClient.post('/auth/login', { email: 'a@b.com', password: 'wrong' })
      ).rejects.toMatchObject({ message: 'Invalid credentials', status: 401 });
      expect(refreshCalls).toBe(0);
      expect(onAuthFailure).not.toHaveBeenCalled();
    } finally {
      refreshClient.defaults.adapter = origRefreshAdapter;
      apiClient.defaults.adapter = origAdapter;
    }
  });
});
