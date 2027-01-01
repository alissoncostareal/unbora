'use client';

import { useEffect, useState, type FormEvent } from 'react';

import { CitySearchInput } from '@/components/CitySearchInput';
import { PageHeader } from '@/components/PageHeader';
import { Alert } from '@/components/ui/Alert';
import { Badge } from '@/components/ui/Badge';
import { Button } from '@/components/ui/Button';
import { ConfirmModal } from '@/components/ui/ConfirmModal';
import { CheckboxField, Field } from '@/components/ui/Field';
import { Modal } from '@/components/ui/Modal';
import { Panel } from '@/components/ui/Panel';
import {
  deleteCityLocationLimit,
  getLocations,
  getLocationSettings,
  saveCityLocationLimit,
  updateGlobalLocationSettings,
  type CityLimitItem,
  type LocationSettingsResponse,
  type LocationsResponse,
} from '@/lib/api';

type CityRule = Pick<CityLimitItem, 'cityName' | 'maxResults' | 'active'>;

const MIN = 6;
const MAX = 60;

function CityDialog({ initial, onClose, onSaved }: { initial: CityRule; onClose: () => void; onSaved: (next: LocationSettingsResponse) => void }) {
  const [rule, setRule] = useState(initial);
  const [saving, setSaving] = useState(false);
  const [error, setError] = useState<string | null>(null);

  async function save(event: FormEvent) {
    event.preventDefault();
    if (!rule.cityName.trim()) {
      setError('Escreva o nome da cidade.');
      return;
    }
    setSaving(true);
    setError(null);
    try {
      onSaved(await saveCityLocationLimit(rule.cityName.trim(), rule.maxResults, rule.active));
    } catch (e) {
      setError(e instanceof Error ? e.message : 'Não foi possível salvar a cidade.');
      setSaving(false);
    }
  }

  return (
    <Modal title={initial.cityName ? `Resultados em ${initial.cityName}` : 'Cidade com limite próprio'} onClose={onClose} busy={saving}>
      <form onSubmit={save} className="grid gap-5">
        {error ? <Alert variant="error" className="mb-0">{error}</Alert> : null}
        <Field label="Cidade">
          <CitySearchInput required value={rule.cityName} placeholder="Digite a cidade" onChange={(cityName) => setRule({ ...rule, cityName })} autoFocus />
        </Field>
        <Field label="Resultados por busca" hint={`De ${MIN} a ${MAX}`}>
          <input type="number" required min={MIN} max={MAX} value={rule.maxResults || ''} onChange={(e) => setRule({ ...rule, maxResults: Number(e.target.value) })} className="field" />
        </Field>
        <CheckboxField label="Usar este limite" checked={rule.active} onChange={(active) => setRule({ ...rule, active })} />
        <div className="flex flex-wrap justify-end gap-2.5">
          <Button variant="outline" onClick={onClose} disabled={saving}>Cancelar</Button>
          <Button type="submit" disabled={saving}>{saving ? 'Salvando...' : 'Salvar'}</Button>
        </div>
      </form>
    </Modal>
  );
}

