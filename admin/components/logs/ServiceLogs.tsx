'use client';

import { useCallback, useState } from 'react';

import { Alert } from '@/components/ui/Alert';
import { Badge } from '@/components/ui/Badge';
import { CheckboxField } from '@/components/ui/Field';
import { Panel } from '@/components/ui/Panel';
import { getServiceLog, getServices, type RunningService } from '@/lib/api';

import { useLive } from './useLive';

const NAMES: Record<string, string> = {
  'unbora-backend': 'API',
  'unbora-web': 'Site',
  'unbora-admin': 'Painel',
  'unbora-business': 'Lojista',
  'unbora-catalog': 'Catálogo de lugares',
  postgres: 'Banco de dados',
  rabbitmq: 'Fila de e-mails',
  ollama: 'Busca por semelhança',
};
const REFRESH_MS = 10_000;

const nameOf = (service: RunningService) => NAMES[service.name] ?? service.name;

function Tail({ service }: { service: RunningService }) {
  const [previous, setPrevious] = useState(false);
  const [lines, setLines] = useState<string[] | null>(null);
  const [error, setError] = useState<string | null>(null);
  const load = useCallback(() => getServiceLog(service.pod, previous).then(
    (found) => {
      setLines(found);
      setError(null);
    },
    (err: unknown) => setError(err instanceof Error ? err.message : 'Não foi possível ler este serviço.'),
  ), [service.pod, previous]);
  useLive(load, REFRESH_MS);

  return (
    <Panel
      title={nameOf(service)}
      subtitle="Últimas 300 linhas, a mais nova em cima. Atualiza a cada 10 segundos."
      action={service.restarts > 0 ? <CheckboxField label="Antes do último reinício" checked={previous} onChange={setPrevious} /> : undefined}
    >
      {error ? <Alert>{error}</Alert> : null}
      {lines ? (
        <pre tabIndex={0} aria-label={`Log de ${nameOf(service)}`} className="max-h-[32rem] overflow-auto text-xs leading-relaxed break-words whitespace-pre-wrap text-ink">
          {lines.length === 0 ? 'Este serviço ainda não escreveu nada.' : [...lines].reverse().join('\n')}
        </pre>
      ) : error ? null : <p className="text-sm text-muted">Carregando...</p>}
    </Panel>
  );
}

export function ServiceLogs() {
  const [found, setFound] = useState<{ available: boolean; services: RunningService[] } | null>(null);
  const [chosen, setChosen] = useState<string | null>(null);
  const [error, setError] = useState<string | null>(null);
  const load = useCallback(() => getServices().then(
    (answer) => {
      setFound(answer);
      setError(null);
    },
    (err: unknown) => setError(err instanceof Error ? err.message : 'Não foi possível ler os serviços.'),
  ), []);
  useLive(load, REFRESH_MS);

  const service = found?.services.find((one) => one.pod === chosen);

  return (
    <>
      {error ? <Alert>{error}</Alert> : null}
      {!found ? (error ? null : <p className="text-sm text-muted">Carregando...</p>) : !found.available ? (
        <p className="text-sm text-muted">Só funciona no servidor: aqui a API não roda dentro do Kubernetes.</p>
      ) : (
        <Panel title="Serviços no ar" subtitle="Escolha um para ler o log" flush>
          <ul>
            {found.services.map((one) => (
              <li key={one.pod} className="border-b border-line last:border-0">
                <button type="button" aria-pressed={one.pod === chosen} onClick={() => setChosen(one.pod)} className={`flex w-full flex-wrap items-center gap-x-4 gap-y-1 px-5 py-3 text-left text-sm ${one.pod === chosen ? 'bg-raised' : ''}`}>
                  <span className="w-44 font-semibold text-ink">{nameOf(one)}</span>
                  <Badge variant={one.ready ? 'active' : 'danger'}>{one.ready ? 'No ar' : 'Fora do ar'}</Badge>
                  <span className="text-muted tabular-nums">
                    {[
                      one.cpuMilli == null ? null : `CPU ${(one.cpuMilli / 10).toLocaleString('pt-BR')}% de um núcleo`,
                      one.memoryMb == null ? null : `${one.memoryMb} MB`,
                      one.restarts === 1 ? '1 reinício' : `${one.restarts} reinícios`,
                      one.lastProblem,
                    ].filter(Boolean).join(' · ')}
                  </span>
                </button>
              </li>
            ))}
          </ul>
        </Panel>
      )}
      {service ? <Tail key={service.pod} service={service} /> : null}
    </>
  );
}
