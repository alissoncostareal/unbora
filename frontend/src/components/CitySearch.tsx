import { useEffect, useId, useRef, useState } from 'react';

import { suggestCities, type CityPlace, type CitySuggestion } from '../lib/api';
import { t } from '../lib/i18n';

type Status = 'idle' | 'loading' | 'done' | 'error';

/** Campo de cidade: sugestoes do OpenStreetMap, setas e Enter para escolher. */
export function CitySearch({ onPlace }: { onPlace: (place: CityPlace) => void }) {
  const listId = useId();
  const inputRef = useRef<HTMLInputElement>(null);
  const [text, setText] = useState('');
  const [found, setFound] = useState<CitySuggestion[]>([]);
  const [status, setStatus] = useState<Status>('idle');
  const [active, setActive] = useState(0);
  const [open, setOpen] = useState(false);

  useEffect(() => {
    const query = text.trim();
    if (query.length < 2) {
      setFound([]);
      setStatus('idle');
      return undefined;
    }
    const control = new AbortController();
    setStatus('loading');
    const timer = window.setTimeout(() => {
      suggestCities(query, control.signal)
        .then((list) => {
          setFound(list);
          setActive(0);
          setStatus('done');
        })
        .catch(() => {
          if (!control.signal.aborted) setStatus('error');
        });
    }, 220);
    return () => {
      window.clearTimeout(timer);
      control.abort();
    };
  }, [text]);

  function choose(place: CitySuggestion) {
    setOpen(false);
    setText(place.city);
    onPlace({
      city: place.city,
      region: place.region,
      country: place.country,
      latitude: place.latitude ?? undefined,
      longitude: place.longitude ?? undefined,
    });
  }

  const showList = open && text.trim().length >= 2 && status !== 'idle';
  const pick = found[active] ?? found[0];

  return (
    <div className="cs" onBlur={(event) => {
      if (!event.currentTarget.contains(event.relatedTarget)) setOpen(false);
    }}
    >
      <div className="cs-field">
        <svg className="cs-glass" viewBox="0 0 24 24" aria-hidden><circle cx="11" cy="11" r="6.5" /><path d="m16 16 4.5 4.5" /></svg>
        <input
          ref={inputRef}
          id="written-city"
          role="combobox"
          aria-expanded={showList}
          aria-controls={listId}
          aria-autocomplete="list"
          aria-activedescendant={showList && pick ? `${listId}-${active}` : undefined}
          value={text}
          placeholder={t('Digite sua cidade')}
          autoComplete="off"
          spellCheck={false}
          enterKeyHint="go"
          onFocus={() => setOpen(true)}
          onChange={(event) => {
            setText(event.target.value);
            setOpen(true);
          }}
          onKeyDown={(event) => {
            if (event.key === 'ArrowDown' && found.length) {
              event.preventDefault();
              setOpen(true);
              setActive((index) => (index + 1) % found.length);
            } else if (event.key === 'ArrowUp' && found.length) {
              event.preventDefault();
              setActive((index) => (index - 1 + found.length) % found.length);
            } else if (event.key === 'Enter' && pick) {
              event.preventDefault();
              choose(pick);
            } else if (event.key === 'Escape') {
              setOpen(false);
            }
          }}
        />
        <button type="button" className="cs-go" disabled={!pick} onClick={() => (pick ? choose(pick) : inputRef.current?.focus())}>
          <span className="cs-go-text">{t('Ver lugares')}</span>
          <svg viewBox="0 0 24 24" aria-hidden><path d="M5 12h14M13 6l6 6-6 6" /></svg>
        </button>
      </div>

      {showList ? (
        <div className="cs-panel">
          {status === 'loading' && !found.length ? <p className="cs-note">{t('Procurando cidades')}</p> : null}
          {status === 'error' ? <p className="cs-note">{t('A busca de cidades não respondeu. Tente de novo em instantes.')}</p> : null}
          {status === 'done' && !found.length ? <p className="cs-note">{t('Nenhuma cidade com esse nome. Confira a grafia.')}</p> : null}
          {found.length ? (
            <ul id={listId} role="listbox" aria-label={t('Cidades encontradas')}>
              {found.map((place, index) => (
                <li
                  key={place.label}
                  id={`${listId}-${index}`}
                  role="option"
                  aria-selected={index === active}
                  className={index === active ? 'is-active' : undefined}
                  onMouseEnter={() => setActive(index)}
                  onMouseDown={(event) => event.preventDefault()}
                  onClick={() => choose(place)}
                >
                  <b>{place.city}</b>
                  <span>{[place.region, place.country].filter(Boolean).join(', ')}</span>
                </li>
              ))}
            </ul>
          ) : null}
        </div>
      ) : null}
    </div>
  );
}
