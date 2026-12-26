/** Cree un element. Le texte passe toujours par des noeuds texte : jamais interprete comme du HTML. */
export function h(tag, props = {}, ...children) {
  const element = document.createElement(tag);
  for (const [key, value] of Object.entries(props)) {
    if (value === undefined || value === null || value === false) continue;
    if (key.startsWith('on')) element.addEventListener(key.slice(2), value);
    else if (key === 'class') element.className = value;
    else if (key === 'value') element.value = value;
    else element.setAttribute(key, value === true ? '' : value);
  }
  element.append(...children.flat(Infinity).filter(c => c !== null && c !== undefined && c !== false));
  if (tag === 'select' && props.value !== undefined) element.value = props.value;
  return element;
}

export function icon(name) {
  const svg = document.createElementNS('http://www.w3.org/2000/svg', 'svg');
  const use = document.createElementNS('http://www.w3.org/2000/svg', 'use');
  use.setAttribute('href', 'icons.svg#' + name);
  svg.setAttribute('class', 'icon');
  svg.setAttribute('aria-hidden', 'true');
  svg.append(use);
  return svg;
}

const number = new Intl.NumberFormat('fr-FR', {maximumFractionDigits: 2});
export const money = value => number.format(value).replaceAll('\u202f', '\u00a0') + '\u00a0DH';
export const day = iso => new Date(iso).toLocaleDateString('fr-FR', {day: 'numeric', month: 'long', year: 'numeric'});
export const plural = (n, word) => `${n} ${word}${n > 1 ? 's' : ''}`;

export function stars(rating, count) {
  if (rating === null) return h('span', {class: 'muted small'}, 'Aucun avis');
  const label = number.format(Math.round(rating * 10) / 10);
  const fill = h('span', {class: 'stars-fill'}, '★★★★★');
  fill.style.width = rating * 20 + '%';
  return h('span', {class: 'rating'},
      h('span', {class: 'stars', role: 'img', 'aria-label': label + ' sur 5'}, '★★★★★', fill),
      count !== undefined && h('span', {class: 'muted small'}, `(${count})`));
}

export const picture = (image, name, size) =>
  h('span', {class: 'picture ' + size}, image ? h('img', {src: `images/${image}.webp`, alt: name, loading: 'lazy'}) : null);

let timer;
export function toast(text) {
  const element = document.getElementById('toast');
  element.textContent = text;
  element.classList.add('visible');
  clearTimeout(timer);
  timer = setTimeout(() => element.classList.remove('visible'), 3500);
}

/** Formulaire dont le bouton est desactive pendant l'envoi et qui affiche l'erreur eventuelle. */
export function form(props, submitLabel, onsubmit, ...fields) {
  const error = h('p', {class: 'error', role: 'alert'});
  const button = h('button', {class: 'primary'}, submitLabel);
  return h('form', {...props, onsubmit: async event => {
    event.preventDefault();
    error.textContent = '';
    button.disabled = true;
    try {
      await onsubmit(Object.fromEntries(new FormData(event.target)));
    } catch (e) {
      error.textContent = e.message;
    } finally {
      button.disabled = false;
    }
  }}, fields, error, button);
}

export const field = (label, name, props = {}) =>
  h('label', {}, label, h(props.tag || 'input', {name, required: true, ...props, tag: undefined}, props.options || []));
