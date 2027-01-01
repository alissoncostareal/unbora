import { needsLatinNames, withLatinNames, type PhotonFeature } from './cityNames';
import { t } from './i18n';
export const API_BASE = import.meta.env.VITE_API_BASE_URL || 'http://localhost:3001';

export interface Place {
  name: string;
  type: string;
  imageUrl?: string;
  address?: string;
  rating: number;
  description: string;
  tags: string[];
  mapsUrl?: string;
  illustrative: boolean;
  placeId?: string;
  latitude?: number;
  longitude?: number;
  openNow?: boolean | null;
  priceLevel?: string;
  isSponsored?: boolean;
  benefitText?: string;
  sponsoredBadge?: string;
  sponsoredId?: string;
}

export interface Recommendation {
  id?: string;
  title: string;
  subtitle: string;
  places: Place[];
}

export interface CityEvent {
  id: string;
  title: string;
  description: string;
  imageUrl?: string;
  venue: string;
  startsAt: string;
}

interface PlaceDto {
  nome?: string;
  tipo?: string;
  imagem?: string;
  endereco?: string;
  nota?: number;
  descricao?: string;
  tags?: string[];
  google_maps_uri?: string;
  imagem_ilustrativa?: boolean;
  place_id?: string;
  latitude?: number;
  longitude?: number;
  open_now?: boolean | null;
  price_level?: string;
  is_sponsored?: boolean;
  benefit_text?: string;
  sponsored_badge?: string;
  sponsored_id?: string;
}

interface RecommendationDto {
  id?: string;
  titulo?: string;
  subtitulo?: string;
  lugares?: PlaceDto[];
}

export async function recordSponsoredClick(id?: string): Promise<void> {
  if (!id) return;
  try {
    await fetch(`${API_BASE}/api/sponsored/${id}/click`, { method: 'POST' });
  } catch (err) {
    console.warn('[Sponsored] Error tracking click:', err);
  }
}

function mediaUrl(url?: string): string | undefined {
  if (!url) return undefined;
  if (url.startsWith('/api/media/')) return `${API_BASE}${url}`;
  if (url.includes('places.googleapis.com')) {
    return `${API_BASE}/api/media/photo?src=${encodeURIComponent(url)}`;
  }
  return url;
}

/** Sem credito, a foto veio do site do proprio lugar. */
export interface PlacePhoto {
  url: string;
  credit?: string | null;
  page?: string | null;
}

export const isCatalogPlace = (placeId?: string) => /^(osm-(node|way|relation)-\d+|ovt-[0-9a-f-]{36})$/.test(placeId ?? '');

/** Instagram ou Facebook do lugar, onde ele publica as proprias fotos. */
export async function fetchPlaceSocial(placeId?: string): Promise<string | null> {
  if (!isCatalogPlace(placeId)) return null;
  try {
    const response = await fetch(`${API_BASE}/locations/places/${placeId}/social`);
    const url = response.status === 200 ? ((await response.json()) as { url: string }).url : '';
    return url.startsWith('https://') ? url : null;
  } catch {
    return null;
  }
}

/** Foto do proprio lugar, buscada pela API quando o cartao aparece. */
export async function fetchPlacePhoto(placeId?: string): Promise<PlacePhoto | null> {
  if (!isCatalogPlace(placeId)) return null;
  try {
    const response = await fetch(`${API_BASE}/locations/places/${placeId}/photo/info`);
    if (response.status !== 200) return null;
    const photo = (await response.json()) as PlacePhoto;
    return { ...photo, url: photo.url.startsWith('/') ? `${API_BASE}${photo.url}` : photo.url };
  } catch {
    return null;
  }
}

let uploadOpen: Promise<boolean> | undefined;

/** Uma pergunta so por visita: a resposta vale para todos os lugares. */
export function photoUploadOpen(): Promise<boolean> {
  uploadOpen ??= fetch(`${API_BASE}/locations/photos`)
    .then(async (response) => response.ok && ((await response.json()) as { open: boolean }).open)
    .catch(() => false);
  return uploadOpen;
}

export async function sendPlacePhoto(placeId: string, photo: Blob): Promise<void> {
  const form = new FormData();
  form.append('file', photo, 'foto.jpg');
  const response = await fetch(`${API_BASE}/locations/places/${placeId}/photos`, { method: 'POST', headers: authHeaders(), body: form });
  if (!response.ok) throw new Error(await errorMessage(response));
}

