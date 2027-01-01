import { Link } from 'react-router-dom';

import { t } from '../lib/i18n';
import { LanguageSelect } from './LanguageSelect';
import './landing.css';

export function FooterLinks() {
  return (
    <footer className="lp-w lp-foot">
      <span className="lp-brand" dir="ltr">unbora<b>.</b></span>
      <Link to="/search" className="lp-narrow">{t('Buscar')}</Link>
      <Link to="/merchant" className="lp-narrow">{t('Para lojistas')}</Link>
      <Link to="/privacidade">{t('Privacidade')}</Link>
      <Link to="/excluir-conta">{t('Excluir conta')}</Link>
      <LanguageSelect />
      <span>{t('App para Android em breve no Google Play')}</span>
      <span className="lp-attr">
        {t('Dados de lugares:')}{' '}
        <a href="https://www.openstreetmap.org/copyright" target="_blank" rel="noreferrer">{t('colaboradores do OpenStreetMap')}</a>{', '}
        <a href="https://docs.overturemaps.org/attribution/" target="_blank" rel="noreferrer">Overture Maps</a>
      </span>
    </footer>
  );
}

export function SiteFooter() {
  return <div className="lp"><FooterLinks /></div>;
}
