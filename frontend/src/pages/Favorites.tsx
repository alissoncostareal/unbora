import { useEffect, useState, type ReactNode } from 'react';
import { Link, useSearchParams } from 'react-router-dom';
import { PageHead } from '../components/GuideShell';
import { PlaceCard } from '../components/PlaceCard';
import { deleteCheckin, fetchPersonalizedRecommendations, fetchRevisits, type Checkin, type Recommendation, type RevisitGroup } from '../lib/api';
import { useAuth } from '../lib/auth';
import { useCity } from '../lib/city';
import { getFavorites, removeFavorite, type FavoriteItem } from '../lib/favorites';
import { getSavedRoles, removeSavedRole, type SavedRole } from '../lib/savedRoles';
import { Rich } from '../components/Rich';
import { cityName, dateText, onlyPortuguese, t } from '../lib/i18n';

const TABS = ['ai_recommendations', 'checkins', 'favorites', 'saved_roles'] as const;
type ActiveTab = (typeof TABS)[number];
type PeriodFilter = 'all' | 'this_week' | 'last_week' | 'last_month' | 'older';

export function FavoritesPage() {
  const { user } = useAuth();
  const { city } = useCity();

  const [params, setParams] = useSearchParams();
  const activeTab = TABS.find((tab) => tab === params.get('tab')) ?? 'ai_recommendations';
  const [periodFilter, setPeriodFilter] = useState<PeriodFilter>('all');

  // Dados do Diário e Check-ins
  const [revisitData, setRevisitData] = useState<RevisitGroup | null>(null);
  const [loadingRevisits, setLoadingRevisits] = useState(false);
  const [deletingCheckinId, setDeletingCheckinId] = useState<string | null>(null);

  // Recomendações personalizadas de curadoria
  const [aiRecs, setAiRecs] = useState<Recommendation | null>(null);
  const [loadingAiRecs, setLoadingAiRecs] = useState(false);

  // Favoritos e Rolês Salvos
  const [favorites, setFavorites] = useState<FavoriteItem[]>([]);
  const [savedRoles, setSavedRoles] = useState<SavedRole[]>([]);

  useEffect(() => {
    // Carrega favoritos e rolês locais
    setFavorites(getFavorites());
    setSavedRoles(getSavedRoles());

    const handleFavChange = () => setFavorites(getFavorites());
    const handleRoleChange = () => setSavedRoles(getSavedRoles());

    window.addEventListener('unbora:favorites_changed', handleFavChange);
    window.addEventListener('unbora:roles_changed', handleRoleChange);

    return () => {
      window.removeEventListener('unbora:favorites_changed', handleFavChange);
      window.removeEventListener('unbora:roles_changed', handleRoleChange);
    };
  }, []);

  useEffect(() => {
    if (user) {
      loadRevisits();
    }
  }, [user]);

  useEffect(() => {
    loadAiRecommendations();
  }, [user, city]);

  async function loadRevisits() {
    if (!user) return;
    try {
      setLoadingRevisits(true);
      const res = await fetchRevisits(user.id);
      setRevisitData(res);
    } catch (err) {
      console.warn('Erro ao carregar visitas:', err);
    } finally {
      setLoadingRevisits(false);
    }
  }

  async function loadAiRecommendations() {
    try {
      setLoadingAiRecs(true);
      const res = await fetchPersonalizedRecommendations({
        userId: user?.id,
        city: city || 'Fortaleza',
      });
      setAiRecs(res);
    } catch (err) {
      console.warn('Erro ao carregar recomendações:', err);
    } finally {
      setLoadingAiRecs(false);
    }
  }

  async function handleDeleteCheckin(id: string) {
    if (!user || deletingCheckinId) return;
    if (!confirm(t('Deseja remover este check-in do seu histórico?'))) return;
    setDeletingCheckinId(id);
    try {
      await deleteCheckin(id, user.id);
      await loadRevisits();
    } catch (err) {
      console.error('Erro ao remover check-in:', err);
    } finally {
      setDeletingCheckinId(null);
    }
  }

  const allCheckins: Checkin[] = revisitData
    ? [...revisitData.thisWeek, ...revisitData.lastWeek, ...revisitData.lastMonth, ...revisitData.older]
    : [];

  const getFilteredCheckins = (): Checkin[] => {
    if (!revisitData) return [];
    switch (periodFilter) {
      case 'this_week':
        return revisitData.thisWeek;
      case 'last_week':
        return revisitData.lastWeek;
      case 'last_month':
        return revisitData.lastMonth;
      case 'older':
        return revisitData.older;
      case 'all':
      default:
        return allCheckins;
    }
  };

  const filteredCheckins = getFilteredCheckins();
  const suggestions = revisitData?.revisitSuggestions || [];

  const tabs: [ActiveTab, string][] = [
    ['ai_recommendations', t('Para você')],
    ['checkins', t('Visitas ({count})', { count: allCheckins.length })],
    ['favorites', t('Favoritos ({count})', { count: favorites.length })],
    ['saved_roles', t('Rolês Salvos ({count})', { count: savedRoles.length })],
  ];
  const periods: [PeriodFilter, string][] = [
    ['all', t('Todos ({count})', { count: allCheckins.length })],
    ['this_week', t('Esta Semana ({count})', { count: revisitData?.thisWeek.length || 0 })],
    ['last_week', t('Semana Passada ({count})', { count: revisitData?.lastWeek.length || 0 })],
    ['last_month', t('Mês Passado ({count})', { count: revisitData?.lastMonth.length || 0 })],
    ['older', t('Mais Antigos ({count})', { count: revisitData?.older.length || 0 })],
  ];
  const day = (value: string) => dateText(value, { day: '2-digit', month: 'short', year: 'numeric' });

  return (
    <>
      <PageHead title={t('Seus lugares')} />
      <div className="pg-tabs">
        {tabs.map(([id, label]) => (
          <button key={id} type="button" aria-pressed={activeTab === id} onClick={() => setParams(id === 'ai_recommendations' ? {} : { tab: id }, { replace: true })}>{label}</button>
        ))}
      </div>

      {activeTab === 'ai_recommendations' ? (
        loadingAiRecs ? (
          <p className="pg-wait" role="status">{t('Cruzando seus check-ins para descobrir novas experiências na cidade...')}</p>
        ) : !aiRecs || aiRecs.places.length === 0 ? (
          <Empty title={t('Nenhuma recomendação gerada ainda')} text={t('Faça mais check-ins nos seus locais prediletos para refinarmos as sugestões ao seu estilo de rolê!')}>
            <button type="button" className="btn is-quiet" onClick={loadAiRecommendations}>{t('Tentar de novo')}</button>
          </Empty>
        ) : (
          <section className="mt-10">
            <p className="pg-lead">{onlyPortuguese(aiRecs.subtitle) || t('Lugares inéditos selecionados a partir do seu histórico em {city}.', { city: cityName(city || 'Fortaleza') })}</p>
            <div className="pg-cards">
              {aiRecs.places.map((place) => (
                <PlaceCard
                  key={`${place.placeId ?? place.name}-${place.address ?? ''}`}
                  place={place}
                  score={null}
                  meta=""
                  reason={place.description}
                  onDismiss={() => setAiRecs((recs) => recs && { ...recs, places: recs.places.filter((item) => item !== place) })}
                  onShare={() => void navigator.share?.({ title: place.name, text: place.description, url: window.location.href }).catch(() => undefined)}
                />
              ))}
            </div>
          </section>
        )
      ) : null}

      {activeTab === 'checkins' && !user ? (
        <Empty title={t('Acesse para ver suas visitas')} text={t('Faça login para acompanhar o histórico de lugares que você visitou na semana ou mês passado.')}>
          <Link to="/login" className="btn">{t('Entrar')}</Link>
        </Empty>
      ) : null}

      {activeTab === 'checkins' && user ? (
        <>
          {suggestions.length > 0 ? (
            <section className="pg-part">
              <h2>{t('Lugares especiais para revisitar')}</h2>
              <ul className="pg-rows">
                {suggestions.map((item) => (
                  <PlaceRow key={item.placeId} name={item.placeName} image={item.imageUrl} lines={[item.inviteMessage, item.daysSinceLastVisit === 7 ? t('Semana passada') : t('{days} dias atrás', { days: item.daysSinceLastVisit })]} note={item.notes} mapsUrl={item.mapsUrl} />
                ))}
              </ul>
            </section>
          ) : null}
          <div className="pg-tabs is-soft">
            {periods.map(([id, label]) => <button key={id} type="button" aria-pressed={periodFilter === id} onClick={() => setPeriodFilter(id)}>{label}</button>)}
          </div>
          {loadingRevisits && !revisitData ? <p className="pg-wait" role="status">{t('Carregando')}</p> : null}
          {!loadingRevisits && filteredCheckins.length === 0 ? <p className="pg-wait">{t('Nenhum check-in registrado neste período.')}</p> : null}
          <ul className="pg-rows">
            {filteredCheckins.map((item) => (
              <PlaceRow key={item.id} name={item.placeName} image={item.imageUrl} lines={[item.city, t('Visitado em {date}', { date: day(item.visitedAt) }), item.rating ? t('Sua nota: {rating} de 5', { rating: item.rating }) : undefined]} note={item.notes} mapsUrl={item.mapsUrl}>
                <button type="button" className="link is-soft" disabled={deletingCheckinId === item.id} onClick={() => handleDeleteCheckin(item.id)}>{deletingCheckinId === item.id ? t('Removendo...') : t('Remover')}</button>
              </PlaceRow>
            ))}
          </ul>
        </>
      ) : null}

      {activeTab === 'favorites' && favorites.length === 0 ? (
        <Empty
          title={t('Nenhum lugar favoritado ainda')}
          text={<Rich text="Quando você encontrar lugares que quer visitar depois, clique no botão {button} no card para guardá-los aqui!" parts={{ button: <strong>{t('Salvar')}</strong> }} />}
        >
          <Link to="/home" className="btn">{t('Explorar Cidade')}</Link>
        </Empty>
      ) : null}
      {activeTab === 'favorites' ? (
        <ul className="pg-rows">
          {favorites.map((item) => (
            <PlaceRow key={item.id} name={item.name} image={item.imageUrl} lines={[item.type, item.address]} mapsUrl={item.mapsUrl}>
              <button type="button" className="link is-soft" onClick={() => removeFavorite(item.id)}>{t('Remover')}</button>
            </PlaceRow>
          ))}
        </ul>
      ) : null}

      {activeTab === 'saved_roles' && savedRoles.length === 0 ? (
        <Empty
          title={t('Nenhum rolê salvo ainda')}
          text={<Rich text="Quando você fizer uma busca ou recomendação de rolê, clique no botão {button} para guardar seu roteiro no perfil!" parts={{ button: <strong>{t('Salvar este Rolê')}</strong> }} />}
        >
          <Link to="/home" className="btn">{t('Explorar Cidade')}</Link>
        </Empty>
      ) : null}
      {activeTab === 'saved_roles' ? savedRoles.map((role) => (
        <section key={role.id} className="pg-part">
          <h2>{role.title}</h2>
          <p className="mt-2 text-muted">{t('Rolê em {city} · {date}', { city: cityName(role.city), date: day(role.savedAt) })}</p>
          <ul className="pg-rows">
            {role.places.slice(0, 6).map((place) => <PlaceRow key={place.placeId ?? place.name} name={place.name} image={place.imageUrl} lines={[place.type]} mapsUrl={place.mapsUrl} />)}
          </ul>
          <button type="button" className="link is-soft mt-5" onClick={() => removeSavedRole(role.id)}>{t('Excluir Rolê')}</button>
        </section>
      )) : null}
    </>
  );
}

function Empty({ title, text, children }: { title: string; text: ReactNode; children?: ReactNode }) {
  return (
    <div className="pg-empty">
      <h2>{title}</h2>
      <p>{text}</p>
      {children ? <div className="pg-acts">{children}</div> : null}
    </div>
  );
}

function PlaceRow({ name, image, lines, note, mapsUrl, children }: {
  name: string;
  image?: string;
  lines: (string | undefined)[];
  note?: string;
  mapsUrl?: string;
  children?: ReactNode;
}) {
  return (
    <li className="pg-row">
      {image ? <img src={image} alt="" loading="lazy" onError={(event) => { event.currentTarget.hidden = true; }} /> : null}
      <div>
        <h3>{name}</h3>
        {lines.filter(Boolean).map((line) => <p key={line}>{line}</p>)}
        {note ? <p className="text-ink">{note}</p> : null}
        <div className="pg-row-acts">
          {mapsUrl ? <a className="link" href={mapsUrl} target="_blank" rel="noreferrer">{t('Ver no mapa')}</a> : null}
          {children}
        </div>
      </div>
    </li>
  );
}
