import { useEffect, useState, type FormEvent } from 'react';
import { Link, useNavigate } from 'react-router-dom';

import { AccountError, AccountField, AccountShell } from '../components/AccountShell';
import { GoogleAuthButton } from '../components/GoogleAuthButton';
import { SEOHead } from '../components/SEOHead';
import { forgotPassword } from '../lib/api';
import { useAuth } from '../lib/auth';
import { t } from '../lib/i18n';

export function LoginPage() {
  const [email, setEmail] = useState('');
  const [forgot, setForgot] = useState(false);

  useEffect(() => { window.scrollTo(0, 0); }, [forgot]);

  return (
    <>
      <SEOHead
        title={t('Entrar · Unbora')}
        description="Entre na sua conta do Unbora para ver lugares salvos e visitas."
        canonical="https://unbora.com.br/login"
        breadcrumbs={[
          { name: t('Início'), url: '/' },
          { name: t('Entrar'), url: '/login' },
        ]}
      />
      {forgot
        ? <ForgotPassword email={email} onEmail={setEmail} onBack={() => setForgot(false)} />
        : <SignIn email={email} onEmail={setEmail} onForgot={() => setForgot(true)} />}
    </>
  );
}

function SignIn({ email, onEmail, onForgot }: { email: string; onEmail: (value: string) => void; onForgot: () => void }) {
  const navigate = useNavigate();
  const { login, loginGoogle } = useAuth();
  const [password, setPassword] = useState('');
  const [remember, setRemember] = useState(false);
  const [loading, setLoading] = useState(false);
  const [error, setError] = useState('');

  async function enter(signIn: () => Promise<unknown>, failure: string) {
    setLoading(true);
    setError('');
    try {
      await signIn();
      navigate('/home');
    } catch (err) {
      setError(err instanceof Error ? err.message : failure);
    } finally {
      setLoading(false);
    }
  }

  function onSubmit(event: FormEvent) {
    event.preventDefault();
    void enter(() => login(email.trim(), password, remember), t('Falha no login'));
  }

  return (
    <AccountShell title={t('Entrar')}>
      <form className="ac-form" onSubmit={onSubmit}>
        <AccountField label={t('E-mail')} type="email" name="email" required autoComplete="email" value={email} onValue={onEmail} />
        <AccountField label={t('Senha de acesso')} type="password" name="password" required autoComplete="current-password" value={password} onValue={setPassword} />
        <div className="flex flex-wrap items-center justify-between gap-3">
          <label className="ac-check">
            <input type="checkbox" checked={remember} onChange={(event) => setRemember(event.target.checked)} />
            {t('Lembrar minha sessão neste dispositivo')}
          </label>
          <button type="button" className="ac-link text-[0.95rem]" onClick={onForgot}>{t('Esqueceu a senha?')}</button>
        </div>
        <AccountError>{error}</AccountError>
        <button type="submit" disabled={loading} className="ac-btn">{loading ? t('Entrando...') : t('Entrar')}</button>
      </form>
      <p className="ac-or">{t('ou continue com')}</p>
      <GoogleAuthButton onCredential={(credential) => void enter(() => loginGoogle(credential), t('Falha no Google'))} onError={setError} />
      <p className="ac-swap">
        {t('Ainda não tem conta?')}{' '}
        <Link to="/register" className="ac-link">{t('Criar uma conta agora.')}</Link>
      </p>
    </AccountShell>
  );
}

function ForgotPassword({ email, onEmail, onBack }: { email: string; onEmail: (value: string) => void; onBack: () => void }) {
  const [loading, setLoading] = useState(false);
  const [message, setMessage] = useState('');
  const [error, setError] = useState('');

  async function onSubmit(event: FormEvent) {
    event.preventDefault();
    setLoading(true);
    setError('');
    try {
      setMessage(t((await forgotPassword(email.trim())).message));
    } catch (err) {
      setError(err instanceof Error ? err.message : t('Erro ao solicitar recuperação de senha.'));
    } finally {
      setLoading(false);
    }
  }

  return (
    <AccountShell
      title={t('Recuperar Senha')}
      lead={message ? undefined : t('Digite seu e-mail cadastrado. Enviaremos um link seguro para você redefinir sua senha em instantes.')}
    >
      {message ? (
        <div className="ac-stack">
          <p role="status" className="ac-note">{message}</p>
          <button type="button" className="ac-btn" onClick={onBack}>{t('Voltar ao Login')}</button>
        </div>
      ) : (
        <form className="ac-form" onSubmit={onSubmit}>
          <AccountField label={t('Seu E-mail')} type="email" name="email" required autoComplete="email" value={email} onValue={onEmail} />
          <AccountError>{error}</AccountError>
          <button type="submit" disabled={loading} className="ac-btn">{loading ? t('Enviando...') : t('Enviar Link')}</button>
          <button type="button" className="ac-btn is-quiet" onClick={onBack}>{t('Voltar ao Login')}</button>
        </form>
      )}
    </AccountShell>
  );
}
