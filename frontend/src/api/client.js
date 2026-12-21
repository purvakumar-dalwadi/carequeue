const rawOrigin = (import.meta.env.VITE_API_BASE_URL || '').trim().replace(/\/+$/, '');
const API_BASE = rawOrigin.endsWith('/api/v1') ? rawOrigin : `${rawOrigin}/api/v1`;
let accessToken = null;
let refreshPromise = null;

export function setAccessToken(token) {
  accessToken = token || null;
}

export function getAccessToken() {
  return accessToken;
}

function getCookie(name) {
  const parts = document.cookie ? document.cookie.split('; ') : [];
  for (const part of parts) {
    const eqIndex = part.indexOf('=');
    if (eqIndex === -1) continue;
    const key = part.slice(0, eqIndex);
    if (key === name) {
      return decodeURIComponent(part.slice(eqIndex + 1));
    }
  }
  return null;
}

async function parseError(response) {
  try {
    const data = await response.json();
    const err = new Error(data.message || `Request failed (${response.status})`);
    err.status = response.status;
    err.fieldErrors = data.fieldErrors || {};
    return err;
  } catch {
    const err = new Error(`Request failed (${response.status})`);
    err.status = response.status;
    err.fieldErrors = {};
    return err;
  }
}

export async function refreshAccessToken() {
  if (!refreshPromise) {
    refreshPromise = fetch(`${API_BASE}/auth/refresh`, {
      method: 'POST',
      credentials: 'include',
    })
      .then(async (res) => {
        if (!res.ok) {
          setAccessToken(null);
          return null;
        }
        const data = await res.json();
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

export async function apiRequest(path, options = {}, retryOn401 = true) {
  const method = (options.method || 'GET').toUpperCase();
  const headers = {
    ...(options.body ? { 'Content-Type': 'application/json' } : {}),
    ...(options.headers || {}),
  };

  if (accessToken && !headers.Authorization) {
    headers.Authorization = `Bearer ${accessToken}`;
  }

  if (['POST', 'PUT', 'PATCH', 'DELETE'].includes(method)) {
    const xsrf = getCookie('XSRF-TOKEN');
    if (xsrf && !headers['X-XSRF-TOKEN']) {
      headers['X-XSRF-TOKEN'] = xsrf;
    }
  }

  const response = await fetch(`${API_BASE}${path}`, {
    credentials: 'include',
    ...options,
    method,
    headers,
  });

  if (
    response.status === 401 &&
    retryOn401 &&
    !path.startsWith('/auth/login') &&
    !path.startsWith('/auth/register') &&
    !path.startsWith('/auth/refresh')
  ) {
    const refreshed = await refreshAccessToken();
    if (refreshed?.accessToken) {
      return apiRequest(path, options, false);
    }
  }

  if (!response.ok) {
    throw await parseError(response);
  }

  if (response.status === 204) {
    return null;
  }
  return response.json();
}

export const authApi = {
  register: (payload) =>
    apiRequest('/auth/register', { method: 'POST', body: JSON.stringify(payload) }, false),
  login: (payload) =>
    apiRequest('/auth/login', { method: 'POST', body: JSON.stringify(payload) }, false),
  refresh: () => refreshAccessToken(),
  logout: () => apiRequest('/auth/logout', { method: 'POST' }, false),
  logoutAll: () => apiRequest('/auth/logout-all', { method: 'POST' }),
  me: () => apiRequest('/auth/me'),
  listSessions: () => apiRequest('/auth/sessions'),
  revokeSession: (id) => apiRequest(`/auth/sessions/${id}`, { method: 'DELETE' }),
  revokeOtherSessions: () => apiRequest('/auth/sessions/revoke-others', { method: 'POST' }),
};

export const clinicApi = {
  get: () => apiRequest('/clinic', {}, false),
  update: (payload) =>
    apiRequest('/clinic', { method: 'PUT', body: JSON.stringify(payload) }),
};