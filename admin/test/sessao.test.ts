import { AUTH_SESSION_KEY, clearAdminSession, getClientSession, getClientToken, setAdminSession } from '@/lib/auth';

const user = { id: '1', name: 'Ana', email: 'ana@exemplo.test', role: 'admin' as const };

test('sessao entra e sai por inteiro', () => {
  setAdminSession({ token: 'a.b=c', user });
  expect(getClientToken()).toBe('a.b=c');
  expect(getClientSession()).toEqual(user);
  clearAdminSession();
  expect(getClientToken()).toBeNull();
  expect(getClientSession()).toBeNull();
});

test('sessao estragada conta como fora', () => {
  localStorage.setItem(AUTH_SESSION_KEY, '{quebrado');
  expect(getClientSession()).toBeNull();
});
