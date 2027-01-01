import assert from 'node:assert/strict';
import { test } from 'node:test';

import { needsLatinNames, withLatinNames } from '../src/lib/cityNames.ts';

const city = (osm_id, name, country) => ({ properties: { osm_type: 'R', osm_id, name, country } });
const local = [city(1, 'თბილისი', 'საქართველო'), city(2, 'Lisboa', 'Portugal')];

test('quem digita em letras latinas recebe nome legivel, e o resto fica no idioma local', () => {
  assert.equal(needsLatinNames('tbilisi', local), true);
  const names = withLatinNames(local, [city(2, 'Lisbon', 'Portugal'), city(1, 'Tbilisi', 'Georgia')]);
  assert.deepEqual(names.map(({ properties }) => properties.name), ['Tbilisi', 'Lisboa']);
});

test('quem digita na propria escrita continua vendo o nome local', () => {
  assert.equal(needsLatinNames('東京', [city(3, '東京都', '日本')]), false);
  assert.equal(needsLatinNames('sao luis', [city(4, 'São Luís', 'Brasil')]), false);
});
