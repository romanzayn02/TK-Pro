export const WEB_ICON_SVG = `<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 108 108" width="512" height="512">
  <defs>
    <linearGradient id="bgOcean" x1="0%" y1="0%" x2="100%" y2="100%">
      <stop offset="0%" stop-color="#061529"/>
      <stop offset="52%" stop-color="#0D253E"/>
      <stop offset="100%" stop-color="#0B1A31"/>
    </linearGradient>
    <radialGradient id="sheenTR" cx="88%" cy="14%" r="76%">
      <stop offset="0%" stop-color="#38BDF8" stop-opacity="0.22"/>
      <stop offset="55%" stop-color="#153451" stop-opacity="0.10"/>
      <stop offset="100%" stop-color="#061529" stop-opacity="0"/>
    </radialGradient>
    <linearGradient id="cardRearGrad" x1="0%" y1="0%" x2="100%" y2="100%">
      <stop offset="0%" stop-color="#38BDF8" stop-opacity="0.88"/>
      <stop offset="100%" stop-color="#0284C7" stop-opacity="0.72"/>
    </linearGradient>
    <linearGradient id="cardFrontGrad" x1="0%" y1="0%" x2="100%" y2="100%">
      <stop offset="0%" stop-color="#2DD4BF" stop-opacity="0.90"/>
      <stop offset="50%" stop-color="#10B981" stop-opacity="0.86"/>
      <stop offset="100%" stop-color="#059669" stop-opacity="0.84"/>
    </linearGradient>
    <linearGradient id="glassRimCyan" x1="0%" y1="0%" x2="100%" y2="100%">
      <stop offset="0%" stop-color="#E0F2FE" stop-opacity="0.85"/>
      <stop offset="55%" stop-color="#38BDF8" stop-opacity="0.45"/>
      <stop offset="100%" stop-color="#0EA5E9" stop-opacity="0.25"/>
    </linearGradient>
    <linearGradient id="glassRimMint" x1="0%" y1="0%" x2="100%" y2="100%">
      <stop offset="0%" stop-color="#ECFDF5" stop-opacity="0.90"/>
      <stop offset="45%" stop-color="#6EE7B7" stop-opacity="0.52"/>
      <stop offset="100%" stop-color="#34D399" stop-opacity="0.28"/>
    </linearGradient>
    <linearGradient id="frontSheen" x1="0%" y1="0%" x2="0%" y2="100%">
      <stop offset="0%" stop-color="#FFFFFF" stop-opacity="0.26"/>
      <stop offset="42%" stop-color="#FFFFFF" stop-opacity="0.04"/>
      <stop offset="100%" stop-color="#000000" stop-opacity="0.08"/>
    </linearGradient>
    <filter id="glowCyan" x="-30%" y="-30%" width="160%" height="160%">
      <feGaussianBlur stdDeviation="3.4" result="b"/>
      <feMerge><feMergeNode in="b"/><feMergeNode in="SourceGraphic"/></feMerge>
    </filter>
    <filter id="glowEmerald" x="-30%" y="-30%" width="160%" height="160%">
      <feGaussianBlur stdDeviation="3.2" result="b"/>
      <feMerge><feMergeNode in="b"/><feMergeNode in="SourceGraphic"/></feMerge>
    </filter>
    <filter id="tkShadow" x="-20%" y="-20%" width="140%" height="140%">
      <feDropShadow dx="0" dy="1.4" stdDeviation="1.4" flood-color="#022C22" flood-opacity="0.45"/>
    </filter>
  </defs>
  <rect width="108" height="108" rx="22" fill="url(#bgOcean)"/>
  <rect width="108" height="108" rx="22" fill="url(#sheenTR)"/>
  <g transform="translate(54 54) scale(1.06) translate(-54 -54)">
    <!-- Rear tilted cyan-blue frosted glass card -->
    <g transform="rotate(-14 54 54)" filter="url(#glowCyan)">
      <rect x="21" y="29" width="54" height="39" rx="7.5" fill="url(#cardRearGrad)" stroke="url(#glassRimCyan)" stroke-width="1.3"/>
    </g>
    <!-- Front tilted emerald-teal frosted glass card -->
    <g transform="rotate(-10 54 54)" filter="url(#glowEmerald)">
      <rect x="27" y="37" width="58" height="41" rx="8" fill="url(#cardFrontGrad)" stroke="url(#glassRimMint)" stroke-width="1.45"/>
      <rect x="28" y="38" width="56" height="39" rx="7" fill="url(#frontSheen)"/>
    </g>
    <!-- Bold crisp white geometric TK monogram -->
    <g transform="rotate(-10 54 54)" filter="url(#tkShadow)">
      <path d="M37.5,47.0 h17.0 v4.15 h-6.2 v15.55 h-4.6 v-15.55 h-6.2 Z" fill="#FFFFFF"/>
      <path d="M57.2,47.0 h4.6 v8.3 L68.9,47.0 h5.6 L65.2,56.55 L75.0,66.7 h-5.8 L61.8,58.6 v8.1 h-4.6 Z" fill="#FFFFFF"/>
    </g>
  </g>
</svg>`;

export const WEB_MANIFEST = JSON.stringify({
  name: "TK Pro — Universal Money & Ledger Tracker",
  short_name: "TK Pro",
  description: "Personal & Business 2-way money tracker and digital ledger.",
  start_url: "/",
  scope: "/",
  display: "standalone",
  background_color: "#07172E",
  theme_color: "#0B2742",
  icons: [
    {
      src: "/icon.svg?v=8",
      sizes: "any",
      type: "image/svg+xml",
      purpose: "any maskable"
    }
  ]
});

export const WEB_SW = String.raw`const CACHE_NAME = "tkpro-pwa-v9";
const APP_SHELL = ["/", "/styles.css", "/app.js", "/manifest.webmanifest", "/icon.svg?v=8"];

self.addEventListener("install", (event) => {
  event.waitUntil(
    caches.open(CACHE_NAME).then((cache) => cache.addAll(APP_SHELL)).then(() => self.skipWaiting())
  );
});

self.addEventListener("activate", (event) => {
  event.waitUntil(
    caches.keys().then((keys) =>
      Promise.all(keys.filter((k) => k !== CACHE_NAME).map((k) => caches.delete(k)))
    ).then(() => self.clients.claim())
  );
});

self.addEventListener("fetch", (event) => {
  const req = event.request;
  if (req.method !== "GET") return;
  const url = new URL(req.url);
  if (url.pathname.startsWith("/api/") || url.pathname.startsWith("/s/") || url.pathname === "/health") {
    return;
  }
  event.respondWith(
    fetch(req)
      .then((resp) => {
        if (resp && resp.ok && url.origin === self.location.origin) {
          const clone = resp.clone();
          caches.open(CACHE_NAME).then((c) => c.put(req, clone));
        }
        return resp;
      })
      .catch(() =>
        caches.match(req).then((cached) => {
          if (cached) return cached;
          if (req.mode === "navigate") return caches.match("/");
          return new Response("", { status: 503, statusText: "Offline" });
        })
      )
  );
});
`;

export const WEB_CSS = String.raw`:root {
  --cyan: #0284c7;
  --cyan-deep: #0077b6;
  --cyan-soft: rgba(2, 132, 199, 0.14);
  --ruby: #e11d48;
  --ruby-deep: #b71c1c;
  --ruby-soft: rgba(225, 29, 72, 0.15);
  --emerald: #10b981;
  --emerald-deep: #059669;
  --emerald-soft: rgba(16, 185, 129, 0.15);
  --gold: #d97706;
  --gold-deep: #e65100;
  --gold-soft: rgba(217, 119, 6, 0.16);
  --purple: #7c3aed;
  --purple-soft: rgba(124, 58, 237, 0.14);

  --bg-top: #f0f7ff;
  --bg-mid: #f6f8fc;
  --bg-bot: #f1f5f9;
  --bar-bg: rgba(244, 248, 255, 0.94);
  --bar-line: #e2e8f0;

  --glass-bg: linear-gradient(135deg, #ffffff 0%, #f9fbff 100%);
  --glass-border-base: #e2e8f0;
  --surface: #ffffff;
  --surface-variant: #e2e8f0;
  --surface-sub: #f1f5f9;
  --outline: #94a3b8;
  --outline-variant: #cbd5e1;

  --text: #0f172a;
  --text-2: #334155;
  --muted: #475569;

  --chip-bg: #e2e8f0;
  --chip-border: #cbd5e1;
  --chip-text: #0f172a;

  --dock-bg: #eaf0f8;
  --dock-border: #d5dfec;
  --dock-pill-bg: #c2e7ff;
  --dock-pill-text: #001d35;
  --dock-text: #1f1f1f;

  --settings-bg: #ffffff;
  --settings-tint: #475569;
  --settings-active-bg: #d3e3fd;
  --settings-active-tint: #041e49;

  --shadow-card: 0 6px 18px -6px rgba(15, 23, 42, 0.09), 0 2px 6px rgba(15, 23, 42, 0.04);
  --shadow-dock: 0 10px 26px -6px rgba(15, 23, 42, 0.16), 0 2px 8px rgba(15, 23, 42, 0.06);
  --shadow-lg: 0 24px 52px -12px rgba(15, 23, 42, 0.22);
}

html.dark {
  --cyan: #38bdf8;
  --cyan-deep: #0284c7;
  --cyan-soft: rgba(56, 189, 248, 0.16);
  --ruby: #fb7185;
  --ruby-deep: #e11d48;
  --ruby-soft: rgba(251, 113, 133, 0.18);
  --emerald: #34d399;
  --emerald-deep: #059669;
  --emerald-soft: rgba(52, 211, 153, 0.16);
  --gold: #fbbf24;
  --gold-deep: #d97706;
  --gold-soft: rgba(251, 191, 36, 0.18);
  --purple: #a78bfa;
  --purple-soft: rgba(167, 139, 250, 0.16);

  --bg-top: #0b1120;
  --bg-mid: #0f172a;
  --bg-bot: #131d33;
  --bar-bg: rgba(14, 23, 41, 0.94);
  --bar-line: #1e293b;

  --glass-bg: linear-gradient(135deg, #233044 0%, #1a2538 100%);
  --glass-border-base: #334155;
  --surface: #1e293b;
  --surface-variant: #334155;
  --surface-sub: #16253b;
  --outline: #64748b;
  --outline-variant: #475569;

  --text: #f8fafc;
  --text-2: #cbd5e1;
  --muted: #94a3b8;

  --chip-bg: #334155;
  --chip-border: #475569;
  --chip-text: #f8fafc;

  --dock-bg: #282a2f;
  --dock-border: #3e424b;
  --dock-pill-bg: #004a77;
  --dock-pill-text: #c2e7ff;
  --dock-text: #e2e2e6;

  --settings-bg: #1e293b;
  --settings-tint: #cbd5e1;
  --settings-active-bg: #004a77;
  --settings-active-tint: #d3e3fd;

  --shadow-card: 0 10px 26px -8px rgba(0, 0, 0, 0.48);
  --shadow-dock: 0 14px 30px -6px rgba(0, 0, 0, 0.58);
  --shadow-lg: 0 28px 60px -12px rgba(0, 0, 0, 0.72);
}

* { box-sizing: border-box; -webkit-tap-highlight-color: transparent; }

html, body { height: 100%; }

body {
  margin: 0;
  min-height: 100vh;
  font-family: "Hind Siliguri", "Plus Jakarta Sans", -apple-system, BlinkMacSystemFont, "Segoe UI", Roboto, sans-serif;
  color: var(--text);
  line-height: 1.45;
  background-color: var(--bg-mid);
  background-image:
    radial-gradient(620px 520px at 14% 8%, rgba(2, 132, 199, 0.13), rgba(96, 165, 250, 0.06) 46%, transparent 74%),
    linear-gradient(180deg, var(--bg-top) 0%, var(--bg-mid) 52%, var(--bg-bot) 100%);
  background-attachment: fixed;
  -webkit-font-smoothing: antialiased;
}

html.dark body {
  background-image:
    radial-gradient(640px 540px at 14% 8%, rgba(2, 132, 199, 0.16), rgba(16, 185, 129, 0.06) 48%, transparent 74%),
    linear-gradient(180deg, var(--bg-top) 0%, var(--bg-mid) 52%, var(--bg-bot) 100%);
}

.num, .stat-val, .tx-amt, .cust-bal, .mini-stat-val, .net-val, .amount-input {
  font-variant-numeric: tabular-nums;
}

.svg-ico {
  width: 18px;
  height: 18px;
  display: inline-block;
  flex-shrink: 0;
}

@keyframes fadeInUp {
  from { opacity: 0; transform: translateY(10px) scale(0.985); }
  to { opacity: 1; transform: translateY(0) scale(1); }
}

@keyframes sheetUp {
  from { opacity: 0; transform: translateY(24px) scale(0.97); }
  to { opacity: 1; transform: translateY(0) scale(1); }
}

@keyframes spin {
  to { transform: rotate(360deg); }
}

.spinning { animation: spin 0.9s linear infinite; }

.app-shell {
  min-height: 100vh;
  display: flex;
  flex-direction: column;
}

.desktop-sidebar {
  display: none;
}

.app-stage {
  flex: 1;
  min-width: 0;
  display: flex;
  flex-direction: column;
}

/* Android TopLiquidAppBar (Mobile) */
.top-liquid-bar {
  position: sticky;
  top: 0;
  z-index: 35;
  background: var(--bar-bg);
  backdrop-filter: blur(18px);
  -webkit-backdrop-filter: blur(18px);
  border-bottom: 1px solid var(--bar-line);
}

.top-liquid-inner {
  max-width: 620px;
  margin: 0 auto;
  padding: 10px 16px;
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
}

.brand-row {
  display: flex;
  align-items: center;
  gap: 10px;
  min-width: 0;
  cursor: pointer;
}

.brand-icon-img {
  width: 40px;
  height: 40px;
  border-radius: 12px;
  display: block;
  flex-shrink: 0;
  border: 1px solid rgba(16, 185, 129, 0.45);
  box-shadow: 0 4px 12px -4px rgba(13, 94, 84, 0.5);
}

.welcome-logo-img {
  width: 72px;
  height: 72px;
  border-radius: 20px;
  display: block;
  margin: 0 auto 12px;
  border: 1.5px solid rgba(16, 185, 129, 0.5);
  box-shadow: 0 12px 28px -10px rgba(13, 94, 84, 0.55);
}

.brand-badge {
  width: 40px;
  height: 40px;
  border-radius: 13px;
  display: grid;
  place-items: center;
  background: linear-gradient(135deg, rgba(225, 29, 72, 0.25), rgba(2, 132, 199, 0.22));
  border: 1.2px solid rgba(225, 29, 72, 0.65);
  color: #e11d48;
  font-weight: 800;
  font-size: 20px;
  flex-shrink: 0;
}

html.dark .brand-badge {
  color: #fb7185;
  border-color: rgba(251, 113, 133, 0.65);
}

.brand-title {
  font-weight: 800;
  font-size: 21px;
  letter-spacing: -0.02em;
  line-height: 1.15;
  color: var(--text);
}

.top-actions {
  display: flex;
  align-items: center;
  gap: 8px;
}

.circle-btn {
  width: 42px;
  height: 42px;
  border-radius: 999px;
  border: 1px solid var(--bar-line);
  background: var(--settings-bg);
  color: var(--settings-tint);
  display: inline-flex;
  align-items: center;
  justify-content: center;
  font-family: inherit;
  font-size: 12px;
  font-weight: 800;
  cursor: pointer;
  text-decoration: none;
  transition: transform 0.16s cubic-bezier(0.34, 1.56, 0.64, 1), background 0.15s ease, border-color 0.15s ease;
}

.circle-btn:hover { border-color: var(--outline); }
.circle-btn:active { transform: scale(0.92); }

.circle-btn.settings-btn {
  width: 46px;
  height: 46px;
}

.circle-btn.settings-btn.active {
  background: var(--settings-active-bg);
  color: var(--settings-active-tint);
  border: 1.5px solid #0284c7;
}

html.dark .circle-btn.settings-btn.active {
  border-color: #38bdf8;
}

.main-wrap {
  flex: 1;
  width: 100%;
  max-width: 620px;
  margin: 0 auto;
  padding: 12px 16px 124px;
}

/* Android LiquidGlassCard */
.glass-card {
  position: relative;
  background: var(--glass-bg);
  border: 1px solid rgba(2, 132, 199, 0.28);
  border-radius: 22px;
  box-shadow: var(--shadow-card);
  padding: 16px;
}

html.dark .glass-card {
  border-color: rgba(56, 189, 248, 0.34);
}

.glass-card.accent-cyan {
  border-color: rgba(2, 132, 199, 0.32);
}
html.dark .glass-card.accent-cyan {
  border-color: rgba(56, 189, 248, 0.38);
}

.glass-card.accent-ruby {
  border-color: rgba(225, 29, 72, 0.32);
}
html.dark .glass-card.accent-ruby {
  border-color: rgba(251, 113, 133, 0.40);
}

.glass-card.accent-emerald {
  border-color: rgba(16, 185, 129, 0.32);
}
html.dark .glass-card.accent-emerald {
  border-color: rgba(52, 211, 153, 0.38);
}

.glass-card.accent-gold {
  border-color: rgba(217, 119, 6, 0.36);
}
html.dark .glass-card.accent-gold {
  border-color: rgba(251, 191, 36, 0.42);
}

.glass-card.hero-radius { border-radius: 24px; padding: 18px; }
.glass-card.detail-radius { border-radius: 26px; padding: 16px; }
.glass-card.stat-radius { border-radius: 20px; padding: 14px; }
.glass-card.net-radius { border-radius: 18px; padding: 12px 16px; }

.glass-clickable {
  cursor: pointer;
  transition: transform 0.18s cubic-bezier(0.34, 1.56, 0.64, 1), box-shadow 0.16s ease;
}

.glass-clickable:active {
  transform: scale(0.975);
}

.card-anim {
  animation: fadeInUp 0.24s cubic-bezier(0.22, 1, 0.36, 1) both;
}

/* Android SpringyLiquidButton */
.spring-btn {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  gap: 7px;
  min-height: 48px;
  padding: 11px 16px;
  border-radius: 16px;
  border: 0.8px solid rgba(255, 255, 255, 0.24);
  font-family: inherit;
  font-weight: 700;
  font-size: 13.5px;
  color: #ffffff;
  white-space: nowrap;
  cursor: pointer;
  text-decoration: none;
  transition: transform 0.16s cubic-bezier(0.34, 1.56, 0.64, 1), opacity 0.15s ease, filter 0.15s ease;
}

.spring-btn:hover { filter: brightness(1.05); }
.spring-btn:active { transform: scale(0.95); }
.spring-btn:disabled { opacity: 0.55; cursor: not-allowed; }
.spring-btn.compact { min-height: 38px; padding: 7px 12px; border-radius: 14px; font-size: 12.5px; }

.spring-cyan {
  background: linear-gradient(90deg, #0284c7, #0077b6);
  box-shadow: 0 6px 16px -4px rgba(2, 132, 199, 0.42);
}

.spring-ruby {
  background: linear-gradient(90deg, #e11d48, #b71c1c);
  box-shadow: 0 6px 16px -4px rgba(225, 29, 72, 0.42);
}

.spring-emerald {
  background: linear-gradient(90deg, #10b981, #059669);
  color: #ffffff;
  box-shadow: 0 6px 16px -4px rgba(16, 185, 129, 0.42);
}

.spring-gold {
  background: linear-gradient(90deg, #d97706, #e65100);
  box-shadow: 0 6px 16px -4px rgba(217, 119, 6, 0.42);
}

.spring-neutral {
  background: var(--surface-variant);
  color: var(--text);
  border-color: var(--outline-variant);
  box-shadow: 0 3px 8px -2px rgba(15, 23, 42, 0.10);
}

.btn-ghost {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  gap: 6px;
  min-height: 44px;
  padding: 9px 14px;
  border-radius: 14px;
  border: 1px solid var(--outline-variant);
  background: var(--surface);
  color: var(--text);
  font-family: inherit;
  font-weight: 700;
  font-size: 13.5px;
  cursor: pointer;
  transition: transform 0.14s ease, background 0.14s ease;
}
.btn-ghost:active { transform: scale(0.96); }

/* Hero Details */
.owner-squircle {
  width: 44px;
  height: 44px;
  border-radius: 14px;
  display: grid;
  place-items: center;
  background: rgba(2, 132, 199, 0.18);
  border: 1.2px solid rgba(2, 132, 199, 0.58);
  color: var(--cyan);
  flex-shrink: 0;
}

.party-count-pill {
  padding: 6px 11px;
  border-radius: 999px;
  background: rgba(2, 132, 199, 0.15);
  border: 1px solid rgba(2, 132, 199, 0.45);
  color: var(--cyan);
  font-family: "Plus Jakarta Sans", "Hind Siliguri", sans-serif;
  font-size: 12.5px;
  font-weight: 800;
  white-space: nowrap;
  flex-shrink: 0;
}

.status-pill {
  display: inline-flex;
  align-items: center;
  gap: 5px;
  padding: 3px 9px;
  border-radius: 999px;
  font-size: 11px;
  font-weight: 700;
  border: 1px solid transparent;
  cursor: pointer;
  font-family: inherit;
}

.status-pill.syncing {
  background: rgba(2, 132, 199, 0.14);
  border-color: rgba(2, 132, 199, 0.45);
  color: var(--cyan);
}

.status-pill.offline {
  background: rgba(217, 119, 6, 0.18);
  border-color: rgba(217, 119, 6, 0.55);
  color: var(--gold);
}

.status-pill.synced {
  background: rgba(16, 185, 129, 0.14);
  border-color: rgba(16, 185, 129, 0.45);
  color: var(--emerald);
}

.status-strip {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 8px;
  padding: 10px 12px;
  border-radius: 14px;
  font-size: 12px;
  font-weight: 600;
}

.status-strip.syncing {
  background: rgba(2, 132, 199, 0.12);
  border: 1px solid rgba(2, 132, 199, 0.42);
}

.status-strip.offline {
  background: rgba(217, 119, 6, 0.14);
  border: 1px solid rgba(217, 119, 6, 0.45);
  cursor: pointer;
}

.mini-spinner {
  width: 13px;
  height: 13px;
  border-radius: 50%;
  border: 2px solid rgba(2, 132, 199, 0.25);
  border-top-color: var(--cyan);
  animation: spin 0.8s linear infinite;
  flex-shrink: 0;
}

.stat-ico-circle {
  width: 28px;
  height: 28px;
  border-radius: 50%;
  display: grid;
  place-items: center;
  flex-shrink: 0;
}

.stat-ico-circle.ruby { background: rgba(225, 29, 72, 0.22); color: #e11d48; }
html.dark .stat-ico-circle.ruby { color: #fb7185; }
.stat-ico-circle.emerald { background: rgba(16, 185, 129, 0.22); color: #10b981; }
html.dark .stat-ico-circle.emerald { color: #34d399; }

.stat-lbl {
  font-size: 14px;
  font-weight: 700;
  color: var(--text);
  white-space: nowrap;
  overflow: hidden;
  text-overflow: ellipsis;
}

.stat-val {
  font-size: 21px;
  font-weight: 800;
  letter-spacing: -0.02em;
  margin-top: 4px;
  line-height: 1.2;
}

.net-val {
  font-size: 21px;
  font-weight: 800;
  letter-spacing: -0.02em;
}

/* Search & LiquidFilterChips */
.search-box {
  position: relative;
  display: flex;
  align-items: center;
}

.search-box .search-ico {
  position: absolute;
  left: 14px;
  color: var(--cyan);
  pointer-events: none;
  display: grid;
  place-items: center;
}

.input, .select, .textarea {
  width: 100%;
  min-height: 48px;
  padding: 11px 14px;
  border-radius: 16px;
  border: 1px solid var(--outline-variant);
  background: var(--surface);
  color: var(--text);
  font-family: inherit;
  font-size: 14.5px;
  outline: none;
  transition: border-color 0.15s ease, box-shadow 0.15s ease;
}

.search-box .input {
  border-radius: 20px;
  min-height: 50px;
  padding-left: 42px;
  padding-right: 40px;
  border-color: var(--outline);
}

.input:focus, .select:focus, .textarea:focus {
  border-color: var(--cyan);
  box-shadow: 0 0 0 3px var(--cyan-soft);
}

.textarea {
  min-height: 110px;
  resize: vertical;
  line-height: 1.5;
}

.search-clear {
  position: absolute;
  right: 10px;
  width: 28px;
  height: 28px;
  border-radius: 999px;
  border: none;
  background: var(--chip-bg);
  color: var(--muted);
  display: grid;
  place-items: center;
  cursor: pointer;
}

.amount-input {
  font-size: 28px;
  font-weight: 800;
  text-align: center;
  min-height: 64px;
  letter-spacing: -0.02em;
}

label.field-label {
  display: block;
  font-size: 12.5px;
  font-weight: 700;
  color: var(--muted);
  margin-bottom: 5px;
}

.chips {
  display: flex;
  gap: 8px;
  overflow-x: auto;
  padding: 3px 1px;
  scrollbar-width: none;
}

.chips::-webkit-scrollbar { display: none; }

.chip {
  min-height: 40px;
  padding: 7px 14px;
  border-radius: 999px;
  border: 1px solid var(--chip-border);
  background: var(--chip-bg);
  color: var(--chip-text);
  font-family: inherit;
  font-weight: 600;
  font-size: 13px;
  cursor: pointer;
  white-space: nowrap;
  display: inline-flex;
  align-items: center;
  justify-content: center;
  gap: 6px;
  transition: all 0.18s cubic-bezier(0.34, 1.56, 0.64, 1);
}

.chip.active {
  background: #0284c7;
  border-color: #0284c7;
  color: #ffffff;
  font-weight: 700;
  transform: scale(1.03);
}

.chip.chip-debit.active {
  background: #e11d48;
  border-color: #e11d48;
  color: #ffffff;
}

.chip.chip-credit.active {
  background: #10b981;
  border-color: #10b981;
  color: #0f172a;
}

.chip.chip-gold.active {
  background: #d97706;
  border-color: #d97706;
  color: #0f172a;
}

.pill {
  display: inline-flex;
  align-items: center;
  gap: 4px;
  padding: 2px 9px;
  border-radius: 999px;
  font-size: 11px;
  font-weight: 700;
}

.pill-ok { background: var(--emerald-soft); color: var(--emerald); border: 1px solid rgba(16, 185, 129, 0.45); }
.pill-pending { background: var(--gold-soft); color: var(--gold); border: 1px solid rgba(217, 119, 6, 0.45); }
.pill-warn { background: var(--ruby-soft); color: var(--ruby); border: 1px solid rgba(225, 29, 72, 0.45); }
.pill-live { background: var(--cyan-soft); color: var(--cyan); border: 1px solid rgba(2, 132, 199, 0.45); }
.pill-gold { background: rgba(217, 119, 6, 0.22); color: var(--gold); border-radius: 8px; }

/* Android Customer Card */
.avatar-circle {
  width: 48px;
  height: 48px;
  border-radius: 50%;
  display: grid;
  place-items: center;
  font-weight: 800;
  font-size: 18px;
  flex-shrink: 0;
}

.cust-meta { min-width: 0; flex: 1; }

.cust-name {
  font-weight: 700;
  font-size: 16px;
  color: var(--text);
  white-space: nowrap;
  overflow: hidden;
  text-overflow: ellipsis;
}

.cust-sub {
  font-size: 13px;
  color: var(--muted);
  white-space: nowrap;
  overflow: hidden;
  text-overflow: ellipsis;
}

.cust-right {
  text-align: right;
  flex-shrink: 0;
  display: flex;
  flex-direction: column;
  align-items: flex-end;
  gap: 3px;
}

.cust-bal {
  font-size: 18.5px;
  font-weight: 800;
  letter-spacing: -0.02em;
  line-height: 1.15;
}

.bal-badge {
  display: inline-flex;
  align-items: center;
  padding: 2px 10px;
  border-radius: 999px;
  font-size: 12px;
  font-weight: 700;
}

.bal-badge.due {
  background: rgba(225, 29, 72, 0.20);
  border: 1px solid rgba(225, 29, 72, 0.60);
  color: var(--ruby);
}

.bal-badge.adv {
  background: rgba(16, 185, 129, 0.20);
  border: 1px solid rgba(16, 185, 129, 0.60);
  color: var(--emerald);
}

.bal-badge.settled {
  background: rgba(2, 132, 199, 0.18);
  border: 1px solid rgba(2, 132, 199, 0.55);
  color: var(--cyan);
}

.cust-actions-row {
  display: flex;
  align-items: center;
  justify-content: space-between;
  margin-top: 10px;
  padding-top: 8px;
  border-top: 1px solid rgba(148, 163, 184, 0.22);
}

html.dark .cust-actions-row {
  border-top-color: rgba(148, 163, 184, 0.16);
}

.overlap-pair {
  display: inline-flex;
  align-items: center;
}

.ov-btn {
  width: 34px;
  height: 34px;
  border-radius: 50%;
  display: inline-flex;
  align-items: center;
  justify-content: center;
  border: 2px solid var(--surface);
  cursor: pointer;
  text-decoration: none;
  position: relative;
  transition: transform 0.14s ease, filter 0.14s ease;
  padding: 0;
  font-family: inherit;
}

html.dark .ov-btn {
  border-color: #162235;
}

.ov-btn + .ov-btn {
  margin-left: -7px;
  z-index: 2;
}

.ov-btn:active {
  transform: scale(0.9);
}

.ov-btn svg {
  width: 15px;
  height: 15px;
}

.ov-call { background: rgba(16, 185, 129, 0.18); color: var(--emerald); }
.ov-sms { background: rgba(217, 119, 6, 0.22); color: var(--gold); }
.ov-debit { background: rgba(225, 29, 72, 0.18); color: var(--ruby); }
.ov-credit { background: rgba(16, 185, 129, 0.22); color: var(--emerald); }
.ov-disabled { opacity: 0.42; }

.pending-tx-item {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 8px;
  padding: 8px 10px;
  border-radius: 14px;
  background: rgba(255, 255, 255, 0.72);
  border: 1px solid rgba(217, 119, 6, 0.28);
  cursor: pointer;
}

html.dark .pending-tx-item {
  background: rgba(30, 41, 59, 0.65);
  border-color: rgba(251, 191, 36, 0.28);
}

.cust-card {
  padding: 14px 15px;
  border-radius: 20px;
}

.cust-card.selected {
  border-width: 1.5px;
  border-color: var(--cyan);
  background: linear-gradient(135deg, rgba(2, 132, 199, 0.12) 0%, var(--surface) 100%);
  box-shadow: 0 8px 20px -8px rgba(2, 132, 199, 0.28);
}

html.dark .cust-card.selected {
  border-color: #38bdf8;
  background: linear-gradient(135deg, rgba(56, 189, 248, 0.16) 0%, #1e293b 100%);
}

/* Decluttered Hero Summary Strip */
.hero-summary-grid {
  display: grid;
  grid-template-columns: repeat(2, minmax(0, 1fr));
  gap: 10px;
}

.hero-sub-pill {
  border-radius: 15px;
  padding: 10px 12px;
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 8px;
  border: 1px solid transparent;
  cursor: pointer;
  transition: transform 0.14s ease, border-color 0.14s ease;
  font-family: inherit;
  text-align: left;
}

.hero-sub-pill:active { transform: scale(0.97); }
.hero-sub-pill.ruby { background: rgba(225, 29, 72, 0.10); border-color: rgba(225, 29, 72, 0.28); }
.hero-sub-pill.emerald { background: rgba(16, 185, 129, 0.10); border-color: rgba(16, 185, 129, 0.28); }
.hero-sub-pill.active-ruby { border-color: var(--ruby); box-shadow: 0 0 0 2px rgba(225, 29, 72, 0.16); }
.hero-sub-pill.active-emerald { border-color: var(--emerald); box-shadow: 0 0 0 2px rgba(16, 185, 129, 0.16); }

.hero-sub-lbl {
  font-size: 12px;
  font-weight: 700;
  color: var(--muted);
  white-space: nowrap;
}

.hero-sub-val {
  font-size: 15px;
  font-weight: 800;
  white-space: nowrap;
  font-variant-numeric: tabular-nums;
}

.hero-net-row {
  display: flex;
  align-items: baseline;
  justify-content: space-between;
  gap: 12px;
  padding: 2px 2px 0;
}

.hero-net-amt {
  font-size: 28px;
  font-weight: 800;
  letter-spacing: -0.025em;
  line-height: 1.15;
  font-variant-numeric: tabular-nums;
}

/* Single tonal 3-action bar inside Customer Detail */
.tonal-action-bar {
  display: grid;
  grid-template-columns: repeat(3, minmax(0, 1fr));
  gap: 8px;
}

.tonal-btn {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  gap: 6px;
  min-height: 42px;
  padding: 8px 10px;
  border-radius: 14px;
  border: 1px solid var(--outline-variant);
  background: var(--surface-sub);
  color: var(--text);
  font-family: inherit;
  font-size: 12.5px;
  font-weight: 700;
  text-decoration: none;
  cursor: pointer;
  white-space: nowrap;
  transition: transform 0.14s ease, filter 0.14s ease;
}

.tonal-btn:active { transform: scale(0.95); }
.tonal-btn.emerald { background: rgba(16, 185, 129, 0.14); border-color: rgba(16, 185, 129, 0.36); color: var(--emerald-deep); }
html.dark .tonal-btn.emerald { color: #34d399; }
.tonal-btn.gold { background: rgba(217, 119, 6, 0.14); border-color: rgba(217, 119, 6, 0.36); color: #b45309; }
html.dark .tonal-btn.gold { color: #fbbf24; }
.tonal-btn.cyan { background: rgba(2, 132, 199, 0.14); border-color: rgba(2, 132, 199, 0.36); color: var(--cyan); }
.tonal-btn.disabled { opacity: 0.48; pointer-events: none; }

.inline-hint-box {
  padding: 10px 12px;
  border-radius: 14px;
  font-size: 12.5px;
  font-weight: 600;
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 10px;
  border: 1px solid transparent;
}
.inline-hint-box.amber { background: rgba(217, 119, 6, 0.13); border-color: rgba(217, 119, 6, 0.42); color: #92400e; }
html.dark .inline-hint-box.amber { color: #fde68a; }
.inline-hint-box.emerald { background: rgba(16, 185, 129, 0.13); border-color: rgba(16, 185, 129, 0.42); color: #065f46; }
html.dark .inline-hint-box.emerald { color: #6ee7b7; }
.inline-hint-box.cyan { background: rgba(2, 132, 199, 0.11); border-color: rgba(2, 132, 199, 0.35); color: #0369a1; }
html.dark .inline-hint-box.cyan { color: #7dd3fc; }

/* Desktop Master-Detail & Settings Grid classes */
.desktop-kpi-row {
  display: grid;
  grid-template-columns: repeat(3, minmax(0, 1fr));
  gap: 12px;
}

.desktop-kpi-card {
  border-radius: 18px;
  padding: 13px 16px;
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
  cursor: pointer;
}

.desktop-kpi-card.active-filter {
  border-width: 1.5px;
  box-shadow: 0 0 0 2px rgba(2, 132, 199, 0.18);
}

.desktop-split {
  display: grid;
  grid-template-columns: 380px minmax(0, 1fr);
  gap: 20px;
  align-items: start;
}

.desktop-list-pane {
  display: flex;
  flex-direction: column;
  gap: 11px;
  position: sticky;
  top: 20px;
  max-height: calc(100vh - 150px);
  overflow-y: auto;
  padding-right: 4px;
}

.desktop-detail-pane {
  min-width: 0;
}

.history-wrap-desktop {
  max-width: 920px;
  margin: 0 auto;
}

.settings-grid {
  display: flex;
  flex-direction: column;
  gap: 13px;
}

.action-circle {
  width: 44px;
  height: 44px;
  border-radius: 50%;
  border: 1px solid transparent;
  display: inline-grid;
  place-items: center;
  cursor: pointer;
  text-decoration: none;
  transition: transform 0.15s cubic-bezier(0.34, 1.56, 0.64, 1);
}

.action-circle:active { transform: scale(0.90); }
.action-circle.call { background: rgba(16, 185, 129, 0.18); color: var(--emerald); }
.action-circle.call.disabled { background: var(--chip-bg); color: var(--muted); opacity: 0.5; pointer-events: none; }
.action-circle.sms { background: rgba(217, 119, 6, 0.18); color: var(--gold); }
.action-circle.debit { background: rgba(225, 29, 72, 0.18); border-color: rgba(225, 29, 72, 0.50); color: var(--ruby); }
.action-circle.credit { background: rgba(16, 185, 129, 0.18); border-color: rgba(16, 185, 129, 0.50); color: var(--emerald); }
.action-circle.share-cyan { background: rgba(2, 132, 199, 0.18); border-color: rgba(2, 132, 199, 0.50); color: var(--cyan); }
.action-circle.del-ruby { background: rgba(225, 29, 72, 0.16); border-color: rgba(225, 29, 72, 0.45); color: var(--ruby); }
.action-circle.back-muted { background: var(--surface-variant); color: var(--text); }

/* Detail Mini Stat Boxes */
.detail-stats {
  display: grid;
  grid-template-columns: repeat(3, 1fr);
  gap: 8px;
}

.mini-stat-box {
  border-radius: 14px;
  padding: 9px 8px;
  text-align: center;
  border: 1px solid transparent;
}

.mini-stat-box.ruby { background: rgba(225, 29, 72, 0.14); border-color: rgba(225, 29, 72, 0.45); }
.mini-stat-box.emerald { background: rgba(16, 185, 129, 0.14); border-color: rgba(16, 185, 129, 0.45); }
.mini-stat-box.cyan { background: rgba(2, 132, 199, 0.14); border-color: rgba(2, 132, 199, 0.45); }

.mini-stat-lbl {
  font-size: 12px;
  color: var(--muted);
  white-space: nowrap;
  overflow: hidden;
  text-overflow: ellipsis;
}

.mini-stat-val {
  font-size: 15.5px;
  font-weight: 800;
  margin-top: 2px;
}

/* Android TransactionItemGlassCard */
.tx-glass-card {
  position: relative;
  overflow: hidden;
  padding: 0;
  border-radius: 20px;
}

.tx-flex {
  display: flex;
  align-items: stretch;
}

.tx-stripe {
  width: 4px;
  flex-shrink: 0;
}

.tx-stripe.debit { background: #e11d48; }
.tx-stripe.credit { background: #10b981; }

.tx-body {
  flex: 1;
  min-width: 0;
  padding: 14px;
  display: flex;
  flex-direction: column;
  gap: 8px;
}

.tx-icon-circle {
  width: 40px;
  height: 40px;
  border-radius: 50%;
  display: grid;
  place-items: center;
  flex-shrink: 0;
}

.tx-icon-circle.debit {
  background: rgba(225, 29, 72, 0.22);
  border: 1px solid #e11d48;
  color: var(--ruby);
}

.tx-icon-circle.credit {
  background: rgba(16, 185, 129, 0.22);
  border: 1px solid #10b981;
  color: var(--emerald);
}

.tx-amt {
  font-size: 18px;
  font-weight: 800;
  letter-spacing: -0.02em;
}

.tx-run-bar {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 8px;
  padding: 6px 10px;
  border-radius: 10px;
  background: var(--surface-sub);
  font-size: 12.5px;
}

.cat-chip-pill {
  display: inline-block;
  padding: 4px 9px;
  border-radius: 10px;
  background: var(--chip-bg);
  color: var(--text);
  font-size: 12px;
  font-weight: 600;
}

.tx-icon-act {
  width: 34px;
  height: 34px;
  border-radius: 50%;
  border: none;
  background: transparent;
  display: grid;
  place-items: center;
  cursor: pointer;
  transition: background 0.14s ease, transform 0.14s ease;
}

.tx-icon-act:hover { background: var(--chip-bg); }
.tx-icon-act:active { transform: scale(0.90); }

/* Segmented controls */
.seg {
  display: grid;
  grid-template-columns: 1fr 1fr;
  gap: 6px;
  padding: 4px;
  border-radius: 16px;
  background: var(--surface-sub);
  border: 1px solid var(--outline-variant);
}

.seg-btn {
  min-height: 42px;
  border: none;
  border-radius: 12px;
  background: transparent;
  color: var(--text-2);
  font-family: inherit;
  font-weight: 700;
  font-size: 13.5px;
  cursor: pointer;
  transition: all 0.15s ease;
}

.seg-btn.active-neutral { background: var(--surface); color: var(--text); box-shadow: 0 2px 6px rgba(15,23,42,0.08); }
.seg-btn.debit-active { background: #e11d48; color: #fff; }
.seg-btn.credit-active { background: #10b981; color: #fff; }

.tag-list { display: flex; flex-wrap: wrap; gap: 6px; }
.tag-pill {
  display: inline-flex;
  align-items: center;
  gap: 5px;
  padding: 5px 11px;
  border-radius: 999px;
  background: var(--chip-bg);
  border: 1px solid var(--chip-border);
  font-size: 12.5px;
  font-weight: 600;
}

.tag-del {
  border: none;
  background: transparent;
  color: var(--muted);
  cursor: pointer;
  padding: 0;
  display: inline-flex;
}

.row { display: flex; align-items: center; gap: 10px; }
.row-between { display: flex; align-items: center; justify-content: space-between; gap: 10px; }
.wrap { flex-wrap: wrap; }
.stack { display: flex; flex-direction: column; gap: 13px; }
.stack-sm { display: flex; flex-direction: column; gap: 9px; }
.mt-8 { margin-top: 8px; }
.mt-12 { margin-top: 12px; }
.w-full { width: 100%; }
.grid-2 { display: grid; grid-template-columns: repeat(2, 1fr); gap: 10px; }
.grid-2-fixed { display: grid; grid-template-columns: repeat(2, 1fr); gap: 10px; }
.text-debit { color: var(--ruby); }
.text-credit { color: var(--emerald); }
.text-accent { color: var(--cyan); }
.text-gold { color: var(--gold); }
.muted { color: var(--muted); font-size: 13px; }

/* Welcome Screen */
.welcome-wrap {
  max-width: 440px;
  margin: 26px auto;
}

.welcome-hero {
  text-align: center;
  margin-bottom: 18px;
}

.welcome-logo {
  width: 64px;
  height: 64px;
  border-radius: 20px;
  margin: 0 auto 12px;
  display: grid;
  place-items: center;
  background: linear-gradient(135deg, rgba(225, 29, 72, 0.25), rgba(2, 132, 199, 0.25));
  border: 1.5px solid rgba(2, 132, 199, 0.65);
  color: #e11d48;
  font-size: 32px;
  font-weight: 800;
  box-shadow: 0 12px 26px -8px rgba(2, 132, 199, 0.35);
}

html.dark .welcome-logo { color: #fb7185; }

.divider-text {
  display: flex;
  align-items: center;
  gap: 10px;
  color: var(--muted);
  font-size: 11.5px;
  font-weight: 700;
  text-transform: uppercase;
  letter-spacing: 0.05em;
}

.divider-text::before, .divider-text::after {
  content: "";
  flex: 1;
  height: 1px;
  background: var(--outline-variant);
}

/* Android Floating Material 3 Expressive BottomLiquidNavigationBar */
.bottom-dock {
  position: fixed;
  left: 0;
  right: 0;
  bottom: 0;
  z-index: 40;
  padding: 8px 20px max(14px, env(safe-area-inset-bottom));
  pointer-events: none;
}

.bottom-dock-inner {
  max-width: 520px;
  margin: 0 auto;
  display: flex;
  align-items: center;
  gap: 12px;
  pointer-events: auto;
}

.dock-tabs {
  flex: 1;
  height: 60px;
  display: flex;
  align-items: center;
  gap: 6px;
  padding: 5px;
  border-radius: 999px;
  background: var(--dock-bg);
  border: 1px solid var(--dock-border);
  box-shadow: var(--shadow-dock);
}

.dock-tab {
  flex: 1;
  height: 100%;
  padding: 0 8px;
  border: none;
  border-radius: 999px;
  background: transparent;
  color: var(--dock-text);
  font-family: inherit;
  font-weight: 600;
  font-size: 14px;
  cursor: pointer;
  display: flex;
  align-items: center;
  justify-content: center;
  gap: 6px;
  white-space: nowrap;
  transition: all 0.2s cubic-bezier(0.34, 1.56, 0.64, 1);
}

.dock-tab.active {
  flex: 1.18;
  background: var(--dock-pill-bg);
  color: var(--dock-pill-text);
  font-weight: 700;
}

.fab-circle {
  width: 60px;
  height: 60px;
  border-radius: 50%;
  border: 1px solid var(--dock-border);
  background: var(--dock-bg);
  color: var(--dock-text);
  display: grid;
  place-items: center;
  box-shadow: var(--shadow-dock);
  cursor: pointer;
  flex-shrink: 0;
  transition: transform 0.16s cubic-bezier(0.34, 1.56, 0.64, 1);
}

.fab-circle:active { transform: scale(0.92); }

/* Detail Sticky Bottom Action Bar */
.detail-sticky-wrap {
  position: fixed;
  left: 0;
  right: 0;
  bottom: 0;
  z-index: 40;
  padding: 8px 16px max(12px, env(safe-area-inset-bottom));
  pointer-events: none;
}

.detail-sticky-card {
  max-width: 648px;
  margin: 0 auto;
  pointer-events: auto;
  padding: 12px;
  border-radius: 24px;
}

/* Modal / Bottom Sheet */
.modal-backdrop {
  position: fixed;
  inset: 0;
  z-index: 60;
  background: rgba(2, 6, 23, 0.58);
  backdrop-filter: blur(8px);
  display: flex;
  align-items: center;
  justify-content: center;
  padding: 16px;
}

.modal-box {
  width: 100%;
  max-width: 480px;
  max-height: 90vh;
  overflow-y: auto;
  background: var(--glass-bg);
  border: 1px solid rgba(2, 132, 199, 0.32);
  border-radius: 26px;
  padding: 20px;
  box-shadow: var(--shadow-lg);
  animation: sheetUp 0.22s cubic-bezier(0.22, 1, 0.36, 1) both;
}

html.dark .modal-box {
  border-color: rgba(56, 189, 248, 0.36);
}

.sheet-handle {
  display: none;
}

/* Android Status Toast Banner */
.toast {
  position: fixed;
  top: 14px;
  left: 50%;
  transform: translateX(-50%);
  z-index: 80;
  background: linear-gradient(135deg, #233044 0%, #1a2538 100%);
  color: #ffffff;
  border: 1px solid rgba(16, 185, 129, 0.55);
  padding: 10px 18px;
  border-radius: 50px;
  font-weight: 700;
  font-size: 13px;
  box-shadow: var(--shadow-lg);
  max-width: calc(100vw - 32px);
  display: inline-flex;
  align-items: center;
  gap: 8px;
}

/* Desktop / PC Workspace (>= 960px) */
@media (min-width: 960px) {
  .app-shell:not(.is-welcome) {
    flex-direction: row;
  }

  .app-shell:not(.is-welcome) .desktop-sidebar {
    display: flex;
    flex-direction: column;
    width: 252px;
    flex-shrink: 0;
    position: sticky;
    top: 0;
    height: 100vh;
    padding: 18px 14px;
    background: var(--bar-bg);
    backdrop-filter: blur(20px);
    -webkit-backdrop-filter: blur(20px);
    border-right: 1px solid var(--bar-line);
    gap: 14px;
    z-index: 30;
  }

  .app-shell:not(.is-welcome) .top-liquid-bar,
  .bottom-dock,
  #detailBottomBar {
    display: none !important;
  }

  .app-shell:not(.is-welcome) .main-wrap {
    max-width: 1260px;
    padding: 24px 28px 40px;
  }

  .side-nav {
    display: flex;
    flex-direction: column;
    gap: 5px;
    flex: 1;
  }

  .side-nav-btn {
    width: 100%;
    height: 44px;
    padding: 0 13px;
    border-radius: 14px;
    border: 1px solid transparent;
    background: transparent;
    color: var(--text-2);
    font-family: inherit;
    font-size: 14px;
    font-weight: 700;
    display: flex;
    align-items: center;
    gap: 10px;
    cursor: pointer;
    text-align: left;
    transition: background 0.14s ease, color 0.14s ease, border-color 0.14s ease;
  }

  .side-nav-btn:hover {
    background: var(--chip-bg);
    color: var(--text);
  }

  .side-nav-btn.active {
    background: var(--dock-pill-bg);
    color: var(--dock-pill-text);
    border-color: rgba(2, 132, 199, 0.25);
  }

  html.dark .side-nav-btn.active {
    border-color: rgba(56, 189, 248, 0.35);
  }

  .side-footer {
    border-top: 1px solid var(--bar-line);
    padding-top: 12px;
    display: flex;
    flex-direction: column;
    gap: 9px;
  }

  .side-user-chip {
    font-size: 12px;
    color: var(--muted);
    background: var(--surface-sub);
    border: 1px solid var(--outline-variant);
    border-radius: 12px;
    padding: 8px 10px;
    overflow: hidden;
    text-overflow: ellipsis;
    white-space: nowrap;
  }

  .settings-grid {
    display: grid;
    grid-template-columns: repeat(2, minmax(0, 1fr));
    gap: 16px;
    max-width: 980px;
    margin: 0 auto;
    align-items: start;
  }

  .desktop-detail-header-row {
    display: flex;
    align-items: center;
    justify-content: space-between;
    gap: 12px;
    flex-wrap: wrap;
  }

  .hide-on-desktop {
    display: none !important;
  }
}

@media (max-width: 959px) {
  .desktop-sidebar {
    display: none !important;
  }
  .hide-on-mobile {
    display: none !important;
  }
}

@media (max-width: 639px) {
  .modal-backdrop {
    align-items: flex-end;
    padding: 0;
  }
  .modal-box {
    max-width: 100%;
    border-radius: 28px 28px 0 0;
    padding: 12px 18px max(24px, env(safe-area-inset-bottom));
  }
  .sheet-handle {
    display: block;
    width: 42px;
    height: 4px;
    border-radius: 999px;
    background: var(--outline);
    margin: 0 auto 14px;
  }
  .grid-2 { grid-template-columns: 1fr; }
  .detail-hdr-main { gap: 8px; }
  .detail-hdr-actions { gap: 5px !important; }
  .detail-hdr-actions .action-circle { width: 38px; height: 38px; }
}
`;

