/** So o que usamos do Sentry. Importar o pacote inteiro de forma dinamica traria 465 KB; assim o build descarta o resto. */
export { captureException, getDefaultIntegrations, init } from '@sentry/react';
