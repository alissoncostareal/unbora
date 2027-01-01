import '@testing-library/jest-dom';
import { toHaveNoViolations } from 'jest-axe';
import { TextDecoder, TextEncoder } from 'node:util';

expect.extend(toHaveNoViolations);

// o react-router usa estes dois, que o jsdom nao tem
Object.assign(globalThis, { TextDecoder, TextEncoder });
window.scrollTo = () => undefined;
globalThis.fetch ??= (() => Promise.reject(new Error('sem rede no teste'))) as typeof fetch;
