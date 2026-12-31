import { useEffect, useMemo, useRef, useState, type CSSProperties, type ReactNode } from 'react';
import { useNavigate, useSearchParams } from 'react-router-dom';

import { Landing } from './Landing';
import './landing.css';
import './mood.css';
import { cachedCityPhoto, fetchCityPhoto, smallPhoto, type CityPhoto } from '../lib/cityPhoto';
import { SEOHead } from './SEOHead';
import { prepareCity, recommend, searchPlaces } from '../lib/api';
import { useAuth } from '../lib/auth';
import { isBrazilianState, placeArea, useCity } from '../lib/city';
import { getNeighborhoodsForCity, JOURNEY_KEY, type JourneyChoice } from '../lib/catalog';
import { getGuide, loadGuide } from '../lib/guide';
import { resultPath } from '../lib/resultQuery';
import { scrollToSection } from '../lib/scrollSection';
import { cityName as cityLabel, t } from '../lib/i18n';

const DRAFT_KEY = 'unbora-draft';

const steps = [
  { key: 'mood', short: 'Sentir', kicker: '01', question: 'Como você quer se sentir depois de sair?', hint: 'Uma escolha.' },
  { key: 'interests', short: 'Combina', kicker: '02', question: 'O que combina com você hoje?', hint: 'Pode marcar mais de um.' },
  { key: 'neighborhoods', short: 'Onde', kicker: '03', question: 'Em quais bairros você quer procurar?', hint: 'Marque um ou mais, ou deixe em tanto faz.' },
  { key: 'social', short: 'Com quem', kicker: '04', question: 'Como você quer passar esse tempo?', hint: 'Uma escolha.' },
  { key: 'budget', short: 'Gasto', kicker: '05', question: 'Quanto quer gastar?', hint: 'Arraste até o valor.' },
  { key: 'time', short: 'Tempo', kicker: '06', question: 'Quanto tempo você tem?', hint: 'Uma escolha.' },
] as const;

