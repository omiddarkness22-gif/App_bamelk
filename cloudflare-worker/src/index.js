/**
 * Bamelk Real Estate API - Cloudflare Workers + Shared D1 Database
 * Compatible directly with the existing Web Application schema:
 *   users, properties, buyers, appointments, messages, notifications
 * Plus two non-destructive auxiliary tables auto-created if missing:
 *   buyer_notes, buyer_meta
 *
 * 100% pure ASCII source (Unicode escapes for Persian strings) for
 * reliable deployment via Cloudflare Dashboard Quick Edit and Wrangler.
 */

const TOKEN_TTL_MS = 30 * 24 * 60 * 60 * 1000;
const PBKDF2_ITERATIONS = 100000;
const encoder = new TextEncoder();
const decoder = new TextDecoder();

const MSG = {
  ADMIN_FA: "\u0645\u062f\u06cc\u0631 \u06a9\u0644",
  DB_NOT_BOUND: "\u062f\u06cc\u062a\u0627\u0628\u06cc\u0633 D1 \u0628\u0627 \u0646\u0627\u0645 DB \u0628\u0647 Worker \u0645\u062a\u0635\u0644 \u0646\u0634\u062f\u0647 \u0627\u0633\u062a.",
  SCHEMA_MISSING: "\u062c\u062f\u0648\u0644 users \u062f\u0631 \u062f\u06cc\u062a\u0627\u0628\u06cc\u0633 \u06cc\u0627\u0641\u062a \u0646\u0634\u062f.",
  SECRET_MISSING: "\u06a9\u0644\u06cc\u062f \u0627\u0645\u0646\u06cc\u062a\u06cc AUTH_SECRET \u0631\u0648\u06cc Worker \u062a\u0646\u0638\u06cc\u0645 \u0646\u0634\u062f\u0647 \u0627\u0633\u062a (\u062d\u062f\u0627\u0642\u0644 16 \u06a9\u0627\u0631\u0627\u06a9\u062a\u0631).",
  HEALTH_OK: "\u0627\u062a\u0635\u0627\u0644 \u0628\u0647 \u062f\u06cc\u062a\u0627\u0628\u06cc\u0633 \u0645\u0634\u062a\u0631\u06a9 \u06a9\u0644\u0627\u062f\u0641\u0644\u0631 \u0628\u0631\u0642\u0631\u0627\u0631 \u0648 \u0622\u0645\u0627\u062f\u0647 \u0647\u0645\u06af\u0627\u0645\u200c\u0633\u0627\u0632\u06cc \u0628\u0627 \u0648\u0628 \u0627\u0633\u062a.",
  DB_ERR: "\u062e\u0637\u0627 \u062f\u0631 \u0627\u062a\u0635\u0627\u0644 \u0628\u0647 \u062f\u06cc\u062a\u0627\u0628\u06cc\u0633 D1: ",
  BAD_BODY: "\u0627\u0637\u0644\u0627\u0639\u0627\u062a \u0627\u0631\u0633\u0627\u0644\u06cc \u0646\u0627\u0645\u0639\u062a\u0628\u0631 \u0627\u0633\u062a.",
  USER_SHORT: "\u0646\u0627\u0645 \u06a9\u0627\u0631\u0628\u0631\u06cc \u0628\u0627\u06cc\u062f \u062d\u062f\u0627\u0642\u0644 3 \u06a9\u0627\u0631\u0627\u06a9\u062a\u0631 \u0628\u0627\u0634\u062f.",
  PASS_SHORT: "\u0631\u0645\u0632 \u0639\u0628\u0648\u0631 \u0628\u0627\u06cc\u062f \u062d\u062f\u0627\u0642\u0644 6 \u06a9\u0627\u0631\u0627\u06a9\u062a\u0631 \u0628\u0627\u0634\u062f.",
  USER_EXISTS: "\u0627\u06cc\u0646 \u0646\u0627\u0645 \u06a9\u0627\u0631\u0628\u0631\u06cc \u0642\u0628\u0644\u0627 \u062b\u0628\u062a \u0634\u062f\u0647 \u0627\u0633\u062a.",
  CREDS_REQ: "\u0646\u0627\u0645 \u06a9\u0627\u0631\u0628\u0631\u06cc \u0648 \u0631\u0645\u0632 \u0639\u0628\u0648\u0631 \u0627\u0644\u0632\u0627\u0645\u06cc \u0627\u0633\u062a.",
  BAD_CREDS: "\u0646\u0627\u0645 \u06a9\u0627\u0631\u0628\u0631\u06cc \u06cc\u0627 \u0631\u0645\u0632 \u0639\u0628\u0648\u0631 \u0627\u0634\u062a\u0628\u0627\u0647 \u0627\u0633\u062a.",
  BAD_SESSION: "\u0646\u0634\u0633\u062a \u06a9\u0627\u0631\u0628\u0631\u06cc \u0645\u0639\u062a\u0628\u0631 \u0646\u06cc\u0633\u062a. \u062f\u0648\u0628\u0627\u0631\u0647 \u0648\u0627\u0631\u062f \u0634\u0648\u06cc\u062f.",
  CONSULTANT: "\u0645\u0634\u0627\u0648\u0631",
  TITLE_REQ: "\u0639\u0646\u0648\u0627\u0646 \u0645\u0644\u06a9 \u0627\u0644\u0632\u0627\u0645\u06cc \u0627\u0633\u062a.",
  NOT_FOUND: "\u0645\u0648\u0631\u062f \u062f\u0631\u062e\u0648\u0627\u0633\u062a\u06cc \u06cc\u0627\u0641\u062a \u0646\u0634\u062f.",
  FORBIDDEN: "\u062f\u0633\u062a\u0631\u0633\u06cc \u063a\u06cc\u0631\u0645\u062c\u0627\u0632.",
  ADMIN_ONLY: "\u0641\u0642\u0637 \u0645\u062f\u06cc\u0631 \u06a9\u0644 \u0627\u062c\u0627\u0632\u0647 \u0627\u06cc\u0646 \u0639\u0645\u0644\u06cc\u0627\u062a \u0631\u0627 \u062f\u0627\u0631\u062f.",
  SELF_ACTION: "\u0627\u0645\u06a9\u0627\u0646 \u0627\u0639\u0645\u0627\u0644 \u0627\u06cc\u0646 \u062a\u063a\u06cc\u06cc\u0631 \u0631\u0648\u06cc \u062d\u0633\u0627\u0628 \u062e\u0648\u062f\u062a\u0627\u0646 \u0648\u062c\u0648\u062f \u0646\u062f\u0627\u0631\u062f.",
  CHAT_FORBIDDEN: "\u0627\u062c\u0627\u0632\u0647 \u0686\u062a \u0628\u0627 \u0627\u06cc\u0646 \u0647\u0645\u06a9\u0627\u0631 \u0628\u0631\u0627\u06cc \u0634\u0645\u0627 \u0641\u0639\u0627\u0644 \u0646\u06cc\u0633\u062a.",
  TEXT_REQ: "\u0645\u062a\u0646 \u0627\u0644\u0632\u0627\u0645\u06cc \u0627\u0633\u062a.",
  DEFAULT_USER: "\u06a9\u0627\u0631\u0628\u0631 \u0628\u0627\u0645\u0644\u06a9",
  PROPERTY: "\u0645\u0644\u06a9",
  BUYER: "\u0645\u062a\u0642\u0627\u0636\u06cc",
  RENT: "\u0627\u062c\u0627\u0631\u0647",
  BUY: "\u062e\u0631\u06cc\u062f",
  SALE_FA: "\u0641\u0631\u0648\u0634",
  MORTGAGE_FA: "\u0631\u0647\u0646",
  VILLA_FA: "\u0648\u06cc\u0644\u0627\u06cc\u06cc",
  VILLA_SHORT: "\u0648\u06cc\u0644\u0627",
  APARTMENT_FA: "\u0622\u067e\u0627\u0631\u062a\u0645\u0627\u0646",
  LAND_FA: "\u0632\u0645\u06cc\u0646",
  GARDEN_FA: "\u0628\u0627\u063a",
  SHOP_FA: "\u0645\u063a\u0627\u0632\u0647",
  COMMERCIAL_FA: "\u062a\u062c\u0627\u0631\u06cc",
  AVAILABLE_FA: "\u0645\u0648\u062c\u0648\u062f",
  SOLD_FA: "\u0641\u0631\u0648\u062e\u062a\u0647",
  RENTED_FA: "\u0627\u062c\u0627\u0631\u0647 \u0631\u0641\u062a\u0647",
  NEW_PROP: "\u0645\u0644\u06a9 \u062c\u062f\u06cc\u062f ",
  NEW_BUYER: "\u0645\u062a\u0642\u0627\u0636\u06cc \u062c\u062f\u06cc\u062f ",
  BY: " \u062a\u0648\u0633\u0637 ",
  CREATED: " \u062b\u0628\u062a \u0634\u062f.",
  NEW_APPT: "\u0642\u0631\u0627\u0631 \u0628\u0627\u0632\u062f\u06cc\u062f \u062c\u062f\u06cc\u062f \u0628\u0631\u0627\u06cc \u0645\u0644\u06a9 ",
  ON_DATE: " \u062f\u0631 \u062a\u0627\u0631\u06cc\u062e ",
  NEW_MSG: "\u067e\u06cc\u0627\u0645 \u062c\u062f\u06cc\u062f \u0627\u0632 ",
  ROUTE_NOT_FOUND: "\u0645\u0633\u06cc\u0631 \u062f\u0631\u062e\u0648\u0627\u0633\u062a\u06cc \u06cc\u0627\u0641\u062a \u0646\u0634\u062f.",
};

let auxTablesEnsured = false;

function jsonResponse(data, status = 200, extraHeaders = {}) {
  return new Response(JSON.stringify(data), {
    status,
    headers: {
      "Content-Type": "application/json; charset=utf-8",
      "Cache-Control": "no-store",
      ...extraHeaders,
    },
  });
}

function errorResponse(message, status = 400) {
  return jsonResponse({ error: message }, status);
}

function safeJsonParse(raw, fallback) {
  if (raw === null || raw === undefined) return fallback;
  if (typeof raw !== "string") return raw;
  const trimmed = raw.trim();
  if (!trimmed) return fallback;
  try {
    return JSON.parse(trimmed);
  } catch {
    return fallback;
  }
}

