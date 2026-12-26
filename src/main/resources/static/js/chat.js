import {api, session} from './api.js';
import {h, icon} from './dom.js';

const root = document.getElementById('chat');
const messages = h('div', {class: 'messages', 'aria-live': 'polite'});
const input = h('input', {name: 'message', maxlength: 1000, required: true, autocomplete: 'off', placeholder: 'Votre question', 'aria-label': 'Votre question'});
const send = h('button', {class: 'primary'}, 'Envoyer');
const suggestions = h('div', {class: 'suggestions'}, ['Où en est ma commande ?', 'Avez-vous un casque ?', "J'ai un code promo"]
    .map(text => h('button', {type: 'button', class: 'secondary', onclick: () => ask(text)}, text)));
const panel = h('section', {class: 'chat-panel', hidden: true, 'aria-label': 'Assistant'},
    h('header', {}, h('strong', {}, 'Assistant Hanout'),
        h('button', {class: 'icon-button', 'aria-label': "Fermer l'assistant", onclick: toggle}, icon('close'))),
    messages, suggestions,
    h('form', {onsubmit: event => { event.preventDefault(); ask(input.value.trim()); }}, input, send));

function toggle() {
  panel.hidden = !panel.hidden;
  if (!panel.hidden) input.focus();
}

function say(kind, ...content) {
  const bubble = h('div', {class: 'bubble ' + kind}, ...content);
  messages.append(bubble);
  messages.scrollTop = messages.scrollHeight;
  return bubble;
}

async function ask(text) {
  if (!text || send.disabled) return;
  suggestions.hidden = true;
  say('user', text);
  if (!session.get()) {
    say('bot', h('a', {href: '#/connexion?retour=' + encodeURIComponent(location.hash)}, 'Connectez-vous'), " pour discuter avec l'assistant.");
    return;
  }
  input.value = '';
  send.disabled = true;
  const waiting = say('bot waiting', "L'assistant écrit…");
  try {
    const {reply, toolsUsed} = await api('POST', '/chat', {message: text});
    say('bot', reply, toolsUsed.length > 0 && h('details', {}, h('summary', {}, 'Détails techniques'), h('code', {}, toolsUsed.join('\n'))));
    // L'assistant a pu modifier la commande affichee
    if (toolsUsed.length && /^#\/commandes?\b/.test(location.hash)) window.dispatchEvent(new Event('hashchange'));
  } catch (error) {
    say('bot error', error.message);
  } finally {
    waiting.remove();
    send.disabled = false;
  }
}

export function startChat() {
  say('bot', "Bonjour ! Je peux chercher un produit, suivre vos commandes ou appliquer un code promo.");
  root.append(panel, h('button', {class: 'chat-button', onclick: toggle}, icon('chat'), 'Assistant'));
}