export function MoodGuide() {
  const navigate = useNavigate();
  const [params] = useSearchParams();
  const preset = getGuide().moods.find((mood) => mood.label === params.get('mood'));
  const { user } = useAuth();
  const { city, region, country, latitude, longitude } = useCity();
  const cityName = cityLabel(city.trim() || 'Fortaleza');
  const [guide, setGuide] = useState(getGuide);
  const [step, setStep] = useState(0);
  const [asking, setAsking] = useState(Boolean(preset));
  const lastStep = useRef(0);
  const back = useRef(false);
  if (lastStep.current !== step) {
    back.current = step < lastStep.current;
    lastStep.current = step;
  }
  const [moodLabel, setMoodLabel] = useState(preset?.label ?? '');
  const [picked, setPicked] = useState<string[]>([]);
  const [selectedNeighborhoods, setSelectedNeighborhoods] = useState<string[]>([]);
  const [social, setSocial] = useState('');
  const [budget, setBudget] = useState(getGuide().budget.defaultValue);
  const [timeId, setTimeId] = useState('');
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState<string | null>(null);
  const [draftReady, setDraftReady] = useState(false);
  const pendingSection = useRef<string | null>(null);
  const area = placeArea(city, region);
  const placeLine = isBrazilianState(area) ? `${city.trim()}, ${area}` : city.trim();
  const [neighborhoodQuery, setNeighborhoodQuery] = useState('');
  const availableNeighborhoods = useMemo(() => getNeighborhoodsForCity(city), [city]);

  const allNeighborhoods = useMemo(() => {
    const list: string[] = [...availableNeighborhoods];
    selectedNeighborhoods.forEach((b) => {
      if (b && b !== 'indiferente' && !list.includes(b)) {
        list.push(b);
      }
    });
    return list;
  }, [availableNeighborhoods, selectedNeighborhoods]);

  const filteredNeighborhoods = useMemo(() => {
    const q = neighborhoodQuery
      .normalize('NFD')
      .replace(/[\u0300-\u036f]/g, '')
      .toLowerCase()
      .trim();
    if (!q) return allNeighborhoods;
    return allNeighborhoods.filter((b) =>
      b
        .normalize('NFD')
        .replace(/[\u0300-\u036f]/g, '')
        .toLowerCase()
        .includes(q)
    );
  }, [allNeighborhoods, neighborhoodQuery]);

  const trimmedQuery = neighborhoodQuery.trim();
  const queryNormalized = trimmedQuery
    .normalize('NFD')
    .replace(/[\u0300-\u036f]/g, '')
    .toLowerCase();
  const queryAlreadyExists = allNeighborhoods.some(
    (b) =>
      b
        .normalize('NFD')
        .replace(/[\u0300-\u036f]/g, '')
        .toLowerCase() === queryNormalized
  );
  const showAddCustomOption = trimmedQuery.length >= 2 && !queryAlreadyExists;

  useEffect(() => {
    prepareCity({ city, country, latitude, longitude });
  }, [city, country, latitude, longitude]);

  useEffect(() => {
    void loadGuide().then(setGuide);
  }, []);

  const [photo, setPhoto] = useState<CityPhoto | null>(() => cachedCityPhoto({ city, region, country }));
  useEffect(() => {
    if (!asking) return;
    setPhoto((shown) => shown ?? cachedCityPhoto({ city, region, country }));
    const control = new AbortController();
    fetchCityPhoto({ city, region, country, latitude, longitude }, control.signal).then(setPhoto).catch(() => undefined);
    return () => control.abort();
  }, [asking, city, region, country, latitude, longitude]);

  const { moods, interests, company, durations } = guide;
  const budgetMax = guide.budget.max;

  useEffect(() => {
    if (!params.get('mood')) {
      const raw = sessionStorage.getItem(DRAFT_KEY);
      if (raw) {
        try {
          const draft = JSON.parse(raw) as {
            step?: number;
            moodLabel?: string;
            picked?: string[];
            selectedNeighborhoods?: string[];
            social?: string;
            budget?: number;
            timeId?: string;
          };
          if (draft.step && draft.step > 0) {
            setStep(Math.min(draft.step, steps.length - 1));
            if (draft.moodLabel) setMoodLabel(draft.moodLabel);
            if (draft.picked) setPicked(draft.picked);
            if (draft.selectedNeighborhoods) setSelectedNeighborhoods(draft.selectedNeighborhoods);
            if (draft.social) setSocial(draft.social);
            if (typeof draft.budget === 'number') setBudget(draft.budget);
            if (draft.timeId) setTimeId(draft.timeId);
          }
        } catch {
          sessionStorage.removeItem(DRAFT_KEY);
        }
      }
    }
    setDraftReady(true);
  }, [params]);

  useEffect(() => {
    if (!draftReady || busy) return;
    sessionStorage.setItem(DRAFT_KEY, JSON.stringify({
      step, moodLabel, picked, selectedNeighborhoods, social, budget, timeId,
    }));
  }, [draftReady, busy, step, moodLabel, picked, selectedNeighborhoods, social, budget, timeId]);

  useEffect(() => {
    const onSection = (event: Event) => {
      const id = (event as CustomEvent<string>).detail;
      if (step === 0 && !busy) {
        scrollToSection(id);
        return;
      }
      pendingSection.current = id;
      setBusy(false);
      setStep(0);
    };
    window.addEventListener('unbora-section', onSection);
    return () => window.removeEventListener('unbora-section', onSection);
  }, [step, busy]);

  useEffect(() => {
    if (pendingSection.current) {
      const id = pendingSection.current;
      pendingSection.current = null;
      const timer = window.setTimeout(() => scrollToSection(id), 80);
      return () => window.clearTimeout(timer);
    }
    window.scrollTo(0, 0);
  }, [step, busy]);

  const isIndiferente = selectedNeighborhoods.length === 0 || selectedNeighborhoods.includes('indiferente');

  function toggleNeighborhood(bairro: string) {
    if (bairro === 'indiferente') {
      setSelectedNeighborhoods([]);
      return;
    }
    setSelectedNeighborhoods((current) => {
      const withoutIndiferente = current.filter((b) => b !== 'indiferente');
      if (withoutIndiferente.includes(bairro)) {
        return withoutIndiferente.filter((b) => b !== bairro);
      }
      return [...withoutIndiferente, bairro];
    });
  }

  const ready = [
    Boolean(moodLabel),
    picked.length > 0,
    true,
    Boolean(social),
    true,
    Boolean(timeId),
  ][step];

  function toggleInterest(id: string) {
    setPicked((current) => (current.includes(id) ? current.filter((item) => item !== id) : [...current, id]));
  }

  async function finish(chosenTimeId = timeId) {
    const mood = moods.find((item) => item.label === moodLabel);
    const chosen = interests.filter((item) => picked.includes(item.id));
    const withWhom = company.find((item) => item.label === social);
    const time = durations.find((item) => item.id === chosenTimeId);
    if (busy || !mood || chosen.length === 0 || !withWhom || !time) return;

    const effectiveNeighborhoods = selectedNeighborhoods.filter((b) => b !== 'indiferente');

    const journey: JourneyChoice = {
      moodLabel: mood.label,
      moodLine: mood.line,
      interests: chosen.map((item) => item.label),
      neighborhoods: effectiveNeighborhoods,
      social: withWhom.label,
      budgetReais: budget,
      time: time.label,
      city,
      latitude,
      longitude,
    };

    setBusy(true);
    setError(null);
    try {
      const spend = budget >= budgetMax ? 'sem teto de gasto' : `gastar até ${budget} reais`;
      const neighborhoodClause = effectiveNeighborhoods.length > 0
        ? `Bairros preferidos: ${effectiveNeighborhoods.join(', ')}.`
        : '';
      const result = await recommend({
        humor: mood.value,
        sentir: `${withWhom.value}. ${neighborhoodClause} ${spend}. Tempo disponível: ${time.value}.`.trim(),
        activities: chosen,
        city,
        region,
        country,
        latitude,
        longitude,
        userId: user?.id,
      });
      const path = resultPath({
        id: result?.id,
        city,
        region,
        country,
        latitude,
        longitude,
        moodLabel: mood.label,
        interestIds: chosen.map((item) => item.id),
        neighborhoods: effectiveNeighborhoods,
        social: withWhom.label,
        budgetReais: budget,
        timeId: time.id,
      });
      sessionStorage.setItem(JOURNEY_KEY, JSON.stringify(journey));
      sessionStorage.setItem('unbora-result', JSON.stringify(result));
      sessionStorage.setItem('unbora-result-key', result?.id || (path.split('?')[1] ?? ''));
      sessionStorage.removeItem('unbora-search-error');
      sessionStorage.removeItem(DRAFT_KEY);
      navigate(path);
    } catch (err) {
      setError(err instanceof Error ? err.message : t('Não foi possível buscar agora.'));
      setBusy(false);
    }
  }

  async function search(term: string) {
    const place = { city: city.trim() || 'Fortaleza', region, country, latitude, longitude };
    const path = resultPath({ query: term, ...place });
    setBusy(true);
    try {
      const result = await searchPlaces(term, place, user?.id);
      sessionStorage.setItem('unbora-result', JSON.stringify(result));
      sessionStorage.setItem('unbora-result-key', path.split('?')[1] ?? '');
      navigate(path);
    } catch (err) {
      sessionStorage.setItem('unbora-search-error', err instanceof Error ? err.message : t('Falha na busca'));
      navigate(`/search?q=${encodeURIComponent(term)}`);
    }
  }

  function next() {
    if (!ready || busy) return;
    if (step === steps.length - 1) {
      void finish();
      return;
    }
    setStep((current) => current + 1);
  }

  const current = { ...steps[step], question: t(steps[step].question), hint: t(steps[step].hint) };
  const opening = step === 0 && !asking;
  const continueLabel = step === steps.length - 1 ? t('Ver recomendações →') : t('Continuar →');

  const homeFaqs = [
    {
      question: `Como o Unbora recomenda lugares e restaurantes em ${cityName}?`,
      answer: `O Unbora cruza seu humor, interesses, bairros de preferência, companhia, tempo disponível e orçamento com os melhores estabelecimentos em ${cityName}, entregando fotos reais, endereço e o motivo da recomendação.`,
    },
    {
      question: 'O Unbora é gratuito para os usuários?',
      answer: 'Sim, o acesso ao guia de lugares, recomendações sob medida, roteiros urbanos e benefícios Unbora Perks é 100% gratuito.',
    },
    {
      question: `Como encontrar cafeterias, bares e restaurantes para trabalhar ou relaxar em ${cityName}?`,
      answer: `Você pode filtrar por momentos (como "Relaxar", "Animado", "Cafés", "Gastronomia", "Em paz") para receber sugestões selecionadas com a atmosfera ideal para o seu objetivo.`,
    },
    {
      question: 'Como anunciar meu bar, cafeteria ou restaurante no Unbora?',
      answer: 'Restaurantes e bares podem se cadastrar pelo portal de parceiros em unbora.com.br/merchant ou business.unbora.com.br para obter destaque exclusivo e criar benefícios do Unbora Perks.',
    },
  ];

  if (opening) {
    return (
      <div className="flex flex-1 flex-col bg-white">
        <SEOHead
          title={t('Guia de Lugares, Onde Comer, Bares e Rolês em {cityName} · Unbora', { cityName })}
          description={`Descubra o que fazer hoje em ${cityName}: restaurantes, bares, cafeterias e eventos culturais com fotos reais, notas e curadoria autêntica.`}
          keywords={`guia gastronômico ${cityName}, onde comer em ${cityName}, bares ${cityName}, restaurantes ${cityName}, o que fazer hoje ${cityName}, cafeterias ${cityName}, rolês em ${cityName}, turismo urbano`}
          canonical="https://unbora.com.br/home"
          city={cityName}
          faqs={homeFaqs}
          breadcrumbs={[
            { name: t('Início'), url: '/' },
            { name: cityName, url: '/home' },
          ]}
        />
        <Landing
          city={city.trim() || 'Fortaleza'}
          moods={moods.map((item) => item.label)}
          onAsk={(mood) => {
            if (mood) {
              setMoodLabel(mood);
              setStep(1);
            }
            setAsking(true);
            window.scrollTo(0, 0);
          }}
          onSearch={(term) => void search(term)}
        />
      </div>
    );
  }

  const answers = [
    t(moodLabel),
    interests.filter((item) => picked.includes(item.id)).map((item) => t(item.label)).join(', '),
    isIndiferente ? t('Toda a cidade') : selectedNeighborhoods.join(', '),
    t(social),
    budget >= budgetMax ? `R$ ${budgetMax}+` : `R$ ${budget}`,
    t(durations.find((item) => item.id === timeId)?.label ?? ''),
  ];

  const top = (
    <header className="mg-top">
      {photo ? <img className="mg-photo" src={smallPhoto(photo.image, 1920)} alt="" /> : null}
      <div className="mg-veil" aria-hidden />
      <nav className="lp-w mg-nav">
        <button type="button" className="lp-brand" onClick={() => { setBusy(false); setAsking(false); setStep(0); }}>
          unbora<b>.</b>
        </button>
        <span className="mg-city">{cityName}</span>
        <span className="lp-space" />
        {busy ? null : <span className="mg-count">{t('{step} de {total}', { step: step + 1, total: steps.length })}</span>}
      </nav>
      <div className="lp-w mg-bar" aria-hidden>
        <i style={{ transform: `scaleX(${busy ? 1 : (step + 1) / steps.length})` }} />
      </div>
    </header>
  );

  if (busy) {
    return (
      <main className="lp mg">
        {top}
        <section className="lp-w">
          <div className="lp-qa mg-qa" aria-live="polite">
            <span className="lp-p" aria-hidden>{t('P.')}</span>
            <h1>{t('Para onde eu vou hoje em {cityName}?', { cityName })}</h1>
            <span className="lp-r" aria-hidden>{t('R.')}</span>
            <div>
              <p className="mg-wait">{t('Procurando lugares que combinam com você.')}</p>
              <div className="mg-seek" aria-hidden><i /></div>
            </div>
          </div>
        </section>
      </main>
    );
  }

  return (
    <main className="lp mg">
      <SEOHead
        title={t('Passo {step}: {question} · Unbora {cityName}', { step: step + 1, question: current.question, cityName })}
        description={`Personalize seu roteiro em ${cityName}: escolha seu estilo, orçamento e tempo para encontrar os melhores restaurantes, cafés e bares.`}
        canonical="https://unbora.com.br/home"
        city={cityName}
      />
      {top}

      <section className="lp-w mg-body">
        {step > 0 ? (
          <ol className="mg-log" aria-label={t('Suas respostas')}>
            {steps.slice(0, step).map((item, index) => (
              <li key={item.key}>
                <button type="button" onClick={() => setStep(index)}>
                  <span>{t(item.short)}</span>
                  <b>{answers[index] || '—'}</b>
                </button>
              </li>
            ))}
          </ol>
        ) : null}

        <div key={step} className={`lp-qa mg-qa ${back.current ? 'mg-from-back' : 'mg-from-next'}`}>
          <span className="lp-p" aria-hidden>{t('P.')}</span>
          <div>
            <h1>{current.question}</h1>
            <p className="mg-hint">{current.hint}</p>
          </div>
          <span className="lp-r" aria-hidden>{t('R.')}</span>

          <div className="mg-answer">
            {step === 0 ? (
              <div className="mg-opts" role="group" aria-label={current.question}>
                {moods.map((item) => (
                  <Choice
                    key={item.label}
                    selected={moodLabel === item.label}
                    onClick={() => {
                      setMoodLabel(item.label);
                      setStep(1);
                    }}
                  >
                    {t(item.label)}
                  </Choice>
                ))}
              </div>
            ) : null}

            {step === 1 ? (
              <div className="mg-opts" role="group" aria-label={current.question}>
                {interests.map((item) => (
                  <Choice key={item.id} multi selected={picked.includes(item.id)} onClick={() => toggleInterest(item.id)}>
                    {t(item.label)}
                    <Mark name={item.label} />
                  </Choice>
                ))}
              </div>
            ) : null}

            {step === 2 ? (
              <div>
                <label className="mg-search">
                  <svg viewBox="0 0 24 24" aria-hidden>
                    <circle cx="11" cy="11" r="7" />
                    <path d="M20 20l-3.5-3.5" />
                  </svg>
                  <input
                    type="text"
                    value={neighborhoodQuery}
                    onChange={(e) => setNeighborhoodQuery(e.target.value)}
                    onKeyDown={(e) => {
                      if (e.key === 'Enter') {
                        e.preventDefault();
                        if (trimmedQuery) {
                          const exactMatch = allNeighborhoods.find(
                            (b) =>
                              b
                                .normalize('NFD')
                                .replace(/[\u0300-\u036f]/g, '')
                                .toLowerCase() === queryNormalized
                          );
                          toggleNeighborhood(exactMatch || trimmedQuery);
                          setNeighborhoodQuery('');
                        }
                      }
                    }}
                    placeholder={t('Buscar bairro em {cityName}', { cityName })}
                    aria-label={t('Buscar bairro em {cityName}', { cityName })}
                  />
                  {neighborhoodQuery ? (
                    <button type="button" onClick={() => setNeighborhoodQuery('')} aria-label={t('Limpar busca')}>×</button>
                  ) : null}
                </label>

                {!isIndiferente ? (
                  <p className="mg-picked">
                    {t('Marcados: {places}.', { places: selectedNeighborhoods.join(', ') })}{' '}
                    <button type="button" onClick={() => setSelectedNeighborhoods([])}>{t('Limpar')}</button>
                  </p>
                ) : null}

                <div className="mg-opts" role="group" aria-label={current.question}>
                  {!neighborhoodQuery ? (
                    <Choice selected={isIndiferente} onClick={() => toggleNeighborhood('indiferente')}>
                      {t('Tanto faz')}
                      <small>{t('Toda a cidade')}</small>
                    </Choice>
                  ) : null}

                  {showAddCustomOption ? (
                    <Choice
                      multi
                      selected={!isIndiferente && selectedNeighborhoods.includes(trimmedQuery)}
                      onClick={() => {
                        toggleNeighborhood(trimmedQuery);
                        setNeighborhoodQuery('');
                      }}
                    >
                      &ldquo;{trimmedQuery}&rdquo;
                      <small>{t('Adicionar bairro')}</small>
                    </Choice>
                  ) : null}

                  {filteredNeighborhoods.map((bairro) => (
                    <Choice
                      key={bairro}
                      multi
                      selected={!isIndiferente && selectedNeighborhoods.includes(bairro)}
                      onClick={() => toggleNeighborhood(bairro)}
                    >
                      {bairro}
                    </Choice>
                  ))}
                </div>

                {filteredNeighborhoods.length === 0 && !showAddCustomOption ? (
                  <p className="mg-empty">
                    {availableNeighborhoods.length === 0
                      ? t('Digite o nome de qualquer bairro de {cityName}, ou deixe em "Tanto faz" para procurar na cidade toda.', { cityName })
                      : t('Nenhum bairro com esse nome. Digite o nome completo e aperte Enter para adicionar.')}
                  </p>
                ) : null}
              </div>
            ) : null}

            {step === 3 ? (
              <div className="mg-opts" role="group" aria-label={current.question}>
                {company.map((item) => (
                  <Choice key={item.label} selected={social === item.label} onClick={() => setSocial(item.label)}>
                    {t(item.label)}
                  </Choice>
                ))}
              </div>
            ) : null}

            {step === 4 ? (
              <div className="mg-budget">
                <p className="mg-money">
                  {budget >= budgetMax ? `R$ ${budgetMax}+` : `R$ ${budget}`}
                  <small>{t('por pessoa')}</small>
                </p>
                <input
                  className="mg-range"
                  type="range"
                  min={guide.budget.min}
                  max={guide.budget.max}
                  step={guide.budget.step}
                  value={budget}
                  aria-label={t('Quanto quer gastar')}
                  style={{ '--fill': `${((budget - guide.budget.min) / Math.max(1, guide.budget.max - guide.budget.min)) * 100}%` } as CSSProperties}
                  onChange={(event) => setBudget(Number(event.target.value))}
                />
                <div className="mg-scale">
                  <span>R$ {guide.budget.min}</span>
                  <span>R$ {guide.budget.max}+</span>
                </div>
                <p className="mg-hint">{t('Média estimada para café, refeição ou entrada.')}</p>
              </div>
            ) : null}

            {step === 5 ? (
              <div className="mg-opts" role="group" aria-label={current.question}>
                {durations.map((item) => (
                  <Choice key={item.id} selected={timeId === item.id} onClick={() => setTimeId(item.id)}>
                    {t(item.label)}
                  </Choice>
                ))}
              </div>
            ) : null}

            {error ? <p className="mg-error" role="alert">{error}</p> : null}
          </div>
        </div>
      </section>

      <footer className="mg-foot">
        <div className="lp-w">
          <button
            type="button"
            className="mg-prev"
            onClick={() => (step === 0 ? setAsking(false) : setStep((currentStep) => currentStep - 1))}
          >
            {t('← Voltar')}
          </button>
          {step === 0 && !moodLabel ? null : (
            <button type="button" className="lp-go" disabled={!ready || busy} onClick={next}>
              {continueLabel}
            </button>
          )}
        </div>
      </footer>
    </main>
  );
}

