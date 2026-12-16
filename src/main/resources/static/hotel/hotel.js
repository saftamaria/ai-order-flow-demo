/*
 * The hotel demo page. DemoKit (/shared/demo-kit.js) talks to the API, follows the live steps and fills the
 * cards; this file draws the booking form and acts each step out on the hotel scene. Every text that comes from
 * the server or from the visitor is written with textContent, never as HTML.
 */
(() => {
  'use strict';
  const K = window.DemoKit;
  const $ = K.$;

  let catalog = null;
  let remaining = null;
  let roomId = 'double';
  const scene = { request: '', held: null, nights: 3, checkIn: null, calendar: [] };

  // ---------- Money and dates ----------
  const euro = (cents) => '€' + (cents / 100).toFixed(2);
  const DAY = new Intl.DateTimeFormat('en-GB', { weekday: 'short', timeZone: 'UTC' });
  const DATE = new Intl.DateTimeFormat('en-GB', { day: 'numeric', month: 'short', timeZone: 'UTC' });
  const parse = (iso) => new Date(iso + 'T00:00:00Z');
  const iso = (d) => d.toISOString().slice(0, 10);
  const addDays = (isoDate, n) => { const d = parse(isoDate); d.setUTCDate(d.getUTCDate() + n); return iso(d); };
  const isWeekend = (isoDate) => { const w = parse(isoDate).getUTCDay(); return w === 5 || w === 6; };

  // ---------- The example requests (one per language) ----------
  const CHIPS = [
    ['DE', 'Wir feiern unseren Hochzeitstag. Ist eine kleine Überraschung möglich?'],
    ['EN', 'We arrive around 11 pm, our flight lands late.'],
    ['FR', 'Mon fils est allergique aux noix, merci de prévenir la cuisine.'],
    ['IT', 'Potremmo avere una camera tranquilla, lontano dall\'ascensore?'],
    ['RO', 'Tatăl meu folosește scaun cu rotile, avem nevoie de o cameră accesibilă.']
  ];

  const BED = '<svg viewBox="0 0 46 30" aria-hidden="true"><path d="M3 26V6m0 14h40v6m0-6v-4a4 4 0 0 0-4-4H19v8" fill="none" stroke="currentColor" stroke-width="2.4" stroke-linecap="round" stroke-linejoin="round"/><circle cx="11" cy="15" r="3.4" fill="currentColor"/></svg>';
  const BEDS = '<svg viewBox="0 0 46 30" aria-hidden="true"><path d="M2 26V8m0 12h19v6m0-6v-3a3 3 0 0 0-3-3h-7v6M25 26V8m0 12h19v6m0-6v-3a3 3 0 0 0-3-3h-7v6" fill="none" stroke="currentColor" stroke-width="2.2" stroke-linecap="round" stroke-linejoin="round"/><circle cx="7" cy="16" r="2.6" fill="currentColor"/><circle cx="30" cy="16" r="2.6" fill="currentColor"/></svg>';

  // ---------- The booking form ----------
  function room() { return catalog.rooms.find((r) => r.id === roomId) || catalog.rooms[0]; }

  function renderRooms() {
    const box = $('rooms');
    box.textContent = '';
    catalog.rooms.forEach((r) => {
      const label = document.createElement('label');
      label.className = 'room';
      const input = document.createElement('input');
      input.type = 'radio';
      input.name = 'roomType';
      input.value = r.id;
      input.checked = r.id === roomId;
      input.addEventListener('change', () => { roomId = r.id; clampGuests(); renderDays(); estimate(); });
      const icon = document.createElement('span');
      icon.innerHTML = r.beds > 1 ? BEDS : BED;           // a fixed drawing from this file, no outside text
      const name = document.createElement('span');
      name.className = 'room__name';
      name.textContent = r.name;
      const meta = document.createElement('span');
      meta.className = 'room__meta';
      meta.textContent = 'Up to ' + r.capacity + (r.capacity === 1 ? ' guest' : ' guests') + ' · ' + r.rooms + ' rooms';
      const price = document.createElement('span');
      price.className = 'room__price';
      price.textContent = euro(r.rateCents) + ' ';
      const per = document.createElement('small');
      per.textContent = '/ night';
      price.append(per);
      label.append(input, icon.firstChild, name, meta, price);
      box.append(label);
    });
    $('cal-room').textContent = '(' + room().name.toLowerCase() + ')';
  }

  function renderDays() {
    const box = $('days');
    box.textContent = '';
    $('cal-room').textContent = '(' + room().name.toLowerCase() + ')';
    const arrival = $('checkIn').value;
    const nights = Number($('nights').value) || 1;
    catalog.calendar.forEach((n) => {
      const b = document.createElement('button');
      b.type = 'button';
      const left = n.left[roomId];
      const inStay = arrival && n.date >= arrival && n.date < addDays(arrival, nights);
      b.className = 'day' + (n.weekend ? ' is-weekend' : '') + (left === 0 ? ' is-full' : left <= 2 ? ' is-low' : '')
        + (n.date === arrival ? ' is-arrival' : inStay ? ' is-in' : '');
      const w = document.createElement('span');
      w.textContent = DAY.format(parse(n.date));
      const d = document.createElement('b');
      d.textContent = String(parse(n.date).getUTCDate());
      const l = document.createElement('small');
      l.textContent = left === 0 ? 'full' : left + ' left';
      b.append(w, d, l);
      b.setAttribute('aria-label', 'Arrive ' + DATE.format(parse(n.date)) + ', ' + (left === 0 ? 'full' : left + ' ' + room().name.toLowerCase() + (left === 1 ? '' : 's') + ' left'));
      b.setAttribute('aria-pressed', String(n.date === arrival));
      b.addEventListener('click', () => { $('checkIn').value = n.date; renderDays(); estimate(); });
      box.append(b);
    });
  }

  function renderOptions() {
    const box = $('options');
    box.textContent = '';
    catalog.options.forEach((o) => {
      const label = document.createElement('label');
      label.className = 'opt';
      const input = document.createElement('input');
      input.type = 'checkbox';
      input.name = 'options';
      input.value = o.id;
      input.checked = o.id === 'breakfast';
      input.addEventListener('change', estimate);
      const name = document.createElement('span');
      name.textContent = o.name;
      const price = document.createElement('small');
      price.textContent = euro(o.priceCents) + ' ' + o.per;
      label.append(input, name, price);
      box.append(label);
    });
    const sel = $('channel');
    sel.textContent = '';
    catalog.channels.forEach((c) => {
      const opt = document.createElement('option');
      opt.value = c.id;
      opt.textContent = c.name + (Number(c.commissionPercent) > 0 ? ' (keeps ' + c.commissionPercent + '%)' : ' (no commission)');
      opt.selected = c.id === 'booking';
      sel.append(opt);
    });
  }

  function renderChips() {
    const box = $('chips');
    box.textContent = '';
    CHIPS.forEach(([lang, text]) => {
      const b = document.createElement('button');
      b.type = 'button';
      b.className = 'chip';
      const code = document.createElement('b');
      code.textContent = lang;
      const t = document.createElement('span');
      t.textContent = text;
      b.append(code, t);
      b.setAttribute('aria-label', 'Use this request (' + lang + '): ' + text);
      b.addEventListener('click', () => { $('specialRequest').value = text; syncChips(); });
      box.append(b);
    });
    syncChips();
  }

  function syncChips() {
    const v = $('specialRequest').value;
    document.querySelectorAll('.chip').forEach((c, i) => c.setAttribute('aria-pressed', String(CHIPS[i][1] === v)));
    $('req-count').textContent = v.length + ' / 280';
  }

  function clampGuests() {
    const g = $('guests');
    g.max = String(room().capacity);
    if (Number(g.value) > room().capacity) g.value = String(room().capacity);
  }

  function selectedOptions() {
    return [...document.querySelectorAll('input[name="options"]:checked')].map((i) => i.value);
  }

  // The same sums as the server's StayPricer, only to show an estimate before booking.
  function estimate() {
    const r = room();
    const arrival = $('checkIn').value;
    const nights = Math.min(7, Math.max(1, Number($('nights').value) || 1));
    const guests = Math.min(r.capacity, Math.max(1, Number($('guests').value) || 1));
    if (!arrival) { $('price').textContent = ''; return; }
    let total = 0;
    for (let i = 0; i < nights; i++) total += isWeekend(addDays(arrival, i)) ? Math.round(r.rateCents * 1.2) : r.rateCents;
    selectedOptions().forEach((id) => {
      const o = catalog.options.find((x) => x.id === id);
      const units = o.per === 'per person, per night' ? guests * nights : o.per === 'per night' ? nights : o.per === 'per person' ? guests : 1;
      total += units * o.priceCents;
    });
    total += guests * nights * catalog.cityTaxCents;
    $('price').textContent = euro(total) + ' ';
    const s = document.createElement('small');
    s.textContent = nights + (nights === 1 ? ' night' : ' nights') + ', city tax included';
    $('price').append(s);
  }

  function defaultArrival() {
    // A Monday at least a week ahead with a room free, so the first run shows the usual path.
    const free = catalog.calendar.filter((n) => n.left[roomId] > 0);
    const monday = free.find((n, i) => i >= 6 && parse(n.date).getUTCDay() === 1);
    return (monday || free[0] || catalog.calendar[0]).date;
  }

  function showTries() {
    const el = $('tries');
    if (remaining === null) { el.textContent = ''; return; }
    el.textContent = remaining === 0 ? 'No demo tries left from this connection.'
      : remaining === 1 ? 'You have 1 demo try left.' : 'You have ' + remaining + ' demo tries.';
    $('place').disabled = remaining === 0;
  }

  async function refresh() {
    const [c, l] = await Promise.all([K.api('/api/hotel/catalog'), K.api('/api/limits/me?demo=hotel')]);
    catalog = c.body;
    remaining = l.body ? l.body.remaining : null;
    const ci = $('checkIn');
    ci.min = catalog.firstCheckIn;
    ci.max = catalog.lastCheckIn;
    if (!ci.value || ci.value < catalog.firstCheckIn) ci.value = defaultArrival();
    renderRooms();
    renderOptions();
    clampGuests();
    renderDays();
    estimate();
    showTries();
  }

  function clearErrors() {
    document.querySelectorAll('.field-error').forEach((e) => { e.textContent = ''; });
  }

  async function submit(ev) {
    ev.preventDefault();
    clearErrors();
    const f = ev.target;
    if (!f.guestName.value.trim()) {
      document.querySelector('.field-error[data-for="guestName"]').textContent = 'Type a name first: any made-up one is fine.';
      f.guestName.focus();
      return;
    }
    if (!f.specialRequest.value.trim()) {
      document.querySelector('.field-error[data-for="specialRequest"]').textContent = 'Write a request, or pick one of the examples.';
      f.specialRequest.focus();
      return;
    }
    const data = {
      roomType: roomId,
      checkIn: f.checkIn.value,
      nights: Number(f.nights.value),
      guests: Number(f.guests.value),
      options: selectedOptions(),
      channel: f.channel.value,
      guestName: f.guestName.value.trim(),
      specialRequest: f.specialRequest.value.trim()
    };
    $('place').disabled = true;
    let r;
    try {
      r = await K.api('/api/bookings', { method: 'POST', body: JSON.stringify(data) });
    } catch (e) {
      $('tries').textContent = 'The server did not answer. Please try again.';
      $('place').disabled = false;
      return;
    }
    if (r.status === 201) {
      remaining = r.body.remaining;
      showTries();
      $('place').disabled = true; // stays off while the run plays; the next refresh turns it back on
      startRun(r.body.bookingId, data);
      return;
    }
    $('place').disabled = false;
    if (r.status === 429) { remaining = 0; showTries(); K.showLimit(r.body); return; }
    if (r.status === 400 && r.body && r.body.fields) {
      Object.entries(r.body.fields).forEach(([field, msg]) => {
        const el = document.querySelector('.field-error[data-for="' + field + '"]');
        if (el) el.textContent = msg;
      });
      return;
    }
    $('tries').textContent = (r.body && r.body.message) || 'Something went wrong. Please try again.';
  }

  // ---------- The live panel ----------
  const STEPS = ['Booking received', 'Validated', 'Saved', 'Room blocked on every channel', 'Supplies set aside', 'Stay costed',
    'AI reads the special request', 'Deposit and confirmation', 'Housekeeping planned', 'Check-out settled', 'Revenue by channel'];

  // What each step means, in plain words, for anybody (the purple card).
  const OPS_WORDS = {
    1: 'The booking arrives at the hotel\'s server: which room, which nights, how many guests, the options, where it was booked and the guest\'s special request. It gets a booking number straight away.',
    2: 'Before anything else, the server checks that the booking makes sense: a real room, an arrival in the future, a stay of 1 to 7 nights, and no more guests than the room sleeps. A bad booking stops here.',
    3: 'The booking is written into the hotel\'s database, so it cannot get lost, even if something fails later.',
    4: 'One room is taken out of sale for every night of the stay, on the hotel\'s website, on Booking.com and on Expedia at the same moment, so two guests can never get the same last room. If it is full, a room that fits is tried; if none, the waiting list.',
    5: 'Towels, bed linen, toiletries and, with breakfast, a place at the table each morning are set aside for every night. When the store room runs low, the laundry or the supplier is asked for more.',
    6: 'The stay is costed night by night (weekend nights cost more), then the options, then the city tax, which the hotel collects for the city.',
    7: 'An AI agent reads the guest\'s request, in whatever language it is written, and decides: the system handles it alone, it is a good moment to offer an extra, or a person at the front desk takes over. Allergies, accessibility and complaints always go to a person.',
    8: 'A 30% deposit is authorised and the confirmation e-mail is written, with an answer to the special request. In the demo nothing is charged and nothing is sent.',
    9: 'Housekeeping gets its plan for each day of the stay: the room cleaned before arrival, fresh towels, bed linen on longer stays, and the clean after departure.',
    10: 'Fast forward to the last morning: the final invoice, the rest of the bill paid at the desk, and a review request the day after.',
    11: 'The booking is closed and summed up: what the hotel keeps after the booking site\'s commission, and the revenue of all demo bookings by channel.'
  };

  // What each step is called in Java and Spring vocabulary (the dark card).
  const JAVA_TERMS = {
    1: 'REST endpoint: @PostMapping in a @RestController. Jackson deserializes the JSON body into a Java record (BookingRequest).',
    2: 'Bean Validation (Jakarta Validation): @Valid with @NotBlank, @Min, @Max, @Size and @Pattern, then business checks in a @Component.',
    3: 'Persistence with JPA: a Spring Data JpaRepository, and Hibernate writes the INSERT.',
    4: 'Atomic conditional UPDATE (compare-and-set) per night inside one @Transactional method: an exception rolls every night back.',
    5: 'Domain rules as plain Java (a static plan), then guarded UPDATEs in @Transactional; a threshold triggers a refill request.',
    6: 'Money as long cents; percentages with BigDecimal and RoundingMode.HALF_UP; java.time.LocalDate for the nights and weekends.',
    7: 'LLM call through the Anthropic Java SDK: untrusted text sent as escaped JSON data, structured output of enums only, then a guard rail in code.',
    8: 'Integration with an external payment API, stubbed in a @Component. The e-mail text is composed by code from enums, not by the model.',
    9: 'A planner service walks the stay with LocalDate.plusDays() and applies the house rules; the result is a list of records.',
    10: 'A simulated property management system (PMS) adapter: the invoice reuses the quote of step 6, so the guest pays what was quoted.',
    11: 'JPQL GROUP BY with a constructor expression into a record. Virtual threads (Java 21) run the pipeline; Server-Sent Events stream every step.'
  };

  const MODE_WORDS = {
    LIVE: 'a Claude model read the request just now',
    CACHED: 'the model read this same request earlier; its answer is reused',
    SIMULATED: 'fixed hotel rules (keywords in six languages), no model was called'
  };

  const ACTION_NAMES = { HANDLE_AUTOMATICALLY: 'Handled automatically', OFFER_EXTRA: 'An extra offered', FRONT_DESK: 'Over to the front desk' };
  const EXTRA_NAMES = { LATE_CHECKOUT: 'late check-out', BREAKFAST: 'breakfast', SPA: 'spa access', CELEBRATION_CAKE: 'celebration cake' };
  const CATEGORY_NAMES = {
    LATE_ARRIVAL: 'late arrival', EARLY_CHECK_IN: 'early check-in', LATE_CHECK_OUT: 'late check-out', QUIET_ROOM: 'quiet room',
    CELEBRATION: 'celebration', DIETARY_OR_ALLERGY: 'diet or allergy', ACCESSIBILITY: 'accessibility', PARKING: 'parking',
    COMPLAINT: 'complaint', OTHER: 'something else'
  };
  const FINAL_NOTES = {
    LIVE: 'Step 7 was decided by a real Claude model (mode LIVE). It got the request as data, without the guest\'s name, could only answer with four fixed values, and the code checked them before using them. The sentences on the page are written by the code.',
    CACHED: 'Step 7 reused an answer the Claude model gave earlier for exactly the same request (mode CACHED), so this booking cost nothing.',
    SIMULATED: 'Step 7 was decided by the fixed hotel rules (mode SIMULATED): keywords in six languages and a language guess. The panel above says why the model was not used.'
  };

  // ---------- The robot acts out each step ----------
  const st = K.stage();

  function thought(text) {
    const t = $('thought');
    t.textContent = text || '';
    t.classList.toggle('is-on', Boolean(text));
  }

  function resetScene(step, running) {
    st.reset();
    $('robot-fx').textContent = '';
    thought('');
    const s = $('stage');
    ['won', 'hold', 'desk'].forEach((k) => { delete s.dataset[k]; });
    $('badge').classList.remove('is-on', 'is-desk');
    document.querySelectorAll('.sparkles').forEach((x) => x.remove());
    s.dataset.act = '0';
    void s.offsetWidth;                                // restart the CSS animations on a replay
    s.dataset.act = String(step);
    s.dataset.phase = running ? 'running' : 'done';
  }

  function act(step, ev, running) {
    resetScene(step, running);
    const d = (ev && ev.data) || {};
    if (ev && ev.status === 'SKIPPED') { thought('Skipped'); return 900; }
    if (step === 7) {
      $('note-text').textContent = scene.request;
      symbols(running ? 12000 : 1500);
      if (!running) st.later(() => decide(d), 1500);
      return running ? 0 : 2600;
    }
    if (step === 4) { drawCalendar(d, running); return running ? 0 : 3200; }
    if (running) return 0;
    switch (step) {
      case 1: st.spawn($('robot-fx'), 'fx-bang', '!', null, 2600);
        st.later(() => st.spawn($('robot-fx'), 'fx-msg', 'via ' + (d.channel || 'the website'), null, 2200), 900);
        return 2400;
      case 2: return 2000;
      case 3: return 2000;
      case 5: return fillCart(d);
      case 6: return writeBill(d.lines || [], d.total, 'Bill');
      case 8: $('keycard-room').textContent = 'deposit ✓'; return 3800;
      case 9: return housekeeping(d);
      case 10: return checkout(d);
      case 11: return finale(d);
      default: return 0;
    }
  }

  function symbols(ms) {
    const fx = $('robot-fx');
    const chars = '?¿!…?語?ü?ș?é';
    for (let i = 0; i < Math.round(ms / 90); i++) {
      st.later(() => {
        const c = chars[Math.floor(Math.random() * chars.length)];
        st.spawn(fx, 'fx-sym' + (c === '?' ? ' is-q' : ''), c,
          { x: K.rnd(-60, 70).toFixed(0) + 'px', y: K.rnd(-80, 0).toFixed(0) + 'px', r: K.rnd(-35, 35).toFixed(0) + 'deg', s: K.rnd(0.8, 1.7).toFixed(2) }, 1300);
      }, i * 90);
    }
  }

  function decide(d) {
    const badge = $('badge');
    const icon = d.action === 'FRONT_DESK' ? '🛎️' : d.action === 'OFFER_EXTRA'
      ? (d.extra === 'CELEBRATION_CAKE' ? '🎂' : d.extra === 'LATE_CHECKOUT' ? '⏰' : d.extra === 'SPA' ? '♨️' : '🎁') : '✅';
    $('badge-icon').textContent = icon;
    $('badge-text').textContent = (ACTION_NAMES[d.action] || '') + (d.action === 'OFFER_EXTRA' && EXTRA_NAMES[d.extra] ? ': ' + EXTRA_NAMES[d.extra] : '')
      + (d.language ? ' · ' + String(d.language).toUpperCase() : '');
    badge.classList.toggle('is-desk', d.action === 'FRONT_DESK');
    badge.classList.add('is-on');
    thought(CATEGORY_NAMES[d.category] || '');
  }

  // Step 4: the nights around the stay, one row per channel; the stay's nights flip to one room fewer, everywhere at once.
  function drawCalendar(d, running) {
    const cal = $('cal');
    cal.textContent = '';
    const from = addDays(scene.checkIn, -1);
    const cols = Math.min(scene.nights + 2, 9);
    cal.style.setProperty('--cols', String(cols));
    const held = {};
    (d.nights || []).forEach((n) => { held[n.night] = n; });
    const type = Object.keys(held).length && d.roomType ? (catalog.rooms.find((r) => r.name === d.roomType) || room()).id : roomId;
    cal.append(document.createElement('span'));
    const dates = [];
    for (let i = 0; i < cols; i++) {
      const date = addDays(from, i);
      dates.push(date);
      const h = document.createElement('span');
      h.className = 'cal__h';
      const b = document.createElement('b');
      b.textContent = String(parse(date).getUTCDate());
      h.append(b, document.createTextNode(DAY.format(parse(date))));
      cal.append(h);
    }
    const cells = [];
    ['Website', 'Booking.com', 'Expedia'].forEach((ch) => {
      const name = document.createElement('span');
      name.className = 'cal__ch';
      name.textContent = ch;
      cal.append(name);
      dates.forEach((date) => {
        const c = document.createElement('span');
        const inStay = date >= scene.checkIn && date < addDays(scene.checkIn, scene.nights);
        const before = held[date] ? held[date].before : scene.calendar[date] !== undefined ? scene.calendar[date][type] : undefined;
        c.className = 'cal__c' + (inStay ? ' is-stay' : '') + (before === 0 ? ' is-full' : '');
        c.textContent = before === undefined ? '·' : String(before);
        cal.append(c);
        cells.push({ c, date });
      });
    });
    if (running || d.fullOn) {
      if (d.fullOn) cells.filter((x) => x.date === d.fullOn).forEach((x) => { x.c.className = 'cal__c is-full'; x.c.textContent = '0'; });
      if (d.fullOn) thought('Full: waiting list');
      return;
    }
    // All three channels change together: they read the same row of the database.
    Object.values(held).forEach((n, i) => st.later(() => {
      cells.filter((x) => x.date === n.night).forEach((x) => {
        x.c.textContent = String(n.after);
        x.c.classList.add(n.after === 0 ? 'is-zero' : 'is-held');
      });
    }, 500 + i * 380));
  }

  function fillCart(d) {
    const stack = $('cart-stack');
    stack.textContent = '';
    const nights = scene.nights;
    const breakfast = (d.setAside || []).some((l) => /breakfast/i.test(l.supply));
    const cols = [];
    for (let i = 0; i < nights; i++) {
      const col = document.createElement('span');
      col.className = 'cart__col';
      stack.append(col);
      cols.push(col);
    }
    let t = 300;
    cols.forEach((col, i) => {
      const items = ['towel', 'towel', i % 3 === 0 ? 'linen' : null, i % 2 === 0 ? 'kit' : null, breakfast ? 'breakfast' : null].filter(Boolean);
      items.forEach((kind) => {
        st.later(() => {
          const it = document.createElement('span');
          it.className = 'cart__item cart__item--' + kind;
          col.append(it);
        }, t);
        t += 110;
      });
    });
    const refill = (d.refillsAskedFor || [])[0];
    if (refill) st.later(() => thought('Low: ' + refill.supply.toLowerCase()), t + 200);
    return t + 700;
  }

  function writeBill(lines, total, head) {
    $('bill').querySelector('.bill__head').textContent = head;
    const box = $('bill-lines');
    box.textContent = '';
    $('bill-total').classList.remove('is-on');
    $('bill-total').textContent = '';
    const shown = lines.length > 7 ? lines.slice(0, 5).concat([{ item: '…', total: '' }], lines.slice(-1)) : lines;
    shown.forEach((l, i) => st.later(() => {
      const row = document.createElement('span');
      row.className = 'bill__line' + (/city tax/i.test(l.item || '') ? ' is-tax' : '');
      const a = document.createElement('span');
      a.textContent = (l.item || '').replace('Night of ', '') + (l.units > 1 ? ' ×' + l.units : '');
      const b = document.createElement('span');
      b.textContent = l.total || '';
      row.append(a, b);
      box.append(row);
    }, 300 + i * 320));
    st.later(() => {
      const t = $('bill-total');
      const a = document.createElement('span');
      a.textContent = 'Total';
      const b = document.createElement('span');
      b.textContent = total || '';
      t.append(a, b);
      t.classList.add('is-on');
      st.spawn($('robot-fx'), 'fx-msg', total || '', null, 1800);
    }, 300 + shown.length * 320 + 200);
    return 300 + shown.length * 320 + 1400;
  }

  function housekeeping(d) {
    $('door-num').textContent = d.room || '';
    if (!$('cart-stack').children.length) fillCart({});
    st.later(() => {
      const box = document.createElement('div');
      box.className = 'sparkles';
      $('stage').querySelector('.hstage__floor').append(box);
      for (let i = 0; i < 10; i++) {
        st.later(() => st.spawn(box, 'fx-sparkle', '✦', { x: K.rnd(0, 64).toFixed(0) + 'px', y: K.rnd(0, 120).toFixed(0) + 'px' }, 1200), i * 140);
      }
    }, 2700);
    return 4400;
  }

  function checkout(d) {
    const inv = d.invoice || {};
    const lines = (inv.lines || []).map((s) => {
      const i = s.lastIndexOf(': ');
      return { item: i > 0 ? s.slice(0, i) : s, total: i > 0 ? s.slice(i + 2) : '' };
    });
    lines.push({ item: 'Deposit paid', total: inv.depositPaid ? '−' + inv.depositPaid : '' });
    const ms = writeBill(lines, inv.paidAtCheckOut ? inv.paidAtCheckOut + ' at the desk' : inv.total, 'Invoice ' + (inv.room || ''));
    const stars = $('stars').children;
    [...stars].forEach((s) => s.classList.remove('is-on'));
    [...stars].forEach((s, i) => st.later(() => s.classList.add('is-on'), ms - 600 + i * 220));
    return ms + 900;
  }

  function finale(d) {
    const s = $('stage');
    if (d.status === 'WAITING_LIST' || d.status === 'STOPPED') {
      s.dataset.hold = 'true';
      thought(d.status === 'WAITING_LIST' ? 'On the waiting list ✋' : 'Stopped ✋');
      return 2200;
    }
    s.dataset.won = 'true';
    if (d.guestAction === 'FRONT_DESK') {
      s.dataset.desk = 'true';
      $('badge-icon').textContent = '🛎️';
      $('badge-text').textContent = 'Request over to the front desk';
      $('badge').classList.add('is-desk');
      st.later(() => thought('Booked · front desk has the request'), 1600);
    }
    const fx = $('robot-fx');
    const colors = ['#ffd166', '#a58cff', '#6fd6ff', '#5fd39a', '#ff6b9a'];
    for (let i = 0; i < 26; i++) {
      st.later(() => st.spawn(fx, 'fx-confetti', '', {
        x: K.rnd(-170, 230).toFixed(0) + 'px', r: K.rnd(-400, 400).toFixed(0) + 'deg', c: colors[i % colors.length],
        t: K.rnd(1.4, 2.2).toFixed(2) + 's'
      }, 2400), 500 + i * 40);
    }
    return 3200;
  }

  function showFinal(ev, dl, addRow) {
    const d = (ev && ev.data) || {};
    addRow(dl, 'Booking', d.bookingId || '');
    addRow(dl, 'Status', d.status || '');
    addRow(dl, 'Room', (d.room || '') + (d.requestedRoom ? ' (asked for a ' + d.requestedRoom.toLowerCase() + ')' : ''));
    if (d.checkIn) addRow(dl, 'Stay', DATE.format(parse(d.checkIn)) + ' to ' + DATE.format(parse(d.checkOut)) + ', '
      + d.nights + (d.nights === 1 ? ' night, ' : ' nights, ') + d.guests + (d.guests === 1 ? ' guest' : ' guests'));
    addRow(dl, 'Booked through', d.channel || '');
    addRow(dl, 'Special request', d.specialRequest || '');
    if (d.guestAction) {
      addRow(dl, 'AI agent', (CATEGORY_NAMES[d.requestCategory] || '') + ' → ' + (ACTION_NAMES[d.guestAction] || d.guestAction)
        + (d.offeredExtra && EXTRA_NAMES[d.offeredExtra] ? ' (' + EXTRA_NAMES[d.offeredExtra] + ')' : '') + ' · mode ' + d.aiMode);
    }
    if (d.stayTotal) addRow(dl, 'Stay total', d.stayTotal + ' (city tax ' + d.cityTax + ')');
    if (d.deposit) addRow(dl, 'Deposit taken', d.deposit + ' (simulated)');
    if (d.netRevenue) addRow(dl, 'The hotel keeps', d.netRevenue + ' after ' + d.commission + ' commission');
    if (d.totalSeconds !== undefined) addRow(dl, 'Server time, all 11 steps', Number(d.totalSeconds).toFixed(1) + ' s');
    return {
      title: ev ? ev.explanation : 'The booking stopped.',
      note: d.status === 'WAITING_LIST' ? 'Step 4 found no room for every night, so nothing was charged and no AI was needed. Pick another night to see the whole path.'
        : FINAL_NOTES[d.aiMode] || ''
    };
  }

  const run = K.runner({
    steps: STEPS,
    opsWords: OPS_WORDS,
    javaTerms: JAVA_TERMS,
    modeWords: MODE_WORDS,
    eventsUrl: (id) => '/api/bookings/' + id + '/events',
    viewUrl: (id) => '/api/bookings/' + id,
    act,
    showFinal
  });

  function startRun(bookingId, data) {
    $('shop').hidden = true;
    scene.request = data.specialRequest;
    scene.nights = data.nights;
    scene.checkIn = data.checkIn;
    // The rooms left before this booking, for the calendar of step 4.
    scene.calendar = {};
    catalog.calendar.forEach((n) => { scene.calendar[n.date] = n.left; });
    resetScene(0, false);
    $('note-text').textContent = data.specialRequest;
    $('cart-stack').textContent = '';
    $('thanks').textContent = 'Thank you, ' + data.guestName + '. Booking ' + bookingId + ' is on its way through the backend.';
    run.start(bookingId, remaining);
  }

  // ---------- Start ----------
  K.setupEmbed();
  $('booking-form').addEventListener('submit', submit);
  document.querySelectorAll('.stepper__btn').forEach((b) => b.addEventListener('click', () => {
    const input = $(b.dataset.for);
    const max = Number(input.max) || 7;
    input.value = String(Math.min(max, Math.max(1, (Number(input.value) || 1) + Number(b.dataset.step))));
    renderDays();
    estimate();
  }));
  ['nights', 'guests', 'checkIn'].forEach((id) => $(id).addEventListener('change', () => { clampGuests(); renderDays(); estimate(); }));
  $('specialRequest').addEventListener('input', syncChips);
  $('specialRequest').value = CHIPS[0][1];
  renderChips();
  $('again').addEventListener('click', async () => {
    $('run').hidden = true;
    await refresh();
    $('shop').hidden = false;
    K.reveal($('shop'));
  });
  K.links();

  K.wake().then(async (ok) => {
    if (!ok) return;
    await refresh();
    $('wake').hidden = true;
    $('shop').hidden = false;
    if (remaining === 0) K.showLimit(null);
  });
})();
