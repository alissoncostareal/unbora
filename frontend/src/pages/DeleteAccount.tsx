import { useState } from 'react';
import { Link } from 'react-router-dom';

import { deleteMyAccount } from '../lib/api';
import { useAuth } from '../lib/auth';

export function DeleteAccountPage() {
  const { user, logout } = useAuth();
  const [confirmed, setConfirmed] = useState(false);
  const [busy, setBusy] = useState(false);
  const [done, setDone] = useState(false);
  const [error, setError] = useState('');

  async function remove() {
    if (!user?.token) return;
    setBusy(true);
    setError('');
    try {
      await deleteMyAccount(user.token);
      logout();
      setDone(true);
    } catch (err) {
      setError(err instanceof Error ? err.message : 'Não foi possível excluir. Entre de novo e tente.');
    } finally {
      setBusy(false);
    }
  }

  return (
    <main className="mx-auto max-w-xl px-5 py-14">
      <h1 className="font-display text-4xl font-extrabold">Excluir conta</h1>
      {done ? (
        <p className="mt-4">Sua conta foi excluída.</p>
      ) : (
        <>
          <p className="mt-4 leading-7">Sua conta, visitas e favoritos são apagados na hora. Não dá para desfazer.</p>
          {user ? (
            <div className="mt-8 space-y-5">
              <label className="flex items-center gap-3">
                <input type="checkbox" checked={confirmed} onChange={(event) => setConfirmed(event.target.checked)} />
                Quero excluir a conta {user.email}
              </label>
              <button
                type="button"
                disabled={!confirmed || busy}
                onClick={() => void remove()}
                className="press h-12 rounded-full bg-red-700 px-8 font-bold text-white disabled:opacity-40"
              >
                {busy ? 'Excluindo…' : 'Excluir conta'}
              </button>
              {error ? <p className="text-red-700">{error}</p> : null}
            </div>
          ) : (
            <p className="mt-8">
              <Link className="underline" to="/login">Entre na sua conta</Link> e volte a esta página.
            </p>
          )}
        </>
      )}
    </main>
  );
}
