#!/usr/bin/env node
// Landing-page smoke check.
//
// The live counters on docs/index.html broke in the cheapest possible way: app.js looks elements up
// by id, and a renamed or deleted id makes `getElementById` return null, so the pill keeps its "—"
// placeholder forever and nothing fails loudly. These checks catch that class of bug without a
// browser:
//
//   1. every id app.js looks up exists in index.html;
//   2. every counter placeholder in index.html ("—" / "loading…") is actually written by app.js,
//      i.e. no permanently-empty pill;
//   3. with --live, app.js is executed against the real GitHub API inside a stub DOM and the numeric
//      counters must end up holding numbers.
//
// Usage: node tools/site-live-check.mjs [--live]
import { readFileSync } from "node:fs";
import { dirname, join } from "node:path";
import { fileURLToPath } from "node:url";
import vm from "node:vm";

const here = dirname(fileURLToPath(import.meta.url));
const root = join(here, "..");
const js = readFileSync(join(root, "docs", "app.js"), "utf8");
const html = readFileSync(join(root, "docs", "index.html"), "utf8");

const failures = [];
const htmlIds = new Set([...html.matchAll(/\bid="([^"]+)"/g)].map((m) => m[1]));
const referenced = new Set([
  ...[...js.matchAll(/\$\("([^"]+)"\)/g)].map((m) => m[1]),
  ...[...js.matchAll(/getElementById\("([^"]+)"\)/g)].map((m) => m[1]),
]);

// 1. lookups that can never resolve
for (const id of [...referenced].sort()) {
  if (!htmlIds.has(id)) failures.push(`app.js looks up id "${id}" but index.html has no such element`);
}

// 2. placeholders that nothing fills in
const placeholderIds = [...html.matchAll(/id="([^"]+)"[^>]*>(?:&mdash;|\u2014|loading&hellip;|0)</g)]
  .map((m) => m[1]);
for (const id of placeholderIds) {
  if (!referenced.has(id)) failures.push(`index.html leaves id "${id}" as a placeholder that app.js never writes`);
}

// 3. execute app.js in a stub DOM and read the counters back
const elements = new Map();
function element(id = "") {
  if (elements.has(id)) return elements.get(id);
  const el = {
    id,
    tagName: "DIV",
    textContent: "",
    innerHTML: "",
    hidden: false,
    children: [],
    dataset: {},
    style: { setProperty() {}, removeProperty() {} },
    classList: { add() {}, remove() {}, toggle() {}, contains: () => false },
    appendChild(c) { this.children.push(c); return c; },
    removeChild() {},
    insertBefore(c) { return this.appendChild(c); },
    setAttribute(k, v) { this[k] = v; },
    getAttribute(k) { return this[k] ?? null; },
    removeAttribute(k) { delete this[k]; },
    hasAttribute(k) { return k in this; },
    addEventListener() {},
    removeEventListener() {},
    querySelector: () => element(),
    querySelectorAll: () => [],
    closest: () => null,
    focus() {}, blur() {}, click() {}, scrollIntoView() {},
    getBoundingClientRect: () => ({ width: 320, height: 80, top: 0, left: 0, right: 320, bottom: 80 }),
    getContext: () => new Proxy({}, { get: () => () => 0, set: () => true }),
  };
  elements.set(id, el);
  return el;
}

function makeStore() {
  const m = new Map();
  return {
    getItem: (k) => (m.has(k) ? m.get(k) : null),
    setItem: (k, v) => m.set(k, String(v)),
    removeItem: (k) => m.delete(k),
  };
}
// One instance each, so a value written by the page is still there when it reads it back.
const sessionStorageStub = makeStore();
const localStorageStub = makeStore();

const documentStub = new Proxy({
  hidden: false,
  documentElement: element("html"),
  body: element("body"),
  head: element("head"),
  getElementById: (id) => element(id),
  querySelector: (sel) => element(sel),
  querySelectorAll: () => [],
  createElement: (tag) => { const e = element(); e.tagName = tag.toUpperCase(); return e; },
  createElementNS: (ns, tag) => {
    const e = element();
    e.tagName = String(tag).toUpperCase();
    e.setAttributeNS = (n, k, v) => { e[k] = v; };
    return e;
  },
  createTextNode: (t) => ({ textContent: t }),
  addEventListener() {},
  removeEventListener() {},
}, {
  get: (target, prop) => (prop in target ? target[prop] : undefined),
});

const rafQueue = [];
const sandbox = {
  document: documentStub,
  console,
  fetch: globalThis.fetch,
  performance,
  Date,
  Math,
  JSON,
  Number,
  String,
  Boolean,
  Array,
  Object,
  RegExp,
  Error,
  Promise,
  isNaN,
  parseInt,
  parseFloat,
  encodeURIComponent,
  decodeURIComponent,
  requestAnimationFrame: (cb) => { rafQueue.push(cb); return rafQueue.length; },
  cancelAnimationFrame: () => {},
  setTimeout: (fn) => { try { fn(); } catch { /* timer-only code */ } return 0; },
  clearTimeout: () => {},
  setInterval: () => 0,
  sessionStorage: sessionStorageStub,
  localStorage: localStorageStub,
  clearInterval: () => {},
  IntersectionObserver: class { observe() {} unobserve() {} disconnect() {} },
  ResizeObserver: class { observe() {} unobserve() {} disconnect() {} },
  URL,
  Blob: class {},
  navigator: { userAgent: "site-live-check", clipboard: { writeText: async () => {} }, vibrate: () => {} },
  location: { href: "https://gost-co.github.io/gost-music/", hash: "", search: "" },
  history: { replaceState() {}, pushState() {} },
  getComputedStyle: () => ({ getPropertyValue: () => "", setProperty() {} }),
  matchMedia: () => ({ matches: false, addEventListener() {}, removeEventListener() {} }),
  devicePixelRatio: 2,
  innerWidth: 1280,
  innerHeight: 900,
  AudioContext: class { createGain() { return { connect() {}, gain: { value: 0, setTargetAtTime() {} } }; } get destination() { return {}; } },
  addEventListener() {},
  removeEventListener() {},
  scrollTo() {},
  scrollBy() {},
  open: () => ({ focus() {}, close() {} }),
  CustomEvent: class { constructor(t, o) { this.type = t; Object.assign(this, o || {}); } },
  Event: class { constructor(t) { this.type = t; } },
};
sandbox.window = new Proxy(sandbox, {
  get: (t, p) => (p === "sessionStorage" ? sessionStorageStub : p === "localStorage" ? localStorageStub : t[p]),
});
sandbox.globalThis = sandbox;

const numericCounters = [
  "live-download-count",
  "stat-downloads",
  "stat-releases",
  "stat-size",
  "stat-stars",
  "stat-forks",
  // The hero star/fork pills are intentionally hidden while the repo has zero stars, so they are
  // asserted separately below instead of being required to carry a number.
  "stat-total-size",
  "stat-latest-downloads",
  "stat-published",
];

if (process.argv.includes("--live")) {
  try {
    vm.createContext(sandbox);
    vm.runInContext(js, sandbox, { filename: "docs/app.js", timeout: 20000 });
    // Drain the animation frames so animateCount reaches its final value.
    for (let i = 0; i < 60; i++) {
      const batch = rafQueue.splice(0, rafQueue.length);
      if (!batch.length) break;
      const now = performance.now() + 60000;
      for (const cb of batch) { try { cb(now); } catch { /* ignore */ } }
    }
    // Let the awaited fetches settle.
    await new Promise((r) => setTimeout(r, 6000));
    for (let i = 0; i < 40; i++) {
      const batch = rafQueue.splice(0, rafQueue.length);
      if (!batch.length) break;
      const now = performance.now() + 60000;
      for (const cb of batch) { try { cb(now); } catch { /* ignore */ } }
    }
    const report = [];
    for (const id of numericCounters) {
      const el = elements.get(id);
      const text = el ? el.textContent.trim() : "(never read)";
      const filled = /[\d]/.test(text);
      report.push(`  ${filled ? "ok  " : "MISS"} ${id.padEnd(24)} ${JSON.stringify(text)}`);
      if (!filled) failures.push(`live counter "${id}" ended up as ${JSON.stringify(text)}`);
    }
    console.log("live counter readings:");
    console.log(report.join("\n"));
    for (const id of ["live-stars", "live-forks"]) {
      const pill = elements.get(id);
      if (!pill) { failures.push(`hero pill "${id}" was never read`); continue; }
      console.log(`  hidden=${pill.hidden ? "yes" : "no "} ${id}`);
    }
    const status = elements.get("live-status-line");
    console.log(`  status line: ${JSON.stringify(status ? status.textContent : "(none)")}`);
    const visits = elements.get("live-visit-count");
    console.log(`  visits (third-party, may be blocked): ${JSON.stringify(visits ? visits.textContent : "(none)")}`);
  } catch (err) {
    failures.push(`app.js threw while running: ${err && err.stack ? String(err.name) + ": " + String(err.message) + " | " + String(err.stack).split("\n").slice(0, 4).join(" | ") : err}`);
  }
} else {
  console.log("static check only (pass --live to run app.js against the GitHub API)");
}

if (failures.length) {
  console.error(`\nsite-live-check: ${failures.length} problem(s)`);
  for (const f of failures) console.error(` - ${f}`);
  process.exit(1);
}
console.log(`site-live-check: ok (${referenced.size} ids referenced, ${placeholderIds.length} placeholders wired)`);
