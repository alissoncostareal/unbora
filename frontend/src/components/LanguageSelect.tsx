import { chooseLang, chosenLang, LANGUAGES, t, type Lang } from '../lib/i18n';
import './language.css';

/** Cada idioma aparece com o proprio nome, para quem nao le o idioma atual achar o seu. */
export function LanguageSelect({ className = '' }: { className?: string }) {
  return (
    <label className={`lang ${className}`}>
      <svg viewBox="0 0 24 24" aria-hidden><circle cx="12" cy="12" r="8.5" /><path d="M3.5 12h17M12 3.5c2.6 2.4 3.8 5.2 3.8 8.5s-1.2 6.1-3.8 8.5c-2.6-2.4-3.8-5.2-3.8-8.5s1.2-6.1 3.8-8.5z" /></svg>
      <select
        aria-label={t('Idioma')}
        value={chosenLang() ?? ''}
        onChange={(event) => void chooseLang((event.target.value || null) as Lang | null)}
      >
        <option value="">{t('Idioma do navegador')}</option>
        {LANGUAGES.map(({ id, tag, name }) => <option key={id} value={id} lang={tag}>{name}</option>)}
      </select>
      <svg className="lang-more" viewBox="0 0 24 24" aria-hidden><path d="m7 10 5 5 5-5" /></svg>
    </label>
  );
}
