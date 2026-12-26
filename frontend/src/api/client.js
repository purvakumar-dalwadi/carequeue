import axios, { AxiosHeaders } from 'axios';

export const API_BASE = import.meta.env.VITE_API_BASE_URL || '/api/v1';

let accessToken = null;
let refreshPromise = null;
let authFailureHandler = null;

export function setAccessToken(token) {
  accessToken = token || null;
}

export function getAccessToken() {
  return accessToken;
}

export function setAuthFailureHandler(handler) {
  authFailureHandler = typeof handler === 'function' ? handler : null;
}

export function getCookie(name) {
  if (typeof document === 'undefined') return null;
  const parts = document.cookie ? document.cookie.split('; ') : [];
  for (const part of parts) {
    const eqIndex = part.indexOf('=');
    if (eqIndex === -1) continue;
    const key = part.slice(0, eqIndex);
    if (key === name) {
      const raw = part.slice(eqIndex + 1);
      try {
        return decodeURIComponent(raw);
      } catch {
        return raw;
      }
    }
  }
  return null;
}

function normalizeFieldErrors(details) {
  if (!details || typeof details !== 'object' || Array.isArray(details)) {
    return {};
  }
  const out = {};
  for (const [key, value] of Object.entries(details)) {
    if (value == null) continue;
    out[key] = typeof value === 'string' ? value : String(value);
  }
  return out;
}

/**
 * Normalizes SRS §10.4 error envelopes ({ success, data, error: { code, message, details }, timestamp }),
 * Axios error objects, and fallback errors into { code, message, fieldErrors, status }.
 */
export function parseApiError(input) {
  const response = input?.response;
  const status = response?.status ?? input?.status ?? 0;
  const body = response?.data ?? (input && !response && input.error ? input : null);

  if (body && typeof body === 'object') {
    const envelopeError = body.error;
    if (envelopeError && typeof envelopeError === 'object') {
      const code = envelopeError.code || (status ? `HTTP_${status}` : 'UNKNOWN_ERROR');
      const message =
        envelopeError.message ||
        (status ? `Request failed (${status})` : 'An unexpected error occurred.');
      return {
        code,
        message,
        fieldErrors: normalizeFieldErrors(envelopeError.details),
        status,
      };
    }

    if (body.message || body.fieldErrors || body.code) {
      return {
        code: body.code || (status ? `HTTP_${status}` : 'UNKNOWN_ERROR'),
        message: body.message || (status ? `Request failed (${status})` : 'Request failed.'),
        fieldErrors: normalizeFieldErrors(body.fieldErrors || body.details),
        status,
      };
    }
  }

  if (input?.isAxiosError && !response) {
    return {
      code: 'NETWORK_ERROR',
      message: 'Unable to reach the server. Please check your connection and try again.',
      fieldErrors: {},
      status: 0,
    };
  }

  return {
    code: input?.code || (status ? `HTTP_${status}` : 'UNKNOWN_ERROR'),
    message: input?.message || (status ? `Request failed (${status})` : 'Request failed.'),
    fieldErrors: normalizeFieldErrors(input?.fieldErrors),
    status,
  };
}

function toApiError(error) {
  const parsed = parseApiError(error);
  const err = new Error(parsed.message);
  err.name = 'ApiError';
  err.code = parsed.code;
  err.status = parsed.status;
  err.fieldErrors = parsed.fieldErrors;
  if (error?.response) {
    err.response = error.response;
  }
  return err;
}

const MUTATING_METHODS = new Set(['POST', 'PUT', 'PATCH', 'DELETE']);
const NO_REFRESH_PATHS = ['/auth/login', '/auth/register', '/auth/refresh', '/auth/logout'];

function shouldSkipRefresh(url = '') {
  const normalized = String(url).replace(/^https?:\/\/[^/]+/, '');
  return NO_REFRESH_PATHS.some(
    (prefix) => normalized.startsWith(prefix) || normalized.startsWith(`${API_BASE}${prefix}`)
  );
}

function attachCsrfHeader(headers, method) {
  if (!MUTATING_METHODS.has(String(method || 'GET').toUpperCase())) return;
  const xsrf = getCookie('XSRF-TOKEN');
  if (xsrf && !headers.has('X-XSRF-TOKEN')) {
    headers.set('X-XSRF-TOKEN', xsrf);
  }
}

