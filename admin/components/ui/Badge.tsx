import type { ReactNode } from 'react';

import { cn } from '@/lib/cn';

type BadgeVariant = 'guest' | 'registered' | 'active' | 'inactive' | 'pending' | 'danger' | 'neutral';

const variants: Record<BadgeVariant, string> = {
  active: 'text-open',
  pending: 'bg-raised px-2 text-ink',
  registered: 'text-ink',
  neutral: 'text-ink',
  danger: 'text-danger',
  guest: 'text-muted',
  inactive: 'text-muted',
};

/** Situacao de uma linha. So o que pede acao ganha fundo; o resto e texto. */
export function Badge({ children, variant = 'neutral', className }: { children: ReactNode; variant?: BadgeVariant; className?: string }) {
  return <span className={cn('inline-flex items-center rounded-md py-0.5 text-sm font-medium whitespace-nowrap', variants[variant], className)}>{children}</span>;
}