function parseStringList(raw) {
  const parsed = safeJsonParse(raw, null);
  if (Array.isArray(parsed)) {
    return parsed.filter((x) => x !== null && x !== undefined).map((x) => String(x));
  }
  if (typeof raw === "string" && raw.trim().length > 0 && !raw.trim().startsWith("[")) {
    return raw.split(",").map((s) => s.trim()).filter(Boolean);
  }
  return [];
}

function extractImageUrl(item) {
  if (item === null || item === undefined) return "";
  if (typeof item === "string") return item.trim();
  if (typeof item === "object") {
    const candidate = item.url || item.src || item.path || item.data || item.image || "";
    return typeof candidate === "string" ? candidate.trim() : "";
  }
  return "";
}

function parseImageList(raw) {
  if (raw === null || raw === undefined) return [];
  const parsed = safeJsonParse(raw, null);
  if (Array.isArray(parsed)) {
    return parsed.map(extractImageUrl).filter(Boolean);
  }
  if (typeof parsed === "string" && parsed.trim()) {
    return [parsed.trim()];
  }
  if (typeof raw === "string") {
    const trimmed = raw.trim();
    if (!trimmed) return [];
    if (trimmed.startsWith("data:")) return [trimmed];
    if (!trimmed.startsWith("[")) {
      return trimmed.split(",").map((s) => s.trim()).filter(Boolean);
    }
  }
  return [];
}

function sanitizeImageList(arr) {
  if (!Array.isArray(arr)) return [];
  const out = [];
  let totalChars = 0;
  for (const item of arr) {
    if (out.length >= 10) break;
    const str = extractImageUrl(item);
    if (!str) continue;
    const maxLen = str.startsWith("data:image/") ? 500000 : 2000;
    if (str.length > maxLen) continue;
    if (totalChars + str.length > 850000) break;
    out.push(str);
    totalChars += str.length;
  }
  return out;
}

function parsePermissions(raw) {
  const parsed = safeJsonParse(raw, {});
  const canChatWith = Array.isArray(parsed?.canChatWith) ? parsed.canChatWith.map((x) => String(x)) : [];
  const canViewFilesOf = Array.isArray(parsed?.canViewFilesOf) ? parsed.canViewFilesOf.map((x) => String(x)) : [];
  return { canChatWith, canViewFilesOf };
}

function nowSqlTimestamp() {
  return new Date().toISOString().replace("T", " ").slice(0, 19);
}

function parseTimestampMs(raw) {
  if (raw === null || raw === undefined || raw === "") return Date.now();
  if (typeof raw === "number" && Number.isFinite(raw)) {
    return raw < 1e12 ? Math.round(raw * 1000) : Math.round(raw);
  }
  const str = String(raw).trim();
  if (/^\d+$/.test(str)) {
    const n = Number(str);
    return n < 1e12 ? Math.round(n * 1000) : Math.round(n);
  }
  const isoCandidate = str.includes("T") ? str : str.replace(" ", "T") + "Z";
  const parsed = Date.parse(isoCandidate);
  return Number.isFinite(parsed) ? parsed : Date.now();
}

function isValidId(value) {
  return typeof value === "string" && value.length >= 1 && value.length <= 255 && /^[a-zA-Z0-9._-]+$/.test(value);
}

function clampString(value, maxLen = 500) {
  if (typeof value !== "string") return "";
  return value.trim().slice(0, maxLen);
}

function toBool(v) {
  return v === true || v === 1 || v === "1" || String(v || "").toLowerCase() === "true";
}

function normalizeRole(role) {
  const upper = String(role || "").trim().toUpperCase();
  return upper === "ADMIN" || role === MSG.ADMIN_FA ? "ADMIN" : "CONSULTANT";
}

function normalizeTransactionType(raw) {
  const clean = String(raw || "").trim();
  const lower = clean.toLowerCase();
  if (
    lower === "rent" ||
    lower === "lease" ||
    clean.includes(MSG.RENT) ||
    clean.includes(MSG.MORTGAGE_FA)
  ) {
    return "RENT";
  }
  if (
    lower === "sale" ||
    lower === "buy" ||
    clean.includes(MSG.SALE_FA) ||
    clean.includes(MSG.BUY)
  ) {
    return "SALE";
  }
  return "SALE";
}

async function resolvePropertyTransactionType(env, rawValue, existingValue = null) {
  const canonical = normalizeTransactionType(rawValue);
  const existingClean = String(existingValue || "").trim();
  const existingIsGenericUpper = existingClean === "SALE" || existingClean === "RENT";
  if (existingClean && !existingIsGenericUpper && normalizeTransactionType(existingClean) === canonical) {
    return existingClean;
  }

  try {
    const res = await env.DB.prepare(
      "SELECT transactionType, COUNT(*) AS cnt FROM properties WHERE transactionType IS NOT NULL AND TRIM(transactionType) != '' GROUP BY transactionType ORDER BY cnt DESC"
    ).all();
    const rows = Array.isArray(res?.results) ? res.results : [];
    const match = rows.find((r) => {
      const val = String(r?.transactionType || "").trim();
      if (!val || val === "SALE" || val === "RENT") return false;
      return normalizeTransactionType(val) === canonical;
    });
    if (match) {
      return String(match.transactionType).trim();
    }
    // Check if the web app consistently uses lowercase English ("sale"/"rent") for the opposite type
    const otherLower = rows.some((r) => {
      const val = String(r?.transactionType || "").trim();
      return val === "sale" || val === "rent";
    });
    if (otherLower) {
      return canonical === "RENT" ? "rent" : "sale";
    }
  } catch {
    // Fall back safely to Persian label used by bamelkdez.ir
  }
  return canonical === "RENT" ? MSG.RENT : MSG.SALE_FA;
}

function normalizePropertyType(raw) {
  const clean = String(raw || "").trim();
  const lower = clean.toLowerCase();
  if (lower === "villa" || clean.includes(MSG.VILLA_SHORT)) return "VILLA";
  if (lower === "land" || clean.includes(MSG.LAND_FA) || clean.includes(MSG.GARDEN_FA)) return "LAND";
  if (lower === "shop" || clean.includes(MSG.SHOP_FA) || clean.includes(MSG.COMMERCIAL_FA)) return "SHOP";
  if (lower === "apartment" || clean.includes(MSG.APARTMENT_FA)) return "APARTMENT";
  return "APARTMENT";
}

function defaultPropertyTypeFa(canonical) {
  if (canonical === "VILLA") return MSG.VILLA_FA;
  if (canonical === "LAND") return MSG.LAND_FA;
  if (canonical === "SHOP") return MSG.SHOP_FA;
  return MSG.APARTMENT_FA;
}

function normalizePropertyStatus(raw) {
  const clean = String(raw || "").trim();
  const lower = clean.toLowerCase();
  if (lower === "sold" || clean.includes(MSG.SOLD_FA)) return "SOLD";
  if (lower === "rented" || clean.includes(MSG.RENTED_FA)) return "RENTED";
  return "AVAILABLE";
}

async function detectPropertyTypeMap(env) {
  const map = new Map();
  let sawLower = false;
  try {
    const propRes = await env.DB.prepare(
      "SELECT type, COUNT(*) AS cnt FROM properties WHERE type IS NOT NULL AND TRIM(type) != '' GROUP BY type ORDER BY cnt DESC"
    ).all();
    for (const r of Array.isArray(propRes?.results) ? propRes.results : []) {
      const val = String(r?.type || "").trim();
      if (!val || val === "VILLA" || val === "APARTMENT" || val === "LAND" || val === "SHOP") continue;
      const canon = normalizePropertyType(val);
      if (!map.has(canon)) map.set(canon, val);
      if (val === "villa" || val === "apartment" || val === "land" || val === "shop") sawLower = true;
    }

    const buyerRes = await env.DB.prepare(
      "SELECT preferredType FROM buyers WHERE preferredType IS NOT NULL AND TRIM(preferredType) != '' LIMIT 100"
    ).all();
    for (const r of Array.isArray(buyerRes?.results) ? buyerRes.results : []) {
      for (const item of parseStringList(r?.preferredType)) {
        const val = String(item || "").trim();
        if (!val || val === "VILLA" || val === "APARTMENT" || val === "LAND" || val === "SHOP") continue;
        const canon = normalizePropertyType(val);
        if (!map.has(canon)) map.set(canon, val);
        if (val === "villa" || val === "apartment" || val === "land" || val === "shop") sawLower = true;
      }
    }
  } catch {
    // Fall back safely to Persian labels used by bamelkdez.ir
  }
  return { map, sawLower };
}

async function resolvePropertyTypeValue(env, rawValue, existingValue = null, cacheObj = null) {
  const canonical = normalizePropertyType(rawValue);
  const existingClean = String(existingValue || "").trim();
  const existingIsGenericUpper =
    existingClean === "VILLA" || existingClean === "APARTMENT" || existingClean === "LAND" || existingClean === "SHOP";
  if (existingClean && !existingIsGenericUpper && normalizePropertyType(existingClean) === canonical) {
    return existingClean;
  }
  const detected = cacheObj || (await detectPropertyTypeMap(env));
  if (detected.map.has(canonical)) return detected.map.get(canonical);
  if (detected.sawLower) return canonical.toLowerCase();
  return defaultPropertyTypeFa(canonical);
}

async function resolveBuyerTransactionType(env, rawValue, existingValue = null) {
  const canonical = normalizeTransactionType(rawValue);
  const existingClean = String(existingValue || "").trim();
  const existingIsGenericUpper = existingClean === "SALE" || existingClean === "RENT";
  if (existingClean && !existingIsGenericUpper && normalizeTransactionType(existingClean) === canonical) {
    return existingClean;
  }

  try {
    const res = await env.DB.prepare(
      "SELECT transactionType, COUNT(*) AS cnt FROM buyers WHERE transactionType IS NOT NULL AND TRIM(transactionType) != '' GROUP BY transactionType ORDER BY cnt DESC"
    ).all();
    const rows = Array.isArray(res?.results) ? res.results : [];
    const match = rows.find((r) => {
      const val = String(r?.transactionType || "").trim();
      if (!val || val === "SALE" || val === "RENT") return false;
      return normalizeTransactionType(val) === canonical;
    });
    if (match) return String(match.transactionType).trim();

    const otherLower = rows.some((r) => {
      const val = String(r?.transactionType || "").trim();
      return val === "sale" || val === "rent" || val === "buy";
    });
    if (otherLower) return canonical === "RENT" ? "rent" : "sale";
  } catch {
    // Fall through to properties table convention
  }
  return await resolvePropertyTransactionType(env, canonical, null);
}

