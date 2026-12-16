/*
 * The demo page. It talks to the Spring Boot API with fetch() and listens to the live steps with EventSource
 * (Server-Sent Events). Every text that comes from the server or from the visitor is written with textContent,
 * never as HTML.
 */
(() => {
  'use strict';

  // Where the API lives. Same server by default; the page on another site sets window.DEMO_CONFIG first.
  const CONFIG = Object.assign({
    api: '',
    githubUrl: 'https://github.com/saftamaria/ai-order-flow-demo',
    donateUrl: '',   // "Buy me a coffee": the button shows once this is filled in
    aiPagesUrl: ''
  }, window.DEMO_CONFIG || {});

  const STEPS = ['Order received', 'Validated', 'Saved', 'Stock check', 'AI agent decision', 'Simulated payment',
    'Stock reserved', 'Warehouse', 'Shipping', 'Customer notified', 'Completed'];
  // How long each step stays on screen at least, so the robot has time to act it out.
  // About 10 s a step (the whole order about 2 minutes), so each act and its explanation can be followed.
  const MIN_STEP_MS = 10000;
  const RUNNING_MS = 1500;
  const SKIPPED_MS = 6000;
  // A click on a finished step pauses the run; it carries on by itself after this long, or at "Continue now".
  const PAUSE_MS = 60000;

  const $ = (id) => document.getElementById(id);
  const reduceMotion = window.matchMedia('(prefers-reduced-motion: reduce)').matches;
  const sleep = (ms) => new Promise((r) => setTimeout(r, reduceMotion ? Math.min(ms, 400) : ms));

  // ?embed=1: the page sits in an iframe on another site. The demo's own header is hidden, and the parent page
  // is told the height (so it can size the iframe) and where to scroll, because it owns the scrollbar.
  const EMBED = new URLSearchParams(window.location.search).has('embed');
  function reveal(el) {
    if (EMBED) {
      window.parent.postMessage({ type: 'aod-scroll', top: Math.round(el.getBoundingClientRect().top + window.scrollY) }, '*');
      return;
    }
    el.scrollIntoView({ behavior: reduceMotion ? 'auto' : 'smooth', block: 'start' });
  }
  if (EMBED) {
    document.documentElement.classList.add('is-embed');
    // Measure the demo itself: the document is never shorter than the iframe, so it could only ever grow.
    const box = document.getElementById('demo');
    const tell = () => window.parent.postMessage({ type: 'aod-height', height: Math.ceil(box.getBoundingClientRect().height) }, '*');
    new ResizeObserver(tell).observe(box);
    window.addEventListener('load', tell);
  }

  let products = [];
  let remaining = null;

  // ---------- API ----------
  async function api(path, options) {
    const res = await fetch(CONFIG.api + path, Object.assign({ headers: { 'Content-Type': 'application/json' } }, options));
    let body = null;
    try { body = await res.json(); } catch (e) { /* empty body */ }
    return { status: res.status, body };
  }

  async function wake() {
    for (let i = 0; i < 40; i++) {
      try {
        const r = await api('/api/health');
        if (r.status === 200) return true;
      } catch (e) { /* still asleep */ }
      await sleep(3000);
    }
    $('wake').querySelector('p').textContent = 'The demo server is not answering right now. Please try again later.';
    return false;
  }

  // ---------- Shop ----------
  function euro(cents) { return '€' + (cents / 100).toFixed(2); }

  // What the shop page shows for each product. Stock and prices come from the server; this is only the
  // shop window: photos (made for this demo, no real brand), a tagline and a few points.
  const CATALOG = {
    'star-projector': {
      crumb: 'Galaxy projectors',
      tagline: 'A night light that fills the ceiling with stars, planets and nebulae.',
      bullets: ['Projects onto the ceiling or a wall, up to about 3 m away', 'Flexible stem turns 360°, focus ring on the lens',
        'USB powered: a phone charger or a laptop is enough', 'Comes with 3 slides; the 24-scene pack is sold separately'],
      images: [['img/projector.jpg', 'The white star projector on its flexible stem'],
        ['img/room.jpg', 'The projector on a bedside table, a galaxy on the bedroom ceiling'],
        ['img/insert.jpg', 'A slide going into the projector'], ['img/slides.jpg', 'The 24 slides of the extra pack']],
      hint: 'Try 3 projectors for the usual path, or 9 to see the agent stop a big order.'
    },
    'slide-pack': {
      crumb: 'Accessories',
      tagline: '24 new scenes for the galaxy star projector.',
      bullets: ['Moon, planets, nebulae, galaxies and auroras', 'Fits the galaxy star projector', 'Slide in, turn the focus ring, done'],
      images: [['img/slides.jpg', 'The 24 round slides of the pack'], ['img/insert.jpg', 'A slide going into the projector']],
      hint: 'Small orders of slide packs go straight through; 8 or more are checked by a person first.'
    }
  };
  let current = null;

  function renderProducts() {
    const box = $('products');
    box.textContent = '';
    products.forEach((p, i) => {
      const label = document.createElement('label');
      label.className = 'pick';
      const input = document.createElement('input');
      input.type = 'radio';
      input.name = 'productId';
      input.value = p.id;
      input.checked = current ? p.id === current : i === 0;
      input.addEventListener('change', () => showProduct(p.id));
      const img = document.createElement('img');
      const info = CATALOG[p.id];
      img.src = info ? info.images[0][0] : '';
      img.alt = '';
      img.width = 52;
      img.height = 52;
      const name = document.createElement('span');
      name.className = 'pick__name';
      name.textContent = p.name;
      const price = document.createElement('span');
      price.className = 'pick__price';
      price.textContent = euro(p.priceCents);
      label.append(input, img, name, price);
      box.append(label);
    });
    showProduct(current && products.some((p) => p.id === current) ? current : (products[0] || {}).id);
  }

  function showImage(src, alt) {
    $('main-img').src = src;
    $('main-img').alt = alt;
    document.querySelectorAll('.pdp__thumb').forEach((t) => t.setAttribute('aria-current', String(t.dataset.src === src)));
  }

  function showProduct(id) {
    const p = products.find((x) => x.id === id);
    if (!p) return;
    current = id;
    const info = CATALOG[id] || { crumb: '', tagline: '', bullets: [], images: [], hint: '' };
    $('crumb').textContent = info.crumb;
    $('p-title').textContent = p.name;
    $('p-tagline').textContent = info.tagline;
    const ul = $('p-bullets');
    ul.textContent = '';
    info.bullets.forEach((b) => { const li = document.createElement('li'); li.textContent = b; ul.append(li); });
    const thumbs = $('thumbs');
    thumbs.textContent = '';
    info.images.forEach(([src, alt], i) => {
      const b = document.createElement('button');
      b.type = 'button';
      b.className = 'pdp__thumb';
      b.dataset.src = src;
      b.setAttribute('aria-label', 'Photo ' + (i + 1) + ': ' + alt);
      const im = document.createElement('img');
      im.src = src;
      im.alt = '';
      b.append(im);
      b.addEventListener('click', () => showImage(src, alt));
      thumbs.append(b);
    });
    if (info.images.length) showImage(info.images[0][0], info.images[0][1]);
    $('p-price').textContent = euro(p.priceCents);
    const stock = $('p-stock');
    stock.className = 'pdp__stock' + (p.inStock === 0 ? ' is-out' : p.inStock <= p.lowStockThreshold ? ' is-low' : '');
    stock.textContent = p.inStock === 0 ? 'Out of stock · you can still order, it ships after the restock'
      : p.inStock <= p.lowStockThreshold ? 'Only a few left' : 'In stock';
    $('hint').textContent = info.hint;
  }

  function showTries() {
    const el = $('tries');
    if (remaining === null) { el.textContent = ''; return; }
    el.textContent = remaining === 0 ? 'No demo tries left from this connection.'
      : remaining === 1 ? 'You have 1 demo try left.' : 'You have ' + remaining + ' demo tries.';
    $('place').disabled = remaining === 0;
  }

  async function refreshShop() {
    const [p, l] = await Promise.all([api('/api/products'), api('/api/limits/me')]);
    products = p.body || [];
    remaining = l.body ? l.body.remaining : null;
    renderProducts();
    showTries();
  }

  function clearErrors() {
    document.querySelectorAll('.field-error').forEach((e) => { e.textContent = ''; });
  }

  function showLimit(body) {
    $('limit-title').textContent = (body && body.title) || 'You have used both demo tries from this connection.';
    $('limit-text').textContent = (body && body.message) || 'To protect the demo, each IP address gets 2 test orders per 24 hours. You can download the code from GitHub and run it on your own computer with no limits.';
    $('limit').hidden = false;
    $('place').disabled = true;
    reveal($('limit'));
  }

  async function submit(ev) {
    ev.preventDefault();
    clearErrors();
    const form = ev.target;
    if (!form.customerName.value.trim()) {
      document.querySelector('.field-error[data-for="customerName"]').textContent = 'Type a name first: any made-up one is fine.';
      form.customerName.focus();
      return;
    }
    const data = {
      productId: current || '',
      quantity: Number(form.quantity.value),
      customerName: form.customerName.value.trim()
    };
    $('place').disabled = true;
    let r;
    try {
      r = await api('/api/orders', { method: 'POST', body: JSON.stringify(data) });
    } catch (e) {
      $('tries').textContent = 'The server did not answer. Please try again.';
      $('place').disabled = false;
      return;
    }
    if (r.status === 201) {
      remaining = r.body.remaining;
      startRun(r.body.orderId, data);
      return;
    }
    $('place').disabled = false;
    if (r.status === 429) { remaining = 0; showTries(); showLimit(r.body); return; }
    if (r.status === 400 && r.body && r.body.fields) {
      Object.entries(r.body.fields).forEach(([field, msg]) => {
        const el = document.querySelector('.field-error[data-for="' + field + '"]');
        if (el) el.textContent = msg;
      });
      return;
    }
    $('tries').textContent = (r.body && r.body.message) || 'Something went wrong. Please try again.';
  }

  // ---------- Processing screen ----------
  // What each step is called in Java and Spring vocabulary.
  const JAVA_TERMS = {
    1: 'REST endpoint: @PostMapping in a @RestController. Jackson deserializes the JSON body into a Java record.',
    2: 'Bean Validation (Jakarta Validation): @Valid with @NotBlank, @Min, @Max and @Size, then a lookup in the database.',
    3: 'Persistence with JPA: a Spring Data JpaRepository, and Hibernate writes the INSERT.',
    4: 'Read-only transaction: @Transactional(readOnly = true) around a SELECT.',
    5: 'LLM call through the Anthropic Java SDK: structured output mapped to a Java record, then checked against the rules (a guard rail).',
    6: 'Integration with an external API, stubbed: a payment gateway simulator, a Spring @Component.',
    7: 'Atomic conditional UPDATE (compare-and-set) inside @Transactional, so two orders can never take the same last item.',
    8: 'Service layer (@Service): the picking list is a plain domain object.',
    9: 'Adapter for an external courier API, stubbed: it returns a tracking number (AWB).',
    10: 'Message composition. In production it goes on a message queue (asynchronous messaging, e.g. JMS or RabbitMQ).',
    11: 'Virtual threads (Java 21, Project Loom) run the pipeline; Server-Sent Events (SseEmitter) stream every step to the browser.'
  };

  const seen = {};                                   // the finished event of each step, for replays
  const scene = { before: 0, after: null };          // shelf contents before and after step 7

  function buildTimeline() {
    const ol = $('timeline');
    ol.textContent = '';
    STEPS.forEach((title, i) => {
      const li = document.createElement('li');
      li.className = 'dot';
      li.dataset.step = String(i + 1);
      const b = document.createElement('button');
      b.type = 'button';
      b.className = 'dot__btn';
      b.disabled = true;
      b.setAttribute('aria-label', 'Step ' + (i + 1) + ': ' + title + ', not reached yet');
      const n = document.createElement('span');
      n.className = 'dot__n';
      n.textContent = String(i + 1);
      const t = document.createElement('span');
      t.className = 'dot__t';
      t.textContent = title;
      b.append(n, t);
      b.addEventListener('click', () => replay(i + 1));
      li.append(b);
      ol.append(li);
    });
  }

  function setDot(step, status) {
    const li = $('timeline').querySelector('[data-step="' + step + '"]');
    if (!li) return;
    li.className = 'dot is-' + status.toLowerCase() + (li.classList.contains('is-current') ? ' is-current' : '');
    if (status !== 'RUNNING') {
      const b = li.querySelector('button');
      b.disabled = false;
      b.setAttribute('aria-label', 'Play step ' + step + ' again: ' + STEPS[step - 1]);
    }
    $('timeline').style.setProperty('--fill', String(Math.max(0, step - (status === 'RUNNING' ? 1 : 0)) / 11));
  }

  function markCurrent(step) {
    $('timeline').querySelectorAll('.dot').forEach((li) => {
      const on = li.dataset.step === String(step);
      li.classList.toggle('is-current', on);
      const b = li.querySelector('button');
      if (on) b.setAttribute('aria-current', 'step'); else b.removeAttribute('aria-current');
    });
  }

  function replay(step) {
    const ev = seen[step];
    if (!ev) return;
    explain(ev);
    markCurrent(step);
    act(step, ev, false);
    if (running) pause(step);
  }

  // ---------- Pause after a click on a step ----------
  let running = false;
  let pauseUntil = 0;
  let pauseTick = null;

  function pause(step) {
    pauseUntil = Date.now() + PAUSE_MS;
    $('pause-text').textContent = 'Paused on step ' + step + '. The order carries on by itself in ';
    $('pause').hidden = false;
    countdown();
    clearInterval(pauseTick);
    pauseTick = setInterval(countdown, 1000);
  }

  function countdown() {
    const left = Math.max(0, Math.ceil((pauseUntil - Date.now()) / 1000));
    $('pause-left').textContent = left + ' s';
    if (!left) resume();
  }

  function resume() {
    pauseUntil = 0;
    clearInterval(pauseTick);
    pauseTick = null;
    $('pause').hidden = true;
  }

  // The run waits here while it is paused.
  async function whilePaused() {
    while (pauseUntil && Date.now() < pauseUntil) await new Promise((r) => setTimeout(r, 250));
  }

  // What each step means, in plain words, for anybody (the purple card). The server's own sentence for this order
  // goes under it; the Java side is in the dark card below.
  const OPS_WORDS = {
    1: 'The shop sends your order to the server: which product, how many, and the name you typed. The server gives it an order number straight away.',
    2: 'Before anything else, the server checks that the order makes sense: a real product, a sensible quantity, a name. A bad order stops here, before it costs anything.',
    3: 'The order is written into the shop\'s database, so it cannot get lost, even if something fails later.',
    4: 'The server counts what is on the shelf for this product. Nothing is taken yet; it only looks.',
    5: 'An AI agent reads the order, the stock and the shop\'s rules, then picks what to do: ship it, suggest an extra item, split it, wait for the restock or hand it to a person. The code lets it choose only from those options.',
    6: 'The payment is authorised. In the demo a pretend bank says yes: there is no card and no money involved.',
    7: 'The items are taken off the shelf for this order, so nobody else can buy the same last piece at the same moment.',
    8: 'The warehouse gets a picking list: which shelf, which product, how many, and which box to use.',
    9: 'A courier label with a tracking number (AWB) is made, and the parcel is ready to be picked up.',
    10: 'The customer gets an e-mail with the order and the tracking number. In the demo it is written, not sent.',
    11: 'The order is closed and the run is summed up. Every step above ran by itself, on the server, in seconds.'
  };

  function explain(ev) {
    $('ex-step').textContent = 'Step ' + ev.step + ' · ' + ev.title
      + (ev.status === 'RUNNING' ? ' · running…' : ev.status === 'SKIPPED' ? ' · skipped' : '');
    $('ex-what').textContent = OPS_WORDS[ev.step] || '';
    $('ex-now').hidden = !ev.explanation;
    $('ex-now-label').textContent = ev.status === 'RUNNING' ? 'Right now:' : ev.status === 'SKIPPED' ? 'Skipped in this order:' : 'In this order:';
    $('ex-now-text').textContent = ev.explanation || '';
    $('ex-term').textContent = JAVA_TERMS[ev.step] || '';
    $('ex-class').textContent = ev.javaClass || '';
    $('ex-technical').textContent = ev.technical
      || (ev.status === 'RUNNING' ? 'The server is running ' + (ev.javaClass || 'this step') + '…' : ev.explanation || 'This step was skipped.');
    $('ex-json').textContent = JSON.stringify(ev.data || {}, null, 2);
    const mode = $('ex-mode');
    if (ev.aiMode) {
      mode.hidden = false;
      mode.textContent = 'AI mode: ' + ev.aiMode + ' · ' + (MODE_WORDS[ev.aiMode] || '');
    } else {
      mode.hidden = true;
    }
  }

  function thought(text) {
    const t = $('thought');
    t.textContent = text || '';
    t.classList.toggle('is-on', Boolean(text));
  }

  // ---------- The robot acts out each step ----------
  let actToken = 0;
  let timers = [];
  const rnd = (a, b) => a + Math.random() * (b - a);

  function later(fn, ms) {
    const token = actToken;
    timers.push(setTimeout(() => { if (token === actToken) fn(); }, reduceMotion ? 0 : ms));
  }

  // Adds a short-lived effect (a symbol, a dollar, a message). Text goes in with textContent.
  function spawn(parent, cls, text, vars, life) {
    const el = document.createElement('span');
    el.className = cls;
    if (text) el.textContent = text;
    Object.entries(vars || {}).forEach(([k, v]) => el.style.setProperty('--' + k, String(v)));
    parent.append(el);
    setTimeout(() => el.remove(), reduceMotion ? 300 : (life || 2000));
    return el;
  }

  function setShelf(n) {
    const boxes = $('shelf-boxes');
    boxes.textContent = '';
    for (let i = 0; i < Math.min(n, 12); i++) {
      const b = document.createElement('span');
      b.className = 'box';
      boxes.append(b);
    }
  }

  function resetScene(step, running) {
    actToken++;
    timers.forEach(clearTimeout);
    timers = [];
    $('robot-fx').textContent = '';
    $('floaters').textContent = '';
    thought('');
    const wh = $('warehouse');
    ['ship', 'van', 'won', 'hold'].forEach((k) => { delete wh.dataset[k]; });
    // Back to 0 and forward again, so the CSS animations of this step start over on a replay.
    wh.dataset.act = '0';
    void wh.offsetWidth;
    wh.dataset.act = String(step);
    wh.dataset.phase = running ? 'running' : 'done';
  }

  // Plays one step on the warehouse scene and returns how long its animation lasts, in ms.
  function act(step, ev, running) {
    resetScene(step, running);
    const d = (ev && ev.data) || {};
    setShelf(step < 7 || scene.after === null ? scene.before : scene.after);
    if (ev && ev.status === 'SKIPPED') { thought('Skipped'); return 900; }
    if (step === 5) {
      symbols(running ? 12000 : 1500);
      if (!running) later(() => thought(DECISION_WORDS[d.decision] || d.decision || ''), 1500);
      return running ? 0 : 2400;
    }
    if (running) return 0;
    switch (step) {
      case 1: spawn($('robot-fx'), 'fx-bang', '!', null, 2600); return 2000;
      case 2: return 2000;
      case 3: return 2000;
      case 4: return countBoxes();
      case 6: money(); return 2400;
      case 7: return d.before > d.after ? takeFromShelf(d.before, d.after) : 600;
      case 8: phoneCall(d); return 2800;
      case 9: drive(); return 4400;
      case 10: pigeon(); return 2900;
      case 11: return finale(d);
      default: return 0;
    }
  }

  function countBoxes() {
    const boxes = [...$('shelf-boxes').children];
    const total = scene.before;
    boxes.forEach((b, i) => later(() => {
      b.dataset.n = i === boxes.length - 1 && total > boxes.length ? String(total) : String(i + 1);
    }, 600 + i * 300));
    return 600 + boxes.length * 300 + 500;
  }

  function symbols(ms) {
    const fx = $('robot-fx');
    const chars = '#$%&!????????';
    for (let i = 0; i < Math.round(ms / 85); i++) {
      later(() => {
        const c = chars[Math.floor(Math.random() * chars.length)];
        spawn(fx, 'fx-sym' + (c === '?' ? ' is-q' : ''), c,
          { x: rnd(-60, 70).toFixed(0) + 'px', y: rnd(-80, 0).toFixed(0) + 'px', r: rnd(-35, 35).toFixed(0) + 'deg', s: rnd(0.8, 1.7).toFixed(2) }, 1300);
      }, i * 85);
    }
  }

  function money() {
    const fx = $('robot-fx');
    for (let i = 0; i < 18; i++) {
      later(() => spawn(fx, 'fx-bill', '$', {
        dx: rnd(-170, 170).toFixed(0) + 'px', dy: rnd(-230, -70).toFixed(0) + 'px',
        r: rnd(-260, 260).toFixed(0) + 'deg', t: rnd(1.2, 1.8).toFixed(2) + 's'
      }, 2000), 200 + i * 110);
    }
  }

  function takeFromShelf(before, after) {
    setShelf(before);
    const n = Math.min(before - after, 10);
    for (let k = 0; k < n; k++) {
      later(() => {
        spawn($('floaters'), 'floater', '−1', { x: rnd(15, 65).toFixed(0) + '%' }, 1700);
        setShelf(before - Math.round((k + 1) * (before - after) / n));
      }, 500 + k * 450);
    }
    return 500 + n * 450 + 600;
  }

  function phoneCall(d) {
    const fx = $('robot-fx');
    const line = (d.pickList && d.pickList[0]) || {};
    const msgs = ['Hello, packing?', line.shelf ? 'Shelf ' + line.shelf : 'Which shelf?',
      line.quantity ? line.quantity + ' to pack' : 'Pack it', d.box ? 'Box size ' + d.box : 'OK!'];
    msgs.forEach((m, i) => later(() => spawn(fx, 'fx-msg', m, { x: (i % 2 ? 8 : 0) + 'px' }, 1600), 400 + i * 600));
    for (let i = 0; i < 7; i++) later(() => spawn(fx, 'fx-wave', ')', null, 1000), 200 + i * 360);
  }

  function drive() {
    const wh = $('warehouse');
    wh.dataset.ship = 'carry';                        // the robot takes the labelled box
    later(() => { wh.dataset.van = 'in'; }, 300);     // the van backs in, beeping
    later(() => { wh.dataset.ship = 'load'; }, 1700); // walks to the van
    later(() => { wh.dataset.ship = 'loaded'; }, 2600);
    later(() => { wh.dataset.van = 'gone'; }, 3100);  // and off it goes
    return 4400;
  }

  const PIGEON = '<svg viewBox="0 0 64 48" width="58" height="44" aria-hidden="true">'
    + '<path d="M3 21l14-4v11z" fill="#8f8aa6"/><ellipse cx="28" cy="24" rx="16" ry="10" fill="#c9c5d9"/>'
    + '<circle cx="45" cy="15" r="7" fill="#c9c5d9"/><path d="M39 20q5 4 9 0" fill="none" stroke="#5fd3a8" stroke-width="2.6"/>'
    + '<circle cx="47" cy="13.5" r="1.7" fill="#1b1830"/><path d="M51 14l7 2-7 2z" fill="#f2a33a"/>'
    + '<path class="pg-wing" d="M19 21C21 6 35 2 40 8c-4 6-10 12-21 14z" fill="#8f8aa6"/>'
    + '<path d="M27 33v3M31 33v3" stroke="#f2a33a" stroke-width="1.6"/>'
    + '<rect x="22" y="35" width="14" height="10" rx="1.5" fill="#fff"/><path d="M22 36l7 5 7-5" fill="none" stroke="#a58cff" stroke-width="1.6"/>'
    + '</svg>';

  function pigeon() {
    later(() => {
      const bird = spawn($('robot-fx'), 'fx-pigeon', '', null, 2800);
      bird.innerHTML = PIGEON;                         // a fixed drawing from this file, no outside text
    }, 300);
  }

  function finale(d) {
    const wh = $('warehouse');
    if (d.status === 'ON_HOLD') {
      wh.dataset.hold = 'true';
      thought('Over to a human ✋');
      return 2200;
    }
    wh.dataset.won = 'true';
    const fx = $('robot-fx');
    const colors = ['#ffd166', '#a58cff', '#6fd6ff', '#5fd39a', '#ff6b9a'];
    for (let i = 0; i < 26; i++) {
      later(() => spawn(fx, 'fx-confetti', '', {
        x: rnd(-170, 230).toFixed(0) + 'px', r: rnd(-400, 400).toFixed(0) + 'deg', c: colors[i % colors.length],
        t: rnd(1.4, 2.2).toFixed(2) + 's'
      }, 2400), 500 + i * 40);
    }
    return 3200;
  }

  const DECISION_WORDS = {
    APPROVE: 'Approve ✓', SUGGEST_BUNDLE: 'Add slides?', SPLIT_SHIPMENT: 'Split it', BACKORDER: 'Wait for stock',
    MANUAL_REVIEW: 'Ask a human'
  };

  const MODE_WORDS = {
    LIVE: 'a Claude model decided just now',
    CACHED: 'the model decided this same situation earlier; its answer is reused',
    SIMULATED: 'fixed shop rules, no model was called'
  };
  const FINAL_NOTES = {
    LIVE: 'Step 5 was decided by a real Claude model (mode LIVE). The code gave it only numbers and product ids, then checked its answer against the shop rules before using it.',
    CACHED: 'Step 5 reused an answer the Claude model gave earlier for exactly the same situation (mode CACHED), so this order cost nothing.',
    SIMULATED: 'Step 5 was decided by the fixed shop rules (mode SIMULATED). The panel above says why: the model is off, today\'s AI budget is used up, or its answer was not usable.'
  };

  const DECISION_NAMES = {
    APPROVE: 'Approved', SUGGEST_BUNDLE: 'Approved, with the slide pack suggested', SPLIT_SHIPMENT: 'Split shipment',
    BACKORDER: 'Ships after the restock', MANUAL_REVIEW: 'Sent to a person for review'
  };

  async function play(ev, ctx) {
    setDot(ev.step, ev.status);
    explain(ev);
    markCurrent(ev.step);
    if (ev.status === 'RUNNING') {
      act(ev.step, ev, true);
      await sleep(RUNNING_MS);
      return;
    }
    seen[ev.step] = ev;
    const d = ev.data || {};
    if (ev.step === 4 && d.inStock !== undefined) scene.before = d.inStock;
    if (ev.step === 7 && d.after !== undefined) scene.after = d.after;
    const ms = act(ev.step, ev, false);
    if (ev.step === 11) ctx.final = ev;
    await sleep(Math.max(ev.status === 'SKIPPED' ? SKIPPED_MS : MIN_STEP_MS, ms + 600));
  }

  function addRow(dl, k, v) {
    const dt = document.createElement('dt');
    dt.textContent = k;
    const dd = document.createElement('dd');
    dd.textContent = v;
    dl.append(dt, dd);
  }

  function showFinal(ev) {
    const d = (ev && ev.data) || {};
    $('final-title').textContent = ev ? ev.explanation : 'The order stopped.';
    const dl = $('final-sum');
    dl.textContent = '';
    addRow(dl, 'Order', d.orderId || '');
    addRow(dl, 'Status', d.status || '');
    addRow(dl, 'Agent decision', (DECISION_NAMES[d.decision] || d.decision || '') + (d.aiMode ? ' · mode ' + d.aiMode : ''));
    addRow(dl, 'Items taken from the shelf', String(d.reserved ?? 0) + ' of ' + String(d.quantity ?? ''));
    if (d.awb) addRow(dl, 'Tracking number', d.awb);
    if (d.totalSeconds !== undefined) addRow(dl, 'Server time, all 11 steps', d.totalSeconds.toFixed(1) + ' s');
    $('final-note').textContent = FINAL_NOTES[d.aiMode] || '';
    $('final').hidden = false;
    $('again').hidden = remaining === 0;
    reveal($('final'));
  }

  function startRun(orderId, data) {
    $('shop').hidden = true;
    $('limit').hidden = true;
    $('run').hidden = false;
    $('final').hidden = true;
    const product = products.find((p) => p.id === data.productId);
    Object.keys(seen).forEach((k) => { delete seen[k]; });
    scene.before = product ? product.inStock : 0;
    scene.after = null;
    resetScene(0, false);
    setShelf(scene.before);
    $('thanks').textContent = 'Thank you, ' + data.customerName + '. Order ' + orderId + ' is on its way through the backend.';
    buildTimeline();
    resume();
    running = true;
    reveal($('run'));

    const queue = [];
    let wake = null;
    let closed = false;
    let polling = false;
    // How many events arrived so far: the server's list of steps holds the same events in the same order,
    // so after a dropped stream only the ones past this count are new (queue.length counts the unplayed ones).
    let received = 0;
    const isFinal = (ev) => ev.step === 11 && ev.status !== 'RUNNING';
    const nudge = () => { if (wake) { wake(); wake = null; } };
    const source = new EventSource(CONFIG.api + '/api/orders/' + encodeURIComponent(orderId) + '/events');
    source.addEventListener('step', (e) => {
      const ev = JSON.parse(e.data);
      queue.push(ev);
      received++;
      if (isFinal(ev)) { closed = true; source.close(); }
      nudge();
    });
    source.onerror = () => {
      if (closed) return;
      // The stream dropped (a proxy timeout, a phone going to sleep): read the order from the server every few
      // seconds until its last step, instead of waiting forever or stopping halfway while it still runs.
      source.close();
      closed = true;
      polling = true;
      (async () => {
        for (let i = 0; i < 40; i++) {
          let steps = null;
          try {
            const r = await api('/api/orders/' + encodeURIComponent(orderId));
            if (r.status === 404) break;
            steps = (r.body && r.body.steps) || [];
          } catch (e) { /* offline for a moment: ask again */ }
          if (steps) {
            steps.slice(received).forEach((ev) => queue.push(ev));
            received = Math.max(received, steps.length);
            nudge();
            if (steps.length && isFinal(steps[steps.length - 1])) break;
          }
          await sleep(3000);
        }
        polling = false;
        nudge();
      })();
    };

    (async () => {
      const ctx = { final: null };
      for (;;) {
        if (!queue.length) {
          if (closed && !polling) {
            await sleep(400);
            if (!queue.length) break;
          }
          await new Promise((r) => { wake = r; setTimeout(r, 4000); });
          continue;
        }
        await whilePaused();
        const ev = queue.shift();
        await play(ev, ctx);
        if (ctx.final) break;
      }
      running = false;
      resume();
      showFinal(ctx.final);
    })();
  }

  function links() {
    document.querySelectorAll('[data-links]').forEach((box) => {
      box.textContent = '';
      // External links open in a new tab: inside the iframe on another site they would otherwise load in the frame.
      const add = (href, text, cls, label) => {
        if (!href) return null;
        const a = document.createElement('a');
        a.href = href;
        a.className = 'btn ' + cls;
        a.target = '_blank';
        a.rel = 'noopener';
        a.textContent = text;
        if (label) a.setAttribute('aria-label', label);
        box.append(a);
        return a;
      };
      add(CONFIG.githubUrl, 'See it on GitHub', 'btn--primary', 'See it on GitHub (opens in a new tab)');
      const coffee = add(CONFIG.donateUrl, 'Buy me a coffee', 'btn--ghost',
        'Buy me a coffee: support this free demo (opens in a new tab)');
      // Embedded on a site with Google Analytics: tell the page, which sends the event itself.
      if (coffee && EMBED) {
        coffee.addEventListener('click', () => window.parent.postMessage({ type: 'aod-support', url: CONFIG.donateUrl }, '*'));
      }
      add(CONFIG.aiPagesUrl, 'AI automation for your shop', 'btn--ghost');
      box.hidden = !box.children.length;
      otherDemos(box);
    });
  }

  // The two other demos of this app (/logistics/, /hotel/; they share shared/demo-kit.js, which has the same line).
  // Inside the iframe on another site they open in a new tab instead of replacing the embedded shop.
  function otherDemos(box) {
    let line = box.nextElementSibling;
    if (!line || !line.classList.contains('other-demos')) {
      line = document.createElement('p');
      line.className = 'other-demos';
      box.after(line);
    }
    line.textContent = 'Try the other demos: ';
    [['/logistics/', 'Parcel abroad and a return'], ['/hotel/', 'Hotel booking']].forEach(([path, name], i) => {
      if (i) line.append(' · ');
      const a = document.createElement('a');
      a.href = path;
      a.textContent = name;
      if (EMBED) { a.target = '_blank'; a.rel = 'noopener'; }
      line.append(a);
    });
  }

  // ---------- Start ----------
  $('order-form').addEventListener('submit', submit);
  document.querySelectorAll('.stepper__btn').forEach((b) => b.addEventListener('click', () => {
    const q = $('quantity');
    q.value = String(Math.min(10, Math.max(1, (Number(q.value) || 1) + Number(b.dataset.step))));
  }));
  $('pause-go').addEventListener('click', resume);
  $('again').addEventListener('click', async () => {
    $('run').hidden = true;
    await refreshShop();
    $('shop').hidden = false;
    reveal($('shop'));
  });
  links();

  wake().then(async (ok) => {
    if (!ok) return;
    await refreshShop();
    $('wake').hidden = true;
    $('shop').hidden = false;
    if (remaining === 0) showLimit(null);
  });
})();
