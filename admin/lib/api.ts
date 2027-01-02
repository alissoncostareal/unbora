import { getClientToken, type AdminLoginResponse, type AdminSession } from '@/lib/auth';
import type {
  CarouselItem,
  CommunityEventItem,
  EventModerationStatus,
  GuideCatalog,
  LocationsResponse,
  CityLimitItem,
  LocationSettingsResponse,
  NotificationItem,
  PlaceBanItem,
  PortalUser,
  PublicUser,
  UserStats,
  CitySuggestion,
  SponsoredPlaceItem,
  SaveSponsoredPlaceInput,
  BillingModel,
  PlanTier,
  PaymentStatus,
  InvoiceStatus,
  PaymentMethod,
  SponsoredInvoiceItem,
  CreateInvoiceInput,
  RechargeCreditsInput,
  SponsoredFinancialOverview,
  PartnerPageSettings,
  TestimonialSettings,
  TestimonialItem,
} from '@/lib/types';

export type {
  GuideBudget,
  GuideCatalog,
  GuideOptionItem,
  PlaceBanItem,
  CarouselItem,
  CommunityEventItem,
  EventModerationStatus,
  LocationsResponse,
  CityLimitItem,
  LocationSettingsResponse,
  NotificationItem,
  PortalUser,
  PublicUser,
  UserStats,
  RegionCatalog,
  CitySuggestion,
  SponsoredPlaceItem,
  SaveSponsoredPlaceInput,
  BillingModel,
  PlanTier,
  PaymentStatus,
  InvoiceStatus,
  PaymentMethod,
  SponsoredInvoiceItem,
  CreateInvoiceInput,
  RechargeCreditsInput,
  SponsoredFinancialOverview,
  PartnerPageSettings,
  TestimonialSettings,
  TestimonialItem,
} from '@/lib/types';

export function getApiBaseUrl(): string {
  if (typeof process !== 'undefined' && process.env?.NEXT_PUBLIC_API_BASE_URL) {
    return process.env.NEXT_PUBLIC_API_BASE_URL;
  }
  if (typeof window !== 'undefined') {
    const host = window.location.hostname;
    if (host === 'localhost' || host === '127.0.0.1') {
      return 'http://localhost:3001';
    }
    return 'https://api.unbora.com.br';
  }
  return process.env.NODE_ENV === 'production'
    ? 'https://api.unbora.com.br'
    : 'http://localhost:3001';
}

const API_BASE_URL = getApiBaseUrl();

function getErrorMessage(data: unknown, fallback: string): string {
  if (!data || typeof data !== 'object') return fallback;
  const record = data as Record<string, unknown>;
  if (typeof record.message === 'string') return record.message;
  if (Array.isArray(record.message) && typeof record.message[0] === 'string') {
    return record.message[0];
  }
  return fallback;
}

function resolveToken(token?: string): string | undefined {
  return token ?? getClientToken() ?? undefined;
}

async function fetchJson<T>(path: string, init?: RequestInit, token?: string): Promise<T> {
  const authToken = resolveToken(token);
  const response = await fetch(`${API_BASE_URL}${path}`, {
    cache: 'no-store',
    ...init,
    headers: {
      ...(init?.body instanceof FormData ? {} : { 'Content-Type': 'application/json' }),
      ...(authToken ? { Authorization: `Bearer ${authToken}` } : {}),
      ...(init?.headers ?? {}),
    },
  });
  const data = await response.json().catch(() => ({}));

  if (!response.ok) {
    throw new Error(getErrorMessage(data, `Erro ao buscar ${path}`));
  }

  return data as T;
}

export function adminLogin(email: string, password: string) {
  return fetchJson<AdminLoginResponse>('/admin/auth/login', {
    method: 'POST',
    body: JSON.stringify({ email, password }),
  });
}

export function getAdminMe(token?: string) {
  return fetchJson<AdminSession>('/admin/auth/me', undefined, token);
}

export function getUsers(token?: string) {
  return fetchJson<PublicUser[]>('/users', undefined, token);
}

export function getUserStats(token?: string) {
  return fetchJson<UserStats>('/users/stats', undefined, token);
}

export function getHealth() {
  return fetchJson<{ status: string; service: string }>('/health');
}

export function getLocations(token?: string) {
  return fetchJson<LocationsResponse>('/locations', undefined, token);
}

export function getLocationSettings(token?: string) {
  return fetchJson<LocationSettingsResponse>('/admin/locations/settings', undefined, token);
}

