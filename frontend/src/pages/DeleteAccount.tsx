import { useState } from 'react';
import { Link } from 'react-router-dom';

import { deleteMyAccount } from '../lib/api';
import { useAuth } from '../lib/auth';
import { AccountError, AccountShell } from '../components/AccountShell';
import { Rich } from '../components/Rich';
import { t } from '../lib/i18n';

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
      setError(err instanceof Error ? err.message : t('Não foi possível excluir. Entre de novo e tente.'));
    } finally {
      setBusy(false);
    }
  }

  if (done) {
    return (
      <AccountShell title={t('Sua conta foi excluída.')}>
        <div className="ac-stack"><Link to="/home" className="ac-btn">{t('Ir para o início')}</Link></div>
      </AccountShell>
    );
  }
  return (
    <AccountShell title={t('Excluir conta')} lead={t('Sua conta, visitas e favoritos são apagados na hora. Não dá para desfazer.')}>
      {user ? (
        <div className="ac-stack">
          <label className="ac-check">
            <input type="checkbox" checked={confirmed} onChange={(event) => setConfirmed(event.target.checked)} />
            {t('Quero excluir a conta {email}', { email: user.email })}
          </label>
          <AccountError>{error}</AccountError>
          <button type="button" disabled={!confirmed || busy} onClick={() => void remove()} className="ac-btn">
            {busy ? t('Excluindo…') : t('Excluir conta')}
          </button>
        </div>
      ) : (
        <p className="mt-8">
          <Rich text="{login} e volte a esta página." parts={{ login: <Link className="ac-link" to="/login">{t('Entre na sua conta')}</Link> }} />
        </p>
      )}
    </AccountShell>
  );
}
