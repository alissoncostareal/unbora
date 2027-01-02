import { isValidCnpj, maskCnpj } from '@/lib/cnpj';

test.each(['11.222.333/0001-81', '11222333000181'])('aceita %s', (cnpj) => expect(isValidCnpj(cnpj)).toBe(true));

test.each(['11.222.333/0001-82', '11.222.333/0001-91', '00000000000000', '123', ''])('recusa "%s"', (cnpj) => expect(isValidCnpj(cnpj)).toBe(false));

test('mascara acompanha quem digita e corta o excesso', () => {
  expect(maskCnpj('112')).toBe('11.2');
  expect(maskCnpj('11222333000181999')).toBe('11.222.333/0001-81');
});
