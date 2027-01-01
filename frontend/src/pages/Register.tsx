import { useEffect, useState, type FormEvent } from 'react';
import { Link, useNavigate } from 'react-router-dom';

import { AccountError, AccountField, AccountShell } from '../components/AccountShell';
import { GoogleAuthButton } from '../components/GoogleAuthButton';
import { SEOHead } from '../components/SEOHead';
import { useAuth } from '../lib/auth';
import { t } from '../lib/i18n';

export function RegisterPage() {
  const navigate = useNavigate();
  const { register, loginGoogle } = useAuth();
  const [name, setName] = useState('');
  const [email, setEmail] = useState('');
  const [password, setPassword] = useState('');
  const [loading, setLoading] = useState(false);
  const [error, setError] = useState('');

  useEffect(() => { window.scrollTo(0, 0); }, []);

  async function enter(signUp: () => Promise<unknown>, failure: string) {
    setLoading(true);
    setError('');
    try {
      await signUp();
      navigate('/home');
    } catch (err) {
      setError(err instanceof Error ? err.message : failure);
    } finally {
      setLoading(false);
    }
  }

  function onSubmit(event: FormEvent) {
    event.preventDefault();
    void enter(() => register(name.trim(), email.trim(), password), t('Não foi possível criar a conta.'));
  }

  return (
    <>
      <SEOHead
        title={t('Cadastrar Conta Gratuita · Unbora')}
        description="Crie sua conta gratuita no Unbora para salvar lugares e registrar visitas."
        canonical="https://unbora.com.br/register"
        breadcrumbs={[
          { name: t('Início'), url: '/' },
          { name: t('Cadastrar'), url: '/register' },
        ]}
      />
      <AccountShell title={t('Crie sua conta no Unbora.')} lead={t('Guarde o momento e volte aos lugares que combinaram com você.')}>
        <form className="ac-form" onSubmit={onSubmit}>
          <AccountField label={t('Nome completo')} name="name" required autoComplete="name" value={name} onValue={setName} />
          <AccountField label={t('E-mail')} type="email" name="email" required autoComplete="email" value={email} onValue={setEmail} />
          <AccountField label={t('Senha de acesso')} type="password" name="password" required minLength={6} autoComplete="new-password" placeholder={t('Mínimo 6 caracteres')} value={password} onValue={setPassword} />
          <AccountError>{error}</AccountError>
          <button type="submit" disabled={loading} className="ac-btn">{loading ? t('Criando conta') : t('Criar minha conta')}</button>
        </form>
        <p className="ac-or">{t('ou continue com')}</p>
        <GoogleAuthButton onCredential={(credential) => void enter(() => loginGoogle(credential), t('Falha no Google'))} onError={setError} />
        <p className="ac-swap">
          {t('Já tem uma conta?')}{' '}
          <Link to="/login" className="ac-link">{t('Entrar.')}</Link>
        </p>
      </AccountShell>
    </>
  );
}
