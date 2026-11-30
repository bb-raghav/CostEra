import test from "node:test";
import assert from "node:assert/strict";
import worker, { __test } from "../src/index.js";

const auth = { VERIFY_FIREBASE_TOKEN: async () => "firebase-user-1", QUICKCOMMERCE_API_KEY: "hidden",
  RATE_LIMITER: { limit: async () => ({ success: true }) } };
const request = (path, body, headers = {}) => new Request("https://worker.test" + path, {
  method: "POST", headers: { "content-type": "application/json", authorization: "Bearer test-token", ...headers },
  body: JSON.stringify(body)
});

test("search normalizes genuine-shaped provider data and preserves partial failures", async () => {
  const original = globalThis.fetch;
  globalThis.fetch = async () => Response.json({ credits_remaining: 12, data: {
    failed_platforms: ["Zepto"], results: { BlinkIt: [{ id: 4, name: "Milk", brand: "A", offer_price: 30,
      mrp: 32, available: true, images: ["https://img.test/a"], deeplink: "https://blinkit.com/item",
      platform: { sla: "8 mins" } }] }
  }});
  try {
    const res = await worker.fetch(request("/api/search", { query: "milk", latitude: 12.9, longitude: 77.6, platforms: ["BlinkIt", "Zepto"] }), auth);
    const body = await res.json();
    assert.equal(res.status, 200); assert.equal(body.offers[0].brand, "A");
    assert.deepEqual(body.failedPlatforms, ["Zepto"]); assert.equal(body.offers[0].sla, "8 mins");
  } finally { globalThis.fetch = original; }
});

test("missing or null prices remain unavailable, never zero", async () => {
  const original = globalThis.fetch;
  globalThis.fetch = async () => Response.json({ data: {
    failed_platforms: [], results: { BlinkIt: [
      { id: "missing-price", name: "Milk", offer_price: null, mrp: null },
      { id: "bad-price", name: "Milk", offer_price: "unknown", mrp: "unknown" }
    ] }
  }});
  try {
    const response = await worker.fetch(request("/api/search", {
      query: "milk", latitude: 12.9, longitude: 77.6, platforms: ["BlinkIt"]
    }), auth);
    const body = await response.json();
    assert.equal(response.status, 200);
    assert.equal(body.offers[0].price, null);
    assert.equal(body.offers[0].mrp, null);
    assert.equal(body.offers[1].price, null);
    assert.equal(body.offers[1].mrp, null);
  } finally { globalThis.fetch = original; }
});

test("eta endpoint maps result data", async () => {
  const original = globalThis.fetch;
  globalThis.fetch = async () => Response.json({ data: { results: [{ platform: "BlinkIt", eta: "9 mins", open: true, store_id: 7 }] } });
  try {
    const response = await worker.fetch(request("/api/eta", { latitude: 12, longitude: 77, platforms: ["BlinkIt"] }), auth);
    assert.equal((await response.json()).results[0].storeId, "7");
  } finally { globalThis.fetch = original; }
});

test("rejects bad input, missing key, and per-user rate limit", async () => {
  let res = await worker.fetch(request("/api/search", { query: "", latitude: 1, longitude: 2, platforms: ["BlinkIt"] }), auth);
  assert.equal(res.status, 400);
  res = await worker.fetch(request("/api/search", { query: "milk", latitude: 1, longitude: 2, platforms: ["BlinkIt"] }), {
    ...auth, QUICKCOMMERCE_API_KEY: "", RATE_LIMITER: undefined
  });
  assert.equal(res.status, 503);
  res = await worker.fetch(request("/api/search", { query: "milk", latitude: 1, longitude: 2, platforms: ["BlinkIt"] }), {
    ...auth, RATE_LIMITER: { limit: async ({key}) => ({ success: key !== "firebase-user-1" }) }
  });
  assert.equal(res.status, 429);
});

test("rejects unauthenticated requests before upstream", async () => {
  const res = await worker.fetch(new Request("https://worker.test/api/search", { method: "POST", body: "{}" }), auth);
  assert.equal(res.status, 401);
});

test("maps upstream auth and credit errors without leaking details", async () => {
  const original = globalThis.fetch;
  for (const [upstreamStatus, expected] of [[403, 502], [402, 402]]) {
    globalThis.fetch = async () => Response.json({ error: { code: "failure", message: "secret detail" } }, { status: upstreamStatus });
    const res = await worker.fetch(request("/api/search", { query: "milk", latitude: 1, longitude: 2, platforms: ["BlinkIt"] }), auth);
    assert.equal(res.status, expected); assert.doesNotMatch(await res.text(), /secret detail|hidden/);
  }
  globalThis.fetch = original;
});
