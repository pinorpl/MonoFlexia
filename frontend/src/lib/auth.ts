const TOKEN_KEY = 'mf_token';

export function getToken(): string | null {
  if (typeof window === 'undefined') return null;
  return localStorage.getItem(TOKEN_KEY);
}

export function setToken(token: string): void {
  localStorage.setItem(TOKEN_KEY, token);
}

export function clearToken(): void {
  localStorage.removeItem(TOKEN_KEY);
}

export function parsePayload(token: string): Record<string, unknown> {
  try {
    return JSON.parse(atob(token.split('.')[1])) as Record<string, unknown>;
  } catch {
    return {};
  }
}

export function getRoles(token: string): string[] {
  const payload = parsePayload(token);
  return Array.isArray(payload.roles) ? (payload.roles as string[]) : [];
}

export function isExpired(token: string): boolean {
  const payload = parsePayload(token);
  if (!payload.exp) return true;
  return Date.now() / 1000 > (payload.exp as number);
}
