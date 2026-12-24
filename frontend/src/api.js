const TOKEN_KEY = 'acqas_token';
const AI_SETTINGS_KEY = 'acqas_ai_settings';

export function getStoredToken() {
  return localStorage.getItem(TOKEN_KEY) || '';
}

export function setStoredToken(token) {
  if (token) {
    localStorage.setItem(TOKEN_KEY, token);
  } else {
    localStorage.removeItem(TOKEN_KEY);
  }
}

export function getAiSettings() {
  try {
    const raw = localStorage.getItem(AI_SETTINGS_KEY);
    return raw ? JSON.parse(raw) : { provider: 'auto', apiKey: '', model: '' };
  } catch {
    return { provider: 'auto', apiKey: '', model: '' };
  }
}

export function saveAiSettings(settings) {
  localStorage.setItem(AI_SETTINGS_KEY, JSON.stringify(settings));
}

async function request(path, options = {}) {
  const token = getStoredToken();
  const headers = { ...(options.headers || {}) };
  if (token) {
    headers.Authorization = `Bearer ${token}`;
  }
  if (!(options.body instanceof FormData) && !headers['Content-Type']) {
    headers['Content-Type'] = 'application/json';
  }

  const res = await fetch(path, { ...options, headers });
  if (res.status === 204) {
    return null;
  }

  const text = await res.text();
  let data = null;
  try {
    data = text ? JSON.parse(text) : null;
  } catch {
    data = { error: text || 'Unexpected server response' };
  }

  if (!res.ok) {
    const err = new Error(data?.error || `Request failed (${res.status})`);
    err.status = res.status;
    throw err;
  }
  return data;
}

export const api = {
  register: (payload) =>
    request('/api/auth/register', { method: 'POST', body: JSON.stringify(payload) }),
  login: (payload) =>
    request('/api/auth/login', { method: 'POST', body: JSON.stringify(payload) }),
  logout: () => request('/api/auth/logout', { method: 'POST' }),
  me: () => request('/api/auth/me'),

  listHistory: () => request('/api/analyses'),
  getAnalysis: (id) => request(`/api/analyses/${id}`),
  deleteAnalysis: (id) => request(`/api/analyses/${id}`, { method: 'DELETE' }),
  compareRuns: (baselineId, currentId) =>
    request(`/api/analyses/compare?baselineId=${baselineId}&currentId=${currentId}`),

  analyzeCode: ({ title, filename, code, aiSettings }) =>
    request('/api/analyses', {
      method: 'POST',
      body: JSON.stringify({
        title,
        filename,
        code,
        aiProvider: aiSettings?.provider || 'auto',
        aiApiKey: aiSettings?.apiKey || '',
        aiModel: aiSettings?.model || '',
      }),
    }),

  uploadAndAnalyze: ({ file, title, aiSettings }) => {
    const form = new FormData();
    form.append('file', file);
    if (title) form.append('title', title);
    if (aiSettings?.provider) form.append('aiProvider', aiSettings.provider);
    if (aiSettings?.apiKey) form.append('aiApiKey', aiSettings.apiKey);
    if (aiSettings?.model) form.append('aiModel', aiSettings.model);
    return request('/api/analyses/upload', { method: 'POST', body: form });
  },
};
