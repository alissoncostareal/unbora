'use client';

import { useState } from 'react';

import { Bars } from '@/components/Bars';
import { Panel } from '@/components/ui/Panel';
import { Segment } from '@/components/ui/Segment';

const VIEWS = [
  { value: 'active', label: 'Ativos' },
  { value: 'registered', label: 'Cadastros' },
] as const;

export function PeopleChart({ dailyActive = [], dailyRegistered = [], dayLabels = [] }: {
  dailyActive?: number[];
  dailyRegistered?: number[];
  dayLabels?: string[];
}) {
  const [view, setView] = useState<'active' | 'registered'>('active');
  const values = view === 'active' ? dailyActive : dailyRegistered;
  const total = values.reduce((sum, value) => sum + value, 0);

  return (
    <Panel title="Últimos 7 dias" subtitle={view === 'active' ? 'Pessoas ativas por dia' : 'Contas criadas por dia'} action={<Segment label="O que mostrar" options={VIEWS} value={view} onChange={setView} />}>
      {total === 0 ? (
        <p className="py-8 text-muted">Nada registrado nesta semana.</p>
      ) : (
        <>
          <Bars wide label={`${total} na semana`} items={values.map((value, index) => ({ key: String(index), value, title: `${dayLabels[index] ?? ''}: ${value}` }))} />
          <div className="mt-2 flex gap-2 text-center text-sm text-muted" aria-hidden>
            {values.map((value, index) => <span key={index} className="flex-1">{dayLabels[index]}<b className="block font-semibold text-ink tabular-nums">{value}</b></span>)}
          </div>
        </>
      )}
    </Panel>
  );
}
