import { fireEvent, render, screen } from '@testing-library/react';

import { Thumb } from '@/components/ui/Thumb';

test('foto fora do ar vira espaco vazio e uma nova foto volta a aparecer', () => {
  const { container, rerender } = render(<Thumb src="https://x.test/a.jpg" />);
  fireEvent.error(container.querySelector('img')!);
  expect(screen.getByRole('img', { name: 'Sem foto' })).toBeInTheDocument();
  rerender(<Thumb src="https://x.test/b.jpg" />);
  expect(container.querySelector('img')).toHaveAttribute('src', 'https://x.test/b.jpg');
});
