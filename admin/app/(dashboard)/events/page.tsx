'use client';

import { useEffect, useMemo, useState } from 'react';

import { PageHeader } from '@/components/PageHeader';
import { Alert } from '@/components/ui/Alert';
import { Badge } from '@/components/ui/Badge';
import { Button } from '@/components/ui/Button';
import {
  DataTable,
  DataTableCell,
  DataTableHead,
  DataTableHeaderCell,
  DataTableLoading,
  DataTableRow,
} from '@/components/ui/DataTable';
import { Field, textareaClassName } from '@/components/ui/Field';
import { Modal } from '@/components/ui/Modal';
import { Panel } from '@/components/ui/Panel';
import { Segment } from '@/components/ui/Segment';
import {
  approveEvent,
  getAdminEvents,
  rejectEvent,
  type CommunityEventItem,
  type EventModerationStatus,
} from '@/lib/api';
import { can } from '@/lib/permissions';
import { useSession } from '@/lib/useSession';

const TABS: { id: EventModerationStatus; label: string }[] = [
  { id: 'PENDING', label: 'Para revisar' },
  { id: 'APPROVED', label: 'Aprovados' },
  { id: 'REJECTED', label: 'Recusados' },
];

function formatDate(value?: string) {
  if (!value) return '—';
  const d = new Date(value);
  if (Number.isNaN(d.getTime())) return value;
  return new Intl.DateTimeFormat('pt-BR', {
    dateStyle: 'short',
    timeStyle: 'short',
  }).format(d);
}

function statusVariant(status: string): 'guest' | 'registered' | 'active' | 'inactive' | 'pending' {
  if (status === 'APPROVED') return 'active';
  if (status === 'PENDING') return 'pending';
  if (status === 'REJECTED') return 'inactive';
  return 'registered';
}

