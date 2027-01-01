'use client';

import { FormEvent, useEffect, useState } from 'react';

import { GuidePhoto } from '@/components/GuidePhoto';
import { PageHeader } from '@/components/PageHeader';
import { Alert } from '@/components/ui/Alert';
import { Badge } from '@/components/ui/Badge';
import { Button } from '@/components/ui/Button';
import { Field, inputClassName } from '@/components/ui/Field';
import { ConfirmModal } from '@/components/ui/ConfirmModal';
import { Panel } from '@/components/ui/Panel';
import {
  createGuideOption,
  deleteGuideOption,
  getGuide,
  updateGuideBudget,
  updateGuideOption,
  type GuideBudget,
  type GuideCatalog,
  type GuideOptionItem,
} from '@/lib/api';

const STEPS = [
  { step: 'hero', title: 'Fotos da capa', hint: 'O nome vira a legenda. Com menos de 4, o site usa as fotos padrão.' },
  { step: 'mood', title: 'Como você quer se sentir', hint: 'Nome, texto curto e a frase que abre o resultado' },
  { step: 'interest', title: 'O que combina com você', hint: 'O texto de busca ajuda o mapa a achar os lugares' },
  { step: 'company', title: 'Com quem', hint: 'Sozinho, a dois, com amigos, em família' },
  { step: 'duration', title: 'Quanto tempo', hint: 'Última pergunta do formulário' },
] as const;

function itemsFor(catalog: GuideCatalog, step: string): GuideOptionItem[] {
  if (step === 'hero') return catalog.hero;
  if (step === 'mood') return catalog.moods;
  if (step === 'interest') return catalog.interests;
  if (step === 'company') return catalog.company;
  return catalog.durations;
}

export default function GuideBuilderPage() {
  const [catalog, setCatalog] = useState<GuideCatalog | null>(null);
  const [error, setError] = useState<string | null>(null);
  const [success, setSuccess] = useState<string | null>(null);
  const [budget, setBudget] = useState<GuideBudget>({ min: 0, max: 300, step: 10, defaultValue: 80 });
  const [savingBudget, setSavingBudget] = useState(false);

  useEffect(() => {
    getGuide()
      .then((data) => {
        setCatalog(data);
        setBudget(data.budget);
      })
      .catch((err: unknown) => setError(err instanceof Error ? err.message : 'Não foi possível carregar o formulário.'));
  }, []);

  async function saveBudget(event: FormEvent) {
    event.preventDefault();
    setSavingBudget(true);
    setError(null);
    setSuccess(null);
    try {
      const next = await updateGuideBudget(budget);
      setCatalog(next);
      setBudget(next.budget);
      setSuccess('Configurações de orçamento salvas com sucesso.');
    } catch (err) {
      setError(err instanceof Error ? err.message : 'Não foi possível salvar o gasto.');
    } finally {
      setSavingBudget(false);
    }
  }

  return (
    <>
      <PageHeader
        description="As perguntas que a pessoa responde antes de receber sugestões, no site e no app."
      />
      {error ? <Alert variant="error">{error}</Alert> : null}
      {success ? <Alert variant="success">{success}</Alert> : null}

      <Panel
        title="Gasto"
        subtitle="Limites da barra de gasto"
        className="mb-6"
      >
        <form className="grid gap-4 sm:grid-cols-4" onSubmit={saveBudget}>
          {([
            ['min', 'Mínimo (R$)'],
            ['max', 'Máximo (R$)'],
            ['step', 'Intervalo (R$)'],
            ['defaultValue', 'Valor inicial (R$)'],
          ] as const).map(([key, label]) => (
            <Field key={key} label={label}>
              <input
                className={inputClassName}
                type="number"
                value={budget[key]}
                onChange={(event) => setBudget((current: GuideBudget) => ({ ...current, [key]: Number(event.target.value) }))}
                required
              />
            </Field>
          ))}
          <div className="sm:col-span-4 flex justify-end">
            <Button type="submit" disabled={savingBudget}>
              {savingBudget ? 'Salvando...' : 'Salvar'}
            </Button>
          </div>
        </form>
      </Panel>

      {catalog ? (
        <div className="space-y-6">
          {STEPS.map((section) => (
            <OptionSection
              key={section.step}
              step={section.step}
              title={section.title}
              hint={section.hint}
              items={itemsFor(catalog, section.step)}
              onChange={setCatalog}
              onError={setError}
            />
          ))}
        </div>
      ) : (
        <p className="text-center py-10 text-sm text-muted">Carregando...</p>
      )}
    </>
  );
}

