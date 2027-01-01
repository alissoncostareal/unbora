import type { ReactNode } from 'react';

/** O titulo da tela ja esta no topo; aqui ficam a explicacao e a acao principal. */
export function PageHeader({ title, description, action }: { title?: string; description: string; action?: ReactNode }) {
  return (
    <div className="mb-7 flex flex-col gap-4 sm:flex-row sm:items-center sm:justify-between">
      <div>
        {title ? <h2 className="mb-1 text-xl">{title}</h2> : null}
        <p className="max-w-[65ch] text-muted">{description}</p>
      </div>
      {action ? <div className="shrink-0">{action}</div> : null}
    </div>
  );
}
