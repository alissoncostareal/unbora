import { useSyncExternalStore } from 'react';

import { closingLabel } from './openingHours';
import { WORLD } from './worldCities';

/**
 * Textos do site em dez idiomas. A chave e o proprio texto em portugues:
 * t('Aberto agora') procura a traducao em src/i18n/<idioma>.json e, se faltar,
 * mostra o portugues. `npm test` acusa chave sem traducao.
 */
export const LANGUAGES = [
  { id: 'pt', tag: 'pt-BR', name: 'Português' },
  { id: 'en', tag: 'en', name: 'English' },
  { id: 'es', tag: 'es', name: 'Español' },
  { id: 'fr', tag: 'fr', name: 'Français' },
  { id: 'de', tag: 'de', name: 'Deutsch' },
  { id: 'it', tag: 'it', name: 'Italiano' },
  { id: 'ja', tag: 'ja', name: '日本語' },
  { id: 'ko', tag: 'ko', name: '한국어' },
  { id: 'zh', tag: 'zh-CN', name: '简体中文' },
  { id: 'ar', tag: 'ar', name: 'العربية' },
] as const;

export type Lang = (typeof LANGUAGES)[number]['id'];
type Params = Record<string, string | number>;

const KEY = 'unbora-lang';
const files = import.meta.glob<Record<string, string>>('../i18n/*.json', { import: 'default' });
const listeners = new Set<() => void>();
let current: Lang = 'pt';
let words: Record<string, string> = {};

const known = (value: string | null | undefined) => LANGUAGES.find(({ id }) => id === value?.toLowerCase().split('-')[0])?.id;

/** Idioma do navegador; sem traducao, ingles. Buscadores leem a versao em portugues, a principal do site. */
function browserLang(): Lang {
  if (/bot|crawl|spider|slurp|facebookexternalhit|whatsapp|lighthouse/i.test(navigator.userAgent)) return 'pt';
  for (const wanted of navigator.languages ?? [navigator.language]) {
    const found = known(wanted);
    if (found) return found;
  }
  return 'en';
}

export function chosenLang(): Lang | null {
  try {
    return known(localStorage.getItem(KEY)) ?? null;
  } catch {
    return null;
  }
}

let latest = 0;

async function apply(next: Lang) {
  const turn = ++latest;
  let table: Record<string, string> = {};
  if (next !== 'pt') {
    try {
      table = await files[`../i18n/${next}.json`]();
    } catch {
      return; // sem rede para baixar as traducoes: fica no idioma que ja estava
    }
  }
  if (turn !== latest) return;
  current = next;
  words = table;
  document.documentElement.lang = tag();
  document.documentElement.dir = next === 'ar' ? 'rtl' : 'ltr';
  // as paginas com titulo proprio trocam este logo depois
  if (next !== 'pt') document.title = 'Unbora';
  listeners.forEach((listener) => listener());
}

/** Antes do primeiro desenho da pagina. */
export const startLang = () => apply(chosenLang() ?? browserLang());

/** null volta a seguir o navegador. */
export function chooseLang(next: Lang | null) {
  try {
    if (next) localStorage.setItem(KEY, next);
    else localStorage.removeItem(KEY);
  } catch {
    // modo privado: vale so para esta visita
  }
  return apply(next ?? browserLang());
}

export const lang = () => current;
export const tag = () => LANGUAGES.find(({ id }) => id === current)!.tag;
/** Para Intl: em arabe os numeros ficam em 0-9, como no resto da pagina. */
const intl = () => (current === 'ar' ? 'ar-u-nu-latn' : tag());

export function useLang() {
  return useSyncExternalStore((listener) => {
    listeners.add(listener);
    return () => listeners.delete(listener);
  }, lang);
}

export function t(text: string, params?: Params): string {
  const found = words[text] ?? text;
  return params ? found.replace(/\{(\w+)\}/g, (all, name: string) => String(params[name] ?? all)) : found;
}

/** Texto que a API escreve em portugues e que nao tem traducao: some nos outros idiomas. */
export const onlyPortuguese = (text: string | null | undefined) => (current === 'pt' ? text ?? '' : '');

export const listOf = (items: string[]) => new Intl.ListFormat(intl(), { type: 'conjunction' }).format(items);
export const weekday = (date: Date) => (current === 'pt'
  ? date.toLocaleDateString('pt-BR', { weekday: 'long' }).replace('-feira', '')
  : date.toLocaleDateString(intl(), { weekday: 'long' }));
export const dateText = (value: string | number | Date, options: Intl.DateTimeFormatOptions) => new Date(value).toLocaleDateString(intl(), options);

/** Minuto do dia escrito como hora: 23h30, 11:30 PM, 23:30. */
export function clock(minute: number) {
  if (current === 'pt') return closingLabel(minute).replace('até ', '');
  return new Date(2026, 0, 1, Math.floor(minute / 60) % 24, minute % 60).toLocaleTimeString(intl(), { hour: 'numeric', minute: '2-digit' });
}

export const until = (minute: number) => t('até {hour}', { hour: clock(minute) });

export function distanceText(km: number) {
  const near = km < 1;
  const amount = near ? Math.max(50, Math.round(km * 1000 / 50) * 50) : km;
  return amount.toLocaleString(intl(), { style: 'unit', unit: near ? 'meter' : 'kilometer', maximumFractionDigits: 1 });
}

/** O cadastro guarda o pais em portugues ("Coreia do Sul"); aqui ele vira o nome no idioma da pagina. */
let codes: Map<string, string> | null = null;
export function countryName(name: string) {
  if (current === 'pt' || !name) return name;
  if (!codes) {
    codes = new Map();
    const portuguese = new Intl.DisplayNames('pt-BR', { type: 'region', fallback: 'none' });
    for (let a = 65; a <= 90; a += 1) {
      for (let b = 65; b <= 90; b += 1) {
        const code = String.fromCharCode(a, b);
        const label = portuguese.of(code);
        if (label && !codes.has(label)) codes.set(label, code);
      }
    }
  }
  const code = codes.get(name);
  return (code && new Intl.DisplayNames(intl(), { type: 'region' }).of(code)) || name;
}

/** So as cidades da faixa do mundo tem nome traduzido; as outras ficam como sao. */
export const cityName = (name: string) => (WORLD.some(({ city }) => city === name) ? t(name) : name);
