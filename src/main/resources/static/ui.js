// Shared by the chat and the agent panel.
export const $ = (q, root = document) => root.querySelector(q);

/** Creates an element. Text always goes through textContent, so what customers write is never read as HTML. */
export function el(tag, className = '', text) {
  const node = document.createElement(tag);
  if (className) node.className = className;
  if (text != null) node.textContent = text;
  return node;
}

// ---- motion ----
const calm = matchMedia('(prefers-reduced-motion: reduce)');
export const OUT = 'cubic-bezier(.2, .8, .2, 1)';
export const SPRING = getComputedStyle(document.documentElement).getPropertyValue('--spring').trim() || OUT;

export function animate(node, frames, options) {
  if (calm.matches || document.hidden) return { finished: Promise.resolve() };
  return node.animate(frames, { easing: OUT, fill: 'backwards', ...options });
}

/** Moves elements from where they were to where they are after `change`. */
export function flip(nodes, change, duration = 320) {
  const before = new Map([...nodes].map((n) => [n, n.getBoundingClientRect()]));
  change();
  for (const [node, from] of before) {
    if (!node.isConnected) continue;
    const to = node.getBoundingClientRect();
    const x = from.left - to.left, y = from.top - to.top;
    if (x || y) animate(node, [{ transform: `translate(${x}px, ${y}px)` }, { transform: 'none' }], { duration });
  }
}

/** Swaps a text with a short vertical crossfade. */
export function swapText(node, text) {
  if (node.textContent === text) return;
  const first = !node.textContent;
  node.textContent = text;
  if (!first) animate(node, [{ opacity: 0, transform: 'translateY(6px)' }, { opacity: 1, transform: 'none' }], { duration: 280 });
}

/** Shows a text word by word. */
export function revealWords(node, text) {
  node.textContent = '';
  text.split(' ').forEach((word, i) => {
    const span = el('span', '', word);
    span.style.display = 'inline-block';
    node.append(span, ' ');
    animate(span, [{ opacity: 0, transform: 'translateY(5px)' }, { opacity: 1, transform: 'none' }], { duration: 260, delay: i * 22 });
  });
}

// ---- avatar ----
export function avatar(node) {
  node.innerHTML = `<span class="face sail"><svg viewBox="0 0 24 26" aria-hidden="true">
    <path class="main" d="M11 1v19H1.5C6 15 9.6 8.5 11 1z" fill="#fff"/><path class="jib" d="M13.5 6c1.2 6 4.3 10.7 9 14h-9z" fill="#00c8f8"/>
    <path d="M2 23.5h20" stroke="#fff" stroke-width="2" stroke-linecap="round"/></svg></span><span class="face person"></span>`;
}
export const initials = (name) => name.split(' ').filter(Boolean).map((w) => w[0]).slice(0, 2).join('').toUpperCase();

// ---- language ----
export const lang = (() => {
  const asked = new URLSearchParams(location.search).get('lang');
  const value = asked ?? localStorage.getItem('vela.lang') ?? (navigator.language.startsWith('pt') ? 'pt' : 'en');
  const known = value === 'en' ? 'en' : 'pt';
  localStorage.setItem('vela.lang', known);
  document.documentElement.lang = known === 'pt' ? 'pt-BR' : 'en';
  return known;
})();

export function languageSwitch(node) {
  for (const code of ['pt', 'en']) {
    const button = el('button', '', code.toUpperCase());
    button.type = 'button';
    button.title = code === 'pt' ? 'Português' : 'English';
    button.setAttribute('aria-pressed', code === lang);
    button.onclick = () => { localStorage.setItem('vela.lang', code); location.href = `${location.pathname}?lang=${code}`; };
    node.append(button);
  }
}

// ---- server ----
export async function api(path, body) {
  const response = await fetch(path, body === undefined ? {} : {
    method: 'POST', headers: { 'Content-Type': 'application/json' }, body: JSON.stringify(body),
  });
  if (!response.ok) throw Object.assign(new Error(`${response.status} ${path}`), { status: response.status });
  return response.headers.get('Content-Type')?.includes('json') ? response.json() : null;
}

/** Calls `refresh` now and on every change, one at a time. Reconnecting also refreshes, so nothing is missed. */
export function live(path, refresh, onConnection) {
  let running = false, again = false, failures = 0, retry;
  const source = new EventSource(path);
  const run = async () => {
    if (running) { again = true; return; }
    running = true;
    clearTimeout(retry);
    do {
      again = false;
      try {
        await refresh();
        if (failures) onConnection(true);
        failures = 0;
      } catch (e) {
        console.warn(e);
        onConnection(false, e.status === 403);
        if (e.status === 403) return void source.close(); // trying again would not change the answer
        retry = setTimeout(run, Math.min(1000 * 2 ** failures++, 15000));
      }
    } while (again);
    running = false;
  };
  source.addEventListener('changed', () => { onConnection(true); run(); });
  source.onerror = () => onConnection(false);
  run();
  return run;
}

export function composer(form, onSend) {
  const input = $('textarea', form), button = $('.send', form);
  const fit = () => {
    button.disabled = !input.value.trim();
    input.style.height = 'auto';
    input.style.height = `${input.scrollHeight + 2}px`;
  };
  input.addEventListener('input', fit);
  input.addEventListener('keydown', (e) => {
    if (e.key === 'Enter' && !e.shiftKey && !e.isComposing) { e.preventDefault(); form.requestSubmit(); }
  });
  form.addEventListener('submit', (e) => {
    e.preventDefault();
    const text = input.value.trim();
    if (!text) return;
    input.value = '';
    fit();
    onSend(text);
  });
  fit();
}
export const SEND_ICON = '<svg viewBox="0 0 20 20" fill="none" stroke="currentColor" stroke-width="2.2" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true"><path d="M10 16.5v-13M4.5 9 10 3.5 15.5 9"/></svg>';
