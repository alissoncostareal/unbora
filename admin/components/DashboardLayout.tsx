'use client';

import Link from 'next/link';
import { usePathname, useRouter } from 'next/navigation';
import { useEffect, useRef, useState } from 'react';

import { Brand } from '@/components/Brand';
import { DashboardHeader } from '@/components/DashboardHeader';
import { NavIcon } from '@/components/NavIcon';
import { getPendingEventsCount } from '@/lib/api';
import { clearAdminSession, getClientSession, ROLE_LABELS, type AdminSession } from '@/lib/auth';
import { cn } from '@/lib/cn';
import { DASHBOARD_NAV_SECTIONS, isNavItemActive, type DashboardNavItem } from '@/lib/nav';
import { can, canSeeNavItem } from '@/lib/permissions';

function NavLink({ item, isActive, badge }: { item: DashboardNavItem; isActive: boolean; badge?: number }) {
  return (
    <Link
      href={item.href}
      aria-current={isActive ? 'page' : undefined}
      className={cn('flex min-h-10 items-center gap-3 rounded-lg px-3 font-medium transition-colors', isActive ? 'bg-raised text-ink' : 'text-muted hover:bg-raised/60 hover:text-ink')}
    >
      <NavIcon name={item.icon} active={isActive} />
      <span className="flex-1 truncate">{item.label}</span>
      {badge ? <span className="rounded-md bg-ink px-1.5 text-sm font-bold text-paper tabular-nums">{badge > 99 ? '99+' : badge}</span> : null}
    </Link>
  );
}

function itemBadge(item: DashboardNavItem, pendingEvents: number): number | undefined {
  if (item.badgeKey === 'pendingEvents' && pendingEvents > 0) return pendingEvents;
  return undefined;
}

export function DashboardLayout({ children }: { children: React.ReactNode }) {
  const pathname = usePathname();
  const router = useRouter();
  const [session, setSession] = useState<AdminSession | null>(null);
  const [pendingEvents, setPendingEvents] = useState(0);
  const drawer = useRef<HTMLDialogElement>(null);

  useEffect(() => drawer.current?.close(), [pathname]);

  useEffect(() => {
    setSession(getClientSession());
  }, []);

  useEffect(() => {
    const role = getClientSession()?.role;
    if (!can(role, 'manageEvents') && !can(role, 'viewUsers')) return;
    getPendingEventsCount()
      .then((data) => setPendingEvents(data.count ?? 0))
      .catch(() => setPendingEvents(0));
  }, [pathname]);

  function logout() {
    clearAdminSession();
    router.replace('/login');
  }

  const visibleSections = DASHBOARD_NAV_SECTIONS.map((section) => ({
    ...section,
    items: section.items.filter((item) =>
      canSeeNavItem(session?.role, item.permission, item.readFor),
    ),
  })).filter((section) => section.items.length > 0);

  const menu = (
    <>
      <nav aria-label="Principal" className="min-h-0 flex-1 space-y-4 overflow-y-auto px-3 py-3 [scrollbar-width:none] [&::-webkit-scrollbar]:hidden">
        {visibleSections.map((section) => (
          <div key={section.title}>
            <p className="mb-1.5 px-3 text-sm text-muted">{section.title}</p>
            <ul className="space-y-0.5">
              {section.items.map((item) => (
                <li key={item.href}><NavLink item={item} isActive={isNavItemActive(pathname, item.href)} badge={itemBadge(item, pendingEvents)} /></li>
              ))}
            </ul>
          </div>
        ))}
      </nav>
      <div className="flex shrink-0 items-center justify-between gap-3 border-t border-line px-5 py-4">
        {session ? (
          <div className="min-w-0">
            <p className="truncate font-semibold">{session.name}</p>
            <p className="truncate text-sm text-muted">{ROLE_LABELS[session.role]}</p>
          </div>
        ) : null}
        <button type="button" onClick={logout} className="link shrink-0">Sair</button>
      </div>
    </>
  );

  return (
    <div className="min-h-screen">
      <aside className="fixed inset-y-0 left-0 z-30 flex w-60 flex-col border-r border-line max-lg:hidden">
        <Brand className="px-6 pt-6 pb-2" />
        {menu}
      </aside>

      <div className="flex min-w-0 flex-col lg:ml-60">
        <DashboardHeader
          pathname={pathname}
          menuButton={
            <button type="button" aria-label="Abrir o menu" onClick={() => drawer.current?.showModal()} className="-ml-2 grid size-11 place-items-center rounded-lg hover:bg-raised lg:hidden">
              <svg className="size-6" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2" strokeLinecap="round" aria-hidden><path d="M4 7h16M4 12h16M4 17h16" /></svg>
            </button>
          }
        />
        <main className="w-full max-w-[1400px] flex-1 px-5 pt-2 pb-16 sm:px-8 lg:px-10">{children}</main>
      </div>

      <dialog
        ref={drawer}
        aria-label="Menu"
        onClick={(event) => {
          if (event.target === event.currentTarget) event.currentTarget.close();
        }}
        className="m-0 h-dvh max-h-none w-72 max-w-[85vw] border-r border-line bg-paper open:flex open:flex-col"
      >
        <div className="flex items-center justify-between pr-3">
          <Brand className="px-5 py-5" />
          <button type="button" aria-label="Fechar o menu" onClick={() => drawer.current?.close()} className="grid size-11 place-items-center rounded-lg text-muted hover:text-ink">
            <svg className="size-5" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2" strokeLinecap="round" aria-hidden><path d="M6 6l12 12M18 6L6 18" /></svg>
          </button>
        </div>
        {menu}
      </dialog>
    </div>
  );
}
