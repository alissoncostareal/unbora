/**
 * Mede o tempo das telas e conta o que as pessoas fazem com os lugares. Vai so para a nossa API, sem IP nem posicao.
 * Erros de codigo vao para o Sentry, carregado depois da pagina para nao atrasar a abertura.
 */
import { API_BASE, authHeaders } from './api';
import { pageName } from './pageName';

type Metric = 'LCP' | 'INP' | 'TTFB' | 'CARGA' | 'TROCA';
export type UsageEvent = 'OPEN' | 'PLACE_VIEW' | 'SOCIAL' | 'WEBSITE' | 'SAVE' | 'UNSAVE' | 'SHARE' | 'DIRECTIONS' | 'VISITED' | 'SPONSORED_VIEW' | 'SPONSORED_CLICK';

const SENTRY_DSN = 'https://28a1a97acb1ccfd880eccd3b10946a6f@o4512530061000704.ingest.us.sentry.io/4512704241729536';
const SEND_EVERY_MS = 10_000;
const MAX_ITEMS = 50;

const timings: { page: string; metric: Metric; ms: number }[] = [];
const events: { event: UsageEvent; placeId?: string; city?: string }[] = [];

function deviceId(): string {
  const key = 'unbora:aparelho';
  try {
    const known = localStorage.getItem(key);
    if (known) return known;
    const fresh = crypto.randomUUID();
    localStorage.setItem(key, fresh);
    return fresh;
  } catch {
    return crypto.randomUUID();
  }
}

function send(path: string, body: object): void {
  void fetch(`${API_BASE}/api/insights/${path}`, {
    method: 'POST',
    keepalive: true,
    headers: { 'Content-Type': 'application/json', ...authHeaders() },
    body: JSON.stringify(body),
  }).catch(() => undefined);
}

function flush(): void {
  if (timings.length) send('timings', { source: 'site', items: timings.splice(0, MAX_ITEMS) });
  if (events.length) send('usage', { source: 'site', device: deviceId(), items: events.splice(0, MAX_ITEMS) });
}

/** Nome da cidade que a pessoa escolheu no site; nunca a posicao dela. */
function chosenCity(): string | undefined {
  try {
    const city: unknown = JSON.parse(localStorage.getItem('unbora-city') ?? 'null')?.city;
    return typeof city === 'string' ? city : undefined;
  } catch {
    return undefined;
  }
}

export function trackUsage(event: UsageEvent, placeId?: string): void {
  events.push({ event, placeId, city: chosenCity() });
}

function addTiming(metric: Metric, page: string, ms: number): void {
  if (Number.isFinite(ms) && ms >= 0) timings.push({ metric, page, ms: Math.round(ms) });
  // o navegador so entrega LCP e INP quando a pessoa esta saindo: nao ha tempo de esperar o proximo envio
  if (document.visibilityState === 'hidden') flush();
}

let lastTouch = 0;

/** Do toque ate a proxima tela aparecer. Sem toque recente (voltar do navegador, por exemplo), nao mede. */
export function trackPageChange(path: string): void {
  const start = lastTouch;
  lastTouch = 0;
  if (!start || performance.now() - start > 10_000) return;
  requestAnimationFrame(() => requestAnimationFrame(() => addTiming('TROCA', pageName(path), performance.now() - start)));
}

function watchErrors(): void {
  const early: unknown[] = [];
  const keep = (event: ErrorEvent | PromiseRejectionEvent) => {
    if (early.length < 10) early.push('reason' in event ? event.reason : event.error ?? event.message);
  };
  window.addEventListener('error', keep);
  window.addEventListener('unhandledrejection', keep);
  window.addEventListener('load', () => setTimeout(() => {
    void import('./sentry').then((sentry) => {
      window.removeEventListener('error', keep);
      window.removeEventListener('unhandledrejection', keep);
      sentry.init({
        dsn: SENTRY_DSN,
        // o padrao desta versao coleta dados da pessoa: desliga tudo
        dataCollection: { userInfo: false, cookies: false, httpHeaders: false, httpBodies: [], urlQueryParams: false },
        // o endereco pode ter codigo de troca de senha; o rastro de cliques e pedidos tambem
        defaultIntegrations: sentry.getDefaultIntegrations({}).filter((one) => one.name !== 'Breadcrumbs'),
        maxBreadcrumbs: 0,
        beforeSend: (event) => {
          if (event.request) event.request = { url: location.origin + pageName(location.pathname) };
          return event;
        },
      });
      early.forEach((error) => sentry.captureException(error));
    }).catch(() => undefined);
  }, 2000));
}

export function startInsight(): void {
  if (!import.meta.env.PROD && !import.meta.env.VITE_INSIGHT) return;
  const first = pageName(location.pathname);
  trackUsage('OPEN');
  window.addEventListener('pointerdown', () => { lastTouch = performance.now(); }, { capture: true, passive: true });
  void import('web-vitals').then(({ onLCP, onINP, onTTFB }) => {
    onLCP((metric) => addTiming('LCP', first, metric.value));
    onINP((metric) => addTiming('INP', first, metric.value));
    onTTFB((metric) => addTiming('TTFB', first, metric.value));
  }).catch(() => undefined);
  window.addEventListener('load', () => addTiming('CARGA', first, performance.now()));
  setInterval(flush, SEND_EVERY_MS);
  document.addEventListener('visibilitychange', () => {
    if (document.visibilityState === 'hidden') flush();
  });
  if (import.meta.env.PROD) watchErrors();
}