export const apiClient = axios.create({
  baseURL: API_BASE,
  withCredentials: true,
  headers: {
    Accept: 'application/json',
  },
});

export const refreshClient = axios.create({
  baseURL: API_BASE,
  withCredentials: true,
  headers: {
    Accept: 'application/json',
  },
});

apiClient.interceptors.request.use((config) => {
  const headers = AxiosHeaders.from(config.headers);

  if (accessToken && !headers.has('Authorization')) {
    headers.set('Authorization', `Bearer ${accessToken}`);
  }

  attachCsrfHeader(headers, config.method);
  config.headers = headers;
  return config;
});

/**
 * Single-flight refresh call using the HttpOnly refresh cookie.
 * Concurrent callers await the same in-flight promise.
 */
export function refreshAccessToken() {
  if (!refreshPromise) {
    const headers = new AxiosHeaders();
    attachCsrfHeader(headers, 'POST');
    refreshPromise = refreshClient
      .post('/auth/refresh', null, { headers })
      .then((res) => {
        const data = res?.data;
        if (!data?.accessToken) {
          setAccessToken(null);
          return null;
        }
        setAccessToken(data.accessToken);
        return data;
      })
      .catch(() => {
        setAccessToken(null);
        return null;
      })
      .finally(() => {
        refreshPromise = null;
      });
  }
  return refreshPromise;
}

apiClient.interceptors.response.use(
  (response) => response,
  async (error) => {
    const originalRequest = error?.config;
    const status = error?.response?.status;

    if (
      status === 401 &&
      originalRequest &&
      !originalRequest._retry &&
      !originalRequest._skipAuthRefresh &&
      !shouldSkipRefresh(originalRequest.url)
    ) {
      originalRequest._retry = true;
      const refreshed = await refreshAccessToken();

      if (refreshed?.accessToken) {
        const retryHeaders = AxiosHeaders.from(originalRequest.headers);
        retryHeaders.set('Authorization', `Bearer ${refreshed.accessToken}`);
        originalRequest.headers = retryHeaders;
        return apiClient(originalRequest);
      }

      setAccessToken(null);
      if (authFailureHandler) {
        authFailureHandler();
      }
    }

    return Promise.reject(toApiError(error));
  }
);

function unwrap(promise) {
  return promise.then((res) => (res.status === 204 ? null : res.data));
}

export const authApi = {
  register: (payload) =>
    unwrap(apiClient.post('/auth/register', payload, { _skipAuthRefresh: true })),
  login: (payload) =>
    unwrap(apiClient.post('/auth/login', payload, { _skipAuthRefresh: true })),
  refresh: () => refreshAccessToken(),
  logout: () => unwrap(apiClient.post('/auth/logout', null, { _skipAuthRefresh: true })),
  logoutAll: () => unwrap(apiClient.post('/auth/logout-all')),
  me: () => unwrap(apiClient.get('/auth/me')),
  listSessions: () => unwrap(apiClient.get('/auth/sessions')),
  revokeSession: (id) => unwrap(apiClient.delete(`/auth/sessions/${id}`)),
  revokeOtherSessions: () => unwrap(apiClient.post('/auth/sessions/revoke-others')),
};

export const clinicApi = {
  get: () => unwrap(apiClient.get('/clinic', { _skipAuthRefresh: true })),
  update: (payload) => unwrap(apiClient.put('/clinic', payload)),
  patch: (payload) => unwrap(apiClient.patch('/clinic', payload)),
};

export const adminUsersApi = {
  list: (params = {}) => {
    const clean = {};
    for (const [key, value] of Object.entries(params)) {
      if (value !== undefined && value !== null && value !== '') {
        clean[key] = value;
      }
    }
    return unwrap(apiClient.get('/admin/users', { params: clean }));
  },
  create: (payload) => unwrap(apiClient.post('/admin/users', payload)),
  update: (id, payload) => unwrap(apiClient.put(`/admin/users/${id}`, payload)),
  updateRoles: (id, roles) => unwrap(apiClient.put(`/admin/users/${id}/roles`, { roles })),
  updateStatus: (id, status) => unwrap(apiClient.patch(`/admin/users/${id}/status`, { status })),
};