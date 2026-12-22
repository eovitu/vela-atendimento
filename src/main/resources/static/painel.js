import { $, SEND_ICON, SPRING, animate, api, composer, el, flip, lang, languageSwitch, live, revealWords } from './ui.js';

const AGENT = 'Marina Duarte'; // fictional: the demo has a single agent and no login
const T = {
  pt: {
    title: 'Atendimento', WAITING: 'Aguardando', HUMAN: 'Em atendimento', BOT: 'Com a assistente',
    none: { WAITING: 'Ninguém na fila.', HUMAN: 'Nenhuma conversa aberta.', BOT: 'Nenhuma conversa.' },
    nothing: 'Escolha uma conversa. Quem pede uma pessoa aparece em Aguardando.', noName: 'Cliente sem nome',
    noContact: 'contato não informado', claim: 'Assumir conversa', close: 'Encerrar', back: 'Voltar', write: 'Responder ao cliente', send: 'Enviar',
    summary: 'Resumo feito pela IA', original: 'O que o cliente escreveu', pending: 'Resumindo…', noSummary: 'Sem resumo automático. Leia o texto do cliente.',
    reason: { ADVICE: 'Pediu conselho de imigração', NOT_LISTED: 'Pergunta fora da lista', REQUESTED: 'Pediu uma pessoa', AI_UNAVAILABLE: 'A IA não respondeu' },
    offline: 'Sem conexão. Tentando de novo…', failed: 'Não deu certo. A conversa pode ter mudado; confira e tente de novo.', now: 'agora', minutes: 'min', hours: 'h',
  },
  en: {
    title: 'Conversations', WAITING: 'Waiting', HUMAN: 'In progress', BOT: 'With the assistant',
    none: { WAITING: 'Nobody in line.', HUMAN: 'No open conversations.', BOT: 'No conversations.' },
    nothing: 'Choose a conversation. People who need a person show up under Waiting.', noName: 'Unnamed customer',
    noContact: 'no contact given', claim: 'Take conversation', close: 'Close', back: 'Back', write: 'Reply to the customer', send: 'Send',
    summary: 'Summary written by AI', original: 'What the customer wrote', pending: 'Summarizing…', noSummary: 'No automatic summary. Read the customer\'s text.',
    reason: { ADVICE: 'Asked for immigration advice', NOT_LISTED: 'Question not on the list', REQUESTED: 'Asked for a person', AI_UNAVAILABLE: 'The AI did not answer' },
    offline: 'No connection. Trying again…', failed: 'That did not work. The conversation may have changed; check it and try again.', now: 'now', minutes: 'min', hours: 'h',
  },
}[lang];

const groups = {}, rows = new Map();
const drafts = new Map(); // what was typed and not sent, by conversation
let cards = [], selected = null, shown = new Map(), loaded = false;

document.title = T.title;
$('#title').textContent = T.title;
languageSwitch($('#langs'));
$('#nothing').textContent = T.nothing;
$('#claim').textContent = T.claim;
$('#close').textContent = T.close;
$('#back').textContent = '‹';
$('#back').setAttribute('aria-label', T.back);
$('#summary-title').textContent = T.summary;
$('#case-title').textContent = T.original;
$('textarea').placeholder = T.write;
$('textarea').setAttribute('aria-label', T.write);
$('.send').innerHTML = SEND_ICON;
$('.send').setAttribute('aria-label', T.send);

for (const key of ['WAITING', 'HUMAN', 'BOT']) {
  const box = el('section', `group ${key}`), heading = el('h2', '', `${T[key]} `), count = el('b', '', '0');
  const list = el('div'), none = el('p', 'none', T.none[key]);
  heading.append(count);
  box.append(heading, none, list);
  $('#groups').append(box);
  groups[key] = { list, count, none };
}
const groupOf = (card) => (card.state === 'WAITING' || card.state === 'HUMAN' ? card.state : 'BOT');

function ago(iso) {
  const minutes = Math.floor((Date.now() - new Date(iso)) / 60000);
  return minutes < 1 ? T.now : minutes < 60 ? `${minutes} ${T.minutes}` : `${Math.floor(minutes / 60)} ${T.hours}`;
}

function rowFor(card) {
  let row = rows.get(card.id);
  if (!row) {
    row = el('button', 'row');
    row.type = 'button';
    const top = el('div');
    top.append(el('strong'), el('time'));
    row.append(top, el('p'));
    row.onclick = () => select(card.id);
    rows.set(card.id, row);
  }
  $('strong', row).textContent = card.name ?? T.noName;
  $('time', row).textContent = ago(card.since);
  $('p', row).textContent = card.state === 'WAITING' ? (card.summary ?? card.caseText) : card.lastText ?? '';
  row.setAttribute('aria-current', card.id === selected);
  return row;
}

