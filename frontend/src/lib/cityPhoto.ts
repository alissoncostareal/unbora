import { API_BASE } from './api';

export interface CityPhoto {
  image: string;
  credit: string;
  page: string;
}

type PhotoPlace = { city: string; region?: string; country?: string; latitude?: number; longitude?: number };

const PHOTO_KEY = 'unbora:city-photo:';

function photoKey(place: PhotoPlace): string {
  return PHOTO_KEY + [place.city, place.region ?? '', place.country ?? ''].join('|').toLowerCase();
}

/** Ultima foto vista desta cidade, guardada no aparelho, para o topo aparecer sem esperar a API. */
export function cachedCityPhoto(place: PhotoPlace): CityPhoto | null {
  try {
    const saved = localStorage.getItem(photoKey(place));
    return saved ? (JSON.parse(saved) as CityPhoto) : null;
  } catch {
    return null;
  }
}

/** Foto real da cidade (Wikipedia), escolhida e guardada pela API. Null quando nao ha. */
export async function fetchCityPhoto(place: PhotoPlace, signal?: AbortSignal): Promise<CityPhoto | null> {
  if (!place.city.trim()) return null;
  const params = new URLSearchParams({ city: place.city });
  if (place.region) params.set('region', place.region);
  if (place.country) params.set('country', place.country);
  if (place.latitude !== undefined && place.longitude !== undefined) {
    params.set('lat', String(place.latitude));
    params.set('lng', String(place.longitude));
  }
  const response = await fetch(`${API_BASE}/locations/photo?${params}`, { signal });
  const photo = response.status === 200 ? ((await response.json()) as CityPhoto) : null;
  try {
    if (photo) localStorage.setItem(photoKey(place), JSON.stringify(photo));
    else localStorage.removeItem(photoKey(place));
  } catch {
    // aparelho sem espaco ou modo privado: segue sem guardar
  }
  return photo;
}

export interface Sight {
  name: string;
  description: string;
  image: string;
  credit: string;
  page: string;
  km: number;
}

/** Pontos conhecidos perto da cidade, com foto real da Wikipedia e credito do autor. */
export async function fetchCitySights(latitude: number, longitude: number, signal?: AbortSignal): Promise<Sight[]> {
  const params = new URLSearchParams({ lat: String(latitude), lng: String(longitude) });
  const response = await fetch(`${API_BASE}/locations/sights?${params}`, { signal });
  return response.ok ? ((await response.json()) as Sight[]) : [];
}
