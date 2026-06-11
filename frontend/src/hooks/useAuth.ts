'use client';
import { useState, useEffect, useCallback } from 'react';
import { getToken, setToken, clearToken, getRoles, isExpired } from '@/lib/auth';
import type { AuthResponse } from '@/lib/types';

export function useAuth() {
  const [token, setTokenState] = useState<string | null>(null);
  const [roles, setRoles] = useState<string[]>([]);
  const [loading, setLoading] = useState(true);

  useEffect(() => {
    const t = getToken();
    if (t && !isExpired(t)) {
      setTokenState(t);
      setRoles(getRoles(t));
    }
    setLoading(false);
  }, []);

  const login = useCallback((response: AuthResponse) => {
    setToken(response.token);
    setTokenState(response.token);
    setRoles(response.roles);
  }, []);

  const logout = useCallback(() => {
    clearToken();
    setTokenState(null);
    setRoles([]);
  }, []);

  const isAdmin = roles.includes('ADMIN');
  const isAuthenticated = !!token;

  return { token, roles, isAdmin, isAuthenticated, loading, login, logout };
}
