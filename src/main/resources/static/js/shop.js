import {api, cart, session} from './api.js';
import {field, form, h, money, picture, plural, stars, toast} from './dom.js';

export const CATEGORIES = {
  informatique: ['Informatique', 'ordinateur'],
  telephonie: ['Téléphones, TV et audio', 'smartphone'],
  mode: ['Mode', 'robe'],
  maison: ['Maison et cuisine', 'theiere'],
  sport: ['Sport', 'ballon-foot'],
  beaute: ['Beauté', 'rouge-a-levres'],
  loisirs: ['Loisirs', 'guitare'],
};

const discount = p => p.oldPrice > p.price ? Math.round(100 - p.price / p.oldPrice * 100) : 0;
const byDiscount = (a, b) => discount(b) - discount(a);
const byRating = (a, b) => b.rating - a.rating || b.reviewCount - a.reviewCount;

export function addToCart(product, quantity = 1) {
  cart.add(product.id, quantity);
  toast('Ajouté au panier : ' + product.name);
}

const price = p => h('p', {class: 'price'}, h('strong', {}, money(p.price)),
    discount(p) > 0 && h('s', {}, money(p.oldPrice)));

const card = p => h('article', {class: 'card'},
    h('a', {href: '#/produit/' + p.id, class: 'card-link'},
        picture(p.image, '', 'tile'),
        discount(p) > 0 && h('span', {class: 'badge'}, `-${discount(p)} %`),
        h('h3', {}, p.name), stars(p.rating, p.reviewCount), price(p)),
    p.stock > 0
        ? h('button', {class: 'secondary', 'aria-label': 'Ajouter au panier : ' + p.name, onclick: () => addToCart(p)}, 'Ajouter au panier')
        : h('p', {class: 'muted'}, 'Rupture de stock'));

const shelf = (title, link, products) => h('section', {class: 'shelf'},
    h('div', {class: 'shelf-head'}, h('h2', {}, title), h('a', {href: link}, 'Tout voir')),
    h('div', {class: 'grid'}, products.map(card)));

export async function home() {
  const all = await api('GET', '/products');
  const inCategory = c => all.filter(p => p.category === c).sort(byRating).slice(0, 6);
  return [
    h('section', {class: 'hero'},
        h('div', {}, h('h1', {}, 'Équipez votre bureau sans attendre'),
            h('p', {}, 'Ordinateurs, écrans et accessoires. Vous payez à la livraison.'),
            h('a', {class: 'button primary', href: '#/recherche?cat=informatique'}, 'Voir le rayon informatique')),
        h('div', {class: 'hero-art', 'aria-hidden': 'true'},
            ['casque', 'ordinateur', 'sac-a-dos'].map(i => h('img', {src: `images/${i}.webp`, alt: ''})))),
    h('ul', {class: 'tiles'}, Object.entries(CATEGORIES).map(([id, [label, image]]) =>
        h('li', {}, h('a', {href: '#/recherche?cat=' + id}, picture(image, '', 'round'), label)))),
    shelf('Promotions', '#/recherche?promo=1', all.filter(p => discount(p) > 0).sort(byDiscount).slice(0, 6)),
    shelf('Les mieux notés', '#/recherche?tri=note', [...all].sort(byRating).slice(0, 6)),
    shelf('Mode', '#/recherche?cat=mode', inCategory('mode')),
    shelf('Maison et cuisine', '#/recherche?cat=maison', inCategory('maison')),
  ];
}

const SORTS = {
  '': ['Pertinence', null],
  prix: ['Prix croissant', (a, b) => a.price - b.price],
  '-prix': ['Prix décroissant', (a, b) => b.price - a.price],
  note: ['Meilleures notes', byRating],
  promo: ['Plus fortes remises', byDiscount],
};