export const WEB_HTML = String.raw`<!DOCTYPE html>
<html lang="bn">
<head>
  <meta charset="utf-8" />
  <meta name="viewport" content="width=device-width, initial-scale=1, viewport-fit=cover" />
  <meta name="theme-color" content="#0B2742" />
  <meta name="apple-mobile-web-app-capable" content="yes" />
  <meta name="apple-mobile-web-app-status-bar-style" content="black-translucent" />
  <meta name="apple-mobile-web-app-title" content="TK Pro" />
  <link rel="manifest" href="/manifest.webmanifest" />
  <link rel="icon" type="image/svg+xml" href="/icon.svg?v=8" />
  <link rel="apple-touch-icon" href="/icon.svg?v=8" />
  <link rel="preconnect" href="https://fonts.googleapis.com" />
  <link rel="preconnect" href="https://fonts.gstatic.com" crossorigin />
  <link href="https://fonts.googleapis.com/css2?family=Hind+Siliguri:wght@400;500;600;700&family=Plus+Jakarta+Sans:wght@500;600;700;800&display=swap" rel="stylesheet" />
  <title>TK Pro — Money & Ledger Tracker</title>
  <link rel="stylesheet" href="/styles.css" />
</head>
<body>
  <div class="app-shell" id="appShell">
    <aside class="desktop-sidebar" id="desktopSidebar"></aside>
    <div class="app-stage">
      <header class="top-liquid-bar" id="topBar">
        <div class="top-liquid-inner">
          <div class="brand-row" id="brandHomeBtn">
            <img src="/icon.svg?v=8" alt="TK Pro" class="brand-icon-img" />
            <div class="brand-title" id="topAppTitle">TK Pro</div>
          </div>
          <div class="top-actions">
            <button class="circle-btn settings-btn" id="btnTopSettings" title="Settings" aria-label="Settings"></button>
          </div>
        </div>
      </header>

      <main class="main-wrap" id="appRoot"></main>
    </div>
  </div>

  <div class="bottom-dock" id="bottomDock">
    <div class="bottom-dock-inner">
      <div class="dock-tabs" id="mobileTabs"></div>
      <button class="fab-circle" id="fabAddCustomer" aria-label="Add Customer"></button>
    </div>
  </div>

  <div id="detailBottomBar"></div>
  <div id="modalRoot"></div>
  <div id="toastRoot"></div>

  <script src="/app.js"></script>
</body>
</html>
`;