export function updateGlobalLocationSettings(defaultMaxResults: number, token?: string) {
  return fetchJson<LocationSettingsResponse>(
    '/admin/locations/settings',
    {
      method: 'PUT',
      body: JSON.stringify({ defaultMaxResults }),
    },
    token,
  );
}

export function saveCityLocationLimit(
  cityName: string,
  maxResults: number,
  active?: boolean,
  token?: string,
) {
  return fetchJson<LocationSettingsResponse>(
    '/admin/locations/settings/cities',
    {
      method: 'POST',
      body: JSON.stringify({ cityName, maxResults, active: active ?? true }),
    },
    token,
  );
}

export function deleteCityLocationLimit(id: string, token?: string) {
  return fetchJson<LocationSettingsResponse>(
    `/admin/locations/settings/cities/${id}`,
    {
      method: 'DELETE',
    },
    token,
  );
}

export function getCarousels(token?: string) {
  return fetchJson<CarouselItem[]>('/carousels', undefined, token);
}

export function createCarousel(
  body: Omit<CarouselItem, 'id' | 'createdAt' | 'updatedAt'>,
  token?: string,
) {
  return fetchJson<CarouselItem>(
    '/carousels',
    { method: 'POST', body: JSON.stringify(body) },
    token,
  );
}

export function deleteCarousel(id: string, token?: string) {
  return fetchJson<{ deleted: true; id: string }>(
    `/carousels/${id}`,
    { method: 'DELETE' },
    token,
  );
}

export function getGuide(token?: string) {
  return fetchJson<GuideCatalog>('/admin/guide', undefined, token);
}

export function createGuideOption(
  body: { step: string; label: string; value?: string; note?: string; line?: string; searchHint?: string },
  token?: string,
) {
  return fetchJson<GuideCatalog>('/admin/guide/options', { method: 'POST', body: JSON.stringify(body) }, token);
}

export function updateGuideOption(
  id: string,
  body: { label?: string; value?: string; note?: string; line?: string; searchHint?: string; active?: boolean; image?: string },
  token?: string,
) {
  return fetchJson<GuideCatalog>(`/admin/guide/options/${id}`, { method: 'PATCH', body: JSON.stringify(body) }, token);
}

export function deleteGuideOption(id: string, token?: string) {
  return fetchJson<GuideCatalog>(`/admin/guide/options/${id}`, { method: 'DELETE' }, token);
}

export function uploadGuideImage(file: Blob, token?: string) {
  const form = new FormData();
  form.append('file', file, 'foto.jpg');
  return fetchJson<{ url: string }>('/admin/guide/images', { method: 'POST', body: form }, token);
}

export function updateGuideBudget(
  body: { min: number; max: number; step: number; defaultValue: number },
  token?: string,
) {
  return fetchJson<GuideCatalog>('/admin/guide/budget', { method: 'PUT', body: JSON.stringify(body) }, token);
}

export interface TimingItem {
  name: string;
  hits: number;
  errors: number;
  averageMs: number;
  p50Ms: number;
  p95Ms: number;
}

export interface SystemReport {
  parts: { name: string; state: 'OK' | 'DOWN' | 'OFF'; detail: string; ms: number }[];
  process: { uptimeMinutes: number; memoryMb: number; memoryLimitMb: number };
  routes: TimingItem[];
  site: TimingItem[];
  app: TimingItem[];
  hours: { hour: string; hits: number; errors: number; averageMs: number }[];
}

export function getSystemReport(hours: number) {
  return fetchJson<SystemReport>(`/admin/insights/system?hours=${hours}`);
}

export type LogKind = 'SYSTEM' | 'REQUEST' | 'PERSON' | 'TEAM' | 'SERVICE';

export interface LogLine {
  id: number;
  at: string;
  kind: LogKind;
  level: 'INFO' | 'WARN' | 'ERROR';
  source?: string;
  message: string;
  detail?: string;
  actor?: string;
  status?: number;
  ms?: number;
  request?: string;
}

export interface LogFilter {
  kind?: LogKind;
  level?: 'WARN' | 'ERROR';
  text?: string;
  request?: string;
  before?: number;
}

export function getLogs(filter: LogFilter) {
  const query = new URLSearchParams();
  for (const [name, value] of Object.entries(filter)) if (value) query.set(name, String(value));
  return fetchJson<LogLine[]>(`/admin/logs?${query}`);
}

