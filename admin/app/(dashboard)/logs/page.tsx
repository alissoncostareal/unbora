'use client';

import { useState } from 'react';

import { Happenings } from '@/components/logs/Happenings';
import { ServiceLogs } from '@/components/logs/ServiceLogs';
import { PageHeader } from '@/components/PageHeader';
import { Segment } from '@/components/ui/Segment';

const VIEWS = [
  { value: 'events', label: 'Acontecimentos' },
  { value: 'services', label: 'Serviços' },
] as const;

export default function LogsPage() {
  const [view, setView] = useState<(typeof VIEWS)[number]['value']>('events');
  return (
    <>
      <PageHeader
        description={view === 'events'
          ? 'Pedidos, erros, contas e ações da equipe. Guardado por 14 dias; ações da equipe, por 180.'
          : 'O que cada serviço do Unbora escreve no servidor, com uso de CPU e memória.'}
        action={<Segment label="O que ver" options={VIEWS} value={view} onChange={setView} />}
      />
      {view === 'events' ? <Happenings /> : <ServiceLogs />}
    </>
  );
}
