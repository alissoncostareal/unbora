import { useEffect, useState } from 'react';
import { useNavigate } from 'react-router-dom';

import '../components/landing.css';
import './gate.css';

import { CitySearch } from '../components/CitySearch';
import { SEOHead } from '../components/SEOHead';
import type { CityPlace } from '../lib/api';
import { cachedCityPhoto, fetchCityPhoto, smallPhoto, type CityPhoto } from '../lib/cityPhoto';
import { useCity } from '../lib/city';
import { WORLD, type WorldCity } from '../lib/worldCities';
import { LanguageSelect } from '../components/LanguageSelect';
import { cityName, countryName, t } from '../lib/i18n';

type Shot = WorldCity & { photo: CityPhoto };

/** Fotos reais (Wikipedia) das cidades da faixa; as que nao tem foto ficam de fora. */
function useWorldPhotos(): Shot[] {
  const [shots, setShots] = useState<Shot[]>(() => WORLD.flatMap((place) => {
    const photo = cachedCityPhoto({ city: place.city, country: place.country });
    return photo ? [{ ...place, photo }] : [];
  }));

  useEffect(() => {
    const control = new AbortController();
    void Promise.all(WORLD.map((place) => fetchCityPhoto(
      { city: place.city, country: place.country, latitude: place.latitude, longitude: place.longitude },
      control.signal,
    ).then((photo) => (photo ? { ...place, photo } : null)).catch(() => null)))
      .then((list) => {
        if (!control.signal.aborted) setShots(list.filter((shot): shot is Shot => shot !== null));
      });
    return () => control.abort();
  }, []);

  return shots;
}

function Column({ shots, pick, reverse }: { shots: Shot[]; pick: (shot: Shot) => void; reverse?: boolean }) {
  if (!shots.length) return null;
  return (
    <div className={reverse ? 'gate-col is-reverse' : 'gate-col'}>
      <div className="gate-run" style={{ animationDuration: `${shots.length * 9}s` }}>
        {[0, 1].map((copy) => shots.map((shot) => (
          <button
            key={`${copy}-${shot.city}`}
            type="button"
            className="gate-shot"
            tabIndex={copy ? -1 : 0}
            aria-hidden={copy ? true : undefined}
            onClick={() => pick(shot)}
          >
            <img src={smallPhoto(shot.photo.image, 500)} alt="" loading="lazy" decoding="async" />
            <span className="gate-name" lang={shot.lang} dir="auto">{shot.name}</span>
            <span className="gate-where">{cityName(shot.city)}{t(', ')}{countryName(shot.country)}</span>
          </button>
        )))}
      </div>
    </div>
  );
}

export function CityGate() {
  const navigate = useNavigate();
  const { locating, locationError, setCity, locate } = useCity();
  const shots = useWorldPhotos();
  const columns = [0, 1, 2].map((column) => shots.filter((_, index) => index % 3 === column));

  function enter(place: CityPlace) {
    setCity(place);
    navigate('/home');
  }

  function visit(shot: Shot) {
    enter({ city: shot.city, region: '', country: shot.country, latitude: shot.latitude, longitude: shot.longitude });
  }

  async function here() {
    if (await locate()) navigate('/home');
  }

  return (
    <main className="lp gate">
      <SEOHead
        title={t('Unbora · Escolha sua Cidade | Guia Urbano de Lugares e Rolês')}
        description="Descubra onde comer, beber e passear na sua cidade por atmosfera e estilo. O guia definitivo de restaurantes, cafeterias e vida noturna com fotos reais."
        keywords="unbora, guia de cidades, onde comer hoje, onde sair hoje, restaurantes fortaleza, bares fortaleza, rolês curitiba"
        canonical="https://unbora.com.br/"
        city=""
      />

      <section className="gate-ask">
        <div className="gate-top">
          <span className="lp-brand">unbora<b>.</b></span>
          <LanguageSelect />
        </div>

        <div className="gate-body">
          <div className="lp-qa gate-qa">
            <span className="lp-p" aria-hidden>{t('P.')}</span>
            <h1>{t('Em que cidade você vai sair hoje?')}</h1>
            <span className="lp-r" aria-hidden>{t('R.')}</span>
            <div className="gate-answer">
              <label className="lp-sr" htmlFor="written-city">{t('Sua cidade')}</label>
              <CitySearch onPlace={enter} />
              <button type="button" className="gate-locate" disabled={locating} onClick={() => void here()}>
                <svg viewBox="0 0 24 24" aria-hidden><path d="M12 2v3M12 19v3M2 12h3M19 12h3" /><circle cx="12" cy="12" r="6" /></svg>
                {locating ? t('Lendo sua posição') : t('Usar minha localização')}
              </button>
              {locationError ? <p className="gate-error" role="alert">{locationError}</p> : null}
              <p className="gate-then">{t('Depois você conta como quer se sentir e com quem vai, e a gente sugere um lugar aberto agora.')}</p>
            </div>
          </div>
        </div>

        <p className="gate-foot">{t('Lugares e horários: colaboradores do OpenStreetMap. Fotos: Wikimedia Commons.')} Overture Maps.</p>
      </section>

      <section className="gate-wall" aria-label={t('Ou escolha uma destas cidades')}>
        <Column shots={columns[0]} pick={visit} />
        <Column shots={columns[1]} pick={visit} reverse />
        <Column shots={columns[2]} pick={visit} />
      </section>
    </main>
  );
}
