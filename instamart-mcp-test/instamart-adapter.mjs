
import { readFileSync } from "node:fs";

// Converts product quantities like "70 g" or "70 g x 4"
function parseQuantity(description) {
  const text = String(description ?? "").trim();

  const match = text.match(
    /(\d+(?:\.\d+)?)\s*(kg|g|ml|l|litre|litres|pcs|pieces?)\b/i
  );

  if (!match) {
    return {
      quantity: null,
      unit: null,
      packCount: 1,
      quantityDescription: text
    };
  }

  const amount = Number(match[1]);
  const unit = match[2].toLowerCase();

  const multiplier = text.match(
    /(?:x|×)\s*(\d+)/i
  );

  const packCount = multiplier
    ? Number(multiplier[1])
    : 1;

  let quantity = amount * packCount;
  let normalizedUnit = unit;

  if (unit === "kg") {
    quantity *= 1000;
    normalizedUnit = "g";
  } else if (["l", "litre", "litres"].includes(unit)) {
    quantity *= 1000;
    normalizedUnit = "ml";
  } else if (["pcs", "pieces"].includes(unit)) {
    normalizedUnit = "piece";
  }

  return {
    quantity,
    unit: normalizedUnit,
    packCount,
    quantityDescription: text
  };
}

// Works with any Instamart search response
export function normalizeInstamartProducts(response) {
  const products = response.products ?? [];

  return products.flatMap((product) =>
    (product.variations ?? []).map((variant) => {
      const pack = parseQuantity(
        variant.quantityDescription
      );

      return {
        id: variant.skuId ?? variant.spinId,
        productId: product.productId,
        name: variant.displayName ?? product.displayName,
        brand: variant.brandName ?? product.brand,
        platform: "Instamart",

        quantity: pack.quantity,
        unit: pack.unit,
        packCount: pack.packCount,
        quantityDescription: pack.quantityDescription,

        price: variant.price?.offerPrice ?? null,
        mrp: variant.price?.mrp ?? null,

        inStock:
          product.inStock === true &&
          product.isAvail === true &&
          variant.isInStockAndAvailable === true,

        imageUrl: variant.imageUrl ?? null
      };
    })
  );
}

// Local test using our saved response
if (process.argv[1]?.endsWith("instamart-adapter.mjs")) {
  const filename = process.argv[2];

  if (!filename) {
    console.error(
      "Usage: node instamart-adapter.mjs <response.json>"
    );
    process.exit(1);
  }

  const response = JSON.parse(
    readFileSync(filename, "utf8")
  );

  const offers = normalizeInstamartProducts(response);

  console.log(`Search: ${response.query ?? "Unknown"}`);
  console.log(`Total product variants: ${offers.length}`);

  console.table(
    offers.slice(0, 15).map((offer) => ({
      name: offer.name,
      pack: offer.quantityDescription,
      price: offer.price,
      available: offer.inStock
    }))
  );
}