export interface RunningService {
  pod: string;
  name: string;
  ready: boolean;
  restarts: number;
  lastProblem?: string;
  startedAt?: string;
  cpuMilli?: number;
  memoryMb?: number;
}

export function getServices() {
  return fetchJson<{ available: boolean; services: RunningService[] }>('/admin/logs/services');
}

export function getServiceLog(pod: string, previous = false) {
  return fetchJson<string[]>(`/admin/logs/services/${encodeURIComponent(pod)}?previous=${previous}`);
}

export interface UsageCount {
  name: string;
  count: number;
}

export interface UsageReport {
  people: number;
  signedIn: number;
  events: Record<string, number>;
  cities: UsageCount[];
  kinds: UsageCount[];
  placesViewed: UsageCount[];
  placesVisited: UsageCount[];
  days: { day: string; people: number; places: number; directions: number }[];
}

export function getUsageReport(days: number) {
  return fetchJson<UsageReport>(`/admin/insights/usage?days=${days}`);
}

export interface PlaceUploadItem {
  id: string;
  placeId: string;
  placeName: string;
  city?: string;
  author: string;
  status: 'PENDING' | 'APPROVED';
  reports: number;
  createdAt: string;
}

export function getPlaceUploads(token?: string) {
  return fetchJson<PlaceUploadItem[]>('/admin/photos', undefined, token);
}

export async function getPlaceUploadImage(id: string): Promise<Blob> {
  const response = await fetch(`${API_BASE_URL}/admin/photos/${id}/image`, {
    headers: { Authorization: `Bearer ${resolveToken() ?? ''}` },
  });
  if (!response.ok) throw new Error('Não foi possível abrir a foto.');
  return response.blob();
}

export function reviewPlaceUpload(id: string, decision: 'approve' | 'reject', token?: string) {
  return fetchJson<{ id: string }>(`/admin/photos/${id}/${decision}`, { method: 'POST' }, token);
}

export function getPlaceBans(token?: string) {
  return fetchJson<PlaceBanItem[]>('/admin/bans', undefined, token);
}

export function createPlaceBan(
  body: { name: string; placeId?: string; city?: string; reason?: string },
  token?: string,
) {
  return fetchJson<PlaceBanItem>('/admin/bans', { method: 'POST', body: JSON.stringify(body) }, token);
}

export function deletePlaceBan(id: string, token?: string) {
  return fetchJson<{ deleted: true; id: string }>(`/admin/bans/${id}`, { method: 'DELETE' }, token);
}

export function getNotifications(token?: string) {
  return fetchJson<NotificationItem[]>('/notifications', undefined, token);
}

export function createNotification(
  body: {
    title: string;
    body: string;
    city: string;
    region: string;
    active?: boolean;
  },
  token?: string,
) {
  return fetchJson<NotificationItem>(
    '/notifications',
    { method: 'POST', body: JSON.stringify(body) },
    token,
  );
}

export function deleteNotification(id: string, token?: string) {
  return fetchJson<{ deleted: true; id: string }>(
    `/notifications/${id}`,
    { method: 'DELETE' },
    token,
  );
}

export function getPortalUsers(token?: string) {
  return fetchJson<PortalUser[]>('/admin/users', undefined, token);
}

export function createPortalUser(
  body: {
    name: string;
    email: string;
    password: string;
    role: 'admin' | 'consultor';
  },
  token?: string,
) {
  return fetchJson<PortalUser>(
    '/admin/users',
    { method: 'POST', body: JSON.stringify(body) },
    token,
  );
}

export function getAdminEvents(
  params?: { status?: EventModerationStatus | ''; city?: string; region?: string; category?: string },
  token?: string,
) {
  const query = new URLSearchParams();
  if (params?.status) query.set('status', params.status);
  if (params?.city) query.set('city', params.city);
  if (params?.region) query.set('region', params.region);
  if (params?.category) query.set('category', params.category);
  const qs = query.toString();
  return fetchJson<CommunityEventItem[]>(
    `/admin/events${qs ? `?${qs}` : ''}`,
    undefined,
    token,
  );
}

export function getPendingEventsCount(token?: string) {
  return fetchJson<{ count: number }>('/admin/events/pending-count', undefined, token);
}

export function approveEvent(id: string, token?: string) {
  return fetchJson<CommunityEventItem>(
    `/admin/events/${id}/approve`,
    { method: 'POST', body: '{}' },
    token,
  );
}

