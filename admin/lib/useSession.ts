'use client';

import { useMemo, useSyncExternalStore } from 'react';

import { AUTH_SESSION_KEY, type AdminSession } from '@/lib/auth';

const never = () => () => {};
const read = () => localStorage.getItem(AUTH_SESSION_KEY);
const onServer = () => null;

/** Quem esta usando o painel. No servidor e sempre ninguem, para a pagina pronta bater com a do navegador. */
export function useSession(): AdminSession | null {
  const raw = useSyncExternalStore(never, read, onServer);
  return useMemo(() => {
    try {
      return raw ? (JSON.parse(raw) as AdminSession) : null;
    } catch {
      return null;
    }
  }, [raw]);
}
