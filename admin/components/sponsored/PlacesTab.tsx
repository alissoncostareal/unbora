'use client';

import { useMemo, useState } from 'react';

import { Badge } from '@/components/ui/Badge';
import { Button } from '@/components/ui/Button';
import { DataTable, DataTableCell, DataTableEmpty, DataTableHead, DataTableHeaderCell, DataTableRow } from '@/components/ui/DataTable';
import { Panel } from '@/components/ui/Panel';
import type { SponsoredPlaceItem } from '@/lib/api';

import { blockedBy, day, money, PAYMENT, PLANS } from './shared';

const has = (text: string | undefined, term: string) => Boolean(text?.toLowerCase().includes(term));

export function PlacesTab({ items, loading, canManage, onToggle, onEdit, onRecharge, onInvoice }: {
  items: SponsoredPlaceItem[];
  loading: boolean;
  canManage: boolean;
  onToggle: (id: string) => void;
  onEdit: (item: SponsoredPlaceItem) => void;
  onRecharge: (item: SponsoredPlaceItem) => void;
  onInvoice: (item: SponsoredPlaceItem) => void;
}) {
  const [search, setSearch] = useState('');
  const [payment, setPayment] = useState('ALL');
  const [status, setStatus] = useState('ALL');

  const shown = useMemo(() => {
    const term = search.trim().toLowerCase();
    return items.filter((item) =>
      (status === 'ALL' || item.active === (status === 'ACTIVE')) &&
      (payment === 'ALL' || item.paymentStatus === payment) &&
      (!term || [item.name, item.city, item.type, item.benefitText, item.contactName].some((text) => has(text, term))));
  }, [items, search, payment, status]);

  return (
    <Panel flush>
      <div className="grid gap-3 p-5 sm:grid-cols-[minmax(0,1fr)_auto_auto]">
        <input type="search" aria-label="Buscar lugar" placeholder="Nome, cidade, tipo ou contato" value={search} onChange={(e) => setSearch(e.target.value)} className="field" />
        <select aria-label="Pagamento" value={payment} onChange={(e) => setPayment(e.target.value)} className="field">
          <option value="ALL">Todo pagamento</option>
          {(['PAID', 'TRIAL', 'PENDING', 'OVERDUE'] as const).map((key) => <option key={key} value={key}>{PAYMENT[key].label}</option>)}
        </select>
        <select aria-label="Situação" value={status} onChange={(e) => setStatus(e.target.value)} className="field">
          <option value="ALL">No ar e pausados</option>
          <option value="ACTIVE">Só no ar</option>
          <option value="INACTIVE">Só pausados</option>
        </select>
      </div>
      <DataTable>
        <DataTableHead>
          <DataTableHeaderCell>Lugar</DataTableHeaderCell>
          <DataTableHeaderCell>Plano</DataTableHeaderCell>
          <DataTableHeaderCell>Pagamento</DataTableHeaderCell>
          <DataTableHeaderCell>Resultado</DataTableHeaderCell>
          <DataTableHeaderCell>No app</DataTableHeaderCell>
          <DataTableHeaderCell><span className="sr-only">Ações</span></DataTableHeaderCell>
        </DataTableHead>
        <tbody>
          {loading || shown.length === 0 ? (
            <DataTableEmpty colSpan={6}>{loading ? 'Carregando...' : items.length ? 'Nenhum lugar com esses filtros.' : 'Nenhum lugar patrocinado ainda.'}</DataTableEmpty>
          ) : shown.map((item) => {
            const credits = item.billingModel === 'CPC_CREDITS';
            const pay = item.paymentStatus ? PAYMENT[item.paymentStatus] : null;
            const blocked = blockedBy(item);
            return (
              <DataTableRow key={item.id}>
                <DataTableCell>
                  <div className="flex min-w-52 items-center gap-3">
                    {item.imageUrl ? <img src={item.imageUrl} alt="" loading="lazy" className="size-11 shrink-0 rounded-lg object-cover" /> : <span className="size-11 shrink-0 rounded-lg bg-raised" aria-hidden />}
                    <div>
                      <p className="font-semibold">{item.name}</p>
                      <p className="text-sm text-muted">{[item.type, item.city].filter(Boolean).join(', ')}</p>
                      {item.merchantName || item.contactName ? <p className="text-sm text-muted">{[item.merchantName || item.contactName, item.contactPhone].filter(Boolean).join(', ')}</p> : null}
                    </div>
                  </div>
                </DataTableCell>
                <DataTableCell className="whitespace-nowrap">
                  <p className="font-medium">{credits ? 'Por clique' : PLANS[item.planTier ?? 'GOLD'].name}</p>
                  <p className="text-sm text-muted">{credits ? `Saldo ${money(item.creditBalance)}` : `${money(item.monthlyPrice)} por mês`}</p>
                </DataTableCell>
                <DataTableCell className="whitespace-nowrap">
                  {pay ? <Badge variant={pay.tone}>{pay.label}</Badge> : null}
                  {item.nextBillingDate ? <p className="text-sm text-muted">Vence {day(item.nextBillingDate)}</p> : null}
                </DataTableCell>
                <DataTableCell className="whitespace-nowrap tabular-nums">
                  <p>{(item.clicksCount ?? 0).toLocaleString('pt-BR')} cliques</p>
                  <p className="text-sm text-muted">{(item.impressionsCount ?? 0).toLocaleString('pt-BR')} vistas</p>
                </DataTableCell>
                <DataTableCell>
                  <label className="inline-flex min-h-10 items-center gap-2 whitespace-nowrap">
                    <input type="checkbox" role="switch" checked={Boolean(item.active)} disabled={!canManage} onChange={() => onToggle(item.id)} className="size-[18px] accent-ink" />
                    {item.active ? 'Ligado' : 'Pausado'}
                  </label>
                  {blocked ? <p className="text-sm whitespace-nowrap text-danger">{blocked}</p> : null}
                </DataTableCell>
                <DataTableCell>
                  {canManage ? (
                    <div className="flex justify-end gap-1.5">
                      {credits ? <Button variant="outline" onClick={() => onRecharge(item)}>Recarregar</Button> : <Button variant="outline" onClick={() => onInvoice(item)}>Cobrar</Button>}
                      <Button variant="ghost" onClick={() => onEdit(item)}>Editar</Button>
                    </div>
                  ) : null}
                </DataTableCell>
              </DataTableRow>
            );
          })}
        </tbody>
      </DataTable>
    </Panel>
  );
}