async function resolvePropertyStatusValue(env, rawValue, existingValue = null) {
  const canonical = normalizePropertyStatus(rawValue);
  const existingClean = String(existingValue || "").trim();
  const existingIsGenericUpper =
    existingClean === "AVAILABLE" || existingClean === "SOLD" || existingClean === "RENTED";
  if (existingClean && !existingIsGenericUpper && normalizePropertyStatus(existingClean) === canonical) {
    return existingClean;
  }
  try {
    const res = await env.DB.prepare(
      "SELECT status, COUNT(*) AS cnt FROM properties WHERE status IS NOT NULL AND TRIM(status) != '' GROUP BY status ORDER BY cnt DESC"
    ).all();
    const rows = Array.isArray(res?.results) ? res.results : [];
    const match = rows.find((r) => {
      const val = String(r?.status || "").trim();
      if (!val || val === "AVAILABLE" || val === "SOLD" || val === "RENTED") return false;
      return normalizePropertyStatus(val) === canonical;
    });
    if (match) return String(match.status).trim();
  } catch {
    // Keep existing uppercase status default when no Persian web status rows exist
  }
  return canonical;
}

function toHex(bytes) {
  return Array.from(bytes, (b) => b.toString(16).padStart(2, "0")).join("");
}

function fromHex(hex) {
  if (typeof hex !== "string" || hex.length % 2 !== 0) return new Uint8Array(0);
  const out = new Uint8Array(hex.length / 2);
  for (let i = 0; i < out.length; i++) out[i] = parseInt(hex.slice(i * 2, i * 2 + 2), 16);
  return out;
}

