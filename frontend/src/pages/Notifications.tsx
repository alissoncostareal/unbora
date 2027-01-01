import { useEffect, useState } from 'react';

import { PageHead } from '../components/GuideShell';
import { fetchNotifications, type CityNotification } from '../lib/api';
import { useCity } from '../lib/city';
import { cityName, t } from '../lib/i18n';

export function NotificationsPage() {
  const { city, region } = useCity();
  const [items, setItems] = useState<CityNotification[]>([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);

  useEffect(() => {
    fetchNotifications(city, region)
      .then(setItems)
      .catch((err: unknown) => setError(err instanceof Error ? err.message : t('Falha ao carregar')))
      .finally(() => setLoading(false));
  }, [city, region]);

  return (
    <>
      <PageHead title={t('Notificações')} />
      {loading ? <p className="pg-wait">{t('Carregando')}</p> : null}
      {error ? <p className="pg-wait pg-error" role="alert">{error}</p> : null}
      {!loading && !error && items.length === 0 ? <p className="pg-wait">{t('Nenhum aviso para {city} agora.', { city: cityName(city.trim()) || t('sua cidade') })}</p> : null}
      <ul className="pg-rows">
        {items.map((item) => (
          <li key={item.id} className="pg-row">
            <div>
              <h3>{item.title}</h3>
              <p>{item.body}</p>
            </div>
          </li>
        ))}
      </ul>
    </>
  );
}
