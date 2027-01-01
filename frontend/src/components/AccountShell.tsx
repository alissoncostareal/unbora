import { useEffect, useId, useState, type InputHTMLAttributes, type ReactNode } from 'react';
import { Link } from 'react-router-dom';

import { useCity } from '../lib/city';
import { cachedCityPhoto, fetchCityPhoto, smallPhoto, type CityPhoto } from '../lib/cityPhoto';
import { cityName, t } from '../lib/i18n';
import { LanguageSelect } from './LanguageSelect';
import './account.css';

/** Moldura das telas de conta. A foto e a da cidade da pessoa, com o credito de quem fotografou. */
export function AccountShell({ title, lead, children }: { title: string; lead?: ReactNode; children?: ReactNode }) {
  const { city, region, country, latitude, longitude } = useCity();
  const [photo, setPhoto] = useState<CityPhoto | null>(() => cachedCityPhoto({ city, region, country }));

  useEffect(() => {
    const control = new AbortController();
    fetchCityPhoto({ city, region, country, latitude, longitude }, control.signal).then(setPhoto).catch(() => undefined);
    return () => control.abort();
  }, [city, region, country, latitude, longitude]);

  return (
    <div className="ac">
      <aside className="ac-view">
        {photo ? <img src={smallPhoto(photo.image, 1280)} alt={t('Vista de {city}', { city: cityName(city) })} /> : null}
        <div className="ac-top">
          <Link to="/home" className="ac-brand">unbora.</Link>
          <LanguageSelect />
        </div>
        <p className="ac-ask">{t('Onde eu vou hoje em {city}?', { city: cityName(city) })}</p>
        {photo ? (
          <a className="ac-credit" href={photo.page} target="_blank" rel="noreferrer">{t('Foto: {credit}', { credit: photo.credit || 'Wikimedia Commons' })}</a>
        ) : null}
      </aside>
      <main className="ac-main">
        <div className="ac-box">
          <h1>{title}</h1>
          {lead ? <p className="ac-lead">{lead}</p> : null}
          {children}
        </div>
      </main>
    </div>
  );
}

type FieldProps = Omit<InputHTMLAttributes<HTMLInputElement>, 'onChange' | 'value'> & {
  label: string;
  value: string;
  onValue: (value: string) => void;
};

export function AccountField({ label, value, onValue, type, ...input }: FieldProps) {
  const id = useId();
  const [shown, setShown] = useState(false);
  const secret = type === 'password';
  return (
    <div className="ac-field">
      <label htmlFor={id} className="ac-row">{label}</label>
      <span className={secret ? 'ac-input has-eye' : 'ac-input'}>
        <input id={id} type={secret && shown ? 'text' : type} value={value} onChange={(event) => onValue(event.target.value)} {...input} />
        {secret ? (
          <button type="button" className="ac-eye" aria-label={shown ? t('Ocultar senha') : t('Mostrar senha')} onClick={() => setShown(!shown)}>
            <svg width="20" height="20" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="1.7" strokeLinecap="round" strokeLinejoin="round" aria-hidden>
              <path d="M2 12s4-7 10-7 10 7 10 7-4 7-10 7S2 12 2 12z" />
              <circle cx="12" cy="12" r="3" />
              {shown ? <path d="M4 4l16 16" /> : null}
            </svg>
          </button>
        ) : null}
      </span>
    </div>
  );
}

export function AccountError({ children }: { children: ReactNode }) {
  return children ? <p role="alert" className="ac-note is-error">{children}</p> : null;
}
