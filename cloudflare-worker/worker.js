/**
 * TK Pro — 2-Way Party Sync & Live Read-Only Web Statement Worker (Cloudflare Workers + D1)
 */

const MAX_BODY_BYTES = 256 * 1024;
const SESSION_TTL_MS = 90 * 24 * 60 * 60 * 1000;
const BENGALI_DIGITS = ["০", "১", "২", "৩", "৪", "৫", "৬", "৭", "৮", "৯"];
const INVITE_ALPHABET = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789";

function jsonResponse(data, status = 200) {
  return new Response(JSON.stringify(data), {
    status,
    headers: {
      "Content-Type": "application/json; charset=utf-8",
      "Cache-Control": "no-store",
      "Access-Control-Allow-Origin": "*",
      "Access-Control-Allow-Methods": "GET, POST, OPTIONS",
      "Access-Control-Allow-Headers": "Content-Type, Authorization"
    }
  });
}

function errorResponse(message, status = 400, code = "BAD_REQUEST") {
  return jsonResponse({ ok: false, error: message, code }, status);
}

function normalizePhone(raw) {
  if (!raw || typeof raw !== "string") return "";
  let ascii = "";
  for (const ch of raw) {
    const code = ch.charCodeAt(0);
    if (code >= 0x09e6 && code <= 0x09ef) {
      ascii += String.fromCharCode(48 + (code - 0x09e6));
    } else if (ch >= "0" && ch <= "9") {
      ascii += ch;
    }
  }
  if (!ascii) return "";
  if (ascii.startsWith("00")) ascii = ascii.slice(2);
  if (ascii.startsWith("01") && ascii.length === 11) {
    return "880" + ascii.slice(1);
  }
  if (ascii.startsWith("8801") && ascii.length === 13) {
    return ascii;
  }
  return ascii;
}

function flipPerspective(type) {
  return type === "DEBIT" ? "CREDIT" : "DEBIT";
}

function toPerspectiveForUser(row, ledger, userId) {
  const isOwner = ledger.owner_user_id === userId;
  return isOwner ? row.owner_perspective_type : flipPerspective(row.owner_perspective_type);
}

function toOwnerPerspectiveFromUser(txType, ledger, userId) {
  const normalized = String(txType || "").trim().toUpperCase();
  if (normalized !== "DEBIT" && normalized !== "CREDIT") return null;
  const isOwner = ledger.owner_user_id === userId;
  return isOwner ? normalized : flipPerspective(normalized);
}

