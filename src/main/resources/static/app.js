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
    downloadUrl: 'https://github.com/saftamaria/ai-order-flow-demo/archive/refs/heads/main.zip',
    donateUrl: '',   // filled in when donations are set up
    aiPagesUrl: ''
  }, window.DEMO_CONFIG || {});

  const STEPS = ['Order received', 'Validated', 'Saved', 'Stock check', 'AI agent decision', 'Simulated payment',
    'Stock reserved', 'Warehouse', 'Shipping', 'Customer notified', 'Completed'];
  const MIN_STEP_MS = 1500;
  const RUNNING_MS = 650;
  const SKIPPED_MS = 650;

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
  let tab = 'short';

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
      hint: 'Try 3 projectors for the usual path, 9 to see the agent stop a big order, or more than are in stock.'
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
      : p.inStock <= p.lowStockThreshold ? 'Only ' + p.inStock + ' left in stock' : 'In stock · ' + p.inStock + ' on the shelf';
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
  function buildTimeline() {
    const ol = $('timeline');
    ol.textContent = '';
    STEPS.forEach((title, i) => {
      const li = document.createElement('li');
      li.className = 'dot';
      li.dataset.step = String(i + 1);
      const n = document.createElement('span');
      n.className = 'dot__n';
      n.textContent = String(i + 1);
      const t = document.createElement('span');
      t.className = 'dot__t';
      t.textContent = title;
      li.append(n, t);
      ol.append(li);
    });
  }

  function setDot(step, status) {
    const li = $('timeline').querySelector('[data-step="' + step + '"]');
    if (!li) return;
    li.className = 'dot is-' + status.toLowerCase();
    $('timeline').style.setProperty('--fill', String(Math.max(0, step - (status === 'RUNNING' ? 1 : 0)) / 11));
  }

  function setStock(n) {
    $('stock-count').textContent = String(n);
    const boxes = $('shelf-boxes');
    boxes.textContent = '';
    for (let i = 0; i < Math.min(n, 12); i++) {
      const b = document.createElement('span');
      b.className = 'box';
      boxes.append(b);
    }
  }

  async function takeFromShelf(before, after) {
    for (let n = before; n > after; n--) {
      const f = document.createElement('span');
      f.className = 'floater';
      f.textContent = '−1';
      f.style.left = (20 + Math.random() * 40) + '%';
      $('floaters').append(f);
      setTimeout(() => f.remove(), 1600);
      setStock(n - 1);
      await sleep(Math.max(180, 900 / (before - after)));
    }
  }

  function explain(ev) {
    $('ex-step').textContent = 'Step ' + ev.step + ' · ' + ev.title + (ev.status === 'RUNNING' ? ' · working…' : '');
    $('ex-short').textContent = ev.explanation || '';
    $('ex-class').textContent = ev.javaClass || '';
    $('ex-technical').textContent = ev.technical || (ev.status === 'RUNNING' ? 'Running…' : 'This step was skipped.');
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
    const wh = $('warehouse');
    setDot(ev.step, ev.status);
    explain(ev);
    if (ev.status === 'RUNNING') {
      if (ev.step !== 11) wh.dataset.step = String(ev.step);
      if (ev.step === 5) thought('…');
      if (ev.step > 5) thought('');
      await sleep(RUNNING_MS);
      return;
    }
    if (ev.status === 'SKIPPED') {
      // A skipped step leaves the warehouse as it was.
      await sleep(SKIPPED_MS);
      return;
    }
    wh.dataset.step = String(ev.step);
    wh.dataset.status = ev.status.toLowerCase();
    if (ev.step === 8) wh.dataset.packed = 'true';
    if (ev.step === 9) wh.dataset.labelled = 'true';
    if (ev.step === 4 && ev.data) setStock(ev.data.inStock);
    if (ev.step === 5 && ev.data) thought(DECISION_WORDS[ev.data.decision] || ev.data.decision);
    if (ev.step === 6) thought('');
    if (ev.step === 7 && ev.data && ev.data.before > ev.data.after) await takeFromShelf(ev.data.before, ev.data.after);
    if (ev.step === 11) { wh.dataset.done = 'true'; ctx.final = ev; }
    await sleep(MIN_STEP_MS);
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
    const wh = $('warehouse');
    wh.dataset.step = '0';
    delete wh.dataset.done;
    delete wh.dataset.packed;
    delete wh.dataset.labelled;
    delete wh.dataset.status;
    thought('');
    const product = products.find((p) => p.id === data.productId);
    $('stock-label').textContent = product ? product.name + ' in stock' : 'Stock';
    setStock(product ? product.inStock : 0);
    $('thanks').textContent = 'Thank you, ' + data.customerName + '. Order ' + orderId + ' is on its way through the backend.';
    buildTimeline();
    reveal($('run'));

    const queue = [];
    let wake = null;
    let closed = false;
    const source = new EventSource(CONFIG.api + '/api/orders/' + encodeURIComponent(orderId) + '/events');
    source.addEventListener('step', (e) => {
      const ev = JSON.parse(e.data);
      queue.push(ev);
      if (ev.step === 11 && ev.status !== 'RUNNING') { closed = true; source.close(); }
      if (wake) { wake(); wake = null; }
    });
    source.onerror = () => {
      if (closed) return;
      // The stream dropped: fetch what happened so far instead of waiting forever.
      source.close();
      closed = true;
      api('/api/orders/' + encodeURIComponent(orderId)).then((r) => {
        const seen = queue.length;
        ((r.body && r.body.steps) || []).slice(seen).forEach((ev) => queue.push(ev));
        if (wake) { wake(); wake = null; }
      });
    };

    (async () => {
      const ctx = { final: null };
      for (;;) {
        if (!queue.length) {
          if (closed && !queue.length) {
            await sleep(400);
            if (!queue.length) break;
          }
          await new Promise((r) => { wake = r; setTimeout(r, 4000); });
          continue;
        }
        const ev = queue.shift();
        await play(ev, ctx);
        if (ctx.final) break;
      }
      showFinal(ctx.final);
    })();
  }

  function links() {
    document.querySelectorAll('[data-links]').forEach((box) => {
      box.textContent = '';
      const add = (href, text, cls) => {
        if (!href) return;
        const a = document.createElement('a');
        a.href = href;
        a.className = 'btn ' + cls;
        a.rel = 'noopener';
        a.textContent = text;
        box.append(a);
      };
      add(CONFIG.downloadUrl, 'Download the code (ZIP)', 'btn--primary');
      add(CONFIG.githubUrl, 'See it on GitHub', 'btn--ghost');
      add(CONFIG.donateUrl, 'Buy the founder a coffee', 'btn--ghost');
      add(CONFIG.aiPagesUrl, 'AI automation for your shop', 'btn--ghost');
      box.hidden = !box.children.length;
    });
  }

  // ---------- Start ----------
  document.querySelectorAll('.tab').forEach((b) => b.addEventListener('click', () => {
    tab = b.dataset.tab;
    document.querySelectorAll('.tab').forEach((x) => {
      x.classList.toggle('is-on', x === b);
      x.setAttribute('aria-selected', String(x === b));
    });
    $('ex-short').hidden = tab !== 'short';
    $('ex-tech').hidden = tab !== 'tech';
  }));
  $('order-form').addEventListener('submit', submit);
  document.querySelectorAll('.stepper__btn').forEach((b) => b.addEventListener('click', () => {
    const q = $('quantity');
    q.value = String(Math.min(10, Math.max(1, (Number(q.value) || 1) + Number(b.dataset.step))));
  }));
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
