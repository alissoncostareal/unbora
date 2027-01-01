import assert from 'node:assert/strict';
import { test } from 'node:test';

import { closingLabel, openUntil } from '../src/lib/openingHours.ts';

// 26/12/2026 e um sabado.
const at = (day, hour, minute = 0) => new Date(2026, 11, day, hour, minute);

test('aberto no intervalo do dia', () => {
  assert.equal(openUntil('Tu-Su 15:00-22:00', at(26, 16)), 1320);
  assert.equal(openUntil('Tu-Su 15:00-22:00', at(26, 23)), null);
});

test('virada da meia-noite conta para a madrugada seguinte', () => {
  assert.equal(openUntil('Fr-Sa 18:00-02:00', at(26, 23)), 1560);
  assert.equal(openUntil('Fr-Sa 18:00-02:00', at(27, 1)), 120);
});

test('24/7, off e lista de dias', () => {
  assert.equal(openUntil('24/7', at(26, 3)), 1440);
  assert.equal(openUntil('Mo-Su 10:00-20:00; Sa off', at(26, 12)), null);
  assert.equal(openUntil('Mo,Th-Sa 18:00-24:00', at(26, 19)), 1440);
  assert.equal(openUntil('Sa-Su,PH 13:00-18:00', at(26, 17)), 1080);
});

test('formato desconhecido nao afirma que esta aberto', () => {
  assert.equal(openUntil('Jan-Mar Mo 10:00-12:00', at(26, 11)), null);
  assert.equal(openUntil('sunrise-sunset', at(26, 11)), null);
  assert.equal(openUntil(null, at(26, 11)), null);
});

test('rotulo do fechamento', () => {
  assert.equal(closingLabel(1560), 'até 02h');
  assert.equal(closingLabel(1350), 'até 22h30');
});
