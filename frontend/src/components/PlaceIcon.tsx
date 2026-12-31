import { t } from '../lib/i18n';

/** Icone do tipo de lugar. O catalogo nao tem foto do lugar, entao nao se usa foto de outro. */
const KIND: Record<string, { label: string; icon: string }> = {
  restaurant: { label: 'Restaurante', icon: 'food' },
  fast_food: { label: 'Lanches', icon: 'food' },
  ice_cream: { label: 'Sorveteria', icon: 'food' },
  food_court: { label: 'Praça de alimentação', icon: 'food' },
  bar: { label: 'Bar', icon: 'drink' },
  pub: { label: 'Pub', icon: 'drink' },
  biergarten: { label: 'Cervejaria', icon: 'drink' },
  cafe: { label: 'Café', icon: 'coffee' },
  nightclub: { label: 'Balada', icon: 'music' },
  theatre: { label: 'Teatro', icon: 'music' },
  cinema: { label: 'Cinema', icon: 'music' },
  arts_centre: { label: 'Centro cultural', icon: 'culture' },
  museum: { label: 'Museu', icon: 'culture' },
  gallery: { label: 'Galeria', icon: 'culture' },
  park: { label: 'Parque', icon: 'park' },
};

const PATHS: Record<string, string> = {
  food: 'M7 3v8a2 2 0 0 0 2 2v8M11 3v8M7 7h4M17 3c-1.7 0-3 2-3 5s1.3 4 3 4v9',
  drink: 'M6 4h12l-6 8zM12 12v8M8 20h8',
  coffee: 'M5 9h11v5a5 5 0 0 1-5 5h-1a5 5 0 0 1-5-5zM16 10h1.5a2.5 2.5 0 0 1 0 5H16M9 3v3M12 3v3',
  music: 'M9 18V6l10-2v12M9 18a2.5 2.5 0 1 1-5 0 2.5 2.5 0 0 1 5 0zM19 16a2.5 2.5 0 1 1-5 0 2.5 2.5 0 0 1 5 0z',
  culture: 'M4 10h16M5 10v8M9.5 10v8M14.5 10v8M19 10v8M3 21h18M12 3l9 5H3z',
  park: 'M12 21v-6M12 15c-4 0-6-2.5-6-5.5S8.5 3 12 3s6 3.5 6 6.5-2 5.5-6 5.5z',
};

export function placeKind(type: string) {
  const { label, icon } = KIND[type] ?? { label: 'Lugar', icon: 'food' };
  return { label: t(label), icon };
}

export function PlaceIcon({ type }: { type: string }) {
  return (
    <svg className="lp-icon" viewBox="0 0 24 24" aria-hidden>
      <path d={PATHS[placeKind(type).icon]} />
    </svg>
  );
}
