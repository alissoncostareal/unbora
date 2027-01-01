import type { ButtonHTMLAttributes, ReactNode } from 'react';

import { cn } from '@/lib/cn';

type ButtonVariant = 'primary' | 'danger' | 'outline' | 'ghost';

const solid = 'bg-ink text-paper hover:bg-white';
const variants: Record<ButtonVariant, string> = {
  primary: solid,
  danger: 'border-danger/50 text-danger hover:border-danger',
  outline: 'border-edge text-ink hover:border-ink',
  ghost: 'text-muted hover:bg-raised hover:text-ink',
};

export function Button({
  children,
  variant = 'primary',
  className,
  ...props
}: ButtonHTMLAttributes<HTMLButtonElement> & { children: ReactNode; variant?: ButtonVariant }) {
  return (
    <button type="button" className={cn('btn', variants[variant], className)} {...props}>
      {children}
    </button>
  );
}
