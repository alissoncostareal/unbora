'use client';

import type { ReactNode } from 'react';

import { getPageTitle } from '@/lib/nav';

export function DashboardHeader({ pathname, menuButton }: { pathname: string; menuButton: ReactNode }) {
  return (
    <header className="sticky top-0 z-20 flex h-16 items-center gap-2 bg-paper px-5 sm:px-8 lg:h-24 lg:px-10">
      {menuButton}
      <h1 className="truncate text-xl lg:text-[2rem]">{getPageTitle(pathname)}</h1>
    </header>
  );
}
