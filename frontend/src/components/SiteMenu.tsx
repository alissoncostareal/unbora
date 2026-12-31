import { FormEvent, useEffect, useState } from 'react';
import { NavLink, useLocation, useNavigate } from 'react-router-dom';

import { searchPlaces } from '../lib/api';
import { useAuth } from '../lib/auth';
import { formatPlace, useCity } from '../lib/city';
import { resultPath } from '../lib/resultQuery';
import { goToSection, homeSections } from '../lib/scrollSection';
import { cityName, countryName, t } from '../lib/i18n';
import { LanguageSelect } from './LanguageSelect';

export function SiteMenu() {
  const navigate = useNavigate();
  const location = useLocation();
  const path = location.pathname;
  const home = path === '/home';
  const { user, logout } = useAuth();
  const { city, region, country, latitude, longitude, modelCity } = useCity();
  const [query, setQuery] = useState('');
  const [searching, setSearching] = useState(false);
  const [active, setActive] = useState<string>('intencao');
  const [mobileOpen, setMobileOpen] = useState(false);
  const initial = user?.name.trim().charAt(0).toUpperCase() || 'U';

  // Fecha o menu mobile quando a rota mudar
  useEffect(() => {
    setMobileOpen(false);
  }, [location.pathname, location.search, location.hash]);

  // Bloqueia scroll do body quando menu mobile estiver aberto
  useEffect(() => {
    if (mobileOpen) {
      document.body.style.overflow = 'hidden';
    } else {
      document.body.style.overflow = '';
    }
    return () => {
      document.body.style.overflow = '';
    };
  }, [mobileOpen]);

  async function onSearch(event: FormEvent) {
    event.preventDefault();
    const term = query.trim();
    if (!term || searching) return;
    setSearching(true);
    try {
      const path = resultPath({ query: term, city, region, country, latitude, longitude });
      const result = await searchPlaces(term, { city, region, country, latitude, longitude }, user?.id);
      sessionStorage.setItem('unbora-result', JSON.stringify(result));
      sessionStorage.setItem('unbora-result-key', path.split('?')[1] ?? '');
      navigate(path);
    } catch (err) {
      sessionStorage.setItem('unbora-search-error', err instanceof Error ? err.message : t('Falha na busca'));
      navigate(`/search?q=${encodeURIComponent(term)}`);
    } finally {
      setSearching(false);
    }
  }

  useEffect(() => {
    if (!home) return undefined;
    const mark = () => {
      const line = window.innerHeight * 0.45;
      let current: string = homeSections[0].id;
      for (const section of homeSections) {
        const el = document.getElementById(section.id);
        if (!el) continue;
        if (el.getBoundingClientRect().top <= line) current = section.id;
      }
      setActive(current);
    };
    mark();
    const timer = setTimeout(mark, 400);
    window.addEventListener('scroll', mark, { passive: true });
    return () => {
      clearTimeout(timer);
      window.removeEventListener('scroll', mark);
    };
  }, [home]);

  const visibleSections = homeSections;

  const place = modelCity ? t('{city} · cidade modelo', { city: cityName(city) }) : formatPlace(city, region);

  const handleNavClick = (sectionId: string) => {
    setActive(sectionId);
    setMobileOpen(false);
    if (home) {
      goToSection(sectionId);
    } else {
      navigate(`/home#${sectionId}`);
      setTimeout(() => goToSection(sectionId), 100);
    }
  };

  return (
    <header className="sticky top-0 z-30 border-b border-[#ece6da] bg-paper">
      <div className="mx-auto flex h-20 max-w-7xl items-center justify-between gap-4 px-4 sm:px-6 lg:px-10">
        {/* Logo e Seletor de Cidade (shrink-0 para nunca sofrer compressão) */}
        <div className="flex shrink-0 items-center gap-3 sm:gap-4">
          <NavLink
            to="/home"
            dir="ltr"
            className="font-display text-3xl font-extrabold tracking-tight leading-none text-[#0b0a0a]"
          >
            unbora.
          </NavLink>

          <NavLink
            to="/"
            title={t('Trocar de localização')}
            className="hidden sm:inline-flex items-center gap-2 rounded-full border border-[#e7dfd8] bg-[#f4f4f3] px-2.5 py-1 text-start hover:border-[#dddcda] hover:bg-[#ececea] transition-colors group shrink-0"
          >
            <span className="h-1.5 w-1.5 shrink-0 rounded-full bg-[#141414]" aria-hidden />
            <div className="flex flex-col min-w-0 max-w-[120px] md:max-w-[140px] lg:max-w-[160px] leading-tight">
              <span className="truncate text-[11px] font-bold tracking-[0.02em] text-[#1e1b19] group-hover:text-[#141414] transition-colors">
                {cityName(city.trim() || 'Fortaleza')}
              </span>
              <span className="truncate text-[9px] font-semibold tracking-[0.06em] text-[#88726d] uppercase leading-none">
                {modelCity ? t('Cidade modelo') : (region || countryName(country || 'Brasil'))}
              </span>
            </div>
            <svg className="h-3 w-3 shrink-0 text-[#88726d] group-hover:text-[#141414] transition-colors" fill="none" viewBox="0 0 24 24" stroke="currentColor">
              <path strokeLinecap="round" strokeLinejoin="round" strokeWidth={2} d="M19 9l-7 7-7-7" />
            </svg>
          </NavLink>
        </div>

        {/* Menu Desktop Central (Apenas seções editoriais, sem duplicar botões de ação) */}
        {home ? (
          <nav className="hidden xl:flex items-center justify-center gap-4 2xl:gap-6">
            {visibleSections.map((section) => {
              const isActive = active === section.id;
              return (
                <a
                  key={section.id}
                  href={`#${section.id}`}
                  onClick={(event) => {
                    event.preventDefault();
                    handleNavClick(section.id);
                  }}
                  className={`shrink-0 whitespace-nowrap px-2 py-1 text-[13px] tracking-wide transition-colors ${
                    isActive
                      ? 'font-bold text-[#141414]'
                      : 'font-medium text-[#55433e] hover:text-[#1e1b19]'
                  }`}
                >
                  {t(section.label)}
                </a>
              );
            })}
          </nav>
        ) : (
          <form onSubmit={onSearch} className="hidden xl:flex max-w-xs w-full">
            <div className="relative w-full">
              <input
                className="h-9 w-full rounded-full border border-[#e7dfd8] bg-[#f4f4f3]/60 px-3 ps-8 text-xs text-[#1e1b19] outline-none placeholder:text-[#88726d] focus:border-[#141414] focus:bg-white transition"
                value={query}
                onChange={(event) => setQuery(event.target.value)}
                placeholder={t('Buscar em {city}...', { city: cityName(city) })}
                aria-label={t('Buscar em {city}', { city: cityName(city) })}
              />
              <svg className="absolute start-2.5 top-1/2 -translate-y-1/2 h-3.5 w-3.5 text-[#88726d]" fill="none" viewBox="0 0 24 24" stroke="currentColor">
                <path strokeLinecap="round" strokeLinejoin="round" strokeWidth={2} d="M21 21l-6-6m2-5a7 7 0 11-14 0 7 7 0 0114 0z" />
              </svg>
            </div>
          </form>
        )}

        {/* Ações Direitas no Desktop (Auth) */}
        <div className="hidden xl:flex shrink-0 items-center gap-3">
          <LanguageSelect className="text-[12px] text-[#55433e]" />
          {user ? (
            <div className="flex items-center gap-2">
              <NavLink
                to="/profile"
                className="flex items-center gap-2 rounded-full border border-[#e7dfd8] px-3 py-1.5 text-[12px] font-medium text-[#1e1b19] hover:bg-[#f4f4f3] transition whitespace-nowrap"
              >
                <span className="grid h-5 w-5 place-items-center rounded-full bg-[#141414] text-[10px] font-bold text-white">
                  {initial}
                </span>
                <span className="max-w-[120px] truncate">{user.name}</span>
              </NavLink>
              <button
                type="button"
                onClick={logout}
                className="px-2 py-1 text-[11px] font-semibold text-[#88726d] hover:text-[#141414] uppercase tracking-wider transition cursor-pointer"
              >
                {t('Sair')}
              </button>
            </div>
          ) : (
            <div className="flex items-center gap-2">
              <NavLink
                to="/login"
                className="px-2.5 py-1.5 text-[12px] font-semibold tracking-[0.08em] uppercase text-[#55433e] hover:text-[#1e1b19] transition whitespace-nowrap"
              >
                {t('Entrar')}
              </NavLink>
              <NavLink
                to="/register"
                className="inline-flex h-9 items-center justify-center rounded-full bg-[#1e1b19] px-4 text-[11px] font-semibold tracking-[0.12em] text-[#fff8f5] uppercase transition-colors hover:bg-[#141414] whitespace-nowrap"
              >
                {t('Cadastrar')}
              </NavLink>
            </div>
          )}
        </div>

        {/* Botão Toggle Mobile / Tablet (< xl) */}
        <div className="flex xl:hidden items-center gap-2">
          {user && (
            <NavLink
              to="/profile"
              className="grid h-8 w-8 place-items-center rounded-full bg-[#141414] text-[11px] font-bold text-white"
              aria-label={t('Meu Perfil')}
            >
              {initial}
            </NavLink>
          )}

          <button
            type="button"
            onClick={() => setMobileOpen(!mobileOpen)}
            className="flex h-9 w-9 items-center justify-center rounded-full border border-[#e7dfd8] bg-white text-[#1e1b19] hover:bg-[#f4f4f3] transition cursor-pointer"
            aria-label={mobileOpen ? t('Fechar menu de navegação') : t('Abrir menu de navegação')}
            aria-expanded={mobileOpen}
          >
            {mobileOpen ? (
              <svg width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2" strokeLinecap="round" strokeLinejoin="round">
                <line x1="18" y1="6" x2="6" y2="18" />
                <line x1="6" y1="6" x2="18" y2="18" />
              </svg>
            ) : (
              <svg width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2" strokeLinecap="round" strokeLinejoin="round">
                <line x1="4" y1="7" x2="20" y2="7" />
                <line x1="4" y1="12" x2="20" y2="12" />
                <line x1="4" y1="17" x2="20" y2="17" />
              </svg>
            )}
          </button>
        </div>
      </div>

      {/* Drawer / Menu Mobile Suspenso */}
      {mobileOpen && (
        <div className="xl:hidden fixed inset-x-0 top-20 bottom-0 z-40 bg-black/40 backdrop-blur-xs animate-fadeIn">
          <div className="bg-white border-b border-[#e7dfd8] shadow-2xl max-h-[calc(100vh-80px)] overflow-y-auto px-6 py-6 flex flex-col gap-6">
            {/* Localização Atual */}
            <div className="flex items-center justify-between gap-3 rounded-full bg-[#f4f4f3] p-3 border border-[#e7dfd8]">
              <div className="flex items-center gap-2.5 min-w-0">
                <span className="h-2 w-2 shrink-0 rounded-full bg-[#141414]" />
                <div className="flex flex-col min-w-0 max-w-[200px] leading-tight">
                  <span className="text-xs font-bold text-[#1e1b19] truncate">{cityName(city.trim() || 'Fortaleza')}</span>
                  <span className="text-[10px] font-semibold text-[#88726d] uppercase tracking-wider truncate">
                    {modelCity ? t('Cidade modelo') : (region || countryName(country || 'Brasil'))}
                  </span>
                </div>
              </div>
              <NavLink
                to="/"
                onClick={() => setMobileOpen(false)}
                className="shrink-0 text-[10px] text-[#141414] font-bold uppercase tracking-widest bg-white px-2.5 py-1 rounded-full border border-[#dddcda]/60 hover:bg-[#f4f4f3]"
              >
                {t('Trocar Cidade')}
              </NavLink>
            </div>

            {/* Links de Seções */}
            <div className="flex flex-col gap-1">
              <span className="text-[10px] font-bold uppercase tracking-[0.16em] text-[#88726d] mb-1">
                {t('Cadernos & Navegação')}
              </span>
              {visibleSections.map((section) => {
                const isActive = active === section.id;
                return (
                  <a
                    key={section.id}
                    href={`#${section.id}`}
                    onClick={(event) => {
                      event.preventDefault();
                      handleNavClick(section.id);
                    }}
                    className={`flex items-center justify-between rounded-full px-4 py-3 text-sm transition ${
                      isActive
                        ? 'text-[#141414] font-bold bg-[#f4f4f3]'
                        : 'text-[#1e1b19] hover:bg-[#f4f4f3]/70 font-medium'
                    }`}
                  >
                    <span>{t(section.label)}</span>
                    <span className="text-xs text-[#88726d]">→</span>
                  </a>
                );
              })}
            </div>

            <LanguageSelect className="px-1 text-sm" />

            {/* Ações de Conta */}
            <div className="border-t border-[#eee7e3] pt-4 flex flex-col gap-3">
              {user ? (
                <>
                  <div className="flex items-center gap-3 px-1">
                    <span className="grid h-10 w-10 place-items-center rounded-full bg-[#141414] text-sm font-bold text-white">
                      {initial}
                    </span>
                    <div>
                      <p className="text-sm font-bold text-[#1e1b19]">{user.name}</p>
                      <p className="text-xs text-[#88726d]">{user.email}</p>
                    </div>
                  </div>

                  <div className="grid grid-cols-2 gap-2 mt-2">
                    <NavLink
                      to="/profile"
                      onClick={() => setMobileOpen(false)}
                      className="flex h-11 items-center justify-center rounded-full bg-[#f4f4f3] text-xs font-bold text-[#1e1b19] hover:bg-[#eee7e3] transition"
                    >
                      {t('Meu Perfil')}
                    </NavLink>
                    <button
                      type="button"
                      onClick={() => {
                        setMobileOpen(false);
                        logout();
                      }}
                      className="flex h-11 items-center justify-center rounded-full border border-[#dddcda] text-xs font-bold text-[#141414] hover:bg-[#f4f4f3] transition cursor-pointer"
                    >
                      {t('Sair da Conta')}
                    </button>
                  </div>
                </>
              ) : (
                <div className="flex flex-col gap-2">
                  <NavLink
                    to="/register"
                    onClick={() => setMobileOpen(false)}
                    className="flex h-12 w-full items-center justify-center rounded-full bg-[#1e1b19] text-xs font-bold tracking-[0.14em] text-white uppercase hover:bg-[#141414] transition shadow-sm"
                  >
                    {t('Cadastrar no Unbora')}
                  </NavLink>
                  <NavLink
                    to="/login"
                    onClick={() => setMobileOpen(false)}
                    className="flex h-12 w-full items-center justify-center rounded-full border border-[#dddcda] bg-white text-xs font-bold text-[#1e1b19] hover:bg-[#f4f4f3] transition"
                  >
                    {t('Já tenho conta (Entrar)')}
                  </NavLink>
                </div>
              )}
            </div>
          </div>
        </div>
      )}
    </header>
  );
}
