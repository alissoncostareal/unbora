'use client';

import type { FormEvent } from 'react';

import { Button } from '@/components/ui/Button';
import { Field } from '@/components/ui/Field';
import { Panel } from '@/components/ui/Panel';
import type { PartnerPageSettings } from '@/lib/api';

type Texts = Omit<PartnerPageSettings, 'updatedAt'>;
type Input = { key: keyof Texts; label: string; max: number; long?: boolean };

const GROUPS: { title: string; inputs: Input[] }[] = [
  {
    title: 'Abertura',
    inputs: [
      { key: 'badgeText', label: 'Linha acima do título', max: 120 },
      { key: 'headline', label: 'Título', max: 300 },
      { key: 'subheadline', label: 'Texto de apoio', max: 800, long: true },
    ],
  },
  ...([1, 2, 3] as const).map((n) => ({
    title: `Vantagem ${n}`,
    inputs: [
      { key: `feature${n}Title` as const, label: 'Título', max: 150 },
      { key: `feature${n}Description` as const, label: 'Descrição', max: 500, long: true },
    ],
  })),
  {
    title: 'Botões',
    inputs: [
      { key: 'ctaPrimaryText', label: 'Botão principal', max: 100 },
      { key: 'ctaSecondaryText', label: 'Botão secundário', max: 100 },
    ],
  },
];

export function PartnerPageTab({ value, onChange, onSave, saving, canManage }: {
  value: PartnerPageSettings;
  onChange: (next: PartnerPageSettings) => void;
  onSave: (event: FormEvent) => void;
  saving: boolean;
  canManage: boolean;
}) {
  return (
    <Panel
      title="Textos da página de parceiros"
      subtitle="O que o dono de bar ou restaurante lê antes de criar a conta"
      action={<a href="https://unbora.com.br/merchant" target="_blank" rel="noreferrer" className="link">Ver a página</a>}
    >
      <form onSubmit={onSave}>
        <fieldset disabled={!canManage || saving} className="divide-y divide-line">
          {GROUPS.map((group) => (
            <div key={group.title} className="grid gap-4 py-6 first:pt-0 md:grid-cols-[10rem_minmax(0,1fr)]">
              <h3 className="text-base">{group.title}</h3>
              <div className="grid gap-4">
                {group.inputs.map(({ key, label, max, long }) => (
                  <Field key={key} label={label}>
                    {long ? (
                      <textarea rows={3} maxLength={max} value={value[key]} onChange={(e) => onChange({ ...value, [key]: e.target.value })} className="field resize-y" />
                    ) : (
                      <input type="text" maxLength={max} value={value[key]} onChange={(e) => onChange({ ...value, [key]: e.target.value })} className="field" />
                    )}
                  </Field>
                ))}
              </div>
            </div>
          ))}
        </fieldset>
        {canManage ? <div className="flex justify-end border-t border-line pt-5"><Button type="submit" disabled={saving}>{saving ? 'Salvando...' : 'Salvar textos'}</Button></div> : null}
      </form>
    </Panel>
  );
}