/** O id da foto, quando ela foi enviada por alguem pelo site. */
export function sentPhotoId(url: string): string | null {
  return /\/locations\/photos\/([0-9a-f-]{36})\.jpg$/.exec(url)?.[1] ?? null;
}

export async function reportPhoto(id: string): Promise<void> {
  const response = await fetch(`${API_BASE}/locations/photos/${id}/report`, { method: 'POST', headers: authHeaders() });
  if (!response.ok) throw new Error(await errorMessage(response));
}

function mapPlace(dto: PlaceDto): Place {
  const mapsFallback = dto.nome
    ? `https://www.google.com/maps/search/?api=1&query=${encodeURIComponent([dto.nome, dto.endereco || ''].filter(Boolean).join(' '))}`
    : undefined;

  return {
    name: dto.nome ?? '',
    type: dto.tipo ?? '',
    imageUrl: mediaUrl(dto.imagem),
    address: dto.endereco,
    rating: Math.min(5, Math.max(0, Number(dto.nota ?? 0))),
    description: dto.descricao ?? '',
    tags: dto.tags ?? [],
    mapsUrl: dto.google_maps_uri?.trim() ? dto.google_maps_uri.trim() : mapsFallback,
    illustrative: dto.imagem_ilustrativa ?? false,
    placeId: dto.place_id,
    latitude: dto.latitude,
    longitude: dto.longitude,
    openNow: dto.open_now,
    priceLevel: dto.price_level,
    isSponsored: dto.is_sponsored,
    benefitText: dto.benefit_text,
    sponsoredBadge: dto.sponsored_badge,
    sponsoredId: dto.sponsored_id,
  };
}

function mapRecommendation(dto: RecommendationDto): Recommendation {
  return {
    id: dto.id,
    title: dto.titulo?.trim() || 'Para você hoje',
    subtitle: dto.subtitulo?.trim() || 'Na sua cidade',
    places: (dto.lugares ?? []).map(mapPlace),
  };
}

async function errorMessage(response: Response): Promise<string> {
  const text = await response.text();
  try {
    const body = JSON.parse(text) as { message?: string };
    if (body.message) return t(body.message);
  } catch {
    /* resposta não era JSON */
  }
  return text || t('Não foi possível consultar a API.');
}

/** Sessao de quem entrou na conta: historico e eventos so abrem com ela. */
function sessionToken(): string | undefined {
  try {
    const raw = localStorage.getItem('unbora-user') ?? sessionStorage.getItem('unbora-user');
    return raw ? (JSON.parse(raw) as { token?: string }).token : undefined;
  } catch {
    return undefined;
  }
}

export function authHeaders(token = sessionToken()): Record<string, string> {
  return token ? { Authorization: `Bearer ${token}` } : {};
}

async function post<T>(path: string, body: unknown, token?: string): Promise<T> {
  const response = await fetch(`${API_BASE}${path}`, {
    method: 'POST',
    headers: { 'Content-Type': 'application/json', ...authHeaders(token) },
    body: JSON.stringify(body),
  });
  if (!response.ok) throw new Error(await errorMessage(response));
  return response.json() as Promise<T>;
}

async function put<T>(path: string, body: unknown): Promise<T> {
  const response = await fetch(`${API_BASE}${path}`, {
    method: 'PUT',
    headers: { 'Content-Type': 'application/json' },
    body: JSON.stringify(body),
  });
  if (!response.ok) throw new Error(await errorMessage(response));
  return response.json() as Promise<T>;
}

async function get<T>(path: string, token?: string): Promise<T> {
  const response = await fetch(`${API_BASE}${path}`, token ? { headers: authHeaders(token) } : undefined);
  if (!response.ok) throw new Error(await errorMessage(response));
  return response.json() as Promise<T>;
}

export interface SessionUser {
  id: string;
  name: string;
  email: string;
  role?: string;
  businessName?: string;
  platform?: string;
  token?: string;
}

export function loginWithPassword(email: string, password: string): Promise<SessionUser> {
  return post<SessionUser>('/users/login', { email, password });
}

export function registerUser(name: string, email: string, password: string): Promise<SessionUser> {
  return post<SessionUser>('/users/register', { name, email, password, platform: 'web' });
}

export function loginWithGoogle(idToken: string): Promise<SessionUser> {
  return post<SessionUser>('/users/google-login', { idToken, platform: 'web' });
}

export interface CityPlace {
  city: string;
  region: string;
  country?: string;
  latitude?: number;
  longitude?: number;
}

