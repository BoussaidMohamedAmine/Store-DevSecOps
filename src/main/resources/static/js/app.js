import {cart, session} from './api.js';
import {admin, checkout, login, order, orders, register} from './account.js';
import {startChat} from './chat.js';
import {h, icon, toast} from './dom.js';
import {cartPage, CATEGORIES, home, listing, product} from './shop.js';

const ROUTES = {
  '': ['Accueil', home],
  recherche: ['Produits', listing],
  produit: ['Produit', product],
  panier: ['Panier', cartPage],
  commander: ['Commande', checkout, true],
  connexion: ['Connexion', login],
  inscription: ['Créer un compte', register],
  commandes: ['Mes commandes', orders, true],
  commande: ['Commande', order, true],
  admin: ['Administration', admin, true],
};

const page = document.getElementById('page');
let current = 0;
let shown = null;

async function render() {
  const [path, search = ''] = location.hash.replace(/^#\/?/, '').split(/\?(.*)/s);
  const [name, id] = path.split('/');
  const query = new URLSearchParams(search);
  const [title, view, needsLogin] = ROUTES[name] || ROUTES[''];
  if (needsLogin && !session.get()) {
    location.replace('#/connexion?retour=' + encodeURIComponent(location.hash));
    return;
  }
  const ticket = ++current;
  let content;
  try {
    content = await view(query, id);
  } catch (error) {
    if (error.status === 401) return;
    content = h('div', {class: 'panel empty'}, h('h1', {}, error.status === 403 ? 'Accès refusé' : error.status === 404 ? 'Page introuvable' : 'Oups'),
        h('p', {}, error.message), h('a', {class: 'button secondary', href: '#/'}, "Retour à l'accueil"));
  }
  if (ticket !== current) return; // une autre page a ete demandee entre-temps
  page.replaceChildren(...[content].flat(Infinity).filter(Boolean));
  document.title = `${title} - Hanout`;
  drawCategories(name === 'recherche' ? query.get('cat') : null);
  document.querySelector('#header input').value = query.get('q') || '';
  if (shown !== path) window.scrollTo(0, 0);
  shown = path;
}

function drawHeader() {
  const user = session.get();
  const count = cart.count();
  const search = document.querySelector('#header input')?.value || '';
  document.getElementById('header').replaceChildren(
      h('a', {class: 'logo', href: '#/'}, h('img', {src: 'favicon.svg', alt: ''}), 'Hanout'),
      h('form', {class: 'search', role: 'search', onsubmit: event => {
        event.preventDefault();
        location.hash = '#/recherche?q=' + encodeURIComponent(new FormData(event.target).get('q').trim());
      }}, h('input', {name: 'q', type: 'search', placeholder: 'Chercher un produit', 'aria-label': 'Chercher un produit', value: search}),
          h('button', {'aria-label': 'Rechercher'}, icon('search'))),
      h('nav', {class: 'account', 'aria-label': 'Compte'},
          user?.role === 'ADMIN' && h('a', {href: '#/admin'}, 'Administration'),
          user ? [h('a', {href: '#/commandes'}, icon('box'), h('span', {class: 'label'}, 'Commandes')),
                h('span', {class: 'who'}, icon('user'), h('span', {class: 'label'}, user.username)),
                h('button', {class: 'link', onclick: () => { session.clear(); toast('Vous êtes déconnecté'); location.hash = '#/'; }}, 'Quitter')]
              : h('a', {href: '#/connexion'}, icon('user'), h('span', {class: 'label'}, 'Se connecter')),
          h('a', {href: '#/panier', 'aria-label': `Panier, ${count} article(s)`}, icon('cart'), h('span', {class: 'label'}, 'Panier'),
              count > 0 && h('span', {class: 'count'}, count))));
}

function drawCategories(active) {
  document.getElementById('categories').replaceChildren(
      ...Object.entries(CATEGORIES).map(([id, [label]]) => h('a', {href: '#/recherche?cat=' + id, 'aria-current': active === id ? 'page' : null}, label)),
      h('a', {href: '#/recherche?promo=1', class: 'promo'}, 'Promotions'));
}

document.getElementById('footer').append(
    h('div', {}, h('strong', {}, 'Hanout'), h('p', {}, "Projet étudiant de l'ENSET Mohammedia. Les produits, prix et avis sont fictifs.")),
    h('nav', {'aria-label': 'Boutique'}, h('a', {href: '#/recherche'}, 'Tous les produits'), h('a', {href: '#/recherche?promo=1'}, 'Promotions'),
        h('a', {href: '#/commandes'}, 'Mes commandes'), h('a', {href: '#/panier'}, 'Panier')));

// Erreur d'une action (bouton, liste) : les formulaires affichent deja les leurs
window.addEventListener('unhandledrejection', event => toast(event.reason?.message || 'Une erreur est survenue'));
document.addEventListener('state', drawHeader);
window.addEventListener('hashchange', render);
drawHeader();
startChat();
render();
