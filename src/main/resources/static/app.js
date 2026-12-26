'use strict';
const $ = id => document.getElementById(id);
let token = null;

async function call(method, path, body) {
  const headers = {'Content-Type': 'application/json'};
  if (token) headers.Authorization = 'Bearer ' + token;
  const response = await fetch(path, {method, headers, body: body && JSON.stringify(body)});
  const text = await response.text();
  const shown = body && body.password ? {...body, password: '***'} : body;
  $('log').textContent = `${method} ${decodeURIComponent(path)}\n${shown ? JSON.stringify(shown) + '\n' : ''}`
      + `HTTP ${response.status}\n${text.replace(/"token":"[^"]+"/, '"token":"..."')}`;
  return {ok: response.ok, status: response.status, data: text ? JSON.parse(text) : null};
}

// textContent partout : ni les donnees ni les reponses du modele ne sont interpretees comme du HTML
function table(element, columns, rows) {
  element.replaceChildren();
  const add = (cells, tag) => {
    const tr = element.insertRow();
    for (const cell of cells) {
      const td = document.createElement(tag);
      td.textContent = cell;
      tr.append(td);
    }
  };
  add(Object.values(columns), 'th');
  for (const row of rows) add(Object.keys(columns).map(key => row[key]), 'td');
}

const ORDER = {id: 'N°', userId: 'Client', status: 'Statut', total: 'Total (DH)', discountPercent: 'Remise %', shippingAddress: 'Adresse'};
const showOrders = r => table($('orders'), ORDER, r.ok ? [].concat(r.data) : []);

async function loadProducts() {
  const r = await call('GET', '/api/products');
  table($('products'), {id: 'N°', name: 'Produit', price: 'Prix (DH)', stock: 'Stock'}, r.data);
}

function say(kind, text) {
  const p = document.createElement('p');
  p.className = kind;
  p.textContent = text;
  $('chat').append(p);
}

function onSubmit(id, handler) {
  $(id).addEventListener('submit', event => { event.preventDefault(); handler(); });
}

onSubmit('login', async () => {
  token = null;
  const r = await call('POST', '/api/auth/login', {username: $('username').value, password: $('password').value});
  token = r.ok ? r.data.token : null;
  $('who').textContent = r.ok ? 'Connecté : ' + $('username').value : 'Connexion refusée (' + r.status + ')';
  $('orders').replaceChildren();
});
onSubmit('filter', async () => {
  const status = $('status').value;
  showOrders(await call('GET', '/api/orders' + (status ? '?status=' + encodeURIComponent(status) : '')));
});
onSubmit('one', async () => showOrders(await call('GET', '/api/orders/' + encodeURIComponent($('orderId').value))));
onSubmit('ask', async () => {
  const message = $('message').value;
  $('message').value = '';
  say('user', message);
  const r = await call('POST', '/api/chat', {message});
  if (r.ok) {
    if (r.data.toolsUsed.length) say('tools', 'Outils appelés : ' + r.data.toolsUsed.join(', '));
    say('bot', r.data.reply);
  } else {
    say('bot', 'Erreur ' + r.status);
  }
});
loadProducts();
