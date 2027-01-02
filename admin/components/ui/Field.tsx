import type { ReactNode } from 'react';

import { cn } from '@/lib/cn';

export const inputClassName = 'field';
export const textareaClassName = 'field resize-y';

export function Field({ label, hint, children, className }: { label: string; hint?: string; children: ReactNode; className?: string }) {
  return (
    <label className={cn('grid content-start gap-1.5', className)}>
      <span className="font-medium">{label}</span>
      {children}
      {hint ? <span className="text-sm text-muted">{hint}</span> : null}
    </label>
  );
}

export function CheckboxField({ label, checked, onChange }: { label: string; checked: boolean; onChange: (checked: boolean) => void }) {
  return (
    <label className="flex min-h-10 cursor-pointer items-center gap-2.5 font-medium select-none">
      <input type="checkbox" checked={checked} onChange={(event) => onChange(event.target.checked)} className="size-[18px] accent-ink" />
      {label}
    </label>
  );
}
