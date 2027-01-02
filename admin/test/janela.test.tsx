import { fireEvent, render, screen } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { axe } from 'jest-axe';

import { Modal } from '@/components/ui/Modal';
import { Segment } from '@/components/ui/Segment';

test('janela tem nome, fecha no botao e no Esc', async () => {
  const onClose = jest.fn();
  const { container } = render(<Modal title="Excluir evento" onClose={onClose}>Texto</Modal>);
  const dialog = screen.getByRole('dialog', { name: 'Excluir evento' });
  await userEvent.click(screen.getByRole('button', { name: 'Fechar' }));
  fireEvent(dialog, new Event('cancel', { cancelable: true }));
  expect(onClose).toHaveBeenCalledTimes(2);
  expect(await axe(container)).toHaveNoViolations();
});

test('janela ocupada nao fecha no meio do envio', () => {
  const onClose = jest.fn();
  render(<Modal title="Salvar" onClose={onClose} busy>Texto</Modal>);
  fireEvent(screen.getByRole('dialog'), new Event('cancel', { cancelable: true }));
  fireEvent.mouseDown(screen.getByRole('dialog'));
  expect(onClose).not.toHaveBeenCalled();
});

test('segmento marca a opcao escolhida', async () => {
  const onChange = jest.fn();
  render(<Segment label="Periodo" value={7} onChange={onChange} options={[{ value: 7, label: '7 dias' }, { value: 30, label: '30 dias' }]} />);
  expect(screen.getByRole('button', { name: '7 dias' })).toHaveAttribute('aria-pressed', 'true');
  await userEvent.click(screen.getByRole('button', { name: '30 dias' }));
  expect(onChange).toHaveBeenCalledWith(30);
});
