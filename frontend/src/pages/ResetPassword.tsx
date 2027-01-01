import { FormEvent, useState } from 'react';
import { Link, useSearchParams } from 'react-router-dom';
import { AccountError, AccountField, AccountShell } from '../components/AccountShell';
import { resetPassword } from '../lib/api';
import { t } from '../lib/i18n';

export function ResetPasswordPage() {
  const [searchParams] = useSearchParams();
  const token = searchParams.get('token') || '';

  const [newPassword, setNewPassword] = useState('');
  const [confirmPassword, setConfirmPassword] = useState('');
  const [loading, setLoading] = useState(false);
  const [error, setError] = useState<string | null>(null);
  const [success, setSuccess] = useState(false);

  async function handleSubmit(e: FormEvent) {
    e.preventDefault();
    if (!token) {
      setError(t('Token de recuperação ausente ou inválido no link.'));
      return;
    }
    if (newPassword.length < 6) {
      setError(t('A senha deve ter pelo menos 6 caracteres.'));
      return;
    }
    if (newPassword !== confirmPassword) {
      setError(t('As senhas digitadas não coincidem.'));
      return;
    }

    setLoading(true);
    setError(null);
    try {
      await resetPassword(token, newPassword);
      setSuccess(true);
    } catch (err) {
      setError(err instanceof Error ? err.message : t('Erro ao redefinir a senha.'));
    } finally {
      setLoading(false);
    }
  }

  if (success) {
    return (
      <AccountShell title={t('Senha Alterada com Sucesso!')} lead={t('Sua nova senha já está valendo. Acesse a plataforma com suas novas credenciais.')}>
        <div className="ac-stack"><Link to="/login" className="ac-btn">{t('Fazer Login Agora')}</Link></div>
      </AccountShell>
    );
  }
  if (!token) {
    return (
      <AccountShell title={t('Redefinir Senha')} lead={t('O link de redefinição parece incompleto ou expirou. Solicite um novo link na tela de login.')}>
        <div className="ac-stack"><Link to="/login" className="ac-btn">{t('Voltar ao Login')}</Link></div>
      </AccountShell>
    );
  }
  return (
    <AccountShell title={t('Redefinir Senha')} lead={t('Escolha uma nova senha segura para acessar sua conta.')}>
      <form onSubmit={handleSubmit} className="ac-form">
        <AccountField label={t('Nova Senha')} type="password" required autoComplete="new-password" placeholder={t('Mínimo 6 caracteres')} value={newPassword} onValue={setNewPassword} />
        <AccountField label={t('Confirmar Nova Senha')} type="password" required autoComplete="new-password" value={confirmPassword} onValue={setConfirmPassword} />
        <AccountError>{error}</AccountError>
        <button type="submit" disabled={loading} className="ac-btn">{loading ? t('Atualizando Senha...') : t('Salvar Nova Senha')}</button>
        <Link to="/login" className="ac-btn is-quiet">{t('Voltar ao Login')}</Link>
      </form>
    </AccountShell>
  );
}
