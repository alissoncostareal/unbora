import { Fragment, type ReactNode } from 'react';

import { t } from '../lib/i18n';

/** Frase traduzida com um link ou destaque no meio: cada idioma poe o {trecho} onde precisa. */
export function Rich({ text, parts }: { text: string; parts: Record<string, ReactNode> }) {
  return t(text).split(/(\{\w+\})/).map((piece, index) => {
    const name = /^\{(\w+)\}$/.exec(piece)?.[1];
    return <Fragment key={index}>{name && name in parts ? parts[name] : piece}</Fragment>;
  });
}
