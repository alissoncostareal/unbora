import { useEffect, useMemo, useRef, useState } from 'react';
import { Link } from 'react-router-dom';

import { fetchCityPlaces, type CatalogPlace } from '../lib/api';
import { useAuth } from '../lib/auth';
import { useCity } from '../lib/city';
import { CitySlides, PhotoCredits, useCityPhotos } from './CitySlides';
import type { HeroPhoto } from '../lib/moodColor';
import { closingLabel, openUntil } from '../lib/openingHours';
import './landing.css';

const shot = (id: string, width = 840, height = 600) =>
  `https://images.unsplash.com/photo-${id}?auto=format&fit=crop&w=${width}&h=${height}&q=80`;

const CATEGORIES = [
  { name: 'Comer', note: 'Pizzarias, restaurantes e botecos', term: 'restaurantes', image: shot('1517248135467-4c7edcad34c4', 900, 1100) },
  { name: 'Beber', note: 'Bares, cervejarias e cafés', term: 'bares', image: shot('1470337458703-46ad1756a187', 900, 1100) },
  { name: 'Curtir', note: 'Música ao vivo e teatro', term: 'música ao vivo', image: shot('1501281668745-f7f57925c3b4', 900, 1100) },
  { name: 'Passear', note: 'Praças, praias e museus', term: 'passeios', image: shot('1519331379826-f10be5486c6f', 900, 1100) },
];

/** Fotos ilustrativas por tipo de lugar: o catalogo aberto nao tem foto. */
const BARS = ['1470337458703-46ad1756a187', '1436076863939-06870fe779c2', '1551024709-8f23befc6f87', '1514933651103-005eec06c04b'];
const TABLES = ['1517248135467-4c7edcad34c4', '1555939594-58d7cb561ad1', '1527529482837-4698179dc6ce', '1550547660-d9450f859349'];
const STAGES = ['1506157786151-b8491531f063', '1501281668745-f7f57925c3b4'];
const TYPE_PHOTOS: Record<string, string[]> = {
  bar: BARS,
  pub: BARS,
  biergarten: BARS,
  nightclub: STAGES,
  cafe: ['1495474472287-4d71bcdd2085', '1509042239860-f550ce710b93'],
  restaurant: TABLES,
  fast_food: ['1550547660-d9450f859349'],
  ice_cream: ['1550547660-d9450f859349'],
  museum: ['1518998053901-5348d3961a04', '1554907984-15263bfd63bd'],
  gallery: ['1554907984-15263bfd63bd'],
  theatre: ['1503095396549-807759245b35'],
  cinema: ['1503095396549-807759245b35'],
  park: ['1519331379826-f10be5486c6f'],
};

/** Lugares do mesmo tipo recebem fotos diferentes, e cada lugar mantem a sua. */
function photoFor(place: CatalogPlace, width?: number, height?: number) {
  const options = TYPE_PHOTOS[place.type] ?? BARS;
  const seed = [...place.id].reduce((total, char) => total + char.charCodeAt(0), 0);
  return shot(options[seed % options.length], width, height);
}

const ROTATING = ['jantar fora.', 'um bar.', 'passear.'];
const WEEKDAYS = ['domingo', 'segunda', 'terça', 'quarta', 'quinta', 'sexta', 'sábado'];

const mapsLink = (place: CatalogPlace, city: string) =>
  `https://www.google.com/maps/search/?api=1&query=${encodeURIComponent(`${place.name} ${place.address || city}`)}`;

const area = (place: CatalogPlace) => place.address?.split(' - ').slice(-2, -1)[0] ?? '';

function distance(a: CatalogPlace, b: CatalogPlace) {
  return Math.hypot(a.latitude - b.latitude, a.longitude - b.longitude);
}

/** Tres paradas abertas no horario, cada uma a mais proxima da anterior. */
function route(places: CatalogPlace[]) {
  const plan = [
    { hour: 16, types: ['cafe'], line: 'Comece devagar, com um café.' },
    { hour: 17, types: ['museum', 'gallery', 'park'], line: 'Depois, um passeio por perto.' },
    { hour: 20, types: ['bar', 'pub', 'restaurant'], line: 'Para fechar a noite.' },
  ];
  const stops: { hour: number; line: string; place: CatalogPlace }[] = [];
  for (const step of plan) {
    const when = new Date();
    when.setHours(step.hour, 0, 0, 0);
    const previous = stops.at(-1)?.place;
    const open = places.filter((place) => step.types.includes(place.type) && openUntil(place.openingHours, when) !== null);
    if (previous) open.sort((a, b) => distance(previous, a) - distance(previous, b));
    if (!open[0]) return [];
    stops.push({ hour: step.hour, line: step.line, place: open[0] });
  }
  return stops;
}