export async function listing(query) {
  const q = query.get('q') || '';
  const category = query.get('cat') || '';
  const found = await api('GET', '/products?' + new URLSearchParams({search: q, category}));
  const min = Number(query.get('min')) || 0;
  const max = Number(query.get('max')) || Infinity;
  const products = found.filter(p => p.price >= min && p.price <= max
      && (!query.get('promo') || discount(p) > 0) && (!query.get('note') || p.rating >= 4));
  const sort = (SORTS[query.get('tri')] || SORTS[''])[1];
  if (sort) products.sort(sort);

  const go = changes => {
    const next = new URLSearchParams(query);
    for (const [key, value] of Object.entries(changes)) value ? next.set(key, value) : next.delete(key);
    location.hash = '#/recherche?' + next;
  };
  const check = (key, label) => h('label', {class: 'check'},
      h('input', {type: 'checkbox', checked: Boolean(query.get(key)), onchange: e => go({[key]: e.target.checked ? '1' : ''})}), label);
  const title = q ? `Résultats pour « ${q} »` : CATEGORIES[category]?.[0] || (query.get('promo') ? 'Promotions' : 'Tous les produits');

  return h('div', {class: 'listing'},
      h('details', {class: 'filters panel', open: window.innerWidth > 800},
          h('summary', {}, 'Filtres'),
          h('h3', {}, 'Catégorie'),
          h('ul', {}, [['', ['Toutes']], ...Object.entries(CATEGORIES)].map(([id, [label]]) =>
              h('li', {}, h('button', {class: 'link', 'aria-current': id === category ? 'true' : null, onclick: () => go({cat: id})}, label)))),
          h('h3', {}, 'Prix (DH)'),
          h('form', {class: 'range', onsubmit: e => { e.preventDefault(); go(Object.fromEntries(new FormData(e.target))); }},
              h('input', {name: 'min', type: 'number', min: 0, placeholder: 'Min', 'aria-label': 'Prix minimum', value: query.get('min') || ''}),
              h('input', {name: 'max', type: 'number', min: 0, placeholder: 'Max', 'aria-label': 'Prix maximum', value: query.get('max') || ''}),
              h('button', {class: 'secondary'}, 'OK')),
          h('h3', {}, 'Affiner'), check('note', '4 étoiles et plus'), check('promo', 'En promotion')),
      h('section', {},
          h('div', {class: 'shelf-head'},
              h('div', {}, h('h1', {}, title), h('p', {class: 'muted'}, plural(products.length, 'produit'))),
              h('label', {class: 'sort'}, 'Trier par', h('select', {value: query.get('tri') || '', onchange: e => go({tri: e.target.value})},
                  Object.entries(SORTS).map(([id, [label]]) => h('option', {value: id}, label))))),
          products.length ? h('div', {class: 'grid'}, products.map(card))
              : h('div', {class: 'panel empty'}, h('p', {}, 'Aucun produit ne correspond. Essayez un autre mot ou retirez un filtre.'),
                  h('a', {class: 'button secondary', href: '#/recherche'}, 'Voir tous les produits'))));
}

