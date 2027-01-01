import { useEffect, useState } from 'react';

import { fetchEvents, type CityEvent } from '../lib/api';
import { useCity } from '../lib/city';
import { cityName, dateText, t } from '../lib/i18n';

/** Agenda da cidade. Sem evento, a secao nao aparece. */
export function TodayList() {
  const { city } = useCity();
  const [events, setEvents] = useState<CityEvent[]>([]);

  useEffect(() => {
    let current = true;
    setEvents([]);
    if (city.trim()) fetchEvents(city).then((items) => current && setEvents(items.slice(0, 6))).catch(() => undefined);
    return () => { current = false; };
  }, [city]);

  if (!events.length) return null;
  return (
    <section className="pg-part">
      <h2>{t('Agenda em {city}', { city: cityName(city) })}</h2>
      <ul className="pg-rows">
        {events.map((event) => (
          <li key={event.id} className="pg-row">
            <div>
              <h3>{event.title}</h3>
              <p>{[event.venue, event.startsAt && dateText(event.startsAt, { weekday: 'short', day: 'numeric', month: 'short' })].filter(Boolean).join(', ')}</p>
            </div>
          </li>
        ))}
      </ul>
    </section>
  );
}
