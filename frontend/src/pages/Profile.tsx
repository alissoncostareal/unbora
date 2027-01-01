import { useEffect, useState } from 'react';
import { Link } from 'react-router-dom';
import { fetchRevisits, type RevisitGroup } from '../lib/api';
import { useAuth } from '../lib/auth';
import { getFavorites, type FavoriteItem } from '../lib/favorites';
import { getSavedRoles, type SavedRole } from '../lib/savedRoles';
import { GoTo, PageHead } from '../components/GuideShell';
import { t } from '../lib/i18n';

export function ProfilePage() {
  const { user, logout } = useAuth();
  const [revisitData, setRevisitData] = useState<RevisitGroup | null>(null);
  const [favorites, setFavorites] = useState<FavoriteItem[]>([]);
  const [savedRoles, setSavedRoles] = useState<SavedRole[]>([]);

  useEffect(() => {
    setFavorites(getFavorites());
    setSavedRoles(getSavedRoles());

    const onFav = () => setFavorites(getFavorites());
    const onRole = () => setSavedRoles(getSavedRoles());

    window.addEventListener('unbora:favorites_changed', onFav);
    window.addEventListener('unbora:roles_changed', onRole);

    return () => {
      window.removeEventListener('unbora:favorites_changed', onFav);
      window.removeEventListener('unbora:roles_changed', onRole);
    };
  }, []);

  useEffect(() => {
    if (user) {
      fetchRevisits(user.id)
        .then(setRevisitData)
        .catch((e) => console.warn('Não foi possível carregar visitas:', e));
    }
  }, [user]);

  if (!user) {
    return (
      <PageHead title={t('Sua Conta')} lead={t('Entre para salvar seus lugares favoritos, acessar benefícios exclusivos e curadoria personalizada.')}>
        <div className="pg-acts">
          <Link to="/login" className="btn">{t('Entrar')}</Link>
          <Link to="/register" className="btn is-quiet">{t('Criar Conta')}</Link>
        </div>
      </PageHead>
    );
  }

  const visits = revisitData?.totalCheckins || 0;
  return (
    <>
      <PageHead title={user.name} lead={user.businessName ? `${user.email}, ${user.businessName}` : user.email} />
      <div className="pg-rows">
        <GoTo to="/favorites" title={t('Para você')} note={t('Lugares novos pelo seu gosto')} />
        <GoTo to="/favorites?tab=checkins" title={t('Visitas')} note={t('{count} lugares visitados', { count: visits })} />
        <GoTo to="/favorites?tab=favorites" title={t('Lugares Favoritos')} note={t('{count} lugares salvos', { count: favorites.length })} />
        <GoTo to="/favorites?tab=saved_roles" title={t('Rolês Salvos')} note={t('{count} roteiros guardados', { count: savedRoles.length })} />
        <GoTo to="/merchant" title={user.role === 'merchant' ? t('Painel de Gestão do Lojista') : t('Anunciar meu lugar')} />
        <GoTo to="/excluir-conta" title={t('Excluir conta')} />
      </div>
      <div className="pg-acts"><button type="button" className="btn is-quiet" onClick={logout}>{t('Sair da Conta')}</button></div>
    </>
  );
}
