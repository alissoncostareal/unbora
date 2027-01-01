import { useEffect, useState } from 'react';
import { Link, useSearchParams } from 'react-router-dom';
import { AccountShell } from '../components/AccountShell';
import { confirmAccount } from '../lib/api';
import { t } from '../lib/i18n';

export function ConfirmAccountPage() {
  const [searchParams] = useSearchParams();
  const token = searchParams.get('token') || '';

  const [loading, setLoading] = useState(true);
  const [success, setSuccess] = useState(false);
  const [message, setMessage] = useState('');
  const [error, setError] = useState<string | null>(null);

  useEffect(() => {
    if (!token) {
      setLoading(false);
      setError(t('Token de confirmação ausente.'));
      return;
    }

    confirmAccount(token)
      .then((res) => {
        setSuccess(true);
        setMessage(t(res.message) || t('Conta confirmada com sucesso!'));
      })
      .catch((err) => {
        setError(err instanceof Error ? err.message : t('Falha ao confirmar a conta.'));
      })
      .finally(() => {
        setLoading(false);
      });
  }, [token]);

  if (loading) return <AccountShell title={t('Confirmando sua conta...')} />;
  if (success) {
    return (
      <AccountShell title={t('E-mail Confirmado')} lead={message}>
        <div className="ac-stack">
          <Link to="/home" className="ac-btn">{t('Começar a Explorar')}</Link>
          <Link to="/login" className="ac-btn is-quiet">{t('Fazer Login')}</Link>
        </div>
      </AccountShell>
    );
  }
  return (
    <AccountShell
      title={t('Link Expirado ou Inválido')}
      lead={error || t('Não foi possível confirmar sua conta com este link. Se você já confirmou anteriormente, basta fazer login.')}
    >
      <div className="ac-stack"><Link to="/login" className="ac-btn">{t('Ir para o Login')}</Link></div>
    </AccountShell>
  );
}
