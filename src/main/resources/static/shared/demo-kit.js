/*
 * DemoKit: the parts every demo page shares (the logistics demo at /logistics/ and the hotel demo at /hotel/).
 * It talks to the API, follows the live steps with EventSource (Server-Sent Events), draws the 11 step dots,
 * fills the purple "What happens" card and the dark "In Java terms" card, pauses when a finished step is
 * clicked, and shows the summary at the end. Each demo gives it its step names, its words and its scene.
 *
 * Every text that comes from the server or from the visitor is written with textContent, never as HTML.
 * (The shop at / is older and has the same logic inside its own app.js.)
 *
 * The page needs these ids: timeline, pause, pause-text, pause-left, pause-go, ex-step, ex-what, ex-now,
 * ex-now-label, ex-now-text, ex-term, ex-class, ex-mode, ex-technical, ex-json, final, final-title, final-sum,
 * final-note, again, run, limit, limit-title, limit-text, wake, and a #demo box around everything.
 */
(() => {
  'use strict';

  const CONFIG = Object.assign({
    api: '',
    githubUrl: 'https://github.com/saftamaria/ai-order-flow-demo',
    donateUrl: '',   // "Buy me a coffee": the button shows once this is filled in
    aiPagesUrl: ''
  }, window.DEMO_CONFIG || {});

  // How long each step stays on screen at least, so the robot has time to act it out (about 2 minutes a run).
  const MIN_STEP_MS = 10000;
  const RUNNING_MS = 1500;
  const SKIPPED_MS = 6000;
  // A click on a finished step pauses the run; it carries on by itself after this long, or at "Continue now".
  const PAUSE_MS = 60000;

  const $ = (id) => document.getElementById(id);
  const reduceMotion = window.matchMedia('(prefers-reduced-motion: reduce)').matches;
  const sleep = (ms) => new Promise((r) => setTimeout(r, reduceMotion ? Math.min(ms, 400) : ms));
  const rnd = (a, b) => a + Math.random() * (b - a);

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
  function setupEmbed() {
    if (!EMBED) return;
    document.documentElement.classList.add('is-embed');
    // Measure the demo itself: the document is never shorter than the iframe, so it could only ever grow.
    const box = $('demo');
    const tell = () => window.parent.postMessage({ type: 'aod-height', height: Math.ceil(box.getBoundingClientRect().height) }, '*');
    new ResizeObserver(tell).observe(box);
    window.addEventListener('load', tell);
  }

  // ---------- API ----------
  async function api(path, options) {
    const res = await fetch(CONFIG.api + path, Object.assign({ headers: { 'Content-Type': 'application/json' } }, options));
    let body = null;
    try { body = await res.json(); } catch (e) { /* empty body */ }
    return { status: res.status, body };
  }

  // The free server sleeps when nobody uses it: ask until it answers (up to about 2 minutes).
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

  function showLimit(body) {
    $('limit-title').textContent = (body && body.title) || 'You have used both tries of this demo from this connection.';
    $('limit-text').textContent = (body && body.message) || 'To protect the demo, each IP address gets 2 tries of each demo per 24 hours. You can download the code from GitHub and run it on your own computer with no limits.';
    $('limit').hidden = false;
    reveal($('limit'));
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
      if (coffee && EMBED) {
        coffee.addEventListener('click', () => window.parent.postMessage({ type: 'aod-support', url: CONFIG.donateUrl }, '*'));
      }
      add(CONFIG.aiPagesUrl, 'AI automation for your business', 'btn--ghost');
      box.hidden = !box.children.length;
      otherDemos(box);
    });
  }

  // The three demos of this app. Under every row of links (the limit message points to them) a line leads to the
  // other two; inside the iframe on another site it opens them in a new tab instead of replacing the embedded one.
  const DEMOS = [
    { path: '/', name: 'Online shop order' },
    { path: '/logistics/', name: 'Parcel abroad and a return' },
    { path: '/hotel/', name: 'Hotel booking' },
  ];
  function otherDemos(box) {
    let line = box.nextElementSibling;
    if (!line || !line.classList.contains('other-demos')) {
      line = document.createElement('p');
      line.className = 'other-demos';
      box.after(line);
    }
    let here = window.location.pathname.replace(/index\.html$/, '');
    if (!here.endsWith('/')) here += '/';
    line.textContent = 'Try the other demos: ';
    DEMOS.filter((d) => d.path !== here).forEach((d, i) => {
      if (i) line.append(' · ');
      const a = document.createElement('a');
      a.href = d.path;
      a.textContent = d.name;
      if (EMBED) { a.target = '_blank'; a.rel = 'noopener'; }
      line.append(a);
    });
  }

  function addRow(dl, k, v) {
    const dt = document.createElement('dt');
    dt.textContent = k;
    const dd = document.createElement('dd');
    dd.textContent = v;
    dl.append(dt, dd);
  }

  // ---------- The stage: short-lived effects that a replay can cancel ----------
  // later(fn, ms) runs fn unless the scene was reset since; spawn() adds a short-lived element.
  function stage() {
    let token = 0;
    let timers = [];
    return {
      reset() {
        token++;
        timers.forEach(clearTimeout);
        timers = [];
      },
      later(fn, ms) {
        const t = token;
        timers.push(setTimeout(() => { if (t === token) fn(); }, reduceMotion ? 0 : ms));
      },
      spawn(parent, cls, text, vars, life) {
        const el = document.createElement('span');
        el.className = cls;
        if (text) el.textContent = text;
        Object.entries(vars || {}).forEach(([k, v]) => el.style.setProperty('--' + k, String(v)));
        parent.append(el);
        setTimeout(() => el.remove(), reduceMotion ? 300 : (life || 2000));
        return el;
      }
    };
  }

  /*
   * runner(opts): the live panel of one demo.
   *   opts.steps       11 step titles
   *   opts.opsWords    { 1: 'plain words for anybody', ... }
   *   opts.javaTerms   { 1: 'the Java / Spring name of what happens', ... }
   *   opts.modeWords   { LIVE: ..., CACHED: ..., SIMULATED: ... } for the AI step
   *   opts.eventsUrl   (id) => '/api/.../{id}/events'
   *   opts.viewUrl     (id) => '/api/.../{id}' (used when the stream drops)
   *   opts.act         (step, ev, running) => ms: plays the step on the scene, returns how long it lasts
   *   opts.onDone      (ev) => void: called once for every finished step (before act), e.g. to keep scene state
   *   opts.showFinal   (ev, dl, addRow) => { title, note }: fills the summary list dl, returns the texts around it
   */
  function runner(opts) {
    const seen = {};
    let running = false;
    let pauseUntil = 0;
    let pauseTick = null;
    let remainingAfter = null;

    function buildTimeline() {
      const ol = $('timeline');
      ol.textContent = '';
      opts.steps.forEach((title, i) => {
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
        b.setAttribute('aria-label', 'Play step ' + step + ' again: ' + opts.steps[step - 1]);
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

    function explain(ev) {
      $('ex-step').textContent = 'Step ' + ev.step + ' · ' + ev.title
        + (ev.status === 'RUNNING' ? ' · running…' : ev.status === 'SKIPPED' ? ' · skipped' : '');
      $('ex-what').textContent = opts.opsWords[ev.step] || '';
      $('ex-now').hidden = !ev.explanation;
      $('ex-now-label').textContent = ev.status === 'RUNNING' ? 'Right now:' : ev.status === 'SKIPPED' ? 'Skipped in this run:' : 'In this run:';
      $('ex-now-text').textContent = ev.explanation || '';
      $('ex-term').textContent = opts.javaTerms[ev.step] || '';
      $('ex-class').textContent = ev.javaClass || '';
      $('ex-technical').textContent = ev.technical
        || (ev.status === 'RUNNING' ? 'The server is running ' + (ev.javaClass || 'this step') + '…' : ev.explanation || 'This step was skipped.');
      $('ex-json').textContent = JSON.stringify(ev.data || {}, null, 2);
      const mode = $('ex-mode');
      if (ev.aiMode) {
        mode.hidden = false;
        mode.textContent = 'AI mode: ' + ev.aiMode + ' · ' + ((opts.modeWords || {})[ev.aiMode] || '');
      } else {
        mode.hidden = true;
      }
    }

    function replay(step) {
      const ev = seen[step];
      if (!ev) return;
      explain(ev);
      markCurrent(step);
      opts.act(step, ev, false);
      if (running) pause(step);
    }

    function pause(step) {
      pauseUntil = Date.now() + PAUSE_MS;
      $('pause-text').textContent = 'Paused on step ' + step + '. The run carries on by itself in ';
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

    async function whilePaused() {
      while (pauseUntil && Date.now() < pauseUntil) await new Promise((r) => setTimeout(r, 250));
    }

    async function play(ev, ctx) {
      setDot(ev.step, ev.status);
      explain(ev);
      markCurrent(ev.step);
      if (ev.status === 'RUNNING') {
        opts.act(ev.step, ev, true);
        await sleep(RUNNING_MS);
        return;
      }
      seen[ev.step] = ev;
      if (opts.onDone) opts.onDone(ev);
      const ms = opts.act(ev.step, ev, false) || 0;
      if (ev.step === 11) ctx.final = ev;
      await sleep(Math.max(ev.status === 'SKIPPED' ? SKIPPED_MS : MIN_STEP_MS, ms + 600));
    }

    function showFinal(ev) {
      const dl = $('final-sum');
      dl.textContent = '';
      const texts = opts.showFinal(ev, dl, addRow) || {};
      $('final-title').textContent = texts.title || (ev ? ev.explanation : 'The run stopped.');
      $('final-note').textContent = texts.note || '';
      $('final').hidden = false;
      $('again').hidden = remainingAfter === 0;
      reveal($('final'));
    }

    // Starts following one run. remaining: the tries left after this one (hides "Try again" at 0).
    function start(id, remaining) {
      remainingAfter = remaining;
      Object.keys(seen).forEach((k) => { delete seen[k]; });
      $('limit').hidden = true;
      $('run').hidden = false;
      $('final').hidden = true;
      buildTimeline();
      resume();
      running = true;
      reveal($('run'));

      const queue = [];
      let wakeUp = null;
      let closed = false;
      let polling = false;
      // How many events arrived so far: the server's list of steps holds the same events in the same order,
      // so after a dropped stream only the ones past this count are new (queue.length counts the unplayed ones).
      let received = 0;
      const isFinal = (ev) => ev.step === 11 && ev.status !== 'RUNNING';
      const nudge = () => { if (wakeUp) { wakeUp(); wakeUp = null; } };
      const source = new EventSource(CONFIG.api + opts.eventsUrl(encodeURIComponent(id)));
      source.addEventListener('step', (e) => {
        const ev = JSON.parse(e.data);
        queue.push(ev);
        received++;
        if (isFinal(ev)) { closed = true; source.close(); }
        nudge();
      });
      source.onerror = () => {
        if (closed) return;
        // The stream dropped (a proxy timeout, a phone going to sleep): read the run from the server every few
        // seconds until its last step, instead of waiting forever or stopping halfway while it still runs.
        source.close();
        closed = true;
        polling = true;
        (async () => {
          for (let i = 0; i < 40; i++) {
            let steps = null;
            try {
              const r = await api(opts.viewUrl(encodeURIComponent(id)));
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
            await new Promise((r) => { wakeUp = r; setTimeout(r, 4000); });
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

    $('pause-go').addEventListener('click', resume);
    return { start, resume };
  }

  window.DemoKit = { CONFIG, $, sleep, rnd, reduceMotion, EMBED, reveal, setupEmbed, api, wake, showLimit, links, stage, runner };
})();
