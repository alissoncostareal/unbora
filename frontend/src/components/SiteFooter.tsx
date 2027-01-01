import { Link, useNavigate } from 'react-router-dom';

import { useCity } from '../lib/city';
import { cityName, countryName, t } from '../lib/i18n';
import { LanguageSelect } from './LanguageSelect';

export function SiteFooter() {
  const navigate = useNavigate();
  const { city, region, country, modelCity, locating, locationError, locate } = useCity();
  const placeLine = [region, country].filter((part, index, all) => part && part !== city && all.indexOf(part) === index).map(countryName).join(' · ');

  return (
    <footer className="border-t border-line bg-white">
      <div className="mx-auto flex max-w-6xl flex-col gap-12 px-6 py-14 lg:flex-row lg:items-start lg:justify-between">
        <div className="max-w-sm">
          <Link to="/home" className="text-xl font-semibold tracking-tight">Unbora</Link>
          <p className="mt-6 text-3xl font-semibold tracking-tight">{cityName(city)}</p>
          {modelCity ? <p className="mt-1 text-sm text-muted">{t('Cidade modelo')}</p> : null}
          {placeLine ? <p className="mt-1 text-sm text-muted">{placeLine}</p> : null}
          <button
            type="button"
            disabled={locating}
            className="mt-5 inline-flex h-10 items-center rounded-full border border-line px-4 text-sm font-medium hover:border-ink disabled:opacity-60"
            onClick={() => {
              void locate().then((place) => {
                if (place) navigate('/home');
              });
            }}
          >
            {locating ? t('Localizando') : t('Usar minha localização')}
          </button>
          {locationError ? <p className="mt-3 text-sm text-coral">{locationError}</p> : null}
          <div className="mt-5"><LanguageSelect className="text-sm" /></div>
        </div>

        <div className="flex gap-16">
          <div>
            <p className="text-sm font-medium">{t('Site')}</p>
            <ul className="mt-4 space-y-2">
              <li><Link to="/login" className="text-sm text-muted hover:text-ink">{t('Entrar')}</Link></li>
            </ul>
          </div>
        </div>
      </div>

      <div className="border-t border-line">
        <p className="mx-auto max-w-6xl px-6 py-5 text-xs text-muted">© 2026 Unbora</p>
      </div>
      <p className="px-6 pb-4 text-center text-[11px] text-muted">
        {t('Dados de lugares:')}{' '}<a className="underline" href="https://www.openstreetmap.org/copyright" target="_blank" rel="noreferrer">{t('colaboradores do OpenStreetMap')}</a>{', '}<a className="underline" href="https://docs.overturemaps.org/attribution/" target="_blank" rel="noreferrer">Overture Maps</a>
      </p>
        <p className="mt-2 text-xs underline"><a href="/privacidade">{t('Privacidade')}</a></p>
    </footer>
  );
}
