'use client';

import { useEffect } from 'react';

import { startErrors } from '@/lib/errors';

export function ErrorWatch() {
  useEffect(startErrors, []);
  return null;
}