export interface LocationCatalog {
  defaultCity: string;
  defaultRegion: string;
  cities: CityPlace[];
}

export interface CitySuggestion {
  city: string;
  region: string;
  country: string;
  label: string;
  latitude?: number | null;
  longitude?: number | null;
}

async function photon(query: string, signal?: AbortSignal, lang?: string): Promise<PhotonFeature[]> {
  const params = new URLSearchParams({ q: query, layer: 'city', limit: '12', ...(lang && { lang }) });
  const response = await fetch(`https://photon.komoot.io/api/?${params}`, { signal });
  if (!response.ok) throw new Error(`photon ${response.status}`);
  const data = (await response.json()) as { features?: PhotonFeature[] };
  return data.features ?? [];
}

/**
 * Cidades do mundo pelo Photon (OpenStreetMap), chamado do navegador de cada pessoa.
 * O servidor publico recusa o IP da nossa VPS, entao a API fica so de reserva.
 */
async function photonCities(query: string, signal?: AbortSignal): Promise<CitySuggestion[]> {
  let features = await photon(query, signal);
  if (needsLatinNames(query, features)) {
    features = withLatinNames(features, await photon(query, signal, 'en').catch(() => []));
  }
  const unique = new Map<string, CitySuggestion>();
  for (const feature of features) {
    const city = feature.properties?.name?.trim() ?? '';
    const position = feature.geometry?.coordinates ?? [];
    if (!city || position.length < 2) continue;
    const region = feature.properties?.state?.trim() ?? '';
    const country = feature.properties?.country?.trim() ?? '';
    const key = `${city}|${region}|${country}`;
    if (unique.has(key)) continue;
    unique.set(key, {
      city,
      region,
      country,
      label: [city, region, country].filter(Boolean).join(', '),
      // GeoJSON vem como [longitude, latitude]
      latitude: position[1],
      longitude: position[0],
    });
  }
  return [...unique.values()].slice(0, 6);
}

export async function suggestCities(query: string, signal?: AbortSignal): Promise<CitySuggestion[]> {
  const q = query.trim();
  if (q.length < 2) return [];
  try {
    const found = await photonCities(q, signal);
    if (found.length) return found;
  } catch (error) {
    if (signal?.aborted) throw error;
  }
  const response = await fetch(`${API_BASE}/locations/suggest?q=${encodeURIComponent(q)}`, { signal });
  if (!response.ok) return [];
  const data = (await response.json()) as CitySuggestion[];
  return Array.isArray(data) ? data : [];
}

/** Avisa o catalogo para importar a cidade enquanto a pessoa responde as perguntas. */
export function prepareCity(place: { city: string; country?: string; latitude?: number | null; longitude?: number | null }) {
  if (!place.city.trim()) return;
  const params = new URLSearchParams({ city: place.city });
  if (place.country) params.set('country', place.country);
  if (place.latitude != null && place.longitude != null) {
    params.set('lat', String(place.latitude));
    params.set('lng', String(place.longitude));
  }
  void fetch(`${API_BASE}/locations/prepare?${params}`, { method: 'POST' }).catch(() => undefined);
}

export async function cityFromCoords(latitude: number, longitude: number): Promise<CitySuggestion | null> {
  const response = await fetch(`${API_BASE}/locations/here?lat=${latitude}&lng=${longitude}`);
  if (!response.ok) return null;
  const data = (await response.json()) as CitySuggestion;
  return data.city ? data : null;
}

export async function fetchLocations(): Promise<LocationCatalog> {
  const response = await fetch(`${API_BASE}/locations`);
  if (!response.ok) throw new Error(t('Não foi possível carregar as cidades.'));
  const data = (await response.json()) as {
    defaultCity?: string;
    defaultRegion?: string;
    regions?: { name?: string; cities?: string[] }[];
  };
  const cities = (data.regions ?? []).flatMap((region) =>
    (region.cities ?? []).map((city) => ({ city, region: region.name ?? '' })),
  );
  return {
    defaultCity: data.defaultCity ?? '',
    defaultRegion: data.defaultRegion ?? '',
    cities,
  };
}

export function usableEventImage(event: CityEvent): string | undefined {
  const text = `${event.venue} ${event.title}`;
  if (/shopping|pra[cç]a de alimenta|food court|pra[cç]a de comida/i.test(text)) return undefined;
  if (/^[^\u2014\u2013,-]+[\u2014\u2013-]\s*ce$/i.test(event.venue.trim())) return undefined;
  return event.imageUrl;
}

