const API = "https://api.quickcommerceapi.com";
const SEARCH = new Set(["BlinkIt", "Zepto", "Swiggy", "Amazon", "Flipkart"]);
const ETA = new Set(["BlinkIt", "Zepto", "Swiggy"]);
let jwksCache;
let jwksExpiresAt = 0;

const json = (data, status = 200) => new Response(JSON.stringify(data), {
  status, headers: { "content-type": "application/json; charset=utf-8", "cache-control": "no-store" }
});
const error = (status, message) => json({ error: message }, status);

function validate(body, eta = false) {
  if (!body || typeof body !== "object" || Array.isArray(body)) return "Expected a JSON object.";
  if (!eta && (typeof body.query !== "string" || !body.query.trim() || body.query.length > 120)) return "Invalid query.";
  if (!Number.isFinite(body.latitude) || body.latitude < -90 || body.latitude > 90 ||
      !Number.isFinite(body.longitude) || body.longitude < -180 || body.longitude > 180) return "Invalid delivery coordinates.";
  const supported = eta ? ETA : SEARCH;
  if (!Array.isArray(body.platforms) || !body.platforms.length || body.platforms.length > 5 ||
      body.platforms.some((p) => !supported.has(p))) return "Unsupported retailer selection.";
  return null;
}
const b64url = (value) => Uint8Array.from(atob(value.replace(/-/g, "+").replace(/_/g, "/") + "=".repeat((4 - value.length % 4) % 4)), c => c.charCodeAt(0));
function decodePart(value) { return JSON.parse(new TextDecoder().decode(b64url(value))); }

async function firebaseUserId(request, env) {
  const token = /^Bearer (.+)$/.exec(request.headers.get("Authorization") || "")?.[1];
  if (!token) throw new Error("AUTH");
  if (env.VERIFY_FIREBASE_TOKEN) return env.VERIFY_FIREBASE_TOKEN(token);
  const parts = token.split(".");
  if (parts.length !== 3) throw new Error("AUTH");
  const header = decodePart(parts[0]);
  const claims = decodePart(parts[1]);
  const projectId = env.FIREBASE_PROJECT_ID;
  const now = Math.floor(Date.now() / 1000);
  if (!projectId || header.alg !== "RS256" || !header.kid ||
      claims.aud !== projectId || claims.iss !== `https://securetoken.google.com/${projectId}` ||
      typeof claims.sub !== "string" || !claims.sub || claims.sub.length > 128 ||
      !Number.isFinite(claims.exp) || claims.exp <= now ||
      !Number.isFinite(claims.iat) || claims.iat > now + 300) throw new Error("AUTH");

  if (!jwksCache || Date.now() > jwksExpiresAt) {
    const response = await fetch("https://www.googleapis.com/service_accounts/v1/jwk/securetoken@system.gserviceaccount.com");
    if (!response.ok) throw new Error("AUTH_UNAVAILABLE");
    const body = await response.json();
    jwksCache = body.keys;
    jwksExpiresAt = Date.now() + 60 * 60 * 1000;
  }
  const jwk = jwksCache.find((key) => key.kid === header.kid && key.alg === "RS256");
  if (!jwk) throw new Error("AUTH");
  const key = await crypto.subtle.importKey("jwk", jwk, { name: "RSASSA-PKCS1-v1_5", hash: "SHA-256" }, false, ["verify"]);
  const valid = await crypto.subtle.verify("RSASSA-PKCS1-v1_5", key, b64url(parts[2]), new TextEncoder().encode(parts[0] + "." + parts[1]));
  if (!valid) throw new Error("AUTH");
  return claims.sub;
}

async function upstream(path, params, env) {
  const url = new URL(path, API);
  for (const [key, value] of Object.entries(params)) url.searchParams.set(key, String(value));
  const response = await fetch(url, { headers: { "X-API-Key": env.QUICKCOMMERCE_API_KEY, accept: "application/json" }, signal: AbortSignal.timeout(20000) });
  let payload;
  try { payload = await response.json(); } catch { throw new Error("MALFORMED"); }
  if (response.status === 401 || response.status === 403) throw new Error("BAD_KEY");
  if (response.status === 402 || payload?.error?.code === "insufficient_credits") throw new Error("CREDITS");
  if (response.status === 429) throw new Error("UPSTREAM_LIMIT");
  if (!response.ok || payload?.status === "error") throw new Error("UPSTREAM");
  return payload;
}

