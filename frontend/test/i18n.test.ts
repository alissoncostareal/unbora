import assert from 'node:assert/strict';
import { readdirSync, readFileSync } from 'node:fs';
import { join } from 'node:path';

import { company, durations, interests, moods } from '../src/lib/catalog.ts';
import { homeSections } from '../src/lib/scrollSection.ts';
import { WORLD } from '../src/lib/worldCities.ts';

const root = join(__dirname, '../src');
const sources = readdirSync(root, { recursive: true, encoding: 'utf8' })
  .filter((name) => /\.tsx?$/.test(name) && !/Merchant|lib[\\/]i18n\.ts/.test(name))
  .map((name) => readFileSync(join(root, name), 'utf8'));

const keys = new Set(['até {hour}']);
for (const text of sources) {
  for (const [, key] of text.matchAll(/\bt\('((?:[^'\\]|\\.)+)'/g)) keys.add(key.replace(/\\(.)/g, '$1'));
  for (const [, key] of text.matchAll(/<Rich\s+text="([^"]+)"/g)) keys.add(key);
}
// textos que chegam a t() por variavel
for (const item of [...moods, ...interests, ...company, ...durations, ...homeSections]) keys.add(item.label);
for (const { line } of moods) keys.add(line);
for (const { city } of WORLD) keys.add(city);
const file = (name) => readFileSync(join(root, name), 'utf8');
for (const [, key] of file('components/PlaceIcon.tsx').matchAll(/label: '([^']+)'/g)) keys.add(key);
for (const [, key] of file('components/MoodGuide.tsx').matchAll(/(?:short|question|hint): '([^']+)'/g)) if (!/Unbora/.test(key)) keys.add(key);
for (const [, key] of file('pages/Create.tsx').match(/categories = \[(.*)\]/)[1].matchAll(/'([^']+)'/g)) keys.add(key);

const holes = (text) => [...text.matchAll(/\{\w+\}/g)].map(([hole]) => hole).sort().join();
const languages = ['en', 'es', 'fr', 'de', 'it', 'ja', 'ko', 'zh', 'ar'];

for (const id of languages) {
  test(`traducoes completas: ${id}`, () => {
    const table = JSON.parse(readFileSync(join(root, `i18n/${id}.json`), 'utf8'));
    assert.deepEqual([...keys].filter((key) => !table[key]), [], 'chaves sem traducao');
    assert.deepEqual(Object.keys(table).filter((key) => holes(key) !== holes(table[key])), [], 'trechos {assim} diferentes');
  });
}

if (process.env.LISTAR) console.log([...keys].join('\n'));