export default function LocationsPage() {
  const [locations, setLocations] = useState<LocationsResponse | null>(null);
  const [settings, setSettings] = useState<LocationSettingsResponse | null>(null);
  const [limit, setLimit] = useState(24);
  const [saving, setSaving] = useState(false);
  const [editing, setEditing] = useState<CityRule | null>(null);
  const [removing, setRemoving] = useState<CityLimitItem | null>(null);
  const [deleting, setDeleting] = useState(false);
  const [error, setError] = useState<string | null>(null);
  const [success, setSuccess] = useState<string | null>(null);
  const [loading, setLoading] = useState(true);

  useEffect(() => {
    Promise.all([getLocations(), getLocationSettings()])
      .then(([places, current]) => {
        setLocations(places);
        setSettings(current);
        setLimit(current.defaultMaxResults || 24);
      })
      .catch((e) => setError(e instanceof Error ? e.message : 'Não foi possível carregar as cidades.'))
      .finally(() => setLoading(false));
  }, []);

  async function saveLimit(event: FormEvent) {
    event.preventDefault();
    setSaving(true);
    setError(null);
    setSuccess(null);
    try {
      const next = await updateGlobalLocationSettings(limit);
      setSettings(next);
      setLimit(next.defaultMaxResults);
      setSuccess('Limite salvo.');
    } catch (e) {
      setError(e instanceof Error ? e.message : 'Não foi possível salvar o limite.');
    } finally {
      setSaving(false);
    }
  }

  async function remove() {
    if (!removing) return;
    setDeleting(true);
    setError(null);
    try {
      setSettings(await deleteCityLocationLimit(removing.id));
    } catch (e) {
      setError(e instanceof Error ? e.message : 'Não foi possível remover a cidade.');
    } finally {
      setDeleting(false);
      setRemoving(null);
    }
  }

  const limits = settings?.cityLimits ?? [];

  return (
    <>
      <PageHeader description="Quantos lugares cada busca traz. O app funciona em qualquer cidade; aqui você só muda a quantidade." />
      {error ? <Alert variant="error">{error}</Alert> : null}
      {success ? <Alert variant="success">{success}</Alert> : null}

      <div className="grid items-start lg:gap-6 lg:grid-cols-[22rem_minmax(0,1fr)]">
        <Panel title="Todas as cidades">
          <form onSubmit={saveLimit} className="grid gap-4">
            <Field label="Resultados por busca" hint={`De ${MIN} a ${MAX}`}>
              <input type="number" required min={MIN} max={MAX} value={limit || ''} onChange={(e) => setLimit(Number(e.target.value))} className="field" />
            </Field>
            <Button type="submit" disabled={saving || loading}>{saving ? 'Salvando...' : 'Salvar'}</Button>
          </form>
        </Panel>

        <Panel
          title="Cidades com limite próprio"
          subtitle="Para cidades grandes, com muita opção"
          action={<Button variant="outline" onClick={() => setEditing({ cityName: '', maxResults: 36, active: true })}>Adicionar cidade</Button>}
        >
          {limits.length === 0 ? <p className="text-muted">{loading ? 'Carregando...' : `Nenhuma. Todas trazem ${settings?.defaultMaxResults ?? limit} resultados.`}</p> : (
            <ul className="divide-y divide-line">
              {limits.map((item) => (
                <li key={item.id} className="flex flex-wrap items-center gap-x-4 gap-y-2 py-3 first:pt-0 last:pb-0">
                  <div className="min-w-40 flex-1">
                    <p className="font-semibold">{item.cityName}</p>
                    <p className="text-sm text-muted">{item.maxResults} resultados</p>
                  </div>
                  <Badge variant={item.active ? 'active' : 'inactive'}>{item.active ? 'Em uso' : 'Pausado'}</Badge>
                  <div className="flex gap-1.5">
                    <Button variant="ghost" onClick={() => setEditing(item)}>Editar</Button>
                    <Button variant="ghost" className="text-danger hover:text-danger" onClick={() => setRemoving(item)}>Remover</Button>
                  </div>
                </li>
              ))}
            </ul>
          )}
        </Panel>
      </div>

      {locations ? (
        <Panel title="Regiões do Ceará" subtitle={`Usadas nos destaques. Sem localização, o app abre em ${locations.defaultCity}.`}>
          <dl className="divide-y divide-line">
            {locations.regions.map((region) => (
              <div key={region.id} className="grid gap-1 py-3 first:pt-0 last:pb-0 sm:grid-cols-[12rem_minmax(0,1fr)]">
                <dt className="font-semibold">{region.name}</dt>
                <dd className="text-muted">{region.cities.join(', ')}</dd>
              </div>
            ))}
          </dl>
        </Panel>
      ) : null}

      {editing ? (
        <CityDialog
          initial={editing}
          onClose={() => setEditing(null)}
          onSaved={(next) => {
            setSettings(next);
            setEditing(null);
          }}
        />
      ) : null}
      <ConfirmModal isOpen={Boolean(removing)} onClose={() => setRemoving(null)} onConfirm={remove} title="Remover limite" description={<>{removing?.cityName} volta a trazer {settings?.defaultMaxResults ?? limit} resultados.</>} confirmLabel="Remover" isLoading={deleting} />
    </>
  );
}
