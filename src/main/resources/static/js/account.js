import {api, cart, session} from './api.js';
import {day, field, form, h, money, picture, stars, toast} from './dom.js';
import {cartLines, CATEGORIES, totalOf} from './shop.js';

const STATUSES = {NEW: 'En préparation', PAID: 'Payée', SHIPPED: 'Expédiée'};
const pill = status => h('span', {class: 'pill ' + status}, STATUSES[status] || status);

const back = query => query.get('retour') || '#/';

export function login(query) {
  return h('div', {class: 'narrow panel'}, h('h1', {}, 'Connexion'),
      form({class: 'stack'}, 'Se connecter', async data => {
        try {
          session.set(await api('POST', '/auth/login', data));
        } catch (e) {
          throw e.status === 401 ? new Error("Nom d'utilisateur ou mot de passe incorrect.") : e;
        }
        location.hash = back(query);
      }, field("Nom d'utilisateur", 'username', {autocomplete: 'username'}),
          field('Mot de passe', 'password', {type: 'password', autocomplete: 'current-password'})),
      h('p', {}, 'Nouveau client ? ', h('a', {href: '#/inscription?' + query}, 'Créer un compte')));
}

export function register(query) {
  return h('div', {class: 'narrow panel'}, h('h1', {}, 'Créer un compte'),
      form({class: 'stack'}, 'Créer mon compte', async data => {
        await api('POST', '/auth/register', data);
        session.set(await api('POST', '/auth/login', data));
        toast('Bienvenue ' + data.username);
        location.hash = back(query);
      }, field("Nom d'utilisateur", 'username', {autocomplete: 'username', pattern: '[A-Za-z0-9_.\\-]{3,50}', title: '3 à 50 lettres, chiffres, points ou tirets'}),
          field('Mot de passe (12 caractères minimum)', 'password', {type: 'password', minlength: 12, maxlength: 72, autocomplete: 'new-password'})),
      h('p', {}, 'Déjà client ? ', h('a', {href: '#/connexion?' + query}, 'Se connecter')));
}

export async function checkout() {
  const lines = await cartLines();
  if (!lines.length) {
    location.hash = '#/panier';
    return [];
  }
  return [h('h1', {}, 'Finaliser la commande'), h('div', {class: 'with-summary'},
      h('section', {class: 'panel'}, h('h2', {}, 'Adresse de livraison'),
          form({class: 'stack'}, 'Confirmer la commande', async data => {
            const order = await api('POST', '/orders', {
              items: lines.map(l => ({productId: l.p.id, quantity: l.quantity})),
              shippingAddress: `${data.address}, ${data.city}`,
            });
            cart.clear();
            toast('Merci, votre commande est enregistrée');
            location.hash = '#/commande/' + order.id;
          }, field('Adresse', 'address', {maxlength: 140, autocomplete: 'street-address'}),
              field('Ville', 'city', {maxlength: 50, autocomplete: 'address-level2'}),
              h('p', {class: 'muted'}, 'Vous payez en espèces à la livraison.'))),
      h('aside', {class: 'panel summary'}, h('h2', {}, 'Votre commande'),
          lines.map(l => h('p', {class: 'row'}, h('span', {}, `${l.quantity} × ${l.p.name}`), h('span', {}, money(l.p.price * l.quantity)))),
          h('p', {class: 'row total'}, h('span', {}, 'Total'), h('strong', {}, money(totalOf(lines))))))];
}

export async function orders(query) {
  const status = query.get('statut');
  const list = await api('GET', '/orders' + (status ? '?status=' + encodeURIComponent(status) : ''));
  const tab = (id, label) => h('a', {href: '#/commandes' + (id ? '?statut=' + id : ''), 'aria-current': (status || '') === id ? 'page' : null}, label);
  return [h('h1', {}, 'Mes commandes'),
    h('nav', {class: 'tabs', 'aria-label': 'Statut'}, tab('', 'Toutes'), Object.entries(STATUSES).map(([id, label]) => tab(id, label))),
    status && !STATUSES[status] && h('p', {class: 'muted'}, `Filtre : ${status}`),
    h('div', {class: 'panel'}, list.length ? list.map(o => h('a', {class: 'line', href: '#/commande/' + o.id},
        h('div', {class: 'grow'}, h('strong', {}, `Commande n° ${o.id}`), h('p', {class: 'muted'}, `${day(o.createdAt)}, ${o.shippingAddress}`)),
        o.discountPercent > 0 && h('span', {class: 'badge static'}, `-${o.discountPercent} %`),
        pill(o.status), h('strong', {class: 'amount'}, money(o.total))))
        : h('p', {class: 'empty muted'}, 'Aucune commande ici pour le moment.'))];
}

