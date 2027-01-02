import type { ReactNode } from 'react';

import { cn } from '@/lib/cn';

export function Panel({ title, subtitle, children, className, flush = false, action }: {
  title?: string;
  subtitle?: string;
  children: ReactNode;
  className?: string;
  flush?: boolean;
  action?: ReactNode;
}) {
  return (
    <section className={cn('mb-6 overflow-hidden rounded-2xl border border-line bg-surface', className)}>
      {title ? (
        <div className={cn('flex flex-wrap items-center justify-between gap-3 px-5 pt-5', flush && 'pb-4')}>
          <div>
            <h2 className="text-lg">{title}</h2>
            {subtitle ? <p className="mt-0.5 text-sm text-muted">{subtitle}</p> : null}
          </div>
          {action ? <div className="shrink-0">{action}</div> : null}
        </div>
      ) : null}
      <div className={flush ? undefined : 'p-5'}>{children}</div>
    </section>
  );
}
