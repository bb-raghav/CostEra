const { onCall, HttpsError } = require("firebase-functions/v2/https");
const { defineSecret } = require("firebase-functions/params");

const QUICKCOMMERCE_API_KEY = defineSecret("QUICKCOMMERCE_API_KEY");
const API_BASE = "https://api.quickcommerceapi.com";
const SEARCH_PLATFORMS = new Set([
  "BlinkIt", "Zepto", "Swiggy", "Amazon", "Flipkart"
]);
const ETA_PLATFORMS = new Set(["BlinkIt", "Zepto", "Swiggy"]);

function validateLocation(data) {
  const lat = Number(data?.latitude);
  const lon = Number(data?.longitude);
  if (!Number.isFinite(lat) || lat < -90 || lat > 90 ||
      !Number.isFinite(lon) || lon < -180 || lon > 180) {
    throw new HttpsError("invalid-argument", "Choose a valid delivery location.");
  }
  return { lat, lon };
}

function validatePlatforms(raw, supported) {
  if (!Array.isArray(raw) || raw.length === 0 || raw.length > 5) {
    throw new HttpsError("invalid-argument", "Select one or more supported retailers.");
  }
  const result = [...new Set(raw)];
  if (result.some((platform) => !supported.has(platform))) {
    throw new HttpsError("invalid-argument", "A selected retailer is unsupported.");
  }
  return result;
}

function normalizeApiFailure(status, payload) {
  if (status === 401 || status === 403) {
    throw new HttpsError("unauthenticated", "Retailer price provider credentials were rejected.");
  }
  if (status === 402 || payload?.error?.code === "insufficient_credits") {
    throw new HttpsError("resource-exhausted", "Retailer price provider credits are exhausted.");
  }
  if (status === 429) throw new HttpsError("resource-exhausted", "Retailer price provider is rate limiting requests.");
  if (status >= 500) throw new HttpsError("unavailable", "Retailer price provider is temporarily unavailable.");
  throw new HttpsError("internal", "Retailer price provider returned an error.");
}

async function callProvider(path, params, key) {
  const url = new URL(path, API_BASE);
  Object.entries(params).forEach(([name, value]) => url.searchParams.set(name, String(value)));
  const controller = new AbortController();
  const timeout = setTimeout(() => controller.abort(), 25000);
  try {
    const response = await fetch(url, {
      headers: { "X-API-Key": key, Accept: "application/json" },
      signal: controller.signal
    });
    let body;
    try { body = await response.json(); } catch { body = null; }
    if (!response.ok || body?.status === "error") normalizeApiFailure(response.status, body);
    if (!body || typeof body !== "object") throw new HttpsError("data-loss", "Provider response was malformed.");
    return body;
  } catch (error) {
    if (error instanceof HttpsError) throw error;
    if (error?.name === "AbortError") throw new HttpsError("deadline-exceeded", "Retailer search timed out.");
    throw new HttpsError("unavailable", "Retailer price provider could not be reached.");
  } finally {
    clearTimeout(timeout);
  }
}

function toArray(value) { return Array.isArray(value) ? value : []; }

exports.quickCommerceGroupSearch = onCall(
  { secrets: [QUICKCOMMERCE_API_KEY], timeoutSeconds: 35, enforceAppCheck: true },
  async (request) => {
    if (!request.auth) throw new HttpsError("unauthenticated", "Sign in to search retailer offers.");
    const query = typeof request.data?.query === "string" ? request.data.query.trim() : "";
    if (!query || query.length > 120) throw new HttpsError("invalid-argument", "Enter a product search query.");
    const { lat, lon } = validateLocation(request.data);
    const platforms = validatePlatforms(request.data?.platforms, SEARCH_PLATFORMS);
    const body = await callProvider("/v1/groupsearch", {
      q: query, lat, lon, platforms: platforms.join(",")
    }, QUICKCOMMERCE_API_KEY.value());
    const data = body.data;
    if (!data || typeof data !== "object") throw new HttpsError("data-loss", "Provider search response was malformed.");

    const results = data.results && typeof data.results === "object" ? data.results : {};
    const offers = [];
    for (const platform of platforms) {
      for (const item of toArray(results[platform])) {
        const sla = item?.platform?.sla;
        offers.push({
          retailer: platform,
          sourceId: item?.id == null ? null : String(item.id),
          name: typeof item?.name === "string" ? item.name : null,
          brand: typeof item?.brand === "string" ? item.brand : null,
          quantity: typeof item?.quantity === "string" ? item.quantity : null,
          price: Number.isFinite(Number(item?.offer_price)) ? Number(item.offer_price) : null,
          mrp: Number.isFinite(Number(item?.mrp)) ? Number(item.mrp) : null,
          available: typeof item?.available === "boolean" ? item.available : null,
          imageUrl: Array.isArray(item?.images) ? item.images.find((v) => typeof v === "string") ?? null : null,
          deepLink: typeof item?.deeplink === "string" ? item.deeplink : null,
          sla: typeof sla === "string" ? sla : null,
          fetchedAt: typeof item?.fetched_at === "string" ? item.fetched_at : null
        });
      }
    }
    return {
      query,
      lat, lon,
      offers,
      failedPlatforms: toArray(data.failed_platforms),
      platforms: toArray(data.platforms),
      creditsRemaining: Number.isFinite(body.credits_remaining) ? body.credits_remaining : null,
      requestId: typeof body.request_id === "string" ? body.request_id : null
    };
  }
);

exports.quickCommerceGroupEta = onCall(
  { secrets: [QUICKCOMMERCE_API_KEY], timeoutSeconds: 35, enforceAppCheck: true },
  async (request) => {
    if (!request.auth) throw new HttpsError("unauthenticated", "Sign in to check delivery estimates.");
    const { lat, lon } = validateLocation(request.data);
    const platforms = validatePlatforms(request.data?.platforms, ETA_PLATFORMS);
    const body = await callProvider("/v1/groupeta", {
      lat, lon, platforms: platforms.join(",")
    }, QUICKCOMMERCE_API_KEY.value());
    const data = body.data;
    if (!data || typeof data !== "object") throw new HttpsError("data-loss", "Provider ETA response was malformed.");
    return {
      results: toArray(data.results).map((item) => ({
        platform: item?.platform ?? null,
        eta: item?.eta ?? null,
        open: typeof item?.open === "boolean" ? item.open : null,
        storeId: item?.store_id == null ? null : String(item.store_id)
      })),
      failedPlatforms: toArray(data.failed_platforms),
      creditsRemaining: Number.isFinite(body.credits_remaining) ? body.credits_remaining : null,
      requestId: typeof body.request_id === "string" ? body.request_id : null
    };
  }
);
