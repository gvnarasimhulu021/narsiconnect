const RAW_API_BASE = (import.meta.env.VITE_API_URL || import.meta.env.VITE_API_BASE || '').trim().replace(/\/$/, '');
const API_BASE = RAW_API_BASE || (import.meta.env.DEV ? 'http://localhost:8080' : '');

export function getToken() {
  return localStorage.getItem('nc_token');
}
export function setToken(token) {
  if (token) localStorage.setItem('nc_token', token);
  else localStorage.removeItem('nc_token');
}
export function getStoredUser() {
  try { return JSON.parse(localStorage.getItem('nc_user') || 'null'); } catch { return null; }
}
export function setStoredUser(user) {
  if (user) localStorage.setItem('nc_user', JSON.stringify(user));
  else localStorage.removeItem('nc_user');
}

export async function api(path, options = {}) {
  const headers = { ...(options.headers || {}) };
  const token = getToken();
  if (token) headers['Authorization'] = `Bearer ${token}`;
  if (!(options.body instanceof FormData) && options.body && !headers['Content-Type']) {
    headers['Content-Type'] = 'application/json';
  }
  const res = await fetch(`${API_BASE}${path}`, { ...options, headers });
  const text = await res.text();
  let data = null;
  try { data = text ? JSON.parse(text) : null; } catch { data = text; }
  if (!res.ok) {
    const msg = (data && data.message) || res.statusText || 'Request failed';
    const err = new Error(msg);
    err.status = res.status;
    throw err;
  }
  return data;
}

export function fileUrl(url) {
  if (!url) return '';
  if (url.startsWith('http') || url.startsWith('data:') || url.startsWith('blob:')) return url;
  return `${API_BASE}${url}`;
}

export function wsUrl() {
  // Prefer explicit API URL. This also ensures https -> wss automatically.
  const base = API_BASE || window.location.origin;
  const u = new URL(base);
  u.protocol = u.protocol === 'https:' ? 'wss:' : 'ws:';
  u.pathname = '/ws';
  u.search = '';
  u.hash = '';
  return u.toString();
}
