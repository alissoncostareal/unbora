const PAGES = ['/', '/home', '/results', '/search', '/create', '/ratings', '/favorites', '/notifications', '/profile', '/login',
  '/register', '/privacidade', '/excluir-conta', '/reset-password', '/confirm-account', '/merchant'];

/** So o desenho da rota: o endereco pode levar o id de uma busca ou o codigo de troca de senha. */
export function pageName(path: string): string {
  const clean = path.replace(/\/+$/, '') || '/';
  if (PAGES.includes(clean)) return clean;
  return /^\/(results|s)\//.test(clean) ? '/results' : '/outra';
}
