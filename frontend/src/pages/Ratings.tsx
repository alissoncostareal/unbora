import { t } from '../lib/i18n';
export function RatingsPage() {
  return (
    <div className="mx-auto max-w-xl space-y-3">
      <h1 className="text-3xl font-semibold">{t('Avaliações')}</h1>
      <p className="text-muted">{t('Nenhuma avaliação ainda. As notas que você der nos lugares ficam aqui.')}</p>
    </div>
  );
}
