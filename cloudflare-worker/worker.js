/**
 * TK Pro — 2-Way Party Sync, Live Read-Only Statement & Cross-Platform Web PWA (Cloudflare Workers + D1)
 */

import { WEB_HTML, WEB_CSS, WEB_JS, WEB_MANIFEST, WEB_SW, WEB_ICON_SVG } from "./web_ui.js";

const MAX_BODY_BYTES = 256 * 1024;
const SESSION_TTL_MS = 90 * 24 * 60 * 60 * 1000;
const WEB_CODE_TTL_MS = 5 * 60 * 1000;
const BENGALI_DIGITS = ["০", "১", "২", "৩", "৪", "৫", "৬", "৭", "৮", "৯"];
const INVITE_ALPHABET = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789";

function jsonResponse(data, status = 200) {
  return new Response(JSON.stringify(data), {
    status,
    headers: {
      "Content-Type": "application/json; charset=utf-8",
      "Cache-Control": "no-store",
      "Access-Control-Allow-Origin": "*",
      "Access-Control-Allow-Methods": "GET, POST, PATCH, DELETE, OPTIONS",
      "Access-Control-Allow-Headers": "Content-Type, Authorization"
    }
  });
}

function safeDecodeParam(raw) {
  try {
    return decodeURIComponent(raw);
  } catch {
    return null;
  }
}

function normalizePartyType(raw) {
  return String(raw || "").trim().toUpperCase() === "SUPPLIER" ? "SUPPLIER" : "CUSTOMER";
}

async function sha256Hex(input) {
  const bytes = new TextEncoder().encode(String(input));
  const digest = await crypto.subtle.digest("SHA-256", bytes);
  return Array.from(new Uint8Array(digest), (b) => b.toString(16).padStart(2, "0")).join("");
}

function serializeUserPublic(u) {
  return {
    id: u.id,
    email: u.email,
    displayName: u.display_name,
    phone: u.phone_normalized,
    businessName: u.business_name,
    currencySymbol: u.currency_symbol
  };
}

async function upsertGoogleUserAndSession(env, gUser, body) {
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
  return {
    ok: true,
    sessionToken,
    user: serializeUserPublic(savedUser)
  };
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
  if (ascii.length === 10 && ascii[0] === "1" && ascii[1] >= "3" && ascii[1] <= "9") {
    return "880" + ascii;
  }
  if (ascii.startsWith("8801") && ascii.length === 13) {
    return ascii;
  }
  return ascii;
}

async function findExistingLedgerForPair(env, user, partyPhone, partyUserId) {
  const safePhone = partyPhone && partyPhone.length >= 7 ? partyPhone : "";
  if (!partyUserId && !safePhone) return null;

  if (partyUserId) {
    const byUser = await env.DB.prepare(
      `SELECT * FROM shared_ledgers
       WHERE (owner_user_id = ? AND (party_user_id = ? OR (? != '' AND party_phone_normalized = ?)))
          OR (owner_user_id = ? AND (party_user_id = ? OR (? != '' AND party_phone_normalized = ?)))
       ORDER BY CASE status WHEN 'LINKED' THEN 0 WHEN 'PENDING_ACCEPT' THEN 1 ELSE 2 END, updated_at DESC
       LIMIT 1`
    ).bind(
      user.id, partyUserId, safePhone, safePhone,
      partyUserId, user.id, user.phone_normalized || "", user.phone_normalized || ""
    ).first();
    if (byUser) return byUser;
  }

  if (safePhone) {
    const byPhone = await env.DB.prepare(
      `SELECT * FROM shared_ledgers
       WHERE (owner_user_id = ? AND party_phone_normalized = ?)
          OR (party_user_id = ? AND owner_phone = ?)
       ORDER BY CASE status WHEN 'LINKED' THEN 0 WHEN 'PENDING_ACCEPT' THEN 1 ELSE 2 END, updated_at DESC
       LIMIT 1`
    ).bind(user.id, safePhone, user.id, safePhone).first();
    if (byPhone) return byPhone;
  }

  return null;
}

