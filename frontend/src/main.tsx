import { StrictMode } from 'react';
import { createRoot } from 'react-dom/client';
import { BrowserRouter } from 'react-router-dom';

import { App } from './App';
import { AuthProvider } from './lib/auth';
import { CityProvider } from './lib/city';
import { startLang, useLang } from './lib/i18n';
import { startInsight } from './lib/insight';
import './index.css';

/** A troca de idioma redesenha a pagina inteira; cidade, conta e respostas ficam guardadas no navegador. */
function Root() {
  return (
    <BrowserRouter key={useLang()}>
      <AuthProvider>
        <CityProvider>
          <App />
        </CityProvider>
      </AuthProvider>
    </BrowserRouter>
  );
}

startInsight();
void startLang().then(() => createRoot(document.getElementById('root')!).render(
  <StrictMode>
    <Root />
  </StrictMode>,
));
