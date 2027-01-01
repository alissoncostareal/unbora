import { FormEvent, useEffect, useState } from 'react';
import { useNavigate, useSearchParams } from 'react-router-dom';

import { PageHead } from '../components/GuideShell';
import { SEOHead } from '../components/SEOHead';
import { TodayList } from '../components/TodayList';
import { searchPlaces } from '../lib/api';
import { useAuth } from '../lib/auth';
import { useCity } from '../lib/city';
import { activities } from '../lib/catalog';
import { loadGuide } from '../lib/guide';
import { resultPath } from '../lib/resultQuery';
import { cityName, t } from '../lib/i18n';

export function SearchPage() {
  const navigate = useNavigate();
  const { user } = useAuth();
  const { city, region, country, latitude, longitude } = useCity();
  const [params] = useSearchParams();
  const [query, setQuery] = useState(params.get('q') ?? '');
  const [choices, setChoices] = useState(activities);
  const [loading, setLoading] = useState(false);
  const [error, setError] = useState<string | null>(() => {
    const message = sessionStorage.getItem('unbora-search-error');
    sessionStorage.removeItem('unbora-search-error');
    return message;
  });

  const targetCity = city.trim() || 'Fortaleza';

  useEffect(() => {
    void loadGuide().then((guide) => setChoices(guide.interests));
  }, []);

  async function search(text: string) {
    if (loading || !text) return;
    setLoading(true);
    setError(null);
    const where = { city, region, country, latitude, longitude };
    try {
      const result = await searchPlaces(text, where, user?.id);
      const path = resultPath({ id: result?.id, query: text, ...where });
      sessionStorage.setItem('unbora-result', JSON.stringify(result));
      sessionStorage.setItem('unbora-result-key', result?.id || (path.split('?')[1] ?? ''));
      navigate(path);
    } catch (err) {
      setError(err instanceof Error ? err.message : t('Falha na busca'));
      setLoading(false);
    }
  }

  function onSubmit(event: FormEvent) {
    event.preventDefault();
    void search(query.trim());
  }

  return (
    <>
      <SEOHead
        title={t('Buscar Restaurantes, Cafés e Lugares em {city} · Unbora', { city: cityName(targetCity) })}
        description={`Explore bares, restaurantes, cafés e passeios em ${targetCity}. Digite o que você procura e encontre lugares com notas e fotos reais.`}
        keywords={`buscar restaurantes ${targetCity}, onde comer ${targetCity}, bares ${targetCity}, cafeterias ${targetCity}, o que fazer ${targetCity}`}
        canonical="https://unbora.com.br/search"
        city={targetCity}
        breadcrumbs={[
          { name: t('Início'), url: '/' },
          { name: t('Busca'), url: '/search' },
        ]}
      />
      <PageHead title={t('Buscar em {city}', { city: cityName(targetCity) })} />
      <form onSubmit={onSubmit} className="pg-search" role="search">
        <input
          className="field"
          type="search"
          value={query}
          onChange={(event) => setQuery(event.target.value)}
          placeholder={t('Restaurante, bar, cafeteria, praia, cultura...')}
          aria-label={t('Buscar em {city}', { city: cityName(targetCity) })}
        />
        <button className="btn" type="submit" disabled={loading || !query.trim()}>{t('Buscar')}</button>
      </form>
      <p role="status" className={error ? 'mt-4 pg-error' : 'mt-4 text-muted'}>{error ?? (loading ? t('Buscando lugares…') : '')}</p>
      <div className="lp-moods pg-choices">
        {choices.map((choice) => (
          <button key={choice.id} type="button" className="lp-mood" disabled={loading} onClick={() => void search(choice.searchHint)}>
            {t(choice.label)}
            <svg viewBox="0 0 24 24" aria-hidden><path d="M5 12h14M13 6l6 6-6 6" /></svg>
          </button>
        ))}
      </div>
      <TodayList />
    </>
  );
}
