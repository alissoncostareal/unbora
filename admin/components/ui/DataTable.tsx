import type { ReactNode } from 'react';

import { cn } from '@/lib/cn';

type Cell = { children: ReactNode; className?: string };

export function DataTable({ children, className }: Cell) {
  return (
    <div className={cn('relative overflow-x-auto', className)}>
      <table className="w-full border-collapse text-left">{children}</table>
    </div>
  );
}

export function DataTableHead({ children }: { children: ReactNode }) {
  return <thead><tr className="border-b border-line">{children}</tr></thead>;
}

export function DataTableHeaderCell({ children, className }: Cell) {
  return <th scope="col" className={cn('px-4 py-3 text-sm first:pl-5 last:pr-5 font-medium whitespace-nowrap text-muted', className)}>{children}</th>;
}

export function DataTableRow({ children, className }: Cell) {
  return <tr className={cn('border-b border-line transition-colors last:border-0 hover:bg-raised/50', className)}>{children}</tr>;
}

export function DataTableCell({ children, className, colSpan }: Cell & { colSpan?: number }) {
  return <td colSpan={colSpan} className={cn('px-4 py-3.5 align-middle first:pl-5 last:pr-5', className)}>{children}</td>;
}

export function DataTableEmpty({ children, colSpan }: { children: ReactNode; colSpan: number }) {
  return <tr><td colSpan={colSpan} className="px-5 py-12 text-center text-muted">{children}</td></tr>;
}

export function DataTableLoading({ children }: { children: ReactNode }) {
  return <p role="status" className="px-5 py-10 text-center text-muted">{children}</p>;
}
