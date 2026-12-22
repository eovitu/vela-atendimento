import { $, SEND_ICON, SPRING, animate, api, avatar, composer, el, initials, lang, languageSwitch, live, swapText } from './ui.js';

const T = {
  pt: {
    assistant: 'Assistente virtual', calling: 'Chamando uma pessoa', waiting: 'Aguardando uma pessoa da equipe',
    human: 'Pessoa da equipe Vela Norte', closed: 'Atendimento encerrado', offline: 'Sem conexão. Tentando de novo…',
    page: document.title, about: $('meta[name=description]').content,
    title: 'Como podemos ajudar?', text: 'A assistente responde dúvidas sobre o atendimento. Para falar do seu caso, ela chama uma pessoa.',
    write: 'Escreva uma mensagem', send: 'Enviar', source: 'Resposta cadastrada: ', failed: 'Não enviada. Tentar de novo',
    busy: 'Muitas mensagens seguidas. Espere a resposta e tente de novo', denied: 'O servidor recusou o acesso',
    note: 'Demonstração. A Vela Norte é uma empresa fictícia.',
  },
  en: {
    assistant: 'Virtual assistant', calling: 'Calling a person', waiting: 'Waiting for someone from our team',
    human: 'Vela Norte team', closed: 'Conversation closed', offline: 'No connection. Trying again…',
    page: 'Vela Norte: chat support with AI and a human team (demo)', about: 'Chat support demo in Portuguese and English. The AI only sends registered answers and passes the conversation to a person when it does not know.',
    title: 'How can we help?', text: 'The assistant answers questions about our service. To talk about your case, it calls a person.',
    write: 'Write a message', send: 'Send', source: 'Registered answer: ', failed: 'Not sent. Try again',
    busy: 'Too many messages in a row. Wait for the answer and try again', denied: 'The server refused access',
    note: 'Demo. Vela Norte is a fictional company.',
  },
}[lang];

const known = localStorage.getItem('vela.session'); // a new customer has no history to wait for
const session = known ?? crypto.randomUUID();
localStorage.setItem('vela.session', session);
const base = `/api/chat/${session}`;

const thread = $('#thread'), scroll = $('#scroll'), face = $('#avatar'), start = $('#start');
const shown = new Map(); // message id -> element
const outbox = [];       // sent from this page and not yet seen in the server's list
let chat = { state: 'BOT', messages: [] }, online = true, refused = false, loaded = false, typingTimer;

document.title = T.page;
$('meta[name=description]').content = T.about;
avatar(face);
languageSwitch($('#langs'));
$('#start-title').textContent = T.title;
$('#start-text').textContent = T.text;
$('#note').textContent = T.note;
$('textarea').placeholder = T.write;
$('textarea').setAttribute('aria-label', T.write);
$('.send').innerHTML = SEND_ICON;
$('.send').setAttribute('aria-label', T.send);

const typing = el('li', 'msg typing');
const dots = el('div', 'bubble');
dots.append(el('i'), el('i'), el('i'));
typing.append(dots);
typing.setAttribute('aria-hidden', 'true');

/** Changes the thread and glides the older messages up instead of jumping. */
function glide(change) {
  const before = thread.offsetHeight;
  change();
  scroll.scrollTop = scroll.scrollHeight;
  const grown = thread.offsetHeight - before;
  if (loaded && grown > 0) animate(thread, [{ transform: `translateY(${grown}px)` }, { transform: 'none' }], { duration: 280 });
}

function bubble(message) {
  const item = el('li', `msg ${message.author}`);
  item.append(el('div', 'bubble', message.text));
  if (thread.lastElementChild?.classList.contains(message.author)) item.classList.add('same');
  if (message.topic) item.append(el('div', 'source', T.source + message.topic.toLowerCase()));
  return item;
}

function enter(item, author) {
  if (!loaded) return;
  const mine = author === 'CUSTOMER', body = $('.bubble', item), source = $('.source', item);
  if (author === 'SYSTEM') return void animate(body, [{ opacity: 0, letterSpacing: '.06em' }, { opacity: 1, letterSpacing: '0' }], { duration: 420 });
  animate(body, [{ opacity: 0 }, { opacity: 1 }], { duration: 140 });
  animate(body, [{ transform: mine ? 'translateY(14px) scale(.96)' : 'translateY(8px) scale(.94)', transformOrigin: mine ? '100% 100%' : '0 100%' },
    { transform: 'none', transformOrigin: mine ? '100% 100%' : '0 100%' }], { duration: mine ? 260 : 380, easing: SPRING });
  if (source) animate(source, [{ opacity: 0, transform: 'translateX(-6px)' }, { opacity: 1, transform: 'none' }], { duration: 220, delay: 260 });
}

function add(message) {
  const mine = (o) => message.author === 'CUSTOMER' && o.text === message.text;
  let waiting = outbox.findIndex((o) => mine(o) && !o.failed);
  if (waiting < 0) waiting = outbox.findIndex(mine); // it arrived, only the confirmation was lost
  if (waiting >= 0) {
    const { item } = outbox.splice(waiting, 1)[0];
    $('.failed', item)?.remove();
    shown.set(message.id, item);
    return;
  }
  const item = bubble(message);
  glide(() => { typing.remove(); thread.append(item); });
  enter(item, message.author);
  shown.set(message.id, item);
}

