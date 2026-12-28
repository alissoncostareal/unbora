import { useEffect, useMemo, useRef, useState } from 'react';
import { Link } from 'react-router-dom';

import { fetchCityPlaces, type CatalogPlace } from '../lib/api';
import { useAuth } from '../lib/auth';
import { useCity } from '../lib/city';
import { cachedCityPhoto, fetchCityPhoto, fetchCitySights, smallPhoto, type CityPhoto, type Sight } from '../lib/cityPhoto';
import { closingLabel, openUntil } from '../lib/openingHours';
import { PlaceIcon, placeKind } from './PlaceIcon';
import { WORLD } from '../lib/worldCities';
import './landing.css';

/** Perguntas que a pessoa faria; a resposta e sempre um lugar aberto daquele tipo. */
const ASKS = [
  { types: ['bar', 'pub', 'biergarten'], ask: (city: string) => `Onde eu tomo um drink hoje em ${city}?` },
  { types: ['restaurant'], ask: (city: string) => `Onde eu janto hoje em ${city}?` },
  { types: ['cafe'], ask: () => 'Tem um café bom aberto agora?' },
  { types: ['fast_food', 'food_court'], ask: () => 'E se bater fome tarde da noite?' },
  { types: ['museum', 'gallery', 'arts_centre', 'theatre'], ask: (city: string) => `O que tem para ver hoje em ${city}?` },
];

const WEEKDAYS = ['domingo', 'segunda', 'terça', 'quarta', 'quinta', 'sexta', 'sábado'];

type Open = { place: CatalogPlace; until: number };

const mapsLink = (place: CatalogPlace, city: string) =>
  `https://www.google.com/maps/search/?api=1&query=${encodeURIComponent(`${place.name} ${place.address || city}`)}`;

const area = (place: CatalogPlace) => place.address?.split(' - ').slice(-2, -1)[0] ?? '';

/** O mapa aberto as vezes tem o mesmo lugar duas vezes, com o nome digitado de outro jeito. */
function sameSpot(place: CatalogPlace) {
  const letters = place.name.normalize('NFD').replace(/[^a-z0-9]/gi, '').toLowerCase().split('').sort().join('');
  return `${letters}@${place.latitude.toFixed(3)},${place.longitude.toFixed(3)}`;
}

function meters(a: CatalogPlace, b: CatalogPlace) {
  const rad = Math.PI / 180;
  const x = (b.longitude - a.longitude) * rad * Math.cos(((a.latitude + b.latitude) / 2) * rad);
  return Math.hypot(x, (b.latitude - a.latitude) * rad) * 6371000;
}

function walk(m: number) {
  const minutes = Math.max(1, Math.round(m / 80));
  return minutes <= 25 ? `${minutes} min a pé` : `${(m / 1000).toFixed(1).replace('.', ',')} km`;
}

/** Tres paradas abertas no horario, cada uma a mais proxima da anterior. */
function route(places: CatalogPlace[]) {
  const plan = [
    { hour: 16, types: ['cafe'], line: 'Comece com um café' },
    { hour: 17, types: ['museum', 'gallery', 'arts_centre', 'park'], line: 'Um passeio por perto' },
    { hour: 20, types: ['bar', 'pub', 'restaurant'], line: 'Feche a noite' },
  ];
  const stops: { hour: number; line: string; place: CatalogPlace; from?: number }[] = [];
  for (const step of plan) {
    const when = new Date();
    when.setHours(step.hour, 0, 0, 0);
    const previous = stops.at(-1)?.place;
    const open = places.filter((place) => step.types.includes(place.type) && openUntil(place.openingHours, when) !== null);
    if (previous) open.sort((a, b) => meters(previous, a) - meters(previous, b));
    if (!open[0]) return [];
    stops.push({ hour: step.hour, line: step.line, place: open[0], from: previous ? meters(previous, open[0]) : undefined });
  }
  return stops;
}

function distance(km: number) {
  if (!km) return '';
  return km < 1 ? `a ${Math.round(km * 1000 / 50) * 50} m` : `a ${km.toFixed(1).replace('.', ',')} km`;
}