export const WEB_JS = String.raw`(function () {
  "use strict";

  var LS_STATE_KEY = "tkpro_web_state_v1";
  var LS_LOCAL_DATA_KEY = "tkpro_web_local_ledger_v1";
  var LS_CLOUD_CACHE_KEY = "tkpro_web_cloud_cache_v1";
  var BN_DIGITS = ["০", "১", "২", "৩", "৪", "৫", "৬", "৭", "৮", "৯"];
  var DEFAULT_METHODS = ["CASH", "BKASH", "NAGAD", "BANK"];
  var DEFAULT_BIZ_CATS_BN = ["বাকি", "পরিশোধ", "ফেরত", "ধার", "অগ্রিম", "পাইকারি", "বেতন", "পরিবহন"];
  var DEFAULT_BIZ_CATS_EN = ["Due", "Repayment", "Return", "Loan", "Advance", "Wholesale", "Salary", "Transport"];
  var DEFAULT_PERS_CATS_BN = ["ধার", "পরিশোধ", "ফেরত", "বাকি", "অগ্রিম", "খরচ", "ভাড়া / বিল", "অন্যান্য"];
  var DEFAULT_PERS_CATS_EN = ["Loan", "Repayment", "Return", "Due", "Advance", "Expense", "Rent / Bills", "Other"];
  var DEFAULT_CATEGORIES = DEFAULT_BIZ_CATS_EN.slice();
  var LS_SEEN_PENDING_KEY = "tkpro_seen_pending_v1";
  var AVATAR_COLORS = ["#0284c7", "#e11d48", "#10b981", "#d97706", "#7c3aed", "#2563eb"];

  var ICONS = {
    book: '<svg class="svg-ico" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"><path d="M4 19.5v-15A2.5 2.5 0 0 1 6.5 2H20v20H6.5a2.5 2.5 0 0 1 0-5H20"/></svg>',
    clock: '<svg class="svg-ico" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"><circle cx="12" cy="12" r="10"/><polyline points="12 6 12 12 16 14"/></svg>',
    settings: '<svg class="svg-ico" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"><circle cx="12" cy="12" r="3"/><path d="M19.4 15a1.65 1.65 0 0 0 .33 1.82l.06.06a2 2 0 1 1-2.83 2.83l-.06-.06a1.65 1.65 0 0 0-1.82-.33 1.65 1.65 0 0 0-1 1.51V21a2 2 0 1 1-4 0v-.09A1.65 1.65 0 0 0 9 19.4a1.65 1.65 0 0 0-1.82.33l-.06.06a2 2 0 1 1-2.83-2.83l.06-.06a1.65 1.65 0 0 0 .33-1.82 1.65 1.65 0 0 0-1.51-1H3a2 2 0 1 1 0-4h.09A1.65 1.65 0 0 0 4.6 9a1.65 1.65 0 0 0-.33-1.82l-.06-.06a2 2 0 1 1 2.83-2.83l.06.06a1.65 1.65 0 0 0 1.82.33H9a1.65 1.65 0 0 0 1-1.51V3a2 2 0 1 1 4 0v.09a1.65 1.65 0 0 0 1 1.51 1.65 1.65 0 0 0 1.82-.33l.06-.06a2 2 0 1 1 2.83 2.83l-.06.06a1.65 1.65 0 0 0-.33 1.82V9a1.65 1.65 0 0 0 1.51 1H21a2 2 0 1 1 0 4h-.09a1.65 1.65 0 0 0-1.51 1z"/></svg>',
    personAdd: '<svg class="svg-ico" style="width:22px;height:22px" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"><path d="M16 21v-2a4 4 0 0 0-4-4H5a4 4 0 0 0-4 4v2"/><circle cx="8.5" cy="7" r="4"/><line x1="20" y1="8" x2="20" y2="14"/><line x1="23" y1="11" x2="17" y2="11"/></svg>',
    storefront: '<svg class="svg-ico" style="width:22px;height:22px" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"><path d="M3 9l2-5h14l2 5"/><path d="M3 9a3 3 0 0 0 6 0 3 3 0 0 0 6 0 3 3 0 0 0 6 0"/><path d="M4 12v8h16v-8"/><path d="M9 20v-6h6v6"/></svg>',
    person: '<svg class="svg-ico" style="width:22px;height:22px" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"><path d="M20 21v-2a4 4 0 0 0-4-4H8a4 4 0 0 0-4 4v2"/><circle cx="12" cy="7" r="4"/></svg>',
    trendingUp: '<svg class="svg-ico" style="width:16px;height:16px" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.4" stroke-linecap="round" stroke-linejoin="round"><polyline points="23 6 13.5 15.5 8.5 10.5 1 18"/><polyline points="17 6 23 6 23 12"/></svg>',
    trendingDown: '<svg class="svg-ico" style="width:16px;height:16px" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.4" stroke-linecap="round" stroke-linejoin="round"><polyline points="23 18 13.5 8.5 8.5 13.5 1 6"/><polyline points="17 18 23 18 23 12"/></svg>',
    wallet: '<svg class="svg-ico" style="width:22px;height:22px" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"><path d="M19 7V4a1 1 0 0 0-1-1H5a2 2 0 0 0 0 4h15a1 1 0 0 1 1 1v4h-3a2 2 0 0 0 0 4h3a1 1 0 0 0 1-1v-2a1 1 0 0 0-1-1"/><path d="M3 5v14a2 2 0 0 0 2 2h15a1 1 0 0 0 1-1v-4"/></svg>',
    cloudOff: '<svg class="svg-ico" style="width:14px;height:14px" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"><path d="M22.61 16.95A5 5 0 0 0 18 10h-1.26a8 8 0 0 0-7.05-6M5 5a8 8 0 0 0 4 15h9a5 5 0 0 0 1.7-.3"/><line x1="1" y1="1" x2="23" y2="23"/></svg>',
    cloudCheck: '<svg class="svg-ico" style="width:14px;height:14px" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.2" stroke-linecap="round" stroke-linejoin="round"><path d="M18 10h-1.26A8 8 0 1 0 9 20h9a5 5 0 0 0 0-10z"/><polyline points="9 14 11 16 15 12"/></svg>',
    sync: '<svg class="svg-ico" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"><polyline points="23 4 23 10 17 10"/><polyline points="1 20 1 14 7 14"/><path d="M3.51 9a9 9 0 0 1 14.85-3.36L23 10M1 14l4.64 4.36A9 9 0 0 0 20.49 15"/></svg>',
    moon: '<svg class="svg-ico" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"><path d="M21 12.79A9 9 0 1 1 11.21 3 7 7 0 0 0 21 12.79z"/></svg>',
    sun: '<svg class="svg-ico" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"><circle cx="12" cy="12" r="5"/><line x1="12" y1="1" x2="12" y2="3"/><line x1="12" y1="21" x2="12" y2="23"/><line x1="4.22" y1="4.22" x2="5.64" y2="5.64"/><line x1="18.36" y1="18.36" x2="19.78" y2="19.78"/><line x1="1" y1="12" x2="3" y2="12"/><line x1="21" y1="12" x2="23" y2="12"/><line x1="4.22" y1="19.78" x2="5.64" y2="18.36"/><line x1="18.36" y1="5.64" x2="19.78" y2="4.22"/></svg>',
    search: '<svg class="svg-ico" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.2" stroke-linecap="round"><circle cx="11" cy="11" r="8"/><line x1="21" y1="21" x2="16.65" y2="16.65"/></svg>',
    x: '<svg class="svg-ico" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.2" stroke-linecap="round"><line x1="18" y1="6" x2="6" y2="18"/><line x1="6" y1="6" x2="18" y2="18"/></svg>',
    back: '<svg class="svg-ico" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.2" stroke-linecap="round" stroke-linejoin="round"><line x1="19" y1="12" x2="5" y2="12"/><polyline points="12 19 5 12 12 5"/></svg>',
    edit: '<svg class="svg-ico" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"><path d="M12 20h9"/><path d="M16.5 3.5a2.121 2.121 0 0 1 3 3L7 19l-4 1 1-4L16.5 3.5z"/></svg>',
    trash: '<svg class="svg-ico" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"><polyline points="3 6 5 6 21 6"/><path d="M19 6l-1 14a2 2 0 0 1-2 2H8a2 2 0 0 1-2-2L5 6"/><path d="M10 11v6"/><path d="M14 11v6"/><path d="M9 6V4a1 1 0 0 1 1-1h4a1 1 0 0 1 1 1v2"/></svg>',
    share: '<svg class="svg-ico" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"><circle cx="18" cy="5" r="3"/><circle cx="6" cy="12" r="3"/><circle cx="18" cy="19" r="3"/><line x1="8.59" y1="13.51" x2="15.42" y2="17.49"/><line x1="15.41" y1="6.51" x2="8.59" y2="10.49"/></svg>',
    phone: '<svg class="svg-ico" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"><path d="M22 16.92v3a2 2 0 0 1-2.18 2 19.79 19.79 0 0 1-8.63-3.07 19.5 19.5 0 0 1-6-6 19.79 19.79 0 0 1-3.07-8.67A2 2 0 0 1 4.11 2h3a2 2 0 0 1 2 1.72c.127.96.361 1.903.7 2.81a2 2 0 0 1-.45 2.11L8.09 9.91a16 16 0 0 0 6 6l1.27-1.27a2 2 0 0 1 2.11-.45c.907.339 1.85.573 2.81.7A2 2 0 0 1 22 16.92z"/></svg>',
    sms: '<svg class="svg-ico" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"><path d="M21 15a2 2 0 0 1-2 2H7l-4 4V5a2 2 0 0 1 2-2h14a2 2 0 0 1 2 2z"/></svg>',
    link: '<svg class="svg-ico" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"><path d="M10 13a5 5 0 0 0 7.54.54l3-3a5 5 0 0 0-7.07-7.07l-1.72 1.71"/><path d="M14 11a5 5 0 0 0-7.54-.54l-3 3a5 5 0 0 0 7.07 7.07l1.71-1.71"/></svg>',
    copy: '<svg class="svg-ico" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"><rect x="9" y="9" width="13" height="13" rx="2" ry="2"/><path d="M5 15H4a2 2 0 0 1-2-2V4a2 2 0 0 1 2-2h9a2 2 0 0 1 2 2v1"/></svg>',
    arrowUp: '<svg class="svg-ico" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.4" stroke-linecap="round" stroke-linejoin="round"><line x1="12" y1="19" x2="12" y2="5"/><polyline points="5 12 12 5 19 12"/></svg>',
    arrowDown: '<svg class="svg-ico" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.4" stroke-linecap="round" stroke-linejoin="round"><line x1="12" y1="5" x2="12" y2="19"/><polyline points="19 12 12 19 5 12"/></svg>',
    check: '<svg class="svg-ico" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.5" stroke-linecap="round" stroke-linejoin="round"><polyline points="20 6 9 17 4 12"/></svg>',
    ext: '<svg class="svg-ico" style="width:15px;height:15px" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"><path d="M18 13v6a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2V8a2 2 0 0 1 2-2h6"/><polyline points="15 3 21 3 21 9"/><line x1="10" y1="14" x2="21" y2="3"/></svg>'
  };

  var app = {
    mode: "WELCOME", // "WELCOME" | "LOCAL" | "CLOUD"
    sessionToken: "",
    user: null,
    googleWebClientId: "",
    language: "BN",
    darkTheme: false,
    currency: "৳",
    businessName: "",
    ownerPhone: "",
    accountType: "BUSINESS", // "BUSINESS" | "INDIVIDUAL"
    showCardQuickActions: false,
    paymentMethods: DEFAULT_METHODS.slice(),
    customCategories: DEFAULT_CATEGORIES.slice(),
    tab: "DASHBOARD", // "DASHBOARD" | "HISTORY" | "SETTINGS"
    selectedCustomerId: null,
    searchQuery: "",
    filter: "ALL", // "ALL" | "RECEIVABLE" | "PAYABLE" | "SUPPLIER" | "LINKED"
    historyQuery: "",
    historyTypeFilter: "ALL", // "ALL" | "DEBIT" | "CREDIT"
    customers: [],
    transactions: [],
    incomingRequests: [],
    lastPullAt: 0,
    isSyncing: false,
    isPullInFlight: false,
    syncFailed: false,
    lastCloudSig: "",
    lastRouteKey: "",
    lastSilentPullAt: 0,
    pollTimer: null,
    toastTimer: null
  };

  var isHandlingPopstate = false;
  var hasModalHistoryEntry = false;
  var ignoreNextPopstate = false;
  var lastExitBackAt = 0;

  function toBnDigits(str) {
    var out = "";
    var s = String(str);
    for (var i = 0; i < s.length; i++) {
      var ch = s[i];
      out += ch >= "0" && ch <= "9" ? BN_DIGITS[ch.charCodeAt(0) - 48] : ch;
    }
    return out;
  }

  function toAsciiDigits(str) {
    var out = "";
    var s = String(str || "");
    for (var i = 0; i < s.length; i++) {
      var code = s.charCodeAt(i);
      if (code >= 0x09e6 && code <= 0x09ef) {
        out += String.fromCharCode(48 + (code - 0x09e6));
      } else {
        out += s[i];
      }
    }
    return out;
  }

  function normalizePhone(raw) {
    var ascii = toAsciiDigits(raw || "").replace(/[^0-9]/g, "");
    if (!ascii) return "";
    if (ascii.indexOf("00") === 0) ascii = ascii.slice(2);
    if (ascii.indexOf("01") === 0 && ascii.length === 11) {
      return "880" + ascii.slice(1);
    }
    if (ascii.length === 10 && ascii[0] === "1" && ascii[1] >= "3" && ascii[1] <= "9") {
      return "880" + ascii;
    }
    if (ascii.indexOf("8801") === 0 && ascii.length === 13) {
      return ascii;
    }
    return ascii;
  }

  function formatPhoneDisplay(raw) {
    var s = String(raw || "").trim();
    if (!s) return "";
    var n = normalizePhone(s);
    if (/^8801\d{9}$/.test(n)) {
      return "+880 " + n.slice(3, 7) + "-" + n.slice(7);
    }
    return s;
  }

  function matchesPhoneSearch(storedPhone, rawQuery) {
    var storedRaw = toAsciiDigits(storedPhone || "").replace(/[^0-9]/g, "");
    if (!storedRaw) return false;
    var qDigits = toAsciiDigits(rawQuery || "").replace(/[^0-9]/g, "");
    if (qDigits.length < 3) return false;
    var storedNorm = normalizePhone(storedRaw);
    var qNorm = normalizePhone(qDigits);
    var storedLocal = storedNorm.indexOf("8801") === 0 && storedNorm.length === 13 ? "0" + storedNorm.slice(3) : storedRaw;
    var qLocal = qNorm.indexOf("8801") === 0 && qNorm.length === 13 ? "0" + qNorm.slice(3) : qDigits;
    return (
      storedRaw.indexOf(qDigits) !== -1 ||
      storedNorm.indexOf(qDigits) !== -1 ||
      (qNorm.length >= 3 && storedNorm.indexOf(qNorm) !== -1) ||
      storedLocal.indexOf(qDigits) !== -1 ||
      (qLocal.length >= 3 && storedLocal.indexOf(qLocal) !== -1)
    );
  }

  function isDesktopViewport() {
    return window.matchMedia && window.matchMedia("(min-width: 960px)").matches;
  }

  function findLocalCustomerByPhone(phoneRaw) {
    var norm = normalizePhone(phoneRaw);
    if (norm.length < 7) return null;
    for (var i = 0; i < app.customers.length; i++) {
      if (normalizePhone(app.customers[i].phone || "") === norm) return app.customers[i];
    }
    return null;
  }

  function toPaise(amount) {
    var num = Number(amount);
    if (!Number.isFinite(num)) return 0;
    return Math.round(num * 100);
  }

  function fromPaise(paise) {
    return Number((Number(paise || 0) / 100).toFixed(2));
  }

  function formatIndianNumber(amount) {
    var paise = Math.abs(toPaise(amount));
    var whole = Math.floor(paise / 100);
    var frac = paise % 100;
    var s = String(whole);
    var grouped = s;
    if (s.length > 3) {
      var last3 = s.slice(-3);
      var rem = s.slice(0, -3);
      var parts = [];
      while (rem.length > 2) {
        parts.unshift(rem.slice(-2));
        rem = rem.slice(0, -2);
      }
      if (rem.length > 0) parts.unshift(rem);
      grouped = parts.join(",") + "," + last3;
    }
    if (frac === 0) return grouped;
    var fracStr = String(frac).padStart(2, "0").replace(/0+$/, "");
    return grouped + "." + fracStr;
  }

  function formatAmount(amount, useBn) {
    var numStr = formatIndianNumber(amount);
    var digits = useBn ? toBnDigits(numStr) : numStr;
    return (app.currency || "৳") + " " + digits;
  }

  function formatDate(ts, useBn) {
    try {
      var d = new Date(Number(ts));
      var iso = d.toLocaleDateString(useBn ? "bn-BD" : "en-US", {
        day: "2-digit",
        month: "short",
        year: "numeric",
        hour: "2-digit",
        minute: "2-digit"
      });
      return useBn ? toBnDigits(iso) : iso;
    } catch (_) {
      return "";
    }
  }

  function toDateTimeLocalValue(ts) {
    var d = new Date(Number(ts || Date.now()));
    function p2(n) { return String(n).padStart(2, "0"); }
    return (
      d.getFullYear() + "-" + p2(d.getMonth() + 1) + "-" + p2(d.getDate()) +
      "T" + p2(d.getHours()) + ":" + p2(d.getMinutes())
    );
  }

  function esc(str) {
    return String(str == null ? "" : str)
      .replace(/&/g, "&amp;")
      .replace(/</g, "&lt;")
      .replace(/>/g, "&gt;")
      .replace(/"/g, "&quot;")
      .replace(/'/g, "&#39;");
  }

  function uuid() {
    if (window.crypto && crypto.randomUUID) return crypto.randomUUID();
    return "id_" + Date.now() + "_" + Math.random().toString(16).slice(2);
  }

  function isBn() {
    return String(app.language || "BN").toUpperCase() !== "EN";
  }

  function isBusinessMode() {
    return String(app.accountType || "BUSINESS").toUpperCase() !== "INDIVIDUAL";
  }

  function t(bn, en) {
    return isBn() ? bn : en;
  }

  function isUsingDefaultCategories(list) {
    if (!Array.isArray(list) || list.length === 0) return true;
    var sets = [DEFAULT_BIZ_CATS_BN, DEFAULT_BIZ_CATS_EN, DEFAULT_PERS_CATS_BN, DEFAULT_PERS_CATS_EN];
    for (var i = 0; i < sets.length; i++) {
      var ref = sets[i];
      if (ref.length === list.length && ref.every(function (v, idx) { return v === list[idx]; })) return true;
    }
    return false;
  }

  function getActiveDefaultCategories() {
    if (isBusinessMode()) return isBn() ? DEFAULT_BIZ_CATS_BN : DEFAULT_BIZ_CATS_EN;
    return isBn() ? DEFAULT_PERS_CATS_BN : DEFAULT_PERS_CATS_EN;
  }

  function localizeCategory(raw) {
    var trimmed = String(raw || "").trim();
    if (!trimmed) return "";
    var k = trimmed.toLowerCase();
    var bn = isBn();
    if (k === "ধার" || k === "ব্যক্তিগত ধার" || k === "loan" || k === "personal loan") return bn ? "ধার" : "Loan";
    if (k === "পরিশোধ" || k === "বকেয়া আদায়" || k === "বকেয়া আদায়" || k === "বাকি পরিশোধ" || k === "repayment" || k === "due payment") return bn ? "পরিশোধ" : "Repayment";
    if (k === "ফেরত" || k === "return" || k === "refund" || k === "return / refund") return bn ? "ফেরত" : "Return";
    if (k === "বাকি" || k === "বাকিতে বিক্রি" || k === "due" || k === "credit sale") return bn ? "বাকি" : "Due";
    if (k === "অগ্রিম" || k === "advance" || k === "cash advance") return bn ? "অগ্রিম" : "Advance";
    if (k === "খরচ" || k === "দৈনন্দিন খরচ" || k === "expense" || k === "daily expense") return bn ? "খরচ" : "Expense";
    if (k === "ভাড়া / বিল" || k === "ভাড়া / বিল" || k === "বাসা ভাড়া / বিল" || k === "বাসা ভাড়া / বিল" || k === "rent / bills" || k === "rent & bills") return bn ? "ভাড়া / বিল" : "Rent / Bills";
    if (k === "শেয়ার খরচ" || k === "শেয়ার খরচ" || k === "shared split") return bn ? "শেয়ার খরচ" : "Shared Split";
    if (k === "দোকানের হিসাব" || k === "shop purchase") return bn ? "দোকানের হিসাব" : "Shop Purchase";
    if (k === "পাইকারি" || k === "wholesale") return bn ? "পাইকারি" : "Wholesale";
    if (k === "বেতন" || k === "salary") return bn ? "বেতন" : "Salary";
    if (k === "পরিবহন" || k === "transport") return bn ? "পরিবহন" : "Transport";
    if (k === "অন্যান্য" || k === "other") return bn ? "অন্যান্য" : "Other";
    return trimmed;
  }

  function getMergedCategories() {
    var seen = {};
    var out = [];
    function pushUnique(item) {
      var loc = localizeCategory(item);
      if (!loc) return;
      var key = loc.toLowerCase();
      if (!seen[key]) {
        seen[key] = true;
        out.push(loc);
      }
    }
    getActiveDefaultCategories().forEach(pushUnique);
    (Array.isArray(app.customCategories) ? app.customCategories : []).forEach(pushUnique);
    return out;
  }

  function uiCopy() {
    var biz = isBusinessMode();
    return {
      appSubtitle: biz
        ? t("ডিজিটাল ব্যবসা ও বাকি খাতা", "Digital Business Ledger")
        : t("ব্যক্তিগত ও সবার লেনদেনের হিসাব", "Personal & Shared Money Tracker"),
      navHome: biz ? t("খাতা", "Ledger") : t("হিসাব", "Tracker"),
      addParty: biz ? t("নতুন পার্টি যোগ", "Add Party") : t("নতুন হিসাব যোগ", "Add Account"),
      partySingular: biz ? t("কাস্টমার", "Customer") : t("ব্যক্তি / বন্ধু", "Person"),
      partySecondary: biz ? t("সাপ্লায়ার / মহাজন", "Supplier") : t("দোকান / ব্যবসা", "Shop / Business"),
      partySecondaryShort: biz ? t("সাপ্লায়ার", "Supplier") : t("দোকান", "Shop"),
      filterAll: biz ? t("সব পার্টি", "All Parties") : t("সব হিসাব", "All"),
      filterRec: biz ? t("পাব", "Receivable") : t("পাব", "To Receive"),
      filterPay: biz ? t("দেব", "Payable") : t("দেব", "To Pay"),
      filterSec: biz ? t("সাপ্লায়ার", "Suppliers") : t("দোকান / ব্যবসা", "Shops"),
      debitVerb: biz ? t("বাকি দিলাম", "You Gave") : t("দিয়েছি", "You Gave"),
      creditVerb: biz ? t("জমা পেলাম", "You Got") : t("পেয়েছি", "You Got"),
      debitShort: biz ? t("বাকি", "Due") : t("দিয়েছি", "Gave"),
      creditShort: biz ? t("জমা", "Paid") : t("পেয়েছি", "Got"),
      remindBtn: biz ? t("তাগাদা", "Remind") : t("মেসেজ", "Message"),
      remindTitle: biz ? t("তাগাদা / রিমাইন্ডার", "Send Reminder") : t("হিসাবের মেসেজ", "Send Message"),
      partyPlaceholder: biz ? t("যেমন: রহিম স্টোর", "e.g. Rahim Store") : t("যেমন: রাফি আহমেদ", "e.g. Rafi Ahmed"),
      ownerNameLabel: biz ? t("ব্যবসা / দোকানের নাম", "Business / Shop Name") : t("আপনার নাম", "Your Name"),
      ownerNamePlaceholder: biz ? t("যেমন: করিম স্টোর", "e.g. Karim Store") : t("যেমন: রুমান", "e.g. Ruman"),
      selectParty: biz ? t("কাস্টমার / পার্টি নির্বাচন করুন *", "Select Party *") : t("ব্যক্তি বা প্রতিষ্ঠান নির্বাচন করুন *", "Select Person or Business *"),
      countUnit: function (n) {
        var val = isBn() ? toBnDigits(n) : n;
        return biz
          ? (isBn() ? val + " পার্টি" : val + " Parties")
          : (isBn() ? val + " হিসাব" : val + " Accounts");
      }
    };
  }

  function currentNavState(modalOpen) {
    return {
      tkpro: 1,
      mode: app.mode,
      tab: app.tab,
      selectedCustomerId: app.selectedCustomerId || null,
      modal: Boolean(modalOpen)
    };
  }

  function buildNavHash() {
    if (app.mode === "WELCOME") return "#welcome";
    if (!isDesktopViewport() && app.selectedCustomerId) return "#account";
    if (app.tab === "HISTORY") return "#history";
    if (app.tab === "SETTINGS") return "#settings";
    return "#dashboard";
  }

  function navigateApp(nextTab, nextCustomerId, push) {
    var targetTab = nextTab || app.tab || "DASHBOARD";
    var targetCust = nextCustomerId === undefined ? null : (nextCustomerId || null);
    var changed = (app.tab !== targetTab) || (app.selectedCustomerId !== targetCust);
    app.tab = targetTab;
    app.selectedCustomerId = targetCust;
    if (changed && !isHandlingPopstate && push !== false && window.history) {
      try {
        if (push === "replace" && history.replaceState) {
          history.replaceState(currentNavState(false), "", buildNavHash());
        } else if (history.pushState) {
          history.pushState(currentNavState(false), "", buildNavHash());
        }
      } catch (_) {}
    }
    render({ animate: changed });
  }

  function readSeenPendingIds() {
    try {
      var raw = localStorage.getItem(LS_SEEN_PENDING_KEY);
      var arr = raw ? JSON.parse(raw) : [];
      return Array.isArray(arr) ? arr : [];
    } catch (_) {
      return [];
    }
  }

  function markPendingIdSeen(txUuid) {
    if (!txUuid) return;
    try {
      var list = readSeenPendingIds();
      if (list.indexOf(txUuid) === -1) {
        list.push(txUuid);
        if (list.length > 200) list = list.slice(list.length - 200);
        localStorage.setItem(LS_SEEN_PENDING_KEY, JSON.stringify(list));
      }
    } catch (_) {}
  }

  function notifyIncomingPendingIfNew(pendingTxs, custById) {
    if (!pendingTxs || pendingTxs.length === 0) return;
    var seen = readSeenPendingIds();
    var unseen = [];
    pendingTxs.forEach(function (tx) {
      if (tx.uuid && seen.indexOf(tx.uuid) === -1) {
        unseen.push(tx);
        seen.push(tx.uuid);
      }
    });
    if (unseen.length === 0) return;
    try {
      if (seen.length > 200) seen = seen.slice(seen.length - 200);
      localStorage.setItem(LS_SEEN_PENDING_KEY, JSON.stringify(seen));
    } catch (_) {}
    var first = unseen[0];
    var c = custById[first.customerId];
    var who = (c && c.name) ? c.name : t("একটি হিসাব", "A connection");
    var title = unseen.length === 1
      ? (who + " " + formatAmount(first.amount, isBn()) + (isBn() ? " যোগ করেছেন" : " added"))
      : (isBn() ? toBnDigits(unseen.length) + " টি নতুন লেনদেন এসেছে" : unseen.length + " new incoming entries");
    showToast("🔔 " + title);
    if ("Notification" in window && Notification.permission === "granted") {
      try {
        new Notification(title, {
          body: t("হোম স্ক্রিন থেকে ১ ট্যাপে কনফার্ম করুন", "Confirm with 1 tap from Home"),
          icon: "/icon.svg?v=8",
          tag: "tkpro-pending-tx"
        });
      } catch (_) {}
    }
  }

  function computeCloudDataSignature() {
    var parts = [
      "C:" + app.customers.map(function (c) {
        return [c.id, c.name, c.phone, c.partyType, c.address, c.sharedLinkStatus, c.sharedViewToken, c.updatedAt].join("~");
      }).join("|"),
      "T:" + app.transactions.map(function (tx) {
        return [tx.id, tx.customerId, tx.type, tx.amount, tx.category, tx.paymentMethod, tx.note, tx.timestamp, tx.updatedAt, tx.syncStatus, tx.addedByRemote ? 1 : 0, tx.isDeleted ? 1 : 0].join("~");
      }).join("|"),
      "R:" + app.incomingRequests.map(function (r) {
        return [r.ledgerId, r.ownerDisplayName, r.ownerPhone].join("~");
      }).join("|")
    ];
    return parts.join("||");
  }

  function updateSyncChipsInPlace() {
    var desktopHtml = buildSyncStatusChipHtml(false);
    var compactHtml = buildSyncStatusChipHtml(true);
    document.querySelectorAll("[data-sync-slot]").forEach(function (el) {
      var mode = el.getAttribute("data-sync-slot");
      el.innerHTML = mode === "compact" ? compactHtml : desktopHtml;
      el.querySelectorAll("[data-sync-action]").forEach(function (btn) {
        btn.onclick = function () { triggerSync(); };
      });
    });
  }

  function hexAlpha(hex, a) {
    var clean = String(hex || "#0284c7").replace("#", "");
    if (clean.length !== 6) return "rgba(2,132,199," + a + ")";
    var r = parseInt(clean.slice(0, 2), 16);
    var g = parseInt(clean.slice(2, 4), 16);
    var b = parseInt(clean.slice(4, 6), 16);
    return "rgba(" + r + "," + g + "," + b + "," + a + ")";
  }

  function showToast(msg) {
    var root = document.getElementById("toastRoot");
    if (!root) return;
    root.innerHTML = '<div class="toast">' + esc(msg) + "</div>";
    clearTimeout(app.toastTimer);
    app.toastTimer = setTimeout(function () {
      root.innerHTML = "";
    }, 3200);
  }

  function saveShellState() {
    try {
      localStorage.setItem(
        LS_STATE_KEY,
        JSON.stringify({
          mode: app.mode,
          sessionToken: app.sessionToken,
          user: app.user,
          language: app.language,
          darkTheme: app.darkTheme,
          currency: app.currency,
          businessName: app.businessName,
          ownerPhone: app.ownerPhone,
          accountType: app.accountType,
          showCardQuickActions: Boolean(app.showCardQuickActions),
          paymentMethods: app.paymentMethods,
          customCategories: app.customCategories,
          lastPullAt: app.lastPullAt
        })
      );
    } catch (_) {}
  }

  function saveLocalLedger() {
    try {
      localStorage.setItem(
        LS_LOCAL_DATA_KEY,
        JSON.stringify({
          customers: app.customers,
          transactions: app.transactions
        })
      );
    } catch (_) {}
  }

  function saveCloudCache() {
    try {
      localStorage.setItem(
        LS_CLOUD_CACHE_KEY,
        JSON.stringify({
          customers: app.customers,
          transactions: app.transactions,
          incomingRequests: app.incomingRequests
        })
      );
    } catch (_) {}
  }

  function loadLocalLedger() {
    app.customers = [];
    app.transactions = [];
    app.incomingRequests = [];
    try {
      var rawData = localStorage.getItem(LS_LOCAL_DATA_KEY);
      if (rawData) {
        var d = JSON.parse(rawData);
        app.customers = Array.isArray(d.customers) ? d.customers : [];
        app.transactions = Array.isArray(d.transactions) ? d.transactions : [];
      }
    } catch (_) {}
  }

  function loadCloudCache() {
    app.customers = [];
    app.transactions = [];
    app.incomingRequests = [];
    try {
      var rawData = localStorage.getItem(LS_CLOUD_CACHE_KEY);
      if (rawData) {
        var d = JSON.parse(rawData);
        app.customers = Array.isArray(d.customers) ? d.customers : [];
        app.transactions = Array.isArray(d.transactions) ? d.transactions : [];
        app.incomingRequests = Array.isArray(d.incomingRequests) ? d.incomingRequests : [];
      }
    } catch (_) {}
  }

  function clearCloudSession() {
    stopCloudPolling();
    app.sessionToken = "";
    app.user = null;
    app.mode = "WELCOME";
    app.selectedCustomerId = null;
    app.customers = [];
    app.transactions = [];
    app.incomingRequests = [];
    app.lastPullAt = 0;
    app.syncFailed = false;
    try {
      localStorage.removeItem(LS_CLOUD_CACHE_KEY);
    } catch (_) {}
    saveShellState();
  }

  function loadPersisted() {
    try {
      var raw = localStorage.getItem(LS_STATE_KEY);
      if (raw) {
        var s = JSON.parse(raw);
        app.mode = s.mode || "WELCOME";
        app.sessionToken = s.sessionToken || "";
        app.user = s.user || null;
        app.language = s.language || "BN";
        app.darkTheme = Boolean(s.darkTheme);
        app.currency = s.currency || "৳";
        app.businessName = s.businessName || "";
        app.ownerPhone = s.ownerPhone || "";
        app.accountType = s.accountType || "BUSINESS";
        app.showCardQuickActions = Boolean(s.showCardQuickActions);
        if (Array.isArray(s.paymentMethods) && s.paymentMethods.length > 0) {
          app.paymentMethods = s.paymentMethods;
        }
        if (Array.isArray(s.customCategories) && s.customCategories.length > 0) {
          app.customCategories = s.customCategories;
        }
        app.lastPullAt = Number(s.lastPullAt || 0);
      }
    } catch (_) {}
    if (app.mode === "LOCAL") {
      loadLocalLedger();
    } else if (app.mode === "CLOUD") {
      loadCloudCache();
    }
  }

  function ensureCloudPolling() {
    if (app.pollTimer || app.mode !== "CLOUD" || !app.sessionToken) return;
    app.pollTimer = setInterval(function () {
      if (app.mode === "CLOUD" && app.sessionToken && document.visibilityState === "visible") {
        pullCloudSync(true);
      }
    }, 30000);
  }

  function stopCloudPolling() {
    if (app.pollTimer) {
      clearInterval(app.pollTimer);
      app.pollTimer = null;
    }
  }

  async function api(path, options) {
    var opts = options || {};
    var headers = Object.assign({ "Content-Type": "application/json" }, opts.headers || {});
    if (app.sessionToken) {
      headers["Authorization"] = "Bearer " + app.sessionToken;
    }
    var resp = await fetch(path, {
      method: opts.method || "GET",
      headers: headers,
      body: opts.body ? JSON.stringify(opts.body) : undefined
    });
    var data = await resp.json().catch(function () {
      return {};
    });
    if (!resp.ok) {
      var err = new Error(data.error || ("HTTP " + resp.status));
      err.status = resp.status;
      throw err;
    }
    return data;
  }

  function computeCustomerStats() {
    var map = {};
    app.customers.forEach(function (c) {
      map[c.id] = { customer: c, debitPaise: 0, creditPaise: 0, netPaise: 0, count: 0, lastTs: 0 };
    });
    app.transactions.forEach(function (tx) {
      if (tx.isDeleted) return;
      var slot = map[tx.customerId];
      if (!slot) return;
      var p = toPaise(tx.amount);
      if (tx.type === "DEBIT") slot.debitPaise += p;
      else slot.creditPaise += p;
      slot.count += 1;
      if (Number(tx.timestamp || 0) > slot.lastTs) slot.lastTs = Number(tx.timestamp || 0);
    });
    var list = Object.keys(map).map(function (k) {
      var item = map[k];
      item.netPaise = item.debitPaise - item.creditPaise;
      return item;
    });
    list.sort(function (a, b) {
      return (b.lastTs || b.customer.updatedAt || 0) - (a.lastTs || a.customer.updatedAt || 0);
    });
    return list;
  }

  function computeSummary(statsList) {
    var rec = 0;
    var pay = 0;
    statsList.forEach(function (s) {
      if (s.netPaise > 0) rec += s.netPaise;
      else if (s.netPaise < 0) pay += Math.abs(s.netPaise);
    });
    return {
      receivable: fromPaise(rec),
      payable: fromPaise(pay),
      net: fromPaise(rec - pay)
    };
  }

  function computeAllRunningBalances() {
    var byCustomer = {};
    app.transactions.forEach(function (tx) {
      if (tx.isDeleted) return;
      if (!byCustomer[tx.customerId]) byCustomer[tx.customerId] = [];
      byCustomer[tx.customerId].push(tx);
    });
    var runningMap = {};
    Object.keys(byCustomer).forEach(function (cid) {
      var chrono = byCustomer[cid].slice().sort(function (a, b) {
        return Number(a.timestamp || 0) - Number(b.timestamp || 0) || Number(a.updatedAt || 0) - Number(b.updatedAt || 0);
      });
      var runPaise = 0;
      chrono.forEach(function (tx) {
        var p = toPaise(tx.amount);
        runPaise += tx.type === "DEBIT" ? p : -p;
        runningMap[tx.id] = fromPaise(runPaise);
      });
    });
    return runningMap;
  }

  async function pullCloudSync(silent) {
    if (app.mode !== "CLOUD" || !app.sessionToken || app.isPullInFlight) return;
    app.isPullInFlight = true;
    var showSpinner = !silent || (app.customers.length === 0 && app.transactions.length === 0);
    var wasFailed = Boolean(app.syncFailed);
    var prevSig = app.lastCloudSig || computeCloudDataSignature();
    if (showSpinner) {
      app.isSyncing = true;
      app.syncFailed = false;
      updateSyncChipsInPlace();
    }
    try {
      var allLedgers = [];
      var allTxsById = {};
      var incomingRequests = [];
      var since = 0;
      var afterId = "";
      var serverTime = Date.now();

      for (var page = 0; page < 20; page++) {
        var qs = "/api/sync/pull?since=" + encodeURIComponent(String(since));
        if (afterId) qs += "&afterId=" + encodeURIComponent(afterId);
        var data = await api(qs);
        if (page === 0) {
          allLedgers = Array.isArray(data.ledgers) ? data.ledgers : [];
          incomingRequests = Array.isArray(data.incomingRequests) ? data.incomingRequests : [];
        }
        serverTime = Number(data.serverTime || serverTime);
        var batchTxs = Array.isArray(data.transactions) ? data.transactions : [];
        batchTxs.forEach(function (tx) {
          allTxsById[tx.id] = tx;
        });
        if (!data.hasMore) break;
        since = Number(data.nextSince || since);
        afterId = String(data.nextAfterId || "");
      }

      var nextIncoming = incomingRequests;
      var custByLedger = {};
      var nextCustomers = allLedgers
        .filter(function (l) {
          return l.isOwner || l.status !== "PENDING_ACCEPT";
        })
        .map(function (l) {
          var name = l.isOwner ? l.partyName : l.ownerDisplayName;
          var phone = l.isOwner ? l.partyPhone : l.ownerPhone;
          var obj = {
            id: l.ledgerId,
            uuid: l.isOwner ? l.ownerCustomerUuid : (l.partyCustomerUuid || l.ledgerId),
            isOwner: l.isOwner !== false,
            name: name || "Party",
            phone: phone || "",
            partyType: l.isOwner === false ? "CUSTOMER" : (l.partyType || "CUSTOMER"),
            address: l.isOwner === false ? "" : (l.partyAddress || ""),
            sharedLedgerId: l.ledgerId,
            sharedInviteCode: l.inviteCode,
            sharedViewToken: l.viewToken,
            sharedLinkStatus: l.status || "WEB_ONLY",
            updatedAt: Number(l.updatedAt || 0)
          };
          custByLedger[l.ledgerId] = obj;
          return obj;
        });

      var nextTransactions = Object.keys(allTxsById)
        .map(function (k) { return allTxsById[k]; })
        .filter(function (tx) {
          return !tx.isDeleted && Boolean(custByLedger[tx.ledgerId]);
        })
        .map(function (tx) {
          return {
            id: tx.id,
            uuid: tx.id,
            customerId: tx.ledgerId,
            type: tx.type,
            amount: Number(tx.amount || 0),
            category: tx.category || "",
            paymentMethod: tx.paymentMethod || "",
            note: tx.note || "",
            timestamp: Number(tx.timestamp || Date.now()),
            updatedAt: Number(tx.updatedAt || Date.now()),
            syncStatus: tx.confirmationStatus || "CONFIRMED",
            addedByRemote: Boolean(tx.addedByRemote)
          };
        });

      app.incomingRequests = nextIncoming;
      app.customers = nextCustomers;
      app.transactions = nextTransactions;
      app.lastPullAt = serverTime;
      app.lastSilentPullAt = Date.now();
      app.syncFailed = false;
      app.isSyncing = false;
      var nextSig = computeCloudDataSignature();
      var changed = nextSig !== prevSig;
      app.lastCloudSig = nextSig;

      saveShellState();
      saveCloudCache();
      ensureCloudPolling();

      var pendingRemote = app.transactions.filter(function (tx) {
        return !tx.isDeleted && tx.addedByRemote && tx.syncStatus === "PENDING";
      });
      notifyIncomingPendingIfNew(pendingRemote, custByLedger);

      if (!changed && !wasFailed && silent) {
        if (showSpinner) updateSyncChipsInPlace();
      } else {
        refreshCurrentViewInPlace();
      }
      if (!silent) showToast(t("ক্লাউড সিঙ্ক সম্পন্ন", "Cloud sync complete"));
    } catch (err) {
      app.isSyncing = false;
      app.syncFailed = true;
      if (err && err.status === 401) {
        clearCloudSession();
        render({ animate: false });
      } else if (wasFailed !== true || showSpinner) {
        updateSyncChipsInPlace();
      }
      if (!silent) showToast(err.message || t("সিঙ্ক ব্যর্থ হয়েছে", "Sync failed"));
    } finally {
      app.isPullInFlight = false;
    }
  }

  function buildSyncStatusChipHtml(compactOnly) {
    var isNetOffline = !navigator.onLine;
    var isOfflineState = app.mode === "LOCAL" || app.syncFailed || isNetOffline;
    if (app.mode === "CLOUD" && app.isSyncing) {
      return '<span class="status-pill syncing"><span class="mini-spinner"></span><span>' + esc(t("সিঙ্ক হচ্ছে...", "Syncing...")) + "</span></span>";
    }
    if (isOfflineState) {
      var lbl = app.mode === "LOCAL"
        ? t("অফলাইন", "Offline")
        : t("অফলাইন • রিট্রাই", "Offline • Retry");
      return '<button type="button" class="status-pill offline" data-sync-action="1">' + ICONS.cloudOff + "<span>" + esc(lbl) + "</span></button>";
    }
    if (app.mode === "CLOUD") {
      return '<button type="button" class="status-pill synced" data-sync-action="1">' + ICONS.cloudCheck + "<span>" + esc(compactOnly ? t("সিঙ্কড", "Synced") : t("ক্লাউড সিঙ্কড", "Cloud Synced")) + "</span></button>";
    }
    return "";
  }

  function applyThemeAndBars() {
    document.documentElement.classList.toggle("dark", Boolean(app.darkTheme));

    var shell = document.getElementById("appShell");
    if (shell) shell.classList.toggle("is-welcome", app.mode === "WELCOME");

    var currEl = document.getElementById("brandCurrency");
    if (currEl) currEl.textContent = app.currency || "৳";

    var titleEl = document.getElementById("topAppTitle");
    if (titleEl) {
      titleEl.textContent = isBusinessMode()
        ? t("TK Pro", "TK Pro")
        : t("TK Pro", "TK Pro");
    }

    var btnTopSettings = document.getElementById("btnTopSettings");
    var isSettingsActive = app.mode !== "WELCOME" && !app.selectedCustomerId && app.tab === "SETTINGS";
    if (btnTopSettings) {
      btnTopSettings.innerHTML = ICONS.settings;
      btnTopSettings.style.display = app.mode === "WELCOME" ? "none" : "inline-flex";
      btnTopSettings.className = "circle-btn settings-btn" + (isSettingsActive ? " active" : "");
    }

    var fab = document.getElementById("fabAddCustomer");
    if (fab) fab.innerHTML = ICONS.personAdd;

    var desktop = isDesktopViewport();
    var showDock = !desktop && app.mode !== "WELCOME" && !app.selectedCustomerId;
    var dock = document.getElementById("bottomDock");
    if (dock) dock.style.display = showDock ? "block" : "none";

    var detailBar = document.getElementById("detailBottomBar");
    if (detailBar && (desktop || !app.selectedCustomerId || app.mode === "WELCOME")) {
      detailBar.innerHTML = "";
    }

    // Desktop Sidebar
    var sidebar = document.getElementById("desktopSidebar");
    if (sidebar) {
      if (app.mode === "WELCOME") {
        sidebar.innerHTML = "";
      } else {
        var copy = uiCopy();
        var navItems = [
          { id: "DASHBOARD", label: copy.navHome, icon: ICONS.book },
          { id: "HISTORY", label: t("ইতিহাস", "History"), icon: ICONS.clock },
          { id: "SETTINGS", label: t("সেটিংস", "Settings"), icon: ICONS.settings }
        ];
        var userChipText = app.mode === "CLOUD"
          ? ((app.user && (app.user.businessName || app.user.displayName || app.user.email)) || t("ক্লাউড অ্যাকাউন্ট", "Cloud Account"))
          : t("অফলাইন ব্রাউজার মোড", "Offline Browser Mode");
        sidebar.innerHTML =
          '<div class="brand-row" id="sideBrandHome" style="padding:4px 6px">' +
          '  <img src="/icon.svg?v=8" alt="TK Pro" class="brand-icon-img" />' +
          '  <div style="min-width:0"><div class="brand-title" style="font-size:19px">TK Pro</div><div class="muted" style="font-size:11.5px;white-space:nowrap;overflow:hidden;text-overflow:ellipsis">' + esc(copy.appSubtitle) + "</div></div>" +
          "</div>" +
          '<button type="button" class="spring-btn spring-cyan w-full" id="sideAddParty">' + ICONS.personAdd + "<span>" + esc(copy.addParty) + "</span></button>" +
          '<nav class="side-nav">' +
          navItems.map(function (it) {
            return '<button type="button" class="side-nav-btn' + (app.tab === it.id ? " active" : "") + '" data-side-tab="' + it.id + '">' + it.icon + "<span>" + esc(it.label) + "</span></button>";
          }).join("") +
          "</nav>" +
          '<div style="display:flex;justify-content:flex-start" data-sync-slot="full">' + buildSyncStatusChipHtml(false) + "</div>" +
          '<div class="side-footer">' +
          '  <div class="grid-2-fixed" style="gap:8px">' +
          '    <button type="button" class="btn-ghost" id="sideBtnLang" style="min-height:38px;padding:6px 10px;font-size:12.5px">' + esc(isBn() ? "English" : "বাংলা") + "</button>" +
          '    <button type="button" class="btn-ghost" id="sideBtnTheme" style="min-height:38px;padding:6px 10px;font-size:12.5px">' + (app.darkTheme ? ICONS.sun : ICONS.moon) + "<span>" + esc(app.darkTheme ? t("লাইট", "Light") : t("ডার্ক", "Dark")) + "</span></button>" +
          "  </div>" +
          '  <div class="side-user-chip" title="' + esc(userChipText) + '">' + esc(userChipText) + "</div>" +
          "</div>";

        var sideHome = document.getElementById("sideBrandHome");
        if (sideHome) sideHome.onclick = function () { navigateApp("DASHBOARD", null); };
        var sideAdd = document.getElementById("sideAddParty");
        if (sideAdd) sideAdd.onclick = function () { openPartyModal(null); };
        var sideLang = document.getElementById("sideBtnLang");
        if (sideLang) sideLang.onclick = toggleLang;
        var sideTheme = document.getElementById("sideBtnTheme");
        if (sideTheme) sideTheme.onclick = toggleTheme;
        sidebar.querySelectorAll("[data-side-tab]").forEach(function (el) {
          el.onclick = function () {
            var nt = el.getAttribute("data-side-tab");
            navigateApp(nt, nt === "DASHBOARD" ? app.selectedCustomerId : null);
          };
        });
        sidebar.querySelectorAll("[data-sync-action]").forEach(function (el) {
          el.onclick = function () { triggerSync(); };
        });
      }
    }

    var mobileTabs = document.getElementById("mobileTabs");
    if (!mobileTabs || app.mode === "WELCOME") {
      if (mobileTabs) mobileTabs.innerHTML = "";
      return;
    }

    var tabs = [
      { id: "DASHBOARD", label: uiCopy().navHome, icon: ICONS.book },
      { id: "HISTORY", label: t("ইতিহাস", "History"), icon: ICONS.clock }
    ];
    mobileTabs.innerHTML = tabs
      .map(function (tb) {
        var active = app.tab === tb.id;
        return '<button class="dock-tab' + (active ? " active" : "") + '" data-tab="' + tb.id + '">' +
          (active ? tb.icon : "") + "<span>" + esc(tb.label) + "</span></button>";
      })
      .join("");

    mobileTabs.querySelectorAll("[data-tab]").forEach(function (el) {
      el.onclick = function () {
        navigateApp(el.getAttribute("data-tab"), null);
      };
    });
  }

  function renderWelcome(root, animCls) {
    var copy = uiCopy();
    root.innerHTML =
      '<div class="welcome-wrap' + (animCls || "") + '">' +
      '  <div class="row-between" style="margin-bottom:14px">' +
      '    <span class="muted" style="font-weight:700;font-size:12px">' + esc(t("TK Pro ওয়েব", "TK Pro Web")) + "</span>" +
      '    <div class="row" style="gap:6px">' +
      '      <button type="button" class="chip" id="welcomeLangBtn" style="min-height:34px;padding:4px 11px;font-size:12px">' + esc(isBn() ? "EN" : "বাংলা") + "</button>" +
      '      <button type="button" class="circle-btn" id="welcomeThemeBtn" style="width:34px;height:34px">' + (app.darkTheme ? ICONS.sun : ICONS.moon) + "</button>" +
      "    </div>" +
      "  </div>" +
      '  <div class="welcome-hero">' +
      '    <img src="/icon.svg?v=8" alt="TK Pro" class="welcome-logo-img" />' +
      '    <h1 style="margin:0;font-size:26px;font-weight:800;letter-spacing:-0.02em">TK Pro</h1>' +
      '    <p class="muted" style="margin:6px 0 0">' + esc(copy.appSubtitle) + "</p>" +
      "  </div>" +
      '  <div class="glass-card accent-cyan stack">' +
      '    <div class="seg">' +
      '      <button type="button" class="seg-btn ' + (!isBusinessMode() ? "active-neutral" : "") + '" id="wModeInd">' + esc(t("ব্যক্তিগত", "Personal")) + "</button>" +
      '      <button type="button" class="seg-btn ' + (isBusinessMode() ? "active-neutral" : "") + '" id="wModeBiz">' + esc(t("ব্যবসা", "Business")) + "</button>" +
      "    </div>" +
      (app.googleWebClientId
        ? '    <div>' +
          '      <label class="field-label">' + esc(t("আপনার মোবাইল / WhatsApp নম্বর (ঐচ্ছিক)", "Your Mobile / WhatsApp Number (for 2-Way Sync)")) + "</label>" +
          '      <input class="input" id="welcomePhoneInput" type="tel" value="' + esc(app.ownerPhone || "") + '" placeholder="017XXXXXXXX" />' +
          '      <div class="muted mt-8" style="font-size:11.5px">' + esc(t("নম্বর দিলে অন্যরা আপনাকে ফোন নম্বর দিয়ে খুঁজে ২-ওয়ে সিঙ্ক করতে পারবে।", "Adding your number lets others find & sync with you by phone.")) + "</div>" +
          "    </div>" +
          '    <div id="googleWebSignInBox" style="display:flex;justify-content:center;min-height:44px"></div>' +
          '    <div class="divider-text">' + esc(t("অথবা", "or")) + "</div>"
        : "") +
      '    <div>' +
      '      <label class="field-label">' + esc(t("Android থেকে পাওয়া ৬-অক্ষরের কোড", "6-Char Web Login Code from Android")) + "</label>" +
      '      <div class="row">' +
      '        <input class="input" id="webCodeInput" maxlength="8" placeholder="A7K9M2" style="text-transform:uppercase;font-weight:800;letter-spacing:2px;text-align:center" />' +
      '        <button class="spring-btn spring-cyan compact" id="btnWebCodeLogin" style="flex-shrink:0">' + esc(t("যুক্ত হোন", "Connect")) + "</button>" +
      "      </div>" +
      '      <div class="muted mt-8" style="font-size:12px">' + esc(t("Android অ্যাপ → সেটিংস → ২-ওয়ে পার্টি সিঙ্ক → ওয়েব লগইন কোড", "Android Settings → 2-Way Sync → Web Login Code")) + "</div>" +
      "    </div>" +
      '    <div class="divider-text">' + esc(t("দ্রুত শুরু", "Quick Start")) + "</div>" +
      '    <button class="btn-ghost w-full" id="btnUseOffline">' + esc(t("অ্যাকাউন্ট ছাড়াই অফলাইনে ব্যবহার করুন", "Use Offline in Browser (No Account)")) + "</button>" +
      "  </div>" +
      "</div>";

    var wlBtn = document.getElementById("welcomeLangBtn");
    if (wlBtn) wlBtn.onclick = toggleLang;
    var wtBtn = document.getElementById("welcomeThemeBtn");
    if (wtBtn) wtBtn.onclick = toggleTheme;
    var wInd = document.getElementById("wModeInd");
    if (wInd) wInd.onclick = function () {
      app.accountType = "INDIVIDUAL";
      if (isUsingDefaultCategories(app.customCategories)) app.customCategories = getActiveDefaultCategories().slice();
      saveShellState();
      render({ animate: false });
    };
    var wBiz = document.getElementById("wModeBiz");
    if (wBiz) wBiz.onclick = function () {
      app.accountType = "BUSINESS";
      if (isUsingDefaultCategories(app.customCategories)) app.customCategories = getActiveDefaultCategories().slice();
      saveShellState();
      render({ animate: false });
    };

    var btnWebLogin = document.getElementById("btnWebCodeLogin");
    var codeInput = document.getElementById("webCodeInput");
    async function submitWebCode() {
      var code = (codeInput.value || "").trim().toUpperCase();
      if (code.length < 4) {
        showToast(t("সঠিক ৬-অক্ষরের কোড লিখুন", "Enter the 6-character code"));
        return;
      }
      btnWebLogin.disabled = true;
      try {
        var res = await api("/api/auth/web-login", { method: "POST", body: { code: code } });
        app.mode = "CLOUD";
        app.sessionToken = res.sessionToken;
        app.user = res.user;
        app.businessName = res.user.businessName || "";
        app.ownerPhone = res.user.phone || "";
        app.currency = res.user.currencySymbol || "৳";
        loadCloudCache();
        saveShellState();
        ensureCloudPolling();
        await pullCloudSync(true);
        showToast(t("অ্যাকাউন্ট যুক্ত হয়েছে", "Connected to TK Pro account"));
        maybePromptMissingPhone();
      } catch (err) {
        btnWebLogin.disabled = false;
        showToast(err.message || "Login failed");
      }
    }
    if (btnWebLogin) btnWebLogin.onclick = submitWebCode;
    if (codeInput) {
      codeInput.onkeydown = function (e) {
        if (e.key === "Enter") { e.preventDefault(); submitWebCode(); }
      };
    }

    var btnOffline = document.getElementById("btnUseOffline");
    if (btnOffline) {
      btnOffline.onclick = function () {
        stopCloudPolling();
        app.mode = "LOCAL";
        loadLocalLedger();
        saveShellState();
        render();
      };
    }

    if (app.googleWebClientId) {
      initGoogleButton("googleWebSignInBox");
    }
  }

  function initGoogleButton(containerId) {
    var box = document.getElementById(containerId);
    if (!box || !app.googleWebClientId) return;
    function renderGsi() {
      if (!window.google || !window.google.accounts || !window.google.accounts.id) return;
      var btnWidth = Math.min(300, Math.max(220, (window.innerWidth || 360) - 72));
      window.google.accounts.id.initialize({
        client_id: app.googleWebClientId,
        callback: async function (response) {
          try {
            var phoneEl = document.getElementById("welcomePhoneInput");
            var welcomePhone = phoneEl ? (phoneEl.value || "").trim() : "";
            var res = await api("/api/auth/google-id", {
              method: "POST",
              body: { idToken: response.credential, phone: welcomePhone }
            });
            app.mode = "CLOUD";
            app.sessionToken = res.sessionToken;
            app.user = res.user;
            app.businessName = res.user.businessName || "";
            app.ownerPhone = res.user.phone || "";
            app.currency = res.user.currencySymbol || "৳";
            loadCloudCache();
            saveShellState();
            ensureCloudPolling();
            await pullCloudSync(true);
            showToast(t("Google লগইন সম্পন্ন", "Signed in with Google"));
            maybePromptMissingPhone();
          } catch (err) {
            showToast(err.message || "Google sign-in failed");
          }
        }
      });
      window.google.accounts.id.renderButton(box, {
        theme: app.darkTheme ? "filled_black" : "outline",
        size: "large",
        shape: "pill",
        width: btnWidth
      });
    }
    if (window.google && window.google.accounts) {
      renderGsi();
    } else if (!document.getElementById("gsiScript")) {
      var s = document.createElement("script");
      s.id = "gsiScript";
      s.src = "https://accounts.google.com/gsi/client";
      s.async = true;
      s.onload = renderGsi;
      document.head.appendChild(s);
    }
  }

  function openPhoneOnboardingModal() {
    var copy = uiCopy();
    openModal(
      '<div class="stack">' +
      '  <div class="row-between"><h3 style="margin:0;font-size:18px;font-weight:800">' + esc(t("আপনার মোবাইল নম্বর যোগ করুন", "Add Your Phone Number")) + '</h3><button class="circle-btn" id="mClose">' + ICONS.x + "</button></div>" +
      '  <p class="muted" style="margin:0;font-size:13.5px">' + esc(t("মোবাইল নম্বর যুক্ত করলে অন্যরা আপনাকে নম্বর দিয়ে খুঁজে ২-ওয়ে হিসাব সিঙ্ক করতে পারবে।", "Adding your number lets other TK Pro users find you by phone and sync 2-way.")) + "</p>" +
      '  <div><label class="field-label">' + esc(t("মোবাইল / WhatsApp নম্বর *", "Mobile / WhatsApp Number *")) + '</label><input class="input" id="onbPhone" type="tel" value="' + esc(app.ownerPhone || "") + '" placeholder="017XXXXXXXX" /></div>' +
      '  <div><label class="field-label">' + esc(copy.ownerNameLabel) + '</label><input class="input" id="onbBiz" value="' + esc(app.businessName || (app.user && app.user.displayName) || "") + '" placeholder="' + esc(copy.ownerNamePlaceholder) + '" /></div>' +
      '  <button type="button" class="spring-btn spring-emerald w-full" id="onbSave">' + esc(t("সেভ ও সিঙ্ক করুন", "Save & Sync")) + "</button>" +
      '  <button type="button" class="btn-ghost w-full" id="onbSkip">' + esc(t("আপাতত এড়িয়ে যান", "Skip for now")) + "</button>" +
      "</div>",
      function () {
        function skip() {
          try { sessionStorage.setItem("tkpro_skip_phone_prompt", "1"); } catch (_) {}
          closeModal();
        }
        document.getElementById("mClose").onclick = skip;
        document.getElementById("onbSkip").onclick = skip;
        var phEl = document.getElementById("onbPhone");
        if (phEl) phEl.focus();
        document.getElementById("onbSave").onclick = async function () {
          var saveBtn = document.getElementById("onbSave");
          var ph = (phEl.value || "").trim();
          var biz = (document.getElementById("onbBiz").value || "").trim();
          if (normalizePhone(ph).length < 10) {
            showToast(t("সঠিক মোবাইল নম্বর দিন", "Enter a valid mobile number"));
            return;
          }
          saveBtn.disabled = true;
          try {
            var res = await api("/api/profile", {
              method: "POST",
              body: { phone: ph, businessName: biz, currencySymbol: app.currency || "৳" }
            });
            app.ownerPhone = (res.user && res.user.phone) || normalizePhone(ph);
            app.businessName = (res.user && res.user.businessName) || biz;
            if (app.user) {
              app.user.phone = app.ownerPhone;
              app.user.businessName = app.businessName;
            }
            saveShellState();
            closeModal();
            await pullCloudSync(true);
            showToast(t("নম্বর সংরক্ষিত ও সিঙ্ক হয়েছে", "Phone number saved & synced"));
          } catch (err) {
            saveBtn.disabled = false;
            showToast(err.message || "Failed");
          }
        };
      }
    );
  }

  function maybePromptMissingPhone() {
    var skipped = false;
    try { skipped = sessionStorage.getItem("tkpro_skip_phone_prompt") === "1"; } catch (_) {}
    if (app.mode === "CLOUD" && app.sessionToken && !app.ownerPhone && !skipped) {
      openPhoneOnboardingModal();
    }
  }

  function openModal(html, onBind) {
    var root = document.getElementById("modalRoot");
    if (!root) return;
    var wasOpen = Boolean(root.innerHTML && root.innerHTML.trim());
    root.innerHTML =
      '<div class="modal-backdrop" id="modalBackdrop"><div class="modal-box"><div class="sheet-handle"></div>' + html + "</div></div>";
    document.getElementById("modalBackdrop").onclick = function (e) {
      if (e.target && e.target.id === "modalBackdrop") closeModal();
    };
    if (!wasOpen && !hasModalHistoryEntry && window.history && history.pushState) {
      try {
        history.pushState(currentNavState(true), "", window.location.hash || buildNavHash());
        hasModalHistoryEntry = true;
      } catch (_) {}
    }
    if (onBind) onBind();
  }

  function closeModal(fromPopstate) {
    var isPop = fromPopstate === true;
    var root = document.getElementById("modalRoot");
    var hadDom = Boolean(root && root.innerHTML && root.innerHTML.trim());
    if (root) root.innerHTML = "";
    if (!isPop && hasModalHistoryEntry) {
      hasModalHistoryEntry = false;
      ignoreNextPopstate = true;
      try { history.back(); } catch (_) { ignoreNextPopstate = false; }
    } else if (isPop && hadDom) {
      hasModalHistoryEntry = false;
    }
  }

  function closeModalForNav() {
    var root = document.getElementById("modalRoot");
    if (root) root.innerHTML = "";
    hasModalHistoryEntry = false;
  }

  function openConfirmModal(title, message, dangerLabel, onConfirm) {
    openModal(
      '<div class="stack">' +
      '  <div class="row-between"><h3 style="margin:0;font-size:18px;font-weight:800">' + esc(title) + '</h3><button class="circle-btn" id="mClose">' + ICONS.x + "</button></div>" +
      '  <p class="muted" style="margin:0;font-size:14px">' + esc(message) + "</p>" +
      '  <div class="grid-2-fixed" style="margin-top:6px">' +
      '    <button class="btn-ghost" id="mConfirmCancel">' + esc(t("বাতিল", "Cancel")) + "</button>" +
      '    <button class="spring-btn spring-ruby" id="mConfirmOk">' + esc(dangerLabel || t("নিশ্চিত করুন", "Confirm")) + "</button>" +
      "  </div>" +
      "</div>",
      function () {
        document.getElementById("mClose").onclick = closeModal;
        document.getElementById("mConfirmCancel").onclick = closeModal;
        document.getElementById("mConfirmOk").onclick = async function () {
          var okBtn = document.getElementById("mConfirmOk");
          okBtn.disabled = true;
          try {
            await onConfirm();
            closeModal();
          } finally {
            okBtn.disabled = false;
          }
        };
      }
    );
  }

  function openPartyModal(editCust, prefillPhone, prefillName) {
    var copy = uiCopy();
    var pType = editCust && editCust.partyType ? editCust.partyType : "CUSTOMER";
    var initPhone = editCust ? (editCust.phone || "") : (prefillPhone || "");
    var initName = editCust ? editCust.name : (prefillName || "");
    var lookupTimer = null;
    var lookupSeq = 0;
    var matchedCloudUser = null;
    var blockedDuplicateId = null;

    openModal(
      '<div class="row-between"><h3 style="margin:0;font-size:18px;font-weight:800">' + esc(editCust ? t("তথ্য সম্পাদনা", "Edit Account") : copy.addParty) + '</h3><button class="circle-btn" id="mClose">' + ICONS.x + "</button></div>" +
      '<div class="stack mt-12">' +
      '  <div class="seg">' +
      '    <button type="button" class="seg-btn ' + (pType !== "SUPPLIER" ? "active-neutral" : "") + '" id="mRoleCust">' + esc(copy.partySingular) + "</button>" +
      '    <button type="button" class="seg-btn ' + (pType === "SUPPLIER" ? "active-neutral" : "") + '" id="mRoleSupp">' + esc(copy.partySecondary) + "</button>" +
      "  </div>" +
      '  <div><label class="field-label">' + esc(t("ফোন / WhatsApp নম্বর", "Phone / WhatsApp")) + '</label><input class="input" id="mCustPhone" type="tel" value="' + esc(initPhone) + '" placeholder="017XXXXXXXX" /></div>' +
      '  <div id="mPhoneStatus"></div>' +
      '  <div><label class="field-label">' + esc(t("নাম *", "Name *")) + '</label><input class="input" id="mCustName" value="' + esc(initName) + '" placeholder="' + esc(copy.partyPlaceholder) + '" /></div>' +
      '  <div><label class="field-label">' + esc(t("ঠিকানা / নোট", "Address / Note")) + '</label><input class="input" id="mCustAddr" value="' + esc(editCust ? (editCust.address || "") : "") + '" placeholder="' + esc(t("ঐচ্ছিক", "Optional")) + '" /></div>' +
      (editCust ? "" :
        '  <div class="grid-2">' +
        '    <div><label class="field-label">' + esc(isBusinessMode() ? t("শুরুতে বাকি (পাব)", "Opening Due") : t("শুরুতে পাব (দিয়েছি)", "Opening To Receive")) + '</label><input class="input num" id="mOpenDebit" type="number" step="0.01" min="0" placeholder="0" /></div>' +
        '    <div><label class="field-label">' + esc(isBusinessMode() ? t("শুরুতে জমা (দেব)", "Opening Advance") : t("শুরুতে দেব (পেয়েছি)", "Opening To Pay")) + '</label><input class="input num" id="mOpenCredit" type="number" step="0.01" min="0" placeholder="0" /></div>' +
        "  </div>") +
      '  <button class="spring-btn spring-cyan w-full" id="mSaveCust">' + esc(editCust ? t("আপডেট করুন", "Update") : t("সংরক্ষণ করুন", "Save")) + "</button>" +
      "</div>",
      function () {
        document.getElementById("mClose").onclick = closeModal;
        var nameInput = document.getElementById("mCustName");
        var phoneInput = document.getElementById("mCustPhone");
        var statusEl = document.getElementById("mPhoneStatus");
        var saveBtn = document.getElementById("mSaveCust");
        if (initPhone && !initName && nameInput) nameInput.focus();
        else if (phoneInput) phoneInput.focus();

        function checkPhoneState() {
          if (editCust || !statusEl) return;
          clearTimeout(lookupTimer);
          matchedCloudUser = null;
          blockedDuplicateId = null;
          saveBtn.disabled = false;
          var rawVal = (phoneInput.value || "").trim();
          var norm = normalizePhone(rawVal);
          if (norm.length < 7) {
            statusEl.innerHTML = "";
            return;
          }
          var localDup = findLocalCustomerByPhone(rawVal);
          if (localDup) {
            blockedDuplicateId = localDup.id;
            saveBtn.disabled = true;
            statusEl.innerHTML =
              '<div class="inline-hint-box amber">' +
              '  <span>' + esc(t("আগে থেকেই খাতায় আছে: ", "Already in your ledger: ") + localDup.name) + "</span>" +
              '  <button type="button" class="spring-btn spring-gold compact" id="mOpenExistingDup">' + esc(t("খুলুন", "Open Existing")) + "</button>" +
              "</div>";
            var openBtn = document.getElementById("mOpenExistingDup");
            if (openBtn) {
              openBtn.onclick = function () {
                closeModalForNav();
                navigateApp("DASHBOARD", localDup.id, "replace");
              };
            }
            return;
          }
          if (app.mode === "CLOUD" && norm.length >= 10) {
            var seq = ++lookupSeq;
            statusEl.innerHTML = '<div class="inline-hint-box cyan"><span class="row" style="gap:8px"><span class="mini-spinner"></span><span>' + esc(t("TK Pro-তে খোঁজা হচ্ছে...", "Checking TK Pro...")) + "</span></span></div>";
            lookupTimer = setTimeout(async function () {
              try {
                var r = await api("/api/users/lookup", { method: "POST", body: { phone: rawVal } });
                if (seq !== lookupSeq || !document.getElementById("mPhoneStatus")) return;
                if (r.isSelf) {
                  statusEl.innerHTML = '<div class="inline-hint-box cyan"><span>' + esc(t("এটি আপনার নিজের TK Pro নম্বর", "This is your own TK Pro number")) + "</span></div>";
                } else if (r.alreadyLinkedLedgerId) {
                  blockedDuplicateId = r.alreadyLinkedLedgerId;
                  saveBtn.disabled = true;
                  statusEl.innerHTML =
                    '<div class="inline-hint-box amber">' +
                    '  <span>' + esc(t("ক্লাউডে আগে থেকেই যুক্ত আছে", "Already connected in cloud")) + "</span>" +
                    '  <button type="button" class="spring-btn spring-gold compact" id="mOpenCloudDup">' + esc(t("খুলুন", "Open Existing")) + "</button>" +
                    "</div>";
                  var oc = document.getElementById("mOpenCloudDup");
                  if (oc) {
                    oc.onclick = async function () {
                      closeModalForNav();
                      await pullCloudSync(true);
                      navigateApp("DASHBOARD", r.alreadyLinkedLedgerId, "replace");
                    };
                  }
                } else if (r.exists) {
                  matchedCloudUser = r;
                  var foundName = r.businessName || r.displayName || "";
                  if (foundName && !nameInput.value.trim()) nameInput.value = foundName;
                  statusEl.innerHTML =
                    '<div class="inline-hint-box emerald" style="flex-direction:column;align-items:flex-start;gap:6px">' +
                    '  <div>' + esc(t("✓ TK Pro-তে পাওয়া গেছে: ", "✓ Found on TK Pro: ") + foundName) + "</div>" +
                    '  <label class="row" style="gap:7px;font-size:12px;cursor:pointer;margin:0"><input type="checkbox" id="mSendLinkChk" checked /><span>' + esc(t("২-ওয়ে সিঙ্ক রিকোয়েস্ট পাঠান", "Send 2-Way Sync Request")) + "</span></label>" +
                    "</div>";
                } else {
                  statusEl.innerHTML = "";
                }
              } catch (_) {
                if (seq === lookupSeq && statusEl) statusEl.innerHTML = "";
              }
            }, 400);
          } else {
            statusEl.innerHTML = "";
          }
        }

        if (phoneInput && !editCust) {
          phoneInput.oninput = checkPhoneState;
          if (initPhone) checkPhoneState();
        }

        document.getElementById("mRoleCust").onclick = function () {
          pType = "CUSTOMER";
          document.getElementById("mRoleCust").className = "seg-btn active-neutral";
          document.getElementById("mRoleSupp").className = "seg-btn";
        };
        document.getElementById("mRoleSupp").onclick = function () {
          pType = "SUPPLIER";
          document.getElementById("mRoleSupp").className = "seg-btn active-neutral";
          document.getElementById("mRoleCust").className = "seg-btn";
        };
        saveBtn.onclick = async function () {
          if (blockedDuplicateId) {
            closeModalForNav();
            navigateApp("DASHBOARD", blockedDuplicateId, "replace");
            return;
          }
          var name = (nameInput.value || "").trim();
          var phone = (phoneInput.value || "").trim();
          var addr = (document.getElementById("mCustAddr").value || "").trim();
          if (!name) {
            showToast(t("নাম লিখুন", "Name is required"));
            return;
          }
          if (!editCust) {
            var dupLocal = findLocalCustomerByPhone(phone);
            if (dupLocal) {
              closeModalForNav();
              navigateApp("DASHBOARD", dupLocal.id, "replace");
              showToast(t("এই নম্বরের হিসাব আগে থেকেই আছে — পুরোনো হিসাব খোলা হলো", "Account already exists — opened existing ledger"));
              return;
            }
          }
          saveBtn.disabled = true;
          if (editCust) {
            if (app.mode === "CLOUD") {
              try {
                await api("/api/ledgers/" + encodeURIComponent(editCust.id), {
                  method: "PATCH",
                  body: { partyName: name, partyPhone: phone, partyType: pType, partyAddress: addr }
                });
                closeModal();
                await pullCloudSync(true);
                showToast(t("তথ্য আপডেট হয়েছে", "Party updated"));
              } catch (err) {
                saveBtn.disabled = false;
                showToast(err.message || "Update failed");
              }
            } else {
              editCust.name = name;
              editCust.phone = phone;
              editCust.partyType = pType;
              editCust.address = addr;
              editCust.updatedAt = Date.now();
              saveLocalLedger();
              closeModal();
              render();
              showToast(t("তথ্য আপডেট হয়েছে", "Party updated"));
            }
            return;
          }

          var openD = Number(toAsciiDigits((document.getElementById("mOpenDebit") || {}).value || "0"));
          var openC = Number(toAsciiDigits((document.getElementById("mOpenCredit") || {}).value || "0"));
          var sendChk = document.getElementById("mSendLinkChk");
          var sendLinkRequest = Boolean(sendChk ? sendChk.checked : false);
          if (app.mode === "CLOUD") {
            try {
              var res = await api("/api/ledgers/create", {
                method: "POST",
                body: {
                  partyName: name,
                  partyPhone: phone,
                  partyType: pType,
                  partyAddress: addr,
                  openingDebit: openD > 0 ? openD : 0,
                  openingCredit: openC > 0 ? openC : 0,
                  sendLinkRequest: sendLinkRequest
                }
              });
              closeModalForNav();
              await pullCloudSync(true);
              if (res.ledger && res.ledger.ledgerId) {
                navigateApp("DASHBOARD", res.ledger.ledgerId, "replace");
              }
              if (res.alreadyExists) {
                showToast(t("এই নম্বরের হিসাব আগে থেকেই আছে — পুরোনো হিসাব খোলা হলো", "Account already exists — opened existing ledger"));
              } else if (sendLinkRequest && res.partyRegistered) {
                showToast(t("হিসাব যুক্ত ও ২-ওয়ে রিকোয়েস্ট পাঠানো হয়েছে", "Party added & 2-Way request sent"));
              } else {
                showToast(t("হিসাব যুক্ত হয়েছে", "Party added"));
              }
            } catch (err) {
              saveBtn.disabled = false;
              showToast(err.message || "Failed");
            }
          } else {
            var cid = uuid();
            var now = Date.now();
            app.customers.unshift({
              id: cid,
              uuid: cid,
              isOwner: true,
              name: name,
              phone: phone,
              partyType: pType,
              address: addr,
              sharedLinkStatus: "LOCAL",
              updatedAt: now
            });
            if (openD > 0) {
              var tid1 = uuid();
              app.transactions.unshift({
                id: tid1,
                uuid: tid1,
                customerId: cid,
                type: "DEBIT",
                amount: Number(openD.toFixed(2)),
                category: t("প্রারম্ভিক জের", "Opening Balance"),
                paymentMethod: "CASH",
                note: "",
                timestamp: now,
                updatedAt: now,
                syncStatus: "LOCAL"
              });
            }
            if (openC > 0) {
              var tid2 = uuid();
              app.transactions.unshift({
                id: tid2,
                uuid: tid2,
                customerId: cid,
                type: "CREDIT",
                amount: Number(openC.toFixed(2)),
                category: t("প্রারম্ভিক জের", "Opening Balance"),
                paymentMethod: "CASH",
                note: "",
                timestamp: now + 1,
                updatedAt: now + 1,
                syncStatus: "LOCAL"
              });
            }
            saveLocalLedger();
            closeModal();
            showToast(t("হিসাব যুক্ত হয়েছে", "Party added"));
            render();
          }
        };
      }
    );
  }

  function openTxModal(customer, preType, editTx) {
    if (!customer && (!app.customers || app.customers.length === 0)) {
      openPartyModal(null);
      return;
    }
    var copy = uiCopy();
    var biz = isBusinessMode();
    var type = editTx ? editTx.type : (preType || "DEBIT");
    var method = editTx && editTx.paymentMethod ? editTx.paymentMethod : (app.paymentMethods[0] || "CASH");
    var methodLabels = { CASH: t("নগদ", "Cash"), BKASH: t("বিকাশ", "bKash"), NAGAD: t("নগদ অ্যাপ", "Nagad"), BANK: t("ব্যাংক", "Bank") };
    var initialCat = editTx ? localizeCategory(editTx.category || "") : "";
    var initDt = toDateTimeLocalValue(editTx ? editTx.timestamp : Date.now());
    var pickerHtml = customer
      ? ""
      : '<div><label class="field-label">' + esc(copy.selectParty) + '</label><select class="select" id="mTxCustomer">' +
        app.customers.map(function (c) {
          return '<option value="' + esc(c.id) + '">' + esc(c.name) + (c.phone ? " (" + esc(c.phone) + ")" : "") + "</option>";
        }).join("") + "</select></div>";

    var txCategories = getMergedCategories();

    openModal(
      '<div class="row-between"><h3 style="margin:0;font-size:18px;font-weight:800">' +
      esc(editTx ? t("লেনদেন সম্পাদনা", "Edit Entry") : (customer ? customer.name : (type === "DEBIT" ? copy.debitVerb : copy.creditVerb))) +
      '</h3><button class="circle-btn" id="mClose">' + ICONS.x + "</button></div>" +
      '<div class="stack mt-12">' +
      pickerHtml +
      '  <div class="seg">' +
      '    <button type="button" class="seg-btn ' + (type === "DEBIT" ? "debit-active" : "") + '" id="mTypeDebit">' + esc(copy.debitVerb + " (+)") + "</button>" +
      '    <button type="button" class="seg-btn ' + (type === "CREDIT" ? "credit-active" : "") + '" id="mTypeCredit">' + esc(copy.creditVerb + " (-)") + "</button>" +
      "  </div>" +
      '  <div>' +
      '    <label class="field-label">' + esc(t("পরিমাণ (" + (app.currency || "৳") + ")", "Amount (" + (app.currency || "৳") + ")")) + "</label>" +
      '    <input class="input amount-input" id="mTxAmt" type="number" step="0.01" min="0.01" placeholder="0" value="' + (editTx ? esc(editTx.amount) : "") + '" />' +
      '    <div class="chips mt-8">' +
      [100, 500, 1000, 5000].map(function (v) {
        return '<button type="button" class="chip" data-quick-amt="' + v + '">+' + esc(isBn() ? toBnDigits(v) : v) + "</button>";
      }).join("") +
      "    </div>" +
      "  </div>" +
      '  <div>' +
      '    <label class="field-label">' + esc(t("মাধ্যম", "Payment Method")) + "</label>" +
      '    <div class="chips">' +
      app.paymentMethods.map(function (m) {
        return '<button type="button" class="chip ' + (method === m ? "active" : "") + '" data-method="' + esc(m) + '">' + esc(methodLabels[m] || m) + "</button>";
      }).join("") +
      "    </div>" +
      "  </div>" +
      '  <div>' +
      '    <label class="field-label">' + esc(t("খাত (ঐচ্ছিক)", "Category (Optional)")) + '</label><input class="input" id="mTxCat" placeholder="' + esc(t("যেমন: ধার, পরিশোধ, ফেরত", "e.g. Loan, Repayment, Return")) + '" value="' + esc(initialCat) + '" />' +
      '    <div class="chips mt-8">' +
      txCategories.map(function (cat) {
        var catAct = initialCat && initialCat.toLowerCase() === cat.toLowerCase();
        return '<button type="button" class="chip' + (catAct ? " active" : "") + '" data-cat-pick="' + esc(cat) + '">' + esc(cat) + "</button>";
      }).join("") +
      "    </div>" +
      "  </div>" +
      '  <div class="grid-2">' +
      '    <div><label class="field-label">' + esc(t("তারিখ ও সময়", "Date & Time")) + '</label><input class="input" id="mTxDate" type="datetime-local" value="' + esc(initDt) + '" /></div>' +
      '    <div><label class="field-label">' + esc(t("নোট / বিবরণ", "Note")) + '</label><input class="input" id="mTxNote" placeholder="' + esc(t("ঐচ্ছিক", "Optional")) + '" value="' + esc(editTx ? editTx.note : "") + '" /></div>' +
      "  </div>" +
      '  <button class="spring-btn ' + (type === "DEBIT" ? "spring-ruby" : "spring-emerald") + ' w-full" id="mSaveTx">' + esc(t("সংরক্ষণ করুন", "Save Entry")) + "</button>" +
      "</div>",
      function () {
        document.getElementById("mClose").onclick = closeModal;
        var amtInput = document.getElementById("mTxAmt");
        var catInput = document.getElementById("mTxCat");
        if (amtInput) amtInput.focus();
        function syncCatChipActive() {
          var cur = String(catInput.value || "").trim().toLowerCase();
          document.querySelectorAll("[data-cat-pick]").forEach(function (b) {
            var val = String(b.getAttribute("data-cat-pick") || "").trim().toLowerCase();
            b.className = "chip" + (cur && cur === val ? " active" : "");
          });
        }
        catInput.oninput = syncCatChipActive;
        function syncTypeUi() {
          document.getElementById("mTypeDebit").className = "seg-btn " + (type === "DEBIT" ? "debit-active" : "");
          document.getElementById("mTypeCredit").className = "seg-btn " + (type === "CREDIT" ? "credit-active" : "");
          document.getElementById("mSaveTx").className = "spring-btn " + (type === "DEBIT" ? "spring-ruby" : "spring-emerald") + " w-full";
        }
        document.getElementById("mTypeDebit").onclick = function () { type = "DEBIT"; syncTypeUi(); };
        document.getElementById("mTypeCredit").onclick = function () { type = "CREDIT"; syncTypeUi(); };
        document.querySelectorAll("[data-quick-amt]").forEach(function (el) {
          el.onclick = function () {
            var cur = Number(toAsciiDigits(amtInput.value || "0")) || 0;
            amtInput.value = String(cur + Number(el.getAttribute("data-quick-amt")));
          };
        });
        document.querySelectorAll("[data-method]").forEach(function (el) {
          el.onclick = function () {
            method = el.getAttribute("data-method");
            document.querySelectorAll("[data-method]").forEach(function (b) {
              b.className = "chip " + (b.getAttribute("data-method") === method ? "active" : "");
            });
          };
        });
        document.querySelectorAll("[data-cat-pick]").forEach(function (el) {
          el.onclick = function () {
            var picked = el.getAttribute("data-cat-pick");
            var cur = String(catInput.value || "").trim();
            catInput.value = cur.toLowerCase() === picked.toLowerCase() ? "" : picked;
            syncCatChipActive();
          };
        });
        document.getElementById("mSaveTx").onclick = async function () {
          var saveBtn = document.getElementById("mSaveTx");
          var targetCustomer = customer;
          if (!targetCustomer) {
            var sel = document.getElementById("mTxCustomer");
            var cid = sel ? sel.value : "";
            targetCustomer = app.customers.find(function (x) { return x.id === cid; });
          }
          if (!targetCustomer) {
            showToast(t("পার্টি নির্বাচন করুন", "Select a party"));
            return;
          }
          var rawAmt = toAsciiDigits(amtInput.value || "");
          var amt = Number(rawAmt);
          if (!Number.isFinite(amt) || amt <= 0) {
            showToast(t("সঠিক পরিমাণ লিখুন", "Enter a valid positive amount"));
            return;
          }
          var dtVal = (document.getElementById("mTxDate").value || "").trim();
          var parsedTs = dtVal ? new Date(dtVal).getTime() : NaN;
          var txTimestamp = (dtVal === initDt)
            ? (editTx ? editTx.timestamp : Date.now())
            : (Number.isFinite(parsedTs) && parsedTs > 0 ? parsedTs : (editTx ? editTx.timestamp : Date.now()));
          var cat = (catInput.value || "").trim();
          var note = (document.getElementById("mTxNote").value || "").trim();
          var now = Date.now();
          var txId = editTx ? editTx.uuid : uuid();
          var payload = {
            id: txId,
            type: type,
            amount: Number(amt.toFixed(2)),
            category: cat,
            paymentMethod: method,
            note: note,
            timestamp: txTimestamp,
            isDeleted: false
          };

          saveBtn.disabled = true;
          if (app.mode === "CLOUD") {
            try {
              await api("/api/ledgers/" + encodeURIComponent(targetCustomer.id) + "/transactions/push", {
                method: "POST",
                body: { transactions: [payload] }
              });
              closeModal();
              await pullCloudSync(true);
              showToast(t("লেনদেন সংরক্ষিত হয়েছে", "Entry saved"));
            } catch (err) {
              saveBtn.disabled = false;
              showToast(err.message || "Failed");
            }
          } else {
            if (editTx) {
              editTx.type = payload.type;
              editTx.amount = payload.amount;
              editTx.category = payload.category;
              editTx.paymentMethod = payload.paymentMethod;
              editTx.note = payload.note;
              editTx.timestamp = payload.timestamp;
              editTx.updatedAt = now;
            } else {
              app.transactions.unshift({
                id: txId,
                uuid: txId,
                customerId: targetCustomer.id,
                type: payload.type,
                amount: payload.amount,
                category: payload.category,
                paymentMethod: payload.paymentMethod,
                note: payload.note,
                timestamp: payload.timestamp,
                updatedAt: now,
                syncStatus: "LOCAL"
              });
            }
            targetCustomer.updatedAt = now;
            saveLocalLedger();
            closeModal();
            showToast(t("লেনদেন সংরক্ষিত হয়েছে", "Entry saved"));
            render();
          }
        };
      }
    );
  }

  function buildStatementMessage(item) {
    var bn = isBn();
    var biz = isBusinessMode();
    var c = item.customer;
    var net = fromPaise(item.netPaise);
    var shop = (app.businessName || "TK Pro").trim();
    var liveUrl = c.sharedViewToken ? (window.location.origin + "/s/" + c.sharedViewToken) : "";
    var lines = [];
    if (bn) {
      lines.push("*" + shop + (biz ? " — হিসাবের বিবরণী*" : " — আমাদের হিসাব*"));
      lines.push("────────────────────");
      lines.push("নাম: *" + c.name + "*");
      lines.push((biz ? "মোট বাকি: " : "মোট দিয়েছি: ") + formatAmount(fromPaise(item.debitPaise), true));
      lines.push((biz ? "মোট জমা: " : "মোট পেয়েছি: ") + formatAmount(fromPaise(item.creditPaise), true));
      if (item.netPaise > 0) lines.push((biz ? "বর্তমান মোট বকেয়া: *" : "বর্তমান পাওনা: *") + formatAmount(net, true) + "*");
      else if (item.netPaise < 0) lines.push((biz ? "বর্তমান অগ্রিম জমা: *" : "বর্তমান দেনা: *") + formatAmount(Math.abs(net), true) + "*");
      else lines.push("বর্তমান অবস্থা: *সম্পূর্ণ পরিশোধিত (" + app.currency + " ০)*");
      if (liveUrl) {
        lines.push("────────────────────");
        lines.push("লাইভ হিসাব দেখুন: " + liveUrl);
      }
      if (c.sharedInviteCode) lines.push("২-ওয়ে সিঙ্ক কোড: " + c.sharedInviteCode);
    } else {
      lines.push("*" + shop + (biz ? " — Account Statement*" : " — Shared Summary*"));
      lines.push("────────────────────");
      lines.push((biz ? "Party: *" : "Name: *") + c.name + "*");
      lines.push((biz ? "Total Due Added: " : "Total Gave / Lent: ") + formatAmount(fromPaise(item.debitPaise), false));
      lines.push((biz ? "Total Paid / Received: " : "Total Got / Received: ") + formatAmount(fromPaise(item.creditPaise), false));
      if (item.netPaise > 0) lines.push((biz ? "Current Total Due: *" : "Current To Receive: *") + formatAmount(net, false) + "*");
      else if (item.netPaise < 0) lines.push((biz ? "Current Advance Credit: *" : "Current To Pay: *") + formatAmount(Math.abs(net), false) + "*");
      else lines.push("Current Status: *Settled (" + app.currency + " 0)*");
      if (liveUrl) {
        lines.push("────────────────────");
        lines.push("Live statement: " + liveUrl);
      }
      if (c.sharedInviteCode) lines.push("2-Way Sync Code: " + c.sharedInviteCode);
    }
    return lines.join("\n");
  }

  function buildSingleTxMessage(customer, tx) {
    var bn = isBn();
    var biz = isBusinessMode();
    var shop = (app.businessName || "TK Pro").trim();
    var amt = formatAmount(tx.amount, bn);
    var dt = formatDate(tx.timestamp, bn);
    var liveUrl = customer.sharedViewToken ? (window.location.origin + "/s/" + customer.sharedViewToken) : "";
    var lines = bn
      ? [
          "*" + shop + (biz ? " — লেনদেনের রসিদ*" : " — লেনদেনের তথ্য*"),
          "নাম: *" + customer.name + "*",
          (tx.type === "DEBIT" ? (biz ? "বাকি যুক্ত: " : "দিয়েছি / পাওনা: ") : (biz ? "জমা গ্রহণ: " : "পেয়েছি / পরিশোধ: ")) + "*" + amt + "*",
          "তারিখ: " + dt + (tx.category ? " (" + tx.category + ")" : "")
        ]
      : [
          "*" + shop + (biz ? " — Transaction Receipt*" : " — Entry Summary*"),
          (biz ? "Party: *" : "Name: *") + customer.name + "*",
          (tx.type === "DEBIT" ? (biz ? "Due Added: " : "Gave / Lent: ") : (biz ? "Payment Received: " : "Got / Received: ")) + "*" + amt + "*",
          "Date: " + dt + (tx.category ? " (" + tx.category + ")" : "")
        ];
    if (tx.note) lines.push((bn ? "নোট: " : "Note: ") + tx.note);
    if (liveUrl) lines.push((bn ? "লাইভ হিসাব: " : "Live Statement: ") + liveUrl);
    return lines.join("\n");
  }

  function shareOnWhatsApp(phone, msg) {
    var digits = toAsciiDigits(phone).replace(/[^0-9]/g, "");
    if (digits.startsWith("01") && digits.length === 11) digits = "88" + digits;
    var url = digits.length >= 8
      ? "https://wa.me/" + digits + "?text=" + encodeURIComponent(msg)
      : "https://wa.me/?text=" + encodeURIComponent(msg);
    window.open(url, "_blank", "noopener");
  }

  function openReminderModal(item) {
    var bn = isBn();
    var biz = isBusinessMode();
    var copy = uiCopy();
    var c = item.customer;
    var shop = (app.businessName || "TK Pro").trim();
    var dueVal = formatAmount(Math.abs(fromPaise(item.netPaise)), bn);
    var tplType = item.netPaise < 0 ? "PAYMENT" : "DUE";

    function buildTpl(kind) {
      if (kind === "PAYMENT") {
        if (!biz) {
          return bn
            ? "আসসালামু আলাইকুম " + c.name + ", আমাদের হিসাব অনুযায়ী আমার কাছে আপনার " + dueVal + " রয়েছে। সুবিধামতো সমন্বয় করে নেব। — " + shop
            : "Hi " + c.name + ", quick note — I currently owe you " + dueVal + " in our shared tracker. Let me know anytime! — " + shop;
        }
        return bn
          ? "আসসালামু আলাইকুম " + c.name + ", আপনার বর্তমান অগ্রিম/পাওনা " + dueVal + " রয়েছে। প্রয়োজনে যোগাযোগ করুন। — " + shop
          : "Hello " + c.name + ", your current advance/credit balance is " + dueVal + ". Contact us anytime. — " + shop;
      }
      if (!biz) {
        return bn
          ? "আসসালামু আলাইকুম " + c.name + ", আমাদের হিসাব অনুযায়ী আপনার কাছে আমার " + dueVal + " পাওনা আছে। সুবিধামতো দিলে ভালো হয়। ধন্যবাদ! — " + shop
          : "Hi " + c.name + ", friendly note from our shared tracker — the balance you owe me is " + dueVal + ". No rush, whenever convenient! — " + shop;
      }
      return bn
        ? "আসসালামু আলাইকুম " + c.name + ", আপনার বর্তমান বকেয়া " + dueVal + "। অনুগ্রহ করে সুবিধামতো পরিশোধ করুন। ধন্যবাদ। — " + shop
        : "Hello " + c.name + ", a friendly reminder that your due balance is " + dueVal + ". Please clear at your convenience. — " + shop;
    }

    openModal(
      '<div class="row-between"><h3 style="margin:0;font-size:18px;font-weight:800">' + esc(copy.remindTitle) + '</h3><button class="circle-btn" id="mClose">' + ICONS.x + "</button></div>" +
      '<div class="stack mt-12">' +
      '  <div class="seg">' +
      '    <button type="button" class="seg-btn ' + (tplType === "DUE" ? "debit-active" : "") + '" id="mRemDue">' + esc(biz ? t("বাকি তাগাদা", "Due Reminder") : t("পাওনা মেসেজ", "Balance Note")) + "</button>" +
      '    <button type="button" class="seg-btn ' + (tplType === "PAYMENT" ? "credit-active" : "") + '" id="mRemPay">' + esc(biz ? t("জমা তথ্য", "Payment Note") : t("দেনা / জমা তথ্য", "Payment Info")) + "</button>" +
      "  </div>" +
      '  <textarea class="textarea" id="mRemText">' + esc(buildTpl(tplType)) + "</textarea>" +
      '  <div class="grid-2">' +
      '    <button class="spring-btn spring-emerald" id="mRemWa">' + ICONS.share + "<span>" + esc(t("WhatsApp পাঠান", "WhatsApp")) + "</span></button>" +
      '    <button class="spring-btn spring-gold" id="mRemSms">' + ICONS.sms + "<span>" + esc(t("SMS পাঠান", "Send SMS")) + "</span></button>" +
      "  </div>" +
      '  <button class="btn-ghost w-full" id="mRemCopy">' + ICONS.copy + "<span>" + esc(t("মেসেজ কপি করুন", "Copy Message")) + "</span></button>" +
      "</div>",
      function () {
        document.getElementById("mClose").onclick = closeModal;
        var ta = document.getElementById("mRemText");
        document.getElementById("mRemDue").onclick = function () {
          document.getElementById("mRemDue").className = "seg-btn debit-active";
          document.getElementById("mRemPay").className = "seg-btn";
          ta.value = buildTpl("DUE");
        };
        document.getElementById("mRemPay").onclick = function () {
          document.getElementById("mRemPay").className = "seg-btn credit-active";
          document.getElementById("mRemDue").className = "seg-btn";
          ta.value = buildTpl("PAYMENT");
        };
        document.getElementById("mRemWa").onclick = function () {
          shareOnWhatsApp(c.phone, ta.value);
          closeModal();
        };
        document.getElementById("mRemSms").onclick = function () {
          var phoneDigits = toAsciiDigits(c.phone || "").replace(/[^0-9+]/g, "");
          window.location.href = "sms:" + encodeURIComponent(phoneDigits) + "?body=" + encodeURIComponent(ta.value);
          closeModal();
        };
        document.getElementById("mRemCopy").onclick = function () {
          if (navigator.clipboard) navigator.clipboard.writeText(ta.value);
          showToast(t("রিমাইন্ডার কপি হয়েছে", "Reminder copied"));
        };
      }
    );
  }

  function filterCustomers(statsList) {
    var qRaw = app.searchQuery.trim().toLowerCase();
    return statsList.filter(function (s) {
      if (qRaw) {
        var nameHit = s.customer.name.toLowerCase().indexOf(qRaw) !== -1;
        var addrHit = String(s.customer.address || "").toLowerCase().indexOf(qRaw) !== -1;
        var rawPhoneHit = String(s.customer.phone || "").toLowerCase().indexOf(qRaw) !== -1;
        var smartPhoneHit = matchesPhoneSearch(s.customer.phone || "", app.searchQuery);
        if (!nameHit && !addrHit && !rawPhoneHit && !smartPhoneHit) return false;
      }
      if (app.filter === "RECEIVABLE") return s.netPaise > 0;
      if (app.filter === "PAYABLE") return s.netPaise < 0;
      if (app.filter === "SUPPLIER") return s.customer.partyType === "SUPPLIER";
      if (app.filter === "LINKED") return s.customer.sharedLinkStatus === "LINKED";
      return true;
    });
  }

  function getPendingIncomingTxs() {
    return app.transactions
      .filter(function (tx) { return !tx.isDeleted && tx.addedByRemote && tx.syncStatus === "PENDING"; })
      .sort(function (a, b) { return Number(b.timestamp || 0) - Number(a.timestamp || 0); });
  }

  function buildIncomingBannerHtml() {
    if (!app.incomingRequests || app.incomingRequests.length === 0) return "";
    var out = '<section class="glass-card accent-gold stack-sm">';
    out += '  <div class="text-gold" style="font-weight:800;font-size:14px">' + esc(t("নতুন ২-ওয়ে খাতা রিকোয়েস্ট", "Incoming 2-Way Requests")) + "</div>";
    app.incomingRequests.forEach(function (req) {
      out += '<div class="row-between wrap" style="padding:3px 0">';
      out += '  <div><strong>' + esc(req.ownerDisplayName) + '</strong><div class="muted" style="font-size:12px">' + esc(formatPhoneDisplay(req.ownerPhone || "")) + "</div></div>";
      out += '  <div class="row" style="gap:6px"><button class="spring-btn spring-emerald compact" data-accept="' + esc(req.ledgerId) + '">' + esc(t("গ্রহণ", "Accept")) + '</button><button class="spring-btn spring-ruby compact" data-decline="' + esc(req.ledgerId) + '">' + esc(t("না", "Decline")) + "</button></div>";
      out += "</div>";
    });
    out += "</section>";
    return out;
  }

  function buildPendingTxBannerHtml(statsById) {
    var pending = getPendingIncomingTxs();
    if (pending.length === 0) return "";
    var bn = isBn();
    var copy = uiCopy();
    var cntLabel = bn ? toBnDigits(pending.length) : pending.length;
    var out = '<section class="glass-card accent-gold stack-sm">';
    out += '  <div class="row-between"><span class="text-gold" style="font-weight:800;font-size:14px">' + esc(t("🔔 কনফার্ম বাকি (" + cntLabel + ")", "🔔 Pending Confirmations (" + cntLabel + ")")) + '</span><span class="muted" style="font-size:11.5px">' + esc(t("১ ট্যাপে নিশ্চিত", "1-tap verify")) + "</span></div>";
    pending.slice(0, 5).forEach(function (tx) {
      var st = statsById[tx.customerId];
      var nm = st ? st.customer.name : t("হিসাব", "Account");
      var isDebit = tx.type === "DEBIT";
      var dirWord = isDebit ? copy.debitShort : copy.creditShort;
      var dirCls = isDebit ? "text-debit" : "text-credit";
      out += '<div class="pending-tx-item" data-open-cust="' + esc(tx.customerId) + '">';
      out += '  <div style="min-width:0;flex:1">';
      out += '    <div style="font-weight:700;font-size:13.5px;white-space:nowrap;overflow:hidden;text-overflow:ellipsis">' + esc(nm) + "</div>";
      out += '    <div class="' + dirCls + '" style="font-size:12px;font-weight:700">' + esc(dirWord + " • " + formatAmount(tx.amount, bn)) + "</div>";
      if (tx.note) out += '    <div class="muted" style="font-size:11.5px;white-space:nowrap;overflow:hidden;text-overflow:ellipsis">' + esc(tx.note) + "</div>";
      out += "  </div>";
      out += '  <div class="row" style="gap:6px;flex-shrink:0">';
      out += '    <button type="button" class="spring-btn spring-emerald compact" data-home-confirm="' + esc(tx.uuid) + '" data-home-ledger="' + esc(tx.customerId) + '" data-stop-nav="1" style="padding:6px 10px;min-height:32px;font-size:12px">' + esc(t("✓ ঠিক", "✓ OK")) + "</button>";
      out += '    <button type="button" class="spring-btn spring-ruby compact" data-home-dispute="' + esc(tx.uuid) + '" data-home-ledger="' + esc(tx.customerId) + '" data-stop-nav="1" style="padding:6px 9px;min-height:32px;font-size:12px">✕</button>';
      out += "  </div>";
      out += "</div>";
    });
    if (pending.length > 5) {
      var extra = pending.length - 5;
      out += '<div class="muted" style="font-size:11.5px">' + esc(t("+ আরও " + toBnDigits(extra) + " টি অপেক্ষমান", "+ " + extra + " more pending")) + "</div>";
    }
    out += "</section>";
    return out;
  }

  function bindBannerHandlers(scopeEl) {
    if (!scopeEl) return;
    scopeEl.querySelectorAll("[data-stop-nav]").forEach(function (el) {
      el.addEventListener("click", function (e) { e.stopPropagation(); });
    });
    scopeEl.querySelectorAll("[data-open-cust]").forEach(function (el) {
      el.onclick = function () {
        navigateApp("DASHBOARD", el.getAttribute("data-open-cust"));
      };
    });
    scopeEl.querySelectorAll("[data-accept]").forEach(function (el) {
      el.onclick = async function () {
        try {
          await api("/api/ledgers/" + encodeURIComponent(el.getAttribute("data-accept")) + "/respond", {
            method: "POST",
            body: { action: "ACCEPT", partyCustomerUuid: uuid() }
          });
          await pullCloudSync(true);
          showToast(t("হিসাব যুক্ত হয়েছে", "Linked!"));
        } catch (err) {
          showToast(err.message);
        }
      };
    });
    scopeEl.querySelectorAll("[data-decline]").forEach(function (el) {
      el.onclick = async function () {
        try {
          await api("/api/ledgers/" + encodeURIComponent(el.getAttribute("data-decline")) + "/respond", {
            method: "POST",
            body: { action: "REJECT" }
          });
          await pullCloudSync(true);
        } catch (err) {
          showToast(err.message);
        }
      };
    });
    scopeEl.querySelectorAll("[data-home-confirm]").forEach(function (el) {
      el.onclick = async function (e) {
        e.stopPropagation();
        var txUuid = el.getAttribute("data-home-confirm");
        var lid = el.getAttribute("data-home-ledger");
        el.disabled = true;
        try {
          await api("/api/ledgers/" + encodeURIComponent(lid) + "/transactions/" + encodeURIComponent(txUuid) + "/confirm", {
            method: "POST",
            body: { status: "CONFIRMED" }
          });
          markPendingIdSeen(txUuid);
          await pullCloudSync(true);
          showToast(t("নিশ্চিত করা হয়েছে", "Entry confirmed"));
        } catch (err) {
          el.disabled = false;
          showToast(err.message);
        }
      };
    });
    scopeEl.querySelectorAll("[data-home-dispute]").forEach(function (el) {
      el.onclick = async function (e) {
        e.stopPropagation();
        var txUuid = el.getAttribute("data-home-dispute");
        var lid = el.getAttribute("data-home-ledger");
        el.disabled = true;
        try {
          await api("/api/ledgers/" + encodeURIComponent(lid) + "/transactions/" + encodeURIComponent(txUuid) + "/confirm", {
            method: "POST",
            body: { status: "DISPUTED" }
          });
          markPendingIdSeen(txUuid);
          await pullCloudSync(true);
          showToast(t("আপত্তি জানানো হয়েছে", "Marked as disputed"));
        } catch (err) {
          el.disabled = false;
          showToast(err.message);
        }
      };
    });
  }

  function renderCustomerListHtml(statsList, activeIdForDesktop) {
    var bn = isBn();
    var copy = uiCopy();
    var filtered = filterCustomers(statsList);
    var normSearchPhone = normalizePhone(app.searchQuery);
    var pendingByCust = {};
    getPendingIncomingTxs().forEach(function (tx) {
      pendingByCust[tx.customerId] = (pendingByCust[tx.customerId] || 0) + 1;
    });

    if (filtered.length === 0) {
      var hasAny = statsList.length > 0;
      var canLookupOnCloud = app.mode === "CLOUD" && normSearchPhone.length >= 10;
      return (
        '<div class="glass-card accent-cyan" style="text-align:center;padding:26px 18px">' +
        '  <div style="color:var(--cyan);margin-bottom:8px">' + ICONS.personAdd + "</div>" +
        '  <div style="font-weight:800;font-size:16px">' + esc(hasAny ? t("কোনো মিল পাওয়া যায়নি", "No Matching Results") : t("এখনো কোনো হিসাব নেই", "No Accounts Yet")) + "</div>" +
        '  <div class="muted mt-8">' + esc(hasAny ? t("আপনার খোঁজা বা ফিল্টার অনুযায়ী কোনো হিসাব পাওয়া যায়নি।", "No entries match your current search or filter.") : t("নতুন হিসাব যোগ করতে নিচের বাটনে ট্যাপ করুন।", "Tap Add Account to get started.")) + "</div>" +
        '  <div class="row" style="justify-content:center;flex-wrap:wrap;gap:8px;margin-top:12px">' +
        (canLookupOnCloud
          ? '  <button type="button" class="spring-btn spring-emerald compact" id="btnLookupSearchPhone">' + ICONS.search + "<span>" + esc(t("TK Pro-তে খুঁজুন (", "Find on TK Pro (") + formatPhoneDisplay(app.searchQuery) + ")") + "</span></button>"
          : (normSearchPhone.length >= 10
            ? '  <button type="button" class="spring-btn spring-emerald compact" id="btnAddSearchPhone">' + ICONS.personAdd + "<span>" + esc(t("এই নম্বর যোগ করুন", "Add This Number")) + "</span></button>"
            : "")) +
        (hasAny
          ? '  <button type="button" class="btn-ghost" style="min-height:38px;padding:7px 12px;font-size:12.5px" id="btnEmptyResetFilter">' + esc(t("ফিল্টার মুছুন", "Clear Filter")) + "</button>"
          : '  <button type="button" class="spring-btn spring-cyan compact" id="btnEmptyAddCust">' + ICONS.personAdd + "<span>" + esc(copy.addParty) + "</span></button>") +
        "  </div>" +
        '  <div id="searchCloudLookupResult" class="mt-8"></div>' +
        "</div>"
      );
    }

    return '<div class="stack-sm">' + filtered.map(function (s, idx) {
      var c = s.customer;
      var netVal = fromPaise(s.netPaise);
      var avHex = AVATAR_COLORS[idx % AVATAR_COLORS.length];
      var accentCls = s.netPaise > 0 ? "accent-ruby" : (s.netPaise < 0 ? "accent-emerald" : "accent-cyan");
      var balColorCls = s.netPaise > 0 ? "text-debit" : (s.netPaise < 0 ? "text-credit" : "text-accent");
      var balWord = s.netPaise > 0 ? t("পাব", "Due") : (s.netPaise < 0 ? t("দেব", "Adv") : t("পরিশোধ", "Settled"));
      var isSelected = Boolean(activeIdForDesktop && activeIdForDesktop === c.id);
      var pCnt = pendingByCust[c.id] || 0;
      var pendingPill = pCnt > 0
        ? '<span class="pill pill-pending">' + esc(bn ? toBnDigits(pCnt) + " নতুন" : pCnt + " New") + "</span>"
        : "";
      var statusPill = c.sharedLinkStatus === "LINKED"
        ? '<span class="pill pill-ok">' + esc(t("২-ওয়ে ✓", "2-Way ✓")) + "</span>"
        : c.sharedLinkStatus === "PENDING_ACCEPT"
          ? '<span class="pill pill-pending">' + esc(t("অপেক্ষমান", "Pending")) + "</span>"
          : (c.sharedViewToken && app.mode === "CLOUD" ? '<span class="pill pill-live">' + esc(t("লাইভ", "Live")) + "</span>" : "");
      var supPill = c.partyType === "SUPPLIER"
        ? '<span class="pill pill-gold">' + esc(copy.partySecondaryShort) + "</span>"
        : "";
      var displayPhone = c.phone ? formatPhoneDisplay(c.phone) : "";
      var subText = [displayPhone || t("নম্বর নেই", "No phone"), c.address].filter(Boolean).join(" • ");
      var telPhone = toAsciiDigits(c.phone || "").replace(/[^0-9+]/g, "");
      var hasPhone = telPhone.length >= 6;

      return (
        '<div class="glass-card glass-clickable cust-card ' + accentCls + (isSelected ? " selected" : "") + '" data-open-cust="' + esc(c.id) + '">' +
        '  <div class="row-between">' +
        '    <div class="row" style="min-width:0;flex:1">' +
        '      <div class="avatar-circle" style="width:44px;height:44px;font-size:16px;background:' + hexAlpha(avHex, 0.22) + ";border:1.5px solid " + avHex + ";color:" + avHex + '">' + esc((c.name || "?").trim().slice(0, 1).toUpperCase()) + "</div>" +
        '      <div class="cust-meta">' +
        '        <div class="row" style="gap:6px;flex-wrap:wrap"><span class="cust-name">' + esc(c.name) + "</span>" + pendingPill + supPill + statusPill + "</div>" +
        '        <div class="cust-sub">' + esc(subText) + "</div>" +
        "      </div>" +
        "    </div>" +
        '    <div class="cust-right">' +
        '      <div class="cust-bal ' + balColorCls + '" style="font-size:17px">' + esc(formatAmount(Math.abs(netVal), bn)) + "</div>" +
        '      <span class="muted" style="font-size:11.5px;font-weight:700">' + esc(balWord) + "</span>" +
        "    </div>" +
        "  </div>" +
        (app.showCardQuickActions
          ? (
              '  <div class="cust-actions-row">' +
              '    <div class="overlap-pair">' +
              '      <button type="button" class="ov-btn ov-call' + (hasPhone ? "" : " ov-disabled") + '" data-card-call="' + esc(c.id) + '" data-stop-nav="1" title="' + esc(t("কল", "Call")) + '">' + ICONS.phone + "</button>" +
              '      <button type="button" class="ov-btn ov-sms" data-card-sms="' + esc(c.id) + '" data-stop-nav="1" title="' + esc(copy.remindBtn) + '">' + ICONS.sms + "</button>" +
              "    </div>" +
              '    <div class="overlap-pair">' +
              '      <button type="button" class="ov-btn ov-debit" data-card-debit="' + esc(c.id) + '" data-stop-nav="1" title="' + esc(copy.debitVerb) + '">' + ICONS.arrowUp + "</button>" +
              '      <button type="button" class="ov-btn ov-credit" data-card-credit="' + esc(c.id) + '" data-stop-nav="1" title="' + esc(copy.creditVerb) + '">' + ICONS.arrowDown + "</button>" +
              "    </div>" +
              "  </div>"
            )
          : "") +
        "</div>"
      );
    }).join("") + "</div>";
  }

  function bindCustomerListClicks(rootEl, statsById) {
    if (!rootEl) return;
    rootEl.querySelectorAll("[data-stop-nav]").forEach(function (el) {
      el.addEventListener("click", function (e) { e.stopPropagation(); });
    });
    rootEl.querySelectorAll("[data-open-cust]").forEach(function (el) {
      el.onclick = function () {
        navigateApp("DASHBOARD", el.getAttribute("data-open-cust"));
      };
    });
    rootEl.querySelectorAll("[data-card-call]").forEach(function (el) {
      el.onclick = function (e) {
        e.stopPropagation();
        var item = statsById[el.getAttribute("data-card-call")];
        if (!item) return;
        var telPhone = toAsciiDigits(item.customer.phone || "").replace(/[^0-9+]/g, "");
        if (telPhone.length < 6) {
          showToast(t("ফোন নম্বর যুক্ত নেই", "No phone number saved"));
          return;
        }
        window.location.href = "tel:" + telPhone;
      };
    });
    rootEl.querySelectorAll("[data-card-sms]").forEach(function (el) {
      el.onclick = function (e) {
        e.stopPropagation();
        var item = statsById[el.getAttribute("data-card-sms")];
        if (item) openReminderModal(item);
      };
    });
    rootEl.querySelectorAll("[data-card-debit]").forEach(function (el) {
      el.onclick = function (e) {
        e.stopPropagation();
        var item = statsById[el.getAttribute("data-card-debit")];
        if (item) openTxModal(item.customer, "DEBIT", null);
      };
    });
    rootEl.querySelectorAll("[data-card-credit]").forEach(function (el) {
      el.onclick = function (e) {
        e.stopPropagation();
        var item = statsById[el.getAttribute("data-card-credit")];
        if (item) openTxModal(item.customer, "CREDIT", null);
      };
    });
    var emptyReset = document.getElementById("btnEmptyResetFilter");
    if (emptyReset) {
      emptyReset.onclick = function () {
        app.searchQuery = "";
        app.filter = "ALL";
        render({ animate: false });
      };
    }
    var emptyAdd = document.getElementById("btnEmptyAddCust");
    if (emptyAdd) {
      emptyAdd.onclick = function () { openPartyModal(null); };
    }
    var addSearchPh = document.getElementById("btnAddSearchPhone");
    if (addSearchPh) {
      addSearchPh.onclick = function () { openPartyModal(null, app.searchQuery.trim(), ""); };
    }
    var lookupSearchPh = document.getElementById("btnLookupSearchPhone");
    if (lookupSearchPh) {
      lookupSearchPh.onclick = async function () {
        var resBox = document.getElementById("searchCloudLookupResult");
        lookupSearchPh.disabled = true;
        if (resBox) resBox.innerHTML = '<div class="inline-hint-box cyan"><span class="row" style="gap:8px"><span class="mini-spinner"></span><span>' + esc(t("খোঁজা হচ্ছে...", "Searching...")) + "</span></span></div>";
        try {
          var r = await api("/api/users/lookup", { method: "POST", body: { phone: app.searchQuery.trim() } });
          lookupSearchPh.disabled = false;
          if (!resBox) return;
          if (r.isSelf) {
            resBox.innerHTML = '<div class="inline-hint-box cyan"><span>' + esc(t("এটি আপনার নিজের নম্বর", "This is your own TK Pro number")) + "</span></div>";
          } else if (r.alreadyLinkedLedgerId) {
            resBox.innerHTML = '<div class="inline-hint-box amber"><span>' + esc(t("আগে থেকেই যুক্ত আছে", "Already connected")) + '</span><button type="button" class="spring-btn spring-gold compact" id="btnOpenFoundLinked">' + esc(t("খুলুন", "Open")) + "</button></div>";
            document.getElementById("btnOpenFoundLinked").onclick = async function () {
              await pullCloudSync(true);
              navigateApp("DASHBOARD", r.alreadyLinkedLedgerId);
            };
          } else if (r.exists) {
            var fn = r.businessName || r.displayName || "";
            resBox.innerHTML = '<div class="inline-hint-box emerald"><span>' + esc(t("পাওয়া গেছে: ", "Found: ") + fn) + '</span><button type="button" class="spring-btn spring-emerald compact" id="btnAddFoundUser">' + esc(t("যুক্ত করুন", "Add")) + "</button></div>";
            document.getElementById("btnAddFoundUser").onclick = function () {
              openPartyModal(null, app.searchQuery.trim(), fn);
            };
          } else {
            resBox.innerHTML = '<div class="inline-hint-box cyan"><span>' + esc(t("এই নম্বরে অ্যাকাউন্ট পাওয়া যায়নি", "Not registered on TK Pro yet")) + '</span><button type="button" class="spring-btn spring-cyan compact" id="btnAddUnregPh">' + esc(t("যোগ করুন", "Add Anyway")) + "</button></div>";
            document.getElementById("btnAddUnregPh").onclick = function () {
              openPartyModal(null, app.searchQuery.trim(), "");
            };
          }
        } catch (err) {
          lookupSearchPh.disabled = false;
          if (resBox) resBox.innerHTML = '<div class="inline-hint-box amber"><span>' + esc(err.message || "Lookup failed") + "</span></div>";
        }
      };
    }
  }

  function buildDashboardSummaryHtml(summary, statsList, desktop) {
    var bn = isBn();
    var netVal = summary.net;
    var netAccentCls = netVal >= 0.005 ? "accent-ruby" : (netVal <= -0.005 ? "accent-emerald" : "accent-cyan");
    var netColorCls = netVal >= 0.005 ? "text-debit" : (netVal <= -0.005 ? "text-credit" : "text-accent");
    var netStatusText = netVal >= 0.005 ? t("নিট পাওনা", "Net Receivable") : (netVal <= -0.005 ? t("নিট দেনা", "Net Payable") : t("পরিশোধিত", "Settled"));
    var netSign = netVal >= 0.005 ? "+" : (netVal <= -0.005 ? "-" : "");
    var countText = uiCopy().countUnit(statsList.length);

    if (desktop) {
      return (
        '  <div class="desktop-kpi-row">' +
        '    <div class="glass-card glass-clickable accent-ruby desktop-kpi-card' + (app.filter === "RECEIVABLE" ? " active-filter" : "") + '" id="statRec">' +
        '      <div><div class="muted" style="font-weight:700;font-size:12.5px">' + esc(t("পাবেন", "Receivable")) + '</div><div class="stat-val text-debit" style="margin-top:2px">' + esc(formatAmount(summary.receivable, bn)) + "</div></div>" +
        '      <div class="stat-ico-circle ruby">' + ICONS.trendingUp + "</div>" +
        "    </div>" +
        '    <div class="glass-card glass-clickable accent-emerald desktop-kpi-card' + (app.filter === "PAYABLE" ? " active-filter" : "") + '" id="statPay">' +
        '      <div><div class="muted" style="font-weight:700;font-size:12.5px">' + esc(t("দেবেন", "Payable")) + '</div><div class="stat-val text-credit" style="margin-top:2px">' + esc(formatAmount(summary.payable, bn)) + "</div></div>" +
        '      <div class="stat-ico-circle emerald">' + ICONS.trendingDown + "</div>" +
        "    </div>" +
        '    <div class="glass-card ' + netAccentCls + ' desktop-kpi-card" style="cursor:default">' +
        '      <div><div class="muted" style="font-weight:700;font-size:12.5px">' + esc(netStatusText) + '</div><div class="stat-val ' + netColorCls + '" style="margin-top:2px">' + esc(netSign + formatAmount(Math.abs(netVal), bn)) + "</div></div>" +
        '      <span class="' + netColorCls + '">' + ICONS.wallet + "</span>" +
        "    </div>" +
        "  </div>"
      );
    }

    return (
      '<section class="glass-card accent-cyan hero-radius stack-sm" style="gap:12px">' +
      '  <div class="row-between">' +
      '    <div class="row" style="min-width:0;flex:1">' +
      '      <div class="owner-squircle" style="width:40px;height:40px">' + (isBusinessMode() ? ICONS.storefront : ICONS.person) + "</div>" +
      '      <div style="min-width:0;flex:1">' +
      '        <div class="row" style="gap:6px;flex-wrap:wrap"><span style="font-size:18px;font-weight:800;letter-spacing:-0.01em">' + esc(app.businessName || t("আমার হিসাব", "TK Pro")) + '</span><span data-sync-slot="compact">' + buildSyncStatusChipHtml(true) + "</span></div>" +
      '        <div class="muted" style="font-size:12px">' + esc(countText) + "</div>" +
      "      </div>" +
      "    </div>" +
      "  </div>" +
      '  <div class="hero-net-row">' +
      '    <div><div class="muted" style="font-size:12px;font-weight:700">' + esc(netStatusText) + '</div><div class="hero-net-amt ' + netColorCls + '">' + esc(netSign + formatAmount(Math.abs(netVal), bn)) + "</div></div>" +
      '    <span class="' + netColorCls + '" style="opacity:0.85">' + ICONS.wallet + "</span>" +
      "  </div>" +
      '  <div class="hero-summary-grid">' +
      '    <button type="button" class="hero-sub-pill ruby' + (app.filter === "RECEIVABLE" ? " active-ruby" : "") + '" id="statRec"><span class="hero-sub-lbl">' + esc(t("পাবেন", "Receivable")) + '</span><span class="hero-sub-val text-debit">' + esc(formatAmount(summary.receivable, bn)) + "</span></button>" +
      '    <button type="button" class="hero-sub-pill emerald' + (app.filter === "PAYABLE" ? " active-emerald" : "") + '" id="statPay"><span class="hero-sub-lbl">' + esc(t("দেবেন", "Payable")) + '</span><span class="hero-sub-val text-credit">' + esc(formatAmount(summary.payable, bn)) + "</span></button>" +
      "  </div>" +
      "</section>"
    );
  }

  function bindSummaryClickHandlers(scopeEl) {
    if (!scopeEl) return;
    scopeEl.querySelectorAll("[data-sync-action]").forEach(function (el) {
      el.onclick = function () { triggerSync(); };
    });
    var statRec = scopeEl.querySelector("#statRec");
    if (statRec) statRec.onclick = function () { app.filter = app.filter === "RECEIVABLE" ? "ALL" : "RECEIVABLE"; render({ animate: false }); };
    var statPay = scopeEl.querySelector("#statPay");
    if (statPay) statPay.onclick = function () { app.filter = app.filter === "PAYABLE" ? "ALL" : "PAYABLE"; render({ animate: false }); };
  }

  function refreshCurrentViewInPlace() {
    var scrollY = window.scrollY || document.documentElement.scrollTop || 0;
    updateSyncChipsInPlace();
    var desktop = isDesktopViewport();
    var listWrap = document.getElementById("customerListWrap");
    if (app.mode !== "WELCOME" && app.tab === "DASHBOARD" && (desktop || !app.selectedCustomerId) && listWrap) {
      var statsList = computeCustomerStats();
      var summary = computeSummary(statsList);
      var statsById = {};
      statsList.forEach(function (s) { statsById[s.customer.id] = s; });

      var countPill = document.getElementById("desktopPartyCountPill");
      if (countPill) countPill.textContent = uiCopy().countUnit(statsList.length);

      var heroSlot = document.getElementById("heroSummarySlot");
      if (heroSlot) {
        heroSlot.innerHTML = buildDashboardSummaryHtml(summary, statsList, desktop);
        bindSummaryClickHandlers(heroSlot);
      }
      var incSlot = document.getElementById("incomingReqBannerSlot");
      if (incSlot) {
        incSlot.innerHTML = buildIncomingBannerHtml();
        bindBannerHandlers(incSlot);
      }
      var pendSlot = document.getElementById("pendingTxBannerSlot");
      if (pendSlot) {
        pendSlot.innerHTML = buildPendingTxBannerHtml(statsById);
        bindBannerHandlers(pendSlot);
      }

      var filtered = filterCustomers(statsList);
      var activeItem = (app.selectedCustomerId && statsById[app.selectedCustomerId])
        ? statsById[app.selectedCustomerId]
        : (filtered[0] || statsList[0] || null);
      listWrap.innerHTML = renderCustomerListHtml(statsList, desktop ? (activeItem ? activeItem.customer.id : null) : null);
      bindCustomerListClicks(listWrap, statsById);

      if (desktop) {
        var insp = document.getElementById("desktopInspectorPane");
        if (insp && activeItem) {
          insp.innerHTML = buildCustomerDetailHtml(activeItem, true, "");
          bindCustomerDetailHandlers(insp, activeItem, true);
        }
      }
      window.scrollTo(0, scrollY);
      return;
    }
    render({ animate: false });
    window.scrollTo(0, scrollY);
  }

  function renderDashboard(root, statsList, summary, animCls) {
    var desktop = isDesktopViewport();
    var copy = uiCopy();
    var statsById = {};
    statsList.forEach(function (s) { statsById[s.customer.id] = s; });
    var countText = copy.countUnit(statsList.length);

    var incomingBannerHtml = buildIncomingBannerHtml();
    var pendingBannerHtml = buildPendingTxBannerHtml(statsById);

    var filterBarHtml =
      '<div class="chips">' +
      [
        { id: "ALL", label: copy.filterAll, cls: "" },
        { id: "RECEIVABLE", label: copy.filterRec, cls: "chip-debit" },
        { id: "PAYABLE", label: copy.filterPay, cls: "chip-credit" },
        { id: "SUPPLIER", label: copy.filterSec, cls: "chip-gold" },
        { id: "LINKED", label: t("২-ওয়ে", "2-Way"), cls: "" }
      ].map(function (f) {
        return '<button class="chip ' + f.cls + (app.filter === f.id ? " active" : "") + '" data-filter="' + f.id + '">' + esc(f.label) + "</button>";
      }).join("") +
      "</div>";

    var searchBoxHtml =
      '<div class="search-box">' +
      '  <span class="search-ico">' + ICONS.search + "</span>" +
      '  <input class="input" id="searchInput" value="' + esc(app.searchQuery) + '" placeholder="' + esc(t("নাম বা মোবাইল নম্বর দিয়ে খুঁজুন...", "Search name or phone...")) + '" />' +
      '  <button class="search-clear" id="btnClearSearch" style="display:' + (app.searchQuery ? "grid" : "none") + '">' + ICONS.x + "</button>" +
      "</div>";

    if (desktop) {
      var filtered = filterCustomers(statsList);
      var activeItem = (app.selectedCustomerId && statsById[app.selectedCustomerId])
        ? statsById[app.selectedCustomerId]
        : (filtered[0] || statsList[0] || null);
      var activeId = activeItem ? activeItem.customer.id : null;

      var html = '<div class="stack' + (animCls || "") + '">';
      html += '  <div class="row-between">';
      html += '    <div class="row" style="gap:10px"><h1 style="margin:0;font-size:23px;font-weight:800;letter-spacing:-0.02em">' + esc(app.businessName || t("আমার হিসাব", "TK Pro")) + '</h1><span class="party-count-pill" id="desktopPartyCountPill">' + esc(countText) + "</span></div>";
      html += '    <div class="row" style="gap:8px" data-sync-slot="full">' + buildSyncStatusChipHtml(false) + "</div>";
      html += "  </div>";
      html += '  <div id="heroSummarySlot">' + buildDashboardSummaryHtml(summary, statsList, true) + "</div>";
      html += '  <div id="incomingReqBannerSlot">' + incomingBannerHtml + "</div>";
      html += '  <div id="pendingTxBannerSlot">' + pendingBannerHtml + "</div>";
      html += '  <div class="desktop-split">';
      html += '    <div class="desktop-list-pane">';
      html += searchBoxHtml;
      html += filterBarHtml;
      html += '      <div id="customerListWrap">' + renderCustomerListHtml(statsList, activeId) + "</div>";
      html += "    </div>";
      html += '    <div class="desktop-detail-pane" id="desktopInspectorPane">';
      if (activeItem) {
        html += buildCustomerDetailHtml(activeItem, true, "");
      } else {
        html += '<div class="glass-card accent-cyan" style="text-align:center;padding:48px 24px"><div style="color:var(--cyan);margin-bottom:10px">' + ICONS.personAdd + '</div><div style="font-size:18px;font-weight:800">' + esc(t("কোনো হিসাব নির্বাচন করুন বা নতুন যোগ করুন", "Select an account or add your first one")) + '</div><button type="button" class="spring-btn spring-cyan compact mt-12" id="btnInspectorAddFirst">' + ICONS.personAdd + "<span>" + esc(copy.addParty) + "</span></button></div>";
      }
      html += "    </div>";
      html += "  </div>";
      html += "</div>";
      root.innerHTML = html;

      var inspAdd = document.getElementById("btnInspectorAddFirst");
      if (inspAdd) inspAdd.onclick = function () { openPartyModal(null); };
      if (activeItem) {
        bindCustomerDetailHandlers(document.getElementById("desktopInspectorPane"), activeItem, true);
      }
    } else {
      var mHtml = '<div class="stack' + (animCls || "") + '">';
      mHtml += '<div id="heroSummarySlot">' + buildDashboardSummaryHtml(summary, statsList, false) + "</div>";
      mHtml += '<div id="incomingReqBannerSlot">' + incomingBannerHtml + "</div>";
      mHtml += '<div id="pendingTxBannerSlot">' + pendingBannerHtml + "</div>";
      mHtml += '<div class="stack-sm">' + searchBoxHtml + filterBarHtml + "</div>";
      mHtml += '<div id="customerListWrap">' + renderCustomerListHtml(statsList, null) + "</div>";
      mHtml += "</div>";
      root.innerHTML = mHtml;
    }

    bindSummaryClickHandlers(document.getElementById("heroSummarySlot"));
    bindBannerHandlers(document.getElementById("incomingReqBannerSlot"));
    bindBannerHandlers(document.getElementById("pendingTxBannerSlot"));
    root.querySelectorAll("[data-sync-action]").forEach(function (el) {
      el.onclick = function () { triggerSync(); };
    });

    var listWrap = document.getElementById("customerListWrap");
    bindCustomerListClicks(listWrap, statsById);

    var searchEl = document.getElementById("searchInput");
    var clearBtn = document.getElementById("btnClearSearch");
    if (searchEl) {
      searchEl.oninput = function (e) {
        app.searchQuery = e.target.value;
        if (clearBtn) clearBtn.style.display = app.searchQuery ? "grid" : "none";
        if (listWrap) {
          listWrap.innerHTML = renderCustomerListHtml(statsList, desktop ? app.selectedCustomerId : null);
          bindCustomerListClicks(listWrap, statsById);
        }
      };
    }
    if (clearBtn) {
      clearBtn.onclick = function () {
        app.searchQuery = "";
        if (searchEl) searchEl.value = "";
        clearBtn.style.display = "none";
        if (listWrap) {
          listWrap.innerHTML = renderCustomerListHtml(statsList, desktop ? app.selectedCustomerId : null);
          bindCustomerListClicks(listWrap, statsById);
        }
      };
    }

    root.querySelectorAll("[data-filter]").forEach(function (el) {
      el.onclick = function () {
        app.filter = el.getAttribute("data-filter");
        render({ animate: false });
      };
    });
  }

  function renderTransactionCardHtml(tx, customerName, balanceAfter, showCustomerTitle) {
    var bn = isBn();
    var isDebit = tx.type === "DEBIT";
    var accentCls = isDebit ? "accent-ruby" : "accent-emerald";
    var txColorCls = isDebit ? "text-debit" : "text-credit";
    var typeLabel = isDebit ? uiCopy().debitVerb : uiCopy().creditVerb;
    var methodLabels = { CASH: t("নগদ", "Cash"), BKASH: t("বিকাশ", "bKash"), NAGAD: t("নগদ অ্যাপ", "Nagad"), BANK: t("ব্যাংক", "Bank") };
    var methodText = tx.paymentMethod ? (methodLabels[tx.paymentMethod] || tx.paymentMethod) : "";

    var balHtml = "";
    if (balanceAfter !== undefined && balanceAfter !== null) {
      var balCls = balanceAfter >= 0.005 ? "text-debit" : (balanceAfter <= -0.005 ? "text-credit" : "text-accent");
      var badgeCls = balanceAfter >= 0.005 ? "due" : (balanceAfter <= -0.005 ? "adv" : "settled");
      var balWord = balanceAfter >= 0.005 ? t("পাব", "Due") : (balanceAfter <= -0.005 ? t("দেব", "Adv") : t("পরিশোধ", "Settled"));
      balHtml =
        '<div class="tx-run-bar">' +
        '  <span class="muted">' + esc(t("এই লেনদেনের পর জের", "Balance after entry")) + "</span>" +
        '  <span class="row" style="gap:6px"><strong class="num ' + balCls + '">' + esc(formatAmount(Math.abs(balanceAfter), bn)) + '</strong><span class="bal-badge ' + badgeCls + '">' + esc(balWord) + "</span></span>" +
        "</div>";
    }

    var syncPill = "";
    if (tx.syncStatus && tx.syncStatus !== "LOCAL") {
      syncPill = tx.syncStatus === "CONFIRMED"
        ? '<span class="pill pill-ok">' + esc(t("✓ কনফার্মড", "✓ Confirmed")) + "</span>"
        : tx.syncStatus === "DISPUTED"
          ? '<span class="pill pill-warn">' + esc(t("! আপত্তি", "! Disputed")) + "</span>"
          : '<span class="pill pill-pending">' + esc(t("অপেক্ষমান", "Pending")) + "</span>";
    }
    var locCategory = localizeCategory(tx.category || "");

    return (
      '<div class="glass-card tx-glass-card ' + accentCls + '"' + (showCustomerTitle ? ' style="cursor:pointer" data-open-cust="' + esc(tx.customerId) + '"' : "") + ">" +
      '  <div class="tx-flex">' +
      '    <div class="tx-stripe ' + (isDebit ? "debit" : "credit") + '"></div>' +
      '    <div class="tx-body">' +
      '      <div class="row-between">' +
      '        <div class="row" style="min-width:0;flex:1">' +
      '          <div class="tx-icon-circle ' + (isDebit ? "debit" : "credit") + '">' + (isDebit ? ICONS.arrowUp : ICONS.arrowDown) + "</div>" +
      '          <div style="min-width:0">' +
      (showCustomerTitle && customerName ? '<div style="font-weight:700;font-size:15px">' + esc(customerName) + "</div>" : "") +
      '            <div class="' + txColorCls + '" style="font-weight:700;font-size:13.5px">' + esc(typeLabel) + "</div>" +
      '            <div class="muted" style="font-size:12px">' + esc(formatDate(tx.timestamp, bn)) + "</div>" +
      "          </div>" +
      "        </div>" +
      '        <div style="text-align:right;flex-shrink:0">' +
      '          <div class="tx-amt ' + txColorCls + '">' + esc(formatAmount(tx.amount, bn)) + "</div>" +
      (methodText ? '<div class="text-accent" style="font-size:12px;font-weight:600">' + esc(methodText) + "</div>" : "") +
      "        </div>" +
      "      </div>" +
      balHtml +
      (tx.note ? '<div style="font-size:13.5px;color:var(--text-2)">' + esc(tx.note) + "</div>" : "") +
      '      <div class="row-between" style="gap:6px">' +
      '        <div class="row" style="gap:6px;flex-wrap:wrap;min-width:0;flex:1">' +
      syncPill +
      (locCategory ? '<span class="cat-chip-pill">' + esc(locCategory) + "</span>" : "") +
      "        </div>" +
      '        <div class="row" style="gap:2px;flex-shrink:0">' +
      '          <button type="button" class="tx-icon-act" style="color:#16a34a" data-share-tx="' + esc(tx.id) + '" data-stop-nav="1" title="Share / WhatsApp">' + ICONS.share + "</button>" +
      (!tx.addedByRemote
        ? '<button type="button" class="tx-icon-act text-accent" data-edit-tx="' + esc(tx.id) + '" data-stop-nav="1" title="' + esc(t("এডিট", "Edit")) + '">' + ICONS.edit + "</button>" +
          '<button type="button" class="tx-icon-act muted" data-del-tx="' + esc(tx.id) + '" data-stop-nav="1" title="' + esc(t("মুছুন", "Delete")) + '">' + ICONS.trash + "</button>"
        : "") +
      "        </div>" +
      "      </div>" +
      (tx.syncStatus === "PENDING" && tx.addedByRemote
        ? '<div class="grid-2-fixed" style="gap:8px"><button type="button" class="spring-btn spring-emerald compact" data-confirm-tx="' + esc(tx.uuid) + '">' + ICONS.check + "<span>" + esc(t("কনফার্ম", "Confirm")) + '</span></button><button type="button" class="spring-btn spring-ruby compact" data-dispute-tx="' + esc(tx.uuid) + '">' + esc(t("আপত্তি", "Dispute")) + "</button></div>"
        : "") +
      "    </div>" +
      "  </div>" +
      "</div>"
    );
  }

  function getCustomerTxChronoAndMap(customerId) {
    var rawTxs = app.transactions.filter(function (tx) { return !tx.isDeleted && tx.customerId === customerId; });
    var chrono = rawTxs.slice().sort(function (a, b) {
      return Number(a.timestamp || 0) - Number(b.timestamp || 0) || Number(a.updatedAt || 0) - Number(b.updatedAt || 0);
    });
    var runPaise = 0;
    var runningMap = {};
    chrono.forEach(function (tx) {
      var p = toPaise(tx.amount);
      runPaise += tx.type === "DEBIT" ? p : -p;
      runningMap[tx.id] = fromPaise(runPaise);
    });
    return { custTxs: chrono.slice().reverse(), runningMap: runningMap };
  }

  function buildCustomerDetailHtml(item, isInlineDesktop, animCls) {
    var bn = isBn();
    var copy = uiCopy();
    var biz = isBusinessMode();
    var c = item.customer;
    var txInfo = getCustomerTxChronoAndMap(c.id);
    var custTxs = txInfo.custTxs;
    var runningMap = txInfo.runningMap;

    var telPhone = toAsciiDigits(c.phone || "").replace(/[^0-9+]/g, "");
    var hasPhone = telPhone.length >= 6;
    var isOwner = c.isOwner !== false;
    var statusAccent = item.netPaise > 0 ? "accent-ruby" : (item.netPaise < 0 ? "accent-emerald" : "accent-cyan");
    var balTextCls = item.netPaise > 0 ? "text-debit" : (item.netPaise < 0 ? "text-credit" : "text-accent");
    var balMiniCls = item.netPaise > 0 ? "ruby" : (item.netPaise < 0 ? "emerald" : "cyan");
    var balLbl = item.netPaise > 0 ? t("পাব", "Due") : (item.netPaise < 0 ? t("দেব", "Adv") : t("পরিশোধ", "Settled"));
    var avHex = AVATAR_COLORS[Math.abs(String(c.name || "A").charCodeAt(0)) % AVATAR_COLORS.length];

    var linkStatusText = "";
    if (c.sharedLinkStatus && c.sharedLinkStatus !== "LOCAL") {
      linkStatusText = c.sharedLinkStatus === "LINKED"
        ? '<div class="text-credit" style="font-size:12px;font-weight:700">' + esc(t("✓ ২-ওয়ে সিঙ্ক যুক্ত", "✓ 2-Way Synced")) + "</div>"
        : c.sharedLinkStatus === "PENDING_ACCEPT"
          ? '<div class="text-gold" style="font-size:12px;font-weight:700">' + esc(t("রিকোয়েস্ট পাঠানো", "Request Sent")) + "</div>"
          : '<div class="text-accent" style="font-size:12px;font-weight:700">' + esc(t("লাইভ ওয়েব লিংক চালু", "Live Web Link")) + "</div>";
    }

    var canSendLink = Boolean(isOwner && app.mode === "CLOUD" && c.sharedLinkStatus === "WEB_ONLY" && hasPhone);
    var linkBtnLabel = c.sharedLinkStatus === "LINKED"
      ? t("২-ওয়ে ✓", "2-Way ✓")
      : (c.sharedViewToken ? t("লিংক কপি", "Live Link") : t("২-ওয়ে", "2-Way"));

    var html = '<div class="stack' + (animCls || "") + '">';
    html += '  <section class="glass-card ' + statusAccent + ' detail-radius stack-sm" style="gap:12px">';
    html += '    <div class="row-between">';
    html += '      <div class="row detail-hdr-main" style="min-width:0;flex:1">';
    if (!isInlineDesktop) {
      html += '        <button class="action-circle back-muted" id="btnBackCust" aria-label="Back">' + ICONS.back + "</button>";
    }
    html += '        <div class="avatar-circle" style="width:44px;height:44px;background:' + hexAlpha(avHex, 0.22) + ";border:1.5px solid " + avHex + ";color:" + avHex + '">' + esc((c.name || "?").trim().slice(0, 1).toUpperCase()) + "</div>";
    html += '        <div style="min-width:0;flex:1">';
    html += '          <div class="row" style="gap:6px;flex-wrap:wrap"><h2 style="margin:0;font-size:18px;font-weight:800;line-height:1.2">' + esc(c.name) + "</h2>" + (c.partyType === "SUPPLIER" ? '<span class="pill pill-gold">' + esc(copy.partySecondaryShort) + "</span>" : "") + "</div>";
    html += '          <div class="muted" style="white-space:nowrap;overflow:hidden;text-overflow:ellipsis">' + esc([c.phone ? formatPhoneDisplay(c.phone) : "---", c.address].filter(Boolean).join(" • ")) + "</div>";
    html += linkStatusText;
    html += "        </div>";
    html += "      </div>";
    html += '      <div class="row detail-hdr-actions" style="gap:6px;flex-shrink:0">';
    html += '        <button class="action-circle share-cyan" style="width:38px;height:38px" id="btnShareWa" title="' + esc(t("হিসাব শেয়ার", "Share Statement")) + '">' + ICONS.share + "</button>";
    if (isOwner) {
      html += '        <button class="action-circle back-muted" style="width:38px;height:38px" id="btnEditCust" title="' + esc(t("এডিট", "Edit")) + '">' + ICONS.edit + "</button>";
      html += '        <button class="action-circle del-ruby" style="width:38px;height:38px" id="btnDeleteCust" title="' + esc(t("মুছুন", "Delete")) + '">' + ICONS.trash + "</button>";
    }
    html += "      </div>";
    html += "    </div>";

    html += '    <div class="detail-stats">';
    html += '      <div class="mini-stat-box ruby"><div class="mini-stat-lbl">' + esc(biz ? t("মোট বাকি", "Total Due") : t("মোট দিয়েছি", "Total Gave")) + '</div><div class="mini-stat-val text-debit">' + esc(formatAmount(fromPaise(item.debitPaise), bn)) + "</div></div>";
    html += '      <div class="mini-stat-box emerald"><div class="mini-stat-lbl">' + esc(biz ? t("মোট জমা", "Total Paid") : t("মোট পেয়েছি", "Total Got")) + '</div><div class="mini-stat-val text-credit">' + esc(formatAmount(fromPaise(item.creditPaise), bn)) + "</div></div>";
    html += '      <div class="mini-stat-box ' + balMiniCls + '"><div class="mini-stat-lbl">' + esc(balLbl) + '</div><div class="mini-stat-val ' + balTextCls + '">' + esc(formatAmount(fromPaise(Math.abs(item.netPaise)), bn)) + "</div></div>";
    html += "    </div>";

    html += '    <div class="tonal-action-bar">';
    html += '      <a class="tonal-btn emerald' + (hasPhone ? "" : " disabled") + '" href="' + (hasPhone ? "tel:" + esc(telPhone) : "javascript:void(0)") + '">' + ICONS.phone + "<span>" + esc(t("কল", "Call")) + "</span></a>";
    html += '      <button type="button" class="tonal-btn gold" id="btnRemind">' + ICONS.sms + "<span>" + esc(copy.remindBtn) + "</span></button>";
    if (canSendLink) {
      html += '      <button type="button" class="tonal-btn cyan" id="btnSendLinkReq">' + ICONS.link + "<span>" + esc(t("২-ওয়ে পাঠান", "2-Way Link")) + "</span></button>";
    } else if (c.sharedViewToken) {
      html += '      <button type="button" class="tonal-btn cyan" id="btnCopyLiveLink">' + ICONS.copy + "<span>" + esc(linkBtnLabel) + "</span></button>";
    } else {
      html += '      <button type="button" class="tonal-btn cyan" id="btnShareWaAlt">' + ICONS.share + "<span>" + esc(t("শেয়ার", "Share")) + "</span></button>";
    }
    html += "    </div>";

    if (c.sharedViewToken) {
      var liveUrl = window.location.origin + "/s/" + c.sharedViewToken;
      html += '    <div class="row-between wrap" style="background:var(--surface-sub);padding:8px 12px;border-radius:12px;border:1px solid var(--outline-variant);font-size:12px">';
      html += '      <span class="pill pill-live">' + esc(t("কোড: ", "Code: ") + (c.sharedInviteCode || "")) + "</span>";
      html += '      <a href="' + esc(liveUrl) + '" target="_blank" style="color:var(--cyan);font-weight:700;text-decoration:none;display:inline-flex;align-items:center;gap:4px">' + esc(t("লাইভ স্টেটমেন্ট", "Live Statement")) + ICONS.ext + "</a>";
      html += "    </div>";
    }

    if (isInlineDesktop) {
      html += '    <div class="grid-2-fixed" style="padding-top:2px">';
      html += '      <button type="button" class="spring-btn spring-ruby" id="btnAddDebitInline">' + ICONS.arrowUp + "<span>" + esc(copy.debitVerb) + "</span></button>";
      html += '      <button type="button" class="spring-btn spring-emerald" id="btnAddCreditInline">' + ICONS.arrowDown + "<span>" + esc(copy.creditVerb) + "</span></button>";
      html += "    </div>";
    }
    html += "  </section>";

    if (custTxs.length === 0) {
      html += '<div class="glass-card accent-cyan" style="text-align:center;padding:28px"><div style="font-weight:700;font-size:16px">' + esc(t("এখনো কোনো লেনদেন নেই", "No transactions recorded yet")) + '</div><div class="muted mt-8">' + esc(t("বাকি বা জমা বাটনে ট্যাপ করে প্রথম লেনদেন যোগ করুন।", "Tap Due or Paid to record your first entry.")) + "</div></div>";
    } else {
      custTxs.forEach(function (tx) {
        html += renderTransactionCardHtml(tx, c.name, runningMap[tx.id], false);
      });
    }
    html += "</div>";
    return html;
  }

  function bindCustomerDetailHandlers(container, item, isInlineDesktop) {
    if (!container) return;
    var c = item.customer;
    var txInfo = getCustomerTxChronoAndMap(c.id);
    var custTxs = txInfo.custTxs;

    var backBtn = container.querySelector("#btnBackCust");
    if (backBtn) backBtn.onclick = function () {
      if (window.history && history.state && history.state.tkpro && history.state.selectedCustomerId) {
        history.back();
      } else {
        navigateApp("DASHBOARD", null, false);
      }
    };

    var remindBtn = container.querySelector("#btnRemind");
    if (remindBtn) remindBtn.onclick = function () { openReminderModal(item); };

    var shareBtn = container.querySelector("#btnShareWa");
    if (shareBtn) shareBtn.onclick = function () { shareOnWhatsApp(c.phone, buildStatementMessage(item)); };
    var shareAltBtn = container.querySelector("#btnShareWaAlt");
    if (shareAltBtn) shareAltBtn.onclick = function () { shareOnWhatsApp(c.phone, buildStatementMessage(item)); };

    var copyBtn = container.querySelector("#btnCopyLiveLink");
    if (copyBtn) {
      copyBtn.onclick = function () {
        var url = window.location.origin + "/s/" + c.sharedViewToken;
        if (navigator.clipboard) navigator.clipboard.writeText(url);
        showToast(t("লিংক কপি হয়েছে", "Live link copied"));
      };
    }

    var sendReqBtn = container.querySelector("#btnSendLinkReq");
    if (sendReqBtn) {
      sendReqBtn.onclick = async function () {
        sendReqBtn.disabled = true;
        try {
          var res = await api("/api/ledgers/share", {
            method: "POST",
            body: {
              customerUuid: c.uuid || c.id,
              partyName: c.name,
              partyPhone: c.phone || "",
              partyType: c.partyType || "CUSTOMER",
              partyAddress: c.address || "",
              currencySymbol: app.currency || "৳",
              sendLinkRequest: true
            }
          });
          await pullCloudSync(true);
          showToast(res.partyRegistered
            ? t("২-ওয়ে রিকোয়েস্ট পাঠানো হয়েছে", "2-Way link request sent!")
            : t("এই নম্বরে কোনো TK Pro অ্যাকাউন্ট পাওয়া যায়নি; কোড শেয়ার করুন", "No TK Pro account for this phone yet; share the code instead"));
        } catch (err) {
          sendReqBtn.disabled = false;
          showToast(err.message);
        }
      };
    }

    var addDebitInline = container.querySelector("#btnAddDebitInline");
    if (addDebitInline) addDebitInline.onclick = function () { openTxModal(c, "DEBIT", null); };
    var addCreditInline = container.querySelector("#btnAddCreditInline");
    if (addCreditInline) addCreditInline.onclick = function () { openTxModal(c, "CREDIT", null); };

    var editCustBtn = container.querySelector("#btnEditCust");
    if (editCustBtn) editCustBtn.onclick = function () { openPartyModal(c); };
    var delCustBtn = container.querySelector("#btnDeleteCust");
    if (delCustBtn) {
      delCustBtn.onclick = function () {
        openConfirmModal(
          t("হিসাব মুছে ফেলুন", "Delete Party"),
          t("এই কাস্টমার ও তার সব লেনদেন স্থায়ীভাবে মুছে যাবে।", "This customer and all associated entries will be permanently deleted."),
          t("মুছে ফেলুন", "Delete"),
          async function () {
            if (app.mode === "CLOUD") {
              try {
                await api("/api/ledgers/" + encodeURIComponent(c.id), { method: "DELETE" });
                app.selectedCustomerId = null;
                await pullCloudSync(true);
                showToast(t("হিসাব মুছে ফেলা হয়েছে", "Party deleted"));
              } catch (err) {
                showToast(err.message);
              }
            } else {
              app.customers = app.customers.filter(function (x) { return x.id !== c.id; });
              app.transactions = app.transactions.filter(function (x) { return x.customerId !== c.id; });
              app.selectedCustomerId = null;
              saveLocalLedger();
              render();
              showToast(t("হিসাব মুছে ফেলা হয়েছে", "Party deleted"));
            }
          }
        );
      };
    }

    bindTxCardActions(container, custTxs, c);
  }

  function renderCustomerDetail(root, item, animCls) {
    var copy = uiCopy();
    root.innerHTML = buildCustomerDetailHtml(item, false, animCls);
    var detailBar = document.getElementById("detailBottomBar");
    if (detailBar) {
      detailBar.innerHTML =
        '<div class="detail-sticky-wrap">' +
        '  <div class="glass-card accent-cyan detail-sticky-card">' +
        '    <div class="grid-2-fixed">' +
        '      <button type="button" class="spring-btn spring-ruby" id="btnAddDebit">' + ICONS.arrowUp + "<span>" + esc(copy.debitVerb) + "</span></button>" +
        '      <button type="button" class="spring-btn spring-emerald" id="btnAddCredit">' + ICONS.arrowDown + "<span>" + esc(copy.creditVerb) + "</span></button>" +
        "    </div>" +
        "  </div>" +
        "</div>";
      document.getElementById("btnAddDebit").onclick = function () { openTxModal(item.customer, "DEBIT", null); };
      document.getElementById("btnAddCredit").onclick = function () { openTxModal(item.customer, "CREDIT", null); };
    }
    bindCustomerDetailHandlers(root, item, false);
  }

  function bindTxCardActions(container, txList, fixedCustomer) {
    if (!container) return;
    var custById = {};
    app.customers.forEach(function (c) { custById[c.id] = c; });

    container.querySelectorAll("[data-stop-nav]").forEach(function (el) {
      el.addEventListener("click", function (e) { e.stopPropagation(); });
    });
    container.querySelectorAll("[data-open-cust]").forEach(function (el) {
      el.onclick = function () {
        navigateApp("DASHBOARD", el.getAttribute("data-open-cust"));
      };
    });
    container.querySelectorAll("[data-share-tx]").forEach(function (el) {
      el.onclick = function (e) {
        e.stopPropagation();
        var tid = el.getAttribute("data-share-tx");
        var tx = txList.find(function (x) { return x.id === tid; });
        var cust = fixedCustomer || (tx ? custById[tx.customerId] : null);
        if (tx && cust) shareOnWhatsApp(cust.phone, buildSingleTxMessage(cust, tx));
      };
    });
    container.querySelectorAll("[data-edit-tx]").forEach(function (el) {
      el.onclick = function (e) {
        e.stopPropagation();
        var tid = el.getAttribute("data-edit-tx");
        var tx = txList.find(function (x) { return x.id === tid; });
        var cust = fixedCustomer || (tx ? custById[tx.customerId] : null);
        if (tx && cust) openTxModal(cust, tx.type, tx);
      };
    });
    container.querySelectorAll("[data-del-tx]").forEach(function (el) {
      el.onclick = function (e) {
        e.stopPropagation();
        var tid = el.getAttribute("data-del-tx");
        var tx = txList.find(function (x) { return x.id === tid; });
        if (!tx) return;
        openConfirmModal(
          t("লেনদেন মুছে ফেলুন", "Delete Entry"),
          t("আপনি কি নিশ্চিতভাবে এই লেনদেনটি মুছে ফেলতে চান?", "Are you sure you want to delete this transaction?"),
          t("মুছুন", "Delete"),
          async function () {
            if (app.mode === "CLOUD") {
              try {
                await api("/api/ledgers/" + encodeURIComponent(tx.customerId) + "/transactions/push", {
                  method: "POST",
                  body: { transactions: [{ id: tx.uuid, isDeleted: true }] }
                });
                await pullCloudSync(true);
                showToast(t("লেনদেন মুছে ফেলা হয়েছে", "Entry deleted"));
              } catch (err) {
                showToast(err.message);
              }
            } else {
              app.transactions = app.transactions.filter(function (x) { return x.id !== tid; });
              saveLocalLedger();
              render();
              showToast(t("লেনদেন মুছে ফেলা হয়েছে", "Entry deleted"));
            }
          }
        );
      };
    });
    container.querySelectorAll("[data-confirm-tx]").forEach(function (el) {
      el.onclick = async function (e) {
        e.stopPropagation();
        var txUuid = el.getAttribute("data-confirm-tx");
        var tx = txList.find(function (x) { return x.uuid === txUuid; });
        if (!tx) return;
        try {
          await api("/api/ledgers/" + encodeURIComponent(tx.customerId) + "/transactions/" + encodeURIComponent(txUuid) + "/confirm", {
            method: "POST",
            body: { status: "CONFIRMED" }
          });
          markPendingIdSeen(txUuid);
          await pullCloudSync(true);
          showToast(t("নিশ্চিত করা হয়েছে", "Entry confirmed"));
        } catch (err) {
          showToast(err.message);
        }
      };
    });
    container.querySelectorAll("[data-dispute-tx]").forEach(function (el) {
      el.onclick = async function (e) {
        e.stopPropagation();
        var txUuid = el.getAttribute("data-dispute-tx");
        var tx = txList.find(function (x) { return x.uuid === txUuid; });
        if (!tx) return;
        try {
          await api("/api/ledgers/" + encodeURIComponent(tx.customerId) + "/transactions/" + encodeURIComponent(txUuid) + "/confirm", {
            method: "POST",
            body: { status: "DISPUTED" }
          });
          markPendingIdSeen(txUuid);
          await pullCloudSync(true);
          showToast(t("আপত্তি জানানো হয়েছে", "Marked as disputed"));
        } catch (err) {
          showToast(err.message);
        }
      };
    });
  }

  function renderHistoryListHtml(custById, runningMap) {
    var q = app.historyQuery.trim().toLowerCase();
    var qDigits = toAsciiDigits(q);
    var filtered = app.transactions.filter(function (tx) {
      if (tx.isDeleted) return false;
      if (app.historyTypeFilter !== "ALL" && tx.type !== app.historyTypeFilter) return false;
      if (!q) return true;
      var c = custById[tx.customerId];
      var hay = [c ? c.name : "", c ? c.phone : "", tx.category, tx.note, String(tx.amount)].join(" ").toLowerCase();
      return hay.indexOf(q) !== -1 || (qDigits && toAsciiDigits(hay).indexOf(qDigits) !== -1) || (c && matchesPhoneSearch(c.phone || "", app.historyQuery));
    }).sort(function (a, b) {
      return Number(b.timestamp || 0) - Number(a.timestamp || 0);
    });

    if (filtered.length === 0) {
      return '<div class="glass-card accent-cyan muted" style="text-align:center;padding:30px">' + esc(t("কোনো লেনদেন পাওয়া যায়নি", "No matching transactions")) + "</div>";
    }
    return '<div class="stack">' + filtered.map(function (tx) {
      var c = custById[tx.customerId];
      return renderTransactionCardHtml(tx, c ? c.name : "Party", runningMap[tx.id], true);
    }).join("") + "</div>";
  }

  function renderHistory(root, animCls) {
    var custById = {};
    app.customers.forEach(function (c) { custById[c.id] = c; });
    var runningMap = computeAllRunningBalances();
    var activeCount = app.transactions.filter(function (tx) { return !tx.isDeleted; }).length;
    var copy = uiCopy();

    var html = '<div class="stack' + (animCls || "") + ' history-wrap-desktop">';
    html += '  <div class="row-between"><h2 style="margin:0;font-size:22px;font-weight:800">' + esc(t("লেনদেনের ইতিহাস", "History")) + '</h2><span class="party-count-pill">' + esc(isBn() ? toBnDigits(activeCount) : activeCount) + "</span></div>";
    html += '  <div class="row wrap" style="gap:10px">';
    html += '    <div class="search-box" style="flex:1;min-width:220px">';
    html += '      <span class="search-ico">' + ICONS.search + "</span>";
    html += '      <input class="input" id="histSearchInput" value="' + esc(app.historyQuery) + '" placeholder="' + esc(t("নাম, নম্বর, খাত বা পরিমাণ খুঁজুন...", "Search name, phone, category, or amount...")) + '" />';
    html += "    </div>";
    html += '    <div class="chips">';
    [
      { id: "ALL", label: t("সব", "All"), cls: "" },
      { id: "DEBIT", label: copy.debitVerb, cls: "chip-debit" },
      { id: "CREDIT", label: copy.creditVerb, cls: "chip-credit" }
    ].forEach(function (f) {
      html += '<button class="chip ' + f.cls + (app.historyTypeFilter === f.id ? " active" : "") + '" data-hfilter="' + f.id + '">' + esc(f.label) + "</button>";
    });
    html += "    </div>";
    html += "  </div>";
    html += '  <div id="histListWrap">' + renderHistoryListHtml(custById, runningMap) + "</div>";
    html += "</div>";

    root.innerHTML = html;
    var histWrap = document.getElementById("histListWrap");
    bindTxCardActions(histWrap, app.transactions, null);

    var hSearch = document.getElementById("histSearchInput");
    if (hSearch) {
      hSearch.oninput = function (e) {
        app.historyQuery = e.target.value;
        histWrap.innerHTML = renderHistoryListHtml(custById, runningMap);
        bindTxCardActions(histWrap, app.transactions, null);
      };
    }
    root.querySelectorAll("[data-hfilter]").forEach(function (el) {
      el.onclick = function () {
        app.historyTypeFilter = el.getAttribute("data-hfilter");
        render();
      };
    });
  }

  function exportCsv() {
    var custById = {};
    app.customers.forEach(function (c) { custById[c.id] = c; });
    var lines = ["Date,Party,Phone,PartyType,EntryType,Amount,Category,PaymentMethod,Note,Status"];
    function csvCell(val) {
      return '"' + String(val == null ? "" : val).replace(/"/g, '""') + '"';
    }
    app.transactions
      .filter(function (tx) { return !tx.isDeleted && Boolean(custById[tx.customerId]); })
      .sort(function (a, b) { return Number(b.timestamp || 0) - Number(a.timestamp || 0); })
      .forEach(function (tx) {
        var c = custById[tx.customerId];
        lines.push([
          csvCell(new Date(Number(tx.timestamp || Date.now())).toISOString().slice(0, 10)),
          csvCell(c.name),
          csvCell(c.phone || ""),
          csvCell(c.partyType || "CUSTOMER"),
          csvCell(tx.type),
          tx.amount,
          csvCell(tx.category || ""),
          csvCell(tx.paymentMethod || ""),
          csvCell(tx.note || ""),
          csvCell(tx.syncStatus || "LOCAL")
        ].join(","));
      });
    var blob = new Blob(["\uFEFF" + lines.join("\n")], { type: "text/csv;charset=utf-8" });
    var url = URL.createObjectURL(blob);
    var a = document.createElement("a");
    a.href = url;
    a.download = "tkpro-ledger-" + new Date().toISOString().slice(0, 10) + ".csv";
    a.click();
    setTimeout(function () { URL.revokeObjectURL(url); }, 5000);
  }

  function renderSettings(root, animCls) {
    var copy = uiCopy();
    var hasNotifApi = typeof Notification !== "undefined";
    var notifPerm = hasNotifApi ? Notification.permission : "denied";
    var html = '<div class="stack' + (animCls || "") + '">';
    html += '<h2 style="margin:0 auto;width:100%;max-width:980px;font-size:22px;font-weight:800">' + esc(t("সেটিংস", "Settings")) + "</h2>";
    html += '<div class="settings-grid">';

    html += '<div class="glass-card accent-cyan stack">';
    html += '  <div class="row" style="gap:8px"><span class="text-accent">' + (app.darkTheme ? ICONS.moon : ICONS.sun) + '</span><h3 style="margin:0;font-size:16px;font-weight:800">' + esc(t("থিম ও ভাষা", "Appearance & Language")) + "</h3></div>";
    html += '  <div class="grid-2-fixed">';
    html += '    <button type="button" class="chip' + (!app.darkTheme ? " active" : "") + '" id="sThemeLight">' + ICONS.sun + "<span>" + esc(t("ডে-লাইট", "Light Glass")) + "</span></button>";
    html += '    <button type="button" class="chip' + (app.darkTheme ? " active" : "") + '" id="sThemeDark">' + ICONS.moon + "<span>" + esc(t("ডার্ক গ্লাস", "Dark Glass")) + "</span></button>";
    html += "  </div>";
    html += '  <div class="grid-2-fixed">';
    html += '    <button type="button" class="chip' + (isBn() ? " active" : "") + '" id="sLangBn">বাংলা</button>';
    html += '    <button type="button" class="chip' + (!isBn() ? " active" : "") + '" id="sLangEn">English</button>';
    html += "  </div>";
    html += '  <div class="row-between" style="gap:12px;padding:6px 2px">';
    html += '    <div style="min-width:0;flex:1">';
    html += '      <div style="font-size:14.5px;font-weight:700">' + esc(t("কার্ডে দ্রুত অ্যাকশন বাটন", "Card Quick Action Buttons")) + "</div>";
    html += '      <div class="muted" style="font-size:12.5px">' + esc(t("কন্ট্যাক্টের নিচে কল, মেসেজ, ↑, ↓ বাটন দেখান", "Show Call, SMS, ↑, ↓ buttons under each card")) + "</div>";
    html += "    </div>";
    html += '    <button type="button" class="chip' + (app.showCardQuickActions ? " active" : "") + '" id="sToggleCardActions" aria-pressed="' + (app.showCardQuickActions ? "true" : "false") + '" style="flex-shrink:0;min-width:68px">' + esc(app.showCardQuickActions ? t("চালু", "ON") : t("বন্ধ", "OFF")) + "</button>";
    html += "  </div>";
    if (hasNotifApi) {
      var nBtnText = notifPerm === "granted"
        ? t("🔔 নোটিফিকেশন চালু আছে", "🔔 Browser Notifications Enabled")
        : notifPerm === "denied"
          ? t("ব্রাউজার নোটিফিকেশন ব্লকড", "Notifications Blocked in Browser")
          : t("🔔 নতুন এন্ট্রির নোটিফিকেশন চালু করুন", "🔔 Enable Entry Notifications");
      html += '  <button type="button" class="btn-ghost w-full" id="btnEnableBrowserNotif"' + (notifPerm === "granted" || notifPerm === "denied" ? " disabled" : "") + ">" + esc(nBtnText) + "</button>";
    }
    html += "</div>";

    html += '<div class="glass-card accent-cyan stack">';
    html += '  <div class="row" style="gap:8px"><span class="text-accent">' + (isBusinessMode() ? ICONS.storefront : ICONS.person) + '</span><h3 style="margin:0;font-size:16px;font-weight:800">' + esc(t("প্রোফাইল ও অ্যাকাউন্ট মোড", "Profile & Mode")) + "</h3></div>";
    if (app.mode === "CLOUD" && !app.ownerPhone) {
      html += '  <div class="inline-hint-box amber"><span>' + esc(t("আপনার মোবাইল নম্বর যুক্ত নেই — নম্বর দিলে অন্যরা আপনাকে খুঁজে পাবে।", "Add your phone number so other TK Pro users can find and sync with you.")) + "</span></div>";
    }
    html += '  <div class="seg">';
    html += '    <button type="button" class="seg-btn ' + (isBusinessMode() ? "active-neutral" : "") + '" id="sModeBiz">' + esc(t("ব্যবসা / দোকান", "Business")) + "</button>";
    html += '    <button type="button" class="seg-btn ' + (!isBusinessMode() ? "active-neutral" : "") + '" id="sModeInd">' + esc(t("ব্যক্তিগত হিসাব", "Personal")) + "</button>";
    html += "  </div>";
    html += '  <div><label class="field-label">' + esc(copy.ownerNameLabel) + '</label><input class="input" id="sBizName" value="' + esc(app.businessName) + '" placeholder="' + esc(copy.ownerNamePlaceholder) + '" /></div>';
    html += '  <div class="grid-2">';
    html += '    <div><label class="field-label">' + esc(t("WhatsApp / ফোন নম্বর", "WhatsApp / Phone")) + '</label><input class="input" id="sPhone" type="tel" value="' + esc(app.ownerPhone) + '" placeholder="017XXXXXXXX" /></div>';
    html += '    <div><label class="field-label">' + esc(t("মুদ্রার চিহ্ন", "Currency Symbol")) + '</label><input class="input" id="sCurr" value="' + esc(app.currency) + '" /></div>';
    html += "  </div>";
    html += '  <button class="spring-btn spring-cyan w-full" id="btnSaveProfile">' + esc(t("প্রোফাইল সেভ করুন", "Save Profile")) + "</button>";
    html += "</div>";

    if (app.mode === "CLOUD") {
      html += '<div class="glass-card accent-emerald stack">';
      html += '  <div class="row-between wrap"><div class="row" style="gap:8px"><span class="text-credit">' + ICONS.link + '</span><h3 style="margin:0;font-size:16px;font-weight:800">' + esc(t("২-ওয়ে পার্টি সিঙ্ক (ফ্রি ক্লাউড)", "2-Way Party Sync (Free Cloud)")) + '</h3></div><span class="pill pill-ok">' + esc((app.user && app.user.email) || "") + "</span></div>";
      html += '  <div class="row"><input class="input" id="sInviteCode" placeholder="' + esc(t("৬-অক্ষরের ইনভাইট কোড", "Enter 6-char invite code")) + '" /><button class="spring-btn spring-gold compact" id="btnJoinCode" style="flex-shrink:0">' + esc(t("যুক্ত করুন", "Join")) + "</button></div>";
      html += '  <div class="grid-2-fixed">';
      html += '    <button class="spring-btn spring-emerald" id="btnSyncNowSettings">' + ICONS.sync + "<span>" + esc(t("সিঙ্ক করুন", "Sync Now")) + "</span></button>";
      html += '    <button class="spring-btn spring-neutral" id="btnSignOut">' + esc(t("লগআউট", "Sign Out")) + "</button>";
      html += "  </div>";
      html += "</div>";
    } else {
      html += '<div class="glass-card accent-emerald stack">';
      html += '  <div class="row" style="gap:8px"><span class="text-credit">' + ICONS.link + '</span><h3 style="margin:0;font-size:16px;font-weight:800">' + esc(t("২-ওয়ে পার্টি সিঙ্ক ও ক্লাউড", "Connect Cloud Account")) + "</h3></div>";
      html += '  <p class="muted" style="margin:0">' + esc(t("Google অ্যাকাউন্ট বা Android কোড দিয়ে সব ডিভাইসে একসাথে হিসাব রাখুন।", "Sign in with Google or an Android login code to sync across devices.")) + "</p>";
      html += '  <button class="spring-btn spring-emerald w-full" id="btnSwitchWelcome">' + esc(t("লগইন স্ক্রিনে যান", "Go to Sign In")) + "</button>";
      html += "</div>";
    }

    html += '<div class="glass-card accent-cyan stack">';
    html += '  <h3 style="margin:0;font-size:16px;font-weight:800">' + esc(t("কাস্টম খাত ও পেমেন্ট মাধ্যম", "Categories & Payment Methods")) + "</h3>";
    html += '  <div><label class="field-label">' + esc(t("লেনদেনের খাত", "Categories")) + "</label>";
    html += '    <div class="tag-list">' + app.customCategories.map(function (c, i) {
      return '<span class="tag-pill">' + esc(c) + '<button type="button" class="tag-del" data-del-cat="' + i + '">' + ICONS.x + "</button></span>";
    }).join("") + "</div>";
    html += '    <div class="row mt-8"><input class="input" id="sNewCat" placeholder="' + esc(t("নতুন খাত যোগ করুন", "Add category")) + '" /><button class="spring-btn spring-cyan compact" id="btnAddCat" style="flex-shrink:0">' + esc(t("যোগ", "Add")) + "</button></div>";
    html += "  </div>";
    html += '  <div><label class="field-label">' + esc(t("পেমেন্ট মাধ্যম", "Payment Methods")) + "</label>";
    html += '    <div class="tag-list">' + app.paymentMethods.map(function (m, i) {
      return '<span class="tag-pill">' + esc(m) + (app.paymentMethods.length > 1 ? '<button type="button" class="tag-del" data-del-pm="' + i + '">' + ICONS.x + "</button>" : "") + "</span>";
    }).join("") + "</div>";
    html += '    <div class="row mt-8"><input class="input" id="sNewPm" placeholder="' + esc(t("নতুন মাধ্যম (যেমন: Rocket)", "Add method (e.g. Rocket)")) + '" /><button class="spring-btn spring-cyan compact" id="btnAddPm" style="flex-shrink:0">' + esc(t("যোগ", "Add")) + "</button></div>";
    html += "  </div>";
    html += "</div>";

    html += '<div class="glass-card accent-cyan stack">';
    html += '  <h3 style="margin:0;font-size:16px;font-weight:800">' + esc(t("ডেটা ব্যাকআপ ও এক্সপোর্ট", "Backup, Restore & CSV")) + "</h3>";
    html += '  <div class="grid-2">';
    html += '    <button class="btn-ghost" id="btnExportJson">' + esc(t("JSON ডাউনলোড", "Export JSON")) + "</button>";
    html += '    <button class="btn-ghost" id="btnExportCsv">' + esc(t("CSV (Excel) ডাউনলোড", "Export CSV")) + "</button>";
    html += "  </div>";
    html += '  <label class="spring-btn spring-neutral w-full" style="cursor:pointer">' + esc(app.mode === "CLOUD" ? t("JSON ব্যাকআপ ক্লাউডে আপলোড করুন", "Import JSON into Cloud") : t("JSON ব্যাকআপ আপলোড করুন", "Import JSON Backup")) + '<input type="file" id="inputImportJson" accept=".json,application/json" style="display:none" /></label>';
    html += "</div>";
    html += "</div>";
    html += "</div>";

    root.innerHTML = html;

    document.getElementById("sThemeLight").onclick = function () { app.darkTheme = false; saveShellState(); render(); };
    document.getElementById("sThemeDark").onclick = function () { app.darkTheme = true; saveShellState(); render(); };
    document.getElementById("sLangBn").onclick = function () { app.language = "BN"; saveShellState(); render(); };
    document.getElementById("sLangEn").onclick = function () { app.language = "EN"; saveShellState(); render(); };

    var sToggleCard = document.getElementById("sToggleCardActions");
    if (sToggleCard) {
      sToggleCard.onclick = function () {
        app.showCardQuickActions = !app.showCardQuickActions;
        saveShellState();
        render({ animate: false });
      };
    }

    var btnNotif = document.getElementById("btnEnableBrowserNotif");
    if (btnNotif && typeof Notification !== "undefined" && Notification.permission === "default") {
      btnNotif.onclick = async function () {
        try {
          var perm = await Notification.requestPermission();
          if (perm === "granted") showToast(t("🔔 নোটিফিকেশন চালু হয়েছে", "🔔 Notifications enabled"));
          render({ animate: false });
        } catch (_) {}
      };
    }

    document.getElementById("sModeBiz").onclick = function () {
      app.accountType = "BUSINESS";
      if (isUsingDefaultCategories(app.customCategories)) app.customCategories = getActiveDefaultCategories().slice();
      saveShellState();
      render({ animate: false });
    };
    document.getElementById("sModeInd").onclick = function () {
      app.accountType = "INDIVIDUAL";
      if (isUsingDefaultCategories(app.customCategories)) app.customCategories = getActiveDefaultCategories().slice();
      saveShellState();
      render({ animate: false });
    };

    document.getElementById("btnAddCat").onclick = function () {
      var val = (document.getElementById("sNewCat").value || "").trim().slice(0, 40);
      if (val && app.customCategories.indexOf(val) === -1) {
        app.customCategories.push(val);
        saveShellState();
        render();
      }
    };
    document.getElementById("btnAddPm").onclick = function () {
      var val = (document.getElementById("sNewPm").value || "").trim().toUpperCase().slice(0, 20);
      if (val && app.paymentMethods.indexOf(val) === -1) {
        app.paymentMethods.push(val);
        saveShellState();
        render();
      }
    };
    root.querySelectorAll("[data-del-cat]").forEach(function (el) {
      el.onclick = function () {
        app.customCategories.splice(Number(el.getAttribute("data-del-cat")), 1);
        saveShellState();
        render();
      };
    });
    root.querySelectorAll("[data-del-pm]").forEach(function (el) {
      el.onclick = function () {
        var idx = Number(el.getAttribute("data-del-pm"));
        if (app.paymentMethods.length > 1) {
          app.paymentMethods.splice(idx, 1);
          saveShellState();
          render();
        }
      };
    });

    document.getElementById("btnSaveProfile").onclick = async function () {
      app.businessName = (document.getElementById("sBizName").value || "").trim();
      app.ownerPhone = (document.getElementById("sPhone").value || "").trim();
      app.currency = (document.getElementById("sCurr").value || "৳").trim() || "৳";
      if (app.mode === "CLOUD") {
        try {
          await api("/api/profile", {
            method: "POST",
            body: {
              phone: app.ownerPhone,
              businessName: app.businessName,
              currencySymbol: app.currency
            }
          });
        } catch (err) {
          showToast(err.message);
          return;
        }
      }
      saveShellState();
      render();
      showToast(t("প্রোফাইল সেভ হয়েছে", "Profile saved"));
    };

    var btnJoin = document.getElementById("btnJoinCode");
    if (btnJoin) {
      btnJoin.onclick = async function () {
        var code = (document.getElementById("sInviteCode").value || "").trim().toUpperCase();
        if (code.length < 4) return showToast(t("সঠিক কোড দিন", "Enter a valid code"));
        try {
          await api("/api/ledgers/join", {
            method: "POST",
            body: { inviteCode: code, partyCustomerUuid: uuid() }
          });
          await pullCloudSync(true);
          showToast(t("২-ওয়ে খাতা যুক্ত হয়েছে", "Linked 2-way ledger"));
        } catch (err) {
          showToast(err.message);
        }
      };
    }

    var btnSyncSettings = document.getElementById("btnSyncNowSettings");
    if (btnSyncSettings) btnSyncSettings.onclick = function () { pullCloudSync(false); };

    var btnSwitch = document.getElementById("btnSwitchWelcome");
    if (btnSwitch) {
      btnSwitch.onclick = function () {
        app.mode = "WELCOME";
        render();
      };
    }

    document.getElementById("btnExportCsv").onclick = exportCsv;

    document.getElementById("btnExportJson").onclick = function () {
      var idMap = {};
      var numericCustomers = app.customers.map(function (c, i) {
        var numId = i + 1;
        idMap[c.id] = numId;
        return {
          id: numId,
          uuid: c.uuid || c.id,
          name: c.name,
          phone: c.phone || "",
          partyType: c.partyType || "CUSTOMER",
          address: c.address || "",
          createdAt: c.updatedAt || Date.now(),
          updatedAt: c.updatedAt || Date.now()
        };
      });
      var numericTxs = app.transactions
        .filter(function (tx) { return !tx.isDeleted && Boolean(idMap[tx.customerId]); })
        .map(function (tx, i) {
          return {
            id: i + 1,
            uuid: tx.uuid || tx.id,
            customerId: idMap[tx.customerId],
            type: tx.type,
            amount: tx.amount,
            category: tx.category || "",
            paymentMethod: tx.paymentMethod || "",
            note: tx.note || "",
            timestamp: tx.timestamp || Date.now(),
            updatedAt: tx.updatedAt || Date.now()
          };
        });
      var backup = {
        app: "TallyKhata Pro",
        version: 2,
        exportedAt: Date.now(),
        settings: {
          accountType: app.accountType,
          showCardQuickActions: Boolean(app.showCardQuickActions),
          businessName: app.businessName,
          ownerPhone: app.ownerPhone,
          currencySymbol: app.currency,
          language: app.language,
          customCategories: app.customCategories,
          paymentMethods: app.paymentMethods
        },
        customers: numericCustomers,
        transactions: numericTxs
      };
      var blob = new Blob([JSON.stringify(backup, null, 2)], { type: "application/json" });
      var url = URL.createObjectURL(blob);
      var a = document.createElement("a");
      a.href = url;
      a.download = "tkpro-backup-" + new Date().toISOString().slice(0, 10) + ".json";
      a.click();
      setTimeout(function () { URL.revokeObjectURL(url); }, 5000);
    };

    document.getElementById("inputImportJson").onchange = function (e) {
      var file = e.target.files && e.target.files[0];
      if (!file) return;
      var reader = new FileReader();
      reader.onload = async function () {
        try {
          var obj = JSON.parse(String(reader.result || "{}"));
          var rawCusts = Array.isArray(obj.customers) ? obj.customers : [];
          var rawTxs = Array.isArray(obj.transactions) ? obj.transactions : [];
          if (obj.settings && Array.isArray(obj.settings.customCategories) && obj.settings.customCategories.length > 0) {
            app.customCategories = obj.settings.customCategories;
          }
          if (obj.settings && Array.isArray(obj.settings.paymentMethods) && obj.settings.paymentMethods.length > 0) {
            app.paymentMethods = obj.settings.paymentMethods;
          }
          if (obj.settings && obj.settings.accountType) {
            app.accountType = obj.settings.accountType;
          }
          saveShellState();

          var oldToNew = {};
          var parsedCusts = rawCusts.map(function (c) {
            var nid = String(c.uuid || c.id || uuid());
            oldToNew[String(c.id)] = nid;
            return {
              id: nid,
              uuid: nid,
              isOwner: true,
              name: c.name || "Customer",
              phone: c.phone || "",
              partyType: c.partyType === "SUPPLIER" ? "SUPPLIER" : "CUSTOMER",
              address: c.address || "",
              sharedLinkStatus: c.sharedLinkStatus || "LOCAL",
              updatedAt: Number(c.updatedAt || Date.now())
            };
          });
          var parsedTxs = rawTxs
            .filter(function (tx) { return Boolean(oldToNew[String(tx.customerId)]); })
            .map(function (tx) {
              var tid = String(tx.uuid || tx.id || uuid());
              return {
                id: tid,
                uuid: tid,
                customerId: oldToNew[String(tx.customerId)],
                type: String(tx.type || "DEBIT").toUpperCase() === "CREDIT" ? "CREDIT" : "DEBIT",
                amount: Number(tx.amount || 0),
                category: tx.category || "",
                paymentMethod: tx.paymentMethod || "",
                note: tx.note || "",
                timestamp: Number(tx.timestamp || Date.now()),
                updatedAt: Number(tx.updatedAt || Date.now()),
                syncStatus: "LOCAL"
              };
            });

          if (app.mode === "CLOUD") {
            showToast(t("ক্লাউডে ব্যাকআপ আপলোড হচ্ছে...", "Uploading backup to cloud..."));
            var txByCust = {};
            parsedTxs.forEach(function (tx) {
              if (!txByCust[tx.customerId]) txByCust[tx.customerId] = [];
              txByCust[tx.customerId].push({
                id: tx.uuid,
                type: tx.type,
                amount: tx.amount,
                category: tx.category,
                paymentMethod: tx.paymentMethod,
                note: tx.note,
                timestamp: tx.timestamp
              });
            });
            for (var i = 0; i < parsedCusts.length; i++) {
              var c = parsedCusts[i];
              var cTxs = txByCust[c.id] || [];
              await api("/api/ledgers/share", {
                method: "POST",
                body: {
                  customerUuid: c.uuid,
                  partyName: c.name,
                  partyPhone: c.phone || "",
                  partyType: c.partyType || "CUSTOMER",
                  partyAddress: c.address || "",
                  currencySymbol: app.currency || "৳",
                  sendLinkRequest: false,
                  transactions: cTxs.slice(0, 300)
                }
              });
            }
            await pullCloudSync(true);
            showToast(t("ব্যাকআপ ক্লাউডে ইম্পোর্ট সম্পন্ন", "Backup uploaded to Cloud"));
          } else {
            app.customers = parsedCusts;
            app.transactions = parsedTxs;
            saveLocalLedger();
            render();
            showToast(t("ব্যাকআপ ইম্পোর্ট সম্পন্ন", "Backup imported"));
          }
        } catch (err) {
          showToast(err && err.message ? err.message : t("ফাইল পড়া যায়নি", "Invalid JSON backup file"));
        }
      };
      reader.readAsText(file);
    };

    var btnOut = document.getElementById("btnSignOut");
    if (btnOut) {
      btnOut.onclick = function () {
        clearCloudSession();
        render();
      };
    }
  }

  function render(opts) {
    applyThemeAndBars();
    var root = document.getElementById("appRoot");
    if (!root) return;

    var routeKey = app.mode + "|" + app.tab + "|" + (isDesktopViewport() ? "D" : "M") + "|" + (app.selectedCustomerId || "");
    var shouldAnimate = (!opts || opts.animate !== false) && (routeKey !== app.lastRouteKey);
    var animCls = shouldAnimate ? " card-anim" : "";
    app.lastRouteKey = routeKey;

    if (app.mode === "WELCOME") {
      renderWelcome(root, animCls);
      return;
    }

    var statsList = computeCustomerStats();
    var summary = computeSummary(statsList);

    if (!isDesktopViewport() && app.selectedCustomerId) {
      var found = statsList.find(function (s) { return s.customer.id === app.selectedCustomerId; });
      if (found) {
        renderCustomerDetail(root, found, animCls);
        return;
      }
      app.selectedCustomerId = null;
    }

    if (app.tab === "HISTORY") {
      renderHistory(root, animCls);
    } else if (app.tab === "SETTINGS") {
      renderSettings(root, animCls);
    } else {
      renderDashboard(root, statsList, summary, animCls);
    }
  }

  function toggleLang() {
    app.language = isBn() ? "EN" : "BN";
    if (isUsingDefaultCategories(app.customCategories)) app.customCategories = getActiveDefaultCategories().slice();
    saveShellState();
    render({ animate: false });
  }

  function toggleTheme() {
    app.darkTheme = !app.darkTheme;
    saveShellState();
    render({ animate: false });
  }

  function triggerSync() {
    if (app.mode === "CLOUD") pullCloudSync(false);
    else showToast(t("অফলাইন মোডে চালু আছে", "Running in offline browser mode"));
  }

  async function boot() {
    loadPersisted();
    app.lastCloudSig = computeCloudDataSignature();
    if ("serviceWorker" in navigator) {
      navigator.serviceWorker.register("/sw.js").catch(function () {});
    }
    var btnLangEl = document.getElementById("btnLang");
    if (btnLangEl) btnLangEl.onclick = toggleLang;
    var btnThemeEl = document.getElementById("btnTheme");
    if (btnThemeEl) btnThemeEl.onclick = toggleTheme;
    var btnTopSettingsEl = document.getElementById("btnTopSettings");
    if (btnTopSettingsEl) {
      btnTopSettingsEl.onclick = function () {
        if (app.mode === "WELCOME") return;
        if (!app.selectedCustomerId && app.tab === "SETTINGS") {
          navigateApp("DASHBOARD", null);
        } else {
          navigateApp("SETTINGS", null);
        }
      };
    }
    var brandHomeEl = document.getElementById("brandHomeBtn");
    if (brandHomeEl) {
      brandHomeEl.onclick = function () {
        if (app.mode === "WELCOME") return;
        navigateApp("DASHBOARD", null);
      };
    }
    var fabEl = document.getElementById("fabAddCustomer");
    if (fabEl) fabEl.onclick = function () { openPartyModal(null); };

    if (window.history && history.replaceState && history.pushState) {
      try {
        history.replaceState({ tkpro: 1, sentinel: true }, "", "#home");
        history.pushState(currentNavState(false), "", buildNavHash());
      } catch (_) {}
      window.addEventListener("popstate", function (e) {
        if (ignoreNextPopstate) {
          ignoreNextPopstate = false;
          return;
        }
        var mRoot = document.getElementById("modalRoot");
        if (mRoot && mRoot.innerHTML && mRoot.innerHTML.trim()) {
          closeModal(true);
          return;
        }
        hasModalHistoryEntry = false;
        isHandlingPopstate = true;
        try {
          if (e.state && e.state.sentinel) {
            if (app.searchQuery && app.tab === "DASHBOARD" && !app.selectedCustomerId) {
              app.searchQuery = "";
              try { history.pushState(currentNavState(false), "", buildNavHash()); } catch (_) {}
              render({ animate: false });
              return;
            }
            if (Date.now() - lastExitBackAt < 2200) {
              history.back();
              return;
            }
            lastExitBackAt = Date.now();
            showToast(t("বের হতে আরেকবার ব্যাক চাপুন", "Press back again to exit"));
            try { history.pushState(currentNavState(false), "", buildNavHash()); } catch (_) {}
            return;
          }
          if (e.state && e.state.tkpro) {
            app.tab = e.state.tab || "DASHBOARD";
            app.selectedCustomerId = e.state.selectedCustomerId || null;
            render({ animate: true });
          } else {
            app.tab = "DASHBOARD";
            app.selectedCustomerId = null;
            render({ animate: true });
          }
        } finally {
          isHandlingPopstate = false;
        }
      });
    }

    if (window.matchMedia) {
      var mq = window.matchMedia("(min-width: 960px)");
      var onMqChange = function () { render({ animate: false }); };
      if (mq.addEventListener) mq.addEventListener("change", onMqChange);
      else if (mq.addListener) mq.addListener(onMqChange);
    }
    document.addEventListener("keydown", function (e) {
      if (e.key === "Escape") closeModal();
    });
    document.addEventListener("visibilitychange", function () {
      if (document.visibilityState === "visible" && app.mode === "CLOUD" && app.sessionToken) {
        if (Date.now() - app.lastSilentPullAt > 5000) {
          pullCloudSync(true);
        }
      }
    });
    window.addEventListener("online", function () {
      if (app.mode === "CLOUD" && app.sessionToken) pullCloudSync(true);
      else updateSyncChipsInPlace();
    });
    window.addEventListener("offline", function () {
      updateSyncChipsInPlace();
    });

    try {
      var cfg = await api("/api/config");
      app.googleWebClientId = (cfg && cfg.googleWebClientId) || "";
    } catch (_) {}

    render({ animate: true });
    if (app.mode === "CLOUD" && app.sessionToken) {
      ensureCloudPolling();
      await pullCloudSync(true);
      maybePromptMissingPhone();
    }
  }

  boot();
})();
`;
