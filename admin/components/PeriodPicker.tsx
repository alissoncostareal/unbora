'use client';

import { cn } from '@/lib/cn';

export function PeriodPicker({ options, value, onChange }: {
  options: { value: number; label: string }[];
  value: number;
  onChange: (value: number) => void;
}) {
  return (
    <div className="inline-flex border border-[#e8e0d7] bg-[#f6f2ec] p-0.5" role="group" aria-label="Período">
      {options.map((option) => (
        <button
          key={option.value}
          type="button"
          aria-pressed={option.value === value}
          onClick={() => onChange(option.value)}
          className={cn('px-3 py-1.5 text-xs font-semibold', option.value === value ? 'bg-white text-[#1c1917]' : 'text-[#746c64] hover:text-[#1c1917]')}
        >
          {option.label}
        </button>
      ))}
    </div>
  );
}
