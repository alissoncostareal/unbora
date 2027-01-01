'use client';

import { useRouter, useSearchParams } from 'next/navigation';
import { FormEvent, Suspense, useState } from 'react';

import { Button } from '@/components/ui/Button';
import { Field } from '@/components/ui/Field';
import { setAdminSession } from '@/lib/auth';
import { getApiBaseUrl } from '@/lib/api';

const API_BASE_URL = getApiBaseUrl();

function getSafeNextPath(raw: string | null): string {
  if (!raw) return '/';
  const trimmed = raw.trim();
  if (
    !trimmed.startsWith('/') ||
    trimmed.startsWith('//') ||
    trimmed.startsWith('/\\') ||
    trimmed.includes('://') ||
    trimmed.toLowerCase().startsWith('/javascript:')
  ) {
    return '/';
  }
  return trimmed;
}

function LoginForm() {
  const router = useRouter();
  const searchParams = useSearchParams();
  const nextPath = getSafeNextPath(searchParams.get('next'));
  const [email, setEmail] = useState('');
  const [password, setPassword] = useState('');
  const [showPassword, setShowPassword] = useState(false);
  const [error, setError] = useState<string | null>(null);
  const [loading, setLoading] = useState(false);

  async function onSubmit(event: FormEvent) {
    event.preventDefault();
    setLoading(true);
    setError(null);

    try {
      const response = await fetch(`${API_BASE_URL}/admin/auth/login`, {
        method: 'POST',
        headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify({ email, password }),
      });

      const data = await response.json().catch(() => ({}));
      if (!response.ok) {
        const message = Array.isArray(data.message)
          ? data.message.join(', ')
          : typeof data.message === 'string'
            ? data.message
            : 'E-mail ou senha inválidos.';
        throw new Error(message);
      }

      setAdminSession(data);
      router.replace(nextPath);
      router.refresh();
    } catch (e) {
      setError(e instanceof Error ? e.message : 'Erro ao entrar');
    } finally {
      setLoading(false);
    }
  }

  return (
    <main className="grid min-h-dvh place-items-center px-5 py-10">
      <div className="w-full max-w-sm">
        <p className="font-display text-[1.7rem] leading-none font-extrabold tracking-[-0.04em]">unbora.</p>
        <h1 className="mt-10 text-4xl">Entrar no painel</h1>
        <p className="mt-3 text-muted">Acesso da equipe do Unbora.</p>

        <form className="mt-8 grid gap-5" onSubmit={onSubmit}>
          <Field label="E-mail">
            <input className="field min-h-[52px]" type="email" required value={email} onChange={(event) => setEmail(event.target.value)} autoComplete="email" autoFocus />
          </Field>
          <div className="grid gap-1.5">
            <label className="font-medium" htmlFor="password">Senha</label>
            <div className="relative">
              <input id="password" className="field min-h-[52px] pr-24" type={showPassword ? 'text' : 'password'} required value={password} onChange={(event) => setPassword(event.target.value)} autoComplete="current-password" />
              <button type="button" onClick={() => setShowPassword((current) => !current)} className="absolute inset-y-0 right-1 rounded-lg px-3 font-medium text-muted hover:text-ink">
                {showPassword ? 'Ocultar' : 'Mostrar'}
              </button>
            </div>
          </div>
          {error ? <p role="alert" className="text-danger">{error}</p> : null}
          <Button type="submit" disabled={loading} className="min-h-[52px]">{loading ? 'Entrando...' : 'Entrar'}</Button>
        </form>

        <p className="mt-10 text-muted">
          Tem um bar ou restaurante? <a className="link" href="https://business.unbora.com.br/login">Painel do lojista</a>
        </p>
      </div>
    </main>
  );
}

export default function LoginPage() {
  return <Suspense><LoginForm /></Suspense>;
}
