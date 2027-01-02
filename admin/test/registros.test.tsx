import { render, screen } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { axe } from 'jest-axe';

import { Happenings } from '@/components/logs/Happenings';
import { getLogs, type LogLine } from '@/lib/api';
import { DASHBOARD_NAV } from '@/lib/nav';
import { canSeeNavItem } from '@/lib/permissions';

jest.mock('@/lib/api', () => ({ getLogs: jest.fn() }));
const api = jest.mocked(getLogs);

const line = (id: number, extra: Partial<LogLine> = {}): LogLine => ({
  id, at: '2027-01-01T12:00:00Z', kind: 'REQUEST', level: 'INFO', message: `GET /rota-${id}`, status: 200, ms: 12, request: 'abc12345', ...extra,
});

beforeEach(() => api.mockReset());

test('so o super admin ve os registros', () => {
  const item = DASHBOARD_NAV.find((one) => one.href === '/logs')!;
  expect(canSeeNavItem('superadmin', item.permission, item.readFor)).toBe(true);
  expect(canSeeNavItem('admin', item.permission, item.readFor)).toBe(false);
});

test('abre a linha, mostra o erro e segue o pedido', async () => {
  api.mockResolvedValue([line(2, { level: 'ERROR', status: 500, detail: 'NullPointerException' })]);
  const { container } = render(<Happenings />);
  await userEvent.click(await screen.findByRole('button', { name: /GET \/rota-2/ }));
  expect(screen.getByText('NullPointerException')).toBeInTheDocument();
  expect(await axe(container)).toHaveNoViolations();
  await userEvent.click(screen.getByRole('button', { name: 'Ver tudo do pedido abc12345' }));
  expect(api).toHaveBeenLastCalledWith({ request: 'abc12345' });
});

test('filtro de problemas pede avisos e erros', async () => {
  api.mockResolvedValue([]);
  render(<Happenings />);
  await userEvent.click(await screen.findByRole('button', { name: 'Problemas' }));
  expect(api).toHaveBeenLastCalledWith({ level: 'WARN', text: '' });
  expect(await screen.findByText('Nenhum registro com esse filtro.')).toBeInTheDocument();
});

test('mostrar mais antigos soma na lista e pausa o ao vivo', async () => {
  api.mockResolvedValueOnce(Array.from({ length: 100 }, (_, n) => line(200 - n)));
  render(<Happenings />);
  api.mockResolvedValue([line(5)]);
  await userEvent.click(await screen.findByRole('button', { name: 'Mostrar mais antigos' }));
  expect(api).toHaveBeenLastCalledWith({ text: '', before: 101 });
  expect(await screen.findByText('GET /rota-5')).toBeInTheDocument();
  expect(screen.getByText('GET /rota-200')).toBeInTheDocument();
  expect(screen.getByRole('checkbox', { name: 'Ao vivo' })).not.toBeChecked();
});
