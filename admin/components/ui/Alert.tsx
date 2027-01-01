import type { ReactNode } from 'react';

import { cn } from '@/lib/cn';

type AlertVariant = 'error' | 'info' | 'warning' | 'success';

const variants: Record<AlertVariant, string> = {
  error: 'border-danger/50 text-danger',
  info: 'border-line text-ink',
  warning: 'border-edge text-ink',
  success: 'border-open/50 text-open',
};

export function Alert({ children, variant = 'error', className }: { children: ReactNode; variant?: AlertVariant; className?: string }) {
  return (
    <div role={variant === 'error' ? 'alert' : 'status'} className={cn('mb-6 rounded-xl border bg-surface px-4 py-3', variants[variant], className)}>
      {children}
    </div>
  );
}
