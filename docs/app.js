(() => {
  const REPO = "Gost-co/gost-music";
  const RELEASES_API = `https://api.github.com/repos/${REPO}/releases?per_page=10`;
  const FALLBACK_RELEASES_URL = `https://github.com/${REPO}/releases`;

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
  }

  async function loadVisits() {
    const countEl = $("live-visit-count");
    if (!countEl) return;
    const counted = alreadyCounted();
    const url = counted
      ? `${VISITS_ENDPOINT}/get/${VISITS_NAMESPACE}/${VISITS_KEY}`
      : `${VISITS_ENDPOINT}/hit/${VISITS_NAMESPACE}/${VISITS_KEY}`;
    try {
      const res = await fetch(url, { headers: { Accept: "application/json" }, cache: "no-store" });
      if (!res.ok) throw new Error(`HTTP ${res.status}`);
      const data = await res.json();
      const value = Number(data && (data.value !== undefined ? data.value : data.count));
      if (!Number.isFinite(value)) throw new Error("unexpected payload");
      if (!counted) markCounted();
      renderVisits(value);
    } catch {
      if (countEl.textContent === "\u2014") {
        const labelEl = $("live-visit-label");
        if (labelEl) labelEl.textContent = "Visitor counter unavailable";
        const metaEl = $("live-visit-meta");
        if (metaEl) metaEl.textContent = "offline";
      }
    }
  }

  const VISITS_TICK_MS = 300000;
  let visitsTimer = null;

  function startLivePolling() {
    if (downloadsTimer) return;
    downloadsTimer = setInterval(() => {
      if (document.hidden) return;
      loadLatestRelease();
    }, DOWNLOADS_TICK_MS);
    // Reads are cheap, writes happen once per session; a slow refresh keeps the tally fresh
    // without hammering the endpoint from every open tab.
    visitsTimer = setInterval(() => {
      if (document.hidden) return;
      loadVisits();
    }, VISITS_TICK_MS);
    document.addEventListener("visibilitychange", () => {
      if (document.hidden) return;
      loadLatestRelease();
      loadVisits();
    });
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
    return (
      release.assets.find((a) => /release.*\.apk$/i.test(a.name)) ||
      release.assets.find((a) => /\.apk$/i.test(a.name)) ||
      null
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
    try {
      const res = await fetch(RELEASES_API, {
        headers: { Accept: "application/vnd.github+json" },
      });
      if (!res.ok) return;
      const releases = await res.json();
      if (!Array.isArray(releases) || releases.length === 0) {
        const statusEl = $("dl-status-label");
        if (statusEl) statusEl.textContent = "Build Ready on GitHub Actions";
        const historyCountEl = $("history-count");
        if (historyCountEl) historyCountEl.textContent = "No tagged releases yet";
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

      $("hero-version").textContent = tag;
      $("hero-download-label").textContent = `Download APK · ${tag}`;
      $("dl-version-tag").textContent = tag;
      $("dl-status-label").textContent = latest.prerelease ? "Pre-release Build" : "Latest Stable Release";
      $("spec-version").textContent = cleanVer;
      $("spec-date").textContent = formatDate(latest.published_at);
      $("spec-downloads").textContent = totalDownloads.toLocaleString("en-US");

      if (apk) {
        $("spec-size").textContent = formatBytes(apk.size);
        $("dl-apk-btn").href = apk.browser_download_url;
        $("dl-apk-label").textContent = "Direct download APK";
        // The file name lives in the tooltip / specs row instead of shouting "debug" in the CTA.
        $("dl-apk-btn").setAttribute("title", `${apk.name} · ${formatBytes(apk.size)}`);
        const signingEl = $("spec-signing");
        if (signingEl) {
          signingEl.textContent = /debug/i.test(apk.name) ? "Test-signed · sideload" : "Release-signed";
        }
        $("hero-download-btn").href = apk.browser_download_url;
        $("hero-download-btn").setAttribute("target", "_blank");
        $("hero-download-btn").setAttribute("rel", "noopener noreferrer");
        $("cta-download-btn").href = apk.browser_download_url;
        $("cta-download-btn").textContent = `Download ${tag} APK`;
      } else {
        $("dl-apk-btn").href = latest.html_url || FALLBACK_RELEASES_URL;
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
        versionDl.href = apk ? apk.browser_download_url : latest.html_url || FALLBACK_RELEASES_URL;
        versionDl.textContent = "Download APK";
        if (apk) versionDl.setAttribute("title", `${apk.name} · ${formatBytes(apk.size)}`);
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
    } catch {
      // Keep graceful static fallback silently if offline or rate-limited
    }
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
          `<circle cx="${p.x}" cy="${p.y}" r="5.5" fill="#f7ecee" stroke="#e5193b" stroke-width="2.5"></circle>`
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

  renderEqControls();
  drawEqCurve();
  loadLatestRelease();
  loadVisits();
  startLivePolling();
})();
