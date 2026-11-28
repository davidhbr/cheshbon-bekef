'use strict';
// חשבון בכיף: PWA version of the Android app (same engine, same screens, same texts).

// ---------- Helpers ----------

/** Wrap a math expression so it stays left-to-right inside a Hebrew sentence (LRI ... PDI). */
const ltr = (s) => `⁦${s}⁩`;
const rand = (lo, hi) => lo + Math.floor(Math.random() * (hi - lo + 1));
const pick = (arr) => arr[Math.floor(Math.random() * arr.length)];
const esc = (s) => String(s).replace(/[&<>"]/g, (c) => ({ '&': '&amp;', '<': '&lt;', '>': '&gt;', '"': '&quot;' }[c]));

function h(tag, attrs = {}, ...children) {
  const el = document.createElement(tag);
  for (const [k, v] of Object.entries(attrs)) {
    if (v == null || v === false) continue;
    if (k.startsWith('on')) el.addEventListener(k.slice(2), v);
    else if (k === 'style' && typeof v === 'object') Object.assign(el.style, v);
    else el.setAttribute(k, v === true ? '' : v);
  }
  for (const c of children.flat()) if (c != null && c !== false) el.append(c instanceof Node ? c : String(c));
  return el;
}

// ---------- Storage (localStorage, never fatal) ----------

const store = {
  get(key, def) {
    try { const v = localStorage.getItem('mb.' + key); return v == null ? def : JSON.parse(v); } catch { return def; }
  },
  set(key, v) { try { localStorage.setItem('mb.' + key, JSON.stringify(v)); } catch { /* ignore */ } },
};
const Stats = {
  solved: () => store.get('solved', 0),
  addSolved: () => store.set('solved', Stats.solved() + 1),
};
const Settings = {
  level: () => store.get('level', 3),
  setLevel: (l) => store.set('level', l),
  showProduct: () => store.get('showProduct', false),
  setShowProduct: (v) => store.set('showProduct', v),
};

// ---------- Levels ----------

const LEVELS = [
  { id: 'VERY_EASY', title: 'קל מאוד', desc: '2 ספרות ÷ ספרה אחת', dividends: [10, 99], divisors: [2, 9],
    c1: '#3DD68C', c2: '#16A35F', sample: '84÷4', difficulty: 1 },
  { id: 'EASY', title: 'קל', desc: '3 ספרות ÷ ספרה אחת', dividends: [100, 999], divisors: [2, 9],
    c1: '#5CB8FF', c2: '#2F7BF5', sample: '545÷7', difficulty: 2 },
  { id: 'MEDIUM', title: 'בינוני', desc: '4 ספרות ÷ ספרה אחת', dividends: [1000, 9999], divisors: [2, 9],
    c1: '#9A7DFF', c2: '#6A4CFF', sample: '8531÷6', difficulty: 3 },
  { id: 'HARD', title: 'קשה', desc: '4 ספרות ÷ מספר דו-ספרתי', dividends: [1000, 9999], divisors: [11, 29],
    c1: '#FF7A93', c2: '#E5484D', sample: '8531÷37', difficulty: 4 },
];
const generate = (lvl) => [rand(...lvl.dividends), rand(...lvl.divisors)];

// ---------- Long division engine ----------

function longDivision(dividend, divisor) {
  if (!(divisor > 0)) throw new Error('divisor must be > 0');
  if (!(dividend >= 0)) throw new Error('dividend must be >= 0');
  const digits = String(dividend).split('').map(Number);
  let i = 0;
  let n = digits[0];
  while (n < divisor && i < digits.length - 1) { i++; n = n * 10 + digits[i]; }
  const startLength = i + 1;
  const steps = [];
  for (;;) {
    const q = Math.floor(n / divisor);
    const r = n % divisor;
    if (i < digits.length - 1) {
      i++;
      const nd = digits[i];
      const nn = r * 10 + nd;
      steps.push({ number: n, quotientDigit: q, product: q * divisor, remainder: r, nextDigit: nd, nextNumber: nn });
      n = nn;
    } else {
      steps.push({ number: n, quotientDigit: q, product: q * divisor, remainder: r, nextDigit: null, nextNumber: null });
      break;
    }
  }
  return {
    dividend, divisor, digits, startLength, steps,
    quotient: Math.floor(dividend / divisor),
    remainder: dividend % divisor,
    firstNeedsMoreDigits: startLength > 1 && digits[0] < divisor,
  };
}

// ---------- Division game (state machine) ----------

const Phase = { QUOTIENT: 0, PRODUCT: 1, REMAINDER: 2, BRING_DOWN: 3, DONE: 4 };
const praises = ['מעולה! 🎉', 'כל הכבוד! 👏', 'נכון! ⭐', 'יופי! 😊', 'אלופה! 🏆', 'מצוין! 💪'];

class DivisionGame {
  constructor(div, level) {
    this.div = div;
    this.stepIndex = 0;
    this.phase = Phase.QUOTIENT;
    this.input = '';
    this.feedback = null;
    this.wrongTries = 0;
    this.mistakes = 0;
    this.revealed = false;
    /** 1 = quotient only, 2 = + remainder, 3 = + bring down, 4 = + multiplication. */
    this.level = level;
  }

  get step() { return this.div.steps[this.stepIndex]; }
  get d() { return this.div.divisor; }

  asked(p) {
    switch (p) {
      case Phase.REMAINDER: return this.level >= 2;
      case Phase.BRING_DOWN: return this.level >= 3;
      case Phase.PRODUCT: return this.level >= 4;
      default: return true;
    }
  }

  /** Change the detail level; returns true if this finished the exercise. */
  changeLevel(l) {
    this.level = l;
    if (this.asked(this.phase)) return false;
    this.feedback = null;
    return this.advance();
  }

  expected() {
    const s = this.step;
    switch (this.phase) {
      case Phase.QUOTIENT: return s.quotientDigit;
      case Phase.PRODUCT: return s.product;
      case Phase.REMAINDER: return s.remainder;
      case Phase.BRING_DOWN: return s.nextNumber;
      default: return 0;
    }
  }

  type(digit) {
    if (this.phase === Phase.DONE || this.revealed) return;
    if (this.feedback && this.feedback.ok) this.feedback = null;
    if (this.input.length < 6) this.input = (this.input + digit).replace(/^0+/, '') || '0';
  }

  delete() { if (!this.revealed) this.input = this.input.slice(0, -1); }

  /** Returns true when the whole exercise has just been finished. */
  check() {
    if (this.input === '') return false;
    const v = Number(this.input);
    if (this.revealed) { this.feedback = null; return this.advance(); }
    if (v === this.expected()) { this.feedback = { ok: true, text: pick(praises) }; return this.advance(); }
    this.wrongTries++;
    this.mistakes++;
    if (this.wrongTries >= 3) {
      this.revealed = true;
      this.input = String(this.expected());
      this.feedback = { ok: false, text: `לא נורא! התשובה היא ${ltr(this.expected())}. לחצי ✓ כדי להמשיך` };
    } else {
      this.feedback = { ok: false, text: this.hint(v) };
      this.input = '';
    }
    return false;
  }

  hint(v) {
    const s = this.step;
    const d = this.d;
    const q = s.quotientDigit;
    switch (this.phase) {
      case Phase.QUOTIENT:
        return v * d > s.number
          ? `${ltr(`${v} × ${d} = ${v * d}`)} – זה יותר מ-${ltr(s.number)}. נסי מספר קטן יותר.`
          : `${ltr(`${v} × ${d} = ${v * d}`)} – עוד נשאר מקום ל-${ltr(d)} נוסף! נסי מספר גדול יותר.`;
      case Phase.PRODUCT:
        if (d >= 10) {
          const tens = Math.floor(d / 10) * 10;
          return `רמז: ${ltr(`${q} × ${tens} = ${q * tens}`)}, ועוד ${ltr(`${q} × ${d % 10} = ${q * (d % 10)}`)}`;
        }
        return `לא בדיוק. חשבי שוב ${ltr(`${q} × ${d}`)} 🙂`;
      case Phase.REMAINDER:
        return (v >= d ? `השארית תמיד קטנה מ-${ltr(d)}. ` : '') + `בדקי שוב את החיסור ${ltr(`${s.number} − ${s.product}`)}`;
      case Phase.BRING_DOWN:
        return `כותבים את הספרה ${ltr(s.nextDigit)} ליד השארית ${ltr(s.remainder)} – איזה מספר יוצא?`;
      default: return '';
    }
  }

  advance() {
    this.input = '';
    this.wrongTries = 0;
    this.revealed = false;
    do this.nextPhase(); while (!this.asked(this.phase));
    return this.phase === Phase.DONE;
  }

  nextPhase() {
    switch (this.phase) {
      case Phase.QUOTIENT: this.phase = Phase.PRODUCT; break;
      case Phase.PRODUCT: this.phase = Phase.REMAINDER; break;
      case Phase.REMAINDER: this.phase = this.step.nextNumber != null ? Phase.BRING_DOWN : Phase.DONE; break;
      case Phase.BRING_DOWN: this.stepIndex++; this.phase = Phase.QUOTIENT; break;
    }
  }

  question() {
    const s = this.step;
    const d = this.d;
    switch (this.phase) {
      case Phase.QUOTIENT: return `חילוק: כמה פעמים ${ltr(d)} נכנס ב-${ltr(s.number)}?`;
      case Phase.PRODUCT: return `כפל: כמה זה ${ltr(`${s.quotientDigit} × ${d}`)}?`;
      case Phase.REMAINDER: return `חיסור: כמה זה ${ltr(`${s.number} − ${s.product}`)}?`;
      case Phase.BRING_DOWN: return `מורידים את הספרה ${ltr(s.nextDigit)} למטה. מה המספר החדש?`;
      default: return '';
    }
  }
}

// ---------- The written long-division board (canvas) ----------

const C = {
  dividend: '#8A7320', product: '#1E4FFF', remainder: '#1E8A3A', quotient: '#0E9C9C', divisor: '#9B1FC4',
  ask: '#FFE9A8', work: '#E6E0FF', line: '#333333', orange: '#FF9F1C', doneHl: '#D7F5DF', gray: '#888888',
};

function layoutBoard(game, showProductLine) {
  const showP = showProductLine || game.level >= 4;
  const rps = showP ? 2 : 1; // rows per step
  const div = game.div;
  const n = div.steps.length;
  const k = game.stepIndex;
  const ph = game.phase;
  const input = game.input;

  const left = [], right = [], hls = [], rightHls = [], lines = [], arrows = [];
  const num = (row, endCol, s, color) => {
    s = String(s);
    [...s].forEach((ch, i) => left.push({ row, col: endCol - s.length + 1 + i, text: ch, color }));
  };
  /** The cell(s) where the child is currently typing. Returns the first column used. */
  const ask = (row, endCol) => {
    const s = input || '?';
    hls.push({ row, c0: endCol - s.length + 1, c1: endCol, color: C.ask });
    num(row, endCol, s, input ? '#000' : C.gray);
    return endCol - s.length + 1;
  };

  const bringingCol = ph === Phase.BRING_DOWN ? div.startLength + k : -99;
  div.digits.forEach((dg, i) => left.push({ row: 0, col: i, text: String(dg), color: i === bringingCol ? C.orange : C.dividend }));

  for (let j = 0; j < n; j++) {
    const s = div.steps[j];
    const e = div.startLength - 1 + j; // column of the last digit of this step's number
    const full = ph === Phase.DONE || j < k;
    const cur = j === k && ph !== Phase.DONE;
    if (!full && !cur) continue;
    const numStart = e - String(s.number).length + 1;

    if (cur && ph === Phase.QUOTIENT) hls.push({ row: rps * j, c0: numStart, c1: e, color: C.work });

    // Product row: "−49"
    const pr = 1 + 2 * j;
    const productKnown = showP && (full || (cur && ph >= Phase.REMAINDER));
    if (cur && ph === Phase.PRODUCT) {
      left.push({ row: pr, col: ask(pr, e) - 1, text: '−', color: C.product });
    } else if (productKnown) {
      const p = String(s.product);
      num(pr, e, p, C.product);
      left.push({ row: pr, col: e - p.length, text: '−', color: C.product });
    }
    if (productKnown || (cur && ph === Phase.PRODUCT)) {
      const typing = cur && ph === Phase.PRODUCT ? Math.max(input.length, 1) : 0;
      const pStart = e - Math.max(String(s.product).length, typing) + 1;
      lines.push({ row: pr, c0: Math.min(numStart, pStart) - 1, c1: e });
    }

    // Remainder row (+ brought-down digit)
    const rr = rps * (j + 1);
    if (cur && ph === Phase.REMAINDER) {
      ask(rr, e);
    } else if (cur && ph === Phase.BRING_DOWN) {
      if (!input) num(rr, e, s.remainder, C.remainder);
      ask(rr, e + 1);
      arrows.push({ col: e + 1, toRow: rr, color: C.orange });
    } else if (full) {
      if (s.nextNumber != null) {
        if (s.remainder > 0) num(rr, e, s.remainder, C.remainder);
        left.push({ row: rr, col: e + 1, text: String(s.nextDigit), color: C.dividend });
        arrows.push({ col: e + 1, toRow: rr, color: '#AAAAAA' });
      } else {
        num(rr, e, s.remainder, C.remainder);
        if (ph === Phase.DONE) hls.push({ row: rr, c0: e - String(s.remainder).length + 1, c1: e, color: C.doneHl });
      }
    }

    // Quotient digit (right side, row 1)
    if (cur && ph === Phase.QUOTIENT) {
      rightHls.push({ row: 1, c0: j, c1: j, color: C.ask });
      right.push({ row: 1, col: j, text: input || '?', color: input ? '#000' : C.gray });
    } else {
      right.push({ row: 1, col: j, text: String(s.quotientDigit), color: C.quotient });
    }
  }
  [...String(div.divisor)].forEach((ch, i) => right.push({ row: 0, col: i, text: ch, color: C.divisor }));

  let rows;
  switch (ph) {
    case Phase.QUOTIENT: rows = rps * k + 1; break;
    case Phase.PRODUCT: rows = rps * k + 2; break;
    case Phase.DONE: rows = rps * n + 1; break;
    default: rows = rps * (k + 1) + 1;
  }
  rows = Math.max(2, rows);
  const rightCols = Math.max(String(div.divisor).length, n, 2);
  return { left, right, hls, rightHls, lines, arrows, rows, rightCols, len: div.digits.length };
}

function drawBoard(canvas, availWidth, game, showProduct) {
  const L = layoutBoard(game, showProduct);
  const totalCells = (L.len + 1) + 0.8 + L.rightCols + 0.4;
  const cw = Math.min(44, availWidth / totalCells);
  const rh = cw * 1.3;
  const W = cw * totalCells;
  const H = rh * L.rows + 8;
  const dpr = window.devicePixelRatio || 1;
  canvas.width = Math.round(W * dpr);
  canvas.height = Math.round(H * dpr);
  canvas.style.width = W + 'px';
  canvas.style.height = H + 'px';
  const ctx = canvas.getContext('2d');
  ctx.setTransform(dpr, 0, 0, dpr, 0, 0);
  ctx.clearRect(0, 0, W, H);

  const pad = 2;
  const lx = (col) => (col + 1) * cw;
  const barX = (L.len + 1) * cw + 0.4 * cw;
  const rx = (col) => barX + 0.4 * cw + col * cw;

  const drawHl = (x0, x1, row, c) => {
    ctx.fillStyle = c;
    ctx.beginPath();
    const x = x0 + pad, y = row * rh + pad, w = x1 - x0 - 2 * pad, hh = rh - 2 * pad;
    if (ctx.roundRect) ctx.roundRect(x, y, w, hh, 8); else ctx.rect(x, y, w, hh);
    ctx.fill();
  };
  L.hls.forEach((it) => drawHl(lx(it.c0), lx(it.c1) + cw, it.row, it.color));
  L.rightHls.forEach((it) => drawHl(rx(it.c0), rx(it.c1) + cw, it.row, it.color));

  ctx.font = `bold ${cw * 0.82}px system-ui, -apple-system, Roboto, sans-serif`;
  ctx.textAlign = 'center';
  ctx.textBaseline = 'middle';
  ctx.direction = 'ltr';
  const drawCell = (x, row, text, color) => {
    ctx.fillStyle = color;
    ctx.fillText(text, x + cw / 2, row * rh + rh / 2 + cw * 0.04);
  };
  L.left.forEach((it) => drawCell(lx(it.col), it.row, it.text, it.color));
  L.right.forEach((it) => drawCell(rx(it.col), it.row, it.text, it.color));

  ctx.strokeStyle = C.line;
  ctx.lineWidth = 2.5;
  ctx.lineCap = 'butt';
  const line = (x0, y0, x1, y1) => { ctx.beginPath(); ctx.moveTo(x0, y0); ctx.lineTo(x1, y1); ctx.stroke(); };
  L.lines.forEach((it) => { const y = (it.row + 1) * rh; line(lx(it.c0) + pad, y, lx(it.c1) + cw, y); });
  // Division bar
  line(barX, 4, barX, H);
  line(barX, rh, rx(L.rightCols), rh);

  // Dotted arrows for brought-down digits
  L.arrows.forEach((it) => {
    const x = lx(it.col) + cw / 2;
    const y0 = rh * 0.92;
    const y1 = it.toRow * rh + rh * 0.12;
    ctx.save();
    ctx.strokeStyle = it.color;
    ctx.lineWidth = 2;
    ctx.setLineDash([6, 4]);
    line(x, y0, x, y1);
    ctx.restore();
    const a = 6;
    ctx.fillStyle = it.color;
    ctx.beginPath();
    ctx.moveTo(x - a / 2, y1 - a); ctx.lineTo(x + a / 2, y1 - a); ctx.lineTo(x, y1); ctx.closePath();
    ctx.fill();
  });
}

// ---------- Shared UI pieces ----------

const app = document.getElementById('app');
let onKey = null; // physical keyboard handler of the current screen
let onResize = null;

function Header(title, onBack, ...actions) {
  return h('div', { class: 'header' },
    h('button', { class: 'back', onclick: onBack }, '→ חזרה'),
    h('div', { class: 'title' }, title),
    ...actions);
}

function Keypad(onDigit, onDelete, onOk) {
  const key = (label, cls, fn) => h('button', { class: 'key ' + cls, onclick: fn }, label);
  const pad = h('div', { class: 'keypad' });
  for (const d of [1, 2, 3, 4, 5, 6, 7, 8, 9]) pad.append(key(String(d), '', () => onDigit(d)));
  pad.append(key('⌫', 'del', onDelete), key('0', '', () => onDigit(0)), key('✓', 'ok', onOk));
  onKey = (e) => {
    if (e.key >= '0' && e.key <= '9') onDigit(Number(e.key));
    else if (e.key === 'Backspace') onDelete();
    else if (e.key === 'Enter') onOk();
    else return;
    e.preventDefault();
  };
  return pad;
}

function setFeedback(el, f) {
  el.className = 'feedback' + (f ? (f.ok ? ' ok' : ' bad') : '');
  el.textContent = f ? f.text : '';
}

function setAnswer(el, input) {
  el.textContent = input || '?';
  el.classList.toggle('empty', !input);
}

// ---------- Navigation ----------

function go(screen, { replace = false } = {}) {
  onKey = null;
  onResize = null;
  app.replaceChildren();
  if (screen.name !== 'menu') {
    // One history entry above the menu, so the Android back button returns to the menu.
    if (!history.state || !history.state.inner) history.pushState({ inner: true }, '');
    else if (replace) history.replaceState({ inner: true }, '');
  }
  ({ menu: MenuScreen, division: DivisionScreen, custom: CustomScreen, mult: MultiplicationScreen })[screen.name](screen);
}
function toMenu() {
  if (history.state && history.state.inner) history.back(); // popstate will show the menu
  else go({ name: 'menu' });
}
window.addEventListener('popstate', () => go({ name: 'menu' }));
document.addEventListener('keydown', (e) => { if (onKey && !(e.target instanceof HTMLInputElement)) onKey(e); });
window.addEventListener('resize', () => onResize && onResize());

// ---------- Menu ----------

function MenuScreen() {
  const solved = Stats.solved();
  const tile = ({ title, sub, c1, c2, big, difficulty }, onClick) =>
    h('button', { class: 'tile', style: { background: `linear-gradient(135deg, ${c1}, ${c2})`, boxShadow: `0 4px 12px ${c2}66` }, onclick: onClick },
      h('span', { class: 'big' }, big),
      difficulty > 0 && h('span', { class: 'dots' }, [0, 1, 2, 3].map((i) => h('i', { class: i < difficulty ? 'on' : null }))),
      h('span', { class: 't' }, title),
      h('span', { class: 's' }, sub));

  const levelTile = (lvl) => tile(
    { title: lvl.title, sub: lvl.desc, c1: lvl.c1, c2: lvl.c2, big: lvl.sample, difficulty: lvl.difficulty },
    () => { const [a, b] = generate(lvl); go({ name: 'division', level: lvl, a, b }); });

  app.append(h('div', { class: 'screen menu' },
    h('div', { class: 'banner' },
      h('img', { src: 'icons/logo.png', alt: '' }),
      h('div', {},
        h('h1', {}, 'חשבון בכיף'),
        h('div', { class: 'sub' }, 'מתרגלים חילוק ארוך ✏️'),
        solved > 0 && h('div', { class: 'solved' }, `⭐ פתרת ${solved} תרגילים`))),
    h('div', { class: 'tiles' },
      h('h2', {}, 'חילוק ארוך'),
      h('div', { class: 'tile-row' }, levelTile(LEVELS[0]), levelTile(LEVELS[1])),
      h('div', { class: 'tile-row' }, levelTile(LEVELS[2]), levelTile(LEVELS[3])),
      h('h2', {}, 'עוד'),
      h('div', { class: 'tile-row' },
        tile({ title: 'תרגיל משלי', sub: 'תרגיל מהשיעורים', c1: '#FF7EC0', c2: '#D63B88', big: '✏️', difficulty: 0 },
          () => go({ name: 'custom' })),
        tile({ title: 'לוח הכפל', sub: 'חימום מהיר', c1: '#FFC04D', c2: '#FF8A1C', big: '7×8', difficulty: 0 },
          () => go({ name: 'mult' }))))));
}

// ---------- Division ----------

const levelNames = { 1: 'רק ספרת התוצאה', 2: 'תוצאה + שארית', 3: 'תוצאה + שארית + הורדת ספרה', 4: 'כל השלבים (גם כפל)' };

function DivisionScreen({ level, a, b }) {
  const game = new DivisionGame(longDivision(a, b), Settings.level());
  window.__game = game; // handy for debugging from the console
  let showProduct = Settings.showProduct();
  let settingsOpen = false;
  let lastPos = '';

  const canvas = h('canvas');
  const boardBox = h('div', { class: 'board' }, canvas);
  const note = game.div.firstNeedsMoreDigits
    ? h('div', { class: 'note' }, `💡 ${ltr(b)} לא נכנס ב-${ltr(game.div.digits[0])}, לכן מתחילים מ-${ltr(game.div.steps[0].number)}`)
    : null;
  const work = h('div', { class: 'work' }, note, boardBox);
  const question = h('div', { class: 'question' });
  const feedback = h('div', { class: 'feedback' });
  const bottom = h('div', {});
  const settingsBox = h('div', {});

  const finished = () => Stats.addSolved();

  // Settings panel
  const range = h('input', { type: 'range', min: 1, max: 4, step: 1, value: game.level });
  const lvlLabel = h('div', { class: 'lbl' });
  const productCb = h('input', { type: 'checkbox' });
  const settings = h('div', { class: 'settings' },
    lvlLabel, range,
    h('label', { class: 'switch-row' },
      h('span', {}, `להציג את שורת הכפל (למשל ${ltr('−49')})`),
      h('span', { class: 'switch' }, productCb, h('span', { class: 'slider' }))));
  range.addEventListener('input', () => {
    const l = Number(range.value);
    if (l === game.level) return;
    Settings.setLevel(l);
    if (game.changeLevel(l)) finished();
    update();
  });
  productCb.addEventListener('change', () => { showProduct = productCb.checked; Settings.setShowProduct(showProduct); update(); });

  const keypad = Keypad(
    (d) => { game.type(d); update(); },
    () => { game.delete(); update(); },
    () => { if (game.check()) finished(); update(); });
  const asking = h('div', {}, question, feedback, keypad);

  const onNext = level ? () => { const [x, y] = generate(level); go({ name: 'division', level, a: x, b: y }, { replace: true }); } : null;

  function doneBlock() {
    const div = game.div;
    const stars = game.mistakes === 0 ? 3 : game.mistakes <= 2 ? 2 : 1;
    const check = `${div.quotient} × ${div.divisor}` + (div.remainder > 0 ? ` + ${div.remainder}` : '') + ` = ${div.dividend}`;
    return h('div', { class: 'done' },
      h('div', { class: 'stars' }, '⭐'.repeat(stars) + '☆'.repeat(3 - stars)),
      h('div', { class: 'bravo' }, `סיימת! ${pick(praises)}`),
      h('div', { class: 'result' },
        h('span', { class: 'eq' }, `${div.dividend} : ${div.divisor} = ${div.quotient}`),
        div.remainder > 0 && h('span', { class: 'chip' }, `שארית ${ltr(div.remainder)}`)),
      h('div', { class: 'check' }, `בדיקה: ${ltr(check)} ✔`),
      h('div', { class: 'btns' },
        onNext && h('button', { class: 'btn', onclick: onNext }, 'תרגיל חדש ➜'),
        h('button', { class: 'btn outline', onclick: toMenu }, 'לתפריט')));
  }

  function redrawBoard() { drawBoard(canvas, boardBox.clientWidth || 320, game, showProduct); }

  function update() {
    // Settings panel
    if (settingsOpen) {
      range.value = game.level;
      lvlLabel.textContent = `כמה שלבים לכתוב? ${levelNames[game.level]}`;
      productCb.checked = showProduct || game.level >= 4;
      productCb.disabled = game.level >= 4;
      if (!settings.isConnected) settingsBox.append(settings);
    } else settings.remove();

    if (note) note.hidden = !(game.stepIndex === 0 && game.phase === Phase.QUOTIENT);
    redrawBoard();

    if (game.phase === Phase.DONE) {
      if (!bottom.querySelector('.done')) { bottom.replaceChildren(doneBlock()); onKey = (e) => { if (e.key === 'Enter' && onNext) onNext(); }; }
    } else {
      question.textContent = game.question();
      setFeedback(feedback, game.feedback);
      if (!asking.isConnected) bottom.replaceChildren(asking);
    }

    // Scroll to the bottom of the board when the step/phase changes.
    const pos = `${game.stepIndex}/${game.phase}`;
    if (pos !== lastPos) { lastPos = pos; work.scrollTo({ top: work.scrollHeight, behavior: 'smooth' }); }
  }

  app.append(h('div', { class: 'screen' },
    Header('חילוק ארוך', toMenu, h('button', { class: 'gear', 'aria-label': 'הגדרות', onclick: () => { settingsOpen = !settingsOpen; update(); } }, '⚙')),
    settingsBox, work, bottom));
  onResize = redrawBoard;
  update();
}

// ---------- Custom exercise ----------

function CustomScreen() {
  const field = (label, max) => {
    const input = h('input', { type: 'text', inputmode: 'numeric', pattern: '[0-9]*', autocomplete: 'off' });
    input.addEventListener('input', () => { input.value = input.value.replace(/\D/g, '').slice(0, max); validate(); });
    input.addEventListener('keydown', (e) => { if (e.key === 'Enter' && !start.disabled) start.click(); });
    return [h('div', { class: 'field' }, h('label', {}, label), input), input];
  };
  const [fa, ia] = field('המספר שמחלקים (למשל 545)', 6);
  const [fb, ib] = field('מחלקים ב... (למשל 7)', 2);
  const err = h('div', { class: 'error' });
  const start = h('button', { class: 'btn', disabled: true, onclick: () => go({ name: 'division', level: null, a: Number(ia.value), b: Number(ib.value) }, { replace: true }) }, 'בואי נתחיל!');

  function validate() {
    const a = ia.value, b = ib.value;
    const av = Number(a), bv = Number(b);
    let error = null;
    if (a && b) {
      if (av < 1) error = 'המספר המחולק צריך להיות לפחות 1';
      else if (bv < 1 || bv > 99) error = 'המחלק צריך להיות בין 1 ל-99';
    }
    err.textContent = error || '';
    start.disabled = !!error || !a || !b;
  }

  app.append(h('div', { class: 'screen' },
    Header('תרגיל משלי', toMenu),
    h('div', { class: 'form' }, fa, fb, err, start)));
  ia.focus();
}

// ---------- Multiplication ----------

function MultiplicationScreen() {
  const newPair = () => [rand(2, 10), rand(2, 10)];
  let pair = newPair();
  let input = '';
  let wrong = 0, correct = 0, streak = 0, best = 0;
  let feedback = null;

  const q = h('div', { class: 'mult-q' });
  const ans = h('div', { class: 'answer' });
  const fb = h('div', { class: 'feedback' });
  const cCorrect = h('span', { style: { color: 'var(--green)' } });
  const cStreak = h('span', { style: { color: 'var(--orange)' } });
  const cBest = h('span', { style: { color: 'var(--purple)' } });

  function next() {
    let p = newPair();
    while (p[0] === pair[0] && p[1] === pair[1]) p = newPair();
    pair = p; input = ''; wrong = 0;
  }
  function update() {
    const [a, b] = pair;
    q.textContent = `${a} × ${b} = ?`;
    setAnswer(ans, input);
    setFeedback(fb, feedback);
    cCorrect.textContent = `נכונות: ${correct}`;
    cStreak.textContent = `רצף: ${streak} 🔥`;
    cBest.textContent = `שיא: ${best}`;
  }
  const ok = () => {
    if (input === '') return;
    const [a, b] = pair;
    const v = Number(input);
    if (v === a * b) {
      correct++; streak++; if (streak > best) best = streak;
      feedback = { ok: true, text: `${ltr(`${a} × ${b} = ${a * b}`)} נכון! ⭐` };
      next();
    } else {
      streak = 0; wrong++;
      if (wrong >= 2) {
        feedback = { ok: false, text: `התשובה היא ${ltr(`${a} × ${b} = ${a * b}`)}. ננסה עוד אחד!` };
        next();
      } else {
        feedback = { ok: false, text: 'כמעט! נסי שוב 🙂' };
        input = '';
      }
    }
    update();
  };

  app.append(h('div', { class: 'screen' },
    Header('לוח הכפל', toMenu),
    h('div', { class: 'counters' }, cCorrect, cStreak, cBest),
    h('div', { class: 'mult-center' }, q, ans, fb),
    Keypad(
      (d) => { if (input.length < 3) input = (input + d).replace(/^0+/, '') || '0'; update(); },
      () => { input = input.slice(0, -1); update(); },
      ok)));
  update();
}

// ---------- Boot ----------

if (history.state && history.state.inner) history.replaceState(null, '');
go({ name: 'menu' });

if ('serviceWorker' in navigator && location.protocol !== 'file:') {
  window.addEventListener('load', () => navigator.serviceWorker.register('sw.js').catch(() => {}));
}