export async function product(query, id) {
  const [p, reviews] = await Promise.all([api('GET', '/products/' + id), api('GET', `/products/${id}/reviews`)]);
  const similar = (await api('GET', '/products?category=' + p.category)).filter(o => o.id !== p.id).sort(byRating).slice(0, 6);
  const quantity = h('select', {}, Array.from({length: Math.min(p.stock, 10)}, (_, i) => h('option', {}, i + 1)));
  const stock = p.stock === 0 ? 'Rupture de stock' : p.stock < 10 ? `Plus que ${p.stock} en stock` : 'En stock';
  return [
    h('nav', {class: 'crumbs', 'aria-label': "Fil d'Ariane"}, h('a', {href: '#/'}, 'Accueil'), ' / ',
        h('a', {href: '#/recherche?cat=' + p.category}, CATEGORIES[p.category][0])),
    h('section', {class: 'product panel'},
        picture(p.image, p.name, 'large'),
        h('div', {}, h('h1', {}, p.name), h('p', {}, stars(p.rating), ' ', h('a', {href: '#avis', onclick: e => {
          e.preventDefault();
          document.getElementById('avis').scrollIntoView({behavior: 'smooth'});
        }}, plural(reviews.length, 'avis').replace('aviss', 'avis'))), h('p', {class: 'description'}, p.description)),
        h('div', {class: 'buy'}, price(p),
            discount(p) > 0 && h('p', {class: 'saving'}, `Vous économisez ${money(p.oldPrice - p.price)}`),
            h('p', {class: p.stock ? 'in-stock' : 'error'}, stock),
            p.stock > 0 && [h('label', {class: 'inline'}, 'Quantité', quantity),
              h('button', {class: 'primary', onclick: () => addToCart(p, Number(quantity.value))}, 'Ajouter au panier'),
              h('button', {class: 'secondary', onclick: () => { addToCart(p, Number(quantity.value)); location.hash = '#/panier'; }}, 'Acheter maintenant')],
            h('p', {class: 'muted small'}, 'Paiement à la livraison'))),
    h('section', {class: 'reviews panel', id: 'avis'}, h('h2', {}, 'Avis des clients'),
        h('div', {}, reviews.length ? reviews.map(r => h('article', {class: 'review'},
            h('p', {}, stars(r.rating), ' ', h('strong', {}, r.username)), h('p', {}, r.comment)))
            : h('p', {class: 'muted'}, 'Soyez le premier à donner votre avis.')),
        session.get()
            ? form({class: 'stack'}, 'Publier mon avis', async data => {
              await api('POST', `/products/${id}/reviews`, {rating: Number(data.rating), comment: data.comment});
              toast('Merci pour votre avis');
              window.dispatchEvent(new Event('hashchange'));
            }, field('Votre note', 'rating', {tag: 'select', options: [5, 4, 3, 2, 1].map(n => h('option', {value: n}, '★'.repeat(n)))}),
                field('Votre avis', 'comment', {tag: 'textarea', rows: 3, maxlength: 500}))
            : h('p', {}, h('a', {href: '#/connexion?retour=' + encodeURIComponent('#/produit/' + id)}, 'Connectez-vous'), ' pour donner votre avis.')),
    shelf('Dans le même rayon', '#/recherche?cat=' + p.category, similar),
  ];
}

export async function cartLines() {
  const items = cart.get();
  const all = await api('GET', '/products');
  return all.filter(p => items[p.id]).map(p => ({p, quantity: items[p.id]}));
}

export const totalOf = lines => lines.reduce((sum, l) => sum + l.p.price * l.quantity, 0);

export async function cartPage() {
  const lines = await cartLines();
  const refresh = (id, quantity) => { cart.set(id, quantity); window.dispatchEvent(new Event('hashchange')); };
  if (!lines.length) {
    return h('div', {class: 'panel empty'}, h('h1', {}, 'Votre panier est vide'),
        h('a', {class: 'button primary', href: '#/'}, 'Découvrir les produits'));
  }
  return [h('h1', {}, 'Panier'), h('div', {class: 'with-summary'},
      h('section', {class: 'panel'}, lines.map(({p, quantity}) => h('article', {class: 'line'},
          h('a', {href: '#/produit/' + p.id}, picture(p.image, p.name, 'thumb')),
          h('div', {class: 'grow'}, h('a', {href: '#/produit/' + p.id}, h('strong', {}, p.name)),
              h('p', {class: 'muted'}, money(p.price)),
              quantity > p.stock && h('p', {class: 'error'}, `Il n'en reste que ${p.stock}`)),
          h('input', {type: 'number', min: 1, max: 100, value: quantity, 'aria-label': 'Quantité : ' + p.name,
            onchange: e => refresh(p.id, Number(e.target.value) || 1)}),
          h('strong', {class: 'amount'}, money(p.price * quantity)),
          h('button', {class: 'link', 'aria-label': 'Retirer : ' + p.name, onclick: () => refresh(p.id, 0)}, 'Retirer')))),
      h('aside', {class: 'panel summary'}, h('h2', {}, 'Résumé'),
          h('p', {class: 'row'}, h('span', {}, 'Total'), h('strong', {}, money(totalOf(lines)))),
          h('a', {class: 'button primary', href: '#/commander'}, 'Commander'),
          h('p', {class: 'muted small'}, 'Paiement à la livraison')))];
}
