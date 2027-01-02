import { DASHBOARD_NAV, getPageTitle, isNavItemActive } from '@/lib/nav';
import { can, canSeeNavItem, isReadOnly } from '@/lib/permissions';

const visible = (role?: 'superadmin' | 'admin' | 'consultor') =>
  DASHBOARD_NAV.filter((item) => canSeeNavItem(role, item.permission, item.readFor)).map((item) => item.href);

test('so o super admin mexe na equipe', () => {
  expect(visible('superadmin')).toContain('/team');
  expect(visible('admin')).not.toContain('/team');
  expect(visible('consultor')).not.toContain('/team');
});

test('consultor le, mas nao altera', () => {
  expect(isReadOnly('consultor')).toBe(true);
  expect(can('consultor', 'manageEvents')).toBe(false);
  expect(visible('consultor')).toEqual(expect.arrayContaining(['/', '/events', '/users', '/locations']));
  expect(visible('consultor')).not.toContain('/photos');
});

test('sem sessao nao aparece nada', () => expect(visible(undefined)).toEqual([]));

test('inicio so fica marcado na propria pagina', () => {
  expect(isNavItemActive('/users', '/')).toBe(false);
  expect(isNavItemActive('/users/1', '/users')).toBe(true);
});

test('toda pagina do menu tem titulo', () => {
  for (const { href } of DASHBOARD_NAV) expect(getPageTitle(href)).not.toBe('Portal Admin');
});
