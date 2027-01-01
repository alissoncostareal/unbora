import Link from 'next/link';

import { PeopleChart } from '@/components/dashboard/PeopleChart';
import { Alert } from '@/components/ui/Alert';
import { Panel } from '@/components/ui/Panel';
import { Stats } from '@/components/ui/StatCard';
import { fetchJson, getServerToken } from '@/lib/server-api';
import type { CarouselItem, CommunityEventItem, UserStats } from '@/lib/types';

const number = new Intl.NumberFormat('pt-BR');

function formatDate(value: string) {
  if (!value) return '';
  const d = new Date(value);
  if (Number.isNaN(d.getTime())) return value;
  return new Intl.DateTimeFormat('pt-BR', {
    dateStyle: 'short',
    timeStyle: 'short',
  }).format(d);
}

export default async function DashboardPage() {
  let stats: UserStats = { total: 0, guests: 0, registered: 0, activeToday: 0 };
  let carousels: CarouselItem[] = [];
  let pendingEventsList: CommunityEventItem[] = [];
  let pendingEvents = 0;
  let bansCount = 0;
  let notificationsCount = 0;
  let error: string | null = null;
  const token = await getServerToken();

  try {
    const [statsRes, carouselsRes, pendingRes, pendingListRes, bansRes, notifsRes] = await Promise.all([
      fetchJson<UserStats>('/users/stats', token),
      fetchJson<CarouselItem[]>('/carousels'),
      token
        ? fetchJson<{ count: number }>('/admin/events/pending-count', token).catch(() => ({
            count: 0,
          }))
        : Promise.resolve({ count: 0 }),
      token
        ? fetchJson<CommunityEventItem[]>('/admin/events?status=PENDING', token).catch(() => [])
        : Promise.resolve([]),
      token
        ? fetchJson<unknown[]>('/admin/bans', token).catch(() => [])
        : Promise.resolve([]),
      fetchJson<unknown[]>('/notifications').catch(() => []),
    ]);
    stats = statsRes;
    carousels = carouselsRes;
    pendingEvents = pendingRes.count ?? 0;
    pendingEventsList = pendingListRes.slice(0, 5);
    bansCount = Array.isArray(bansRes) ? bansRes.length : 0;
    notificationsCount = Array.isArray(notifsRes) ? notifsRes.length : 0;
  } catch (e) {
    error = e instanceof Error ? e.message : 'Erro ao carregar dados';
  }

  const active = carousels.filter((item) => item.active);

  return (
    <>
      {error ? (
        <Alert variant="error"><strong>Sem resposta da API.</strong> {error}</Alert>
      ) : (
        <>
          <Stats
            items={[
              { label: 'Pessoas com conta', value: number.format(stats.registered), note: `${number.format(stats.activeToday)} ativas hoje` },
              { label: 'Eventos para revisar', value: number.format(pendingEvents) },
              { label: 'Destaques no ar', value: number.format(active.length), note: `de ${number.format(carousels.length)} cadastrados` },
              { label: 'Lugares bloqueados', value: number.format(bansCount) },
              { label: 'Avisos enviados', value: number.format(notificationsCount) },
            ]}
          />

          <div className="grid items-start gap-x-6 lg:grid-cols-2">
            <Panel title="Eventos para revisar" subtitle="Enviados pelas pessoas" flush action={<Link href="/events" className="link">Ver todos</Link>}>
              {pendingEventsList.length === 0 ? (
                <p className="px-5 pt-2 pb-8 text-muted">Nenhum evento esperando.</p>
              ) : (
                <ul>
                  {pendingEventsList.map((item) => (
                    <li key={item.id} className="border-t border-line">
                      <Link href="/events" className="block px-5 py-3.5 hover:bg-raised/50">
                        <p className="font-semibold">{item.title}</p>
                        <p className="text-sm text-muted">{[item.category, item.city, formatDate(item.startsAt)].filter(Boolean).join(', ')}</p>
                      </Link>
                    </li>
                  ))}
                </ul>
              )}
            </Panel>

            <PeopleChart dailyActive={stats.dailyActive} dailyRegistered={stats.dailyRegistered} dayLabels={stats.dayLabels} />
          </div>

          <Panel title="Destaques no ar" subtitle="Cartões no topo do app" flush action={<Link href="/carousels" className="link">Editar destaques</Link>}>
            {active.length === 0 ? (
              <p className="px-5 pt-2 pb-8 text-muted">Nenhum destaque no ar.</p>
            ) : (
              <ul>
                {active.slice(0, 6).map((item) => (
                  <li key={item.id} className="flex items-center gap-4 border-t border-line px-5 py-3">
                    {/* eslint-disable-next-line @next/next/no-img-element */}
                    <img src={item.imageUrl} alt="" className="size-12 shrink-0 rounded-lg bg-raised object-cover" />
                    <div className="min-w-0 flex-1">
                      <p className="truncate font-semibold">{item.title}</p>
                      <p className="truncate text-sm text-muted">{item.subtitle}</p>
                    </div>
                    <span className="text-sm text-muted">{item.city}</span>
                  </li>
                ))}
              </ul>
            )}
          </Panel>
        </>
      )}
    </>
  );
}
