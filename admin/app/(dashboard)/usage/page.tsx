'use client';

import { useEffect, useState } from 'react';

import { Bars } from '@/components/Bars';
import { PageHeader } from '@/components/PageHeader';
import { PeriodPicker } from '@/components/PeriodPicker';
import { Alert } from '@/components/ui/Alert';
import { Panel } from '@/components/ui/Panel';
import { getUsageReport, type UsageCount, type UsageReport } from '@/lib/api';

const PERIODS = [
  { value: 7, label: '7 dias' },
  { value: 30, label: '30 dias' },
  { value: 90, label: '90 dias' },
];

const EVENTS: [string, string][] = [
  ['OPEN', 'Aberturas do app ou do site'],
  ['PLACE_VIEW', 'Lugares abertos'],
  ['DIRECTIONS', 'Toques em como chegar'],
  ['SAVE', 'Lugares salvos'],
  ['VISITED', 'Marcados como já fui'],
  ['SOCIAL', 'Toques no Instagram ou Facebook'],
  ['WEBSITE', 'Toques no site do lugar'],
  ['SHARE', 'Compartilhamentos'],
  ['SPONSORED_VIEW', 'Anúncios vistos'],
  ['SPONSORED_CLICK', 'Toques em anúncios'],
];

const KINDS: Record<string, string> = {
  RESTAURANT: 'Restaurante', FAST_FOOD: 'Lanche', BAR: 'Bar', CAFE: 'Café', ICE_CREAM: 'Sorvete', NIGHT_CLUB: 'Balada',
  MUSEUM: 'Museu', CULTURE: 'Centro cultural', THEATER: 'Teatro', CINEMA: 'Cinema', GALLERY: 'Galeria', PARK: 'Parque',
  BEACH: 'Praia', SIGHT: 'Ponto conhecido', OTHER: 'Outro',
};

const number = new Intl.NumberFormat('pt-BR');

function Ranking({ title, items }: { title: string; items: UsageCount[] }) {
  return (
    <Panel title={title} flush>
      {items.length === 0 ? <p className="p-6 text-sm text-[#746c64]">Nada neste período.</p> : (
        <ol>
          {items.map((item) => (
            <li key={item.name} className="flex justify-between gap-4 border-b border-[#f6f2ec] px-6 py-2.5 text-sm last:border-0">
              <span className="min-w-0 break-words text-[#1c1917]">{KINDS[item.name] ?? item.name}</span>
              <span className="tabular-nums">{number.format(item.count)}</span>
            </li>
          ))}
        </ol>
      )}
    </Panel>
  );
}

export default function UsagePage() {
  const [days, setDays] = useState(30);
  const [report, setReport] = useState<UsageReport | null>(null);
  const [error, setError] = useState<string | null>(null);

  useEffect(() => {
    let current = true;
    getUsageReport(days)
      .then((found) => {
        if (!current) return;
        setReport(found);
        setError(null);
      })
      .catch((err: unknown) => {
        if (current) setError(err instanceof Error ? err.message : 'Não foi possível ler o uso.');
      });
    return () => {
      current = false;
    };
  }, [days]);

  return (
    <>
      <PageHeader
        description="Contagem própria, sem serviço de terceiros. Não guarda posição, IP nem o texto das buscas."
        action={<PeriodPicker options={PERIODS} value={days} onChange={setDays} />}
      />
      {error ? <Alert>{error}</Alert> : null}
      {!report ? (error ? null : <p className="text-sm text-[#746c64]">Carregando…</p>) : (
        <>
          <Panel title={`${number.format(report.people)} aparelhos no período`} subtitle={`${number.format(report.signedIn)} pessoas com conta`}>
            {report.days.length > 0 ? (
              <>
                <Bars
                  label="Aparelhos por dia"
                  items={report.days.map((day) => ({
                    key: day.day,
                    value: day.people,
                    title: `${day.day.split('-').reverse().join('/')}: ${day.people} aparelhos, ${day.places} lugares abertos, ${day.directions} toques em como chegar`,
                  }))}
                />
                <p className="mt-3 text-xs text-[#746c64]">Aparelhos diferentes por dia.</p>
              </>
            ) : <p className="text-sm text-[#746c64]">Ainda não há uso registrado.</p>}
          </Panel>
          <Panel title="O que fizeram" flush>
            <dl>
              {EVENTS.map(([key, label]) => (
                <div key={key} className="flex justify-between gap-4 border-b border-[#f6f2ec] px-6 py-2.5 text-sm last:border-0">
                  <dt className="text-[#1c1917]">{label}</dt>
                  <dd className="tabular-nums">{number.format(report.events[key] ?? 0)}</dd>
                </div>
              ))}
            </dl>
          </Panel>
          <div className="grid gap-x-6 lg:grid-cols-2">
            <Ranking title="Lugares mais abertos" items={report.placesViewed} />
            <Ranking title="Lugares com mais toques em como chegar" items={report.placesVisited} />
            <Ranking title="Cidades" items={report.cities} />
            <Ranking title="Tipos de lugar" items={report.kinds} />
          </div>
        </>
      )}
    </>
  );
}
