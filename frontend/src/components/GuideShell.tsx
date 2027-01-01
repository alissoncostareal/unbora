import type { ReactNode } from 'react';
import { Link, Outlet } from 'react-router-dom';

import './landing.css';
import './page.css';

export function GuideShell() {
  return <main className="lp-w pg"><Outlet /></main>;
}

export function PageHead({ title, lead, children }: { title: string; lead?: ReactNode; children?: ReactNode }) {
  return (
    <header className="pg-head">
      <h1>{title}</h1>
      {lead ? <p className="pg-lead">{lead}</p> : null}
      {children}
    </header>
  );
}

export function GoTo({ to, title, note }: { to: string; title: string; note?: string }) {
  const inside = (
    <>
      <span><b>{title}</b>{note ? <small>{note}</small> : null}</span>
      <svg viewBox="0 0 24 24" aria-hidden><path d="M5 12h14M13 6l6 6-6 6" /></svg>
    </>
  );
  return to.startsWith('http') ? <a className="pg-goto" href={to}>{inside}</a> : <Link className="pg-goto" to={to}>{inside}</Link>;
}
