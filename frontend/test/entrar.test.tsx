import { render, screen } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { axe } from 'jest-axe';
import { MemoryRouter } from 'react-router-dom';

const login = jest.fn();
jest.mock('../src/lib/auth', () => ({ useAuth: () => ({ login, loginGoogle: jest.fn() }) }));
jest.mock('../src/components/GoogleAuthButton', () => ({ GoogleAuthButton: () => null }));
jest.mock('../src/lib/city', () => ({ useCity: () => ({ city: 'Fortaleza', region: 'CE', country: 'Brasil', latitude: -3.7, longitude: -38.5 }) }));

import { LoginPage } from '../src/pages/Login';

const open = () => render(<MemoryRouter><LoginPage /></MemoryRouter>);

beforeEach(() => login.mockReset());

test('entra com o que a pessoa digitou', async () => {
  login.mockResolvedValue(undefined);
  open();
  await userEvent.type(screen.getByLabelText(/e-mail/i), 'ana@exemplo.test');
  await userEvent.type(screen.getByLabelText('Senha de acesso'), 'segredo1{Enter}');
  expect(login.mock.calls[0].slice(0, 2)).toEqual(['ana@exemplo.test', 'segredo1']);
});

test('recusa aparece na tela', async () => {
  login.mockRejectedValue(new Error('E-mail ou senha inválidos.'));
  open();
  await userEvent.type(screen.getByLabelText(/e-mail/i), 'ana@exemplo.test');
  await userEvent.type(screen.getByLabelText('Senha de acesso'), 'errada1{Enter}');
  expect(await screen.findByRole('alert')).toHaveTextContent('E-mail ou senha inválidos.');
});

test('o olho mostra e esconde a senha', async () => {
  open();
  const password = screen.getByLabelText('Senha de acesso');
  await userEvent.click(screen.getByRole('button', { name: 'Mostrar senha' }));
  expect(password).toHaveAttribute('type', 'text');
  await userEvent.click(screen.getByRole('button', { name: 'Ocultar senha' }));
  expect(password).toHaveAttribute('type', 'password');
});

test('acessibilidade sem falhas', async () => {
  const { container } = open();
  expect(await axe(container)).toHaveNoViolations();
});