export async function order(query, id) {
  const [o, items] = await Promise.all([api('GET', '/orders/' + id), api('GET', `/orders/${id}/items`)]);
  const subtotal = items.reduce((sum, i) => sum + i.unitPrice * i.quantity, 0);
  return [
    h('nav', {class: 'crumbs'}, h('a', {href: '#/commandes'}, 'Mes commandes')),
    h('div', {class: 'title-row'}, h('h1', {}, `Commande n° ${o.id}`), pill(o.status)),
    h('div', {class: 'with-summary'},
        h('section', {class: 'panel'}, items.map(i => h('article', {class: 'line'}, picture(i.image, i.productName, 'thumb'),
            h('div', {class: 'grow'}, h('strong', {}, i.productName), h('p', {class: 'muted'}, `${i.quantity} × ${money(i.unitPrice)}`)),
            h('strong', {class: 'amount'}, money(i.unitPrice * i.quantity))))),
        h('aside', {class: 'panel summary'}, h('h2', {}, 'Livraison'), h('p', {}, o.shippingAddress),
            h('p', {class: 'muted'}, 'Commandé le ' + day(o.createdAt)),
            h('p', {class: 'row'}, h('span', {}, 'Sous-total'), h('span', {}, money(subtotal))),
            o.discountPercent > 0 && h('p', {class: 'row saving'}, h('span', {}, `Remise ${o.discountPercent} %`), h('span', {}, '-' + money(subtotal - o.total))),
            h('p', {class: 'row total'}, h('span', {}, 'Total'), h('strong', {}, money(o.total))),
            o.status === 'NEW' && [h('p', {class: 'muted small'}, "Un code promo ? Donnez-le à l'assistant avec le numéro de commande."),
              h('button', {class: 'secondary', onclick: async () => {
                await api('DELETE', '/orders/' + id);
                toast('Commande annulée');
                location.hash = '#/commandes';
              }}, 'Annuler la commande')]))];
}

const reload = () => window.dispatchEvent(new Event('hashchange'));

export async function admin(query) {
  const showOrders = query.get('vue') === 'commandes';
  const list = await api('GET', '/admin/orders');
  const tab = (view, label) => h('a', {href: '#/admin' + (view && '?vue=' + view), 'aria-current': (view === 'commandes') === showOrders ? 'page' : null}, label);
  return [h('h1', {}, 'Administration'),
    h('nav', {class: 'tabs'}, tab('', 'Produits'), tab('commandes', `Commandes (${list.length})`)),
    showOrders ? adminOrders(list) : await adminProducts()];
}

const table = (columns, rows) => h('div', {class: 'panel scroll'}, h('table', {},
    h('thead', {}, h('tr', {}, columns.map(c => h('th', {}, c)))), h('tbody', {}, rows)));

const adminOrders = list => table(['N°', 'Client', 'Date', 'Adresse', 'Remise', 'Total', 'Statut'], list.map(o => h('tr', {},
    h('td', {}, o.id), h('td', {}, o.userId), h('td', {}, day(o.createdAt)), h('td', {}, o.shippingAddress),
    h('td', {}, o.discountPercent ? o.discountPercent + ' %' : ''), h('td', {class: 'amount'}, money(o.total)),
    h('td', {}, h('select', {value: o.status, 'aria-label': 'Statut de la commande ' + o.id, onchange: async e => {
      await api('PUT', `/admin/orders/${o.id}/status`, {status: e.target.value});
      toast('Statut mis à jour');
    }}, Object.entries(STATUSES).map(([id, label]) => h('option', {value: id}, label)))))));

async function adminProducts() {
  const products = await api('GET', '/products');
  const images = [...new Set(products.map(p => p.image))].sort();
  const dialog = h('dialog', {class: 'panel'});
  const edit = p => {
    dialog.replaceChildren(h('h2', {}, p ? 'Modifier le produit' : 'Nouveau produit'),
        form({class: 'stack'}, 'Enregistrer', async data => {
          const body = {...data, price: Number(data.price), oldPrice: Number(data.oldPrice) || null, stock: Number(data.stock)};
          await (p ? api('PUT', '/products/' + p.id, body) : api('POST', '/products', body));
          dialog.close();
          toast('Produit enregistré');
          reload();
        }, field('Nom', 'name', {value: p?.name, maxlength: 100}),
            field('Description', 'description', {tag: 'textarea', rows: 3, value: p?.description, maxlength: 500}),
            h('div', {class: 'columns'},
                field('Catégorie', 'category', {tag: 'select', value: p?.category, options: Object.entries(CATEGORIES).map(([id, [label]]) => h('option', {value: id}, label))}),
                field('Image', 'image', {tag: 'select', value: p?.image, options: images.map(i => h('option', {}, i))}),
                field('Prix (DH)', 'price', {type: 'number', min: 0.01, step: 0.01, value: p?.price}),
                field('Ancien prix (facultatif)', 'oldPrice', {type: 'number', min: 0.01, step: 0.01, value: p?.oldPrice ?? '', required: false}),
                field('Stock', 'stock', {type: 'number', min: 0, value: p?.stock}))),
        h('button', {class: 'link', onclick: () => dialog.close()}, 'Fermer'));
    dialog.showModal();
  };
  return [h('p', {}, h('button', {class: 'primary', onclick: () => edit()}, 'Ajouter un produit')), dialog,
    table(['', 'Produit', 'Catégorie', 'Note', 'Prix', 'Stock', ''], products.map(p => h('tr', {},
        h('td', {}, picture(p.image, '', 'mini')), h('td', {}, h('a', {href: '#/produit/' + p.id}, p.name)),
        h('td', {}, CATEGORIES[p.category][0]), h('td', {}, stars(p.rating, p.reviewCount)), h('td', {class: 'amount'}, money(p.price)), h('td', {}, p.stock),
        h('td', {class: 'actions'}, h('button', {class: 'link', onclick: () => edit(p)}, 'Modifier'),
            h('button', {class: 'link danger', onclick: async e => {
              // Deux clics pour supprimer, sans fenetre de confirmation
              if (e.target.textContent !== 'Confirmer') { e.target.textContent = 'Confirmer'; return; }
              await api('DELETE', '/products/' + p.id);
              toast('Produit supprimé');
              reload();
            }}, 'Supprimer')))))];
}
