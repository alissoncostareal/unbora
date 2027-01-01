// O Vite troca import.meta.env e import.meta.glob na compilacao; no Jest quem faz isso e este arquivo.
// Sem os arquivos de idioma, t() devolve o texto em portugues.
const { readFileSync } = require('node:fs');

const swc = require('@swc/jest').createTransformer({
  jsc: { parser: { syntax: 'typescript', tsx: true }, transform: { react: { runtime: 'automatic' } }, target: 'es2023' },
  module: { type: 'commonjs' },
});

const own = readFileSync(__filename, 'utf8');
const ready = (source) => source.replaceAll('import.meta.env', 'process.env').replaceAll('import.meta.glob', '(() => ({}))');

module.exports = {
  ...swc,
  process: (source, ...rest) => swc.process(ready(source), ...rest),
  // mudar este arquivo tem de invalidar o cache do Jest
  getCacheKey: (source, ...rest) => swc.getCacheKey(own + source, ...rest),
};
