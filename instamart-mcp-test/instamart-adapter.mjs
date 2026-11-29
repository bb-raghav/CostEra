function parseQuantity(description) {
  const text = String(description ?? "").trim();
  const match = text.match(
    /(\d+(?:\.\d+)?)\s*(kg|g|ml|l|litres?|pcs|pieces?)\b/i
  );

  if (!match) {
    return { quantity: null, unit: null, packCount: 1, quantityDescription: text };
  }

  const amount = Number(match[1]);
  const multiplier = text.match(/(?:x|×)\s*(\d+)/i);
  const packCount = multiplier ? Number(multiplier[1]) : 1;
  if (!Number.isFinite(amount) || amount <= 0 || !Number.isSafeInteger(packCount) || packCount <= 0) {
    return { quantity: null, unit: null, packCount: 1, quantityDescription: text };
  }

  const unit = match[2].toLowerCase();
  let quantity = amount * packCount;
  let normalizedUnit = unit;

  if (unit === "kg") {
    quantity *= 1000;
    normalizedUnit = "g";
  } else if (["l", "litre", "litres"].includes(unit)) {
    quantity *= 1000;
    normalizedUnit = "ml";
  } else if (["pcs", "piece", "pieces"].includes(unit)) {
    normalizedUnit = "piece";
  }

  if (!Number.isFinite(quantity)) {
    return { quantity: null, unit: null, packCount: 1, quantityDescription: text };
  }

  return { quantity, unit: normalizedUnit, packCount, quantityDescription: text };
}

function unwrapSearchProducts(response) {
  if (response?.isError === true) {
    throw new Error("Instamart MCP product search failed.");
  }

  const payload = response?.structuredContent ?? response;
  if (payload?.success === false) {
    throw new Error(payload.error?.message || "Instamart MCP product search failed.");
  }

  const data = payload?.data ?? payload;
  if (Array.isArray(data?.products)) return data.products;
  return [];
}

function validPrice(value) {
  return typeof value === "number" && Number.isFinite(value) && value >= 0
    ? value
    : null;
}

export function normalizeInstamartProducts(response) {
  const products = unwrapSearchProducts(response);

  return products.flatMap((product) =>
    (Array.isArray(product?.variations) ? product.variations : []).map((variant) => {
      const pack = parseQuantity(variant?.quantityDescription);

      return {
        id: variant?.skuId ?? variant?.spinId ?? null,
        productId: product?.productId ?? null,
        name: variant?.displayName ?? product?.displayName ?? null,
        brand: variant?.brandName ?? product?.brand ?? null,
        platform: "Instamart",
        quantity: pack.quantity,
        unit: pack.unit,
        packCount: pack.packCount,
        quantityDescription: pack.quantityDescription,
        price: validPrice(variant?.price?.offerPrice),
        mrp: validPrice(variant?.price?.mrp),
        inStock: product?.inStock === true &&
          product?.isAvail === true &&
          variant?.isInStockAndAvailable === true,
        imageUrl: typeof variant?.imageUrl === "string" ? variant.imageUrl : null
      };
    })
  );
}