async function route(request, env, kind) {
  if (request.method !== "POST") return error(405, "POST required.");
  let uid;
  try { uid = await firebaseUserId(request, env); }
  catch (e) { return e.message === "AUTH_UNAVAILABLE" ? error(503, "Authentication verification unavailable.") : error(401, "Valid Firebase sign-in required."); }
  if (env.RATE_LIMITER) {
    const result = await env.RATE_LIMITER.limit({ key: uid });
    if (!result.success) return error(429, "Search limit reached; try again shortly.");
  }
  let body;
  try { body = await request.json(); } catch { return error(400, "Invalid JSON."); }
  const issue = validate(body, kind === "eta");
  if (issue) return error(400, issue);
  if (!env.QUICKCOMMERCE_API_KEY) return error(503, "Price service is not configured.");
  try {
    const isEta = kind === "eta";
    const result = await upstream(isEta ? "/v1/groupeta" : "/v1/groupsearch", isEta
      ? { lat: body.latitude, lon: body.longitude, platforms: body.platforms.join(",") }
      : { q: body.query.trim(), lat: body.latitude, lon: body.longitude, platforms: body.platforms.join(",") }, env);
    const data = result.data;
    if (!data || typeof data !== "object") throw new Error("MALFORMED");
    if (isEta) {
      if (!Array.isArray(data.results)) throw new Error("MALFORMED");
      return json({ results: data.results.map(x => ({ platform: x?.platform ?? null, eta: x?.eta ?? null, open: typeof x?.open === "boolean" ? x.open : null, storeId: x?.store_id == null ? null : String(x.store_id) })), failedPlatforms: Array.isArray(data.failed_platforms) ? data.failed_platforms : [], creditsRemaining: Number.isFinite(result.credits_remaining) ? result.credits_remaining : null });
    }
    if (!data.results || typeof data.results !== "object") throw new Error("MALFORMED");
    const offers = [];
    for (const platform of body.platforms) for (const item of (Array.isArray(data.results[platform]) ? data.results[platform] : [])) offers.push({
      retailer: platform, sourceId: item?.id == null ? null : String(item.id), name: typeof item?.name === "string" ? item.name : null,
      brand: typeof item?.brand === "string" ? item.brand : null, quantity: typeof item?.quantity === "string" ? item.quantity : null,
      price: item?.offer_price != null && Number.isFinite(Number(item.offer_price)) ? Number(item.offer_price) : null,
      mrp: item?.mrp != null && Number.isFinite(Number(item.mrp)) ? Number(item.mrp) : null,
      available: typeof item?.available === "boolean" ? item.available : null,
      imageUrl: Array.isArray(item?.images) ? item.images.find(v => typeof v === "string") ?? null : null,
      deepLink: typeof item?.deeplink === "string" && item.deeplink.startsWith("https://") ? item.deeplink : null,
      sla: typeof item?.platform?.sla === "string" ? item.platform.sla : null, fetchedAt: typeof item?.fetched_at === "string" ? item.fetched_at : null
    });
    return json({ offers, failedPlatforms: Array.isArray(data.failed_platforms) ? data.failed_platforms : [], creditsRemaining: Number.isFinite(result.credits_remaining) ? result.credits_remaining : null });
  } catch (e) {
    const map = { BAD_KEY: [502, "Price provider credentials were rejected."], CREDITS: [402, "Price provider credits are exhausted."], UPSTREAM_LIMIT: [429, "Price provider rate limit reached."], MALFORMED: [502, "Price provider returned malformed data."] };
    const [status, message] = map[e.message] || (e.name === "TimeoutError" || e.name === "AbortError" ? [504, "Price provider timed out."] : [502, "Price provider request failed."]);
    return error(status, message);
  }
}
export default { fetch(request, env) { const path = new URL(request.url).pathname; return path === "/api/search" ? route(request, env, "search") : path === "/api/eta" ? route(request, env, "eta") : error(404, "Not found."); } };
export const __test = { validate, route, firebaseUserId };
