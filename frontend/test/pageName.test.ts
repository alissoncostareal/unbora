import assert from 'node:assert/strict';
import { test } from 'node:test';

import { pageName } from '../src/lib/pageName.ts';

test('a medicao nunca leva id nem codigo do endereco', () => {
  assert.equal(pageName('/'), '/');
  assert.equal(pageName('/home/'), '/home');
  assert.equal(pageName('/results/abc-123'), '/results');
  assert.equal(pageName('/s/abc-123'), '/results');
  assert.equal(pageName('/qualquer/maria@exemplo.test'), '/outra');
});