export async function fetchEvents(city: string): Promise<CityEvent[]> {
  const query = new URLSearchParams({ city, active: 'true' });
  const response = await fetch(`${API_BASE}/events?${query}`);
  if (!response.ok) throw new Error(t('Não foi possível carregar os eventos.'));
  const data = (await response.json()) as CityEvent[];
  return data.map((event) => ({ ...event, imageUrl: mediaUrl(event.imageUrl) }));
}

export async function recommend(input: {
  humor: string;
  sentir: string;
  activities: { id: string; label: string; searchHint: string }[];
  city: string;
  region: string;
  country?: string;
  latitude?: number;
  longitude?: number;
  radiusKm?: number;
  userId?: string;
}): Promise<Recommendation> {
  const data = await post<RecommendationDto>('/api/recommendations', {
    humor: input.humor,
    sentir: input.sentir,
    activities: input.activities,
    city: input.city,
    region: input.region,
    country: input.country || 'Brasil',
    latitude: input.latitude,
    longitude: input.longitude,
    radiusKm: input.radiusKm,
    userId: input.userId,
  });
  return mapRecommendation(data);
}

export async function fetchPersonalizedRecommendations(input: {
  userId?: string;
  city: string;
  region?: string;
  country?: string;
  latitude?: number;
  longitude?: number;
  radiusKm?: number;
}): Promise<Recommendation> {
  const data = await post<RecommendationDto>('/api/recommendations/personalized', {
    userId: input.userId,
    city: input.city,
    region: input.region || '',
    country: input.country || 'Brasil',
    latitude: input.latitude,
    longitude: input.longitude,
    radiusKm: input.radiusKm || 30.0,
  });
  return mapRecommendation(data);
}

export async function fetchSnapshot(snapshotId: string): Promise<Recommendation | null> {
  if (!snapshotId || !snapshotId.trim()) return null;
  try {
    const data = await get<RecommendationDto>(`/api/snapshot/${encodeURIComponent(snapshotId.trim())}`);
    return mapRecommendation(data);
  } catch (err) {
    console.debug('[Snapshot] Snapshot not found or error:', err);
    return null;
  }
}

export interface CityNotification {
  id: string;
  title: string;
  body: string;
  createdAt: string;
}

export async function fetchNotifications(city: string, region: string): Promise<CityNotification[]> {
  if (!city.trim()) return [];
  const query = new URLSearchParams({ active: 'true', city, region });
  const response = await fetch(`${API_BASE}/notifications?${query}`);
  if (!response.ok) throw new Error(t('Não foi possível carregar as notificações.'));
  return response.json() as Promise<CityNotification[]>;
}

export function createEvent(input: {
  title: string;
  description: string;
  imageUrl: string;
  venue: string;
  startsAt: string;
  merchantId: string;
  category: string;
  city: string;
  region: string;
}): Promise<CityEvent> {
  return post<CityEvent>('/events', input);
}

export function sendFeedback(input: {
  placeName: string;
  action: 'DISLIKE' | 'SHARE' | 'MAPS_CLICK';
  humor?: string;
  sentir?: string;
  categoryTag?: string;
  placeId?: string;
  userId?: string;
}): Promise<void> {
  return post<void>('/api/recommendations/feedback', input).then(() => undefined);
}

export async function fetchDismissed(userId: string): Promise<string[]> {
  const response = await fetch(`${API_BASE}/api/recommendations/dislikes?userId=${encodeURIComponent(userId)}`, { headers: authHeaders() });
  if (!response.ok) return [];
  return response.json() as Promise<string[]>;
}

export async function searchPlaces(query: string, scope: CityPlace, userId?: string): Promise<Recommendation> {
  const data = await post<RecommendationDto>('/api/search', {
    query,
    city: scope.city,
    region: scope.region,
    country: scope.country || 'Brasil',
    latitude: scope.latitude,
    longitude: scope.longitude,
    userId,
  });
  return mapRecommendation(data);
}

// --- Merchant & Monetization Portal ---