export function rejectEvent(id: string, reason?: string, token?: string) {
  return fetchJson<CommunityEventItem>(
    `/admin/events/${id}/reject`,
    { method: 'POST', body: JSON.stringify({ reason: reason ?? '' }) },
    token,
  );
}

export async function suggestCities(query: string, token?: string): Promise<CitySuggestion[]> {
  const q = query.trim();
  if (q.length < 2) return [];
  try {
    const data = await fetchJson<CitySuggestion[]>(`/locations/suggest?q=${encodeURIComponent(q)}`, undefined, token);
    return Array.isArray(data) ? data : [];
  } catch {
    return [];
  }
}

export function getSponsoredPlaces(token?: string) {
  return fetchJson<SponsoredPlaceItem[]>('/admin/sponsored', undefined, token);
}

export function getSponsoredPlace(id: string, token?: string) {
  return fetchJson<SponsoredPlaceItem>(`/admin/sponsored/${id}`, undefined, token);
}

export function createSponsoredPlace(body: SaveSponsoredPlaceInput, token?: string) {
  return fetchJson<SponsoredPlaceItem>('/admin/sponsored', { method: 'POST', body: JSON.stringify(body) }, token);
}

export function updateSponsoredPlace(id: string, body: Partial<SaveSponsoredPlaceInput>, token?: string) {
  return fetchJson<SponsoredPlaceItem>(`/admin/sponsored/${id}`, { method: 'PUT', body: JSON.stringify(body) }, token);
}

export function toggleSponsoredPlaceActive(id: string, token?: string) {
  return fetchJson<SponsoredPlaceItem>(`/admin/sponsored/${id}/toggle`, { method: 'POST', body: '{}' }, token);
}

export function deleteSponsoredPlace(id: string, token?: string) {
  return fetchJson<{ deleted: true; id: string }>(`/admin/sponsored/${id}`, { method: 'DELETE' }, token);
}

export function getSponsoredFinancialOverview(token?: string) {
  return fetchJson<SponsoredFinancialOverview>('/admin/sponsored/billing/overview', undefined, token);
}

export function getSponsoredInvoices(params?: { placeId?: string; status?: InvoiceStatus }, token?: string) {
  const query = new URLSearchParams();
  if (params?.placeId) query.set('placeId', params.placeId);
  if (params?.status) query.set('status', params.status);
  const qs = query.toString();
  return fetchJson<SponsoredInvoiceItem[]>(`/admin/sponsored/invoices${qs ? `?${qs}` : ''}`, undefined, token);
}

export function createSponsoredInvoice(placeId: string, body: CreateInvoiceInput, token?: string) {
  return fetchJson<SponsoredInvoiceItem>(`/admin/sponsored/${placeId}/invoices`, { method: 'POST', body: JSON.stringify(body) }, token);
}

export function rechargeSponsoredCredits(placeId: string, body: RechargeCreditsInput, token?: string) {
  return fetchJson<SponsoredInvoiceItem>(`/admin/sponsored/${placeId}/recharge`, { method: 'POST', body: JSON.stringify(body) }, token);
}

export function paySponsoredInvoice(invoiceId: string, token?: string) {
  return fetchJson<SponsoredInvoiceItem>(`/admin/sponsored/invoices/${invoiceId}/pay`, { method: 'POST', body: '{}' }, token);
}

export function cancelSponsoredInvoice(invoiceId: string, token?: string) {
  return fetchJson<SponsoredInvoiceItem>(`/admin/sponsored/invoices/${invoiceId}/cancel`, { method: 'POST', body: '{}' }, token);
}

export function getPartnerPageSettings(token?: string) {
  return fetchJson<PartnerPageSettings>('/admin/partner-settings', undefined, token);
}

export function updatePartnerPageSettings(body: Partial<PartnerPageSettings>, token?: string) {
  return fetchJson<PartnerPageSettings>('/admin/partner-settings', {
    method: 'PUT',
    body: JSON.stringify(body),
  }, token);
}

export function getTestimonials(token?: string) {
  return fetchJson<TestimonialSettings>('/admin/testimonials', undefined, token);
}

export function updateTestimonials(body: Partial<TestimonialSettings>, token?: string) {
  return fetchJson<TestimonialSettings>('/admin/testimonials', {
    method: 'PUT',
    body: JSON.stringify(body),
  }, token);
}

export { API_BASE_URL };


