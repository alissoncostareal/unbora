import type { CityPlace } from './api';

export interface CityPhoto {
  image: string;
  credit?: string;
}

const SKIP = /map|mapa|flag|bandeira|bras[aã]o|coat|logo|locat|planta|seal|escudo|\.svg|\.png|\.gif/i;
/** O artigo tambem tem foto de peixe e retrato: so entra o que parece paisagem da cidade. */
const VIEW = /skyline|panoram|vista|aerial|a[eé]rea|view|praia|beach|orla|beira|centro|downtown|pra[cç]a|square|ponte|bridge|catedral|cathedral|teatro|theat|mercado|torre|tower|castelo|castle|porto|harbou?r|night|noite|sunset|p[oô]r do sol/i;

/** Fotos da cidade no artigo da Wikipedia, com autor e licenca. Funciona para qualquer cidade. */
export async function fetchCityPhotos(city: CityPlace['city'], signal?: AbortSignal): Promise<CityPhoto[]> {
  const query = new URLSearchParams({
    action: 'query',
    format: 'json',
    origin: '*',
    redirects: '1',
    titles: city,
    generator: 'images',
    gimlimit: '50',
    prop: 'imageinfo',
    iiprop: 'url|size|extmetadata',
    iiurlwidth: '1920',
  });
  const response = await fetch(`https://pt.wikipedia.org/w/api.php?${query}`, { signal });
  if (!response.ok) return [];
  const data = (await response.json()) as {
    query?: {
      pages?: Record<string, {
        title: string;
        imageinfo?: { thumburl?: string; width: number; height: number; extmetadata?: Record<string, { value: string }> }[];
      }>;
    };
  };
  const plain = (value: string) => value.normalize('NFD').replace(/[\u0300-\u036f]/g, '').toLowerCase();
  const score = (title: string) => (plain(title).includes(plain(city)) ? 1 : 0) + (VIEW.test(title) ? 2 : 0);
  return Object.values(data.query?.pages ?? {})
    .filter((page) => !SKIP.test(page.title) && score(page.title) > 0)
    .sort((a, b) => score(b.title) - score(a.title))
    .flatMap((page) => {
      const info = page.imageinfo?.[0];
      if (!info?.thumburl || info.width < 1600 || info.width < info.height * 1.25) return [];
      const meta = info.extmetadata ?? {};
      const author = (meta.Artist?.value ?? '').replace(/<[^>]+>/g, '').replace(/&amp;/g, '&').trim();
      const credit = [author, meta.LicenseShortName?.value].filter(Boolean).join(', ');
      return [{ image: info.thumburl, credit }];
    })
    .slice(0, 3);
}
