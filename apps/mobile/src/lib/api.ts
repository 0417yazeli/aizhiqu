import Constants from 'expo-constants';
import * as SecureStore from 'expo-secure-store';
import { Platform } from 'react-native';

import type { ApiErrorBody, AuthSession } from '@/lib/types';

const SESSION_KEY = 'zhiqu.auth.session.v1';
const REQUEST_TIMEOUT_MS = 12_000;

function resolveApiBaseUrl() {
  const configured = process.env.EXPO_PUBLIC_API_URL?.trim();
  if (configured) return configured.replace(/\/$/, '');
  if (Platform.OS === 'web') return 'http://localhost:8080';
  const developmentHost = Constants.expoConfig?.hostUri?.split(':')[0];
  if (developmentHost) return `http://${developmentHost}:8080`;
  return Platform.OS === 'android' ? 'http://10.0.2.2:8080' : 'http://localhost:8080';
}

export const API_BASE_URL = resolveApiBaseUrl();
export const apiUrl = (path: string) => path.startsWith('http') ? path : `${API_BASE_URL}${path}`;

export class ApiClientError extends Error {
  status: number;
  code: string;
  fieldErrors: Record<string, string>;
  details: Record<string, unknown>;

  constructor(status: number, body: ApiErrorBody) {
    super(body.message || '请求失败，请稍后重试');
    this.status = status;
    this.code = body.code || 'REQUEST_FAILED';
    this.fieldErrors = body.fieldErrors || {};
    this.details = body.details || {};
  }
}

let currentSession: AuthSession | null = null;
let refreshPromise: Promise<AuthSession | null> | null = null;
const listeners = new Set<(session: AuthSession | null) => void>();

async function fetchWithTimeout(input: RequestInfo | URL, init: RequestInit = {}) {
  const controller = new AbortController();
  const timeout = setTimeout(() => controller.abort(), REQUEST_TIMEOUT_MS);
  const abortFromCaller = () => controller.abort();
  init.signal?.addEventListener('abort', abortFromCaller, { once: true });
  if (init.signal?.aborted) controller.abort();
  try {
    return await fetch(input, { ...init, signal: controller.signal });
  } catch (error) {
    if (controller.signal.aborted && !init.signal?.aborted) {
      throw new ApiClientError(408, { code: 'REQUEST_TIMEOUT', message: '服务响应超时，请稍后重试' });
    }
    throw error;
  } finally {
    clearTimeout(timeout);
    init.signal?.removeEventListener('abort', abortFromCaller);
  }
}

async function storageGet() {
  if (Platform.OS === 'web') {
    return typeof window === 'undefined' ? null : window.localStorage.getItem(SESSION_KEY);
  }
  return SecureStore.getItemAsync(SESSION_KEY);
}

async function storageSet(value: string | null) {
  if (Platform.OS === 'web') {
    if (typeof window === 'undefined') return;
    if (value === null) window.localStorage.removeItem(SESSION_KEY);
    else window.localStorage.setItem(SESSION_KEY, value);
    return;
  }
  if (value === null) await SecureStore.deleteItemAsync(SESSION_KEY);
  else await SecureStore.setItemAsync(SESSION_KEY, value);
}

export async function initializeSession() {
  const stored = await storageGet();
  if (!stored) return null;
  try {
    currentSession = JSON.parse(stored) as AuthSession;
    return currentSession;
  } catch {
    await storageSet(null);
    return null;
  }
}

export function getSession() {
  return currentSession;
}

export function subscribeSession(listener: (session: AuthSession | null) => void) {
  listeners.add(listener);
  return () => {
    listeners.delete(listener);
  };
}

export async function setSession(session: AuthSession | null) {
  currentSession = session;
  await storageSet(session ? JSON.stringify(session) : null);
  listeners.forEach((listener) => listener(session));
}