function showList() {
  const moved = [];
  flip(rows.values(), () => {
    const ids = new Set(cards.map((c) => c.id));
    for (const [id, row] of rows) if (!ids.has(id)) { row.remove(); rows.delete(id); }
    for (const [key, { list, count, none }] of Object.entries(groups)) {
      const mine = cards.filter((c) => groupOf(c) === key);
      mine.forEach((card, i) => {
        const isNew = !rows.has(card.id), row = rowFor(card);
        if (isNew) moved.push(row);
        if (list.children[i] !== row) list.insertBefore(row, list.children[i] ?? null);
      });
      none.hidden = mine.length > 0;
      if (count.textContent !== String(mine.length)) {
        count.textContent = mine.length;
        count.classList.toggle('some', mine.length > 0);
        if (loaded) animate(count, [{ transform: 'scale(1.45)' }, { transform: 'none' }], { duration: 380, easing: SPRING });
      }
    }
  });
  if (loaded) moved.forEach((row) => animate(row, [{ opacity: 0, transform: 'translateX(-18px)' }, { opacity: 1, transform: 'none' }], { duration: 320 }));
}

function showDetail({ card, messages }) {
  $('#nothing').hidden = true;
  $('#detail').hidden = false;
  $('#name').textContent = card.name ?? T.noName;
  $('#meta').textContent = [card.contact ?? (card.caseText ? T.noContact : null), T.reason[card.reason]].filter(Boolean).join('\n');
  $('#claim').hidden = card.state === 'HUMAN' || card.state === 'CLOSED';
  const mine = card.state === 'HUMAN' && card.agent === AGENT;
  $('#close').hidden = !mine;
  const form = $('#composer');
  if (mine && form.hidden) {
    form.hidden = false;
    animate(form, [{ opacity: 0, transform: 'translateY(16px)' }, { opacity: 1, transform: 'none' }], { duration: 320 });
    $('textarea').focus();
  }
  form.hidden = !mine;

  $('#brief').hidden = !card.caseText;
  $('#case').textContent = card.caseText ?? '';
  const summary = $('#summary'), text = card.summaryPending ? T.pending : card.summary ?? T.noSummary;
  if (summary.dataset.text !== text) {
    const arrived = summary.classList.contains('pending') && card.summary;
    summary.className = `summary ${card.summaryPending ? 'pending' : card.summary ? '' : 'none'}`;
    summary.dataset.text = text;
    if (arrived) revealWords(summary, text); else summary.textContent = text;
  }

  const first = shown.size === 0, thread = $('#thread'), scroll = $('#scroll');
  for (const message of messages) {
    if (shown.has(message.id)) continue;
    const item = el('li', `msg ${message.author}`);
    if (thread.lastElementChild?.classList.contains(message.author)) item.classList.add('same');
    const body = el('div', 'bubble', message.text);
    item.append(body);
    thread.append(item);
    shown.set(message.id, item);
    if (!first) {
      animate(body, [{ opacity: 0, transform: 'translateY(10px) scale(.96)' }, { opacity: 1, transform: 'none' }], { duration: 340, easing: SPRING });
      scroll.scrollTo({ top: scroll.scrollHeight, behavior: 'smooth' });
    }
  }
  if (first) scroll.scrollTop = card.state === 'WAITING' ? 0 : scroll.scrollHeight;
}

async function loadDetail() {
  const id = selected;
  if (id == null) return;
  const detail = await api(`/api/desk/conversations/${id}`);
  if (id === selected) showDetail(detail);
}

async function select(id) {
  if (id !== selected) {
    const input = $('#composer textarea');
    if (selected != null) drafts.set(selected, input.value);
    selected = id;
    $('#detail').hidden = true; // no action is possible until the right conversation is on screen
    input.value = drafts.get(id) ?? '';
    input.dispatchEvent(new Event('input'));
    shown = new Map();
    $('#thread').replaceChildren();
    $('#composer').hidden = true;
    $('#error').hidden = true;
    delete $('#summary').dataset.text;
    $('#summary').className = 'summary';
    await loadDetail();
    if (id !== selected) return;
    animate($('#detail'), [{ opacity: 0, transform: 'translateY(8px)' }, { opacity: 1, transform: 'none' }], { duration: 240 });
  }
  document.body.classList.add('open');
  for (const [key, row] of rows) row.setAttribute('aria-current', key === id);
}

async function act(path, body) {
  const id = selected;
  $('#error').hidden = true;
  try {
    await api(`/api/desk/conversations/${id}/${path}`, { agent: AGENT, ...body });
  } catch (e) {
    if (id === selected) {
      $('#error').textContent = T.failed;
      $('#error').hidden = false;
    }
    update();
    throw e;
  }
}

$('#claim').onclick = () => act('claim').catch(() => {});
$('#close').onclick = () => act('close').catch(() => {});
$('#back').onclick = () => document.body.classList.remove('open');
composer($('#composer'), (text) => {
  const id = selected;
  act('messages', { text }).catch(() => { // nothing typed is lost, and it goes back to the right conversation
    if (id !== selected) return void drafts.set(id, text);
    $('textarea').value = text;
    $('textarea').dispatchEvent(new Event('input'));
  });
});
$('#composer').hidden = true;

const update = live('/api/desk/events', async () => {
  cards = await api('/api/desk/conversations');
  showList();
  await loadDetail();
  loaded = true;
}, (connected) => { $('#connection').hidden = connected; $('#connection').textContent = T.offline; });
setInterval(() => cards.forEach((c) => { const row = rows.get(c.id); if (row) $('time', row).textContent = ago(c.since); }), 30000);
