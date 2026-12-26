import { API_BASE } from './api';

export interface CityPhoto {
  image: string;
  credit: string;
  page: string;
}

/** Foto real da cidade (Wikipedia), escolhida e guardada pela API. Null quando nao ha. */
export async function fetchCityPhoto(
  place: { city: string; region?: string; country?: string; latitude?: number; longitude?: number },
  signal?: AbortSignal,
): Promise<CityPhoto | null> {
  if (!place.city.trim()) return null;
  const params = new URLSearchParams({ city: place.city });
  if (place.region) params.set('region', place.region);
  if (place.country) params.set('country', place.country);
  if (place.latitude !== undefined && place.longitude !== undefined) {
    params.set('lat', String(place.latitude));
    params.set('lng', String(place.longitude));
  }
  const response = await fetch(`${API_BASE}/locations/photo?${params}`, { signal });
  return response.status === 200 ? ((await response.json()) as CityPhoto) : null;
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
