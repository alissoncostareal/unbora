'use client';

import { FormEvent, useEffect, useMemo, useState } from 'react';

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
import { createPlaceBan, deletePlaceBan, getPlaceBans, type PlaceBanItem } from '@/lib/api';

function formatDate(value?: string) {
  if (!value) return '—';
  const d = new Date(value);
  if (Number.isNaN(d.getTime())) return value;
  return new Intl.DateTimeFormat('pt-BR', {
    dateStyle: 'short',
    timeStyle: 'short',
  }).format(d);
}

export default function BanListPage() {
  const [items, setItems] = useState<PlaceBanItem[]>([]);
  const [error, setError] = useState<string | null>(null);
  const [success, setSuccess] = useState<string | null>(null);
  const [loading, setLoading] = useState(true);
  const [search, setSearch] = useState('');

  // Form states
  const [name, setName] = useState('');
  const [placeId, setPlaceId] = useState('');
  const [city, setCity] = useState('');
  const [reason, setReason] = useState('');
  const [submitting, setSubmitting] = useState(false);
  const [deleteTarget, setDeleteTarget] = useState<{ id: string; name: string } | null>(null);
  const [deleting, setDeleting] = useState(false);

  async function load() {
    setLoading(true);
    setError(null);
    try {
      const data = await getPlaceBans();
      setItems(data);
    } catch (err: unknown) {
      setError(err instanceof Error ? err.message : 'Não foi possível carregar a ban list.');
    } finally {
      setLoading(false);
    }
  }

  useEffect(() => {
    load();
  }, []);

  async function onAdd(event: FormEvent) {
    event.preventDefault();
    if (!name.trim()) return;
    setSubmitting(true);
    setError(null);
    setSuccess(null);
    try {
      const created = await createPlaceBan({
        name: name.trim(),
        placeId: placeId.trim() || undefined,
        city: city.trim() || undefined,
        reason: reason.trim() || undefined,
      });
      setItems((current) => [created, ...current]);
      setSuccess(`"${created.name}" foi adicionado à ban list com sucesso.`);
      setName('');
      setPlaceId('');
      setCity('');
      setReason('');
    } catch (err) {
      setError(err instanceof Error ? err.message : 'Erro ao adicionar lugar à ban list.');
    } finally {
      setSubmitting(false);
    }
  }

  async function handleConfirmRemove() {
    if (!deleteTarget) return;
    setDeleting(true);
    setError(null);
    setSuccess(null);
    try {
      await deletePlaceBan(deleteTarget.id);
      setItems((current) => current.filter((item) => item.id !== deleteTarget.id));
      setSuccess(`"${deleteTarget.name}" removido da ban list com sucesso.`);
      setDeleteTarget(null);
    } catch (err) {
      setError(err instanceof Error ? err.message : 'Erro ao remover lugar da ban list.');
    } finally {
      setDeleting(false);
    }
  }

  const filteredItems = useMemo(() => {
    const term = search.trim().toLowerCase();
    if (!term) return items;
    return items.filter((item) => {
      const nameMatch = item.name.toLowerCase().includes(term);
      const cityMatch = (item.city ?? '').toLowerCase().includes(term);
      const reasonMatch = (item.reason ?? '').toLowerCase().includes(term);
      const idMatch = (item.placeId ?? '').toLowerCase().includes(term);
      return nameMatch || cityMatch || reasonMatch || idMatch;
    });
  }, [items, search]);

  return (
    <>
      <PageHeader
        description="Um lugar bloqueado some das sugestões e da busca. O nome vale com ou sem acento e maiúscula."
      />

      {error ? <Alert variant="error">{error}</Alert> : null}
      {success ? <Alert variant="success">{success}</Alert> : null}

      <div className="grid items-start lg:grid-cols-12 lg:gap-6">
        <div className="lg:col-span-5">
          <Panel
            title="Bloquear um lugar"
          >
            <form className="grid gap-4" onSubmit={onAdd}>
              <Field label="Nome do lugar">
                <input
                  className={inputClassName}
                  value={name}
                  onChange={(event) => setName(event.target.value)}
                  required
                />
              </Field>

              <Field label="Código do Google (opcional)" hint="Use quando houver outro lugar com o mesmo nome">
                <input
                  className={inputClassName}
                  value={placeId}
                  onChange={(event) => setPlaceId(event.target.value)}
                  placeholder="ChIJ..."
                />
              </Field>

              <Field label="Cidade (opcional)" hint="Em branco, vale para todas">
                <CitySearchInput
                  value={city}
                  onChange={(val) => setCity(val)}
                  placeholder="Digite a cidade"
                />
              </Field>

              <Field label="Motivo (opcional)" hint="Só a equipe vê">
                <textarea
                  className={textareaClassName}
                  rows={3}
                  value={reason}
                  onChange={(event) => setReason(event.target.value)}
                  placeholder="Fechou, denúncias de atendimento"
                />
              </Field>

              <Button
                type="submit"
               
                disabled={submitting}
                className="mt-2 w-full"
              >
                {submitting ? 'Bloqueando...' : 'Bloquear'}
              </Button>
            </form>
          </Panel>
        </div>
        <div className="lg:col-span-7">
          <Panel
            title={`Bloqueados (${items.length})`}
            flush
            action={
              <input
                type="search"
                value={search}
                onChange={(e) => setSearch(e.target.value)}
                aria-label="Filtrar bloqueados"
                placeholder="Filtrar"
                className="field"
              />
            }
          >
            {loading ? (
              <DataTableLoading>Carregando...</DataTableLoading>
            ) : filteredItems.length === 0 ? (
              <p className="px-5 py-12 text-center text-sm text-muted">
                {search ? 'Nada com esse termo.' : 'Nenhum lugar bloqueado.'}
              </p>
            ) : (
              <DataTable>
                <DataTableHead>
                  <DataTableHeaderCell>Lugar</DataTableHeaderCell>
                  <DataTableHeaderCell>Cidade</DataTableHeaderCell>
                  <DataTableHeaderCell>Motivo</DataTableHeaderCell>
                  <DataTableHeaderCell>Data</DataTableHeaderCell>
                  <DataTableHeaderCell className="text-right">Ação</DataTableHeaderCell>
                </DataTableHead>
                <tbody>
                  {filteredItems.map((item) => (
                    <DataTableRow key={item.id}>
                      <DataTableCell>
                        <div>
                          <p className="font-semibold text-ink">{item.name}</p>
                          {item.placeId ? (
                            <p className="text-sm text-muted truncate max-w-[180px]">
                              ID: {item.placeId}
                            </p>
                          ) : null}
                        </div>
                      </DataTableCell>
                      <DataTableCell>
                        {item.city || 'Todas'}
                      </DataTableCell>
                      <DataTableCell>
                        <span className="text-sm text-muted max-w-[200px] line-clamp-2">
                          {item.reason || 'Sem motivo'}
                        </span>
                      </DataTableCell>
                      <DataTableCell className="text-sm whitespace-nowrap text-muted">
                        {formatDate(item.createdAt)}
                      </DataTableCell>
                      <DataTableCell className="text-right">
                        <Button
                          variant="outline"
                          onClick={() => setDeleteTarget({ id: item.id, name: item.name })}
                        >
                          Desbloquear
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
        onConfirm={handleConfirmRemove}
        title="Desbloquear lugar"
        description={
          <>
            {deleteTarget?.name} volta a aparecer nas sugestões e na busca.
          </>
        }
        confirmLabel="Desbloquear"
        variant="primary"
        isLoading={deleting}
      />
    </>
  );
}
