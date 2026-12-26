const MESSAGES = {
  400: 'Certaines informations sont invalides.',
  403: 'Accès refusé : cette page est réservée aux administrateurs.',
  404: "Cette page n'existe pas ou vous n'y avez pas accès.",
  409: "Action impossible : stock insuffisant ou nom déjà utilisé.",
  429: 'Trop de tentatives. Réessayez dans quelques minutes.',
  503: "L'assistant est indisponible pour le moment.",
};

export class ApiError extends Error {
  constructor(status) {
    super(MESSAGES[status] || 'Une erreur est survenue. Réessayez.');
    this.status = status;
  }
}

/** Session de l'onglet : {token, username, role}. Le role ne sert qu'a l'affichage, le serveur decide des droits. */
export const session = {
  get: () => JSON.parse(sessionStorage.getItem('session')),
  set: value => { sessionStorage.setItem('session', JSON.stringify(value)); changed(); },
  clear: () => { sessionStorage.removeItem('session'); changed(); },
};

/** Panier garde dans le navigateur : {idProduit: quantite}. Les prix sont toujours relus sur le serveur. */
export const cart = {
  get: () => JSON.parse(localStorage.getItem('cart')) || {},
  set: (id, quantity) => {
    const items = cart.get();
    if (quantity > 0) items[id] = Math.min(quantity, 100);
    else delete items[id];
    localStorage.setItem('cart', JSON.stringify(items));
    changed();
  },
  add: (id, quantity) => cart.set(id, (cart.get()[id] || 0) + quantity),
  clear: () => { localStorage.removeItem('cart'); changed(); },
  count: () => Object.values(cart.get()).reduce((a, b) => a + b, 0),
};

const changed = () => document.dispatchEvent(new Event('state'));

export async function api(method, path, body) {
  const headers = {'Content-Type': 'application/json'};
  const user = session.get();
  if (user) headers.Authorization = 'Bearer ' + user.token;
  const response = await fetch('/api' + path, {method, headers, body: body && JSON.stringify(body)});
  if (response.status === 401 && path !== '/auth/login') {
    session.clear();
    location.hash = '#/connexion?retour=' + encodeURIComponent(location.hash);
  }
  if (!response.ok) throw new ApiError(response.status);
  const text = await response.text();
  return text ? JSON.parse(text) : null;
}