export default function EventsAdminPage() {
  const [tab, setTab] = useState<EventModerationStatus>('PENDING');
  const [items, setItems] = useState<CommunityEventItem[]>([]);
  const [error, setError] = useState<string | null>(null);
  const [success, setSuccess] = useState<string | null>(null);
  const [loading, setLoading] = useState(true);
  const [actingId, setActingId] = useState<string | null>(null);
  const [rejectTarget, setRejectTarget] = useState<{ id: string; title: string } | null>(null);
  const [rejectReason, setRejectReason] = useState('');
  const [rejecting, setRejecting] = useState(false);
  const session = useSession();
  const canManage = can(session?.role, 'manageEvents');

  async function load(status: EventModerationStatus = tab) {
    setLoading(true);
    setError(null);
    try {
      const data = await getAdminEvents({ status });
      setItems(data);
    } catch (e) {
      setError(e instanceof Error ? e.message : 'Erro ao carregar eventos para moderação.');
    } finally {
      setLoading(false);
    }
  }

  useEffect(() => {
    void load(tab);
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [tab]);

  const countsLabel = useMemo(() => {
    return `${items.length} evento${items.length === 1 ? '' : 's'}`;
  }, [items.length]);

  async function onApprove(id: string, title: string) {
    if (!canManage) return;
    setActingId(id);
    setError(null);
    setSuccess(null);
    try {
      await approveEvent(id);
      setSuccess(`Evento "${title}" aprovado e publicado com sucesso!`);
      await load();
    } catch (e) {
      setError(e instanceof Error ? e.message : 'Erro ao aprovar evento.');
    } finally {
      setActingId(null);
    }
  }

  async function handleConfirmReject() {
    if (!canManage || !rejectTarget) return;
    setRejecting(true);
    setError(null);
    setSuccess(null);
    try {
      await rejectEvent(rejectTarget.id, rejectReason.trim() || undefined);
      setSuccess(`Evento "${rejectTarget.title}" recusado.`);
      setRejectTarget(null);
      setRejectReason('');
      await load();
    } catch (e) {
      setError(e instanceof Error ? e.message : 'Erro ao recusar evento.');
    } finally {
      setRejecting(false);
    }
  }

  return (
    <>
      <PageHeader
        description="Eventos que as pessoas enviaram. Nenhum aparece antes da sua aprovação."
      />

      {error ? <Alert variant="error">{error}</Alert> : null}
      {success ? <Alert variant="success">{success}</Alert> : null}

      {!canManage ? (
        <Alert variant="info">
          Seu acesso é só de leitura.
        </Alert>
      ) : null}
      <div className="mb-5 flex flex-wrap items-center justify-between gap-3">
        <Segment label="Situação dos eventos" options={TABS.map(({ id, label }) => ({ value: id, label }))} value={tab} onChange={setTab} />
        <span className="text-sm text-muted">{countsLabel}</span>
      </div>

      <Panel flush>
        {loading ? (
          <DataTableLoading>Carregando...</DataTableLoading>
        ) : items.length === 0 ? (
          <p className="px-5 py-14 text-center text-sm text-muted">
            Nenhum evento aqui.
          </p>
        ) : (
          <DataTable>
            <DataTableHead>
              <DataTableHeaderCell>Evento</DataTableHeaderCell>
              <DataTableHeaderCell>Categoria</DataTableHeaderCell>
              <DataTableHeaderCell>Lugar</DataTableHeaderCell>
              <DataTableHeaderCell>Quando</DataTableHeaderCell>
              <DataTableHeaderCell>Enviado por</DataTableHeaderCell>
              <DataTableHeaderCell>Situação</DataTableHeaderCell>
              {canManage && tab === 'PENDING' ? (
                <DataTableHeaderCell className="text-right">Ações</DataTableHeaderCell>
              ) : null}
            </DataTableHead>
            <tbody>
              {items.map((item) => (
                <DataTableRow key={item.id}>
                  <DataTableCell>
                    <div className="max-w-[280px]">
                      <p className="font-semibold text-ink">{item.title}</p>
                      {item.description ? (
                        <p className="mt-0.5 line-clamp-2 text-sm text-muted leading-relaxed">
                          {item.description}
                        </p>
                      ) : null}
                    </div>
                  </DataTableCell>
                  <DataTableCell>
                    {item.category || 'Geral'}
                  </DataTableCell>
                  <DataTableCell>
                    <div className="text-sm">
                      <p className="font-medium text-ink">{item.venue || 'Local não informado'}</p>
                      <p className="text-muted">
                        {item.city}
                        {item.region ? ` · ${item.region}` : ''}
                      </p>
                    </div>
                  </DataTableCell>
                  <DataTableCell className="whitespace-nowrap text-sm text-muted">
                    {formatDate(item.startsAt)}
                  </DataTableCell>
                  <DataTableCell className="text-sm text-muted">
                    {item.merchantName || item.businessName || 'Comunidade'}
                  </DataTableCell>
                  <DataTableCell>
                    <Badge variant={statusVariant(item.status)}>
                      {item.status === 'APPROVED' ? 'Aprovado' : item.status === 'PENDING' ? 'Pendente' : 'Recusado'}
                    </Badge>
                    {item.rejectionReason ? (
                      <p className="mt-1 max-w-[180px] text-sm text-muted">
                        {item.rejectionReason}
                      </p>
                    ) : null}
                  </DataTableCell>
                  {canManage && tab === 'PENDING' ? (
                    <DataTableCell className="text-right">
                      <div className="flex items-center justify-end gap-2">
                        <Button
                          type="button"
                          disabled={actingId === item.id}
                          onClick={() => void onApprove(item.id, item.title)}
                        >
                          {actingId === item.id ? 'Aprovando...' : 'Aprovar'}
                        </Button>
                        <Button
                          type="button"
                          variant="danger"
                          disabled={actingId === item.id}
                          onClick={() => {
                            setRejectTarget({ id: item.id, title: item.title });
                            setRejectReason('');
                          }}
                        >
                          Recusar
                        </Button>
                      </div>
                    </DataTableCell>
                  ) : null}
                </DataTableRow>
              ))}
            </tbody>
          </DataTable>
        )}
      </Panel>
      {rejectTarget ? (
        <Modal title="Recusar evento" onClose={() => setRejectTarget(null)} busy={rejecting}>
          <form
            onSubmit={(e) => {
              e.preventDefault();
              void handleConfirmReject();
            }}
            className="grid gap-5"
          >
            <p className="text-muted">{rejectTarget.title} não vai ao ar.</p>
            <Field label="Motivo (opcional)">
              <textarea className={textareaClassName} rows={3} value={rejectReason} onChange={(e) => setRejectReason(e.target.value)} placeholder="Faltam informações, cancelado, repetido" />
            </Field>
            <div className="flex flex-wrap justify-end gap-2.5">
              <Button variant="outline" onClick={() => setRejectTarget(null)} disabled={rejecting}>Cancelar</Button>
              <Button type="submit" variant="danger" disabled={rejecting}>{rejecting ? 'Recusando...' : 'Recusar'}</Button>
            </div>
          </form>
        </Modal>
      ) : null}
    </>
  );
}
