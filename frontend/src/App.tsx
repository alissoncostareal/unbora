import { useEffect, type ReactNode } from 'react';
import { Navigate, Route, Routes, useLocation } from 'react-router-dom';

import { DeleteAccountPage } from './pages/DeleteAccount';
import { PrivacyPage } from './pages/Privacy';
import { GuideShell } from './components/GuideShell';
import { PassportAuthModal } from './components/PassportAuthModal';
import { ScrollToTop } from './components/ScrollToTop';
import { useCity } from './lib/city';
import { trackPageChange } from './lib/insight';
import { SiteFooter } from './components/SiteFooter';
import { SiteMenu } from './components/SiteMenu';
import { CityGate } from './pages/CityGate';
import { CreatePage } from './pages/Create';
import { FavoritesPage } from './pages/Favorites';
import { HomePage } from './pages/Home';
import { LoginPage } from './pages/Login';
import { MerchantPage } from './pages/Merchant';
import { RegisterPage } from './pages/Register';
import { NotificationsPage } from './pages/Notifications';
import { ProfilePage } from './pages/Profile';
import { RatingsPage } from './pages/Ratings';
import { ResetPasswordPage } from './pages/ResetPassword';
import { ConfirmAccountPage } from './pages/ConfirmAccount';
import { ResultPage } from './pages/Result';
import { SearchPage } from './pages/Search';

const legacyRoutes: Record<string, string> = {
  '/inicio': '/home',
  '/explorar': '/home',
  '/explore': '/home',
  '/resultado': '/results',
  '/entrar': '/login',
  '/cadastrar': '/register',
  '/humor': '/home',
  '/buscar': '/search',
  '/criar': '/create',
  '/avaliacoes': '/ratings',
  '/favoritos': '/favorites',
  '/notificacoes': '/notifications',
  '/perfil': '/profile',
  '/anuncie': '/merchant',
  '/parceiro': '/merchant',
  '/lojista': '/merchant',
};

/** Contrato e portal de lojistas so existem em portugues: o leitor de tela e a direcao do texto precisam saber. */
function InPortuguese({ children }: { children: ReactNode }) {
  return <div lang="pt-BR" dir="ltr">{children}</div>;
}

export function App() {
  const { pathname: path, search, hash } = useLocation();
  useEffect(() => trackPageChange(path), [path]);
  const { modelCity } = useCity();
  const legacy = legacyRoutes[path];
  const focused = path === '/home' || path === '/results' || path.startsWith('/results/') || path.startsWith('/s/');
  const bare = path === '/' || path === '/login' || path === '/register' || path === '/reset-password' || path === '/confirm-account'
    || path === '/privacidade' || path === '/excluir-conta';

  const hasQuery = Boolean(
    path.startsWith('/s/') ||
    path.startsWith('/results/') ||
    (search && (search.includes('city=') || search.includes('q=') || search.includes('mood=') || search.includes('id=') || search.includes('snapshot=')))
  );

  if (legacy) return <Navigate to={`${legacy}${search}${hash}`} replace />;
  if (modelCity && path !== '/' && !bare && !hasQuery) return <Navigate to="/" replace />;

  return (
    <div className="flex min-h-screen flex-col">
      <ScrollToTop />
      <PassportAuthModal />
      {bare || path === '/home' ? null : <SiteMenu />}
      <div className="flex-1">
        <Routes>
          <Route path="/" element={<CityGate />} />
          <Route path="/home" element={<HomePage />} />
          <Route path="/results" element={<ResultPage />} />
          <Route path="/results/:id" element={<ResultPage />} />
          <Route path="/s/:id" element={<ResultPage />} />
          <Route path="/privacidade" element={<InPortuguese><PrivacyPage /></InPortuguese>} />
          <Route path="/excluir-conta" element={<DeleteAccountPage />} />
          <Route path="/login" element={<LoginPage />} />
          <Route path="/register" element={<RegisterPage />} />
          <Route path="/reset-password" element={<ResetPasswordPage />} />
          <Route path="/confirm-account" element={<ConfirmAccountPage />} />
          <Route path="/merchant" element={<InPortuguese><MerchantPage /></InPortuguese>} />
          <Route element={<GuideShell />}>
            <Route path="/search" element={<SearchPage />} />
            <Route path="/create" element={<CreatePage />} />
            <Route path="/ratings" element={<RatingsPage />} />
            <Route path="/favorites" element={<FavoritesPage />} />
            <Route path="/notifications" element={<NotificationsPage />} />
            <Route path="/profile" element={<ProfilePage />} />
          </Route>
        </Routes>
      </div>
      {focused || bare ? null : <SiteFooter />}
    </div>
  );
}