function Choice({
  selected,
  multi,
  onClick,
  children,
}: {
  selected: boolean;
  multi?: boolean;
  onClick: () => void;
  children: ReactNode;
}) {
  return (
    <button type="button" aria-pressed={selected} onClick={onClick} className={`mg-opt${multi ? ' is-multi' : ''}`}>
      <span className="mg-tick" aria-hidden>
        <svg viewBox="0 0 16 16"><path d="M3.5 8.5l3 3 6-7" /></svg>
      </span>
      <span className="mg-label">{children}</span>
    </button>
  );
}

function Mark({ name }: { name: string }) {
  const paths: Record<string, string> = {
    Cafés: 'M6 8h10v5a5 5 0 0 1-5 5H11a5 5 0 0 1-5-5V8zM16 9h2a2 2 0 0 1 0 4h-2',
    Música: 'M9 18a3 3 0 1 1-2-2.8V6l10-2v10',
    Natureza: 'M12 20V10M12 10C9 10 6 7 6 4c4 0 6 3 6 6zm0 0c3 0 6-3 6-6-4 0-6 3-6 6z',
    Gastronomia: 'M6 3v8a3 3 0 0 0 6 0V3M9 11v10M16 3c0 5 2 6 2 8v9',
    Cultura: 'M4 19V9l8-5 8 5v10M4 19h16',
    Games: 'M7 15l-2 2 2 2M17 15l2 2-2 2M8 8h.01M16 8h.01',
    Praia: 'M3 16c2 0 2-2 4-2s2 2 4 2 2-2 4-2 2 2 4 2M12 4v6',
    Cinema: 'M4 7h16v10H4zM8 7l2-3h4l2 3',
  };
  const d = paths[name];
  if (!d) return null;
  return (
    <svg className="mg-mark" viewBox="0 0 24 24" aria-hidden>
      <path d={d} />
    </svg>
  );
}