function toBase64Url(bytes) {
  let binary = "";
  for (let i = 0; i < bytes.length; i++) binary += String.fromCharCode(bytes[i]);
  return btoa(binary).replace(/\+/g, "-").replace(/\//g, "_").replace(/=+$/g, "");
}

function fromBase64Url(str) {
  const padded = str.replace(/-/g, "+").replace(/_/g, "/") + "=".repeat((4 - (str.length % 4)) % 4);
  const binary = atob(padded);
  const out = new Uint8Array(binary.length);
  for (let i = 0; i < binary.length; i++) out[i] = binary.charCodeAt(i);
  return out;
}

function constantTimeEqual(a, b) {
  if (a.length !== b.length) return false;
  let diff = 0;
  for (let i = 0; i < a.length; i++) diff |= a[i] ^ b[i];
  return diff === 0;
}

// --- Pure-JS Standard Bcrypt ($2a$/$2b$/$2y$) for 100% Web App Compatibility ---
const BCRYPT_ALPHA = "./ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789";
const BCRYPT_REV = new Int8Array(128).fill(-1);
for (let i = 0; i < BCRYPT_ALPHA.length; i++) BCRYPT_REV[BCRYPT_ALPHA.charCodeAt(i)] = i;

let BCRYPT_P_ORIG = null;
let BCRYPT_S_ORIG = null;

function initBlowfishTables() {
  if (BCRYPT_P_ORIG && BCRYPT_S_ORIG) return;
  const totalWords = 18 + 1024;
  const bits = totalWords * 32;
  const guard = 64;
  const scale = 1n << BigInt(bits + guard);
  const atanInv = (k) => {
    const k2 = k * k;
    let term = scale / k;
    let sum = term;
    for (let n = 1; term > 0n; n++) {
      term = term / k2;
      const delta = term / BigInt(2 * n + 1);
      if (delta === 0n) break;
      sum = (n & 1) ? sum - delta : sum + delta;
    }
    return sum;
  };
  const piScaled = 16n * atanInv(5n) - 4n * atanInv(239n);
  let frac = (piScaled >> BigInt(guard)) & ((1n << BigInt(bits)) - 1n);
  const P = new Int32Array(18);
  const S = new Int32Array(1024);
  const mask32 = 0xffffffffn;
  for (let i = totalWords - 1; i >= 0; i--) {
    const w = Number(frac & mask32) | 0;
    frac >>= 32n;
    if (i < 18) P[i] = w;
    else S[i - 18] = w;
  }
  BCRYPT_P_ORIG = P;
  BCRYPT_S_ORIG = S;
}

function bcryptEncodeBase64(b, len) {
  let off = 0;
  let out = "";
  while (off < len) {
    let c1 = b[off++] & 0xff;
    out += BCRYPT_ALPHA[(c1 >> 2) & 0x3f];
    c1 = (c1 & 0x03) << 4;
    if (off >= len) {
      out += BCRYPT_ALPHA[c1 & 0x3f];
      break;
    }
    const c2 = b[off++] & 0xff;
    c1 |= (c2 >> 4) & 0x0f;
    out += BCRYPT_ALPHA[c1 & 0x3f];
    c1 = (c2 & 0x0f) << 2;
    if (off >= len) {
      out += BCRYPT_ALPHA[c1 & 0x3f];
      break;
    }
    const c3 = b[off++] & 0xff;
    c1 |= (c3 >> 6) & 0x03;
    out += BCRYPT_ALPHA[c1 & 0x3f];
    out += BCRYPT_ALPHA[c3 & 0x3f];
  }
  return out;
}

function bcryptDecodeBase64(s, maxLen) {
  const out = new Uint8Array(maxLen);
  let off = 0;
  let olen = 0;
  const slen = s.length;
  while (off < slen - 1 && olen < maxLen) {
    const code1 = s.charCodeAt(off++);
    const code2 = s.charCodeAt(off++);
    if (code1 >= 128 || code2 >= 128) break;
    const c1 = BCRYPT_REV[code1];
    const c2 = BCRYPT_REV[code2];
    if (c1 < 0 || c2 < 0) break;
    out[olen++] = ((c1 << 2) | ((c2 & 0x30) >> 4)) & 0xff;
    if (olen >= maxLen || off >= slen) break;
    const code3 = s.charCodeAt(off++);
    if (code3 >= 128) break;
    const c3 = BCRYPT_REV[code3];
    if (c3 < 0) break;
    out[olen++] = (((c2 & 0x0f) << 4) | ((c3 & 0x3c) >> 2)) & 0xff;
    if (olen >= maxLen || off >= slen) break;
    const code4 = s.charCodeAt(off++);
    if (code4 >= 128) break;
    const c4 = BCRYPT_REV[code4];
    if (c4 < 0) break;
    out[olen++] = (((c3 & 0x03) << 6) | c4) & 0xff;
  }
  return out;
}

function bfEncipher(lr, off, P, S) {
  let l = lr[off] ^ P[0];
  let r = lr[off + 1];
  r ^= (((S[l >>> 24] + S[256 + ((l >>> 16) & 255)]) ^ S[512 + ((l >>> 8) & 255)]) + S[768 + (l & 255)]) ^ P[1];
  l ^= (((S[r >>> 24] + S[256 + ((r >>> 16) & 255)]) ^ S[512 + ((r >>> 8) & 255)]) + S[768 + (r & 255)]) ^ P[2];
  r ^= (((S[l >>> 24] + S[256 + ((l >>> 16) & 255)]) ^ S[512 + ((l >>> 8) & 255)]) + S[768 + (l & 255)]) ^ P[3];
  l ^= (((S[r >>> 24] + S[256 + ((r >>> 16) & 255)]) ^ S[512 + ((r >>> 8) & 255)]) + S[768 + (r & 255)]) ^ P[4];
  r ^= (((S[l >>> 24] + S[256 + ((l >>> 16) & 255)]) ^ S[512 + ((l >>> 8) & 255)]) + S[768 + (l & 255)]) ^ P[5];
  l ^= (((S[r >>> 24] + S[256 + ((r >>> 16) & 255)]) ^ S[512 + ((r >>> 8) & 255)]) + S[768 + (r & 255)]) ^ P[6];
  r ^= (((S[l >>> 24] + S[256 + ((l >>> 16) & 255)]) ^ S[512 + ((l >>> 8) & 255)]) + S[768 + (l & 255)]) ^ P[7];
  l ^= (((S[r >>> 24] + S[256 + ((r >>> 16) & 255)]) ^ S[512 + ((r >>> 8) & 255)]) + S[768 + (r & 255)]) ^ P[8];
  r ^= (((S[l >>> 24] + S[256 + ((l >>> 16) & 255)]) ^ S[512 + ((l >>> 8) & 255)]) + S[768 + (l & 255)]) ^ P[9];
  l ^= (((S[r >>> 24] + S[256 + ((r >>> 16) & 255)]) ^ S[512 + ((r >>> 8) & 255)]) + S[768 + (r & 255)]) ^ P[10];
  r ^= (((S[l >>> 24] + S[256 + ((l >>> 16) & 255)]) ^ S[512 + ((l >>> 8) & 255)]) + S[768 + (l & 255)]) ^ P[11];
  l ^= (((S[r >>> 24] + S[256 + ((r >>> 16) & 255)]) ^ S[512 + ((r >>> 8) & 255)]) + S[768 + (r & 255)]) ^ P[12];
  r ^= (((S[l >>> 24] + S[256 + ((l >>> 16) & 255)]) ^ S[512 + ((l >>> 8) & 255)]) + S[768 + (l & 255)]) ^ P[13];
  l ^= (((S[r >>> 24] + S[256 + ((r >>> 16) & 255)]) ^ S[512 + ((r >>> 8) & 255)]) + S[768 + (r & 255)]) ^ P[14];
  r ^= (((S[l >>> 24] + S[256 + ((l >>> 16) & 255)]) ^ S[512 + ((l >>> 8) & 255)]) + S[768 + (l & 255)]) ^ P[15];
  l ^= (((S[r >>> 24] + S[256 + ((r >>> 16) & 255)]) ^ S[512 + ((r >>> 8) & 255)]) + S[768 + (r & 255)]) ^ P[16];
  lr[off] = r ^ P[17];
  lr[off + 1] = l;
}

function bfKey(data, P, S, lr) {
  const len = data.length;
  let off = 0;
  for (let i = 0; i < 18; i++) {
    let w = data[off];
    if (++off === len) off = 0;
    w = (w << 8) | data[off];
    if (++off === len) off = 0;
    w = (w << 8) | data[off];
    if (++off === len) off = 0;
    w = (w << 8) | data[off];
    if (++off === len) off = 0;
    P[i] ^= w;
  }
  lr[0] = 0;
  lr[1] = 0;
  for (let i = 0; i < 18; i += 2) {
    bfEncipher(lr, 0, P, S);
    P[i] = lr[0];
    P[i + 1] = lr[1];
  }
  for (let i = 0; i < 1024; i += 2) {
    bfEncipher(lr, 0, P, S);
    S[i] = lr[0];
    S[i + 1] = lr[1];
  }
}

function bfEksKey(salt, key, P, S, lr) {
  const klen = key.length;
  let koff = 0;
  for (let i = 0; i < 18; i++) {
    let w = key[koff];
    if (++koff === klen) koff = 0;
    w = (w << 8) | key[koff];
    if (++koff === klen) koff = 0;
    w = (w << 8) | key[koff];
    if (++koff === klen) koff = 0;
    w = (w << 8) | key[koff];
    if (++koff === klen) koff = 0;
    P[i] ^= w;
  }
  const slen = salt.length;
  let soff = 0;
  const nextSaltWord = () => {
    let w = salt[soff];
    if (++soff === slen) soff = 0;
    w = (w << 8) | salt[soff];
    if (++soff === slen) soff = 0;
    w = (w << 8) | salt[soff];
    if (++soff === slen) soff = 0;
    w = (w << 8) | salt[soff];
    if (++soff === slen) soff = 0;
    return w;
  };
  lr[0] = 0;
  lr[1] = 0;
  for (let i = 0; i < 18; i += 2) {
    lr[0] ^= nextSaltWord();
    lr[1] ^= nextSaltWord();
    bfEncipher(lr, 0, P, S);
    P[i] = lr[0];
    P[i + 1] = lr[1];
  }
  for (let i = 0; i < 1024; i += 2) {
    lr[0] ^= nextSaltWord();
    lr[1] ^= nextSaltWord();
    bfEncipher(lr, 0, P, S);
    S[i] = lr[0];
    S[i + 1] = lr[1];
  }
}

function bcryptCryptRaw(password, saltBytes, cost, minor) {
  initBlowfishTables();
  const P = new Int32Array(BCRYPT_P_ORIG);
  const S = new Int32Array(BCRYPT_S_ORIG);
  const lr = new Int32Array(2);
  const rawPw = encoder.encode(password);
  const pwLen = Math.min(rawPw.length, 72);
  const keyBytes = new Uint8Array(pwLen < 72 ? pwLen + 1 : 72);
  keyBytes.set(rawPw.subarray(0, pwLen));

  bfEksKey(saltBytes, keyBytes, P, S, lr);
  const rounds = 1 << cost;
  for (let i = 0; i < rounds; i++) {
    bfKey(keyBytes, P, S, lr);
    bfKey(saltBytes, P, S, lr);
  }

  const cdata = new Int32Array([0x4f727068, 0x65616e42, 0x65686f6c, 0x64657253, 0x63727944, 0x6f756274]);
  for (let i = 0; i < 64; i++) {
    bfEncipher(cdata, 0, P, S);
    bfEncipher(cdata, 2, P, S);
    bfEncipher(cdata, 4, P, S);
  }
  const out = new Uint8Array(24);
  for (let i = 0; i < 6; i++) {
    out[i * 4] = (cdata[i] >>> 24) & 0xff;
    out[i * 4 + 1] = (cdata[i] >>> 16) & 0xff;
    out[i * 4 + 2] = (cdata[i] >>> 8) & 0xff;
    out[i * 4 + 3] = cdata[i] & 0xff;
  }
  const costStr = cost < 10 ? "0" + cost : String(cost);
  return `$2${minor}$${costStr}$${bcryptEncodeBase64(saltBytes, 16)}${bcryptEncodeBase64(out, 23)}`;
}

function bcryptHash(password, cost = 10) {
  const saltBytes = crypto.getRandomValues(new Uint8Array(16));
  return bcryptCryptRaw(password, saltBytes, cost, "b");
}

function bcryptVerify(password, storedHash) {
  const match = storedHash.match(/^\$2([aby])\$(\d{2})\$([.\/A-Za-z0-9]{22})([.\/A-Za-z0-9]{31})$/);
  if (!match) return false;
  const minor = match[1];
  const cost = Number(match[2]);
  if (!Number.isFinite(cost) || cost < 4 || cost > 14) return false;
  const saltBytes = bcryptDecodeBase64(match[3], 16);
  const computed = bcryptCryptRaw(password, saltBytes, cost, minor);
  return constantTimeEqual(encoder.encode(computed), encoder.encode(storedHash));
}

async function hashPassword(password) {
  return bcryptHash(password, 10);
}

async function verifyPassword(password, storedPassword) {
  if (typeof storedPassword !== "string" || storedPassword.length === 0) return false;

  // 1. Standard bcrypt ($2a$, $2b$, $2y$) - exact match with Web Application
  if (storedPassword.startsWith("$2a$") || storedPassword.startsWith("$2b$") || storedPassword.startsWith("$2y$")) {
    return bcryptVerify(password, storedPassword);
  }

  // 2. PBKDF2-SHA256 fallback (for accounts created before bcrypt sync)
  if (storedPassword.startsWith("pbkdf2_sha256$")) {
    const parts = storedPassword.split("$");
    if (parts.length !== 4) return false;
    const iterations = Number(parts[1]);
    if (!Number.isFinite(iterations) || iterations < 10000 || iterations > 500000) return false;
    const salt = fromHex(parts[2]);
    const expected = fromHex(parts[3]);
    if (salt.length < 8 || expected.length !== 32) return false;
    const keyMaterial = await crypto.subtle.importKey("raw", encoder.encode(password), "PBKDF2", false, ["deriveBits"]);
    const derived = new Uint8Array(
      await crypto.subtle.deriveBits({ name: "PBKDF2", salt, iterations, hash: "SHA-256" }, keyMaterial, 256)
    );
    return constantTimeEqual(derived, expected);
  }

  // 3. SHA-256 hex digest fallback
  if (/^[a-f0-9]{64}$/i.test(storedPassword)) {
    const digest = new Uint8Array(await crypto.subtle.digest("SHA-256", encoder.encode(password)));
    if (constantTimeEqual(digest, fromHex(storedPassword.toLowerCase()))) return true;
  }

  return constantTimeEqual(encoder.encode(password), encoder.encode(storedPassword));
}

async function importHmacKey(secret) {
  return crypto.subtle.importKey("raw", encoder.encode(secret), { name: "HMAC", hash: "SHA-256" }, false, [
    "sign",
    "verify",
  ]);
}

async function signToken(payload, secret) {
  const payloadB64 = toBase64Url(encoder.encode(JSON.stringify(payload)));
  const key = await importHmacKey(secret);
  const sig = await crypto.subtle.sign("HMAC", key, encoder.encode(payloadB64));
  return `${payloadB64}.${toBase64Url(new Uint8Array(sig))}`;
}

async function verifyToken(token, secret) {
  if (typeof token !== "string") return null;
  const parts = token.split(".");
  if (parts.length !== 2) return null;
  const [payloadB64, sigB64] = parts;
  try {
    const key = await importHmacKey(secret);
    const valid = await crypto.subtle.verify("HMAC", key, fromBase64Url(sigB64), encoder.encode(payloadB64));
    if (!valid) return null;
    const payload = JSON.parse(decoder.decode(fromBase64Url(payloadB64)));
    if (!payload || typeof payload.sub !== "string" || typeof payload.exp !== "number") return null;
    if (Date.now() > payload.exp) return null;
    return payload;
  } catch {
    return null;
  }
}

async function ensureAuxiliaryTables(env) {
  if (auxTablesEnsured) return;
  await env.DB.prepare(
    `CREATE TABLE IF NOT EXISTS buyer_notes (
      id TEXT PRIMARY KEY,
      buyerId TEXT NOT NULL,
      userId TEXT NOT NULL,
      text TEXT NOT NULL,
      stage TEXT DEFAULT NULL,
      createdAt TEXT DEFAULT CURRENT_TIMESTAMP
    )`
  ).run();
  await env.DB.prepare(
    `CREATE TABLE IF NOT EXISTS buyer_meta (
      buyerId TEXT PRIMARY KEY,
      divarMonitored INTEGER NOT NULL DEFAULT 0
    )`
  ).run();
  auxTablesEnsured = true;
}

function mapUserRow(row, includePrivateFields = false) {
  return {
    id: String(row.id || ""),
    name: row.name || "",
    displayName: row.displayName || row.name || "",
    email: includePrivateFields ? row.email || "" : "",
    role: normalizeRole(row.role),
    emailNotificationsEnabled: includePrivateFields ? toBool(row.emailNotificationsEnabled) : false,
    permissions: parsePermissions(row.permissions),
    dismissedMatches: includePrivateFields ? parseStringList(row.dismissedMatches) : [],
    createdAt: parseTimestampMs(row.createdAt),
  };
}

function mapPropertyRow(row, requesterId) {
  const isOwner = row.ownerId === requesterId;
  const lat = row.location_lat === null || row.location_lat === undefined ? null : Number(row.location_lat);
  const lng = row.location_lng === null || row.location_lng === undefined ? null : Number(row.location_lng);
  const hasRealLocation =
    lat !== null && lng !== null && Number.isFinite(lat) && Number.isFinite(lng) && !(lat === 0 && lng === 0);

  return {
    id: String(row.id || ""),
    title: row.title || "",
    type: row.type || "APARTMENT",
    transactionType: row.transactionType || "SALE",
    price: Math.round(Number(row.price) || 0),
    deposit: row.deposit == null || !Number.isFinite(Number(row.deposit)) ? null : Math.round(Number(row.deposit)),
    rent: row.rent == null || !Number.isFinite(Number(row.rent)) ? null : Math.round(Number(row.rent)),
    description: row.description || "",
    location: hasRealLocation ? { lat, lng } : null,
    ownerId: row.ownerId || "",
    createdAt: parseTimestampMs(row.createdAt),
    status: row.status || "AVAILABLE",
    images: parseImageList(row.images),
    area: row.area == null || !Number.isFinite(Number(row.area)) ? null : Number(row.area),
    yearBuilt: row.yearBuilt == null || !Number.isFinite(Number(row.yearBuilt)) ? null : Math.round(Number(row.yearBuilt)),
    address: row.address || null,
    isPrivate: toBool(row.isPrivate),
    propertyOwnerName: isOwner ? row.propertyOwnerName || null : null,
    propertyOwnerPhone: isOwner ? row.propertyOwnerPhone || null : null,
    occupancyStatus: row.occupancyStatus || null,
    documentType: row.documentType || null,
    heatingSystem: row.heatingSystem || null,
    floorMaterial: row.floorMaterial || null,
    facadeType: row.facadeType || null,
    rooms: row.rooms == null || !Number.isFinite(Number(row.rooms)) ? null : Math.round(Number(row.rooms)),
    floor: row.floor == null || !Number.isFinite(Number(row.floor)) ? null : Math.round(Number(row.floor)),
    unitPosition: row.unitPosition || null,
    elevator: toBool(row.elevator),
    parking: toBool(row.parking),
    storage: toBool(row.storage),
  };
}

function mapBuyerRow(row, requesterId, divarMap) {
  const isOwner = row.ownerId === requesterId;
  return {
    id: String(row.id || ""),
    name: isOwner ? row.name || "" : "",
    phone: isOwner ? row.phone || "" : "",
    transactionType: row.transactionType || "SALE",
    budget: Math.round(Number(row.budget) || 0),
    maxDeposit: row.maxDeposit == null || !Number.isFinite(Number(row.maxDeposit)) ? null : Math.round(Number(row.maxDeposit)),
    maxRent: row.maxRent == null || !Number.isFinite(Number(row.maxRent)) ? null : Math.round(Number(row.maxRent)),
    preferredType: parseStringList(row.preferredType),
    notes: row.notes || "",
    ownerId: row.ownerId || "",
    createdAt: parseTimestampMs(row.createdAt),
    isPrivate: toBool(row.isPrivate),
    divarMonitored: Boolean(divarMap.get(row.id) || false),
  };
}

async function authenticateRequest(request, env) {
  const authHeader = request.headers.get("Authorization") || "";
  if (!authHeader.startsWith("Bearer ")) return null;
  const payload = await verifyToken(authHeader.slice(7).trim(), env.AUTH_SECRET);
  if (!payload) return null;
  return (await env.DB.prepare("SELECT * FROM users WHERE id = ?").bind(payload.sub).first()) || null;
}

async function createNotification(env, targetUserId, text) {
  const cleanText = clampString(text, 500);
  if (!cleanText || !isValidId(targetUserId)) return;
  await env.DB.prepare(
    "INSERT INTO notifications (id, userId, text, readStatus, createdAt) VALUES (?, ?, ?, 0, ?)"
  )
    .bind(crypto.randomUUID(), targetUserId, cleanText, nowSqlTimestamp())
    .run();
}

async function notifyAllowedViewers(env, ownerRow, text) {
  const allUsersRes = await env.DB.prepare("SELECT id, role, permissions FROM users WHERE id != ?")
    .bind(ownerRow.id)
    .all();
  for (const other of allUsersRes.results || []) {
    const perms = parsePermissions(other.permissions);
    if (normalizeRole(other.role) === "ADMIN" || perms.canViewFilesOf.includes(ownerRow.id)) {
      await createNotification(env, other.id, text);
    }
  }
}

async function parseJsonBody(request) {
  try {
    return await request.json();
  } catch {
    return null;
  }
}

export default {
  async fetch(request, env) {
    const url = new URL(request.url);
    const path = url.pathname.replace(/\/+$/, "") || "/";
    const method = request.method.toUpperCase();

    const allowedOrigin = env.ALLOWED_ORIGIN || "";
    const reqOrigin = request.headers.get("Origin") || "";
    const corsHeaders =
      allowedOrigin && reqOrigin === allowedOrigin
        ? {
            "Access-Control-Allow-Origin": allowedOrigin,
            "Access-Control-Allow-Headers": "Content-Type, Authorization",
            "Access-Control-Allow-Methods": "GET, POST, PUT, DELETE, OPTIONS",
          }
        : {};

    if (method === "OPTIONS") {
      return new Response(null, { status: 204, headers: corsHeaders });
    }

    if (!env.DB) return errorResponse(MSG.DB_NOT_BOUND, 500);

    // 1. Health Check
    if (path === "/api/health" && method === "GET") {
      try {
        await env.DB.prepare("SELECT 1 AS ok").first();
        const hasSecret = typeof env.AUTH_SECRET === "string" && env.AUTH_SECRET.length >= 16;
        const tablesCheck = await env.DB.prepare(
          "SELECT name FROM sqlite_master WHERE type='table' AND name='users'"
        ).first();
        const schemaReady = Boolean(tablesCheck);
        return jsonResponse(
          {
            ok: hasSecret && schemaReady,
            service: "bamelk-d1-shared",
            databaseConnected: true,
            schemaReady,
            authSecretConfigured: hasSecret,
            message: !schemaReady ? MSG.SCHEMA_MISSING : !hasSecret ? MSG.SECRET_MISSING : MSG.HEALTH_OK,
          },
          200,
          corsHeaders
        );
      } catch (err) {
        return errorResponse(MSG.DB_ERR + String(err?.message || err), 500);
      }
    }

    // 1.5 Public App Version Check (proxies GitHub Releases for fast access)
    if (path === "/api/app-version" && method === "GET") {
      try {
        const bypassCache = url.searchParams.has("t");
        const fetchOpts = {
          headers: {
            Accept: "application/vnd.github+json",
            "User-Agent": "bamelk-cloudflare-worker/1.0",
          },
        };
        if (!bypassCache) {
          fetchOpts.cf = { cacheTtl: 60, cacheEverything: true };
        }
        const ghRes = await fetch(
          "https://api.github.com/repos/omiddarkness22-gif/App_bamelk/releases/latest",
          fetchOpts
        );
        if (!ghRes.ok) {
          return errorResponse("GitHub release check failed", 502);
        }
        const release = await ghRes.json();
        const tag = String(release?.tag_name || "").trim();
        const version = tag.replace(/^[vV]/, "").trim();
        const assets = Array.isArray(release?.assets) ? release.assets : [];
        const apkAsset = assets.find((a) => String(a?.name || "").toLowerCase().endsWith(".apk"));
        const downloadUrl = String(apkAsset?.browser_download_url || release?.html_url || "").trim();
        const releaseUrl = String(release?.html_url || "").trim();
        const rawName = String(release?.name || "").trim();
        const rawBody = String(release?.body || "").trim();
        const mandatoryPattern = "(\\[\\s*(?:mandatory|force|required|\\u0627\\u062c\\u0628\\u0627\\u0631\\u06cc|\\u0627\\u0644\\u0632\\u0627\\u0645\\u06cc)\\s*\\]|#(mandatory|force|\\u0627\\u062c\\u0628\\u0627\\u0631\\u06cc|\\u0627\\u0644\\u0632\\u0627\\u0645\\u06cc))";
        const mandatoryTestRe = new RegExp(mandatoryPattern, "i");
        const mandatoryStripRe = new RegExp(mandatoryPattern, "gi");
        const mandatory = mandatoryTestRe.test(rawName) || mandatoryTestRe.test(rawBody);
        const cleanName = rawName.replace(mandatoryStripRe, "").replace(/[ \t]{2,}/g, " ").trim();
        const cleanBody = rawBody.replace(mandatoryStripRe, "").replace(/[ \t]{2,}/g, " ").trim();
        return jsonResponse(
          {
            tag,
            version,
            name: cleanName,
            changelog: cleanBody,
            downloadUrl,
            releaseUrl,
            publishedAt: String(release?.published_at || "").trim(),
            mandatory,
          },
          200,
          {
            ...corsHeaders,
            "Cache-Control": bypassCache ? "no-store" : "public, max-age=60",
          }
        );
      } catch (err) {
        return errorResponse("Update check error: " + String(err?.message || err), 502);
      }
    }

    if (!env.AUTH_SECRET || env.AUTH_SECRET.length < 16) {
      return errorResponse(MSG.SECRET_MISSING, 500);
    }

    await ensureAuxiliaryTables(env);

    // 2. Register
    if (path === "/api/auth/register" && method === "POST") {
      const body = await parseJsonBody(request);
      if (!body) return errorResponse(MSG.BAD_BODY, 400);
      const username = clampString(body.username, 60);
      const password = typeof body.password === "string" ? body.password : "";
      const displayName = clampString(body.displayName || username, 80);
      const email = clampString(body.email || "", 150);

      if (username.length < 3) return errorResponse(MSG.USER_SHORT, 400);
      if (password.length < 6 || password.length > 128) return errorResponse(MSG.PASS_SHORT, 400);

      const existing = await env.DB.prepare("SELECT id FROM users WHERE LOWER(name) = LOWER(?)")
        .bind(username)
        .first();
      if (existing) return errorResponse(MSG.USER_EXISTS, 409);

      const userId = crypto.randomUUID();
      const passwordHash = await hashPassword(password);
      const existingUsersRes = await env.DB.prepare("SELECT id, role FROM users").all();
      const adminIds = (existingUsersRes.results || [])
        .filter((u) => normalizeRole(u.role) === "ADMIN")
        .map((u) => String(u.id));
      const defaultPerms = JSON.stringify({ canChatWith: [], canViewFilesOf: adminIds });

      await env.DB.prepare(
        `INSERT INTO users (id, name, displayName, email, role, password, emailNotificationsEnabled, permissions, dismissedMatches, createdAt)
         VALUES (?, ?, ?, ?, CASE WHEN (SELECT COUNT(*) FROM users) = 0 THEN 'ADMIN' ELSE 'CONSULTANT' END, ?, 0, ?, '[]', ?)`
      )
        .bind(userId, username, displayName || username, email, passwordHash, defaultPerms, nowSqlTimestamp())
        .run();

      const createdRow = await env.DB.prepare("SELECT * FROM users WHERE id = ?").bind(userId).first();
      const token = await signToken(
        { sub: createdRow.id, username: createdRow.name, exp: Date.now() + TOKEN_TTL_MS },
        env.AUTH_SECRET
      );
      return jsonResponse({ token, user: mapUserRow(createdRow, true) }, 201, corsHeaders);
    }

    // 3. Login
    if (path === "/api/auth/login" && method === "POST") {
      const body = await parseJsonBody(request);
      if (!body) return errorResponse(MSG.BAD_BODY, 400);
      const username = clampString(body.username, 60);
      const password = typeof body.password === "string" ? body.password : "";
      if (!username || !password) return errorResponse(MSG.CREDS_REQ, 400);

      const userRow = await env.DB.prepare(
        "SELECT * FROM users WHERE LOWER(name) = LOWER(?) OR (email IS NOT NULL AND email != '' AND LOWER(email) = LOWER(?)) LIMIT 1"
      )
        .bind(username, username)
        .first();
      if (!userRow || !(await verifyPassword(password, userRow.password))) {
        return errorResponse(MSG.BAD_CREDS, 401);
      }

      const token = await signToken(
        { sub: userRow.id, username: userRow.name, exp: Date.now() + TOKEN_TTL_MS },
        env.AUTH_SECRET
      );
      return jsonResponse({ token, user: mapUserRow(userRow, true) }, 200, corsHeaders);
    }

    // Authenticated routes
    const userRow = await authenticateRequest(request, env);
    if (!userRow) return errorResponse(MSG.BAD_SESSION, 401);

    const isAdmin = normalizeRole(userRow.role) === "ADMIN";
    const myPerms = parsePermissions(userRow.permissions);
    const myCanView = myPerms.canViewFilesOf;
    const myCanChat = myPerms.canChatWith;
    const myDisplayName = userRow.displayName || userRow.name || MSG.CONSULTANT;

    // 4. Full Authorized Sync
    if (path === "/api/sync" && method === "GET") {
      const [allUsersRes, allPropsRes, allBuyersRes, buyerMetaRes, allApptsRes, msgsRes, notesRes, notifsRes] =
        await Promise.all([
          env.DB.prepare("SELECT * FROM users ORDER BY createdAt ASC").all(),
          env.DB.prepare("SELECT * FROM properties ORDER BY createdAt DESC").all(),
          env.DB.prepare("SELECT * FROM buyers ORDER BY createdAt DESC").all(),
          env.DB.prepare("SELECT buyerId, divarMonitored FROM buyer_meta").all(),
          isAdmin
            ? env.DB.prepare("SELECT * FROM appointments ORDER BY createdAt DESC").all()
            : env.DB.prepare("SELECT * FROM appointments WHERE ownerId = ? ORDER BY createdAt DESC")
                .bind(userRow.id)
                .all(),
          env.DB.prepare("SELECT * FROM messages WHERE senderId = ? OR receiverId = ? ORDER BY createdAt ASC")
            .bind(userRow.id, userRow.id)
            .all(),
          env.DB.prepare("SELECT * FROM buyer_notes WHERE userId = ? ORDER BY createdAt DESC").bind(userRow.id).all(),
          env.DB.prepare("SELECT * FROM notifications WHERE userId = ? ORDER BY createdAt DESC LIMIT 200")
            .bind(userRow.id)
            .all(),
        ]);

      const divarMap = new Map();
      for (const m of buyerMetaRes.results || []) divarMap.set(m.buyerId, Boolean(m.divarMonitored));

      const visibleUsers = (allUsersRes.results || [])
        .filter((u) => {
          if (isAdmin || u.id === userRow.id) return true;
          const uPerms = parsePermissions(u.permissions);
          return (
            myCanChat.includes(u.id) ||
            myCanView.includes(u.id) ||
            uPerms.canChatWith.includes(userRow.id) ||
            uPerms.canViewFilesOf.includes(userRow.id) ||
            normalizeRole(u.role) === "ADMIN"
          );
        })
        .map((u) => mapUserRow(u, u.id === userRow.id));

      const visibleProperties = (allPropsRes.results || [])
        .filter((p) => {
          if (p.ownerId === userRow.id) return true;
          if (Boolean(p.isPrivate)) return false;
          return isAdmin || myCanView.includes(p.ownerId);
        })
        .map((p) => mapPropertyRow(p, userRow.id));

      const visibleBuyers = (allBuyersRes.results || [])
        .filter((b) => {
          if (b.ownerId === userRow.id) return true;
          if (Boolean(b.isPrivate)) return false;
          return isAdmin || myCanView.includes(b.ownerId);
        })
        .map((b) => mapBuyerRow(b, userRow.id, divarMap));

      const appointments = (allApptsRes.results || []).map((a) => ({
        id: a.id,
        matchId: a.matchId || "",
        buyerName: a.buyerName || "",
        propertyTitle: a.propertyTitle || "",
        date: a.date || "",
        time: a.time || "",
        notes: a.notes || "",
        ownerId: a.ownerId || "",
        createdAt: parseTimestampMs(a.createdAt),
      }));

      const messages = (msgsRes.results || []).map((m) => ({
        id: String(m.id || ""),
        senderId: String(m.senderId || ""),
        receiverId: String(m.receiverId || ""),
        text: m.text || "",
        createdAt: parseTimestampMs(m.createdAt),
        read: toBool(m.readStatus),
      }));

      const buyerNotes = (notesRes.results || []).map((n) => ({
        id: String(n.id || ""),
        buyerId: String(n.buyerId || ""),
        userId: String(n.userId || ""),
        text: n.text || "",
        stage: n.stage || null,
        createdAt: parseTimestampMs(n.createdAt),
      }));

      const notifications = (notifsRes.results || []).map((n) => ({
        id: String(n.id || ""),
        userId: String(n.userId || ""),
        text: n.text || "",
        read: toBool(n.readStatus),
        createdAt: parseTimestampMs(n.createdAt),
      }));

      return jsonResponse(
        {
          currentUser: mapUserRow(userRow, true),
          users: visibleUsers,
          properties: visibleProperties,
          buyers: visibleBuyers,
          appointments,
          messages,
          buyerNotes,
          notifications,
        },
        200,
        corsHeaders
      );
    }

    // 5. Unread Notifications
    if (path === "/api/notifications/unread" && method === "GET") {
      const res = await env.DB.prepare(
        "SELECT * FROM notifications WHERE userId = ? AND (readStatus IS NULL OR readStatus = 0 OR readStatus = '0' OR LOWER(CAST(readStatus AS TEXT)) = 'false') ORDER BY createdAt DESC LIMIT 50"
      )
        .bind(userRow.id)
        .all();
      const items = (res.results || []).map((n) => ({
        id: String(n.id || ""),
        userId: String(n.userId || ""),
        text: n.text || "",
        read: false,
        createdAt: parseTimestampMs(n.createdAt),
      }));
      return jsonResponse({ notifications: items }, 200, corsHeaders);
    }

    // 6. Properties CRUD
    if (path === "/api/properties" && method === "POST") {
      const body = await parseJsonBody(request);
      if (!body) return errorResponse(MSG.BAD_BODY, 400);
      const id = isValidId(body.id) ? body.id : crypto.randomUUID();
      const title = clampString(body.title, 200);
      if (!title) return errorResponse(MSG.TITLE_REQ, 400);
      const images = sanitizeImageList(body.images);
      const isPrivate = body.isPrivate ? 1 : 0;
      const lat = body.location && typeof body.location.lat === "number" ? body.location.lat : 0;
      const lng = body.location && typeof body.location.lng === "number" ? body.location.lng : 0;

      const resolvedType = await resolvePropertyTypeValue(env, body.type || "APARTMENT", null);
      const resolvedTx = await resolvePropertyTransactionType(env, body.transactionType || "SALE", null);
      const resolvedStatus = await resolvePropertyStatusValue(env, body.status || "AVAILABLE", null);

      await env.DB.prepare(
        `INSERT INTO properties (
          id, title, type, transactionType, price, deposit, rent, description,
          location_lat, location_lng, ownerId, status, images, area, yearBuilt, address,
          isPrivate, propertyOwnerName, propertyOwnerPhone, occupancyStatus, documentType,
          heatingSystem, floorMaterial, facadeType, rooms, floor, unitPosition,
          elevator, parking, storage, createdAt
        ) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)`
      )
        .bind(
          id,
          title,
          resolvedType,
          resolvedTx,
          Math.max(0, Number(body.price) || 0),
          body.deposit != null ? Math.max(0, Number(body.deposit) || 0) : null,
          body.rent != null ? Math.max(0, Number(body.rent) || 0) : null,
          clampString(body.description || "", 2000),
          lat,
          lng,
          userRow.id,
          resolvedStatus,
          JSON.stringify(images),
          body.area != null ? Math.max(0, Number(body.area) || 0) : null,
          body.yearBuilt != null ? Number(body.yearBuilt) : null,
          clampString(body.address || "", 500) || null,
          isPrivate,
          clampString(body.propertyOwnerName || "", 200) || null,
          clampString(body.propertyOwnerPhone || "", 50) || null,
          clampString(body.occupancyStatus || "", 100) || null,
          clampString(body.documentType || "", 200) || null,
          clampString(body.heatingSystem || "", 200) || null,
          clampString(body.floorMaterial || "", 200) || null,
          clampString(body.facadeType || "", 200) || null,
          body.rooms != null ? Number(body.rooms) : null,
          body.floor != null ? Number(body.floor) : null,
          clampString(body.unitPosition || "", 100) || null,
          body.elevator ? 1 : 0,
          body.parking ? 1 : 0,
          body.storage ? 1 : 0,
          nowSqlTimestamp()
        )
        .run();

      if (!isPrivate) {
        await notifyAllowedViewers(env, userRow, `${MSG.NEW_PROP}"${title}"${MSG.BY}${myDisplayName}${MSG.CREATED}`);
      }
      return jsonResponse({ ok: true, id }, 201, corsHeaders);
    }

    const propRenewMatch = path.match(/^\/api\/properties\/([a-zA-Z0-9._-]+)\/renew$/);
    if (propRenewMatch && method === "POST") {
      const propId = propRenewMatch[1];
      const existing = await env.DB.prepare("SELECT ownerId FROM properties WHERE id = ?").bind(propId).first();
      if (!existing) return errorResponse(MSG.NOT_FOUND, 404);
      if (existing.ownerId !== userRow.id && !isAdmin) return errorResponse(MSG.FORBIDDEN, 403);
      await env.DB.prepare("UPDATE properties SET createdAt = ? WHERE id = ?").bind(nowSqlTimestamp(), propId).run();
      return jsonResponse({ ok: true }, 200, corsHeaders);
    }

    const propMatch = path.match(/^\/api\/properties\/([a-zA-Z0-9._-]+)$/);
    if (propMatch && method === "PUT") {
      const propId = propMatch[1];
      const existing = await env.DB.prepare("SELECT * FROM properties WHERE id = ?").bind(propId).first();
      if (!existing) return errorResponse(MSG.NOT_FOUND, 404);
      if (existing.ownerId !== userRow.id && !isAdmin) return errorResponse(MSG.FORBIDDEN, 403);

      const body = await parseJsonBody(request);
      if (!body) return errorResponse(MSG.BAD_BODY, 400);
      const title = clampString(body.title, 200);
      if (!title) return errorResponse(MSG.TITLE_REQ, 400);
      const images = sanitizeImageList(body.images);
      const lat = body.location && typeof body.location.lat === "number" ? body.location.lat : 0;
      const lng = body.location && typeof body.location.lng === "number" ? body.location.lng : 0;
      const keepOwnerName =
        existing.ownerId === userRow.id ? clampString(body.propertyOwnerName || "", 200) || null : existing.propertyOwnerName;
      const keepOwnerPhone =
        existing.ownerId === userRow.id ? clampString(body.propertyOwnerPhone || "", 50) || null : existing.propertyOwnerPhone;

      const resolvedType = await resolvePropertyTypeValue(env, body.type || existing.type, existing.type);
      const resolvedTx = await resolvePropertyTransactionType(env, body.transactionType || existing.transactionType, existing.transactionType);
      const resolvedStatus = await resolvePropertyStatusValue(env, body.status || existing.status, existing.status);

      await env.DB.prepare(
        `UPDATE properties SET
          title = ?, type = ?, transactionType = ?, price = ?, deposit = ?, rent = ?,
          description = ?, location_lat = ?, location_lng = ?, status = ?, images = ?,
          area = ?, yearBuilt = ?, address = ?, isPrivate = ?, propertyOwnerName = ?,
          propertyOwnerPhone = ?, occupancyStatus = ?, documentType = ?, heatingSystem = ?,
          floorMaterial = ?, facadeType = ?, rooms = ?, floor = ?, unitPosition = ?,
          elevator = ?, parking = ?, storage = ?
         WHERE id = ?`
      )
        .bind(
          title,
          resolvedType,
          resolvedTx,
          Math.max(0, Number(body.price) || 0),
          body.deposit != null ? Math.max(0, Number(body.deposit) || 0) : null,
          body.rent != null ? Math.max(0, Number(body.rent) || 0) : null,
          clampString(body.description || "", 2000),
          lat,
          lng,
          resolvedStatus,
          JSON.stringify(images),
          body.area != null ? Math.max(0, Number(body.area) || 0) : null,
          body.yearBuilt != null ? Number(body.yearBuilt) : null,
          clampString(body.address || "", 500) || null,
          body.isPrivate ? 1 : 0,
          keepOwnerName,
          keepOwnerPhone,
          clampString(body.occupancyStatus || "", 100) || null,
          clampString(body.documentType || "", 200) || null,
          clampString(body.heatingSystem || "", 200) || null,
          clampString(body.floorMaterial || "", 200) || null,
          clampString(body.facadeType || "", 200) || null,
          body.rooms != null ? Number(body.rooms) : null,
          body.floor != null ? Number(body.floor) : null,
          clampString(body.unitPosition || "", 100) || null,
          body.elevator ? 1 : 0,
          body.parking ? 1 : 0,
          body.storage ? 1 : 0,
          propId
        )
        .run();
      return jsonResponse({ ok: true }, 200, corsHeaders);
    }

    if (propMatch && method === "DELETE") {
      const propId = propMatch[1];
      const existing = await env.DB.prepare("SELECT ownerId FROM properties WHERE id = ?").bind(propId).first();
      if (!existing) return errorResponse(MSG.NOT_FOUND, 404);
      if (existing.ownerId !== userRow.id && !isAdmin) return errorResponse(MSG.FORBIDDEN, 403);
      await env.DB.prepare("DELETE FROM properties WHERE id = ?").bind(propId).run();
      return jsonResponse({ ok: true }, 200, corsHeaders);
    }

    // 7. Buyers CRUD
    if (path === "/api/buyers" && method === "POST") {
      const body = await parseJsonBody(request);
      if (!body) return errorResponse(MSG.BAD_BODY, 400);
      const id = isValidId(body.id) ? body.id : crypto.randomUUID();
      const typeCache = await detectPropertyTypeMap(env);
      const rawPref = Array.isArray(body.preferredType) ? body.preferredType.slice(0, 4) : [];
      const pref = [];
      for (const item of rawPref) {
        pref.push(await resolvePropertyTypeValue(env, String(item), null, typeCache));
      }
      const resolvedBuyerTx = await resolveBuyerTransactionType(env, body.transactionType || "SALE", null);
      const isPrivate = body.isPrivate ? 1 : 0;

      await env.DB.prepare(
        `INSERT INTO buyers (
          id, name, phone, transactionType, budget, maxDeposit, maxRent,
          preferredType, notes, ownerId, isPrivate, createdAt
        ) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)`
      )
        .bind(
          id,
          clampString(body.name || "", 200),
          clampString(body.phone || "", 50),
          resolvedBuyerTx,
          Math.max(0, Number(body.budget) || 0),
          body.maxDeposit != null ? Math.max(0, Number(body.maxDeposit) || 0) : null,
          body.maxRent != null ? Math.max(0, Number(body.maxRent) || 0) : null,
          JSON.stringify(pref),
          clampString(body.notes || "", 2000),
          userRow.id,
          isPrivate,
          nowSqlTimestamp()
        )
        .run();

      await env.DB.prepare("INSERT OR REPLACE INTO buyer_meta (buyerId, divarMonitored) VALUES (?, ?)")
        .bind(id, body.divarMonitored ? 1 : 0)
        .run();

      if (!isPrivate) {
        const typeStr = normalizeTransactionType(body.transactionType) === "RENT" ? MSG.RENT : MSG.BUY;
        await notifyAllowedViewers(env, userRow, `${MSG.NEW_BUYER}(${typeStr})${MSG.BY}${myDisplayName}${MSG.CREATED}`);
      }
      return jsonResponse({ ok: true, id }, 201, corsHeaders);
    }

    if (path === "/api/buyers/divar-monitored" && method === "POST") {
      const body = await parseJsonBody(request);
      const monitored = body?.monitored ? 1 : 0;
      const myBuyers = await env.DB.prepare("SELECT id FROM buyers WHERE ownerId = ?").bind(userRow.id).all();
      for (const b of myBuyers.results || []) {
        await env.DB.prepare("INSERT OR REPLACE INTO buyer_meta (buyerId, divarMonitored) VALUES (?, ?)")
          .bind(b.id, monitored)
          .run();
      }
      return jsonResponse({ ok: true }, 200, corsHeaders);
    }

    const buyerMatch = path.match(/^\/api\/buyers\/([a-zA-Z0-9._-]+)$/);
    if (buyerMatch && method === "PUT") {
      const buyerId = buyerMatch[1];
      const existing = await env.DB.prepare("SELECT * FROM buyers WHERE id = ?").bind(buyerId).first();
      if (!existing) return errorResponse(MSG.NOT_FOUND, 404);
      if (existing.ownerId !== userRow.id && !isAdmin) return errorResponse(MSG.FORBIDDEN, 403);

      const body = await parseJsonBody(request);
      if (!body) return errorResponse(MSG.BAD_BODY, 400);
      const typeCache = await detectPropertyTypeMap(env);
      const rawPref = Array.isArray(body.preferredType) ? body.preferredType.slice(0, 4) : [];
      const pref = [];
      for (const item of rawPref) {
        pref.push(await resolvePropertyTypeValue(env, String(item), null, typeCache));
      }
      const resolvedBuyerTx = await resolveBuyerTransactionType(
        env,
        body.transactionType || existing.transactionType,
        existing.transactionType
      );
      const keepName = existing.ownerId === userRow.id ? clampString(body.name || "", 200) : existing.name;
      const keepPhone = existing.ownerId === userRow.id ? clampString(body.phone || "", 50) : existing.phone;

      await env.DB.prepare(
        `UPDATE buyers SET
          name = ?, phone = ?, transactionType = ?, budget = ?, maxDeposit = ?, maxRent = ?,
          preferredType = ?, notes = ?, isPrivate = ?
         WHERE id = ?`
      )
        .bind(
          keepName,
          keepPhone,
          resolvedBuyerTx,
          Math.max(0, Number(body.budget) || 0),
          body.maxDeposit != null ? Math.max(0, Number(body.maxDeposit) || 0) : null,
          body.maxRent != null ? Math.max(0, Number(body.maxRent) || 0) : null,
          JSON.stringify(pref),
          clampString(body.notes || "", 2000),
          body.isPrivate ? 1 : 0,
          buyerId
        )
        .run();

      if (body.divarMonitored !== undefined) {
        await env.DB.prepare("INSERT OR REPLACE INTO buyer_meta (buyerId, divarMonitored) VALUES (?, ?)")
          .bind(buyerId, body.divarMonitored ? 1 : 0)
          .run();
      }
      return jsonResponse({ ok: true }, 200, corsHeaders);
    }

    if (buyerMatch && method === "DELETE") {
      const buyerId = buyerMatch[1];
      const existing = await env.DB.prepare("SELECT ownerId FROM buyers WHERE id = ?").bind(buyerId).first();
      if (!existing) return errorResponse(MSG.NOT_FOUND, 404);
      if (existing.ownerId !== userRow.id && !isAdmin) return errorResponse(MSG.FORBIDDEN, 403);
      await env.DB.prepare("DELETE FROM buyers WHERE id = ?").bind(buyerId).run();
      await env.DB.prepare("DELETE FROM buyer_meta WHERE buyerId = ?").bind(buyerId).run();
      return jsonResponse({ ok: true }, 200, corsHeaders);
    }

    // 8. Private Buyer Notes
    if (path === "/api/buyer-notes" && method === "POST") {
      const body = await parseJsonBody(request);
      if (!body) return errorResponse(MSG.BAD_BODY, 400);
      const id = isValidId(body.id) ? body.id : crypto.randomUUID();
      const buyerId = clampString(body.buyerId || "", 255);
      const text = clampString(body.text || "", 1000);
      if (!buyerId || !text) return errorResponse(MSG.TEXT_REQ, 400);

      await env.DB.prepare(
        "INSERT INTO buyer_notes (id, buyerId, userId, text, stage, createdAt) VALUES (?, ?, ?, ?, ?, ?)"
      )
        .bind(id, buyerId, userRow.id, text, clampString(body.stage || "", 80) || null, nowSqlTimestamp())
        .run();
      return jsonResponse({ ok: true, id }, 201, corsHeaders);
    }

    const noteMatch = path.match(/^\/api\/buyer-notes\/([a-zA-Z0-9._-]+)$/);
    if (noteMatch && method === "DELETE") {
      await env.DB.prepare("DELETE FROM buyer_notes WHERE id = ? AND userId = ?")
        .bind(noteMatch[1], userRow.id)
        .run();
      return jsonResponse({ ok: true }, 200, corsHeaders);
    }

    // 9. Appointments
    if (path === "/api/appointments" && method === "POST") {
      const body = await parseJsonBody(request);
      if (!body) return errorResponse(MSG.BAD_BODY, 400);
      const id = isValidId(body.id) ? body.id : crypto.randomUUID();
      const propertyTitle = clampString(body.propertyTitle || MSG.PROPERTY, 200);
      const date = clampString(body.date || "", 50);

      await env.DB.prepare(
        `INSERT INTO appointments (id, matchId, buyerName, propertyTitle, date, time, notes, ownerId, createdAt)
         VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?)`
      )
        .bind(
          id,
          clampString(body.matchId || "", 255),
          clampString(body.buyerName || MSG.BUYER, 200),
          propertyTitle,
          date,
          clampString(body.time || "", 50),
          clampString(body.notes || "", 500),
          userRow.id,
          nowSqlTimestamp()
        )
        .run();

      const adminsRes = await env.DB.prepare("SELECT id, role FROM users WHERE id != ?").bind(userRow.id).all();
      for (const other of adminsRes.results || []) {
        if (normalizeRole(other.role) === "ADMIN") {
          await createNotification(env, other.id, `${MSG.NEW_APPT}${propertyTitle}${MSG.ON_DATE}${date}`);
        }
      }
      return jsonResponse({ ok: true, id }, 201, corsHeaders);
    }

    const apptMatch = path.match(/^\/api\/appointments\/([a-zA-Z0-9._-]+)$/);
    if (apptMatch && method === "DELETE") {
      const existing = await env.DB.prepare("SELECT ownerId FROM appointments WHERE id = ?")
        .bind(apptMatch[1])
        .first();
      if (!existing) return errorResponse(MSG.NOT_FOUND, 404);
      if (existing.ownerId !== userRow.id && !isAdmin) return errorResponse(MSG.FORBIDDEN, 403);
      await env.DB.prepare("DELETE FROM appointments WHERE id = ?").bind(apptMatch[1]).run();
      return jsonResponse({ ok: true }, 200, corsHeaders);
    }

    // 10. Chat Messages (table: messages)
    if (path === "/api/messages" && method === "POST") {
      const body = await parseJsonBody(request);
      if (!body) return errorResponse(MSG.BAD_BODY, 400);
      const id = isValidId(body.id) ? body.id : crypto.randomUUID();
      const receiverId = clampString(body.receiverId || "", 255);
      const text = clampString(body.text || "", 2000);
      if (!isValidId(receiverId) || receiverId === userRow.id || !text) {
        return errorResponse(MSG.BAD_BODY, 400);
      }
      if (!isAdmin && !myCanChat.includes(receiverId)) {
        return errorResponse(MSG.CHAT_FORBIDDEN, 403);
      }

      await env.DB.prepare(
        "INSERT INTO messages (id, senderId, receiverId, text, readStatus, createdAt) VALUES (?, ?, ?, ?, 0, ?)"
      )
        .bind(id, userRow.id, receiverId, text, nowSqlTimestamp())
        .run();

      const preview = text.length > 30 ? text.slice(0, 30) + "..." : text;
      await createNotification(env, receiverId, `${MSG.NEW_MSG}${myDisplayName}: ${preview}`);
      return jsonResponse({ ok: true, id }, 201, corsHeaders);
    }

    if (path === "/api/messages/mark-read" && method === "POST") {
      const body = await parseJsonBody(request);
      const senderId = clampString(body?.senderId || "", 255);
      if (isValidId(senderId)) {
        await env.DB.prepare(
          "UPDATE messages SET readStatus = 1 WHERE receiverId = ? AND senderId = ? AND readStatus = 0"
        )
          .bind(userRow.id, senderId)
          .run();
      }
      return jsonResponse({ ok: true }, 200, corsHeaders);
    }

    // 11. User Profile & Dismissed Matches
    if (path === "/api/profile" && method === "PUT") {
      const body = await parseJsonBody(request);
      if (!body) return errorResponse(MSG.BAD_BODY, 400);
      const displayName = clampString(body.displayName || myDisplayName, 200) || MSG.DEFAULT_USER;
      const email = clampString(body.email || "", 200);
      const emailNotifs = body.emailNotificationsEnabled ? 1 : 0;
      await env.DB.prepare(
        "UPDATE users SET displayName = ?, email = ?, emailNotificationsEnabled = ? WHERE id = ?"
      )
        .bind(displayName, email, emailNotifs, userRow.id)
        .run();
      return jsonResponse({ ok: true }, 200, corsHeaders);
    }

    if (path === "/api/matches/dismiss" && method === "POST") {
      const body = await parseJsonBody(request);
      const matchId = clampString(body?.matchId || "", 255);
      if (!matchId) return errorResponse(MSG.BAD_BODY, 400);
      const current = parseStringList(userRow.dismissedMatches);
      const updated = Array.from(new Set([...current, matchId])).slice(-300);
      await env.DB.prepare("UPDATE users SET dismissedMatches = ? WHERE id = ?")
        .bind(JSON.stringify(updated), userRow.id)
        .run();
      return jsonResponse({ ok: true }, 200, corsHeaders);
    }

    // 12. Admin Team Management
    const adminPermMatch = path.match(/^\/api\/admin\/users\/([a-zA-Z0-9._-]+)\/permissions$/);
    if (adminPermMatch && method === "PUT") {
      if (!isAdmin) return errorResponse(MSG.ADMIN_ONLY, 403);
      const targetId = adminPermMatch[1];
      const body = await parseJsonBody(request);
      const canChatWith = Array.isArray(body?.canChatWith)
        ? body.canChatWith.slice(0, 100).map((x) => clampString(String(x), 255))
        : [];
      const canViewFilesOf = Array.isArray(body?.canViewFilesOf)
        ? body.canViewFilesOf.slice(0, 100).map((x) => clampString(String(x), 255))
        : [];
      await env.DB.prepare("UPDATE users SET permissions = ? WHERE id = ?")
        .bind(JSON.stringify({ canChatWith, canViewFilesOf }), targetId)
        .run();
      return jsonResponse({ ok: true }, 200, corsHeaders);
    }

    const adminRoleMatch = path.match(/^\/api\/admin\/users\/([a-zA-Z0-9._-]+)\/role$/);
    if (adminRoleMatch && method === "PUT") {
      if (!isAdmin) return errorResponse(MSG.ADMIN_ONLY, 403);
      const targetId = adminRoleMatch[1];
      if (targetId === userRow.id) return errorResponse(MSG.SELF_ACTION, 400);
      const body = await parseJsonBody(request);
      await env.DB.prepare("UPDATE users SET role = ? WHERE id = ?")
        .bind(normalizeRole(body?.role), targetId)
        .run();
      return jsonResponse({ ok: true }, 200, corsHeaders);
    }

    const adminUserMatch = path.match(/^\/api\/admin\/users\/([a-zA-Z0-9._-]+)$/);
    if (adminUserMatch && method === "DELETE") {
      if (!isAdmin) return errorResponse(MSG.ADMIN_ONLY, 403);
      const targetId = adminUserMatch[1];
      if (targetId === userRow.id) return errorResponse(MSG.SELF_ACTION, 400);
      await env.DB.prepare("UPDATE properties SET ownerId = ? WHERE ownerId = ?").bind(userRow.id, targetId).run();
      await env.DB.prepare("UPDATE buyers SET ownerId = ? WHERE ownerId = ?").bind(userRow.id, targetId).run();
      await env.DB.prepare("DELETE FROM users WHERE id = ?").bind(targetId).run();
      return jsonResponse({ ok: true }, 200, corsHeaders);
    }

    // 13. Notifications Management
    if (path === "/api/notifications/ensure" && method === "POST") {
      const body = await parseJsonBody(request);
      const text = clampString(body?.text || "", 500);
      if (!text) return errorResponse(MSG.TEXT_REQ, 400);
      const existing = await env.DB.prepare(
        "SELECT id FROM notifications WHERE userId = ? AND text = ? LIMIT 1"
      )
        .bind(userRow.id, text)
        .first();
      if (!existing) await createNotification(env, userRow.id, text);
      return jsonResponse({ ok: true }, 200, corsHeaders);
    }

    if (path === "/api/notifications/read-all" && method === "POST") {
      await env.DB.prepare("UPDATE notifications SET readStatus = 1 WHERE userId = ?")
        .bind(userRow.id)
        .run();
      return jsonResponse({ ok: true }, 200, corsHeaders);
    }

    if (path === "/api/notifications" && method === "DELETE") {
      await env.DB.prepare("DELETE FROM notifications WHERE userId = ?").bind(userRow.id).run();
      return jsonResponse({ ok: true }, 200, corsHeaders);
    }

    const notifReadMatch = path.match(/^\/api\/notifications\/([^/]+)\/read$/);
    if (notifReadMatch && method === "POST") {
      let notifId = notifReadMatch[1];
      try {
        notifId = decodeURIComponent(notifId);
      } catch {}
      await env.DB.prepare("UPDATE notifications SET readStatus = 1 WHERE CAST(id AS TEXT) = ? AND userId = ?")
        .bind(notifId, userRow.id)
        .run();
      return jsonResponse({ ok: true }, 200, corsHeaders);
    }

    return errorResponse(MSG.ROUTE_NOT_FOUND, 404);
  },
};