async function mergeDuplicateOwnedLedgersIntoLinked(env, user, linkedLedger) {
  if (!linkedLedger || linkedLedger.owner_user_id === user.id) return linkedLedger;
  const ownerPhone = linkedLedger.owner_phone || "";
  const dupsRes = await env.DB.prepare(
    `SELECT * FROM shared_ledgers
     WHERE owner_user_id = ?
       AND id != ?
       AND status IN ('WEB_ONLY', 'PENDING_ACCEPT')
       AND (
         (party_user_id IS NOT NULL AND party_user_id = ?)
         OR (? != '' AND party_phone_normalized = ?)
       )`
  ).bind(user.id, linkedLedger.id, linkedLedger.owner_user_id, ownerPhone, ownerPhone).all();
  const dups = dupsRes.results || [];
  if (dups.length === 0) return linkedLedger;

  const now = Date.now();
  let updatedPartyCustUuid = linkedLedger.party_customer_uuid || "";

  for (const dup of dups) {
    const txsRes = await env.DB.prepare(
      "SELECT * FROM shared_transactions WHERE ledger_id = ? AND is_deleted = 0"
    ).bind(dup.id).all();
    const dupTxs = txsRes.results || [];
    const stmts = [];
    for (const tx of dupTxs) {
      stmts.push(
        env.DB.prepare(
          `INSERT INTO shared_transactions (
             id, ledger_id, owner_perspective_type, amount_paise, category, payment_method,
             note, tx_timestamp, created_by_user_id, confirmation_status, confirmed_by_user_id,
             confirmed_at, is_deleted, updated_at
           ) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, 'PENDING', NULL, NULL, 0, ?)
           ON CONFLICT(id) DO NOTHING`
        ).bind(
          tx.id,
          linkedLedger.id,
          flipPerspective(tx.owner_perspective_type),
          tx.amount_paise,
          tx.category || "",
          tx.payment_method || "",
          tx.note || "",
          tx.tx_timestamp,
          tx.created_by_user_id,
          now
        )
      );
    }
    if (stmts.length > 0) await env.DB.batch(stmts);
    if (!updatedPartyCustUuid && dup.owner_customer_uuid) {
      updatedPartyCustUuid = dup.owner_customer_uuid;
    }
    await env.DB.prepare("DELETE FROM shared_ledgers WHERE id = ? AND owner_user_id = ?")
      .bind(dup.id, user.id).run();
  }

  if (updatedPartyCustUuid && !linkedLedger.party_customer_uuid) {
    await env.DB.prepare(
      "UPDATE shared_ledgers SET party_customer_uuid = ?, updated_at = ? WHERE id = ?"
    ).bind(updatedPartyCustUuid, now, linkedLedger.id).run();
  } else {
    await env.DB.prepare(
      "UPDATE shared_ledgers SET updated_at = ? WHERE id = ?"
    ).bind(now, linkedLedger.id).run();
  }
  return await env.DB.prepare("SELECT * FROM shared_ledgers WHERE id = ?").bind(linkedLedger.id).first();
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
    return new Date(Number(ts) + 6 * 3600 * 1000).toISOString().slice(0, 10);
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
    partyType: ledger.party_type || "CUSTOMER",
    partyAddress: ledger.party_address || "",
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
      if (method === "GET" && (path === "/" || path === "/index.html")) {
        return new Response(WEB_HTML, {
          status: 200,
          headers: { "Content-Type": "text/html; charset=utf-8", "Cache-Control": "no-cache" }
        });
      }
      if (method === "GET" && path === "/styles.css") {
        return new Response(WEB_CSS, {
          status: 200,
          headers: { "Content-Type": "text/css; charset=utf-8", "Cache-Control": "public, max-age=300" }
        });
      }
      if (method === "GET" && path === "/app.js") {
        return new Response(WEB_JS, {
          status: 200,
          headers: { "Content-Type": "application/javascript; charset=utf-8", "Cache-Control": "no-cache" }
        });
      }
      if (method === "GET" && path === "/manifest.webmanifest") {
        return new Response(WEB_MANIFEST, {
          status: 200,
          headers: { "Content-Type": "application/manifest+json; charset=utf-8", "Cache-Control": "public, max-age=300" }
        });
      }
      if (method === "GET" && path === "/sw.js") {
        return new Response(WEB_SW, {
          status: 200,
          headers: { "Content-Type": "application/javascript; charset=utf-8", "Cache-Control": "no-cache" }
        });
      }
      if (method === "GET" && path === "/icon.svg") {
        return new Response(WEB_ICON_SVG, {
          status: 200,
          headers: { "Content-Type": "image/svg+xml", "Cache-Control": "public, max-age=86400" }
        });
      }

      if (method === "GET" && path === "/health") {
        return jsonResponse({ ok: true, service: "tkpro-sync", time: Date.now() });
      }

      if (method === "GET" && path === "/api/config") {
        return jsonResponse({
          ok: true,
          googleWebClientId: String(env.GOOGLE_WEB_CLIENT_ID || "").trim()
        });
      }

      // Public read-only statement
      if (method === "GET" && path.startsWith("/s/")) {
        const tokenRaw = safeDecodeParam(path.slice(3));
        if (tokenRaw === null) {
          return new Response("Invalid statement link", { status: 400 });
        }
        const token = tokenRaw.trim();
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
          "SELECT * FROM shared_transactions WHERE ledger_id = ? AND is_deleted = 0 ORDER BY tx_timestamp DESC, updated_at DESC LIMIT 1000"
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

        return jsonResponse(await upsertGoogleUserAndSession(env, gUser, body));
      }

      // Google Identity Services ID token (optional Web login when GOOGLE_WEB_CLIENT_ID is configured)
      if (method === "POST" && path === "/api/auth/google-id") {
        const expectedAud = String(env.GOOGLE_WEB_CLIENT_ID || "").trim();
        if (!expectedAud) {
          return errorResponse("Google Web Sign-In is not configured on this server; use Android Web Login Code", 400);
        }
        const body = await readBoundedJson(request);
        const idToken = String(body.idToken || "").trim();
        if (!idToken) return errorResponse("Missing idToken", 400);
        const tokenInfoUrl = `https://oauth2.googleapis.com/tokeninfo?id_token=${encodeURIComponent(idToken)}`;
        const infoResp = await fetch(tokenInfoUrl);
        if (!infoResp.ok) {
          return errorResponse("Google ID token verification failed", 401);
        }
        const info = await infoResp.json();
        if (info.aud !== expectedAud || String(info.email_verified) !== "true" || !info.email) {
          return errorResponse("Invalid Google ID token", 401);
        }
        return jsonResponse(await upsertGoogleUserAndSession(env, info, body));
      }

      // Redeem 6-char Web Login Code issued from the signed-in Android app
      if (method === "POST" && path === "/api/auth/web-login") {
        const body = await readBoundedJson(request);
        const rawCode = String(body.code || "").trim().toUpperCase().replace(/[^A-Z0-9]/g, "");
        if (rawCode.length < 4) {
          return errorResponse("Valid 6-character code is required");
        }
        const now = Date.now();
        const codeHash = await sha256Hex(rawCode);
        const row = await env.DB.prepare(
          "SELECT * FROM web_login_codes WHERE code_hash = ? AND used = 0 AND expires_at > ? LIMIT 1"
        ).bind(codeHash, now).first();
        if (!row) {
          return errorResponse("Code is invalid or expired. Generate a fresh code from TK Pro Settings.", 401, "INVALID_CODE");
        }
        const markRes = await env.DB.prepare(
          "UPDATE web_login_codes SET used = 1 WHERE code_hash = ? AND used = 0 AND expires_at > ?"
        ).bind(codeHash, now).run();
        if (!markRes?.meta?.changes) {
          return errorResponse("Code has already been used", 401, "CODE_USED");
        }
        const userRow = await env.DB.prepare("SELECT * FROM users WHERE id = ?").bind(row.user_id).first();
        if (!userRow) {
          return errorResponse("Account not found", 404);
        }
        const sessionToken = await signSessionToken(
          { uid: userRow.id, email: userRow.email, exp: now + SESSION_TTL_MS },
          env.SESSION_SECRET
        );
        console.log(JSON.stringify({ event: "auth_web_code_redeem", userId: userRow.id }));
        return jsonResponse({
          ok: true,
          sessionToken,
          user: serializeUserPublic(userRow)
        });
      }

      // Authenticated routes
      const user = await requireAuthUser(request, env);

      if (method === "POST" && path === "/api/auth/web-code") {
        const now = Date.now();
        await env.DB.prepare("DELETE FROM web_login_codes WHERE expires_at <= ? OR used = 1")
          .bind(now - 60_000).run();
        const expiresAt = now + WEB_CODE_TTL_MS;
        let code = "";
        for (let attempt = 0; attempt < 3; attempt++) {
          code = randomInviteCode();
          const codeHash = await sha256Hex(code);
          try {
            await env.DB.prepare(
              "INSERT INTO web_login_codes (code_hash, user_id, expires_at, used, created_at) VALUES (?, ?, ?, 0, ?)"
            ).bind(codeHash, user.id, expiresAt, now).run();
            return jsonResponse({ ok: true, code, expiresAt });
          } catch (err) {
            if (attempt === 2 || !String(err).includes("UNIQUE")) throw err;
          }
        }
      }

      if (method === "POST" && path === "/api/ledgers/create") {
        const body = await readBoundedJson(request);
        const partyName = String(body.partyName || "").trim().slice(0, 80);
        const partyPhone = normalizePhone(body.partyPhone);
        const partyType = normalizePartyType(body.partyType);
        const partyAddress = String(body.partyAddress || "").trim().slice(0, 200);
        const sendLinkRequest = Boolean(body.sendLinkRequest);
        if (!partyName) return errorResponse("partyName is required");
        const now = Date.now();
        const customerUuid = String(body.customerUuid || "").trim() || `cust_${randomBase64Url(12)}`;

        let partyUser = null;
        if (partyPhone.length >= 7) {
          partyUser = await env.DB.prepare(
            "SELECT id, display_name, business_name FROM users WHERE phone_normalized = ? AND id != ? LIMIT 1"
          ).bind(partyPhone, user.id).first();
        }

        const existingLedger = await findExistingLedgerForPair(env, user, partyPhone, partyUser?.id || null);
        if (existingLedger) {
          if (existingLedger.owner_user_id !== user.id && existingLedger.status === "PENDING_ACCEPT") {
            await env.DB.prepare(
              `UPDATE shared_ledgers
               SET party_user_id = ?, party_customer_uuid = COALESCE(NULLIF(?, ''), party_customer_uuid),
                   status = 'LINKED', updated_at = ?
               WHERE id = ?`
            ).bind(user.id, customerUuid, now, existingLedger.id).run();
            let linked = await env.DB.prepare("SELECT * FROM shared_ledgers WHERE id = ?").bind(existingLedger.id).first();
            linked = await mergeDuplicateOwnedLedgersIntoLinked(env, user, linked);
            return jsonResponse({
              ok: true,
              ledger: serializeLedgerForUser(linked, user.id),
              alreadyExists: true,
              autoLinked: true,
              partyRegistered: Boolean(partyUser)
            });
          }
          if (sendLinkRequest && existingLedger.owner_user_id === user.id && existingLedger.status === "WEB_ONLY" && partyPhone.length >= 7) {
            await env.DB.prepare(
              `UPDATE shared_ledgers
               SET party_user_id = COALESCE(party_user_id, ?), status = 'PENDING_ACCEPT', updated_at = ?
               WHERE id = ?`
            ).bind(partyUser ? partyUser.id : null, now, existingLedger.id).run();
            const updated = await env.DB.prepare("SELECT * FROM shared_ledgers WHERE id = ?").bind(existingLedger.id).first();
            return jsonResponse({
              ok: true,
              ledger: serializeLedgerForUser(updated, user.id),
              alreadyExists: true,
              partyRegistered: Boolean(partyUser)
            });
          }
          return jsonResponse({
            ok: true,
            ledger: serializeLedgerForUser(existingLedger, user.id),
            alreadyExists: true,
            partyRegistered: Boolean(partyUser)
          });
        }

        const ledgerId = `ldg_${randomBase64Url(12)}`;
        const viewToken = randomBase64Url(16);
        const ownerDisplayName = String(user.business_name || user.display_name || "Shop").trim().slice(0, 80);
        const currencySymbol = String(user.currency_symbol || "৳").trim() || "৳";
        const initialStatus = sendLinkRequest && partyPhone.length >= 7 ? "PENDING_ACCEPT" : "WEB_ONLY";
        const initialPartyUserId = sendLinkRequest && partyUser ? partyUser.id : null;

        for (let attempt = 0; attempt < 3; attempt++) {
          const inviteCode = randomInviteCode();
          try {
            await env.DB.prepare(
              `INSERT INTO shared_ledgers (
                id, owner_user_id, owner_customer_uuid, owner_display_name, owner_phone,
                party_name, party_phone_normalized, party_type, party_address, party_user_id,
                status, invite_code, view_token, currency_symbol, created_at, updated_at
              ) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)`
            ).bind(
              ledgerId, user.id, customerUuid, ownerDisplayName, user.phone_normalized || "",
              partyName, partyPhone, partyType, partyAddress, initialPartyUserId, initialStatus,
              inviteCode, viewToken, currencySymbol, now, now
            ).run();
            break;
          } catch (err) {
            if (attempt === 2 || !String(err).includes("UNIQUE")) throw err;
          }
        }

        const openDebit = Number(body.openingDebit || 0);
        const openCredit = Number(body.openingCredit || 0);
        const stmts = [];
        if (Number.isFinite(openDebit) && openDebit > 0 && openDebit <= 1e12) {
          stmts.push(
            env.DB.prepare(
              `INSERT INTO shared_transactions (
                id, ledger_id, owner_perspective_type, amount_paise, category, payment_method,
                note, tx_timestamp, created_by_user_id, confirmation_status, confirmed_by_user_id,
                confirmed_at, is_deleted, updated_at
              ) VALUES (?, ?, 'DEBIT', ?, 'Opening Balance', 'CASH', '', ?, ?, 'CONFIRMED', ?, ?, 0, ?)`
            ).bind(`tx_${randomBase64Url(12)}`, ledgerId, Math.round(openDebit * 100), now, user.id, user.id, now, now)
          );
        }
        if (Number.isFinite(openCredit) && openCredit > 0 && openCredit <= 1e12) {
          stmts.push(
            env.DB.prepare(
              `INSERT INTO shared_transactions (
                id, ledger_id, owner_perspective_type, amount_paise, category, payment_method,
                note, tx_timestamp, created_by_user_id, confirmation_status, confirmed_by_user_id,
                confirmed_at, is_deleted, updated_at
              ) VALUES (?, ?, 'CREDIT', ?, 'Opening Balance', 'CASH', '', ?, ?, 'CONFIRMED', ?, ?, 0, ?)`
            ).bind(`tx_${randomBase64Url(12)}`, ledgerId, Math.round(openCredit * 100), now + 1, user.id, user.id, now, now)
          );
        }
        if (stmts.length > 0) await env.DB.batch(stmts);

        const created = await env.DB.prepare("SELECT * FROM shared_ledgers WHERE id = ?").bind(ledgerId).first();
        return jsonResponse({
          ok: true,
          ledger: serializeLedgerForUser(created, user.id),
          partyRegistered: Boolean(partyUser)
        });
      }

      const ledgerMatch = path.match(/^\/api\/ledgers\/([^/]+)$/);
      if (ledgerMatch) {
        const ledgerId = safeDecodeParam(ledgerMatch[1]);
        if (ledgerId === null) {
          return errorResponse("Invalid ledger ID", 400);
        }
        if (method === "PATCH") {
          const existing = await env.DB.prepare(
            "SELECT * FROM shared_ledgers WHERE id = ? AND owner_user_id = ?"
          ).bind(ledgerId, user.id).first();
          if (!existing) {
            return errorResponse("Ledger not found or not owned by you", 404);
          }
          const body = await readBoundedJson(request);
          const nextName = body.partyName !== undefined
            ? String(body.partyName || "").trim().slice(0, 80)
            : existing.party_name;
          if (!nextName) return errorResponse("partyName is required");
          const nextPhone = body.partyPhone !== undefined
            ? normalizePhone(body.partyPhone)
            : existing.party_phone_normalized;
          const nextType = body.partyType !== undefined
            ? normalizePartyType(body.partyType)
            : (existing.party_type || "CUSTOMER");
          const nextAddr = body.partyAddress !== undefined
            ? String(body.partyAddress || "").trim().slice(0, 200)
            : (existing.party_address || "");
          const now = Date.now();
          await env.DB.prepare(
            `UPDATE shared_ledgers
             SET party_name = ?, party_phone_normalized = ?, party_type = ?, party_address = ?, updated_at = ?
             WHERE id = ? AND owner_user_id = ?`
          ).bind(nextName, nextPhone, nextType, nextAddr, now, ledgerId, user.id).run();
          const updated = await env.DB.prepare("SELECT * FROM shared_ledgers WHERE id = ?").bind(ledgerId).first();
          return jsonResponse({ ok: true, ledger: serializeLedgerForUser(updated, user.id) });
        }
        if (method === "DELETE") {
          const delRes = await env.DB.prepare(
            "DELETE FROM shared_ledgers WHERE id = ? AND owner_user_id = ?"
          ).bind(ledgerId, user.id).run();
          if (!delRes?.meta?.changes) {
            return errorResponse("Ledger not found or not owned by you", 404);
          }
          return jsonResponse({ ok: true });
        }
      }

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
        const nextOwnerName = String(businessName || displayName || "Shop").trim().slice(0, 80);
        await env.DB.prepare(
          `UPDATE shared_ledgers SET owner_display_name = ?, owner_phone = ?, updated_at = ?
           WHERE owner_user_id = ?`
        ).bind(nextOwnerName, phone || "", now, user.id).run();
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
        if (user.phone_normalized && phone === user.phone_normalized) {
          return jsonResponse({ ok: true, exists: false, isSelf: true });
        }
        const match = await env.DB.prepare(
          "SELECT id, display_name, business_name, phone_normalized FROM users WHERE phone_normalized = ? AND id != ? LIMIT 1"
        ).bind(phone, user.id).first();
        if (!match) {
          return jsonResponse({ ok: true, exists: false });
        }
        const existing = await findExistingLedgerForPair(env, user, phone, match.id);
        return jsonResponse({
          ok: true,
          exists: true,
          displayName: match.display_name,
          businessName: match.business_name,
          phone: match.phone_normalized,
          alreadyLinkedLedgerId: existing?.id || null,
          alreadyLinkedStatus: existing?.status || null
        });
      }

      if (method === "POST" && path === "/api/ledgers/share") {
        const body = await readBoundedJson(request);
        const customerUuid = String(body.customerUuid || "").trim();
        const partyName = String(body.partyName || "").trim().slice(0, 80);
        const partyPhone = normalizePhone(body.partyPhone);
        const partyType = normalizePartyType(body.partyType);
        const partyAddress = String(body.partyAddress || "").trim().slice(0, 200);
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

        if (!ledger && (partyUser || partyPhone.length >= 7)) {
          ledger = await findExistingLedgerForPair(env, user, partyPhone, partyUser?.id || null);
        }

        const ownerDisplayName = String(user.business_name || user.display_name || "Shop").trim().slice(0, 80);

        if (!ledger) {
          const ledgerId = `ldg_${randomBase64Url(12)}`;
          const viewToken = randomBase64Url(16);
          const nextStatus = sendLinkRequest && partyPhone.length >= 7 ? "PENDING_ACCEPT" : "WEB_ONLY";
          const nextPartyUserId = sendLinkRequest && partyUser ? partyUser.id : null;
          for (let attempt = 0; attempt < 3; attempt++) {
            const inviteCode = randomInviteCode();
            try {
              await env.DB.prepare(
                `INSERT INTO shared_ledgers (
                  id, owner_user_id, owner_customer_uuid, owner_display_name, owner_phone,
                  party_name, party_phone_normalized, party_type, party_address, party_user_id,
                  status, invite_code, view_token, currency_symbol, created_at, updated_at
                ) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)`
              ).bind(
                ledgerId, user.id, customerUuid, ownerDisplayName, user.phone_normalized || "",
                partyName, partyPhone, partyType, partyAddress, nextPartyUserId, nextStatus,
                inviteCode, viewToken, currencySymbol, now, now
              ).run();
              break;
            } catch (err) {
              if (attempt === 2 || !String(err).includes("UNIQUE")) throw err;
            }
          }
          ledger = await env.DB.prepare("SELECT * FROM shared_ledgers WHERE id = ?").bind(ledgerId).first();
        } else if (ledger.owner_user_id !== user.id) {
          // Existing ledger is owned by the other party: link without overwriting owner's display/party metadata.
          await env.DB.prepare(
            `UPDATE shared_ledgers
             SET party_user_id = ?,
                 party_customer_uuid = COALESCE(NULLIF(?, ''), party_customer_uuid),
                 status = CASE WHEN status = 'PENDING_ACCEPT' THEN 'LINKED' ELSE status END,
                 updated_at = ?
             WHERE id = ?`
          ).bind(user.id, customerUuid, now, ledger.id).run();
          ledger = await env.DB.prepare("SELECT * FROM shared_ledgers WHERE id = ?").bind(ledger.id).first();
        } else {
          let nextStatus = ledger.status;
          let nextPartyUserId = ledger.party_user_id;
          if (sendLinkRequest && partyPhone.length >= 7 && ledger.status === "WEB_ONLY") {
            nextStatus = "PENDING_ACCEPT";
            nextPartyUserId = partyUser ? partyUser.id : ledger.party_user_id;
          }
          const resolvedPartyType = body.partyType !== undefined ? partyType : (ledger.party_type || "CUSTOMER");
          const resolvedAddress = body.partyAddress !== undefined ? partyAddress : (ledger.party_address || "");
          await env.DB.prepare(
            `UPDATE shared_ledgers
             SET owner_display_name = ?, owner_phone = ?, party_name = ?, party_phone_normalized = ?,
                 party_type = ?, party_address = ?, party_user_id = ?, status = ?, currency_symbol = ?, updated_at = ?
             WHERE id = ?`
          ).bind(
            ownerDisplayName, user.phone_normalized || "", partyName,
            partyPhone || ledger.party_phone_normalized, resolvedPartyType, resolvedAddress,
            nextPartyUserId, nextStatus, currencySymbol, now, ledger.id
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

        let updatedLedger = await env.DB.prepare("SELECT * FROM shared_ledgers WHERE id = ?").bind(ledger.id).first();
        updatedLedger = await mergeDuplicateOwnedLedgersIntoLinked(env, user, updatedLedger);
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
        const ledgerId = safeDecodeParam(respondMatch[1]);
        if (ledgerId === null) return errorResponse("Invalid ledger ID", 400);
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
        let updatedLedger = await env.DB.prepare("SELECT * FROM shared_ledgers WHERE id = ?").bind(ledgerId).first();
        if (action === "ACCEPT") {
          updatedLedger = await mergeDuplicateOwnedLedgersIntoLinked(env, user, updatedLedger);
        }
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
        const ledgerId = safeDecodeParam(pushMatch[1]);
        if (ledgerId === null) return errorResponse("Invalid ledger ID", 400);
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
        const ledgerId = safeDecodeParam(confirmMatch[1]);
        const txId = safeDecodeParam(confirmMatch[2]);
        if (ledgerId === null || txId === null) return errorResponse("Invalid path parameter", 400);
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
        const afterId = String(url.searchParams.get("afterId") || "").trim();
        const now = Date.now();
        const ledgersRes = await env.DB.prepare(
          `SELECT * FROM shared_ledgers
           WHERE (owner_user_id = ? OR party_user_id = ?)
           ORDER BY updated_at DESC`
        ).bind(user.id, user.id).all();
        const ledgers = ledgersRes.results || [];
        const ledgerMap = new Map(ledgers.map((l) => [l.id, l]));

        let transactions = [];
        let hasMore = false;
        let nextSince = since;
        let nextAfterId = "";
        if (ledgers.length > 0) {
          const txsRes = await env.DB.prepare(
            `SELECT st.* FROM shared_transactions st
             INNER JOIN shared_ledgers sl ON st.ledger_id = sl.id
             WHERE (sl.owner_user_id = ? OR sl.party_user_id = ?)
               AND (st.updated_at > ? OR (st.updated_at = ? AND st.id > ?))
             ORDER BY st.updated_at ASC, st.id ASC
             LIMIT 501`
          ).bind(user.id, user.id, since, since, afterId).all();
          const allRows = txsRes.results || [];
          hasMore = allRows.length > 500;
          const pageRows = hasMore ? allRows.slice(0, 500) : allRows;
          if (pageRows.length > 0) {
            const lastRow = pageRows[pageRows.length - 1];
            nextSince = Number(lastRow.updated_at || since);
            nextAfterId = String(lastRow.id || "");
          }
          transactions = pageRows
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
          hasMore,
          nextSince,
          nextAfterId,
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
