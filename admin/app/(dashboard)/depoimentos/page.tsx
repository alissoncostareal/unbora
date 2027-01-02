'use client';

import { FormEvent, useEffect, useState } from 'react';

import { PageHeader } from '@/components/PageHeader';
import { Alert } from '@/components/ui/Alert';
import { Button } from '@/components/ui/Button';
import { CheckboxField, Field, inputClassName, textareaClassName } from '@/components/ui/Field';
import { Panel } from '@/components/ui/Panel';
import {
  getTestimonials,
  updateTestimonials,
  type TestimonialItem,
  type TestimonialSettings,
} from '@/lib/api';
import { can } from '@/lib/permissions';
import { useSession } from '@/lib/useSession';

export default function TestimonialsAdminPage() {
  const session = useSession();
  const canManage = can(session?.role, 'manageEvents');

  const [loading, setLoading] = useState(true);
  const [saving, setSaving] = useState(false);
  const [error, setError] = useState<string | null>(null);
  const [success, setSuccess] = useState<string | null>(null);

  const [enabled, setEnabled] = useState(false);
  const [kicker, setKicker] = useState('Perspectivas reais');
  const [headline, setHeadline] = useState('A cidade redigida por quem caminha nela');
  const [description, setDescription] = useState(
    'Nossos correspondentes e leitores ativos compartilham a percepção sensorial de suas rotinas semanais pela cidade.'
  );
  const [items, setItems] = useState<TestimonialItem[]>([]);

  useEffect(() => {
    async function load() {
      try {
        setLoading(true);
        setError(null);
        const data = await getTestimonials();
        if (data) {
          setEnabled(Boolean(data.enabled));
          setKicker(data.kicker || 'Perspectivas reais');
          setHeadline(data.headline || 'A cidade redigida por quem caminha nela');
          setDescription(data.description || '');
          setItems(Array.isArray(data.items) ? data.items : []);
        }
      } catch (err: unknown) {
        const msg = err instanceof Error ? err.message : 'Não foi possível carregar os dados de depoimentos.';
        setError(msg);
      } finally {
        setLoading(false);
      }
    }
    void load();
  }, []);

  function handleAddItem() {
    const newItem: TestimonialItem = {
      id: typeof crypto !== 'undefined' && crypto.randomUUID ? crypto.randomUUID() : `item-${Date.now()}`,
      name: '',
      role: '',
      city: 'Fortaleza',
      mark: '',
      text: '',
      rating: 5,
      active: true,
    };
    setItems((prev) => [...prev, newItem]);
  }

  function handleUpdateItem(index: number, patch: Partial<TestimonialItem>) {
    setItems((prev) => {
      const copy = [...prev];
      copy[index] = { ...copy[index], ...patch };
      return copy;
    });
  }

  function handleRemoveItem(index: number) {
    setItems((prev) => prev.filter((_, i) => i !== index));
  }

  async function handleSubmit(e: FormEvent) {
    e.preventDefault();
    if (!canManage) return;

    try {
      setSaving(true);
      setError(null);
      setSuccess(null);

      const payload: Partial<TestimonialSettings> = {
        enabled,
        kicker: kicker.trim(),
        headline: headline.trim(),
        description: description.trim(),
        items,
      };

      const updated = await updateTestimonials(payload);
      if (updated) {
        setEnabled(Boolean(updated.enabled));
        setKicker(updated.kicker);
        setHeadline(updated.headline);
        setDescription(updated.description);
        setItems(updated.items || []);
        setSuccess('Configurações de depoimentos salvas com sucesso.');
      }
    } catch (err: unknown) {
      const msg = err instanceof Error ? err.message : 'Falha ao salvar depoimentos.';
      setError(msg);
    } finally {
      setSaving(false);
    }
  }

  return (
    <>
      <PageHeader
        description="O que as pessoas dizem do Unbora."
      />

      {error ? (
        <Alert variant="error">{error}</Alert>
      ) : null}

      {success ? (
        <Alert variant="success">{success}</Alert>
      ) : null}

      {loading ? (
        <p className="text-muted">Carregando...</p>
      ) : (
        <form onSubmit={handleSubmit}>
          <Alert variant="info">A página inicial de hoje não tem espaço para depoimentos. O que você salvar fica guardado, mas não aparece no site.</Alert>
          <Panel title="Seção na página inicial" action={<CheckboxField label="Mostrar no site" checked={enabled} onChange={setEnabled} />}>
            <div className="grid gap-4 md:grid-cols-2">
              <Field label="Linha acima do título">
                <input value={kicker} onChange={(e) => setKicker(e.target.value)} className={inputClassName} disabled={!canManage} />
              </Field>
              <Field label="Título">
                <input value={headline} onChange={(e) => setHeadline(e.target.value)} className={inputClassName} disabled={!canManage} />
              </Field>
              <Field label="Texto de apoio" className="md:col-span-2">
                <textarea rows={3} value={description} onChange={(e) => setDescription(e.target.value)} className={textareaClassName} disabled={!canManage} />
              </Field>
            </div>
          </Panel>

          <Panel
            title={`Depoimentos (${items.length})`}
            subtitle="Só de pessoas reais, com autorização"
            action={canManage ? <Button variant="outline" onClick={handleAddItem}>Adicionar</Button> : null}
          >
            {items.length === 0 ? (
              <p className="text-muted">Nenhum depoimento ainda.</p>
            ) : (
              <div className="divide-y divide-line">
                {items.map((item, index) => (
                  <div
                    key={item.id || index}
                    className="py-6 first:pt-0 last:pb-0"
                  >
                    <div className="mb-4 flex flex-wrap items-center justify-between gap-3">
                      <h3 className="text-base">{item.name || `Depoimento ${index + 1}`}</h3>
                      <div className="flex items-center gap-3">
                        <CheckboxField label="Mostrar" checked={Boolean(item.active)} onChange={(active) => handleUpdateItem(index, { active })} />
                        {canManage && (
                          <Button variant="ghost" className="text-danger hover:text-danger" onClick={() => handleRemoveItem(index)}>Excluir</Button>
                        )}
                      </div>
                    </div>

                    <div className="grid gap-3 sm:grid-cols-3">
                      <Field label="Nome">
                        <input
                          type="text"
                          value={item.name}
                          onChange={(e) => handleUpdateItem(index, { name: e.target.value })}
                          className={inputClassName}
                          disabled={!canManage}
                        />
                      </Field>

                      <Field label="Ocupação">
                        <input
                          type="text"
                          value={item.role}
                          onChange={(e) => handleUpdateItem(index, { role: e.target.value })}
                          className={inputClassName}
                          disabled={!canManage}
                        />
                      </Field>

                      <Field label="Cidade">
                        <input
                          type="text"
                          value={item.city}
                          onChange={(e) => handleUpdateItem(index, { city: e.target.value })}
                          className={inputClassName}
                          disabled={!canManage}
                        />
                      </Field>
                    </div>

                    <div className="mt-3">
                      <Field label="O que a pessoa disse">
                        <textarea
                          rows={3}
                          value={item.text}
                          onChange={(e) => handleUpdateItem(index, { text: e.target.value })}
                          className={textareaClassName}
                          disabled={!canManage}
                        />
                      </Field>
                    </div>
                  </div>
                ))}
              </div>
            )}
          </Panel>

          {canManage && (
            <div className="flex justify-end gap-3 pt-2">
              <Button type="submit" disabled={saving}>
                {saving ? 'Salvando...' : 'Salvar'}
              </Button>
            </div>
          )}
        </form>
      )}
    </>
  );
}