export interface MerchantPlace {
  id: string;
  name: string;
  city: string;
  region: string;
  country: string;
  type: string;
  description: string;
  benefitText: string;
  categoryTags: string;
  imageUrl: string;
  mapsUrl: string;
  address: string;
  placeId: string;
  rating: number;
  priceLevel: string;
  slotBoost: boolean;
  homeHighlight: boolean;
  active: boolean;
  sortOrder: number;
  impressionsCount: number;
  clicksCount: number;
  billingModel: 'SUBSCRIPTION' | 'CPC_CREDITS' | 'HYBRID' | 'COURTESY';
  planTier: 'BRONZE' | 'SILVER' | 'GOLD' | 'CUSTOM';
  monthlyPrice: number;
  creditBalance: number;
  costPerClick: number;
  costPerImpression: number;
  dailyBudget: number;
  spentToday: number;
  totalSpent: number;
  paymentStatus: 'PAID' | 'PENDING' | 'OVERDUE' | 'TRIAL' | 'EXPIRED' | 'CANCELED';
  currentCycleStart?: string;
  nextBillingDate?: string;
  contactName?: string;
  contactPhone?: string;
  contactEmail?: string;
  cnpjCpf?: string;
  billingNotes?: string;
  autoRenew: boolean;
  merchantId?: string;
  merchantName?: string;
  merchantEmail?: string;
  createdAt?: string;
  updatedAt?: string;
}

export interface MerchantInvoice {
  id: string;
  sponsoredPlaceId: string;
  placeName: string;
  merchantId?: string;
  amount: number;
  dueDate?: string;
  paidAt?: string;
  status: 'PENDING' | 'PAID' | 'OVERDUE' | 'CANCELED';
  paymentMethod: 'PIX' | 'CREDIT_CARD' | 'BOLETO' | 'MANUAL';
  referencePeriod: string;
  pixCopyPaste?: string;
  notes?: string;
  createdAt?: string;
  updatedAt?: string;
}

export interface PlanTierOption {
  tier: string;
  name: string;
  monthlyPrice: number;
  description: string;
  features: string[];
  slotBoost: boolean;
  homeHighlight: boolean;
}

export function upgradeToMerchant(userId: string, businessName: string, cnpjCpf?: string, phone?: string, token?: string): Promise<SessionUser> {
  return post<SessionUser>('/users/upgrade-to-merchant', { userId, businessName, cnpjCpf, phone }, token);
}

export function getMerchantPlaces(merchantId: string): Promise<MerchantPlace[]> {
  return get<MerchantPlace[]>(`/merchant/sponsored/places?merchantId=${encodeURIComponent(merchantId)}`);
}

export function createMerchantPlace(merchantId: string, data: Partial<MerchantPlace>): Promise<MerchantPlace> {
  return post<MerchantPlace>(`/merchant/sponsored/places?merchantId=${encodeURIComponent(merchantId)}`, data);
}

export function updateMerchantPlace(merchantId: string, placeId: string, data: Partial<MerchantPlace>): Promise<MerchantPlace> {
  return put<MerchantPlace>(`/merchant/sponsored/places/${encodeURIComponent(placeId)}?merchantId=${encodeURIComponent(merchantId)}`, data);
}

export function toggleMerchantPlaceActive(placeId: string): Promise<MerchantPlace> {
  return post<MerchantPlace>(`/merchant/sponsored/places/${encodeURIComponent(placeId)}/toggle-active`, {});
}

export function rechargeMerchantCredits(placeId: string, amount: number, notes?: string): Promise<MerchantInvoice> {
  return post<MerchantInvoice>(`/merchant/sponsored/places/${encodeURIComponent(placeId)}/recharge`, {
    amount,
    paymentMethod: 'PIX',
    notes,
  });
}

export function changeMerchantPlan(placeId: string, planTier: string, billingModel: string = 'SUBSCRIPTION'): Promise<MerchantInvoice> {
  return post<MerchantInvoice>(`/merchant/sponsored/places/${encodeURIComponent(placeId)}/change-plan`, {
    planTier,
    billingModel,
  });
}

export function getMerchantInvoices(merchantId: string): Promise<MerchantInvoice[]> {
  return get<MerchantInvoice[]>(`/merchant/sponsored/invoices?merchantId=${encodeURIComponent(merchantId)}`);
}

export function getAvailablePlans(): Promise<PlanTierOption[]> {
  return get<PlanTierOption[]>('/merchant/sponsored/plans');
}

export interface PartnerPageSettings {
  badgeText: string;
  headline: string;
  subheadline: string;
  feature1Title: string;
  feature1Description: string;
  feature2Title: string;
  feature2Description: string;
  feature3Title: string;
  feature3Description: string;
  ctaPrimaryText: string;
  ctaSecondaryText: string;
  updatedAt?: string;
}