function OptionSection({
  step,
  title,
  hint,
  items,
  onChange,
  onError,
}: {
  step: string;
  title: string;
  hint: string;
  items: GuideOptionItem[];
  onChange: (catalog: GuideCatalog) => void;
  onError: (message: string) => void;
}) {
  const [label, setLabel] = useState('');
  const [value, setValue] = useState('');
  const [extra, setExtra] = useState('');
  const [busy, setBusy] = useState(false);
  const [deleteTarget, setDeleteTarget] = useState<GuideOptionItem | null>(null);
  const [deleting, setDeleting] = useState(false);

  async function add(event: FormEvent) {
    event.preventDefault();
    setBusy(true);
    try {
      const next = await createGuideOption({
        step,
        label,
        value: step === 'interest' ? undefined : value,
        note: step === 'mood' ? value : undefined,
        line: step === 'mood' ? extra : undefined,
        searchHint: step === 'interest' ? value : undefined,
      });
      onChange(next);
      setLabel('');
      setValue('');
      setExtra('');
    } catch (err) {
      onError(err instanceof Error ? err.message : 'Não foi possível adicionar a opção.');
    } finally {
      setBusy(false);
    }
  }

  async function toggle(item: GuideOptionItem) {
    try {
      onChange(await updateGuideOption(item.id, { active: !item.active }));
    } catch (err) {
      onError(err instanceof Error ? err.message : 'Não foi possível atualizar o status.');
    }
  }

  async function handleConfirmRemove() {
    if (!deleteTarget) return;
    setDeleting(true);
    try {
      onChange(await deleteGuideOption(deleteTarget.id));
      setDeleteTarget(null);
    } catch (err) {
      onError(err instanceof Error ? err.message : 'Não foi possível remover a opção.');
    } finally {
      setDeleting(false);
    }
  }

  const valueLabel = step === 'interest' ? 'O que buscar no mapa' : step === 'mood' ? 'Texto curto' : 'Valor usado na busca';

  return (
    <Panel title={title} subtitle={hint}>
      <div className="space-y-4">
        <ul className="divide-y divide-line border-t border-line">
          {items.length === 0 ? (
            <li className="py-4 text-muted">Nenhuma opção ainda.</li>
          ) : (
            items.map((item) => (
              <li key={item.id} className="flex flex-wrap items-center justify-between gap-4 py-4">
                {step === 'hero' || step === 'mood' ? <GuidePhoto item={item} onChange={onChange} onError={onError} /> : null}
                <div className="min-w-0 flex-1">
                  <div className="flex items-center gap-2">
                    <p className={`font-semibold ${item.active ? '' : 'text-muted'}`}>
                      {item.label}
                    </p>
                    <Badge variant={item.active ? 'active' : 'inactive'}>
                      {item.active ? 'Ativo' : 'Pausado'}
                    </Badge>
                  </div>
                  {(item.searchHint || item.note || item.value || item.line) ? (
                    <p className="mt-1 text-sm text-muted">
                      {[item.searchHint, item.note, item.value, item.line].filter(Boolean).join(' / ')}
                    </p>
                  ) : null}
                </div>
                <div className="flex items-center gap-2">
                  <Button
                    variant={item.active ? 'ghost' : 'primary'}
                    onClick={() => void toggle(item)}
                  >
                    {item.active ? 'Pausar' : 'Ativar'}
                  </Button>
                  <Button
                    variant="ghost"
                    className="text-danger hover:text-danger"
                    onClick={() => setDeleteTarget(item)}
                  >
                    Excluir
                  </Button>
                </div>
              </li>
            ))
          )}
        </ul>
        <form className="border-t border-line pt-5" onSubmit={add}>
          <p className="mb-3 font-semibold">
            Nova opção
          </p>
          <div className="grid gap-3 sm:grid-cols-2">
            <Field label="Nome">
              <input
                className={inputClassName}
                value={label}
                onChange={(event) => setLabel(event.target.value)}
                required
              />
            </Field>
            {step === 'hero' ? null : (
            <Field label={valueLabel}>
              <input
                className={inputClassName}
                value={value}
                onChange={(event) => setValue(event.target.value)}
              />
            </Field>
            )}
            {step === 'mood' ? (
              <Field label="Frase que abre o resultado" className="sm:col-span-2">
                <input
                  className={inputClassName}
                  value={extra}
                  onChange={(event) => setExtra(event.target.value)}
                />
              </Field>
            ) : null}
            <div className="sm:col-span-2 flex justify-end">
              <Button type="submit" disabled={busy}>
                {busy ? 'Adicionando...' : 'Adicionar'}
              </Button>
            </div>
          </div>
        </form>
      </div>

      <ConfirmModal
        isOpen={Boolean(deleteTarget)}
        onClose={() => setDeleteTarget(null)}
        onConfirm={handleConfirmRemove}
        title="Excluir opção"
        description={
          <>
            {deleteTarget?.label} deixa de aparecer no site e no app.
          </>
        }
        confirmLabel="Excluir"
        isLoading={deleting}
      />
    </Panel>
  );
}
