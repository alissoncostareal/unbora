import type { NavIconName } from '@/lib/nav-icons';

export type NavPermission =
  | 'viewDashboard'
  | 'viewUsers'
  | 'manageEvents'
  | 'viewLocations'
  | 'managePortalUsers';

export interface DashboardNavItem {
  href: string;
  label: string;
  icon: NavIconName;
  permission: NavPermission;
  readFor?: NavPermission;
  description?: string;
  /** Show pending-events badge when href is /events */
  badgeKey?: 'pendingEvents';
}

export interface NavSection {
  title: string;
  items: DashboardNavItem[];
}

export const DASHBOARD_NAV_SECTIONS: NavSection[] = [
  {
    title: 'Visão Geral',
    items: [
      {
        href: '/',
        label: 'Dashboard',
        icon: 'dashboard',
        permission: 'viewDashboard',
        description: 'Resumo da plataforma e métricas',
      },
      {
        href: '/usage',
        label: 'Uso',
        icon: 'chart',
        permission: 'manageEvents',
        description: 'O que as pessoas fazem no app e no site',
      },
      {
        href: '/system',
        label: 'Sistema',
        icon: 'pulse',
        permission: 'manageEvents',
        description: 'Saúde dos serviços e tempo de resposta',
      },
    ],
  },
  {
    title: 'Conteúdo & Curadoria',
    items: [
      {
        href: '/guide',
        label: 'Formulário',
        icon: 'form',
        permission: 'manageEvents',
        description: 'Perguntas e etapas que o usuário vê no site',
      },
      {
        href: '/ban-list',
        label: 'Ban List',
        icon: 'ban',
        permission: 'manageEvents',
        description: 'Lugares bloqueados das recomendações e busca',
      },
      {
        href: '/photos',
        label: 'Fotos',
        icon: 'photo',
        permission: 'manageEvents',
        description: 'Aprovação das fotos de lugares enviadas pelo site',
      },
      {
        href: '/notifications',
        label: 'Notificações',
        icon: 'bell',
        permission: 'manageEvents',
        description: 'Transmissão de avisos para as cidades',
      },
      {
        href: '/events',
        label: 'Eventos',
        icon: 'calendar',
        permission: 'manageEvents',
        readFor: 'viewUsers',
        description: 'Moderação e aprovação de eventos da comunidade',
        badgeKey: 'pendingEvents',
      },
      {
        href: '/carousels',
        label: 'Destaques',
        icon: 'star',
        permission: 'manageEvents',
        readFor: 'viewUsers',
        description: 'Carousels do app segmentados por região',
      },
      {
        href: '/sponsored',
        label: 'Patrocinados',
        icon: 'sparkles',
        permission: 'manageEvents',
        readFor: 'viewUsers',
        description: 'Slot de ouro, benefícios exclusivos e destaques',
      },
      {
        href: '/depoimentos',
        label: 'Depoimentos',
        icon: 'quote',
        permission: 'manageEvents',
        readFor: 'viewUsers',
        description: 'Textos e depoimentos da página inicial',
      },
    ],
  },
  {
    title: 'Usuários & Acessos',
    items: [
      {
        href: '/users',
        label: 'Cadastrados',
        icon: 'users',
        permission: 'viewUsers',
        description: 'Usuários cadastrados e métricas de atividade',
      },
      {
        href: '/team',
        label: 'Equipe',
        icon: 'shield',
        permission: 'managePortalUsers',
        description: 'Administradores e consultores do portal',
      },
    ],
  },
  {
    title: 'Localidades',
    items: [
      {
        href: '/locations',
        label: 'Regiões & Cidades',
        icon: 'map',
        permission: 'viewLocations',
        description: 'Catálogo de localidades atendidas',
      },
    ],
  },
];

export const DASHBOARD_NAV = DASHBOARD_NAV_SECTIONS.flatMap((section) => section.items);

/** Flat sidebar nav (same order as sections) */
export const SIDEBAR_NAV: DashboardNavItem[] = DASHBOARD_NAV;

export const PAGE_TITLES: Record<string, string> = {
  '/': 'Dashboard',
  '/usage': 'Uso do App e do Site',
  '/system': 'Saúde do Sistema',
  '/guide': 'Formulário do Guia',
  '/formulario': 'Formulário do Guia',
  '/ban-list': 'Ban List de Lugares',
  '/lista-negra': 'Ban List de Lugares',
  '/bans': 'Ban List de Lugares',
  '/photos': 'Fotos dos Lugares',
  '/notifications': 'Notificações & Avisos',
  '/notificacoes': 'Notificações & Avisos',
  '/events': 'Moderação de Eventos',
  '/carousels': 'Destaques do App',
  '/destaques': 'Destaques do App',
  '/sponsored': 'Locais Patrocinados',
  '/patrocinados': 'Locais Patrocinados',
  '/depoimentos': 'Depoimentos da Página Inicial',
  '/users': 'Usuários Cadastrados',
  '/team': 'Equipe do Portal',
  '/locations': 'Regiões e Cidades',
};

export function getPageTitle(pathname: string): string {
  if (PAGE_TITLES[pathname]) return PAGE_TITLES[pathname];
  const match = Object.entries(PAGE_TITLES)
    .filter(([path]) => path !== '/')
    .sort(([a], [b]) => b.length - a.length)
    .find(([path]) => pathname.startsWith(path));
  return match?.[1] ?? 'Portal Admin';
}

export function isNavItemActive(pathname: string, href: string): boolean {
  if (href === '/') return pathname === '/';
  return pathname === href || pathname.startsWith(`${href}/`);
}