function randomBase64Url(byteLen = 18) {
  const bytes = new Uint8Array(byteLen);
  crypto.getRandomValues(bytes);
  let bin = "";
  for (const b of bytes) bin += String.fromCharCode(b);
  return btoa(bin).replace(/\+/g, "-").replace(/\//g, "_").replace(/=+$/, "");
}

function randomInviteCode() {
  const bytes = new Uint8Array(6);
  crypto.getRandomValues(bytes);
  let out = "";
  for (const b of bytes) {
    out += INVITE_ALPHABET[b % INVITE_ALPHABET.length];
  }
  return out;
}

function base64UrlEncodeBytes(bytes) {
  let bin = "";
  for (const b of bytes) bin += String.fromCharCode(b);
  return btoa(bin).replace(/\+/g, "-").replace(/\//g, "_").replace(/=+$/, "");
}

function base64UrlDecodeBytes(str) {
  const padded = str.replace(/-/g, "+").replace(/_/g, "/") + "===".slice((str.length + 3) % 4);
  const bin = atob(padded);
  const bytes = new Uint8Array(bin.length);
  for (let i = 0; i < bin.length; i++) bytes[i] = bin.charCodeAt(i);
  return bytes;
}

async function getHmacKey(secret) {
  if (!secret || secret.length < 16) {
    throw new Error("Server SESSION_SECRET is not configured");
  }
  const keyBytes = new TextEncoder().encode(secret);
  return crypto.subtle.importKey(
    "raw",
    keyBytes,
    { name: "HMAC", hash: "SHA-256" },
    false,
    ["sign", "verify"]
  );
}

async function signSessionToken(payload, secret) {
  const key = await getHmacKey(secret);
  const body = base64UrlEncodeBytes(new TextEncoder().encode(JSON.stringify(payload)));
  const sig = await crypto.subtle.sign("HMAC", key, new TextEncoder().encode(body));
  return `${body}.${base64UrlEncodeBytes(new Uint8Array(sig))}`;
}

async function verifySessionToken(token, secret) {
  if (!token || typeof token !== "string") return null;
  const dotIdx = token.indexOf(".");
  if (dotIdx <= 0 || dotIdx >= token.length - 1) return null;
  const body = token.slice(0, dotIdx);
  const sigStr = token.slice(dotIdx + 1);
  try {
    const key = await getHmacKey(secret);
    const sigBytes = base64UrlDecodeBytes(sigStr);
    const ok = await crypto.subtle.verify(
      "HMAC",
      key,
      sigBytes,
      new TextEncoder().encode(body)
    );
    if (!ok) return null;
    const jsonStr = new TextDecoder().decode(base64UrlDecodeBytes(body));
    const parsed = JSON.parse(jsonStr);
    if (!parsed?.uid || !parsed?.exp || Date.now() > parsed.exp) return null;
    return parsed;
  } catch {
    return null;
  }
}

async function readBoundedJson(request) {
  const cl = Number(request.headers.get("Content-Length") || "0");
  if (Number.isFinite(cl) && cl > MAX_BODY_BYTES) {
    throw { status: 413, message: "Request body too large" };
  }
  const raw = await request.text();
  if (raw.length > MAX_BODY_BYTES) {
    throw { status: 413, message: "Request body too large" };
  }
  if (!raw.trim()) return {};
  try {
    return JSON.parse(raw);
  } catch {
    throw { status: 400, message: "Invalid JSON body" };
  }
}

async function requireAuthUser(request, env) {
  const auth = request.headers.get("Authorization") || "";
  if (!auth.startsWith("Bearer ")) {
    throw { status: 401, message: "Missing bearer token" };
  }
  const token = auth.slice(7).trim();
  const verified = await verifySessionToken(token, env.SESSION_SECRET);
  if (!verified) {
    throw { status: 401, message: "Invalid or expired session token" };
  }
  const user = await env.DB.prepare("SELECT * FROM users WHERE id = ?").bind(verified.uid).first();
  if (!user) {
    throw { status: 401, message: "Account not found" };
  }
  return user;
}

function escapeHtml(str) {
  return String(str ?? "")
    .replace(/&/g, "&amp;")
    .replace(/</g, "&lt;")
    .replace(/>/g, "&gt;")
    .replace(/"/g, "&quot;")
    .replace(/'/g, "&#39;");
}

function formatIndianPaise(paise) {
  const absPaise = Math.abs(Math.trunc(paise));
  const whole = Math.floor(absPaise / 100);
  const frac = absPaise % 100;
  const s = String(whole);
  let grouped = s;
  if (s.length > 3) {
    const last3 = s.slice(-3);
    let rem = s.slice(0, -3);
    const parts = [];
    while (rem.length > 2) {
      parts.unshift(rem.slice(-2));
      rem = rem.slice(0, -2);
    }
    if (rem.length > 0) parts.unshift(rem);
    grouped = parts.join(",") + "," + last3;
  }
  if (frac === 0) return grouped;
  return `${grouped}.${String(frac).padStart(2, "0")}`;
}

function toBnDigits(str) {
  let out = "";
  for (const ch of String(str)) {
    out += ch >= "0" && ch <= "9" ? BENGALI_DIGITS[ch.charCodeAt(0) - 48] : ch;
  }
  return out;
}

function formatDateReadable(ts) {
  try {
    return new Date(Number(ts)).toISOString().slice(0, 10);
  } catch {
    return "";
  }
}

function renderPublicStatementHtml(ledger, transactions) {
  let totalDebit = 0;
  let totalCredit = 0;
  const visibleTxs = [];

  for (const tx of transactions) {
    if (tx.is_deleted) continue;
    visibleTxs.push(tx);
    if (tx.owner_perspective_type === "DEBIT") {
      totalDebit += Number(tx.amount_paise || 0);
    } else {
      totalCredit += Number(tx.amount_paise || 0);
    }
  }

  const net = totalDebit - totalCredit;
  const currency = escapeHtml(ledger.currency_symbol || "৳");
  const absNetFormatted = formatIndianPaise(Math.abs(net));
  const statusLabel = net > 0
    ? { bn: "বাকি / প্রাপ্য", en: "Due Balance", color: "#dc2626", bg: "#fee2e2" }
    : net < 0
      ? { bn: "অগ্রিম জমা", en: "Advance Credit", color: "#059669", bg: "#d1fae5" }
      : { bn: "পরিশোধিত", en: "Settled", color: "#0284c7", bg: "#e0f2fe" };

  const ownerDisplay = escapeHtml(ledger.owner_display_name || "Shop");
  const partyDisplay = escapeHtml(ledger.party_name || "Customer");
  const inviteCode = escapeHtml(ledger.invite_code);
  const deepLink = `tkpro://join?code=${encodeURIComponent(ledger.invite_code)}`;

  const rowsHtml = visibleTxs.length === 0
    ? `<tr><td colspan="4" class="empty">এখনো কোনো লেনদেন যুক্ত হয়নি • No transactions yet</td></tr>`
    : visibleTxs.map((tx) => {
        const isDebit = tx.owner_perspective_type === "DEBIT";
        const typeLabel = isDebit ? "বাকি যুক্ত / Due Added" : "জমা / Paid";
        const typeColor = isDebit ? "#dc2626" : "#059669";
        const amountStr = `${currency} ${formatIndianPaise(tx.amount_paise)}`;
        const badge = tx.confirmation_status === "CONFIRMED"
          ? `<span class="badge ok">✓ Confirmed</span>`
          : tx.confirmation_status === "DISPUTED"
            ? `<span class="badge warn">! Disputed</span>`
            : `<span class="badge pending">Pending</span>`;
        const details = [tx.category, tx.payment_method, tx.note]
          .filter(Boolean)
          .map(escapeHtml)
          .join(" • ");
        return `
          <tr>
            <td>${escapeHtml(formatDateReadable(tx.tx_timestamp))}</td>
            <td><strong style="color:${typeColor}">${typeLabel}</strong><div class="sub">${details || "-"}</div></td>
            <td style="text-align:right;font-weight:700;color:${typeColor}">${amountStr}</td>
            <td style="text-align:center">${badge}</td>
          </tr>
        `;
      }).join("");

  return `<!DOCTYPE html>
<html lang="bn">
<head>
  <meta charset="utf-8" />
  <meta name="viewport" content="width=device-width, initial-scale=1" />
  <meta name="robots" content="noindex, nofollow" />
  <title>${ownerDisplay} — ${partyDisplay} | TK Pro Statement</title>
  <style>
    * { box-sizing: border-box; }
    @keyframes fadeUp { from { opacity: 0; transform: translateY(10px); } to { opacity: 1; transform: translateY(0); } }
    body { margin: 0; font-family: -apple-system, BlinkMacSystemFont, "Segoe UI", Roboto, sans-serif; background: radial-gradient(circle at top left, #e0f2fe, #f1f5f9 55%); color: #0f172a; padding: 16px; }
    .card { max-width: 720px; margin: 0 auto; background: #fff; border-radius: 22px; box-shadow: 0 18px 40px rgba(15,23,42,0.10); border: 1px solid #e2e8f0; overflow: hidden; animation: fadeUp 0.38s cubic-bezier(0.22, 1, 0.36, 1) both; }
    .hero { background: linear-gradient(135deg, #0284c7, #1d4ed8 70%, #0f172a); color: #fff; padding: 24px 20px; }
    .hero small { opacity: 0.90; font-size: 13px; display: block; margin-bottom: 4px; }
    .hero h1 { margin: 0; font-size: 24px; letter-spacing: -0.02em; }
    .summary { display: grid; grid-template-columns: repeat(3, 1fr); gap: 10px; padding: 16px 20px; background: #f8fafc; border-bottom: 1px solid #e2e8f0; }
    .stat { background: #fff; padding: 12px 14px; border-radius: 14px; border: 1px solid #e2e8f0; box-shadow: 0 2px 6px rgba(15,23,42,0.03); }
    .stat .lbl { font-size: 11px; color: #64748b; }
    .stat .val { font-size: 16px; font-weight: 700; margin-top: 4px; }
    .cta { padding: 14px 20px; display: flex; flex-wrap: wrap; gap: 10px; align-items: center; justify-content: space-between; background: linear-gradient(90deg, #eff6ff, #f0fdf4); border-bottom: 1px solid #dbeafe; }
    .btn { display: inline-block; padding: 10px 16px; border-radius: 12px; text-decoration: none; font-weight: 600; font-size: 14px; cursor: pointer; border: none; transition: transform 0.15s ease; }
    .btn:active { transform: scale(0.97); }
    .btn-primary { background: linear-gradient(135deg, #0284c7, #059669); color: #fff; }
    .btn-ghost { background: #fff; color: #0f172a; border: 1px solid #cbd5e1; }
    .code-pill { font-family: monospace; font-weight: 700; background: #fff; padding: 4px 10px; border-radius: 8px; border: 1px dashed #0284c7; color: #0369a1; }
    table { width: 100%; border-collapse: collapse; }
    th { text-align: left; font-size: 12px; color: #64748b; padding: 12px 16px; border-bottom: 1px solid #e2e8f0; background: #f8fafc; }
    td { padding: 12px 16px; border-bottom: 1px solid #f1f5f9; font-size: 14px; vertical-align: top; }
    tbody tr { transition: background-color 0.15s ease; }
    tbody tr:hover { background: #f8fafc; }
    .sub { font-size: 12px; color: #64748b; margin-top: 2px; }
    .empty { text-align: center; color: #64748b; padding: 28px; }
    .badge { display: inline-block; padding: 4px 10px; border-radius: 999px; font-size: 11px; font-weight: 600; }
    .badge.ok { background: #dcfce7; color: #166534; }
    .badge.pending { background: #fef9c3; color: #854d0e; }
    .badge.warn { background: #fee2e2; color: #991b1b; }
    .foot { padding: 14px 20px; font-size: 12px; color: #64748b; text-align: center; background: #f8fafc; }
    @media (max-width: 560px) { .summary { grid-template-columns: 1fr; } }
    @media print { body { background: #fff; padding: 0; } .card { box-shadow: none; border: none; } .no-print { display: none !important; } }
  </style>
</head>
<body>
  <div class="card">
    <div class="hero">
      <small>TK Pro Live Statement • ${ownerDisplay}</small>
      <h1>${partyDisplay}</h1>
      ${ledger.owner_phone ? `<small style="margin-top:6px">☎ ${escapeHtml(ledger.owner_phone)}</small>` : ""}
    </div>
    <div class="summary">
      <div class="stat">
        <div class="lbl">${statusLabel.bn} (${statusLabel.en})</div>
        <div class="val" style="color:${statusLabel.color}">${currency} ${absNetFormatted} <span style="font-size:12px">(${currency} ${toBnDigits(absNetFormatted)})</span></div>
      </div>
      <div class="stat">
        <div class="lbl">মোট বাকি • Total Due</div>
        <div class="val">${currency} ${formatIndianPaise(totalDebit)}</div>
      </div>
      <div class="stat">
        <div class="lbl">মোট জমা • Total Paid</div>
        <div class="val" style="color:#059669">${currency} ${formatIndianPaise(totalCredit)}</div>
      </div>
    </div>
    <div class="cta no-print">
      <div>
        <div style="font-size:13px;font-weight:600">TK Pro অ্যাপ আছে? কোড: <span class="code-pill">${inviteCode}</span></div>
        <div style="font-size:12px;color:#475569">2-way sync করতে নিচের বাটনে ট্যাপ করুন</div>
      </div>
      <div style="display:flex;gap:8px;flex-wrap:wrap">
        <a class="btn btn-primary" href="${deepLink}">Connect in TK Pro</a>
        <button class="btn btn-ghost" onclick="window.print()">Print</button>
      </div>
    </div>
    <table>
      <thead>
        <tr>
          <th>তারিখ / Date</th>
          <th>বিবরণ / Details</th>
          <th style="text-align:right">পরিমাণ / Amount</th>
          <th style="text-align:center">অবস্থা / Status</th>
        </tr>
      </thead>
      <tbody>${rowsHtml}</tbody>
    </table>
    <div class="foot">Live view-only statement powered by TK Pro • Invite Code: ${inviteCode}</div>
  </div>
</body>
</html>`;
}

function serializeLedgerForUser(ledger, userId) {
  const isOwner = ledger.owner_user_id === userId;
  return {
    ledgerId: ledger.id,
    isOwner,
    ownerUserId: ledger.owner_user_id,
    ownerDisplayName: ledger.owner_display_name,
    ownerPhone: ledger.owner_phone,
    partyName: ledger.party_name,
    partyPhone: ledger.party_phone_normalized,
    partyUserId: ledger.party_user_id,
    ownerCustomerUuid: ledger.owner_customer_uuid,
    partyCustomerUuid: ledger.party_customer_uuid,
    status: ledger.status,
    inviteCode: ledger.invite_code,
    viewToken: ledger.view_token,
    currencySymbol: ledger.currency_symbol,
    updatedAt: Number(ledger.updated_at)
  };
}

function serializeTxForUser(row, ledger, userId) {
  return {
    id: row.id,
    ledgerId: row.ledger_id,
    type: toPerspectiveForUser(row, ledger, userId),
    amount: Number((Number(row.amount_paise || 0) / 100).toFixed(2)),
    category: row.category || "",
    paymentMethod: row.payment_method || "",
    note: row.note || "",
    timestamp: Number(row.tx_timestamp),
    createdByUserId: row.created_by_user_id,
    addedByRemote: row.created_by_user_id !== userId,
    confirmationStatus: row.confirmation_status || "CONFIRMED",
    isDeleted: Boolean(row.is_deleted),
    updatedAt: Number(row.updated_at)
  };
}

export default {
  async fetch(request, env) {
    const url = new URL(request.url);
    const path = url.pathname;
    const method = request.method.toUpperCase();

    if (method === "OPTIONS") {
      return jsonResponse({ ok: true }, 204);
    }

    try {
      if (method === "GET" && path === "/health") {
        return jsonResponse({ ok: true, service: "tkpro-sync", time: Date.now() });
      }

      // Public read-only statement
      if (method === "GET" && path.startsWith("/s/")) {
        const token = decodeURIComponent(path.slice(3)).trim();
        if (!token || token.length < 8) {
          return new Response("Statement not found", { status: 404 });
        }
        const ledger = await env.DB.prepare("SELECT * FROM shared_ledgers WHERE view_token = ?")
          .bind(token)
          .first();
        if (!ledger) {
          return new Response("Statement not found or link expired.", {
            status: 404,
            headers: { "Content-Type": "text/plain; charset=utf-8", "X-Robots-Tag": "noindex, nofollow" }
          });
        }
        const txsRes = await env.DB.prepare(
          "SELECT * FROM shared_transactions WHERE ledger_id = ? AND is_deleted = 0 ORDER BY tx_timestamp DESC, updated_at DESC"
        ).bind(ledger.id).all();
        const html = renderPublicStatementHtml(ledger, txsRes.results || []);
        return new Response(html, {
          status: 200,
          headers: {
            "Content-Type": "text/html; charset=utf-8",
            "Cache-Control": "no-store",
            "X-Robots-Tag": "noindex, nofollow"
          }
        });
      }

      // Google OAuth access token -> session token
      if (method === "POST" && path === "/api/auth/google") {
        const body = await readBoundedJson(request);
        const googleAccessToken = String(body.googleAccessToken || "").trim();
        if (!googleAccessToken) {
          return errorResponse("Missing googleAccessToken", 400);
        }
        const googleResp = await fetch("https://www.googleapis.com/oauth2/v3/userinfo", {
          headers: { Authorization: `Bearer ${googleAccessToken}` }
        });
        if (!googleResp.ok) {
          return errorResponse("Google authentication failed", 401, "GOOGLE_AUTH_FAILED");
        }
        const gUser = await googleResp.json();
        if (!gUser?.sub || !gUser?.email || gUser.email_verified === false) {
          return errorResponse("Verified Google email is required", 401, "EMAIL_NOT_VERIFIED");
        }

        const now = Date.now();
        const email = String(gUser.email).trim().toLowerCase();
        const googleName = String(gUser.name || email.split("@")[0] || "User").trim().slice(0, 80);
        const phone = normalizePhone(body.phone);
        const businessName = String(body.businessName || "").trim().slice(0, 80);
        const currencySymbol = String(body.currencySymbol || "৳").trim().slice(0, 8) || "৳";

        const existing = await env.DB.prepare("SELECT * FROM users WHERE email = ?").bind(email).first();
        let userId = existing?.id;
        if (!existing) {
          userId = `usr_${randomBase64Url(12)}`;
          await env.DB.prepare(
            `INSERT INTO users (id, email, display_name, phone_normalized, business_name, currency_symbol, created_at, updated_at)
             VALUES (?, ?, ?, ?, ?, ?, ?, ?)`
          ).bind(userId, email, googleName, phone, businessName, currencySymbol, now, now).run();
        } else {
          const nextPhone = phone || existing.phone_normalized || "";
          const nextBiz = businessName || existing.business_name || "";
          const nextCurr = body.currencySymbol ? currencySymbol : (existing.currency_symbol || "৳");
          const nextName = existing.display_name || googleName;
          await env.DB.prepare(
            `UPDATE users SET display_name = ?, phone_normalized = ?, business_name = ?, currency_symbol = ?, updated_at = ?
             WHERE id = ?`
          ).bind(nextName, nextPhone, nextBiz, nextCurr, now, userId).run();
        }

        const savedUser = await env.DB.prepare("SELECT * FROM users WHERE id = ?").bind(userId).first();
        const sessionToken = await signSessionToken(
          { uid: userId, email, exp: now + SESSION_TTL_MS },
          env.SESSION_SECRET
        );
        console.log(JSON.stringify({ event: "auth_google", userId, hasPhone: Boolean(savedUser.phone_normalized) }));
        return jsonResponse({
          ok: true,
          sessionToken,
          user: {
            id: savedUser.id,
            email: savedUser.email,
            displayName: savedUser.display_name,
            phone: savedUser.phone_normalized,
            businessName: savedUser.business_name,
            currencySymbol: savedUser.currency_symbol
          }
        });
      }

      // Authenticated routes
      const user = await requireAuthUser(request, env);

      if (method === "POST" && path === "/api/profile") {
        const body = await readBoundedJson(request);
        const phone = body.phone !== undefined ? normalizePhone(body.phone) : user.phone_normalized;
        const displayName = body.displayName !== undefined
          ? String(body.displayName).trim().slice(0, 80) || user.display_name
          : user.display_name;
        const businessName = body.businessName !== undefined
          ? String(body.businessName).trim().slice(0, 80)
          : user.business_name;
        const currencySymbol = body.currencySymbol !== undefined
          ? (String(body.currencySymbol).trim().slice(0, 8) || "৳")
          : user.currency_symbol;
        const now = Date.now();
        await env.DB.prepare(
          `UPDATE users SET phone_normalized = ?, display_name = ?, business_name = ?, currency_symbol = ?, updated_at = ?
           WHERE id = ?`
        ).bind(phone, displayName, businessName, currencySymbol, now, user.id).run();
        return jsonResponse({
          ok: true,
          user: { id: user.id, email: user.email, displayName, phone, businessName, currencySymbol }
        });
      }

      if (method === "POST" && path === "/api/users/lookup") {
        const body = await readBoundedJson(request);
        const phone = normalizePhone(body.phone);
        if (phone.length < 7) {
          return jsonResponse({ ok: true, exists: false });
        }
        const match = await env.DB.prepare(
          "SELECT display_name, business_name FROM users WHERE phone_normalized = ? AND id != ? LIMIT 1"
        ).bind(phone, user.id).first();
        if (!match) {
          return jsonResponse({ ok: true, exists: false });
        }
        return jsonResponse({
          ok: true,
          exists: true,
          displayName: match.display_name,
          businessName: match.business_name
        });
      }

      if (method === "POST" && path === "/api/ledgers/share") {
        const body = await readBoundedJson(request);
        const customerUuid = String(body.customerUuid || "").trim();
        const partyName = String(body.partyName || "").trim().slice(0, 80);
        const partyPhone = normalizePhone(body.partyPhone);
        const currencySymbol = String(body.currencySymbol || user.currency_symbol || "৳").trim().slice(0, 8) || "৳";
        const sendLinkRequest = Boolean(body.sendLinkRequest);
        if (!customerUuid || !partyName) {
          return errorResponse("customerUuid and partyName are required");
        }

        const now = Date.now();
        let ledger = await env.DB.prepare(
          "SELECT * FROM shared_ledgers WHERE owner_user_id = ? AND owner_customer_uuid = ? LIMIT 1"
        ).bind(user.id, customerUuid).first();

        let partyUser = null;
        if (partyPhone.length >= 7) {
          partyUser = await env.DB.prepare(
            "SELECT id, display_name, business_name FROM users WHERE phone_normalized = ? AND id != ? LIMIT 1"
          ).bind(partyPhone, user.id).first();
        }

        const ownerDisplayName = String(user.business_name || user.display_name || "Shop").trim().slice(0, 80);

        if (!ledger) {
          const ledgerId = `ldg_${randomBase64Url(12)}`;
          const inviteCode = randomInviteCode();
          const viewToken = randomBase64Url(16);
          const nextStatus = sendLinkRequest && partyUser ? "PENDING_ACCEPT" : "WEB_ONLY";
          const nextPartyUserId = sendLinkRequest && partyUser ? partyUser.id : null;
          await env.DB.prepare(
            `INSERT INTO shared_ledgers (
              id, owner_user_id, owner_customer_uuid, owner_display_name, owner_phone,
              party_name, party_phone_normalized, party_user_id, status, invite_code, view_token,
              currency_symbol, created_at, updated_at
            ) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)`
          ).bind(
            ledgerId, user.id, customerUuid, ownerDisplayName, user.phone_normalized || "",
            partyName, partyPhone, nextPartyUserId, nextStatus, inviteCode, viewToken,
            currencySymbol, now, now
          ).run();
          ledger = await env.DB.prepare("SELECT * FROM shared_ledgers WHERE id = ?").bind(ledgerId).first();
        } else {
          let nextStatus = ledger.status;
          let nextPartyUserId = ledger.party_user_id;
          if (sendLinkRequest && partyUser && ledger.status === "WEB_ONLY") {
            nextStatus = "PENDING_ACCEPT";
            nextPartyUserId = partyUser.id;
          }
          await env.DB.prepare(
            `UPDATE shared_ledgers
             SET owner_display_name = ?, owner_phone = ?, party_name = ?, party_phone_normalized = ?,
                 party_user_id = ?, status = ?, currency_symbol = ?, updated_at = ?
             WHERE id = ?`
          ).bind(
            ownerDisplayName, user.phone_normalized || "", partyName,
            partyPhone || ledger.party_phone_normalized, nextPartyUserId, nextStatus,
            currencySymbol, now, ledger.id
          ).run();
          ledger = await env.DB.prepare("SELECT * FROM shared_ledgers WHERE id = ?").bind(ledger.id).first();
        }

        // Upsert initial snapshot transactions if sent
        const txs = Array.isArray(body.transactions) ? body.transactions : [];
        if (txs.length > 0) {
          const stmts = [];
          for (const tx of txs.slice(0, 300)) {
            const txId = String(tx.id || "").trim();
            const amt = Number(tx.amount);
            const ownerType = toOwnerPerspectiveFromUser(tx.type, ledger, user.id);
            if (!txId || !ownerType || !Number.isFinite(amt) || amt <= 0) continue;
            const paise = Math.round(amt * 100);
            const txTs = Number(tx.timestamp) || now;
            stmts.push(
              env.DB.prepare(
                `INSERT INTO shared_transactions (
                  id, ledger_id, owner_perspective_type, amount_paise, category, payment_method,
                  note, tx_timestamp, created_by_user_id, confirmation_status, confirmed_by_user_id,
                  confirmed_at, is_deleted, updated_at
                ) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, 'CONFIRMED', ?, ?, 0, ?)
                ON CONFLICT(id) DO UPDATE SET
                  owner_perspective_type = excluded.owner_perspective_type,
                  amount_paise = excluded.amount_paise,
                  category = excluded.category,
                  payment_method = excluded.payment_method,
                  note = excluded.note,
                  tx_timestamp = excluded.tx_timestamp,
                  updated_at = excluded.updated_at
                WHERE shared_transactions.created_by_user_id = ?`
              ).bind(
                txId, ledger.id, ownerType, paise,
                String(tx.category || "").slice(0, 60),
                String(tx.paymentMethod || "").slice(0, 40),
                String(tx.note || "").slice(0, 300),
                txTs, user.id, user.id, now, now, user.id
              )
            );
          }
          if (stmts.length > 0) await env.DB.batch(stmts);
        }

        return jsonResponse({
          ok: true,
          ledger: serializeLedgerForUser(ledger, user.id),
          statementUrl: `${url.origin}/s/${ledger.view_token}`,
          partyRegistered: Boolean(partyUser)
        });
      }

      if (method === "POST" && path === "/api/ledgers/join") {
        const body = await readBoundedJson(request);
        const inviteCode = String(body.inviteCode || "").trim().toUpperCase().replace(/[^A-Z0-9]/g, "");
        const partyCustomerUuid = String(body.partyCustomerUuid || "").trim();
        if (!inviteCode || inviteCode.length < 4) {
          return errorResponse("Valid inviteCode is required");
        }
        const ledger = await env.DB.prepare("SELECT * FROM shared_ledgers WHERE invite_code = ? LIMIT 1")
          .bind(inviteCode).first();
        if (!ledger) {
          return errorResponse("Invite code not found", 404, "INVITE_NOT_FOUND");
        }
        if (ledger.owner_user_id === user.id) {
          return errorResponse("You cannot join your own shared ledger as the other party", 400);
        }
        if (ledger.party_user_id && ledger.party_user_id !== user.id && ledger.status === "LINKED") {
          return errorResponse("This ledger is already linked to another user", 409, "ALREADY_LINKED");
        }

        const now = Date.now();
        await env.DB.prepare(
          `UPDATE shared_ledgers
           SET party_user_id = ?, party_customer_uuid = COALESCE(NULLIF(?, ''), party_customer_uuid),
               status = 'LINKED', updated_at = ?
           WHERE id = ?`
        ).bind(user.id, partyCustomerUuid, now, ledger.id).run();

        const updatedLedger = await env.DB.prepare("SELECT * FROM shared_ledgers WHERE id = ?").bind(ledger.id).first();
        const txs = await env.DB.prepare("SELECT * FROM shared_transactions WHERE ledger_id = ? ORDER BY tx_timestamp DESC")
          .bind(ledger.id).all();
        return jsonResponse({
          ok: true,
          ledger: serializeLedgerForUser(updatedLedger, user.id),
          transactions: (txs.results || []).map((row) => serializeTxForUser(row, updatedLedger, user.id))
        });
      }

      if (method === "GET" && path === "/api/ledgers/requests") {
        const reqs = await env.DB.prepare(
          `SELECT * FROM shared_ledgers
           WHERE status = 'PENDING_ACCEPT'
             AND (party_user_id = ? OR (party_user_id IS NULL AND ? != '' AND party_phone_normalized = ?))
           ORDER BY updated_at DESC`
        ).bind(user.id, user.phone_normalized || "", user.phone_normalized || "").all();
        return jsonResponse({
          ok: true,
          requests: (reqs.results || []).map((l) => serializeLedgerForUser(l, user.id))
        });
      }

      const respondMatch = path.match(/^\/api\/ledgers\/([^/]+)\/respond$/);
      if (method === "POST" && respondMatch) {
        const ledgerId = decodeURIComponent(respondMatch[1]);
        const body = await readBoundedJson(request);
        const action = String(body.action || "").trim().toUpperCase();
        const ledger = await env.DB.prepare("SELECT * FROM shared_ledgers WHERE id = ?").bind(ledgerId).first();
        if (!ledger) return errorResponse("Ledger not found", 404);
        const phoneMatches = user.phone_normalized && ledger.party_phone_normalized === user.phone_normalized;
        if (ledger.party_user_id !== user.id && !(ledger.party_user_id == null && phoneMatches)) {
          return errorResponse("Forbidden", 403);
        }
        const now = Date.now();
        if (action === "ACCEPT") {
          const partyCustUuid = String(body.partyCustomerUuid || "").trim();
          await env.DB.prepare(
            `UPDATE shared_ledgers
             SET party_user_id = ?, party_customer_uuid = COALESCE(NULLIF(?, ''), party_customer_uuid),
                 status = 'LINKED', updated_at = ?
             WHERE id = ?`
          ).bind(user.id, partyCustUuid, now, ledgerId).run();
        } else if (action === "REJECT") {
          await env.DB.prepare(
            "UPDATE shared_ledgers SET party_user_id = NULL, status = 'WEB_ONLY', updated_at = ? WHERE id = ?"
          ).bind(now, ledgerId).run();
        } else {
          return errorResponse("action must be ACCEPT or REJECT");
        }
        const updatedLedger = await env.DB.prepare("SELECT * FROM shared_ledgers WHERE id = ?").bind(ledgerId).first();
        const txs = action === "ACCEPT"
          ? (await env.DB.prepare("SELECT * FROM shared_transactions WHERE ledger_id = ? ORDER BY tx_timestamp DESC").bind(ledgerId).all()).results || []
          : [];
        return jsonResponse({
          ok: true,
          ledger: serializeLedgerForUser(updatedLedger, user.id),
          transactions: txs.map((row) => serializeTxForUser(row, updatedLedger, user.id))
        });
      }

      const pushMatch = path.match(/^\/api\/ledgers\/([^/]+)\/transactions\/push$/);
      if (method === "POST" && pushMatch) {
        const ledgerId = decodeURIComponent(pushMatch[1]);
        const ledger = await env.DB.prepare("SELECT * FROM shared_ledgers WHERE id = ?").bind(ledgerId).first();
        if (!ledger) return errorResponse("Ledger not found", 404);
        if (ledger.owner_user_id !== user.id && ledger.party_user_id !== user.id) {
          return errorResponse("Forbidden", 403);
        }

        const body = await readBoundedJson(request);
        const txs = Array.isArray(body.transactions) ? body.transactions : [];
        const now = Date.now();
        let savedCount = 0;

        for (const tx of txs.slice(0, 100)) {
          const txId = String(tx.id || "").trim();
          if (!txId) continue;
          const isDeleted = Boolean(tx.isDeleted);
          const existing = await env.DB.prepare(
            "SELECT id, created_by_user_id, confirmation_status FROM shared_transactions WHERE id = ? AND ledger_id = ?"
          ).bind(txId, ledgerId).first();

          if (existing) {
            if (existing.created_by_user_id !== user.id) continue;
            if (isDeleted) {
              await env.DB.prepare(
                "UPDATE shared_transactions SET is_deleted = 1, updated_at = ? WHERE id = ? AND ledger_id = ?"
              ).bind(now, txId, ledgerId).run();
              savedCount++;
              continue;
            }
          } else if (isDeleted) {
            continue;
          }

          const amt = Number(tx.amount);
          const ownerType = toOwnerPerspectiveFromUser(tx.type, ledger, user.id);
          if (!ownerType || !Number.isFinite(amt) || amt <= 0 || amt > 1e12) continue;
          const paise = Math.round(amt * 100);
          const txTs = Number(tx.timestamp) || now;
          const nextConfStatus = ledger.status === "LINKED" ? "PENDING" : "CONFIRMED";

          await env.DB.prepare(
            `INSERT INTO shared_transactions (
              id, ledger_id, owner_perspective_type, amount_paise, category, payment_method,
              note, tx_timestamp, created_by_user_id, confirmation_status, confirmed_by_user_id,
              confirmed_at, is_deleted, updated_at
            ) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, 0, ?)
            ON CONFLICT(id) DO UPDATE SET
              owner_perspective_type = excluded.owner_perspective_type,
              amount_paise = excluded.amount_paise,
              category = excluded.category,
              payment_method = excluded.payment_method,
              note = excluded.note,
              tx_timestamp = excluded.tx_timestamp,
              confirmation_status = excluded.confirmation_status,
              is_deleted = 0,
              updated_at = excluded.updated_at
            WHERE shared_transactions.created_by_user_id = ?`
          ).bind(
            txId, ledgerId, ownerType, paise,
            String(tx.category || "").slice(0, 60),
            String(tx.paymentMethod || "").slice(0, 40),
            String(tx.note || "").slice(0, 300),
            txTs, user.id, nextConfStatus,
            nextConfStatus === "CONFIRMED" ? user.id : null,
            nextConfStatus === "CONFIRMED" ? now : null,
            now, user.id
          ).run();
          savedCount++;
        }

        await env.DB.prepare("UPDATE shared_ledgers SET updated_at = ? WHERE id = ?").bind(now, ledgerId).run();
        return jsonResponse({ ok: true, savedCount, serverTime: now });
      }

      const confirmMatch = path.match(/^\/api\/ledgers\/([^/]+)\/transactions\/([^/]+)\/confirm$/);
      if (method === "POST" && confirmMatch) {
        const ledgerId = decodeURIComponent(confirmMatch[1]);
        const txId = decodeURIComponent(confirmMatch[2]);
        const body = await readBoundedJson(request);
        const status = String(body.status || "").trim().toUpperCase();
        if (status !== "CONFIRMED" && status !== "DISPUTED") {
          return errorResponse("status must be CONFIRMED or DISPUTED");
        }
        const ledger = await env.DB.prepare("SELECT * FROM shared_ledgers WHERE id = ?").bind(ledgerId).first();
        if (!ledger) return errorResponse("Ledger not found", 404);
        if (ledger.owner_user_id !== user.id && ledger.party_user_id !== user.id) {
          return errorResponse("Forbidden", 403);
        }
        const tx = await env.DB.prepare(
          "SELECT * FROM shared_transactions WHERE id = ? AND ledger_id = ?"
        ).bind(txId, ledgerId).first();
        if (!tx) return errorResponse("Transaction not found", 404);
        if (tx.created_by_user_id === user.id) {
          return errorResponse("Only the receiving party can confirm or dispute an entry", 403);
        }
        const now = Date.now();
        await env.DB.prepare(
          `UPDATE shared_transactions
           SET confirmation_status = ?, confirmed_by_user_id = ?, confirmed_at = ?, updated_at = ?
           WHERE id = ? AND ledger_id = ?`
        ).bind(status, user.id, now, now, txId, ledgerId).run();
        await env.DB.prepare("UPDATE shared_ledgers SET updated_at = ? WHERE id = ?").bind(now, ledgerId).run();
        return jsonResponse({ ok: true, status, serverTime: now });
      }

      if (method === "GET" && path === "/api/sync/pull") {
        const since = Math.max(0, Number(url.searchParams.get("since") || "0") || 0);
        const now = Date.now();
        const ledgersRes = await env.DB.prepare(
          `SELECT * FROM shared_ledgers
           WHERE (owner_user_id = ? OR party_user_id = ?)
           ORDER BY updated_at DESC`
        ).bind(user.id, user.id).all();
        const ledgers = ledgersRes.results || [];
        const ledgerMap = new Map(ledgers.map((l) => [l.id, l]));

        let transactions = [];
        if (ledgers.length > 0) {
          const txsRes = await env.DB.prepare(
            `SELECT st.* FROM shared_transactions st
             INNER JOIN shared_ledgers sl ON st.ledger_id = sl.id
             WHERE (sl.owner_user_id = ? OR sl.party_user_id = ?) AND st.updated_at > ?
             ORDER BY st.updated_at ASC
             LIMIT 500`
          ).bind(user.id, user.id, since).all();
          transactions = (txsRes.results || [])
            .map((row) => {
              const ldg = ledgerMap.get(row.ledger_id);
              return ldg ? serializeTxForUser(row, ldg, user.id) : null;
            })
            .filter(Boolean);
        }

        const pendingReqs = await env.DB.prepare(
          `SELECT * FROM shared_ledgers
           WHERE status = 'PENDING_ACCEPT'
             AND (party_user_id = ? OR (party_user_id IS NULL AND ? != '' AND party_phone_normalized = ?))
           ORDER BY updated_at DESC`
        ).bind(user.id, user.phone_normalized || "", user.phone_normalized || "").all();

        return jsonResponse({
          ok: true,
          serverTime: now,
          ledgers: ledgers.map((l) => serializeLedgerForUser(l, user.id)),
          transactions,
          incomingRequests: (pendingReqs.results || []).map((l) => serializeLedgerForUser(l, user.id))
        });
      }

      return errorResponse("Not found", 404, "NOT_FOUND");
    } catch (err) {
      if (err && typeof err === "object" && "status" in err) {
        return errorResponse(err.message || "Request error", err.status);
      }
      console.error(JSON.stringify({ event: "unhandled_error", error: String(err) }));
      return errorResponse("Internal server error", 500, "INTERNAL_ERROR");
    }
  }
};
