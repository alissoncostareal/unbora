import { Link } from 'react-router-dom';

import { useAuth } from '../lib/auth';
import { useCity } from '../lib/city';
import { cityName, t } from '../lib/i18n';
import { LanguageSelect } from './LanguageSelect';
import './landing.css';

/** O topo do site inteiro, na home sobre a foto e nas outras telas sobre o fundo. */
export function SiteNav() {
  const { user } = useAuth();
  const { city } = useCity();
  return (
    <nav className="lp-w lp-nav">
      <Link to="/home" className="lp-brand" dir="ltr">unbora<b>.</b></Link>
      <Link to="/" className="lp-city" title={t('Trocar de localização')}>{cityName(city)}</Link>
      <span className="lp-space" />
      <Link to="/search" className="lp-wide">{t('Buscar')}</Link>
      <LanguageSelect className="lp-lang" />
      <Link to="/merchant" className="lp-wide">{t('Para lojistas')}</Link>
      <Link to={user ? '/profile' : '/login'}>{user ? t('Meu perfil') : t('Entrar')}</Link>
    </nav>
  );
}

export function SiteHeader() {
  return <header className="lp"><SiteNav /></header>;
}
