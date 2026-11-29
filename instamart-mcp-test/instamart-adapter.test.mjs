import test from "node:test";
import assert from "node:assert/strict";
import { normalizeInstamartProducts } from "./instamart-adapter.mjs";

const searchData = {
  products: [{
    productId: "prod-1",
    displayName: "Chips",
    brand: "Brand",
    inStock: true,
    isAvail: true,
    variations: [{
      skuId: "sku-1",
      quantityDescription: "70 g x 4",
      price: { offerPrice: 100, mrp: 120 },
      isInStockAndAvailable: true,
      imageUrl: "https://example.test/image"
    }]
  }]
};

test("normalizes a documented MCP structuredContent envelope", () => {
  const [offer] = normalizeInstamartProducts({ structuredContent: { success: true, data: searchData } });
  assert.equal(offer.id, "sku-1");
  assert.equal(offer.productId, "prod-1");
  assert.equal(offer.quantity, 280);
  assert.equal(offer.unit, "g");
  assert.equal(offer.packCount, 4);
  assert.equal(offer.price, 100);
  assert.equal(offer.mrp, 120);
  assert.equal(offer.inStock, true);
});

test("accepts direct product search data and converts kg/litre/piece", () => {
  const offers = normalizeInstamartProducts({
    products: [{
      variations: [
        { quantityDescription: "1 kg", price: { offerPrice: 50 } },
        { quantityDescription: "1 litre", price: { offerPrice: 30 } },
        { quantityDescription: "6 pieces", price: { offerPrice: 40 } }
      ]
    }]
  });
  assert.deepEqual(offers.map(({ quantity, unit }) => [quantity, unit]), [
    [1000, "g"], [1000, "ml"], [6, "piece"]
  ]);
});

test("missing prices and quantity stay unavailable instead of becoming zero", () => {
  const [offer] = normalizeInstamartProducts({
    products: [{ variations: [{ quantityDescription: "pack", price: { offerPrice: "50" } }] }]
  });
  assert.equal(offer.price, null);
  assert.equal(offer.mrp, null);
  assert.equal(offer.quantity, null);
  assert.equal(offer.unit, null);
  assert.equal(offer.inStock, false);
});

test("rejects MCP errors and failed envelopes", () => {
  assert.throws(() => normalizeInstamartProducts({ isError: true }), /search failed/);
  assert.throws(() => normalizeInstamartProducts({
    structuredContent: { success: false, error: { message: "service unavailable" } }
  }), /service unavailable/);
});

test("malformed product lists produce no offers", () => {
  assert.deepEqual(normalizeInstamartProducts({ products: null }), []);
  assert.deepEqual(normalizeInstamartProducts({ structuredContent: { data: {} } }), []);
});
