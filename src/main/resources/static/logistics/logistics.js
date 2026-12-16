/*
 * The logistics demo (Project Meridian): a skincare order shipped abroad from a 3PL warehouse, and the return the
 * customer asks for after delivery. The shared parts (API, live steps, the two explanation cards, pause, summary)
 * are in /shared/demo-kit.js; this file has the store, the words for each step and the warehouse scene.
 *
 * Every text that comes from the server or from the visitor is written with textContent, never as HTML.
 */
(() => {
  'use strict';

  const K = window.DemoKit;
  const { $, api, rnd } = K;

  const STEPS = ['Order received', 'Address and payment checked', 'Saved', 'Batch reserved (FEFO)',
    'Invoice with local VAT', 'Handed to the 3PL', 'Shipped', 'Delivered', 'Return request read', 'AI returns agent',
    'Completed'];

  // What each step means, in plain words, for anybody (the purple card).
  const OPS_WORDS = {
    1: 'The store sends the order to the server: which product, how many, the country and postcode, and the name you typed. The server gives it a shipment number straight away.',
    2: 'Before anything else, the server checks the order: a real product, a country the store ships to, and a postcode in that country\'s own format. The payment is authorised (pretend). A bad order stops here, before it costs anything.',
    3: 'The shipment is written into the database, so it cannot get lost, even if something fails later.',
    4: 'Skincare expires. The warehouse takes the batch that expires first (FEFO: first expired, first out), but a parcel going abroad must still have at least 90 days left, so a batch too close to its date stays behind.',
    5: 'The invoice is made in the customer\'s currency, with the VAT of the customer\'s country. Inside the EU that is the One-Stop Shop scheme; the UK has its own rule. The rates here are examples: an accountant keeps the real ones.',
    6: 'The brand does not pack parcels itself. A 3PL warehouse (a logistics company) gets the pick list: which batch, which shelf, how many, and the box. Batch numbers go on the packing slip, so a recall could find every item.',
    7: 'A carrier is booked and a tracking number comes back. Inside the EU the parcel crosses borders freely. The UK is outside the EU, so a customs declaration goes with it.',
    8: 'The carrier tells the store the parcel was delivered, and the customer gets a care guide by e-mail. The demo skips the days in between; nothing is sent.',
    9: 'A few days later the customer writes to the returns desk, in their own language. Plain code reads it first: how long it is and which language it is probably in. No AI yet.',
    10: 'An AI agent reads the message and the published returns policy, then decides: refund, exchange, refuse, or hand it to a person. It may only choose what the policy allows, health or legal words always go to a person, and the reply comes from approved templates.',
    11: 'The code carries out the decision: the refund, the stock going back on the shelf, or a replacement parcel. Then one line for the country report: what the business really earned there, after VAT and refunds.'
  };

  // What each step is called in Java and Spring vocabulary (the dark card).
  const JAVA_TERMS = {
    1: 'REST endpoint: @PostMapping in a @RestController. Jackson deserializes the JSON body into a Java record.',
    2: 'Bean Validation (@Valid, @NotBlank, @Min, @Max, @Pattern), then a regular expression per country, kept in an enum.',
    3: 'Persistence with JPA: a Spring Data JpaRepository, and Hibernate writes the INSERT.',
    4: 'A derived query (ORDER BY expiry), then a guarded UPDATE per batch inside one @Transactional method: all or nothing.',
    5: 'Money as whole minor units with BigDecimal and RoundingMode.HALF_UP: never a double. Rates come from an enum.',
    6: 'Adapter for an external API (the 3PL), stubbed: a Spring @Component that builds the request.',
    7: 'Adapter for the carrier\'s API, stubbed. A branch for non-EU countries adds the customs data.',
    8: 'Webhook: the carrier calls the store\'s API when something happens (event-driven integration), simulated.',
    9: 'Plain Java first: string normalisation (java.text.Normalizer) and word lists. Cheap code before an expensive model.',
    10: 'LLM call through the Anthropic Java SDK. The visitor\'s text goes as one escaped JSON string; structured output allows only enums, then a guard checks them.',
    11: 'Virtual threads (Java 21) run the pipeline; Server-Sent Events (SseEmitter) stream every step to the browser.'
  };

  const MODE_WORDS = {
    LIVE: 'a Claude model read the message just now',
    CACHED: 'the model read these same words earlier; its answer is reused',
    SIMULATED: 'fixed word lists in six languages, no model was called'
  };
  const FINAL_NOTES = {
    LIVE: 'Step 10 was read by a real Claude model (mode LIVE). It got the message as data, could answer only with a category, a decision and a language, and the code checked the decision against the policy before using it.',
    CACHED: 'Step 10 reused an answer the Claude model gave earlier for exactly the same words (mode CACHED), so this run cost nothing.',
    SIMULATED: 'Step 10 was decided by the fixed returns rules (mode SIMULATED): word lists in six languages. The panel says why: the model is off, today\'s AI budget is used up, or its answer was not usable.'
  };
  const DECISION_NAMES = {
    REFUND: 'Refund', EXCHANGE: 'Exchange: a new one ships', REFUSE: 'Refused (opened skincare)', PERSON: 'Handed to a person'
  };
  const CATEGORY_NAMES = {
    DAMAGED: 'arrived damaged', WRONG_ITEM: 'wrong product', CHANGED_MIND_UNOPENED: 'changed mind, unopened',
    CHANGED_MIND_OPENED: 'changed mind, opened', REACTION_OR_HEALTH: 'skin reaction or health', LATE: 'arrived late',
    LEGAL_OR_THREAT: 'legal words or a threat', UNCLEAR: 'unclear'
  };

  // Example messages: what a customer might write, in five languages.
  const EXAMPLES = [
    ['EN', 'Arrived cracked', 'The jar arrived cracked and the cream leaked into the box.'],
    ['DE', 'Changed mind, still sealed', 'Ich habe es mir anders überlegt. Die Creme ist noch originalverpackt, ich möchte sie zurückschicken.'],
    ['FR', 'Skin reaction', 'J\'ai une réaction sur la peau depuis que j\'utilise la crème.'],
    ['IT', 'Wrong product', 'Nel pacco c\'era un prodotto sbagliato, non quello che ho ordinato.'],
    ['RO', 'Opened, doesn\'t like it', 'Am deschis crema și am folosit-o de două ori, dar nu-mi place. Vreau banii înapoi.']
  ];

  // The store window: how each product is drawn and filed. Names, prices and batches come from the server.
  const LOOK = {
    'barrier-cream': { pack: 'jar', crumb: 'Creams' },
    'night-serum': { pack: 'bottle', crumb: 'Serums' },
    'spf-fluid': { pack: 'tube', crumb: 'Sun care' }
  };

  let catalog = { products: [], destinations: [], minShelfLifeDays: 90 };
  let current = null;
  let remaining = null;

  const money = (cents) => '€' + (cents / 100).toFixed(2);
  const longDate = (iso) => new Date(iso + 'T00:00:00Z').toLocaleDateString('en-GB', { day: 'numeric', month: 'short', year: 'numeric', timeZone: 'UTC' });
  const shortDate = (iso) => iso.slice(5, 7) + '/' + iso.slice(2, 4);
  const destination = () => catalog.destinations.find((d) => d.code === $('destination').value) || catalog.destinations[0];
  const product = () => catalog.products.find((p) => p.id === current) || catalog.products[0];

  // ---------- The store ----------
  function renderProducts() {
    const box = $('products');
    box.textContent = '';
    catalog.products.forEach((p, i) => {
      const label = document.createElement('label');
      label.className = 'pick';
      const input = document.createElement('input');
      input.type = 'radio';
      input.name = 'productId';
      input.value = p.id;
      input.checked = current ? p.id === current : i === 0;
      input.addEventListener('change', () => showProduct(p.id));
      const pack = document.createElement('span');
      pack.className = 'pack pack--' + ((LOOK[p.id] || {}).pack || 'jar');
      const name = document.createElement('span');
      name.className = 'pick__name';
      name.textContent = p.name;
      const size = document.createElement('span');
      size.className = 'pick__size';
      size.textContent = p.size;
      name.append(size);
      const price = document.createElement('span');
      price.className = 'pick__price';
      price.textContent = money(p.priceEuroCents);
      label.append(input, pack, name, price);
      box.append(label);
    });
    showProduct(current && catalog.products.some((p) => p.id === current) ? current : (catalog.products[0] || {}).id);
  }

  function showProduct(id) {
    const p = catalog.products.find((x) => x.id === id);
    if (!p) return;
    current = id;
    $('crumb').textContent = (LOOK[id] || {}).crumb || '';
    const price = $('p-price');
    price.textContent = money(p.priceEuroCents);
    const small = document.createElement('small');
    small.className = 'lgx__before';
    small.textContent = ' before VAT';
    price.append(small);
    const ul = $('batches');
    ul.textContent = '';
    p.batches.forEach((b) => {
      const li = document.createElement('li');
      const code = document.createElement('code');
      code.textContent = b.code;
      const info = document.createElement('span');
      info.textContent = 'expires ' + longDate(b.expiry) + ' · ' + b.quantity + ' in stock';
      li.append(code, info);
      if (!b.shippable) {
        const out = document.createElement('span');
        out.className = 'is-out';
        out.textContent = 'too close to its date to send abroad';
        li.append(out);
      }
      ul.append(li);
    });
    $('batches-note').textContent = 'The warehouse ships the batch that expires first (FEFO), with at least '
      + catalog.minShelfLifeDays + ' days left. Try 5 to see an order taken from two batches.';
  }

  function renderDestinations() {
    const sel = $('destination');
    const before = sel.value || 'DE';
    sel.textContent = '';
    catalog.destinations.forEach((d) => {
      const o = document.createElement('option');
      o.value = d.code;
      // Currency and VAT are spelled out under the price; the list keeps to country names so they fit.
      o.textContent = d.name;
      sel.append(o);
    });
    sel.value = catalog.destinations.some((d) => d.code === before) ? before : catalog.destinations[0].code;
    showDestination(true);
  }

  // A new country brings its own example postcode, unless the visitor typed their own.
  let examplePostcode = '';
  function showDestination(force) {
    const d = destination();
    if (!d) return;
    const pc = $('postcode');
    if (force || !pc.value.trim() || pc.value.trim() === examplePostcode) pc.value = d.postcodeExample;
    examplePostcode = d.postcodeExample;
    pc.placeholder = d.postcodeExample;
    pc.title = 'Format: ' + d.postcodeHint;
    $('vat-note').textContent = d.name + ': VAT ' + d.vatPercent + '% and ' + d.currency + ' on the invoice'
      + (d.inEu ? '.' : ', plus a customs declaration (outside the EU).');
  }

  function renderChips() {
    const box = $('chips');
    box.textContent = '';
    EXAMPLES.forEach(([lang, gloss, text]) => {
      const b = document.createElement('button');
      b.type = 'button';
      b.className = 'chip';
      b.dataset.text = text;
      const tag = document.createElement('b');
      tag.textContent = lang;
      const g = document.createElement('span');
      g.textContent = gloss;
      b.append(tag, g);
      b.setAttribute('aria-label', 'Use the example in ' + lang + ': ' + gloss);
      b.addEventListener('click', () => {
        $('returnMessage').value = text;
        syncMessage();
      });
      box.append(b);
    });
  }

  function syncMessage() {
    const v = $('returnMessage').value;
    $('msg-count').textContent = v.length + ' / 280';
    document.querySelectorAll('.chip').forEach((c) => c.setAttribute('aria-pressed', String(c.dataset.text === v)));
  }

  function showTries() {
    const el = $('tries');
    if (remaining === null) { el.textContent = ''; return; }
    el.textContent = remaining === 0 ? 'No tries of this demo left from this connection.'
      : remaining === 1 ? 'You have 1 try of this demo left.' : 'You have ' + remaining + ' tries of this demo.';
    $('place').disabled = remaining === 0;
  }

  async function refreshStore() {
    const [c, l] = await Promise.all([api('/api/logistics/catalog'), api('/api/limits/me?demo=logistics')]);
    catalog = c.body || catalog;
    remaining = l.body ? l.body.remaining : null;
    renderProducts();
    renderDestinations();
    showTries();
  }

  function clearErrors() {
    document.querySelectorAll('.field-error').forEach((e) => { e.textContent = ''; });
  }

  function showLimit(body) {
    $('place').disabled = true;
    K.showLimit(body);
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
    if (!form.returnMessage.value.trim()) {
      document.querySelector('.field-error[data-for="returnMessage"]').textContent = 'Write what the customer says, or pick an example.';
      form.returnMessage.focus();
      return;
    }
    const data = {
      productId: current || '',
      quantity: Number(form.quantity.value),
      destination: form.destination.value,
      postcode: form.postcode.value.trim(),
      customerName: form.customerName.value.trim(),
      returnMessage: form.returnMessage.value.trim()
    };
    $('place').disabled = true;
    let r;
    try {
      r = await api('/api/shipments', { method: 'POST', body: JSON.stringify(data) });
    } catch (e) {
      $('tries').textContent = 'The server did not answer. Please try again.';
      $('place').disabled = false;
      return;
    }
    if (r.status === 201) {
      remaining = r.body.remaining;
      startRun(r.body.shipmentId, data);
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

  // ---------- The warehouse scene ----------
  const st = K.stage();
  // What the scene remembers between steps (and for replays).
  const scene = { batches: [], after: null, picks: '', country: '', message: '', lang: '' };

  function thought(text) {
    const t = $('thought');
    t.textContent = text || '';
    t.classList.toggle('is-on', Boolean(text));
  }

  // The rack: up to three batches, the one that expires first on top. counts: { code: quantity }.
  function renderRack(counts) {
    const rack = $('rack');
    rack.textContent = '';
    scene.batches.slice(0, 3).forEach((b) => {
      const row = document.createElement('div');
      row.className = 'rack__row';
      const box = document.createElement('div');
      box.className = 'bbox' + (b.shippable ? '' : ' is-outlet');
      box.dataset.code = b.code;
      const code = document.createElement('span');
      code.className = 'bbox__code';
      code.textContent = b.code;
      const exp = document.createElement('span');
      exp.className = 'bbox__exp';
      exp.textContent = 'EXP ' + shortDate(b.expiry);
      const n = document.createElement('span');
      n.className = 'bbox__n';
      n.textContent = String(counts[b.code] ?? b.quantity);
      const tag = document.createElement('span');
      tag.className = 'bbox__tag';
      tag.textContent = 'TOO CLOSE';
      box.append(tag, code, exp, n);
      row.append(box);
      rack.append(row);
    });
  }

  function boxOf(code) { return $('rack').querySelector('[data-code="' + code + '"]'); }
  function setCount(code, n) { const b = boxOf(code); if (b) b.querySelector('.bbox__n').textContent = String(n); }

  function parsePicks(encoded) {
    const out = {};
    (encoded || '').split(',').filter(Boolean).forEach((p) => { const [c, n] = p.split(':'); out[c] = (out[c] || 0) + Number(n); });
    return out;
  }

  function counts(step) {
    const base = {};
    scene.batches.forEach((b) => { base[b.code] = b.quantity; });
    if (step < 4 || !scene.after) return base;
    return Object.assign(base, scene.after);
  }

  function resetScene(step, running) {
    st.reset();
    $('robot-fx').textContent = '';
    $('floaters').textContent = '';
    thought('');
    const dock = $('dock');
    ['ship', 'van', 'won', 'hold', 'customs', 'refund', 'restock'].forEach((k) => { delete dock.dataset[k]; });
    // Back to 0 and forward again, so the CSS animations of this step start over on a replay.
    dock.dataset.act = '0';
    void dock.offsetWidth;
    dock.dataset.act = String(step);
    dock.dataset.phase = running ? 'running' : 'done';
    ['belt-flag', 'van-flag', 'door-flag'].forEach((id) => { $(id).dataset.c = scene.country; });
    $('note-text').textContent = scene.message;
    $('note-lang').textContent = scene.lang;
  }

  // Plays one step on the scene and returns how long its animation lasts, in ms.
  function act(step, ev, running) {
    resetScene(step, running);
    const d = (ev && ev.data) || {};
    // Step 4 starts from the counts before it and takes the items off while you watch.
    renderRack(counts(step === 4 ? 3 : step));
    if (ev && ev.status === 'SKIPPED') { thought('Skipped'); return 900; }
    if (step === 10) {
      symbols(running ? 12000 : 1500);
      if (!running) st.later(() => verdict(d), 1500);
      return running ? 0 : 2600;
    }
    if (running) return 0;
    switch (step) {
      case 1: st.spawn($('robot-fx'), 'fx-bang', '!', null, 2600); return 2000;
      case 2: say([d.postcode ? 'Postcode ' + d.postcode : 'Postcode?', 'Format OK', 'Payment OK']); return 2600;
      case 3: return 2000;
      case 4: return fefo(d);
      case 5: return invoice(d);
      case 6: return handOver(d);
      case 7: return drive(d);
      case 8: say(['Delivered!', 'Care guide ✉'], 1300); return 2600;
      case 9: return letter();
      case 11: return finale(d);
      default: return 0;
    }
  }

  // Speech bubbles from the robot.
  function say(lines, start) {
    lines.forEach((m, i) => st.later(() => st.spawn($('robot-fx'), 'fx-msg', m, { x: (i % 2 ? 10 : 0) + 'px' }, 1600), (start || 400) + i * 700));
  }

  function fefo(d) {
    const rows = d.batches || [];
    rows.forEach((row, i) => st.later(() => {
      const box = boxOf(row.batch);
      if (!box) return;
      box.classList.add('is-look');
      if (row.skipped) {
        box.classList.add('is-skip');
        thought('Too close to its date');
      } else if (row.taken > 0) {
        box.classList.add('is-pick');
        thought('Oldest first: ' + row.batch);
        for (let k = 0; k < Math.min(row.taken, 6); k++) {
          st.later(() => st.spawn($('floaters'), 'floater', '−1', { x: rnd(20, 70).toFixed(0) + '%' }, 1700), k * 250);
        }
        setCount(row.batch, row.after);
      } else {
        thought(row.after === row.before ? 'Not needed' : '');
      }
      st.later(() => box.classList.remove('is-look'), 900);
    }, 600 + i * 1300));
    return 600 + rows.length * 1300 + 600;
  }

  function invoice(d) {
    $('inv-net').textContent = 'Net ' + (d.net || '');
    $('inv-vat').textContent = 'VAT ' + (d.vat || '');
    $('inv-total').textContent = d.total || '';
    $('inv-stamp').textContent = 'VAT ' + String(d.vatRate || '').split(' ')[0];
    return 2600;
  }

  function handOver(d) {
    const lines = ['Hello, 3PL?'];
    (d.pickList || []).forEach((p) => lines.push(p.batch + ' × ' + p.quantity));
    lines.push('Box ' + (d.box || 'S'));
    say(lines.slice(0, 4));
    for (let i = 0; i < 6; i++) st.later(() => st.spawn($('robot-fx'), 'fx-wave', ')', null, 1000), 200 + i * 360);
    return Math.max(3600, 400 + lines.length * 700);
  }

  function drive(d) {
    const dock = $('dock');
    dock.dataset.ship = 'carry';
    st.later(() => { dock.dataset.van = 'in'; }, 300);
    st.later(() => { dock.dataset.ship = 'load'; }, 1700);
    st.later(() => { dock.dataset.ship = 'loaded'; }, 2600);
    if (d.customs && typeof d.customs === 'object') {
      st.later(() => { dock.dataset.customs = 'true'; }, 2700);
      st.later(() => { dock.dataset.van = 'gone'; }, 4300);
      return 5600;
    }
    st.later(() => { dock.dataset.van = 'gone'; }, 3100);
    return 4400;
  }

  function letter() {
    const robot = $('robot');
    const floor = $('dock').querySelector('.dock__floor');
    const dx = -(floor.clientWidth * 0.96 - 76 - robot.offsetLeft - 20);
    st.spawn(floor, 'fx-letter', '', { dx: dx.toFixed(0) + 'px' }, 1500);
    return 2600;
  }

  function symbols(ms) {
    const fx = $('robot-fx');
    const chars = '#$%&!????????';
    for (let i = 0; i < Math.round(ms / 85); i++) {
      st.later(() => {
        const c = chars[Math.floor(Math.random() * chars.length)];
        st.spawn(fx, 'fx-sym' + (c === '?' ? ' is-q' : ''), c,
          { x: rnd(-60, 70).toFixed(0) + 'px', y: rnd(-80, 0).toFixed(0) + 'px', r: rnd(-35, 35).toFixed(0) + 'deg', s: rnd(0.8, 1.7).toFixed(2) }, 1300);
      }, i * 85);
    }
  }

  const VERDICT = {
    REFUND: ['Refund ✓', ''], EXCHANGE: ['Exchange ⇄', ''], REFUSE: ['Refused ✕', ' is-bad'], PERSON: ['To a person ✋', ' is-warn']
  };
  function verdict(d) {
    const [text, cls] = VERDICT[d.decision] || [d.decision || '', ' is-warn'];
    st.spawn($('robot-fx'), 'fx-badge' + cls, text, null, 60000);
    if (d.note && String(d.note).startsWith('Safety net')) st.later(() => thought('Safety net!'), 900);
  }

  const SYMBOL = { GBP: '£', EUR: '€', RON: 'lei', PLN: 'zł' };

  function finale(d) {
    const dock = $('dock');
    if (d.status === 'ON_HOLD' || d.status === 'WITH_A_PERSON') {
      dock.dataset.hold = 'true';
      thought('Over to a human ✋');
      return 2200;
    }
    if (d.decision === 'REFUSE') {
      say(['Reply sent ✉', 'Policy: hygiene']);
      thought('No refund');
      return 2400;
    }
    let t = 400;
    if (d.decision === 'REFUND') {
      dock.dataset.refund = 'true';
      const fx = $('robot-fx');
      const sym = SYMBOL[d.currency] || '€';
      for (let i = 0; i < 16; i++) {
        st.later(() => st.spawn(fx, 'fx-bill', sym, {
          dx: rnd(-170, 170).toFixed(0) + 'px', dy: rnd(-230, -70).toFixed(0) + 'px',
          r: rnd(-260, 260).toFixed(0) + 'deg', t: rnd(1.2, 1.8).toFixed(2) + 's'
        }, 2000), 200 + i * 110);
      }
      t = 2200;
      if (d.restocked > 0) {
        const back = parsePicks(d.batches);
        st.later(() => { delete dock.dataset.refund; dock.dataset.restock = 'true'; }, t);
        st.later(() => {
          const robot = $('robot');
          st.spawn($('robot-fx'), 'fx-box', '', { dx: (-robot.offsetLeft * 0.55).toFixed(0) + 'px' }, 1200);
        }, t + 1200);
        st.later(() => {
          Object.entries(back).forEach(([code, n]) => {
            const box = boxOf(code);
            if (!box) return;
            setCount(code, Number(box.querySelector('.bbox__n').textContent) + n);
            for (let k = 0; k < Math.min(n, 6); k++) st.spawn($('floaters'), 'floater is-plus', '+1', { x: rnd(20, 70).toFixed(0) + '%' }, 1700);
          });
        }, t + 2100);
        t += 2800;
      }
    }
    if (d.decision === 'EXCHANGE') {
      const take = parsePicks(d.replacementFrom);
      Object.entries(take).forEach(([code, n]) => {
        const box = boxOf(code);
        if (box) {
          const now = Number(box.querySelector('.bbox__n').textContent);
          st.later(() => { setCount(code, now - n); box.classList.add('is-pick'); }, 400);
        }
      });
      st.later(() => { dock.dataset.ship = 'again'; }, 900);
      st.later(() => { dock.dataset.ship = 'gone'; }, 2600);
      t = 3600;
    }
    st.later(() => win(d.decision === 'EXCHANGE' ? 'New one on its way!' : d.restocked > 0 ? 'Refunded & restocked!' : 'Refund sent!'), t);
    return t + 3000;
  }

  function win(text) {
    const dock = $('dock');
    $('banner').textContent = text;
    dock.dataset.won = 'true';
    const fx = $('robot-fx');
    const colors = ['#ffd166', '#a58cff', '#6fd6ff', '#5fd39a', '#ff6b9a'];
    for (let i = 0; i < 26; i++) {
      st.later(() => st.spawn(fx, 'fx-confetti', '', {
        x: rnd(-170, 230).toFixed(0) + 'px', r: rnd(-400, 400).toFixed(0) + 'deg', c: colors[i % colors.length],
        t: rnd(1.4, 2.2).toFixed(2) + 's'
      }, 2400), 500 + i * 40);
    }
  }

  // The scene keeps what earlier steps found out, so later steps (and replays) can show it.
  function onDone(ev) {
    const d = ev.data || {};
    if (ev.step === 4 && d.batches) {
      scene.after = {};
      d.batches.forEach((b) => { scene.after[b.batch] = b.after; });
    }
    if (ev.step === 9 && d.message !== undefined) {
      scene.message = d.message;
      scene.lang = (d.language || '') + (d.languageName ? ' · ' + d.languageName : '');
    }
  }

  function showFinal(ev, dl, addRow) {
    const d = (ev && ev.data) || {};
    addRow(dl, 'Shipment', d.shipmentId || '');
    addRow(dl, 'Status', d.status || '');
    addRow(dl, 'Ship to', (d.country || '') + (d.quantity ? ' · ' + d.quantity + ' × ' + (d.product || '') : ''));
    if (d.batches) addRow(dl, 'Taken from', d.batches.split(',').map((p) => p.replace(':', ' × ')).join(', '));
    if (d.invoiceTotal) addRow(dl, 'Invoice', d.invoiceTotal + ', of which VAT ' + d.vat);
    if (d.tracking) addRow(dl, 'Tracking number', d.tracking);
    if (d.decision) {
      addRow(dl, 'Return', (DECISION_NAMES[d.decision] || d.decision)
        + (d.returnCategory ? ' · ' + (CATEGORY_NAMES[d.returnCategory] || d.returnCategory) : '')
        + (d.aiMode ? ' · mode ' + d.aiMode : ''));
    }
    if (d.refund && d.refund !== 'none') addRow(dl, 'Refund', d.refund);
    if (d.replacementTracking) addRow(dl, 'Replacement', d.replacementTracking);
    if (d.countryReport) addRow(dl, 'Country report', d.countryReport);
    if (d.totalSeconds !== undefined) addRow(dl, 'Server time, all 11 steps', d.totalSeconds.toFixed(1) + ' s');
    return { title: ev ? ev.explanation : 'The shipment stopped.', note: FINAL_NOTES[d.aiMode] || '' };
  }

  const run = K.runner({
    steps: STEPS,
    opsWords: OPS_WORDS,
    javaTerms: JAVA_TERMS,
    modeWords: MODE_WORDS,
    eventsUrl: (id) => '/api/shipments/' + id + '/events',
    viewUrl: (id) => '/api/shipments/' + id,
    act,
    onDone,
    showFinal
  });

  function startRun(id, data) {
    $('store').hidden = true;
    const p = product();
    scene.batches = p ? p.batches.slice() : [];
    scene.after = null;
    scene.country = data.destination;
    scene.message = '';
    scene.lang = '';
    resetScene(0, false);
    renderRack(counts(0));
    $('thanks').textContent = 'Thank you, ' + data.customerName + '. Shipment ' + id + ' is on its way through the backend.';
    run.start(id, remaining);
  }

  // ---------- Start ----------
  K.setupEmbed();
  $('ship-form').addEventListener('submit', submit);
  $('destination').addEventListener('change', () => showDestination(false));
  $('returnMessage').addEventListener('input', syncMessage);
  document.querySelectorAll('.stepper__btn').forEach((b) => b.addEventListener('click', () => {
    const q = $('quantity');
    q.value = String(Math.min(5, Math.max(1, (Number(q.value) || 1) + Number(b.dataset.step))));
  }));
  $('again').addEventListener('click', async () => {
    $('run').hidden = true;
    await refreshStore();
    $('store').hidden = false;
    K.reveal($('store'));
  });
  renderChips();
  $('returnMessage').value = EXAMPLES[0][2];
  syncMessage();
  K.links();

  K.wake().then(async (ok) => {
    if (!ok) return;
    await refreshStore();
    $('wake').hidden = true;
    $('store').hidden = false;
    if (remaining === 0) showLimit(null);
  });
})();