export function Landing({ city, heroFallback, onAsk, onSearch }: {
  city: string;
  heroFallback: HeroPhoto[];
  onAsk: () => void;
  onSearch: (term: string) => void;
}) {
  const { country, latitude, longitude } = useCity();
  const { user } = useAuth();
  const root = useRef<HTMLDivElement>(null);
  const photos = useCityPhotos(city);
  const [places, setPlaces] = useState<CatalogPlace[]>([]);
  const [active, setActive] = useState(0);
  const held = useRef(false);

  useEffect(() => {
    let alive = true;
    let retry = 0;
    setPlaces([]);
    const load = async (attempt: number) => {
      const groups = await Promise.all(['restaurante', 'bar', 'café', 'museu', 'parque'].map((term) =>
        fetchCityPlaces({ city, country, latitude, longitude, query: term }).catch(() => [])));
      if (!alive) return;
      const unique = [...new Map(groups.flat().map((place) => [place.id, place])).values()];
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

  useEffect(() => {
    if (window.matchMedia('(prefers-reduced-motion: reduce)').matches) return undefined;
    const timer = window.setInterval(() => {
      if (!held.current) setActive((current) => (current + 1) % CATEGORIES.length);
    }, 3500);
    return () => window.clearInterval(timer);
  }, []);

  const open = useMemo(() => {
    const now = new Date();
    return places
      .flatMap((place) => {
        const until = openUntil(place.openingHours, now);
        return until === null || place.type === 'park' ? [] : [{ place, until }];
      })
      .slice(0, 16);
  }, [places]);
  const stops = useMemo(() => route(places), [places]);
  const today = WEEKDAYS[new Date().getDay()];

  useEffect(() => {
    const cards = [...(root.current?.querySelectorAll<HTMLElement>('.lp-card') ?? [])];
    const stack = () => cards.forEach((card, index) => {
      const next = cards[index + 1];
      if (!next) return;
      const gap = next.getBoundingClientRect().top - card.getBoundingClientRect().top;
      const progress = Math.min(1, Math.max(0, 1 - gap / card.offsetHeight));
      card.style.transform = `scale(${1 - progress * 0.06})`;
      card.style.filter = `brightness(${1 - progress * 0.45})`;
    });
    window.addEventListener('scroll', stack, { passive: true });
    return () => window.removeEventListener('scroll', stack);
  }, [stops]);

  return (
    <div className="lp" ref={root}>
      <header className="lp-hero" id="intencao">
        <CitySlides photos={photos} fallback={heroFallback} />
        <nav className="lp-w lp-nav">
          <Link to="/home" className="lp-brand">unbora<b>.</b></Link>
          <Link to="/" className="lp-city">{city}</Link>
          <span className="lp-space" />
          <Link to="/merchant" className="lp-wide">Para lojistas</Link>
          <Link to={user ? '/profile' : '/login'}>{user ? 'Meu perfil' : 'Entrar'}</Link>
          <a className="lp-light lp-wide" href="#app">O app</a>
        </nav>
        <div className="lp-w lp-copy">
          <h1>
            Hoje em {city}<br />eu quero{' '}
            <span className="lp-rot">
              {[...ROTATING, ROTATING[0]].map((word, index) => <span key={index}>{word}</span>)}
            </span>
          </h1>
          <div className="lp-row">
            <p>Diga o clima e a companhia. O Unbora sugere onde ir, com o motivo.</p>
            <button type="button" className="lp-go" onClick={onAsk}>Me sugere um lugar</button>
          </div>
        </div>
        <PhotoCredits photos={photos} />
      </header>

      <section className="lp-w lp-cats" id="clima">
        <div>
          <h2>O que te <i>chama</i> hoje?</h2>
          <div className="lp-list">
            {CATEGORIES.map((item, index) => (
              <button
                key={item.name}
                type="button"
                className={index === active ? 'on' : ''}
                onMouseEnter={() => { held.current = true; setActive(index); }}
                onMouseLeave={() => { held.current = false; }}
                onFocus={() => { held.current = true; setActive(index); }}
                onBlur={() => { held.current = false; }}
                onClick={() => onSearch(item.term)}
              >
                <span>{item.name}</span>
                <small>{item.note}</small>
              </button>
            ))}
          </div>
        </div>
        <div className="lp-stage">
          {CATEGORIES.map((item, index) => (
            <img key={item.name} className={index === active ? 'on' : ''} src={item.image} alt="" loading="lazy" />
          ))}
        </div>
      </section>

      {open.length >= 4 ? (
        <section className="lp-open" id="aberto">
          <div className="lp-w">
            <p className="lp-live"><s />{today}, agora</p>
            <h2>Aberto <i>agora</i></h2>
          </div>
          <div className="lp-rows">
            {[open.filter((_, i) => i % 2 === 0), open.filter((_, i) => i % 2 === 1)].map((row, rowIndex) => (
              <div key={rowIndex} className={`lp-track ${rowIndex ? 'back' : ''}`}>
                {[...row, ...row, ...row, ...row].map(({ place, until }, index) => (
                  <a key={`${place.id}-${index}`} className="lp-tile" href={mapsLink(place, city)} target="_blank" rel="noreferrer">
                    <img src={photoFor(place)} alt="" loading="lazy" />
                    <span>
                      <em>{closingLabel(until)}</em>
                      <b>{place.name}</b>
                      <small>{area(place)}</small>
                    </span>
                  </a>
                ))}
              </div>
            ))}
          </div>
        </section>
      ) : null}

      {stops.length ? (
        <div className="lp-day" id="roteiro">
          <div className="lp-w">
            <h2>Um roteiro de {today} <i>pronto</i></h2>
            <p className="lp-sub">Três paradas, na ordem e no horário em que estão abertas.</p>
            {stops.map((stop, index) => (
              <a
                key={stop.place.id}
                className="lp-card"
                style={{ top: 40 + index * 26 }}
                href={mapsLink(stop.place, city)}
                target="_blank"
                rel="noreferrer"
              >
                <img src={photoFor(stop.place, 1600, 900)} alt="" loading="lazy" />
                <span>
                  <time>{stop.hour}h</time>
                  <b>{stop.place.name}</b>
                  <small>{stop.line} {area(stop.place)}</small>
                </span>
              </a>
            ))}
          </div>
        </div>
      ) : null}

      <section className="lp-app" id="app">
        <div className="lp-big" aria-hidden>bora sair · bora sair · bora sair · bora sair · bora sair · bora sair ·</div>
        <div className="lp-w lp-two">
          <div>
            <h2>A cidade no seu <i>bolso</i></h2>
            <p>Salve lugares, registre visitas e peça uma sugestão de onde estiver. Em breve no Google Play.</p>
          </div>
          <div className="lp-phones" aria-hidden>
            <div className="lp-phone back">
              <img src={shot('1501281668745-f7f57925c3b4', 500, 1000)} alt="" loading="lazy" />
              <h4>Hoje à noite</h4>
            </div>
            <div className="lp-phone front">
              <h4>Perto de você</h4>
              {(open.length ? open : places.map((place) => ({ place, until: null }))).slice(0, 6).map(({ place, until }) => (
                <div key={place.id}>
                  <img src={photoFor(place, 160, 160)} alt="" loading="lazy" />
                  <span><b>{place.name}</b><br />{[area(place), until === null ? '' : closingLabel(until)].filter(Boolean).join(', ')}</span>
                </div>
              ))}
            </div>
          </div>
        </div>
      </section>

      <section className="lp-w lp-biz">
        <h2>Seu lugar merece <i>aparecer</i></h2>
        <Link to="/merchant" className="lp-go">Anunciar meu lugar</Link>
      </section>

      <footer className="lp-foot">
        <div className="lp-w">
          <Link to="/privacidade">Privacidade</Link>
          <Link to="/excluir-conta">Excluir conta</Link>
          <span>Lugares: colaboradores do OpenStreetMap. Fotos ilustrativas: Unsplash. Cidade: Wikimedia Commons.</span>
        </div>
        <div className="lp-mega" aria-hidden>unbora<b>.</b></div>
      </footer>
    </div>
  );
}
