import { Link } from 'react-router-dom';

import { AccountShell } from '../components/AccountShell';
import { t } from '../lib/i18n';

export function NotFoundPage() {
  return (
    <AccountShell title={t('Esta página não existe.')} lead={t('O endereço pode ter mudado ou ter sido digitado errado.')}>
      <div className="ac-stack">
        <Link to="/home" className="ac-btn">{t('Ir para o início')}</Link>
      </div>
    </AccountShell>
  );
}
