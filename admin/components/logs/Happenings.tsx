'use client';

import { useCallback, useEffect, useRef, useState } from 'react';

import { Alert } from '@/components/ui/Alert';
import { CheckboxField, inputClassName } from '@/components/ui/Field';
import { Panel } from '@/components/ui/Panel';
import { Segment } from '@/components/ui/Segment';
import { getLogs, type LogFilter, type LogLine } from '@/lib/api';

import { useLive } from './useLive';

const TABS = [
  { value: 'ALL', label: 'Tudo' },
  { value: 'PROBLEM', label: 'Problemas' },
  { value: 'REQUEST', label: 'Pedidos' },
  { value: 'PERSON', label: 'Pessoas' },
  { value: 'TEAM', label: 'Equipe' },
  { value: 'SYSTEM', label: 'API' },
  { value: 'SERVICE', label: 'Outros serviços' },
] as const;
type Tab = (typeof TABS)[number]['value'];

const KINDS = { SYSTEM: 'API', REQUEST: 'Pedido', PERSON: 'Pessoa', TEAM: 'Equipe', SERVICE: 'Serviço' } as const;
const LEVELS = { INFO: 'text-muted', WARN: 'text-ink', ERROR: 'text-danger' } as const;
const PAGE = 100;
const REFRESH_MS = 5000;

function filterOf(tab: Tab, text: string, request: string): LogFilter {
  if (request) return { request };
  if (tab === 'PROBLEM') return { level: 'WARN', text };
  return tab === 'ALL' ? { text } : { kind: tab, text };
}

function when(iso: string): string {
  return new Date(iso).toLocaleString('pt-BR', { day: '2-digit', month: '2-digit', hour: '2-digit', minute: '2-digit', second: '2-digit' });
}

function Row({ line, onRequest }: { line: LogLine; onRequest: (id: string) => void }) {
  const [open, setOpen] = useState(false);
  const facts = [
    line.status ? `HTTP ${line.status}` : null,
    line.ms == null ? null : `${line.ms} ms`,
    line.source,
  ].filter(Boolean).join(' · ');
  return (
    <li className="border-b border-line last:border-0">
      <button type="button" aria-expanded={open} onClick={() => setOpen(!open)} className="grid w-full gap-x-4 gap-y-0.5 px-5 py-2.5 text-left text-sm sm:grid-cols-[8.5rem_4.5rem_1fr_auto]">
        <time dateTime={line.at} className="text-muted tabular-nums">{when(line.at)}</time>
        <span className="text-muted">{KINDS[line.kind]}</span>
        <span className={`min-w-0 break-words ${line.level === 'ERROR' ? 'font-semibold text-danger' : 'text-ink'} ${open ? '' : 'line-clamp-2'}`}>{line.message}</span>
        <span className={`tabular-nums ${LEVELS[line.level]}`}>{facts}</span>
      </button>
      {open ? (
        <div className="grid gap-2 px-5 pb-4 text-sm text-muted">
          {line.actor ? <p className="break-all">Quem: {line.actor}</p> : null}
          {line.detail ? <pre className="max-h-96 overflow-auto rounded-lg bg-raised p-3 text-xs break-words whitespace-pre-wrap text-ink">{line.detail}</pre> : null}
          {line.request ? (
            <button type="button" onClick={() => onRequest(line.request!)} className="justify-self-start font-semibold text-ink underline underline-offset-4">
              Ver tudo do pedido {line.request}
            </button>
          ) : null}
          {!line.actor && !line.detail && !line.request ? <p>Sem mais detalhes.</p> : null}
        </div>
      ) : null}
    </li>
  );
}

export function Happenings() {
  const [tab, setTab] = useState<Tab>('ALL');
  const [typed, setTyped] = useState('');
  const [text, setText] = useState('');
  const [request, setRequest] = useState('');
  const [live, setLive] = useState(true);
  const [lines, setLines] = useState<LogLine[] | null>(null);
  const [more, setMore] = useState(false);
  const [error, setError] = useState<string | null>(null);
  // resposta de um filtro antigo que chega atrasada nao pode cobrir a do filtro atual
  const asked = useRef(0);

  useEffect(() => {
    const timer = setTimeout(() => setText(typed.trim()), 400);
    return () => clearTimeout(timer);
  }, [typed]);

  const fail = (err: unknown) => setError(err instanceof Error ? err.message : 'Não foi possível ler os registros.');

  const load = useCallback(async () => {
    const turn = ++asked.current;
    try {
      const found = await getLogs(filterOf(tab, text, request));
      if (turn !== asked.current) return;
      setLines(found);
      setMore(found.length === PAGE);
      setError(null);
    } catch (err) {
      if (turn === asked.current) fail(err);
    }
  }, [tab, text, request]);
  useLive(load, REFRESH_MS, live);

  async function older() {
    const last = lines?.at(-1);
    if (!lines || !last) return;
    // ler o passado pausa a atualizacao: ela voltaria a lista para o comeco
    setLive(false);
    const turn = ++asked.current;
    try {
      const found = await getLogs({ ...filterOf(tab, text, request), before: last.id });
      if (turn !== asked.current) return;
      setLines([...lines, ...found]);
      setMore(found.length === PAGE);
    } catch (err) {
      fail(err);
    }
  }

  return (
    <>
      <div className="mb-4 flex flex-wrap items-center gap-x-4 gap-y-3">
        {request ? (
          <button type="button" onClick={() => setRequest('')} className="min-h-10 font-semibold text-ink underline underline-offset-4">
            Voltar para todos os registros
          </button>
        ) : (
          <>
            <Segment label="Tipo de registro" options={TABS} value={tab} onChange={setTab} />
            <input type="search" aria-label="Buscar nos registros" placeholder="Rota, pessoa, erro..." value={typed} onChange={(event) => setTyped(event.target.value)} className={`${inputClassName} max-w-72`} />
          </>
        )}
        <CheckboxField label="Ao vivo" checked={live} onChange={setLive} />
      </div>
      {error ? <Alert>{error}</Alert> : null}
      <Panel flush>
        {!lines ? (
          <p className="p-6 text-sm text-muted">{error ? 'Sem dados.' : 'Carregando...'}</p>
        ) : lines.length === 0 ? (
          <p className="p-6 text-sm text-muted">Nenhum registro com esse filtro.</p>
        ) : (
          <ul>{lines.map((line) => <Row key={line.id} line={line} onRequest={setRequest} />)}</ul>
        )}
        {more ? (
          <button type="button" onClick={() => void older()} className="w-full border-t border-line py-3 text-sm font-semibold text-ink">Mostrar mais antigos</button>
        ) : null}
      </Panel>
    </>
  );
}
