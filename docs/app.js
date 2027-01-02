(() => {
  const REPO = "Gost-co/gost-music";
  const RELEASES_API = `https://api.github.com/repos/${REPO}/releases?per_page=10`;
  const FALLBACK_RELEASES_URL = `https://github.com/${REPO}/releases`;
  // The static Download links in index.html point here instead of at a hard-coded asset name.
  // CI publishes `gost-music.apk` when signing secrets exist and `gost-music-debug.apk` when they
  // do not, so no single asset URL is always valid: pinning one either 404s or silently installs a
  // test-signed build over a release-signed one. `releases/latest` always resolves and shows both
  // assets plus their signing status, and the API path below upgrades the links to a direct
  // download (preferring the release-signed asset) whenever it succeeds.
  const LATEST_RELEASE_URL = `https://github.com/${REPO}/releases/latest`;
  const REPO_API = `https://api.github.com/repos/${REPO}`;

  // ---------------------------------------------------------------- Live data cache
  // GitHub's unauthenticated API allows 60 requests/hour **per IP**, and a visitor's IP is very
  // often a shared carrier/NAT address: the previous code re-fetched every 90 seconds and again on
  // every focus change, so one open tab burned the whole quota for everyone behind that IP in about
  // an hour, after which every live count silently froze at "—". Two fixes: conditional requests
  // (GitHub answers 304 from an If-None-Match without charging the rate limit) with the payload kept
  // in sessionStorage for the session, and a 5-minute floor between real network reads.
  const LIVE_CACHE_PREFIX = "gost-live:";
  const LIVE_FRESH_MS = 5 * 60 * 1000;
  const LIVE_STATE = { github: "loading", reason: null, retryAt: null, at: 0 };

  function liveStore() {
    try {
      return window.sessionStorage || null;
    } catch {
      return null;
    }
  }

  function readLiveCache(key) {
    const store = liveStore();
    if (!store) return null;
    try {
      const raw = store.getItem(LIVE_CACHE_PREFIX + key);
      return raw ? JSON.parse(raw) : null;
    } catch {
      return null;
    }
  }

  function writeLiveCache(key, entry) {
    const store = liveStore();
    if (!store) return;
    try {
      store.setItem(LIVE_CACHE_PREFIX + key, JSON.stringify(entry));
    } catch {
      /* private mode or quota: the data simply gets re-read next time */
    }
  }

  /**
   * Cached GitHub GET. Resolves to
   *   { ok: true,  data, source: "network" | "cache" }
   *   { ok: false, reason: "limited" | "error", retryAt }
   * A 304 or a cached payload counts as success: the numbers on the page are hours-fresh at worst,
   * which is honest for download tallies, and vastly better than the empty "—" a rate-limited
   * visitor used to get. "limited" keeps the reset timestamp the API reported so the UI can say when
   * it recovers instead of failing silently.
   */
  async function ghFetch(key, url) {
    const cached = readLiveCache(key);
    const headers = { Accept: "application/vnd.github+json" };
    if (cached && cached.etag) headers["If-None-Match"] = cached.etag;
    let res;
    try {
      res = await fetch(url, { headers });
    } catch {
      return cached
        ? { ok: true, data: cached.data, source: "cache" }
        : { ok: false, reason: "error" };
    }
    if (res.status === 304 && cached) return { ok: true, data: cached.data, source: "cache" };
    if (res.status === 403 || res.status === 429) {
      const reset = Number(res.headers.get("x-ratelimit-reset"));
      return { ok: false, reason: "limited", retryAt: Number.isFinite(reset) ? reset * 1000 : null };
    }
    if (!res.ok) {
      return cached
        ? { ok: true, data: cached.data, source: "cache" }
        : { ok: false, reason: "error" };
    }
    let data;
    try {
      data = await res.json();
    } catch {
      return { ok: false, reason: "error" };
    }
    writeLiveCache(key, { etag: res.headers.get("etag"), data, at: Date.now() });
    return { ok: true, data, source: "network" };
  }

  function formatCountdown(ms) {
    if (!Number.isFinite(ms) || ms <= 0) return "soon";
    const total = Math.ceil(ms / 1000);
    const mins = Math.floor(total / 60);
    return mins > 0 ? `${mins}m ${total % 60}s` : `${total}s`;
  }

  /** One honest line under the hero pills: where the numbers came from, and when they refresh. */
  function renderLiveStatus() {
    const el = $("live-status-line");
    if (!el) return;
    const stamp = LIVE_STATE.at ? new Date(LIVE_STATE.at) : null;
    const time = stamp
      ? stamp.toLocaleTimeString("en-US", { hour: "2-digit", minute: "2-digit" })
      : "";
    if (LIVE_STATE.github === "limited") {
      const wait = LIVE_STATE.retryAt ? formatCountdown(LIVE_STATE.retryAt - Date.now()) : "a while";
      el.textContent = `GitHub rate limit reached for this network \u00b7 retrying in ${wait}`;
    } else if (LIVE_STATE.github === "error") {
      el.textContent = "GitHub API unreachable \u00b7 links still point at the release page";
    } else if (LIVE_STATE.github === "cache") {
      el.textContent = `Live from GitHub \u00b7 cached reading, refreshed at ${time}`;
    } else if (LIVE_STATE.github === "live") {
      el.textContent = `Live from the GitHub API \u00b7 ${time}`;
    } else {
      el.textContent = "Reading GitHub\u2026";
    }
    el.dataset.state = LIVE_STATE.github;

    const meta = $("live-download-meta");
    if (meta && LIVE_STATE.github !== "loading") {
      meta.textContent = LIVE_STATE.github === "limited"
        ? "rate limited"
        : LIVE_STATE.github === "cache"
          ? "cached"
          : meta.textContent === "loading\u2026" ? "live" : meta.textContent;
    }
  }

  const $ = (id) => document.getElementById(id);

  function showToast(msg) {
    const toast = $("toast");
    if (!toast) return;
    toast.textContent = msg;
    toast.classList.add("is-show");
    clearTimeout(showToast._t);
    showToast._t = setTimeout(() => toast.classList.remove("is-show"), 2400);
  }

  function formatBytes(bytes) {
    if (!Number.isFinite(bytes) || bytes <= 0) return "—";
    const mb = bytes / (1024 * 1024);
    return mb >= 1 ? `${mb.toFixed(1)} MB` : `${Math.round(bytes / 1024)} KB`;
  }

  function formatDate(iso) {
    if (!iso) return "—";
    const d = new Date(iso);
    if (Number.isNaN(d.getTime())) return "—";
    return d.toLocaleDateString("en-US", { year: "numeric", month: "short", day: "numeric" });
  }

  // Every Download CTA is a plain <a download> aimed straight at the APK asset. GitHub serves
  // release assets with Content-Disposition: attachment, so the browser saves the file instead of
  // opening the release page; `download` + a removed target keep it from opening a tab first.
  function applyApkTargets(apk, fallbackUrl) {
    const url = apk ? apk.browser_download_url : fallbackUrl || LATEST_RELEASE_URL;
    document.querySelectorAll("[data-apk-download]").forEach((link) => {
      link.setAttribute("href", url);
      link.removeAttribute("target");
      if (apk) {
        link.setAttribute("download", apk.name || "");
        // The API-blocked fallback path has no size; don't render "0 B" next to the file name.
        link.setAttribute(
          "title",
          apk.size ? `${apk.name} · ${formatBytes(apk.size)}` : apk.name || "Latest APK",
        );
      } else {
        // No APK asset on the latest release: send people to the release page instead of a 404.
        link.removeAttribute("download");
        link.setAttribute("title", "Open the GitHub releases page");
      }
    });
  }

  function setupDirectDownload() {
    document.querySelectorAll("[data-apk-download]").forEach((link) => {
      link.addEventListener("click", (event) => {
        // Modified clicks and middle-clicks stay native.
        if (event.metaKey || event.ctrlKey || event.shiftKey || event.altKey) return;
        const href = link.getAttribute("href") || "";
        if (!/\.apk(\?|$)/i.test(href)) return; // release-page fallback: let it navigate
        showToast(`Downloading ${link.getAttribute("download") || "Gost Music APK"}…`);
        const label = link.querySelector("span");
        if (!label || label.dataset.busy === "1") return;
        const original = label.textContent;
        label.dataset.busy = "1";
        label.textContent = "Starting download…";
        setTimeout(() => {
          label.textContent = original;
          delete label.dataset.busy;
        }, 3200);
      });
    });
  }

  function stripMarkdownSummary(body) {
    if (!body) return "";
    const cleaned = body
      .replace(/```[\s\S]*?```/g, "")
      .replace(/#+\s+/g, "")
      .replace(/\*\*([^*]+)\*\*/g, "$1")
      .replace(/\[([^\]]+)\]\([^)]+\)/g, "$1")
      .replace(/\s+/g, " ")
      .trim();
    return cleaned.length > 220 ? `${cleaned.slice(0, 217)}…` : cleaned;
  }

  // ---------------------------------------------------------------- Live downloads
  // The number shown is the real sum of `download_count` across every published APK in this
  // repository's GitHub releases — no invented baseline, no inflated "trust" figure.
  const DOWNLOADS_TICK_MS = 90000;
  let downloadsTimer = null;
  let lastDownloadTotal = 0;

  function prefersReducedMotion() {
    return !!window.matchMedia && window.matchMedia("(prefers-reduced-motion: reduce)").matches;
  }

  function formatCount(n) {
    if (!Number.isFinite(n) || n < 0) return "\u2014";
    return n.toLocaleString("en-US");
  }

  function animateCount(el, from, to, duration = 1100) {
    if (!el) return;
    if (prefersReducedMotion() || duration <= 0 || from === to) {
      el.textContent = formatCount(to);
      return;
    }
    const start = performance.now();
    const step = (now) => {
      const t = Math.min(1, (now - start) / duration);
      const eased = 1 - Math.pow(1 - t, 3);
      el.textContent = formatCount(Math.round(from + (to - from) * eased));
      if (t < 1) requestAnimationFrame(step);
      else el.textContent = formatCount(to);
    };
    requestAnimationFrame(step);
  }

  function renderDownloadCounter(total, releaseCount) {
    const countEl = $("live-download-count");
    if (!countEl) return;
    const value = Number.isFinite(total) && total >= 0 ? total : 0;
    animateCount(countEl, lastDownloadTotal, value);
    lastDownloadTotal = value;
    const labelEl = $("live-download-label");
    if (labelEl) {
      labelEl.textContent = value > 0
        ? "APK downloads, counted from GitHub releases"
        : "Counting from the first install \u2014 no invented numbers";
    }
    const metaEl = $("live-download-meta");
    if (metaEl) {
      const rel = releaseCount > 0
        ? `${releaseCount} release${releaseCount === 1 ? "" : "s"}`
        : "live";
      metaEl.textContent = value > 0 ? `live \u00b7 ${rel}` : "live";
    }
  }

  // ---------------------------------------------------------------- Live visitors
  // A real, global tally: the page calls a keyless counting endpoint once per browsing
  // session and then only reads the total. Nothing is seeded or inflated — if the endpoint
  // is unreachable the pill keeps its "—" placeholder instead of a made-up number.
  const VISITS_ENDPOINT = "https://abacus.jasoncameron.dev";
  const VISITS_NAMESPACE = "gost-music";
  const VISITS_KEY = "site-visits";
  const VISITS_SESSION_KEY = "gost-visit-counted";
  let lastVisitTotal = 0;

  function visitSessionStore() {
    try {
      return window.sessionStorage || null;
    } catch {
      return null;
    }
  }

  function alreadyCounted() {
    const store = visitSessionStore();
    if (!store) return false;
    try {
      return store.getItem(VISITS_SESSION_KEY) === "1";
    } catch {
      return false;
    }
  }

  function markCounted() {
    const store = visitSessionStore();
    if (!store) return;
    try {
      store.setItem(VISITS_SESSION_KEY, "1");
    } catch {
      /* private mode: the count simply increments again next reload */
    }
  }

  function renderVisits(total) {
    const countEl = $("live-visit-count");
    if (!countEl) return;
    if (!Number.isFinite(total) || total < 0) return;
    animateCount(countEl, lastVisitTotal, total);
    lastVisitTotal = total;
    const labelEl = $("live-visit-label");
    if (labelEl) {
      labelEl.textContent = total > 0
        ? "Visitors counted on this site"
        : "Be the first counted visitor";
    }
    const metaEl = $("live-visit-meta");
    if (metaEl) metaEl.textContent = "live";
    METRICS.visits = total;
    if (METRICS.ready) renderMetrics();
  }

  // ---------------------------------------------------------------- Live visitors
  // The public total is *read* unconditionally, but the page only writes a hit when the visitor
  // taps "count this visit". Sending that request on load was both an unconsented call to a
  // third-party host and the reason the pill went dead whenever the endpoint was unreachable.
  async function loadVisits() {
    const countEl = $("live-visit-count");
    if (!countEl) return;
    // Only a consented visitor is *written* to the counter; everyone else gets a read-only lookup.
    // Getting this backwards would keep the page phoning a third party on every load.
    const write = visitConsent() && !alreadyCounted();
    const url = write
      ? `${VISITS_ENDPOINT}/hit/${VISITS_NAMESPACE}/${VISITS_KEY}`
      : `${VISITS_ENDPOINT}/get/${VISITS_NAMESPACE}/${VISITS_KEY}`;
    try {
      const res = await fetch(url, { headers: { Accept: "application/json" }, cache: "no-store" });
      if (!res.ok) throw new Error(`HTTP ${res.status}`);
      const data = await res.json();
      const value = Number(data && (data.value !== undefined ? data.value : data.count));
      if (!Number.isFinite(value)) throw new Error("unexpected payload");
      if (write) markCounted();
      VISITS_LIVE = true;
      renderVisits(value);
      renderVisitControl();
    } catch {
      // Report it whatever the pill currently shows: the number may be hours old, but the badge must
      // not keep claiming "live" after the endpoint stopped answering.
      const metaEl = $("live-visit-meta");
      if (metaEl) metaEl.textContent = "offline";
      const labelEl = $("live-visit-label");
      if (labelEl && countEl.textContent === "\u2014") {
        labelEl.textContent = "Visitor counter unreachable";
      }
      VISITS_LIVE = false;
      renderVisitControl();
    }
  }

  let VISITS_LIVE = true;

  function consentStore() {
    try {
      return window.localStorage || null;
    } catch {
      return null;
    }
  }

  function visitConsent() {
    const store = consentStore();
    if (!store) return false;
    try {
      return store.getItem("gost-visit-consent") === "1";
    } catch {
      return false;
    }
  }

  function giveConsent() {
    const store = consentStore();
    try {
      if (store) store.setItem("gost-visit-consent", "1");
    } catch {
      /* no storage: the hit still counts for this session */
    }
    try {
      if (window.sessionStorage) window.sessionStorage.setItem(VISITS_SESSION_KEY, "1");
    } catch {
      /* ignore */
    }
  }

  /** "count this visit" button: hidden once the hit is in, disabled if the counter is down. */
  function renderVisitControl() {
    const btn = $("visit-count-btn");
    if (!btn) return;
    const done = visitConsent() && alreadyCounted();
    btn.hidden = !VISITS_LIVE || done;
    btn.textContent = done ? "counted \u2713" : "count this visit";
    btn.setAttribute("aria-disabled", done ? "true" : "false");
  }

  function optInAndCount() {
    if (!VISITS_LIVE) return;
    giveConsent();
    loadVisits();
    renderVisitControl();
  }

  const VISITS_TICK_MS = 600000;
  let visitsTimer = null;

  function needsGitHubRefresh() {
    if (LIVE_STATE.github === "limited" && LIVE_STATE.retryAt) {
      return Date.now() >= LIVE_STATE.retryAt;
    }
    return Date.now() - LIVE_STATE.at >= LIVE_FRESH_MS;
  }

  function startLivePolling() {
    if (downloadsTimer) return;
    // Five minutes, and the request itself is conditional, so an idle tab costs a handful of free
    // 304s an hour instead of the ~40 quota-charging calls the old 90-second tick burned.
    downloadsTimer = setInterval(() => {
      if (document.hidden || !needsGitHubRefresh()) return;
      loadLatestRelease();
    }, 60000);
    visitsTimer = setInterval(() => {
      if (document.hidden) return;
      loadVisits();
    }, VISITS_TICK_MS);
    document.addEventListener("visibilitychange", () => {
      if (document.hidden) return;
      // Returning to the tab used to fire both endpoints immediately, every time, which is what
      // drained a shared IP's GitHub quota. Only a genuinely stale page reloads.
      if (needsGitHubRefresh()) loadLatestRelease();
    });
    const btn = $("visit-count-btn");
    if (btn) btn.addEventListener("click", optInAndCount);
    renderVisitControl();
  }

  // One-line "why download" note per tag, shown next to the version in the drawer.
  const WHY_DOWNLOAD = {
    "v1.1.0": "On-device Radio, LAN listen-together, rich notification, new Library & Explore",
    "v1.0.1": "Smoother 120 fps UI, tablet/desktop layout, low-RAM fallbacks",
    "v1.0.0": "First open-source release: zero-key streaming, offline vault, EQ",
  };

  function whyForTag(tag, idx) {
    if (!tag) return "";
    const key = tag.trim();
    if (WHY_DOWNLOAD[key]) return WHY_DOWNLOAD[key];
    const normalized = key.startsWith("v") ? key : `v${key}`;
    if (WHY_DOWNLOAD[normalized]) return WHY_DOWNLOAD[normalized];
    return idx === 0 ? "Latest stable build" : "Previous release, kept for rollback";
  }

  function findApkAsset(release) {
    if (!release || !Array.isArray(release.assets)) return null;
    const apks = release.assets.filter((a) => /\.apk$/i.test(a.name));
    if (!apks.length) return null;
    // Prefer the release-signed artifact. The workflow names it exactly "gost-music.apk" and the
    // debug fallback "gost-music-debug.apk", so without this ordering a debug build that happens
    // to appear first in the asset list would be served as "the" download.
    return (
      apks.find((a) => /^gost-music\.apk$/i.test(a.name)) ||
      apks.find((a) => /release.*\.apk$/i.test(a.name)) ||
      apks.find((a) => !/debug/i.test(a.name)) ||
      apks[0]
    );
  }

  function renderVersionHistory(releases) {
    const list = $("history-list");
    const count = $("history-count");
    if (!list || !count) return;
    if (!releases.length) {
      count.textContent = "No tagged releases yet";
      return;
    }
    count.textContent = `${releases.length} ${releases.length === 1 ? "release" : "releases"}`;
    list.innerHTML = "";

    releases.forEach((rel, idx) => {
      const apk = findApkAsset(rel);
      const row = document.createElement("div");
      row.className = "history-row";

      const meta = document.createElement("div");
      meta.className = "history-row-meta";

      const ver = document.createElement("span");
      ver.className = "history-ver";
      ver.textContent = rel.tag_name + (idx === 0 ? " (latest)" : rel.prerelease ? " (pre)" : "");
      meta.appendChild(ver);

      const date = document.createElement("span");
      date.className = "history-date";
      date.textContent = formatDate(rel.published_at);
      meta.appendChild(date);

      if (apk) {
        const size = document.createElement("span");
        size.className = "history-size";
        size.textContent = formatBytes(apk.size);
        meta.appendChild(size);
      }

      const why = document.createElement("span");
      why.className = "history-why";
      why.textContent = whyForTag(rel.tag_name, idx);
      meta.appendChild(why);

      const link = document.createElement("a");
      link.className = idx === 0 ? "btn btn-primary btn-sm" : "btn btn-glass btn-sm";
      link.href = apk ? apk.browser_download_url : rel.html_url;
      link.target = "_blank";
      link.rel = "noopener noreferrer";
      link.textContent = apk ? "Download APK" : "View Release";

      row.appendChild(meta);
      row.appendChild(link);
      list.appendChild(row);
    });
  }

  async function loadLatestRelease() {
    const fetched = await ghFetch("releases", RELEASES_API);
    if (!fetched.ok) {
      LIVE_STATE.github = fetched.reason;
      LIVE_STATE.retryAt = fetched.retryAt || null;
      renderLiveStatus();
      // Never leave the charts claiming a series that was not read.
      if (!METRICS.ready) setMetricsState(fetched.reason === "limited" ? "limited" : "offline");
      return;
    }
    LIVE_STATE.github = fetched.source === "cache" ? "cache" : "live";
    LIVE_STATE.reason = null;
    LIVE_STATE.retryAt = null;
    LIVE_STATE.at = Date.now();
    renderLiveStatus();
    const releases = fetched.data;
    try {
      if (!Array.isArray(releases) || releases.length === 0) {
        const statusEl = $("dl-status-label");
        if (statusEl) statusEl.textContent = "Build Ready on GitHub Actions";
        const historyCountEl = $("history-count");
        if (historyCountEl) historyCountEl.textContent = "No tagged releases yet";
        setMetricsState("empty");
        return;
      }

      const latest = releases.find((r) => !r.draft && !r.prerelease) || releases.find((r) => !r.draft) || releases[0];
      const apk = findApkAsset(latest);
      const tag = latest.tag_name || "v1.0.1";
      const cleanVer = tag.replace(/^v/i, "");
      const totalDownloads = releases.reduce((sum, r) => {
        const assets = Array.isArray(r.assets) ? r.assets : [];
        return sum + assets.filter((a) => /\.apk$/i.test(a.name)).reduce((s, a) => s + (a.download_count || 0), 0);
      }, 0);
      const publishedReleases = releases.filter((r) => !r.draft);
      renderDownloadCounter(totalDownloads, publishedReleases.length);
      // These all come from the same releases payload, so they cost no extra API budget.
      const apkAssets = publishedReleases.flatMap((r) => (Array.isArray(r.assets) ? r.assets : [])
        .filter((x) => /\.apk$/i.test(x.name)));
      METRICS.releasesCount = publishedReleases.length;
      METRICS.totalSize = apkAssets.reduce((sum, x) => sum + (x.size || 0), 0);
      METRICS.latestDownloads = apkAssets
        .filter((x) => x.name === (apk && apk.name))
        .reduce((sum, x) => sum + (x.download_count || 0), 0);
      METRICS.publishedAt = latest.published_at || latest.created_at || null;

      METRICS.byRelease = buildReleaseBreakdown(publishedReleases);
      METRICS.totalDownloads = totalDownloads;
      METRICS.latestSize = apk ? apk.size || 0 : 0;
      METRICS.ready = true;
      renderMetrics();

      $("hero-version").textContent = tag;
      $("hero-download-label").textContent = `Download APK · ${tag}`;
      $("dl-version-tag").textContent = tag;
      $("dl-status-label").textContent = latest.prerelease ? "Pre-release Build" : "Latest Stable Release";
      $("spec-version").textContent = cleanVer;
      $("spec-date").textContent = formatDate(latest.published_at);
      $("spec-downloads").textContent = totalDownloads.toLocaleString("en-US");

      if (apk) {
        $("spec-size").textContent = formatBytes(apk.size);
        $("dl-apk-label").textContent = "Direct download APK";
        const signingEl = $("spec-signing");
        if (signingEl) {
          signingEl.textContent = /debug/i.test(apk.name) ? "Test-signed · sideload" : "Release-signed";
        }
        $("cta-download-btn").textContent = `Download ${tag} APK`;
        applyApkTargets(apk);
      } else {
        applyApkTargets(null, latest.html_url || FALLBACK_RELEASES_URL);
      }

      if (latest.html_url) {
        $("dl-notes-btn").href = latest.html_url;
      }
      if (latest.zipball_url) {
        $("dl-source-btn").href = `https://github.com/${REPO}/archive/refs/tags/${encodeURIComponent(tag)}.zip`;
      }

      // Keep the "Versions & What's Next" section in sync with the live release.
      const versionName = $("version-name-latest");
      if (versionName) versionName.textContent = tag;
      const versionMeta = $("version-meta-latest");
      if (versionMeta) {
        const bits = [formatDate(latest.published_at), latest.name && latest.name !== tag ? latest.name : null];
        if (apk) bits.push(formatBytes(apk.size));
        versionMeta.textContent = bits.filter(Boolean).join(" · ");
      }
      const versionDl = $("version-dl-latest");
      if (versionDl) {
        versionDl.textContent = "Download APK";
        if (apk) {
          versionDl.setAttribute("href", apk.browser_download_url);
          versionDl.setAttribute("download", apk.name || "");
          versionDl.setAttribute("title", `${apk.name} · ${formatBytes(apk.size)}`);
        }
      }

      const summary = stripMarkdownSummary(latest.body);
      if (summary) {
        $("dl-summary").textContent = summary;
      }

      renderVersionHistory(releases.filter((r) => !r.draft));

      // Attempt to read SHA256SUMS.txt asset if available (note: CORS may block raw release downloads on browsers)
      const shaAsset = Array.isArray(latest.assets)
        ? latest.assets.find((a) => /SHA256SUMS/i.test(a.name))
        : null;
      if (shaAsset) {
        const copyBtn = $("copy-checksum-btn");
        $("dl-checksum").textContent = `SHA-256: ${shaAsset.name} attached to ${tag}`;
        copyBtn.textContent = "Checksum";
        copyBtn.dataset.url = shaAsset.browser_download_url;
      }
    } catch (err) {
      // A throw here means the payload was readable but rendering tripped over something (a missing
      // node, a bad date). Log it: swallowing the error is how a dead counter stayed invisible for
      // a whole release, because "loading…" forever looks the same as a slow network.
      if (window.console && console.error) {
        console.error("[gost] release rendering failed after a successful API read", err);
      }
      // leaving "loading…" on screen forever, which is indistinguishable from a dead counter.
      LIVE_STATE.github = "error";
      renderLiveStatus();
      if (!METRICS.ready) setMetricsState("offline");
    }
  }


  // ---------------------------------------------------------------- Live metrics (charts)
  // Untitled-UI-style chart geometry (concentric rings + meters + bars + sparkline) rebuilt as
  // hand-written SVG so the page stays a static GitHub Pages deploy with no React/Tailwind step.
  // Every series is derived from the GitHub release API and the visit counter above: no seeded
  // baselines, no smoothing, no invented numbers. If a source fails the card reports that instead.
  const SVG_NS = "http://www.w3.org/2000/svg";
  const METRICS = {
    byRelease: [],
    totalDownloads: 0,
    latestSize: 0,
    totalSize: 0,
    latestDownloads: 0,
    releasesCount: 0,
    publishedAt: null,
    visits: 0,
    repoLoaded: false,
    stars: 0,
    forks: 0,
    issues: 0,
    ready: false,
  };
  const RING_COLORS = ["var(--blood)", "var(--rust)", "var(--amber)", "var(--ash)"];
  const RING_RADIUS = { outer: 100, middle: 76, inner: 54 };
  const RING_STROKE = { outer: 11, middle: 9, inner: 8 };

  function setMetricsState(state) {
    const section = $("metrics");
    if (section) section.dataset.metricsState = state;
    const pill = $("metrics-sync");
    if (!pill) return;
    if (state === "ready") pill.textContent = "live";
    else if (state === "offline") pill.textContent = "offline";
    else if (state === "limited") pill.textContent = "rate limited";
    else pill.textContent = "loading";
  }

  function apkDownloads(release) {
    const assets = Array.isArray(release && release.assets) ? release.assets : [];
    const apks = assets.filter((a) => /\.apk$/i.test(a.name));
    return {
      count: apks.reduce((sum, a) => sum + (a.download_count || 0), 0),
      size: apks.reduce((sum, a) => sum + (a.size || 0), 0),
    };
  }

  function buildReleaseBreakdown(releases) {
    return (releases || [])
      .filter((r) => r && !r.draft)
      .map((r) => {
        const { count, size } = apkDownloads(r);
        return {
          tag: r.tag_name || "untagged",
          count,
          size,
          date: r.published_at || "",
          url: r.html_url || "",
        };
      })
      .sort((a, b) => (Date.parse(a.date) || 0) - (Date.parse(b.date) || 0));
  }

  function ringCircle(radius, stroke, className) {
    const circle = document.createElementNS(SVG_NS, "circle");
    circle.setAttribute("cx", "120");
    circle.setAttribute("cy", "120");
    circle.setAttribute("r", String(radius));
    circle.setAttribute("stroke-width", String(stroke));
    if (className) circle.setAttribute("class", className);
    return circle;
  }

  function paintArc(circle, circumference, length, offset) {
    // Draw-in: start collapsed, grow to the real value on the next frame.
    circle.setAttribute("stroke-dasharray", `0 ${circumference}`);
    circle.setAttribute("stroke-dashoffset", String(offset));
    requestAnimationFrame(() => {
      circle.setAttribute("stroke-dasharray", `${Math.max(0, length)} ${circumference}`);
    });
  }

  function renderRingChart() {
    const series = $("ring-series");
    if (!series) return;
    series.innerHTML = "";

    const list = METRICS.byRelease;
    const total = METRICS.totalDownloads;
    const newest = list[list.length - 1] || null;
    const newestShare = total > 0 && newest ? (newest.count / total) * 100 : 0;
    const conversion = METRICS.visits > 0 ? (total / METRICS.visits) * 100 : null;

    // Outer ring: one segment per release, proportional to its real download count.
    const outerC = 2 * Math.PI * RING_RADIUS.outer;
    let cursor = 0;
    if (list.length && total > 0) {
      list.forEach((item, i) => {
        const frac = total > 0 ? item.count / total : 0;
        const gap = list.length > 1 ? 3 : 0;
        const len = Math.max(0, frac * outerC - gap);
        const circle = ringCircle(RING_RADIUS.outer, RING_STROKE.outer);
        circle.style.stroke = RING_COLORS[i % RING_COLORS.length];
        paintArc(circle, outerC, len, -cursor);
        series.appendChild(circle);
        cursor += frac * outerC;
      });
    }

    // Middle ring: downloads per visitor (0-100% of the ring, capped so it stays readable).
    const middleC = 2 * Math.PI * RING_RADIUS.middle;
    if (conversion !== null) {
      const ratio = Math.min(1, Math.max(0, conversion / 100));
      const circle = ringCircle(RING_RADIUS.middle, RING_STROKE.middle, "ring-arc");
      circle.style.stroke = "var(--rust)";
      paintArc(circle, middleC, ratio * middleC, 0);
      series.appendChild(circle);
    }

    // Inner ring: share of all downloads that the newest release accounts for.
    const innerC = 2 * Math.PI * RING_RADIUS.inner;
    if (newestShare > 0) {
      const circle = ringCircle(RING_RADIUS.inner, RING_STROKE.inner, "ring-arc");
      circle.style.stroke = "var(--amber)";
      paintArc(circle, innerC, (newestShare / 100) * innerC, 0);
      series.appendChild(circle);
    }

    const centerValue = $("ring-center-value");
    if (centerValue) centerValue.textContent = total > 0 ? formatCount(total) : "\u2014";
    const centerLabel = $("ring-center-label");
    if (centerLabel) centerLabel.textContent = total > 0 ? "APK downloads" : "no downloads yet";
    const sub = $("ring-sub");
    if (sub) {
      sub.textContent = list.length
        ? `${list.length} release${list.length === 1 ? "" : "s"} \u00b7 newest ${newest ? newest.tag : "\u2014"}`
        : "No tagged releases yet";
    }

    const legend = $("ring-legend");
    if (!legend) return;
    legend.innerHTML = "";
    const addItem = (color, label, value, share, split) => {
      const li = document.createElement("li");
      li.className = "ring-legend-item" + (split ? " is-split" : "");
      const dot = document.createElement("span");
      dot.className = "legend-dot";
      dot.style.background = color;
      const text = document.createElement("span");
      text.textContent = label;
      li.appendChild(dot);
      li.appendChild(text);
      if (value !== null && value !== undefined) {
        const val = document.createElement("span");
        val.className = "legend-value";
        val.textContent = value;
        li.appendChild(val);
      }
      if (share) {
        const sh = document.createElement("span");
        sh.className = "legend-share";
        sh.textContent = share;
        li.appendChild(sh);
      }
      legend.appendChild(li);
    };

    if (!list.length) {
      const li = document.createElement("li");
      li.className = "ring-legend-item is-placeholder";
      li.textContent = "Waiting for live data\u2026";
      legend.appendChild(li);
      return;
    }

    list.forEach((item, i) => {
      const share = total > 0 ? `${Math.round((item.count / total) * 100)}%` : "";
      addItem(RING_COLORS[i % RING_COLORS.length], item.tag, formatCount(item.count), share, false);
    });
    addItem(
      "var(--rust)",
      conversion === null ? "Visitors (counter offline)" : "Downloads per visitor",
      // Not a percentage: more downloads than counted visitors is completely normal (one visitor,
      // several APKs), and rendering it as "147%" read like a broken counter.
      conversion === null ? "\u2014" : `${conversion.toFixed(conversion >= 10 ? 0 : 1)}\u00d7`,
      "",
      true
    );
    addItem(
      "var(--amber)",
      `Newest release share (${newest ? newest.tag : "\u2014"})`,
      newestShare > 0 ? `${Math.round(newestShare)}%` : "\u2014",
      "",
      true
    );
  }

  function renderStatCards() {
    const downloads = METRICS.totalDownloads;
    const visits = METRICS.visits;
    const count = METRICS.byRelease.length;

    const downloadsEl = $("stat-downloads");
    if (downloadsEl) {
      if (downloads > 0) animateCount(downloadsEl, 0, downloads, 900);
      else if (METRICS.ready) downloadsEl.textContent = "0";
    }
    const visitsEl = $("stat-visits");
    if (visitsEl) visitsEl.textContent = visits > 0 ? formatCount(visits) : "\u2014";
    const convEl = $("stat-conversion");
    if (convEl) {
      convEl.textContent = visits > 0 && downloads > 0 ? `${(downloads / visits).toFixed(2)}\u00d7` : "\u2014";
    }
    const relEl = $("stat-releases");
    if (relEl) relEl.textContent = METRICS.ready ? String(count) : "\u2014";
    const sizeEl = $("stat-size");
    if (sizeEl) sizeEl.textContent = METRICS.latestSize > 0 ? formatBytes(METRICS.latestSize) : "\u2014";
    const totalSizeEl = $("stat-total-size");
    if (totalSizeEl) {
      totalSizeEl.textContent = METRICS.totalSize > 0 ? formatBytes(METRICS.totalSize) : "\u2014";
    }
    const latestEl = $("stat-latest-downloads");
    if (latestEl) {
      latestEl.textContent = METRICS.latestDownloads > 0 ? formatCount(METRICS.latestDownloads) : "\u2014";
    }
    const pubEl = $("stat-published");
    if (pubEl) pubEl.textContent = METRICS.publishedAt ? formatDate(METRICS.publishedAt) : "\u2014";
    // A real zero must render as "0": "\u2014" there reads as a broken counter, which is the exact
    // complaint these pills invited. Reserve "\u2014" for "the API never answered".
    const read = (value) => (METRICS.repoLoaded ? formatCount(value) : "\u2014");
    const starsEl = $("stat-stars");
    if (starsEl) starsEl.textContent = read(METRICS.stars);
    const forkEl = $("stat-forks");
    if (forkEl) forkEl.textContent = read(METRICS.forks);
    const issueEl = $("stat-issues");
    if (issueEl) issueEl.textContent = read(METRICS.issues);

    // Hero pills mirror the same numbers so the first screen never shows an empty "—".
    // Hero pills appear only once they have a number to advertise: a "0 stars" badge in the first
    // screen sells the wrong thing, and an empty placeholder looks like the bug we just fixed.
    const heroStarPill = $("live-stars");
    const heroStars = $("live-star-count");
    if (heroStarPill) heroStarPill.hidden = !(METRICS.repoLoaded && METRICS.stars > 0);
    if (heroStars && METRICS.stars > 0) animateCount(heroStars, 0, METRICS.stars, 700);
    const heroForkPill = $("live-forks");
    const heroForks = $("live-fork-count");
    if (heroForkPill) heroForkPill.hidden = !(METRICS.repoLoaded && METRICS.forks > 0);
    if (heroForks && METRICS.forks > 0) animateCount(heroForks, 0, METRICS.forks, 700);
  }

  /**
   * Stars / forks / open issues from a single repository call. Deliberately one extra request per
   * session, cached and re-validated with an ETag, because the counters' whole failure mode was
   * GitHub's 60/hour-per-IP quota being spent on refreshes.
   */
  async function loadRepoStats() {
    const fetched = await ghFetch("repo", REPO_API);
    if (!fetched.ok) {
      if (window.console && console.warn) console.warn("[gost] repository stats unavailable:", fetched.reason);
      return;
    }
    METRICS.repoLoaded = true;
    const data = fetched.data || {};
    if (typeof data.stargazers_count === "number") METRICS.stars = data.stargazers_count;
    if (typeof data.forks_count === "number") METRICS.forks = data.forks_count;
    // open_issues_count includes pull requests on GitHub; say so rather than under-reporting silently.
    if (typeof data.open_issues_count === "number") METRICS.issues = data.open_issues_count;
    renderStatCards();
    const issueNote = $("stat-issues-note");
    if (issueNote) issueNote.textContent = "issues and pull requests open";
    const starNote = $("live-star-note");
    if (starNote && METRICS.stars > 0) starNote.textContent = "stars on GitHub";
  }

  function renderDownloadBars() {
    const wrap = $("download-bars");
    if (!wrap) return;
    const list = METRICS.byRelease;
    wrap.innerHTML = "";
    if (!list.length) {
      const p = document.createElement("p");
      p.className = "chart-empty";
      p.textContent = METRICS.ready ? "No tagged releases yet." : "Waiting for live data\u2026";
      wrap.appendChild(p);
      return;
    }
    const max = Math.max(1, ...list.map((r) => r.count));
    list
      .slice()
      .reverse()
      .forEach((item) => {
        const row = document.createElement("div");
        row.className = "bar-row";

        const label = document.createElement("span");
        label.className = "bar-label";
        label.textContent = item.tag;

        const track = document.createElement("div");
        track.className = "bar-track";
        const fill = document.createElement("div");
        fill.className = "bar-fill";
        track.appendChild(fill);

        const value = document.createElement("span");
        value.className = "bar-value";
        value.textContent = formatCount(item.count);
        if (item.size > 0) {
          const sz = document.createElement("span");
          sz.className = "bar-size";
          sz.textContent = ` \u00b7 ${formatBytes(item.size)}`;
          value.appendChild(sz);
        }

        row.appendChild(label);
        row.appendChild(track);
        row.appendChild(value);
        wrap.appendChild(row);
        requestAnimationFrame(() => {
          fill.style.width = `${Math.max(2, (item.count / max) * 100)}%`;
        });
      });
  }

  function renderSparkline() {
    const line = $("spark-line");
    const area = $("spark-area");
    const dots = $("spark-dots");
    const note = $("spark-note");
    if (!line || !area || !dots) return;
    const list = METRICS.byRelease;
    dots.innerHTML = "";
    if (!list.length) {
      line.setAttribute("d", "");
      area.setAttribute("d", "");
      if (note) note.textContent = "Waiting for live data\u2026";
      return;
    }

    let running = 0;
    const points = list.map((item) => {
      running += item.count;
      return running;
    });
    const max = Math.max(1, running);
    const left = 10;
    const right = 310;
    const baseY = 92;
    const topY = 18;
    const step = points.length > 1 ? (right - left) / (points.length - 1) : 0;
    const coords = points.map((value, i) => {
      const x = points.length > 1 ? left + step * i : (left + right) / 2;
      const y = baseY - (value / max) * (baseY - topY);
      return [x, y];
    });

    const path = coords.map(([x, y], i) => `${i === 0 ? "M" : "L"}${x.toFixed(1)},${y.toFixed(1)}`).join(" ");
    line.setAttribute("d", path);
    area.setAttribute("d", `${path} L${coords[coords.length - 1][0].toFixed(1)},${baseY} L${coords[0][0].toFixed(1)},${baseY} Z`);

    coords.forEach(([x, y]) => {
      const dot = document.createElementNS(SVG_NS, "circle");
      dot.setAttribute("cx", x.toFixed(1));
      dot.setAttribute("cy", y.toFixed(1));
      dot.setAttribute("r", "3.5");
      dots.appendChild(dot);
    });

    if (note) {
      const first = list[0];
      const last = list[list.length - 1];
      note.textContent = `${first.tag} \u2192 ${last.tag} \u00b7 ${formatCount(running)} downloads across ${list.length} release${list.length === 1 ? "" : "s"}`;
    }
  }

  function renderMetrics() {
    if (!METRICS.ready) return;
    setMetricsState("ready");
    renderRingChart();
    renderStatCards();
    renderDownloadBars();
    renderSparkline();
  }

  // Checksum button (copy hash or open SHA256SUMS.txt)
  const copyBtn = $("copy-checksum-btn");
  if (copyBtn) {
    copyBtn.addEventListener("click", async () => {
      if (copyBtn.dataset.url) {
        window.open(copyBtn.dataset.url, "_blank", "noopener,noreferrer");
        return;
      }
      const text = copyBtn.dataset.copy || $("dl-checksum").textContent;
      try {
        await navigator.clipboard.writeText(text);
        showToast("Copied to clipboard");
      } catch {
        showToast("Open Release Notes to view checksum");
      }
    });
  }

  // Mobile navigation drawer
  const menuBtn = $("mobile-menu-toggle");
  const mobileMenu = $("mobile-menu");
  if (menuBtn && mobileMenu) {
    menuBtn.addEventListener("click", () => {
      const open = mobileMenu.classList.toggle("is-open");
      menuBtn.setAttribute("aria-expanded", String(open));
    });
    mobileMenu.querySelectorAll("a").forEach((a) => {
      a.addEventListener("click", () => {
        mobileMenu.classList.remove("is-open");
        menuBtn.setAttribute("aria-expanded", "false");
      });
    });
  }

  // Liquid specular cursor tracking on glass surfaces
  if (window.matchMedia("(pointer: fine)").matches) {
    document.querySelectorAll(".glass").forEach((el) => {
      el.addEventListener("pointermove", (e) => {
        const r = el.getBoundingClientRect();
        el.style.setProperty("--mx", `${((e.clientX - r.left) / r.width) * 100}%`);
        el.style.setProperty("--my", `${((e.clientY - r.top) / r.height) * 100}%`);
      });
    });
  }

  // Scroll reveal observer (fail-safe: only hides elements currently below the fold)
  const revealEls = Array.from(document.querySelectorAll(".reveal"));
  if ("IntersectionObserver" in window) {
    const obs = new IntersectionObserver(
      (entries) => {
        entries.forEach((entry) => {
          if (entry.isIntersecting) {
            entry.target.classList.remove("reveal-pending");
            entry.target.classList.add("is-visible");
            obs.unobserve(entry.target);
          }
        });
      },
      { threshold: 0.01, rootMargin: "0px 0px 80px 0px" }
    );
    revealEls.forEach((el) => {
      const rect = el.getBoundingClientRect();
      if (rect.top > window.innerHeight * 0.96) {
        el.classList.add("reveal-pending");
        obs.observe(el);
      } else {
        el.classList.add("is-visible");
      }
    });
    window.addEventListener("hashchange", () => {
      revealEls.forEach((el) => el.classList.remove("reveal-pending"));
    });
  }

  // Interactive Hero Liquid Glass Player Preview
  const waveWrap = $("preview-waveform");
  if (waveWrap) {
    const heights = [28, 46, 36, 68, 52, 84, 62, 92, 48, 76, 88, 58, 40, 74, 96, 66, 44, 80, 56, 72, 34, 60, 42, 30];
    heights.forEach((h, i) => {
      const bar = document.createElement("span");
      bar.className = "wave-bar";
      bar.style.setProperty("--h", `${h}%`);
      bar.style.setProperty("--d", `${(0.75 + (i % 5) * 0.18).toFixed(2)}s`);
      bar.style.setProperty("--delay", `${(i * 0.045).toFixed(2)}s`);
      waveWrap.appendChild(bar);
    });
  }

  const device = $("preview-device");
  const playBtn = $("preview-play");
  const playIcon = $("play-icon");
  const scrubber = $("preview-scrubber");
  const currentEl = $("preview-current");
  const likeBtn = $("preview-like");
  const lyricBtns = Array.from(document.querySelectorAll("#preview-lyrics .lyric-line"));
  const TOTAL_SEC = 212;
  let playing = true;
  let pct = 34;

  function fmtTime(sec) {
    const m = Math.floor(sec / 60);
    const s = Math.floor(sec % 60);
    return `${m}:${String(s).padStart(2, "0")}`;
  }

  function syncPlayerUI() {
    if (scrubber) scrubber.value = String(pct);
    if (currentEl) currentEl.textContent = fmtTime((pct / 100) * TOTAL_SEC);
    let activeIdx = 0;
    lyricBtns.forEach((btn, i) => {
      if (pct >= Number(btn.dataset.pct)) activeIdx = i;
    });
    lyricBtns.forEach((btn, i) => btn.classList.toggle("is-active", i === activeIdx));
  }

  if (playBtn && device && playIcon) {
    playBtn.addEventListener("click", () => {
      playing = !playing;
      device.classList.toggle("is-playing", playing);
      playBtn.setAttribute("aria-pressed", String(playing));
      playBtn.setAttribute("aria-label", playing ? "Pause preview" : "Play preview");
      playIcon.innerHTML = playing
        ? '<path d="M6 5h4v14H6zm8 0h4v14h-4z"/>'
        : '<path d="M8 5v14l11-7z"/>';
    });
  }

  if (scrubber) {
    scrubber.addEventListener("input", () => {
      pct = Number(scrubber.value);
      syncPlayerUI();
    });
  }

  lyricBtns.forEach((btn) => {
    btn.addEventListener("click", () => {
      pct = Number(btn.dataset.pct);
      syncPlayerUI();
    });
  });

  $("preview-shuffle")?.addEventListener("click", () => {
    pct = 0;
    syncPlayerUI();
  });

  $("preview-prev")?.addEventListener("click", () => {
    const cur = lyricBtns.findIndex((b) => b.classList.contains("is-active"));
    const next = Math.max(0, cur - 1);
    pct = Number(lyricBtns[next].dataset.pct);
    syncPlayerUI();
  });

  $("preview-next")?.addEventListener("click", () => {
    const cur = lyricBtns.findIndex((b) => b.classList.contains("is-active"));
    const next = Math.min(lyricBtns.length - 1, cur + 1);
    pct = Number(lyricBtns[next].dataset.pct);
    syncPlayerUI();
  });

  if (likeBtn) {
    likeBtn.addEventListener("click", () => {
      const liked = likeBtn.classList.toggle("is-liked");
      likeBtn.setAttribute("aria-pressed", String(liked));
      showToast(liked ? "Added to Liked Songs (preview)" : "Removed from Liked Songs (preview)");
    });
  }

  setInterval(() => {
    if (!playing || document.hidden) return;
    pct = (pct + 0.45) % 100;
    syncPlayerUI();
  }, 1000);

  // Interactive 5-Band Equalizer matching Gost Music Track.kt EqPreset values
  const EQ_BANDS = ["60 Hz", "230 Hz", "910 Hz", "3.6 kHz", "14 kHz"];
  const EQ_PRESETS = [
    { name: "Blood Bass", values: [0.8, 0.45, -0.1, 0.15, 0.3], bass: 750 },
    { name: "Rust Warmth", values: [0.35, 0.55, 0.2, -0.15, -0.2], bass: 400 },
    { name: "Heavy Rust", values: [0.6, 0.25, -0.25, 0.45, 0.7], bass: 600 },
    { name: "Night Ghost", values: [0.3, 0.15, 0.05, -0.15, -0.35], bass: 300 },
    { name: "Dark Synth", values: [0.7, 0.35, 0.0, 0.3, 0.6], bass: 650 },
    { name: "Vocal Edge", values: [-0.2, 0.1, 0.65, 0.5, 0.1], bass: 150 },
    { name: "Flat", values: [0, 0, 0, 0, 0], bass: 0 },
  ];

  const presetWrap = $("eq-presets");
  const sliderWrap = $("eq-sliders");
  const bassSlider = $("bass-slider");
  const bassReadout = $("bass-readout");
  const eqLine = $("eq-line");
  const eqArea = $("eq-area");
  const eqDots = $("eq-dots");

  let eqValues = [...EQ_PRESETS[0].values];
  let activePreset = EQ_PRESETS[0].name;

  function drawEqCurve() {
    if (!eqLine || !eqArea || !eqDots) return;
    const pts = eqValues.map((v, i) => ({
      x: 24 + i * 113,
      y: 75 - v * 56,
    }));

    let d = `M ${pts[0].x} ${pts[0].y}`;
    for (let i = 0; i < pts.length - 1; i++) {
      const p0 = pts[i];
      const p1 = pts[i + 1];
      const cx = (p0.x + p1.x) / 2;
      d += ` C ${cx} ${p0.y}, ${cx} ${p1.y}, ${p1.x} ${p1.y}`;
    }

    eqLine.setAttribute("d", d);
    eqArea.setAttribute("d", `${d} L ${pts[pts.length - 1].x} 148 L ${pts[0].x} 148 Z`);
    eqDots.innerHTML = pts
      .map(
        (p) =>
          `<circle class="eq-point" cx="${p.x}" cy="${p.y}" r="5.5"></circle>`
      )
      .join("");
  }

  function renderEqControls() {
    if (!presetWrap || !sliderWrap) return;
    presetWrap.innerHTML = "";
    EQ_PRESETS.forEach((p) => {
      const b = document.createElement("button");
      b.type = "button";
      b.className = "preset-btn" + (p.name === activePreset ? " is-active" : "");
      b.textContent = p.name;
      b.addEventListener("click", () => {
        activePreset = p.name;
        eqValues = [...p.values];
        if (bassSlider && bassReadout) {
          bassSlider.value = String(p.bass);
          bassReadout.textContent = `${p.bass} / 1000`;
        }
        renderEqControls();
        drawEqCurve();
      });
      presetWrap.appendChild(b);
    });

    sliderWrap.innerHTML = "";
    EQ_BANDS.forEach((freq, idx) => {
      const col = document.createElement("div");
      col.className = "eq-band";

      const valLabel = document.createElement("span");
      valLabel.className = "eq-val";
      const db = Math.round(eqValues[idx] * 12);
      valLabel.textContent = `${db > 0 ? "+" : ""}${db} dB`;

      const input = document.createElement("input");
      input.type = "range";
      input.min = "-1";
      input.max = "1";
      input.step = "0.05";
      input.value = String(eqValues[idx]);
      input.setAttribute("aria-label", `${freq} band gain`);
      input.addEventListener("input", () => {
        eqValues[idx] = Number(input.value);
        activePreset = "Custom";
        const newDb = Math.round(eqValues[idx] * 12);
        valLabel.textContent = `${newDb > 0 ? "+" : ""}${newDb} dB`;
        presetWrap.querySelectorAll(".preset-btn").forEach((btn) => btn.classList.remove("is-active"));
        drawEqCurve();
      });

      const freqLabel = document.createElement("span");
      freqLabel.className = "eq-freq";
      freqLabel.textContent = freq;

      col.appendChild(valLabel);
      col.appendChild(input);
      col.appendChild(freqLabel);
      sliderWrap.appendChild(col);
    });
  }

  if (bassSlider && bassReadout) {
    bassSlider.addEventListener("input", () => {
      bassReadout.textContent = `${bassSlider.value} / 1000`;
    });
  }


  // ---------------------------------------------------------------- Site UI polish
  // Scroll state (reading progress, nav elevation, back-to-top), section highlighting,
  // PWA install button, share/copy links and FAQ filtering. All progressive enhancement:
  // every one of these degrades to the static page if a browser API is missing.

  function copyTextToClipboard(text, okMessage) {
    const fallback = () => {
      const field = document.createElement("textarea");
      field.value = text;
      field.setAttribute("readonly", "");
      field.style.position = "fixed";
      field.style.opacity = "0";
      document.body.appendChild(field);
      field.select();
      let copied = false;
      try {
        copied = document.execCommand("copy");
      } catch {
        copied = false;
      }
      document.body.removeChild(field);
      showToast(copied ? okMessage : "Copy failed - long-press the address bar instead");
    };
    if (navigator.clipboard && window.isSecureContext) {
      navigator.clipboard.writeText(text).then(() => showToast(okMessage)).catch(fallback);
      return;
    }
    fallback();
  }

  function setupScrollChrome() {
    const fill = $("read-progress-fill");
    const toTop = $("to-top");
    const navPill = document.querySelector(".nav-pill");
    let ticking = false;

    const update = () => {
      ticking = false;
      const doc = document.documentElement;
      const max = doc.scrollHeight - window.innerHeight;
      const progress = max > 0 ? Math.min(1, Math.max(0, window.scrollY / max)) : 0;
      if (fill) fill.style.width = `${(progress * 100).toFixed(2)}%`;
      if (navPill) navPill.classList.toggle("is-scrolled", window.scrollY > 24);
      if (toTop) toTop.classList.toggle("is-show", window.scrollY > 700);
    };
    const onScroll = () => {
      if (ticking) return;
      ticking = true;
      requestAnimationFrame(update);
    };

    window.addEventListener("scroll", onScroll, { passive: true });
    window.addEventListener("resize", onScroll, { passive: true });
    update();

    if (toTop) {
      toTop.addEventListener("click", () => {
        window.scrollTo({ top: 0, behavior: prefersReducedMotion() ? "auto" : "smooth" });
      });
    }
  }

  function setupSectionHighlighting() {
    const links = Array.from(
      document.querySelectorAll('.nav-links a[href^="#"], .mobile-menu a[href^="#"]')
    );
    if (!links.length) return;
    const items = links.map((link) => ({ link, id: link.getAttribute("href").slice(1) }));
    const sections = items
      .map((item) => document.getElementById(item.id))
      .filter((section) => !!section);
    if (!sections.length) return;

    let ticking = false;
    const update = () => {
      ticking = false;
      const line = 140;
      let activeId = null;
      sections.forEach((section) => {
        if (section.getBoundingClientRect().top - line <= 0) activeId = section.id;
      });
      const atBottom =
        window.innerHeight + window.scrollY >= document.documentElement.scrollHeight - 4;
      if (atBottom) activeId = sections[sections.length - 1].id;

      items.forEach(({ link, id }) => {
        const on = id === activeId;
        link.classList.toggle("is-active", on);
        if (on) link.setAttribute("aria-current", "true");
        else link.removeAttribute("aria-current");
      });
    };
    const onScroll = () => {
      if (ticking) return;
      ticking = true;
      requestAnimationFrame(update);
    };

    window.addEventListener("scroll", onScroll, { passive: true });
    window.addEventListener("resize", onScroll, { passive: true });
    update();
  }

  function setupInstallButton() {
    const button = $("install-app");
    if (!button) return;
    let deferred = null;

    window.addEventListener("beforeinstallprompt", (event) => {
      // Keep the browser's prompt for the button instead of its own mini-banner.
      event.preventDefault();
      deferred = event;
      button.hidden = false;
    });

    button.addEventListener("click", async () => {
      if (!deferred) {
        showToast("Open the browser menu and choose \"Install app\"");
        return;
      }
      const prompt = deferred;
      deferred = null;
      button.hidden = true;
      prompt.prompt();
      const choice = await prompt.userChoice.catch(() => null);
      if (choice && choice.outcome === "accepted") showToast("Installing Gost Music…");
    });

    window.addEventListener("appinstalled", () => {
      button.hidden = true;
      showToast("Gost Music installed");
    });
  }

  function setupShareButtons() {
    const shareBtn = $("share-page");
    const copyBtn = $("copy-link");
    const shareData = () => ({
      title: document.title,
      text: "Gost Music - zero-key, ad-free, open-source Android music player",
      url: window.location.href,
    });

    if (shareBtn) {
      shareBtn.addEventListener("click", async () => {
        if (navigator.share) {
          try {
            await navigator.share(shareData());
            return;
          } catch {
            // Dismissed or unsupported - fall through to clipboard.
          }
        }
        copyTextToClipboard(shareData().url, "Link copied - paste it anywhere");
      });
    }

    if (copyBtn) {
      copyBtn.addEventListener("click", () => {
        copyTextToClipboard(window.location.href, "Page link copied");
      });
    }
  }

  function setupFaqSearch() {
    const input = $("faq-search-input");
    const list = document.querySelector(".faq-list");
    const counter = $("faq-search-count");
    if (!input || !list) return;

    const items = Array.from(list.querySelectorAll("details.faq-item"));
    if (!items.length) return;

    const empty = document.createElement("p");
    empty.className = "faq-empty";
    empty.hidden = true;
    empty.textContent =
      "No question matches that yet. Try \"equalizer\", \"offline\", \"API key\", \"update\" or \"battery\".";
    list.appendChild(empty);

    const apply = () => {
      const query = input.value.trim().toLowerCase();
      let shown = 0;
      items.forEach((item) => {
        const haystack = (item.textContent || "").toLowerCase();
        const match = !query || haystack.includes(query);
        item.hidden = !match;
        if (match) shown += 1;
      });
      empty.hidden = shown > 0;
      if (counter) {
        counter.textContent = query
          ? `${shown} of ${items.length} questions`
          : `${items.length} questions`;
      }
    };

    input.addEventListener("input", apply);
    input.addEventListener("search", apply);
    apply();

    // "/" focuses the search box, the usual shortcut for in-page filters.
    document.addEventListener("keydown", (event) => {
      const tag = (event.target && event.target.tagName) || "";
      const typing = tag === "INPUT" || tag === "TEXTAREA" || event.target.isContentEditable;
      if (event.key === "/" && !typing && !event.metaKey && !event.ctrlKey) {
        event.preventDefault();
        input.focus();
      }
    });
  }

  // setupThemeSwitch() is deliberately NOT called here: it runs applyTheme(), which reads the
  // THEMES const declared further down this file, and touching a const before its declaration is a
  // ReferenceError (temporal dead zone). An uncaught throw here aborts the whole IIFE, which is
  // exactly how every live counter on the page went dead — nothing below this line, including the
  // data loading at the bottom, ever executed. It runs in the boot block instead.
  setupDirectDownload();
  setupScrollChrome();
  setupSectionHighlighting();
  setupInstallButton();
  setupShareButtons();
  setupFaqSearch();

  // ---------------------------------------------------------------- Theme switch
  // Two complete palettes live in CSS behind <html data-theme>. The choice is stored so the
  // next visit opens in the same look, and it never blocks first paint (the attribute is
  // already in the HTML markup).
  const THEME_KEY = "gost-theme";
  const THEMES = {
    violet: { label: "Aurora", metaColor: "#05050b" },
    rust: { label: "Ember", metaColor: "#080607" },
  };

  function currentTheme() {
    const attr = document.documentElement.getAttribute("data-theme");
    return attr === "rust" ? "rust" : "violet";
  }

  function applyTheme(theme, announce) {
    const next = THEMES[theme] ? theme : "violet";
    document.documentElement.setAttribute("data-theme", next);
    const meta = document.querySelector('meta[name="theme-color"]');
    if (meta) meta.setAttribute("content", THEMES[next].metaColor);
    document.querySelectorAll(".theme-toggle").forEach((button) => {
      button.setAttribute("aria-label", `Colour theme: ${THEMES[next].label}. Switch theme`);
      button.setAttribute("title", `Theme: ${THEMES[next].label}`);
    });
    try {
      window.localStorage.setItem(THEME_KEY, next);
    } catch {
      // Private mode / storage disabled: the switch still works for this page view.
    }
    if (announce) showToast(`${THEMES[next].label} theme`);
  }

  function setupThemeSwitch() {
    let stored = null;
    try {
      stored = window.localStorage.getItem(THEME_KEY);
    } catch {
      stored = null;
    }
    if (stored === "rust" || stored === "violet") {
      document.documentElement.setAttribute("data-theme", stored);
    }
    applyTheme(currentTheme(), false);

    document.querySelectorAll(".theme-toggle").forEach((button) => {
      button.addEventListener("click", () => {
        applyTheme(currentTheme() === "rust" ? "violet" : "rust", true);
      });
    });
  }

  setupThemeSwitch();
  renderEqControls();
  drawEqCurve();
  renderLiveStatus();
  loadLatestRelease().then(() => renderVisitControl());
  loadVisits().then(() => renderVisitControl());
  loadRepoStats();
  startLivePolling();
})();
