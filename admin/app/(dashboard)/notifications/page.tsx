'use client';

import { FormEvent, useEffect, useState } from 'react';

import { PageHeader } from '@/components/PageHeader';
import { CitySearchInput } from '@/components/CitySearchInput';
import { Alert } from '@/components/ui/Alert';
import { Badge } from '@/components/ui/Badge';
import { Button } from '@/components/ui/Button';
import { Field, inputClassName, textareaClassName } from '@/components/ui/Field';
import { ConfirmModal } from '@/components/ui/ConfirmModal';
import { Panel } from '@/components/ui/Panel';
import {
  DataTable,
  DataTableCell,
  DataTableEmpty,
  DataTableHead,
  DataTableHeaderCell,
  DataTableLoading,
  DataTableRow,
} from '@/components/ui/DataTable';
import { createNotification, deleteNotification, getNotifications, type NotificationItem } from '@/lib/api';

function formatDate(value?: string) {
  if (!value) return '—';
  const d = new Date(value);
  if (Number.isNaN(d.getTime())) return value;
  return new Intl.DateTimeFormat('pt-BR', {
    dateStyle: 'short',
    timeStyle: 'short',
  }).format(d);
}

export default function NotificationsPage() {
  const [items, setItems] = useState<NotificationItem[]>([]);
  const [error, setError] = useState<string | null>(null);
  const [success, setSuccess] = useState<string | null>(null);
  const [title, setTitle] = useState('');
  const [body, setBody] = useState('');
  const [city, setCity] = useState('');
  const [region, setRegion] = useState('');
  const [loading, setLoading] = useState(true);
  const [sending, setSending] = useState(false);
  const [deleteTarget, setDeleteTarget] = useState<{ id: string; title: string } | null>(null);
  const [deleting, setDeleting] = useState(false);

  async function load() {
    setLoading(true);
    setError(null);
    try {
      const data = await getNotifications();
      setItems(data);
    } catch (err: unknown) {
      setError(err instanceof Error ? err.message : 'Não foi possível carregar os avisos.');
    } finally {
      setLoading(false);
    }
  }

  useEffect(() => {
    load();
  }, []);

  async function send(event: FormEvent) {
    event.preventDefault();
    if (!title.trim() || !body.trim()) return;
    setSending(true);
    setError(null);
    setSuccess(null);
    try {
      const created = await createNotification({
        title: title.trim(),
        body: body.trim(),
        city: city.trim() || 'Todas',
        region: region.trim() || 'Todas',
        active: true,
      });
      setItems((current) => [created, ...current]);
      setSuccess('Aviso transmitido com sucesso!');
      setTitle('');
      setBody('');
      setCity('');
      setRegion('');
    } catch (err) {
      setError(err instanceof Error ? err.message : 'Não foi possível enviar a notificação.');
    } finally {
      setSending(false);
    }
  }

  async function handleConfirmDelete() {
    if (!deleteTarget) return;
    setDeleting(true);
    setError(null);
    setSuccess(null);
    try {
      await deleteNotification(deleteTarget.id);
      setItems((current) => current.filter((item) => item.id !== deleteTarget.id));
      setSuccess(`Aviso "${deleteTarget.title}" removido com sucesso.`);
      setDeleteTarget(null);
    } catch (err) {
      setError(err instanceof Error ? err.message : 'Não foi possível apagar o aviso.');
    } finally {
      setDeleting(false);
    }
  }

  return (
    <>
      <PageHeader
        description="Avisos que as pessoas leem em Notificações, no site e no app."
      />

      {error ? <Alert variant="error">{error}</Alert> : null}
      {success ? <Alert variant="success">{success}</Alert> : null}

      <div className="grid items-start lg:grid-cols-12 lg:gap-6">
        <div className="lg:col-span-5">
          <Panel
            title="Novo aviso"
          >
            <form className="grid gap-4" onSubmit={send}>
              <Field label="Título">
                <input
                  className={inputClassName}
                  value={title}
                  onChange={(event) => setTitle(event.target.value)}
                  placeholder="Novos cafés em Sobral"
                  required
                />
              </Field>

              <Field label="Mensagem">
                <textarea
                  className={textareaClassName}
                  rows={4}
                  value={body}
                  onChange={(event) => setBody(event.target.value)}
                  required
                />
              </Field>

              <div className="grid gap-3 sm:grid-cols-2">
                <Field label="Cidade">
                  <CitySearchInput
                    value={city}
                    placeholder="Todas as cidades"
                    onChange={(val) => setCity(val)}
                  />
                </Field>
                <Field label="Região">
                  <input
                    className={inputClassName}
                    value={region}
                    placeholder="Todas as regiões"
                    onChange={(event) => setRegion(event.target.value)}
                  />
                </Field>
              </div>

              <Button
                type="submit"
               
                disabled={sending}
                className="mt-2 w-full"
              >
                {sending ? 'Enviando...' : 'Enviar aviso'}
              </Button>
            </form>
          </Panel>
        </div>
        <div className="lg:col-span-7">
          <Panel
            title={`Enviados (${items.length})`}
            flush
          >
            {loading ? (
              <DataTableLoading>Carregando...</DataTableLoading>
            ) : items.length === 0 ? (
              <p className="px-5 py-12 text-center text-sm text-muted">
                Nenhum aviso enviado ainda.
              </p>
            ) : (
              <DataTable>
                <DataTableHead>
                  <DataTableHeaderCell>Mensagem</DataTableHeaderCell>
                  <DataTableHeaderCell>Destino</DataTableHeaderCell>
                  <DataTableHeaderCell>Enviado em</DataTableHeaderCell>
                  <DataTableHeaderCell className="text-right">Ação</DataTableHeaderCell>
                </DataTableHead>
                <tbody>
                  {items.map((item) => (
                    <DataTableRow key={item.id}>
                      <DataTableCell>
                        <div className="max-w-[260px]">
                          <p className="font-semibold text-ink truncate">{item.title}</p>
                          <p className="mt-0.5 text-sm text-muted line-clamp-2 leading-relaxed">{item.body}</p>
                        </div>
                      </DataTableCell>
                      <DataTableCell>
                        {item.city === '*' || item.city === 'Todas' ? 'Todas as cidades' : item.city}
                      </DataTableCell>
                      <DataTableCell className="text-sm whitespace-nowrap text-muted">
                        {formatDate(item.createdAt)}
                      </DataTableCell>
                      <DataTableCell className="text-right">
                        <Button
                          variant="danger"
                          onClick={() => setDeleteTarget({ id: item.id, title: item.title })}
                        >
                          Excluir
                        </Button>
                      </DataTableCell>
                    </DataTableRow>
                  ))}
                </tbody>
              </DataTable>
            )}
          </Panel>
        </div>
      </div>

      <ConfirmModal
        isOpen={Boolean(deleteTarget)}
        onClose={() => setDeleteTarget(null)}
        onConfirm={handleConfirmDelete}
        title="Excluir aviso"
        description={
          <>
            O aviso {deleteTarget?.title} some para quem ainda não leu.
          </>
        }
        confirmLabel="Excluir"
        isLoading={deleting}
      />
    </>
  );
}
