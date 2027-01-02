/** Erros de codigo vao para o Sentry, sem dado de quem usa. So na versao publicada. */
const SENTRY_DSN = 'https://c0e961cf31e507c225c623724f9d1eed@o4512530061000704.ingest.us.sentry.io/4512704599031808';

type Sentry = typeof import('./sentry');
let ready: Promise<Sentry> | null = null;

export function startErrors(): void {
  if (process.env.NODE_ENV !== 'production' || ready) return;
  // carregado a parte para nao pesar na abertura
  ready = import('./sentry').then((sentry) => {
    sentry.init({
      dsn: SENTRY_DSN,
      dataCollection: { userInfo: false, cookies: false, httpHeaders: false, httpBodies: [], urlQueryParams: false },
      // o rastro de cliques e pedidos pode levar dado pessoal
      defaultIntegrations: sentry.getDefaultIntegrations({}).filter((one) => one.name !== 'Breadcrumbs'),
      maxBreadcrumbs: 0,
      beforeSend: (event) => {
        if (event.request) event.request = { url: location.origin + location.pathname };
        return event;
      },
    });
    return sentry;
  });
  ready.catch(() => undefined);
}

export function reportError(error: unknown): void {
  startErrors();
  ready?.then((sentry) => sentry.captureException(error)).catch(() => undefined);
}