export function getPartnerPageSettings(): Promise<PartnerPageSettings> {
  return get<PartnerPageSettings>('/partner-settings');
}

// --- Check-ins & Revisit Architecture ---

export interface Checkin {
  id: string;
  userId: string;
  placeId: string;
  placeName: string;
  placeType?: string;
  city?: string;
  imageUrl?: string;
  mapsUrl?: string;
  rating?: number;
  notes?: string;
  visitedAt: string;
  createdAt: string;
}

export interface RevisitSuggestion {
  placeId: string;
  placeName: string;
  placeType?: string;
  city?: string;
  imageUrl?: string;
  mapsUrl?: string;
  rating?: number;
  notes?: string;
  lastVisitedAt: string;
  daysSinceLastVisit: number;
  inviteMessage: string;
}

export interface RevisitGroup {
  totalCheckins: number;
  thisWeek: Checkin[];
  lastWeek: Checkin[];
  lastMonth: Checkin[];
  older: Checkin[];
  revisitSuggestions: RevisitSuggestion[];
}

export interface CreateCheckinInput {
  placeId: string;
  placeName: string;
  placeType?: string;
  city?: string;
  imageUrl?: string;
  mapsUrl?: string;
  rating?: number;
  notes?: string;
  visitedAt?: string;
}

export function createCheckin(userId: string, data: CreateCheckinInput): Promise<Checkin> {
  return post<Checkin>(`/checkins?userId=${encodeURIComponent(userId)}`, data);
}

export function fetchCheckins(userId: string): Promise<Checkin[]> {
  return get<Checkin[]>(`/checkins?userId=${encodeURIComponent(userId)}`, sessionToken());
}

export function fetchRevisits(userId: string): Promise<RevisitGroup> {
  return get<RevisitGroup>(`/checkins/revisit?userId=${encodeURIComponent(userId)}`, sessionToken());
}

export async function deleteCheckin(id: string, userId: string): Promise<void> {
  const response = await fetch(`${API_BASE}/checkins/${encodeURIComponent(id)}?userId=${encodeURIComponent(userId)}`, {
    method: 'DELETE',
    headers: authHeaders(),
  });
  if (!response.ok) throw new Error(await errorMessage(response));
}

// --- Auth Recovery & Account Confirmation ---

export function forgotPassword(email: string): Promise<{ message: string; success: boolean }> {
  return post<{ message: string; success: boolean }>('/users/forgot-password', { email });
}

export function resetPassword(token: string, newPassword: string): Promise<{ message: string; success: boolean }> {
  return post<{ message: string; success: boolean }>('/users/reset-password', { token, newPassword });
}

export function confirmAccount(token: string): Promise<{ message: string; success: boolean }> {
  return post<{ message: string; success: boolean }>('/users/confirm-account', { token });
}

export interface TestimonialItem {
  id: string;
  name: string;
  role: string;
  city: string;
  text: string;
  mark: string;
  rating: number;
  active: boolean;
}

export interface TestimonialSettings {
  id: string;
  enabled: boolean;
  kicker: string;
  headline: string;
  description: string;
  items: TestimonialItem[];
}

export function fetchTestimonialSettings(): Promise<TestimonialSettings> {
  return get<TestimonialSettings>('/testimonials');
}




export async function deleteMyAccount(token: string): Promise<void> {
  const response = await fetch(`${API_BASE}/users/me`, {
    method: 'DELETE',
    headers: { Authorization: `Bearer ${token}` },
  });
  if (!response.ok) throw new Error(t('Não foi possível excluir. Entre de novo e tente.'));
}

export interface CatalogPlace {
  id: string;
  name: string;
  type: string;
  address?: string;
  latitude: number;
  longitude: number;
  openingHours?: string | null;
}

export async function fetchCityPlaces(input: {
  city: string;
  country?: string;
  latitude?: number;
  longitude?: number;
  query: string;
}): Promise<CatalogPlace[]> {
  const params = new URLSearchParams({ city: input.city, q: input.query });
  if (input.country) params.set('country', input.country);
  if (input.latitude !== undefined && input.longitude !== undefined) {
    params.set('lat', String(input.latitude));
    params.set('lng', String(input.longitude));
  }
  const response = await fetch(`${API_BASE}/locations/places?${params}`);
  return response.ok ? ((await response.json()) as CatalogPlace[]) : [];
}