function showTyping(on) {
  clearTimeout(typingTimer);
  face.classList.toggle('thinking', on);
  if (!on) return typing.remove();
  if (typing.isConnected && typing === thread.lastElementChild) return;
  // Short waits do not deserve an indicator: it would only flicker.
  typingTimer = setTimeout(() => {
    glide(() => thread.append(typing));
    animate(dots, [{ opacity: 0, transform: 'scale(.8)', transformOrigin: '0 100%' }, { opacity: 1, transform: 'none', transformOrigin: '0 100%' }], { duration: 200 });
  }, 220);
}

function showState() {
  const human = chat.state === 'HUMAN';
  if (human) $('.person', face).textContent = initials(chat.agent);
  face.classList.toggle('human', human);
  face.classList.toggle('calling', ['ASK_NAME', 'ASK_CONTACT', 'ASK_CASE', 'WAITING'].includes(chat.state));
  swapText($('#name'), human ? chat.agent : 'Vela Norte');
  swapText($('#status'), !online ? (refused ? T.denied : T.offline)
    : { BOT: T.assistant, WAITING: T.waiting, HUMAN: T.human, CLOSED: T.closed }[chat.state] ?? T.calling);
}

const pause = (ms) => new Promise((done) => setTimeout(done, ms));

async function refresh() {
  chat = await api(base);
  const ids = new Set(chat.messages.map((m) => m.id));
  for (const [id, item] of shown) if (!ids.has(id)) { item.remove(); shown.delete(id); } // a new conversation started
  const fresh = chat.messages.filter((m) => !shown.has(m.id));
  if (fresh.length) start.hidden = true;
  let previous;
  for (const message of fresh) {
    if (loaded && previous && previous !== 'CUSTOMER') await pause(260); // two replies in a row arrive as two
    if (message.author === 'SYSTEM') showState();
    add(message);
    previous = message.author;
  }
  showState();
  showTyping(chat.typing || outbox.some((o) => !o.failed) && ['BOT', 'ASK_NAME', 'ASK_CONTACT', 'ASK_CASE'].includes(chat.state));
  if (!loaded && !fresh.length && !outbox.length) await showStart();
  loaded = true;
}

async function showStart() {
  start.hidden = false; // the title does not wait for the server
  if ($('#suggestions').children.length) return;
  const questions = await api(`/api/chat/suggestions?lang=${lang.toUpperCase()}`);
  if (start.hidden || $('#suggestions').children.length) return;
  $('#suggestions').replaceChildren(...questions.slice(0, 4).map(({ question }) => {
    const button = el('button', '', question);
    button.type = 'button';
    button.onclick = () => send(question);
    return button;
  }));
  // Only moves. Starting transparent would leave the screen empty when the browser holds the animation.
  [...$('#suggestions').children].forEach((node, i) =>
    animate(node, [{ transform: `translateY(${12 + i * 8}px)` }, { transform: 'none' }], { duration: 420 }));
}

async function deliver(entry) {
  entry.failed = false;
  $('.failed', entry.item)?.remove();
  try {
    await api(`${base}/messages`, { id: entry.id, text: entry.text });
  } catch (e) {
    if (!outbox.includes(entry)) return; // already confirmed by the server's list
    entry.failed = true;
    if (e.status !== 429) showTyping(false);
    if (e.status === 403) return void entry.item.append(el('div', 'failed', T.denied));
    const retry = el('button', 'failed', e.status === 429 ? T.busy : T.failed);
    retry.type = 'button';
    retry.onclick = () => deliver(entry); // same id: the server ignores it if the first try arrived
    entry.item.append(retry);
    scroll.scrollTop = scroll.scrollHeight;
  }
}

async function send(text) {
  if (!start.hidden) {
    await animate(start, [{ opacity: 1 }, { opacity: 0, transform: 'translateY(-10px)' }], { duration: 160 }).finished;
    start.hidden = true;
  }
  const item = bubble({ author: 'CUSTOMER', text });
  glide(() => { typing.remove(); thread.append(item); });
  enter(item, 'CUSTOMER');
  const entry = { id: crypto.randomUUID(), text, item };
  outbox.push(entry);
  if (!['WAITING', 'HUMAN'].includes(chat.state)) showTyping(true);
  deliver(entry);
}

// Keeps the last message in view when the phone keyboard opens.
new ResizeObserver(() => { scroll.scrollTop = scroll.scrollHeight; }).observe(scroll);

composer($('#composer'), send);
showState();
if (!known) showStart().catch(() => {}); // refresh tries again
live(`${base}/events`, refresh, (connected, denied) => { refused = denied; if (online !== connected) { online = connected; showState(); } });
if (matchMedia('(pointer: fine)').matches) $('textarea').focus();
