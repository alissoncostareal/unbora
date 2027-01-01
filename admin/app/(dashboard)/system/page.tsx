'use client';

import { useCallback, useEffect, useState } from 'react';

import { Bars } from '@/components/Bars';
import { PageHeader } from '@/components/PageHeader';
import { PeriodPicker } from '@/components/PeriodPicker';
import { Alert } from '@/components/ui/Alert';
import { Badge } from '@/components/ui/Badge';
import { Panel } from '@/components/ui/Panel';
import { getSystemReport, type SystemReport, type TimingItem } from '@/lib/api';

const PERIODS = [
  { value: 1, label: '1 hora' },
  { value: 24, label: '24 horas' },
  { value: 168, label: '7 dias' },
  { value: 720, label: '30 dias' },
];

const STATES = {
  OK: { label: 'Funcionando', variant: 'active' },
  DOWN: { label: 'Com problema', variant: 'coral' },
  OFF: { label: 'Não configurado', variant: 'pending' },
} as const;

/** Acima disto a pessoa sente a espera. */
const SLOW_MS = 1500;
const REFRESH_MS = 30_000;

const number = new Intl.NumberFormat('pt-BR');

function time(ms: number): string {
  return ms >= 1000 ? `${(ms / 1000).toLocaleString('pt-BR', { maximumFractionDigits: 1 })} s` : `${ms} ms`;
}

function hour(iso: string): string {
  return new Date(iso).toLocaleString('pt-BR', { day: '2-digit', month: '2-digit', hour: '2-digit', minute: '2-digit' });
}

function TimingTable({ items, first, empty }: { items: TimingItem[]; first: string; empty: string }) {
  const [all, setAll] = useState(false);
  if (items.length === 0) return <p className="p-6 text-sm text-[#746c64]">{empty}</p>;
  return (
    <>
      <div className="overflow-x-auto">
        <table className="w-full text-sm tabular-nums">
          <thead className="text-left text-xs text-[#746c64]">
            <tr className="border-b border-[#f0e9e1]">
              <th className="px-6 py-3 font-semibold">{first}</th>
              <th className="px-3 py-3 text-right font-semibold">Vezes</th>
              <th className="px-3 py-3 text-right font-semibold">Metade até</th>
              <th className="px-3 py-3 text-right font-semibold">95% até</th>
              <th className="px-6 py-3 text-right font-semibold">Erros</th>
            </tr>
          </thead>
          <tbody>
            {(all ? items : items.slice(0, 15)).map((item) => (
              <tr key={item.name} className="border-b border-[#f6f2ec] last:border-0">
                <td className="px-6 py-2.5 font-mono text-xs text-[#1c1917]">{item.name}</td>
                <td className="px-3 py-2.5 text-right">{number.format(item.hits)}</td>
                <td className="px-3 py-2.5 text-right">{time(item.p50Ms)}</td>
                <td className={item.p95Ms > SLOW_MS ? 'px-3 py-2.5 text-right font-semibold text-[#b42318]' : 'px-3 py-2.5 text-right'}>{time(item.p95Ms)}</td>
                <td className={item.errors > 0 ? 'px-6 py-2.5 text-right font-semibold text-[#b42318]' : 'px-6 py-2.5 text-right'}>{number.format(item.errors)}</td>
              </tr>
            ))}
          </tbody>
        </table>
      </div>
      {items.length > 15 ? (
        <button type="button" onClick={() => setAll(!all)} className="w-full border-t border-[#f0e9e1] py-3 text-xs font-semibold text-[#9a4632]">
          {all ? 'Mostrar só as 15 mais lentas' : `Mostrar todas (${items.length})`}
        </button>
      ) : null}
    </>
  );
}

export default function SystemPage() {
  const [hours, setHours] = useState(24);
  const [report, setReport] = useState<SystemReport | null>(null);
  const [error, setError] = useState<string | null>(null);

  const load = useCallback(() => getSystemReport(hours)
    .then((found) => {
      setReport(found);
      setError(null);
    })
    .catch((err: unknown) => setError(err instanceof Error ? err.message : 'Não foi possível ler o estado do sistema.')), [hours]);

  useEffect(() => {
    void load();
    const timer = setInterval(() => {
      if (!document.hidden) void load();
    }, REFRESH_MS);
    return () => clearInterval(timer);
  }, [load]);

  const hits = report?.hours.reduce((sum, item) => sum + item.hits, 0) ?? 0;
  const errors = report?.hours.reduce((sum, item) => sum + item.errors, 0) ?? 0;

  return (
    <>
      <PageHeader
        description="Atualiza sozinho a cada 30 segundos. Os tempos são gravados uma vez por minuto."
        action={<PeriodPicker options={PERIODS} value={hours} onChange={setHours} />}
      />
      {error ? <Alert>{error}</Alert> : null}
      {!report ? (error ? null : <p className="text-sm text-[#746c64]">Carregando…</p>) : (
        <>
          <Panel title="Serviços" flush>
            <ul>
              {report.parts.map((part) => (
                <li key={part.name} className="flex flex-wrap items-center gap-x-4 gap-y-1 border-b border-[#f6f2ec] px-6 py-3 text-sm last:border-0">
                  <span className="w-44 font-semibold text-[#1c1917]">{part.name}</span>
                  <Badge variant={STATES[part.state].variant}>{STATES[part.state].label}</Badge>
                  <span className="text-[#746c64]">{part.detail}</span>
                </li>
              ))}
            </ul>
          </Panel>

          <Panel
            title="Pedidos à API"
            subtitle={`${number.format(hits)} pedidos, ${number.format(errors)} com erro. API no ar há ${Math.floor(report.process.uptimeMinutes / 60)} h ${report.process.uptimeMinutes % 60} min, usando ${report.process.memoryMb} de ${report.process.memoryLimitMb} MB.`}
          >
            <Bars
              label={`Pedidos por hora: ${number.format(hits)} no período, ${number.format(errors)} com erro`}
              items={report.hours.map((item) => ({
                key: item.hour,
                value: item.hits,
                alert: item.errors > 0,
                title: `${hour(item.hour)}: ${number.format(item.hits)} pedidos, ${item.errors} com erro, média ${time(item.averageMs)}`,
              }))}
            />
            <p className="mt-3 text-xs text-[#746c64]">Uma barra por hora. Vermelho: houve erro naquela hora.</p>
          </Panel>

          <Panel title="Tempo de resposta das rotas" subtitle="As mais lentas primeiro" flush>
            <TimingTable items={report.routes} first="Rota" empty="Ainda não há medições neste período." />
          </Panel>

          <Panel
            title="Navegação no site"
            subtitle="Medido no aparelho de quem visita. LCP: o conteúdo principal apareceu. CARGA: a página terminou de abrir. TROCA: do toque até a próxima tela. INP: resposta a um toque. TTFB: o servidor começou a responder."
            flush
          >
            <TimingTable items={report.site} first="Medida e página" empty="Ainda não há visitas medidas neste período." />
          </Panel>

          <Panel title="Navegação no app" subtitle="Quanto cada tela demorou para mostrar conteúdo" flush>
            <TimingTable items={report.app} first="Medida e tela" empty="Começa a aparecer quando a próxima versão do app estiver nos aparelhos." />
          </Panel>
        </>
      )}
    </>
  );
}