async function parseResponse<T>(response: Response): Promise<T> {
  if (response.status === 204) return undefined as T;
  const text = await response.text();
  if (!response.ok) {
    let body: ApiErrorBody = {};
    try {
      body = text ? (JSON.parse(text) as ApiErrorBody) : {};
    } catch {
      body = {};
    }
    throw new ApiClientError(response.status, body);
  }
  return (text ? JSON.parse(text) : null) as T;
}

async function refreshSession() {
  if (!currentSession) return null;
  if (refreshPromise) return refreshPromise;
  refreshPromise = (async () => {
    try {
      const response = await fetchWithTimeout(`${API_BASE_URL}/api/auth/refresh`, {
        method: 'POST',
        headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify({ refreshToken: currentSession?.refreshToken }),
      });
      const session = await parseResponse<AuthSession>(response);
      await setSession(session);
      return session;
    } catch {
      await setSession(null);
      return null;
    } finally {
      refreshPromise = null;
    }
  })();
  return refreshPromise;
}

type ApiOptions = Omit<RequestInit, 'body'> & {
  body?: unknown;
  auth?: 'required' | 'optional' | 'none';
  retryAfterRefresh?: boolean;
};

export async function apiRequest<T>(path: string, options: ApiOptions = {}): Promise<T> {
  const authMode = options.auth ?? 'required';
  const headers = new Headers(options.headers);
  headers.set('Accept', 'application/json');
  if (options.body !== undefined) headers.set('Content-Type', 'application/json');
  if (authMode !== 'none' && currentSession) {
    headers.set('Authorization', `Bearer ${currentSession.accessToken}`);
  }
  if (authMode === 'required' && !currentSession) {
    throw new ApiClientError(401, { code: 'UNAUTHORIZED', message: '请先登录' });
  }

  const response = await fetchWithTimeout(`${API_BASE_URL}${path}`, {
    ...options,
    headers,
    body: options.body === undefined ? undefined : JSON.stringify(options.body),
  });

  if (response.status === 401 && authMode !== 'none' && options.retryAfterRefresh !== false) {
    const refreshed = await refreshSession();
    if (refreshed) return apiRequest<T>(path, { ...options, retryAfterRefresh: false });
  }
  return parseResponse<T>(response);
}

export async function apiFormRequest<T>(path: string, body: FormData): Promise<T> {
  if (!currentSession) throw new ApiClientError(401, { code: 'UNAUTHORIZED', message: '请先登录' });
  const response = await fetchWithTimeout(apiUrl(path), { method: 'POST', headers: { Accept: 'application/json', Authorization: `Bearer ${currentSession.accessToken}` }, body });
  if (response.status === 401) {
    const refreshed = await refreshSession();
    if (refreshed) return apiFormRequest<T>(path, body);
  }
  return parseResponse<T>(response);
}

export async function register(input: { username: string; password: string; nickname: string }) {
  const session = await apiRequest<AuthSession>('/api/auth/register', {
    method: 'POST',
    body: input,
    auth: 'none',
  });
  await setSession(session);
  return session;
}

export async function login(input: { username: string; password: string }) {
  const session = await apiRequest<AuthSession>('/api/auth/login', {
    method: 'POST',
    body: input,
    auth: 'none',
  });
  await setSession(session);
  return session;
}

export async function logout() {
  const refreshToken = currentSession?.refreshToken;
  if (refreshToken) {
    try {
      await apiRequest<void>('/api/auth/logout', {
        method: 'POST',
        body: { refreshToken },
        auth: 'none',
      });
    } finally {
      await setSession(null);
    }
  } else {
    await setSession(null);
  }
}

export function createRequestId() {
  if (typeof globalThis.crypto?.randomUUID === 'function') return globalThis.crypto.randomUUID();
  return 'xxxxxxxx-xxxx-4xxx-yxxx-xxxxxxxxxxxx'.replace(/[xy]/g, (char) => {
    const random = Math.floor(Math.random() * 16);
    const value = char === 'x' ? random : (random & 0x3) | 0x8;
    return value.toString(16);
  });
}
