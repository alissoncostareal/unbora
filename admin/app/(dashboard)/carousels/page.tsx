'use client';

import { FormEvent, useEffect, useMemo, useState } from 'react';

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
import { CheckboxField, Field, inputClassName } from '@/components/ui/Field';
import { ConfirmModal } from '@/components/ui/ConfirmModal';
import { Panel } from '@/components/ui/Panel';
import {
  createCarousel,
  deleteCarousel,
  getCarousels,
  getLocations,
  type CarouselItem,
  type LocationsResponse,
} from '@/lib/api';
import { can } from '@/lib/permissions';
import { useSession } from '@/lib/useSession';

const emptyForm = {
  title: '',
  subtitle: '',
  tag: 'Destaque',
  imageUrl: '',
  city: 'Fortaleza',
  region: 'Grande Fortaleza',
  order: 0,
  active: true,
};

export default function CarouselsPage() {
  const [items, setItems] = useState<CarouselItem[]>([]);
  const [locations, setLocations] = useState<LocationsResponse | null>(null);
  const [form, setForm] = useState(emptyForm);
  const [filterRegion, setFilterRegion] = useState('');
  const [filterCity, setFilterCity] = useState('');
  const [error, setError] = useState<string | null>(null);
  const [success, setSuccess] = useState<string | null>(null);
  const [loading, setLoading] = useState(true);
  const [submitting, setSubmitting] = useState(false);
  const [deleteTarget, setDeleteTarget] = useState<{ id: string; title: string } | null>(null);
  const [deleting, setDeleting] = useState(false);
  const session = useSession();
  const canManage = can(session?.role, 'manageEvents');

  const formCities = useMemo(() => {
    if (!locations) return ['Fortaleza'];
    const region = locations.regions.find((item) => item.name === form.region);
    return region?.cities ?? [locations.defaultCity];
  }, [locations, form.region]);

  const filterCities = useMemo(() => {
    if (!locations || !filterRegion) return [];
    const region = locations.regions.find((item) => item.name === filterRegion);
    return region?.cities ?? [];
  }, [locations, filterRegion]);

  const filteredItems = useMemo(() => {
    return items.filter((item) => {
      const regionMatch = !filterRegion || item.region === filterRegion;
      const cityMatch = !filterCity || item.city === filterCity;
      return regionMatch && cityMatch;
    });
  }, [items, filterRegion, filterCity]);

  async function load() {
    setLoading(true);
    setError(null);
    try {
      const [carouselData, locationData] = await Promise.all([
        getCarousels(),
        getLocations(),
      ]);
      setItems(carouselData);
      setLocations(locationData);
      setForm((current) => ({
        ...current,
        city: locationData.defaultCity,
        region: locationData.defaultRegion,
      }));
    } catch (e) {
      setError(e instanceof Error ? e.message : 'Erro ao carregar destaques');
    } finally {
      setLoading(false);
    }
  }

  useEffect(() => {
    load();
  }, []);

  async function onSubmit(event: FormEvent) {
    event.preventDefault();
    setSubmitting(true);
    setError(null);
    setSuccess(null);
    try {
      await createCarousel(form);
      setSuccess('Destaque publicado com sucesso!');
      setForm((current) => ({ ...emptyForm, city: current.city, region: current.region }));
      await load();
    } catch (e) {
      setError(e instanceof Error ? e.message : 'Erro ao publicar destaque');
    } finally {
      setSubmitting(false);
    }
  }

  async function handleConfirmDelete() {
    if (!deleteTarget) return;
    setDeleting(true);
    setError(null);
    setSuccess(null);
    try {
      await deleteCarousel(deleteTarget.id);
      setSuccess(`Destaque "${deleteTarget.title}" removido com sucesso.`);
      setDeleteTarget(null);
      await load();
    } catch (e) {
      setError(e instanceof Error ? e.message : 'Erro ao remover destaque');
    } finally {
      setDeleting(false);
    }
  }

  return (
    <>
      <PageHeader
        description="Cartões do topo do app, por cidade."
      />

      {error ? <Alert variant="error">{error}</Alert> : null}
      {success ? <Alert variant="success">{success}</Alert> : null}

      {!canManage ? (
        <Alert variant="info">
          Seu acesso é só de leitura.
        </Alert>
      ) : null}

      {canManage ? (
        <Panel
          title="Novo destaque"
          className="mb-6"
        >
          <form onSubmit={onSubmit} className="grid gap-4">
            <div className="grid gap-4 sm:grid-cols-2">
              <Field label="Título">
                <input
                  required
                  value={form.title}
                  placeholder="Cafés com pátio"
                  onChange={(e) => setForm({ ...form, title: e.target.value })}
                  className={inputClassName}
                />
              </Field>
              <Field label="Assunto">
                <input
                  required
                  value={form.tag}
                  placeholder="Sábado à tarde"
                  onChange={(e) => setForm({ ...form, tag: e.target.value })}
                  className={inputClassName}
                />
              </Field>
            </div>

            <Field label="Frase abaixo do título">
              <input
                required
                value={form.subtitle}
                placeholder="Refúgios para ler ou conversar sem pressa"
                onChange={(e) => setForm({ ...form, subtitle: e.target.value })}
                className={inputClassName}
              />
            </Field>

            <Field label="Link da foto" hint="Foto real da cidade ou do lugar">
              <input
                required
                type="url"
                value={form.imageUrl}
                onChange={(e) => setForm({ ...form, imageUrl: e.target.value })}
                placeholder="https://"
                className={inputClassName}
              />
            </Field>

            <div className="grid gap-4 sm:grid-cols-[1fr_1fr_120px]">
              <Field label="Região">
                <select
                  value={form.region}
                  onChange={(e) => setForm({ ...form, region: e.target.value })}
                  className={inputClassName}
                >
                  {(locations?.regions ?? []).map((region) => (
                    <option key={region.id} value={region.name}>
                      {region.name}
                    </option>
                  ))}
                </select>
              </Field>
              <Field label="Cidade">
                <select
                  value={form.city}
                  onChange={(e) => setForm({ ...form, city: e.target.value })}
                  className={inputClassName}
                >
                  {formCities.map((city) => (
                    <option key={`${form.region}-${city}`} value={city}>
                      {city}
                    </option>
                  ))}
                </select>
              </Field>
              <Field label="Ordem">
                <input
                  type="number"
                  min={0}
                  value={form.order}
                  onChange={(e) => setForm({ ...form, order: Number(e.target.value) })}
                  className={inputClassName}
                />
              </Field>
            </div>

            <div className="flex items-center justify-between pt-2">
              <CheckboxField
                label="Mostrar no app"
                checked={form.active}
                onChange={(active) => setForm({ ...form, active })}
              />
              <Button type="submit" disabled={submitting}>
                {submitting ? 'Publicando...' : 'Publicar'}
              </Button>
            </div>
          </form>
        </Panel>
      ) : null}
      <Panel
        title={`Destaques (${filteredItems.length})`}
        flush
        action={
          <div className="flex flex-wrap gap-2">
            <select
              aria-label="Região"
              value={filterRegion}
              onChange={(e) => {
                setFilterRegion(e.target.value);
                setFilterCity('');
              }}
              className="field w-auto"
            >
              <option value="">Todas as regiões</option>
              {(locations?.regions ?? []).map((region) => <option key={region.id}>{region.name}</option>)}
            </select>
            <select aria-label="Cidade" value={filterCity} onChange={(e) => setFilterCity(e.target.value)} className="field w-auto" disabled={!filterRegion}>
              <option value="">Todas as cidades</option>
              {filterCities.map((city) => <option key={city}>{city}</option>)}
            </select>
          </div>
        }
      >
        {loading ? (
          <DataTableLoading>Carregando...</DataTableLoading>
        ) : filteredItems.length === 0 ? (
          <p className="px-5 py-12 text-center text-sm text-muted">
            Nenhum destaque aqui.
          </p>
        ) : (
          <DataTable>
            <DataTableHead>
              <DataTableHeaderCell>Destaque</DataTableHeaderCell>
              <DataTableHeaderCell>Cidade</DataTableHeaderCell>
              <DataTableHeaderCell>Região</DataTableHeaderCell>
              <DataTableHeaderCell>Assunto</DataTableHeaderCell>
              <DataTableHeaderCell>Situação</DataTableHeaderCell>
              {canManage ? <DataTableHeaderCell className="text-right">Ação</DataTableHeaderCell> : null}
            </DataTableHead>
            <tbody>
              {filteredItems.map((item) => (
                <DataTableRow key={item.id}>
                  <DataTableCell>
                    <div className="flex items-center gap-3.5">
                      <div
                        className="size-12 shrink-0 rounded-lg bg-raised bg-cover bg-center"
                        style={{
                          backgroundImage: `url(${item.imageUrl})`,
                          
                        }}
                      />
                      <div className="min-w-0 max-w-[280px]">
                        <p className="font-semibold text-ink truncate">{item.title}</p>
                        <p className="text-sm text-muted truncate">{item.subtitle}</p>
                      </div>
                    </div>
                  </DataTableCell>
                  <DataTableCell className="font-medium text-ink">{item.city}</DataTableCell>
                  <DataTableCell className="text-sm text-muted">{item.region}</DataTableCell>
                  <DataTableCell>
                    {item.tag}
                  </DataTableCell>
                  <DataTableCell>
                    <Badge variant={item.active ? 'active' : 'inactive'}>
                      {item.active ? 'No ar' : 'Pausado'}
                    </Badge>
                  </DataTableCell>
                  {canManage ? (
                    <DataTableCell className="text-right">
                      <Button
                        variant="danger"
                        onClick={() => setDeleteTarget({ id: item.id, title: item.title })}
                      >
                        Remover
                      </Button>
                    </DataTableCell>
                  ) : null}
                </DataTableRow>
              ))}
            </tbody>
          </DataTable>
        )}
      </Panel>

      <ConfirmModal
        isOpen={Boolean(deleteTarget)}
        onClose={() => setDeleteTarget(null)}
        onConfirm={handleConfirmDelete}
        title="Remover destaque"
        description={
          <>
            {deleteTarget?.title} sai do topo do app.
          </>
        }
        confirmLabel="Remover"
        isLoading={deleting}
      />
    </>
  );
}