/** Foto de um ponto real da cidade, sempre com o nome do lugar e o autor. */
function SidePhoto({ sight }: { sight: Sight }) {
  return (
    <a className="lp-side" href={sight.page} target="_blank" rel="noreferrer">
      <img src={smallPhoto(sight.image, 960)} alt={sight.name} loading="lazy" decoding="async" />
      <span>Na foto: {sight.name.replace(/ \(.*\)$/, '')}{sight.km ? `, ${distance(sight.km)}` : ''}. {sight.credit}</span>
    </a>
  );
}

function useTicker(count: number, ms: number) {
  const [index, setIndex] = useState(0);
  useEffect(() => {
    if (count < 2 || window.matchMedia('(prefers-reduced-motion: reduce)').matches) return undefined;
    const timer = window.setInterval(() => setIndex((current) => current + 1), ms);
    return () => window.clearInterval(timer);
  }, [count, ms]);
  return count ? index % count : 0;
}

export function Landing({ city, moods, onAsk }: {
  city: string;
  moods: string[];
  onAsk: (mood?: string) => void;
  onSearch?: (term: string) => void;
}) {
  const { region, country, latitude, longitude } = useCity();
  const { user } = useAuth();
  const [places, setPlaces] = useState<CatalogPlace[]>([]);
  const [photo, setPhoto] = useState<CityPhoto | null>(() => cachedCityPhoto({ city, region, country }));
  const [sights, setSights] = useState<Sight[]>([]);
  const askRef = useRef<HTMLDivElement>(null);
  const [askGone, setAskGone] = useState(false);

  // o form e o centro da pagina: quando as respostas do topo saem da tela, um botao fica fixo embaixo
  useEffect(() => {
    const target = askRef.current;
    if (!target) return undefined;
    const watch = new IntersectionObserver(([entry]) => setAskGone(!entry.isIntersecting && entry.boundingClientRect.top < 0));
    watch.observe(target);
    return () => watch.disconnect();
  }, []);

  useEffect(() => {
    if (latitude === undefined || longitude === undefined) return undefined;
    const control = new AbortController();
    setSights([]);
    fetchCitySights(latitude, longitude, control.signal).then(setSights).catch(() => undefined);
    return () => control.abort();
  }, [latitude, longitude]);

  useEffect(() => {
    const control = new AbortController();
    setPhoto(cachedCityPhoto({ city, region, country }));
    fetchCityPhoto({ city, region, country, latitude, longitude }, control.signal).then(setPhoto).catch(() => undefined);
    return () => control.abort();
  }, [city, region, country, latitude, longitude]);

  useEffect(() => {
    let alive = true;
    let retry = 0;
    setPlaces([]);
    const load = async (attempt: number) => {
      const groups = await Promise.all(['restaurante', 'bar', 'café', 'museu', 'parque'].map((term) =>
        fetchCityPlaces({ city, country, latitude, longitude, query: term }).catch(() => [])));
      if (!alive) return;
      const unique = [...new Map(groups.flat().map((place) => [sameSpot(place), place])).values()];
      setPlaces(unique);
      // cidade nova: o catalogo ainda esta importando
      if (unique.length === 0 && attempt < 2) retry = window.setTimeout(() => void load(attempt + 1), 20000);
    };
    void load(0);
    return () => {
      alive = false;
      window.clearTimeout(retry);
    };
  }, [city, country, latitude, longitude]);

  const open = useMemo<Open[]>(() => {
    const now = new Date();
    return places
      .flatMap((place) => {
        const until = openUntil(place.openingHours, now);
        return until === null || place.type === 'park' ? [] : [{ place, until }];
      })
      .slice(0, 24);
  }, [places]);
  const stops = useMemo(() => route(places), [places]);
  const answers = useMemo(() => ASKS.flatMap((item) => {
    const hit = open.find(({ place }) => item.types.includes(place.type));
    return hit ? [{ question: item.ask(city), ...hit }] : [];
  }), [open, city]);
  const turn = useTicker(answers.length, 5200);
  const now = answers[turn];
  const shown = open.slice(0, 10);
  const today = WEEKDAYS[new Date().getDay()];
  const gallery = sights.length >= 3 ? sights.slice(0, 6) : [];
  const spare = sights.slice(gallery.length);
  const besideOpen = spare[0];
  const behindRoute = spare[1] ?? (gallery.length ? undefined : sights[0]);

  return (
    <div className="lp">
      <div className={askGone ? 'lp-dock is-on' : 'lp-dock'} aria-hidden={!askGone}>
        <button type="button" className="lp-go" tabIndex={askGone ? 0 : -1} onClick={() => onAsk()}>Pedir uma sugestão</button>
      </div>
      <header className="lp-hero" id="intencao">
        <div className="lp-stage">
          {photo ? <img key={photo.image} className="lp-photo" src={smallPhoto(photo.image, 1920)} alt={`Vista de ${city}`} fetchPriority="high" /> : null}
          <div className="lp-veil" />
          <nav className="lp-w lp-nav">
            <Link to="/home" className="lp-brand">unbora<b>.</b></Link>
            <Link to="/" className="lp-city">{city}</Link>
            <span className="lp-space" />
            <Link to="/merchant" className="lp-wide">Para lojistas</Link>
            <Link to={user ? '/profile' : '/login'}>{user ? 'Meu perfil' : 'Entrar'}</Link>
          </nav>
          {photo ? (
            <a className="lp-credit" href={photo.page} target="_blank" rel="noreferrer">Foto: {photo.credit || 'Wikimedia Commons'}</a>
          ) : null}
        </div>

        <div className="lp-w lp-qa lp-lead" aria-live="polite">
          <span className="lp-p" aria-hidden>P.</span>
          <h1 key={`q${turn}`} className="lp-swap">{now ? now.question : `Onde eu vou hoje em ${city}?`}</h1>
          <span className="lp-r" aria-hidden>R.</span>
          <div key={`a${turn}`} className="lp-swap lp-swap-late">
            {now ? (
              <p className="lp-answer">
                No <a href={mapsLink(now.place, city)} target="_blank" rel="noreferrer">{now.place.name}</a>
                {area(now.place) ? `, ${area(now.place)}` : ''}. Aberto {closingLabel(now.until)}.
              </p>
            ) : (
              <p className="lp-answer">Me diga como você quer se sentir, e eu sugiro um lugar aberto.</p>
            )}
          </div>
          <span />
          <div className="lp-ask" ref={askRef}>
            <p className="lp-ask-lead"><b>Sua vez.</b> Como você quer se sentir depois de sair?</p>
            <div className="lp-moods" role="group" aria-label="Como você quer se sentir depois de sair?">
              {moods.map((mood) => (
                <button key={mood} type="button" className="lp-mood" onClick={() => onAsk(mood)}>
                  <span>{mood}</span>
                  <svg viewBox="0 0 24 24" aria-hidden><path d="M5 12h14M13 6l6 6-6 6" /></svg>
                </button>
              ))}
            </div>
            <p className="lp-ask-note">Depois: o que combina com você, bairro, companhia, gasto e tempo. Seis toques, menos de um minuto.</p>
          </div>
        </div>
      </header>

      {gallery.length ? (
        <section className="lp-w lp-qa" id="ver">
          <span className="lp-p" aria-hidden>P.</span>
          <h2>O que tem para ver em {city}?</h2>
          <span className="lp-r" aria-hidden>R.</span>
          <div>
            <p className="lp-reply">Perto de você, fotografados por quem esteve lá:</p>
            <div className={`lp-mosaic n${gallery.length}`}>
              {gallery.map((sight) => (
                <a key={sight.page} className="lp-sight" href={sight.page} target="_blank" rel="noreferrer">
                  <img src={smallPhoto(sight.image, 960)} alt={sight.name} loading="lazy" decoding="async" />
                  <span className="lp-sight-text">
                    <b>{sight.name.replace(/ \(.*\)$/, '')}</b>
                    <small>{[distance(sight.km), sight.description].filter(Boolean).join(' · ')}</small>
                  </span>
                  <em>Foto: {sight.credit}</em>
                </a>
              ))}
            </div>
          </div>
        </section>
      ) : null}

      {shown.length >= 4 ? (
        <section className={`lp-w lp-qa ${besideOpen ? 'lp-has-side' : ''}`} id="aberto">
          <span className="lp-p" aria-hidden>P.</span>
          <h2>O que está aberto agora?</h2>
          <span className="lp-r" aria-hidden>R.</span>
          <div>
            <p className="lp-reply">Agora, {today} às {new Date().toLocaleTimeString('pt-BR', { hour: '2-digit', minute: '2-digit' })}, estes lugares estão de portas abertas:</p>
            <ul className="lp-list">
              {shown.map(({ place, until }) => (
                <li key={place.id}>
                  <a href={mapsLink(place, city)} target="_blank" rel="noreferrer">
                    <PlaceIcon type={place.type} />
                    <span>
                      <b>{place.name}</b>
                      <small>{[placeKind(place.type).label, area(place)].filter(Boolean).join(' · ')}</small>
                    </span>
                    <em>{closingLabel(until)}</em>
                  </a>
                </li>
              ))}
            </ul>
          </div>
          {besideOpen ? <SidePhoto sight={besideOpen} /> : null}
        </section>
      ) : null}

      {stops.length ? (
        <section className={`lp-route ${behindRoute ? 'lp-has-bg' : ''}`} id="roteiro">
          {behindRoute ? (
            <>
              <img className="lp-route-bg" src={smallPhoto(behindRoute.image, 1280)} alt="" loading="lazy" />
              <a className="lp-route-credit" href={behindRoute.page} target="_blank" rel="noreferrer">
                Na foto: {behindRoute.name.replace(/ \(.*\)$/, '')}. {behindRoute.credit}
              </a>
            </>
          ) : null}
          <div className="lp-w lp-qa">
          <span className="lp-p" aria-hidden>P.</span>
          <h2>Dá para emendar um programa no outro?</h2>
          <span className="lp-r" aria-hidden>R.</span>
          <div>
            <p className="lp-reply">Dá. Três paradas abertas no horário, cada uma perto da anterior:</p>
            <ol className="lp-stops">
              {stops.map((stop) => (
                <li key={stop.place.id}>
                  <time>{stop.hour}h</time>
                  <a href={mapsLink(stop.place, city)} target="_blank" rel="noreferrer">
                    <b>{stop.place.name}</b>
                    <small>{[stop.line, area(stop.place)].filter(Boolean).join(' · ')}</small>
                  </a>
                  {stop.from !== undefined ? <span className="lp-walk">{walk(stop.from)} da parada anterior</span> : null}
                </li>
              ))}
            </ol>
          </div>
          </div>
        </section>
      ) : null}

      <section className="lp-w lp-qa" id="mundo">
        <span className="lp-p" aria-hidden>P.</span>
        <h2>Funciona em outra cidade?</h2>
        <span className="lp-r" aria-hidden>R.</span>
        <div>
          <p className="lp-reply">Em qualquer cidade do mundo, com os lugares e horários de quem mora lá.</p>
          <div className="lp-world-home" aria-hidden>
            <div className="lp-world-track">
              {[0, 1].map((copy) => (
                <span key={copy}>
                  {WORLD.map((place) => <span key={place.name} lang={place.lang} dir="auto">{place.name}</span>)}
                </span>
              ))}
            </div>
          </div>
          <Link to="/" className="lp-more">Trocar de cidade</Link>
        </div>
      </section>

      <section className="lp-w lp-qa" id="lojistas">
        <span className="lp-p" aria-hidden>P.</span>
        <h2>Tenho um bar. Como eu apareço aqui?</h2>
        <span className="lp-r" aria-hidden>R.</span>
        <div>
          <p className="lp-reply">Cadastre seu lugar e apareça para quem está decidindo onde ir agora.</p>
          <Link to="/merchant" className="lp-more">Anunciar meu lugar</Link>
        </div>
      </section>

      <footer className="lp-w lp-foot">
        <span className="lp-brand">unbora<b>.</b></span>
        <Link to="/privacidade">Privacidade</Link>
        <Link to="/excluir-conta">Excluir conta</Link>
        <span>App para Android em breve no Google Play</span>
        <span className="lp-attr">Lugares e horários: colaboradores do OpenStreetMap.</span>
      </footer>
    </div>
  );
}
